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
package com.gielinorgoals.map;

import com.gielinorgoals.model.*;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * Vilka rötter kartan visar, både i rullgardinen "Show" och på kartan med "Alla mål" (D47).
 *
 * <p>Med "Dölj klara" döljs en rot som är klar och vars alla delmål, oavsett utfällning, också
 * är klara. En klar rot med något öppet delmål visas, så att vägen dit finns kvar. Används av
 * {@link MapGraph} och av kartfönstret, så att kartan och "Show" alltid är överens.
 *
 * <p>Med ett valt slutdatum visas bara rötter som själva har det, eller har ett delmål på någon
 * nivå med det (D53). Med "Dölj klara" räknas då bara oklara mål.
 */
public final class MapRoots {
	private MapRoots() {
	}

	/**
	 * Rötterna som visas, i trädets ordning.
	 */
	public static List<Goal> shown(GoalTree tree, boolean hideCompleted, @Nullable LocalDate deadline) {
		Map<String, Boolean> memo = new HashMap<>();
		List<Goal> shown = new ArrayList<>(tree.getRoots());
		shown.removeIf(root -> !hasMatch(tree, root, goal -> !(hideCompleted && goal.isCompleted())
			&& (deadline == null || deadline.equals(goal.getDeadline())), memo));
		return shown;
	}

	/**
	 * Vilken rot som ska väljas i "Show" när {@code wanted} önskas; null betyder "Alla mål".
	 * <ul>
	 * <li>"Alla mål" och en rot som visas behålls.</li>
	 * <li>En dold rot ger nästa rot som visas efter den i trädets ordning, annars "Alla mål".</li>
	 * <li>Ett mål som inte längre är en rot (borttaget eller flyttat) ger den första rot som
	 * visas, annars "Alla mål".</li>
	 * </ul>
	 */
	@Nullable
	public static String select(GoalTree tree, boolean hideCompleted, @Nullable LocalDate deadline,
		@Nullable String wanted) {
		if (wanted == null) {
			return null;
		}
		List<Goal> roots = tree.getRoots();
		List<Goal> shown = shown(tree, hideCompleted, deadline);
		int index = indexOf(roots, wanted);
		if (index < 0) {
			return shown.isEmpty() ? null : shown.get(0).getId();
		}
		for (int i = index; i < roots.size(); i++) {
			if (shown.contains(roots.get(i))) {
				return roots.get(i).getId();
			}
		}
		return null;
	}

	/**
	 * Vyn där målet syns: vägen dit utfälld från en rot som redan visas. "Dölj klara" och
	 * datumfiltret stängs av bara om de döljer målet.
	 */
	public static MapView reveal(GoalTree tree, MapView view, Goal goal) {
		MapView next = goal.isCompleted() ? view.withHideCompleted(false) : view;
		Set<String> reachable = new HashSet<>();
		shown(tree, next.isHideCompleted(), next.getDeadline()).forEach(root -> collect(tree, root, reachable));
		if (!reachable.contains(goal.getId())) {
			next = next.withDeadline(null);
		}

		// En väg uppåt via första föräldern som nås; DAG:en gör att den alltid tar slut i en rot.
		Goal current = goal;
		List<Goal> parents = tree.getParents(goal.getId());
		while (!parents.isEmpty()) {
			current = parents.stream().filter(parent -> reachable.contains(parent.getId())).findFirst()
				.orElse(parents.get(0));
			next = next.withExpanded(current.getId(), true);
			parents = tree.getParents(current.getId());
		}
		return next.withRoot(current.getId());
	}

	private static void collect(GoalTree tree, Goal goal, Set<String> ids) {
		if (ids.add(goal.getId())) {
			tree.getChildren(goal).forEach(child -> collect(tree, child, ids));
		}
	}

	/**
	 * Om målet eller något mål under det uppfyller villkoret. DAG:en gör att rekursionen tar slut.
	 *
	 * @param memo minne som delas mellan anrop med samma villkor i samma genomgång
	 */
	static boolean hasMatch(GoalTree tree, Goal goal, Predicate<Goal> condition, Map<String, Boolean> memo) {
		Boolean known = memo.get(goal.getId());
		if (known != null) {
			return known;
		}
		boolean match = condition.test(goal)
			|| tree.getChildren(goal).stream().anyMatch(child -> hasMatch(tree, child, condition, memo));
		memo.put(goal.getId(), match);
		return match;
	}

	private static int indexOf(List<Goal> roots, String id) {
		for (int i = 0; i < roots.size(); i++) {
			if (Objects.equals(roots.get(i).getId(), id)) {
				return i;
			}
		}
		return -1;
	}
}
