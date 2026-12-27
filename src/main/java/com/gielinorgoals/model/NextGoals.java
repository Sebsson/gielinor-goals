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

import java.util.*;
import java.util.function.Function;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * De första målen ur {@link ReadyGoals}, för overlayn och kartans markering. Urvalet och
 * ordningen bestäms där; här väljs bara hur många och hur de visas.
 */
public final class NextGoals {
	/**
	 * Oföränderlig rad för overlayn, så att den kan ritas på klienttråden.
	 */
	@Value
	public static class Entry {
		String title;
		// Null för manuella mål eller när spelets data inte är känd.
		@Nullable
		String progressLabel;
		// Utan procent, när raden är för smal för hela texten.
		@Nullable
		String compactLabel;
		double fraction;
	}

	/**
	 * Det overlayn visar: en rubrik och rader. Utan rader visas ingenting.
	 */
	@Value
	public static class View {
		public static final View EMPTY = new View("", Collections.emptyList());

		String title;
		List<Entry> entries;
	}

	// Krav som får plats på raden för ett blockerat quest.
	private static final int MISSING_LIMIT = 2;

	private NextGoals() {
	}

	/**
	 * Nästa mål. Är inget möjligt enbart för att quests saknar krav visas det första av dem och
	 * vad det behöver, i stället för att overlayn försvinner utan förklaring.
	 */
	public static View view(ReadyGoals ready, Function<String, GoalProgress> progressById, int limit) {
		if (ready.getState() == ReadyGoals.State.ALL_BLOCKED) {
			return blockedView(ready.getBlocked());
		}
		List<Entry> entries = select(ready, progressById, limit);
		return entries.isEmpty() ? View.EMPTY : new View(entries.size() == 1 ? "Next goal" : "Next goals", entries);
	}

	private static View blockedView(List<ReadyGoals.Item> blocked) {
		ReadyGoals.Item first = blocked.get(0);
		List<Entry> entries = new ArrayList<>();
		entries.add(new Entry(first.getGoal().getDisplayTitle(), null, null, 0.0));
		entries.add(new Entry(first.getCheck().missingText(MISSING_LIMIT), null, null, 0.0));
		int more = blocked.size() - 1;
		if (more > 0) {
			entries.add(new Entry("+" + more + (more == 1 ? " more blocked quest" : " more blocked quests"), null, null, 0.0));
		}
		return new View("No goals ready", Collections.unmodifiableList(entries));
	}

	public static List<Entry> select(ReadyGoals ready, Function<String, GoalProgress> progressById, int limit) {
		List<Entry> entries = new ArrayList<>();
		for (Goal goal : selectGoals(ready, limit)) {
			GoalProgress progress = progressById.apply(goal.getId());
			entries.add(new Entry(goal.getDisplayTitle(),
				progress == null ? null : progress.labelWithPercent(),
				progress == null ? null : progress.getLabel(),
				progress == null ? 0.0 : progress.fraction()));
		}
		return Collections.unmodifiableList(entries);
	}

	/**
	 * Samma urval som {@link #select} men som mål, t.ex. för att markera dem på kartan.
	 */
	public static List<Goal> selectGoals(ReadyGoals ready, int limit) {
		List<Goal> goals = new ArrayList<>();
		for (ReadyGoals.Item item : ready.getReady().subList(0, Math.min(limit, ready.getReady().size()))) {
			goals.add(item.getGoal());
		}
		return Collections.unmodifiableList(goals);
	}
}
