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

import java.util.function.LongSupplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.GameState;

/**
 * Tidsfönstret för första synken efter inloggning, världsbyte, profilbyte eller att
 * pluginet slås på. Mål som klaras inom fönstret klarades troligen offline: de får
 * ingen popup och deras datum markeras som ungefärligt.
 * Första synken kommer i flera steg (skills, föremål, quests, diaries) under de
 * första sekunderna, så fönstret gäller en stund och inte bara en batch.
 *
 * <p>Spelet går också LOGGED_IN → LOADING → LOGGED_IN vid varje regionladdning (teleport,
 * dungeon, regiongräns). Det är ingen ny inloggning, så fönstret startar inte då.
 */
@Singleton
public class InitialSync
{
	public static final long WINDOW_MS = 10_000;

	private final LongSupplier clock;

	// Sätts från både klienttråden och EDT.
	private volatile long activeUntil;

	// Om nästa LOGGED_IN är en riktig inloggning, ett världsbyte eller en återanslutning. Klienttråden.
	private boolean awaitingLogin = true;

	@Inject
	InitialSync()
	{
		this(System::currentTimeMillis);
	}

	public InitialSync(LongSupplier clock)
	{
		this.clock = clock;
	}

	public void start()
	{
		activeUntil = clock.getAsLong() + WINDOW_MS;
	}

	/**
	 * När pluginet slås på (klienttråden). Är man redan inloggad är nästa LOGGED_IN en regionladdning.
	 */
	public void onStartUp(boolean loggedIn)
	{
		awaitingLogin = !loggedIn;
	}

	/**
	 * Startar fönstret vid LOGGED_IN efter inloggning, världsbyte eller återanslutning,
	 * men inte efter en vanlig regionladdning. Klienttråden.
	 *
	 * @return true om fönstret startades, alltså om det här var en ny inloggning
	 */
	public boolean onGameStateChanged(GameState state)
	{
		switch (state)
		{
			case LOGIN_SCREEN:
			case LOGGING_IN:
			case HOPPING:
			case CONNECTION_LOST:
				awaitingLogin = true;
				return false;
			case LOGGED_IN:
				if (!awaitingLogin)
				{
					return false;
				}
				awaitingLogin = false;
				start();
				return true;
			default:
				return false;
		}
	}

	public boolean isActive()
	{
		return clock.getAsLong() < activeUntil;
	}
}
