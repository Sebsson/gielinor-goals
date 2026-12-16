package com.gielinorgoals;

import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.PinnedGoals;
import com.gielinorgoals.model.SkillRequirement;
import com.gielinorgoals.tracking.InitialSync;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Skill;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * Fästa mål (issue #5): fästa, lossa, maxgräns, ordning, sparning per profil och automatisk
 * lossning av borttagna och klara mål.
 */
public class GoalManagerPinTest
{
	private static final String PROFILE = "profile";
	private static final String OTHER = "other";

	private final Map<String, String> stored = new HashMap<>();
	private GoalManager manager;
	private int changes;

	@Before
	public void setUp()
	{
		manager = newManager();
		manager.setListener(() -> changes++);
		manager.loadProfile(PROFILE);
	}

	private GoalManager newManager()
	{
		return new GoalManager(new GoalManager.Storage()
		{
			@Override
			public String get(String profileKey, String key)
			{
				return stored.get(profileKey + "." + key);
			}

			@Override
			public void set(String profileKey, String key, String value)
			{
				stored.put(profileKey + "." + key, value);
			}
		}, new Gson(), new InitialSync(() -> 1L));
	}

	@Test
	public void pinAndUnpin()
	{
		String id = addGoal("Blood runes");
		int before = changes;

		assertEquals(PinnedGoals.PinResult.PINNED, manager.pin(id));
		assertTrue(manager.isPinned(id));
		assertEquals(List.of(id), ids(manager.getPinnedGoals()));
		assertTrue("UI:t ska få veta att fästningen ändrats", changes > before);

		assertEquals(PinnedGoals.PinResult.ALREADY_PINNED, manager.pin(id));
		assertTrue(manager.unpin(id));
		assertFalse(manager.isPinned(id));
		assertFalse(manager.unpin(id));
	}

	@Test
	public void sixthPinIsRefused()
	{
		for (int i = 0; i < PinnedGoals.MAX; i++)
		{
			assertEquals(PinnedGoals.PinResult.PINNED, manager.pin(addGoal("Goal " + i)));
		}
		assertFalse(manager.canPinMore());
		String sixth = addGoal("Sixth");
		assertEquals(PinnedGoals.PinResult.LIMIT_REACHED, manager.pin(sixth));
		assertFalse(manager.isPinned(sixth));
		assertEquals(PinnedGoals.MAX, manager.getPinnedGoals().size());
	}

	@Test
	public void completedAndMissingGoalsCannotBePinned()
	{
		String done = addGoal("Done");
		manager.setCompleted(done, true);
		assertEquals(PinnedGoals.PinResult.COMPLETED, manager.pin(done));
		assertEquals(PinnedGoals.PinResult.UNAVAILABLE, manager.pin("missing"));
	}

	@Test
	public void orderCanBeChangedAndIsSaved()
	{
		String a = addGoal("A");
		String b = addGoal("B");
		String c = addGoal("C");
		manager.pin(a);
		manager.pin(b);
		manager.pin(c);

		assertTrue(manager.movePin(c, -2));
		assertFalse(manager.movePin(c, -1));
		assertEquals(List.of(c, a, b), ids(manager.getPinnedGoals()));

		manager.loadProfile(PROFILE);
		assertEquals(List.of(c, a, b), ids(manager.getPinnedGoals()));
	}

	@Test
	public void pinsAreKeptPerProfileAcrossRestart()
	{
		String mine = addGoal("Mine");
		manager.pin(mine);

		manager.loadProfile(OTHER);
		assertTrue(manager.getPinnedGoals().isEmpty());
		String theirs = addGoal("Theirs");
		manager.pin(theirs);

		// Ny instans = omstart av klienten.
		GoalManager restarted = newManager();
		restarted.loadProfile(PROFILE);
		assertEquals(List.of(mine), ids(restarted.getPinnedGoals()));
		restarted.loadProfile(OTHER);
		assertEquals(List.of(theirs), ids(restarted.getPinnedGoals()));

		restarted.unload();
		assertTrue(restarted.getPinnedGoals().isEmpty());
	}

	@Test
	public void removedGoalIsUnpinned()
	{
		String id = addGoal("Blood runes");
		manager.pin(id);

		manager.removeGoal(id);

		assertFalse(manager.isPinned(id));
		manager.loadProfile(PROFILE);
		assertTrue(manager.getPinnedGoals().isEmpty());
	}

	@Test
	public void removedParentUnpinsRemovedChildren()
	{
		manager.addGoal(null, "Parent", null, null);
		Goal parent = manager.getTree().getRoots().get(0);
		manager.addGoal(parent.getId(), "Child", null, null);
		String child = manager.getTree().getChildren(parent).get(0).getId();
		manager.pin(child);

		// Delmålet hade bara den här föräldern och försvinner med den.
		manager.removeGoal(parent.getId());

		assertEquals(null, manager.getTree().find(child));
		assertFalse(manager.isPinned(child));
	}

	@Test
	public void completedGoalIsUnpinnedWhenConfigOn()
	{
		manager.addGoal(null, "", null, SkillRequirement.level(Skill.COOKING, 70));
		String id = manager.getTree().getRoots().get(0).getId();
		manager.updateGameData(PROFILE, cookingXp(0));
		manager.pin(id);

		manager.updateGameData(PROFILE, cookingXp(1_000_000));

		assertTrue(manager.getTree().find(id).isCompleted());
		assertFalse(manager.isPinned(id));
		manager.loadProfile(PROFILE);
		assertFalse(manager.isPinned(id));
	}

	@Test
	public void completedGoalStaysPinnedWhenConfigOff()
	{
		manager.setUnpinCompleted(false);
		manager.addGoal(null, "", null, SkillRequirement.level(Skill.COOKING, 70));
		String id = manager.getTree().getRoots().get(0).getId();
		manager.updateGameData(PROFILE, cookingXp(0));
		manager.pin(id);

		manager.updateGameData(PROFILE, cookingXp(1_000_000));

		assertTrue(manager.getTree().find(id).isCompleted());
		assertTrue(manager.isPinned(id));

		// Slås config på efteråt lossas det klara målet direkt och det sparas.
		manager.setUnpinCompleted(true);
		assertFalse(manager.isPinned(id));
		manager.loadProfile(PROFILE);
		assertFalse(manager.isPinned(id));
	}

	@Test
	public void manuallyTickedGoalIsUnpinnedWhenConfigOn()
	{
		String id = addGoal("Fire cape");
		manager.pin(id);

		manager.setCompleted(id, true);

		assertFalse(manager.isPinned(id));
	}

	@Test
	public void nothingChangesWithoutProfile()
	{
		manager.unload();
		assertEquals(PinnedGoals.PinResult.UNAVAILABLE, manager.pin("x"));
		assertFalse(manager.unpin("x"));
		assertFalse(manager.movePin("x", 1));
	}

	private String addGoal(String title)
	{
		manager.addGoal(null, title, null, null);
		List<Goal> roots = manager.getTree().getRoots();
		return roots.get(roots.size() - 1).getId();
	}

	private static List<String> ids(List<Goal> goals)
	{
		List<String> ids = new ArrayList<>();
		goals.forEach(goal -> ids.add(goal.getId()));
		return ids;
	}

	private static GameData cookingXp(long xp)
	{
		return skill -> skill == Skill.COOKING ? xp : 0;
	}
}
