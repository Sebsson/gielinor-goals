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
import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.DryMeter;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalIcon;
import com.gielinorgoals.model.GoalProgress;
import com.gielinorgoals.model.QuestRequirement;
import com.gielinorgoals.model.ReadyGoals;
import com.gielinorgoals.model.Requirement;
import com.gielinorgoals.model.RequirementCheck;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.components.ProgressBar;

/**
 * En rad i Ready-fliken: ikon, titel, vilket mål den hör till och progress. Raden byggs för ett
 * {@link Model}; så länge det är oförändrat räcker {@link #update()} när spelläget ändras.
 */
class ReadyRow extends JPanel
{
	// Önskad textbredd i px; raden får ändå aldrig bli bredare än vyporten.
	private static final int TEXT_WIDTH = 140;
	private static final int ICON_WIDTH = 24;
	private static final int PROGRESS_STEPS = 1000;
	// Krav som skrivs ut på raden; resten finns i hover-texten.
	private static final int MISSING_LIMIT = 3;

	/**
	 * Allt på raden som inte är progress. Målen ändras på plats, så värdena kopieras hit för att
	 * en ändring ska synas i jämförelsen.
	 */
	@Value
	static class Model
	{
		Goal goal;
		String title;
		@Nullable
		String note;
		@Nullable
		Requirement requirement;
		@Nullable
		GoalIcon icon;
		@Nullable
		DropSource dropSource;
		@Nullable
		String parentId;
		@Nullable
		String grandparentId;
		@Nullable
		String parentTitle;
		List<String> otherParentTitles;
		RequirementCheck check;
		// Om raden ska säga att kraven inte är kontrollerade. Före inloggning sägs det en gång i
		// fliken i stället för på varje rad.
		boolean showUnverified;
		boolean pinned;
		boolean editable;

		static Model of(ReadyGoals.Item item, GoalManager goalManager)
		{
			Goal goal = item.getGoal();
			List<String> others = new ArrayList<>();
			item.getOtherParents().forEach(parent -> others.add(parent.getDisplayTitle()));
			return new Model(goal, goal.getDisplayTitle(), goal.getNote(), goal.getRequirement(), goal.getIcon(),
				goal.getDropSource(), idOf(item.getParent()), idOf(item.getGrandparent()),
				item.getParent() == null ? null : item.getParent().getDisplayTitle(), others, item.getCheck(),
				item.getCheck().getStatus() == RequirementCheck.Status.UNVERIFIED && goalManager.hasGameData(),
				goalManager.isPinned(goal.getId()), goalManager.isEditable());
		}

		@Nullable
		private static String idOf(@Nullable Goal goal)
		{
			return goal == null ? null : goal.getId();
		}
	}

	@Getter(AccessLevel.PACKAGE)
	private final Model model;
	private final Goal goal;
	private final GoalManager goalManager;
	private final DialogServices services;
	private final Consumer<String> showInActive;

	private final JPanel center;
	// Torrhetsmätaren för drop-mål, eller "In progress" för quests.
	private final JLabel extraLabel;
	private final ProgressBar bar = new ProgressBar();
	private final List<JComponent> tooltipTargets = new ArrayList<>();
	// Det update() senast visade, så att en oförändrad rad inte rör Swing alls.
	@Nullable
	private List<Object> shown;

	/**
	 * @param icons sätter målets ikon på en etikett
	 * @param showInActive hoppar till målet i Active-fliken
	 */
	ReadyRow(Model model, GoalManager goalManager, DialogServices services, BiConsumer<Goal, JLabel> icons,
		Consumer<String> showInActive)
	{
		this.model = model;
		this.goal = model.getGoal();
		this.goalManager = goalManager;
		this.services = services;
		this.showInActive = showInActive;

		boolean blocked = model.getCheck().isBlocked();
		setLayout(new BorderLayout(4, 0));
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		Color edge = blocked || goal.getRequirement() == null ? ColorScheme.MEDIUM_GRAY_COLOR : ColorScheme.BRAND_ORANGE;
		setBorder(new CompoundBorder(new MatteBorder(0, 3, 0, 0, edge), new EmptyBorder(5, 4, 5, 4)));

		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(ICON_WIDTH, 16));
		icon.setHorizontalAlignment(SwingConstants.CENTER);
		icon.setVerticalAlignment(SwingConstants.TOP);
		icons.accept(goal, icon);

		JPanel text = new JPanel();
		text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
		text.setOpaque(false);
		text.add(label(model.getTitle(), blocked ? ColorScheme.LIGHT_GRAY_COLOR : Color.WHITE));
		if (model.getParentTitle() != null)
		{
			int others = model.getOtherParentTitles().size();
			text.add(label("in " + model.getParentTitle() + (others == 0 ? "" : " (+" + others + " more)"),
				ColorScheme.MEDIUM_GRAY_COLOR.brighter()));
		}
		String missing = model.getCheck().missingText(MISSING_LIMIT);
		if (missing != null)
		{
			text.add(label(missing, ColorScheme.PROGRESS_INPROGRESS_COLOR));
		}
		else if (model.isShowUnverified())
		{
			text.add(label("Requirements not checked", ColorScheme.LIGHT_GRAY_COLOR));
		}
		extraLabel = label("", ColorScheme.LIGHT_GRAY_COLOR);
		extraLabel.setVisible(false);
		text.add(extraLabel);

		bar.setMaximumValue(PROGRESS_STEPS);
		bar.setBackground(ColorScheme.DARK_GRAY_COLOR);
		bar.setPreferredSize(new Dimension(0, 12));
		bar.setLeftLabel("");
		bar.setRightLabel("");
		bar.setVisible(false);
		center = new JPanel(new BorderLayout(0, 3));
		center.setOpaque(false);
		center.add(text, BorderLayout.CENTER);
		center.add(bar, BorderLayout.SOUTH);

		JPanel right = new JPanel(new BorderLayout(3, 0));
		right.setOpaque(false);
		if (model.isPinned())
		{
			right.add(new JLabel(GoalRow.PIN_ICON), BorderLayout.WEST);
		}
		JLabel menuButton = new JLabel("...");
		menuButton.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		menuButton.setToolTipText("More options");
		menuButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		menuButton.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				menu().show(menuButton, 0, menuButton.getHeight());
			}
		});
		right.add(menuButton, BorderLayout.EAST);

		add(icon, BorderLayout.WEST);
		add(center, BorderLayout.CENTER);
		add(right, BorderLayout.EAST);

		// En komponent med hover-text tar emot musen själv, så alla delar får samma lyssnare.
		tooltipTargets.add(this);
		tooltipTargets.add(icon);
		tooltipTargets.add(center);
		tooltipTargets.add(bar);
		MouseAdapter mouse = rowMouse();
		tooltipTargets.forEach(target -> target.addMouseListener(mouse));
		update();
	}

	private MouseAdapter rowMouse()
	{
		return new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2)
				{
					showInActive.accept(goal.getId());
				}
			}

			@Override
			public void mousePressed(MouseEvent e)
			{
				maybeShowMenu(e);
			}

			@Override
			public void mouseReleased(MouseEvent e)
			{
				maybeShowMenu(e);
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				setBackground(ColorScheme.DARKER_GRAY_HOVER_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				if (getMousePosition(true) == null)
				{
					setBackground(ColorScheme.DARKER_GRAY_COLOR);
				}
			}
		};
	}

	@Override
	public void removeNotify()
	{
		// Raden återanvänds när fliken visas igen, och då har musen lämnat den utan mouseExited.
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		super.removeNotify();
	}

	/**
	 * Visar den senaste progressen. Byter bara det som ändrats.
	 */
	void update()
	{
		GoalProgress progress = goalManager.getProgress(goal.getId());
		DropSource source = DryMeter.visibleSource(goal, progress);
		long kc = source == null ? -1 : goalManager.getCounters().value(source.counterKey());
		// Tipset om Check beror på vilka förvaringar som är kända (D44) och om de saknar Check (D46).
		List<Object> now = Arrays.asList(progress, kc, goalManager.getKnownStorages(),
			goalManager.getStoragesWithoutCheck());
		if (Objects.equals(now, shown))
		{
			return;
		}
		shown = now;

		// Ett quest har bara tre lägen; "Not started" är självklart här, så bara påbörjade visas.
		boolean quest = goal.getRequirement() instanceof QuestRequirement;
		bar.setVisible(progress != null && !quest);
		if (progress != null)
		{
			bar.setValue((int) Math.round(progress.fraction() * PROGRESS_STEPS));
			bar.setCenterLabel(progress.getLabel());
			bar.setForeground(progress.isComplete() ? ColorScheme.PROGRESS_COMPLETE_COLOR
				: ColorScheme.PROGRESS_INPROGRESS_COLOR);
		}
		String extra = quest && progress != null && progress.getCurrent() > 0
			? progress.getLabel() : DryMeter.rowText(goal, kc);
		extraLabel.setVisible(extra != null);
		extraLabel.setText(extra == null ? "" : html(extra));
		String tooltip = tooltip(progress);
		tooltipTargets.forEach(target -> target.setToolTipText(tooltip));
	}

	private String tooltip(@Nullable GoalProgress progress)
	{
		StringBuilder html = new StringBuilder("<html><b>").append(UiText.escapeHtml(model.getTitle())).append("</b>");
		String numbers = progress != null && goal.getRequirement() != null
			? goal.getRequirement().describeProgress(progress) : null;
		if (numbers != null)
		{
			html.append("<br>").append(UiText.escapeHtml(numbers).replace("\n", "<br>"));
		}
		html.append(UiText.readHintsHtml(goal, progress, goalManager.getKnownStorages(),
			goalManager.getStoragesWithoutCheck()));
		RequirementCheck check = model.getCheck();
		if (check.getStatus() == RequirementCheck.Status.MET)
		{
			// Bara det databasen täcker; föremål och strid kontrolleras inte.
			html.append("<br>Required skills, quest points and quests are met");
		}
		if (!check.getMissing().isEmpty())
		{
			html.append("<br>Needs:");
			for (RequirementCheck.Missing missing : check.getMissing())
			{
				html.append("<br>- ").append(UiText.escapeHtml(missing.getText()));
				if (missing.getDetail() != null)
				{
					html.append(", ").append(UiText.escapeHtml(missing.getDetail()));
				}
			}
		}
		if (!check.getUnknown().isEmpty())
		{
			html.append("<br><i>Not checked:</i>");
			check.getUnknown().forEach(unknown -> html.append("<br><i>- ").append(UiText.escapeHtml(unknown)).append("</i>"));
		}
		if (!model.getOtherParentTitles().isEmpty())
		{
			html.append("<br><i>Also under: ")
				.append(UiText.escapeHtml(String.join(", ", model.getOtherParentTitles()))).append("</i>");
		}
		if (model.getNote() != null)
		{
			html.append("<br><br>").append(UiText.escapeHtml(model.getNote()).replace("\n", "<br>"));
		}
		return html.append("</html>").toString();
	}

	/**
	 * Samma meny som raden har i Active, med ett val för att hoppa dit överst.
	 */
	JPopupMenu menu()
	{
		JPopupMenu menu = model.isEditable()
			? new GoalActions(this, goal, goalManager.getTree(), goalManager, services)
				.menu(GoalActions.Context.panel(model.getParentId(), model.getGrandparentId()))
			: new JPopupMenu();
		JMenuItem show = new JMenuItem("Show in Active");
		show.addActionListener(e -> showInActive.accept(goal.getId()));
		menu.insert(show, 0);
		if (model.isEditable())
		{
			menu.insert(new JPopupMenu.Separator(), 1);
		}
		return menu;
	}

	private void maybeShowMenu(MouseEvent e)
	{
		if (e.isPopupTrigger())
		{
			menu().show(e.getComponent(), e.getX(), e.getY());
		}
	}

	private static JLabel label(String text, Color color)
	{
		// Radbryts efter den bredd raden faktiskt får, inte efter en fast CSS-bredd (#26).
		JLabel label = new WrappingLabel(TEXT_WIDTH);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		// Texten sist: Swing tolkar om HTML:en varje gång typsnittet eller färgen byts.
		label.setText(text.isEmpty() ? "" : html(text));
		return label;
	}

	private static String html(String text)
	{
		return "<html>" + UiText.escapeHtml(text) + "</html>";
	}
}
