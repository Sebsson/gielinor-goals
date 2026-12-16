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
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.Point;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ComponentConstants;
import net.runelite.client.util.ColorUtil;

/**
 * Fästa mål som en flyttbar panel i spelet (D20), en rad per mål med ikon, titel, värde,
 * typspecifika rader och progressbar. Raderna kommer färdiga från {@link PinnedGoalsDisplay};
 * render gör bara layouten en gång per ny uppsättning rader och ritar sedan.
 */
@Singleton
public class PinnedGoalsOverlay extends Overlay
{
	static final String UNPIN = "Unpin";
	static final String MOVE_UP = "Move up";
	static final String MOVE_DOWN = "Move down";

	private static final int WIDTH = 200;
	private static final int PAD = 5;
	private static final int ICON_BOX = 18;
	private static final int ICON_GAP = 4;
	private static final int ROW_GAP = 5;
	private static final int BAR_HEIGHT = 4;
	private static final int BAR_GAP = 2;
	private static final int CHECK_WIDTH = 10;
	private static final Color BAR_BACKGROUND = new Color(0, 0, 0, 150);
	private static final Color BAR_FOREGROUND = new Color(255, 152, 31);
	private static final Color BAR_DONE = new Color(0, 180, 0);
	private static final Color EXTRA = new Color(170, 170, 170);
	private static final Color DIMMED = new Color(140, 140, 140);
	private static final Color PULSE = new Color(0, 255, 0);
	private static final Color BORDER = new Color(56, 48, 35);
	private static final int PULSE_PERIOD_MS = 750;

	private final Client client;
	private final GoalManager goalManager;
	private final PinnedIcons icons;

	private volatile List<PinnedRow> rows = Collections.emptyList();
	private volatile boolean enabled;

	// Layouten för senaste raderna; görs om bara när raderna byts. Klienttråden.
	@Nullable
	private Layout layout;
	// Målet högerklicksmenyn gäller just nu. Klienttråden.
	@Nullable
	private String menuGoalId;

	private static final class Layout
	{
		final List<PinnedRow> rows;
		final List<String> titles = new ArrayList<>();
		final int[] tops;
		final int[] heights;
		int height;

		Layout(List<PinnedRow> rows)
		{
			this.rows = rows;
			tops = new int[rows.size()];
			heights = new int[rows.size()];
		}
	}

	@Inject
	PinnedGoalsOverlay(Client client, GoalManager goalManager, PinnedIcons icons)
	{
		this.client = client;
		this.goalManager = goalManager;
		this.icons = icons;
		setPosition(OverlayPosition.TOP_LEFT);
		setMovable(true);
		setSnappable(true);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE, "Gielinor Goals pinned goals");
	}

	/**
	 * Nya rader från EDT.
	 */
	public void setRows(List<PinnedRow> rows)
	{
		this.rows = rows;
	}

	public void setEnabled(boolean enabled)
	{
		this.enabled = enabled;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		List<PinnedRow> current = rows;
		if (!enabled || current.isEmpty() || client.getGameState() != GameState.LOGGED_IN)
		{
			updateMenu(null, -1, 0);
			return null;
		}

		Font titleFont = FontManager.getRunescapeFont();
		Font smallFont = FontManager.getRunescapeSmallFont();
		FontMetrics titleMetrics = graphics.getFontMetrics(titleFont);
		FontMetrics smallMetrics = graphics.getFontMetrics(smallFont);
		Layout l = layout;
		if (l == null || l.rows != current)
		{
			l = layout(current, titleMetrics, smallMetrics);
			layout = l;
		}

		long now = System.currentTimeMillis();
		graphics.setColor(ComponentConstants.STANDARD_BACKGROUND_COLOR);
		graphics.fillRect(0, 0, WIDTH, l.height);
		graphics.setColor(BORDER);
		graphics.drawRect(0, 0, WIDTH - 1, l.height - 1);

		int textX = PAD + ICON_BOX + ICON_GAP;
		int textRight = WIDTH - PAD;
		for (int i = 0; i < current.size(); i++)
		{
			PinnedRow row = current.get(i);
			int top = l.tops[i];
			drawPulse(graphics, row, top, l.heights[i], now);

			BufferedImage icon = icons.get(row.getGoalId());
			if (icon != null)
			{
				int iconSize = Math.min(ICON_BOX, Math.max(icon.getWidth(), icon.getHeight()));
				graphics.drawImage(icon, PAD + (ICON_BOX - iconSize) / 2, top, iconSize, iconSize, null);
			}

			Color text = row.isCompleted() ? DIMMED : Color.WHITE;
			int y = top + titleMetrics.getAscent();
			graphics.setFont(titleFont);
			drawShadowed(graphics, l.titles.get(i), textX, y, text);
			int valueRight = textRight;
			if (row.getValue() != null)
			{
				int valueWidth = titleMetrics.stringWidth(row.getValue());
				drawShadowed(graphics, row.getValue(), valueRight - valueWidth, y,
					row.isCompleted() ? DIMMED : ProgressColors.forFraction(row.getFraction()));
				valueRight -= valueWidth + 3;
			}
			if (row.isCompleted())
			{
				drawCheck(graphics, valueRight - CHECK_WIDTH, y - 8);
			}

			y += titleMetrics.getDescent();
			graphics.setFont(smallFont);
			for (String line : row.getExtraLines())
			{
				y += smallMetrics.getAscent();
				drawShadowed(graphics, line, textX, y, EXTRA);
				y += smallMetrics.getDescent();
			}
			if (row.getValue() != null || row.isCompleted())
			{
				y += BAR_GAP;
				int barWidth = textRight - textX;
				graphics.setColor(BAR_BACKGROUND);
				graphics.fillRect(textX, y, barWidth, BAR_HEIGHT);
				graphics.setColor(row.isCompleted() ? BAR_DONE : BAR_FOREGROUND);
				graphics.fillRect(textX, y, (int) Math.round(barWidth * row.getFraction()), BAR_HEIGHT);
			}
		}

		updateMenu(current, l);
		return new Dimension(WIDTH, l.height);
	}

	// Görs en gång per ny uppsättning rader: titlar kortas så att värdet får plats.
	private static Layout layout(List<PinnedRow> rows, FontMetrics titleMetrics, FontMetrics smallMetrics)
	{
		Layout l = new Layout(rows);
		int textX = PAD + ICON_BOX + ICON_GAP;
		int y = PAD;
		for (int i = 0; i < rows.size(); i++)
		{
			PinnedRow row = rows.get(i);
			int available = WIDTH - PAD - textX;
			if (row.getValue() != null)
			{
				available -= titleMetrics.stringWidth(row.getValue()) + 6;
			}
			if (row.isCompleted())
			{
				available -= CHECK_WIDTH + 3;
			}
			l.titles.add(fit(row.getTitle(), available, titleMetrics));

			int height = titleMetrics.getHeight() + row.getExtraLines().size() * smallMetrics.getHeight();
			if (row.getValue() != null || row.isCompleted())
			{
				height += BAR_GAP + BAR_HEIGHT;
			}
			height = Math.max(height, ICON_BOX);
			l.tops[i] = y;
			l.heights[i] = height;
			y += height + ROW_GAP;
		}
		l.height = y - ROW_GAP + PAD;
		return l;
	}

	static String fit(String text, int width, FontMetrics metrics)
	{
		if (metrics.stringWidth(text) <= width)
		{
			return text;
		}
		String ellipsis = "...";
		int end = text.length();
		while (end > 0 && metrics.stringWidth(text.substring(0, end) + ellipsis) > width)
		{
			end--;
		}
		return text.substring(0, end) + ellipsis;
	}

	// Kort grön puls när ett fäst mål klaras.
	private static void drawPulse(Graphics2D graphics, PinnedRow row, int top, int height, long now)
	{
		if (row.getPulseStart() <= 0)
		{
			return;
		}
		long elapsed = now - row.getPulseStart();
		if (elapsed < 0 || elapsed >= PinnedGoalsDisplay.CELEBRATE_MS)
		{
			return;
		}
		double wave = 0.5 + 0.5 * Math.cos(2 * Math.PI * elapsed / PULSE_PERIOD_MS);
		float alpha = (float) (0.35 * wave * (1.0 - (double) elapsed / PinnedGoalsDisplay.CELEBRATE_MS));
		Composite old = graphics.getComposite();
		graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
		graphics.setColor(PULSE);
		graphics.fillRect(2, top - 2, WIDTH - 4, height + 4);
		graphics.setComposite(old);
	}

	// RuneScape-fonten saknar ✓, så bocken ritas.
	private static void drawCheck(Graphics2D graphics, int x, int y)
	{
		Stroke oldStroke = graphics.getStroke();
		Object oldAntialias = graphics.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setStroke(new BasicStroke(2f));
		graphics.setColor(BAR_DONE);
		graphics.drawLine(x, y + 4, x + 3, y + 7);
		graphics.drawLine(x + 3, y + 7, x + 9, y);
		graphics.setStroke(oldStroke);
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAntialias);
	}

	private static void drawShadowed(Graphics2D graphics, String text, int x, int y, Color color)
	{
		graphics.setColor(Color.BLACK);
		graphics.drawString(text, x + 1, y + 1);
		graphics.setColor(color);
		graphics.drawString(text, x, y);
	}

	// Högerklicksmenyn gäller raden under musen.
	private void updateMenu(List<PinnedRow> current, Layout l)
	{
		Rectangle bounds = getBounds();
		Point mouse = client.getMouseCanvasPosition();
		if (bounds == null || mouse == null || !bounds.contains(mouse.getX(), mouse.getY()))
		{
			updateMenu(null, -1, 0);
			return;
		}
		int y = mouse.getY() - bounds.y;
		List<PinnedRow> pinned = new ArrayList<>();
		for (PinnedRow row : current)
		{
			if (!row.isLeaving())
			{
				pinned.add(row);
			}
		}
		for (int i = 0; i < current.size(); i++)
		{
			if (y >= l.tops[i] - ROW_GAP / 2 && y < l.tops[i] + l.heights[i] + ROW_GAP / 2)
			{
				PinnedRow row = current.get(i);
				updateMenu(row.isLeaving() ? null : row, pinned.indexOf(row), pinned.size());
				return;
			}
		}
		updateMenu(null, -1, 0);
	}

	private void updateMenu(@Nullable PinnedRow row, int index, int count)
	{
		String id = row == null ? null : row.getGoalId();
		// Titeln ingår, så att menyn följer med om målet byter namn medan musen är kvar.
		String key = id == null ? null : id + ":" + index + ":" + count + ":" + row.getTitle();
		if (Objects.equals(key, menuGoalId))
		{
			return;
		}
		menuGoalId = key;
		getMenuEntries().removeIf(entry -> entry.getMenuAction() == MenuAction.RUNELITE_OVERLAY);
		if (row == null)
		{
			return;
		}
		String target = ColorUtil.wrapWithColorTag(row.getTitle(), JagexColors.MENU_TARGET);
		if (index < count - 1)
		{
			addMenuEntry(MenuAction.RUNELITE_OVERLAY, MOVE_DOWN, target,
				e -> SwingUtilities.invokeLater(() -> goalManager.movePin(id, 1)));
		}
		if (index > 0)
		{
			addMenuEntry(MenuAction.RUNELITE_OVERLAY, MOVE_UP, target,
				e -> SwingUtilities.invokeLater(() -> goalManager.movePin(id, -1)));
		}
		addMenuEntry(MenuAction.RUNELITE_OVERLAY, UNPIN, target,
			e -> SwingUtilities.invokeLater(() -> goalManager.unpin(id)));
	}
}
