/*
 * Copyright (c) 2026, Sebas
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.gielinorgoals.template;

import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.tracking.CollectionLogStructure;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.runelite.client.hiscore.HiscoreSkill;

/**
 * Vilka hiscore-aktiviteter en sida i collection loggen hör till. Sidor som saknas här (t.ex.
 * Slayer eller All Pets) har ingen egen räknare. Nycklarna är sidornas namn i spelet; byter en
 * sida namn får den inget KC-mål förrän listan uppdateras, men aldrig fel räknare.
 */
final class CollectionLogActivities
{
	static final String RESOURCE = "collection-log-activities.json";

	// Fältet fylls av Gson; en aktivitet som inte finns i RuneLite blir null i listan.
	private static final class FileSpec
	{
		Map<String, List<HiscoreSkill>> pages;
	}

	private final Map<String, List<HiscoreSkill>> pages = new HashMap<>();

	CollectionLogActivities(Gson gson)
	{
		FileSpec spec = TemplateResources.read(gson, RESOURCE, FileSpec.class);
		if (spec != null && spec.pages != null)
		{
			pages.putAll(spec.pages);
			// Hela sidan utgår, så att en sida med flera aktiviteter aldrig får fel räknare.
			pages.values().removeIf(activities -> activities == null || activities.contains(null));
		}
	}

	/**
	 * Aktiviteterna sidan hör till; tom om den inte har någon.
	 */
	List<HiscoreSkill> of(String pageName)
	{
		return pages.getOrDefault(pageName, List.of());
	}

	/**
	 * Drop-källan för ett föremål på sidan, ur de drop rates som andra templates redan har. En
	 * boss-rate tas bara med på bossens egen sida; en NPC eller egen räknare säger själv var
	 * föremålet kommer ifrån.
	 *
	 * @param known item-id → kända källor, se {@link #collectDropSources}
	 */
	@Nullable
	DropSource dropSource(Map<Integer, List<DropSource>> known, CollectionLogStructure structure, int itemId,
		String pageName)
	{
		List<HiscoreSkill> activities = of(pageName);
		for (Map.Entry<Integer, List<DropSource>> entry : known.entrySet())
		{
			if (structure.canonical(entry.getKey()) != itemId)
			{
				continue;
			}
			for (DropSource source : entry.getValue())
			{
				if (source.hiscoreSkill() == null || activities.contains(source.hiscoreSkill()))
				{
					return source;
				}
			}
		}
		return null;
	}

	/**
	 * Alla drop-källor på item-mål i templates som går att bygga utan spelets data.
	 */
	static Map<Integer, List<DropSource>> collectDropSources(Collection<GoalTemplate> templates)
	{
		Map<Integer, List<DropSource>> sources = new LinkedHashMap<>();
		for (GoalTemplate template : templates)
		{
			// Det ett paket refererar till finns redan som egna templates i listan.
			boolean refers = template instanceof JsonTemplate && !((JsonTemplate) template).referencedIds().isEmpty();
			if (refers || template.needsClientData())
			{
				continue;
			}
			collect(template.build(Map.of()), sources);
			// Templates med val (t.ex. en brorsa i Barrows) har olika föremål per val.
			for (TemplateParameter parameter : template.getParameters())
			{
				for (TemplateParameter.Option option : parameter.getOptions())
				{
					collect(template.build(Map.of(), Map.of(parameter.getKey(), option.getValue())), sources);
				}
			}
		}
		return sources;
	}

	private static void collect(TemplateNode node, Map<Integer, List<DropSource>> sources)
	{
		if (node.getDropSource() != null && node.getRequirement() instanceof ItemRequirement)
		{
			List<DropSource> known = sources.computeIfAbsent(((ItemRequirement) node.getRequirement()).getItemId(),
				id -> new ArrayList<>());
			if (!known.contains(node.getDropSource()))
			{
				known.add(node.getDropSource());
			}
		}
		node.getChildren().forEach(child -> collect(child, sources));
	}
}
