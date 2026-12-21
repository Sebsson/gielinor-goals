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

import com.gielinorgoals.model.CollectionLogItemRequirement;
import com.gielinorgoals.model.CombatAchievementTier;
import com.gielinorgoals.model.DiaryArea;
import com.gielinorgoals.model.DiaryRequirement;
import com.gielinorgoals.model.DiaryTier;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalTree;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.model.Milestone;
import com.gielinorgoals.model.QuestRequirement;
import com.gielinorgoals.model.Requirement;
import com.gielinorgoals.model.SkillRequirement;
import com.gielinorgoals.template.TemplateKeys;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.runelite.api.Skill;

/**
 * Parar ihop milstolpar och klara mål och delar upp dem per dag, nyast först. Ren logik utan Swing.
 *
 * <p>Samma sak berättas en gång, oavsett dag: har både en milstolpe och ett eller flera mål samma nyckel
 * vinner den med säkrast tid.
 */
public final class JournalDays
{
	static final int MAX_NAME_LENGTH = 80;

	/**
	 * Uppslag som inte finns i målen eller milstolparna.
	 */
	public interface Names
	{
		@Nullable
		String quest(int questId);

		/**
		 * @return loggens eget id för föremålet, eller -1 om det inte finns i loggen eller inte är känt
		 */
		int logItem(int itemId);
	}

	// Säkrast tid först. Spelets egen händelse går före en bock på målet.
	private static final Comparator<JournalEvent> BEST_FIRST = Comparator.comparing(JournalEvent::getTiming)
		.thenComparing(event -> !event.isMilestone())
		.thenComparingLong(JournalEvent::getTime);

	private static final Comparator<JournalEvent> IN_ORDER = Comparator.comparingLong(JournalEvent::getTime)
		.thenComparing(JournalEvent::getKey);

	private JournalDays()
	{
	}

	/**
	 * @return dagarna med den nyaste först; det som saknar datum ligger sist
	 */
	public static List<JournalDay> build(GoalTree tree, List<Milestone> milestones, Names names, ZoneId zone)
	{
		Map<String, JournalEvent> events = new HashMap<>();
		for (Milestone milestone : milestones)
		{
			JournalEvent event = fromMilestone(milestone, names);
			if (event != null)
			{
				events.merge(event.getKey(), event, JournalDays::best);
			}
		}

		List<Goal> itemGoals = new ArrayList<>();
		for (Goal goal : tree.flatten())
		{
			if (!goal.isCompleted())
			{
				continue;
			}
			if (goal.getRequirement() instanceof ItemRequirement)
			{
				itemGoals.add(goal);
				continue;
			}
			JournalEvent event = fromGoal(goal, names);
			events.merge(event.getKey(), event, JournalDays::best);
		}
		for (Goal goal : itemGoals)
		{
			JournalEvent event = fromGoal(goal, names);
			if (!isLoggedSameDay(goal, events, names, zone))
			{
				events.merge(event.getKey(), event, JournalDays::best);
			}
		}

		Map<LocalDate, List<JournalEvent>> byDay = new TreeMap<>(Comparator.reverseOrder());
		List<JournalEvent> undated = new ArrayList<>();
		for (JournalEvent event : events.values())
		{
			(event.getTiming() == JournalEvent.Timing.UNDATED ? undated
				: byDay.computeIfAbsent(dateOf(event.getTime(), zone), date -> new ArrayList<>())).add(event);
		}
		List<JournalDay> days = new ArrayList<>();
		byDay.forEach((date, dayEvents) -> days.add(day(date, dayEvents)));
		if (!undated.isEmpty())
		{
			days.add(day(null, undated));
		}
		return days;
	}

	private static JournalDay day(@Nullable LocalDate date, List<JournalEvent> events)
	{
		events.sort(IN_ORDER);
		return new JournalDay(date, events);
	}

	private static JournalEvent best(JournalEvent first, JournalEvent second)
	{
		return BEST_FIRST.compare(second, first) < 0 ? second : first;
	}

	private static LocalDate dateOf(long time, ZoneId zone)
	{
		return Instant.ofEpochMilli(time).atZone(zone).toLocalDate();
	}

	/**
	 * Ett nytt loggföremål och ett mål att ha just det föremålet är samma händelse om det var samma dag.
	 * Annars kan det ha skaffats igen.
	 */
	private static boolean isLoggedSameDay(Goal goal, Map<String, JournalEvent> events, Names names, ZoneId zone)
	{
		ItemRequirement item = (ItemRequirement) goal.getRequirement();
		if (item.getQuantity() != 1 || goal.getCompletedAt() == null)
		{
			return false;
		}
		JournalEvent logged = events.get(Milestone.collectionLogKey(canonical(item.getItemId(), names)));
		return logged != null && logged.getTiming() != JournalEvent.Timing.UNDATED
			&& dateOf(logged.getTime(), zone).equals(dateOf(goal.getCompletedAt(), zone));
	}

	private static int canonical(int itemId, Names names)
	{
		int logItem = names.logItem(itemId);
		return logItem > 0 ? logItem : itemId;
	}

	// null för en nyckel som den här versionen av RuneLite inte kan sätta namn på.
	@Nullable
	private static JournalEvent fromMilestone(Milestone milestone, Names names)
	{
		String[] parts = milestone.getKey().split(":");
		JournalEvent.Timing timing = milestone.isDiscovered() ? JournalEvent.Timing.AWAY : JournalEvent.Timing.EXACT;
		JournalEvent.Kind kind;
		String name;
		Skill skill = null;
		int level = 0;
		try
		{
			switch (parts[0])
			{
				case "quest":
					kind = JournalEvent.Kind.QUEST;
					name = names.quest(Integer.parseInt(parts[1]));
					break;
				case "diary":
					kind = JournalEvent.Kind.DIARY;
					name = diaryName(DiaryArea.valueOf(parts[1]), DiaryTier.valueOf(parts[2]));
					break;
				case "catier":
					kind = JournalEvent.Kind.COMBAT_TIER;
					name = "the " + CombatAchievementTier.valueOf(parts[1]).getDisplayName() + " tier";
					break;
				case "skill":
					kind = JournalEvent.Kind.LEVEL;
					skill = Skill.valueOf(parts[1]);
					level = Integer.parseInt(parts[2]);
					name = levelName(skill, level);
					break;
				case "clog":
					kind = JournalEvent.Kind.LOG_ITEM;
					name = milestone.getName();
					break;
				default:
					return null;
			}
		}
		catch (IllegalArgumentException e)
		{
			return null;
		}
		return name == null ? null
			: new JournalEvent(milestone.getKey(), kind, timing, milestone.getTime(), true, clean(name), skill, level);
	}

	private static JournalEvent fromGoal(Goal goal, Names names)
	{
		Requirement requirement = goal.getRequirement();
		String key = TemplateKeys.of(requirement);
		JournalEvent.Kind kind = JournalEvent.Kind.GOAL;
		String name = goal.getDisplayTitle();
		Skill skill = null;
		int level = 0;
		if (requirement instanceof QuestRequirement)
		{
			QuestRequirement quest = (QuestRequirement) requirement;
			String questName = names.quest(quest.getQuestId());
			kind = JournalEvent.Kind.QUEST;
			name = questName != null ? questName : quest.getQuestName() != null ? quest.getQuestName() : name;
		}
		else if (requirement instanceof DiaryRequirement)
		{
			DiaryRequirement diary = (DiaryRequirement) requirement;
			kind = JournalEvent.Kind.DIARY;
			name = diaryName(diary.getArea(), diary.getTier());
		}
		else if (requirement instanceof SkillRequirement
			&& ((SkillRequirement) requirement).getMode() == SkillRequirement.Mode.LEVEL)
		{
			SkillRequirement target = (SkillRequirement) requirement;
			kind = JournalEvent.Kind.LEVEL;
			skill = target.getSkill();
			level = (int) target.getTarget();
			name = levelName(skill, level);
		}
		else if (requirement instanceof CollectionLogItemRequirement)
		{
			CollectionLogItemRequirement item = (CollectionLogItemRequirement) requirement;
			key = Milestone.collectionLogKey(canonical(item.getItemId(), names));
			kind = JournalEvent.Kind.LOG_ITEM;
			name = item.getItemName() != null ? item.getItemName() : name;
		}

		Long completedAt = goal.getCompletedAt();
		JournalEvent.Timing timing = completedAt == null ? JournalEvent.Timing.UNDATED
			: goal.isCompletedAtApprox() ? JournalEvent.Timing.FOUND : JournalEvent.Timing.EXACT;
		return new JournalEvent(key != null ? key : "goal:" + goal.getId(), kind, timing,
			completedAt == null ? 0 : completedAt, false, clean(name), skill, level);
	}

	private static String diaryName(DiaryArea area, DiaryTier tier)
	{
		return "the " + tier.getDisplayName().toLowerCase(Locale.ENGLISH) + " " + area.getDisplayName() + " diary";
	}

	private static String levelName(Skill skill, int level)
	{
		return "level " + level + " in " + skill.getName();
	}

	/**
	 * Titlar kan komma från importerade templates: en rad, utan osynliga tecken och inte hur lång som helst.
	 */
	static String clean(String text)
	{
		String line = text.replaceAll("\\s+", " ").replaceAll("[\\p{Cntrl}\\p{Cf}]", "").trim();
		if (line.isEmpty())
		{
			return "Untitled";
		}
		return line.codePointCount(0, line.length()) <= MAX_NAME_LENGTH ? line
			: line.substring(0, line.offsetByCodePoints(0, MAX_NAME_LENGTH - 1)).trim() + "\u2026";
	}
}
