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
import java.awt.Dimension;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import javax.swing.JFrame;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import net.runelite.client.config.ConfigManager;

/**
 * Ett eget fönster som minns plats och storlek. Det finns bara ett av varje: stängning döljer det
 * och pluginet disposar det vid avstängning. EDT.
 */
abstract class SavedBoundsWindow extends JFrame
{
	private static final int SAVE_DELAY_MS = 500;

	private final ConfigManager configManager;
	private final String boundsKey;
	private final Supplier<String> savedBounds;
	private final Timer saveTimer;

	/**
	 * @param boundsKey konfignyckeln som platsen sparas i
	 * @param savedBounds läser samma nyckel
	 */
	SavedBoundsWindow(String title, BufferedImage windowIcon, ConfigManager configManager, String boundsKey,
		Supplier<String> savedBounds)
	{
		super(title);
		this.configManager = configManager;
		this.boundsKey = boundsKey;
		this.savedBounds = savedBounds;
		setIconImage(windowIcon);
		setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);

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
				onHide();
			}
		});
	}

	/**
	 * Anropas när användaren stänger fönstret och när pluginet stängs av.
	 */
	void onHide()
	{
	}

	/**
	 * Visar fönstret, eller tar fram det om det redan är öppet.
	 */
	void bringToFront()
	{
		setVisible(true);
		if (getExtendedState() == ICONIFIED)
		{
			setExtendedState(NORMAL);
		}
		toFront();
		requestFocus();
	}

	/**
	 * Stänger fönstret för gott, t.ex. när pluginet stängs av.
	 */
	public void close()
	{
		saveTimer.stop();
		onHide();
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
		if (!value.equals(savedBounds.get()))
		{
			configManager.setConfiguration(GielinorGoalsConfig.GROUP, boundsKey, value);
		}
	}

	// Sparad position används bara om den syns på någon skärm, t.ex. inte om en skärm kopplats ur.
	void restoreBounds(Dimension defaultSize)
	{
		Rectangle saved = parseBounds(savedBounds.get());
		if (saved != null && onScreen(saved))
		{
			setBounds(saved);
			return;
		}
		setSize(defaultSize);
		setLocationRelativeTo(null);
	}

	@Nullable
	static Rectangle parseBounds(@Nullable String value)
	{
		if (value == null || value.isEmpty())
		{
			return null;
		}
		String[] parts = value.split(",");
		if (parts.length != 4)
		{
			return null;
		}
		try
		{
			Rectangle bounds = new Rectangle(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()),
				Integer.parseInt(parts[2].trim()), Integer.parseInt(parts[3].trim()));
			return bounds.width >= 300 && bounds.height >= 200 ? bounds : null;
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	static boolean onScreen(Rectangle bounds)
	{
		if (GraphicsEnvironment.isHeadless())
		{
			return false;
		}
		for (GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices())
		{
			Rectangle screen = device.getDefaultConfiguration().getBounds();
			Rectangle overlap = screen.intersection(bounds);
			if (!overlap.isEmpty() && overlap.width >= 100 && overlap.height >= 50)
			{
				return true;
			}
		}
		return false;
	}
}
