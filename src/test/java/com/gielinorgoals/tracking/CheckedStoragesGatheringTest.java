package com.gielinorgoals.tracking;

import java.util.EnumSet;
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
		SHARK, "Raw shark", YEW, "Yew logs", RANARR, "Grimy ranarr weed", ItemID.COAL, "Coal",
		ItemID.UNCUT_DIAMOND, "Uncut diamond");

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

	/**
	 * Woodcutting Leprechaun lämnar korgens stockar i banken utan klick på korgen. De syns när banken
	 * öppnas och dras av från korgen.
	 */
	@Test
	public void logsThatAppearInTheBankAreStillTakenFromTheBasket()
	{
		storages.onMessage("The basket contains: 20 x Yew logs");
		tick(Map.of());
		click("Bank", "Bank booth");
		assertEquals(Map.of(YEW, 20L), tickWithBank(Map.of(), Map.of(YEW, 20L)));
	}

	@Test
	public void increaseInInventoryAfterAnUnknownClickIsTakenFromTheStorage()
	{
		storages.onMessage("The barrel contains: 28 x Raw shark");
		tick(Map.of());
		click("Unload", "Strange machine");
		assertEquals(Map.of(SHARK, 28L), tick(Map.of(SHARK, 5L)));
	}

	/**
	 * Check på korgen kan följas av en dialog som tömmer den i inventory; svaret är ett klick på Continue.
	 */
	@Test
	public void emptyingThroughADialogIsNotCountedTwice()
	{
		storages.onMessage("The basket contains: 28 x Yew logs");
		tick(Map.of());
		click("Continue", "");
		assertEquals(Map.of(YEW, 28L), tick(Map.of(YEW, 28L)));
	}

	/**
	 * Fönstret efter ett okänt klick gäller ticks, även när inga föremål ändras under tiden.
	 */
	@Test
	public void unknownClickWindowEndsAfterThreeTicksWithoutChanges()
	{
		storages.onMessage("The barrel contains: 28 x Raw shark");
		tick(Map.of());
		click("Activate", "Quick-prayers");
		for (int i = 0; i < 3; i++)
		{
			// Inget ändras, så ingen summering görs.
			storages.onGameTick(carried);
		}
		storages.onXp(Skill.FISHING, 110);
		assertEquals(Map.of(SHARK, 29L), tick(Map.of(SHARK, 1L)));
	}

	@Test
	public void depositAndWithdrawKeepTheStorage()
	{
		tickWithBank(Map.of(YEW, 10L), Map.of(YEW, 100L));
		storages.onMessage("The basket contains: 28 x Yew logs");
		assertEquals(Map.of(YEW, 138L), tickWithBank(Map.of(YEW, 10L), Map.of(YEW, 100L)));
		click("Deposit-All", "Yew logs");
		assertEquals(Map.of(YEW, 138L), tickWithBank(Map.of(), Map.of(YEW, 110L)));
		click("Withdraw-All", "Yew logs");
		assertEquals(Map.of(YEW, 138L), tickWithBank(Map.of(YEW, 28L), Map.of(YEW, 82L)));
	}

	@Test
	public void openBasketCountsWhatItGathers()
	{
		storages.onMessage("The basket contains: 10 x Yew logs");
		tick(Map.of());

		click("Chop down", "Yew tree");
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		// Räknas ett tick senare, när det står klart att stocken inte hamnade någon annanstans.
		assertEquals(Map.of(YEW, 10L), tick(Map.of()));
		assertEquals(Map.of(YEW, 11L), tick(Map.of()));
		gather(Skill.WOODCUTTING, 350, "You get some yew logs.");
		tick(Map.of());
		assertEquals(Map.of(YEW, 12L), tick(Map.of()));
	}

	@Test
	public void openBarrelCoalBagAndGemBagCountWhatTheyGather()
	{
		storages.onMessage("The barrel contains: 1 x Raw shark");
		storages.onMessage("The coal bag contains 3 pieces of coal.");
		click("Check", "Gem bag", ItemID.GEM_BAG);
		storages.onMessage("Sapphires: 0 / Emeralds: 0 / Rubies: 0 / Diamonds: 0 / Dragonstones: 0");
		tick(Map.of());

		storages.onXp(Skill.FISHING, 110);
		storages.onXp(Skill.MINING, 50);
		storages.onMessage("You catch a shark!");
		storages.onMessage("You manage to mine some coal.");
		storages.onMessage("You just found a Diamond!");
		tick(Map.of());
		Map<Integer, Long> totals = tick(Map.of());
		assertEquals(2L, (long) totals.get(SHARK));
		assertEquals(4L, (long) totals.get(ItemID.COAL));
		assertEquals(1L, (long) totals.get(ItemID.UNCUT_DIAMOND));
	}

	@Test
	public void gatheringIsNotCountedWhenContentsAreUnknown()
	{
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		tick(Map.of());
		assertTrue(tick(Map.of()).isEmpty());
	}

	@Test
	public void gatheringIsNotCountedWithoutXpOrWhenClosed()
	{
		storages.onMessage("The basket contains: 10 x Yew logs");
		tick(Map.of());

		storages.onMessage("You get some yew logs.");
		tick(Map.of());
		assertEquals(Map.of(YEW, 10L), tick(Map.of()));

		carried.removeAll(StorageType.LOG_BASKET.getOpenIds());
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		tick(Map.of());
		assertEquals(Map.of(YEW, 10L), tick(Map.of()));
	}

	@Test
	public void gatheredItemThatReachesTheInventoryIsCountedOnce()
	{
		storages.onMessage("The basket contains: 10 x Yew logs");
		tick(Map.of());

		// Samma tick.
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		assertEquals(Map.of(YEW, 11L), tick(Map.of(YEW, 1L)));
		assertEquals(Map.of(YEW, 11L), tick(Map.of(YEW, 1L)));

		// Ett tick senare.
		gather(Skill.WOODCUTTING, 350, "You get some yew logs.");
		assertEquals(Map.of(YEW, 11L), tick(Map.of(YEW, 1L)));
		assertEquals(Map.of(YEW, 12L), tick(Map.of(YEW, 2L)));
		assertEquals(Map.of(YEW, 12L), tick(Map.of(YEW, 2L)));
	}

	@Test
	public void fullOpenBasketGetsNothingMore()
	{
		storages.onMessage("The basket contains: 28 x Yew logs");
		tick(Map.of());
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		tick(Map.of());
		assertEquals(Map.of(YEW, 28L), tick(Map.of()));
	}

	@Test
	public void unknownGatheringMessageGivesNothing()
	{
		storages.onMessage("The basket contains: 10 x Yew logs");
		tick(Map.of());
		gather(Skill.WOODCUTTING, 175, "You get some mystery wood.");
		tick(Map.of());
		assertEquals(Map.of(YEW, 10L), tick(Map.of()));
	}

	@Test
	public void checkInTheSameTickAlreadyIncludesTheGatheredItem()
	{
		storages.onMessage("The basket contains: 10 x Yew logs");
		tick(Map.of());
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		storages.onMessage("The basket contains: 11 x Yew logs");
		tick(Map.of());
		assertEquals(Map.of(YEW, 11L), tick(Map.of()));
	}

	@Test
	public void emptyingBeforeTheGatheredItemIsCountedCancelsIt()
	{
		storages.onMessage("The basket contains: 10 x Yew logs");
		tick(Map.of());
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		tick(Map.of());
		click("Empty", "Log basket", ItemID.LOG_BASKET_OPEN);
		assertEquals(Map.of(YEW, 11L), tick(Map.of(YEW, 11L)));
	}

	@Test
	public void emptyMessageMakesTheStorageKnownAndEmpty()
	{
		assertTrue(storages.knownStorages().isEmpty());
		storages.onMessage("The basket is empty.");
		assertTrue(tick(Map.of()).isEmpty());
		assertEquals(EnumSet.of(StorageType.LOG_BASKET), storages.knownStorages());

		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		tick(Map.of());
		assertEquals(Map.of(YEW, 1L), tick(Map.of()));

		carried.removeAll(StorageType.LOG_BASKET.getItemIds());
		tick(Map.of());
		assertTrue(storages.knownStorages().isEmpty());
	}

	/**
	 * Issue #24: View › Empty basket på en forestry basket, följt av svaret, gör korgen känd som tom. Stockarna
	 * som töms ut räknas en gång i inventory, och det korgen sedan samlar räknas.
	 */
	@Test
	public void emptyingAForestryBasketMakesItKnownAndEmpty()
	{
		carryOnly(ItemID.FORESTRY_BASKET_OPEN);
		click("Empty basket", "");
		storages.onMessage("You empty your basket.");
		assertEquals(Map.of(YEW, 12L), tick(Map.of(YEW, 12L)));
		assertEquals(EnumSet.of(StorageType.LOG_BASKET), storages.knownStorages());

		click("Chop down", "Yew tree");
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		tick(Map.of(YEW, 12L));
		assertEquals(Map.of(YEW, 13L), tick(Map.of(YEW, 12L)));
	}

	/**
	 * Svaret kan komma ett tick efter att stockarna dykt upp i inventory.
	 */
	@Test
	public void forestryBasketAnswerAfterTheLogsArrivedIsNotCountedTwice()
	{
		carryOnly(ItemID.FORESTRY_BASKET_CLOSED);
		click("Empty basket", "", ItemID.FORESTRY_BASKET_CLOSED);
		assertEquals(Map.of(YEW, 12L), tick(Map.of(YEW, 12L)));
		storages.onMessage("You empty your basket.");
		assertEquals(Map.of(YEW, 12L), tick(Map.of(YEW, 12L)));
		assertEquals(EnumSet.of(StorageType.LOG_BASKET), storages.knownStorages());
	}

	/**
	 * Fill › Log basket räknas som Fill: stockarna flyttas från inventory till korgen och summan är oförändrad.
	 */
	@Test
	public void fillLogBasketSubmenuMovesLogsIntoTheForestryBasket()
	{
		carryOnly(ItemID.FORESTRY_BASKET_OPEN);
		click("Empty basket", "");
		storages.onMessage("You empty your basket.");
		for (int i = 0; i < 3; i++)
		{
			// Tömningen kan förklara förluster en stund; därefter räknas en fyllning.
			tick(Map.of(YEW, 5L));
		}
		assertTrue(storages.isFilling("Log basket", "", -1));

		click("Log basket", "");
		assertEquals(Map.of(YEW, 5L), tick(Map.of()));
		assertEquals(Map.of(YEW, 5L), tick(Map.of()));
	}

	@Test
	public void fillWithoutLogsChangesNothing()
	{
		carryOnly(ItemID.FORESTRY_BASKET_OPEN);
		click("Empty basket", "");
		storages.onMessage("You empty your basket.");
		tick(Map.of());

		click("Log basket", "");
		storages.onMessage("You have no logs that can be stored in the basket.");
		assertTrue(tick(Map.of()).isEmpty());
		assertEquals(EnumSet.of(StorageType.LOG_BASKET), storages.knownStorages());
	}

	/**
	 * Utan forestry basket är "Log basket" utan target inget underval, och tömningssvaret glömmer korgen som förut.
	 */
	@Test
	public void ordinaryLogBasketIsUnchanged()
	{
		carryOnly(ItemID.LOG_BASKET_OPEN);
		assertTrue(storages.storagesWithoutCheck().isEmpty());
		assertFalse(storages.isFilling("Log basket", "", -1));
		assertTrue(storages.isFilling("Fill", "Log basket", ItemID.LOG_BASKET_OPEN));

		storages.onMessage("The basket contains: 10 x Yew logs");
		tick(Map.of());
		storages.onMessage("You empty your basket.");
		assertTrue(tick(Map.of()).isEmpty());
		assertTrue(storages.knownStorages().isEmpty());
	}

	/**
	 * Svaret utan ett klick på Empty basket strax innan gör inte korgen känd, inte ens med en forestry basket.
	 */
	@Test
	public void emptyAnswerWithoutTheSubmenuClickForgetsTheBasket()
	{
		carryOnly(ItemID.FORESTRY_BASKET_OPEN);
		storages.onMessage("You empty your basket.");
		tick(Map.of());
		assertTrue(storages.knownStorages().isEmpty());

		click("Empty basket", "");
		for (int i = 0; i < 5; i++)
		{
			storages.onGameTick(carried);
		}
		storages.onMessage("You empty your basket.");
		tick(Map.of());
		assertTrue(storages.knownStorages().isEmpty());
	}

	@Test
	public void forestryBasketIsReportedAsHavingNoCheck()
	{
		carryOnly(ItemID.FORESTRY_BASKET_CLOSED);
		assertEquals(EnumSet.of(StorageType.LOG_BASKET), storages.storagesWithoutCheck());
		carryOnly(ItemID.LOG_BASKET_CLOSED);
		assertTrue(storages.storagesWithoutCheck().isEmpty());
	}

	/**
	 * Testet i spelet: vänsterklick Fill öppnar en dialog, och valet där (Continue på Chatmenu) flyttar stocken.
	 * Den väntande fyllningen ska finnas kvar, så att stocken hamnar i korgen och antalet är oförändrat.
	 */
	@Test
	public void fillThroughADialogMovesTheLogIntoTheForestryBasket()
	{
		carryOnly(ItemID.FORESTRY_BASKET_OPEN);
		emptyForestryBasket(Map.of(YEW, 1L));

		click("Fill", "Open forestry basket", ItemID.FORESTRY_BASKET_OPEN);
		// Spelaren läser dialogen en stund innan valet.
		for (int i = 0; i < 5; i++)
		{
			tick(Map.of(YEW, 1L));
		}
		storages.onMenuOptionClicked("Continue", "", -1, InterfaceID.Chatmenu.OPTIONS);
		assertEquals(Map.of(YEW, 1L), tick(Map.of()));
		assertEquals(Map.of(YEW, 1L), tick(Map.of()));

		// Innehållet är stocken: den samlas vidare och töms ut utan att räknas dubbelt.
		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		tick(Map.of());
		assertEquals(Map.of(YEW, 2L), tick(Map.of()));
	}

	/**
	 * Ett annat klick mellan Fill och dialogvalet stänger dialogen; valet är då ett vanligt okänt klick (D44).
	 */
	@Test
	public void dialogOptionAfterAnotherClickIsNotAFill()
	{
		carryOnly(ItemID.FORESTRY_BASKET_OPEN);
		emptyForestryBasket(Map.of(YEW, 1L));

		click("Fill", "Open forestry basket", ItemID.FORESTRY_BASKET_OPEN);
		click("Walk here", "");
		storages.onMenuOptionClicked("Continue", "", -1, InterfaceID.Chatmenu.OPTIONS);
		assertTrue(tick(Map.of()).isEmpty());
	}

	/**
	 * Bankens Empty containers gör det som bärs eller ligger i inventory känt som tomt, så att det som samlas
	 * sedan räknas direkt. Förvaringar som inte bärs glöms som förut.
	 */
	@Test
	public void emptyAllContainersMakesCarriedStoragesKnownAndEmpty()
	{
		carryOnly(ItemID.FORESTRY_BASKET_OPEN);
		storages.onMessage("The barrel contains: 28 x Raw shark");
		storages.onMenuOptionClicked("Empty containers", "", -1, InterfaceID.Bankmain.DEPOSITCONTAINERS);
		storages.onMessage("You empty all of your containers into the bank.");
		assertEquals(Map.of(YEW, 10L), tickWithBank(Map.of(), Map.of(YEW, 10L)));
		assertEquals(EnumSet.of(StorageType.LOG_BASKET), storages.knownStorages());

		gather(Skill.WOODCUTTING, 175, "You get some yew logs.");
		tickWithBank(Map.of(), Map.of(YEW, 10L));
		assertEquals(Map.of(YEW, 11L), tickWithBank(Map.of(), Map.of(YEW, 10L)));
	}

	private void emptyForestryBasket(Map<Integer, Long> inventory)
	{
		click("Empty basket", "");
		storages.onMessage("You empty your basket.");
		// Tömningen kan förklara förluster i några tick (StorageFills).
		for (int i = 0; i < 3; i++)
		{
			tick(inventory);
		}
	}

	private void carryOnly(int itemId)
	{
		carried.clear();
		carried.add(itemId);
		storages.onGameTick(carried);
	}

	private void gather(Skill skill, int xp, String message)
	{
		storages.onXp(skill, xp);
		storages.onMessage(message);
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
		return tickWithBank(inventory, Map.of());
	}

	private Map<Integer, Long> tickWithBank(Map<Integer, Long> inventory, Map<Integer, Long> bank)
	{
		storages.onGameTick(carried);
		Map<Integer, Long> carriedItems = new HashMap<>(inventory);
		carried.forEach(id -> carriedItems.put(id, 1L));
		return new HashMap<>(storages.addTo(carriedItems, ItemTracker.sum(List.of(inventory, bank)), Map.of(), false));
	}
}
