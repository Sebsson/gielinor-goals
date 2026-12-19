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
package com.gielinorgoals;

import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.ReadyGoals;
import com.gielinorgoals.template.QuestReadiness;
import com.gielinorgoals.template.QuestRequirementsDb;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Det gemensamma urvalet av mål som går att göra nu, för fliken Ready, overlayn och kartan.
 * Räknas om högst en gång per ändring i målen eller spelläget. Används på EDT.
 */
@Singleton
public class ReadyGoalsSource
{
	private final GoalManager goalManager;
	private final QuestRequirementsDb questRequirements;

	// Vad urvalet senast räknades för.
	private long revision;
	@Nullable
	private GameData data;
	private ReadyGoals current = ReadyGoals.EMPTY;

	@Inject
	public ReadyGoalsSource(GoalManager goalManager, QuestRequirementsDb questRequirements)
	{
		this.goalManager = goalManager;
		this.questRequirements = questRequirements;
	}

	public ReadyGoals get()
	{
		// Spellägen är oföränderliga, så samma objekt betyder samma värden.
		GameData now = goalManager.getCurrentGameData();
		if (now != data || goalManager.getRevision() != revision)
		{
			current = ReadyGoals.build(goalManager.getTree(),
				new QuestReadiness(questRequirements, now, goalManager.getTree()));
			data = now;
			revision = goalManager.getRevision();
		}
		return current;
	}
}
