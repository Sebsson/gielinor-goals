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

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.MenuAction;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.ui.overlay.infobox.InfoBox;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import net.runelite.client.util.ColorUtil;

/**
 * Fästa mål som infoboxar (D20): ikon och procent, detaljerna i tooltipen. Infoboxarna görs
 * om bara när raderna ändras. Används på EDT; InfoBoxManager är trådsäker.
 */
@Singleton
@RequiredArgsConstructor(access = AccessLevel.PACKAGE, onConstructor = @__(@Inject))
public class PinnedGoalInfoBoxes
{
	public static final String UNPIN = "Unpin";
	private static final int PULSE_PERIOD_MS = 750;

	private final InfoBoxManager infoBoxManager;
	private final PinnedIcons icons;
	// Mål-id → infobox, i visningsordning.
	private final Map<String, PinnedInfoBox> boxes = new LinkedHashMap<>();
	@Nullable
	private Plugin plugin;
	@Nullable
	private BufferedImage fallbackImage;

	/**
	 * En infobox för ett fäst mål. Raden byts när målet ändras; getText och färgen läser bara den.
	 */
	public static final class PinnedInfoBox extends InfoBox
	{
		@Getter
		private volatile PinnedRow row;

		PinnedInfoBox(BufferedImage image, Plugin plugin, PinnedRow row)
		{
			super(image, plugin);
			setRow(row);
		}

		void setRow(PinnedRow row)
		{
			this.row = row;
			setTooltip(row.getTooltip());
			List<OverlayMenuEntry> entries = new ArrayList<>();
			if (!row.isLeaving())
			{
				entries.add(new OverlayMenuEntry(MenuAction.RUNELITE_INFOBOX, UNPIN,
					ColorUtil.wrapWithColorTag(row.getTitle(), JagexColors.MENU_TARGET)));
			}
			setMenuEntries(entries);
		}

		@Override
		public String getText()
		{
			return row.getShortValue();
		}

		@Override
		public Color getTextColor()
		{
			PinnedRow current = row;
			if (current.getPulseStart() > 0)
			{
				long elapsed = System.currentTimeMillis() - current.getPulseStart();
				if (elapsed >= 0 && elapsed < PinnedGoalsDisplay.CELEBRATE_MS)
				{
					return (elapsed / (PULSE_PERIOD_MS / 2)) % 2 == 0 ? Color.GREEN : Color.WHITE;
				}
			}
			if (current.isCompleted())
			{
				return Color.GREEN.darker();
			}
			return ProgressColors.forFraction(current.getFraction());
		}
	}

	/**
	 * @param fallbackImage bild för mål utan ikon och tills ikonen laddats
	 */
	public void init(Plugin plugin, BufferedImage fallbackImage)
	{
		this.plugin = plugin;
		this.fallbackImage = fallbackImage;
	}

	/**
	 * Visar raderna; tom lista tar bort alla infoboxar.
	 */
	public void show(List<PinnedRow> rows)
	{
		if (plugin == null)
		{
			return;
		}
		List<String> order = new ArrayList<>();
		rows.forEach(row -> order.add(row.getGoalId()));
		if (!order.equals(new ArrayList<>(boxes.keySet())))
		{
			// Ny ordning eller nya mål: infoboxarna läggs till i rätt ordning från början.
			clear();
			for (PinnedRow row : rows)
			{
				BufferedImage image = icons.get(row.getGoalId());
				PinnedInfoBox box = new PinnedInfoBox(image != null ? image : fallbackImage, plugin, row);
				boxes.put(row.getGoalId(), box);
				infoBoxManager.addInfoBox(box);
			}
			return;
		}
		for (PinnedRow row : rows)
		{
			boxes.get(row.getGoalId()).setRow(row);
		}
	}

	/**
	 * En ikon har laddats färdigt.
	 */
	public void imageLoaded(String goalId, BufferedImage image)
	{
		PinnedInfoBox box = boxes.get(goalId);
		if (box != null)
		{
			box.setImage(image);
			infoBoxManager.updateInfoBoxImage(box);
		}
	}

	public void clear()
	{
		for (PinnedInfoBox box : boxes.values())
		{
			infoBoxManager.removeInfoBox(box);
		}
		boxes.clear();
	}
}
