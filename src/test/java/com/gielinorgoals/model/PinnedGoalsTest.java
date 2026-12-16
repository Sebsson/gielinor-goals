package com.gielinorgoals.model;

import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PinnedGoalsTest
{
	@Test
	public void pinsInOrderAndRejectsDuplicates()
	{
		PinnedGoals pinned = new PinnedGoals();
		assertEquals(PinnedGoals.PinResult.PINNED, pinned.pin("a"));
		assertEquals(PinnedGoals.PinResult.PINNED, pinned.pin("b"));
		assertEquals(PinnedGoals.PinResult.ALREADY_PINNED, pinned.pin("a"));
		assertEquals(List.of("a", "b"), pinned.getIds());
	}

	@Test
	public void sixthPinIsRejected()
	{
		PinnedGoals pinned = new PinnedGoals();
		for (int i = 0; i < PinnedGoals.MAX; i++)
		{
			assertEquals(PinnedGoals.PinResult.PINNED, pinned.pin("g" + i));
		}
		assertEquals(PinnedGoals.PinResult.LIMIT_REACHED, pinned.pin("sixth"));
		assertEquals(PinnedGoals.MAX, pinned.size());
		assertFalse(pinned.contains("sixth"));

		// Efter en lossning finns plats igen.
		assertTrue(pinned.unpin("g2"));
		assertEquals(PinnedGoals.PinResult.PINNED, pinned.pin("sixth"));
		assertEquals(List.of("g0", "g1", "g3", "g4", "sixth"), pinned.getIds());
	}

	@Test
	public void unpinOfUnknownIdChangesNothing()
	{
		PinnedGoals pinned = new PinnedGoals(List.of("a"));
		assertFalse(pinned.unpin("b"));
		assertEquals(List.of("a"), pinned.getIds());
	}

	@Test
	public void moveIsClampedToEnds()
	{
		PinnedGoals pinned = new PinnedGoals(List.of("a", "b", "c"));
		assertTrue(pinned.move("c", -1));
		assertEquals(List.of("a", "c", "b"), pinned.getIds());
		assertTrue(pinned.move("a", 10));
		assertEquals(List.of("c", "b", "a"), pinned.getIds());
		assertFalse(pinned.move("c", -1));
		assertFalse(pinned.move("missing", 1));
	}

	@Test
	public void savedListDropsDuplicatesBlanksAndExtras()
	{
		PinnedGoals pinned = new PinnedGoals(Arrays.asList("a", null, "", "a", "b", "c", "d", "e", "f"));
		assertEquals(List.of("a", "b", "c", "d", "e"), pinned.getIds());
	}

	@Test
	public void retainOnlyReportsChange()
	{
		PinnedGoals pinned = new PinnedGoals(List.of("a", "b"));
		assertFalse(pinned.retainOnly(id -> true));
		assertTrue(pinned.retainOnly("b"::equals));
		assertEquals(List.of("b"), pinned.getIds());
	}
}
