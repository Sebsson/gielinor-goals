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

import lombok.*;

/**
 * Oföränderlig ögonblicksbild av hur långt ett automatiskt mål har kommit.
 */
@Value
@AllArgsConstructor
public class GoalProgress {
	long current;
	long target;
	boolean complete;
	// Kort text för progressbaren, t.ex. "57/70" eller "1.2M/13M".
	String label;
	// Nivåmål: stapeln visar XP, så texten säger också hur stor andel det är (D54).
	boolean showPercent;

	public GoalProgress(long current, long target, boolean complete, String label) {
		this(current, target, complete, label, false);
	}

	/**
	 * Andel klar mellan 0 och 1.
	 */
	public double fraction() {
		if (complete || target <= 0) {
			return complete ? 1.0 : 0.0;
		}
		return Math.max(0.0, Math.min(1.0, (double) current / target));
	}

	/**
	 * Hela procent, avrundat nedåt. Aldrig 100, eftersom procenten bara visas för mål som inte är klara.
	 */
	public int percent() {
		return target <= 0 ? 0 : (int) Math.max(0, Math.min(99, current * 100 / target));
	}

	/**
	 * Texten med procent för nivåmål, t.ex. "83/90 (50%)"; annars samma som {@link #getLabel()}.
	 */
	public String labelWithPercent() {
		return label + percentSuffix();
	}

	public String percentSuffix() {
		return showPercent && !complete ? " (" + percent() + "%)" : "";
	}
}
