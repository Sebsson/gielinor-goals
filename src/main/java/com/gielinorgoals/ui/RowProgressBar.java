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

import com.gielinorgoals.model.GoalProgress;
import java.awt.*;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.components.ProgressBar;

/**
 * Progressbaren på en rad i Active och Ready. RuneLites stapel delar bredden lika mellan en
 * vänster, en mittersta och en höger text; här används bara den mittersta och får hela bredden (#28).
 */
class RowProgressBar extends ProgressBar {
	// Upplösning (promille).
	private static final int STEPS = 1000;

	RowProgressBar() {
		// CardLayout lägger alla synliga texter över hela stapeln. Sidotexterna är tomma och syns inte.
		setLayout(new CardLayout());
		setLeftLabel("");
		setRightLabel("");
		setMaximumValue(STEPS);
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setPreferredSize(new Dimension(0, 12));
	}

	void setProgress(GoalProgress progress, Color color) {
		setValue((int) Math.round(progress.fraction() * STEPS));
		setCenterLabel(progress.getLabel());
		setForeground(color);
	}

	static Color color(GoalProgress progress) {
		return progress.isComplete() ? ColorScheme.PROGRESS_COMPLETE_COLOR : ColorScheme.PROGRESS_INPROGRESS_COLOR;
	}
}
