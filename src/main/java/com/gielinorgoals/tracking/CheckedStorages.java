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

import java.util.*;
import java.util.function.IntFunction;
import java.util.regex.*;
import javax.annotation.Nullable;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Skill;
import net.runelite.api.gameval.*;
import net.runelite.client.util.Text;

/**
 * Innehållet i fish barrel, log basket, coal bag, herb sack och gem-förvaringarna (D22, D50), läst ur spelets svar på
 * "Check". Det spelaren själv flyttar dit från inventory läggs till ({@link StorageFills}), liksom det en
 * öppen förvaring samlar medan innehållet är känt (D44). Innehållet sparas aldrig.
 * <p>
 * Är innehållet osäkert räknas det inte: hellre för lågt än för högt, eftersom klara mål inte öppnas
 * igen (D14). Därför glöms det vid alla menyval som kan ta ut något, vid XP i skills som förbrukar ur
 * förvaringen, vid död och när förvaringen inte längre bärs. Som skyddsnät minskar innehållet lika
 * mycket som samma föremål ökar i banken, seed vault eller lastrummet, eller i inventory strax efter ett
 * klick som kan flytta föremål ({@link #addTo}). Vanlig insamling till inventory räknas direkt. Klienttråden.
 */
@Slf4j
class CheckedStorages {
	// Menyval på själva förvaringen som aldrig tar ut något. Allt annat glömmer innehållet.
	private static final Set<String> SAFE_OPTIONS = Set.of("check", "open", "close", "fill", "use", "examine",
		"wear", "wield", "equip", "remove", "cancel", "view");

	// Forestry basket saknar Check. Undervalen Fill › Log basket och View › Empty basket kommer som menyval med
	// undervalets text och tomt target (D46).
	private static final Set<Integer> FORESTRY_BASKET_IDS = Set.of(ItemID.FORESTRY_BASKET_CLOSED,
		ItemID.FORESTRY_BASKET_OPEN);
	private static final String FORESTRY_FILL = "log basket";
	private static final String FORESTRY_EMPTY = "empty basket";

	private static final String NAMES =
		"(barrel|basket|coal bag|gem (?:bag|pouch|satchel|tote|sack)|(?:silk-?lined )?herb sack)";
	private static final Pattern EMPTY = Pattern.compile("^(?:The|Your) " + NAMES + " is (?:\\w+ )?empty\\b.*");
	private static final Pattern EMPTIED = Pattern.compile(
		"^You empty (?:the|your) (?:fish |log )?" + NAMES + "\\b.*");
	private static final String ALL_EMPTIED = "You empty all of your containers";
	// Hela svaret när allt hamnat i banken; bara det räknas som en inlämning i en deposit box (D55).
	private static final String ALL_EMPTIED_TO_BANK = ALL_EMPTIED + " into the bank.";
	// Svaret på ett andra klick på samma knapp.
	private static final String ALREADY_EMPTY = "Your containers are already empty.";
	private static final String EMPTY_CONTAINERS = "empty containers";
	private static final Pattern LIST = Pattern.compile("^(?:The|Your) (barrel|basket) contains:? (.*)$");
	private static final Pattern COAL = Pattern.compile(
		"^The coal bag (?:still |now )?contains (one|\\d+) pieces? of coal\\b.*");
	private static final Pattern HERB_HEADER = Pattern.compile(
		"^You look in your (?:open )?(?:silk-?lined )?herb sack and see:(.*)$", Pattern.CASE_INSENSITIVE);
	// En rad i svaret på Check för gem-förvaringarna, t.ex. "Opal: 1 / Jade: 0 / Red topaz: 3". Hela raden måste
	// bestå av sådana par (D50).
	private static final Pattern GEM = Pattern.compile("([A-Za-z][A-Za-z ]*): ?(\\d{1,6})");
	private static final Pattern GEM_ROW = Pattern.compile("^" + GEM + "(?:\\W+" + GEM + ")*\\W*$");
	private static final Map<String, Integer> GEM_NAMES = Map.of(
		"opal", ItemID.UNCUT_OPAL, "jade", ItemID.UNCUT_JADE, "red topaz", ItemID.UNCUT_RED_TOPAZ,
		"topaz", ItemID.UNCUT_RED_TOPAZ, "sapphire", ItemID.UNCUT_SAPPHIRE, "emerald", ItemID.UNCUT_EMERALD,
		"ruby", ItemID.UNCUT_RUBY, "diamond", ItemID.UNCUT_DIAMOND, "dragonstone", ItemID.UNCUT_DRAGONSTONE);
	private static final Set<StorageType> GEM_STORAGES = EnumSet.of(StorageType.GEM_BAG, StorageType.GEM_POUCH,
		StorageType.GEM_SACK);
	// "28 x Raw shark", med eventuellt skiljetecken efter.
	private static final Pattern ENTRY = Pattern.compile("(\\d{1,6}) ?x ([A-Za-z' -]+?)(?: and|[,.])?");
	private static final String ENTRY_START = "(?=\\b\\d+ ?x )";
	// Så länge efter ett klick på Check som svaret väntas, i ticks.
	private static final int CHECK_TICKS = 5;
	// Så länge efter Empty containers i en deposit box som svaret väntas, i ticks (D55).
	private static final int DEPOSIT_TICKS = 5;
	// Så länge efter ett okänt klick som en ökning i inventory kan komma från en förvaring, i ticks (D44).
	private static final int UNKNOWN_CLICK_TICKS = 3;

	// Fångstmeddelanden när en öppen förvaring samlar (D44). Grupp 1 är föremålets namn. Texterna kommer från
	// OSRS Wiki och ska bekräftas i spelet; okända texter loggas med log.debug (TESTGUIDE §19).
	private static final Pattern LOGS_GATHERED = Pattern.compile("^You get some ([A-Za-z' -]+?)\\.?$");
	private static final Pattern FISH_GATHERED = Pattern.compile("^You catch (?:a|an|some) ([A-Za-z' -]+?)[.!]?$");
	private static final Pattern COAL_GATHERED = Pattern.compile("^You manage to mine some (coal)\\.?$");
	private static final Pattern GEM_GATHERED = Pattern.compile("^You just found (?:a|an) ([A-Za-z ]+?)!?$");
	// Gem rocks: "You just mined a piece of Jade!" (D50). Används inte för gem bagen, som räknas som tidigare.
	private static final Pattern GEM_MINED = Pattern.compile(
		"^You just (?:found|mined) (?:a|an) (?:piece of )?([A-Za-z ]+?)!?$");
	private static final Map<StorageType, Pattern> GATHERED = Map.of(
		StorageType.LOG_BASKET, LOGS_GATHERED,
		StorageType.FISH_BARREL, FISH_GATHERED,
		StorageType.COAL_BAG, COAL_GATHERED,
		StorageType.GEM_BAG, GEM_GATHERED,
		StorageType.GEM_POUCH, GEM_MINED,
		StorageType.GEM_SACK, GEM_MINED);
	// Högst så många meddelanden per tick sparas för felsökningen.
	private static final int MAX_LOGGED_MESSAGES = 20;

	private final IntFunction<String> itemName;
	private final StorageFills fills = new StorageFills();
	private final Map<StorageType, Map<Integer, Long>> contents = new EnumMap<>(StorageType.class);
	private final Map<Skill, Integer> lastXp = new EnumMap<>(Skill.class);
	// Om en forestry basket bars eller låg i inventory vid förra ticket.
	private boolean forestryCarried;
	// Id på allt i inventory och utrustning vid förra ticket.
	private Set<Integer> lastCarried = Collections.emptySet();
	// Ticks kvar då "You empty your basket." gör korgen känd som tom, efter View › Empty basket (D46).
	private int forestryEmptyTicks;

	// Herb sackens svar kommer som en rad per ört i samma tick; null = ingen läsning pågår.
	@Nullable
	private Map<Integer, Long> herbs;
	private boolean herbsValid;
	// Förvaringen vars svar på Check väntas, och hur länge till. Uteblir ett begripligt svar glöms innehållet.
	@Nullable
	private StorageType checked;
	private int checkTicksLeft;
	// Det som hittills lästs av svaret på Check för en gem-förvaring; kan komma som flera rader.
	private final Map<Integer, Long> gems = new HashMap<>();
	// Den gem-förvaring spelaren senast kontrollerade eller tömde. Spelet skriver "gem bag" för alla (D50).
	@Nullable
	private StorageType lastGemStorage;
	// Coal bagen svarar på Empty med vad som är kvar; det antalet är redan minskat.
	private boolean coalEmptied;
	private boolean coalExact;
	private boolean changed;
	// Ticks kvar då svaret på Empty containers i en deposit box väntas; 0 = inget väntas (D55).
	private int depositTicks;
	// Innehållet i förvaringarna när svaret bekräftade tömningen, tills ticket är slut; null = inget bekräftat.
	@Nullable
	private Map<StorageType, Map<Integer, Long>> deposited;

	// Föremålen utanför förvaringarna vid förra summeringen, utan och med lastrummet; null = ingen än.
	@Nullable
	private Map<Integer, Long> previousWithoutCargo;
	private Map<Integer, Long> previousElsewhere = Collections.emptyMap();
	private boolean previousCargoReadable;
	private Map<Integer, Long> previousCarried = Collections.emptyMap();
	// Förvaringar vars innehåll lästs sedan förra summeringen. Svaret kan redan innehålla det som fylldes på.
	private final Set<StorageType> justRead = EnumSet.noneOf(StorageType.class);
	// Ticks kvar då en ökning i inventory kan komma från en förvaring, efter ett okänt klick. Räknas ner vid
	// varje tick, även när ingen summering görs; unknownClickWindow säger om det här ticket omfattas.
	private int unknownClickTicks;
	private boolean unknownClickWindow;

	// Fångster, XP och meddelanden som kommit sedan förra ticket; flyttas till tick-fälten vid varje tick, så
	// att inget hänger kvar till ett senare tick om summeringen uteblir.
	private List<Gathered> gatheredNow = new ArrayList<>();
	private Set<Skill> xpNow = EnumSet.noneOf(Skill.class);
	private List<String> messagesNow = new ArrayList<>();
	private List<Gathered> tickGathered = Collections.emptyList();
	private Set<Skill> tickXp = Collections.emptySet();
	private List<String> tickMessages = Collections.emptyList();
	// Fångster som godkändes vid förra summeringen och räknas om föremålet inte heller dyker upp någon annanstans
	// vid nästa. toConfirm är de som prövas vid det här tickets summering.
	private List<Gathered> pendingGathered = new ArrayList<>();
	private List<Gathered> toConfirm = Collections.emptyList();

	@Value
	private static class Gathered {
		StorageType type;
		int itemId;
		String text;
	}

	/**
	 * @param itemName föremålets namn i spelet för ett item-id
	 */
	CheckedStorages(IntFunction<String> itemName) {
		this.itemName = itemName;
	}

	void reset() {
		cancelDeposit();
		forgetAll();
		lastXp.clear();
		previousWithoutCargo = null;
		checked = null;
		checkTicksLeft = 0;
		lastGemStorage = null;
		coalEmptied = false;
		coalExact = false;
		forestryCarried = false;
		lastCarried = Collections.emptySet();
		forestryEmptyTicks = 0;
		fills.reset();
		justRead.clear();
		unknownClickTicks = 0;
		unknownClickWindow = false;
		gatheredNow.clear();
		xpNow.clear();
		messagesNow.clear();
		tickGathered = Collections.emptyList();
		tickXp = Collections.emptySet();
		tickMessages = Collections.emptyList();
		pendingGathered.clear();
		toConfirm = Collections.emptyList();
	}

	/**
	 * @return true om något innehåll glömdes, så att ett svar som ännu inte lästs inte heller gäller
	 */
	boolean onMenuOptionClicked(String option, String target, int itemId, int componentId) {
		String action = Text.removeTags(option).toLowerCase(Locale.ROOT);
		String cleanTarget = Text.removeTags(target);
		if (action.equals(EMPTY_CONTAINERS) && componentId >>> 16 == InterfaceID.BANK_DEPOSITBOX) {
			// Innehållet räknas kvar tills svaret kommer: det ligger i förvaringen eller i banken (D55).
			fills.onOtherDialogEnded();
			fills.onItemsMayLeave();
			unknownClickTicks = UNKNOWN_CLICK_TICKS;
			depositTicks = DEPOSIT_TICKS;
			return true;
		}
		cancelDeposit();
		if (cleanTarget.isEmpty() && (forestryCarried || FORESTRY_BASKET_IDS.contains(itemId))) {
			// Visar undervalens värden i spelet, så att igenkänningen kan skärpas (TESTGUIDE §20).
			log.debug("Click without target while a forestry basket is carried: option={}, itemId={}, param1={}",
				action, itemId, componentId);
		}

		StorageType filled = filledBy(option, target, itemId);
		if (filled != null) {
			fills.onFillClicked(filled);
			return false;
		}
		if (componentId == InterfaceID.Chatmenu.OPTIONS) {
			if (fills.onDialogOption()) {
				// Valet i dialogen som Fill öppnade flyttar föremålen. Ökningar i inventory dras ändå av, som
				// efter andra Continue-klick (D44).
				unknownClickTicks = UNKNOWN_CLICK_TICKS;
				return false;
			}
		} else {
			fills.onOtherDialogEnded();
		}

		if (isForestrySubmenu(action, cleanTarget, itemId, FORESTRY_EMPTY)) {
			// Stockarna hamnar i inventory. Korgen blir känd som tom först när svaret kommer.
			fills.onItemsMayLeave();
			unknownClickTicks = UNKNOWN_CLICK_TICKS;
			forget(StorageType.LOG_BASKET);
			forestryEmptyTicks = CHECK_TICKS;
			return true;
		}

		int arrow = cleanTarget.indexOf("->");
		if (arrow >= 0) {
			// Används förvaringen på något annat än dess innehåll kan den tömmas.
			fills.onItemsMayLeave();
			unknownClickTicks = UNKNOWN_CLICK_TICKS;
			StorageType source = StorageType.ofItemName(cleanTarget.substring(0, arrow));
			if (source != null) {
				rememberGemStorage(source);
				forget(source);
			}
			return source != null;
		}

		StorageType type = StorageType.ofItemId(itemId);
		if (type == null) {
			type = StorageType.ofItemName(cleanTarget);
		}
		if (type == null) {
			if (!emptiesAll(action, componentId)) {
				boolean selectsItem = action.equals("use");
				fills.onOtherClick(action, selectsItem);
				if (StorageFills.mayMoveItems(action, selectsItem)) {
					unknownClickTicks = UNKNOWN_CLICK_TICKS;
				}
				return false;
			}
			fills.onItemsMayLeave();
			unknownClickTicks = UNKNOWN_CLICK_TICKS;
			forgetAll();
			return true;
		}

		if (action.equals("check")) {
			checked = type;
			checkTicksLeft = CHECK_TICKS;
			gems.clear();
			rememberGemStorage(type);
			coalEmptied &= type != StorageType.COAL_BAG;
			return false;
		}
		if (SAFE_OPTIONS.contains(action)) {
			return false;
		}
		if (type == StorageType.COAL_BAG) {
			// Kan ett svar på Check vara på väg går svaren inte att skilja åt.
			coalEmptied = checked != StorageType.COAL_BAG;
		}
		fills.onItemsMayLeave();
		unknownClickTicks = UNKNOWN_CLICK_TICKS;
		rememberGemStorage(type);
		forget(type);
		return true;
	}

	private void rememberGemStorage(StorageType type) {
		if (GEM_STORAGES.contains(type)) {
			lastGemStorage = type;
		}
	}

	/**
	 * @return true om klicket kan flytta föremål från inventory till en av förvaringarna
	 */
	boolean isFilling(String option, String target, int itemId) {
		return filledBy(option, target, itemId) != null;
	}

	@Nullable
	private StorageType filledBy(String option, String target, int itemId) {
		String cleanTarget = Text.removeTags(target);
		int arrow = cleanTarget.indexOf("->");
		if (arrow >= 0) {
			// "Use X -> Y" på två föremål: ordningen spelar ingen roll.
			String used = cleanTarget.substring(0, arrow);
			String usedOn = cleanTarget.substring(arrow + 2);
			StorageType type = StorageType.ofItemName(usedOn);
			if (type != null) {
				return type;
			}
			type = StorageType.ofItemName(used);
			return type != null && findContent(type, usedOn) != null ? type : null;
		}
		String action = Text.removeTags(option).toLowerCase(Locale.ROOT);
		if (isForestrySubmenu(action, cleanTarget, itemId, FORESTRY_FILL)) {
			return StorageType.LOG_BASKET;
		}
		if (!action.startsWith("fill")) {
			return null;
		}
		StorageType type = StorageType.ofItemId(itemId);
		return type != null ? type : StorageType.ofItemName(cleanTarget);
	}

	/**
	 * Ett underval på en forestry basket: undervalets text som option och inget target. Texten "Log basket" är
	 * också förvaringens namn, så det räcker inte med texten; klicket måste gälla en forestry basket eller ske
	 * medan en sådan bärs eller ligger i inventory.
	 */
	private boolean isForestrySubmenu(String action, String cleanTarget, int itemId, String submenu) {
		return action.equals(submenu) && cleanTarget.isEmpty()
			&& (FORESTRY_BASKET_IDS.contains(itemId) || forestryCarried);
	}

	// Bankens och deposit boxens knappar för att tömma alla behållare.
	private static boolean emptiesAll(String action, int componentId) {
		if (componentId == InterfaceID.Bankmain.DEPOSITCONTAINERS) {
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
	void onMessage(String message) {
		String text = Text.removeTags(message.replace("<br>", " ")).replaceAll("\\s+", " ").trim();
		if (messagesNow.size() < MAX_LOGGED_MESSAGES) {
			messagesNow.add(text);
		}
		if (depositTicks > 0) {
			if (deposited == null && text.equals(ALL_EMPTIED_TO_BANK)) {
				// Kartorna byts ut mot nya när förvaringarna sätts till tomma nedan, så de ändras inte.
				deposited = new EnumMap<>(contents);
			} else if (deposited == null || !text.equals(ALREADY_EMPTY)) {
				// Kan betyda att något blev kvar, t.ex. för att banken är full.
				log.debug("Message while emptying into a deposit box: {}", message);
				cancelDeposit();
			}
		}

		Matcher empty = EMPTY.matcher(text);
		Matcher emptied = EMPTIED.matcher(text);
		Matcher list = LIST.matcher(text);
		Matcher coal = COAL.matcher(text);
		Matcher herbHeader = HERB_HEADER.matcher(text);
		if (empty.matches()) {
			// Känt tomt, så att det som samlas sedan räknas och Check inte efterfrågas (D44).
			set(ofMessageName(empty.group(1)), Collections.emptyMap(), text);
		} else if (emptied.matches()) {
			StorageType type = ofMessageName(emptied.group(1));
			if (type == StorageType.LOG_BASKET && forestryEmptyTicks > 0) {
				// Svaret på View › Empty basket: forestry basket har inget Check, så det här är sättet att göra
				// innehållet känt (D46). Stockarna som tömdes ut ligger redan i inventory.
				forestryEmptyTicks = 0;
				set(type, Collections.emptyMap(), text);
			} else {
				forget(type);
			}
		} else if (text.startsWith(ALL_EMPTIED)) {
			// Bankens Empty containers: det som bärs eller ligger i inventory är tomt (D46). Blir något kvar,
			// t.ex. vid full bank, räknas det för lågt, aldrig för högt.
			for (StorageType type : StorageType.values()) {
				if (Collections.disjoint(type.getItemIds(), lastCarried)) {
					forget(type);
				} else {
					set(type, Collections.emptyMap(), text);
				}
			}
		} else if (list.matches()) {
			StorageType type = ofMessageName(list.group(1));
			set(type, parseList(type, list.group(2)), text);
		} else if (coal.matches()) {
			long amount = coal.group(1).equals("one") ? 1 : Long.parseLong(coal.group(1));
			set(StorageType.COAL_BAG, Map.of(ItemID.COAL, amount), text);
			coalExact = coalEmptied;
		} else if (checked != null && addGems(checked, text)) {
			// Raden nämner inte vilken förvaring den gäller, så den används bara efter Check på en gem-förvaring.
			return;
		} else if (herbHeader.matches()) {
			herbs = new HashMap<>();
			herbsValid = true;
			addHerbs(herbHeader.group(1).trim());
		} else if (herbs != null && text.matches("\\d+ ?x .*")) {
			addHerbs(text);
		} else if (onGathered(text)) {
			return;
		} else if (checked != null) {
			// Alla okända meddelanden medan svaret väntas, oformaterade, så att den riktiga texten kan läsas (D50).
			log.debug("Unknown answer to Check on {}: {}", checked, message);
		}
	}

	/**
	 * Läser en rad av svaret på Check för en gem-förvaring. Innehållet blir känt först när alla sorter som
	 * förvaringen rymmer har kommit, i en eller flera rader och i valfri ordning (D50).
	 *
	 * @return true om raden hörde till svaret
	 */
	private boolean addGems(StorageType type, String text) {
		Map<Integer, Long> row = parseGems(type, text);
		if (row == null) {
			return false;
		}
		if (!Collections.disjoint(gems.keySet(), row.keySet())) {
			// Samma sort två gånger: raderna kan höra till olika svar.
			set(type, null, text);
			return true;
		}
		gems.putAll(row);
		if (gems.keySet().equals(type.getContentIds())) {
			set(type, type.fits(gems, lastCarried) ? gems : null, text);
		} else {
			log.debug("Part of the answer to Check on {}: {}", type, text);
		}
		return true;
	}

	/**
	 * @return null om raden innehåller något annat än antal av det förvaringen rymmer
	 */
	@Nullable
	private static Map<Integer, Long> parseGems(StorageType type, String text) {
		if (!GEM_ROW.matcher(text).matches()) {
			return null;
		}
		Map<Integer, Long> row = new HashMap<>();
		Matcher gem = GEM.matcher(text);
		while (gem.find()) {
			String name = gem.group(1).toLowerCase(Locale.ROOT).replaceFirst("^uncut ", "")
				.replaceFirst("ies$", "y").replaceFirst("(?<=z)es$|s$", "");
			Integer itemId = GEM_NAMES.get(name);
			if (itemId == null || !type.getContentIds().contains(itemId)
				|| row.put(itemId, Long.parseLong(gem.group(2))) != null) {
				return null;
			}
		}
		return row;
	}

	/**
	 * Ett fångstmeddelande som kan betyda att en öppen förvaring samlat ett föremål. Räknas först vid summeringen,
	 * och bara i en förvaring: den öppna som kan innehålla föremålet (D50).
	 *
	 * @return true om meddelandet var ett fångstmeddelande
	 */
	private boolean onGathered(String text) {
		StorageType matched = null;
		Gathered gathered = null;
		for (StorageType type : StorageType.values()) {
			Matcher matcher = GATHERED.containsKey(type) ? GATHERED.get(type).matcher(text) : null;
			if (matcher == null || !matcher.matches()) {
				continue;
			}
			matched = type;
			Integer itemId = findContent(type, matcher.group(1));
			if (itemId != null && (gathered == null
				|| !isOpen(gathered.getType(), lastCarried) && isOpen(type, lastCarried))) {
				gathered = new Gathered(type, itemId, text);
			}
		}
		if (gathered != null) {
			gatheredNow.add(gathered);
		} else if (matched != null) {
			log.debug("Unknown item in gathering message for {}: {}", matched, text);
		}
		return matched != null;
	}

	private void addHerbs(String text) {
		if (text.isEmpty()) {
			return;
		}
		Map<Integer, Long> found = parseList(StorageType.HERB_SACK, text);
		if (found == null) {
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
	private Map<Integer, Long> parseList(StorageType type, String list) {
		Map<Integer, Long> found = new HashMap<>();
		for (String part : list.split(ENTRY_START)) {
			if (part.isBlank()) {
				continue;
			}
			Matcher entry = ENTRY.matcher(part.trim());
			Integer itemId = entry.matches() ? findContent(type, entry.group(2)) : null;
			if (itemId == null) {
				return null;
			}
			found.merge(itemId, Long.parseLong(entry.group(1)), Long::sum);
		}
		return found.isEmpty() ? null : found;
	}

	@Nullable
	private Integer findContent(StorageType type, String name) {
		String wanted = normalize(name);
		for (int itemId : type.getContentIds()) {
			if (normalize(itemName.apply(itemId)).equals(wanted)) {
				return itemId;
			}
		}
		return null;
	}

	// Spelets listor och meddelanden kan sakna "raw" och "uncut" och blanda singular och plural.
	private static String normalize(String name) {
		return name.toLowerCase(Locale.ROOT).trim().replaceFirst("^(?:raw|uncut) ", "").replaceFirst("s$", "");
	}

	private StorageType ofMessageName(String messageName) {
		switch (messageName) {
			case "barrel":
				return StorageType.FISH_BARREL;
			case "basket":
				return StorageType.LOG_BASKET;
			case "gem bag":
				return lastGemStorage == null ? StorageType.GEM_BAG : lastGemStorage;
			default:
				return StorageType.ofItemName(messageName);
		}
	}

	/**
	 * XP i en skill som kan ha förbrukat innehållet. Även ett första värde glömmer: vid inloggning finns
	 * inget att glömma, och slås pluginet på mitt i spelet är det första värdet en riktig ökning.
	 */
	void onXp(Skill skill, int xp) {
		Integer before = lastXp.put(skill, xp);
		if (before != null && xp <= before) {
			return;
		}
		if (before != null) {
			xpNow.add(skill);
		}
		fills.onXpGained(skill);
		for (StorageType type : StorageType.values()) {
			if (type.getConsumingSkills().contains(skill)) {
				// Det som tömts kan ha varit mindre än det kända innehållet.
				cancelDeposit();
				forget(type);
			}
		}
	}

	/**
	 * @return true om svaret på Empty containers i en deposit box väntas
	 */
	boolean isDepositing() {
		return depositTicks > 0;
	}

	/**
	 * Vid varje tick, när alla meddelanden är lästa och före {@link #onGameTick}.
	 *
	 * @param inventory id på allt i inventory. Att knappen i en deposit box även tömmer det som bärs i utrustningen
	 *     är inte bekräftat; vore det fel skulle nästa Check räkna samma föremål igen.
	 * @return innehållet som Empty containers i en deposit box flyttat till banken; null om inget bekräftats
	 */
	@Nullable
	Map<Integer, Long> takeDeposited(Set<Integer> inventory) {
		if (deposited == null) {
			return null;
		}
		deposited.keySet().removeIf(type -> Collections.disjoint(type.getItemIds(), inventory));
		Map<Integer, Long> result = ItemTracker.sum(deposited.values());
		result.values().removeIf(quantity -> quantity == 0);
		deposited = null;
		depositTicks = 0;
		return result;
	}

	/**
	 * Något annat hände innan tömningen i en deposit box var klar: innehållet är okänt och inget läggs i banken.
	 */
	void cancelDeposit() {
		if (depositTicks == 0) {
			return;
		}
		log.debug("Emptying into a deposit box was not confirmed");
		depositTicks = 0;
		deposited = null;
		forgetAll();
	}

	/**
	 * Vid varje tick, före {@link #addTo}.
	 *
	 * @param carried id på allt i inventory och utrustning
	 */
	void onGameTick(Set<Integer> carried) {
		if (depositTicks == 1) {
			cancelDeposit();
		}
		depositTicks = Math.max(0, depositTicks - 1);
		fills.onGameTick();
		forestryCarried = !Collections.disjoint(FORESTRY_BASKET_IDS, carried);
		int gemPouch = StorageType.gemPouchCapacity(lastCarried);
		if (gemPouch > 0 && gemPouch != StorageType.gemPouchCapacity(carried)) {
			// Uppgraderad eller utbytt: vad som följde med är okänt (D50).
			forget(StorageType.GEM_POUCH);
		}
		lastCarried = Set.copyOf(carried);
		forestryEmptyTicks = Math.max(0, forestryEmptyTicks - 1);
		unknownClickWindow = unknownClickTicks > 0;
		unknownClickTicks = Math.max(0, unknownClickTicks - 1);
		tickGathered = gatheredNow;
		tickXp = xpNow;
		tickMessages = messagesNow;
		gatheredNow = new ArrayList<>();
		xpNow = EnumSet.noneOf(Skill.class);
		messagesNow = new ArrayList<>();
		toConfirm = pendingGathered;
		pendingGathered = new ArrayList<>();
		// Summera även när inget annat ändrats, så att fångster prövas och räknas.
		boolean gatheringXp = Arrays.stream(StorageType.values())
			.anyMatch(type -> type.getGatheringSkill() != null && tickXp.contains(type.getGatheringSkill()));
		if (!tickGathered.isEmpty() || !toConfirm.isEmpty() || gatheringXp) {
			changed = true;
		}
		if (herbs != null) {
			Map<Integer, Long> found = herbs;
			herbs = null;
			set(StorageType.HERB_SACK, herbsValid && !found.isEmpty() ? found : null, "herb sack list");
		}
		if (checked != null && --checkTicksLeft <= 0) {
			log.debug("No known answer to Check on {}", checked);
			forget(checked);
		}
		for (StorageType type : StorageType.values()) {
			if (contents.containsKey(type) && Collections.disjoint(type.getItemIds(), carried)) {
				forget(type);
			}
		}
	}

	/**
	 * Summerar allt, med skyddsnätet: föremål som dykt upp i bank, seed vault eller lastrum sedan förra
	 * summeringen kan komma från en förvaring och räknas inte längre där. Detsamma gäller inventory och
	 * utrustning strax efter ett klick som kan flytta föremål; annars är en ökning där vanlig insamling (D44).
	 * Det spelaren fyllt på från inventory förs över till förvaringen, och det en öppen förvaring samlat läggs till.
	 *
	 * @param carried inventory och utrustning
	 * @param withoutCargo alla föremål utanför förvaringarna och lastrummet
	 * @param cargoReadable om lastrummet räknas nu (ombord)
	 */
	Map<Integer, Long> addTo(Map<Integer, Long> carried, Map<Integer, Long> withoutCargo,
		Map<Integer, Long> cargo, boolean cargoReadable) {
		Map<Integer, Long> elsewhere = ItemTracker.sum(Arrays.asList(withoutCargo, cargo));
		Map<Integer, Long> increases = Collections.emptyMap();
		if (previousWithoutCargo != null) {
			// Att lastrummet börjar räknas är ingen flytt; jämför då utan det.
			boolean sameCargo = previousCargoReadable == cargoReadable;
			Map<Integer, Long> before = sameCargo ? previousElsewhere : previousWithoutCargo;
			Map<Integer, Long> now = sameCargo ? elsewhere : withoutCargo;
			increases = ItemTracker.excess(now, before);
			removeIncreases(unknownClickWindow ? increases : outsideCarried(increases, now, before, carried));
			addFilled(carried, ItemTracker.excess(before, now));
		}
		addGathered(carried.keySet(), increases);
		justRead.clear();
		previousCarried = carried;
		coalExact = false;
		previousWithoutCargo = withoutCargo;
		previousElsewhere = elsewhere;
		previousCargoReadable = cargoReadable;
		return ItemTracker.sum(Arrays.asList(elsewhere, ItemTracker.sum(contents.values())));
	}

	private void addFilled(Map<Integer, Long> carried, Map<Integer, Long> lostInTotal) {
		fills.takeMoved(ItemTracker.excess(previousCarried, carried), ItemTracker.excess(carried, previousCarried),
			lostInTotal, carried.keySet()).forEach((type, moved) -> {
			if (justRead.contains(type) || Collections.disjoint(type.getItemIds(), carried.keySet())) {
				return;
			}
			Map<Integer, Long> filled = new HashMap<>(
				ItemTracker.sum(Arrays.asList(contents.getOrDefault(type, Collections.emptyMap()), moved)));
			// Får det inte plats var det gamla innehållet fel; bara det flyttade är säkert.
			contents.put(type, type.fits(filled, carried.keySet()) ? filled : new HashMap<>(moved));
			log.debug("{} filled with {}", type, moved);
		});
	}

	/**
	 * @return den del av ökningarna som hamnat utanför inventory och utrustning, t.ex. i banken när den öppnas
	 *     efter en tömning vi inte sett. Insättningar och uttag ändrar inte summan och ger ingen ökning.
	 */
	private Map<Integer, Long> outsideCarried(Map<Integer, Long> increases, Map<Integer, Long> now,
		Map<Integer, Long> before, Map<Integer, Long> carried) {
		Map<Integer, Long> grown = ItemTracker.excess(ItemTracker.excess(now, carried),
			ItemTracker.excess(before, previousCarried));
		Map<Integer, Long> result = new HashMap<>();
		increases.forEach((id, increase) -> {
			Long outside = grown.get(id);
			if (outside != null) {
				result.put(id, Math.min(increase, outside));
			}
		});
		return result;
	}

	/**
	 * Räknar det en öppen förvaring samlat (D44): ett fångstmeddelande som nämner föremålet, XP i
	 * insamlingsskillen samma tick, förvaringen öppen och buren, känt innehåll, plats kvar, och föremålet har
	 * inte ökat någon annanstans varken samma tick eller nästa. Varje meddelande ger högst ett föremål.
	 */
	private void addGathered(Set<Integer> carried, Map<Integer, Long> increases) {
		for (Gathered gathered : toConfirm) {
			String reason = whyNotGathered(gathered, carried, increases);
			if (reason == null) {
				Map<Integer, Long> added = new HashMap<>(contents.get(gathered.getType()));
				added.merge(gathered.getItemId(), 1L, Long::sum);
				if (gathered.getType().fits(added, carried)) {
					contents.put(gathered.getType(), added);
					log.debug("{} gathered: {}", gathered.getType(), gathered.getText());
					continue;
				}
				reason = "does not fit";
			}
			log.debug("Not counted as gathered into {} ({}): {}", gathered.getType(), reason, gathered.getText());
		}
		toConfirm = Collections.emptyList();

		for (Gathered gathered : tickGathered) {
			Skill skill = gathered.getType().getGatheringSkill();
			String reason = tickXp.contains(skill) ? whyNotGathered(gathered, carried, increases) : "no " + skill + " XP";
			if (reason == null) {
				pendingGathered.add(gathered);
			} else {
				log.debug("Not counted as gathered into {} ({}): {}", gathered.getType(), reason, gathered.getText());
			}
		}

		// XP utan känt meddelande: visa ticketets meddelanden, så att mönstren kan rättas (TESTGUIDE §19).
		for (StorageType type : GATHERED.keySet()) {
			if (tickXp.contains(type.getGatheringSkill()) && isOpen(type, carried) && contents.containsKey(type)
				&& tickGathered.stream().noneMatch(gathered -> gathered.getType() == type)) {
				log.debug("{} XP with an open {} but no known gathering message: {}", type.getGatheringSkill(),
					type, tickMessages);
			}
		}
		tickGathered = Collections.emptyList();
		tickXp = Collections.emptySet();
		tickMessages = Collections.emptyList();
	}

	@Nullable
	private String whyNotGathered(Gathered gathered, Set<Integer> carried, Map<Integer, Long> increases) {
		StorageType type = gathered.getType();
		if (!contents.containsKey(type)) {
			return "contents unknown";
		}
		if (!isOpen(type, carried)) {
			return "not open";
		}
		if (justRead.contains(type)) {
			return "just checked";
		}
		if (increases.containsKey(gathered.getItemId())) {
			return "also arrived elsewhere";
		}
		return null;
	}

	private static boolean isOpen(StorageType type, Set<Integer> carried) {
		return !Collections.disjoint(type.getOpenIds(), carried);
	}

	/**
	 * @return förvaringarna vars innehåll är känt, även som tomt
	 */
	Set<StorageType> knownStorages() {
		return contents.isEmpty() ? EnumSet.noneOf(StorageType.class) : EnumSet.copyOf(contents.keySet());
	}

	/**
	 * @return förvaringarna som bärs eller ligger i inventory i en variant utan Check, så att tipset om Check
	 *     ska säga hur innehållet blir känt i stället (D46)
	 */
	Set<StorageType> storagesWithoutCheck() {
		return forestryCarried ? EnumSet.of(StorageType.LOG_BASKET) : EnumSet.noneOf(StorageType.class);
	}

	private void removeIncreases(Map<Integer, Long> increases) {
		for (Map.Entry<StorageType, Map<Integer, Long>> entry : contents.entrySet()) {
			if (entry.getKey() == StorageType.COAL_BAG && coalExact) {
				continue;
			}
			Map<Integer, Long> stored = entry.getValue();
			increases.forEach((id, increase) -> {
				Long quantity = stored.get(id);
				if (quantity == null) {
					return;
				}
				if (quantity > increase) {
					stored.put(id, quantity - increase);
				} else {
					stored.remove(id);
				}
			});
		}
	}

	/**
	 * @return true om innehållet ändrats sedan förra anropet
	 */
	boolean takeChanged() {
		boolean result = changed;
		changed = false;
		return result;
	}

	private void set(StorageType type, @Nullable Map<Integer, Long> found, String text) {
		if (found == null) {
			log.debug("Could not read {}: {}", type, text);
			forget(type);
			return;
		}
		log.debug("{} contains {}", type, found);
		answered(type);
		if (type == StorageType.HERB_SACK) {
			// "The herb sack is empty." kan komma efter rubriken, som då inte följs av några örter.
			herbs = null;
		}
		justRead.add(type);
		contents.put(type, new HashMap<>(found));
		changed = true;
	}

	void onDeath() {
		cancelDeposit();
		fills.onItemsMayLeave();
		forgetAll();
	}

	private void forgetAll() {
		for (StorageType type : StorageType.values()) {
			forget(type);
		}
	}

	private void answered(StorageType type) {
		if (checked == type) {
			checked = null;
		}
	}

	private void forget(StorageType type) {
		answered(type);
		if (type == StorageType.HERB_SACK) {
			herbs = null;
		}
		pendingGathered.removeIf(gathered -> gathered.getType() == type);
		if (contents.remove(type) != null) {
			changed = true;
		}
	}
}
