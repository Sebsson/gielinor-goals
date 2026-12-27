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

import com.gielinorgoals.GielinorGoalsConfig;
import com.gielinorgoals.model.NextGoals;
import java.awt.*;
import java.util.*;
import java.util.List;
import javax.inject.*;
import lombok.*;
import net.runelite.api.*;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.overlay.*;
import net.runelite.client.ui.overlay.components.*;

/**
 * Visar nästa mål i spelet. Raderna räknas ut på EDT när målen ändras och lämnas hit
 * som en oföränderlig lista, så att render (som körs varje frame) inte gör något arbete.
 */
@Singleton
public class NextGoalOverlay extends OverlayPanel {
	private static final int WIDTH = 190;

	private final Client client;
	private final GielinorGoalsConfig config;

	@Setter
	private volatile NextGoals.View view = NextGoals.View.EMPTY;

	// Värdena som får plats, för senaste vyn, typsnittet och bredden. Klienttråden.
	@Getter(AccessLevel.PACKAGE)
	private final List<String> values = new ArrayList<>();
	private NextGoals.View fittedView;
	private Font fittedFont;
	private int fittedWidth;

	@Inject
	NextGoalOverlay(Client client, GielinorGoalsConfig config) {
		this.client = client;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE, "Gielinor Goals overlay");
	}

	@Override
	public Dimension render(Graphics2D graphics) {
		NextGoals.View current = view;
		if (!config.showOverlay() || current.getEntries().isEmpty() || client.getGameState() != GameState.LOGGED_IN) {
			return null;
		}

		panelComponent.setPreferredSize(new Dimension(WIDTH, 0));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text(current.getTitle())
			.color(ColorScheme.BRAND_ORANGE)
			.build());

		fitValues(current, graphics);
		for (int i = 0; i < values.size(); i++) {
			NextGoals.Entry entry = current.getEntries().get(i);
			panelComponent.getChildren().add(LineComponent.builder()
				.left(entry.getTitle())
				.right(values.get(i) == null ? "" : values.get(i))
				.rightColor(ProgressColors.color(entry.getFraction(), false))
				.build());
		}
		return super.render(graphics);
	}

	// Räknas om bara när vyn, typsnittet eller bredden ändrats.
	void fitValues(NextGoals.View current, Graphics2D graphics) {
		// Spelaren kan ha ändrat overlayens storlek; då används den bredden i stället för WIDTH.
		int width = getPreferredSize() == null ? WIDTH : getPreferredSize().width;
		if (current == fittedView && graphics.getFont().equals(fittedFont) && width == fittedWidth) {
			return;
		}
		fittedView = current;
		fittedFont = graphics.getFont();
		fittedWidth = width;
		values.clear();
		for (NextGoals.Entry entry : current.getEntries()) {
			values.add(PinnedGoalsOverlay.fitValue(entry.getTitle(), entry.getProgressLabel(), entry.getCompactLabel(),
				width - 2 * ComponentConstants.STANDARD_BORDER, graphics.getFontMetrics()));
		}
	}
}
