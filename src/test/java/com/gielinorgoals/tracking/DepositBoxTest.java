package com.gielinorgoals.tracking;

import com.gielinorgoals.persistence.ContainerCache;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class DepositBoxTest
{
	private static final int SHARK = 385;
	private static final int WHIP = 4151;

	private final DepositBox box = new DepositBox();

	@Test
	public void depositedItemsAreReturnedOnce()
	{
		box.beforeCarriedChange(() -> Map.of(SHARK, 28L, WHIP, 1L), true);

		assertEquals(Map.of(SHARK, 18L), box.onGameTick(() -> Map.of(SHARK, 10L, WHIP, 1L), true));
		assertTrue(box.onGameTick(() -> Map.of(), true).isEmpty());
	}

	@Test
	public void inventoryAndWornInSameTickAreBothDeposited()
	{
		box.beforeCarriedChange(() -> Map.of(SHARK, 5L, WHIP, 1L), true);
		// Andra eventet samma tick: utgångsläget är fortfarande det före den första ändringen.
		box.beforeCarriedChange(() -> Map.of(WHIP, 1L), true);

		assertEquals(Map.of(SHARK, 5L, WHIP, 1L), box.onGameTick(Map::of, true));
	}

	@Test
	public void movingBetweenWornAndInventoryIsNotADeposit()
	{
		box.beforeCarriedChange(() -> Map.of(WHIP, 1L), true);
		box.beforeCarriedChange(Map::of, true);

		assertTrue(box.onGameTick(() -> Map.of(WHIP, 1L), true).isEmpty());
	}

	@Test
	public void changesWithoutDepositBoxAreIgnored()
	{
		box.onGameTick(Map::of, false);
		box.beforeCarriedChange(() -> Map.of(SHARK, 5L), false);

		assertTrue(box.onGameTick(Map::of, false).isEmpty());
	}

	@Test
	public void depositArrivingRightAfterClosingCountsButLaterChangesDoNot()
	{
		box.onGameTick(Map::of, true);
		box.beforeCarriedChange(() -> Map.of(SHARK, 5L), false);
		assertEquals(Map.of(SHARK, 2L), box.onGameTick(() -> Map.of(SHARK, 3L), false));

		box.beforeCarriedChange(() -> Map.of(SHARK, 3L), false);
		assertTrue(box.onGameTick(Map::of, false).isEmpty());
	}

	@Test
	public void resetForgetsPendingDeposit()
	{
		box.onGameTick(Map::of, true);
		box.beforeCarriedChange(() -> Map.of(SHARK, 5L), true);
		box.reset();

		assertTrue(box.onGameTick(Map::of, false).isEmpty());
	}

	@Test
	public void totalIsUnchangedByDeposit()
	{
		Map<Integer, Long> before = Map.of(SHARK, 28L);
		Map<Integer, Long> after = Map.of(SHARK, 1L);
		ContainerCache bank = new ContainerCache(1234L, Map.of(SHARK, 100L));

		box.beforeCarriedChange(() -> before, true);
		ContainerCache updated = bank.withAdded(box.onGameTick(() -> after, true));

		assertEquals(ItemTracker.sum(List.of(before, bank.getItems())),
			ItemTracker.sum(List.of(after, updated.getItems())));
	}

	@Test
	public void fillingAStorageIsNotADeposit()
	{
		DepositBox box = new DepositBox();
		box.onGameTick(Map::of, true);
		box.ignoreNextTicks();
		box.beforeCarriedChange(() -> Map.of(1, 28L), false);
		assertTrue(box.onGameTick(Map::of, false).isEmpty());

		box.onGameTick(Map::of, true);
		box.onGameTick(Map::of, true);
		box.beforeCarriedChange(() -> Map.of(1, 5L), true);
		assertEquals(Map.of(1, 5L), box.onGameTick(Map::of, true));
	}
}
