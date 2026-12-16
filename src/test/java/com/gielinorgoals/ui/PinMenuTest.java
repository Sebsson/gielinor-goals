package com.gielinorgoals.ui;

import com.gielinorgoals.GoalManager;
import com.gielinorgoals.TestGoalManagers;
import com.gielinorgoals.model.Goal;
import java.awt.Component;
import java.util.List;
import javax.annotation.Nullable;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * "Pin to screen" / "Unpin" i panelens och kartans meny, och ordningsvalen i panelen.
 */
public class PinMenuTest
{
	private GoalManager manager;

	@Before
	public void setUp()
	{
		manager = TestGoalManagers.inMemory("profile");
	}

	@Test
	public void pinFromPanelAndMap()
	{
		Goal goal = add("Blood runes");

		JMenuItem pin = find(panelMenu(goal), "Pin to screen");
		assertNotNull(pin);
		assertNotNull(find(mapMenu(goal), "Pin to screen"));
		pin.doClick();

		assertTrue(manager.isPinned(goal.getId()));
		assertNull(find(panelMenu(goal), "Pin to screen"));
		assertNotNull(find(mapMenu(goal), "Unpin"));
		find(mapMenu(goal), "Unpin").doClick();
		assertFalse(manager.isPinned(goal.getId()));
	}

	@Test
	public void orderingOnlyInPanel()
	{
		Goal a = add("A");
		Goal b = add("B");
		manager.pin(a.getId());
		manager.pin(b.getId());

		assertFalse(find(panelMenu(a), "Move up in pinned").isEnabled());
		assertTrue(find(panelMenu(a), "Move down in pinned").isEnabled());
		assertNull(find(mapMenu(a), "Move down in pinned"));

		find(panelMenu(a), "Move down in pinned").doClick();
		assertTrue(manager.getPinnedGoals().indexOf(a) == 1);
	}

	@Test
	public void completedGoalCannotBePinned()
	{
		Goal goal = add("Done");
		manager.setCompleted(goal.getId(), true);
		assertNull(find(panelMenu(goal), "Pin to screen"));
		assertNull(find(mapMenu(goal), "Pin to screen"));
	}

	@Test
	public void pinItemsAreDisabledForReadOnlyGoals()
	{
		// Sparad av en nyare version: läses men går inte att ändra.
		GoalManager readOnly = TestGoalManagers.withSaved("profile", "{\"schemaVersion\":999,\"rootIds\":[\"a\"],"
			+ "\"goals\":[{\"id\":\"a\",\"title\":\"A\",\"childIds\":[]}]}");
		assertFalse(readOnly.isEditable());
		Goal goal = readOnly.getTree().find("a");

		JPopupMenu menu = new GoalActions(new JPanel(), goal, readOnly.getTree(), readOnly, null)
			.menu(GoalActions.Context.panel(null, null));
		assertFalse(find(menu, "Pin to screen").isEnabled());
	}

	private Goal add(String title)
	{
		manager.addGoal(null, title, null, null);
		List<Goal> roots = manager.getTree().getRoots();
		return roots.get(roots.size() - 1);
	}

	private JPopupMenu panelMenu(Goal goal)
	{
		return new GoalActions(new JPanel(), goal, manager.getTree(), manager, null).menu(GoalActions.Context.panel(null, null));
	}

	private JPopupMenu mapMenu(Goal goal)
	{
		return new GoalActions(new JPanel(), goal, manager.getTree(), manager, null).menu(GoalActions.Context.map());
	}

	@Nullable
	private static JMenuItem find(JPopupMenu menu, String text)
	{
		for (Component component : menu.getComponents())
		{
			if (component instanceof JMenuItem && text.equals(((JMenuItem) component).getText()))
			{
				return (JMenuItem) component;
			}
		}
		return null;
	}
}
