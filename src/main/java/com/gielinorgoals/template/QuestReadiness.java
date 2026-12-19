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
package com.gielinorgoals.template;

import com.gielinorgoals.model.AccountLevels;
import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalTree;
import com.gielinorgoals.model.QuestRequirement;
import com.gielinorgoals.model.RequirementCheck;
import com.gielinorgoals.model.SkillRequirement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;

/**
 * Kontrollerar ett quest-måls krav i {@link QuestRequirementsDb} mot spelläget: skills, quest
 * points och tidigare quests (bara de direkta; ett klart quest har sina egna krav uppfyllda).
 * Ett redan påbörjat quest blockeras aldrig, men det som saknas följer med.
 * <p>
 * Skills jämförs med den riktiga nivån. Ett boostbart krav räknas också som saknat, men märks
 * "(boostable)", eftersom databasen inte säger hur mycket som går att boosta. Har användaren själv
 * bockat av ett nivåmål som täcker kravet räknas det som uppfyllt. Det som inte går
 * att läsa (före inloggning, quest som saknas i databasen) blir okänt, aldrig uppfyllt.
 */
public final class QuestReadiness implements Function<Goal, RequirementCheck>
{
	private final QuestRequirementsDb db;
	private final GameData data;
	// Quest-mål som är klara i listan; används när spelet inte har sagt något om questet.
	private final Set<Integer> completedQuestGoals = new HashSet<>();
	// Högsta klara nivåmålet per skill. Är nivån inte nådd har användaren bockat av det själv, alltså
	// tänkt boosta; det gäller bara krav som går att boosta.
	private final Map<Skill, Long> completedLevelGoals = new EnumMap<>(Skill.class);

	public QuestReadiness(QuestRequirementsDb db, GameData data, GoalTree tree)
	{
		this.db = db;
		this.data = data;
		tree.forEach(goal ->
		{
			if (goal.isCompleted() && goal.getRequirement() instanceof QuestRequirement)
			{
				completedQuestGoals.add(((QuestRequirement) goal.getRequirement()).getQuestId());
			}
			else if (goal.isCompleted() && goal.getRequirement() instanceof SkillRequirement)
			{
				SkillRequirement skill = (SkillRequirement) goal.getRequirement();
				if (skill.getMode() == SkillRequirement.Mode.LEVEL)
				{
					completedLevelGoals.merge(skill.getSkill(), skill.getTarget(), Math::max);
				}
			}
		});
	}

	@Override
	public RequirementCheck apply(Goal goal)
	{
		if (!(goal.getRequirement() instanceof QuestRequirement))
		{
			return RequirementCheck.NOT_APPLICABLE;
		}
		int questId = ((QuestRequirement) goal.getRequirement()).getQuestId();
		QuestRequirementsDb.Entry entry = db.get(questId);
		if (entry == null)
		{
			return RequirementCheck.of(List.of(), List.of("No requirement data for this quest"));
		}

		List<RequirementCheck.Missing> missing = new ArrayList<>();
		List<String> unknown = new ArrayList<>();
		for (QuestRequirementsDb.SkillReq req : entry.getSkills())
		{
			checkSkill(req, missing, unknown);
		}
		if (entry.getQuestPoints() != null)
		{
			checkNumber(entry.getQuestPoints(), data.getQuestPoints(), entry.getQuestPoints() + " quest points",
				missing, unknown);
		}
		for (QuestRequirementsDb.Ref ref : entry.getQuests())
		{
			QuestState state = state(ref.getId());
			if (state == null)
			{
				unknown.add(ref.getName());
			}
			else if (state != QuestState.FINISHED)
			{
				missing.add(new RequirementCheck.Missing(ref.getName(), null));
			}
		}
		for (QuestRequirementsDb.Partial partial : entry.getPartial())
		{
			checkPartial(partial, missing, unknown);
		}
		RequirementCheck check = RequirementCheck.of(missing, unknown);
		return data.getQuestState(questId) == QuestState.IN_PROGRESS ? check.started() : check;
	}

	private void checkSkill(QuestRequirementsDb.SkillReq req, List<RequirementCheck.Missing> missing, List<String> unknown)
	{
		Skill skill = QuestChains.skill(req.getSkill());
		if (skill == null)
		{
			unknown.add(req.getLevel() + " " + req.getSkill());
			return;
		}
		if (req.isBoostable() && completedLevelGoals.getOrDefault(skill, 0L) >= req.getLevel())
		{
			return;
		}
		checkNumber(req.getLevel(), AccountLevels.realLevel(data, skill),
			req.getLevel() + " " + skill.getName() + (req.isBoostable() ? " (boostable)" : ""), missing, unknown);
	}

	// have är -1 när värdet inte är läst.
	private static void checkNumber(int needed, int have, String text, List<RequirementCheck.Missing> missing,
		List<String> unknown)
	{
		if (have < 0)
		{
			unknown.add(text);
		}
		else if (have < needed)
		{
			missing.add(new RequirementCheck.Missing(text, "you have " + have));
		}
	}

	// "Started X" går att avgöra från questets status. Andra delkrav ("up until ...") är kända
	// bara när questet är klart eller inte påbörjat.
	private void checkPartial(QuestRequirementsDb.Partial partial, List<RequirementCheck.Missing> missing,
		List<String> unknown)
	{
		QuestState state = state(partial.getId());
		if (state == QuestState.NOT_STARTED)
		{
			missing.add(new RequirementCheck.Missing(partial.getText(), null));
		}
		else if (state == null
			|| state == QuestState.IN_PROGRESS && !partial.getText().equals("Started " + partial.getName()))
		{
			unknown.add(partial.getText());
		}
	}

	private QuestState state(int questId)
	{
		QuestState state = data.getQuestState(questId);
		return state == null && completedQuestGoals.contains(questId) ? QuestState.FINISHED : state;
	}

	/**
	 * Quests vars status behövs för att kontrollera ett quest-mål, så att de läses från spelet.
	 */
	public static Set<Integer> prerequisites(QuestRequirementsDb db, int questId)
	{
		Set<Integer> ids = new HashSet<>();
		QuestRequirementsDb.Entry entry = db.get(questId);
		if (entry != null)
		{
			entry.getQuests().forEach(ref -> ids.add(ref.getId()));
			entry.getPartial().forEach(partial -> ids.add(partial.getId()));
		}
		return ids;
	}
}
