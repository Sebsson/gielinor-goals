package com.gielinorgoals.ui;

import com.gielinorgoals.GielinorGoalsConfig;
import com.gielinorgoals.GoalManager;
import com.gielinorgoals.ReadyGoalsSource;
import com.gielinorgoals.TestGoalManagers;
import com.gielinorgoals.model.CollectionLogItemRequirement;
import com.gielinorgoals.model.DropSource;
import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.model.NextGoals;
import com.gielinorgoals.model.QuestRequirement;
import com.gielinorgoals.model.Requirement;
import com.gielinorgoals.model.SkillRequirement;
import com.gielinorgoals.template.QuestRequirementsDb;
import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import net.runelite.api.Experience;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

public class ReadyTabTest
{
	private static final String PROFILE = "profile";

	private GoalManager manager;
	private ReadyGoalsSource source;
	private ReadyTab tab;
	private final List<String> shownInActive = new ArrayList<>();

	@Before
	public void setUp()
	{
		manager = TestGoalManagers.inMemory(PROFILE);
		source = new ReadyGoalsSource(manager, QuestRequirementsDb.load(new Gson()));
		tab = new ReadyTab(manager, source, null, (goal, label) ->
		{
		}, shownInActive::add);
	}

	@Test
	public void rowsAreUpdatedInPlaceWhenOnlyProgressChanges()
	{
		add("Agility", SkillRequirement.level(Skill.AGILITY, 70));
		add("Manual", null);
		play(60);
		tab.refresh();
		Component[] before = tab.getListPanel().getComponents();

		manager.updateGameData(PROFILE, data(61));
		tab.refresh();
		Component[] after = tab.getListPanel().getComponents();
		assertEquals(before.length, after.length);
		for (int i = 0; i < before.length; i++)
		{
			assertSame(before[i], after[i]);
		}
	}

	@Test
	public void unchangedRowsAreReusedWhenAnotherGoalChanges()
	{
		Goal first = add("First", null);
		Goal second = add("Second", null);
		tab.refresh();
		ReadyRow firstRow = row(first);
		ReadyRow secondRow = row(second);

		manager.editGoal(first.getId(), "Renamed", null, null);
		tab.refresh();
		assertNotSame(firstRow, row(first));
		assertSame(secondRow, row(second));

		manager.setCompleted(first.getId(), true);
		tab.refresh();
		assertNull(row(first));
		assertSame(secondRow, row(second));
	}

	@Test
	public void blockedQuestsStartCollapsed()
	{
		Goal quest = add("", new QuestRequirement(Quest.REGICIDE.getId(), Quest.REGICIDE.getName()));
		play(1);
		tab.refresh();
		assertEquals(List.of("+ Blocked quests (1)"), headers());
		assertNull(row(quest));
		assertTrue(tab.getStatusText().contains("Nothing is ready"));

		tab.toggle("Blocked quests");
		assertEquals(List.of("- Blocked quests (1)"), headers());
		assertTrue(row(quest).getToolTipText().contains("56 Agility"));
		assertTrue(row(quest).getToolTipText().contains("you have 1"));
	}

	@Test
	public void startedQuestIsReadyEverywhereAndShowsWhatIsMissing()
	{
		Goal quest = add("", new QuestRequirement(Quest.REGICIDE.getId(), Quest.REGICIDE.getName()));
		manager.updateGameData(PROFILE, data(1, QuestState.IN_PROGRESS));
		tab.refresh();

		assertEquals(List.of("- Quests (1)"), headers());
		List<String> texts = new ArrayList<>();
		texts(row(quest), texts);
		assertTrue(texts.toString(), texts.stream().anyMatch(text -> text.contains("Needs 10 Crafting, 56 Agility (boostable)")));
		assertTrue(texts.toString(), texts.stream().anyMatch(text -> text.contains("In progress")));
		assertTrue(row(quest).getToolTipText().contains("you have 1"));

		assertEquals("Next goal", NextGoals.view(source.get(), manager::getProgress, 5).getTitle());
		assertEquals(List.of(quest), NextGoals.selectGoals(source.get(), 5));
	}

	private static String visibleTexts(ReadyRow row)
	{
		List<String> texts = new ArrayList<>();
		texts(row, texts);
		return String.join("\n", texts);
	}

	private static void texts(Container container, List<String> texts)
	{
		for (Component component : container.getComponents())
		{
			if (component instanceof JLabel && ((JLabel) component).getText() != null)
			{
				texts.add(((JLabel) component).getText());
			}
			if (component instanceof Container)
			{
				texts((Container) component, texts);
			}
		}
	}

	@Test
	public void unreadLogPageShowsHowToReadItUntilItIsRead()
	{
		DropSource source = DropSource.npc("Zulrah", 1024);
		manager.addGoal(null, "", null, new CollectionLogItemRequirement(1, "Tanzanite fang"), false, source);
		manager.setCounter(source.counterKey(), 500);
		Goal goal = manager.getTree().getRoots().get(0);
		manager.updateGameData(PROFILE, logData(null));
		tab.refresh();
		ReadyRow row = row(goal);
		assertEquals(List.of("- Collection log (1)"), headers());
		assertTrue(row.getToolTipText().contains("Open this item's page in your collection log"));
		assertFalse(visibleTexts(row).contains("500 kc"));

		// Samma rad uppdateras när sidan läses; då är torrhetsmätaren inte längre missvisande.
		manager.updateGameData(PROFILE, logData(false));
		tab.refresh();
		assertSame(row, row(goal));
		assertFalse(row.getToolTipText().contains("Not read yet"));
		assertTrue(visibleTexts(row).contains("500 kc"));
	}

	@Test
	public void storedItemsShowTheCheckHint()
	{
		Goal goal = add("", new ItemRequirement(ItemID.COAL, "Coal", 100, false));
		play(1);
		tab.refresh();
		assertTrue(row(goal).getToolTipText().contains("Use Check on your coal bag"));
	}

	@Test
	public void groupsCanBeCollapsed()
	{
		Goal goal = add("Manual", null);
		tab.refresh();
		assertNotNull(row(goal));
		tab.toggle("Other");
		assertNull(row(goal));
		assertEquals(List.of("+ Other (1)"), headers());
	}

	@Test
	public void uncheckedQuestsAreShownWithoutClaimingTheyAreChecked()
	{
		Goal quest = add("", new QuestRequirement(Quest.REGICIDE.getId(), Quest.REGICIDE.getName()));
		tab.refresh();
		assertNotNull(row(quest));
		assertTrue(tab.getStatusText().contains("not checked yet"));
		assertTrue(row(quest).getToolTipText().contains("Not checked"));
		assertFalse(row(quest).getToolTipText().contains("are met"));
	}

	@Test
	public void emptyStatesAreDifferent()
	{
		tab.refresh();
		assertTrue(tab.getStatusText().contains("No goals yet"));
		Goal goal = add("Goal", null);
		tab.refresh();
		assertNull(tab.getStatusText());
		manager.setCompleted(goal.getId(), true);
		tab.refresh();
		assertTrue(tab.getStatusText().contains("done"));
	}

	@Test
	public void unreadableGoalsAreNotCalledNoGoals()
	{
		GoalManager corrupt = TestGoalManagers.withSaved(PROFILE, "{broken");
		ReadyTab corruptTab = new ReadyTab(corrupt, new ReadyGoalsSource(corrupt, QuestRequirementsDb.load(new Gson())),
			null, (goal, label) ->
		{
		}, id ->
		{
		});
		corruptTab.refresh();
		assertTrue(corruptTab.getStatusText().contains("could not be read"));
	}

	@Test
	public void menuIsTheSameAsInActiveWithAJump()
	{
		Goal goal = add("Goal", null);
		tab.refresh();
		List<String> menu = items(row(goal).menu());
		assertEquals("Show in Active", menu.remove(0));
		assertEquals(items(new GoalActions(tab, goal, manager.getTree(), manager, null)
			.menu(GoalActions.Context.panel(null, null))), menu);
		assertTrue(menu.contains("Pin to screen"));
		assertTrue(menu.contains("Show on map"));

		((JMenuItem) row(goal).menu().getComponent(0)).doClick();
		assertEquals(List.of(goal.getId()), shownInActive);
	}

	@Test
	public void panelShowsTheCountAndJumpsToActive()
	{
		Goal parent = add("Parent", null);
		manager.addGoal(parent.getId(), "Child", null, null);
		manager.toggleExpanded(parent.getId());
		GielinorGoalsPanel panel = panel(manager, source);
		MaterialTabGroup tabs = find(panel, MaterialTabGroup.class);
		MaterialTab ready = (MaterialTab) tabs.getComponent(1);
		assertEquals("Ready (1)", ready.getText());
		// Flikraden får plats på en rad i panelens bredd, även med tresiffrigt antal.
		ready.setText("Ready (188)");
		assertTrue("tabs " + tabs.getPreferredSize().width, tabs.getPreferredSize().width <= 225 - 20);
		ready.setText("Ready (1)");

		tabs.select(ready);
		ReadyRow row = find(panel, ReadyRow.class);
		assertNotNull(row);
		((JMenuItem) row.menu().getComponent(0)).doClick();
		assertTrue(((MaterialTab) tabs.getComponent(0)).isSelected());
		assertTrue(parent.isExpanded());

		// Är fliken inte framme uppdateras bara antalet.
		add("Another", null);
		panel.rebuild();
		assertEquals("Ready (2)", ready.getText());
	}

	static GielinorGoalsPanel panel(GoalManager manager, ReadyGoalsSource source)
	{
		GoalIcons icons = new GoalIcons(null, null, null)
		{
			@Override
			public void apply(Goal goal, JLabel label)
			{
			}
		};
		DialogServices services = new DialogServices(null, null, null, icons, manager, null, null, null, null, null, null,
			null);
		return new GielinorGoalsPanel(manager, new GielinorGoalsConfig()
		{
		}, null, services, null, source);
	}

	private Goal add(String title, Requirement requirement)
	{
		manager.addGoal(null, title, null, requirement);
		List<Goal> roots = manager.getTree().getRoots();
		return roots.get(roots.size() - 1);
	}

	private void play(int level)
	{
		manager.updateGameData(PROFILE, data(level));
	}

	// Samma nivå i allt, inga quests gjorda.
	static GameData data(int level)
	{
		return data(level, QuestState.NOT_STARTED);
	}

	private static GameData logData(Boolean logged)
	{
		return new GameData()
		{
			@Override
			public long getXp(Skill skill)
			{
				return 0;
			}

			@Override
			public Boolean isCollectionLogged(int itemId)
			{
				return logged;
			}
		};
	}

	private static GameData data(int level, QuestState quests)
	{
		return new GameData()
		{
			@Override
			public long getXp(Skill skill)
			{
				return Experience.getXpForLevel(level);
			}

			@Override
			public int getQuestPoints()
			{
				return 0;
			}

			@Override
			public QuestState getQuestState(int questId)
			{
				return quests;
			}
		};
	}

	private ReadyRow row(Goal goal)
	{
		for (Component component : tab.getListPanel().getComponents())
		{
			if (component instanceof ReadyRow && ((ReadyRow) component).getModel().getGoal() == goal)
			{
				return (ReadyRow) component;
			}
		}
		return null;
	}

	private List<String> headers()
	{
		List<String> headers = new ArrayList<>();
		for (Component component : tab.getListPanel().getComponents())
		{
			if (component instanceof JLabel)
			{
				headers.add(((JLabel) component).getText());
			}
		}
		return headers;
	}

	private static List<String> items(JPopupMenu menu)
	{
		List<String> items = new ArrayList<>();
		for (Component component : menu.getComponents())
		{
			if (component instanceof JMenuItem)
			{
				items.add(((JMenuItem) component).getText());
			}
		}
		return items;
	}

	static <T extends Component> T find(Container container, Class<T> type)
	{
		for (Component component : container.getComponents())
		{
			if (type.isInstance(component))
			{
				return type.cast(component);
			}
			T nested = component instanceof Container ? find((Container) component, type) : null;
			if (nested != null)
			{
				return nested;
			}
		}
		return null;
	}
}
