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

import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;
import javax.annotation.Nullable;

/**
 * Reglerna för slutdatum (D53), utan Swing och utan egen klocka: dagens datum skickas in.
 * Ett datum gäller hela dagen, så ett mål är försenat först dagen efter. Klara mål är aldrig försenade.
 */
public final class Deadlines {
	public enum State {
		// Klart; datumet är bara information.
		DONE,
		LATER,
		// Från tre dagar före till och med själva dagen.
		SOON,
		OVERDUE
	}

	private static final int SOON_DAYS = 3;
	// Så många redan använda datum får plats i snabbvalen, de tidigaste först.
	private static final int MAX_USED_PICKS = 12;
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

	private Deadlines() {
	}

	/**
	 * Läser ett datum skrivet som {@code 2026-12-31}; null om texten är något annat eller dagen inte finns.
	 */
	@Nullable
	public static LocalDate parse(String text) {
		try {
			// ISO-formatet tillåter också längre årtal med tecken framför.
			return text.length() == 10 ? LocalDate.parse(text) : null;
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	/**
	 * @param goal ett mål med datum
	 */
	public static State state(Goal goal, LocalDate today) {
		return goal.isCompleted() ? State.DONE : state(goal.getDeadline(), today);
	}

	/**
	 * Läget för ett datum som något ännu inte klart mål har.
	 */
	public static State state(LocalDate date, LocalDate today) {
		long days = ChronoUnit.DAYS.between(today, date);
		return days < 0 ? State.OVERDUE : days <= SOON_DAYS ? State.SOON : State.LATER;
	}

	/**
	 * T.ex. "31 Dec 2026".
	 */
	public static String format(LocalDate date) {
		return DATE.format(date);
	}

	/**
	 * T.ex. "4 days left", "today" eller "1 day overdue".
	 */
	public static String daysText(LocalDate date, LocalDate today) {
		long days = ChronoUnit.DAYS.between(today, date);
		if (days == 0) {
			return "today";
		}
		long count = Math.abs(days);
		return count + (count == 1 ? " day " : " days ") + (days < 0 ? "overdue" : "left");
	}

	/**
	 * Raden om målets datum, t.ex. "Due 31 Dec 2026, 4 days left". Ett klart mål har inga dagar kvar.
	 */
	public static String describe(Goal goal, LocalDate today) {
		return "Due " + format(goal.getDeadline())
			+ (goal.isCompleted() ? "" : ", " + daysText(goal.getDeadline(), today));
	}

	/**
	 * Datumen som finns på målen, tidigast först.
	 *
	 * @param openOnly bara datum från mål som inte är klara
	 */
	public static SortedSet<LocalDate> used(GoalTree tree, boolean openOnly) {
		SortedSet<LocalDate> dates = new TreeSet<>();
		tree.forEach(goal -> {
			if (goal.getDeadline() != null && !(openOnly && goal.isCompleted())) {
				dates.add(goal.getDeadline());
			}
		});
		return dates;
	}

	/**
	 * Snabbvalen när ett datum sätts, med sina texter. Samma datum finns bara en gång, med den första texten.
	 */
	public static Map<LocalDate, String> quickPicks(GoalTree tree, LocalDate today) {
		Map<LocalDate, String> picks = new LinkedHashMap<>();
		addPick(picks, "This week", today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)));
		addPick(picks, "This month", today.with(TemporalAdjusters.lastDayOfMonth()));
		addPick(picks, "This year", today.with(TemporalAdjusters.lastDayOfYear()));
		used(tree, true).stream().filter(date -> !picks.containsKey(date)).limit(MAX_USED_PICKS)
			.forEach(date -> picks.put(date, format(date)));
		return picks;
	}

	private static void addPick(Map<LocalDate, String> picks, String name, LocalDate date) {
		picks.putIfAbsent(date, name + " (" + format(date) + ")");
	}

	/**
	 * Gällande datum per mål: det tidigaste av målets eget datum och datumen på alla mål ovanför det
	 * som inte är klara, via alla föräldrar. Mål utan datum saknas. Varje mål räknas en gång.
	 */
	public static Map<String, LocalDate> effective(GoalTree tree) {
		Map<String, LocalDate> effective = new HashMap<>();
		if (used(tree, true).isEmpty()) {
			return effective;
		}
		List<Goal> goals = tree.flatten();
		Map<String, List<Goal>> parents = new HashMap<>();
		for (Goal goal : goals) {
			goal.getChildIds().forEach(id -> parents.computeIfAbsent(id, key -> new ArrayList<>()).add(goal));
		}
		Map<String, Optional<LocalDate>> above = new HashMap<>();
		for (Goal goal : goals) {
			LocalDate date = earliest(goal.getDeadline(), above(goal, parents, above));
			if (date != null) {
				effective.put(goal.getId(), date);
			}
		}
		return effective;
	}

	@Nullable
	private static LocalDate above(Goal goal, Map<String, List<Goal>> parents, Map<String, Optional<LocalDate>> memo) {
		Optional<LocalDate> known = memo.get(goal.getId());
		if (known != null) {
			return known.orElse(null);
		}
		LocalDate date = null;
		for (Goal parent : parents.getOrDefault(goal.getId(), List.of())) {
			// Ett klart mål kräver inget längre, men målen ovanför det kan göra det.
			date = earliest(date, parent.isCompleted() ? null : parent.getDeadline());
			date = earliest(date, above(parent, parents, memo));
		}
		memo.put(goal.getId(), Optional.ofNullable(date));
		return date;
	}

	@Nullable
	private static LocalDate earliest(@Nullable LocalDate a, @Nullable LocalDate b) {
		return a == null || b != null && b.isBefore(a) ? b : a;
	}

	/**
	 * Det mål bland {@code parents} och allt ovanför dem som har det tidigaste datumet före {@code date},
	 * eller null. Klara mål räknas inte.
	 */
	@Nullable
	public static Goal earlierAbove(GoalTree tree, List<Goal> parents, LocalDate date) {
		Goal earliest = null;
		Set<Goal> visited = new HashSet<>();
		Deque<Goal> pending = new ArrayDeque<>(parents);
		while (!pending.isEmpty()) {
			Goal goal = pending.pop();
			if (!visited.add(goal)) {
				continue;
			}
			if (!goal.isCompleted() && goal.getDeadline() != null
				&& goal.getDeadline().isBefore(earliest == null ? date : earliest.getDeadline())) {
				earliest = goal;
			}
			pending.addAll(tree.getParents(goal.getId()));
		}
		return earliest;
	}
}
