package com.gielinorgoals.tracking;

import java.util.Collections;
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
 * Empty containers i en deposit box (D55). Uppställningen gör samma steg i samma ordning som
 * {@link ItemTracker#onGameTick}.
 */
public class DepositBoxContainersTest
{
	private static final String EMPTIED = "You empty all of your containers into the bank.";
	private static final int SHARK = ItemID.RAW_SHARK;
	private static final int YEW = ItemID.YEW_LOGS;
	private static final int OAK_PLANK = ItemID.PLANK_OAK;
	private static final Map<Integer, String> NAMES = Map.of(SHARK, "Raw shark", YEW, "Yew logs",
		ItemID.UNIDENTIFIED_RANARR, "Grimy ranarr weed");

	private final CheckedStorages storages = new CheckedStorages(id -> NAMES.getOrDefault(id, "Unknown " + id));
	private final DepositBox box = new DepositBox();
	// Förvaringar i inventory respektive utrustningen.
	private final Set<Integer> containers = new HashSet<>();
	private final Set<Integer> worn = new HashSet<>();
	private Map<Integer, Long> inventory = Map.of();
	private Map<Integer, Long> planks = Map.of();
	private Map<Integer, Long> planksBefore = Map.of();
	private Map<Integer, Long> bank = Map.of(SHARK, 100L);

	@Before
	public void setUp()
	{
		for (Skill skill : Skill.values())
		{
			storages.onXp(skill, 0);
		}
		containers.add(ItemID.FISH_BARREL_CLOSED);
		tick();
		storages.onMessage("The barrel contains: 28 x Raw shark");
		assertEquals(128, tick(SHARK));
	}

	@Test
	public void confirmedEmptyingKeepsTheTotalAtEveryTick()
	{
		assertTrue(clickEmptyContainers());
		assertEquals(128, tick(SHARK));
		assertEquals(128, tick(SHARK));
		storages.onMessage(EMPTIED);
		assertEquals(128, tick(SHARK));
		assertEquals(Long.valueOf(128), bank.get(SHARK));
		assertEquals(EnumSet.of(StorageType.FISH_BARREL), storages.knownStorages());
		for (int i = 0; i < 10; i++)
		{
			assertEquals(128, tick(SHARK));
		}
	}

	@Test
	public void openingTheBankAfterwardsIsNotCountedTwice()
	{
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		tick();
		click("Bank", "Bank booth");
		openBank(Map.of(SHARK, 128L));
		assertEquals(128, tick(SHARK));
		assertEquals(128, tick(SHARK));
	}

	@Test
	public void everyStorageTypeIsDeposited()
	{
		containers.clear();
		containers.addAll(Set.of(ItemID.FISH_BARREL_OPEN, ItemID.LOG_BASKET_OPEN, ItemID.COAL_BAG_OPEN,
			ItemID.GEM_BAG_OPEN, ItemID.GEM_TOTE_OPEN, ItemID.GEM_SACK_OPEN, ItemID.SLAYER_HERB_SACK_OPEN));
		bank = Map.of(SHARK, 100L, YEW, 1L, ItemID.COAL, 1L, ItemID.UNCUT_RUBY, 1L, ItemID.UNCUT_OPAL, 1L,
			ItemID.UNIDENTIFIED_RANARR, 1L);
		tick();
		storages.onMessage("The barrel contains: 28 x Raw shark");
		storages.onMessage("The basket contains: 20 x Yew logs");
		storages.onMessage("The coal bag contains 27 pieces of coal.");
		check("Gem bag", ItemID.GEM_BAG_OPEN,
			"Sapphires: 0 / Emeralds: 0 / Rubies: 3 / Diamonds: 0 / Dragonstones: 0");
		check("Gem tote", ItemID.GEM_TOTE_OPEN, "Opal: 4 / Jade: 0 / Red Topaz: 0");
		check("Gem sack", ItemID.GEM_SACK_OPEN, "Opal: 1 / Jade: 0 / Red Topaz: 0 / Sapphires: 0 / Emeralds: 0"
			+ " / Rubies: 2 / Diamonds: 0 / Dragonstones: 0");
		storages.onMessage("You look in your herb sack and see:");
		storages.onMessage("30 x Grimy ranarr weed");
		Map<Integer, Long> before = tick();
		assertEquals(EnumSet.allOf(StorageType.class), storages.knownStorages());
		assertEquals(Long.valueOf(6), before.get(ItemID.UNCUT_RUBY));

		clickEmptyContainers();
		assertEquals(before, tick());
		storages.onMessage(EMPTIED);
		assertEquals(nonZero(before), tick());
		assertEquals(nonZero(before), bank);
	}

	@Test
	public void withoutTheMessageNothingIsAdded()
	{
		clickEmptyContainers();
		waitForAnswer();
		assertEquals(100, tick(SHARK));
		assertTrue(storages.knownStorages().isEmpty());
		// Ett sent svar ger inget heller.
		storages.onMessage(EMPTIED);
		assertEquals(100, tick(SHARK));
	}

	@Test
	public void anotherClickInBetweenAddsNothing()
	{
		clickEmptyContainers();
		click("Withdraw-1", "Raw shark");
		storages.onMessage(EMPTIED);
		assertEquals(100, tick(SHARK));
		assertEquals(Long.valueOf(100), bank.get(SHARK));
	}

	@Test
	public void clickingTheSameButtonTwiceCountsOnce()
	{
		clickEmptyContainers();
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		assertEquals(128, tick(SHARK));
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		assertEquals(128, tick(SHARK));
		clickEmptyContainers();
		storages.onMessage("Your containers are already empty.");
		assertEquals(128, tick(SHARK));
	}

	@Test
	public void theSecondClicksAnswerInTheSameTickKeepsTheDeposit()
	{
		clickEmptyContainers();
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		storages.onMessage("Your containers are already empty.");
		assertEquals(128, tick(SHARK));
	}

	@Test
	public void wornContainersWaitUntilTheBankOpens()
	{
		containers.clear();
		worn.add(ItemID.FISH_SACK_BARREL_CLOSED);
		assertEquals(128, tick(SHARK));
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		assertEquals(100, tick(SHARK));
		// Tömdes den inte räknar nästa Check fiskarna en gång, inte två.
		storages.onMessage("The barrel contains: 28 x Raw shark");
		assertEquals(128, tick(SHARK));
	}

	@Test
	public void xpThatMayHaveUsedTheContentsAddsNothing()
	{
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		storages.onXp(Skill.SMITHING, 53);
		assertEquals(100, tick(SHARK));
	}

	@Test
	public void deathAndResetInBetweenAddNothing()
	{
		clickEmptyContainers();
		storages.onDeath();
		storages.onMessage(EMPTIED);
		assertEquals(100, tick(SHARK));

		// Utloggning, tappad anslutning och profilbyte går alla genom reset.
		storages.onMessage("The barrel contains: 28 x Raw shark");
		tick();
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		storages.reset();
		assertEquals(100, tick(SHARK));
	}

	@Test
	public void anyOtherMessageMeansTheEmptyingIsUncertain()
	{
		for (String message : List.of("Your bank could not hold your fish.", "Your bank is full.",
			"You empty all of your containers.", "You empty all of your containers into the bank, except the fish."))
		{
			// Före, efter och utan det kända svaret.
			assertUncertain(message, EMPTIED);
			assertUncertain(EMPTIED, message);
			assertUncertain(message);
		}
	}

	private void assertUncertain(String... messages)
	{
		storages.onMessage("The barrel contains: 28 x Raw shark");
		tick();
		clickEmptyContainers();
		for (String message : messages)
		{
			storages.onMessage(message);
		}
		assertEquals(String.join(" | ", messages), 100, tick(SHARK));
		assertEquals(Long.valueOf(100), bank.get(SHARK));
	}

	@Test
	public void sortsWithoutAPlaceInTheBankWaitUntilItOpens()
	{
		containers.add(ItemID.LOG_BASKET_CLOSED);
		tick();
		storages.onMessage("The basket contains: 20 x Yew logs");
		assertEquals(20, tick(YEW));
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		// En ny sort får kanske inte plats, så den räknas inte. Den som redan finns ryms alltid.
		Map<Integer, Long> totals = tick();
		assertEquals(Map.of(SHARK, 128L), totals);
		openBank(Map.of(SHARK, 128L, YEW, 20L));
		assertEquals(20, tick(YEW));
	}

	@Test
	public void unknownContentsAreNeverAdded()
	{
		storages.reset();
		tick();
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		assertEquals(100, tick(SHARK));
		assertEquals(EnumSet.of(StorageType.FISH_BARREL), storages.knownStorages());
	}

	@Test
	public void itemsDepositedFromInventoryAtTheSameTimeAreCountedOnce()
	{
		changeInventory(Map.of(SHARK, 5L), false);
		assertEquals(133, tick(SHARK));
		click("Deposit inventory", "");
		clickEmptyContainers();
		changeInventory(Map.of(), true);
		storages.onMessage(EMPTIED);
		assertEquals(133, tick(SHARK));
		assertEquals(Long.valueOf(133), bank.get(SHARK));
		assertEquals(133, tick(SHARK));
	}

	@Test
	public void aNewSortFromInventoryMakesRoomForTheStorage()
	{
		// Föremål från inventory har bevisligen fått plats, så förvaringens av samma sort hamnar i samma stapel.
		bank = Map.of();
		openBank(bank);
		tick();
		storages.onMessage("The barrel contains: 28 x Raw shark");
		changeInventory(Map.of(SHARK, 5L), false);
		tick();
		clickEmptyContainers();
		changeInventory(Map.of(), true);
		storages.onMessage(EMPTIED);
		assertEquals(33, tick(SHARK));
	}

	@Test
	public void lateCheckAnswerIsNotCountedTwice()
	{
		// Textrutan med svaret på Check läses efter tömningens svar i samma tick.
		clickEmptyContainers();
		storages.onMessage(EMPTIED);
		storages.onMessage("The barrel contains: 28 x Raw shark");
		assertEquals(128, tick(SHARK));
		openBank(Map.of(SHARK, 128L));
		assertEquals(128, tick(SHARK));
	}

	@Test
	public void theOrdinaryBankWorksAsBefore()
	{
		storages.onMenuOptionClicked("Empty containers", "", -1, InterfaceID.Bankmain.DEPOSITCONTAINERS);
		assertFalse(storages.isDepositing());
		storages.onMessage(EMPTIED);
		openBank(Map.of(SHARK, 128L));
		assertEquals(128, tick(SHARK));
		assertEquals(EnumSet.of(StorageType.FISH_BARREL), storages.knownStorages());
	}

	@Test
	public void planksThatLeftTheSackAreInTheBank()
	{
		planks = Map.of(OAK_PLANK, 28L);
		assertEquals(28, tick(OAK_PLANK));
		clickEmptyContainers();
		// Allt ryms inte: det som är kvar syns i varbits och räknas där.
		planks = Map.of(OAK_PLANK, 3L);
		storages.onMessage(EMPTIED);
		assertEquals(28, tick(OAK_PLANK));
		assertEquals(Long.valueOf(25), bank.get(OAK_PLANK));
		assertEquals(28, tick(OAK_PLANK));
	}

	@Test
	public void planksWithoutTheMessageAreNotAdded()
	{
		planks = Map.of(OAK_PLANK, 28L);
		tick();
		clickEmptyContainers();
		planks = Map.of();
		waitForAnswer();
		assertEquals(0, tick(OAK_PLANK));
	}

	private boolean clickEmptyContainers()
	{
		boolean result = storages.onMenuOptionClicked("Empty containers", "", 1,
			InterfaceID.BankDepositbox.DEPOSIT_LOOTINGBAG);
		assertTrue(storages.isDepositing());
		planksBefore = planks;
		return result;
	}

	private void click(String option, String target)
	{
		storages.onMenuOptionClicked(option, target, -1, 0);
	}

	private void check(String name, int itemId, String answer)
	{
		storages.onMenuOptionClicked("Check", name, itemId, 0);
		storages.onMessage(answer);
	}

	private void waitForAnswer()
	{
		for (int i = 0; i < 5; i++)
		{
			tick();
		}
	}

	private void changeInventory(Map<Integer, Long> items, boolean depositBoxOpen)
	{
		box.beforeCarriedChange(() -> inventory, depositBoxOpen);
		inventory = items;
	}

	private void openBank(Map<Integer, Long> contents)
	{
		bank = contents;
		box.reset();
		storages.cancelDeposit();
	}

	private long tick(int itemId)
	{
		return tick().getOrDefault(itemId, 0L);
	}

	private Map<Integer, Long> tick()
	{
		bank = ItemTracker.sum(List.of(bank, box.onGameTick(() -> inventory, false)));
		Map<Integer, Long> emptied = storages.takeDeposited(ItemTracker.sum(List.of(inventory, ones(containers))).keySet());
		if (emptied != null)
		{
			bank = ItemTracker.sum(List.of(bank, ItemTracker.depositedContents(emptied, bank, planksBefore, planks)));
		}
		Map<Integer, Long> carried = ItemTracker.sum(List.of(inventory, ones(containers), ones(worn)));
		storages.onGameTick(carried.keySet());
		return new HashMap<>(storages.addTo(carried, ItemTracker.sum(List.of(inventory, planks, bank)),
			Collections.emptyMap(), false));
	}

	private static Map<Integer, Long> ones(Set<Integer> itemIds)
	{
		Map<Integer, Long> result = new HashMap<>();
		itemIds.forEach(id -> result.put(id, 1L));
		return result;
	}

	private static Map<Integer, Long> nonZero(Map<Integer, Long> items)
	{
		Map<Integer, Long> result = new HashMap<>(items);
		result.values().removeIf(quantity -> quantity == 0);
		return result;
	}
}
