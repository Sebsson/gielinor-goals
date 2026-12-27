package com.gielinorgoals.map;

import com.gielinorgoals.model.Deadlines;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalTree;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Klara rötter med "Dölj klara", på kartan och i "Show" (issue #25, D47).
 */
public class MapRootsTest
{
	private final GoalTree tree = new GoalTree();

	@Test
	public void hideCompletedHidesDoneRootsInShow()
	{
		Goal a = add(null, "A");
		Goal b = done(add(null, "B"));
		Goal c = add(null, "C");

		assertEquals(List.of(a, b, c), MapRoots.shown(tree, false, null));
		assertEquals(List.of(a, c), MapRoots.shown(tree, true, null));
	}

	@Test
	public void doneRootWithAnOpenGoalBelowIsShown()
	{
		Goal root = done(add(null, "Root"));
		Goal aggregate = done(add(root, "Done aggregate"));
		add(aggregate, "Open deep down");
		Goal allDone = done(add(null, "All done"));
		done(add(allDone, "Done child"));

		assertEquals(List.of(root), MapRoots.shown(tree, true, null));
	}

	@Test
	public void selectKeepsShownRootsAndAllGoals()
	{
		Goal a = add(null, "A");
		done(add(null, "B"));

		assertEquals(a.getId(), MapRoots.select(tree, true, null, a.getId()));
		assertNull(MapRoots.select(tree, true, null, null));
	}

	@Test
	public void hiddenRootSelectsTheNextShownRoot()
	{
		Goal a = add(null, "A");
		Goal b = done(add(null, "B"));
		done(add(null, "C"));
		Goal d = add(null, "D");

		assertEquals(d.getId(), MapRoots.select(tree, true, null, b.getId()));
		// Utan "Dölj klara" behålls den klara roten.
		assertEquals(b.getId(), MapRoots.select(tree, false, null, b.getId()));
		assertEquals(a.getId(), MapRoots.select(tree, true, null, a.getId()));
	}

	@Test
	public void hiddenLastRootFallsBackToAllGoals()
	{
		add(null, "A");
		Goal b = done(add(null, "B"));

		assertNull(MapRoots.select(tree, true, null, b.getId()));
	}

	@Test
	public void removedRootSelectsTheFirstShownRoot()
	{
		done(add(null, "A"));
		Goal b = add(null, "B");
		Goal gone = add(null, "Gone");
		tree.remove(gone.getId());

		assertEquals(b.getId(), MapRoots.select(tree, true, null, gone.getId()));
		done(b);
		assertNull(MapRoots.select(tree, true, null, gone.getId()));
	}

	@Test
	public void allGoalsMapHidesDoneRoots()
	{
		Goal a = add(null, "A");
		Goal b = done(add(null, "B"));
		Goal bChild = done(add(b, "B child"));
		Goal c = done(add(null, "C"));
		Goal cOpen = add(c, "C open");

		MapGraph shown = MapGraph.build(tree, MapView.allGoals());
		MapGraph hidden = MapGraph.build(tree, MapView.allGoals().withHideCompleted(true));

		assertEquals(5, shown.size());
		assertTrue(shown.contains(b.getId()));
		assertEquals(3, hidden.size());
		assertTrue(hidden.contains(a.getId()));
		assertFalse(hidden.contains(b.getId()));
		assertFalse(hidden.contains(bChild.getId()));
		assertTrue(hidden.contains(c.getId()));
		assertTrue(hidden.contains(cOpen.getId()));
		assertEquals(List.of(a.getId(), b.getId(), c.getId()), hidden.getScopeRootIds());
	}

	@Test
	public void collapsedDoneRootWithOpenGoalBelowStaysOnTheMap()
	{
		Goal root = done(add(null, "Root"));
		Goal open = add(root, "Open");

		MapGraph graph = MapGraph.build(tree,
			MapView.allGoals().withHideCompleted(true).withExpanded(root.getId(), false));

		// Samma regel som i "Show": roten syns, ihopfälld, så att vägen till det öppna målet finns.
		assertTrue(graph.contains(root.getId()));
		assertTrue(graph.isCollapsed(root.getId()));
		assertFalse(graph.contains(open.getId()));
	}

	@Test
	public void everythingDoneGivesAnEmptyMap()
	{
		Goal a = done(add(null, "A"));
		done(add(a, "A child"));
		done(add(null, "B"));

		assertEquals(0, MapGraph.build(tree, MapView.allGoals().withHideCompleted(true)).size());
		assertEquals(0, MapGraph.build(tree, MapView.of(a.getId()).withHideCompleted(true)).size());
		assertTrue(MapRoots.shown(tree, true, null).isEmpty());
		// Layouten klarar en tom graf.
		assertTrue(LayeredLayout.compute(MapGraph.build(tree, MapView.allGoals().withHideCompleted(true)))
			.getNodes().isEmpty());
	}

	@Test
	public void cacheRecomputesWhenAGoalIsCompleted()
	{
		Goal a = add(null, "A");
		add(null, "B");
		MapLayoutCache cache = new MapLayoutCache();
		MapView view = MapView.allGoals().withHideCompleted(true);

		assertEquals(2, cache.get(tree, 1, view).getNodes().size());
		done(a);
		// Revisionen räknas upp när ett mål klaras.
		assertEquals(1, cache.get(tree, 2, view).getNodes().size());
		assertEquals(2, cache.get(tree, 2, view.withHideCompleted(false)).getNodes().size());
	}

	@Test
	public void deadlineShowsMainGoalsThatHaveItOnAnyLevel()
	{
		LocalDate day = LocalDate.of(2026, 12, 31);
		Goal own = dated(add(null, "Own"), day);
		Goal below = add(null, "Below");
		Goal middle = add(below, "Middle");
		dated(add(middle, "Deep"), day);
		add(below, "Undated sibling");
		Goal other = dated(add(null, "Other date"), day.plusDays(1));
		add(null, "None");

		assertEquals(List.of(own, below), MapRoots.shown(tree, false, day));
		// "Show" och kartan är överens, och allt under huvudmålet är med.
		MapGraph graph = MapGraph.build(tree, MapView.allGoals().withDeadline(day));
		assertEquals(List.of(own.getId(), below.getId()), graph.getScopeRootIds());
		assertEquals(5, graph.size());
		assertEquals(own.getId(), MapRoots.select(tree, false, day, own.getId()));
		assertNull(MapRoots.select(tree, false, day, other.getId()));
	}

	@Test
	public void deadlineWithHideCompletedOnlyCountsOpenGoals()
	{
		LocalDate day = LocalDate.of(2026, 12, 31);
		Goal a = add(null, "A");
		Goal aDone = done(dated(add(a, "A done"), day));
		Goal b = done(add(null, "B"));
		dated(add(b, "B open"), day);

		assertEquals(List.of(a, b), MapRoots.shown(tree, false, day));
		assertEquals(List.of(b), MapRoots.shown(tree, true, day));
		assertEquals(2, MapGraph.build(tree, MapView.allGoals().withHideCompleted(true).withDeadline(day)).size());

		// Datumlistan med "Dölj klara" har bara datum från oklara mål.
		dated(aDone, day.plusDays(1));
		assertEquals(2, Deadlines.used(tree, false).size());
		assertEquals(Set.of(day), Deadlines.used(tree, true));
	}

	@Test
	public void revealKeepsTheFilterWhenTheGoalIsUnderAShownRoot()
	{
		LocalDate day = LocalDate.of(2026, 12, 31);
		Goal first = add(null, "First");
		Goal second = dated(add(null, "Second"), day);
		Goal shared = add(first, "Shared");
		tree.link(second.getId(), shared.getId());
		MapView view = MapView.of(second.getId()).withDeadline(day).withExpanded(second.getId(), false);

		MapView shown = MapRoots.reveal(tree, view, shared);
		assertEquals(day, shown.getDeadline());
		assertEquals(second.getId(), shown.getRootId());
		assertTrue(MapGraph.build(tree, shown).contains(shared.getId()));

		// Utan filter gäller första föräldern, som förut.
		assertEquals(first.getId(), MapRoots.reveal(tree, view.withDeadline(null), shared).getRootId());
	}

	@Test
	public void revealTurnsOffFiltersThatHideTheGoal()
	{
		LocalDate day = LocalDate.of(2026, 12, 31);
		dated(add(null, "Dated"), day);
		Goal other = add(null, "Other");
		Goal child = add(other, "Child");
		Goal finished = done(add(other, "Finished"));
		MapView view = MapView.allGoals().withDeadline(day).withHideCompleted(true);

		MapView shown = MapRoots.reveal(tree, view, child);
		assertNull(shown.getDeadline());
		assertTrue(shown.isHideCompleted());
		assertTrue(MapGraph.build(tree, shown).contains(child.getId()));

		shown = MapRoots.reveal(tree, view, finished);
		assertFalse(shown.isHideCompleted());
		assertTrue(MapGraph.build(tree, shown).contains(finished.getId()));
	}

	private static Goal dated(Goal goal, LocalDate date)
	{
		goal.setDeadline(date);
		return goal;
	}

	private Goal add(Goal parent, String title)
	{
		Goal goal = new Goal(title);
		tree.add(parent == null ? null : parent.getId(), goal);
		return goal;
	}

	private static Goal done(Goal goal)
	{
		goal.markCompleted(true, 1L);
		return goal;
	}
}
