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

import com.gielinorgoals.model.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import javax.swing.*;
import net.runelite.client.ui.*;

/**
 * Fältet för ett valfritt slutdatum (D53): text som "2026-12-31", en meny med snabbval och två rader
 * som förklarar vad som står i fältet. Delas av dialogerna för mål, templates och "Set deadline...".
 */
final class DeadlineField extends JPanel {
	static final String LABEL = "Deadline (optional)";
	private static final String INVALID = "Enter the deadline as YYYY-MM-DD, e.g. 2026-12-31, or leave it empty.";

	private final GoalTree tree;
	private final LocalDate today;
	private final Function<LocalDate, String> notice;
	private final JTextField field = new JTextField(8);
	// Dialogerna växer inte medan de är öppna, så båda raderna har alltid sin plats.
	private final JLabel dateLabel = line();
	private final JLabel noticeLabel = line();

	/**
	 * @param notice en upplysning om det valda datumet, eller null; den hindrar inget
	 */
	DeadlineField(GoalTree tree, LocalDate today, @Nullable LocalDate initial, Function<LocalDate, String> notice) {
		super(new DynamicGridLayout(0, 1, 0, 2));
		this.tree = tree;
		this.today = today;
		this.notice = notice;
		setOpaque(false);
		field.putClientProperty("JTextField.placeholderText", "YYYY-MM-DD");
		setDate(initial);
		Dialogs.onTextChange(field, this::refresh);

		JButton pick = new JButton("Pick...");
		pick.setFocusPainted(false);
		pick.setToolTipText("This week, this month, this year or a date you already use");
		pick.addActionListener(e -> menu().show(pick, 0, pick.getHeight()));
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.add(new JLabel(LABEL), BorderLayout.WEST);
		row.add(field, BorderLayout.CENTER);
		row.add(pick, BorderLayout.EAST);
		add(row);
		add(dateLabel);
		add(noticeLabel);
		refresh();
	}

	/**
	 * Upplysningen för ett mål under {@code parents}: ett senare datum än något av målen ovanför har.
	 */
	static Function<LocalDate, String> laterThanAbove(GoalTree tree, List<Goal> parents) {
		return date -> {
			Goal above = Deadlines.earlierAbove(tree, parents, date);
			return above == null ? null : "Later than " + Deadlines.format(above.getDeadline()) + ", the deadline of "
				+ above.getDisplayTitle();
		};
	}

	/**
	 * @return datumet, eller null om fältet är tomt
	 * @throws IllegalArgumentException med en förklaring, om texten inte är ett datum
	 */
	@Nullable
	LocalDate getDate() {
		String text = field.getText().trim();
		LocalDate date = Deadlines.parse(text);
		if (date == null && !text.isEmpty()) {
			throw new IllegalArgumentException(INVALID);
		}
		return date;
	}

	private void setDate(@Nullable LocalDate date) {
		field.setText(date == null ? "" : date.toString());
	}

	JPopupMenu menu() {
		JPopupMenu menu = new JPopupMenu();
		Deadlines.quickPicks(tree, today).forEach((date, text) -> menu.add(text).addActionListener(e -> setDate(date)));
		menu.addSeparator();
		menu.add("Clear").addActionListener(e -> setDate(null));
		return menu;
	}

	/**
	 * Räknar om raderna under fältet, t.ex. när en annan template valts.
	 */
	void refresh() {
		LocalDate date = Deadlines.parse(field.getText().trim());
		String text = " ";
		boolean problem = false;
		if (date != null) {
			problem = date.isBefore(today);
			text = Deadlines.format(date) + (problem ? " has already passed" : ", " + Deadlines.daysText(date, today));
		} else if (!field.getText().trim().isEmpty()) {
			problem = true;
			text = "Not a date. Use YYYY-MM-DD, e.g. 2026-12-31.";
		}
		dateLabel.setText(text);
		dateLabel.setForeground(problem ? UiText.OVERDUE_COLOR : ColorScheme.LIGHT_GRAY_COLOR);
		String message = date == null ? null : notice.apply(date);
		noticeLabel.setText(message == null ? " " : message);
		noticeLabel.setToolTipText(message);
	}

	// Lång text kortas och finns i sin helhet i hover-texten, i stället för att göra dialogen bredare.
	private static JLabel line() {
		JLabel label = new JLabel(" ");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		label.setPreferredSize(new Dimension(0, label.getPreferredSize().height));
		return label;
	}
}
