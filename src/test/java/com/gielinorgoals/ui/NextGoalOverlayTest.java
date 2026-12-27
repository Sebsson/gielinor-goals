package com.gielinorgoals.ui;

import com.gielinorgoals.model.NextGoals;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import net.runelite.client.ui.FontManager;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class NextGoalOverlayTest
{
	/**
	 * #33: procenten visas när den får plats i den bredd overlayen faktiskt har, även när
	 * spelaren har ändrat storleken.
	 */
	@Test
	public void percentFollowsTheWidthOfTheOverlay()
	{
		NextGoalOverlay overlay = new NextGoalOverlay(null, null);
		NextGoals.View view = new NextGoals.View("Next goals", List.of(
			new NextGoals.Entry("90 Runecraft", "83/90 (50%)", "83/90", 0.5),
			new NextGoals.Entry("A longer title for Prayer", "83/90 (50%)", "83/90", 0.5),
			new NextGoals.Entry("Manual", null, null, 0)));
		Graphics2D graphics = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB).createGraphics();
		graphics.setFont(FontManager.getRunescapeFont());

		overlay.fitValues(view, graphics);
		assertEquals(Arrays.asList("83/90 (50%)", "83/90", null), overlay.getValues());
		overlay.setPreferredSize(new Dimension(130, 0));
		overlay.fitValues(view, graphics);
		assertEquals(Arrays.asList("83/90", "83/90", null), overlay.getValues());
		overlay.setPreferredSize(new Dimension(320, 0));
		overlay.fitValues(view, graphics);
		assertEquals(Arrays.asList("83/90 (50%)", "83/90 (50%)", null), overlay.getValues());
		graphics.dispose();
	}
}
