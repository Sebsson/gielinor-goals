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

import com.gielinorgoals.GoalManager;
import com.gielinorgoals.ReadyGoalsSource;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.ReadyGoals;
import com.gielinorgoals.model.RequirementCheck;
import com.gielinorgoals.persistence.LoadResult;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;

/**
 * Ready-fliken: målen som går att göra nu, i grupper per typ, och sist quests som saknar krav.
 * Listan byggs om bara när något på den ändrats; raderna som är likadana som förut återanvänds
 * då. Ändras bara progressen uppdateras raderna på plats.
 */
class ReadyTab extends JPanel
{
	private static final String BLOCKED = "Blocked quests";

	private final GoalManager goalManager;
	private final ReadyGoalsSource readyGoals;
	private final DialogServices services;
	private final BiConsumer<Goal, JLabel> icons;
	private final Consumer<String> showInActive;

	private final JLabel statusLabel = new JLabel();
	@Getter(AccessLevel.PACKAGE)
	private final JPanel listPanel = new JPanel(new DynamicGridLayout(0, 1, 0, 2));
	// Ihopfällda grupper, efter rubrik. Gäller tills klienten stängs; blockerade quests börjar ihopfällda.
	private final Set<String> collapsed = new HashSet<>(Set.of(BLOCKED));
	// Rubrikerna och raderna listan senast byggdes för, och deras komponenter.
	private List<Object> builtFor = List.of();
	private Map<Object, Component> components = new HashMap<>();

	@Value
	private static class Header
	{
		String title;
		int count;
		boolean collapsed;
	}

	ReadyTab(GoalManager goalManager, ReadyGoalsSource readyGoals, DialogServices services,
		BiConsumer<Goal, JLabel> icons, Consumer<String> showInActive)
	{
		this.goalManager = goalManager;
		this.readyGoals = readyGoals;
		this.services = services;
		this.icons = icons;
		this.showInActive = showInActive;

		setLayout(new BorderLayout(0, 6));
		setOpaque(false);
		statusLabel.setFont(FontManager.getRunescapeSmallFont());
		statusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		add(statusLabel, BorderLayout.NORTH);
		add(buildList(), BorderLayout.CENTER);
	}

	private JScrollPane buildList()
	{
		listPanel.setOpaque(false);
		JPanel wrapper = new ViewportWidthPanel(new BorderLayout(), "Ready");
		wrapper.setBackground(ColorScheme.DARK_GRAY_COLOR);
		wrapper.add(listPanel, BorderLayout.NORTH);

		JScrollPane scrollPane = new JScrollPane(wrapper);
		scrollPane.setBorder(BorderFactory.createEmptyBorder());
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scrollPane.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
		scrollPane.getVerticalScrollBar().setUnitIncrement(16);
		return scrollPane;
	}

	/**
	 * Uppdaterar listan. Anropas på EDT, bara när fliken visas.
	 */
	void refresh()
	{
		ReadyGoals ready = readyGoals.get();
		String status = statusText(ready);
		statusLabel.setVisible(status != null);
		statusLabel.setText(status == null ? "" : "<html>" + status + "</html>");

		List<Object> content = new ArrayList<>();
		ready.byGroup().forEach((group, items) -> addGroup(content, group.getLabel(), items));
		if (!ready.getBlocked().isEmpty())
		{
			addGroup(content, BLOCKED, ready.getBlocked());
		}

		if (!content.equals(builtFor))
		{
			rebuild(content);
			builtFor = content;
		}
		for (Component component : listPanel.getComponents())
		{
			if (component instanceof ReadyRow)
			{
				((ReadyRow) component).update();
			}
		}
	}

	private void addGroup(List<Object> content, String title, List<ReadyGoals.Item> items)
	{
		boolean hidden = collapsed.contains(title);
		content.add(new Header(title, items.size(), hidden));
		if (!hidden)
		{
			items.forEach(item -> content.add(ReadyRow.Model.of(item, goalManager)));
		}
	}

	// Byter bara ut det som skiljer. Att ta bort och lägga tillbaka hundratals rader är det som
	// tar tid i Swing, även när raderna själva återanvänds.
	private void rebuild(List<Object> content)
	{
		Map<Object, Component> existing = components;
		components = new HashMap<>();
		for (Object entry : content)
		{
			Component component = existing.remove(entry);
			components.put(entry, component != null ? component : build(entry));
		}
		existing.values().forEach(listPanel::remove);

		for (int i = 0; i < content.size(); i++)
		{
			Component component = components.get(content.get(i));
			if (i >= listPanel.getComponentCount() || listPanel.getComponent(i) != component)
			{
				listPanel.add(component, i);
			}
		}
		listPanel.revalidate();
		listPanel.repaint();
	}

	private Component build(Object entry)
	{
		return entry instanceof Header ? buildHeader((Header) entry)
			: new ReadyRow((ReadyRow.Model) entry, goalManager, services, icons, showInActive);
	}

	private JLabel buildHeader(Header header)
	{
		// RuneScape-typsnittet saknar pilsymboler, därför vanliga tecken.
		JLabel label = new JLabel((header.isCollapsed() ? "+ " : "- ") + header.getTitle()
			+ " (" + header.getCount() + ")");
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setForeground(BLOCKED.equals(header.getTitle())
			? ColorScheme.LIGHT_GRAY_COLOR : ColorScheme.BRAND_ORANGE);
		label.setBorder(new EmptyBorder(6, 0, 2, 0));
		label.setToolTipText(header.isCollapsed() ? "Expand" : "Collapse");
		label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		label.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (SwingUtilities.isLeftMouseButton(e))
				{
					toggle(header.getTitle());
				}
			}
		});
		return label;
	}

	void toggle(String title)
	{
		if (!collapsed.remove(title))
		{
			collapsed.add(title);
		}
		refresh();
	}

	// Vad listan säger när den är tom, eller att kraven inte är kontrollerade än.
	@Nullable
	private String statusText(ReadyGoals ready)
	{
		if (!goalManager.hasProfile())
		{
			return "Log in to see the goals for your account.";
		}
		if (goalManager.getLoadStatus() == LoadResult.Status.CORRUPT)
		{
			return "Saved goals could not be read. A backup of the old data was kept.";
		}
		switch (ready.getState())
		{
			case NO_GOALS:
				return "No goals yet. Add one in the Active tab and it shows up here when you can do it.";
			case ALL_DONE:
				return "All your goals are done. Nice work!";
			case ALL_BLOCKED:
				return "Nothing is ready right now. Every quest you could do next needs something more; "
					+ "open \"" + BLOCKED + "\" to see what.";
			case ONLY_COUNTERS:
				return "Nothing to do here: only counter goals without open sub-goals are left.";
			default:
				boolean unchecked = !goalManager.hasGameData() && ready.getReady().stream()
					.anyMatch(item -> item.getCheck().getStatus() == RequirementCheck.Status.UNVERIFIED);
				return unchecked ? "Quest requirements are not checked yet. Log in to check them." : null;
		}
	}

	@Nullable
	String getStatusText()
	{
		return statusLabel.isVisible() ? statusLabel.getText() : null;
	}
}
