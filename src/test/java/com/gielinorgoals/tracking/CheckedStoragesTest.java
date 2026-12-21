package com.gielinorgoals.tracking;

import com.gielinorgoals.persistence.ContainerCache;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

public class CheckedStoragesTest
{
	private static final int SHARK = ItemID.RAW_SHARK;
	private static final int YEW = ItemID.YEW_LOGS;
	private static final int RANARR = ItemID.UNIDENTIFIED_RANARR;
	private static final int NO_WIDGET = 0;

	private static final Map<Integer, String> NAMES = Map.of(
		SHARK, "Raw shark", ItemID.RAW_SHRIMP, "Raw shrimps", ItemID.SNAKEBOSS_EEL, "Sacred eel",
		YEW, "Yew logs", ItemID.LOGS, "Logs",
		RANARR, "Grimy ranarr weed", ItemID.UNIDENTIFIED_GUAM, "Grimy guam leaf");

	private final CheckedStorages storages = new CheckedStorages(id -> NAMES.getOrDefault(id, "Unknown " + id));
	private final Set<Integer> carried = new HashSet<>();

	@Before
	public void setUp()
	{
		for (StorageType type : StorageType.values())
		{
			carried.addAll(type.getItemIds());
		}
		// Utgångsläget: inget någon annanstans.
		tick(Map.of());
	}

	@Test
	public void listsWithLineBreaksTagsAndPluralsAreRead()
	{
		storages.onMessage("<col=ff0000>The barrel contains:</col><br>27 x Raw<br>shark, 1 x Raw shrimps.");
		assertEquals(Map.of(SHARK, 27L, ItemID.RAW_SHRIMP, 1L), tick(Map.of()));

		storages.onMessage("The basket contains: 20 x Yew logs, 3 x Logs");
		assertEquals(Map.of(SHARK, 27L, ItemID.RAW_SHRIMP, 1L, YEW, 20L, ItemID.LOGS, 3L), tick(Map.of()));
	}

	@Test
	public void coalAmountsAreRead()
	{
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		assertEquals(Map.of(ItemID.COAL, 27L), tick(Map.of()));
		storages.onMessage("The coal bag still contains one piece of coal.");
		assertEquals(Map.of(ItemID.COAL, 1L), tick(Map.of()));
		storages.onMessage("The coal bag is now empty.");
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void gemsAreReadOnlyAfterCheckOnGemBag()
	{
		String line = "Sapphires: 5 / Emeralds: 4 / Rubies: 3 / Diamonds: 2 / Dragonstones: 1";
		storages.onMessage(line);
		assertTrue(tick(Map.of()).isEmpty());

		click("Check", "Gem bag", ItemID.GEM_BAG);
		storages.onMessage(line);
		assertEquals(Long.valueOf(5), tick(Map.of()).get(ItemID.UNCUT_SAPPHIRE));
	}

	@Test
	public void herbLinesAreReadTogether()
	{
		storages.onMessage("You look in your herb sack and see:");
		storages.onMessage("12 x Grimy guam leaf");
		storages.onMessage("30 x Grimy ranarr weed");

		assertEquals(Map.of(ItemID.UNIDENTIFIED_GUAM, 12L, RANARR, 30L), tick(Map.of()));
	}

	@Test
	public void unknownFormatOrItemIsNotCountedAndForgetsOldContents()
	{
		storages.onMessage("The barrel contains: 5 x Raw shark");
		storages.onMessage("The barrel contains: 5 x Raw shark, 3 x Raw moonfish");
		assertTrue(tick(Map.of()).isEmpty());

		storages.onMessage("You look in your herb sack and see:");
		storages.onMessage("30 x Grimy ranarr weed");
		storages.onMessage("2 x Grimy mystery");
		assertTrue(tick(Map.of()).isEmpty());

		storages.onMessage("The barrel contains: lots of fish");
		storages.onMessage("You catch a shark!");
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void emptyOptionForgetsBeforeItemsArriveInBank()
	{
		checkSharks(28);
		click("Empty", "<col=ff9040>Fish barrel</col>", ItemID.FISH_BARREL_CLOSED);

		assertTrue(tick(Map.of()).isEmpty());
		assertEquals(Map.of(SHARK, 28L), tick(Map.of(SHARK, 28L)));
	}

	@Test
	public void missedEmptyingIntoTheBankIsNeverCountedTwice()
	{
		checkSharks(28);
		// Ingen känd signal om tömningen, men fiskarna dyker upp i banken, i två omgångar (D44: ökningar i
		// banken dras alltid av).
		assertEquals(Map.of(SHARK, 28L), tickWithBank(Map.of(), Map.of(SHARK, 10L)));
		assertEquals(Map.of(SHARK, 28L), tickWithBank(Map.of(), Map.of(SHARK, 28L)));
		assertEquals(Map.of(SHARK, 30L), tickWithBank(Map.of(), Map.of(SHARK, 30L)));
	}

	@Test
	public void missedEmptyingAfterAnUnknownClickIsNeverCountedTwice()
	{
		checkSharks(28);
		// Ett klick vi inte känner till, och fiskarna dyker upp i inventory, i två omgångar.
		click("Unload", "Strange machine", -1);
		assertEquals(Map.of(SHARK, 28L), tick(Map.of(SHARK, 10L)));
		assertEquals(Map.of(SHARK, 28L), tick(Map.of(SHARK, 28L)));
	}

	@Test
	public void checkAndEmptyingInSameTickIsNotCountedTwice()
	{
		click("Empty", "Fish barrel", ItemID.FISH_BARREL_OPEN);
		// Svaret på en tidigare Check kommer efter klicket, i samma tick som fiskarna.
		storages.onMessage("The barrel contains: 28 x Raw shark");

		assertEquals(Map.of(SHARK, 28L), tick(Map.of(SHARK, 28L)));
	}

	@Test
	public void movingBetweenInventoryAndBankKeepsContents()
	{
		tick(Map.of(SHARK, 10L));
		checkSharks(28);

		// Samma summa utanför förvaringen: uttag eller insättning i banken.
		assertEquals(Map.of(SHARK, 38L), tick(Map.of(SHARK, 10L)));
	}

	@Test
	public void depositBoxDepositKeepsContents()
	{
		DepositBox box = new DepositBox();
		ContainerCache bank = new ContainerCache(1L, Map.of(SHARK, 100L));
		tick(Map.of(SHARK, 110L));
		checkSharks(28);
		assertEquals(Map.of(SHARK, 138L), tick(Map.of(SHARK, 110L)));

		box.beforeCarriedChange(() -> Map.of(SHARK, 10L), true);
		ContainerCache updated = bank.withAdded(box.onGameTick(Map::of, true));

		assertEquals(Map.of(SHARK, 138L), tick(updated.getItems()));
	}

	@Test
	public void emptyingIntoDepositBoxIsCountedOnceWhenBankOpens()
	{
		tick(Map.of(SHARK, 100L));
		checkSharks(28);
		assertTrue(click("Empty", "Fish barrel", ItemID.FISH_BARREL_CLOSED));
		assertEquals(Map.of(SHARK, 100L), tick(Map.of(SHARK, 100L)));

		assertEquals(Map.of(SHARK, 128L), tick(Map.of(SHARK, 128L)));
	}

	@Test
	public void emptyAllContainersButtonForgetsEverything()
	{
		checkSharks(28);
		storages.onMessage("The coal bag contains 27 pieces of coal.");

		assertTrue(storages.onMenuOptionClicked("Empty containers", "", -1, InterfaceID.Bankmain.DEPOSITCONTAINERS));
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void harmlessClicksKeepContentsButOthersForget()
	{
		checkSharks(28);
		assertFalse(click("Fill", "Fish barrel", ItemID.FISH_BARREL_CLOSED));
		assertFalse(click("Open", "Fish barrel", ItemID.FISH_BARREL_CLOSED));
		assertFalse(storages.onMenuOptionClicked("Use", "Raw shark -> Fish barrel", ItemID.FISH_BARREL_CLOSED, NO_WIDGET));
		// Ett annat föremål med Empty rör inte förvaringarna.
		assertFalse(storages.onMenuOptionClicked("Empty", "Vial of water", ItemID.VIAL_WATER, NO_WIDGET));
		assertEquals(Map.of(SHARK, 28L), tick(Map.of()));

		// Buren: inget item-id i menyvalet.
		assertTrue(storages.onMenuOptionClicked("Empty to bank", "Open fish sack barrel", -1, NO_WIDGET));
		assertTrue(tick(Map.of()).isEmpty());

		checkSharks(28);
		assertTrue(storages.onMenuOptionClicked("Use", "Fish barrel -> Bank deposit box", -1, NO_WIDGET));
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void leavingInventoryDeathAndResetForget()
	{
		checkSharks(28);
		carried.removeAll(StorageType.FISH_BARREL.getItemIds());
		assertTrue(tick(Map.of()).isEmpty());

		carried.addAll(StorageType.FISH_BARREL.getItemIds());
		assertTrue(tick(Map.of()).isEmpty());
		checkSharks(28);
		storages.onDeath();
		assertTrue(tick(Map.of()).isEmpty());

		checkSharks(28);
		storages.reset();
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void xpInConsumingSkillForgetsButBoostsDoNot()
	{
		storages.onXp(Skill.SMITHING, 1000);
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		storages.onXp(Skill.SMITHING, 1000);
		storages.onXp(Skill.MINING, 10);
		storages.onXp(Skill.MINING, 60);
		assertEquals(Map.of(ItemID.COAL, 27L), tick(Map.of()));

		storages.onXp(Skill.SMITHING, 1030);
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void checkWithoutKnownAnswerForgetsOldContents()
	{
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		click("Check", "Coal bag", ItemID.COAL_BAG);
		storages.onMessage("There is nothing in the coal bag.");
		for (int i = 0; i < 5; i++)
		{
			tick(Map.of());
		}
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void answeredCheckKeepsContents()
	{
		click("Check", "Coal bag", ItemID.COAL_BAG);
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		for (int i = 0; i < 10; i++)
		{
			assertEquals(Map.of(ItemID.COAL, 27L), tick(Map.of()));
		}
		storages.onMessage("The coal bag is still empty.");
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void firstKnownXpForgets()
	{
		// Pluginet slogs på mitt i spelet, så inget utgångsvärde finns.
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		storages.onXp(Skill.SMITHING, 1030);
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void partlyEmptiedCoalBagKeepsTheAnsweredAmount()
	{
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		tick(Map.of());
		click("Empty", "Coal bag", ItemID.COAL_BAG);
		storages.onMessage("The coal bag still contains 17 pieces of coal.");
		assertEquals(Map.of(ItemID.COAL, 27L), tick(Map.of(ItemID.COAL, 10L)));
		// Ökningar strax efter klicket kan vara en till tömning och dras av.
		assertEquals(Map.of(ItemID.COAL, 27L), tick(Map.of(ItemID.COAL, 15L)));
		assertEquals(Map.of(ItemID.COAL, 27L), tick(Map.of(ItemID.COAL, 15L)));
		// Därefter är en ökning vanlig insamling, och påsens 12 ligger kvar (D44).
		click("Mine", "Coal rocks", -1);
		assertEquals(Map.of(ItemID.COAL, 28L), tick(Map.of(ItemID.COAL, 16L)));
	}

	@Test
	public void coalCheckAnswerMixedWithEmptyIsNotCountedTwice()
	{
		click("Check", "Coal bag", ItemID.COAL_BAG);
		click("Empty", "Coal bag", ItemID.COAL_BAG);
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		assertEquals(Map.of(ItemID.COAL, 27L), tick(Map.of(ItemID.COAL, 27L)));
	}

	@Test
	public void fillingIsRecognized()
	{
		assertTrue(storages.isFilling("Fill", "Fish barrel", ItemID.FISH_BARREL_CLOSED));
		assertTrue(storages.isFilling("Use", "Raw shark -> Fish barrel", -1));
		assertFalse(storages.isFilling("Use", "Fish barrel -> Bank deposit box", -1));
		assertFalse(storages.isFilling("Fill", "Vial", ItemID.VIAL_EMPTY));
	}

	@Test
	public void fillingKeepsTheTotal()
	{
		checkSharks(5);
		tick(Map.of(SHARK, 20L));
		checkSharks(5);
		assertEquals(Map.of(SHARK, 25L), tick(Map.of(SHARK, 20L)));
		click("Fill", "Fish barrel", ItemID.FISH_BARREL_CLOSED);
		assertEquals(Map.of(SHARK, 25L), tick(Map.of(SHARK, 20L)));
		assertEquals(Map.of(SHARK, 25L), tick(Map.of()));

		// Nästa Check ersätter värdet.
		checkSharks(24);
		assertEquals(Map.of(SHARK, 24L), tick(Map.of()));
	}

	@Test
	public void unknownContentsCountOnlyWhatWasMoved()
	{
		tick(Map.of(YEW, 10L, ItemID.LOGS, 3L, SHARK, 2L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		assertEquals(Map.of(YEW, 10L, ItemID.LOGS, 3L, SHARK, 2L), tick(Map.of(SHARK, 2L)));
	}

	@Test
	public void useInEitherOrderFills()
	{
		tick(Map.of(YEW, 10L));
		assertFalse(storages.onMenuOptionClicked("Use", "Yew logs", YEW, NO_WIDGET));
		assertFalse(storages.onMenuOptionClicked("Use", "Yew logs -> Log basket", -1, NO_WIDGET));
		assertEquals(Map.of(YEW, 10L), tick(Map.of(YEW, 6L)));
		assertFalse(storages.onMenuOptionClicked("Use", "Log basket -> Yew logs", -1, NO_WIDGET));
		assertEquals(Map.of(YEW, 10L), tick(Map.of()));
	}

	@Test
	public void onlyTheFirstDecreaseAfterTheClickIsAFill()
	{
		tick(Map.of(YEW, 10L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		assertEquals(Map.of(YEW, 10L), tick(Map.of(YEW, 4L)));
		assertEquals(Map.of(YEW, 9L), tick(Map.of(YEW, 3L)));
	}

	@Test
	public void lateDecreaseIsNotAFill()
	{
		tick(Map.of(YEW, 10L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		for (int i = 0; i < 3; i++)
		{
			tick(Map.of(YEW, 10L));
		}
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void droppingAroundAFillIsNotCounted()
	{
		tick(Map.of(YEW, 10L));
		click("Drop", "Yew logs", YEW);
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		assertTrue(tick(Map.of()).isEmpty());

		for (int i = 0; i < 3; i++)
		{
			tick(Map.of(YEW, 10L));
		}
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		click("Drop", "Yew logs", YEW);
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void delayedDropIsNotTakenForAFill()
	{
		tick(Map.of(YEW, 10L));
		click("Drop", "Yew logs", YEW);
		tick(Map.of(YEW, 10L));
		tick(Map.of(YEW, 10L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		assertEquals(Map.of(YEW, 9L), tick(Map.of(YEW, 9L)));
	}

	@Test
	public void openingTheBankAfterAFillIsFine()
	{
		tick(Map.of(YEW, 10L));
		click("Close", "", -1);
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		click("Bank", "Bank booth", -1);
		assertEquals(Map.of(YEW, 10L), tick(Map.of()));
	}

	@Test
	public void walkingAndChoppingAroundAFillIsFine()
	{
		tick(Map.of(YEW, 10L));
		click("Chop down", "Yew tree", -1);
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		click("Walk here", "", -1);
		storages.onXp(Skill.WOODCUTTING, 100);
		assertEquals(Map.of(YEW, 10L), tick(Map.of()));
	}

	@Test
	public void itemsUsedUpDuringAFillAreNotCounted()
	{
		tick(Map.of(YEW, 10L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		storages.onXp(Skill.FIREMAKING, 100);
		assertEquals(Map.of(YEW, 9L), tick(Map.of(YEW, 9L)));

		// Såld eller omgjord: något annat dyker upp i samma tick.
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		assertEquals(Map.of(ItemID.COINS, 50L), tick(Map.of(ItemID.COINS, 50L)));
	}

	@Test
	public void itemsThatReachedTheBankAreNotAFill()
	{
		tickWithBank(Map.of(YEW, 10L), Map.of(YEW, 100L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		assertEquals(Map.of(YEW, 110L), tickWithBank(Map.of(), Map.of(YEW, 110L)));
	}

	@Test
	public void correctedBankIsNotAFill()
	{
		tickWithBank(Map.of(YEW, 10L), Map.of(YEW, 100L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		assertEquals(Map.of(YEW, 50L), tickWithBank(Map.of(YEW, 10L), Map.of(YEW, 40L)));
	}

	@Test
	public void answerInTheSameTickAlreadyIncludesTheFill()
	{
		tick(Map.of(ItemID.COAL, 20L));
		click("Fill", "Coal bag", ItemID.COAL_BAG);
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		assertEquals(Map.of(ItemID.COAL, 27L), tick(Map.of()));
	}

	@Test
	public void capacityIsRespected()
	{
		tick(Map.of(YEW, 20L));
		storages.onMessage("The basket contains: 20 x Yew logs");
		tick(Map.of(YEW, 20L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		// 40 får inte plats, så det gamla innehållet var fel.
		assertEquals(Map.of(YEW, 20L), tick(Map.of()));

		tick(Map.of(SHARK, 40L));
		click("Fill", "Fish barrel", ItemID.FISH_BARREL_CLOSED);
		assertFalse(tick(Map.of()).containsKey(SHARK));
	}

	@Test
	public void herbSackCapacityDependsOnTheVariant()
	{
		Map<Integer, Long> herbs = Map.of(RANARR, 31L);
		assertFalse(StorageType.HERB_SACK.fits(herbs, Set.of(ItemID.SLAYER_HERB_SACK)));
		assertTrue(StorageType.HERB_SACK.fits(herbs, Set.of(ItemID.SLAYER_HERB_SACK_SILK_OPEN)));
	}

	@Test
	public void fillNeedsTheStorageToBeCarried()
	{
		tick(Map.of(YEW, 10L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		carried.removeAll(StorageType.LOG_BASKET.getItemIds());
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void emptyOrDeathAfterFillCancelsIt()
	{
		tick(Map.of(YEW, 10L));
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		click("Empty", "Log basket", ItemID.LOG_BASKET_CLOSED);
		assertTrue(tick(Map.of()).isEmpty());

		for (int i = 0; i < 3; i++)
		{
			tick(Map.of(YEW, 10L));
		}
		click("Fill", "Log basket", ItemID.LOG_BASKET_CLOSED);
		storages.onDeath();
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void boardingDoesNotReduceContentsButCargoMovesDo()
	{
		checkSharks(28);
		assertEquals(Map.of(SHARK, 78L), tick(Map.of(), Map.of(SHARK, 50L), true));
		// Ombord: fiskarna flyttas in i lastrummet.
		assertEquals(Map.of(SHARK, 78L), tick(Map.of(), Map.of(SHARK, 78L), true));
		// I land räknas lastrummet inte, och inget läggs tillbaka i förvaringen.
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void holdingFindsStorageByContents()
	{
		assertEquals(List.of(StorageType.COAL_BAG), StorageType.holding(Set.of(ItemID.COAL)));
		assertTrue(StorageType.holding(Set.of(ItemID.COINS)).isEmpty());
	}

	private void checkSharks(int quantity)
	{
		storages.onMessage("The barrel contains: " + quantity + " x Raw shark");
	}

	private boolean click(String option, String target, int itemId)
	{
		return storages.onMenuOptionClicked(option, target, itemId, NO_WIDGET);
	}

	private Map<Integer, Long> tick(Map<Integer, Long> elsewhere)
	{
		return tick(elsewhere, Map.of(), false);
	}

	private Map<Integer, Long> tick(Map<Integer, Long> elsewhere, Map<Integer, Long> cargo, boolean aboard)
	{
		return tick(elsewhere, elsewhere, cargo, aboard);
	}

	private Map<Integer, Long> tickWithBank(Map<Integer, Long> inventory, Map<Integer, Long> bank)
	{
		return tick(inventory, ItemTracker.sum(List.of(inventory, bank)), Map.of(), false);
	}

	private Map<Integer, Long> tick(Map<Integer, Long> inventory, Map<Integer, Long> withoutCargo,
		Map<Integer, Long> cargo, boolean aboard)
	{
		storages.onGameTick(carried);
		Map<Integer, Long> carriedItems = new HashMap<>(inventory);
		carried.forEach(id -> carriedItems.put(id, 1L));
		return new HashMap<>(storages.addTo(carriedItems, withoutCargo, cargo, aboard));
	}
}
