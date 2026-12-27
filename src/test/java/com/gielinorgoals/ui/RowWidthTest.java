package com.gielinorgoals.ui;

import com.gielinorgoals.GoalManager;
import com.gielinorgoals.ReadyGoalsSource;
import com.gielinorgoals.TestGoalManagers;
import com.gielinorgoals.model.CollectionLogItemRequirement;
import com.gielinorgoals.model.DiaryArea;
import com.gielinorgoals.model.DiaryRequirement;
import com.gielinorgoals.model.DiaryTier;
import com.gielinorgoals.model.GameData;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.ItemRequirement;
import com.gielinorgoals.model.KillCountRequirement;
import com.gielinorgoals.model.Requirement;
import com.gielinorgoals.model.SkillRequirement;
import com.gielinorgoals.template.QuestRequirementsDb;
import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.ProgressBar;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import net.runelite.client.ui.laf.RuneLiteLAF;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * #26: inga rader i sidopanelens flikar får bli bredare än vyporten, och lång text ska
 * radbrytas eller kortas i stället för att sticka ut.
 */
public class RowWidthTest
{
	private static final String PROFILE = "profile";
	private static final String LONG = "Log: Lumberjack hat from the Forestry shop, bought with anima-infused bark";

	private GoalManager manager;
	private GielinorGoalsPanel panel;
	private MaterialTabGroup tabs;

	private LookAndFeel lookAndFeel;

	@Before
	public void setUp()
	{
		// Klientens tema har andra marginaler än Swings eget, och raderna blir smalare med det.
		lookAndFeel = UIManager.getLookAndFeel();
		RuneLiteLAF.setup();
		manager = TestGoalManagers.inMemory(PROFILE);
	}

	@After
	public void tearDown() throws UnsupportedLookAndFeelException
	{
		UIManager.setLookAndFeel(lookAndFeel);
	}

	@Test
	public void approximateCompletedRowWithLongTitleFitsTheViewport()
	{
		long threeDaysAgo = System.currentTimeMillis() - 3 * 24 * 60 * 60 * 1000L;
		Goal approx = add(null, LONG);
		approx.markCompleted(true, threeDaysAgo, true);
		Goal exact = add(null, "500 \u00d7 Oak logs");
		exact.markCompleted(true, threeDaysAgo, false);

		JScrollPane scroll = show(2);
		int viewport = scroll.getViewport().getWidth();
		assertTrue(viewport > 0);
		assertEquals(viewport, scroll.getViewport().getView().getWidth());

		JPanel row = rowWithText(scroll, "Lumberjack hat");
		assertNotNull(row);
		JLabel date = labelStartingWith(row, "\u2248 ", "~ ");
		assertNotNull("the row has an approximate date", date);
		assertTrue(date.getToolTipText().startsWith(date.getText()));
		assertTrue(date.getToolTipText().contains("found at login"));

		assertFitsWidth(row, viewport);
		assertTrue("preferred width " + row.getPreferredSize().width + " > " + viewport,
			row.getPreferredSize().width <= viewport);
		assertTextNotCut(row);
	}

	@Test
	public void noRowInAnyTabIsWiderThanTheViewport()
	{
		Goal root = add(null, LONG);
		Goal child = add(root.getId(), LONG + " (child)");
		add(child.getId(), LONG + " (grandchild)");
		add(null, "Short");
		Goal done = add(null, LONG + " (done)");
		done.markCompleted(true, System.currentTimeMillis(), true);
		manager.updateGameData(PROFILE, ReadyTabTest.data(60));

		for (int tab = 0; tab < 3; tab++)
		{
			JScrollPane scroll = show(tab);
			int viewport = scroll.getViewport().getWidth();
			assertTrue(viewport > 0);
			assertEquals("tab " + tab, viewport, scroll.getViewport().getView().getWidth());
			List<Component> rows = rows(scroll);
			assertFalse("tab " + tab + " has rows", rows.isEmpty());
			for (Component row : rows)
			{
				assertFitsWidth(row, viewport);
				assertTextNotCut(row);
			}
		}
	}

	/**
	 * Datumraderna och gruppernas rubriker (D53) får inte heller göra raderna bredare.
	 */
	@Test
	public void deadlinesFitTheViewport()
	{
		LocalDate today = LocalDate.of(2026, 12, 27);
		TestGoalManagers.setToday(manager, today.toString());
		Goal late = add(null, LONG);
		manager.setDeadline(late.getId(), LocalDate.of(2020, 9, 30));
		Goal child = add(late.getId(), LONG + " (child)");
		manager.setDeadline(child.getId(), LocalDate.of(2099, 9, 30));
		Goal grandchild = add(child.getId(), LONG + " (grandchild)",
			new ItemRequirement(ItemID.COAL, "Coal", 500, false));
		manager.setDeadline(grandchild.getId(), today);
		manager.setDeadline(add(null, "Far away").getId(), LocalDate.of(2099, 9, 30));
		for (int i = 0; i < 30; i++)
		{
			add(null, "Filler " + i);
		}
		manager.updateGameData(PROFILE, ReadyTabTest.data(60));

		JScrollPane scroll = show(0);
		assertTrue(scroll.getVerticalScrollBar().isVisible());
		int viewport = scroll.getViewport().getWidth();
		assertEquals(viewport, scroll.getViewport().getView().getWidth());
		Container list = (Container) ((Container) scroll.getViewport().getView()).getComponent(0);
		int headers = 0;
		for (Component component : list.getComponents())
		{
			assertFitsWidth(component, viewport);
			assertTextNotCut(component);
			headers += component instanceof WrappingLabel ? 1 : 0;
		}
		assertEquals(3, headers);
		assertNotNull(rowWithText(scroll, "Due 30 Sep 2020<br>2279 days overdue"));
		assertNotNull(rowWithText(scroll, "Due 27 Dec 2026<br>today"));
	}

	/**
	 * #28: hela texten i progressbaren ska synas, även med pinne, indrag och långa siffror.
	 */
	@Test
	public void progressBarTextIsNotCut()
	{
		add(null, "Bones", new ItemRequirement(ItemID.BONES, "Bones", 100_000, false));
		Goal pinned = add(null, "Coal", new ItemRequirement(ItemID.COAL, "Coal", 500, false));
		manager.pin(pinned.getId());
		add(null, "Gain", SkillRequirement.xpGain(Skill.ATTACK, 0, 200_000_000));
		// Den längsta texten: tusentalsavgränsare, mellanslag och "kc".
		KillCountRequirement zulrah = KillCountRequirement.hiscore(HiscoreSkill.ZULRAH, 50_000);
		manager.setCounter(zulrah.counterKey(), 12_345);
		add(null, "Zulrah", zulrah);
		// Knapparna - och + gör stapeln smalare.
		KillCountRequirement manual = KillCountRequirement.manual("Laps", 50_000);
		manager.setCounter(manual.counterKey(), 12_345);
		add(null, "Laps", manual);
		Goal root = add(null, "Root");
		Goal child = add(root.getId(), "Child");
		Goal grandchild = add(child.getId(), "Grandchild");
		add(grandchild.getId(), "Fang", new CollectionLogItemRequirement(ItemID.BLOWPIPE_FANG, "Tanzanite fang"));
		// Så många rader att rullningslisten syns och tar sin del av bredden.
		for (int i = 0; i < 30; i++)
		{
			add(null, "Filler " + i);
		}
		manager.updateGameData(PROFILE, new GameData()
		{
			@Override
			public long getXp(Skill skill)
			{
				return 199_900_000;
			}

			@Override
			public long getItemCount(int itemId)
			{
				return itemId == ItemID.BONES ? 77_400 : 235;
			}

			@Override
			public Boolean isCollectionLogged(int itemId)
			{
				return false;
			}
		});

		for (int tab = 0; tab < 2; tab++)
		{
			List<JLabel> labels = new ArrayList<>();
			JScrollPane scroll = show(tab);
			assertTrue("tab " + tab + " has a scroll bar", scroll.getVerticalScrollBar().isVisible());
			collectBarLabels(scroll.getViewport(), labels);
			List<String> texts = new ArrayList<>();
			List<String> cut = new ArrayList<>();
			for (JLabel label : labels)
			{
				texts.add(label.getText());
				if (label.getWidth() < label.getPreferredSize().width)
				{
					cut.add(label.getText() + " gets " + label.getWidth() + " of " + label.getPreferredSize().width + " px");
				}
				// Centrerad i stapeln.
				assertTrue(Math.abs(label.getParent().getWidth() - 2 * label.getX() - label.getWidth()) <= 2);
			}
			assertTrue("tab " + tab + ": " + texts, texts.containsAll(Arrays.asList("77.4K/100K", "235/500", "Not logged",
				"199M/200M gained", "12,345 / 50,000 kc", "12,345 / 50,000")));
			assertEquals("tab " + tab, new ArrayList<>(), cut);
		}
	}

	/**
	 * #33: procenten syns på vanliga rader. Där den inte får plats visas nivåerna hela, och
	 * procenten finns i hover-texten.
	 */
	@Test
	public void levelGoalShowsPercentOrFallsBackToTheLevels()
	{
		Goal pinned = add(null, "90 Prayer", SkillRequirement.level(Skill.PRAYER, 90));
		manager.pin(pinned.getId());
		String parent = add(null, "Root").getId();
		for (int depth = 1; depth <= 12; depth++)
		{
			parent = add(parent, "Depth " + depth, SkillRequirement.level(Skill.PRAYER, 90)).getId();
		}
		for (int i = 0; i < 30; i++)
		{
			add(null, "Filler " + i);
		}
		manager.updateGameData(PROFILE, new GameData()
		{
			@Override
			public long getXp(Skill skill)
			{
				return 2_700_000;
			}
		});

		List<JLabel> labels = new ArrayList<>();
		collectBarLabels(show(0).getViewport(), labels);
		assertEquals(13, labels.size());
		List<String> texts = new ArrayList<>();
		for (JLabel label : labels)
		{
			texts.add(label.getText());
			ProgressBar bar = (ProgressBar) label.getParent();
			assertTrue(bar.getToolTipText(), bar.getToolTipText().contains("Level 83 / 90 (50%)"));
		}
		// Fäst rad och delmål ner till fjärde nivån har plats för procenten.
		assertEquals(Collections.nCopies(5, "83/90 (50%)"), texts.subList(0, 5));
		assertEquals(Collections.nCopies(8, "83/90"), texts.subList(5, 13));
		// Djupare än sjunde nivån är stapeln smalare än själva nivåerna.
		for (JLabel label : labels.subList(0, 8))
		{
			assertTrue(label.getText(), label.getWidth() >= label.getPreferredSize().width);
		}

		labels.clear();
		collectBarLabels(show(1).getViewport(), labels);
		assertFalse(labels.isEmpty());
		labels.forEach(label -> assertEquals("83/90 (50%)", label.getText()));
	}

	/**
	 * Kortas texten ändå på en djupt indragen rad ska hover-texten visa den, även för krav utan
	 * egen beskrivning av progressen.
	 */
	@Test
	public void tooltipHasTheProgressBarText()
	{
		add(null, "Diary", new DiaryRequirement(DiaryArea.ARDOUGNE, DiaryTier.HARD));
		manager.updateGameData(PROFILE, new GameData()
		{
			@Override
			public long getXp(Skill skill)
			{
				return 0;
			}

			@Override
			public int getVarbit(int varbitId)
			{
				return 0;
			}
		});

		List<JLabel> labels = new ArrayList<>();
		collectBarLabels(show(0).getViewport(), labels);
		assertEquals(1, labels.size());
		String text = labels.get(0).getText();
		assertTrue(text, text.endsWith(" tasks"));
		String tooltip = ((ProgressBar) labels.get(0).getParent()).getToolTipText();
		assertTrue(tooltip, tooltip.contains(text));
	}

	private static void collectBarLabels(Container container, List<JLabel> labels)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && container instanceof ProgressBar && !((JLabel) child).getText().isEmpty())
			{
				labels.add((JLabel) child);
			}
			else if (child instanceof Container && child.isVisible())
			{
				collectBarLabels((Container) child, labels);
			}
		}
	}

	private Goal add(String parentId, String title)
	{
		return add(parentId, title, null);
	}

	private Goal add(String parentId, String title, Requirement requirement)
	{
		manager.addGoal(parentId, title, null, requirement);
		for (Goal goal : manager.getTree().flatten())
		{
			if (goal.getTitle().equals(title))
			{
				return goal;
			}
		}
		throw new AssertionError(title);
	}

	// Visar fliken och lägger ut panelen i sidopanelens bredd.
	private JScrollPane show(int tab)
	{
		// Panelen byggs efter målen, så att listorna är fyllda utan EDT.
		if (panel == null)
		{
			panel = ReadyTabTest.panel(manager, new ReadyGoalsSource(manager, QuestRequirementsDb.load(new Gson())));
			tabs = find(panel, MaterialTabGroup.class);
		}
		MaterialTab button = (MaterialTab) tabs.getComponent(tab);
		tabs.select(button);
		panel.setSize(PluginPanel.PANEL_WIDTH, 800);
		// Etiketter som radbryts begär en ny layout när de får sin bredd.
		for (int i = 0; i < 3; i++)
		{
			layout(panel);
		}
		JScrollPane scroll = visibleScrollPane(panel);
		assertNotNull("tab " + tab, scroll);
		return scroll;
	}

	// validate() kräver en skärm (peer); här läggs trädet ut för hand, uppifrån och ner.
	private static void layout(Container container)
	{
		container.doLayout();
		for (Component child : container.getComponents())
		{
			if (child instanceof Container)
			{
				layout((Container) child);
			}
		}
	}

	private static void assertFitsWidth(Component component, int viewport)
	{
		int right = component.getX() + component.getWidth();
		assertTrue(component + " ends at " + right + " > " + viewport, right <= viewport);
	}

	// En etikett som radbryts måste ha fått plats med alla sina rader.
	private static void assertTextNotCut(Component component)
	{
		if (component instanceof WrappingLabel)
		{
			WrappingLabel label = (WrappingLabel) component;
			assertTrue(label.getText(), label.getHeight() >= label.heightAt(label.getWidth()));
		}
		if (component instanceof Container)
		{
			for (Component child : ((Container) component).getComponents())
			{
				if (child.isVisible())
				{
					assertTrue(child + " is outside its parent", child.getX() + child.getWidth() <= component.getWidth());
					assertTextNotCut(child);
				}
			}
		}
	}

	private static List<Component> rows(JScrollPane scroll)
	{
		Container wrapper = (Container) scroll.getViewport().getView();
		Container list = (Container) wrapper.getComponent(0);
		List<Component> rows = new ArrayList<>();
		collectRows(list, rows);
		return rows;
	}

	// Raderna kan ligga i grupper (Ready) eller direkt i listan.
	private static void collectRows(Container container, List<Component> rows)
	{
		for (Component child : container.getComponents())
		{
			if (!child.isVisible())
			{
				continue;
			}
			if (child instanceof GoalRow || child instanceof ReadyRow
				|| (child instanceof JPanel && child.getParent() != null && hasLabels((Container) child)))
			{
				rows.add(child);
			}
			else if (child instanceof Container)
			{
				collectRows((Container) child, rows);
			}
		}
	}

	private static boolean hasLabels(Container container)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel || (child instanceof Container && hasLabels((Container) child)))
			{
				return true;
			}
		}
		return false;
	}

	private static JPanel rowWithText(JScrollPane scroll, String text)
	{
		for (Component row : rows(scroll))
		{
			if (row instanceof JPanel && findLabel((Container) row, text) != null)
			{
				return (JPanel) row;
			}
		}
		return null;
	}

	private static JLabel findLabel(Container container, String text)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && ((JLabel) child).getText() != null && ((JLabel) child).getText().contains(text))
			{
				return (JLabel) child;
			}
			if (child instanceof Container)
			{
				JLabel found = findLabel((Container) child, text);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static JLabel labelStartingWith(Container container, String... prefixes)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && ((JLabel) child).getText() != null)
			{
				for (String prefix : prefixes)
				{
					if (((JLabel) child).getText().startsWith(prefix))
					{
						return (JLabel) child;
					}
				}
			}
			if (child instanceof Container)
			{
				JLabel found = labelStartingWith((Container) child, prefixes);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static JScrollPane visibleScrollPane(Container container)
	{
		for (Component child : container.getComponents())
		{
			if (!child.isVisible())
			{
				continue;
			}
			if (child instanceof JScrollPane && ((JScrollPane) child).getViewport() instanceof JViewport
				&& ((JScrollPane) child).getViewport().getView() instanceof ViewportWidthPanel)
			{
				return (JScrollPane) child;
			}
			if (child instanceof Container)
			{
				JScrollPane found = visibleScrollPane((Container) child);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static <T> T find(Container container, Class<T> type)
	{
		for (Component child : container.getComponents())
		{
			if (type.isInstance(child))
			{
				return type.cast(child);
			}
			if (child instanceof Container)
			{
				T found = find((Container) child, type);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}
}
