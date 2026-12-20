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
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import net.runelite.client.config.ConfigManager;

/**
 * Fönstret med äventyrsdagboken. Som kartan finns det bara ett: "Journal" visar det eller tar fram
 * det befintliga, stängning döljer det och pluginet disposar det vid avstängning. EDT.
 */
public final class JournalWindow extends JFrame
{
	private static final int SAVE_DELAY_MS = 500;

	private final GielinorGoalsConfig config;
	private final ConfigManager configManager;
	private final JournalPanel panel;
	private final Timer saveTimer;

	public JournalWindow(GoalManager goalManager, Supplier<JournalView> views, JournalDays.Names names,
		GielinorGoalsConfig config, ConfigManager configManager, BufferedImage windowIcon)
	{
		super("Gielinor Goals - Adventure journal");
		this.config = config;
		this.configManager = configManager;
		setIconImage(windowIcon);
		setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
		panel = new JournalPanel(goalManager, views, names);
		setContentPane(panel);

		saveTimer = new Timer(SAVE_DELAY_MS, e -> saveBounds());
		saveTimer.setRepeats(false);
		addComponentListener(new ComponentAdapter()
		{
			@Override
			public void componentMoved(ComponentEvent e)
			{
				saveTimer.restart();
			}

			@Override
			public void componentResized(ComponentEvent e)
			{
				saveTimer.restart();
			}
		});
		addWindowListener(new WindowAdapter()
		{
			@Override
			public void windowClosing(WindowEvent e)
			{
				saveBounds();
			}
		});

		Rectangle saved = GoalMapWindow.parseBounds(config.journalWindowBounds());
		if (saved != null && GoalMapWindow.onScreen(saved))
		{
			setBounds(saved);
		}
		else
		{
			setSize(new Dimension(700, 680));
			setLocationRelativeTo(null);
		}
	}

	/**
	 * Visar fönstret med det nyaste överst, eller tar fram det om det redan är öppet.
	 */
	public void open()
	{
		boolean wasOpen = isVisible();
		setVisible(true);
		if (getExtendedState() == ICONIFIED)
		{
			setExtendedState(NORMAL);
		}
		toFront();
		requestFocus();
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

	/**
	 * Stänger fönstret för gott, t.ex. när pluginet stängs av.
	 */
	public void close()
	{
		saveTimer.stop();
		if (isVisible())
		{
			saveBounds();
		}
		dispose();
	}

	private void saveBounds()
	{
		if (!isDisplayable() || getExtendedState() != NORMAL)
		{
			return;
		}
		Rectangle b = getBounds();
		String value = b.x + "," + b.y + "," + b.width + "," + b.height;
		if (!value.equals(config.journalWindowBounds()))
		{
			configManager.setConfiguration(GielinorGoalsConfig.GROUP,
				GielinorGoalsConfig.JOURNAL_WINDOW_BOUNDS_KEY, value);
		}
	}
}
