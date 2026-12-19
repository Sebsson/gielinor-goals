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

import com.gielinorgoals.persistence.CollectionLogCache;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * Reglerna för vad som får räknas som läst ur collection loggen, utan beroende av klienten.
 * <p>
 * Ett felaktigt "finns i loggen" är värst, eftersom klara mål inte öppnas igen (D14). Därför:
 * <ul>
 * <li>Någon annans logg visas i samma gränssnitt när man läser den i deras hus. Det som läses
 * väntar några tick, och kastas om en annans logg är öppen under tiden.</li>
 * <li>Bara föremål som finns i loggens uppbyggnad godtas.</li>
 * <li>Ett föremål är "saknas" först när en sida det står på har lästs, annars okänt.</li>
 * </ul>
 * Föremål som en gång lästs tas aldrig bort; det går inte att förlora en plats i loggen.
 */
final class CollectionLogReader
{
	// Tick utan nya uppgifter innan de godtas.
	static final int COMMIT_TICKS = 2;
	// Fler nya föremål än så i "senaste föremål" på en gång är en inläsning, inte nya fynd.
	private static final int MAX_LIVE_LATEST = 3;

	// Godtagna uppgifter för profilen.
	private final Set<Integer> items = new HashSet<>();
	private final Set<Integer> pages = new HashSet<>();
	private int count;

	// Den här sessionen: det som kom in i loggen medan man spelade, till skillnad från det som lästes.
	private final Set<Integer> live = new HashSet<>();
	private boolean countLive;
	private boolean countSeen;
	private boolean unlockSeen;
	private final Map<Integer, Integer> latest = new HashMap<>();
	// Föremålen i "senaste föremål" vid förra läsningen, eller null innan den första.
	@Nullable
	private Set<Integer> latestBaseline;

	// Uppgifter som väntar på att godtas.
	private final Set<Integer> pendingItems = new HashSet<>();
	private final Set<Integer> pendingPages = new HashSet<>();
	private final Map<Integer, Integer> pendingLatest = new HashMap<>();
	private final List<String> pendingUnlocks = new ArrayList<>();
	private int pendingCount;
	private int quietTicks;
	private boolean otherLogOpen;

	/**
	 * Ny inloggning, världsbyte eller nytt konto: glöm allt, så att inget följer med till nästa profil.
	 */
	void reset()
	{
		load(null);
		countSeen = false;
		unlockSeen = false;
		latest.clear();
		latestBaseline = null;
		pendingUnlocks.clear();
		discardPending();
		otherLogOpen = false;
	}

	/**
	 * Byter till en profils sparade uppgifter. Det som väntar behålls men får vänta om från början.
	 */
	void load(@Nullable CollectionLogCache cache)
	{
		items.clear();
		pages.clear();
		count = 0;
		if (cache != null)
		{
			items.addAll(cache.getItems());
			pages.addAll(cache.getPages());
			count = cache.getCount();
		}
		live.clear();
		countLive = false;
		quietTicks = 0;
	}

	CollectionLogCache toCache(long now)
	{
		return new CollectionLogCache(now, items, pages, count);
	}

	void observeItem(int itemId, long quantity)
	{
		// Spelet skickar även föremål man saknar, med antal 0.
		if (quantity > 0 && pendingItems.add(itemId))
		{
			quietTicks = 0;
		}
	}

	/**
	 * En sida som visas, tillsammans med allt som finns i loggens container just nu. Finns där
	 * föremål från en annan sida hör innehållet till den, och sidan räknas inte som läst.
	 */
	void observePage(CollectionLogStructure structure, String pageName, Set<Integer> containerItems)
	{
		CollectionLogStructure.Page page = structure.pageByName(pageName);
		if (page == null || pages.contains(page.getId()))
		{
			return;
		}
		for (int itemId : containerItems)
		{
			if (!page.getItemIds().contains(structure.canonical(itemId)))
			{
				return;
			}
		}
		if (pendingPages.add(page.getId()))
		{
			quietTicks = 0;
		}
	}

	/**
	 * Spelets räknare. 0 betyder att den inte har skickats.
	 */
	void observeCount(int value)
	{
		if (value > 0 && value != pendingCount)
		{
			pendingCount = value;
			quietTicks = 0;
		}
	}

	/**
	 * En plats i listan "senaste föremål".
	 */
	void observeLatest(int slot, int itemId)
	{
		pendingLatest.put(slot, itemId);
		quietTicks = 0;
	}

	/**
	 * Spelet meddelade ett nytt föremål. Gäller alltid den egna loggen.
	 */
	void observeUnlock(String itemName)
	{
		pendingUnlocks.add(itemName);
	}

	/**
	 * @param otherLog om någon annans logg är öppen
	 * @return om något ändrades
	 */
	boolean tick(CollectionLogStructure structure, boolean otherLog)
	{
		boolean changed = false;
		for (String name : pendingUnlocks)
		{
			unlockSeen = true;
			// -1 om namnet delas av flera föremål: då vet man inte vilket det var, och målet väntar på
			// en annan källa.
			changed |= addLive(structure.itemByName(name));
		}
		pendingUnlocks.clear();

		if (otherLog || otherLogOpen)
		{
			// Även ticket efter att den stängts, så att sena uppgifter inte räknas.
			otherLogOpen = otherLog;
			discardPending();
			return changed;
		}
		if (!hasPending() || ++quietTicks < COMMIT_TICKS)
		{
			return changed;
		}
		changed |= commitLatest(structure);
		for (int itemId : pendingItems)
		{
			changed |= add(structure.canonical(itemId));
		}
		changed |= pages.addAll(pendingPages);
		changed |= commitCount();
		discardPending();
		return changed;
	}

	private boolean hasPending()
	{
		return !pendingItems.isEmpty() || !pendingPages.isEmpty() || !pendingLatest.isEmpty() || pendingCount > 0;
	}

	private void discardPending()
	{
		pendingItems.clear();
		pendingPages.clear();
		pendingLatest.clear();
		pendingCount = 0;
		quietTicks = 0;
	}

	private boolean commitCount()
	{
		if (pendingCount == 0)
		{
			return false;
		}
		// Det första värdet i en session kan gälla sådant som hände tidigare, t.ex. på mobilen.
		boolean nowLive = countSeen || unlockSeen;
		countSeen = true;
		if (pendingCount == count)
		{
			return false;
		}
		count = pendingCount;
		countLive = nowLive;
		return true;
	}

	private boolean commitLatest(CollectionLogStructure structure)
	{
		if (pendingLatest.isEmpty())
		{
			return false;
		}
		latest.putAll(pendingLatest);
		Set<Integer> current = new HashSet<>();
		for (int itemId : latest.values())
		{
			int canonical = structure.canonical(itemId);
			if (canonical > 0)
			{
				current.add(canonical);
			}
		}
		if (current.isEmpty())
		{
			// Nollställda värden vid inloggning säger inget om vad som fanns innan.
			return false;
		}
		Set<Integer> added = new HashSet<>(current);
		if (latestBaseline != null)
		{
			added.removeAll(latestBaseline);
		}
		boolean isLive = latestBaseline != null && added.size() <= MAX_LIVE_LATEST;
		latestBaseline = current;
		boolean changed = false;
		for (int itemId : added)
		{
			changed |= isLive ? addLive(itemId) : add(itemId);
		}
		return changed;
	}

	private boolean add(int canonicalId)
	{
		return canonicalId > 0 && items.add(canonicalId);
	}

	private boolean addLive(int canonicalId)
	{
		// Redan känt betyder oftast att en annan källa hann före med samma föremål.
		if (!add(canonicalId))
		{
			return false;
		}
		unlockSeen = true;
		live.add(canonicalId);
		return true;
	}

	/**
	 * Ögonblicksbild för kraven. Andra id:n för samma föremål får samma svar som loggens eget.
	 */
	CollectionLogSnapshot snapshot(CollectionLogStructure structure)
	{
		// Har man läst lika många föremål som spelet räknar till finns resten inte i loggen.
		boolean complete = count > 0 && items.size() >= count;
		Map<Integer, Boolean> logged = new HashMap<>();
		for (CollectionLogStructure.LogItem item : structure.getItems().values())
		{
			if (items.contains(item.getId()))
			{
				logged.put(item.getId(), true);
			}
			else if (complete || item.getPages().stream().anyMatch(page -> pages.contains(page.getId())))
			{
				logged.put(item.getId(), false);
			}
		}
		Set<Integer> liveIds = new HashSet<>(live);
		structure.getAliases().forEach((alias, id) ->
		{
			if (logged.containsKey(id))
			{
				logged.put(alias, logged.get(id));
			}
			if (live.contains(id))
			{
				liveIds.add(alias);
			}
		});
		return new CollectionLogSnapshot(logged, liveIds, count > 0 ? count : -1, countLive);
	}
}
