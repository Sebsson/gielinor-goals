/*
 * Copyright (c) 2026, Sebas
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.gielinorgoals.tracking;

import com.gielinorgoals.GielinorGoalsConfig;
import com.gielinorgoals.persistence.CollectionLogCache;
import com.google.gson.Gson;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptID;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.Text;

/**
 * Läser collection loggen när spelaren själv öppnar den, och nya föremål medan man spelar.
 * Lyssnar bara; skickar aldrig klick eller menyval. Körs på klienttråden. Reglerna för vad som
 * räknas finns i {@link CollectionLogReader}.
 * <p>
 * Källor:
 * <ul>
 * <li>containern som loggen ritar sina sidor från: det den innehåller finns i loggen,</li>
 * <li>scriptet som spelet kör per föremål när spelaren klickar på Search i loggen,</li>
 * <li>spelets räknare och listan med senaste föremål (varps),</li>
 * <li>chattraden och popupen om nya föremål, om spelaren har dem på.</li>
 * </ul>
 */
public class CollectionLogTracker
{
	static final String CACHE_KEY = "collectionLogCache";

	// Körs av spelet en gång per föremål i loggen vid sökning: (item-id, antal, ...).
	private static final int SEARCH_ITEM_SCRIPT = 4100;

	private static final int[] LATEST_ITEM_VARPS = {
		VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM0, VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM1,
		VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM2, VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM3,
		VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM4, VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM5,
		VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM6, VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM7,
		VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM8, VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM9,
		VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM10, VarPlayerID.COLLECTION_OVERVIEW_LAST_ITEM11,
	};

	private final Client client;
	private final ConfigManager configManager;
	private final Gson gson;
	private final CollectionLogCatalog catalog;
	private final CollectionLogReader reader = new CollectionLogReader();

	// Profilen som cachen laddades från och sparas till; null tills den är laddad.
	@Nullable
	private String cacheProfileKey;
	private boolean pageChanged;
	private boolean popupStarted;
	private boolean dirty;

	@Inject
	CollectionLogTracker(Client client, ConfigManager configManager, Gson gson, CollectionLogCatalog catalog)
	{
		this.client = client;
		this.configManager = configManager;
		this.gson = gson;
		this.catalog = catalog;
	}

	public void reset()
	{
		reader.reset();
		cacheProfileKey = null;
		pageChanged = false;
		popupStarted = false;
		dirty = true;
	}

	public void onGameStateChanged(GameState state)
	{
		// Efter båda kan man vara inne på en annan RS-profil (annat konto eller annan världstyp).
		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING)
		{
			reset();
		}
	}

	public void onItemContainerChanged(int containerId, @Nullable ItemContainer container)
	{
		if (containerId != InventoryID.COLLECTION_TRANSMIT || container == null)
		{
			return;
		}
		for (int itemId : contents(container))
		{
			reader.observeItem(itemId, 1);
		}
		pageChanged = true;
	}

	private static Set<Integer> contents(ItemContainer container)
	{
		Set<Integer> itemIds = new HashSet<>();
		for (Item item : container.getItems())
		{
			if (item != null && item.getId() > 0 && item.getQuantity() > 0)
			{
				itemIds.add(item.getId());
			}
		}
		return itemIds;
	}

	/**
	 * Värdet tas ur eventet och aldrig ur klientens gamla värden, som kan vara ett annat kontos.
	 */
	public void onVarpChanged(int varpId, int value)
	{
		if (varpId == VarPlayerID.COLLECTION_COUNT)
		{
			reader.observeCount(value);
			return;
		}
		for (int slot = 0; slot < LATEST_ITEM_VARPS.length; slot++)
		{
			if (LATEST_ITEM_VARPS[slot] == varpId)
			{
				reader.observeLatest(slot, value);
				return;
			}
		}
	}

	public void onChatMessage(String message)
	{
		String name = CollectionLogMessages.parseChat(message);
		if (name != null)
		{
			reader.observeUnlock(name);
		}
	}

	/**
	 * Kommer för varje script spelet kör, så allt utom de fyra intressanta avfärdas direkt.
	 */
	public void onScriptPreFired(ScriptPreFired event)
	{
		switch (event.getScriptId())
		{
			case ScriptID.COLLECTION_DRAW_LIST:
				pageChanged = true;
				break;
			case SEARCH_ITEM_SCRIPT:
				onSearchItem(event.getScriptEvent());
				break;
			case ScriptID.NOTIFICATION_START:
				popupStarted = true;
				break;
			case ScriptID.NOTIFICATION_DELAY:
				onPopup();
				break;
			default:
		}
	}

	// Argumenten börjar med scriptets eget id.
	private void onSearchItem(@Nullable ScriptEvent event)
	{
		Object[] arguments = event == null ? null : event.getArguments();
		if (arguments != null && arguments.length >= 3 && arguments[1] instanceof Integer
			&& arguments[2] instanceof Integer)
		{
			reader.observeItem((Integer) arguments[1], (Integer) arguments[2]);
		}
	}

	private void onPopup()
	{
		if (!popupStarted)
		{
			return;
		}
		popupStarted = false;
		String name = CollectionLogMessages.parsePopup(client.getVarcStrValue(VarClientID.NOTIFICATION_TITLE),
			client.getVarcStrValue(VarClientID.NOTIFICATION_MAIN));
		if (name != null)
		{
			reader.observeUnlock(name);
		}
	}

	/**
	 * @return ny data om något har ändrats sedan förra anropet, annars null
	 */
	@Nullable
	public CollectionLogSnapshot onGameTick(@Nullable String profileKey)
	{
		CollectionLogStructure structure = profileKey == null || client.getGameState() != GameState.LOGGED_IN
			? null : catalog.structure();
		if (structure == null)
		{
			if (!dirty || cacheProfileKey != null)
			{
				return null;
			}
			dirty = false;
			return CollectionLogSnapshot.UNKNOWN;
		}

		if (!profileKey.equals(cacheProfileKey))
		{
			cacheProfileKey = profileKey;
			reader.load(CollectionLogCache.fromJson(gson,
				configManager.getConfiguration(GielinorGoalsConfig.GROUP, profileKey, CACHE_KEY)));
			dirty = true;
		}

		boolean otherLog = client.getVarbitValue(VarbitID.COLLECTION_POH_HOST_BOOK_OPEN) != 0;
		if (pageChanged)
		{
			pageChanged = false;
			if (!otherLog)
			{
				readOpenPage(structure);
			}
		}
		if (reader.tick(structure, otherLog))
		{
			configManager.setConfiguration(GielinorGoalsConfig.GROUP, profileKey, CACHE_KEY,
				reader.toCache(System.currentTimeMillis()).toJson(gson));
			dirty = true;
		}

		if (!dirty)
		{
			return null;
		}
		dirty = false;
		return reader.snapshot(structure);
	}

	// Sidan som visas just nu, enligt dess rubrik.
	private void readOpenPage(CollectionLogStructure structure)
	{
		Widget header = client.getWidget(InterfaceID.Collection.HEADER_TEXT);
		Widget title = header == null ? null : header.getChild(0);
		if (title == null || title.getText() == null)
		{
			return;
		}
		// Den egna loggen är öppen och visar räknaren, så här är klientens värde säkert det egna.
		reader.observeCount(client.getVarpValue(VarPlayerID.COLLECTION_COUNT));

		ItemContainer container = client.getItemContainer(InventoryID.COLLECTION_TRANSMIT);
		reader.observePage(structure, Text.removeTags(title.getText()),
			container == null ? new HashSet<>() : contents(container));
	}
}
