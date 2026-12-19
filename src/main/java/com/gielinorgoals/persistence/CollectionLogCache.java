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
package com.gielinorgoals.persistence;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.Nullable;
import lombok.Getter;

/**
 * Det som är läst ur collection loggen för en RS-profil. Loggen går bara att läsa när den är
 * öppen, så innehållet sparas mellan sessioner.
 */
@Getter
public class CollectionLogCache
{
	private long savedAt;
	// Föremål som finns i loggen, med det id som loggen själv använder.
	private LinkedHashSet<Integer> items;
	// Sidor (struct-id) som har lästs; övriga föremål på dem saknas i loggen.
	private LinkedHashSet<Integer> pages;
	// Spelets räknare, eller 0 om den inte är läst.
	private int count;

	// För Gson.
	CollectionLogCache()
	{
	}

	public CollectionLogCache(long savedAt, Set<Integer> items, Set<Integer> pages, int count)
	{
		this.savedAt = savedAt;
		// Sorterat, så att samma innehåll alltid ger samma text.
		this.items = new LinkedHashSet<>(new TreeSet<>(items));
		this.pages = new LinkedHashSet<>(new TreeSet<>(pages));
		this.count = Math.max(0, count);
	}

	public Set<Integer> getItems()
	{
		return Collections.unmodifiableSet(items);
	}

	public Set<Integer> getPages()
	{
		return Collections.unmodifiableSet(pages);
	}

	public String toJson(Gson gson)
	{
		return gson.toJson(this);
	}

	/**
	 * @return null om datan saknas eller inte går att tolka; loggen läses då på nytt när den öppnas
	 */
	@Nullable
	public static CollectionLogCache fromJson(Gson gson, @Nullable String json)
	{
		if (json == null || json.isEmpty())
		{
			return null;
		}
		try
		{
			CollectionLogCache cache = gson.fromJson(json, CollectionLogCache.class);
			if (cache == null || cache.items == null || cache.pages == null
				|| cache.items.contains(null) || cache.pages.contains(null))
			{
				return null;
			}
			return new CollectionLogCache(cache.savedAt, cache.items, cache.pages, cache.count);
		}
		catch (JsonParseException | NumberFormatException e)
		{
			return null;
		}
	}
}
