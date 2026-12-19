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

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/**
 * Plank sackens innehåll, ett antal per planksort i varbits. Räknas oavsett var säcken finns,
 * precis som rune pouchen: varbitarna hör till spelaren och inte till föremålet.
 */
final class PlankSack
{
	private static final int[][] VARBIT_TO_PLANK = {
		{VarbitID.PLANK_SACK_PLAIN, ItemID.WOODPLANK},
		{VarbitID.PLANK_SACK_OAK, ItemID.PLANK_OAK},
		{VarbitID.PLANK_SACK_TEAK, ItemID.PLANK_TEAK},
		{VarbitID.PLANK_SACK_MAHOGANY, ItemID.PLANK_MAHOGANY},
		{VarbitID.PLANK_SACK_CAMPHOR, ItemID.PLANK_CAMPHOR},
		{VarbitID.PLANK_SACK_IRONWOOD, ItemID.PLANK_IRONWOOD},
		{VarbitID.PLANK_SACK_ROSEWOOD, ItemID.PLANK_ROSEWOOD},
	};

	private PlankSack()
	{
	}

	static boolean isVarbit(int varbitId)
	{
		for (int[] entry : VARBIT_TO_PLANK)
		{
			if (entry[0] == varbitId)
			{
				return true;
			}
		}
		return false;
	}

	static Map<Integer, Long> contents(IntUnaryOperator varbits)
	{
		Map<Integer, Long> contents = new HashMap<>();
		for (int[] entry : VARBIT_TO_PLANK)
		{
			int quantity = varbits.applyAsInt(entry[0]);
			if (quantity > 0)
			{
				contents.put(entry[1], (long) quantity);
			}
		}
		return contents;
	}
}
