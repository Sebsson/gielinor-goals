package com.gielinorgoals.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Grupperingen av rotmålen i Active och flyttningar inom en grupp (D53).
 */
public class DeadlineGroupsTest
{
	private static final LocalDate TODAY = LocalDate.of(2026, 12, 27);

	private final GoalTree tree = new GoalTree();

	@Test
	public void withoutDatesThereAreNoGroupsAndMovesAreAsBefore()
	{
		add(null, "A", null);
		add(null, "Done", null).markCompleted(true, 1L);
		add(null, "B", null);
		assertTrue(DeadlineGroups.of(tree, TODAY).isEmpty());

		assertTrue(tree.moveUp(null, id("B")));
		assertEquals(List.of("A", "B", "Done"), roots());
		assertTrue(tree.moveDown(null, id("A")));
		assertEquals(List.of("B", "A", "Done"), roots());
		assertTrue(tree.indent(null, id("Done")));
		assertEquals(List.of("B", "A"), roots());
	}

	@Test
	public void groupsAreOverdueThenByDateThenNoDeadlineThenCompleted()
	{
		add(null, "None 1", null);
		add(null, "Feb", "2027-02-01");
		add(null, "Late 2", "2026-12-20");
		add(null, "Done", "2026-12-01").markCompleted(true, 1L);
		add(null, "Year 1", "2026-12-31");
		add(null, "Late 1", "2026-12-10");
		add(null, "Today", "2026-12-27");
		add(null, "Year 2", "2026-12-31");
		add(null, "None 2", null);
		add(null, "Late 3", "2026-12-20");
		List<String> before = roots();

		assertEquals(List.of(
			"Overdue (3): Late 1, Late 2, Late 3",
			"27 Dec 2026, today (1): Today",
			"31 Dec 2026, 4 days left (2): Year 1, Year 2",
			"1 Feb 2027, 36 days left (1): Feb",
			"No deadline (2): None 1, None 2",
			"Completed (1): Done"), describe(TODAY));
		// Grupperingen är bara en vy.
		assertEquals(before, roots());

		// Dagen efter är dagens mål försenat.
		assertEquals("Overdue (4): Late 1, Late 2, Late 3, Today", describe(TODAY.plusDays(1)).get(0));
	}

	@Test
	public void dateOnASubGoalDoesNotMoveItsRoot()
	{
		Goal root = add(null, "Root", null);
		add(root, "Child", "2026-12-28");
		add(null, "Dated", "2027-01-01");
		assertEquals(List.of("1 Jan 2027, 5 days left (1): Dated", "No deadline (1): Root"), describe(TODAY));
	}

	@Test
	public void movesStayInTheGroupAndLeaveTheOthersAlone()
	{
		add(null, "A1", "2026-12-31");
		add(null, "x", null);
		add(null, "B1", "2027-02-01");
		add(null, "A2", "2026-12-31");
		add(null, "y", null);
		add(null, "A3", "2026-12-31");

		assertFalse(tree.canMoveUp(null, id("A1")));
		assertFalse(tree.moveUp(null, id("A1")));
		assertFalse(tree.canMoveDown(null, id("B1")));
		assertFalse(tree.moveDown(null, id("B1")));

		assertTrue(tree.moveUp(null, id("A3")));
		assertEquals(List.of("A1", "x", "B1", "A3", "A2", "y"), roots());
		assertTrue(tree.moveDown(null, id("A1")));
		assertEquals(List.of("x", "B1", "A3", "A1", "A2", "y"), roots());
		assertTrue(tree.moveDown(null, id("x")));
		assertEquals(List.of("B1", "A3", "A1", "A2", "y", "x"), roots());
	}

	@Test
	public void completedRootsAreOneGroupForMoves()
	{
		add(null, "Done 1", "2026-12-31").markCompleted(true, 1L);
		add(null, "Open", "2026-12-31");
		add(null, "Done 2", null).markCompleted(true, 1L);
		assertFalse(tree.canMoveUp(null, id("Open")));
		assertTrue(tree.moveUp(null, id("Done 2")));
		assertEquals(List.of("Done 2", "Done 1", "Open"), roots());
	}

	@Test
	public void indentUsesTheGoalAboveInTheGroup()
	{
		add(null, "A1", "2026-12-31");
		add(null, "x", null);
		add(null, "A2", "2026-12-31");
		assertFalse(tree.canIndent(null, id("x")));
		assertTrue(tree.indent(null, id("A2")));
		assertEquals(List.of("A1", "x"), roots());
		assertEquals("A2", tree.getChildren(tree.find(id("A1"))).get(0).getTitle());
	}

	@Test
	public void subGoalsKeepMovingFreely()
	{
		Goal root = add(null, "Root", "2026-12-31");
		add(root, "C1", "2026-12-30");
		add(root, "C2", null);
		assertTrue(tree.moveUp(root.getId(), id("C2")));
		assertEquals("C2", tree.getChildren(root).get(0).getTitle());
	}

	private List<String> describe(LocalDate today)
	{
		List<String> lines = new ArrayList<>();
		for (DeadlineGroups group : DeadlineGroups.of(tree, today))
		{
			lines.add(group.title(today) + ": "
				+ group.getGoals().stream().map(Goal::getTitle).collect(Collectors.joining(", ")));
		}
		return lines;
	}

	private List<String> roots()
	{
		return tree.getRoots().stream().map(Goal::getTitle).collect(Collectors.toList());
	}

	private String id(String title)
	{
		return tree.flatten().stream().filter(goal -> goal.getTitle().equals(title)).findFirst().get().getId();
	}

	private Goal add(Goal parent, String title, String deadline)
	{
		Goal goal = new Goal(title);
		goal.setDeadline(deadline == null ? null : LocalDate.parse(deadline));
		tree.add(parent == null ? null : parent.getId(), goal);
		return goal;
	}
}
