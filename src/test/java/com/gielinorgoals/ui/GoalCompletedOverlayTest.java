package com.gielinorgoals.ui;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Ritar popupen till en bild, utan klient och fönster.
 */
public class GoalCompletedOverlayTest
{
	private static final int GOLD = 0xFFC8A048;

	@Test
	public void mainGoalIsLargerWithADoubleFrame()
	{
		PopupNotice normal = notice(false);
		PopupNotice large = notice(true);
		BufferedImage normalImage = draw(normal);
		BufferedImage largeImage = draw(large);

		assertTrue(large.width > normal.width);
		assertTrue(large.height > normal.height);
		assertEquals(GOLD, normalImage.getRGB(normal.width / 2, 2));
		assertTrue(GOLD != normalImage.getRGB(normal.width / 2, 6));
		assertEquals(GOLD, largeImage.getRGB(large.width / 2, 2));
		assertEquals(GOLD, largeImage.getRGB(large.width / 2, 6));
	}

	private static PopupNotice notice(boolean large)
	{
		return new PopupNotice("Goal completed!", "Collection log: Forestry", "23/23 sub-goals done", false, large,
			large, PopupNotice.NO_SOUND, 4000);
	}

	private static BufferedImage draw(PopupNotice notice)
	{
		BufferedImage image = new BufferedImage(600, 200, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		Dimension size = GoalCompletedOverlay.draw(graphics, notice, 1f);
		graphics.dispose();
		assertEquals(new Dimension(notice.width, notice.height), size);
		return image;
	}
}
