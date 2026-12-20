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
package com.gielinorgoals.journal;

import javax.annotation.Nullable;
import lombok.Value;
import net.runelite.api.Skill;

/**
 * En händelse i dagboken: en milstolpe eller ett klart mål, eller båda om de gäller samma sak.
 */
@Value
class JournalEvent
{
	enum Kind
	{
		QUEST,
		DIARY,
		COMBAT_TIER,
		LEVEL,
		LOG_ITEM,
		GOAL
	}

	/**
	 * Vad tiden betyder. I ordning efter hur mycket den säger.
	 */
	enum Timing
	{
		// Hände då.
		EXACT,
		// Hände någon gång innan, medan pluginet inte såg det.
		AWAY,
		// Ett mål som visade sig redan vara klart.
		FOUND,
		// Ett mål utan datum.
		UNDATED
	}

	// Samma nyckel = samma händelse.
	String key;
	Kind kind;
	Timing timing;
	// 0 för UNDATED.
	long time;
	// Om den kommer från spelet och inte bara från ett mål.
	boolean milestone;
	// Namnet så som det står i en mening; för LEVEL används skill och level.
	String name;
	@Nullable
	Skill skill;
	int level;
}
