package com.gielinorgoals.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CollectionLogRequirementsTest
{
	private static final CollectionLogItemRequirement FANG = new CollectionLogItemRequirement(12922, "Tanzanite fang");

	@Test
	public void describes()
	{
		assertEquals("Log: Tanzanite fang", FANG.describe());
		assertEquals("Log: Item 5", new CollectionLogItemRequirement(5, "").describe());
		assertEquals("1,000 collection log slots", new CollectionLogCountRequirement(1000).describe());
		assertEquals("1 collection log slot", new CollectionLogCountRequirement(1).describe());
		assertEquals("Collection log 900 / 1,000\n100 slots left", new CollectionLogCountRequirement(1000)
			.describeProgress(AccountLevels.progress(900, 1000)));
	}

	@Test
	public void unknownGivesNoProgressButAHint()
	{
		assertNull(FANG.progress(GameData.EMPTY));
		assertNotNull(FANG.unknownHint());
		CollectionLogCountRequirement count = new CollectionLogCountRequirement(10);
		assertNull(count.progress(GameData.EMPTY));
		assertNotNull(count.unknownHint());
	}

	@Test
	public void sameGoalIgnoresTheName()
	{
		assertTrue(FANG.isSameGoal(new CollectionLogItemRequirement(12922, "")));
		assertFalse(FANG.isSameGoal(new CollectionLogItemRequirement(12927, "Tanzanite fang")));
		// Att äga föremålet är ett annat mål.
		assertFalse(FANG.isSameGoal(new ItemRequirement(12922, "Tanzanite fang", 1, false)));
	}

	@Test
	public void rejectsUnreasonableValues()
	{
		assertFalse(new CollectionLogItemRequirement().isValid());
		assertFalse(new CollectionLogCountRequirement().isValid());
		for (int target : new int[]{0, CollectionLogCountRequirement.MAX + 1})
		{
			try
			{
				new CollectionLogCountRequirement(target);
				throw new AssertionError("accepted " + target);
			}
			catch (IllegalArgumentException expected)
			{
				assertNotNull(expected.getMessage());
			}
		}
	}

	@Test
	public void filteredTogetherInCompleted()
	{
		Goal item = new Goal("");
		item.setRequirement(FANG);
		Goal count = new Goal("");
		count.setRequirement(new CollectionLogCountRequirement(10));
		assertTrue(CompletedLog.TypeFilter.COLLECTION_LOG.matches(item));
		assertTrue(CompletedLog.TypeFilter.COLLECTION_LOG.matches(count));
		assertFalse(CompletedLog.TypeFilter.ITEM.matches(item));
	}

	@Test
	public void keyCanBeUsedInDoneWhen()
	{
		assertTrue(FANG.isSameGoal(KeyRequirements.parse("clog:12922")));
		assertNull(KeyRequirements.parse("clog:x"));
	}
}
