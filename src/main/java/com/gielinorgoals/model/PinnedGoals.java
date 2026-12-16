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
package com.gielinorgoals.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * Mål som är fästa på skärmen, i visningsordning, för en profil. Bara id:n lagras; målen
 * slås upp i grafen. Högst {@link #MAX} samtidigt. Används bara på EDT.
 */
public class PinnedGoals
{
	public static final int MAX = 5;

	public enum PinResult
	{
		PINNED,
		ALREADY_PINNED,
		// Redan MAX fästa mål.
		LIMIT_REACHED,
		// Klara mål går inte att fästa.
		COMPLETED,
		// Målet finns inte eller listan går inte att ändra (ingen profil, skrivskyddad fil).
		UNAVAILABLE
	}

	private final List<String> ids = new ArrayList<>();

	public PinnedGoals()
	{
	}

	/**
	 * Från sparad data: dubbletter och tomma id:n hoppas över, och bara de första
	 * {@link #MAX} behålls.
	 */
	public PinnedGoals(Collection<String> saved)
	{
		for (String id : saved)
		{
			if (id != null && !id.isEmpty() && !ids.contains(id) && ids.size() < MAX)
			{
				ids.add(id);
			}
		}
	}

	public List<String> getIds()
	{
		return Collections.unmodifiableList(ids);
	}

	public boolean contains(String id)
	{
		return ids.contains(id);
	}

	public boolean isEmpty()
	{
		return ids.isEmpty();
	}

	public int size()
	{
		return ids.size();
	}

	/**
	 * Lägger målet sist. Kontrollerar bara dubbletter och maxgränsen; om målet finns och
	 * är klart avgör {@code GoalManager}.
	 */
	public PinResult pin(String id)
	{
		if (ids.contains(id))
		{
			return PinResult.ALREADY_PINNED;
		}
		if (ids.size() >= MAX)
		{
			return PinResult.LIMIT_REACHED;
		}
		ids.add(id);
		return PinResult.PINNED;
	}

	public boolean unpin(String id)
	{
		return ids.remove(id);
	}

	/**
	 * Flyttar målet {@code delta} steg (negativt = uppåt), begränsat till listans ändar.
	 *
	 * @return false om målet inte är fäst eller redan står längst upp/ner
	 */
	public boolean move(String id, int delta)
	{
		int from = ids.indexOf(id);
		if (from < 0)
		{
			return false;
		}
		int to = Math.max(0, Math.min(ids.size() - 1, from + delta));
		if (to == from)
		{
			return false;
		}
		ids.remove(from);
		ids.add(to, id);
		return true;
	}

	/**
	 * Lossar alla mål som inte uppfyller {@code keep}, t.ex. borttagna eller klara mål.
	 *
	 * @return true om något lossades
	 */
	public boolean retainOnly(Predicate<String> keep)
	{
		return ids.removeIf(keep.negate());
	}
}
