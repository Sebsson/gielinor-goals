package com.gielinorgoals.template;

import com.gielinorgoals.model.CollectionLogCountRequirement;
import com.gielinorgoals.model.CollectionLogItemRequirement;
import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalTree;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.model.KillCountRequirement;
import com.gielinorgoals.model.Requirement;
import com.gielinorgoals.tracking.CollectionLogStructure;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.Skill;
import net.runelite.client.hiscore.HiscoreSkill;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Templates för collection loggen, med en påhittad men verklighetstrogen uppbyggnad.
 */
public class CollectionLogTemplatesTest
{
	private static final int FANG = 12922;
	private static final int JAR = 12936;
	private static final int VISAGE = 11286;
	private static final int BLACK_MASK = 8921;
	private static final int DRAGON_CLAWS = 13652;

	private final Gson gson = new Gson();
	// Byts i testerna när "spelet" ändrar loggen; null är utloggad.
	private CollectionLogStructure structure = structure(
		page(505, "Zulrah", FANG, JAR),
		page(503, "Vorkath", VISAGE),
		page(491, "King Black Dragon", VISAGE),
		page(507, "Chambers of Xeric", DRAGON_CLAWS),
		page(527, "Slayer", BLACK_MASK, VISAGE));
	private final TemplateCatalog catalog = new TemplateCatalog(gson, QuestRequirementsDb.load(gson),
		CombatAchievementSource.NONE, () -> structure, CustomTemplates.inMemory(gson));
	private final GoalTemplate template = catalog.find("collection-log-page");

	@Test
	public void pagesAreChoicesInAlphabeticalOrder()
	{
		TemplateParameter page = template.getParameters().get(0);
		assertEquals(List.of("Chambers of Xeric", "King Black Dragon", "Slayer", "Vorkath", "Zulrah"),
			page.getOptions().stream().map(TemplateParameter.Option::getLabel).collect(Collectors.toList()));
		assertEquals("507", page.getDefaultChoice());
	}

	@Test
	public void aPageWithOneActivityGetsKillCountAndItems()
	{
		TemplateNode root = build("505", 250);

		assertEquals("Collection log: Zulrah", root.getTitle());
		assertTrue(root.isAggregate());
		assertEquals(HiscoreSkill.ZULRAH, root.getIcon().hiscoreSkill());
		assertEquals(3, root.getChildren().size());
		assertTrue(KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 250)
			.isSameGoal(root.getChildren().get(0).getRequirement()));
		assertEquals("clog:" + FANG, root.getChildren().get(1).getKey());
	}

	@Test
	public void noKillCountGoalUnlessANumberIsGiven()
	{
		TemplateNode root = template.build(Map.of(), Map.of("page", "527"));

		assertEquals(build("527", 0).getChildren().size(), root.getChildren().size());
		assertTrue(root.getChildren().stream()
			.noneMatch(child -> child.getRequirement() instanceof KillCountRequirement));
	}

	@Test
	public void killCountCanBeLeftOutAndIsNeverGuessed()
	{
		assertEquals(2, build("505", 0).getChildren().size());
		// Flera svårighetsgrader, och ingen aktivitet alls.
		assertEquals(1, build("507", 100).getChildren().size());
		assertEquals(2, build("527", 100).getChildren().size());
	}

	@Test
	public void dropRatesComeFromTheOtherTemplatesAndOnlyOnTheRightPage()
	{
		DropSource fang = build("505", 0).getChildren().get(0).getDropSource();
		assertEquals("hiscore:ZULRAH", fang.counterKey());
		assertEquals(512, fang.getRate());
		assertNull("Ingen känd rate", build("505", 0).getChildren().get(1).getDropSource());

		// Raten gäller Vorkath, inte KBD eller Slayer-sidan.
		assertEquals("hiscore:VORKATH", build("503", 0).getChildren().get(0).getDropSource().counterKey());
		assertNull(build("491", 0).getChildren().get(0).getDropSource());
		TemplateNode slayer = build("527", 0);
		assertNull(slayer.getChildren().get(1).getDropSource());
		// En NPC-rate säger själv var föremålet kommer ifrån.
		assertEquals("npc:cave horror", slayer.getChildren().get(0).getDropSource().counterKey());
		// En sida med flera svårighetsgrader har ändå rätt aktivitet för raten.
		assertEquals("hiscore:CHAMBERS_OF_XERIC", build("507", 0).getChildren().get(0).getDropSource().counterKey());
	}

	@Test
	public void asksToLogInBeforeThePagesAreRead()
	{
		structure = null;
		TemplateParameter page = template.getParameters().get(0);
		assertEquals(1, page.getOptions().size());

		assertEquals(CollectionLogPageTemplate.NO_PAGES, message(Map.of("page", page.getDefaultChoice())));
		assertEquals(TemplateUnavailableException.LOG_IN, message(Map.of("page", "505")));
	}

	@Test
	public void aRemovedPageNeverBecomesAnotherPage()
	{
		assertEquals(CollectionLogPageTemplate.UNKNOWN_PAGE, message(Map.of("page", "999")));
	}

	@Test
	public void sameItemOnTwoPagesIsOneSharedGoal()
	{
		GoalTree tree = new GoalTree();
		Goal vorkath = insert(tree, "503").getRoot();
		TemplateInserter.Result second = insert(tree, "491");

		assertEquals(1, second.getLinked().size());
		Goal visage = second.getLinked().get(0);
		assertEquals(2, tree.getParents(visage.getId()).size());
		assertTrue(tree.getChildren(vorkath).contains(visage));
	}

	@Test
	public void anItemGoalIsNotTheSameAsALogGoal()
	{
		GoalTree tree = new GoalTree();
		Goal owned = new Goal("");
		owned.setRequirement(new ItemRequirement(FANG, "Tanzanite fang", 1, true));
		tree.add(null, owned);

		assertTrue(insert(tree, "505").getLinked().isEmpty());
	}

	@Test
	public void updateOffersItemsTheGameAddsToThePage()
	{
		GoalTree tree = new GoalTree();
		Goal root = insert(tree, "505").getRoot();
		TemplateUpdates updates = new TemplateUpdates(catalog, QuestRequirementsDb.load(gson));
		assertTrue(plan(updates, tree, root).isEmpty());

		// Nytt föremål, nytt sidnamn och en ny sida före.
		structure = structure(page(400, "Aardvark", 1), page(505, "Zulrah (new)", FANG, 777, JAR));
		TemplateUpdates.Plan plan = plan(updates, tree, root);

		assertEquals(List.of("clog:777"), plan.getAdditions().stream().map(addition -> addition.getNode().getKey())
			.collect(Collectors.toList()));
		assertTrue(plan.getChanges().isEmpty());
		TemplateInserter.insertUnder(tree, root, List.of(plan.getAdditions().get(0).getNode()));
		assertTrue(plan(updates, tree, root).getAdditions().isEmpty());
	}

	@Test
	public void updateSuggestsRemovalButNeverWhenThePageIsGone()
	{
		GoalTree tree = new GoalTree();
		Goal root = insert(tree, "505").getRoot();
		TemplateUpdates updates = new TemplateUpdates(catalog, QuestRequirementsDb.load(gson));

		structure = structure(page(505, "Zulrah", FANG));
		assertEquals(1, plan(updates, tree, root).getRemoved().size());

		structure = structure(page(503, "Vorkath", VISAGE));
		List<TemplateBuilder.Result> results = new ArrayList<>();
		updates.rebuildAsync(root, new TemplateBuilder(Runnable::run, Runnable::run), results::add);
		assertFalse(results.get(0).isReady());
	}

	@Test
	public void previewShowsLoggedMissingAndUnread()
	{
		TemplateNode root = build("505", 0);
		TemplateNode fang = root.getChildren().get(0);
		TemplateNode jar = root.getChildren().get(1);

		TemplatePlanner.Plan unread = TemplatePlanner.plan(new GoalTree(), root, data(Map.of()));
		assertEquals(2, unread.countUnread());
		assertTrue(unread.isUnread(fang));

		TemplatePlanner.Plan read = TemplatePlanner.plan(new GoalTree(), root, data(Map.of(FANG, true, JAR, false)));
		assertEquals(0, read.countUnread());
		assertTrue(read.isDone(fang));
		assertFalse(read.isDone(jar));
		assertTrue(read.summary(), read.summary().endsWith("1 already done"));

		// Urbockat räknas inte som oläst.
		fang.setIncluded(false);
		assertEquals(1, TemplatePlanner.plan(new GoalTree(), root, data(Map.of())).countUnread());
	}

	@Test
	public void dropSourceFollowsTheGoalAndTheExport()
	{
		GoalTree tree = new GoalTree();
		Goal root = insert(tree, "505").getRoot();
		Goal fang = tree.getChildren(root).stream()
			.filter(goal -> goal.getRequirement() instanceof CollectionLogItemRequirement).findFirst().get();
		assertNotNull(fang.getDropSource());

		JsonTemplate.FileSpec spec = TemplateExport.export(tree, root, "Mine", "", List.of()).getSpec();
		TemplateNode copy = JsonTemplate.from(spec).build(Map.of());
		assertEquals(fang.getDropSource(), copy.getChildren().stream().filter(node -> node.getKey().equals("clog:" + FANG))
			.findFirst().get().getDropSource());
	}

	@Test
	public void slotsTemplateIsOneCountGoal()
	{
		GoalTemplate slots = catalog.find("collection-log-slots");
		assertEquals(TemplateCategories.COLLECTION_LOG, slots.getCategory());
		assertFalse(slots.needsClientData());
		Requirement requirement = slots.build(Map.of("slots", 750)).getRequirement();
		assertTrue(new CollectionLogCountRequirement(750).isSameGoal(requirement));
		assertSame(CollectionLogCountRequirement.class, slots.build(Map.of()).getRequirement().getClass());
	}

	private TemplateNode build(String page, int killCount)
	{
		return template.build(Map.of("killCount", killCount), Map.of("page", page));
	}

	private String message(Map<String, String> choices)
	{
		List<TemplateBuilder.Result> results = new ArrayList<>();
		new TemplateBuilder(Runnable::run, Runnable::run).build(template, Map.of(), choices, results::add);
		return results.get(0).getMessage();
	}

	// Som dialogen: värdena sparas på roten.
	private TemplateInserter.Result insert(GoalTree tree, String page)
	{
		TemplateNode root = build(page, 100);
		root.setTemplateId(template.getId());
		root.setTemplateParams(Map.of("killCount", 100));
		root.setTemplateChoices(Map.of("page", page));
		return TemplateInserter.insert(tree, root);
	}

	private TemplateUpdates.Plan plan(TemplateUpdates updates, GoalTree tree, Goal root)
	{
		List<TemplateBuilder.Result> results = new ArrayList<>();
		updates.rebuildAsync(root, new TemplateBuilder(Runnable::run, Runnable::run), results::add);
		return updates.plan(tree, root, results.get(0).getNode());
	}

	private static CollectionLogStructure.Page page(int id, String name, Integer... items)
	{
		return new CollectionLogStructure.Page(id, "Tab", name, Arrays.asList(items));
	}

	private static CollectionLogStructure structure(CollectionLogStructure.Page... pages)
	{
		return new CollectionLogStructure(List.of(pages), Map.of(), id -> "Item " + id);
	}

	private static GameData data(Map<Integer, Boolean> logged)
	{
		return new GameData()
		{
			@Override
			public long getXp(Skill skill)
			{
				return -1;
			}

			@Override
			public Boolean isCollectionLogged(int itemId)
			{
				return logged.get(itemId);
			}
		};
	}
}
