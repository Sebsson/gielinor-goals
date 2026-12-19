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

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Typnamnen sparas i JSON och får därför aldrig bytas utan migrering.
 */
@Getter
@RequiredArgsConstructor
public enum RequirementType
{
	SKILL(SkillRequirement.class),
	ITEM(ItemRequirement.class),
	QUEST(QuestRequirement.class),
	DIARY(DiaryRequirement.class),
	COMBAT_ACHIEVEMENT(CombatAchievementRequirement.class),
	TOTAL_LEVEL(TotalLevelRequirement.class),
	COMBAT_LEVEL(CombatLevelRequirement.class),
	QUEST_POINTS(QuestPointsRequirement.class),
	KILL_COUNT(KillCountRequirement.class),
	POINTS(PointsRequirement.class),
	COLLECTION_LOG_ITEM(CollectionLogItemRequirement.class),
	COLLECTION_LOG_COUNT(CollectionLogCountRequirement.class);

	private final Class<? extends Requirement> implementation;
}
