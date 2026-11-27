package com.gielinorgoals.tracking;

import net.runelite.api.GameState;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

public class InitialSyncTest
{
	private long now = 1_000_000L;
	private InitialSync sync;

	@Before
	public void setUp()
	{
		sync = new InitialSync(() -> now);
		sync.onStartUp(false);
	}

	@Test
	public void loginStartsWindow()
	{
		assertTrue(login());
		assertTrue(sync.isActive());
	}

	@Test
	public void regionLoadWhilePlayingDoesNotStartWindow()
	{
		login();
		now += InitialSync.WINDOW_MS;

		// Teleport eller regiongräns.
		assertFalse(sync.onGameStateChanged(GameState.LOADING));
		assertFalse(sync.onGameStateChanged(GameState.LOGGED_IN));
		assertFalse(sync.isActive());
	}

	@Test
	public void worldHopStartsWindow()
	{
		login();
		now += InitialSync.WINDOW_MS;

		sync.onGameStateChanged(GameState.HOPPING);
		sync.onGameStateChanged(GameState.LOADING);
		assertTrue(sync.onGameStateChanged(GameState.LOGGED_IN));
		assertTrue(sync.isActive());
	}

	@Test
	public void reconnectStartsWindow()
	{
		login();
		now += InitialSync.WINDOW_MS;

		sync.onGameStateChanged(GameState.CONNECTION_LOST);
		assertTrue(sync.onGameStateChanged(GameState.LOGGED_IN));
		assertTrue(sync.isActive());
	}

	@Test
	public void logoutAndLoginStartsWindowAgain()
	{
		login();
		now += InitialSync.WINDOW_MS;

		sync.onGameStateChanged(GameState.LOGIN_SCREEN);
		assertTrue(login());
	}

	@Test
	public void enabledWhileLoggedInIgnoresNextRegionLoad()
	{
		sync.onStartUp(true);

		sync.onGameStateChanged(GameState.LOADING);
		assertFalse(sync.onGameStateChanged(GameState.LOGGED_IN));
	}

	private boolean login()
	{
		sync.onGameStateChanged(GameState.LOGGING_IN);
		sync.onGameStateChanged(GameState.LOADING);
		return sync.onGameStateChanged(GameState.LOGGED_IN);
	}
}
