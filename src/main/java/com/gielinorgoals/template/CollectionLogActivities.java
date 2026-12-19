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
import java.util.ArrayList;
import java.util.Collection;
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
	static final Map<String, List<HiscoreSkill>> PAGES = Map.ofEntries(
		// En aktivitet: sidan får ett KC-mål.
		page("Abyssal Sire", HiscoreSkill.ABYSSAL_SIRE),
		page("Alchemical Hydra", HiscoreSkill.ALCHEMICAL_HYDRA),
		page("Amoxliatl", HiscoreSkill.AMOXLIATL),
		page("Araxxor", HiscoreSkill.ARAXXOR),
		page("Barrows Chests", HiscoreSkill.BARROWS_CHESTS),
		page("Brutus", HiscoreSkill.BRUTUS),
		page("Bryophyta", HiscoreSkill.BRYOPHYTA),
		page("Cerberus", HiscoreSkill.CERBERUS),
		page("Chaos Elemental", HiscoreSkill.CHAOS_ELEMENTAL),
		page("Chaos Fanatic", HiscoreSkill.CHAOS_FANATIC),
		page("Commander Zilyana", HiscoreSkill.COMMANDER_ZILYANA),
		page("Corporeal Beast", HiscoreSkill.CORPOREAL_BEAST),
		page("Crazy Archaeologist", HiscoreSkill.CRAZY_ARCHAEOLOGIST),
		page("Deranged Archaeologist", HiscoreSkill.DERANGED_ARCHAEOLOGIST),
		page("Doom of Mokhaiotl", HiscoreSkill.DOOM_OF_MOKHAIOTL),
		page("Duke Sucellus", HiscoreSkill.DUKE_SUCELLUS),
		page("The Fight Caves", HiscoreSkill.TZTOK_JAD),
		page("Fortis Colosseum", HiscoreSkill.SOL_HEREDIT),
		page("General Graardor", HiscoreSkill.GENERAL_GRAARDOR),
		page("Giant Mole", HiscoreSkill.GIANT_MOLE),
		page("Grotesque Guardians", HiscoreSkill.GROTESQUE_GUARDIANS),
		page("Hespori", HiscoreSkill.HESPORI),
		page("The Hueycoatl", HiscoreSkill.THE_HUEYCOATL),
		page("The Inferno", HiscoreSkill.TZKAL_ZUK),
		page("Kalphite Queen", HiscoreSkill.KALPHITE_QUEEN),
		page("King Black Dragon", HiscoreSkill.KING_BLACK_DRAGON),
		page("Kraken", HiscoreSkill.KRAKEN),
		page("Kree'arra", HiscoreSkill.KREEARRA),
		page("K'ril Tsutsaroth", HiscoreSkill.KRIL_TSUTSAROTH),
		page("The Leviathan", HiscoreSkill.THE_LEVIATHAN),
		page("The Mad Angel", HiscoreSkill.MAD_ANGEL),
		page("Maggot King", HiscoreSkill.MAGGOT_KING),
		page("Moons of Peril", HiscoreSkill.LUNAR_CHESTS),
		page("Nex", HiscoreSkill.NEX),
		page("Obor", HiscoreSkill.OBOR),
		page("Phantom Muspah", HiscoreSkill.PHANTOM_MUSPAH),
		page("Royal Titans", HiscoreSkill.THE_ROYAL_TITANS),
		page("Sarachnis", HiscoreSkill.SARACHNIS),
		page("Scorpia", HiscoreSkill.SCORPIA),
		page("Scurrius", HiscoreSkill.SCURRIUS),
		page("Shellbane Gryphon", HiscoreSkill.SHELLBANE_GRYPHON),
		page("Skotizo", HiscoreSkill.SKOTIZO),
		page("Tempoross", HiscoreSkill.TEMPOROSS),
		page("Thermonuclear Smoke Devil", HiscoreSkill.THERMONUCLEAR_SMOKE_DEVIL),
		page("Vardorvis", HiscoreSkill.VARDORVIS),
		page("Vorkath", HiscoreSkill.VORKATH),
		page("The Whisperer", HiscoreSkill.THE_WHISPERER),
		page("Wintertodt", HiscoreSkill.WINTERTODT),
		page("Yama", HiscoreSkill.YAMA),
		page("Zalcano", HiscoreSkill.ZALCANO),
		page("Zulrah", HiscoreSkill.ZULRAH),
		page("The Fractured Archive", HiscoreSkill.THE_FRACTURED_ARCHIVE),
		page("Beginner Treasure Trails", HiscoreSkill.CLUE_SCROLL_BEGINNER),
		page("Easy Treasure Trails", HiscoreSkill.CLUE_SCROLL_EASY),
		page("Medium Treasure Trails", HiscoreSkill.CLUE_SCROLL_MEDIUM),
		page("Hard Treasure Trails", HiscoreSkill.CLUE_SCROLL_HARD),
		page("Elite Treasure Trails", HiscoreSkill.CLUE_SCROLL_ELITE),
		page("Master Treasure Trails", HiscoreSkill.CLUE_SCROLL_MASTER),
		page("Hard Treasure Trails (Rare)", HiscoreSkill.CLUE_SCROLL_HARD),
		page("Elite Treasure Trails (Rare)", HiscoreSkill.CLUE_SCROLL_ELITE),
		page("Master Treasure Trails (Rare)", HiscoreSkill.CLUE_SCROLL_MASTER),
		page("Guardians of the Rift", HiscoreSkill.RIFTS_CLOSED),
		// Flera bossar eller svårighetsgrader: inget KC-mål, men kända drop rates stämmer.
		page("Callisto and Artio", HiscoreSkill.CALLISTO, HiscoreSkill.ARTIO),
		page("Dagannoth Kings", HiscoreSkill.DAGANNOTH_PRIME, HiscoreSkill.DAGANNOTH_REX,
			HiscoreSkill.DAGANNOTH_SUPREME),
		page("The Gauntlet", HiscoreSkill.THE_GAUNTLET, HiscoreSkill.THE_CORRUPTED_GAUNTLET),
		page("The Nightmare", HiscoreSkill.NIGHTMARE, HiscoreSkill.PHOSANIS_NIGHTMARE),
		page("Venenatis and Spindel", HiscoreSkill.VENENATIS, HiscoreSkill.SPINDEL),
		page("Vet'ion and Calvar'ion", HiscoreSkill.VETION, HiscoreSkill.CALVARION),
		page("Chambers of Xeric", HiscoreSkill.CHAMBERS_OF_XERIC, HiscoreSkill.CHAMBERS_OF_XERIC_CHALLENGE_MODE),
		page("Theatre of Blood", HiscoreSkill.THEATRE_OF_BLOOD, HiscoreSkill.THEATRE_OF_BLOOD_HARD_MODE),
		page("Tombs of Amascut", HiscoreSkill.TOMBS_OF_AMASCUT, HiscoreSkill.TOMBS_OF_AMASCUT_EXPERT));

	private CollectionLogActivities()
	{
	}

	private static Map.Entry<String, List<HiscoreSkill>> page(String name, HiscoreSkill... activities)
	{
		return Map.entry(name, List.of(activities));
	}

	/**
	 * Aktiviteterna sidan hör till; tom om den inte har någon.
	 */
	static List<HiscoreSkill> of(String pageName)
	{
		return PAGES.getOrDefault(pageName, List.of());
	}

	/**
	 * Drop-källan för ett föremål på sidan, ur de drop rates som andra templates redan har. En
	 * boss-rate tas bara med på bossens egen sida; en NPC eller egen räknare säger själv var
	 * föremålet kommer ifrån.
	 *
	 * @param known item-id → kända källor, se {@link #collectDropSources}
	 */
	@Nullable
	static DropSource dropSource(Map<Integer, List<DropSource>> known, CollectionLogStructure structure, int itemId,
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
