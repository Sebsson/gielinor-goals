package com.gielinorgoals.tracking;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.LoggerFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Gem sack, gem tote, gem satchel och gem pouch, och silklined herb sack (issue #29, D50).
 */
public class CheckedStoragesGemTest
{
	private static final int OPAL = ItemID.UNCUT_OPAL;
	private static final int JADE = ItemID.UNCUT_JADE;
	private static final int TOPAZ = ItemID.UNCUT_RED_TOPAZ;
	private static final int SAPPHIRE = ItemID.UNCUT_SAPPHIRE;
	private static final int EMERALD = ItemID.UNCUT_EMERALD;
	private static final int RUBY = ItemID.UNCUT_RUBY;
	private static final int DIAMOND = ItemID.UNCUT_DIAMOND;
	private static final int DRAGONSTONE = ItemID.UNCUT_DRAGONSTONE;
	private static final int RANARR = ItemID.UNIDENTIFIED_RANARR;

	private static final String SACK_ANSWER = "Opal: 1 / Jade: 2 / Red Topaz: 3<br>Sapphires: 4 / Emeralds: 5 / Rubies: 6"
		+ "<br>Diamonds: 7 / Dragonstones: 8";
	private static final Map<Integer, Long> SACK_CONTENTS = Map.of(OPAL, 1L, JADE, 2L, TOPAZ, 3L, SAPPHIRE, 4L,
		EMERALD, 5L, RUBY, 6L, DIAMOND, 7L, DRAGONSTONE, 8L);
	private static final String BAG_ANSWER = "Sapphires: 5 / Emeralds: 0 / Rubies: 0<br>Diamonds: 0 / Dragonstones: 0";

	private static final Map<Integer, String> NAMES = Map.of(OPAL, "Uncut opal", JADE, "Uncut jade",
		TOPAZ, "Uncut red topaz", SAPPHIRE, "Uncut sapphire", EMERALD, "Uncut emerald", RUBY, "Uncut ruby",
		DIAMOND, "Uncut diamond", DRAGONSTONE, "Uncut dragonstone", RANARR, "Grimy ranarr weed");

	private final CheckedStorages storages = new CheckedStorages(id -> NAMES.getOrDefault(id, "Unknown " + id));
	private final Set<Integer> carried = new HashSet<>();
	private final Logger logger = (Logger) LoggerFactory.getLogger(CheckedStorages.class);
	private final Level levelBefore = logger.getLevel();
	private final ListAppender<ILoggingEvent> logged = new ListAppender<>();

	@Before
	public void setUp()
	{
		logger.setLevel(Level.DEBUG);
		logged.start();
		logger.addAppender(logged);
		for (Skill skill : Skill.values())
		{
			storages.onXp(skill, 0);
		}
	}

	@After
	public void tearDown()
	{
		logger.detachAppender(logged);
		logger.setLevel(levelBefore);
	}

	@Test
	public void sackIsReadFromOneTwoOrThreeRows()
	{
		carry(ItemID.GEM_SACK);
		checkSack(SACK_ANSWER);
		assertEquals(SACK_CONTENTS, tick());

		checkSack("Opals: 1 / Jades: 2 / Red topazes: 3 / Sapphires: 4", "Emeralds: 5 / Rubies: 6 / Diamonds: 7 / Dragonstones: 8");
		assertEquals(SACK_CONTENTS, tick());

		checkSack("Opals: 1 / Jades: 2 / Topazes: 3", "Sapphires: 4 / Emeralds: 5 / Rubies: 6", "Diamonds: 7 / Dragonstones: 8");
		assertEquals(SACK_CONTENTS, tick());
	}

	@Test
	public void orderSingularAndPluralDoNotMatter()
	{
		carry(ItemID.GEM_SACK_OPEN);
		checkSack("Dragonstone: 8 / Diamond: 7 / Ruby: 6 / Emerald: 5 / Sapphire: 4", "Red topaz: 3, Jade: 2, Opal: 1.");
		assertEquals(SACK_CONTENTS, tick());
	}

	@Test
	public void rowsMayArriveInDifferentTicks()
	{
		carry(ItemID.GEM_TOTE);
		check("Gem tote", ItemID.GEM_TOTE, "Opal: 1 / Jade: 2");
		assertTrue(tick().isEmpty());
		storages.onMessage("Red Topaz: 3");
		assertEquals(Map.of(OPAL, 1L, JADE, 2L, TOPAZ, 3L), tick());
	}

	@Test
	public void eachSmallContainerIsReadUpToItsCapacity()
	{
		assertCapacity("Gem pouch", ItemID.GEM_POUCH, 5);
		assertCapacity("Open gem pouch", ItemID.GEM_POUCH_OPEN, 5);
		assertCapacity("Gem satchel", ItemID.GEM_SATCHEL, 10);
		assertCapacity("Open gem satchel", ItemID.GEM_SATCHEL_OPEN, 10);
		assertCapacity("Gem tote", ItemID.GEM_TOTE, 20);
		assertCapacity("Open gem tote", ItemID.GEM_TOTE_OPEN, 20);
	}

	private void assertCapacity(String name, int itemId, int capacity)
	{
		storages.reset();
		carry(itemId);
		check(name, itemId, "Opal: " + capacity + " / Jade: 0 / Red Topaz: 0");
		assertEquals(name, capacity, count(tick(), OPAL));
		check(name, itemId, "Opal: " + (capacity + 1) + " / Jade: 0 / Red Topaz: 0");
		assertTrue(name, tick().isEmpty());
		assertTrue(name, storages.knownStorages().isEmpty());
	}

	@Test
	public void halfAnAnswerIsNeverCounted()
	{
		carry(ItemID.GEM_SACK);
		checkSack(SACK_ANSWER);
		tick();
		checkSack("Opal: 9 / Jade: 9 / Red Topaz: 9", "Sapphires: 9 / Emeralds: 9 / Rubies: 9");
		waitForAnswer();
		assertTrue(tick().isEmpty());
		assertTrue(storages.knownStorages().isEmpty());

		// Resten av ett gammalt svar kompletterar inte ett nytt.
		checkSack("Diamonds: 9 / Dragonstones: 9");
		waitForAnswer();
		assertTrue(tick().isEmpty());
	}

	@Test
	public void ambiguousOrUnknownAnswersAreNotGuessed()
	{
		carry(ItemID.GEM_TOTE);
		for (String answer : List.of("Opal: 1 / Jade: 2 / Onyx: 3", "Opal: 1 / Opal: 2 / Jade: 2 / Red Topaz: 3",
			"Opal: 1/20 / Jade: 2/20 / Red Topaz: 3/20", "Opal: 1 / Jade: two / Red Topaz: 3",
			"Left in bag: Opal: 1 / Jade: 2 / Red Topaz: 3", "Opal: 1 / Jade: 2 / Red Topaz: 3 / Sapphires: 1",
			"3 x Uncut opal", "Your tote holds some gems."))
		{
			check("Gem tote", ItemID.GEM_TOTE, answer);
			waitForAnswer();
			assertTrue(answer, storages.knownStorages().isEmpty());
			assertTrue(answer, tick().isEmpty());
		}
		// Samma sort i två rader.
		check("Gem tote", ItemID.GEM_TOTE, "Opal: 1 / Jade: 2", "Opal: 2 / Red Topaz: 3");
		assertTrue(tick().isEmpty());
	}

	@Test
	public void rowsWithoutCheckAreIgnored()
	{
		carry(ItemID.GEM_SACK);
		storages.onMessage(SACK_ANSWER);
		assertTrue(tick().isEmpty());
	}

	@Test
	public void unknownAnswersAreLoggedInFullWithTheStorage()
	{
		carry(ItemID.GEM_SATCHEL);
		String answer = "You peer inside:<br>nothing <col=ff0000>useful</col> here";
		check("Gem satchel", ItemID.GEM_SATCHEL, answer);
		assertLogged("Unknown answer to Check on GEM_POUCH: " + answer);

		storages.onMessage("Opal: 1 / Jade: 2");
		assertLogged("Part of the answer to Check on GEM_POUCH: Opal: 1 / Jade: 2");
		waitForAnswer();
		assertLogged("No known answer to Check on GEM_POUCH");

		// Utan Check loggas inte vanliga meddelanden.
		logged.list.clear();
		storages.onMessage("Welcome to Old School RuneScape.");
		assertTrue(logged.list.isEmpty());
	}

	@Test
	public void bagAndToteAreCountedAtTheSameTime()
	{
		carry(ItemID.GEM_BAG, ItemID.GEM_TOTE);
		check("Gem bag", ItemID.GEM_BAG, BAG_ANSWER);
		check("Gem tote", ItemID.GEM_TOTE, "Opal: 1 / Jade: 2 / Red Topaz: 3");
		assertEquals(Map.of(OPAL, 1L, JADE, 2L, TOPAZ, 3L, SAPPHIRE, 5L), nonZero(tick()));
		assertEquals(EnumSet.of(StorageType.GEM_BAG, StorageType.GEM_POUCH), storages.knownStorages());

		click("Empty", "Gem tote", ItemID.GEM_TOTE);
		assertEquals(Map.of(OPAL, 1L, JADE, 2L, TOPAZ, 3L, SAPPHIRE, 5L),
			nonZero(tick(Map.of(OPAL, 1L, JADE, 2L, TOPAZ, 3L), Map.of())));
	}

	/**
	 * Spelet kan skriva "gem bag" för alla gem-förvaringar. Svaret gäller den man klickade på.
	 */
	@Test
	public void emptyMessagesBelongToTheClickedContainer()
	{
		carry(ItemID.GEM_BAG, ItemID.GEM_POUCH);
		check("Gem bag", ItemID.GEM_BAG, BAG_ANSWER);
		check("Gem pouch", ItemID.GEM_POUCH, "The gem bag is empty.");
		assertEquals(5, count(tick(), SAPPHIRE));
		assertEquals(EnumSet.of(StorageType.GEM_BAG, StorageType.GEM_POUCH), storages.knownStorages());

		click("Empty", "Gem pouch", ItemID.GEM_POUCH);
		storages.onMessage("You empty your gem bag into the bank.");
		assertEquals(5, count(tick(), SAPPHIRE));
		assertEquals(EnumSet.of(StorageType.GEM_BAG), storages.knownStorages());

		check("Gem bag", ItemID.GEM_BAG, "The gem bag is empty.");
		assertEquals(0, count(tick(), SAPPHIRE));
	}

	@Test
	public void emptyMessagesWithTheOwnNameAreRead()
	{
		carry(ItemID.GEM_SACK);
		checkSack("The gem sack is empty.");
		tick();
		assertEquals(EnumSet.of(StorageType.GEM_SACK), storages.knownStorages());

		carry(ItemID.GEM_SATCHEL);
		check("Gem satchel", ItemID.GEM_SATCHEL, "The gem satchel is now empty.");
		tick();
		assertEquals(EnumSet.of(StorageType.GEM_POUCH), storages.knownStorages());
	}

	@Test
	public void emptyingTheSackIsNotCountedTwice()
	{
		carry(ItemID.GEM_SACK);
		checkSack(SACK_ANSWER);
		tick();
		click("Empty", "Gem sack", ItemID.GEM_SACK);
		storages.onMessage("The gem bag is now empty.");
		assertEquals(SACK_CONTENTS, tick(SACK_CONTENTS, Map.of()));
	}

	@Test
	public void fillingKeepsTheTotal()
	{
		carry(ItemID.GEM_SACK);
		tick(Map.of(OPAL, 4L, RUBY, 2L), Map.of());
		checkSack(SACK_ANSWER);
		assertEquals(5, count(tick(Map.of(OPAL, 4L, RUBY, 2L), Map.of()), OPAL));
		assertTrue(storages.isFilling("Fill", "Gem sack", ItemID.GEM_SACK));
		click("Fill", "Gem sack", ItemID.GEM_SACK);
		Map<Integer, Long> totals = tick();
		assertEquals(5, count(totals, OPAL));
		assertEquals(8, count(totals, RUBY));
	}

	@Test
	public void fillingBagAndToteTogetherMovesEachGemOnce()
	{
		carry(ItemID.GEM_BAG, ItemID.GEM_TOTE);
		tick(Map.of(OPAL, 4L, RUBY, 2L), Map.of());
		click("Fill", "Gem bag", ItemID.GEM_BAG);
		click("Fill", "Gem tote", ItemID.GEM_TOTE);
		assertEquals(Map.of(OPAL, 4L, RUBY, 2L), tick());
	}

	/**
	 * Gem bag och gem sack rymmer samma gems. Bärs båda och fylls samtidigt hamnar varje gem bara i en.
	 */
	@Test
	public void gemsMovedOnceAreNotAddedToTwoStorages()
	{
		carry(ItemID.GEM_BAG, ItemID.GEM_SACK);
		tick(Map.of(RUBY, 2L), Map.of());
		click("Fill", "Gem bag", ItemID.GEM_BAG);
		click("Fill", "Gem sack", ItemID.GEM_SACK);
		assertEquals(Map.of(RUBY, 2L), tick());
	}

	@Test
	public void bankButtonEmptiesTheSackAndTheTote()
	{
		assertEmptiedByBank(ItemID.GEM_SACK, "Gem sack", SACK_ANSWER, StorageType.GEM_SACK);
		assertEmptiedByBank(ItemID.GEM_TOTE, "Gem tote", "Opal: 1 / Jade: 0 / Red Topaz: 0", StorageType.GEM_POUCH);
	}

	private void assertEmptiedByBank(int itemId, String name, String answer, StorageType type)
	{
		storages.reset();
		carry(itemId);
		check(name, itemId, answer);
		assertEquals(1, count(tick(), OPAL));
		storages.onMenuOptionClicked("Empty containers", "", -1, InterfaceID.Bankmain.DEPOSITCONTAINERS);
		storages.onMessage("You empty all of your containers into the bank.");
		assertEquals(1, count(tick(Map.of(), Map.of(OPAL, 1L)), OPAL));
		assertEquals(EnumSet.of(type), storages.knownStorages());
	}

	@Test
	public void openContainersCountMinedAndFoundGems()
	{
		carry(ItemID.GEM_SACK_OPEN);
		checkSack(SACK_ANSWER);
		tick();
		gather(1, "You just mined a piece of Jade!");
		gather(2, "You just mined a Red Topaz!");
		gather(3, "You just found a Diamond!");
		Map<Integer, Long> totals = tick();
		assertEquals(3, count(totals, JADE));
		assertEquals(4, count(totals, TOPAZ));
		assertEquals(8, count(totals, DIAMOND));

		carry(ItemID.GEM_POUCH_OPEN);
		check("Open gem pouch", ItemID.GEM_POUCH_OPEN, "Opal: 4 / Jade: 0 / Red Topaz: 0");
		tick();
		gather(4, "You just mined an Opal!");
		assertEquals(5, count(tick(), OPAL));
		// Full.
		gather(5, "You just mined an Opal!");
		assertEquals(5, count(tick(), OPAL));
	}

	@Test
	public void closedOrUnknownContainersDoNotCountMinedGems()
	{
		carry(ItemID.GEM_TOTE);
		check("Gem tote", ItemID.GEM_TOTE, "Opal: 1 / Jade: 0 / Red Topaz: 0");
		tick();
		gather(1, "You just mined an Opal!");
		assertEquals(1, count(tick(), OPAL));

		storages.reset();
		carry(ItemID.GEM_TOTE_OPEN);
		gather(2, "You just mined an Opal!");
		assertEquals(0, count(tick(), OPAL));
	}

	@Test
	public void minedGemsGoToOneContainer()
	{
		carry(ItemID.GEM_BAG_OPEN, ItemID.GEM_TOTE_OPEN);
		check("Open gem bag", ItemID.GEM_BAG_OPEN, BAG_ANSWER);
		check("Open gem tote", ItemID.GEM_TOTE_OPEN, "Opal: 1 / Jade: 0 / Red Topaz: 0");
		tick();
		gather(1, "You just found an Opal!");
		gather(2, "You just found a Sapphire!");
		Map<Integer, Long> totals = tick();
		assertEquals(2, count(totals, OPAL));
		assertEquals(6, count(totals, SAPPHIRE));
	}

	@Test
	public void gemInOpenBagAndSackIsCountedOnce()
	{
		carry(ItemID.GEM_BAG_OPEN, ItemID.GEM_SACK_OPEN);
		check("Open gem bag", ItemID.GEM_BAG_OPEN, BAG_ANSWER);
		checkSack(SACK_ANSWER);
		assertEquals(9, count(tick(), SAPPHIRE));
		gather(1, "You just found a Sapphire!");
		assertEquals(10, count(tick(), SAPPHIRE));
	}

	@Test
	public void upgradingToASackForgetsTheBagAndTheTote()
	{
		carry(ItemID.GEM_BAG_OPEN, ItemID.GEM_TOTE_OPEN);
		check("Open gem bag", ItemID.GEM_BAG_OPEN, BAG_ANSWER);
		check("Open gem tote", ItemID.GEM_TOTE_OPEN, "Opal: 1 / Jade: 0 / Red Topaz: 0");
		tick();
		gather(1, "You just found a Sapphire!");

		carry(ItemID.GEM_SACK_OPEN);
		assertTrue(tick().isEmpty());
		assertTrue(storages.knownStorages().isEmpty());
		checkSack(SACK_ANSWER);
		assertEquals(SACK_CONTENTS, tick());
	}

	@Test
	public void upgradingASmallContainerForgetsButOpeningDoesNot()
	{
		carry(ItemID.GEM_POUCH);
		check("Gem pouch", ItemID.GEM_POUCH, "Opal: 5 / Jade: 0 / Red Topaz: 0");
		assertEquals(5, count(tick(), OPAL));
		carry(ItemID.GEM_POUCH_OPEN);
		assertEquals(5, count(tick(), OPAL));
		carry(ItemID.GEM_SATCHEL);
		assertTrue(tick().isEmpty());
	}

	@Test
	public void silklinedHerbSackIsRead()
	{
		carry(ItemID.SLAYER_HERB_SACK_SILK);
		click("Check", "Silklined herb sack", ItemID.SLAYER_HERB_SACK_SILK);
		storages.onMessage("You look in your silklined herb sack and see:");
		storages.onMessage("90 x Grimy ranarr weed");
		assertEquals(Map.of(RANARR, 90L), tick());

		// Rubriken kommer också när säcken är tom.
		click("Check", "Silklined herb sack", ItemID.SLAYER_HERB_SACK_SILK);
		storages.onMessage("You look in your silklined herb sack and see:");
		storages.onMessage("The silklined herb sack is empty.");
		assertTrue(tick().isEmpty());
		assertEquals(EnumSet.of(StorageType.HERB_SACK), storages.knownStorages());
	}

	@Test
	public void otherHerbSackHeadersAreLogged()
	{
		carry(ItemID.SLAYER_HERB_SACK_SILK);
		click("Check", "Silklined herb sack", ItemID.SLAYER_HERB_SACK_SILK);
		storages.onMessage("Your fancy sack holds:");
		storages.onMessage("90 x Grimy ranarr weed");
		assertLogged("Unknown answer to Check on HERB_SACK: Your fancy sack holds:");
		waitForAnswer();
		assertTrue(tick().isEmpty());
		assertTrue(storages.knownStorages().isEmpty());
	}

	@Test
	public void minedGemsAreNotAddedToTheGemBag()
	{
		// Gem bagen räknas som i 1.3.2: bara "You just found ...".
		carry(ItemID.GEM_BAG_OPEN);
		check("Open gem bag", ItemID.GEM_BAG_OPEN, BAG_ANSWER);
		tick();
		gather(1, "You just mined a Sapphire!");
		assertEquals(5, count(tick(), SAPPHIRE));
	}

	private void checkSack(String... answer)
	{
		check("Gem sack", ItemID.GEM_SACK, answer);
	}

	private void check(String name, int itemId, String... answer)
	{
		click("Check", name, itemId);
		for (String row : answer)
		{
			storages.onMessage(row);
		}
	}

	private void click(String option, String target, int itemId)
	{
		storages.onMenuOptionClicked(option, target, itemId, 0);
	}

	private void waitForAnswer()
	{
		for (int i = 0; i < 5; i++)
		{
			tick();
		}
	}

	// Ett fynd vid gruvdrift; räknas ett tick senare.
	private void gather(int xp, String message)
	{
		storages.onXp(Skill.MINING, xp);
		storages.onMessage(message);
		tick();
	}

	private void assertLogged(String message)
	{
		List<String> messages = logged.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.toList());
		assertTrue(message + " in " + messages, messages.contains(message));
	}

	private static long count(Map<Integer, Long> totals, int itemId)
	{
		return totals.getOrDefault(itemId, 0L);
	}

	private static Map<Integer, Long> nonZero(Map<Integer, Long> totals)
	{
		Map<Integer, Long> result = new HashMap<>(totals);
		result.values().removeIf(quantity -> quantity == 0);
		return result;
	}

	private void carry(Integer... itemIds)
	{
		carried.clear();
		carried.addAll(List.of(itemIds));
		storages.onGameTick(carried);
	}

	private Map<Integer, Long> tick()
	{
		return tick(Map.of(), Map.of());
	}

	private Map<Integer, Long> tick(Map<Integer, Long> inventory, Map<Integer, Long> bank)
	{
		storages.onGameTick(carried);
		Map<Integer, Long> carriedItems = new HashMap<>(inventory);
		carried.forEach(id -> carriedItems.put(id, 1L));
		return new HashMap<>(storages.addTo(carriedItems, ItemTracker.sum(List.of(inventory, bank)), Map.of(), false));
	}
}
