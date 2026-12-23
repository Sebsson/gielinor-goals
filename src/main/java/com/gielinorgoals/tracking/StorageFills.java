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
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Skill;

/**
 * Avgör vilka föremål spelaren själv flyttat från inventory till en förvaring med Fill eller Use (D22).
 * <p>
 * Bara det som bevisligen flyttats räknas: rätt sorts föremål som försvinner strax efter klicket, utan
 * att något annat pågår som kan förklara det. Vid tvekan räknas inget. Klienttråden.
 */
@Slf4j
class StorageFills {
	// Så länge efter klicket som flytten väntas, i ticks.
	private static final int FILL_TICKS = 3;
	// Så länge ett annat klick kan vara orsaken till att något försvinner, i ticks. Lika länge som en fyllning
	// väntas, så att en fördröjd förlust aldrig tas för en fyllning.
	private static final int OTHER_CLICK_TICKS = FILL_TICKS;

	// Klick som aldrig tar något ur inventory. Alla andra gör att en samtidig fyllning inte räknas.
	private static final Set<String> HARMLESS_OPTIONS = Set.of("walk here", "examine", "cancel", "inventory",
		"attack", "take", "chop down", "chop", "mine", "net", "small net", "big net", "bait", "lure", "cage",
		"harpoon", "use-rod", "fish", "bank", "open", "close", "talk-to", "follow", "enter", "exit", "climb",
		"climb-up", "climb-down", "climb-over", "cross", "pass-through", "toggle run");

	// Skills vars XP inte betyder att något i inventory förbrukats.
	private static final Set<Skill> HARMLESS_SKILLS = EnumSet.of(Skill.WOODCUTTING, Skill.FISHING, Skill.MINING,
		Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE, Skill.HITPOINTS, Skill.SLAYER, Skill.AGILITY);

	private final Map<StorageType, Integer> waiting = new EnumMap<>(StorageType.class);
	private int otherClickTicks;
	// Förvaringen vars Fill kan ha öppnat en dialog, t.ex. vilka stockar som ska fyllas på (D46); null = ingen.
	@Nullable
	private StorageType dialogFill;

	/**
	 * Spelaren valde Fill på förvaringen eller använde ett föremål på den.
	 */
	void onFillClicked(StorageType type) {
		dialogFill = type;
		if (otherClickTicks == 0) {
			waiting.put(type, FILL_TICKS);
		}
	}

	/**
	 * Ett val i en alternativdialog. Kommer det efter en Fill, utan andra klick emellan, är det dialogen som
	 * Fill öppnade, och flytten väntas från valet (D46).
	 *
	 * @return true om valet hörde till en Fill
	 */
	boolean onDialogOption() {
		if (dialogFill == null) {
			return false;
		}
		StorageType type = dialogFill;
		onFillClicked(type);
		return true;
	}

	/**
	 * Ett klick som inte är en Fill eller ett val i en dialog: en dialog som Fill öppnade är stängd.
	 */
	void onOtherDialogEnded() {
		dialogFill = null;
	}

	/**
	 * Ett klick på något annat än förvaringarna.
	 *
	 * @param action menyvalet i små bokstäver
	 * @param selectsItem om klicket bara markerar ett föremål ("Use" utan mål)
	 */
	void onOtherClick(String action, boolean selectsItem) {
		if (mayMoveItems(action, selectsItem)) {
			onItemsMayLeave();
		}
	}

	/**
	 * @param action menyvalet i små bokstäver, på något annat än förvaringarna
	 * @param selectsItem om klicket bara markerar ett föremål ("Use" utan mål)
	 * @return om klicket kan flytta föremål till eller från inventory på ett sätt vi inte känner till
	 */
	static boolean mayMoveItems(String action, boolean selectsItem) {
		return !selectsItem && !HARMLESS_OPTIONS.contains(action) && !action.startsWith("withdraw");
	}

	/**
	 * Föremål kan vara på väg ut ur inventory av en annan orsak, t.ex. släng, insättning eller tömning.
	 */
	void onItemsMayLeave() {
		waiting.clear();
		otherClickTicks = OTHER_CLICK_TICKS;
	}

	void onXpGained(Skill skill) {
		if (!HARMLESS_SKILLS.contains(skill)) {
			waiting.clear();
		}
	}

	void reset() {
		waiting.clear();
		dialogFill = null;
		otherClickTicks = 0;
	}

	/**
	 * Vid varje tick, före {@link #takeMoved}.
	 */
	void onGameTick() {
		waiting.replaceAll((type, ticks) -> ticks - 1);
		waiting.values().removeIf(ticks -> ticks < 0);
		otherClickTicks = Math.max(0, otherClickTicks - 1);
	}

	/**
	 * @param lost det som minskat i inventory och utrustning
	 * @param gained det som ökat i inventory och utrustning
	 * @param lostInTotal det som minskat totalt utanför förvaringarna; det som hamnat i banken är inte med
	 * @param carried id på allt i inventory och utrustning
	 * @return det som flyttats till varje förvaring
	 */
	Map<StorageType, Map<Integer, Long>> takeMoved(Map<Integer, Long> lost, Map<Integer, Long> gained,
		Map<Integer, Long> lostInTotal, Set<Integer> carried) {
		Map<StorageType, Map<Integer, Long>> result = new EnumMap<>(StorageType.class);
		// Flera förvaringar kan rymma samma gems; det som flyttats hamnar bara i en.
		Map<Integer, Long> remaining = new HashMap<>(lost);
		for (StorageType type : new ArrayList<>(waiting.keySet())) {
			Map<Integer, Long> moved = new HashMap<>();
			for (int itemId : type.getContentIds()) {
				long quantity = Math.min(remaining.getOrDefault(itemId, 0L), lostInTotal.getOrDefault(itemId, 0L));
				if (quantity > 0) {
					moved.put(itemId, quantity);
				}
			}
			if (moved.isEmpty()) {
				continue;
			}
			waiting.remove(type);
			// Dyker något annat upp i samma tick kan föremålen ha gjorts om eller sålts.
			if (!type.getContentIds().containsAll(gained.keySet()) || !type.fits(moved, carried)) {
				log.debug("Not counted as filling {}: lost {}, gained {}", type, moved, gained);
				continue;
			}
			result.put(type, moved);
			remaining.keySet().removeAll(moved.keySet());
		}
		return result;
	}
}
