package com.gielinorgoals;

import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalTree;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.model.TotalLevelRequirement;
import com.gielinorgoals.persistence.GoalSerializer;
import com.gielinorgoals.persistence.LoadResult;
import com.gielinorgoals.persistence.SchemaMigrator;
import com.gielinorgoals.template.ShareCodec;
import com.gielinorgoals.template.TemplateExport;
import com.gielinorgoals.template.TemplateNode;
import com.gielinorgoals.template.TemplateUpdates;
import com.google.gson.Gson;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.zip.GZIPInputStream;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * Slutdatum i sparad data, vid redigering, import, export och template-uppdatering (D53).
 */
public class GoalManagerDeadlineTest
{
	private static final LocalDate DAY = LocalDate.of(2026, 12, 31);

	private final Gson gson = new Gson();
	private final GoalSerializer serializer = new GoalSerializer(gson, new SchemaMigrator());
	private GoalManager manager;

	@Before
	public void setUp()
	{
		manager = TestGoalManagers.inMemory("profile");
	}

	@Test
	public void deadlineIsSavedAsIsoText()
	{
		Goal goal = add("Goal", DAY);
		String json = serializer.serialize(manager.getTree());
		assertTrue(json, json.contains("\"deadline\":\"2026-12-31\""));
		assertEquals(DAY, serializer.deserialize(json).getTree().find(goal.getId()).getDeadline());
	}

	@Test
	public void unreadableDeadlineOnlyLosesTheDate()
	{
		for (String broken : List.of("\"soon\"", "\"2026-02-30\"", "\"\"", "20261231", "true", "{\"year\":2026}",
			"[2026,12,31]", "null"))
		{
			LoadResult result = serializer.deserialize("{\"schemaVersion\":19,\"rootIds\":[\"a\",\"b\"],\"goals\":["
				+ "{\"id\":\"a\",\"title\":\"A\",\"childIds\":[],\"deadline\":" + broken + "},"
				+ "{\"id\":\"b\",\"title\":\"B\",\"childIds\":[],\"deadline\":\"2026-12-31\"}]}");
			assertEquals(broken, LoadResult.Status.OK, result.getStatus());
			assertEquals("A", result.getTree().find("a").getTitle());
			assertNull(broken, result.getTree().find("a").getDeadline());
			assertEquals(DAY, result.getTree().find("b").getDeadline());
		}
	}

	@Test
	public void editingOtherFieldsKeepsTheDeadline()
	{
		Goal goal = add("Goal", DAY);
		manager.editGoal(goal.getId(), "Renamed", "Note", new ItemRequirement(1, "Item", 1, false), true);
		assertEquals("Renamed", goal.getTitle());
		assertEquals(DAY, goal.getDeadline());

		manager.setDeadline(goal.getId(), DAY.plusDays(1));
		assertEquals(DAY.plusDays(1), goal.getDeadline());
		long revision = manager.getRevision();
		manager.setDeadline(goal.getId(), DAY.plusDays(1));
		assertEquals(revision, manager.getRevision());
		manager.setDeadline(goal.getId(), null);
		assertNull(goal.getDeadline());
	}

	@Test
	public void exportsNeverHaveTheDeadline() throws IOException
	{
		Goal root = add("Root", DAY);
		manager.addGoal(root.getId(), "Child", null, null, false, null, DAY);
		GoalTree tree = manager.getTree();
		ShareCodec codec = new ShareCodec(gson);
		for (String share : List.of(
			codec.encode(TemplateExport.export(tree, root, "Root", "", List.of()), ShareCodec.Kind.TEMPLATE),
			codec.encode(TemplateExport.exportAll(tree), ShareCodec.Kind.GOALS)))
		{
			byte[] packed = Base64.getDecoder().decode(share.substring("GG1:".length()));
			String json = new String(new GZIPInputStream(new ByteArrayInputStream(packed)).readAllBytes(),
				StandardCharsets.UTF_8);
			assertTrue(json, json.contains("Child"));
			assertFalse(json, json.contains("deadline") || json.contains("2026-12"));
		}
	}

	@Test
	public void importKeepsExistingDeadlinesAndAddsNone()
	{
		Goal root = add("Root", DAY);
		TemplateNode container = new TemplateNode("", null, false);
		container.add(new TemplateNode("Root", null, false).add(new TemplateNode("New", null, false)));
		manager.importGoals(container);

		assertEquals(1, manager.getTree().getRoots().size());
		assertEquals(DAY, root.getDeadline());
		assertNull(manager.getTree().getChildren(root).get(0).getDeadline());
	}

	@Test
	public void templateDeadlineGoesToTheRootOnly()
	{
		TemplateNode node = new TemplateNode("Plan", null, false).add(new TemplateNode("Part", null, false));
		node.setDeadline(DAY);
		Goal root = manager.insertTemplate(node).getRoot();
		assertEquals(DAY, root.getDeadline());
		assertNull(manager.getTree().getChildren(root).get(0).getDeadline());
	}

	@Test
	public void existingTemplateRootKeepsItsDeadline()
	{
		TotalLevelRequirement requirement = new TotalLevelRequirement(1500);
		manager.addGoal(null, "", null, requirement);
		Goal existing = manager.getTree().getRoots().get(0);
		TemplateNode node = TemplateNode.requirement(requirement);

		node.setDeadline(DAY);
		assertSame(existing, manager.insertTemplate(node).getRoot());
		assertEquals(DAY, existing.getDeadline());
		node.setDeadline(DAY.plusDays(5));
		manager.insertTemplate(node);
		assertEquals(DAY, existing.getDeadline());
		node.setDeadline(null);
		manager.insertTemplate(node);
		assertEquals(DAY, existing.getDeadline());
	}

	@Test
	public void templateUpdateKeepsTheDeadlineOfAReplacedGoal()
	{
		Goal root = add("Root", DAY);
		manager.addGoal(root.getId(), "Old", null, null, false, null, DAY.minusDays(1));
		Goal old = manager.getTree().getChildren(root).get(0);
		TemplateNode node = new TemplateNode("New", null, false).add(new TemplateNode("Below", null, false));

		manager.applyTemplateUpdate(root.getId(), List.of(new TemplateUpdates.Addition(node, root.getId(), old)),
			List.of(old.getId()), List.of());
		Goal replacement = manager.getTree().getChildren(root).get(0);
		assertEquals("New", replacement.getTitle());
		assertEquals(DAY.minusDays(1), replacement.getDeadline());
		assertNull(manager.getTree().getChildren(replacement).get(0).getDeadline());
		assertEquals(DAY, root.getDeadline());
	}

	@Test
	public void replacementThatIsAlreadyUnderTheParentTakesOverTheDeadline()
	{
		Goal root = add("Root", null);
		manager.addGoal(root.getId(), "Old", null, null, false, null, DAY);
		TotalLevelRequirement requirement = new TotalLevelRequirement(1500);
		manager.addGoal(root.getId(), "", null, requirement);
		Goal old = manager.getTree().getChildren(root).get(0);
		Goal existing = manager.getTree().getChildren(root).get(1);

		manager.applyTemplateUpdate(root.getId(),
			List.of(new TemplateUpdates.Addition(TemplateNode.requirement(requirement), root.getId(), old)),
			List.of(old.getId()), List.of());
		assertEquals(List.of(existing), manager.getTree().getChildren(root));
		assertEquals(DAY, existing.getDeadline());
	}

	private Goal add(String title, LocalDate deadline)
	{
		manager.addGoal(null, title, null, null, false, null, deadline);
		List<Goal> roots = manager.getTree().getRoots();
		return roots.get(roots.size() - 1);
	}
}
