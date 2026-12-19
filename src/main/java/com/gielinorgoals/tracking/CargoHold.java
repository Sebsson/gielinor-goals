/*
 * Copyright (c) 2026, Sebas
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.gielinorgoals.tracking;

import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;

/**
 * Lastrummen på spelarens båtar (Sailing). Innehållet räknas bara medan spelaren är ombord på
 * sin egen båt och cachas inte: på land vet vi inte om lasten finns kvar (båten kan sjunka).
 * <p>
 * Ombord: {@link VarbitID#SAILING_PLAYER_IS_ON_PLAYER_BOAT} = 1. Vilken båt (1–5):
 * {@link VarbitID#SAILING_BOAT_SPAWNED}, båten som ligger ute just nu.
 * <p>
 * Containern uppdateras såvitt känt bara medan lastrummet är öppet; klienten behåller den sedan.
 * Den kan komma både med och utan flaggan {@link #NOT_OWN_INVENTORY}.
 */
final class CargoHold
{
	static final int[] CONTAINERS = {
		InventoryID.SAILING_BOAT_1_CARGOHOLD,
		InventoryID.SAILING_BOAT_2_CARGOHOLD,
		InventoryID.SAILING_BOAT_3_CARGOHOLD,
		InventoryID.SAILING_BOAT_4_CARGOHOLD,
		InventoryID.SAILING_BOAT_5_CARGOHOLD,
	};

	// Serverns flagga på containrar som inte är spelarens eget inventory.
	static final int NOT_OWN_INVENTORY = 0x8000;

	private CargoHold()
	{
	}

	static boolean isCargoHold(int containerId)
	{
		int id = containerId & ~NOT_OWN_INVENTORY;
		for (int container : CONTAINERS)
		{
			if (id == container)
			{
				return true;
			}
		}
		return false;
	}

	static boolean isBoatVarbit(int varbitId)
	{
		return varbitId == VarbitID.SAILING_PLAYER_IS_ON_PLAYER_BOAT || varbitId == VarbitID.SAILING_BOAT_SPAWNED;
	}

	/**
	 * @return lastrummets container-id (utan flagga) för båten spelaren står på, eller -1 om
	 * spelaren inte är ombord på en egen båt
	 */
	static int containerFor(int onPlayerBoat, int spawnedBoat)
	{
		if (onPlayerBoat != 1 || spawnedBoat < 1 || spawnedBoat > CONTAINERS.length)
		{
			return -1;
		}
		return CONTAINERS[spawnedBoat - 1];
	}
}
