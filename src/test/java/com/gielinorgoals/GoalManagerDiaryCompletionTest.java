package com.gielinorgoals;

import com.gielinorgoals.model.DiaryArea;
import com.gielinorgoals.model.DiaryRequirement;
import com.gielinorgoals.model.DiaryTier;
import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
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
 * Defekt D3: ett diary-delmål som klaras under spel ska annonseras med exakt datum,
 * även om det tidigare har bockats av och avmarkerats manuellt.
 */
public class GoalManagerDiaryCompletionTest
{
	private static final String PROFILE = "profile";
	private static final DiaryRequirement KARAMJA_ELITE = new DiaryRequirement(DiaryArea.KARAMJA, DiaryTier.ELITE);

	private long now = 1_000_000L;
	private final Map<String, String> stored = new HashMap<>();
	private final List<List<Goal>> announced = new ArrayList<>();
	private InitialSync initialSync;
	private GoalManager manager;
	private Goal parent;
	private Goal elite;

	@Before
	public void setUp()
	{
		initialSync = new InitialSync(() -> now);
		manager = new GoalManager(new GoalManager.Storage()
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
		}, new Gson(), initialSync);
		manager.setCompletionListener(announced::add);
		manager.loadProfile(PROFILE);

		// Som i Achievement diary cape-mallen: ett aggregat utan eget krav med diary-nivån som delmål.
		manager.addGoal(null, "Karamja diary", null, null, true);
		parent = manager.getTree().getRoots().get(0);
		manager.addGoal(parent.getId(), "", null, KARAMJA_ELITE);
		elite = manager.getTree().getChildren(parent).get(0);

		// Inloggning: första synken läser diaryn som ej klar, och fönstret går ut.
		initialSync.start();
		manager.updateGameData(PROFILE, karamjaElite(false, 3));
		now += InitialSync.WINDOW_MS;
	}

	@Test
	public void diaryCompletedInGameIsAnnouncedWithExactDate()
	{
		manager.updateGameData(PROFILE, karamjaElite(false, 4));
		manager.updateGameData(PROFILE, karamjaElite(true, 5));

		assertCompletedLive();
	}

	@Test
	public void diaryTickedAndUntickedManuallyIsAnnouncedWhenCompletedInGame()
	{
		manager.setCompleted(elite.getId(), true);
		manager.setCompleted(elite.getId(), false);
		assertFalse(elite.isCompleted());
		assertFalse(parent.isCompleted());
		// Den manuella bocken gav räknarmålet en egen popup; här gäller bara det som kommer sedan.
		announced.clear();

		// Fler ticks medan man spelar, sedan klaras diaryn.
		manager.updateGameData(PROFILE, karamjaElite(false, 4));
		manager.updateGameData(PROFILE, karamjaElite(true, 5));

		assertCompletedLive();
	}

	@Test
	public void diaryTickedAndUntickedWithoutNewGameDataIsAnnouncedWhenCompletedInGame()
	{
		manager.setCompleted(elite.getId(), true);
		manager.setCompleted(elite.getId(), false);
		announced.clear();

		manager.updateGameData(PROFILE, karamjaElite(true, 5));

		assertCompletedLive();
	}

	@Test
	public void untickingSubGoalReopensCounterParent()
	{
		manager.setCompleted(elite.getId(), true);
		assertTrue(parent.isCompleted());

		manager.setCompleted(elite.getId(), false);

		assertFalse(parent.isCompleted());
		assertEquals("0/1", manager.getProgress(parent.getId()).getLabel());
	}

	@Test
	public void untickingReopensNestedCounters()
	{
		manager.addGoal(null, "Achievement diary cape", null, null, true);
		Goal cape = manager.getTree().getRoots().get(1);
		manager.link(cape.getId(), parent.getId());
		manager.setCompleted(elite.getId(), true);
		assertTrue(cape.isCompleted());

		manager.setCompleted(elite.getId(), false);

		assertFalse(parent.isCompleted());
		assertFalse(cape.isCompleted());
	}

	@Test
	public void untickingDoesNotReopenGoalsWithOwnRequirementOrDoneWhen()
	{
		manager.addGoal(null, "Manual parent", null, null);
		Goal manual = manager.getTree().getRoots().get(1);
		manager.addGoal(manual.getId(), "Manual child", null, null);
		Goal child = manager.getTree().getChildren(manual).get(0);
		manager.link(parent.getId(), child.getId());
		parent.setDoneWhen(List.of("quest:17"));
		manager.setCompleted(manual.getId(), true);
		manager.setCompleted(child.getId(), true);
		manager.setCompleted(parent.getId(), true);

		manager.setCompleted(child.getId(), false);

		// Ett mål som inte är räknarmål, och ett räknarmål med doneWhen, rörs inte.
		assertTrue(manual.isCompleted());
		assertTrue(parent.isCompleted());
	}

	@Test
	public void untickingSubGoalAlreadyMetInGameLeavesParentAlone()
	{
		manager.updateGameData(PROFILE, karamjaElite(true, 5));
		assertTrue(parent.isCompleted());
		Long parentDate = parent.getCompletedAt();
		announced.clear();
		now += 60_000;

		manager.setCompleted(elite.getId(), false);

		// Delmålet klaras direkt igen, tyst; föräldern rörs inte.
		assertTrue(elite.isCompleted());
		assertTrue(elite.isCompletedAtApprox());
		assertTrue(parent.isCompleted());
		assertFalse(parent.isCompletedAtApprox());
		assertEquals(parentDate, parent.getCompletedAt());
		assertTrue(announced.isEmpty());
	}

	@Test
	public void diaryCompletedOfflineIsQuietWithApproxDateAtLogin()
	{
		// Ny inloggning; diaryn klarades medan pluginet inte såg det.
		initialSync.start();
		manager.updateGameData(PROFILE, karamjaElite(true, 5));

		assertTrue(elite.isCompletedAtApprox());
		assertTrue(parent.isCompletedAtApprox());
		assertTrue(announced.stream().allMatch(batch -> batch.stream().allMatch(Goal::isCompletedAtApprox)));
	}

	private void assertCompletedLive()
	{
		assertTrue(elite.isCompleted());
		assertFalse(elite.isCompletedAtApprox());
		assertTrue(parent.isCompleted());
		assertFalse(parent.isCompletedAtApprox());
		assertEquals(List.of(List.of(elite, parent)), announced);
	}

	private static GameData karamjaElite(boolean complete, int tasks)
	{
		return new GameData()
		{
			@Override
			public long getXp(Skill skill)
			{
				return 0;
			}

			@Override
			public int getVarbit(int varbitId)
			{
				if (varbitId == KARAMJA_ELITE.varbit())
				{
					return complete ? 1 : 0;
				}
				if (varbitId == KARAMJA_ELITE.countVarbit())
				{
					return tasks;
				}
				return -1;
			}
		};
	}
}
