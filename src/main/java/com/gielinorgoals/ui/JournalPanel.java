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
import com.gielinorgoals.journal.JournalDay;
import com.gielinorgoals.journal.JournalDays;
import com.gielinorgoals.journal.JournalView;
import com.gielinorgoals.journal.JournalWriter;
import com.gielinorgoals.persistence.Journal;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import javax.swing.border.EmptyBorder;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;
import net.runelite.client.ui.ColorScheme;

/**
 * Innehållet i dagboksfönstret: en månad åt gången, nyaste dagen först. Läser bara den kopia av
 * milstolparna som klienttråden lämnat ({@link JournalView}) och målen. EDT.
 */
class JournalPanel extends JPanel
{
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

	static final String LOG_IN = "Log in to read the journal for your account.";
	static final String EMPTY = "Nothing written yet. From now on, the quests, diaries, combat achievement tiers, "
		+ "level milestones (50 and up) and new collection log items you get are written down here, together with "
		+ "the goals you complete.";
	static final String NEWER = "This journal was saved by a newer version of the plugin, so only your goals are "
		+ "shown and nothing new is written. Update the plugin to read all of it.";
	static final String CORRUPT = "Part of this journal could not be read. A backup of the old data was kept.";

	// En månad, eller det som saknar datum när month är null.
	@Value
	static class Page
	{
		@Nullable
		YearMonth month;

		@Override
		public String toString()
		{
			return month == null ? "Before this journal" : month.format(MONTH);
		}
	}

	private final GoalManager goalManager;
	private final Supplier<JournalView> views;
	private final JournalDays.Names names;

	@Getter(AccessLevel.PACKAGE)
	private final JComboBox<Page> pageBox = new JComboBox<>();
	private final JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
	private final JTextArea notice = new JTextArea()
	{
		@Override
		public Dimension getPreferredSize()
		{
			// Utan höjd räknar textfältet med en enda rad, och resten av texten klipps bort.
			if (getHeight() == 0 && getWidth() > 0)
			{
				setSize(getWidth(), Short.MAX_VALUE);
			}
			return super.getPreferredSize();
		}
	};
	@Getter(AccessLevel.PACKAGE)
	private final JournalList list = new JournalList();

	private boolean updatingPages;
	private List<JournalDay> days = Collections.emptyList();
	// Vad dagarna räknades fram från, så att de inte räknas om vid varje tick.
	@Nullable
	private List<Object> builtFrom;
	@Nullable
	private String shownProfile;

	JournalPanel(GoalManager goalManager, Supplier<JournalView> views, JournalDays.Names names)
	{
		super(new BorderLayout());
		this.goalManager = goalManager;
		this.views = views;
		this.names = names;
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		pageBox.setToolTipText("Which month to read");
		pageBox.addActionListener(e ->
		{
			if (!updatingPages)
			{
				showPage();
				list.scrollToTop();
			}
		});
		toolbar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		toolbar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, ColorScheme.MEDIUM_GRAY_COLOR));
		toolbar.add(pageBox);

		JournalList.setUpText(notice, JournalList.TEXT_SIZE);
		notice.setBorder(new EmptyBorder(12, 16, 4, 16));
		notice.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		JScrollPane scrollPane = new JScrollPane(list);
		scrollPane.setBorder(null);
		scrollPane.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		// Alltid synlig, så att bredden och radbrytningen inte ändras när texten växer.
		scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);

		JPanel center = new JPanel(new BorderLayout());
		center.setOpaque(false);
		center.add(notice, BorderLayout.NORTH);
		center.add(scrollPane, BorderLayout.CENTER);
		add(toolbar, BorderLayout.NORTH);
		add(center, BorderLayout.CENTER);
	}

	/**
	 * Anropas vid varje ändring i målen eller milstolparna. Gör något bara när de faktiskt ändrats.
	 */
	void refresh()
	{
		String profile = goalManager.getProfileKey();
		if (!Objects.equals(profile, shownProfile))
		{
			shownProfile = profile;
			days = Collections.emptyList();
			builtFrom = null;
			list.reset();
			updatePages(true);
		}

		// Milstolpar från en annan profil hör till ett konto som inte visas längre, eller inte än.
		JournalView view = views.get();
		if (profile == null || view == null || !profile.equals(view.getProfileKey()))
		{
			builtFrom = null;
			showNotice(LOG_IN);
			return;
		}
		ZoneId zone = ZoneId.systemDefault();
		List<Object> source = Arrays.asList(goalManager.getRevision(), view, zone);
		if (source.equals(builtFrom))
		{
			return;
		}
		builtFrom = source;
		days = JournalDays.build(goalManager.getTree(), view.getMilestones(), names, zone);
		showNotice(view.getStatus() == Journal.Status.NEWER_VERSION ? NEWER
			: view.getStatus() == Journal.Status.CORRUPT ? CORRUPT
			: days.isEmpty() ? EMPTY : null);
		updatePages(false);
		showPage();
	}

	/**
	 * Visar den nyaste månaden uppifrån, t.ex. när fönstret öppnas.
	 */
	void showNewest()
	{
		if (pageBox.getItemCount() > 0)
		{
			pageBox.setSelectedIndex(0);
		}
		list.scrollToTop();
	}

	private void showNotice(@Nullable String text)
	{
		notice.setVisible(text != null);
		notice.setText(text == null ? "" : text);
	}

	// Den valda månaden behålls så länge den finns, annars visas den nyaste. Står man högst upp i den
	// nyaste månaden följer man med till en ny, så att det som just hände syns.
	private void updatePages(boolean forget)
	{
		List<Page> pages = days.stream().map(JournalPanel::pageOf).distinct().collect(Collectors.toList());
		List<Page> shown = new ArrayList<>();
		for (int i = 0; i < pageBox.getItemCount(); i++)
		{
			shown.add(pageBox.getItemAt(i));
		}
		toolbar.setVisible(!pages.isEmpty());
		if (pages.equals(shown))
		{
			return;
		}
		boolean atNewest = pageBox.getSelectedIndex() <= 0 && list.isAtTop();
		Object selected = forget || atNewest ? null : pageBox.getSelectedItem();
		updatingPages = true;
		pageBox.setModel(new DefaultComboBoxModel<>(pages.toArray(new Page[0])));
		if (selected != null && pages.contains(selected))
		{
			pageBox.setSelectedItem(selected);
		}
		else
		{
			list.scrollToTop();
		}
		updatingPages = false;
	}

	private static Page pageOf(JournalDay day)
	{
		return new Page(day.getDate() == null ? null : YearMonth.from(day.getDate()));
	}

	// Texten skrivs bara för den månad som visas.
	private void showPage()
	{
		Object page = pageBox.getSelectedItem();
		ZoneId zone = ZoneId.systemDefault();
		list.show(days.stream().filter(day -> pageOf(day).equals(page))
			.map(day -> new JournalList.Entry(String.valueOf(day.getDate()), JournalWriter.title(day),
				JournalWriter.write(day), JournalWriter.list(day, zone)))
			.collect(Collectors.toList()));
	}

	JTextArea getNoticeArea()
	{
		return notice;
	}

	@Nullable
	String getNotice()
	{
		return notice.isVisible() ? notice.getText() : null;
	}
}
