package com.gielinorgoals;

import com.gielinorgoals.model.ActivityCounters;
import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.model.KillCountRequirement;
import com.gielinorgoals.tracking.InitialSync;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.client.hiscore.HiscoreSkill;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

public class GoalManagerKillCountTest
{
	private static final String PROFILE = "profile";
	private static final String ZULRAH = "hiscore:ZULRAH";

	private long now = 1_000_000L;
	private final Map<String, String> stored = new HashMap<>();
	private final List<List<Goal>> announced = new ArrayList<>();
	private InitialSync initialSync;
	private GoalManager manager;

	@Before
	public void setUp()
	{
		initialSync = new InitialSync(() -> now);
		manager = new GoalManager(new GoalManager.Storage()
		{
			@Override
			public String get(String profileKey, String key)
			{
				return stored.get(profileKey + "." + key);
			}

			@Override
			public void set(String profileKey, String key, String value)
			{
				stored.put(profileKey + "." + key, value);
			}
		}, new Gson(), initialSync);
		manager.setCompletionListener(announced::add);
		manager.loadProfile(PROFILE);
	}

	@Test
	public void chatCountCompletesGoalWithPopup()
	{
		Goal goal = addGoal(KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 100));

		manager.recordChatCount(PROFILE, ZULRAH, 99);
		assertFalse(goal.isCompleted());
		assertEquals("99 / 100 kc", manager.getProgress(goal.getId()).getLabel());

		manager.recordChatCount(PROFILE, ZULRAH, 100);
		assertTrue(goal.isCompleted());
		assertFalse(goal.isCompletedAtApprox());
		assertEquals(List.of(List.of(goal)), announced);
	}

	@Test
	public void twoGoalsOnSameBossShareTheCounter()
	{
		Goal first = addGoal(KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 50));
		Goal second = addGoal(KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 200));

		manager.recordChatCount(PROFILE, ZULRAH, 120);

		assertTrue(first.isCompleted());
		assertEquals("120 / 200 kc", manager.getProgress(second.getId()).getLabel());
		assertEquals(1, manager.getCounters().asMap().size());
	}

	@Test
	public void hiscoresFillUnknownButNeverLowerAChatValue()
	{
		Goal goal = addGoal(KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 500));

		manager.recordHiscores(PROFILE, Map.of(ZULRAH, 300L, "hiscore:VORKATH", 40L));
		assertEquals("300 / 500 kc", manager.getProgress(goal.getId()).getLabel());

		manager.recordChatCount(PROFILE, ZULRAH, 320);
		manager.recordHiscores(PROFILE, Map.of(ZULRAH, 310L));
		assertEquals("320 / 500 kc", manager.getProgress(goal.getId()).getLabel());
		assertEquals(ActivityCounters.Source.CHAT, manager.getCounters().get(ZULRAH).getSource());
	}

	@Test
	public void npcLootCountsOnlyWatchedNpcsIgnoringCase()
	{
		Goal goal = addGoal(KillCountRequirement.npc("Lizardman shaman", 2));

		manager.recordNpcKill(PROFILE, "Goblin");
		manager.recordNpcKill(PROFILE, "LIZARDMAN SHAMAN");
		assertEquals("1 / 2 kc", manager.getProgress(goal.getId()).getLabel());
		manager.recordNpcKill(PROFILE, "Lizardman shaman");

		assertTrue(goal.isCompleted());
		// Ingen räknare skapas för NPC:er utan mål.
		assertEquals(-1, manager.getCounters().value("npc:goblin"));
	}

	@Test
	public void eventsForAnotherProfileAreIgnored()
	{
		Goal goal = addGoal(KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 1));

		manager.recordChatCount("other", ZULRAH, 5);

		assertFalse(goal.isCompleted());
		assertEquals(-1, manager.getCounters().value(ZULRAH));
	}

	@Test
	public void countsInFirstSyncAreQuietAndApprox()
	{
		Goal goal = addGoal(KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 10));
		initialSync.start();

		manager.recordHiscores(PROFILE, Map.of(ZULRAH, 50L));

		assertTrue(goal.isCompleted());
		assertTrue(goal.isCompletedAtApprox());
	}

	@Test
	public void manualCounterWorksWithoutGameDataAndIsSaved()
	{
		Goal goal = addGoal(KillCountRequirement.manual("Birdhouse runs", 3));
		String key = ((KillCountRequirement) goal.getRequirement()).counterKey();

		manager.adjustCounter(key, 1);
		manager.adjustCounter(key, 1);
		manager.setCounter(key, 2);
		assertFalse(goal.isCompleted());
		manager.adjustCounter(key, 1);
		assertTrue(goal.isCompleted());

		manager.loadProfile(PROFILE);
		assertEquals(3, manager.getCounters().value(key));
		assertEquals(ActivityCounters.Source.MANUAL, manager.getCounters().get(key).getSource());
	}

	@Test
	public void killCountIsSavedWhenAnItemGoalWithDropSourceIsCompleted()
	{
		manager.addGoal(null, "", null, new ItemRequirement(FANG, "Tanzanite fang", 1, false), false,
			DropSource.hiscore(HiscoreSkill.ZULRAH, 1024));
		Goal fang = lastRoot();
		manager.recordChatCount(PROFILE, ZULRAH, 1240);
		assertNull(fang.getObtainedAtKc());

		// Föremålet syns i inventory: målet klaras av sig självt och KC sparas.
		manager.updateGameData(PROFILE, fang(1));

		assertTrue(fang.isCompleted());
		assertEquals(Long.valueOf(1240L), fang.getObtainedAtKc());
		// Räknaren fortsätter, men det sparade värdet är kvar.
		manager.recordChatCount(PROFILE, ZULRAH, 1300);
		assertEquals(Long.valueOf(1240L), fang.getObtainedAtKc());
		manager.loadProfile(PROFILE);
		assertEquals(Long.valueOf(1240L), lastRoot().getObtainedAtKc());
	}

	@Test
	public void manualCompletionAlsoSavesTheKillCountAndUndoForgetsIt()
	{
		manager.addGoal(null, "", null, new ItemRequirement(FANG, "Tanzanite fang", 1, false), false,
			DropSource.hiscore(HiscoreSkill.ZULRAH, 1024));
		Goal fang = lastRoot();
		manager.recordChatCount(PROFILE, ZULRAH, 77);

		manager.setCompleted(fang.getId(), true);
		assertEquals(Long.valueOf(77L), fang.getObtainedAtKc());

		manager.setCompleted(fang.getId(), false);
		assertNull(fang.getObtainedAtKc());
	}

	@Test
	public void npcDropSourceIsWatchedSoLootCounts()
	{
		manager.addGoal(null, "", null, new ItemRequirement(DWH, "Dragon warhammer", 1, false), false,
			DropSource.npc("Lizardman shaman", 5000));

		manager.recordNpcKill(PROFILE, "Lizardman shaman");

		assertEquals(1, manager.getCounters().value("npc:lizardman shaman"));
		assertTrue(manager.watchedCounterKeys().contains("npc:lizardman shaman"));
	}

	@Test
	public void dropSourceOnlyStaysOnItemGoals()
	{
		manager.addGoal(null, "Kill Zulrah", null, null, false, DropSource.hiscore(HiscoreSkill.ZULRAH, 5000));

		assertNull(lastRoot().getDropSource());
	}

	@Test
	public void previewDataIncludesTheCounters()
	{
		KillCountRequirement zulrah = KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 100);
		assertNull(zulrah.progress(manager.getCurrentGameData()));

		manager.recordChatCount(PROFILE, zulrah.counterKey(), 2000);

		assertTrue(zulrah.progress(manager.getCurrentGameData()).isComplete());
	}

	@Test
	public void hiscoresGiveAnApproximateDateButChatAndLootDoNot()
	{
		Goal hiscore = addGoal(KillCountRequirement.hiscore(HiscoreSkill.VORKATH, 40));
		Goal chat = addGoal(KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 100));
		Goal loot = addGoal(KillCountRequirement.npc("Lizardman shaman", 1));

		manager.recordHiscores(PROFILE, Map.of("hiscore:VORKATH", 50L));
		manager.recordChatCount(PROFILE, ZULRAH, 100);
		manager.recordNpcKill(PROFILE, "Lizardman shaman");

		assertTrue(hiscore.isCompleted());
		assertTrue(hiscore.isCompletedAtApprox());
		assertTrue(chat.isCompleted());
		assertFalse(chat.isCompletedAtApprox());
		assertTrue(loot.isCompleted());
		assertFalse(loot.isCompletedAtApprox());
	}

	private static final int FANG = 12922;
	private static final int DWH = 13576;

	private static GameData fang(long count)
	{
		return new GameData()
		{
			@Override
			public long getXp(net.runelite.api.Skill skill)
			{
				return 0;
			}

			@Override
			public long getItemCount(int itemId)
			{
				return itemId == FANG ? count : 0;
			}
		};
	}

	private Goal lastRoot()
	{
		List<Goal> roots = manager.getTree().getRoots();
		return roots.get(roots.size() - 1);
	}

	private Goal addGoal(KillCountRequirement requirement)
	{
		manager.addGoal(null, "", null, requirement);
		List<Goal> roots = manager.getTree().getRoots();
		return roots.get(roots.size() - 1);
	}
}
