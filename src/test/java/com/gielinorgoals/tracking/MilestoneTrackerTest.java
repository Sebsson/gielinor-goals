package com.gielinorgoals.tracking;

import com.gielinorgoals.journal.JournalView;
import com.gielinorgoals.model.CombatAchievementTier;
import com.gielinorgoals.model.DiaryArea;
import com.gielinorgoals.model.DiaryTier;
import com.gielinorgoals.model.Milestone;
import com.gielinorgoals.persistence.JournalStore;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.GameState;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarbitID;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MilestoneTrackerTest
{
	private static final String MAIN = "rsprofile.main";
	private static final String ALT = "rsprofile.alt";
	private static final String KEY = "adventureJournal";
	private static final int FANG = 12922;
	private static final int VISAGE = 12927;
	private static final int VARROCK_HARD = DiaryArea.VARROCK.varbitFor(DiaryTier.HARD);

	// Ett konto i spelet.
	private static class Account implements MilestoneTracker.Game
	{
		final Map<Skill, Integer> xp = new EnumMap<>(Skill.class);
		final Map<Integer, Integer> varbits = new HashMap<>();
		final Set<Quest> finished = new HashSet<>();
		final Map<Integer, CollectionLogStructure.LogItem> log = new LinkedHashMap<>();
		int questReads;

		Account()
		{
			for (Skill skill : Skill.values())
			{
				xp.put(skill, 0);
			}
			level(Skill.HITPOINTS, 10);
			log.put(FANG, new CollectionLogStructure.LogItem(FANG, "Tanzanite fang", List.of()));
			log.put(VISAGE, new CollectionLogStructure.LogItem(VISAGE, "Serpentine visage", List.of()));
		}

		void level(Skill skill, int level)
		{
			xp.put(skill, Experience.getXpForLevel(level));
		}

		void finish(Quest quest)
		{
			finished.add(quest);
			varbits.merge(VarbitID.QUESTS_COMPLETED_COUNT, 1, Integer::sum);
		}

		@Override
		public boolean isLoggedIn()
		{
			return true;
		}

		@Override
		public int xp(Skill skill)
		{
			return xp.get(skill);
		}

		@Override
		public int varbit(int varbitId)
		{
			return varbits.getOrDefault(varbitId, 0);
		}

		@Override
		public boolean isFinished(Quest quest)
		{
			questReads++;
			return finished.contains(quest);
		}

		@Override
		public Map<Integer, CollectionLogStructure.LogItem> logItems()
		{
			return log;
		}
	}

	private final Map<String, String> saved = new HashMap<>();
	private final JournalStore store = new JournalStore(new JournalStore.Storage()
	{
		@Override
		public String get(String profileKey, String key)
		{
			return saved.get(profileKey + "." + key);
		}

		@Override
		public void set(String profileKey, String key, String value)
		{
			saved.put(profileKey + "." + key, value);
		}
	}, new Gson());

	private final Account account = new Account();
	private long now = 1_797_000_000_000L;
	private MilestoneTracker tracker;

	@Before
	public void setUp()
	{
		restart();
	}

	private void restart()
	{
		tracker = new MilestoneTracker(account, store, () -> now,
			Collections.singleton(Quest.RECIPE_FOR_DISASTER__EVIL_DAVE));
		tracker.onStartUp(false);
	}

	private void ticks(String profile, int count)
	{
		for (int i = 0; i < count; i++)
		{
			tracker.onGameTick(profile, null);
		}
	}

	// Inloggad tills allt är läst.
	private void sync(String profile)
	{
		ticks(profile, MilestoneTracker.SYNC_TICKS + 10);
	}

	private void varbit(int varbit, int value)
	{
		account.varbits.put(varbit, value);
		tracker.onVarbitChanged(varbit);
	}

	private void train(Skill skill, int level)
	{
		account.level(skill, level);
		tracker.onStatChanged();
	}

	private List<Milestone> milestones(String profile)
	{
		return store.load(profile).getMilestones();
	}

	private List<String> keys(String profile)
	{
		return milestones(profile).stream()
			.map(m -> m.getKey() + (m.isDiscovered() ? "?" : "")).sorted().collect(Collectors.toList());
	}

	private void logged(Map<Integer, Boolean> items, Set<Integer> live)
	{
		tracker.onGameTick(MAIN, new CollectionLogSnapshot(items, live, -1, false));
	}

	@Test
	public void theFirstReadingTellsNothing()
	{
		account.level(Skill.COOKING, 99);
		account.finish(Quest.DRAGON_SLAYER_I);
		account.varbits.put(VARROCK_HARD, 1);
		account.varbits.put(VarbitID.CA_TIER_STATUS_EASY, 2);

		sync(MAIN);
		logged(Map.of(FANG, true), Set.of());

		assertTrue(milestones(MAIN).isEmpty());
	}

	@Test
	public void whatHappensWhilePlayingIsToldWithItsTime()
	{
		account.level(Skill.COOKING, 69);
		sync(MAIN);
		logged(Map.of(FANG, false), Set.of());

		now += 1000;
		train(Skill.COOKING, 70);
		varbit(VARROCK_HARD, 1);
		varbit(VarbitID.CA_TIER_STATUS_EASY, 1);
		account.finish(Quest.DRAGON_SLAYER_I);
		ticks(MAIN, 10);
		logged(Map.of(FANG, true), Set.of(FANG));

		assertEquals(List.of("catier:EASY", "clog:" + FANG, "diary:VARROCK:HARD",
			"quest:" + Quest.DRAGON_SLAYER_I.getId(), "skill:COOKING:70"), keys(MAIN));
		assertTrue(milestones(MAIN).stream().allMatch(m -> m.getTime() == now));
		assertEquals("Tanzanite fang", milestones(MAIN).stream()
			.filter(m -> m.getKey().startsWith("clog")).findFirst().get().getName());
	}

	@Test
	public void whatHappenedWhileAwayIsDiscoveredAfterARestartAndToldOnce()
	{
		account.level(Skill.COOKING, 69);
		sync(MAIN);
		logged(Map.of(FANG, false), Set.of());

		// På mobilen, med pluginet av.
		account.level(Skill.COOKING, 82);
		account.finish(Quest.DRAGON_SLAYER_II);
		account.varbits.put(VARROCK_HARD, 1);
		account.varbits.put(VarbitID.CA_TIER_STATUS_HARD, 2);
		now += 86_400_000L;
		restart();
		sync(MAIN);
		logged(Map.of(FANG, true), Set.of());

		List<String> expected = List.of("catier:HARD?", "clog:" + FANG + "?", "diary:VARROCK:HARD?",
			"quest:" + Quest.DRAGON_SLAYER_II.getId() + "?", "skill:COOKING:80?");
		assertEquals(expected, keys(MAIN));
		assertTrue(milestones(MAIN).stream().allMatch(m -> m.getTime() == now));

		String before = saved.get(MAIN + "." + KEY);
		now += 86_400_000L;
		restart();
		sync(MAIN);
		logged(Map.of(FANG, true), Set.of());
		assertEquals(before, saved.get(MAIN + "." + KEY));
	}

	@Test
	public void aLongAbsenceIsToldInFull()
	{
		sync(MAIN);

		int count = 0;
		for (Quest quest : Quest.values())
		{
			if (count < 60 && quest != Quest.RECIPE_FOR_DISASTER__EVIL_DAVE)
			{
				account.finish(quest);
				count++;
			}
		}
		for (Skill skill : Skill.values())
		{
			account.level(skill, 99);
		}
		restart();
		sync(MAIN);

		// OVERALL är ingen riktig skill.
		long skills = Arrays.stream(Skill.values()).filter(SkillTracker::isTrackable).count();
		assertEquals(60 + skills, milestones(MAIN).size());
		assertTrue(milestones(MAIN).stream().allMatch(Milestone::isDiscovered));
	}

	@Test
	public void changesInTheSyncWindowAreDiscovered()
	{
		account.level(Skill.COOKING, 69);
		sync(MAIN);

		tracker.onGameStateChanged(GameState.HOPPING);
		ticks(MAIN, 3);
		train(Skill.COOKING, 70);
		sync(MAIN);

		assertEquals(List.of("skill:COOKING:70?"), keys(MAIN));
	}

	@Test
	public void aRegionLoadDoesNotRestartTheSync()
	{
		account.level(Skill.COOKING, 69);
		sync(MAIN);

		tracker.onGameStateChanged(GameState.LOADING);
		tracker.onGameStateChanged(GameState.LOGGED_IN);
		train(Skill.COOKING, 70);
		ticks(MAIN, 1);

		assertEquals(List.of("skill:COOKING:70"), keys(MAIN));
	}

	@Test
	public void unknownIsNotTheSameAsNotDone()
	{
		sync(MAIN);
		// En sida som öppnas för första gången, och ett föremål som kom på en oläst sida medan man spelade.
		logged(Map.of(FANG, true), Set.of());
		assertTrue(milestones(MAIN).isEmpty());

		logged(Map.of(FANG, true, VISAGE, true), Set.of(VISAGE));
		assertEquals(List.of("clog:" + VISAGE), keys(MAIN));
	}

	@Test
	public void aMissingLogItemStaysKnownWhenItsPageBecomesUnknownAgain()
	{
		sync(MAIN);
		logged(Map.of(FANG, false), Set.of());
		// Räknaren steg på mobilen: innan sidan läses igen är föremålet okänt.
		restart();
		sync(MAIN);
		logged(Map.of(), Set.of());
		logged(Map.of(FANG, true), Set.of());

		assertEquals(List.of("clog:" + FANG + "?"), keys(MAIN));
	}

	@Test
	public void aTypeWithoutKnownProgressIsOnlyRead()
	{
		sync(MAIN);
		// En fil från innan spelet fick questen: den är varken känd som klar eller ej klar.
		String json = saved.get(MAIN + "." + KEY);
		int id = Quest.DRAGON_SLAYER_I.getId();
		saved.put(MAIN + "." + KEY, json.replaceFirst("([\\[,])" + id + ",", "$1"));
		account.finish(Quest.DRAGON_SLAYER_I);
		restart();
		sync(MAIN);

		assertTrue(milestones(MAIN).isEmpty());
		assertTrue(store.load(MAIN).getKnown().getQuests().getDone().contains(id));
	}

	@Test
	public void aCorruptFileOnlySetsNewKnownProgress()
	{
		sync(MAIN);
		saved.put(MAIN + "." + KEY, "{broken");
		account.level(Skill.COOKING, 80);
		account.finish(Quest.DRAGON_SLAYER_I);
		restart();
		sync(MAIN);

		assertTrue(milestones(MAIN).isEmpty());
		assertEquals("{broken", saved.get(MAIN + ".adventureJournalCorruptBackup"));

		// Därefter samlas milstolpar som vanligt igen.
		account.finish(Quest.DRAGON_SLAYER_II);
		ticks(MAIN, 10);
		assertEquals(List.of("quest:" + Quest.DRAGON_SLAYER_II.getId()), keys(MAIN));
	}

	@Test
	public void aNewerFileIsLeftAlone()
	{
		saved.put(MAIN + "." + KEY, "{\"version\":99}");
		sync(MAIN);
		train(Skill.COOKING, 50);
		ticks(MAIN, 1);

		assertEquals(Map.of(MAIN + "." + KEY, "{\"version\":99}"), saved);
	}

	@Test
	public void anotherProfileHasItsOwnKnownProgress()
	{
		account.level(Skill.COOKING, 40);
		sync(MAIN);

		// Samma klient, ett konto som redan har 99.
		account.level(Skill.COOKING, 99);
		account.finish(Quest.DRAGON_SLAYER_I);
		sync(ALT);
		assertTrue(milestones(ALT).isEmpty());
		assertTrue(milestones(MAIN).isEmpty());

		account.level(Skill.COOKING, 40);
		account.finished.clear();
		account.varbits.clear();
		sync(MAIN);
		assertTrue(milestones(MAIN).isEmpty());
		assertEquals(Integer.valueOf(40), store.load(MAIN).getKnown().getLevels().get(Skill.COOKING));
	}

	// Profilnyckeln kan släpa några tick efter ett byte; då får inget läsas till fel profil.
	@Test
	public void aProfileKeyThatLagsBehindDoesNotMixAccounts()
	{
		account.level(Skill.COOKING, 40);
		sync(MAIN);
		tracker.onGameStateChanged(GameState.LOGIN_SCREEN);

		account.level(Skill.COOKING, 99);
		ticks(MAIN, 5);
		sync(ALT);

		assertTrue(milestones(MAIN).isEmpty());
		assertEquals(Integer.valueOf(40), store.load(MAIN).getKnown().getLevels().get(Skill.COOKING));
	}

	@Test
	public void nothingIsReadBeforeTheStatsHaveArrived()
	{
		account.xp.put(Skill.HITPOINTS, 0);
		sync(MAIN);

		assertTrue(saved.isEmpty());
	}

	@Test
	public void lastManStandingNeverTouchesTheKnownLevels()
	{
		account.level(Skill.ATTACK, 60);
		sync(MAIN);

		account.varbits.put(VarbitID.BR_INGAME, 1);
		train(Skill.ATTACK, 99);
		ticks(MAIN, 5);
		// Matchen är slut men statsen hinner inte tillbaka i samma tick.
		account.varbits.put(VarbitID.BR_INGAME, 0);
		ticks(MAIN, 1);
		train(Skill.ATTACK, 60);
		ticks(MAIN, 1);
		assertTrue(milestones(MAIN).isEmpty());

		// Vanlig träning efteråt räknas. I steg, eftersom ett stort hopp ser ut som tillfälliga stats.
		train(Skill.ATTACK, 65);
		ticks(MAIN, 1);
		train(Skill.ATTACK, 69);
		ticks(MAIN, 1);
		train(Skill.ATTACK, 70);
		ticks(MAIN, 1);
		assertEquals(List.of("skill:ATTACK:70"), keys(MAIN));
	}

	@Test
	public void loginDuringAMatchWaitsForTheRealStats()
	{
		account.level(Skill.ATTACK, 60);
		sync(MAIN);
		restart();
		account.varbits.put(VarbitID.BR_INGAME, 1);
		account.level(Skill.ATTACK, 99);
		sync(MAIN);
		assertEquals(Integer.valueOf(60), store.load(MAIN).getKnown().getLevels().get(Skill.ATTACK));
	}

	// Emir's Arena har ingen säker varbit: höga skills hoppar upp och andra sjunker.
	@Test
	public void temporaryStatsWithoutAVarbitAreIgnored()
	{
		account.level(Skill.ATTACK, 60);
		account.level(Skill.PRAYER, 77);
		sync(MAIN);

		account.level(Skill.PRAYER, 52);
		train(Skill.ATTACK, 99);
		ticks(MAIN, 3);
		account.level(Skill.PRAYER, 77);
		train(Skill.ATTACK, 60);
		ticks(MAIN, 3);

		assertTrue(milestones(MAIN).isEmpty());
		assertEquals(Integer.valueOf(60), store.load(MAIN).getKnown().getLevels().get(Skill.ATTACK));
		assertEquals(Integer.valueOf(77), store.load(MAIN).getKnown().getLevels().get(Skill.PRAYER));
	}

	// Tillfälliga nivåer som godtagits som riktiga: kontot har 60 men läget säger 99.
	private void poisonAttack()
	{
		account.level(Skill.ATTACK, 60);
		sync(MAIN);
		account.level(Skill.ATTACK, 99);
		login();
		assertEquals(List.of("skill:ATTACK:99?"), keys(MAIN));
		account.level(Skill.ATTACK, 60);
	}

	private void login()
	{
		now += MilestoneTracker.LOW_STAT_INTERVAL_MS;
		tracker.onGameStateChanged(GameState.LOGIN_SCREEN);
		sync(MAIN);
	}

	private Integer knownAttack()
	{
		return store.load(MAIN).getKnown().getLevels().get(Skill.ATTACK);
	}

	@Test
	public void aKnownLevelThatIsTooHighHealsAfterThreeLogins()
	{
		poisonAttack();
		login();
		login();
		assertEquals(Integer.valueOf(99), knownAttack());

		// Räknaren överlever en omstart.
		now += MilestoneTracker.LOW_STAT_INTERVAL_MS;
		restart();
		sync(MAIN);
		assertEquals(Integer.valueOf(60), knownAttack());
		assertTrue("the level was never reached", milestones(MAIN).isEmpty());

		train(Skill.ATTACK, 65);
		ticks(MAIN, 1);
		train(Skill.ATTACK, 69);
		ticks(MAIN, 1);
		train(Skill.ATTACK, 70);
		ticks(MAIN, 1);
		assertEquals(List.of("skill:ATTACK:70"), keys(MAIN));
	}

	@Test
	public void healingKeepsMilestonesThatWereReached()
	{
		account.level(Skill.COOKING, 69);
		sync(MAIN);
		train(Skill.COOKING, 70);
		ticks(MAIN, 1);
		account.level(Skill.COOKING, 90);
		login();
		account.level(Skill.COOKING, 70);
		login();
		login();
		login();

		assertEquals(List.of("skill:COOKING:70"), keys(MAIN));
	}

	@Test
	public void worldHopsReconnectsAndRestartingThePluginAreNotNewLogins()
	{
		poisonAttack();
		login();
		for (GameState state : List.of(GameState.HOPPING, GameState.CONNECTION_LOST, GameState.HOPPING))
		{
			now += MilestoneTracker.LOW_STAT_INTERVAL_MS;
			tracker.onGameStateChanged(state);
			sync(MAIN);
			tracker.onStartUp(true);
			sync(MAIN);
		}

		assertEquals(Integer.valueOf(99), knownAttack());
		assertEquals(1, store.load(MAIN).getKnown().getLowStatLogins());
	}

	@Test
	public void oneMatchNeverCorrectsTheLevels()
	{
		account.level(Skill.ATTACK, 90);
		sync(MAIN);
		// En match där man tappar anslutningen och loggar in om och om igen.
		account.level(Skill.ATTACK, 75);
		for (int i = 0; i < 10; i++)
		{
			now += 60_000;
			tracker.onGameStateChanged(GameState.LOGIN_SCREEN);
			sync(MAIN);
		}
		assertEquals(Integer.valueOf(90), knownAttack());

		// De riktiga statsen är tillbaka, så räkningen börjar om.
		train(Skill.ATTACK, 90);
		ticks(MAIN, 1);
		assertEquals(0, store.load(MAIN).getKnown().getLowStatLogins());
		account.level(Skill.ATTACK, 75);
		login();
		login();
		assertEquals(Integer.valueOf(90), knownAttack());
	}

	@Test
	public void questStatusThatArrivesAfterTheCounterIsFound()
	{
		sync(MAIN);
		long counted = now;
		account.varbits.put(VarbitID.QUESTS_COMPLETED_COUNT, 1);
		ticks(MAIN, 6);
		now += 5000;
		account.finished.add(Quest.DRAGON_SLAYER_I);
		ticks(MAIN, 20);

		assertEquals(List.of("quest:" + Quest.DRAGON_SLAYER_I.getId()), keys(MAIN));
		assertEquals(counted, milestones(MAIN).get(0).getTime());
	}

	@Test
	public void questsAreOnlyReadWhenTheCounterChanges()
	{
		sync(MAIN);
		int afterLogin = account.questReads;
		assertEquals(Quest.values().length - 1, afterLogin);

		ticks(MAIN, 500);
		assertEquals(afterLogin, account.questReads);
	}

	@Test
	public void partsOfRecipeForDisasterAreNotMilestones()
	{
		sync(MAIN);
		account.finish(Quest.RECIPE_FOR_DISASTER__EVIL_DAVE);
		ticks(MAIN, 30);

		assertTrue(milestones(MAIN).isEmpty());
	}

	// Kom första läsningen för tidigt är resten av läget inte nyss klarat.
	@Test
	public void aFloodRightAfterTheVeryFirstReadingIsSilent()
	{
		sync(MAIN);
		for (DiaryArea area : DiaryArea.values())
		{
			varbit(area.varbitFor(DiaryTier.ELITE), 1);
		}
		ticks(MAIN, 1);

		assertTrue(milestones(MAIN).isEmpty());
	}

	@Test
	public void aFloodWhilePlayingIsDiscoveredInsteadOfLost()
	{
		sync(MAIN);
		restart();
		sync(MAIN);
		for (DiaryArea area : DiaryArea.values())
		{
			varbit(area.varbitFor(DiaryTier.ELITE), 1);
		}
		ticks(MAIN, 1);

		assertEquals(DiaryArea.values().length, milestones(MAIN).size());
		assertTrue(milestones(MAIN).stream().allMatch(Milestone::isDiscovered));
	}

	@Test
	public void combatTierCountsBeforeTheRewardIsClaimed()
	{
		sync(MAIN);
		varbit(CombatAchievementTier.ELITE.getStatusVarbit(), 1);
		ticks(MAIN, 1);
		varbit(CombatAchievementTier.ELITE.getStatusVarbit(), 2);
		ticks(MAIN, 1);

		assertEquals(List.of("catier:ELITE"), keys(MAIN));
		assertFalse(milestones(MAIN).get(0).isDiscovered());
	}

	@Test
	public void listenersGetACopyThatNeverChanges()
	{
		List<JournalView> views = new ArrayList<>();
		tracker.setListener(views::add);
		account.level(Skill.COOKING, 69);
		sync(MAIN);
		assertEquals(1, views.size());
		assertEquals(MAIN, views.get(0).getProfileKey());

		train(Skill.COOKING, 70);
		ticks(MAIN, 3);
		assertEquals("only when a milestone is added", 2, views.size());
		assertTrue(views.get(0).getMilestones().isEmpty());
		assertEquals(1, views.get(1).getMilestones().size());

		sync(ALT);
		assertEquals(ALT, views.get(2).getProfileKey());
		assertTrue(views.get(2).getMilestones().isEmpty());
	}
}
