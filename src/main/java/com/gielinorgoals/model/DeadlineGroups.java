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

import java.time.LocalDate;
import java.util.*;
import javax.annotation.Nullable;
import lombok.*;

/**
 * Rotmålen i Active-fliken, grupperade efter sina egna slutdatum (D53). Bara en vy: den sparade
 * ordningen ändras aldrig härifrån.
 */
@Value
public class DeadlineGroups {
	public enum Kind {
		OVERDUE,
		DATE,
		NO_DEADLINE,
		COMPLETED
	}

	Kind kind;
	// Bara för DATE.
	@Nullable
	LocalDate date;
	List<Goal> goals;

	/**
	 * Grupperna i visningsordning, utan tomma. Tom lista när inget mål har något datum: då visas
	 * målen utan rubriker, som om datum inte fanns.
	 */
	public static List<DeadlineGroups> of(GoalTree tree, LocalDate today) {
		if (!tree.hasDeadlines()) {
			return List.of();
		}
		List<Goal> overdue = new ArrayList<>();
		SortedMap<LocalDate, List<Goal>> dated = new TreeMap<>();
		List<Goal> undated = new ArrayList<>();
		List<Goal> completed = new ArrayList<>();
		for (Goal goal : tree.getRoots()) {
			LocalDate date = goal.getDeadline();
			(goal.isCompleted() ? completed : date == null ? undated : date.isBefore(today) ? overdue
				: dated.computeIfAbsent(date, key -> new ArrayList<>())).add(goal);
		}
		// Stabil sortering: mål med samma datum behåller sin egen ordning.
		overdue.sort(Comparator.comparing(Goal::getDeadline));

		List<DeadlineGroups> groups = new ArrayList<>();
		groups.add(new DeadlineGroups(Kind.OVERDUE, null, overdue));
		dated.forEach((date, goals) -> groups.add(new DeadlineGroups(Kind.DATE, date, goals)));
		groups.add(new DeadlineGroups(Kind.NO_DEADLINE, null, undated));
		groups.add(new DeadlineGroups(Kind.COMPLETED, null, completed));
		groups.removeIf(group -> group.goals.isEmpty());
		return groups;
	}

	/**
	 * Samma grupp har samma nyckel även när målen i den ändras.
	 */
	public Object getKey() {
		return date != null ? date : kind;
	}

	/**
	 * T.ex. "31 Dec 2026, 4 days left (3)".
	 */
	public String title(LocalDate today) {
		String name = kind == Kind.OVERDUE ? "Overdue" : kind == Kind.NO_DEADLINE ? "No deadline"
			: kind == Kind.COMPLETED ? "Completed"
			: Deadlines.format(date) + ", " + Deadlines.daysText(date, today);
		return name + " (" + goals.size() + ")";
	}
}
