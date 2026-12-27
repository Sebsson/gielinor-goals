package com.gielinorgoals.ui;

import com.gielinorgoals.GoalManager;
import com.gielinorgoals.TestGoalManagers;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.QuestRequirement;
import com.gielinorgoals.template.QuestRequirementsDb;
import com.gielinorgoals.tracking.TestLookups;
import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import net.runelite.api.Quest;
import net.runelite.client.hiscore.HiscoreSkill;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Before;
import org.junit.Test;

/**
 * Slutdatum i dialogerna och i menyn (D53).
 */
public class DeadlineDialogTest
{
	private static final LocalDate TODAY = LocalDate.of(2026, 12, 27);

	private GoalManager manager;
	private DialogServices services;

	@Before
	public void setUp()
	{
		manager = TestGoalManagers.inMemory("profile");
		TestGoalManagers.setToday(manager, TODAY.toString());
		services = services(manager);
	}

	static DialogServices services(GoalManager manager)
	{
		GoalIcons icons = new GoalIcons(null, null, null)
		{
			@Override
			public void apply(Goal goal, JLabel label)
			{
			}

			@Override
			public void loadActivityImage(HiscoreSkill skill, Consumer<BufferedImage> consumer)
			{
			}
		};
		return new DialogServices(new ItemSearch(null, null, null), null, TestLookups.completion(), icons, manager,
			QuestRequirementsDb.load(new Gson()), null, null, null, null, null, TestLookups.collectionLog());
	}

	@Test
	public void fieldReadsClearsAndRejects()
	{
		DeadlineField field = field(null);
		assertNull(field.getDate());

		text(field, " 2026-12-31 ");
		assertEquals(LocalDate.of(2026, 12, 31), field.getDate());
		assertTrue(labels(field).contains("31 Dec 2026, 4 days left"));

		// Ett passerat datum är tillåtet men påpekas.
		text(field, "2026-12-26");
		assertEquals(LocalDate.of(2026, 12, 26), field.getDate());
		assertTrue(labels(field).contains("26 Dec 2026 has already passed"));

		for (String bad : List.of("2026-02-30", "31/12/2026", "soon"))
		{
			text(field, bad);
			assertTrue(labels(field).contains("Not a date. Use YYYY-MM-DD, e.g. 2026-12-31."));
			try
			{
				field.getDate();
				fail(bad);
			}
			catch (IllegalArgumentException e)
			{
				assertTrue(e.getMessage().contains("YYYY-MM-DD"));
			}
		}
	}

	@Test
	public void quickPicksAndClear()
	{
		Goal goal = add(null, "Goal", LocalDate.of(2027, 2, 1));
		DeadlineField field = field(goal.getDeadline());
		assertEquals(LocalDate.of(2027, 2, 1), field.getDate());

		assertEquals(List.of("This week (27 Dec 2026)", "This month (31 Dec 2026)", "1 Feb 2027", "Clear"),
			itemTexts(field.menu()));
		item(field.menu(), "This month (31 Dec 2026)").doClick();
		assertEquals(LocalDate.of(2026, 12, 31), field.getDate());
		item(field.menu(), "Clear").doClick();
		assertNull(field.getDate());
	}

	@Test
	public void laterThanAGoalAboveIsOnlyANotice()
	{
		Goal root = add(null, "Fire cape", LocalDate.of(2027, 1, 10));
		Goal child = add(root, "Prayer", null);
		DeadlineField field = new DeadlineField(manager.getTree(), TODAY, null,
			DeadlineField.laterThanAbove(manager.getTree(), manager.getTree().getParents(child.getId())));
		String notice = "Later than 10 Jan 2027, the deadline of Fire cape";

		text(field, "2027-01-10");
		assertFalse(labels(field).contains(notice));
		text(field, "2027-01-11");
		assertTrue(labels(field).contains(notice));
		assertEquals(LocalDate.of(2027, 1, 11), field.getDate());
	}

	@Test
	public void editDialogStartsWithTheGoalsDate()
	{
		Goal goal = add(null, "Goal", LocalDate.of(2027, 2, 1));
		JPanel content = new GoalEditDialog(services, goal, List.of(), goal.getTitle()).buildContent();
		assertEquals(LocalDate.of(2027, 2, 1), find(content, DeadlineField.class).getDate());
		JPanel empty = new GoalEditDialog(services, null, List.of(), "").buildContent();
		assertNull(find(empty, DeadlineField.class).getDate());
	}

	@Test
	public void buttonsStayVisibleWhenTheScreenIsLow()
	{
		JPanel content = Dialogs.scrolling(new GoalEditDialog(services, null, List.of(), "").buildContent());
		Object[] options = {"OK", "Cancel"};
		JOptionPane pane = new JOptionPane(content, JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION, null, options,
			options[0]);
		pane.setSize(pane.getPreferredSize());
		layout(pane);
		JScrollPane scroll = find(content, JScrollPane.class);
		assertFalse(scroll.getVerticalScrollBar().isVisible());

		pane.setSize(pane.getWidth(), 600);
		layout(pane);
		layout(pane);
		assertTrue(scroll.getVerticalScrollBar().isVisible());
		JButton ok = button(pane, "OK");
		int bottom = SwingUtilities.convertPoint(ok, 0, ok.getHeight(), pane).y;
		assertTrue("" + bottom, ok.getHeight() > 0 && bottom <= 600);
	}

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

	private static JButton button(Container container, String text)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JButton && text.equals(((JButton) child).getText()))
			{
				return (JButton) child;
			}
			JButton found = child instanceof Container ? button((Container) child, text) : null;
			if (found != null)
			{
				return found;
			}
		}
		return null;
	}

	@Test
	public void onlyTheQuestGetsTheDateWithItsRequirements()
	{
		LocalDate date = LocalDate.of(2027, 2, 1);
		QuestRequirement quest = new QuestRequirement(Quest.DRAGON_SLAYER_II.getId(), "Dragon Slayer II");
		GoalEditDialog.addGoal(manager, services, null,
			new GoalEditDialog.Result("", "A note", quest, false, null, true, null, date));

		Goal root = manager.getTree().getRoots().get(0);
		assertEquals(date, root.getDeadline());
		assertEquals("A note", root.getNote());
		assertTrue(root.hasChildren());
		manager.getTree().forEach(goal -> assertTrue(goal == root || goal.getDeadline() == null));
	}

	@Test
	public void plainGoalGetsTheDateAndQuickAddDoesNot()
	{
		LocalDate date = LocalDate.of(2027, 2, 1);
		GoalEditDialog.addGoal(manager, services, null,
			new GoalEditDialog.Result("Goal", "", null, false, null, false, null, date));
		assertEquals(date, manager.getTree().getRoots().get(0).getDeadline());
		manager.addGoal(null, "Quick", null, null);
		assertNull(manager.getTree().getRoots().get(1).getDeadline());
	}

	@Test
	public void setDeadlineIsInTheSharedMenu()
	{
		Goal goal = add(null, "Goal", null);
		GoalActions actions = new GoalActions(new JPanel(), goal, manager.getTree(), manager, services);
		assertTrue(itemTexts(actions.menu(GoalActions.Context.panel(null, null))).contains("Set deadline..."));
		assertTrue(itemTexts(actions.menu(GoalActions.Context.map())).contains("Set deadline..."));
	}

	private DeadlineField field(LocalDate initial)
	{
		return new DeadlineField(manager.getTree(), TODAY, initial, date -> null);
	}

	private Goal add(Goal parent, String title, LocalDate deadline)
	{
		manager.addGoal(parent == null ? null : parent.getId(), title, null, null, false, null, deadline);
		return manager.getTree().flatten().stream().filter(goal -> goal.getTitle().equals(title)).findFirst().get();
	}

	private static void text(DeadlineField field, String text)
	{
		find(field, JTextField.class).setText(text);
	}

	private static List<String> labels(Container container)
	{
		List<String> texts = new ArrayList<>();
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel)
			{
				texts.add(((JLabel) child).getText());
			}
		}
		return texts;
	}

	private static List<String> itemTexts(JPopupMenu menu)
	{
		List<String> texts = new ArrayList<>();
		for (Component child : menu.getComponents())
		{
			if (child instanceof JMenuItem)
			{
				texts.add(((JMenuItem) child).getText());
			}
		}
		return texts;
	}

	private static JMenuItem item(JPopupMenu menu, String text)
	{
		for (Component child : menu.getComponents())
		{
			if (child instanceof JMenuItem && ((JMenuItem) child).getText().equals(text))
			{
				return (JMenuItem) child;
			}
		}
		throw new AssertionError(text);
	}

	private static <T> T find(Container container, Class<T> type)
	{
		for (Component child : container.getComponents())
		{
			T found = type.isInstance(child) ? type.cast(child)
				: child instanceof Container ? find((Container) child, type) : null;
			if (found != null)
			{
				return found;
			}
		}
		return null;
	}
}
