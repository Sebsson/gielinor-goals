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

import com.gielinorgoals.model.KnownProgress;
import com.gielinorgoals.model.Milestone;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import lombok.Getter;
import net.runelite.api.Experience;
import net.runelite.api.Skill;

/**
 * En profils äventyrsdagbok: milstolparna och det senast kända läget. De sparas tillsammans, så att det
 * ena aldrig kommer före det andra. Har en egen version, skild från målfilens.
 */
public class Journal
{
	/** Höjs vid varje ändring av formatet, även ett nytt valfritt fält (D13). */
	static final int CURRENT_VERSION = 1;
	// Varje sak sparas en gång, så taket nås inte av ett vanligt konto (cirka 2 200 milstolpar).
	static final int MAX_EVENTS = 3000;

	public enum Status
	{
		OK,
		// Något gick inte att läsa. Läsbara milstolpar finns kvar, men det kända läget är tomt.
		CORRUPT,
		// Sparad av en nyare version av pluginet och får inte skrivas över.
		NEWER_VERSION
	}

	// Formatet i JSON. Korta namn för milstolparna, som kan bli många.
	private static class EventJson
	{
		String k;
		long t;
		Boolean d;
		String n;
	}

	private static class FlagsJson
	{
		List<Integer> open;
		List<Integer> done;

		static FlagsJson of(KnownProgress.Flags flags)
		{
			FlagsJson json = new FlagsJson();
			json.open = new ArrayList<>(flags.getOpen());
			json.done = new ArrayList<>(flags.getDone());
			return json;
		}

		KnownProgress.Flags toFlags()
		{
			if (open == null || done == null || open.contains(null) || done.contains(null))
			{
				throw new JsonParseException("Invalid flags");
			}
			return new KnownProgress.Flags(open, done);
		}
	}

	private static class KnownJson
	{
		FlagsJson quests;
		FlagsJson diaries;
		FlagsJson combatTiers;
		Map<String, Integer> levels;
		List<Integer> missingLogItems;
		int lowStatLogins;
		long lastLowStatLogin;

		static KnownJson of(KnownProgress known)
		{
			KnownJson json = new KnownJson();
			json.quests = FlagsJson.of(known.getQuests());
			json.diaries = FlagsJson.of(known.getDiaries());
			json.combatTiers = FlagsJson.of(known.getCombatTiers());
			json.levels = new TreeMap<>();
			known.getLevels().forEach((skill, level) -> json.levels.put(skill.name(), level));
			json.missingLogItems = new ArrayList<>(known.getMissingLogItems());
			json.lowStatLogins = known.getLowStatLogins();
			json.lastLowStatLogin = known.getLastLowStatLogin();
			return json;
		}

		KnownProgress toKnown()
		{
			if (quests == null || diaries == null || combatTiers == null || levels == null
				|| missingLogItems == null || missingLogItems.contains(null))
			{
				throw new JsonParseException("Incomplete known progress");
			}
			Map<Skill, Integer> bySkill = new EnumMap<>(Skill.class);
			levels.forEach((name, level) ->
			{
				if (level == null || level < 1 || level > Experience.MAX_REAL_LEVEL)
				{
					throw new JsonParseException("Invalid level");
				}
				for (Skill skill : Skill.values())
				{
					// En skill som den här RuneLite-versionen inte känner till är okänd, inte ett fel.
					if (skill.name().equals(name))
					{
						bySkill.put(skill, level);
					}
				}
			});
			KnownProgress known = new KnownProgress(quests.toFlags(), diaries.toFlags(), combatTiers.toFlags(),
				bySkill, missingLogItems);
			known.setLowStatLogins(lowStatLogins);
			known.setLastLowStatLogin(lastLowStatLogin);
			return known;
		}
	}

	private static class JournalJson
	{
		int version = CURRENT_VERSION;
		List<EventJson> events = new ArrayList<>();
		KnownJson known;
	}

	@Getter
	private final Status status;
	@Getter
	private final KnownProgress known;
	// Per nyckel, i den ordning de lades till.
	private final Map<String, Milestone> milestones = new LinkedHashMap<>();

	Journal(Status status, List<Milestone> milestones, KnownProgress known)
	{
		this.status = status;
		this.known = known;
		milestones.forEach(this::add);
	}

	public static Journal empty()
	{
		return new Journal(Status.OK, Collections.emptyList(), new KnownProgress());
	}

	public List<Milestone> getMilestones()
	{
		return Collections.unmodifiableList(new ArrayList<>(milestones.values()));
	}

	/**
	 * Varje sak berättas en gång, så en milstolpe som redan finns läggs inte till igen.
	 *
	 * @return om den var ny
	 */
	public final boolean add(Milestone milestone)
	{
		if (milestones.putIfAbsent(milestone.getKey(), milestone) != null)
		{
			return false;
		}
		Iterator<Milestone> oldest = milestones.values().iterator();
		while (milestones.size() > MAX_EVENTS)
		{
			oldest.next();
			oldest.remove();
		}
		return true;
	}

	/**
	 * Tar bort milstolpar som visat sig vara fel.
	 *
	 * @return om något togs bort
	 */
	public boolean removeIf(Predicate<Milestone> wrong)
	{
		return milestones.values().removeIf(wrong);
	}

	String toJson(Gson gson)
	{
		JournalJson json = new JournalJson();
		for (Milestone milestone : milestones.values())
		{
			EventJson event = new EventJson();
			event.k = milestone.getKey();
			event.t = milestone.getTime();
			event.d = milestone.isDiscovered() ? true : null;
			event.n = milestone.getName();
			json.events.add(event);
		}
		json.known = KnownJson.of(known);
		return gson.toJson(json);
	}

	static Journal fromJson(Gson gson, @Nullable String text)
	{
		if (text == null || text.isEmpty())
		{
			return empty();
		}

		JsonObject root;
		int version;
		try
		{
			root = gson.fromJson(text, JsonObject.class);
			version = root == null ? 0 : root.get("version").getAsInt();
		}
		catch (RuntimeException e)
		{
			// Gson kastar olika undantag beroende på vad som är fel i texten.
			return new Journal(Status.CORRUPT, Collections.emptyList(), new KnownProgress());
		}
		if (version > CURRENT_VERSION)
		{
			return new Journal(Status.NEWER_VERSION, Collections.emptyList(), new KnownProgress());
		}

		boolean corrupt = version < 1;
		List<Milestone> milestones = new ArrayList<>();
		JsonElement events = root == null ? null : root.get("events");
		if (events == null || !events.isJsonArray())
		{
			corrupt = true;
		}
		else
		{
			Set<String> keys = new HashSet<>();
			for (JsonElement element : events.getAsJsonArray())
			{
				Milestone milestone = readEvent(gson, element);
				if (milestone == null || !keys.add(milestone.getKey()))
				{
					corrupt = true;
					continue;
				}
				milestones.add(milestone);
			}
		}

		KnownProgress known = null;
		try
		{
			KnownJson json = root == null ? null : gson.fromJson(root.get("known"), KnownJson.class);
			known = json == null ? null : json.toKnown();
		}
		catch (RuntimeException e)
		{
			// Räknas som trasig nedan.
		}
		if (corrupt || known == null)
		{
			// Ett läge ur en trasig fil går inte att lita på; nästa läsning sätter ett nytt.
			return new Journal(Status.CORRUPT, milestones, new KnownProgress());
		}
		return new Journal(Status.OK, milestones, known);
	}

	@Nullable
	private static Milestone readEvent(Gson gson, JsonElement element)
	{
		try
		{
			EventJson event = gson.fromJson(element, EventJson.class);
			if (event == null)
			{
				return null;
			}
			Milestone milestone = new Milestone(event.k, event.t, Boolean.TRUE.equals(event.d), event.n);
			return milestone.isValid() ? milestone : null;
		}
		catch (RuntimeException e)
		{
			return null;
		}
	}
}
