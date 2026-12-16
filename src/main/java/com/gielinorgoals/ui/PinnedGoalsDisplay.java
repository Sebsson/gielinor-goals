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
package com.gielinorgoals.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import javax.annotation.Nullable;
import lombok.Getter;

/**
 * Det som visas för fästa mål (D20): raderna från {@link PinnedRows} plus visningsläget, dvs.
 * ✓-pulsen när ett fäst mål klaras och raden för ett klart mål som just lossats, som ligger kvar
 * under pulsen. Raderna lämnas vidare bara när de faktiskt ändrats, så att overlayen och
 * infoboxarna inte görs om vid varje uppdatering. Används bara på EDT.
 */
public final class PinnedGoalsDisplay
{
	// Hur länge ett klart mål pulsar, och ligger kvar om det lossats.
	public static final int CELEBRATE_MS = 3000;

	private final LongSupplier clock;
	// Ber om ett anrop till expire() efter så många ms.
	private final IntConsumer scheduleExpiry;
	private final List<Consumer<List<PinnedRow>>> listeners = new ArrayList<>();

	@Getter
	private List<PinnedRow> rows = Collections.emptyList();
	// Antal gånger nya rader lämnats vidare; för tester.
	@Getter
	private int publishCount;

	// Senaste fästa rader (utan de som är på väg bort) och vilken profil de hör till.
	@Nullable
	private List<PinnedRow> lastPinned;
	@Nullable
	private String profileKey;
	// Mål-id → när pulsen började.
	private final Map<String, Long> pulses = new HashMap<>();
	// Klara mål som just lossats → raden och platsen de stod på.
	private final Map<String, Leaving> leaving = new LinkedHashMap<>();

	private static final class Leaving
	{
		final PinnedRow row;
		final int index;

		Leaving(PinnedRow row, int index)
		{
			this.row = row;
			this.index = index;
		}
	}

	public PinnedGoalsDisplay(LongSupplier clock, IntConsumer scheduleExpiry)
	{
		this.clock = clock;
		this.scheduleExpiry = scheduleExpiry;
	}

	public void addListener(Consumer<List<PinnedRow>> listener)
	{
		listeners.add(listener);
	}

	/**
	 * Nya rader efter en ändring i målen.
	 *
	 * @param pinned        de fästa målens rader i ordning
	 * @param rowOfUnpinned rad för ett mål som inte längre är fäst, null om målet är borta
	 */
	public void update(@Nullable String profileKey, List<PinnedRow> pinned, Function<String, PinnedRow> rowOfUnpinned)
	{
		update(profileKey, pinned, rowOfUnpinned, false);
	}

	/**
	 * @param quiet true under första synken efter inloggning: mål som klarades offline pulsar
	 *              inte och lossade mål försvinner direkt (som popupen, D2)
	 */
	public void update(@Nullable String profileKey, List<PinnedRow> pinned, Function<String, PinnedRow> rowOfUnpinned,
		boolean quiet)
	{
		long now = clock.getAsLong();
		boolean comparable = lastPinned != null && Objects.equals(profileKey, this.profileKey);
		if (!comparable)
		{
			// Första gången och efter profilbyte finns inget att jämföra med, så inget pulsar.
			pulses.clear();
			leaving.clear();
		}
		else
		{
			Set<String> ids = new HashSet<>();
			pinned.forEach(row -> ids.add(row.getGoalId()));
			Map<String, PinnedRow> before = new HashMap<>();
			for (int i = 0; i < lastPinned.size(); i++)
			{
				PinnedRow old = lastPinned.get(i);
				before.put(old.getGoalId(), old);
				if (!quiet && !ids.contains(old.getGoalId()) && !old.isCompleted())
				{
					// Lossat för att det klarades (unpinCompleted): ligger kvar under pulsen.
					PinnedRow now0 = rowOfUnpinned.apply(old.getGoalId());
					if (now0 != null && now0.isCompleted())
					{
						leaving.put(old.getGoalId(), new Leaving(now0, i));
						startPulse(old.getGoalId(), now);
					}
				}
			}
			for (PinnedRow row : pinned)
			{
				PinnedRow old = before.get(row.getGoalId());
				if (!quiet && row.isCompleted() && old != null && !old.isCompleted())
				{
					startPulse(row.getGoalId(), now);
				}
			}
			leaving.keySet().removeAll(ids);
			// Ett mål som tas bort under pulsen försvinner direkt.
			leaving.keySet().removeIf(id -> rowOfUnpinned.apply(id) == null);
		}
		this.profileKey = profileKey;
		lastPinned = pinned;
		publish(now);
	}

	/**
	 * Tar bort pulser och lossade rader vars tid gått ut.
	 */
	public void expire()
	{
		long now = clock.getAsLong();
		pulses.values().removeIf(start -> now - start >= CELEBRATE_MS);
		leaving.keySet().removeIf(id -> !pulses.containsKey(id));
		if (lastPinned != null)
		{
			publish(now);
		}
	}

	/**
	 * Glöm allt, t.ex. när pluginet stängs av.
	 */
	public void clear()
	{
		pulses.clear();
		leaving.clear();
		lastPinned = null;
		profileKey = null;
		if (!rows.isEmpty())
		{
			rows = Collections.emptyList();
			publishCount++;
			listeners.forEach(listener -> listener.accept(rows));
		}
	}

	private void startPulse(String goalId, long now)
	{
		pulses.put(goalId, now);
		scheduleExpiry.accept(CELEBRATE_MS);
	}

	private void publish(long now)
	{
		List<PinnedRow> out = new ArrayList<>();
		for (PinnedRow row : lastPinned)
		{
			out.add(withPulse(row, false));
		}
		for (Leaving gone : leaving.values())
		{
			out.add(Math.min(gone.index, out.size()), withPulse(gone.row, true));
		}
		List<PinnedRow> next = Collections.unmodifiableList(out);
		if (next.equals(rows))
		{
			return;
		}
		rows = next;
		publishCount++;
		listeners.forEach(listener -> listener.accept(rows));
	}

	private PinnedRow withPulse(PinnedRow row, boolean isLeaving)
	{
		Long start = pulses.get(row.getGoalId());
		long pulseStart = start == null ? 0 : start;
		if (row.getPulseStart() == pulseStart && row.isLeaving() == isLeaving)
		{
			return row;
		}
		return row.toBuilder().pulseStart(pulseStart).leaving(isLeaving).build();
	}
}
