package com.gielinorgoals.template;

import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalTree;
import com.gielinorgoals.model.QuestRequirement;
import com.gielinorgoals.model.RequirementCheck;
import com.gielinorgoals.model.SkillRequirement;
import com.gielinorgoals.tracking.WatchedAchievements;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import org.junit.Test;

public class QuestReadinessTest
{
	private static final List<QuestRequirementsDb.Entry> ENTRIES = new Gson().fromJson("["
		+ "{id:1, name:'Main', quests:[{id:2, name:'Earlier'}], questPoints:50,"
		+ " skills:[{skill:'AGILITY', level:70, boostable:true}, {skill:'MAGIC', level:60, boostable:false}]},"
		+ "{id:2, name:'Earlier'},"
		+ "{id:3, name:'Partial', partial:[{id:2, name:'Earlier', text:'Started Earlier'}]},"
		+ "{id:4, name:'Half', partial:[{id:2, name:'Earlier', text:'Started Earlier up until the cave'}]}"
		+ "]", new TypeToken<List<QuestRequirementsDb.Entry>>()
		{
		}.getType());

	private final QuestRequirementsDb db = new QuestRequirementsDb(ENTRIES);
	private final GoalTree tree = new GoalTree();
	private final FakeData data = new FakeData();

	@Test
	public void everythingMet()
	{
		data.level(Skill.AGILITY, 70).level(Skill.MAGIC, 60).quest(2, QuestState.FINISHED).questPoints = 50;
		assertSame(RequirementCheck.MET, check(1));
	}

	@Test
	public void missingRequirementsAreListed()
	{
		data.level(Skill.AGILITY, 66).level(Skill.MAGIC, 60).quest(2, QuestState.IN_PROGRESS).questPoints = 49;
		RequirementCheck check = check(1);
		assertEquals(RequirementCheck.Status.BLOCKED, check.getStatus());
		assertEquals(List.of("70 Agility (boostable)", "50 quest points", "Earlier"), texts(check));
		assertEquals("you have 66", check.getMissing().get(0).getDetail());
	}

	@Test
	public void startedQuestIsNotBlockedButKeepsWhatIsMissing()
	{
		data.level(Skill.AGILITY, 66).level(Skill.MAGIC, 60).quest(1, QuestState.IN_PROGRESS)
			.quest(2, QuestState.FINISHED).questPoints = 50;
		RequirementCheck check = check(1);
		assertEquals(RequirementCheck.Status.STARTED, check.getStatus());
		assertEquals(List.of("70 Agility (boostable)"), texts(check));

		data.quest(1, QuestState.NOT_STARTED);
		assertEquals(RequirementCheck.Status.BLOCKED, check(1).getStatus());

		// Är allt uppfyllt gör det ingen skillnad att questet är påbörjat.
		data.level(Skill.AGILITY, 70).quest(1, QuestState.IN_PROGRESS);
		assertSame(RequirementCheck.MET, check(1));
	}

	@Test
	public void unknownBeforeLoginIsNotClaimedAsMet()
	{
		RequirementCheck check = check(1);
		assertEquals(RequirementCheck.Status.UNVERIFIED, check.getStatus());
		assertEquals(List.of("70 Agility (boostable)", "60 Magic", "50 quest points", "Earlier"), check.getUnknown());
	}

	@Test
	public void oneKnownMissingRequirementBlocksEvenWhenTheRestIsUnknown()
	{
		data.level(Skill.MAGIC, 1);
		RequirementCheck check = check(1);
		assertEquals(RequirementCheck.Status.BLOCKED, check.getStatus());
		assertEquals(List.of("60 Magic"), texts(check));
	}

	@Test
	public void questWithoutDataIsUnverified()
	{
		assertEquals(RequirementCheck.Status.UNVERIFIED, check(99).getStatus());
	}

	@Test
	public void questWithoutRequirementsIsMet()
	{
		assertSame(RequirementCheck.MET, check(2));
	}

	@Test
	public void partialRequirements()
	{
		data.quest(2, QuestState.NOT_STARTED);
		assertEquals(List.of("Started Earlier"), texts(check(3)));
		data.quest(2, QuestState.IN_PROGRESS);
		assertSame(RequirementCheck.MET, check(3));
		// Hur långt man kommit i ett påbörjat quest går inte att läsa.
		assertEquals(RequirementCheck.Status.UNVERIFIED, check(4).getStatus());
		data.quest(2, QuestState.FINISHED);
		assertSame(RequirementCheck.MET, check(4));
	}

	@Test
	public void completedQuestGoalCountsWhenTheGameHasNotSaid()
	{
		Goal earlier = new Goal("");
		earlier.setRequirement(new QuestRequirement(2, "Earlier"));
		earlier.markCompleted(true, 1L);
		tree.add(null, earlier);
		data.level(Skill.AGILITY, 70).level(Skill.MAGIC, 60).questPoints = 50;
		assertSame(RequirementCheck.MET, check(1));

		// Spelet vinner när det är läst.
		data.quest(2, QuestState.NOT_STARTED);
		assertEquals(List.of("Earlier"), texts(check(1)));
	}

	@Test
	public void levelGoalTickedByHandCoversOnlyBoostableRequirements()
	{
		data.level(Skill.AGILITY, 66).level(Skill.MAGIC, 59).quest(2, QuestState.FINISHED).questPoints = 50;
		for (Skill skill : List.of(Skill.AGILITY, Skill.MAGIC))
		{
			Goal goal = new Goal("");
			goal.setRequirement(SkillRequirement.level(skill, 70));
			goal.markCompleted(true, 1L);
			tree.add(null, goal);
		}
		assertEquals(List.of("60 Magic"), texts(check(1)));
	}

	@Test
	public void otherGoalTypesAreNotChecked()
	{
		Goal goal = new Goal("");
		goal.setRequirement(SkillRequirement.level(Skill.AGILITY, 70));
		assertSame(RequirementCheck.NOT_APPLICABLE, new QuestReadiness(db, data, tree).apply(goal));
	}

	@Test
	public void earlierQuestsAreReadFromTheGame()
	{
		Goal goal = new Goal("");
		goal.setRequirement(new QuestRequirement(1, "Main"));
		tree.add(null, goal);
		assertEquals(Set.of(1, 2), watched());

		goal.markCompleted(true, 1L);
		assertEquals(Set.of(1), watched());
	}

	private Set<Integer> watched()
	{
		return WatchedAchievements.from(tree, id -> QuestReadiness.prerequisites(db, id)).getQuestIds();
	}

	private RequirementCheck check(int questId)
	{
		Goal goal = new Goal("");
		goal.setRequirement(new QuestRequirement(questId, "Quest"));
		return new QuestReadiness(db, data, tree).apply(goal);
	}

	private static List<String> texts(RequirementCheck check)
	{
		return check.getMissing().stream().map(RequirementCheck.Missing::getText).collect(Collectors.toList());
	}

	private static class FakeData implements GameData
	{
		private final Map<Skill, Long> xp = new EnumMap<>(Skill.class);
		private final Map<Integer, QuestState> quests = new HashMap<>();
		private int questPoints = -1;

		private FakeData level(Skill skill, int level)
		{
			xp.put(skill, (long) Experience.getXpForLevel(level));
			return this;
		}

		private FakeData quest(int id, QuestState state)
		{
			quests.put(id, state);
			return this;
		}

		@Override
		public long getXp(Skill skill)
		{
			return xp.getOrDefault(skill, -1L);
		}

		@Override
		public int getQuestPoints()
		{
			return questPoints;
		}

		@Override
		public QuestState getQuestState(int questId)
		{
			return quests.get(questId);
		}
	}
}
