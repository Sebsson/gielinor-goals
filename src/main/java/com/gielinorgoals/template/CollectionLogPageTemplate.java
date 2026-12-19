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

import com.gielinorgoals.model.CollectionLogCountRequirement;
import com.gielinorgoals.model.CollectionLogItemRequirement;
import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.GoalIcon;
import com.gielinorgoals.model.KillCountRequirement;
import com.gielinorgoals.model.Requirement;
import com.gielinorgoals.tracking.CollectionLogStructure;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.hiscore.HiscoreSkill;

/**
 * En sida i collection loggen: ett räknarmål med ett loggmål per föremål. Sidorna kommer ur
 * spelets cache, så nya sidor och föremål följer med av sig själva. Sidor som hör till precis en
 * hiscore-aktivitet kan också få ett KC-mål, och föremål med en känd drop rate en torrhetsmätare.
 */
public class CollectionLogPageTemplate implements GoalTemplate
{
	static final String PAGE_KEY = "page";
	// 0 som förval: loggen är klar när alla föremål finns, oavsett hur många kills det tog.
	static final TemplateParameter KILL_COUNT = TemplateParameter.number("killCount", "Kill count goal", 0, 100_000, 0)
		.withHint("Optional: 0 means no kill count goal. Only for pages with a single boss or activity.");
	static final String NO_PAGES = "Log in, then choose this template again to see the pages";
	static final String UNKNOWN_PAGE = "This page is no longer in the collection log";
	// Visas i stället för sidorna innan spelets cache har lästs.
	private static final TemplateParameter.Option NOT_READ = new TemplateParameter.Option("", "Log in to see the pages");

	private final CollectionLogSource source;
	private final Map<Integer, List<DropSource>> dropSources;

	/**
	 * @param dropSources kända drop rates, se {@link CollectionLogActivities#collectDropSources}
	 */
	CollectionLogPageTemplate(CollectionLogSource source, Map<Integer, List<DropSource>> dropSources)
	{
		this.source = source;
		this.dropSources = dropSources;
	}

	@Override
	public String getId()
	{
		return "collection-log-page";
	}

	@Override
	public String getName()
	{
		return "Collection log page";
	}

	@Override
	public String getDescription()
	{
		return "Every item on one page of the collection log, e.g. Zulrah";
	}

	@Override
	public String getCategory()
	{
		return TemplateCategories.COLLECTION_LOG;
	}

	@Override
	public List<String> getTags()
	{
		return List.of("collection log", "clog", "green log", "log page", "log slots", "uniques");
	}

	@Override
	public Requirement getIconRequirement()
	{
		return new CollectionLogCountRequirement(1);
	}

	@Override
	public List<TemplateParameter> getParameters()
	{
		CollectionLogStructure structure = source.structureIfRead();
		List<TemplateParameter.Option> options = new ArrayList<>();
		if (structure != null)
		{
			for (CollectionLogStructure.Page page : structure.getPages())
			{
				// Id:t sparas på målet; det ändras inte om sidan byter namn eller plats.
				options.add(new TemplateParameter.Option(String.valueOf(page.getId()), page.getName()));
			}
		}
		options.sort(Comparator.comparing(option -> option.getLabel().toLowerCase(Locale.ROOT)));
		if (options.isEmpty())
		{
			options.add(NOT_READ);
		}
		return List.of(TemplateParameter.choice(PAGE_KEY, "Page", options, options.get(0).getValue()), KILL_COUNT);
	}

	@Override
	public boolean needsClientData()
	{
		return true;
	}

	@Override
	public TemplateNode build(Map<String, Integer> parameters)
	{
		return build(parameters, Map.of());
	}

	@Override
	public TemplateNode build(Map<String, Integer> parameters, Map<String, String> choices)
	{
		CollectionLogStructure structure = source.structureIfRead();
		String choice = choices.get(PAGE_KEY);
		if (NOT_READ.getValue().equals(choice))
		{
			throw new TemplateUnavailableException(NO_PAGES);
		}
		if (structure == null)
		{
			throw new TemplateUnavailableException(TemplateUnavailableException.LOG_IN);
		}
		CollectionLogStructure.Page page = page(structure, choice);

		TemplateNode root = TemplateNode.aggregate("Collection log: " + page.getName());
		root.setWikiPage("Collection log");
		List<HiscoreSkill> activities = CollectionLogActivities.of(page.getName());
		root.setIcon(activities.isEmpty() ? GoalIcon.item(ItemID.COLLECTION_LOG) : GoalIcon.activity(activities.get(0)));
		int killCount = KILL_COUNT.valueIn(parameters);
		if (activities.size() == 1 && killCount > 0)
		{
			root.add(TemplateNode.requirement(KillCountRequirement.hiscore(activities.get(0), killCount)));
		}
		for (int itemId : new LinkedHashSet<>(page.getItemIds()))
		{
			TemplateNode item = TemplateNode.requirement(
				new CollectionLogItemRequirement(itemId, structure.getItems().get(itemId).getName()));
			item.setDropSource(CollectionLogActivities.dropSource(dropSources, structure, itemId, page.getName()));
			root.add(item);
		}
		return root;
	}

	// Utan val blir det första sidan. En okänd sida får aldrig bli en annan: "Update from template"
	// skulle då föreslå att byta ut alla mål.
	private CollectionLogStructure.Page page(CollectionLogStructure structure, @Nullable String choice)
	{
		String id = choice != null ? choice : getParameters().get(0).getDefaultChoice();
		for (CollectionLogStructure.Page page : structure.getPages())
		{
			if (String.valueOf(page.getId()).equals(id))
			{
				return page;
			}
		}
		throw new TemplateUnavailableException(UNKNOWN_PAGE);
	}
}
