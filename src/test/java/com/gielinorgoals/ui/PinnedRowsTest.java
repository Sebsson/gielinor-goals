package com.gielinorgoals.ui;

import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalProgress;
import com.gielinorgoals.model.GoalTree;
import com.gielinorgoals.model.SkillRequirement;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.model.KillCountRequirement;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class PinnedRowsTest
{
	private final GoalTree tree = new GoalTree();

	@Test
	public void unreadCollectionLogGoalSaysHowToReadIt()
	{
		Goal fang = add(new Goal(""), new com.gielinorgoals.model.CollectionLogItemRequirement(12922, "Tanzanite fang"));
		assertTrue(PinnedRows.row(fang, tree, id -> null, key -> -1).getTooltip().contains("Open this item's page"));
		assertFalse(PinnedRows.row(fang, tree, id -> new GoalProgress(0, 1, false, "Not logged"), key -> -1)
			.getTooltip().contains("Not read yet"));
	}

	@Test
	public void itemGoalShowsExactNumbers()
	{
		Goal runes = add(new Goal(""), new ItemRequirement(ItemID.BLOODRUNE, "Blood rune", 5000, false));
		PinnedRow row = PinnedRows.row(runes, tree,
			id -> new GoalProgress(1240, 5000, false, "1240/5000"), key -> -1);

		assertEquals("1,240 / 5,000", row.getValue());
		assertEquals("24%", row.getShortValue());
		assertEquals(0.248, row.getFraction(), 1e-9);
		assertFalse(row.isCompleted());
		assertTrue(row.getExtraLines().isEmpty());
		assertTrue(row.getTooltip().contains("1,240 / 5,000"));
	}

	@Test
	public void dropGoalShowsDryMeter()
	{
		Goal fang = add(new Goal(""), new ItemRequirement(ItemID.MAGIC_FANG, "Tanzanite fang", 1, false));
		fang.setDropSource(DropSource.npc("Zulrah", 512));
		PinnedRow row = PinnedRows.row(fang, tree, id -> new GoalProgress(0, 1, false, "0/1"),
			key -> 300);

		assertEquals(1, row.getExtraLines().size());
		assertTrue(row.getExtraLines().get(0), row.getExtraLines().get(0).startsWith("300 kc"));
	}

	@Test
	public void killCountGoalShowsCount()
	{
		Goal kc = add(new Goal(""), KillCountRequirement.npc("Zulrah", 500));
		PinnedRow row = PinnedRows.row(kc, tree, id -> new GoalProgress(123, 500, false, "123 / 500 kc"), key -> 123);
		assertEquals("123 / 500 kc", row.getValue());
	}

	@Test
	public void unknownProgressHasNoValue()
	{
		Goal manual = add(new Goal("Fire cape"), null);
		PinnedRow row = PinnedRows.row(manual, tree, id -> null, key -> -1);
		assertNull(row.getValue());
		assertEquals("", row.getShortValue());
	}

	@Test
	public void completedGoalIsFull()
	{
		Goal done = add(new Goal("Done"), null);
		done.markCompleted(true, 1L);
		PinnedRow row = PinnedRows.row(done, tree, id -> null, key -> -1);
		assertTrue(row.isCompleted());
		assertEquals(1.0, row.getFraction(), 0);
		assertEquals("Done", row.getShortValue());
	}

	@Test
	public void counterGoalCountsSubGoals()
	{
		Goal parent = add(new Goal("Capes"), null);
		parent.setAggregate(true);
		Goal a = new Goal("A");
		a.markCompleted(true, 1L);
		tree.add(parent.getId(), a);
		tree.add(parent.getId(), new Goal("B"));

		PinnedRow row = PinnedRows.row(parent, tree, id -> null, key -> -1);
		assertEquals(0.5, row.getFraction(), 1e-9);
		assertEquals(PinnedRows.value(parent, com.gielinorgoals.model.GoalEvaluator.aggregateProgress(tree, parent)),
			row.getValue());
	}

	@Test
	public void levelGoalHasPercentButKeepsTheInfoBoxShort()
	{
		SkillRequirement prayer = SkillRequirement.level(Skill.PRAYER, 90);
		Goal goal = add(new Goal(""), prayer);
		GoalProgress progress = new GoalProgress(2_700_000, prayer.targetXp(), false, "83/90", true);
		PinnedRow row = PinnedRows.row(goal, tree, id -> progress, key -> -1);
		assertEquals("83/90 (50%)", row.getValue());
		assertEquals("83/90", row.getCompactValue());
		assertEquals("50%", row.getShortValue());

		// Avbockat för hand innan nivån är nådd.
		goal.markCompleted(true, 1L);
		row = PinnedRows.row(goal, tree, id -> progress, key -> -1);
		assertEquals("83/90", row.getValue());
		assertEquals("Done", row.getShortValue());
		assertFalse(row.getTooltip().contains("%"));
	}

	@Test
	public void percentIsDroppedWhenTheTitleNeedsTheSpace()
	{
		java.awt.FontMetrics metrics = new javax.swing.JLabel().getFontMetrics(
			net.runelite.client.ui.FontManager.getRunescapeFont());
		assertEquals("83/90 (50%)", PinnedGoalsOverlay.fitValue("90 Prayer", "83/90 (50%)", "83/90", 168, metrics));
		assertEquals("83/90", PinnedGoalsOverlay.fitValue("A much longer title for Prayer", "83/90 (50%)", "83/90", 168,
			metrics));
		assertEquals("1,240 / 5,000", PinnedGoalsOverlay.fitValue("A much longer title for Prayer", "1,240 / 5,000", null,
			168, metrics));
	}

	@Test
	public void buildKeepsOrder()
	{
		Goal a = add(new Goal("A"), null);
		Goal b = add(new Goal("B"), null);
		List<PinnedRow> rows = PinnedRows.build(List.of(b, a), tree, id -> null, key -> -1);
		assertEquals(List.of(b.getId(), a.getId()), List.of(rows.get(0).getGoalId(), rows.get(1).getGoalId()));
	}

	private Goal add(Goal goal, com.gielinorgoals.model.Requirement requirement)
	{
		goal.setRequirement(requirement);
		tree.add(null, goal);
		return goal;
	}
}
