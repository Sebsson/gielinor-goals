package com.gielinorgoals.ui;

import com.gielinorgoals.GielinorGoalsConfig;
import com.gielinorgoals.GoalManager;
import com.gielinorgoals.ReadyGoalsSource;
import com.gielinorgoals.TestGoalManagers;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.template.QuestRequirementsDb;
import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * Datumgrupperna i Active-fliken (D53): rubriker, ihopfällning, "Hide completed", "Show in tree" och drag.
 */
public class ActiveGroupsTest
{
	private GoalManager manager;
	private GielinorGoalsPanel panel;
	private boolean hideCompleted;

	@Before
	public void setUp()
	{
		manager = TestGoalManagers.inMemory("profile");
		TestGoalManagers.setToday(manager, "2026-12-27");
	}

	@Test
	public void withoutDatesTheListHasNoHeaders()
	{
		add(null, "A", null);
		complete(add(null, "Done", null));
		add(null, "B", null);
		build();
		assertEquals(List.of("A", "Done", "B"), lines());
	}

	@Test
	public void headersGroupTheRootsAndCollapse()
	{
		Goal a = add(null, "A", "2026-12-31");
		add(a, "Child", "2026-12-28");
		add(null, "None", null);
		add(null, "Late", "2026-12-26");
		complete(add(null, "Done", null));
		build();
		assertEquals(List.of("- Overdue (1)", "Late", "- 31 Dec 2026, 4 days left (1)", "A", "Child",
			"- No deadline (1)", "None", "- Completed (1)", "Done"), lines());
		// Datumet står på försenade rader och delmål; annars räcker rubriken.
		assertTrue(rowText("Late").contains("Due 26 Dec 2026<br>1 day overdue"));
		assertTrue(rowText("Child").contains("Due 28 Dec 2026<br>1 day left"));
		assertFalse(rowText("A").contains("Due"));

		long revision = manager.getRevision();
		press(header("31 Dec"));
		assertEquals(List.of("- Overdue (1)", "Late", "+ 31 Dec 2026, 4 days left (1)",
			"- No deadline (1)", "None", "- Completed (1)", "Done"), lines());
		// Ihopfällningen sparas inte.
		assertEquals(revision, manager.getRevision());
		press(header("31 Dec"));
		assertEquals(9, lines().size());

		hideCompleted = true;
		panel.rebuild();
		assertFalse(lines().toString(), lines().toString().contains("Completed"));
	}

	@Test
	public void collapseAllKeepsTheGroupsOpen()
	{
		add(add(null, "A", "2026-12-31"), "Child", null);
		build();
		manager.collapseAll();
		panel.rebuild();
		assertEquals(List.of("- 31 Dec 2026, 4 days left (1)", "A"), lines());
	}

	@Test
	public void showInTreeOpensTheGroupOnlyWhenNeeded()
	{
		Goal a = add(null, "A", "2026-12-31");
		Goal b = add(null, "B", "2027-02-01");
		Goal shared = add(a, "Shared", null);
		manager.link(b.getId(), shared.getId());
		build();
		press(header("31 Dec"));

		// Målet syns redan i en öppen grupp.
		showInTree("Shared");
		assertEquals(List.of("+ 31 Dec 2026, 4 days left (1)", "- 1 Feb 2027, 36 days left (1)", "B", "Shared"), lines());

		press(header("1 Feb"));
		showInTree("Shared");
		assertEquals(List.of("- 31 Dec 2026, 4 days left (1)", "A", "Shared", "+ 1 Feb 2027, 36 days left (1)"), lines());
	}

	@Test
	public void newDayUpdatesTheGroups()
	{
		add(null, "A", "2026-12-27");
		build();
		assertEquals(List.of("- 27 Dec 2026, today (1)", "A"), lines());
		Component row = row("A");
		// Utan ändring byggs inget om.
		panel.rebuild();
		assertSame(row, row("A"));

		TestGoalManagers.setToday(manager, "2026-12-28");
		panel.rebuild();
		assertNotSame(row, row("A"));
		assertEquals(List.of("- Overdue (1)", "A"), lines());
		assertTrue(rowText("A").contains("1 day overdue"));
	}

	@Test
	public void draggingOnlyWorksWithinTheGroup()
	{
		add(null, "A1", "2026-12-31");
		add(null, "x", null);
		add(null, "A2", "2026-12-31");
		build();
		panel.setSize(PluginPanel.PANEL_WIDTH, 800);
		for (int i = 0; i < 3; i++)
		{
			layout(panel);
		}

		drag("A2", "x");
		assertEquals(List.of("A1", "x", "A2"), roots());
		drag("A2", "A1");
		assertEquals(List.of("A2", "A1", "x"), roots());
	}

	// Drar raden till övre kanten av en annan rad.
	private void drag(String from, String to)
	{
		GoalRow row = row(from);
		RowDragController controller = find(panel, GoalRow.class).getDrag();
		controller.start(row, mouse(row, MouseEvent.MOUSE_PRESSED, row));
		controller.release(mouse(row, MouseEvent.MOUSE_RELEASED, row(to)));
	}

	private MouseEvent mouse(GoalRow source, int id, GoalRow at)
	{
		int y = 2;
		int x = 5;
		// Panelen har ingen skärm; dess eget hörn räknas som skärmens.
		for (Component c = at; c != null; c = c.getParent())
		{
			x += c.getX();
			y += c.getY();
		}
		return new MouseEvent(source, id, 0, InputEvent.BUTTON1_DOWN_MASK, 0, 0, x, y, 1, false, MouseEvent.BUTTON1);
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

	private void build()
	{
		panel = new GielinorGoalsPanel(manager, new GielinorGoalsConfig()
		{
			@Override
			public boolean hideCompleted()
			{
				return hideCompleted;
			}
		}, null, DeadlineDialogTest.services(manager), null,
			new ReadyGoalsSource(manager, QuestRequirementsDb.load(new Gson())));
	}

	private void showInTree(String title)
	{
		// Samma väg som från Ready-raden: byt flik och välj "Show in tree".
		MaterialTabGroup tabs = find(panel, MaterialTabGroup.class);
		tabs.select((MaterialTab) tabs.getComponent(1));
		ReadyRow ready = null;
		for (Component row : find(panel, ReadyTab.class).getListPanel().getComponents())
		{
			if (row instanceof ReadyRow && text((Container) row).contains(title))
			{
				ready = (ReadyRow) row;
			}
		}
		JPopupMenu menu = ready.menu();
		((JMenuItem) menu.getComponent(0)).doClick();
	}

	private Container list()
	{
		return row(null).getParent();
	}

	// Rubrikerna och radernas titlar, uppifrån och ner.
	private List<String> lines()
	{
		List<String> lines = new ArrayList<>();
		for (Component child : list().getComponents())
		{
			lines.add(child instanceof GoalRow
				? manager.getTree().find(((GoalRow) child).getGoalId()).getTitle()
				: ((JLabel) child).getText().replaceAll("<[^>]*>", ""));
		}
		return lines;
	}

	private JLabel header(String text)
	{
		for (Component child : list().getComponents())
		{
			if (child instanceof JLabel && ((JLabel) child).getText().contains(text))
			{
				return (JLabel) child;
			}
		}
		throw new AssertionError(text);
	}

	private static void press(JLabel label)
	{
		MouseEvent event = new MouseEvent(label, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, 1, 1, 1, 1, 1,
			false, MouseEvent.BUTTON1);
		for (java.awt.event.MouseListener listener : label.getMouseListeners())
		{
			listener.mousePressed(event);
		}
	}

	private GoalRow row(String title)
	{
		GoalRow first = find(panel, GoalRow.class);
		if (title == null)
		{
			return first;
		}
		for (Component child : first.getParent().getComponents())
		{
			if (child instanceof GoalRow
				&& manager.getTree().find(((GoalRow) child).getGoalId()).getTitle().equals(title))
			{
				return (GoalRow) child;
			}
		}
		throw new AssertionError(title);
	}

	private String rowText(String title)
	{
		return text(row(title));
	}

	private static String text(Container container)
	{
		StringBuilder text = new StringBuilder();
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel)
			{
				text.append(((JLabel) child).getText()).append('\n');
			}
			else if (child instanceof Container)
			{
				text.append(text((Container) child));
			}
		}
		return text.toString();
	}

	private List<String> roots()
	{
		return manager.getTree().getRoots().stream().map(Goal::getTitle).collect(Collectors.toList());
	}

	private Goal add(Goal parent, String title, String deadline)
	{
		manager.addGoal(parent == null ? null : parent.getId(), title, null, null, false, null,
			deadline == null ? null : LocalDate.parse(deadline));
		return manager.getTree().flatten().stream().filter(goal -> goal.getTitle().equals(title)).findFirst().get();
	}

	private void complete(Goal goal)
	{
		manager.setCompleted(goal.getId(), true);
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
