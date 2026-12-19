package com.gielinorgoals.tracking;

import net.runelite.api.gameval.InventoryID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CargoHoldTest
{
	@Test
	public void aboardOwnBoatGivesThatBoatsHold()
	{
		assertEquals(InventoryID.SAILING_BOAT_1_CARGOHOLD, CargoHold.containerFor(1, 1));
		assertEquals(InventoryID.SAILING_BOAT_5_CARGOHOLD, CargoHold.containerFor(1, 5));
	}

	@Test
	public void onLandOrWithoutBoatGivesNothing()
	{
		assertEquals(-1, CargoHold.containerFor(0, 3));
		assertEquals(-1, CargoHold.containerFor(1, 0));
		assertEquals(-1, CargoHold.containerFor(1, 6));
	}

	@Test
	public void holdIsRecognizedWithAndWithoutFlag()
	{
		assertTrue(CargoHold.isCargoHold(InventoryID.SAILING_BOAT_2_CARGOHOLD));
		assertTrue(CargoHold.isCargoHold(InventoryID.SAILING_BOAT_2_CARGOHOLD | CargoHold.NOT_OWN_INVENTORY));
		assertFalse(CargoHold.isCargoHold(InventoryID.BANK));
		assertFalse(CargoHold.isCargoHold(InventoryID.SAILING_TRAWLING_NET));
	}
}
