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

import java.util.Collections;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;

/**
 * Räknar ut vad som lämnats in via en deposit box, så att det kan läggas till i bankcachen.
 * Banken själv kan inte läsas där, men det som försvinner ur inventory och utrustning medan
 * deposit box-interfacet är öppet hamnar i banken.
 * <p>
 * Jämförelsen görs per tick på inventory och utrustning tillsammans, så att ett föremål som
 * flyttas mellan dem i samma tick inte räknas som inlämnat. Klienttråden.
 */
class DepositBox
{
	// Så länge det kan ta innan ett klick på Fill märks i inventory, i ticks.
	private static final int FILL_TICKS = 3;

	// Inventory + utrustning före tickets första ändring medan interfacet var öppet; null = ingen ändring.
	@Nullable
	private Map<Integer, Long> carriedBefore;
	// Stängs interfacet direkt efter klicket kommer ändringen först efteråt; den hör ändå till inlämningen.
	private boolean openLastTick;
	// Ticks kvar då minskningar inte räknas som inlämnade.
	private int ignoredTicks;

	/**
	 * Anropas innan inventory eller utrustning ändras.
	 *
	 * @param carried ger inventory + utrustning före ändringen; anropas bara när det behövs
	 */
	void beforeCarriedChange(Supplier<Map<Integer, Long>> carried, boolean open)
	{
		if (carriedBefore == null && (open || openLastTick))
		{
			carriedBefore = carried.get();
		}
	}

	/**
	 * Föremål är på väg från inventory till en förvaring. De närmaste tickens minskningar räknas inte som
	 * inlämnade: hellre för lågt tills banken öppnas än samma föremål två gånger.
	 */
	void ignoreNextTicks()
	{
		ignoredTicks = FILL_TICKS;
	}

	/**
	 * @param carried ger inventory + utrustning nu; anropas bara när det behövs
	 * @return det som lämnats in sedan förra ticket
	 */
	Map<Integer, Long> onGameTick(Supplier<Map<Integer, Long>> carried, boolean open)
	{
		openLastTick = open;
		if (ignoredTicks > 0)
		{
			ignoredTicks--;
			carriedBefore = null;
		}
		if (carriedBefore == null)
		{
			return Collections.emptyMap();
		}
		Map<Integer, Long> deposited = ItemTracker.excess(carriedBefore, carried.get());
		carriedBefore = null;
		return deposited;
	}

	void reset()
	{
		carriedBefore = null;
		openLastTick = false;
		ignoredTicks = 0;
	}
}
