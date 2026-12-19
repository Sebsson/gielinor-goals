package com.gielinorgoals.persistence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.Map;
import org.junit.Test;

public class ContainerCacheTest
{
	private final Gson gson = new Gson();

	@Test
	public void roundTripKeepsItemsAndTimestamp()
	{
		ContainerCache cache = new ContainerCache(1234L, Map.of(995, 1_000_000L, 385, 250L));

		ContainerCache loaded = ContainerCache.fromJson(gson, cache.toJson(gson));

		assertEquals(1234L, loaded.getSavedAt());
		assertEquals(Long.valueOf(1_000_000L), loaded.getItems().get(995));
		assertEquals(Long.valueOf(250L), loaded.getItems().get(385));
	}

	@Test
	public void addingKeepsWhenItWasSeen()
	{
		ContainerCache cache = new ContainerCache(1234L, Map.of(385, 250L)).withAdded(Map.of(385, 5L, 995, 10L));

		assertEquals(1234L, cache.getSavedAt());
		assertTrue(cache.isSeen());
		assertEquals(Map.of(385, 255L, 995, 10L), cache.getItems());
	}

	@Test
	public void neverSeenSurvivesRoundTrip()
	{
		ContainerCache cache = new ContainerCache(ContainerCache.NEVER_SEEN, Map.of()).withAdded(Map.of(385, 5L));

		ContainerCache loaded = ContainerCache.fromJson(gson, cache.toJson(gson));

		assertFalse(loaded.isSeen());
		assertEquals(Long.valueOf(5L), loaded.getItems().get(385));
	}

	@Test
	public void missingOrBrokenDataGivesNull()
	{
		assertNull(ContainerCache.fromJson(gson, null));
		assertNull(ContainerCache.fromJson(gson, ""));
		assertNull(ContainerCache.fromJson(gson, "{broken"));
		assertNull(ContainerCache.fromJson(gson, "{\"savedAt\":1}"));
		assertNull(ContainerCache.fromJson(gson, "{\"savedAt\":1,\"items\":{\"x\":1}}"));
	}
}
