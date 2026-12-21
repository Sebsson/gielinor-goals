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
import net.runelite.api.gameval.VarbitID;

/**
 * Nivåerna för combat achievements, som nås med poäng. Namnen sparas i dagboken (catier:HARD)
 * och får inte bytas.
 */
@Getter
@RequiredArgsConstructor
public enum CombatAchievementTier
{
	EASY("Easy", VarbitID.CA_TIER_STATUS_EASY),
	MEDIUM("Medium", VarbitID.CA_TIER_STATUS_MEDIUM),
	HARD("Hard", VarbitID.CA_TIER_STATUS_HARD),
	ELITE("Elite", VarbitID.CA_TIER_STATUS_ELITE),
	MASTER("Master", VarbitID.CA_TIER_STATUS_MASTER),
	GRANDMASTER("Grandmaster", VarbitID.CA_TIER_STATUS_GRANDMASTER);

	private final String displayName;
	// 0 = inte nådd, 1 = nådd men belöningen inte hämtad, högre = hämtad.
	private final int statusVarbit;
}
