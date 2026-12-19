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
package com.gielinorgoals.tracking;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.util.Text;

/**
 * Innehållet i fish barrel, log basket, coal bag, gem bag och herb sack (D22), läst ur spelets svar på
 * "Check". Det spelaren själv flyttar dit från inventory läggs till ({@link StorageFills}). I övrigt räknas
 * innehållet aldrig upp löpande, och det sparas aldrig.
 * <p>
 * Är innehållet osäkert räknas det inte: hellre för lågt än för högt, eftersom klara mål inte öppnas
 * igen (D14). Därför glöms det vid alla menyval som kan ta ut något, vid XP i skills som förbrukar ur
 * förvaringen, vid död och när förvaringen inte längre bärs. Som skyddsnät minskar innehållet lika
 * mycket som samma föremål ökar någon annanstans ({@link #addTo}), så att ett föremål
 * aldrig räknas två gånger även om en tömning missas. Klienttråden.
 */
@Slf4j
class CheckedStorages
{
	// Menyval på själva förvaringen som aldrig tar ut något. Allt annat glömmer innehållet.
	private static final Set<String> SAFE_OPTIONS = Set.of("check", "open", "close", "fill", "use", "examine",
		"wear", "wield", "equip", "remove", "cancel");

	private static final Pattern EMPTY = Pattern.compile(
		"^(?:The|Your) (barrel|basket|coal bag|gem bag|herb sack) is (?:\\w+ )?empty\\b.*");
	private static final Pattern EMPTIED = Pattern.compile(
		"^You empty (?:the|your) (?:fish |log )?(barrel|basket|coal bag|gem bag|herb sack)\\b.*");
	private static final String ALL_EMPTIED = "You empty all of your containers";
	private static final Pattern LIST = Pattern.compile("^(?:The|Your) (barrel|basket) contains:? (.*)$");
	private static final Pattern COAL = Pattern.compile(
		"^The coal bag (?:still |now )?contains (one|\\d+) pieces? of coal\\b.*");
	private static final String HERB_HEADER = "You look in your herb sack and see:";
	private static final Pattern GEMS = Pattern.compile(
		"^Sapphires?: (\\d+)\\W+Emeralds?: (\\d+)\\W+Rub(?:y|ies): (\\d+)\\W+Diamonds?: (\\d+)"
			+ "\\W+Dragonstones?: (\\d+)\\W*$");
	private static final int[] GEM_ORDER = {
		ItemID.UNCUT_SAPPHIRE, ItemID.UNCUT_EMERALD, ItemID.UNCUT_RUBY, ItemID.UNCUT_DIAMOND,
		ItemID.UNCUT_DRAGONSTONE,
	};
	// "28 x Raw shark", med eventuellt skiljetecken efter.
	private static final Pattern ENTRY = Pattern.compile("(\\d{1,6}) ?x ([A-Za-z' -]+?)(?: and|[,.])?");
	private static final String ENTRY_START = "(?=\\b\\d+ ?x )";
	// Så länge efter ett klick på Check som svaret väntas, i ticks.
	private static final int CHECK_TICKS = 5;

	private final IntFunction<String> itemName;
	private final StorageFills fills = new StorageFills();
	private final Map<StorageType, Map<Integer, Long>> contents = new EnumMap<>(StorageType.class);
	private final Map<Skill, Integer> lastXp = new EnumMap<>(Skill.class);

	// Herb sackens svar kommer som en rad per ört i samma tick; null = ingen läsning pågår.
	@Nullable
	private Map<Integer, Long> herbs;
	private boolean herbsValid;
	// Förvaringen vars svar på Check väntas, och hur länge till. Uteblir ett begripligt svar glöms innehållet.
	@Nullable
	private StorageType checked;
	private int checkTicksLeft;
	// Coal bagen svarar på Empty med vad som är kvar; det antalet är redan minskat.
	private boolean coalEmptied;
	private boolean coalExact;
	private boolean changed;

	// Föremålen utanför förvaringarna vid förra summeringen, utan och med lastrummet; null = ingen än.
	@Nullable
	private Map<Integer, Long> previousWithoutCargo;
	private Map<Integer, Long> previousElsewhere = Collections.emptyMap();
	private boolean previousCargoReadable;
	private Map<Integer, Long> previousCarried = Collections.emptyMap();
	// Förvaringar vars innehåll lästs sedan förra summeringen. Svaret kan redan innehålla det som fylldes på.
	private final Set<StorageType> justRead = EnumSet.noneOf(StorageType.class);

	/**
	 * @param itemName föremålets namn i spelet för ett item-id
	 */
	CheckedStorages(IntFunction<String> itemName)
	{
		this.itemName = itemName;
	}

	void reset()
	{
		forgetAll();
		lastXp.clear();
		previousWithoutCargo = null;
		checked = null;
		checkTicksLeft = 0;
		coalEmptied = false;
		coalExact = false;
		fills.reset();
		justRead.clear();
	}

	/**
	 * @return true om något innehåll glömdes, så att ett svar som ännu inte lästs inte heller gäller
	 */
	boolean onMenuOptionClicked(String option, String target, int itemId, int componentId)
	{
		String action = Text.removeTags(option).toLowerCase(Locale.ROOT);
		String cleanTarget = Text.removeTags(target);

		StorageType filled = filledBy(option, target, itemId);
		if (filled != null)
		{
			fills.onFillClicked(filled);
			return false;
		}

		int arrow = cleanTarget.indexOf("->");
		if (arrow >= 0)
		{
			// Används förvaringen på något annat än dess innehåll kan den tömmas.
			fills.onItemsMayLeave();
			StorageType source = StorageType.ofItemName(cleanTarget.substring(0, arrow));
			if (source != null)
			{
				forget(source);
			}
			return source != null;
		}

		StorageType type = StorageType.ofItemId(itemId);
		if (type == null)
		{
			type = StorageType.ofItemName(cleanTarget);
		}
		if (type == null)
		{
			if (!emptiesAll(action, componentId))
			{
				fills.onOtherClick(action, action.equals("use"));
				return false;
			}
			fills.onItemsMayLeave();
			forgetAll();
			return true;
		}

		if (action.equals("check"))
		{
			checked = type;
			checkTicksLeft = CHECK_TICKS;
			coalEmptied &= type != StorageType.COAL_BAG;
			return false;
		}
		if (SAFE_OPTIONS.contains(action))
		{
			return false;
		}
		if (type == StorageType.COAL_BAG)
		{
			// Kan ett svar på Check vara på väg går svaren inte att skilja åt.
			coalEmptied = checked != StorageType.COAL_BAG;
		}
		fills.onItemsMayLeave();
		forget(type);
		return true;
	}

	/**
	 * @return true om klicket kan flytta föremål från inventory till en av förvaringarna
	 */
	boolean isFilling(String option, String target, int itemId)
	{
		return filledBy(option, target, itemId) != null;
	}

	@Nullable
	private StorageType filledBy(String option, String target, int itemId)
	{
		String cleanTarget = Text.removeTags(target);
		int arrow = cleanTarget.indexOf("->");
		if (arrow >= 0)
		{
			// "Use X -> Y" på två föremål: ordningen spelar ingen roll.
			String used = cleanTarget.substring(0, arrow);
			String usedOn = cleanTarget.substring(arrow + 2);
			StorageType type = StorageType.ofItemName(usedOn);
			if (type != null)
			{
				return type;
			}
			type = StorageType.ofItemName(used);
			return type != null && findContent(type, usedOn) != null ? type : null;
		}
		if (!Text.removeTags(option).toLowerCase(Locale.ROOT).startsWith("fill"))
		{
			return null;
		}
		StorageType type = StorageType.ofItemId(itemId);
		return type != null ? type : StorageType.ofItemName(cleanTarget);
	}

	// Bankens och deposit boxens knappar för att tömma alla behållare.
	private static boolean emptiesAll(String action, int componentId)
	{
		if (componentId == InterfaceID.Bankmain.DEPOSITCONTAINERS)
		{
			return true;
		}
		int group = componentId >>> 16;
		return (group == InterfaceID.BANKMAIN || group == InterfaceID.BANKSIDE
			|| group == InterfaceID.BANK_DEPOSITBOX)
			&& (action.contains("empty") || action.contains("container"));
	}

	/**
	 * Ett meddelande i chatten eller en textruta. Bara kända format används.
	 */
	void onMessage(String message)
	{
		String text = Text.removeTags(message.replace("<br>", " ")).replaceAll("\\s+", " ").trim();

		Matcher empty = EMPTY.matcher(text);
		Matcher emptied = EMPTIED.matcher(text);
		Matcher list = LIST.matcher(text);
		Matcher coal = COAL.matcher(text);
		Matcher gems = GEMS.matcher(text);
		if (empty.matches())
		{
			forget(ofMessageName(empty.group(1)));
		}
		else if (emptied.matches())
		{
			forget(ofMessageName(emptied.group(1)));
		}
		else if (text.startsWith(ALL_EMPTIED))
		{
			forgetAll();
		}
		else if (list.matches())
		{
			StorageType type = ofMessageName(list.group(1));
			set(type, parseList(type, list.group(2)), text);
		}
		else if (coal.matches())
		{
			long amount = coal.group(1).equals("one") ? 1 : Long.parseLong(coal.group(1));
			set(StorageType.COAL_BAG, Map.of(ItemID.COAL, amount), text);
			coalExact = coalEmptied;
		}
		else if (gems.matches() && checked == StorageType.GEM_BAG)
		{
			// Raden nämner inte vilken påse den gäller, så den används bara efter Check på gem bagen.
			Map<Integer, Long> found = new HashMap<>();
			for (int i = 0; i < GEM_ORDER.length; i++)
			{
				found.put(GEM_ORDER[i], Long.parseLong(gems.group(i + 1)));
			}
			set(StorageType.GEM_BAG, found, text);
		}
		else if (text.startsWith(HERB_HEADER))
		{
			herbs = new HashMap<>();
			herbsValid = true;
			addHerbs(text.substring(HERB_HEADER.length()).trim());
		}
		else if (herbs != null && text.matches("\\d+ ?x .*"))
		{
			addHerbs(text);
		}
		else if (checked != null && text.toLowerCase(Locale.ROOT).contains(checked.getMessageName()))
		{
			log.debug("Unknown answer to Check on {}: {}", checked, text);
		}
	}

	private void addHerbs(String text)
	{
		if (text.isEmpty())
		{
			return;
		}
		Map<Integer, Long> found = parseList(StorageType.HERB_SACK, text);
		if (found == null)
		{
			log.debug("Unknown herb sack contents: {}", text);
			herbsValid = false;
			return;
		}
		found.forEach((id, quantity) -> herbs.merge(id, quantity, Long::sum));
	}

	/**
	 * @return null om någon del av listan inte går att tolka
	 */
	@Nullable
	private Map<Integer, Long> parseList(StorageType type, String list)
	{
		Map<Integer, Long> found = new HashMap<>();
		for (String part : list.split(ENTRY_START))
		{
			if (part.isBlank())
			{
				continue;
			}
			Matcher entry = ENTRY.matcher(part.trim());
			Integer itemId = entry.matches() ? findContent(type, entry.group(2)) : null;
			if (itemId == null)
			{
				return null;
			}
			found.merge(itemId, Long.parseLong(entry.group(1)), Long::sum);
		}
		return found.isEmpty() ? null : found;
	}

	@Nullable
	private Integer findContent(StorageType type, String name)
	{
		String wanted = normalize(name);
		for (int itemId : type.getContentIds())
		{
			if (normalize(itemName.apply(itemId)).equals(wanted))
			{
				return itemId;
			}
		}
		return null;
	}

	// Spelets listor kan sakna "raw" och blanda singular och plural.
	private static String normalize(String name)
	{
		return name.toLowerCase(Locale.ROOT).trim().replaceFirst("^raw ", "").replaceFirst("s$", "");
	}

	private static StorageType ofMessageName(String messageName)
	{
		for (StorageType type : StorageType.values())
		{
			if (type.getMessageName().equals(messageName))
			{
				return type;
			}
		}
		throw new IllegalArgumentException(messageName);
	}

	/**
	 * XP i en skill som kan ha förbrukat innehållet. Även ett första värde glömmer: vid inloggning finns
	 * inget att glömma, och slås pluginet på mitt i spelet är det första värdet en riktig ökning.
	 */
	void onXp(Skill skill, int xp)
	{
		Integer before = lastXp.put(skill, xp);
		if (before != null && xp <= before)
		{
			return;
		}
		fills.onXpGained(skill);
		for (StorageType type : StorageType.values())
		{
			if (type.getConsumingSkills().contains(skill))
			{
				forget(type);
			}
		}
	}

	/**
	 * Vid varje tick, före {@link #addTo}.
	 *
	 * @param carried id på allt i inventory och utrustning
	 */
	void onGameTick(Set<Integer> carried)
	{
		fills.onGameTick();
		if (herbs != null)
		{
			Map<Integer, Long> found = herbs;
			herbs = null;
			set(StorageType.HERB_SACK, herbsValid && !found.isEmpty() ? found : null, "herb sack list");
		}
		if (checked != null && --checkTicksLeft <= 0)
		{
			log.debug("No known answer to Check on {}", checked);
			forget(checked);
		}
		for (StorageType type : StorageType.values())
		{
			if (contents.containsKey(type) && Collections.disjoint(type.getItemIds(), carried))
			{
				forget(type);
			}
		}
	}

	/**
	 * Summerar allt, med skyddsnätet: föremål som dykt upp i inventory, utrustning, bank, seed vault
	 * eller lastrum sedan förra summeringen kan komma från en förvaring och räknas inte längre där.
	 * Det spelaren fyllt på från inventory förs över till förvaringen.
	 *
	 * @param carried inventory och utrustning
	 * @param withoutCargo alla föremål utanför förvaringarna och lastrummet
	 * @param cargoReadable om lastrummet räknas nu (ombord)
	 */
	Map<Integer, Long> addTo(Map<Integer, Long> carried, Map<Integer, Long> withoutCargo,
		Map<Integer, Long> cargo, boolean cargoReadable)
	{
		Map<Integer, Long> elsewhere = ItemTracker.sum(Arrays.asList(withoutCargo, cargo));
		if (previousWithoutCargo != null)
		{
			// Att lastrummet börjar räknas är ingen flytt; jämför då utan det.
			boolean sameCargo = previousCargoReadable == cargoReadable;
			Map<Integer, Long> before = sameCargo ? previousElsewhere : previousWithoutCargo;
			Map<Integer, Long> now = sameCargo ? elsewhere : withoutCargo;
			removeIncreases(ItemTracker.excess(now, before));
			addFilled(carried, ItemTracker.excess(before, now));
		}
		justRead.clear();
		previousCarried = carried;
		coalExact = false;
		previousWithoutCargo = withoutCargo;
		previousElsewhere = elsewhere;
		previousCargoReadable = cargoReadable;
		return ItemTracker.sum(Arrays.asList(elsewhere, ItemTracker.sum(contents.values())));
	}

	private void addFilled(Map<Integer, Long> carried, Map<Integer, Long> lostInTotal)
	{
		fills.takeMoved(ItemTracker.excess(previousCarried, carried), ItemTracker.excess(carried, previousCarried),
			lostInTotal, carried.keySet()).forEach((type, moved) ->
		{
			if (justRead.contains(type) || Collections.disjoint(type.getItemIds(), carried.keySet()))
			{
				return;
			}
			Map<Integer, Long> filled = new HashMap<>(
				ItemTracker.sum(Arrays.asList(contents.getOrDefault(type, Collections.emptyMap()), moved)));
			// Får det inte plats var det gamla innehållet fel; bara det flyttade är säkert.
			contents.put(type, type.fits(filled, carried.keySet()) ? filled : new HashMap<>(moved));
			log.debug("{} filled with {}", type, moved);
		});
	}

	private void removeIncreases(Map<Integer, Long> increases)
	{
		for (Map.Entry<StorageType, Map<Integer, Long>> entry : contents.entrySet())
		{
			if (entry.getKey() == StorageType.COAL_BAG && coalExact)
			{
				continue;
			}
			Map<Integer, Long> stored = entry.getValue();
			increases.forEach((id, increase) ->
			{
				Long quantity = stored.get(id);
				if (quantity == null)
				{
					return;
				}
				if (quantity > increase)
				{
					stored.put(id, quantity - increase);
				}
				else
				{
					stored.remove(id);
				}
			});
		}
	}

	/**
	 * @return true om innehållet ändrats sedan förra anropet
	 */
	boolean takeChanged()
	{
		boolean result = changed;
		changed = false;
		return result;
	}

	private void set(StorageType type, @Nullable Map<Integer, Long> found, String text)
	{
		if (found == null)
		{
			log.debug("Could not read {}: {}", type, text);
			forget(type);
			return;
		}
		log.debug("{} contains {}", type, found);
		answered(type);
		justRead.add(type);
		contents.put(type, new HashMap<>(found));
		changed = true;
	}

	void onDeath()
	{
		fills.onItemsMayLeave();
		forgetAll();
	}

	private void forgetAll()
	{
		for (StorageType type : StorageType.values())
		{
			forget(type);
		}
	}

	private void answered(StorageType type)
	{
		if (checked == type)
		{
			checked = null;
		}
	}

	private void forget(StorageType type)
	{
		answered(type);
		if (type == StorageType.HERB_SACK)
		{
			herbs = null;
		}
		if (contents.remove(type) != null)
		{
			changed = true;
		}
	}
}
