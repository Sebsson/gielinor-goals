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
import javax.annotation.Nullable;
import lombok.*;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;

/**
 * Förvaringar vars innehåll varken finns i en container eller i varbits. Det enda säkra sättet att
 * veta vad de innehåller är spelarens egen "Check", se {@link CheckedStorages}.
 */
@RequiredArgsConstructor
public enum StorageType {
	FISH_BARREL("fish barrel", 28, 28, List.of("fish barrel", "fish sack barrel"),
		Set.of(ItemID.FISH_BARREL_CLOSED, ItemID.FISH_BARREL_OPEN,
			ItemID.FISH_SACK_BARREL_CLOSED, ItemID.FISH_SACK_BARREL_OPEN),
		Set.of(ItemID.RAW_SHRIMP, ItemID.RAW_SARDINE, ItemID.RAW_HERRING, ItemID.RAW_ANCHOVIES,
			ItemID.RAW_MACKEREL, ItemID.RAW_TROUT, ItemID.RAW_COD, ItemID.RAW_PIKE, ItemID.MORT_SLIMEY_EEL,
			ItemID.RAW_SALMON, ItemID.RAW_TUNA, ItemID.HUNTING_RAW_FISH_SPECIAL, ItemID.RAW_CAVE_EEL,
			ItemID.RAW_LOBSTER, ItemID.RAW_BASS, ItemID.BRUT_SPAWNING_TROUT, ItemID.BRUT_SPAWNING_SALMON,
			ItemID.BRUT_STURGEON, ItemID.RAW_SWORDFISH, ItemID.RAW_SWORDTIP_SQUID, ItemID.RAW_JUMBO_SQUID,
			ItemID.RAW_LAVA_EEL, ItemID.RAW_MONKFISH, ItemID.TBWT_RAW_KARAMBWAN, ItemID.RAW_SHARK,
			ItemID.INFERNAL_EEL, ItemID.SNAKEBOSS_EEL, ItemID.RAW_ANGLERFISH, ItemID.RAW_DARK_CRAB,
			ItemID.RAW_SEATURTLE, ItemID.RAW_MANTARAY, ItemID.RAW_GIANT_KRILL, ItemID.RAW_HADDOCK,
			ItemID.RAW_YELLOWFIN, ItemID.RAW_HALIBUT, ItemID.RAW_BLUEFIN, ItemID.RAW_MARLIN, ItemID.RAW_GUPPY,
			ItemID.RAW_CAVEFISH, ItemID.RAW_TETRA, ItemID.RAW_CATFISH, ItemID.RAW_GIANT_CARP,
			ItemID.AERIAL_FISHING_BLUEGILL, ItemID.AERIAL_FISHING_COMMON_TENCH,
			ItemID.AERIAL_FISHING_MOTTLED_EEL, ItemID.AERIAL_FISHING_GREATER_SIREN),
		EnumSet.noneOf(Skill.class),
		Set.of(ItemID.FISH_BARREL_OPEN, ItemID.FISH_SACK_BARREL_OPEN), Skill.FISHING),
	// Eldar, fällor och bikupor kan ta stockar direkt ur korgen.
	LOG_BASKET("log basket", 28, 28, List.of("log basket", "forestry basket"),
		Set.of(ItemID.LOG_BASKET_CLOSED, ItemID.LOG_BASKET_OPEN,
			ItemID.FORESTRY_BASKET_CLOSED, ItemID.FORESTRY_BASKET_OPEN),
		Set.of(ItemID.LOGS, ItemID.ACHEY_TREE_LOGS, ItemID.OAK_LOGS, ItemID.WILLOW_LOGS, ItemID.TEAK_LOGS,
			ItemID.MAPLE_LOGS, ItemID.MAHOGANY_LOGS, ItemID.ARCTIC_PINE_LOG, ItemID.YEW_LOGS, ItemID.MAGIC_LOGS,
			ItemID.REDWOOD_LOGS, ItemID.ROSEWOOD_LOGS, ItemID.IRONWOOD_LOGS, ItemID.CAMPHOR_LOGS,
			ItemID.BLISTERWOOD_LOGS, ItemID.JUNIPER_LOGS, ItemID.HOLLOW_BARK),
		EnumSet.of(Skill.FIREMAKING, Skill.HUNTER, Skill.CONSTRUCTION),
		Set.of(ItemID.LOG_BASKET_OPEN, ItemID.FORESTRY_BASKET_OPEN), Skill.WOODCUTTING),
	// Ugnar och Superheat Item tar kol direkt ur påsen. Rymmer 27, eller 36 med smithing cape.
	COAL_BAG("coal bag", 36, 36, List.of("coal bag"),
		Set.of(ItemID.COAL_BAG, ItemID.COAL_BAG_OPEN),
		Set.of(ItemID.COAL),
		EnumSet.of(Skill.SMITHING),
		Set.of(ItemID.COAL_BAG_OPEN), Skill.MINING),
	GEM_BAG("gem bag or gem sack", 60, 300, List.of("gem bag"),
		Set.of(ItemID.GEM_BAG, ItemID.GEM_BAG_OPEN),
		Set.of(ItemID.UNCUT_SAPPHIRE, ItemID.UNCUT_EMERALD, ItemID.UNCUT_RUBY, ItemID.UNCUT_DIAMOND,
			ItemID.UNCUT_DRAGONSTONE),
		EnumSet.noneOf(Skill.class),
		Set.of(ItemID.GEM_BAG_OPEN), Skill.MINING),
	// Pouch, satchel och tote: man bär bara en av dem, och de skiljer sig bara i hur mycket de rymmer (D50).
	GEM_POUCH("gem pouch, satchel, tote or sack", 20, 60, List.of("gem pouch", "gem satchel", "gem tote"),
		Set.of(ItemID.GEM_POUCH, ItemID.GEM_POUCH_OPEN, ItemID.GEM_SATCHEL, ItemID.GEM_SATCHEL_OPEN,
			ItemID.GEM_TOTE, ItemID.GEM_TOTE_OPEN),
		Set.of(ItemID.UNCUT_OPAL, ItemID.UNCUT_JADE, ItemID.UNCUT_RED_TOPAZ),
		EnumSet.noneOf(Skill.class),
		Set.of(ItemID.GEM_POUCH_OPEN, ItemID.GEM_SATCHEL_OPEN, ItemID.GEM_TOTE_OPEN), Skill.MINING),
	// Görs av gem bag och gem tote, och ersätter dem.
	GEM_SACK("gem sack", 60, 480, List.of("gem sack"),
		Set.of(ItemID.GEM_SACK, ItemID.GEM_SACK_OPEN),
		Set.of(ItemID.UNCUT_OPAL, ItemID.UNCUT_JADE, ItemID.UNCUT_RED_TOPAZ, ItemID.UNCUT_SAPPHIRE,
			ItemID.UNCUT_EMERALD, ItemID.UNCUT_RUBY, ItemID.UNCUT_DIAMOND, ItemID.UNCUT_DRAGONSTONE),
		EnumSet.noneOf(Skill.class),
		Set.of(ItemID.GEM_SACK_OPEN), Skill.MINING),
	HERB_SACK("herb sack", 30, 450, List.of("herb sack"),
		Set.of(ItemID.SLAYER_HERB_SACK, ItemID.SLAYER_HERB_SACK_OPEN,
			ItemID.SLAYER_HERB_SACK_SILK, ItemID.SLAYER_HERB_SACK_SILK_OPEN),
		Set.of(ItemID.UNIDENTIFIED_GUAM, ItemID.UNIDENTIFIED_MARENTILL, ItemID.UNIDENTIFIED_TARROMIN,
			ItemID.UNIDENTIFIED_HARRALANDER, ItemID.UNIDENTIFIED_RANARR, ItemID.UNIDENTIFIED_TOADFLAX,
			ItemID.UNIDENTIFIED_IRIT, ItemID.UNIDENTIFIED_AVANTOE, ItemID.UNIDENTIFIED_KWUARM,
			ItemID.UNIDENTIFIED_HUASCA, ItemID.UNIDENTIFIED_SNAPDRAGON, ItemID.UNIDENTIFIED_CADANTINE,
			ItemID.UNIDENTIFIED_LANTADYME, ItemID.UNIDENTIFIED_DWARF_WEED, ItemID.UNIDENTIFIED_TORSTOL),
		// Upplockade örter i en öppen säck ger ingen känd signal, så de räknas inte (D44).
		EnumSet.noneOf(Skill.class), Set.of(), null);

	private static final int SILKLINED_PER_HERB = 100;

	// Namnet i tipset om Check.
	@Getter
	private final String label;
	private final int maxPerItem;
	private final int maxTotal;
	// Delar av föremålsnamnen, för menyval där item-id saknas (t.ex. burna föremål).
	private final List<String> itemNames;
	@Getter
	private final Set<Integer> itemIds;
	@Getter
	private final Set<Integer> contentIds;
	// XP i de här skillsen kan betyda att innehåll förbrukats direkt ur förvaringen.
	@Getter
	private final Set<Skill> consumingSkills;
	// Öppna varianter, som själva samlar det som fångas, huggs eller bryts (D44).
	@Getter
	private final Set<Integer> openIds;
	// Skillen som ger XP när den öppna förvaringen samlar något; null = räknas inte.
	@Getter
	@Nullable
	private final Skill gatheringSkill;

	/**
	 * @param carried id på allt i inventory och utrustning; avgör vilken variant av förvaringen som bärs
	 * @return om innehållet får plats
	 */
	boolean fits(Map<Integer, Long> contents, Set<Integer> carried) {
		boolean silklined = this == HERB_SACK && (carried.contains(ItemID.SLAYER_HERB_SACK_SILK)
			|| carried.contains(ItemID.SLAYER_HERB_SACK_SILK_OPEN));
		int perItem = silklined ? SILKLINED_PER_HERB : maxPerItem;
		int gemPouch = gemPouchCapacity(carried);
		if (this == GEM_POUCH && gemPouch > 0) {
			perItem = gemPouch;
		}
		int total = silklined ? SILKLINED_PER_HERB * contentIds.size() : maxTotal;
		long sum = 0;
		for (long quantity : contents.values()) {
			if (quantity > perItem) {
				return false;
			}
			sum += quantity;
		}
		return sum <= total;
	}

	/**
	 * @return hur många av varje gem den burna pouchen, satcheln eller toten rymmer; 0 om ingen bärs
	 */
	static int gemPouchCapacity(Set<Integer> carried) {
		if (carried.contains(ItemID.GEM_TOTE) || carried.contains(ItemID.GEM_TOTE_OPEN)) {
			return 20;
		}
		if (carried.contains(ItemID.GEM_SATCHEL) || carried.contains(ItemID.GEM_SATCHEL_OPEN)) {
			return 10;
		}
		return carried.contains(ItemID.GEM_POUCH) || carried.contains(ItemID.GEM_POUCH_OPEN) ? 5 : 0;
	}

	@Nullable
	static StorageType ofItemName(String name) {
		String lower = name.toLowerCase(Locale.ROOT);
		for (StorageType type : values()) {
			for (String itemName : type.itemNames) {
				if (lower.contains(itemName)) {
					return type;
				}
			}
		}
		return null;
	}

	@Nullable
	static StorageType ofItemId(int itemId) {
		for (StorageType type : values()) {
			if (type.itemIds.contains(itemId)) {
				return type;
			}
		}
		return null;
	}

	/**
	 * @return förvaringarna som kan innehålla något av föremålen
	 */
	public static List<StorageType> holding(Collection<Integer> itemIds) {
		List<StorageType> types = new ArrayList<>();
		for (StorageType type : values()) {
			if (itemIds.stream().anyMatch(type.contentIds::contains)) {
				types.add(type);
			}
		}
		return types;
	}
}
