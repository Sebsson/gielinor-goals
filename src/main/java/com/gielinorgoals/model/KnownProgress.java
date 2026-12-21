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

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import lombok.Getter;
import lombok.Setter;
import net.runelite.api.Skill;

/**
 * Senast kända läge för ett konto, sparat mellan inloggningarna. Det gör att "känt inte klart" går att
 * skilja från "okänt": bara det som en gång lästs som inte klart kan senare bli en milstolpe.
 * Används bara på klienttråden.
 */
@Getter
public class KnownProgress
{
	/**
	 * Saker som är klara eller inte, per id. Ett klart id blir aldrig ej klart igen.
	 */
	public static class Flags
	{
		private final Set<Integer> open = new TreeSet<>();
		private final Set<Integer> done = new TreeSet<>();

		public Flags()
		{
		}

		public Flags(Collection<Integer> open, Collection<Integer> done)
		{
			this.done.addAll(done);
			this.open.addAll(open);
			this.open.removeAll(done);
		}

		public Set<Integer> getOpen()
		{
			return Collections.unmodifiableSet(open);
		}

		public Set<Integer> getDone()
		{
			return Collections.unmodifiableSet(done);
		}

		public boolean isEmpty()
		{
			return open.isEmpty() && done.isEmpty();
		}

		/**
		 * @param reading id → klart; id:n som saknas är okända och ändras inte
		 * @return de som var kända som ej klara och nu är klara
		 */
		public Set<Integer> update(Map<Integer, Boolean> reading)
		{
			Set<Integer> completed = new TreeSet<>();
			reading.forEach((id, complete) ->
			{
				if (done.contains(id))
				{
					return;
				}
				if (!complete)
				{
					open.add(id);
					return;
				}
				done.add(id);
				if (open.remove(id))
				{
					completed.add(id);
				}
			});
			return completed;
		}
	}

	private final Flags quests;
	// Per varbit.
	private final Flags diaries;
	private final Flags combatTiers;
	private final Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
	// Föremål som är kända som saknade i collection loggen. De loggade finns i collectionLogCache.
	private final Set<Integer> missingLogItems;
	// Inloggningar i rad där en skill låg under sin kända nivå, och när den senaste räknades.
	@Setter
	private int lowStatLogins;
	@Setter
	private long lastLowStatLogin;

	public KnownProgress()
	{
		this(new Flags(), new Flags(), new Flags(), Collections.emptyMap(), Collections.emptySet());
	}

	public KnownProgress(Flags quests, Flags diaries, Flags combatTiers, Map<Skill, Integer> levels,
		Collection<Integer> missingLogItems)
	{
		this.quests = quests;
		this.diaries = diaries;
		this.combatTiers = combatTiers;
		this.levels.putAll(levels);
		this.missingLogItems = new TreeSet<>(missingLogItems);
	}
}
