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

import com.gielinorgoals.template.CollectionLogSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.StructComposition;
import net.runelite.client.callback.ClientThread;

/**
 * Läser collection loggens uppbyggnad ur spelets cache, så att den alltid följer spelet utan
 * nätverksanrop. Verifierat mot clientscripten 2731 (collection_draw_list) och 2732, som ritar
 * listan och en sida: en enum med flikar (struct), där param 682 är flikens namn och 683 en enum
 * med sidor (struct); param 689 är sidans namn och 690 en enum med dess föremål.
 */
@Singleton
@RequiredArgsConstructor(access = AccessLevel.PACKAGE, onConstructor = @__(@Inject))
public class CollectionLogCatalog implements CollectionLogSource
{
	private static final int TABS_ENUM = 2102;
	private static final int PARAM_TAB_NAME = 682;
	private static final int PARAM_TAB_PAGES = 683;
	private static final int PARAM_PAGE_NAME = 689;
	private static final int PARAM_PAGE_ITEMS = 690;
	// Id i sidornas listor → id:t som loggen visar och räknar, t.ex. Unsired.
	private static final int REPLACEMENTS_ENUM = 3721;
	// Loggens id → den kvinnliga varianten av farmer's outfit, som bara är en visningsform.
	private static final int FEMALE_ENUM = 2108;

	private final Client client;
	private final ClientThread clientThread;

	// Byggs bara på klienttråden men läses även på EDT; ändras inte efteråt. Null tills den har
	// gått att läsa.
	private volatile CollectionLogStructure structure;

	/**
	 * Uppbyggnaden, läst en gång. Går den inte att läsa än försöker nästa anrop igen. Klienttråden.
	 */
	@Nullable
	public CollectionLogStructure structure()
	{
		if (structure == null)
		{
			structure = load();
		}
		return structure;
	}

	@Nullable
	@Override
	public CollectionLogStructure structureIfRead()
	{
		return structure;
	}

	/**
	 * Alla föremål i loggen, i loggens ordning; tom lista om loggen inte går att läsa. Levereras på EDT.
	 */
	public void loadItems(Consumer<List<CollectionLogStructure.LogItem>> callback)
	{
		clientThread.invokeLater(() ->
		{
			CollectionLogStructure loaded = structure();
			List<CollectionLogStructure.LogItem> items = loaded == null
				? Collections.emptyList() : new ArrayList<>(loaded.getItems().values());
			SwingUtilities.invokeLater(() -> callback.accept(items));
		});
	}

	@Nullable
	private CollectionLogStructure load()
	{
		EnumComposition tabs = client.getEnum(TABS_ENUM);
		if (tabs == null)
		{
			return null;
		}
		Map<Integer, Integer> replacements = pairs(client.getEnum(REPLACEMENTS_ENUM));
		List<CollectionLogStructure.Page> pages = new ArrayList<>();
		for (int tabId : tabs.getIntVals())
		{
			StructComposition tab = client.getStructComposition(tabId);
			EnumComposition tabPages = tab == null ? null : client.getEnum(tab.getIntValue(PARAM_TAB_PAGES));
			if (tabPages == null)
			{
				continue;
			}
			for (int pageId : tabPages.getIntVals())
			{
				StructComposition page = client.getStructComposition(pageId);
				EnumComposition pageItems = page == null ? null : client.getEnum(page.getIntValue(PARAM_PAGE_ITEMS));
				if (pageItems == null)
				{
					continue;
				}
				List<Integer> itemIds = new ArrayList<>();
				for (int itemId : pageItems.getIntVals())
				{
					itemIds.add(replacements.getOrDefault(itemId, itemId));
				}
				pages.add(new CollectionLogStructure.Page(pageId, tab.getStringValue(PARAM_TAB_NAME),
					page.getStringValue(PARAM_PAGE_NAME), Collections.unmodifiableList(itemIds)));
			}
		}
		if (pages.isEmpty())
		{
			return null;
		}

		Map<Integer, Integer> aliases = new HashMap<>(replacements);
		pairs(client.getEnum(FEMALE_ENUM)).forEach((male, female) -> aliases.put(female, male));
		return new CollectionLogStructure(pages, aliases, id -> client.getItemDefinition(id).getName());
	}

	private static Map<Integer, Integer> pairs(@Nullable EnumComposition composition)
	{
		Map<Integer, Integer> pairs = new HashMap<>();
		if (composition != null)
		{
			int[] keys = composition.getKeys();
			int[] values = composition.getIntVals();
			for (int i = 0; i < keys.length; i++)
			{
				pairs.put(keys[i], values[i]);
			}
		}
		return pairs;
	}
}
