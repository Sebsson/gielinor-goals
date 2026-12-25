package com.gielinorgoals;

import com.gielinorgoals.model.CollectionLogCountRequirement;
import com.gielinorgoals.model.CollectionLogItemRequirement;
import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.DryMeter;
import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalProgress;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.tracking.AchievementTracker;
import com.gielinorgoals.tracking.CollectionLogSnapshot;
import com.gielinorgoals.tracking.GameSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * Collection log-mål i målhanteraren: vad som bockas av, och när det annonseras.
 */
public class GoalManagerCollectionLogTest
{
	private static final String PROFILE = "rsprofile.a";
	private static final int FANG = 12922;

	private final List<Goal> announced = new ArrayList<>();
	private GoalManager manager;
	private Goal fang;

	@Before
	public void setUp()
	{
		manager = TestGoalManagers.inMemory(PROFILE);
		manager.setCompletionListener(announced::addAll);
		manager.addGoal(null, "", null, new CollectionLogItemRequirement(FANG, "Tanzanite fang"));
		fang = manager.getTree().getRoots().get(0);
	}

	@Test
	public void unknownIsNotDoneAndHasNoProgress()
	{
		update(Map.of(), Set.of(), -1, false);
		assertFalse(fang.isCompleted());
		assertNull(manager.getProgress(fang.getId()));

		update(Map.of(FANG, false), Set.of(), -1, false);
		assertFalse(fang.isCompleted());
		assertFalse(manager.getProgress(fang.getId()).isComplete());
	}

	@Test
	public void alreadyLoggedItemIsTickedOffQuietly()
	{
		// Även när sidan var läst som "saknas" tidigare, t.ex. om föremålet kom på mobilen.
		update(Map.of(FANG, false), Set.of(), -1, false);
		update(Map.of(FANG, true), Set.of(), -1, false);
		assertTrue(fang.isCompleted());
		assertTrue(fang.isCompletedAtApprox());
		assertTrue(announced.isEmpty());
	}

	@Test
	public void itemLoggedWhilePlayingIsAnnouncedEvenOnUnreadPage()
	{
		update(Map.of(), Set.of(), -1, false);
		update(Map.of(FANG, true), Set.of(FANG), -1, false);
		assertTrue(fang.isCompleted());
		assertFalse(fang.isCompletedAtApprox());
		assertEquals(List.of(fang), announced);
	}

	@Test
	public void countIsQuietAtFirstReadingAndAnnouncedWhilePlaying()
	{
		manager.addGoal(null, "", null, new CollectionLogCountRequirement(500));
		manager.addGoal(null, "", null, new CollectionLogCountRequirement(501));
		Goal first = manager.getTree().getRoots().get(1);
		Goal second = manager.getTree().getRoots().get(2);

		update(Map.of(), Set.of(), 500, false);
		assertTrue(first.isCompleted());
		assertFalse(second.isCompleted());
		assertTrue(announced.isEmpty());

		update(Map.of(), Set.of(), 501, true);
		assertEquals(List.of(second), announced);
	}

	@Test
	public void owningTheItemDoesNotCountAsLogged()
	{
		manager.addGoal(null, "", null, new ItemRequirement(FANG, "Tanzanite fang", 1, false));
		Goal owned = manager.getTree().getRoots().get(1);
		manager.updateGameData(PROFILE, new GameSnapshot(Map.of(), new GameSnapshot.Items(Map.of(FANG, 1L), 1L),
			AchievementTracker.Achievements.NONE, CollectionLogSnapshot.UNKNOWN));
		assertTrue(owned.isCompleted());
		assertFalse(fang.isCompleted());

		update(Map.of(FANG, true), Set.of(), -1, false);
		assertTrue(fang.isCompleted());
	}

	@Test
	public void killCountIsSavedOnlyForADropWhilePlaying()
	{
		manager.editGoal(fang.getId(), "", null, fang.getRequirement(), false, DropSource.npc("Zulrah", 512));
		assertNotNull(fang.getDropSource());
		manager.recordNpcKill(PROFILE, "Zulrah");
		update(Map.of(), Set.of(), -1, false);
		// Lästes bara ur loggen: föremålet kan ha kommit när som helst.
		update(Map.of(FANG, true), Set.of(), -1, false);
		assertTrue(fang.isCompleted());
		assertNull(fang.getObtainedAtKc());

		setUp();
		manager.editGoal(fang.getId(), "", null, fang.getRequirement(), false, DropSource.npc("Zulrah", 512));
		manager.recordNpcKill(PROFILE, "Zulrah");
		update(Map.of(FANG, true), Set.of(FANG), -1, false);
		assertEquals(Long.valueOf(1), fang.getObtainedAtKc());
	}

	@Test
	public void dryMeterIsHiddenUntilThePageIsRead()
	{
		manager.editGoal(fang.getId(), "", null, fang.getRequirement(), false, DropSource.npc("Zulrah", 512));

		assertNull(DryMeter.visibleSource(fang, null));
		assertNotNull(DryMeter.visibleSource(fang, new GoalProgress(0, 1, false, "Not logged")));
		assertEquals("512 kc · 1.0× rate", DryMeter.rowText(fang, 512));
		assertTrue(DryMeter.chanceText(fang, 512).startsWith("Chance to have received it by now"));
	}

	private void update(Map<Integer, Boolean> logged, Set<Integer> live, int count, boolean countLive)
	{
		GameData data = new GameSnapshot(Map.of(), GameSnapshot.Items.UNKNOWN, AchievementTracker.Achievements.NONE,
			new CollectionLogSnapshot(logged, live, count, countLive));
		manager.updateGameData(PROFILE, data);
	}

	@Test
	public void lastItemAndItsPageAreAnnouncedTogether()
	{
		Goal page = pageOver(fang);
		update(Map.of(FANG, false), Set.of(), -1, false);

		update(Map.of(FANG, true), Set.of(FANG), -1, false);

		assertEquals(List.of(fang, page), announced);
	}

	@Test
	public void pageWhoseItemWasOnlyReadStaysQuietNextToAnAnnouncedGoal()
	{
		int other = FANG + 1;
		Goal page = pageOver(fang);
		manager.addGoal(null, "", null, new CollectionLogItemRequirement(other, "Magic fang"));
		Goal live = manager.getTree().getRoots().get(1);
		update(Map.of(FANG, false, other, false), Set.of(), -1, false);

		update(Map.of(FANG, true, other, true), Set.of(other), -1, false);

		assertTrue(page.isCompleted());
		assertTrue(page.isCompletedAtApprox());
		assertEquals(List.of(live), announced);
	}

	@Test
	public void counterDoneByAnAnnouncedGoalIsAnnouncedDespiteAQuietSubGoal()
	{
		int other = FANG + 1;
		Goal page = pageOver(fang);
		page.setDoneWhen(List.of("clog:" + other));
		manager.getTree().add(page.getId(), new Goal("Not done"));
		manager.addGoal(null, "", null, new CollectionLogItemRequirement(other, "Magic fang"));
		Goal live = manager.getTree().getRoots().get(1);
		update(Map.of(FANG, false, other, false), Set.of(), -1, false);

		update(Map.of(FANG, true, other, true), Set.of(other), -1, false);

		assertEquals(List.of(live, page), announced);
	}

	private Goal pageOver(Goal item)
	{
		Goal page = new Goal("Collection log: Zulrah");
		page.setAggregate(true);
		manager.getTree().add(null, page);
		manager.getTree().moveUp(null, page.getId());
		manager.getTree().indent(null, item.getId());
		return page;
	}
}
