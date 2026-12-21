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

import com.gielinorgoals.journal.JournalView;
import com.gielinorgoals.model.CombatAchievementTier;
import com.gielinorgoals.model.DiaryArea;
import com.gielinorgoals.model.DiaryTier;
import com.gielinorgoals.model.KnownProgress;
import com.gielinorgoals.model.Milestone;
import com.gielinorgoals.persistence.Journal;
import com.gielinorgoals.persistence.JournalStore;
import com.gielinorgoals.template.QuestCapeExclusions;
import com.google.gson.Gson;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.LongSupplier;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Experience;
import net.runelite.api.GameState;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarbitID;

/**
 * Samlar kontots milstolpar till äventyrsdagboken, även utan mål. Används bara på klienttråden.
 *
 * <p>Läget jämförs med det senast kända för profilen ({@link KnownProgress}), som sparas mellan
 * inloggningarna. Efter en inloggning, ett världsbyte eller ett profilbyte väntar jämförelsen tills
 * spelet har hunnit skicka allt. Det som då skiljer hände medan pluginet inte såg det och sparas som
 * upptäckt. Det som ändras därefter hände nyss. Okänt blir aldrig en milstolpe.
 */
@Slf4j
@Singleton
public class MilestoneTracker
{
	// 10 sekunder, lika länge som InitialSync.
	static final int SYNC_TICKS = 17;
	static final int QUESTS_PER_TICK = 40;
	// Quest-statusen kan komma efter räknaren; väntan före varje ny läsning.
	private static final int[] QUEST_RETRY_TICKS = {2, 5};
	// Fler än så i samma läsning mitt under spel har inte hänt nyss.
	static final int MAX_LIVE = 3;
	// Mer XP än så på en gång är tillfälliga stats, inte träning.
	static final int MAX_LIVE_XP_GAIN = 250_000;
	// Så många inloggningar i rad med för låga stats betyder att den kända nivån är fel. Med minst en timme
	// emellan kan en enda match inte räcka, även om anslutningen krånglar och man loggar in flera gånger.
	static final int LOW_STAT_LOGINS = 3;
	static final long LOW_STAT_INTERVAL_MS = 60 * 60 * 1000;
	static final List<Integer> LEVELS = List.of(50, 60, 70, 80, 90, 99);

	// Hitpoints är aldrig lägre än 10, så ett lägre värde betyder att statsen inte har kommit.
	private static final int MIN_HITPOINTS_XP = Experience.getXpForLevel(10);

	private static final Map<Integer, String> DIARY_KEYS = new HashMap<>();
	private static final Map<Integer, Integer> DIARY_DONE_VALUES = new HashMap<>();
	private static final Map<Integer, String> COMBAT_TIER_KEYS = new HashMap<>();

	static
	{
		for (DiaryArea area : DiaryArea.values())
		{
			for (DiaryTier tier : DiaryTier.values())
			{
				DIARY_KEYS.put(area.varbitFor(tier), Milestone.diaryKey(area, tier));
				DIARY_DONE_VALUES.put(area.varbitFor(tier), area.completeValueFor(tier));
			}
		}
		for (CombatAchievementTier tier : CombatAchievementTier.values())
		{
			COMBAT_TIER_KEYS.put(tier.getStatusVarbit(), Milestone.combatTierKey(tier));
		}
	}

	/**
	 * Det som läses ur spelet; utbytbart i tester.
	 */
	interface Game
	{
		boolean isLoggedIn();

		int xp(Skill skill);

		int varbit(int varbitId);

		boolean isFinished(Quest quest);

		/**
		 * @return loggens föremål per id, tomt om loggens uppbyggnad inte är läst
		 */
		Map<Integer, CollectionLogStructure.LogItem> logItems();
	}

	private final Game game;
	private final JournalStore store;
	private final LongSupplier clock;
	private final Set<Quest> ignoredQuests;

	// Profilen som dagboken gäller, eller null innan den är laddad.
	@Nullable
	private String profileKey;
	private Journal journal = Journal.empty();
	private KnownProgress known = journal.getKnown();
	private boolean dirty;
	// Får en oföränderlig kopia när profilen laddats och när en milstolpe tillkommit.
	private volatile Consumer<JournalView> listener = view ->
	{
	};
	private boolean milestonesChanged;

	// Tick inloggad på samma profil. Innan SYNC_TICKS har gått läses inget.
	private int stableTicks;

	// Skills. Senast godtagna XP under sessionen, eller null innan den första.
	@Nullable
	private Map<Skill, Integer> lastXp;
	private boolean statsChanged;
	// En inloggning vars stats inte är bedömda än. Världsbyte och återanslutning är ingen ny inloggning.
	private boolean newLogin;

	// Diaries och combat achievements.
	private boolean flagsChanged;
	private boolean flagsSynced;

	// Quests läses några per tick.
	private final Deque<Quest> questQueue = new ArrayDeque<>();
	private final Map<Integer, Boolean> questReading = new HashMap<>();
	private boolean questScanActive;
	private boolean questsSynced;
	private boolean questScanLive;
	private long questScanTime;
	private int questCounter;
	private int questRetry;
	private int questRetryWait;

	// Första läsningen av profilen gjordes i den här sessionen.
	private boolean freshFlags;
	private boolean freshQuests;

	@Nullable
	private CollectionLogSnapshot pendingLog;

	@Inject
	MilestoneTracker(Client client, CollectionLogCatalog catalog, JournalStore store, Gson gson)
	{
		this(new Game()
		{
			@Override
			public boolean isLoggedIn()
			{
				return client.getGameState() == GameState.LOGGED_IN;
			}

			@Override
			public int xp(Skill skill)
			{
				return client.getSkillExperience(skill);
			}

			@Override
			public int varbit(int varbitId)
			{
				return client.getVarbitValue(varbitId);
			}

			@Override
			public boolean isFinished(Quest quest)
			{
				return quest.getState(client) == QuestState.FINISHED;
			}

			@Override
			public Map<Integer, CollectionLogStructure.LogItem> logItems()
			{
				CollectionLogStructure structure = catalog.structureIfRead();
				return structure == null ? Collections.emptyMap() : structure.getItems();
			}
		}, store, System::currentTimeMillis, QuestCapeExclusions.load(gson).getSubquests());
	}

	/**
	 * @param ignoredQuests delar av andra quests, som inte är egna milstolpar
	 */
	MilestoneTracker(Game game, JournalStore store, LongSupplier clock, Set<Quest> ignoredQuests)
	{
		this.game = game;
		this.store = store;
		this.clock = clock;
		this.ignoredQuests = ignoredQuests;
	}

	/**
	 * Lyssnaren anropas på klienttråden.
	 */
	public void setListener(Consumer<JournalView> listener)
	{
		this.listener = listener;
	}

	private void publish()
	{
		milestonesChanged = false;
		listener.accept(new JournalView(profileKey, journal.getStatus(), journal.getMilestones()));
	}

	/**
	 * När pluginet slås på.
	 *
	 * @param loggedIn om man redan är inloggad, så att det här inte är en ny inloggning
	 */
	public void onStartUp(boolean loggedIn)
	{
		newLogin = !loggedIn;
		reset();
	}

	/**
	 * Glömmer sessionen. Det kända läget är sparat och laddas igen vid nästa tick.
	 */
	private void reset()
	{
		profileKey = null;
		journal = Journal.empty();
		known = journal.getKnown();
		dirty = false;
		milestonesChanged = false;
		stableTicks = 0;
		lastXp = null;
		statsChanged = true;
		flagsChanged = true;
		flagsSynced = false;
		questQueue.clear();
		questReading.clear();
		questScanActive = false;
		questsSynced = false;
		questRetry = QUEST_RETRY_TICKS.length;
		pendingLog = null;
	}

	public void onGameStateChanged(GameState state)
	{
		// Efter alla tre kan en annan profil eller ett nyare läge komma. LOADING är bara en regionladdning.
		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING || state == GameState.CONNECTION_LOST)
		{
			reset();
			newLogin |= state == GameState.LOGIN_SCREEN;
		}
	}

	public void onStatChanged()
	{
		statsChanged = true;
	}

	/**
	 * Kommer mycket ofta, så bara varbits för diaries och combat achievements ger en läsning.
	 */
	public void onVarbitChanged(int varbitId)
	{
		if (DIARY_KEYS.containsKey(varbitId) || COMBAT_TIER_KEYS.containsKey(varbitId))
		{
			flagsChanged = true;
		}
	}

	/**
	 * @param collectionLog ny data från collection loggen, eller null om inget ändrats
	 */
	public void onGameTick(@Nullable String currentProfile, @Nullable CollectionLogSnapshot collectionLog)
	{
		if (currentProfile == null || !game.isLoggedIn())
		{
			return;
		}
		if (!currentProfile.equals(profileKey))
		{
			reset();
			profileKey = currentProfile;
			journal = store.load(currentProfile);
			known = journal.getKnown();
			freshFlags = known.getDiaries().isEmpty();
			freshQuests = known.getQuests().isEmpty();
			publish();
		}
		if (collectionLog != null)
		{
			pendingLog = collectionLog;
		}
		if (journal.getStatus() == Journal.Status.NEWER_VERSION)
		{
			return;
		}
		// Statsen är det sista som säkert känns igen som skickat; utan dem är inget annat att lita på.
		if (++stableTicks < SYNC_TICKS || game.xp(Skill.HITPOINTS) < MIN_HITPOINTS_XP)
		{
			return;
		}

		long now = clock.getAsLong();
		if (statsChanged)
		{
			readSkills(now);
		}
		if (flagsChanged)
		{
			readFlags(now);
		}
		readQuests(now);
		if (pendingLog != null)
		{
			readCollectionLog(pendingLog, now);
			pendingLog = null;
		}
		if (dirty)
		{
			dirty = false;
			store.save(profileKey, journal);
		}
		if (milestonesChanged)
		{
			publish();
		}
	}

	private void add(String key, long time, boolean discovered, @Nullable String name)
	{
		if (journal.add(new Milestone(key, time, discovered, name)))
		{
			milestonesChanged = true;
			dirty = true;
		}
	}

	private void readSkills(long now)
	{
		// I Last Man Standing är statsen tillfälliga. De läses igen när matchen är slut.
		if (game.varbit(VarbitID.BR_INGAME) != 0)
		{
			return;
		}
		statsChanged = false;

		Map<Skill, Integer> current = new EnumMap<>(Skill.class);
		for (Skill skill : Skill.values())
		{
			if (SkillTracker.isTrackable(skill))
			{
				current.put(skill, game.xp(skill));
			}
		}
		boolean firstReading = newLogin;
		newLogin = false;
		if (!isPlausible(current))
		{
			if (!firstReading || !lowStatsAgain(now))
			{
				log.debug("Ignoring stats that look temporary");
				return;
			}
			correctLevels(current);
		}
		if (known.getLowStatLogins() != 0)
		{
			known.setLowStatLogins(0);
			dirty = true;
		}

		boolean discovered = lastXp == null;
		lastXp = current;
		current.forEach((skill, xp) ->
		{
			int level = levelOf(xp);
			Integer before = known.getLevels().get(skill);
			if (before != null && before == level)
			{
				return;
			}
			known.getLevels().put(skill, level);
			dirty = true;
			if (before == null)
			{
				return;
			}
			// Passerades flera på en gång berättas den högsta.
			int reached = 0;
			for (int milestone : LEVELS)
			{
				if (before < milestone && milestone <= level)
				{
					reached = milestone;
				}
			}
			if (reached > 0)
			{
				add(Milestone.skillKey(skill, reached), now, discovered, null);
			}
		});
	}

	/**
	 * XP sjunker aldrig och ökar inte hur mycket som helst på en gång. Gör en enda skill det är alla
	 * tillfälliga (t.ex. Emir's Arena), och inget ändras förrän de riktiga är tillbaka.
	 */
	private boolean isPlausible(Map<Skill, Integer> current)
	{
		for (Map.Entry<Skill, Integer> entry : current.entrySet())
		{
			Integer level = known.getLevels().get(entry.getKey());
			if (level != null && levelOf(entry.getValue()) < level)
			{
				return false;
			}
			if (lastXp != null)
			{
				int gain = entry.getValue() - lastXp.get(entry.getKey());
				if (gain < 0 || gain > MAX_LIVE_XP_GAIN)
				{
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * Räknar en inloggning där någon skill låg under sin kända nivå.
	 *
	 * @return om det nu har hänt så många gånger i rad att det är den kända nivån som är fel
	 */
	private boolean lowStatsAgain(long now)
	{
		long sinceLast = now - known.getLastLowStatLogin();
		if (known.getLowStatLogins() > 0 && sinceLast >= 0 && sinceLast < LOW_STAT_INTERVAL_MS)
		{
			return false;
		}
		known.setLowStatLogins(known.getLowStatLogins() + 1);
		known.setLastLowStatLogin(now);
		dirty = true;
		return known.getLowStatLogins() >= LOW_STAT_LOGINS;
	}

	// Tillfälliga stats hade godtagits som riktiga. Nivåerna rättas tyst, och milstolpar som kontot
	// bevisligen inte har nått tas bort, så att de kan berättas när det händer på riktigt.
	private void correctLevels(Map<Skill, Integer> current)
	{
		log.debug("Correcting the known levels");
		current.forEach((skill, xp) ->
		{
			int level = levelOf(xp);
			Integer before = known.getLevels().put(skill, level);
			if (before != null && before > level)
			{
				Set<String> wrong = new HashSet<>();
				LEVELS.stream().filter(milestone -> milestone > level)
					.forEach(milestone -> wrong.add(Milestone.skillKey(skill, milestone)));
				milestonesChanged |= journal.removeIf(milestone -> wrong.contains(milestone.getKey()));
			}
		});
		dirty = true;
	}

	private static int levelOf(int xp)
	{
		return Math.min(Experience.MAX_REAL_LEVEL, Experience.getLevelForXp(xp));
	}

	private void readFlags(long now)
	{
		flagsChanged = false;
		Map<Integer, Boolean> diaries = new HashMap<>();
		DIARY_DONE_VALUES.forEach((varbit, done) -> diaries.put(varbit, game.varbit(varbit) >= done));
		Map<Integer, Boolean> tiers = new HashMap<>();
		COMBAT_TIER_KEYS.keySet().forEach(varbit -> tiers.put(varbit, game.varbit(varbit) != 0));

		update(known.getDiaries(), diaries, DIARY_KEYS::get, flagsSynced, freshFlags, now);
		update(known.getCombatTiers(), tiers, COMBAT_TIER_KEYS::get, flagsSynced, freshFlags, now);
		flagsSynced = true;
	}

	/**
	 * @param live  om ändringen hände nyss, till skillnad från det som upptäcks vid inloggningen
	 * @param fresh om profilen lästes för första gången i den här sessionen
	 */
	private void update(KnownProgress.Flags flags, Map<Integer, Boolean> reading, IntFunction<String> keys,
		boolean live, boolean fresh, long now)
	{
		int knownBefore = flags.getOpen().size() + flags.getDone().size();
		Set<Integer> completed = flags.update(reading);
		dirty |= !completed.isEmpty() || flags.getOpen().size() + flags.getDone().size() != knownBefore;

		boolean tooMany = live && completed.size() > MAX_LIVE;
		if (tooMany && fresh)
		{
			// Den första läsningen kom för tidigt, så det här är det riktiga utgångsläget.
			log.debug("Ignoring {} milestones right after the first reading", completed.size());
			return;
		}
		for (int id : completed)
		{
			add(keys.apply(id), now, !live || tooMany, null);
		}
	}

	private int questsCompleted()
	{
		return game.varbit(VarbitID.QUESTS_COMPLETED_COUNT) + game.varbit(VarbitID.MINIQUESTS_COMPLETED_COUNT);
	}

	// Alla ej klara quests läses en gång efter inloggningen, och sedan bara när spelets räknare ändras.
	private void readQuests(long now)
	{
		if (!questScanActive)
		{
			int counter = questsCompleted();
			if (!questsSynced)
			{
				questCounter = counter;
				startQuestScan(false, now);
			}
			else if (counter != questCounter)
			{
				questCounter = counter;
				questRetry = 0;
				startQuestScan(true, now);
			}
			else if (questRetry < QUEST_RETRY_TICKS.length && --questRetryWait <= 0)
			{
				questRetry++;
				// Tiden är fortfarande när räknaren ändrades.
				startQuestScan(true, questScanTime);
			}
			else
			{
				return;
			}
		}

		for (int i = 0; i < QUESTS_PER_TICK && !questQueue.isEmpty(); i++)
		{
			Quest quest = questQueue.poll();
			questReading.put(quest.getId(), game.isFinished(quest));
		}
		if (questQueue.isEmpty())
		{
			finishQuestScan();
		}
	}

	private void startQuestScan(boolean live, long time)
	{
		questScanActive = true;
		questScanLive = live;
		questScanTime = time;
		questReading.clear();
		questQueue.clear();
		for (Quest quest : Quest.values())
		{
			if (!ignoredQuests.contains(quest) && !known.getQuests().getDone().contains(quest.getId()))
			{
				questQueue.add(quest);
			}
		}
	}

	private void finishQuestScan()
	{
		questScanActive = false;
		questsSynced = true;
		update(known.getQuests(), questReading, Milestone::questKey, questScanLive, freshQuests, questScanTime);
		questReading.clear();
		if (questRetry < QUEST_RETRY_TICKS.length)
		{
			questRetryWait = QUEST_RETRY_TICKS[questRetry];
		}
	}

	private void readCollectionLog(CollectionLogSnapshot snapshot, long now)
	{
		Set<Integer> missing = known.getMissingLogItems();
		for (CollectionLogStructure.LogItem item : game.logItems().values())
		{
			Boolean logged = snapshot.getLogged().get(item.getId());
			if (logged == null)
			{
				continue;
			}
			if (!logged)
			{
				dirty |= missing.add(item.getId());
				continue;
			}
			// Ett föremål på en oläst sida är nytt bara om det kom medan man spelade.
			boolean live = snapshot.getLive().contains(item.getId());
			boolean wasMissing = missing.remove(item.getId());
			dirty |= wasMissing;
			if (wasMissing || live)
			{
				add(Milestone.collectionLogKey(item.getId()), now, !live, shorten(item.getName()));
			}
		}
	}

	@Nullable
	private static String shorten(@Nullable String name)
	{
		return name == null || name.length() <= Milestone.MAX_NAME_LENGTH
			? name : name.substring(0, Milestone.MAX_NAME_LENGTH);
	}
}
