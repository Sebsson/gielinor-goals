package com.gielinorgoals.ui;

import com.gielinorgoals.GoalManager;
import com.gielinorgoals.ReadyGoalsSource;
import com.gielinorgoals.TestGoalManagers;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.template.QuestRequirementsDb;
import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.materialtabs.MaterialTab;
import net.runelite.client.ui.components.materialtabs.MaterialTabGroup;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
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

	@Before
	public void setUp()
	{
		manager = TestGoalManagers.inMemory(PROFILE);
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

	private Goal add(String parentId, String title)
	{
		manager.addGoal(parentId, title, null, null);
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
