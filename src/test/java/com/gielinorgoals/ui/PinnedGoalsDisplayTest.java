package com.gielinorgoals.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * Visningsläget för fästa mål: raderna lämnas bara vidare när något ändrats, och klara mål
 * pulsar (och ligger kvar en stund om de lossats).
 */
public class PinnedGoalsDisplayTest
{
	private static final String PROFILE = "profile";

	private long now = 10_000L;
	private final List<Integer> scheduled = new ArrayList<>();
	private final List<List<PinnedRow>> published = new ArrayList<>();
	// Rader för mål som inte är fästa, som pluginet skulle bygga dem.
	private final Map<String, PinnedRow> unpinned = new HashMap<>();
	private PinnedGoalsDisplay display;

	@Before
	public void setUp()
	{
		display = new PinnedGoalsDisplay(() -> now, scheduled::add);
		display.addListener(published::add);
	}

	@Test
	public void unchangedRowsAreNotPublishedAgain()
	{
		display.update(PROFILE, List.of(row("a", 10, false)), unpinned::get);
		List<PinnedRow> first = display.getRows();
		int count = display.getPublishCount();

		// Ett nytt spelläge där inget fäst mål ändrats, t.ex. XP i en annan skill.
		display.update(PROFILE, List.of(row("a", 10, false)), unpinned::get);

		assertEquals(count, display.getPublishCount());
		assertSame(first, display.getRows());
		assertEquals(1, published.size());
	}

	@Test
	public void changedProgressIsPublished()
	{
		display.update(PROFILE, List.of(row("a", 10, false)), unpinned::get);
		display.update(PROFILE, List.of(row("a", 11, false)), unpinned::get);

		assertEquals(2, published.size());
		assertEquals("11", display.getRows().get(0).getValue());
	}

	@Test
	public void completedPinnedGoalPulsesAndStaysWhenNotUnpinned()
	{
		display.update(PROFILE, List.of(row("a", 99, false)), unpinned::get);
		display.update(PROFILE, List.of(row("a", 100, true)), unpinned::get);

		PinnedRow shown = display.getRows().get(0);
		assertTrue(shown.isCompleted());
		assertEquals(now, shown.getPulseStart());
		assertFalse(shown.isLeaving());
		assertEquals(List.of(PinnedGoalsDisplay.CELEBRATE_MS), scheduled);

		now += PinnedGoalsDisplay.CELEBRATE_MS;
		display.expire();
		assertEquals(1, display.getRows().size());
		assertEquals(0, display.getRows().get(0).getPulseStart());
	}

	@Test
	public void completedGoalThatWasUnpinnedStaysDuringPulseInItsPlace()
	{
		display.update(PROFILE, List.of(row("a", 1, false), row("b", 99, false), row("c", 1, false)), unpinned::get);

		// unpinCompleted lossade b när det klarades.
		unpinned.put("b", row("b", 100, true));
		display.update(PROFILE, List.of(row("a", 1, false), row("c", 1, false)), unpinned::get);

		List<PinnedRow> rows = display.getRows();
		assertEquals(List.of("a", "b", "c"), ids(rows));
		assertTrue(rows.get(1).isLeaving());
		assertTrue(rows.get(1).isCompleted());
		assertEquals(now, rows.get(1).getPulseStart());

		now += PinnedGoalsDisplay.CELEBRATE_MS - 1;
		display.expire();
		assertEquals(3, display.getRows().size());

		now += 1;
		display.expire();
		assertEquals(List.of("a", "c"), ids(display.getRows()));
	}

	@Test
	public void firstSyncAfterLoginIsQuiet()
	{
		display.update(PROFILE, List.of(row("a", 99, false), row("b", 99, false)), unpinned::get);

		// Vid inloggning: a klarades offline och ligger kvar (config av), b lossades (config på).
		unpinned.put("b", row("b", 100, true));
		display.update(PROFILE, List.of(row("a", 100, true)), unpinned::get, true);

		assertEquals(List.of("a"), ids(display.getRows()));
		assertEquals(0, display.getRows().get(0).getPulseStart());
		assertTrue(scheduled.isEmpty());
	}

	@Test
	public void goalDeletedDuringPulseDisappearsAtOnce()
	{
		display.update(PROFILE, List.of(row("a", 99, false), row("b", 1, false)), unpinned::get);
		unpinned.put("a", row("a", 100, true));
		display.update(PROFILE, List.of(row("b", 1, false)), unpinned::get);
		assertEquals(List.of("a", "b"), ids(display.getRows()));

		unpinned.remove("a");
		display.update(PROFILE, List.of(row("b", 1, false)), unpinned::get);

		assertEquals(List.of("b"), ids(display.getRows()));
	}

	@Test
	public void manuallyUnpinnedOrRemovedGoalDisappearsAtOnce()
	{
		display.update(PROFILE, List.of(row("a", 1, false), row("b", 1, false)), unpinned::get);
		unpinned.put("a", row("a", 1, false));

		// a lossades för hand, b togs bort (ingen rad).
		display.update(PROFILE, List.of(), unpinned::get);

		assertTrue(display.getRows().isEmpty());
		assertTrue(scheduled.isEmpty());
	}

	@Test
	public void profileSwitchNeverPulses()
	{
		display.update(PROFILE, List.of(row("a", 1, false)), unpinned::get);
		unpinned.put("a", row("a", 100, true));

		display.update("other", List.of(row("x", 100, true)), unpinned::get);

		assertEquals(List.of("x"), ids(display.getRows()));
		assertEquals(0, display.getRows().get(0).getPulseStart());
		assertTrue(scheduled.isEmpty());
	}

	@Test
	public void firstUpdateNeverPulses()
	{
		display.update(PROFILE, List.of(row("a", 100, true)), unpinned::get);
		assertEquals(0, display.getRows().get(0).getPulseStart());
	}

	@Test
	public void clearEmptiesRows()
	{
		display.update(PROFILE, List.of(row("a", 1, false)), unpinned::get);
		display.clear();
		assertTrue(display.getRows().isEmpty());
		assertTrue(published.get(published.size() - 1).isEmpty());
	}

	private static PinnedRow row(String id, long current, boolean completed)
	{
		return PinnedRow.builder()
			.goalId(id)
			.title(id.toUpperCase())
			.value(String.valueOf(current))
			.shortValue(current + "%")
			.fraction(current / 100.0)
			.extraLines(List.of())
			.completed(completed)
			.tooltip(id)
			.build();
	}

	private static List<String> ids(List<PinnedRow> rows)
	{
		List<String> ids = new ArrayList<>();
		rows.forEach(row -> ids.add(row.getGoalId()));
		return ids;
	}
}
