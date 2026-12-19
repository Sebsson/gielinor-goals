package com.gielinorgoals.tracking;

import com.gielinorgoals.persistence.CollectionLogCache;
import com.google.gson.Gson;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CollectionLogReaderTest
{
	private static final int FANG = 1;
	private static final int VISAGE = 2;
	private static final int PAGE_A = 3;
	private static final int PAGE_B = 4;
	private static final int BOOTS = 5;
	private static final int BOOTS_FEMALE = 50;

	private static final int ZULRAH = 100;
	private static final int CLUES = 102;

	private static final Map<Integer, String> NAMES = Map.of(FANG, "Tanzanite fang", VISAGE, "Draconic visage",
		PAGE_A, "Ancient page", PAGE_B, "Ancient page", BOOTS, "Farmer's boots", BOOTS_FEMALE, "Farmer's boots");

	// Visage finns på två sidor; Ancient page är två föremål med samma namn.
	private final CollectionLogStructure structure = new CollectionLogStructure(List.of(
		new CollectionLogStructure.Page(ZULRAH, "Bosses", "Zulrah", List.of(FANG, VISAGE)),
		new CollectionLogStructure.Page(101, "Bosses", "Vorkath", List.of(VISAGE)),
		new CollectionLogStructure.Page(CLUES, "Clues", "Easy", List.of(PAGE_A, PAGE_B, BOOTS))),
		Map.of(BOOTS_FEMALE, BOOTS), NAMES::get);
	private final CollectionLogReader reader = new CollectionLogReader();

	@Test
	public void nothingIsKnownFromTheStart()
	{
		assertFalse(settle());
		assertNull(logged(FANG));
		assertEquals(-1, snapshot().getCount());
	}

	@Test
	public void readPageTellsMissingFromUnknown()
	{
		reader.observeItem(FANG, 1);
		reader.observePage(structure, "Zulrah", Set.of(FANG));
		assertTrue(settle());

		assertEquals(true, logged(FANG));
		// Visage står även på Vorkaths sida, som inte är läst, men en läst sida räcker.
		assertEquals(false, logged(VISAGE));
		assertNull(logged(PAGE_A));
		assertTrue(snapshot().getLive().isEmpty());
	}

	@Test
	public void itemsWithZeroQuantityAreNotLogged()
	{
		reader.observeItem(FANG, 0);
		settle();
		assertNull(logged(FANG));
	}

	@Test
	public void itemsOutsideTheLogAreIgnored()
	{
		reader.observeItem(4151, 1);
		assertFalse(settle());
		assertNull(logged(4151));
	}

	@Test
	public void pageWithAnotherPagesContentIsNotRead()
	{
		// Snabbt sidbyte: containern har kvar förra sidans föremål.
		reader.observePage(structure, "Easy", Set.of(FANG));
		assertFalse(settle());
		assertNull(logged(PAGE_A));
	}

	@Test
	public void otherPlayersLogIsNeverCounted()
	{
		reader.observeItem(FANG, 1);
		reader.observePage(structure, "Zulrah", Set.of(FANG));
		reader.observeCount(1500);
		// Uppgifterna kom, men innan de godtas visar det sig att loggen är någon annans.
		assertFalse(reader.tick(structure, false));
		assertFalse(reader.tick(structure, true));
		// Sena uppgifter samma tick som den stängs.
		reader.observeItem(VISAGE, 1);
		assertFalse(reader.tick(structure, false));
		assertFalse(settle());

		assertNull(logged(FANG));
		assertNull(logged(VISAGE));
		assertEquals(-1, snapshot().getCount());
	}

	@Test
	public void ownLogIsReadAfterAnotherPlayersLog()
	{
		reader.tick(structure, true);
		reader.tick(structure, false);
		reader.observeItem(FANG, 1);
		assertTrue(settle());
		assertEquals(true, logged(FANG));
	}

	@Test
	public void announcedItemIsLiveAtOnceEvenOnUnreadPage()
	{
		reader.observeUnlock("Tanzanite fang");
		assertTrue(reader.tick(structure, false));
		assertEquals(true, logged(FANG));
		assertEquals(Set.of(FANG), snapshot().getLive());
	}

	@Test
	public void announcedItemWithSharedNameIsNotGuessed()
	{
		reader.observeUnlock("Ancient page");
		assertFalse(reader.tick(structure, false));
		assertNull(logged(PAGE_A));
		assertNull(logged(PAGE_B));

		// Senaste föremål har id:t och avgör vilken det var.
		reader.observeLatest(0, FANG);
		settle();
		reader.observeLatest(0, PAGE_B);
		reader.observeLatest(1, FANG);
		settle();
		assertNull(logged(PAGE_A));
		assertEquals(true, logged(PAGE_B));
		assertEquals(Set.of(PAGE_B), snapshot().getLive());
	}

	@Test
	public void latestItemsAtLoginAreReadQuietly()
	{
		reader.observeLatest(0, FANG);
		reader.observeLatest(1, VISAGE);
		reader.observeLatest(2, -1);
		assertTrue(settle());
		assertEquals(true, logged(FANG));
		assertEquals(true, logged(VISAGE));
		assertTrue(snapshot().getLive().isEmpty());
	}

	@Test
	public void emptyLatestListIsNotABaseline()
	{
		// Vid inloggning kan listan nollställas först och skickas på riktigt senare.
		reader.observeLatest(0, 0);
		reader.observeLatest(1, -1);
		assertFalse(settle());
		reader.observeLatest(0, FANG);
		assertTrue(settle());
		assertEquals(true, logged(FANG));
		assertTrue(snapshot().getLive().isEmpty());
	}

	@Test
	public void alternativeIdsFollowTheLogsOwnId()
	{
		reader.observeItem(BOOTS_FEMALE, 1);
		settle();
		assertEquals(true, logged(BOOTS));
		assertEquals(true, logged(BOOTS_FEMALE));
		// Samma föremål, så namnet är inte tvetydigt.
		assertEquals(BOOTS, structure.itemByName("farmer's boots"));
	}

	@Test
	public void restIsMissingWhenEverythingCountedIsRead()
	{
		reader.observeItem(FANG, 1);
		reader.observeItem(BOOTS, 1);
		reader.observeCount(2);
		settle();
		assertEquals(false, logged(PAGE_A));
		assertEquals(false, logged(VISAGE));
	}

	@Test
	public void countIsLiveOnlyWhenItChangesWhilePlaying()
	{
		reader.observeCount(0);
		settle();
		assertEquals(-1, snapshot().getCount());

		reader.observeCount(500);
		settle();
		assertEquals(500, snapshot().getCount());
		assertFalse(snapshot().isCountLive());

		reader.observeCount(501);
		settle();
		assertEquals(501, snapshot().getCount());
		assertTrue(snapshot().isCountLive());
	}

	@Test
	public void firstCountAfterAnAnnouncedItemIsLive()
	{
		reader.observeUnlock("Ancient page");
		reader.observeCount(500);
		settle();
		assertTrue(snapshot().isCountLive());
	}

	@Test
	public void cacheKeepsWhatWasReadButNotThatItWasLive()
	{
		reader.observeUnlock("Tanzanite fang");
		reader.observePage(structure, "Zulrah", Set.of());
		reader.observeCount(7);
		settle();
		Gson gson = new Gson();
		CollectionLogCache cache = CollectionLogCache.fromJson(gson, reader.toCache(42L).toJson(gson));

		reader.reset();
		assertNull(logged(FANG));

		reader.load(cache);
		assertEquals(true, logged(FANG));
		assertEquals(false, logged(VISAGE));
		assertEquals(7, snapshot().getCount());
		assertTrue(snapshot().getLive().isEmpty());
		assertFalse(snapshot().isCountLive());
	}

	@Test
	public void resetDropsWhatWasWaiting()
	{
		reader.observeItem(FANG, 1);
		reader.observeUnlock("Draconic visage");
		reader.observeCount(9);
		reader.reset();
		assertFalse(settle());
		assertNull(logged(FANG));
		assertNull(logged(VISAGE));
	}

	@Test
	public void brokenCacheIsIgnored()
	{
		Gson gson = new Gson();
		assertNull(CollectionLogCache.fromJson(gson, null));
		assertNull(CollectionLogCache.fromJson(gson, "{"));
		assertNull(CollectionLogCache.fromJson(gson, "{\"items\": [1]}"));
		assertNull(CollectionLogCache.fromJson(gson, "{\"items\": [null], \"pages\": []}"));
		assertNull(CollectionLogCache.fromJson(gson, "{\"items\": \"x\", \"pages\": []}"));
	}

	@Test
	public void parsesTheGamesMessages()
	{
		assertEquals("Tanzanite fang", CollectionLogMessages.parseChat(
			"New item added to your collection log: <col=ef1020>Tanzanite fang</col>"));
		assertNull(CollectionLogMessages.parseChat("Your Zulrah kill count is: 5."));
		assertNull(CollectionLogMessages.parseChat("Bob: New item added to your collection log: Twisted bow"));
		assertEquals("Tanzanite fang", CollectionLogMessages.parsePopup("Collection log",
			"New item:<br><col=ffffff>Tanzanite fang</col>"));
		assertNull(CollectionLogMessages.parsePopup("Combat Task Completed!", "New item:<br>Tanzanite fang"));
		assertNull(CollectionLogMessages.parsePopup(null, null));
	}

	private boolean settle()
	{
		boolean changed = false;
		for (int i = 0; i < CollectionLogReader.COMMIT_TICKS; i++)
		{
			changed |= reader.tick(structure, false);
		}
		return changed;
	}

	private CollectionLogSnapshot snapshot()
	{
		return reader.snapshot(structure);
	}

	private Boolean logged(int itemId)
	{
		return snapshot().getLogged().get(itemId);
	}
}
