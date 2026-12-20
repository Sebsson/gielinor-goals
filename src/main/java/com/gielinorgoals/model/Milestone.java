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

import javax.annotation.Nullable;
import lombok.Value;
import net.runelite.api.Skill;

/**
 * Något kontot har klarat, med eller utan mål: ett quest, en diary, en combat achievement-nivå,
 * en skillnivå eller ett nytt föremål i collection loggen. Nycklarna sparas och har samma form som
 * {@code TemplateKeys}, så att ett mål och en milstolpe för samma sak går att para ihop.
 */
@Value
public class Milestone
{
	public static final int MAX_NAME_LENGTH = 80;
	private static final String KEY_PATTERN =
		"quest:\\d{1,9}|clog:\\d{1,9}|skill:[A-Z_]{1,20}:\\d{1,2}|diary:[A-Z_]{1,20}:[A-Z]{1,12}|catier:[A-Z]{1,12}";

	String key;
	// När det klarades, eller när det upptäcktes om discovered är satt.
	long time;
	// Klarat någon gång medan pluginet inte såg det; tiden säger bara när det märktes.
	boolean discovered;
	// Föremålets namn. Övriga namn går att slå upp från nyckeln även utan inloggning.
	@Nullable
	String name;

	public static String questKey(int questId)
	{
		return "quest:" + questId;
	}

	public static String diaryKey(DiaryArea area, DiaryTier tier)
	{
		return "diary:" + area.name() + ":" + tier.name();
	}

	public static String combatTierKey(CombatAchievementTier tier)
	{
		return "catier:" + tier.name();
	}

	public static String skillKey(Skill skill, int level)
	{
		return "skill:" + skill.name() + ":" + level;
	}

	public static String collectionLogKey(int itemId)
	{
		return "clog:" + itemId;
	}

	public boolean isValid()
	{
		return key != null && key.matches(KEY_PATTERN) && time > 0
			&& (name == null || name.length() <= MAX_NAME_LENGTH);
	}
}
