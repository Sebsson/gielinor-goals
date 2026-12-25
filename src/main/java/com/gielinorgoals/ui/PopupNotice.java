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
package com.gielinorgoals.ui;

import java.awt.image.BufferedImage;
import javax.annotation.Nullable;
import lombok.*;

/**
 * En färdig notis: all text är förberedd när den skapas, så att overlayens render()
 * bara behöver rita. Ikonen kan laddas asynkront och sätts då i efterhand.
 */
@Getter
@RequiredArgsConstructor
public class PopupNotice {
	public static final int NO_SOUND = -1;
	// Huvudmålets ljud väntar så länge, så att det inte krockar med spelets eget ljud.
	static final long ROOT_SOUND_DELAY_MS = 1000;

	private final String title;
	private final String name;
	// Extra rad, t.ex. progress i föräldern; null om den inte ska visas.
	@Nullable
	private final String detail;
	// Om notisen har en ikon (som kanske inte har laddats än), så att platsen reserveras.
	private final boolean hasIcon;
	private final boolean root;
	// Ett huvudmål med delmål: större ruta och kraftigare ram (D51).
	private final boolean large;
	private final int soundId;
	private final long holdMs;

	@Setter
	@Nullable
	private volatile BufferedImage icon;
	// Målet notisen gäller, för "Show on map" i popupens meny.
	@Getter
	@Setter
	@Nullable
	private volatile String goalId;

	// Sätts av kön när notisen börjar visas; bara läst/skriven under köns lås eller på klienttråden.
	private long shownAt = -1;
	private boolean soundPending;
	// Egen tidsstämpel, eftersom hold() flyttar shownAt.
	private long soundAt;

	// Storlek räknas ut av overlayen vid första framen och sparas här.
	int width = -1;
	int height;

	/**
	 * Håller notisen helt synlig: flyttar starttiden så att den ligger kvar i början av
	 * visningstiden, efter intoningen. Används medan muspekaren är över den.
	 */
	void hold(long now) {
		if (now - shownAt > NotificationQueue.FADE_IN_MS) {
			shownAt = now - NotificationQueue.FADE_IN_MS;
		}
	}

	void markShown(long now) {
		shownAt = now;
		soundPending = soundId != NO_SOUND;
		soundAt = now + (root ? ROOT_SOUND_DELAY_MS : 0);
	}

	/**
	 * @return true en enda gång, när det är dags att spela notisens ljud
	 */
	boolean takeSound(long now) {
		boolean due = soundPending && now >= soundAt;
		soundPending &= !due;
		return due;
	}
}
