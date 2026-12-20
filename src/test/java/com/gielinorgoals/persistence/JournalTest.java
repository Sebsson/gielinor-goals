package com.gielinorgoals.persistence;

import com.gielinorgoals.model.CombatAchievementTier;
import com.gielinorgoals.model.DiaryArea;
import com.gielinorgoals.model.DiaryRequirement;
import com.gielinorgoals.model.DiaryTier;
import com.gielinorgoals.model.CollectionLogItemRequirement;
import com.gielinorgoals.model.KnownProgress;
import com.gielinorgoals.model.Milestone;
import com.gielinorgoals.model.QuestRequirement;
import com.gielinorgoals.model.SkillRequirement;
import com.gielinorgoals.template.TemplateKeys;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class JournalTest
{
	private static final String PROFILE = "rsprofile.abc";
	private static final long NOW = 1_797_000_000_000L;

	private final Gson gson = new Gson();
	private final Map<String, String> saved = new HashMap<>();
	private final JournalStore store = new JournalStore(new JournalStore.Storage()
	{
		@Override
		public String get(String profileKey, String key)
		{
			return saved.get(key);
		}

		@Override
		public void set(String profileKey, String key, String value)
		{
			saved.put(key, value);
		}
	}, gson);

	@Test
	public void everythingSurvivesARestart()
	{
		Journal journal = store.load(PROFILE);
		journal.add(new Milestone("clog:12922", NOW, false, "Tanzanite fang"));
		journal.add(new Milestone("quest:117", NOW + 1, true, null));
		journal.getKnown().getQuests().update(Map.of(1, true, 2, false));
		journal.getKnown().getDiaries().update(Map.of(3, false));
		journal.getKnown().getCombatTiers().update(Map.of(4, true));
		journal.getKnown().getLevels().put(Skill.COOKING, 70);
		journal.getKnown().getMissingLogItems().add(995);
		journal.getKnown().setLowStatLogins(2);
		journal.getKnown().setLastLowStatLogin(NOW);
		store.save(PROFILE, journal);

		Journal loaded = store.load(PROFILE);

		assertEquals(Journal.Status.OK, loaded.getStatus());
		assertEquals(journal.getMilestones(), loaded.getMilestones());
		assertEquals(Collections.singleton(1), loaded.getKnown().getQuests().getDone());
		assertEquals(Collections.singleton(2), loaded.getKnown().getQuests().getOpen());
		assertEquals(Collections.singleton(3), loaded.getKnown().getDiaries().getOpen());
		assertEquals(Collections.singleton(4), loaded.getKnown().getCombatTiers().getDone());
		assertEquals(Map.of(Skill.COOKING, 70), loaded.getKnown().getLevels());
		assertEquals(Collections.singleton(995), loaded.getKnown().getMissingLogItems());
		assertEquals(2, loaded.getKnown().getLowStatLogins());
		assertEquals(NOW, loaded.getKnown().getLastLowStatLogin());
		assertNull(saved.get(JournalStore.CORRUPT_BACKUP_KEY));
	}

	@Test
	public void anUnreadableFileIsBackedUpBeforeItIsOverwritten()
	{
		for (String broken : List.of("{not json", "[]", "null", "{}", "{\"version\":\"x\"}", "{\"version\":0}"))
		{
			saved.clear();
			saved.put(JournalStore.KEY, broken);

			Journal journal = store.load(PROFILE);

			assertEquals(broken, Journal.Status.CORRUPT, journal.getStatus());
			assertTrue(journal.getMilestones().isEmpty());
			assertEquals(broken, saved.get(JournalStore.CORRUPT_BACKUP_KEY));
			store.save(PROFILE, journal);
			assertEquals(Journal.Status.OK, store.load(PROFILE).getStatus());
			assertEquals(broken, saved.get(JournalStore.CORRUPT_BACKUP_KEY));
		}
	}

	@Test
	public void aPartlyBrokenFileKeepsItsReadableMilestonesButNotTheKnownProgress()
	{
		Journal journal = Journal.empty();
		journal.getKnown().getQuests().update(Map.of(1, false));
		journal.add(new Milestone("quest:117", NOW, false, null));
		String broken = journal.toJson(gson).replace("\"events\":[",
			"\"events\":[{\"k\":\"nonsense\",\"t\":5},{\"k\":\"quest:5\"},null,7,");
		saved.put(JournalStore.KEY, broken);

		Journal loaded = store.load(PROFILE);

		assertEquals(Journal.Status.CORRUPT, loaded.getStatus());
		assertEquals(journal.getMilestones(), loaded.getMilestones());
		assertTrue(loaded.getKnown().getQuests().isEmpty());
		assertEquals(broken, saved.get(JournalStore.CORRUPT_BACKUP_KEY));
	}

	@Test
	public void brokenKnownProgressKeepsTheMilestones()
	{
		Journal journal = Journal.empty();
		journal.add(new Milestone("quest:117", NOW, false, null));
		saved.put(JournalStore.KEY, journal.toJson(gson).replace("\"levels\":{}", "\"levels\":{\"COOKING\":500}"));

		Journal loaded = store.load(PROFILE);

		assertEquals(Journal.Status.CORRUPT, loaded.getStatus());
		assertEquals(1, loaded.getMilestones().size());
	}

	@Test
	public void aNewerFileIsNeverOverwritten()
	{
		String newer = "{\"version\":2,\"chapters\":[]}";
		saved.put(JournalStore.KEY, newer);

		Journal journal = store.load(PROFILE);
		journal.add(new Milestone("quest:117", NOW, false, null));
		store.save(PROFILE, journal);

		assertEquals(Journal.Status.NEWER_VERSION, journal.getStatus());
		assertEquals(Map.of(JournalStore.KEY, newer), saved);
	}

	@Test
	public void theSameThingIsKeptOnceWithItsFirstTime()
	{
		Journal journal = Journal.empty();

		assertTrue(journal.add(new Milestone("quest:117", NOW, false, null)));
		assertFalse(journal.add(new Milestone("quest:117", NOW + 5, true, null)));

		assertEquals(NOW, journal.getMilestones().get(0).getTime());
		assertEquals(1, journal.getMilestones().size());
	}

	@Test
	public void theOldestMilestonesAreDroppedAtTheLimit()
	{
		Journal journal = Journal.empty();
		for (int i = 0; i < Journal.MAX_EVENTS + 2; i++)
		{
			journal.add(new Milestone(Milestone.questKey(i), NOW + i, false, null));
		}

		assertEquals(Journal.MAX_EVENTS, journal.getMilestones().size());
		assertEquals("quest:2", journal.getMilestones().get(0).getKey());
	}

	// Ett konto där allt klaras medan pluginet är på. Håller reda på att formatet inte sväller.
	@Test
	public void aFullJournalStaysSmall()
	{
		List<Integer> log = new ArrayList<>();
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		for (int i = 0; i < 1742; i++)
		{
			log.add(20_000 + i);
		}
		for (Skill skill : Skill.values())
		{
			levels.put(skill, 99);
		}
		KnownProgress known = new KnownProgress(new KnownProgress.Flags(), new KnownProgress.Flags(),
			new KnownProgress.Flags(), levels, log);
		for (Quest quest : Quest.values())
		{
			known.getQuests().update(Map.of(quest.getId(), true));
		}
		Journal journal = new Journal(Journal.Status.OK, Collections.emptyList(), known);
		int knownSize = journal.toJson(gson).length();
		assertTrue("known progress " + knownSize, knownSize < 14_000);

		log.forEach(id -> journal.add(new Milestone(Milestone.collectionLogKey(id), NOW, false,
			"An item with a long name")));
		for (Quest quest : Quest.values())
		{
			journal.add(new Milestone(Milestone.questKey(quest.getId()), NOW, true, null));
		}
		for (Skill skill : Skill.values())
		{
			for (int level : new int[]{50, 60, 70, 80, 90, 99})
			{
				journal.add(new Milestone(Milestone.skillKey(skill, level), NOW, true, null));
			}
		}
		int size = journal.toJson(gson).length();
		assertTrue("journal " + size, size < 160_000);
	}

	@Test
	public void keysMatchTheKeysOfGoals()
	{
		assertEquals(TemplateKeys.of(new QuestRequirement(117, "x")), Milestone.questKey(117));
		assertEquals(TemplateKeys.of(new DiaryRequirement(DiaryArea.VARROCK, DiaryTier.HARD)),
			Milestone.diaryKey(DiaryArea.VARROCK, DiaryTier.HARD));
		assertEquals(TemplateKeys.of(SkillRequirement.level(Skill.COOKING, 70)),
			Milestone.skillKey(Skill.COOKING, 70));
		assertEquals(TemplateKeys.of(new CollectionLogItemRequirement(12922, "Tanzanite fang")),
			Milestone.collectionLogKey(12922));
	}

	@Test
	public void everyKeyWeCreateIsValid()
	{
		for (Skill skill : Skill.values())
		{
			assertValid(Milestone.skillKey(skill, 99));
		}
		for (Quest quest : Quest.values())
		{
			assertValid(Milestone.questKey(quest.getId()));
		}
		for (DiaryArea area : DiaryArea.values())
		{
			for (DiaryTier tier : DiaryTier.values())
			{
				assertValid(Milestone.diaryKey(area, tier));
			}
		}
		for (CombatAchievementTier tier : CombatAchievementTier.values())
		{
			assertValid(Milestone.combatTierKey(tier));
		}
	}

	private static void assertValid(String key)
	{
		assertTrue(key, new Milestone(key, NOW, false, null).isValid());
	}
}
