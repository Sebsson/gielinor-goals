package com.gielinorgoals.tracking;

import java.util.Map;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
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
	public void capsizedBoatLosesItsCargo()
	{
		Map<Integer, Integer> varbits = Map.of(
			VarbitID.SAILING_BOAT_2_PORT, 254, VarbitID.SAILING_BOAT_2_STORED_HP, 0,
			// Ute till sjöss med skrov kvar, respektive i hamn utan sparad hp.
			VarbitID.SAILING_BOAT_3_PORT, 254, VarbitID.SAILING_BOAT_3_STORED_HP, 50,
			VarbitID.SAILING_BOAT_4_PORT, 7, VarbitID.SAILING_BOAT_4_STORED_HP, 0);

		assertEquals(InventoryID.SAILING_BOAT_2_CARGOHOLD,
			CargoHold.capsized(VarbitID.SAILING_BOAT_2_STORED_HP, varbits::get));
		assertEquals(InventoryID.SAILING_BOAT_2_CARGOHOLD,
			CargoHold.capsized(VarbitID.SAILING_BOAT_2_PORT, varbits::get));
		assertEquals(-1, CargoHold.capsized(VarbitID.SAILING_BOAT_3_PORT, varbits::get));
		assertEquals(-1, CargoHold.capsized(VarbitID.SAILING_BOAT_4_PORT, varbits::get));
		assertEquals(-1, CargoHold.capsized(VarbitID.SAILING_BOAT_SPAWNED, varbits::get));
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
