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
import com.gielinorgoals.tracking.StorageType;
import java.awt.Color;
import java.time.LocalDate;
import java.util.Set;
import javax.annotation.Nullable;
import net.runelite.client.ui.ColorScheme;

/**
 * Texthjälp som delas av panelen, kartan och dialogerna.
 */
final class UiText {
	// Orange när ett slutdatum är nära, rött när det har passerat (D53). Texten säger alltid samma sak.
	static final Color SOON_COLOR = ColorScheme.BRAND_ORANGE;
	static final Color OVERDUE_COLOR = new Color(255, 90, 80);

	private UiText() {
	}

	/**
	 * Tips om hur målets progress blir känd, eller null om den är det eller målet är klart.
	 */
	@Nullable
	static String unknownHint(Goal goal, @Nullable GoalProgress progress) {
		return goal.getRequirement() == null || progress != null || goal.isCompleted()
			? null : goal.getRequirement().unknownHint();
	}

	/**
	 * Kravets siffror för hover-texten. Ej klara nivåmål får procenten på första raden, eftersom
	 * stapeln kan sakna plats för den.
	 */
	@Nullable
	static String describeProgress(Goal goal, GoalProgress progress) {
		String text = goal.getRequirement().describeProgress(progress);
		return text == null || goal.isCompleted() ? text : text.replaceFirst("\n", progress.percentSuffix() + "\n");
	}

	/**
	 * Hover-radernas tips om vad spelaren själv måste öppna eller kontrollera för att målet ska
	 * räknas rätt, som HTML med en inledande radbrytning per tips. Tom om det inte finns något.
	 */
	static String readHintsHtml(Goal goal, @Nullable GoalProgress progress, Set<String> knownStorages,
		Set<String> storagesWithoutCheck) {
		StringBuilder html = new StringBuilder();
		if (goal.getRequirement() instanceof ItemRequirement && !goal.isCompleted()) {
			// Innehållet kan bara läsas när spelaren själv kontrollerar förvaringen (D22); är det känt behövs inget (D44).
			for (StorageType storage : StorageType.holding(((ItemRequirement) goal.getRequirement()).countedItemIds())) {
				// En gem sack ersätter gem bag och de mindre påsarna, så den nämns i deras tips i stället (D50).
				boolean replaceable = storage == StorageType.GEM_BAG || storage == StorageType.GEM_POUCH;
				if (storage == StorageType.GEM_SACK || knownStorages.contains(storage.name())
					|| replaceable && knownStorages.contains(StorageType.GEM_SACK.name())) {
					continue;
				}
				if (storagesWithoutCheck.contains(storage.name())) {
					// Forestry basket saknar Check; en tömning gör innehållet känt (D46).
					html.append("<br><i>Empty your forestry basket once (View &gt; Empty basket) to count what"
						+ " it gathers.</i>");
				} else {
					html.append("<br><i>Use Check on your ").append(storage.getLabel())
						.append(" to count what is in it.</i>");
				}
			}
		}
		String hint = unknownHint(goal, progress);
		if (hint != null) {
			html.append("<br><i>").append(escapeHtml(hint).replace("\n", "<br>")).append("</i>");
		}
		return html.toString();
	}

	/**
	 * Färgen på ett slutdatum.
	 */
	static Color deadlineColor(Deadlines.State state) {
		return state == Deadlines.State.OVERDUE ? OVERDUE_COLOR
			: state == Deadlines.State.SOON ? SOON_COLOR : ColorScheme.LIGHT_GRAY_COLOR;
	}

	/**
	 * Raden om målets slutdatum i sin färg, t.ex. "Due 31 Dec 2026, 4 days left".
	 */
	static String deadlineHtml(Goal goal, LocalDate today) {
		return String.format("<font color='#%06x'>%s</font>",
			deadlineColor(Deadlines.state(goal, today)).getRGB() & 0xffffff, Deadlines.describe(goal, today));
	}

	/**
	 * Användarens text får inte tolkas som HTML i en JLabel.
	 */
	static String escapeHtml(String text) {
		return text.replace("&", "&amp;")
			.replace("<", "&lt;")
			.replace(">", "&gt;")
			.replace("\"", "&quot;");
	}

	/**
	 * Var en räknares värde kommer ifrån, t.ex. "From chat, 2 minutes ago", eller att det
	 * inte är känt än.
	 */
	static String counterSource(@Nullable ActivityCounters.Counter counter) {
		if (counter == null) {
			return "Count not known yet";
		}
		return "From " + counter.getSource().getLabel() + ", "
			+ GielinorGoalsPanel.formatAge(System.currentTimeMillis() - counter.getUpdatedAt());
	}
}
