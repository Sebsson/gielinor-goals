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
package com.gielinorgoals.journal;

import com.gielinorgoals.journal.JournalEvent.Kind;
import com.gielinorgoals.journal.JournalEvent.Timing;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.Skill;

/**
 * Skriver en dag som ett kort stycke i jagform ur färdiga meningsmallar.
 *
 * <p>Vilken variant som används beror bara på datumet och meningens första händelse. Samma dag ger
 * alltså alltid samma text, och en ny händelse ändrar inte de andra meningarnas ordval.
 */
public final class JournalWriter
{
	static final String UNDATED_TITLE = "Before this journal";

	// Fler namn än så räknas i stället upp som "and 4 more".
	private static final int MAX_NAMES = 3;
	// Fler händelser än så sammanfattas med antal när de upptäckts i efterhand.
	private static final int MAX_AWAY_NAMES = 6;
	private static final int BUSY_DAY = 6;
	private static final int GOOD_DAY = 3;

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

	private static final String[] MEMORABLE = {"A day to remember.", "I will not forget this day."};
	private static final String[] BUSY = {"A day of hard work.", "What a day.", "I hardly sat down today."};
	private static final String[] GOOD = {"A good day.", "Today went well.", "I kept busy today."};
	private static final String[] QUIET = {"A quiet day, but not a wasted one.", "A short entry today.",
		"Not much to write about today, but it still counts."};
	private static final String[] DEEDS = {"I %s.", "I %s at last.", "I finally %s."};
	private static final String[] LEVELS = {"I reached %s.", "My training paid off: I reached %s.",
		"All that training got me to %s."};
	private static final String[] LOG = {"Before the day was over I had added %s to my collection log.",
		"I added %s to my collection log.", "My collection log grew by %s."};
	private static final String[] GOALS = {"I could%s cross %s off my list.", "I%s ticked %s off my list."};
	private static final String[] AWAY = {"While I was away from these pages, I %s.",
		"These pages missed some of it, but at some point I %s."};
	private static final String[] FOUND = {
		"Going through my records, I found that %s %s already behind me, though I can't say since when.",
		"I also noticed that %s %s already behind me, though I can't say since when."};

	private JournalWriter()
	{
	}

	public static String title(JournalDay day)
	{
		return day.getDate() == null ? UNDATED_TITLE : day.getDate().format(DATE);
	}

	public static String write(JournalDay day)
	{
		if (day.getDate() == null)
		{
			return "Some deeds are older than these pages: " + names(sentenceNames(day.getEvents()), "deed") + ".";
		}

		LocalDate date = day.getDate();
		Map<Kind, List<JournalEvent>> today = byKind(day, Timing.EXACT);
		Map<Kind, List<JournalEvent>> away = byKind(day, Timing.AWAY);
		List<JournalEvent> found = byKind(day, Timing.FOUND).values().stream().flatMap(List::stream)
			.collect(Collectors.toList());

		List<String> sentences = new ArrayList<>();
		if (!today.isEmpty())
		{
			sentences.add(opening(date, today));
			List<JournalEvent> deeds = new ArrayList<>();
			List.of(Kind.QUEST, Kind.DIARY, Kind.COMBAT_TIER)
				.forEach(kind -> deeds.addAll(today.getOrDefault(kind, List.of())));
			if (!deeds.isEmpty())
			{
				sentences.add(String.format(pick(DEEDS, date, "deeds", deeds), phrases(byKind(deeds), false)));
			}
			List<JournalEvent> levels = today.get(Kind.LEVEL);
			if (levels != null)
			{
				sentences.add(String.format(pick(LEVELS, date, "levels", levels), levelNames(levels)));
			}
			List<JournalEvent> items = today.get(Kind.LOG_ITEM);
			if (items != null)
			{
				sentences.add(String.format(pick(LOG, date, "log", items), itemNames(items)));
			}
			List<JournalEvent> goals = today.get(Kind.GOAL);
			if (goals != null)
			{
				sentences.add(String.format(pick(GOALS, date, "goals", goals), sentences.size() > 1 ? " also" : "",
					names(sentenceNames(goals), "goal")));
			}
		}
		if (!away.isEmpty())
		{
			List<JournalEvent> all = away.values().stream().flatMap(List::stream).collect(Collectors.toList());
			sentences.add(String.format(pick(AWAY, date, "away", all), phrases(away, all.size() > MAX_AWAY_NAMES)));
		}
		if (!found.isEmpty())
		{
			if (sentences.isEmpty())
			{
				sentences.add("No new deeds today.");
			}
			// "also" kräver något före.
			String template = today.isEmpty() && away.isEmpty() ? FOUND[0] : pick(FOUND, date, "found", found);
			sentences.add(String.format(template, names(sentenceNames(found), "goal"),
				found.size() == 1 ? "was" : "were"));
		}
		return String.join(" ", sentences);
	}

	/**
	 * Allt som hände, en rad per händelse i tidsordning.
	 */
	public static List<String> list(JournalDay day, ZoneId zone)
	{
		List<String> lines = new ArrayList<>();
		for (JournalEvent event : day.getEvents())
		{
			String when;
			switch (event.getTiming())
			{
				case EXACT:
					when = Instant.ofEpochMilli(event.getTime()).atZone(zone).format(TIME);
					break;
				case AWAY:
					when = "While away";
					break;
				case FOUND:
					when = "Already done";
					break;
				default:
					when = "No date";
			}
			lines.add(when + " - " + listName(event));
		}
		return lines;
	}

	private static String listName(JournalEvent event)
	{
		switch (event.getKind())
		{
			case QUEST:
				return "Finished " + event.getName();
			case DIARY:
				return "Completed " + event.getName();
			case COMBAT_TIER:
				return "Reached " + event.getName() + " of the combat achievements";
			case LEVEL:
				return "Reached " + event.getName();
			case LOG_ITEM:
				return "Collection log: " + event.getName();
			default:
				return "Goal: " + event.getName();
		}
	}

	private static Map<Kind, List<JournalEvent>> byKind(JournalDay day, Timing timing)
	{
		return byKind(day.getEvents().stream().filter(event -> event.getTiming() == timing)
			.collect(Collectors.toList()));
	}

	// Flera nivåer i samma skill blir den högsta.
	private static Map<Kind, List<JournalEvent>> byKind(List<JournalEvent> events)
	{
		Map<Skill, Integer> highest = new LinkedHashMap<>();
		events.stream().filter(event -> event.getKind() == Kind.LEVEL)
			.forEach(event -> highest.merge(event.getSkill(), event.getLevel(), Math::max));
		Map<Kind, List<JournalEvent>> byKind = new LinkedHashMap<>();
		for (Kind kind : Kind.values())
		{
			List<JournalEvent> ofKind = events.stream().filter(event -> event.getKind() == kind
				&& (kind != Kind.LEVEL || highest.get(event.getSkill()) == event.getLevel()))
				.collect(Collectors.toList());
			if (!ofKind.isEmpty())
			{
				byKind.put(kind, ofKind);
			}
		}
		return byKind;
	}

	private static String opening(LocalDate date, Map<Kind, List<JournalEvent>> today)
	{
		List<JournalEvent> all = today.values().stream().flatMap(List::stream).collect(Collectors.toList());
		String[] templates = all.stream().anyMatch(event -> event.getLevel() >= Experience.MAX_REAL_LEVEL) ? MEMORABLE
			: all.size() >= BUSY_DAY ? BUSY : all.size() >= GOOD_DAY ? GOOD : QUIET;
		return templates[index(date + "|opening", templates.length)];
	}

	private static String pick(String[] templates, LocalDate date, String slot, List<JournalEvent> events)
	{
		JournalEvent first = events.stream().min(Comparator.comparingLong(JournalEvent::getTime)
			.thenComparing(JournalEvent::getKey)).get();
		return templates[index(date + "|" + slot + "|" + first.getKey(), templates.length)];
	}

	// String.hashCode är definierad i Javas specifikation och ger samma värde på alla datorer.
	private static int index(String seed, int count)
	{
		int hash = seed.hashCode();
		hash ^= hash >>> 16;
		hash *= 0x9E3779B1;
		return Math.floorMod(hash ^ (hash >>> 15), count);
	}

	/**
	 * "finished A and B, completed the hard Varrock diary and reached level 70 in Cooking".
	 *
	 * @param counts skriv antal i stället för namn
	 */
	private static String phrases(Map<Kind, List<JournalEvent>> byKind, boolean counts)
	{
		List<String> phrases = new ArrayList<>();
		byKind.forEach((kind, events) ->
		{
			int size = events.size();
			boolean count = counts && size > 1;
			switch (kind)
			{
				case QUEST:
					phrases.add("finished " + (count ? size + " quests" : names(sentenceNames(events), "quest")));
					break;
				case DIARY:
					phrases.add("completed " + (count ? size + " diaries" : names(sentenceNames(events), "diary")));
					break;
				case COMBAT_TIER:
					phrases.add("reached " + (count ? size + " tiers" : names(sentenceNames(events), "tier"))
						+ " of the combat achievements");
					break;
				case LEVEL:
					phrases.add("reached " + (count ? "new levels in " + size + " skills" : levelNames(events)));
					break;
				case LOG_ITEM:
					phrases.add("added " + (count ? size + " items" : itemNames(events)) + " to my collection log");
					break;
				default:
					// Mål är aldrig AWAY, och dagens mål har en egen mening.
			}
		});
		if (phrases.size() == 1)
		{
			return phrases.get(0);
		}
		if (phrases.size() == 2 && !phrases.get(0).contains(" and "))
		{
			return phrases.get(0) + " and " + phrases.get(1);
		}
		// Kommat före "and" behövs eftersom fraserna själva kan innehålla uppräkningar.
		return String.join(", ", phrases.subList(0, phrases.size() - 1)) + ", and "
			+ phrases.get(phrases.size() - 1);
	}

	private static String levelNames(List<JournalEvent> levels)
	{
		List<JournalEvent> highestFirst = new ArrayList<>(levels);
		highestFirst.sort(Comparator.comparingInt(JournalEvent::getLevel).reversed());
		return names(sentenceNames(highestFirst), "level");
	}

	private static String itemNames(List<JournalEvent> items)
	{
		return names(map(items, event -> withArticle(event.getName())), "item");
	}

	// Så som de står i en uppräkning: användarens egna titlar inom citattecken.
	private static List<String> sentenceNames(List<JournalEvent> events)
	{
		return map(events, event -> event.getKind() == Kind.GOAL ? "\"" + event.getName() + "\"" : event.getName());
	}

	private static List<String> map(List<JournalEvent> events, Function<JournalEvent, String> name)
	{
		return events.stream().map(name).collect(Collectors.toList());
	}

	/**
	 * "A", "A and B", "A, B and C" eller "A, B, C and 4 more quests".
	 */
	private static String names(List<String> names, String noun)
	{
		if (names.size() == 1)
		{
			return names.get(0);
		}
		if (names.size() <= MAX_NAMES)
		{
			return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
		}
		int more = names.size() - MAX_NAMES;
		String plural = noun.endsWith("y") ? noun.substring(0, noun.length() - 1) + "ies" : noun + "s";
		return String.join(", ", names.subList(0, MAX_NAMES)) + " and " + more + " more " + (more == 1 ? noun : plural);
	}

	/**
	 * "a Tanzanite fang", "an Abyssal whip", men "Bandos boots" och "3rd age bow" utan artikel.
	 */
	static String withArticle(String item)
	{
		// Parentesen hör inte till ordet: "Granite boots (or)".
		String noun = item.replaceAll("\\s*\\([^)]*\\)$", "").toLowerCase(Locale.ENGLISH);
		if (noun.isEmpty() || !Character.isLetter(noun.charAt(0)) || noun.startsWith("the ")
			|| noun.endsWith("s") && !noun.endsWith("ss"))
		{
			return item;
		}
		boolean vowel = "aeiou".indexOf(noun.charAt(0)) >= 0 && !noun.startsWith("uni");
		return (vowel ? "an " : "a ") + item;
	}
}
