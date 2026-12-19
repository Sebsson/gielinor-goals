package com.gielinorgoals.tracking;

import java.util.Map;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PlankSackTest
{
	@Test
	public void eachVarbitIsOneKindOfPlank()
	{
		Map<Integer, Integer> varbits = Map.of(
			VarbitID.PLANK_SACK_PLAIN, 3, VarbitID.PLANK_SACK_MAHOGANY, 25, VarbitID.PLANK_SACK_ROSEWOOD, 1);

		assertEquals(Map.of(ItemID.WOODPLANK, 3L, ItemID.PLANK_MAHOGANY, 25L, ItemID.PLANK_ROSEWOOD, 1L),
			PlankSack.contents(id -> varbits.getOrDefault(id, 0)));
	}

	@Test
	public void emptySackGivesNothing()
	{
		assertTrue(PlankSack.contents(id -> 0).isEmpty());
	}

	@Test
	public void onlyPlankSackVarbitsAreRecognized()
	{
		assertTrue(PlankSack.isVarbit(VarbitID.PLANK_SACK_OAK));
		assertFalse(PlankSack.isVarbit(VarbitID.RUNE_POUCH_TYPE_1));
	}
}
