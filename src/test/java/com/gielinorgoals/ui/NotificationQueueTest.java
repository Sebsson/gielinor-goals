package com.gielinorgoals.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class NotificationQueueTest
{
	private static final long HOLD = 4000;
	private static final long TOTAL = NotificationQueue.FADE_IN_MS + HOLD + NotificationQueue.FADE_OUT_MS;

	private final NotificationQueue queue = new NotificationQueue();

	@Test
	public void showsOneAtATimeInOrder()
	{
		PopupNotice first = notice("A", false);
		PopupNotice second = notice("B", false);
		queue.offer(first);
		queue.offer(second);

		assertSame(first, queue.current(0));
		assertSame(first, queue.current(TOTAL - 1));
		assertSame(second, queue.current(TOTAL));
		assertNull(queue.current(TOTAL * 2));
	}

	@Test
	public void fadesInHoldsAndFadesOut()
	{
		PopupNotice notice = notice("A", false);
		queue.offer(notice);
		queue.current(0);

		assertEquals(0f, NotificationQueue.alpha(notice, 0), 0.001);
		assertEquals(1f, NotificationQueue.alpha(notice, NotificationQueue.FADE_IN_MS + 10), 0.001);
		assertEquals(0.5f, NotificationQueue.alpha(notice,
			NotificationQueue.FADE_IN_MS + HOLD + NotificationQueue.FADE_OUT_MS / 2), 0.001);
	}

	@Test
	public void longQueueIsMergedIntoOneNotice()
	{
		for (int i = 0; i < NotificationQueue.MAX_PENDING + 3; i++)
		{
			queue.offer(notice("Goal " + i, false));
		}

		long t = 0;
		for (int i = 0; i < NotificationQueue.MAX_PENDING; i++)
		{
			assertEquals("Goal " + i, queue.current(t).getName());
			t += TOTAL;
		}
		PopupNotice merged = queue.current(t);
		assertEquals("+3 more goals completed", merged.getName());
		assertEquals(1, merged.getSoundId());
		assertNull(queue.current(t + TOTAL));
	}

	@Test
	public void hoveredNoticeStaysUntilMouseLeaves()
	{
		PopupNotice first = notice("A", false);
		PopupNotice second = notice("B", false);
		queue.offer(first);
		queue.offer(second);
		queue.current(0);

		// Musen över notisen långt efter att den skulle ha tonat ut.
		assertSame(first, queue.current(TOTAL * 3, true));
		assertEquals(1f, NotificationQueue.alpha(first, TOTAL * 3), 0.001);

		// När musen lämnar visas den hela visningstiden och tonar sedan ut.
		long left = TOTAL * 3;
		assertSame(first, queue.current(left + HOLD, false));
		assertSame(second, queue.current(left + HOLD + NotificationQueue.FADE_OUT_MS, false));
	}

	@Test
	public void hoverDuringFadeOutBringsNoticeBack()
	{
		PopupNotice notice = notice("A", false);
		queue.offer(notice);
		queue.current(0);
		long fadingOut = NotificationQueue.FADE_IN_MS + HOLD + NotificationQueue.FADE_OUT_MS / 2;

		queue.current(fadingOut, true);

		assertEquals(1f, NotificationQueue.alpha(notice, fadingOut), 0.001);
	}

	@Test
	public void clearEmptiesQueue()
	{
		queue.offer(notice("A", false));
		queue.offer(notice("B", false));
		queue.current(0);

		queue.clear();

		assertNull(queue.current(1));
	}

	private static PopupNotice notice(String name, boolean root)
	{
		return new PopupNotice("Goal completed!", name, null, false, root, root, root ? 2 : 1, HOLD);
	}

	@Test
	public void rootsGoBeforeWaitingSubGoalsInTheirOwnOrder()
	{
		queue.offer(notice("Shown", false));
		queue.current(0);
		queue.offer(notice("Sub 1", false));
		queue.offer(notice("Root 1", true));
		queue.offer(notice("Sub 2", false));
		queue.offer(notice("Root 2", true));

		// Den som visas avbryts inte.
		assertEquals("Shown", queue.current(TOTAL - 1).getName());
		assertShownInOrder(TOTAL, "Root 1", "Root 2", "Sub 1", "Sub 2");
	}

	@Test
	public void rootPushesTheLastSubGoalToTheMergedNotice()
	{
		for (int i = 0; i < NotificationQueue.MAX_PENDING; i++)
		{
			queue.offer(notice("Goal " + i, false));
		}
		queue.offer(notice("Root", true));

		assertShownInOrder(0, "Root", "Goal 0", "Goal 1", "Goal 2", "Goal 3", "+1 more goal completed");
	}

	@Test
	public void rootIsMergedOnlyWhenTheQueueHoldsNothingButRoots()
	{
		queue.offer(notice("Sub", false));
		for (int i = 0; i < NotificationQueue.MAX_PENDING; i++)
		{
			queue.offer(notice("Root " + i, true));
		}
		queue.offer(notice("Root 5", true));

		assertShownInOrder(0, "Root 0", "Root 1", "Root 2", "Root 3", "Root 4");
		PopupNotice merged = queue.current(TOTAL * NotificationQueue.MAX_PENDING);
		assertEquals("+2 more goals completed", merged.getName());
		// Rotmålets ljud vinner över delmålets, som hamnade där först.
		assertEquals(2, merged.getSoundId());
		assertTrue(merged.isRoot());
		assertFalse(merged.isLarge());
	}

	@Test
	public void subGoalSoundPlaysAtOnce()
	{
		queue.offer(notice("Sub", false));

		assertTrue(queue.current(5000).takeSound(5000));
	}

	@Test
	public void rootSoundWaitsAndPlaysOnce()
	{
		queue.offer(notice("Root", true));
		PopupNotice notice = queue.current(5000);
		long due = 5000 + PopupNotice.ROOT_SOUND_DELAY_MS;

		assertFalse(notice.takeSound(5000));
		assertFalse(notice.takeSound(due - 1));
		assertTrue(notice.takeSound(due + 10));
		assertFalse(notice.takeSound(due + 20));
	}

	@Test
	public void hoveringNeitherStopsNorRepeatsTheRootSound()
	{
		queue.offer(notice("Root", true));
		int played = 0;
		for (long now = 0; now < TOTAL * 3; now += 20)
		{
			if (queue.current(now, true).takeSound(now))
			{
				assertEquals(PopupNotice.ROOT_SOUND_DELAY_MS, now);
				played++;
			}
		}
		assertEquals(1, played);
	}

	private void assertShownInOrder(long start, String... names)
	{
		for (int i = 0; i < names.length; i++)
		{
			assertEquals(names[i], queue.current(start + i * TOTAL).getName());
		}
	}
}
