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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * Collection loggens uppbyggnad: flikar, sidor och föremål. Ändras inte efter att den skapats.
 * Samma föremål kan finnas på flera sidor. Några föremål har fler id:n än det loggen visar;
 * de räknas om till loggens eget id med {@link #canonical}.
 */
public final class CollectionLogStructure
{
	@Value
	public static class Page
	{
		// Sidans struct-id, som är stabilt även om sidorna byter ordning.
		int id;
		String tab;
		String name;
		List<Integer> itemIds;
	}

	@Value
	public static class LogItem
	{
		int id;
		String name;
		// Sidorna föremålet finns på, i loggens ordning.
		List<Page> pages;

		// Sidans namn skiljer föremål med samma namn åt.
		@Override
		public String toString()
		{
			return pages.isEmpty() ? name : name + " (" + pages.get(0).getName() + ")";
		}
	}

	private final List<Page> pages;
	private final Map<Integer, LogItem> items;
	private final Map<Integer, Integer> aliases;
	private final Map<String, Page> pagesByName = new HashMap<>();
	private final Map<String, Integer> itemsByName = new HashMap<>();

	/**
	 * @param pages   sidorna med loggens egna item-id:n
	 * @param aliases andra id:n → loggens id
	 * @param names   föremålets namn
	 */
	public CollectionLogStructure(List<Page> pages, Map<Integer, Integer> aliases, IntFunction<String> names)
	{
		this.pages = Collections.unmodifiableList(new ArrayList<>(pages));
		Map<Integer, List<Page>> pagesByItem = new LinkedHashMap<>();
		Set<String> ambiguousPages = new HashSet<>();
		for (Page page : pages)
		{
			if (pagesByName.put(page.getName(), page) != null)
			{
				ambiguousPages.add(page.getName());
			}
			for (int id : new HashSet<>(page.getItemIds()))
			{
				pagesByItem.computeIfAbsent(id, key -> new ArrayList<>()).add(page);
			}
		}
		pagesByName.keySet().removeAll(ambiguousPages);

		Map<Integer, LogItem> byId = new LinkedHashMap<>();
		for (Page page : pages)
		{
			for (int id : page.getItemIds())
			{
				byId.computeIfAbsent(id, key ->
					new LogItem(key, names.apply(key), Collections.unmodifiableList(pagesByItem.get(key))));
			}
		}
		items = Collections.unmodifiableMap(byId);

		Map<Integer, Integer> known = new HashMap<>();
		aliases.forEach((from, to) ->
		{
			// Ett id som loggen själv visar är aldrig ett alias.
			if (items.containsKey(to) && !items.containsKey(from))
			{
				known.put(from, to);
			}
		});
		this.aliases = Collections.unmodifiableMap(known);

		Set<String> ambiguousItems = new HashSet<>();
		items.values().forEach(item -> addName(item.getName(), item.getId(), ambiguousItems));
		this.aliases.forEach((from, to) -> addName(names.apply(from), to, ambiguousItems));
		itemsByName.keySet().removeAll(ambiguousItems);
	}

	private void addName(@Nullable String name, int itemId, Set<String> ambiguous)
	{
		if (name == null)
		{
			return;
		}
		Integer previous = itemsByName.put(nameKey(name), itemId);
		if (previous != null && previous != itemId)
		{
			ambiguous.add(nameKey(name));
		}
	}

	private static String nameKey(String name)
	{
		return name.trim().toLowerCase(Locale.ROOT);
	}

	public List<Page> getPages()
	{
		return pages;
	}

	/**
	 * Alla föremål per id, i loggens ordning.
	 */
	public Map<Integer, LogItem> getItems()
	{
		return items;
	}

	Map<Integer, Integer> getAliases()
	{
		return aliases;
	}

	/**
	 * @return loggens id för föremålet, eller -1 om det inte finns i loggen
	 */
	public int canonical(int itemId)
	{
		return items.containsKey(itemId) ? itemId : aliases.getOrDefault(itemId, -1);
	}

	/**
	 * @return loggens id, eller -1 om namnet är okänt eller delas av flera föremål
	 */
	int itemByName(String name)
	{
		return itemsByName.getOrDefault(nameKey(name), -1);
	}

	@Nullable
	Page pageByName(String name)
	{
		return pagesByName.get(name.trim());
	}
}
