package com.gielinorgoals.template;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import net.runelite.client.hiscore.HiscoreSkill;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import org.junit.Test;

/**
 * Listan i collection-log-activities.json mot RuneLites HiscoreSkill.
 */
public class CollectionLogActivitiesTest
{
	private final Gson gson = new Gson();
	private final CollectionLogActivities activities = new CollectionLogActivities(gson);

	@Test
	public void everyNameInTheFileIsAnActivityInRuneLite()
	{
		JsonObject pages = TemplateResources.read(gson, CollectionLogActivities.RESOURCE, JsonObject.class)
			.getAsJsonObject("pages");
		assertFalse(pages.entrySet().isEmpty());
		for (Map.Entry<String, JsonElement> page : pages.entrySet())
		{
			JsonArray names = page.getValue().getAsJsonArray();
			List<HiscoreSkill> read = activities.of(page.getKey());
			assertEquals(page.getKey(), names.size(), read.size());
			for (int i = 0; i < names.size(); i++)
			{
				// valueOf kastar om namnet inte finns.
				assertEquals(HiscoreSkill.valueOf(names.get(i).getAsString()), read.get(i));
			}
		}
	}

	@Test
	public void pagesHaveTheirActivities()
	{
		assertEquals(List.of(HiscoreSkill.TZTOK_JAD), activities.of("The Fight Caves"));
		assertEquals(List.of(HiscoreSkill.THE_GAUNTLET, HiscoreSkill.THE_CORRUPTED_GAUNTLET),
			activities.of("The Gauntlet"));
		assertEquals(List.of(), activities.of("Slayer"));
	}
}
