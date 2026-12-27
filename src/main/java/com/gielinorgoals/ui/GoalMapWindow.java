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

import com.gielinorgoals.*;
import com.gielinorgoals.map.*;
import com.gielinorgoals.model.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import javax.annotation.Nullable;
import javax.swing.*;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.*;

/**
 * Fönstret med målkartan. Det finns bara ett: "Map" i panelen visar det eller tar fram
 * det befintliga. Stängning döljer det; pluginet disposar det vid avstängning.
 *
 * <p>Vyn (rot, utfällning, "Dölj klara") lever bara så länge fönstret finns och påverkar
 * inte panelen. {@link #refresh()} anropas vid varje ändring i målen men gör något bara när
 * fönstret syns och något faktiskt har ändrats. Används bara på EDT.
 */
@Slf4j
public final class GoalMapWindow extends SavedBoundsWindow {
	private static final int NEXT_GOALS = 5;

	private final GoalManager goalManager;
	private final ReadyGoalsSource readyGoals;
	private final MapLayoutCache cache = new MapLayoutCache();
	private final GoalMapCanvas canvas;
	private final GoalMapDetails details;
	private final DialogServices services;
	// Vilka mål som var klara förra gången, för pulsen.
	private final CompletionWatcher completions = new CompletionWatcher();

	private final JComboBox<Option<String>> rootBox = new JComboBox<>();
	// Syns bara när något mål har ett slutdatum (D53).
	private final JComboBox<Option<LocalDate>> deadlineBox = new JComboBox<>();
	private final JTextField searchField = new JTextField(16);
	private final JCheckBox hideCompletedBox = new JCheckBox("Hide completed");
	private final JButton fitButton = new JButton("Fit to window");
	private final JLabel statusLabel = new JLabel(" ");

	@Nullable
	private MapView view;
	// Senast visade läge, så att samma läge inte målas om vid varje tick.
	private long shownRevision = Long.MIN_VALUE;
	@Nullable
	private MapLayout shownLayout;
	private long shownSignature;
	private boolean updatingBoxes;
	private String lastQuery = "";
	private int searchIndex;

	@Value
	private static class Option<T> {
		// Null betyder alla.
		@Nullable
		T value;
		String title;

		@Override
		public String toString() {
			return title;
		}
	}

	public GoalMapWindow(GoalManager goalManager, ReadyGoalsSource readyGoals, GielinorGoalsConfig config,
		ConfigManager configManager, DialogServices services, BufferedImage windowIcon) {
		super("Gielinor Goals - Map", windowIcon, configManager, GielinorGoalsConfig.MAP_WINDOW_BOUNDS_KEY,
			config::mapWindowBounds);
		this.goalManager = goalManager;
		this.readyGoals = readyGoals;
		this.services = services;

		canvas = new GoalMapCanvas(services.getIcons(), goalManager::getProgress, goalManager::getCounters);
		canvas.setOnToggle(this::toggle);
		details = new GoalMapDetails(goalManager, this::reveal, this::edit);
		canvas.setOnSelect(details::show);
		canvas.setOnOpen(id -> {
			Goal goal = goalManager.getTree().find(id);
			if (goal != null) {
				edit(goal);
			}
		});
		canvas.setOnMenu((id, point) -> {
			Goal goal = goalManager.getTree().find(id);
			if (goal != null && goalManager.isEditable()) {
				new GoalActions(this, goal, goalManager.getTree(), goalManager, services)
					.menu(GoalActions.Context.map())
					.show(canvas, point.x, point.y);
			}
		});

		JPanel content = new JPanel(new BorderLayout());
		content.setBackground(ColorScheme.DARK_GRAY_COLOR);
		content.add(buildToolbar(), BorderLayout.NORTH);
		content.add(canvas, BorderLayout.CENTER);
		content.add(details, BorderLayout.EAST);
		setContentPane(content);

		restoreBounds(new Dimension(1100, 720));
	}

	private JPanel buildToolbar() {
		rootBox.setToolTipText("Which goal to map");
		rootBox.addActionListener(e -> {
			if (!updatingBoxes && view != null) {
				view = view.withRoot(selected(rootBox));
				refresh(true);
			}
		});
		deadlineBox.setToolTipText("Only show main goals with this deadline, or with a sub-goal that has it");
		deadlineBox.setVisible(false);
		deadlineBox.addActionListener(e -> {
			if (!updatingBoxes && view != null) {
				LocalDate date = selected(deadlineBox);
				// Ett valt datum börjar med alla huvudmål som har det.
				view = view.withDeadline(date).withRoot(date == null ? view.getRootId() : null);
				refresh(true);
			}
		});

		searchField.putClientProperty("JTextField.placeholderText", "Search, press Enter");
		searchField.setToolTipText("Find a goal by name; press Enter again for the next match");
		searchField.addActionListener(e -> search());

		hideCompletedBox.setOpaque(false);
		hideCompletedBox.setFocusPainted(false);
		hideCompletedBox.addActionListener(e -> {
			if (view != null) {
				view = view.withHideCompleted(hideCompletedBox.isSelected());
				refresh(false);
			}
		});

		fitButton.setFocusPainted(false);
		fitButton.addActionListener(e -> canvas.fitToWindow());

		statusLabel.setFont(FontManager.getRunescapeSmallFont());
		statusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
		toolbar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		toolbar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, ColorScheme.MEDIUM_GRAY_COLOR));
		toolbar.add(new JLabel("Show"));
		toolbar.add(rootBox);
		toolbar.add(deadlineBox);
		toolbar.add(searchField);
		toolbar.add(hideCompletedBox);
		toolbar.add(fitButton);
		toolbar.add(statusLabel);
		return toolbar;
	}

	/**
	 * Visar fönstret, eller tar fram det om det redan är öppet.
	 */
	public void open() {
		if (!isVisible()) {
			// Mål som klarades medan fönstret var stängt ska inte pulsera när det öppnas.
			completions.reset();
		}
		bringToFront();
		refresh(false);
	}

	@Override
	void onHide() {
		canvas.stopPulses();
	}

	/**
	 * Anropas vid varje ändring i målen. Layouten räknas om bara om målen eller vyn ändrats,
	 * och kartan målas om bara om något som syns har ändrats.
	 */
	public void refresh() {
		refresh(false);
	}

	private void refresh(boolean fit) {
		if (!isVisible()) {
			return;
		}
		GoalTree tree = goalManager.getTree();
		if (view == null) {
			view = MapView.of(tree.isEmpty() ? null : tree.getRootIds().get(0));
		}
		// Ett datum eller en rot som inte finns kvar byts; kartan anpassas då som vid ett eget val.
		fit |= updateDeadlines(tree);
		fit |= updateRoots(tree);

		long revision = goalManager.getRevision();
		MapLayout layout = cache.get(tree, revision, view);
		MapGraph graph = Objects.requireNonNull(cache.getGraph());
		Set<String> next = new HashSet<>();
		NextGoals.selectGoals(readyGoals.get(), NEXT_GOALS).forEach(goal -> next.add(goal.getId()));
		long signature = signature(graph, next);
		pulseNewlyCompleted(tree, graph);

		boolean goalsChanged = revision != shownRevision;
		if (!goalsChanged && layout == shownLayout && signature == shownSignature && !fit) {
			return;
		}
		shownRevision = revision;
		shownLayout = layout;
		shownSignature = signature;
		canvas.setData(tree, graph, layout, next, goalsChanged);
		if (fit) {
			canvas.fitToWindow();
		}
		// Detaljerna visar samma läge som kartan; ett borttaget mål stänger panelen.
		details.show(details.getGoalId());
		// Allt dolt med "Dölj klara" ger en text i stället för en tom karta (D47).
		canvas.setEmptyText(graph.size() == 0 && !tree.isEmpty() ? "All goals completed" : null);
		statusLabel.setText(graph.size() + " goals");
	}

	// Mål som blivit klara sedan förra uppdateringen pulserar, om de syns på kartan.
	private void pulseNewlyCompleted(GoalTree tree, MapGraph graph) {
		Set<String> completed = new HashSet<>();
		tree.forEach(goal -> {
			if (goal.isCompleted()) {
				completed.add(goal.getId());
			}
		});
		Set<String> fresh = new HashSet<>(completions.update(goalManager.getProfileKey(), completed));
		fresh.removeIf(id -> !graph.contains(id));
		if (!fresh.isEmpty()) {
			canvas.pulse(fresh);
		}
	}

	/**
	 * "Show on map": öppnar fönstret och visar målet.
	 */
	public void showGoal(String goalId) {
		open();
		reveal(goalId);
	}

	private void edit(Goal goal) {
		if (goalManager.isEditable()) {
			new GoalActions(this, goal, goalManager.getTree(), goalManager, services).edit();
		}
	}

	// Nodens text och färg. Färgen kan ändras medan texten är densamma, t.ex. för total XP.
	static int progressHash(GoalProgress progress, boolean completed) {
		return progress.labelWithPercent().hashCode() * 31 + ProgressColors.color(progress.fraction(), completed).getRGB();
	}

	// Allt som syns på noderna och som kan ändras utan att målen sparas: progress och räknare.
	private long signature(MapGraph graph, Set<String> next) {
		long hash = next.hashCode() * 31L + goalManager.today().hashCode();
		for (Goal goal : graph.getNodes()) {
			GoalProgress progress = goalManager.getProgress(goal.getId());
			hash = hash * 31 + (progress == null ? 0 : progressHash(progress, goal.isCompleted()));
			hash = hash * 31 + (goal.isCompleted() ? 1 : 0);
			if (goal.getRequirement() instanceof KillCountRequirement) {
				hash = hash * 31 + goalManager.getCounters().value(((KillCountRequirement) goal.getRequirement()).counterKey());
			}
			if (goal.getDropSource() != null) {
				hash = hash * 31 + goalManager.getCounters().value(goal.getDropSource().counterKey());
			}
		}
		return hash;
	}

	/**
	 * Rotlistan visar rötterna som syns med vyns "Dölj klara" ({@link MapRoots}) och byggs om
	 * bara när de eller deras namn har ändrats. Vyns rot är den som gäller; blir den dold väljs
	 * nästa rot som syns, eller "Alla mål" (D47).
	 *
	 * @return om vyns rot byttes
	 */
	private boolean updateRoots(GoalTree tree) {
		String target = MapRoots.select(tree, view.isHideCompleted(), view.getDeadline(), view.getRootId());
		List<Option<String>> options = new ArrayList<>();
		for (Goal root : MapRoots.shown(tree, view.isHideCompleted(), view.getDeadline())) {
			options.add(new Option<>(root.getId(), root.getDisplayTitle()));
		}
		options.add(new Option<>(null, "All goals"));
		update(rootBox, options, target);
		if (!Objects.equals(view.getRootId(), target)) {
			log.debug("Map root {} is hidden or gone, showing {}", view.getRootId(), target);
			view = view.withRoot(target);
			return true;
		}
		return false;
	}

	/**
	 * Datumen som går att välja; med "Dölj klara" bara de som oklara mål har.
	 *
	 * @return om det valda datumet inte finns kvar, så att filtret stängdes av
	 */
	private boolean updateDeadlines(GoalTree tree) {
		SortedSet<LocalDate> dates = Deadlines.used(tree, view.isHideCompleted());
		boolean gone = view.getDeadline() != null && !dates.contains(view.getDeadline());
		if (gone) {
			view = view.withDeadline(null);
		}
		List<Option<LocalDate>> options = new ArrayList<>();
		options.add(new Option<>(null, "All deadlines"));
		dates.forEach(date -> options.add(new Option<>(date, Deadlines.format(date))));
		update(deadlineBox, options, view.getDeadline());
		deadlineBox.setVisible(tree.hasDeadlines());
		return gone;
	}

	@Nullable
	private static <T> T selected(JComboBox<Option<T>> box) {
		int index = box.getSelectedIndex();
		return index < 0 ? null : box.getItemAt(index).getValue();
	}

	// Rör bara listan när något skiljer, så att en öppen rullgardin inte stängs i onödan.
	private <T> void update(JComboBox<Option<T>> box, List<Option<T>> options, @Nullable T wanted) {
		List<Option<T>> current = new ArrayList<>();
		for (int i = 0; i < box.getItemCount(); i++) {
			current.add(box.getItemAt(i));
		}
		boolean same = current.equals(options);
		if (same && Objects.equals(selected(box), wanted)) {
			return;
		}
		updatingBoxes = true;
		try {
			if (!same) {
				box.removeAllItems();
				options.forEach(box::addItem);
			}
			for (Option<T> option : options) {
				if (Objects.equals(option.getValue(), wanted)) {
					box.setSelectedItem(option);
				}
			}
		} finally {
			updatingBoxes = false;
		}
	}

	private void toggle(String goalId) {
		MapGraph graph = cache.getGraph();
		if (view == null || graph == null) {
			return;
		}
		view = view.withExpanded(goalId, graph.isCollapsed(goalId));
		refresh(false);
	}

	// Träffar bland de synliga i kartans ordning; Enter igen går till nästa. Ett mål som inte
	// syns i vyn tas fram med reveal().
	private void search() {
		String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
		MapGraph graph = cache.getGraph();
		if (query.isEmpty() || graph == null) {
			canvas.setSelected(null);
			return;
		}
		if (!query.equals(lastQuery)) {
			lastQuery = query;
			searchIndex = 0;
		}

		List<Goal> matches = new ArrayList<>();
		for (Goal goal : goalManager.getTree().flatten()) {
			if (goal.getDisplayTitle().toLowerCase(Locale.ROOT).contains(query)) {
				matches.add(goal);
			}
		}
		if (matches.isEmpty()) {
			statusLabel.setText("No goal matches \"" + searchField.getText().trim() + "\"");
			canvas.setSelected(null);
			return;
		}
		// Synliga först, så att Enter stannar på kartan man tittar på så länge det går.
		matches.sort((a, b) -> Boolean.compare(!graph.contains(a.getId()), !graph.contains(b.getId())));
		Goal match = matches.get(searchIndex % matches.size());
		searchIndex++;
		reveal(match.getId());
		statusLabel.setText("Match " + ((searchIndex - 1) % matches.size() + 1) + " of " + matches.size());
	}

	/**
	 * Visar målet på kartan: byter rot och fäller ut vägen dit om det behövs, och centrerar
	 * och markerar det.
	 */
	public void reveal(String goalId) {
		GoalTree tree = goalManager.getTree();
		Goal goal = tree.find(goalId);
		if (goal == null) {
			return;
		}
		MapGraph graph = cache.getGraph();
		if (view == null || graph == null || !graph.contains(goalId)) {
			view = MapRoots.reveal(tree, view == null ? MapView.allGoals() : view, goal);
			hideCompletedBox.setSelected(view.isHideCompleted());
			refresh(false);
		}
		canvas.setSelected(goalId);
		canvas.centerOn(goalId);
		details.show(goalId);
	}
}
