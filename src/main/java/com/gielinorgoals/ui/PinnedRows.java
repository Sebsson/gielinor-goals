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

import com.gielinorgoals.model.DryMeter;
import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalEvaluator;
import com.gielinorgoals.model.GoalProgress;
import com.gielinorgoals.model.GoalTree;
import com.gielinorgoals.model.ItemRequirement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import javax.annotation.Nullable;
import net.runelite.client.util.QuantityFormatter;
import net.runelite.client.util.Text;

/**
 * Bygger {@link PinnedRow} ur målen. Körs på EDT när målen eller progressen ändras, aldrig
 * per frame.
 */
public final class PinnedRows
{
	private PinnedRows()
	{
	}

	/**
	 * @param progressById progress per mål-id (null = okänd)
	 * @param counterValue räknarens värde per nyckel, -1 om okänt
	 */
	public static List<PinnedRow> build(List<Goal> goals, GoalTree tree, Function<String, GoalProgress> progressById,
		ToLongFunction<String> counterValue)
	{
		List<PinnedRow> rows = new ArrayList<>();
		for (Goal goal : goals)
		{
			rows.add(row(goal, tree, progressById, counterValue));
		}
		return Collections.unmodifiableList(rows);
	}

	public static PinnedRow row(Goal goal, GoalTree tree, Function<String, GoalProgress> progressById,
		ToLongFunction<String> counterValue)
	{
		// Räknarmål visar hur många delmål som är klara, som i panelen.
		GoalProgress progress = goal.isAggregate()
			? GoalEvaluator.aggregateProgress(tree, goal)
			: progressById.apply(goal.getId());
		String value = value(goal, progress);
		double fraction = goal.isCompleted() ? 1.0 : progress == null ? 0.0 : progress.fraction();

		List<String> extra = new ArrayList<>();
		DropSource source = DryMeter.visibleSource(goal, progressById.apply(goal.getId()));
		String dry = source == null ? null : DryMeter.rowText(goal, counterValue.applyAsLong(source.counterKey()));
		if (dry != null)
		{
			extra.add(dry);
		}

		StringBuilder tooltip = new StringBuilder(Text.escapeJagex(goal.getDisplayTitle()));
		if (value != null)
		{
			tooltip.append("</br>").append(Text.escapeJagex(value));
		}
		if (goal.getRequirement() != null && progress != null && !goal.isAggregate())
		{
			String described = goal.getRequirement().describeProgress(progress);
			if (described != null && !described.equals(value))
			{
				tooltip.append("</br>").append(Text.escapeJagex(described).replace("\n", "</br>"));
			}
		}
		String hint = UiText.unknownHint(goal, progressById.apply(goal.getId()));
		if (hint != null)
		{
			tooltip.append("</br>").append(Text.escapeJagex(hint).replace("\n", "</br>"));
		}
		for (String line : extra)
		{
			tooltip.append("</br>").append(Text.escapeJagex(line));
		}
		if (goal.isCompleted())
		{
			tooltip.append("</br>Completed");
		}

		return PinnedRow.builder()
			.goalId(goal.getId())
			.title(goal.getDisplayTitle())
			.value(value)
			.shortValue(goal.isCompleted() ? "Done" : progress == null ? "" : percent(fraction))
			.fraction(fraction)
			.extraLines(Collections.unmodifiableList(extra))
			.completed(goal.isCompleted())
			.iconSource(goal.getRequirement() != null ? goal.getRequirement() : goal.getIcon())
			.tooltip(tooltip.toString())
			.build();
	}

	// Item-mål med exakta siffror ("1,240 / 5,000"), övriga med samma text som progressbaren
	// i panelen (KC-mål t.ex. "123 / 500 kc").
	@Nullable
	static String value(Goal goal, @Nullable GoalProgress progress)
	{
		if (progress == null)
		{
			return null;
		}
		if (goal.getRequirement() instanceof ItemRequirement && !goal.isAggregate())
		{
			return QuantityFormatter.formatNumber(progress.getCurrent()) + " / "
				+ QuantityFormatter.formatNumber(progress.getTarget());
		}
		return progress.getLabel();
	}

	// Hela procent, men aldrig "100%" för ett mål som inte är klart.
	static String percent(double fraction)
	{
		int percent = (int) Math.floor(fraction * 100);
		return Math.min(99, Math.max(0, percent)) + "%";
	}
}
