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
import com.gielinorgoals.GoalManager;
import com.gielinorgoals.journal.JournalDays;
import com.gielinorgoals.journal.JournalView;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.function.Supplier;
import net.runelite.client.config.ConfigManager;

/**
 * Fönstret med äventyrsdagboken. Som kartan finns det bara ett: "Journal" visar det eller tar fram
 * det befintliga, stängning döljer det och pluginet disposar det vid avstängning. EDT.
 */
public final class JournalWindow extends SavedBoundsWindow
{
	private final JournalPanel panel;

	public JournalWindow(GoalManager goalManager, Supplier<JournalView> views, JournalDays.Names names,
		GielinorGoalsConfig config, ConfigManager configManager, BufferedImage windowIcon)
	{
		super("Gielinor Goals - Adventure journal", windowIcon, configManager,
			GielinorGoalsConfig.JOURNAL_WINDOW_BOUNDS_KEY, config::journalWindowBounds);
		panel = new JournalPanel(goalManager, views, names);
		setContentPane(panel);
		restoreBounds(new Dimension(700, 680));
	}

	/**
	 * Visar fönstret med det nyaste överst, eller tar fram det om det redan är öppet.
	 */
	public void open()
	{
		boolean wasOpen = isVisible();
		bringToFront();
		refresh();
		if (!wasOpen)
		{
			panel.showNewest();
		}
	}

	public void refresh()
	{
		if (isVisible())
		{
			panel.refresh();
		}
	}
}
