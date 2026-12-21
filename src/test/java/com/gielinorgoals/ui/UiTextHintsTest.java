package com.gielinorgoals.ui;

import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.ItemRequirement;
import java.util.Set;
import net.runelite.api.gameval.ItemID;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class UiTextHintsTest
{
	@Test
	public void checkHintIsShownOnlyWhileTheStorageIsUnknown()
	{
		Goal goal = new Goal("Yew logs");
		goal.setRequirement(new ItemRequirement(ItemID.YEW_LOGS, "Yew logs", 100, false));

		assertTrue(UiText.readHintsHtml(goal, null, Set.of(), Set.of()).contains("Use Check on your log basket"));
		assertFalse(UiText.readHintsHtml(goal, null, Set.of("LOG_BASKET"), Set.of()).contains("log basket"));
	}

	/**
	 * Issue #24: forestry basket saknar Check, så tipset säger att man tömmer den en gång.
	 */
	@Test
	public void forestryBasketHintSaysToEmptyIt()
	{
		Goal goal = new Goal("Yew logs");
		goal.setRequirement(new ItemRequirement(ItemID.YEW_LOGS, "Yew logs", 100, false));

		String hint = UiText.readHintsHtml(goal, null, Set.of(), Set.of("LOG_BASKET"));
		assertTrue(hint.contains("Empty your forestry basket once"));
		assertFalse(hint.contains("Check"));
		assertFalse(UiText.readHintsHtml(goal, null, Set.of("LOG_BASKET"), Set.of("LOG_BASKET"))
			.contains("forestry basket"));
	}
}
