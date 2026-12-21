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

		assertTrue(UiText.readHintsHtml(goal, null, Set.of()).contains("log basket"));
		assertFalse(UiText.readHintsHtml(goal, null, Set.of("LOG_BASKET")).contains("log basket"));
	}
}
