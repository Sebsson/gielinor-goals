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

import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultCaret;
import lombok.Value;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Dagarna i dagboksfönstret, under varandra med radbruten text. All text visas i {@link JTextArea},
 * som aldrig tolkar HTML, eftersom måltitlar kan komma från importerade templates. EDT.
 */
class JournalList extends JComponent implements Scrollable
{
	private static final int PADDING = 16;
	private static final int DAY_GAP = 22;
	private static final int GAP = 6;
	// Längre rader än så är jobbiga att läsa.
	private static final int MAX_TEXT_WIDTH = 640;
	static final float TEXT_SIZE = 14f;

	/**
	 * En dag så som den visas. Lika innehåll ger ingen ny panel.
	 */
	@Value
	static class Entry
	{
		// Känner igen samma dag när innehållet ändras.
		String id;
		String title;
		String text;
		List<String> events;
	}

	private final class DayPanel extends JComponent
	{
		private final Entry entry;
		private final JLabel title;
		private final JTextArea text;
		private final JButton toggle = new JButton();
		private final JTextArea events;
		private int measuredWidth = -1;
		private int measuredHeight;

		private DayPanel(Entry entry)
		{
			this.entry = entry;
			title = new JLabel(entry.getTitle());
			title.setFont(FontManager.getRunescapeBoldFont());
			title.setForeground(ColorScheme.BRAND_ORANGE);
			text = textArea(entry.getText(), TEXT_SIZE);
			text.setForeground(ColorScheme.TEXT_COLOR);
			events = textArea(String.join("\n", entry.getEvents()), TEXT_SIZE - 2);
			events.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

			toggle.setFont(FontManager.getRunescapeSmallFont());
			toggle.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			toggle.setHorizontalAlignment(SwingConstants.LEFT);
			toggle.setBorder(null);
			toggle.setContentAreaFilled(false);
			toggle.setFocusPainted(false);
			toggle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			toggle.addActionListener(e -> toggle(entry.getId()));

			add(title);
			add(text);
			add(toggle);
			add(events);
			showEvents(expanded.contains(entry.getId()));
		}

		private void showEvents(boolean show)
		{
			int count = entry.getEvents().size();
			toggle.setText((show ? "- " : "+ ") + (count == 1 ? "1 event" : "All " + count + " events"));
			events.setVisible(show);
			measuredWidth = -1;
		}

		// Höjden beror på bredden, så texten får mätas för varje ny bredd.
		private int heightFor(int width)
		{
			if (width != measuredWidth)
			{
				measuredWidth = width;
				measuredHeight = title.getPreferredSize().height + GAP + textHeight(text, width) + GAP
					+ toggle.getPreferredSize().height + (events.isVisible() ? GAP + textHeight(events, width) : 0);
			}
			return measuredHeight;
		}

		@Override
		public void doLayout()
		{
			int width = getWidth();
			int y = place(title, 0, width, title.getPreferredSize().height);
			y = place(text, y + GAP, width, textHeight(text, width));
			Dimension button = toggle.getPreferredSize();
			y = place(toggle, y + GAP, Math.min(width, button.width), button.height);
			if (events.isVisible())
			{
				place(events, y + GAP, width, textHeight(events, width));
			}
		}

		private int place(Component component, int y, int width, int height)
		{
			component.setBounds(0, y, width, height);
			return y + height;
		}
	}

	private final Set<String> expanded = new HashSet<>();
	private final List<DayPanel> panels = new ArrayList<>();

	private static JTextArea textArea(String text, float size)
	{
		JTextArea area = new JTextArea(text);
		setUpText(area, size);
		return area;
	}

	/**
	 * Radbruten text som går att markera men inte ändra.
	 */
	static void setUpText(JTextArea area, float size)
	{
		area.setEditable(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setOpaque(false);
		area.setBorder(null);
		// Vanligt typsnitt: RuneScapes saknar många tecken och är tröttsamt i längre text.
		area.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 1).deriveFont(size));
		// Annars rullar listan till texten när den sätts eller får fokus.
		((DefaultCaret) area.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
	}

	private static int textHeight(JTextArea area, int width)
	{
		if (area.getWidth() != width)
		{
			area.setSize(width, Short.MAX_VALUE);
		}
		return area.getPreferredSize().height;
	}

	/**
	 * Visar dagarna. Bara de som ändrats byts ut, och det man läser ligger kvar på samma plats.
	 */
	void show(List<Entry> entries)
	{
		if (entries.equals(entries()))
		{
			return;
		}
		keepReadingPosition(() ->
		{
			Map<Entry, DayPanel> existing = new HashMap<>();
			panels.forEach(panel -> existing.put(panel.entry, panel));
			panels.clear();
			removeAll();
			for (Entry entry : entries)
			{
				DayPanel panel = existing.get(entry);
				panels.add(panel != null ? panel : new DayPanel(entry));
			}
			panels.forEach(this::add);
		});
	}

	/**
	 * Glömmer utfällda dagar och rullar upp, t.ex. vid ett profilbyte.
	 */
	void reset()
	{
		expanded.clear();
		panels.clear();
		removeAll();
		scrollToTop();
		revalidate();
		repaint();
	}

	void scrollToTop()
	{
		JViewport viewport = viewport();
		if (viewport != null)
		{
			viewport.setViewPosition(new Point(0, 0));
		}
	}

	boolean isAtTop()
	{
		JViewport viewport = viewport();
		return viewport == null || viewport.getViewPosition().y <= 0;
	}

	void toggle(String id)
	{
		boolean show = !expanded.remove(id);
		if (show)
		{
			expanded.add(id);
		}
		keepReadingPosition(() -> panels.stream().filter(panel -> panel.entry.getId().equals(id))
			.forEach(panel -> panel.showEvents(show)));
	}

	List<Entry> entries()
	{
		List<Entry> entries = new ArrayList<>();
		panels.forEach(panel -> entries.add(panel.entry));
		return entries;
	}

	boolean isExpanded(String id)
	{
		return panels.stream().anyMatch(panel -> panel.entry.getId().equals(id) && panel.events.isVisible());
	}

	int positionOf(String id)
	{
		return panels.stream().filter(panel -> panel.entry.getId().equals(id)).findFirst()
			.map(Component::getY).orElse(-1);
	}

	// Dagen överst i fönstret hålls kvar där, även om något läggs till ovanför. Är man högst upp
	// stannar man där och ser det nyaste.
	private void keepReadingPosition(Runnable change)
	{
		JViewport viewport = viewport();
		int top = viewport == null ? 0 : viewport.getViewPosition().y;
		String anchor = null;
		int offset = 0;
		for (DayPanel panel : panels)
		{
			if (top > 0 && panel.getY() + panel.getHeight() > top)
			{
				anchor = panel.entry.getId();
				offset = top - panel.getY();
				break;
			}
		}

		change.run();
		revalidate();
		repaint();
		if (viewport == null)
		{
			return;
		}
		// Dagarnas nya lägen behövs nu, inte först när Swing gör sin layout.
		setSize(viewport.getWidth(), getPreferredSize().height);
		doLayout();
		int y = anchor == null ? -1 : positionOf(anchor);
		if (y >= 0)
		{
			int max = Math.max(0, getHeight() - viewport.getExtentSize().height);
			viewport.setViewPosition(new Point(0, Math.max(0, Math.min(max, y + offset))));
		}
	}

	@Nullable
	private JViewport viewport()
	{
		return (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, this);
	}

	private static int textWidth(int width)
	{
		return Math.max(50, Math.min(MAX_TEXT_WIDTH, width - 2 * PADDING));
	}

	@Override
	public void doLayout()
	{
		int width = textWidth(getWidth());
		int y = PADDING;
		for (DayPanel panel : panels)
		{
			int height = panel.heightFor(width);
			panel.setBounds(PADDING, y, width, height);
			y += height + DAY_GAP;
		}
	}

	@Override
	public Dimension getPreferredSize()
	{
		Container parent = getParent();
		int width = parent == null ? MAX_TEXT_WIDTH : parent.getWidth();
		int height = PADDING;
		for (DayPanel panel : panels)
		{
			height += panel.heightFor(textWidth(width)) + DAY_GAP;
		}
		return new Dimension(width, height);
	}

	@Override
	public Dimension getPreferredScrollableViewportSize()
	{
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction)
	{
		return 20;
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
	{
		return Math.max(20, visible.height - 40);
	}

	@Override
	public boolean getScrollableTracksViewportWidth()
	{
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight()
	{
		return false;
	}
}
