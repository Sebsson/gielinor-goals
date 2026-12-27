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

import com.gielinorgoals.GielinorGoalsConfig;
import com.gielinorgoals.persistence.ContainerCache;
import com.google.gson.Gson;
import java.util.*;
import java.util.function.IntUnaryOperator;
import javax.annotation.Nullable;
import javax.inject.*;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.*;
import net.runelite.api.gameval.*;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;

/**
 * Räknar föremål i inventory och equipment (alltid läsbara) samt bank och seed vault,
 * som bara kan läsas när de är öppna och därför cachas per RuneScape-profil.
 * Det som lämnas in via en deposit box läggs till i bankcachen ({@link DepositBox}).
 * Runorna i rune pouchen ligger i varbits och räknas oavsett var pouchen finns.
 * Detsamma gäller plankorna i plank sacken ({@link PlankSack}).
 * Fish barrel, log basket, coal bag, herb sack och gem-förvaringarna räknas efter "Check" ({@link CheckedStorages}).
 * Lastrummet på båten räknas bara medan spelaren är ombord ({@link CargoHold}).
 * Alla metoder körs på klienttråden.
 */
@Slf4j
@Singleton
public class ItemTracker {
	static final String BANK_CACHE_KEY = "bankCache";
	static final String SEED_VAULT_CACHE_KEY = "seedVaultCache";

	// Rune pouchens fack. Vanlig pouch använder tre, divine fyra; övriga fack har typ 0.
	private static final int[] RUNE_POUCH_TYPE_VARBITS = {
		VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_TYPE_3,
		VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_TYPE_6,
	};
	private static final int[] RUNE_POUCH_QUANTITY_VARBITS = {
		VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2, VarbitID.RUNE_POUCH_QUANTITY_3,
		VarbitID.RUNE_POUCH_QUANTITY_4, VarbitID.RUNE_POUCH_QUANTITY_5, VarbitID.RUNE_POUCH_QUANTITY_6,
	};

	private final Client client;
	private final ItemManager itemManager;
	private final ConfigManager configManager;
	private final Gson gson;
	private final InitialSync initialSync;
	private final DepositBox depositBox = new DepositBox();
	private final CheckedStorages checkedStorages;
	// En textruta öppnades och ska läsas en gång, vid nästa tick när texten är satt.
	private boolean textBoxOpened;
	// Rune pouch och plank sack vid förra ticket, för att skilja påfyllning från inlämning i en deposit box.
	private Map<Integer, Long> varbitStoragesBefore = Collections.emptyMap();
	// Plank sacken vid klicket på Empty containers i en deposit box (D55).
	private Map<Integer, Long> plankSackBefore = Collections.emptyMap();

	private Map<Integer, Long> inventory = Collections.emptyMap();
	private Map<Integer, Long> worn = Collections.emptyMap();
	private Map<Integer, Long> runePouch = Collections.emptyMap();
	private Map<Integer, Long> plankSack = Collections.emptyMap();
	// Lastrummet på båten spelaren står på; tomt på land.
	private Map<Integer, Long> cargoHold = Collections.emptyMap();
	// Om lastrummet kunde läsas vid förra läsningen (ombord och containern fanns).
	private boolean cargoHoldReadable;
	private boolean needCargoHoldRead;
	// Den senast uppdaterade lastrumscontainerns id, med eventuell flagga; -1 = ingen än.
	private int latestCargoHoldId = -1;
	// Lastrum (utan flagga) på kapsejsade båtar: klienten kan ha kvar det gamla innehållet.
	private final Set<Integer> lostCargoHolds = new HashSet<>();
	@Nullable
	private ContainerCache bank;
	@Nullable
	private ContainerCache seedVault;

	// Profilen som cacharna laddades från och sparas till.
	@Nullable
	private String cacheProfileKey;
	private boolean inventoryKnown;
	private boolean needFullRead;
	private boolean dirty;
	private boolean saveBank;
	private boolean saveSeedVault;

	@Inject
	ItemTracker(Client client, ItemManager itemManager, ConfigManager configManager, Gson gson,
		InitialSync initialSync) {
		this.client = client;
		this.itemManager = itemManager;
		this.configManager = configManager;
		this.gson = gson;
		this.initialSync = initialSync;
		checkedStorages = new CheckedStorages(id -> itemManager.getItemComposition(id).getName());
	}

	public void reset(boolean loggedIn) {
		inventory = Collections.emptyMap();
		worn = Collections.emptyMap();
		runePouch = Collections.emptyMap();
		plankSack = Collections.emptyMap();
		cargoHold = Collections.emptyMap();
		cargoHoldReadable = false;
		needCargoHoldRead = false;
		latestCargoHoldId = -1;
		lostCargoHolds.clear();
		depositBox.reset();
		checkedStorages.reset();
		textBoxOpened = false;
		bank = null;
		seedVault = null;
		cacheProfileKey = null;
		inventoryKnown = false;
		saveBank = false;
		saveSeedVault = false;
		needFullRead = loggedIn;
		dirty = true;
	}

	public void onGameStateChanged(GameState state) {
		if (state == GameState.LOGGED_IN) {
			needFullRead = true;
		} else if (state == GameState.LOGIN_SCREEN) {
			// Glöm förra kontots föremål så att de aldrig räknas för en ny profil.
			reset(false);
		} else if (state == GameState.CONNECTION_LOST) {
			// Kontot kan ha använts någon annanstans innan man är tillbaka.
			checkedStorages.reset();
		}
	}

	/**
	 * Ett menyval som kan vara Check eller tömma en förvaring.
	 *
	 * @param componentId komponenten som klickades, eller ett annat tal om det inte var ett interface
	 */
	public void onMenuOptionClicked(String option, String target, int itemId, int componentId) {
		if (checkedStorages.onMenuOptionClicked(option, target, itemId, componentId)) {
			textBoxOpened = false;
		}
		if (checkedStorages.isDepositing()) {
			plankSackBefore = plankSack;
		}
		if (checkedStorages.isFilling(option, target, itemId)) {
			depositBox.ignoreNextTicks();
		}
	}

	public void onChatMessage(String message) {
		checkedStorages.onMessage(message);
	}

	/**
	 * En textruta med ett föremål öppnades, t.ex. svaret på Check för fish barrel.
	 */
	public void onTextBoxOpened() {
		textBoxOpened = true;
	}

	public void onStatChanged(Skill skill, int xp) {
		checkedStorages.onXp(skill, xp);
	}

	public void onLocalPlayerDeath() {
		checkedStorages.onDeath();
		textBoxOpened = false;
	}

	public void onItemContainerChanged(int containerId, @Nullable ItemContainer container) {
		if (container == null) {
			return;
		}

		if (CargoHold.isCargoHold(containerId)) {
			// Läses vid nästa tick, bara om det är båten spelaren står på.
			latestCargoHoldId = containerId;
			lostCargoHolds.remove(containerId & ~CargoHold.NOT_OWN_INVENTORY);
			needCargoHoldRead = true;
			return;
		}

		if (containerId == InventoryID.INV) {
			depositBox.beforeCarriedChange(this::carried, isDepositBoxOpen());
			inventory = count(container);
			inventoryKnown = true;
		} else if (containerId == InventoryID.WORN) {
			depositBox.beforeCarriedChange(this::carried, isDepositBoxOpen());
			worn = count(container);
		} else if (containerId == InventoryID.BANK) {
			bank = new ContainerCache(System.currentTimeMillis(), count(container));
			// Den riktiga banken innehåller redan det som lämnats in.
			depositBox.reset();
			checkedStorages.cancelDeposit();
			saveBank = true;
		} else if (containerId == InventoryID.SEED_VAULT) {
			seedVault = new ContainerCache(System.currentTimeMillis(), count(container));
			saveSeedVault = true;
		} else {
			return;
		}
		dirty = true;
	}

	private Map<Integer, Long> carried() {
		return sum(Arrays.asList(inventory, worn));
	}

	private boolean isDepositBoxOpen() {
		Widget widget = client.getWidget(InterfaceID.BankDepositbox.UNIVERSE);
		return widget != null && !widget.isHidden();
	}

	/**
	 * Läser om rune pouchen och plank sacken när någon av deras varbits har ändrats, och lastrummet vid nästa tick
	 * när spelaren går ombord eller i land.
	 */
	public void onVarbitChanged(int varbitId) {
		if (isRunePouchVarbit(varbitId) && client.getGameState() == GameState.LOGGED_IN) {
			readRunePouch();
		} else if (PlankSack.isVarbit(varbitId) && client.getGameState() == GameState.LOGGED_IN) {
			readPlankSack();
		} else if (CargoHold.isBoatVarbit(varbitId)) {
			needCargoHoldRead = true;
		} else {
			int lost = CargoHold.capsized(varbitId, client::getVarbitValue);
			if (lost != -1) {
				lostCargoHolds.add(lost);
				needCargoHoldRead = true;
			}
		}
	}

	private static boolean isRunePouchVarbit(int varbitId) {
		for (int i = 0; i < RUNE_POUCH_TYPE_VARBITS.length; i++) {
			if (varbitId == RUNE_POUCH_TYPE_VARBITS[i] || varbitId == RUNE_POUCH_QUANTITY_VARBITS[i]) {
				return true;
			}
		}
		return false;
	}

	private void readPlankSack() {
		Map<Integer, Long> contents = PlankSack.contents(client::getVarbitValue);
		if (!contents.equals(plankSack)) {
			plankSack = contents;
			dirty = true;
		}
	}

	private void readRunePouch() {
		EnumComposition runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
		if (runes == null) {
			return;
		}
		int[] types = new int[RUNE_POUCH_TYPE_VARBITS.length];
		int[] quantities = new int[RUNE_POUCH_QUANTITY_VARBITS.length];
		for (int i = 0; i < types.length; i++) {
			types[i] = client.getVarbitValue(RUNE_POUCH_TYPE_VARBITS[i]);
			quantities[i] = client.getVarbitValue(RUNE_POUCH_QUANTITY_VARBITS[i]);
		}
		Map<Integer, Long> contents = runePouchContents(types, quantities, runes::getIntValue);
		if (!contents.equals(runePouch)) {
			runePouch = contents;
			dirty = true;
		}
	}

	/**
	 * Översätter pouchens fack till föremål. Fack med typ 0 eller antal 0 är tomma;
	 * {@code runeItemId} slår upp runans item-id för ett typvärde.
	 */
	static Map<Integer, Long> runePouchContents(int[] types, int[] quantities, IntUnaryOperator runeItemId) {
		Map<Integer, Long> contents = new HashMap<>();
		for (int i = 0; i < types.length; i++) {
			if (types[i] <= 0 || quantities[i] <= 0) {
				continue;
			}
			int itemId = runeItemId.applyAsInt(types[i]);
			if (itemId > 0) {
				contents.merge(itemId, (long) quantities[i], Long::sum);
			}
		}
		return contents;
	}

	/**
	 * Laddar cachar för nya profiler, sparar ändrade cachar och läser om allt efter inloggning.
	 *
	 * @return ny föremålsdata om något har ändrats sedan förra anropet, annars null
	 */
	@Nullable
	public GameSnapshot.Items onGameTick(@Nullable String profileKey) {
		if (profileKey != null && !profileKey.equals(cacheProfileKey)) {
			if (cacheProfileKey != null) {
				// En annan profil utan utloggning emellan, t.ex. ett annat slags värld.
				checkedStorages.reset();
			}
			loadCaches(profileKey);
		}

		if (needFullRead && client.getGameState() == GameState.LOGGED_IN) {
			onItemContainerChanged(InventoryID.INV, client.getItemContainer(InventoryID.INV));
			onItemContainerChanged(InventoryID.WORN, client.getItemContainer(InventoryID.WORN));
			readRunePouch();
			readPlankSack();
			// Inventory finns alltid när man är inloggad, även om containern inte skickats än.
			inventoryKnown = true;
			needFullRead = false;
			needCargoHoldRead = true;
			dirty = true;
		}

		Map<Integer, Long> varbitStorages = sum(Arrays.asList(runePouch, plankSack));
		addDeposited(excess(depositBox.onGameTick(this::carried, isDepositBoxOpen()),
			excess(varbitStorages, varbitStoragesBefore)));
		varbitStoragesBefore = varbitStorages;
		if (needCargoHoldRead && client.getGameState() == GameState.LOGGED_IN) {
			needCargoHoldRead = false;
			readCargoHold();
		}

		readTextBox();
		Map<Integer, Long> emptied = checkedStorages.takeDeposited(inventory.keySet());
		if (emptied != null) {
			addDeposited(depositedContents(emptied, bank == null ? Collections.emptyMap() : bank.getItems(),
				plankSackBefore, plankSack));
		}
		saveCaches();
		checkedStorages.onGameTick(carried().keySet());
		if (checkedStorages.takeChanged()) {
			dirty = true;
		}

		if (!dirty) {
			return null;
		}
		dirty = false;

		if (!inventoryKnown) {
			return GameSnapshot.Items.UNKNOWN;
		}

		Map<Integer, Long> withoutCargo = sum(Arrays.asList(
			inventory,
			worn,
			runePouch,
			plankSack,
			bank == null ? Collections.emptyMap() : bank.getItems(),
			seedVault == null ? Collections.emptyMap() : seedVault.getItems()));
		Map<Integer, Long> totals = checkedStorages.addTo(carried(), withoutCargo, cargoHold, cargoHoldReadable);
		return new GameSnapshot.Items(totals, bank == null || !bank.isSeen() ? null : bank.getSavedAt(),
			checkedStorages.knownStorages(), checkedStorages.storagesWithoutCheck());
	}

	private void readTextBox() {
		if (!textBoxOpened) {
			return;
		}
		textBoxOpened = false;
		Widget text = client.getWidget(InterfaceID.Objectbox.TEXT);
		if (text != null && text.getText() != null) {
			checkedStorages.onMessage(text.getText());
		}
	}

	/**
	 * Det som Empty containers i en deposit box säkert flyttat till banken (D55). En förvarings innehåll räknas bara
	 * om sorten redan har en plats i banken, för då får det alltid plats; vad spelet skriver när en ny sort inte
	 * ryms är inte känt. Plankorna syns i varbits, så där räknas det som faktiskt försvunnit.
	 */
	static Map<Integer, Long> depositedContents(Map<Integer, Long> emptied, Map<Integer, Long> bankItems,
		Map<Integer, Long> planksBefore, Map<Integer, Long> planksNow) {
		Map<Integer, Long> result = new HashMap<>(emptied);
		result.keySet().retainAll(bankItems.keySet());
		if (result.size() < emptied.size()) {
			log.debug("Emptied into a deposit box, but counted only as {}: {}", result, emptied);
		}
		return sum(Arrays.asList(result, excess(planksBefore, planksNow)));
	}

	/**
	 * Lägger det som lämnats in via en deposit box i bankcachen. Finns ingen cache än skapas en med
	 * bara det inlämnade, markerad som aldrig sedd, så att panelen fortfarande ber om att banken öppnas.
	 */
	private void addDeposited(Map<Integer, Long> deposited) {
		if (deposited.isEmpty()) {
			return;
		}
		// Utan profil vet vi inte vilken cache det gäller, och en tidig cache skulle hindra att den sparade laddas.
		if (cacheProfileKey == null) {
			log.debug("Deposit without a profile ignored: {}", deposited);
			return;
		}
		ContainerCache base = bank != null ? bank : new ContainerCache(ContainerCache.NEVER_SEEN, Collections.emptyMap());
		bank = base.withAdded(deposited);
		saveBank = true;
		dirty = true;
	}

	/**
	 * Läser lastrummet på båten spelaren står på. När det blir läsbart med innehåll (ombordstigning
	 * eller första öppningen) startar ett tyst synkfönster: målen klaras då av föremål som legat
	 * där sedan tidigare, och ska bockas av med ≈-datum utan popup.
	 */
	private void readCargoHold() {
		int containerId = CargoHold.containerFor(
			client.getVarbitValue(VarbitID.SAILING_PLAYER_IS_ON_PLAYER_BOAT),
			client.getVarbitValue(VarbitID.SAILING_BOAT_SPAWNED));
		ItemContainer container = null;
		if (containerId != -1) {
			if (!isOnOwnBoat()) {
				// Någon annans båt, eller så har båten inte laddats än: försök igen nästa tick.
				needCargoHoldRead = true;
			} else if (!lostCargoHolds.contains(containerId)) {
				container = findCargoHold(containerId);
			}
		}

		Map<Integer, Long> contents = container == null ? Collections.<Integer, Long>emptyMap() : count(container);
		boolean readable = container != null;
		if (readable != cargoHoldReadable || !contents.equals(cargoHold)) {
			log.debug("Cargo hold: container {}, latest {}, readable {}, {} item types",
				containerId, latestCargoHoldId, readable, contents.size());
		}
		if (readable && !cargoHoldReadable && !contents.isEmpty()) {
			initialSync.start();
		}
		cargoHoldReadable = readable;
		if (!contents.equals(cargoHold)) {
			cargoHold = contents;
			dirty = true;
		}
	}

	private boolean isOnOwnBoat() {
		Player player = client.getLocalPlayer();
		WorldView view = player == null ? null : player.getWorldView();
		if (view == null || view.isTopLevel()) {
			return false;
		}
		WorldEntity boat = client.getTopLevelWorldView().worldEntities().byIndex(view.getId());
		return boat != null && boat.getOwnerType() == WorldEntity.OWNER_TYPE_SELF_PLAYER;
	}

	// Den variant (med eller utan flagga) som uppdaterades senast är färskast.
	@Nullable
	private ItemContainer findCargoHold(int containerId) {
		int flaggedId = containerId | CargoHold.NOT_OWN_INVENTORY;
		ItemContainer flagged = client.getItemContainer(flaggedId);
		ItemContainer plain = client.getItemContainer(containerId);
		if (plain == null || (flagged != null && latestCargoHoldId == flaggedId)) {
			return flagged;
		}
		return plain;
	}

	private void loadCaches(String profileKey) {
		cacheProfileKey = profileKey;
		// Har förrådet redan setts den här sessionen är det färskare än cachen.
		if (bank == null) {
			bank = ContainerCache.fromJson(gson,
				configManager.getConfiguration(GielinorGoalsConfig.GROUP, profileKey, BANK_CACHE_KEY));
		}
		if (seedVault == null) {
			seedVault = ContainerCache.fromJson(gson,
				configManager.getConfiguration(GielinorGoalsConfig.GROUP, profileKey, SEED_VAULT_CACHE_KEY));
		}
		dirty = true;
	}

	// Sparar högst en gång per tick, även om banken ändras många gånger.
	private void saveCaches() {
		if (cacheProfileKey == null) {
			return;
		}

		if (saveBank && bank != null) {
			configManager.setConfiguration(GielinorGoalsConfig.GROUP, cacheProfileKey, BANK_CACHE_KEY, bank.toJson(gson));
			saveBank = false;
		}
		if (saveSeedVault && seedVault != null) {
			configManager.setConfiguration(GielinorGoalsConfig.GROUP, cacheProfileKey, SEED_VAULT_CACHE_KEY,
				seedVault.toJson(gson));
			saveSeedVault = false;
		}
	}

	private Map<Integer, Long> count(ItemContainer container) {
		return count(container.getItems(), itemManager::canonicalize);
	}

	/**
	 * Summerar ett förråds föremål per grundföremål. Tomma platser och placeholders
	 * (antal 0) hoppas över; noterade föremål räknas om via {@code canonicalize}.
	 */
	static Map<Integer, Long> count(Item[] items, IntUnaryOperator canonicalize) {
		Map<Integer, Long> counts = new HashMap<>();
		for (Item item : items) {
			if (item == null || item.getId() < 0 || item.getQuantity() <= 0) {
				continue;
			}
			counts.merge(canonicalize.applyAsInt(item.getId()), (long) item.getQuantity(), Long::sum);
		}
		return counts;
	}

	static Map<Integer, Long> sum(Collection<Map<Integer, Long>> sources) {
		Map<Integer, Long> totals = new HashMap<>();
		for (Map<Integer, Long> source : sources) {
			source.forEach((id, quantity) -> totals.merge(id, quantity, Long::sum));
		}
		return totals;
	}

	/**
	 * @return hur mycket mer av varje föremål som finns i {@code items} än i {@code other}; bara det som är fler
	 */
	static Map<Integer, Long> excess(Map<Integer, Long> items, Map<Integer, Long> other) {
		Map<Integer, Long> excess = new HashMap<>();
		items.forEach((id, quantity) -> {
			long base = other.getOrDefault(id, 0L);
			if (quantity > base) {
				excess.put(id, quantity - base);
			}
		});
		return excess;
	}
}
