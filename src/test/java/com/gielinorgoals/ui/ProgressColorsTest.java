package com.gielinorgoals.ui;

import com.gielinorgoals.model.GoalProgress;
import java.awt.Color;
import net.runelite.client.ui.ColorScheme;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import org.junit.Test;

public class ProgressColorsTest
{
	private static final Color ORANGE = new Color(230, 150, 30);
	private static final Color YELLOW = new Color(214, 190, 40);
	private static final Color MUTED_GREEN = new Color(128, 168, 62);

	@Test
	public void scaleFollowsTheShareDone()
	{
		assertEquals(ORANGE, ProgressColors.color(0, false));
		assertEquals(ORANGE, ProgressColors.color(0.3, false));
		assertEquals(ORANGE, ProgressColors.color(0.5, false));
		assertEquals(new Color(222, 170, 35), ProgressColors.color(0.625, false));
		assertEquals(YELLOW, ProgressColors.color(0.75, false));
		assertEquals(new Color(171, 179, 51), ProgressColors.color(0.875, false));
		assertEquals(new Color(131, 169, 61), ProgressColors.color(0.99, false));
	}

	@Test
	public void brightGreenIsOnlyForCompletedGoals()
	{
		assertEquals(MUTED_GREEN, ProgressColors.color(1, false));
		assertEquals(ColorScheme.PROGRESS_COMPLETE_COLOR, ProgressColors.color(1, true));
		// Avbockat för hand innan siffrorna är uppfyllda.
		assertEquals(ColorScheme.PROGRESS_COMPLETE_COLOR, ProgressColors.color(0.2, true));

		RowProgressBar bar = new RowProgressBar();
		// Alla delmål klara, men målets eget krav är det inte.
		bar.setProgress(new GoalProgress(2, 2, true, "2/2"));
		assertEquals(MUTED_GREEN, bar.getForeground());
	}

	@Test
	public void valuesOutsideTheScaleAreClamped()
	{
		assertEquals(ORANGE, ProgressColors.color(-1, false));
		assertEquals(MUTED_GREEN, ProgressColors.color(2, false));
	}

	@Test
	public void mapIsRepaintedWhenColorOrPercentChanges()
	{
		GoalProgress before = new GoalProgress(6_100_000, 10_000_000, false, "6M/10M");
		assertEquals(GoalMapWindow.progressHash(before, false), GoalMapWindow.progressHash(before, false));
		// Samma text men en annan nyans.
		assertNotEquals(GoalMapWindow.progressHash(before, false),
			GoalMapWindow.progressHash(new GoalProgress(6_900_000, 10_000_000, false, "6M/10M"), false));
		// Samma nivå och färg men en annan procent.
		assertNotEquals(GoalMapWindow.progressHash(new GoalProgress(40, 100, false, "83/90", true), false),
			GoalMapWindow.progressHash(new GoalProgress(41, 100, false, "83/90", true), false));
		assertNotEquals(GoalMapWindow.progressHash(before, false), GoalMapWindow.progressHash(before, true));
	}
}
