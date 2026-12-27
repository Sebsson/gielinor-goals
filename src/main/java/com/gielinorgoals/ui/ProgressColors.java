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

import java.awt.Color;
import net.runelite.client.ui.ColorScheme;

/**
 * Den enda färgskalan för progress (D54): orange till och med halvvägs, sedan mot gult vid 75 % och
 * mot dämpat grönt vid 100 %. Klargrönt visas bara för mål som är klara.
 */
final class ProgressColors {
	private static final Color ORANGE = new Color(230, 150, 30);
	private static final Color YELLOW = new Color(214, 190, 40);
	private static final Color MUTED_GREEN = new Color(128, 168, 62);
	// Färdig skala i promille, så att overlays inte skapar en färg per bildruta.
	private static final int STEPS = 1000;
	private static final Color[] SCALE = new Color[STEPS + 1];

	static {
		for (int i = 0; i <= STEPS; i++) {
			double fraction = (double) i / STEPS;
			SCALE[i] = fraction <= 0.5 ? ORANGE
				: fraction <= 0.75 ? mix(ORANGE, YELLOW, (fraction - 0.5) * 4)
				: mix(YELLOW, MUTED_GREEN, (fraction - 0.75) * 4);
		}
	}

	private ProgressColors() {
	}

	/**
	 * @param completed om målet är klart, inte bara om dess siffror är uppfyllda
	 */
	static Color color(double fraction, boolean completed) {
		return completed ? ColorScheme.PROGRESS_COMPLETE_COLOR
			: SCALE[(int) Math.round(Math.max(0, Math.min(1, fraction)) * STEPS)];
	}

	private static Color mix(Color from, Color to, double part) {
		return new Color(mix(from.getRed(), to.getRed(), part), mix(from.getGreen(), to.getGreen(), part),
			mix(from.getBlue(), to.getBlue(), part));
	}

	private static int mix(int from, int to, double part) {
		return (int) Math.round(from + (to - from) * part);
	}
}
