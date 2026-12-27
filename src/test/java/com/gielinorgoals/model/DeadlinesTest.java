package com.gielinorgoals.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import org.junit.Test;

/**
 * Reglerna för slutdatum: dagar kvar, snabbval och gällande datum (D53).
 */
public class DeadlinesTest
{
	private static final LocalDate DAY = LocalDate.of(2026, 12, 31);

	private final GoalTree tree = new GoalTree();

	@Test
	public void theWholeDayCounts()
	{
		Goal goal = add(null, "Goal", "2026-12-31");
		assertEquals(Deadlines.State.LATER, Deadlines.state(goal, DAY.minusDays(4)));
		assertEquals(Deadlines.State.SOON, Deadlines.state(goal, DAY.minusDays(3)));
		assertEquals(Deadlines.State.SOON, Deadlines.state(goal, DAY.minusDays(1)));
		assertEquals(Deadlines.State.SOON, Deadlines.state(goal, DAY));
		assertEquals(Deadlines.State.OVERDUE, Deadlines.state(goal, DAY.plusDays(1)));

		assertEquals("Due 31 Dec 2026, 1 day left", Deadlines.describe(goal, DAY.minusDays(1)));
		assertEquals("Due 31 Dec 2026, today", Deadlines.describe(goal, DAY));
		assertEquals("Due 31 Dec 2026, 1 day overdue", Deadlines.describe(goal, DAY.plusDays(1)));
		assertEquals("Due 31 Dec 2026, 2 days overdue", Deadlines.describe(goal, DAY.plusDays(2)));
	}

	@Test
	public void completedGoalIsNeverOverdue()
	{
		Goal goal = add(null, "Goal", "2026-12-31");
		goal.markCompleted(true, 1L);
		assertEquals(Deadlines.State.DONE, Deadlines.state(goal, DAY.plusDays(30)));
		assertEquals("Due 31 Dec 2026", Deadlines.describe(goal, DAY.plusDays(30)));
	}

	@Test
	public void onlyRealIsoDatesAreRead()
	{
		assertEquals(DAY, Deadlines.parse("2026-12-31"));
		for (String text : List.of("", "2026-02-30", "31-12-2026", "2026-1-1", "2026-12-31T00:00", "+12026-12-31", "tomorrow!!"))
		{
			assertNull(text, Deadlines.parse(text));
		}
	}

	@Test
	public void quickPicksNeverRepeatADate()
	{
		add(null, "Later", "2027-02-01");
		add(null, "New year", "2026-12-31");
		add(null, "Done", "2027-03-01").markCompleted(true, 1L);

		// Söndag: veckan slutar idag, och månaden och året samma dag.
		assertEquals(List.of("This week (27 Dec 2026)", "This month (31 Dec 2026)", "1 Feb 2027"),
			new ArrayList<>(Deadlines.quickPicks(tree, LocalDate.of(2026, 12, 27)).values()));
		// Torsdag den 31: veckan slutar nästa år.
		assertEquals(List.of(LocalDate.of(2027, 1, 3), DAY, LocalDate.of(2027, 2, 1)),
			new ArrayList<>(Deadlines.quickPicks(tree, DAY).keySet()));
		assertEquals(List.of("This week (10 May 2026)", "This month (31 May 2026)", "This year (31 Dec 2026)", "1 Feb 2027"),
			new ArrayList<>(Deadlines.quickPicks(tree, LocalDate.of(2026, 5, 4)).values()));
	}

	@Test
	public void effectiveDateIsTheEarliestThroughEveryParent()
	{
		Goal a = add(null, "A", "2027-03-01");
		Goal b = add(null, "B", "2027-01-15");
		Goal middle = add(a, "Middle", null);
		Goal shared = add(middle, "Shared", "2027-02-01");
		tree.link(b.getId(), shared.getId());
		Goal below = add(shared, "Below", null);
		Goal none = add(null, "None", null);

		Map<String, LocalDate> dates = Deadlines.effective(tree);
		assertEquals(LocalDate.of(2027, 3, 1), dates.get(middle.getId()));
		assertEquals(LocalDate.of(2027, 1, 15), dates.get(shared.getId()));
		assertEquals(LocalDate.of(2027, 1, 15), dates.get(below.getId()));
		assertNull(dates.get(none.getId()));

		// Ett klart mål ovanför räknas inte, men målen ovanför det gör det.
		b.markCompleted(true, 1L);
		assertEquals(LocalDate.of(2027, 2, 1), Deadlines.effective(tree).get(below.getId()));
		shared.markCompleted(true, 1L);
		assertEquals(LocalDate.of(2027, 3, 1), Deadlines.effective(tree).get(below.getId()));
	}

	@Test(timeout = 5000)
	public void effectiveDateIsCountedOncePerGoal()
	{
		// Två föräldrar i varje led ger 2^60 vägar till toppen.
		Goal left = add(null, "L", "2027-01-01");
		Goal right = add(null, "R", null);
		for (int i = 0; i < 60; i++)
		{
			Goal nextLeft = add(left, "L" + i, null);
			Goal nextRight = add(right, "R" + i, null);
			tree.link(right.getId(), nextLeft.getId());
			tree.link(left.getId(), nextRight.getId());
			left = nextLeft;
			right = nextRight;
		}
		assertEquals(LocalDate.of(2027, 1, 1), Deadlines.effective(tree).get(right.getId()));
		assertEquals("L", Deadlines.earlierAbove(tree, tree.getParents(right.getId()), DAY.plusYears(1)).getTitle());
	}

	@Test
	public void earlierGoalAboveIsFound()
	{
		Goal root = add(null, "Root", "2027-01-10");
		Goal parent = add(root, "Parent", "2027-01-20");
		Goal child = add(parent, "Child", null);
		List<Goal> parents = tree.getParents(child.getId());

		assertSame(root, Deadlines.earlierAbove(tree, parents, LocalDate.of(2027, 2, 1)));
		assertSame(root, Deadlines.earlierAbove(tree, parents, LocalDate.of(2027, 1, 11)));
		assertNull(Deadlines.earlierAbove(tree, parents, LocalDate.of(2027, 1, 10)));
		root.markCompleted(true, 1L);
		assertSame(parent, Deadlines.earlierAbove(tree, parents, LocalDate.of(2027, 2, 1)));
		assertNull(Deadlines.earlierAbove(tree, List.of(), LocalDate.of(2027, 2, 1)));
	}

	private Goal add(Goal parent, String title, String deadline)
	{
		Goal goal = new Goal(title);
		goal.setDeadline(deadline == null ? null : LocalDate.parse(deadline));
		tree.add(parent == null ? null : parent.getId(), goal);
		return goal;
	}
}
