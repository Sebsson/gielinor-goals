package com.gielinorgoals.ui;

import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.ItemRequirement;
import java.util.Set;
import net.runelite.api.gameval.ItemID;
import static org.junit.Assert.assertEquals;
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
	 * Issue #29: en gem sack ersätter gem bag och de mindre påsarna, så ett tips räcker, och det försvinner när
	 * någon av dem är känd.
	 */
	@Test
	public void gemHintIsShownOnceAndCoversTheSack()
	{
		Goal sapphires = new Goal("Sapphires");
		sapphires.setRequirement(new ItemRequirement(ItemID.UNCUT_SAPPHIRE, "Uncut sapphire", 100, false));
		assertEquals("<br><i>Use Check on your gem bag or gem sack to count what is in it.</i>",
			UiText.readHintsHtml(sapphires, null, Set.of(), Set.of()));
		assertEquals("", UiText.readHintsHtml(sapphires, null, Set.of("GEM_BAG"), Set.of()));
		assertEquals("", UiText.readHintsHtml(sapphires, null, Set.of("GEM_SACK"), Set.of()));

		Goal opals = new Goal("Opals");
		opals.setRequirement(new ItemRequirement(ItemID.UNCUT_OPAL, "Uncut opal", 100, false));
		assertEquals("<br><i>Use Check on your gem pouch, satchel, tote or sack to count what is in it.</i>",
			UiText.readHintsHtml(opals, null, Set.of("GEM_BAG"), Set.of()));
		assertEquals("", UiText.readHintsHtml(opals, null, Set.of("GEM_SACK"), Set.of()));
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
