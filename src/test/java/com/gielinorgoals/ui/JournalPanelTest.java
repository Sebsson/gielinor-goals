package com.gielinorgoals.ui;

import com.gielinorgoals.GoalManager;
import com.gielinorgoals.TestGoalManagers;
import com.gielinorgoals.journal.JournalDays;
import com.gielinorgoals.journal.JournalView;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.Milestone;
import com.gielinorgoals.persistence.Journal;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class JournalPanelTest
{
	private static final String PROFILE = "profile";
	private static final LocalDate DAY = LocalDate.of(2026, 12, 20);
	private static final JournalDays.Names NAMES = new JournalDays.Names()
	{
		@Override
		public String quest(int questId)
		{
			return "Quest " + questId;
		}

		@Override
		public int logItem(int itemId)
		{
			return itemId;
		}
	};

	private final List<Milestone> milestones = new ArrayList<>();
	private GoalManager manager;
	private JournalView view;
	private JournalPanel panel;

	@Before
	public void setUp()
	{
		manager = TestGoalManagers.withSaved(PROFILE, null);
		view = new JournalView(PROFILE, Journal.Status.OK, List.of());
		panel = new JournalPanel(manager, () -> view, NAMES);
		panel.setSize(600, 400);
		refresh();
	}

	private void refresh()
	{
		panel.refresh();
		layout(panel);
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

	private void publish(Milestone... added)
	{
		milestones.addAll(List.of(added));
		view = new JournalView(PROFILE, Journal.Status.OK, List.copyOf(milestones));
		refresh();
	}

	private static Milestone item(int id, LocalDate date)
	{
		return new Milestone("clog:" + id, date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
			false, "Item " + id);
	}

	private JViewport viewport()
	{
		return (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, panel.getList());
	}

	private List<String> shownDays()
	{
		List<String> ids = new ArrayList<>();
		panel.getList().entries().forEach(entry -> ids.add(entry.getId()));
		return ids;
	}

	@Test
	public void anEmptyJournalExplainsItself()
	{
		assertEquals(JournalPanel.EMPTY, panel.getNotice());

		publish(item(1, DAY));
		assertNull(panel.getNotice());
		assertEquals(List.of("2026-12-20"), shownDays());
	}

	@Test
	public void aNewerFileStillShowsTheGoals()
	{
		manager.addGoal(null, "Done", null, null);
		manager.setCompleted(manager.getTree().getRoots().get(0).getId(), true);
		view = new JournalView(PROFILE, Journal.Status.NEWER_VERSION, List.of());
		refresh();

		assertEquals(JournalPanel.NEWER, panel.getNotice());
		assertEquals(1, shownDays().size());
	}

	@Test
	public void oneMonthAtATimeNewestFirst()
	{
		publish(item(1, DAY), item(2, DAY.minusDays(1)), item(3, DAY.minusMonths(1)));
		assertEquals(List.of("2026-12-20", "2026-12-19"), shownDays());

		panel.getPageBox().setSelectedIndex(1);
		assertEquals(List.of("2026-11-20"), shownDays());

		// Månaden man läser finns kvar när något nytt händer.
		publish(item(4, DAY.plusMonths(1)));
		assertEquals(List.of("2026-11-20"), shownDays());
		assertEquals("January 2027", panel.getPageBox().getItemAt(0).toString());
	}

	@Test
	public void aNewMonthIsShownWhenReadingTheNewest()
	{
		manager.addGoal(null, "Done", null, null);
		Goal goal = manager.getTree().getRoots().get(0);
		manager.setCompleted(goal.getId(), true);
		goal.setCompletedAt(null);
		refresh();
		publish();
		assertEquals("Before this journal", panel.getPageBox().getSelectedItem().toString());

		publish(item(1, DAY));
		assertEquals(List.of("2026-12-20"), shownDays());
		publish(item(2, DAY.plusMonths(1)));
		assertEquals(List.of("2027-01-20"), shownDays());
	}

	@Test
	public void aNewMonthDoesNotInterruptReadingFurtherDown()
	{
		for (int i = 0; i < 19; i++)
		{
			publish(item(i, DAY.minusDays(i)));
		}
		String reading = DAY.minusDays(10).toString();
		viewport().setViewPosition(new Point(0, panel.getList().positionOf(reading) + 5));

		publish(item(100, DAY.plusMonths(1)));
		assertEquals("December 2026", panel.getPageBox().getSelectedItem().toString());
		assertEquals(5, viewport().getViewPosition().y - panel.getList().positionOf(reading));

		// Så här börjar det när fönstret öppnas igen.
		panel.showNewest();
		assertEquals(List.of("2027-01-20"), shownDays());
		assertEquals(0, viewport().getViewPosition().y);
	}

	@Test
	public void theWholeNoticeIsShownAtOnce()
	{
		// Ny panel: höjden ska stämma redan vid första layouten, innan något har ritats.
		panel = new JournalPanel(manager, () -> view, NAMES);
		panel.setSize(600, 400);
		refresh();
		JTextArea notice = panel.getNoticeArea();
		int lineHeight = notice.getFontMetrics(notice.getFont()).getHeight();
		int padding = notice.getInsets().top + notice.getInsets().bottom;

		assertEquals(JournalPanel.EMPTY, panel.getNotice());
		assertTrue("more than one line", notice.getHeight() >= 2 * lineHeight + padding);
		assertTrue("no taller than the text", notice.getHeight() <= 8 * lineHeight + padding);

		int wide = notice.getHeight();
		panel.setSize(300, 400);
		layout(panel);
		assertTrue("wraps again", notice.getHeight() > wide);
	}

	@Test
	public void newEventsKeepTheReadingPositionAndOpenLists()
	{
		for (int i = 0; i < 19; i++)
		{
			publish(item(i, DAY.minusDays(i)));
		}
		String reading = DAY.minusDays(10).toString();
		JournalList list = panel.getList();
		list.toggle(reading);
		layout(panel);
		viewport().setViewPosition(new Point(0, list.positionOf(reading) + 5));

		for (int i = 100; i < 130; i++)
		{
			publish(item(i, DAY.plusDays(1)), item(i + 100, DAY));
		}

		assertEquals(DAY.plusDays(1).toString(), shownDays().get(0));
		assertTrue(list.isExpanded(reading));
		assertEquals(5, viewport().getViewPosition().y - list.positionOf(reading));
	}

	@Test
	public void unchangedDaysAreReused()
	{
		publish(item(1, DAY), item(2, DAY.minusDays(1)));
		Component yesterday = panel.getList().getComponent(1);
		publish(item(3, DAY));

		assertSame(yesterday, panel.getList().getComponent(1));
	}

	@Test
	public void anotherProfileShowsNothingFromTheOld()
	{
		publish(item(1, DAY));
		panel.getList().toggle(DAY.toString());

		manager.loadProfile("other");
		refresh();
		assertTrue(shownDays().isEmpty());
		assertEquals(0, panel.getPageBox().getItemCount());
		assertEquals(JournalPanel.LOG_IN, panel.getNotice());

		manager.loadProfile(PROFILE);
		refresh();
		assertEquals(1, shownDays().size());
		assertFalse(panel.getList().isExpanded(DAY.toString()));
	}

	@Test
	public void goalTitlesAreNeverHtml()
	{
		manager.addGoal(null, "<html><img src='http://example.com/x.png'>", null, null);
		Goal goal = manager.getTree().getRoots().get(0);
		manager.setCompleted(goal.getId(), true);
		refresh();

		assertTrue(panel.getList().entries().get(0).getText().contains("<html><img src="));
		assertNoHtmlRenderer(panel.getList());
	}

	private static void assertNoHtmlRenderer(Container container)
	{
		for (Component child : container.getComponents())
		{
			assertNull(((JComponent) child).getClientProperty("html"));
			assertNoHtmlRenderer((Container) child);
		}
	}

	@Test(timeout = 5000)
	public void aFullAccountIsShownQuickly()
	{
		for (int i = 0; i < 2160; i++)
		{
			milestones.add(item(i, DAY.minusDays(i % 700)));
		}
		publish();
		publish(item(5000, DAY));

		assertEquals(20, shownDays().size());
	}
}
