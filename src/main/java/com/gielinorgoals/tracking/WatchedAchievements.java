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

import com.gielinorgoals.model.CombatAchievementRequirement;
import com.gielinorgoals.model.DiaryRequirement;
import com.gielinorgoals.model.GoalTree;
import com.gielinorgoals.model.KeyRequirements;
import com.gielinorgoals.model.PointsActivity;
import com.gielinorgoals.model.PointsRequirement;
import com.gielinorgoals.model.QuestRequirement;
import com.gielinorgoals.model.Requirement;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.IntFunction;
import lombok.Value;

/**
 * Vilka quests, varbits och CA-uppgifter som har mål och därför behöver läsas.
 * Att bara läsa det som bevakas håller nere antalet quest-script per tick.
 */
@Value
public class WatchedAchievements
{
	public static final WatchedAchievements NONE = new WatchedAchievements(
		Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), Collections.emptySet());

	Set<Integer> questIds;
	Set<Integer> varbits;
	Set<Integer> combatAchievementIds;
	Set<Integer> varps;

	public boolean isEmpty()
	{
		return questIds.isEmpty() && varbits.isEmpty() && combatAchievementIds.isEmpty() && varps.isEmpty();
	}

	private static void watch(Requirement requirement, Set<Integer> quests, Set<Integer> varbits)
	{
		if (requirement instanceof QuestRequirement)
		{
			quests.add(((QuestRequirement) requirement).getQuestId());
		}
		else if (requirement instanceof DiaryRequirement)
		{
			DiaryRequirement diary = (DiaryRequirement) requirement;
			varbits.add(diary.varbit());
			varbits.add(diary.countVarbit());
		}
	}

	public static WatchedAchievements from(GoalTree tree)
	{
		return from(tree, questId -> Collections.emptySet());
	}

	/**
	 * @param prerequisites quests som måste läsas för att avgöra om ett ej klart quest-mål går att göra
	 */
	public static WatchedAchievements from(GoalTree tree, IntFunction<Set<Integer>> prerequisites)
	{
		Set<Integer> quests = new HashSet<>();
		Set<Integer> varbits = new HashSet<>();
		Set<Integer> tasks = new HashSet<>();
		Set<Integer> varps = new HashSet<>();
		tree.forEach(goal ->
		{
			// doneWhen kan peka på ett quest eller en diary som inte är ett eget mål (t.ex.
			// Fairytale II för fairy rings); de läses också, så att nyckeln kan uppfyllas från spelet.
			if (goal.getDoneWhen() != null)
			{
				for (String key : goal.getDoneWhen())
				{
					watch(KeyRequirements.parse(key), quests, varbits);
				}
			}
			Requirement requirement = goal.getRequirement();
			if (requirement instanceof QuestRequirement)
			{
				int questId = ((QuestRequirement) requirement).getQuestId();
				quests.add(questId);
				if (!goal.isCompleted())
				{
					quests.addAll(prerequisites.apply(questId));
				}
			}
			else if (requirement instanceof DiaryRequirement)
			{
				DiaryRequirement diary = (DiaryRequirement) requirement;
				varbits.add(diary.varbit());
				varbits.add(diary.countVarbit());
			}
			else if (requirement instanceof CombatAchievementRequirement)
			{
				tasks.add(((CombatAchievementRequirement) requirement).getTaskId());
			}
			else if (requirement instanceof PointsRequirement)
			{
				// Läses när spelet ändrar en varbit eller varp och vid inloggning, inte varje tick.
				PointsActivity activity = ((PointsRequirement) requirement).getActivity();
				(activity.getSource() == PointsActivity.Source.VARBIT ? varbits : varps).add(activity.getId());
			}
		});
		return new WatchedAchievements(Collections.unmodifiableSet(quests), Collections.unmodifiableSet(varbits),
			Collections.unmodifiableSet(tasks), Collections.unmodifiableSet(varps));
	}
}
