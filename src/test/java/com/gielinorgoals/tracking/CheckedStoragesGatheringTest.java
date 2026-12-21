package com.gielinorgoals.tracking;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import static org.junit.Assert.assertEquals;
import org.junit.Before;
import org.junit.Test;

/**
 * Issue #22: vanlig insamling till inventory får inte dras av från en förvaring vars innehåll är känt.
 * Föremålen hamnar i inventory för att de fångats, huggits, brutits eller plockats upp, inte för att
 * förvaringen tömts, så både inventory och förvaringen ska räknas.
 */
public class CheckedStoragesGatheringTest
{
	private static final int SHARK = ItemID.RAW_SHARK;
	private static final int YEW = ItemID.YEW_LOGS;
	private static final int RANARR = ItemID.UNIDENTIFIED_RANARR;
	private static final int NO_WIDGET = 0;

	private static final Map<Integer, String> NAMES = Map.of(
		SHARK, "Raw shark", YEW, "Yew logs", RANARR, "Grimy ranarr weed");

	private final CheckedStorages storages = new CheckedStorages(id -> NAMES.getOrDefault(id, "Unknown " + id));
	private final Set<Integer> carried = new HashSet<>();

	@Before
	public void setUp()
	{
		for (StorageType type : StorageType.values())
		{
			carried.addAll(type.getItemIds());
		}
		tick(Map.of());
		// Utgångsvärden, så att senare XP är riktiga ökningar.
		for (Skill skill : Skill.values())
		{
			storages.onXp(skill, 0);
		}
	}

	/**
	 * Sebas fynd 2: korgen är full (28) och nya stockar hamnar i inventory. De ska räknas direkt.
	 */
	@Test
	public void logsChoppedWhileBasketIsFullAreCounted()
	{
		storages.onMessage("The basket contains: 28 x Yew logs");
		assertEquals(Map.of(YEW, 28L), tick(Map.of()));

		click("Chop down", "Yew tree");
		for (int logs = 1; logs <= 3; logs++)
		{
			storages.onXp(Skill.WOODCUTTING, 175 * logs);
			assertEquals(Map.of(YEW, 28L + logs), tick(Map.of(YEW, (long) logs)));
		}
	}

	/**
	 * Sebas fynd 1: ett helt inventory med stockar får inte tömma korgen i räkningen, så att Check
	 * behövs igen.
	 */
	@Test
	public void basketIsNotEmptiedByAFullInventoryOfLogs()
	{
		storages.onMessage("The basket contains: 28 x Yew logs");
		tick(Map.of());

		click("Chop down", "Yew tree");
		for (int logs = 1; logs <= 27; logs++)
		{
			storages.onXp(Skill.WOODCUTTING, 175 * logs);
			tick(Map.of(YEW, (long) logs));
		}
		// Ingen Check emellan: korgens 28 finns kvar.
		assertEquals(Map.of(YEW, 55L), tick(Map.of(YEW, 27L)));
	}

	@Test
	public void fishCaughtAfterCheckAreCounted()
	{
		storages.onMessage("The barrel contains: 28 x Raw shark");
		tick(Map.of());

		click("Harpoon", "Fishing spot");
		storages.onXp(Skill.FISHING, 110);
		assertEquals(Map.of(SHARK, 29L), tick(Map.of(SHARK, 1L)));
		storages.onXp(Skill.FISHING, 220);
		assertEquals(Map.of(SHARK, 30L), tick(Map.of(SHARK, 2L)));
	}

	@Test
	public void coalMinedAfterCheckIsCounted()
	{
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		tick(Map.of());

		click("Mine", "Coal rocks");
		storages.onXp(Skill.MINING, 50);
		assertEquals(Map.of(ItemID.COAL, 28L), tick(Map.of(ItemID.COAL, 1L)));
	}

	@Test
	public void gemFoundWhileMiningIsCounted()
	{
		click("Check", "Gem bag", ItemID.GEM_BAG);
		storages.onMessage("Sapphires: 5 / Emeralds: 0 / Rubies: 0 / Diamonds: 0 / Dragonstones: 0");
		tick(Map.of());

		click("Mine", "Iron rocks");
		storages.onMessage("You just found a Sapphire!");
		storages.onXp(Skill.MINING, 35);
		assertEquals(6L, (long) tick(Map.of(ItemID.UNCUT_SAPPHIRE, 1L, ItemID.IRON_ORE, 1L))
			.get(ItemID.UNCUT_SAPPHIRE));
	}

	@Test
	public void herbPickedUpAfterCheckIsCounted()
	{
		storages.onMessage("You look in your herb sack and see:");
		storages.onMessage("30 x Grimy ranarr weed");
		tick(Map.of());

		click("Take", "Grimy ranarr weed");
		assertEquals(Map.of(RANARR, 31L), tick(Map.of(RANARR, 1L)));
	}

	private void click(String option, String target)
	{
		click(option, target, -1);
	}

	private void click(String option, String target, int itemId)
	{
		storages.onMenuOptionClicked(option, target, itemId, NO_WIDGET);
	}

	private Map<Integer, Long> tick(Map<Integer, Long> inventory)
	{
		storages.onGameTick(carried);
		Map<Integer, Long> carriedItems = new HashMap<>(inventory);
		carried.forEach(id -> carriedItems.put(id, 1L));
		return new HashMap<>(storages.addTo(carriedItems, inventory, Map.of(), false));
	}
}
