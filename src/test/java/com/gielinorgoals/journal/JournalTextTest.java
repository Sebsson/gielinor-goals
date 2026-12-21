package com.gielinorgoals.journal;

import com.gielinorgoals.model.CollectionLogItemRequirement;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class JournalTextTest
{
	private static final ZoneId ZONE = ZoneId.of("Europe/Stockholm");
	private static final LocalDate DAY = LocalDate.of(2026, 12, 14);
	private static final int FANG = 12922;
	// Samma föremål med ett annat id än det loggen visar.
	private static final int FANG_ALIAS = 99_922;

	private static final JournalDays.Names NAMES = new JournalDays.Names()
	{
		@Override
		public String quest(int questId)
		{
			for (Quest quest : Quest.values())
			{
				if (quest.getId() == questId)
				{
					return quest.getName();
				}
			}
			return null;
		}

		@Override
		public int logItem(int itemId)
		{
			return itemId == FANG || itemId == FANG_ALIAS ? FANG : -1;
		}
	};

	private final GoalTree tree = new GoalTree();
	private final List<Milestone> milestones = new ArrayList<>();

	private static long at(LocalDate date, int hour)
	{
		return date.atTime(LocalTime.of(hour, 0)).atZone(ZONE).toInstant().toEpochMilli();
	}

	private void happened(String key, int hour)
	{
		milestones.add(new Milestone(key, at(DAY, hour), false, key.startsWith("clog") ? "Tanzanite fang" : null));
	}

	private void away(String key)
	{
		milestones.add(new Milestone(key, at(DAY, 9), true, key.startsWith("clog") ? "Tanzanite fang" : null));
	}

	private Goal goal(String title, Requirement requirement, Long completedAt, boolean approx)
	{
		Goal goal = new Goal(title);
		goal.setRequirement(requirement);
		goal.markCompleted(true, completedAt == null ? 0 : completedAt, approx);
		goal.setCompletedAt(completedAt);
		tree.add(null, goal);
		return goal;
	}

	private static String quest(Quest quest)
	{
		return Milestone.questKey(quest.getId());
	}

	private List<JournalDay> days()
	{
		return JournalDays.build(tree, milestones, NAMES, ZONE);
	}

	private JournalDay onlyDay()
	{
		List<JournalDay> days = days();
		assertEquals(1, days.size());
		return days.get(0);
	}

	private String text()
	{
		return JournalWriter.write(onlyDay());
	}

	private static void assertContains(String text, String part)
	{
		assertTrue(text, text.contains(part));
	}

	@Test
	public void aFullDayReadsLikeADiary()
	{
		happened(quest(Quest.DRAGON_SLAYER_I), 10);
		happened(Milestone.diaryKey(DiaryArea.VARROCK, DiaryTier.HARD), 11);
		happened("catier:HARD", 12);
		happened("skill:COOKING:70", 13);
		happened("skill:SLAYER:80", 14);
		happened("clog:" + FANG, 15);
		goal("Base 70 stats", null, at(DAY, 16), false);

		String text = text();

		assertEquals("14 December 2026", JournalWriter.title(onlyDay()));
		assertContains(text, "finished Dragon Slayer I, completed the hard Varrock diary, and reached the Hard tier of the "
			+ "combat achievements");
		assertContains(text, "level 80 in Slayer and level 70 in Cooking");
		assertContains(text, "a Tanzanite fang");
		assertContains(text, "also");
		assertContains(text, "\"Base 70 stats\" off my list.");
		assertEquals(5, text.split("\\. (?=[A-Z])").length);
	}

	@Test
	public void theTextIsTheSameEveryTimeAndInAnyOrder()
	{
		for (int i = 1; i <= 9; i++)
		{
			happened("clog:" + i, 10);
			goal("Goal " + i, null, at(DAY, 12), false);
		}
		String text = JournalWriter.write(onlyDay());

		assertEquals(text, text());
		Collections.reverse(milestones);
		assertEquals(text, JournalWriter.write(onlyDay()));
	}

	// Låst text: ändras den har gamla dagar fått ny text, och det ska vara medvetet.
	@Test
	public void theTextOfAnOldDayDoesNotChange()
	{
		happened("skill:FISHING:60", 10);

		assertEquals("Not much to write about today, but it still counts. My training paid off: I reached "
			+ "level 60 in Fishing.", text());
	}

	@Test
	public void differentDaysGetDifferentWords()
	{
		Set<String> texts = new HashSet<>();
		for (int i = 0; i < 60; i++)
		{
			JournalEvent event = new JournalEvent("skill:FISHING:60", JournalEvent.Kind.LEVEL,
				JournalEvent.Timing.EXACT, 1, true, "level 60 in Fishing", Skill.FISHING, 60);
			texts.add(JournalWriter.write(new JournalDay(DAY.plusDays(i), List.of(event))));
		}
		assertEquals("all nine combinations are used", 9, texts.size());
	}

	@Test
	public void aNewEventDoesNotRewordTheOthers()
	{
		happened(quest(Quest.DRAGON_SLAYER_I), 10);
		happened("skill:SLAYER:80", 11);
		String[] before = text().split("(?<=\\.) ");
		happened("clog:" + FANG, 20);
		String after = text();

		assertContains(after, before[1]);
		assertContains(after, before[2]);
	}

	@Test
	public void discoveredMilestonesNeverSoundLikeTodaysDeeds()
	{
		away(quest(Quest.DRAGON_SLAYER_II));
		assertContains(text(), "finished Dragon Slayer II");
		assertTrue(text(), text().startsWith("While I was away from these pages, I ")
			|| text().startsWith("These pages missed some of it, but at some point I "));

		happened("skill:COOKING:70", 12);
		String text = text();
		assertTrue(text, text.indexOf("level 70 in Cooking") < text.indexOf("finished Dragon Slayer II"));
	}

	@Test
	public void aLongAbsenceIsSummedUp()
	{
		for (int i = 0; i < 12; i++)
		{
			away(quest(Quest.values()[i]));
		}
		away("skill:COOKING:80");
		away("clog:" + FANG);

		assertContains(text(), "finished 12 quests, reached level 80 in Cooking, and added a Tanzanite fang to my "
			+ "collection log.");
		assertEquals(14, JournalWriter.list(onlyDay(), ZONE).size());
	}

	@Test
	public void approximateGoalsAreOnlyNoticed()
	{
		goal("", new QuestRequirement(Quest.LOST_CITY.getId(), "Lost City"), at(DAY, 10), true);
		assertEquals("No new deeds today. Going through my records, I found that Lost City was already behind me, "
			+ "though I can't say since when.", text());

		for (int i = 0; i < 43; i++)
		{
			goal("Old goal " + i, null, at(DAY, 10), true);
		}
		assertContains(text(), " and 41 more goals were already behind me");
	}

	@Test
	public void goalsWithoutADateAreNotGivenADay()
	{
		goal("Fire cape", null, null, false);
		goal("Barrows gloves", null, null, false);

		JournalDay day = onlyDay();
		assertNull(day.getDate());
		assertEquals("Before this journal", JournalWriter.title(day));
		assertContains(JournalWriter.write(day), "Some deeds are older than these pages: \"");
	}

	@Test
	public void aGoalAndAMilestoneAreToldOnce()
	{
		happened(quest(Quest.DRAGON_SLAYER_I), 10);
		happened("skill:COOKING:70", 10);
		happened(Milestone.diaryKey(DiaryArea.VARROCK, DiaryTier.HARD), 10);
		happened("clog:" + FANG, 10);
		goal("My quest", new QuestRequirement(Quest.DRAGON_SLAYER_I.getId(), "Dragon Slayer I"), at(DAY, 10), false);
		goal("", SkillRequirement.level(Skill.COOKING, 70), at(DAY, 10), false);
		// Skapat i efterhand, så det fick ≈-datum en annan dag.
		goal("", new DiaryRequirement(DiaryArea.VARROCK, DiaryTier.HARD), at(DAY.plusDays(3), 10), true);
		goal("", new CollectionLogItemRequirement(FANG_ALIAS, "Tanzanite fang"), at(DAY.plusDays(4), 10), true);
		goal("", new CollectionLogItemRequirement(FANG, "Tanzanite fang"), null, false);

		assertEquals(4, onlyDay().getEvents().size());
	}

	@Test
	public void aDiscoveredMilestoneAndAnApproximateGoalAreToldOnce()
	{
		away(quest(Quest.DRAGON_SLAYER_II));
		goal("", new QuestRequirement(Quest.DRAGON_SLAYER_II.getId(), "Dragon Slayer II"), at(DAY, 9), true);

		assertEquals(1, onlyDay().getEvents().size());
		assertContains(text(), "pages");
		assertFalse(text(), text().contains("records"));
	}

	@Test
	public void anExactGoalKnowsMoreThanADiscoveredMilestone()
	{
		away(quest(Quest.DRAGON_SLAYER_II));
		goal("", new QuestRequirement(Quest.DRAGON_SLAYER_II.getId(), "x"), at(DAY.minusDays(5), 9), false);

		assertEquals(DAY.minusDays(5), onlyDay().getDate());
		assertEquals(JournalEvent.Timing.EXACT, onlyDay().getEvents().get(0).getTiming());
	}

	@Test
	public void anItemGoalIsTheSameAsTheLogItemOnlyOnTheSameDay()
	{
		happened("clog:" + FANG, 10);
		goal("", new ItemRequirement(FANG_ALIAS, "Tanzanite fang", 1, false), at(DAY, 10), false);
		assertEquals(1, onlyDay().getEvents().size());

		goal("Another fang", new ItemRequirement(FANG, "Tanzanite fang", 1, false), at(DAY.plusDays(1), 10), false);
		goal("Many fangs", new ItemRequirement(FANG, "Tanzanite fang", 5, false), at(DAY, 11), false);
		assertEquals(2, days().size());
		assertEquals(2, days().get(1).getEvents().size());
	}

	@Test
	public void onlyTheHighestLevelOfASkillIsWritten()
	{
		goal("", SkillRequirement.level(Skill.COOKING, 69), at(DAY, 9), false);
		happened("skill:COOKING:70", 10);
		goal("", SkillRequirement.level(Skill.COOKING, 72), at(DAY, 11), false);

		assertContains(text(), "level 72 in Cooking");
		assertFalse(text(), text().contains("70 in Cooking") || text().contains("69 in Cooking"));
		assertEquals(3, JournalWriter.list(onlyDay(), ZONE).size());
	}

	@Test
	public void removedAndReopenedGoalsDisappearButMilestonesStay()
	{
		happened(quest(Quest.DRAGON_SLAYER_I), 10);
		Goal manual = goal("Tidy the bank", null, at(DAY, 10), false);
		assertEquals(2, onlyDay().getEvents().size());

		manual.markCompleted(false, 0);
		assertEquals(1, onlyDay().getEvents().size());
	}

	@Test
	public void theDayFollowsTheTimeZone()
	{
		long lateEvening = DAY.atTime(23, 30).atZone(ZONE).toInstant().toEpochMilli();
		milestones.add(new Milestone("skill:COOKING:70", lateEvening, false, null));
		milestones.add(new Milestone("skill:COOKING:80", lateEvening + 3_600_000, false, null));

		List<JournalDay> days = days();
		assertEquals(DAY.plusDays(1), days.get(0).getDate());
		assertEquals(DAY, days.get(1).getDate());

		List<JournalDay> tokyo = JournalDays.build(tree, milestones, NAMES, ZoneOffset.ofHours(9));
		assertEquals(1, tokyo.size());
		assertEquals(DAY.plusDays(1), tokyo.get(0).getDate());
	}

	@Test
	public void titlesAreOneCleanLine()
	{
		assertEquals("a b c", JournalDays.clean(" a\n\tb\u202E\u0000  c "));
		assertEquals("Untitled", JournalDays.clean(" \n "));
		assertEquals(JournalDays.MAX_NAME_LENGTH, JournalDays.clean("x".repeat(5000)).length());
		// Procenttecken är inte en del av mallen.
		goal("100% %s <html><b>x", null, at(DAY, 10), false);
		assertContains(text(), "\"100% %s <html><b>x\"");
	}

	@Test
	public void unknownKeysAreSkipped()
	{
		happened("quest:987654", 10);
		happened("skill:NOSUCHSKILL:70", 10);

		assertTrue(days().isEmpty());
	}

	@Test
	public void articles()
	{
		assertEquals("a Tanzanite fang", JournalWriter.withArticle("Tanzanite fang"));
		assertEquals("an Abyssal whip", JournalWriter.withArticle("Abyssal whip"));
		assertEquals("a Unicorn mask", JournalWriter.withArticle("Unicorn mask"));
		assertEquals("a Cutlass", JournalWriter.withArticle("Cutlass"));
		assertEquals("Bandos boots", JournalWriter.withArticle("Bandos boots"));
		assertEquals("Granite boots (or)", JournalWriter.withArticle("Granite boots (or)"));
		assertEquals("3rd age bow", JournalWriter.withArticle("3rd age bow"));
	}
}
