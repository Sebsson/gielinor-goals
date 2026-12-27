package com.gielinorgoals.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Skill;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Regeln för vad som går att göra nu, grupperingen och det overlayn visar av den.
 */
public class ReadyGoalsTest
{
	private static final RequirementCheck NEEDS_AGILITY =
		RequirementCheck.of(List.of(new RequirementCheck.Missing("70 Agility", "you have 66")), List.of());

	private final GoalTree tree = new GoalTree();

	@Test
	public void counterWithOwnRequirementIsReadyWhenSubGoalsAreDone()
	{
		Goal diary = add(null, "Diary", new SkillRequirement());
		diary.setAggregate(true);
		Goal task = add(diary, "Task", null);
		assertEquals(List.of("Task"), titles(build().getReady()));

		task.markCompleted(true, 1L);
		assertEquals(List.of("Diary"), titles(build().getReady()));
	}

	@Test
	public void pureCounterIsNeverReady()
	{
		Goal counter = add(null, "Counter", null);
		counter.setAggregate(true);

		ReadyGoals ready = build();
		assertTrue(ready.getReady().isEmpty());
		assertEquals(ReadyGoals.State.ONLY_COUNTERS, ready.getState());
	}

	@Test
	public void groupsKeepTheUsersOrderAndSkipEmptyOnes()
	{
		add(null, "Manual", null);
		add(null, "Item B", new ItemRequirement(2, "B", 1, false));
		add(null, "Quest", new QuestRequirement(1, "Quest"));
		add(null, "Item A", new ItemRequirement(1, "A", 1, false));
		add(null, "Skill", SkillRequirement.level(Skill.AGILITY, 70));

		ReadyGoals ready = build();
		assertEquals(List.of(ReadyGoals.Group.QUESTS, ReadyGoals.Group.SKILLS, ReadyGoals.Group.ITEMS,
			ReadyGoals.Group.OTHER), new ArrayList<>(ready.byGroup().keySet()));
		assertEquals(List.of("Item B", "Item A"), titles(ready.byGroup().get(ReadyGoals.Group.ITEMS)));
	}

	@Test
	public void collectionLogGoalsHaveTheirOwnGroupAfterItems()
	{
		add(null, "Kills", KillCountRequirement.npc("Zulrah", 100));
		add(null, "Slots", new CollectionLogCountRequirement(500));
		add(null, "Log item", new CollectionLogItemRequirement(1, "A"));
		add(null, "Item", new ItemRequirement(1, "A", 1, false));

		ReadyGoals ready = build();
		assertEquals(List.of(ReadyGoals.Group.ITEMS, ReadyGoals.Group.COLLECTION_LOG, ReadyGoals.Group.KILLS),
			new ArrayList<>(ready.byGroup().keySet()));
		assertEquals(List.of("Slots", "Log item"), titles(ready.byGroup().get(ReadyGoals.Group.COLLECTION_LOG)));
	}

	@Test
	public void sharedGoalIsListedOnceUnderItsFirstParent()
	{
		Goal gloves = add(null, "Barrows gloves", null);
		Goal cape = add(null, "Quest cape", null);
		Goal part = add(cape, "Part", null);
		Goal rfd = add(part, "RFD", null);
		tree.link(gloves.getId(), rfd.getId());

		List<ReadyGoals.Item> items = build().getReady();
		assertEquals(List.of("RFD"), titles(items));
		assertSame(gloves, items.get(0).getParent());
		assertNull(items.get(0).getGrandparent());
		assertEquals(List.of(part), items.get(0).getOtherParents());

		// Är den första föräldern klar nås målet via den andra.
		gloves.markCompleted(true, 1L);
		ReadyGoals.Item item = build().getReady().get(0);
		assertSame(part, item.getParent());
		assertSame(cape, item.getGrandparent());
		assertEquals(List.of(gloves), item.getOtherParents());
	}

	@Test
	public void blockedGoalsAreKeptApart()
	{
		Goal parent = add(null, "Parent", null);
		add(parent, "Blocked", null);
		add(null, "Open", null);

		ReadyGoals ready = build("Blocked");
		assertEquals(List.of("Open"), titles(ready.getReady()));
		assertEquals(List.of("Blocked"), titles(ready.getBlocked()));
		assertEquals(ReadyGoals.State.READY, ready.getState());
	}

	@Test
	public void emptyStates()
	{
		assertEquals(ReadyGoals.State.NO_GOALS, build().getState());
		Goal goal = add(null, "Goal", null);
		assertEquals(ReadyGoals.State.ALL_BLOCKED, build("Goal").getState());
		goal.markCompleted(true, 1L);
		assertEquals(ReadyGoals.State.ALL_DONE, build().getState());
	}

	@Test
	public void overlayNeverSuggestsBlockedGoals()
	{
		add(null, "Blocked", null);
		add(null, "Open", null);

		NextGoals.View view = NextGoals.view(build("Blocked"), id -> null, 5);
		assertEquals("Next goal", view.getTitle());
		assertEquals(List.of("Open"), lines(view));
		assertEquals(List.of("Open"), NextGoals.selectGoals(build("Blocked"), 5).stream()
			.map(Goal::getDisplayTitle).collect(Collectors.toList()));
	}

	@Test
	public void overlayExplainsWhenEverythingIsBlocked()
	{
		add(null, "A", null);
		add(null, "B", null);

		NextGoals.View view = NextGoals.view(build("A", "B"), id -> null, 5);
		assertEquals("No goals ready", view.getTitle());
		assertEquals(List.of("A", "Needs 70 Agility", "+1 more blocked quest"), lines(view));
		assertTrue(NextGoals.selectGoals(build("A", "B"), 5).isEmpty());
	}

	@Test
	public void overlayIsHiddenWhenNothingIsLeft()
	{
		assertTrue(NextGoals.view(build(), id -> null, 5).getEntries().isEmpty());
	}

	@Test
	public void missingTextIsShortened()
	{
		List<RequirementCheck.Missing> missing = new ArrayList<>();
		for (String text : List.of("70 Agility", "Regicide", "60 Herblore"))
		{
			missing.add(new RequirementCheck.Missing(text, null));
		}
		RequirementCheck check = RequirementCheck.of(missing, List.of());
		assertEquals("Needs 70 Agility, Regicide, +1 more", check.missingText(2));
		assertEquals("Needs 70 Agility, Regicide, 60 Herblore", check.missingText(3));
		assertNull(RequirementCheck.MET.missingText(2));
	}

	@Test
	public void nearestDeadlineComesFirstEvenWhenItIsOnAGoalAbove()
	{
		add(null, "None 1", null);
		dated(add(null, "Feb", null), 2);
		Goal root = dated(add(null, "Root", null), 1);
		Goal part = add(root, "Part", null);
		add(part, "Inherits Jan", null);
		dated(add(part, "Own later date", null), 3);
		Goal shared = add(add(null, "None root", null), "Shared", null);
		add(null, "None 2", null);
		add(null, "Item", new ItemRequirement(1, "A", 1, false));
		dated(add(null, "Dated item", new ItemRequirement(2, "B", 1, false)), 4);
		add(null, "Blocked 1", null);
		dated(add(null, "Blocked 2", null), 5);

		ReadyGoals ready = build("Blocked 1", "Blocked 2");
		assertEquals(List.of("Inherits Jan", "Own later date", "Feb", "Dated item", "None 1", "Shared", "None 2", "Item"),
			titles(ready.getReady()));
		assertEquals(List.of("Dated item", "Item"), titles(ready.byGroup().get(ReadyGoals.Group.ITEMS)));
		assertEquals(List.of("Blocked 2", "Blocked 1"), titles(ready.getBlocked()));
		// Overlayn och kartan läser samma urval.
		assertEquals(List.of("Inherits Jan", "Own later date"),
			lines(NextGoals.view(ready, id -> null, 2)));

		// Via en förälder till får målet ett närmare datum.
		tree.link(root.getId(), shared.getId());
		assertEquals(List.of("Inherits Jan", "Own later date", "Shared", "Feb"),
			titles(build().getReady()).subList(0, 4));
	}

	private static Goal dated(Goal goal, int month)
	{
		goal.setDeadline(LocalDate.of(2027, month, 1));
		return goal;
	}

	private Goal add(Goal parent, String title, Requirement requirement)
	{
		Goal goal = new Goal(title);
		goal.setRequirement(requirement);
		tree.add(parent == null ? null : parent.getId(), goal);
		return goal;
	}

	private ReadyGoals build(String... blocked)
	{
		Set<String> titles = Set.of(blocked);
		return ReadyGoals.build(tree, goal -> titles.contains(goal.getTitle())
			? NEEDS_AGILITY : RequirementCheck.NOT_APPLICABLE);
	}

	private static List<String> titles(List<ReadyGoals.Item> items)
	{
		return items.stream().map(item -> item.getGoal().getTitle()).collect(Collectors.toList());
	}

	private static List<String> lines(NextGoals.View view)
	{
		return view.getEntries().stream().map(NextGoals.Entry::getTitle).collect(Collectors.toList());
	}
}
