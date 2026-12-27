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
import java.util.function.Function;
import javax.annotation.Nullable;
import lombok.*;

/**
 * Den enda regeln för vilka mål som går att göra nu. Fliken Ready, overlayn och kartan läser
 * alla härifrån, så att de aldrig säger olika saker.
 * <p>
 * Ett mål är möjligt när det inte är klart, inte är ett rent räknarmål (ett aggregat utan eget
 * krav) och inte har ej klara delmål. Mål vars krav säkert saknas (quests) hamnar i
 * {@link #getBlocked()} i stället. Under ett klart mål letas inget; det som är kvar där behövs inte.
 * <p>
 * Ordningen är prioriteten: närmast gällande slutdatum först ({@link Deadlines#effective}, D53), och
 * annars rötterna i rotlistans ordning och delmålen i förälderns ordning, djupet först. Ett delat
 * mål tas med en gång, under den förälder där det nås först.
 */
@Getter
public final class ReadyGoals {
	public static final ReadyGoals EMPTY =
		new ReadyGoals(Collections.emptyList(), Collections.emptyList(), State.NO_GOALS);

	/**
	 * Grupperna i fliken, i visningsordning.
	 */
	@Getter
	@RequiredArgsConstructor
	public enum Group {
		QUESTS("Quests"),
		SKILLS("Skills"),
		ITEMS("Items"),
		COLLECTION_LOG("Collection log"),
		KILLS("Kills"),
		DIARIES("Diaries"),
		COMBAT_ACHIEVEMENTS("Combat achievements"),
		OTHER("Other");

		private final String label;

		public static Group of(Goal goal) {
			if (goal.getRequirement() == null) {
				return OTHER;
			}
			switch (goal.getRequirement().getType()) {
				case QUEST:
					return QUESTS;
				case SKILL:
					return SKILLS;
				case ITEM:
					return ITEMS;
				case COLLECTION_LOG_ITEM:
				case COLLECTION_LOG_COUNT:
					return COLLECTION_LOG;
				case KILL_COUNT:
					return KILLS;
				case DIARY:
					return DIARIES;
				case COMBAT_ACHIEVEMENT:
					return COMBAT_ACHIEVEMENTS;
				default:
					return OTHER;
			}
		}
	}

	public enum State {
		// Minst ett mål går att göra.
		READY,
		NO_GOALS,
		ALL_DONE,
		// Det finns mål att göra, men allihop saknar krav.
		ALL_BLOCKED,
		// Bara räknarmål utan något konkret att göra återstår.
		ONLY_COUNTERS
	}

	@Value
	public static class Item {
		Goal goal;
		// Föräldern där målet nåddes först och dess förälder; null på rotnivå.
		@Nullable
		Goal parent;
		@Nullable
		Goal grandparent;
		// Övriga föräldrar, i lagringsordning.
		List<Goal> otherParents;
		RequirementCheck check;
	}

	private final List<Item> ready;
	private final List<Item> blocked;
	private final State state;

	private ReadyGoals(List<Item> ready, List<Item> blocked, State state) {
		this.ready = Collections.unmodifiableList(ready);
		this.blocked = Collections.unmodifiableList(blocked);
		this.state = state;
	}

	/**
	 * @param checks kraven för att kunna göra ett mål; anropas bara för mål utan ej klara delmål
	 */
	public static ReadyGoals build(GoalTree tree, Function<Goal, RequirementCheck> checks) {
		Walk walk = new Walk(tree, checks);
		walk.visit(tree.getRoots(), null, null);
		// Stabil sortering: mål med samma datum, eller utan, behåller ordningen ovan.
		Map<String, LocalDate> deadlines = Deadlines.effective(tree);
		Comparator<Item> byDeadline = Comparator.comparing(item -> deadlines.get(item.getGoal().getId()),
			Comparator.nullsLast(Comparator.naturalOrder()));
		walk.ready.sort(byDeadline);
		walk.blocked.sort(byDeadline);

		State state;
		if (!walk.ready.isEmpty()) {
			state = State.READY;
		} else if (!walk.blocked.isEmpty()) {
			state = State.ALL_BLOCKED;
		} else if (tree.isEmpty()) {
			state = State.NO_GOALS;
		} else {
			state = walk.visited.isEmpty() ? State.ALL_DONE : State.ONLY_COUNTERS;
		}
		return new ReadyGoals(walk.ready, walk.blocked, state);
	}

	/**
	 * De möjliga målen per grupp i visningsordning, med samma ordning som i {@link #getReady()} inom gruppen.
	 * Tomma grupper är inte med.
	 */
	public Map<Group, List<Item>> byGroup() {
		Map<Group, List<Item>> groups = new EnumMap<>(Group.class);
		for (Item item : ready) {
			groups.computeIfAbsent(Group.of(item.getGoal()), group -> new ArrayList<>()).add(item);
		}
		return groups;
	}

	private static final class Walk {
		private final GoalTree tree;
		private final Function<Goal, RequirementCheck> checks;
		private final Map<String, List<Goal>> parents = new HashMap<>();
		// Ej klara mål som nåtts; ett delat mål tas bara med första gången.
		private final Set<String> visited = new HashSet<>();
		private final List<Item> ready = new ArrayList<>();
		private final List<Item> blocked = new ArrayList<>();

		private Walk(GoalTree tree, Function<Goal, RequirementCheck> checks) {
			this.tree = tree;
			this.checks = checks;
			// En genomgång för alla föräldrar i stället för en per mål.
			for (Goal goal : tree.flatten()) {
				for (String childId : goal.getChildIds()) {
					parents.computeIfAbsent(childId, id -> new ArrayList<>()).add(goal);
				}
			}
		}

		private void visit(List<Goal> goals, @Nullable Goal parent, @Nullable Goal grandparent) {
			for (Goal goal : goals) {
				if (goal.isCompleted() || !visited.add(goal.getId())) {
					continue;
				}
				List<Goal> children = tree.getChildren(goal);
				if (children.stream().anyMatch(child -> !child.isCompleted())) {
					visit(children, goal, parent);
				} else if (!isPureCounter(goal)) {
					add(goal, parent, grandparent);
				}
			}
		}

		private void add(Goal goal, @Nullable Goal parent, @Nullable Goal grandparent) {
			List<Goal> others = new ArrayList<>(parents.getOrDefault(goal.getId(), List.of()));
			others.remove(parent);
			RequirementCheck check = checks.apply(goal);
			(check.isBlocked() ? blocked : ready).add(new Item(goal, parent, grandparent,
				Collections.unmodifiableList(others), check));
		}
	}

	// Ett räknarmål utan eget krav blir klart av sina delmål; det finns inget att göra i det självt.
	private static boolean isPureCounter(Goal goal) {
		return goal.isAggregate() && goal.getRequirement() == null;
	}
}
