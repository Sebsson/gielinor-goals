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
import javax.swing.JLabel;
import javax.swing.plaf.basic.BasicLabelUI;
import net.runelite.client.ui.*;
import net.runelite.client.ui.components.ProgressBar;

/**
 * Progressbaren på en rad i Active och Ready. RuneLites stapel delar bredden lika mellan en
 * vänster, en mittersta och en höger text; här används bara den mittersta och får hela bredden (#28).
 */
class RowProgressBar extends ProgressBar {
	// Upplösning (promille).
	private static final int STEPS = 1000;
	// Vit text med svart kontur syns på alla färger i skalan och över gränsen till den tomma delen.
	private static final BasicLabelUI OUTLINED = new BasicLabelUI() {
		@Override
		protected void paintEnabledText(JLabel label, Graphics g, String text, int x, int y) {
			g.setColor(Color.BLACK);
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					g.drawString(text, x + dx, y + dy);
				}
			}
			g.setColor(label.getForeground());
			g.drawString(text, x, y);
		}
	};

	private final JLabel center;
	private GoalProgress progress;

	RowProgressBar() {
		// CardLayout lägger alla synliga texter över hela stapeln. Sidotexterna är tomma och syns inte.
		setLayout(new CardLayout());
		setLeftLabel("");
		setRightLabel("");
		setMaximumValue(STEPS);
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setPreferredSize(new Dimension(0, 12));
		center = (JLabel) getComponent(1);
		center.setUI(OUTLINED);
		// setUI byter ut typsnittet mot temats.
		center.setFont(FontManager.getRunescapeSmallFont());
	}

	/**
	 * Raderna har bara en stapel för mål som inte är klara, så färgen är aldrig den för klara mål.
	 */
	void setProgress(GoalProgress progress) {
		this.progress = progress;
		setValue((int) Math.round(progress.fraction() * STEPS));
		setForeground(ProgressColors.color(progress.fraction(), false));
		fitLabel();
	}

	@Override
	public void doLayout() {
		fitLabel();
		super.doLayout();
	}

	// Procenten visas bara när hela texten och konturen får plats; annars finns den i hover-texten.
	private void fitLabel() {
		if (progress == null) {
			return;
		}
		String full = progress.labelWithPercent();
		boolean fits = getWidth() == 0 || center.getFontMetrics(center.getFont()).stringWidth(full) + 2 <= getWidth();
		setCenterLabel(fits ? full : progress.getLabel());
	}
}
