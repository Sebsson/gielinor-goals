/*
 * Copyright (c) 2026, Sebas
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.gielinorgoals;

import com.gielinorgoals.journal.JournalDays;
import com.gielinorgoals.journal.JournalView;
import com.gielinorgoals.model.DiaryJournal;
import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.NextGoals;
import com.gielinorgoals.template.CustomTemplates;
import com.gielinorgoals.template.QuestReadiness;
import com.gielinorgoals.template.QuestRequirementsDb;
import com.gielinorgoals.tracking.AccountStatus;
import com.gielinorgoals.tracking.AchievementTracker;
import com.gielinorgoals.tracking.CollectionLogCatalog;
import com.gielinorgoals.tracking.CollectionLogSnapshot;
import com.gielinorgoals.tracking.CollectionLogStructure;
import com.gielinorgoals.tracking.CollectionLogTracker;
import com.gielinorgoals.tracking.DiaryJournalParser;
import com.gielinorgoals.model.KillCountRequirement;
import com.gielinorgoals.tracking.GameSnapshot;
import com.gielinorgoals.tracking.HiscoreFetcher;
import com.gielinorgoals.tracking.KillCountMessages;
import com.gielinorgoals.tracking.InitialSync;
import com.gielinorgoals.tracking.ItemTracker;
import com.gielinorgoals.tracking.MilestoneTracker;
import com.gielinorgoals.tracking.SkillTracker;
import com.gielinorgoals.tracking.WatchedAchievements;
import com.gielinorgoals.ui.GielinorGoalsPanel;
import com.gielinorgoals.ui.GoalCompletedOverlay;
import com.gielinorgoals.ui.GoalCompletionNotifier;
import com.gielinorgoals.ui.DialogServices;
import com.gielinorgoals.ui.GoalMapWindow;
import com.gielinorgoals.ui.JournalWindow;
import com.gielinorgoals.ui.NextGoalOverlay;
import com.gielinorgoals.ui.PinnedGoalInfoBoxes;
import com.gielinorgoals.ui.PinnedGoalsDisplay;
import com.gielinorgoals.ui.PinnedGoalsOverlay;
import com.gielinorgoals.ui.PinnedIcons;
import com.gielinorgoals.ui.PinnedRow;
import com.gielinorgoals.ui.PinnedRows;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.InfoBoxMenuClicked;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Gielinor Goals",
	// Krävs av Filepath (export och import till fil).
	internalName = "gielinor-goals",
	description = "Goals that tick themselves off, ironman templates, kill count goals and a goal map",
	tags = {"goals", "todo", "checklist", "ironman", "progress", "templates", "kill count", "map"}
)
public class GielinorGoalsPlugin extends Plugin
{
	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ConfigManager configManager;

	@Inject
	private GoalManager goalManager;

	// Vilka mål som går att göra nu; samma urval för fliken Ready, overlayn och kartan.
	@Inject
	private ReadyGoalsSource readyGoals;

	@Inject
	private QuestRequirementsDb questRequirements;

	@Inject
	private SkillTracker skillTracker;

	@Inject
	private ItemTracker itemTracker;

	@Inject
	private AchievementTracker achievementTracker;

	@Inject
	private CollectionLogTracker collectionLogTracker;

	// Kontots milstolpar till äventyrsdagboken, även utan mål.
	@Inject
	private MilestoneTracker milestoneTracker;

	@Inject
	private CollectionLogCatalog collectionLogCatalog;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private GielinorGoalsConfig config;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private NextGoalOverlay nextGoalOverlay;

	@Inject
	private GoalCompletedOverlay goalCompletedOverlay;

	@Inject
	private GoalCompletionNotifier completionNotifier;

	@Inject
	private PinnedGoalsOverlay pinnedGoalsOverlay;

	@Inject
	private PinnedGoalInfoBoxes pinnedGoalInfoBoxes;

	@Inject
	private PinnedIcons pinnedIcons;

	// Fästa mål (D20): rader och puls. Skapas i startUp. EDT.
	private PinnedGoalsDisplay pinnedDisplay;

	@Inject
	private InitialSync initialSync;

	@Inject
	private HiscoreFetcher hiscoreFetcher;

	@Inject
	private AccountStatus accountStatus;

	@Inject
	private CustomTemplates customTemplates;

	// Egna templates är globala; när de ändras räknas uppdateringsmärkena om.
	private final Runnable onTemplatesChanged = () -> goalManager.templatesChanged();

	// Hiscores hämtas på första tick efter inloggning när spelarens namn finns. Klienttråden.
	private boolean hiscoreFetchPending;
	// Hiscore-aktiviteter som har KC-mål; ett nytt mål ger en hämtning av startvärdet. EDT.
	private Set<String> watchedHiscoreKeys;

	private GielinorGoalsPanel panel;
	private NavigationButton navigationButton;
	// Skapas första gången kartan öppnas. EDT.
	private GoalMapWindow mapWindow;
	// Skapas första gången dagboken öppnas. EDT.
	private JournalWindow journalWindow;
	// Senaste kopian av milstolparna från klienttråden. EDT.
	private JournalView journalView;
	private BufferedImage pluginIcon;

	// Senaste data från varje tracker; används bara på klienttråden.
	private Map<Skill, Long> latestXp = Collections.emptyMap();
	private GameSnapshot.Items latestItems = GameSnapshot.Items.UNKNOWN;
	private AchievementTracker.Achievements latestAchievements = AchievementTracker.Achievements.NONE;
	private CollectionLogSnapshot latestCollectionLog = CollectionLogSnapshot.UNKNOWN;

	@Override
	protected void startUp() throws Exception
	{
		panel = injector.getInstance(GielinorGoalsPanel.class);
		panel.setOpenMap(this::openMap);
		panel.setOpenJournal(this::openJournal);
		milestoneTracker.setListener(view -> SwingUtilities.invokeLater(() -> onJournalChanged(view)));
		injector.getInstance(DialogServices.class).setMapOpener(this::showOnMap);
		goalManager.setListener(this::onGoalsChanged);
		goalManager.setCompletionListener(this::announceCompleted);
		customTemplates.addListener(onTemplatesChanged);

		// Läs alla stats vid nästa tick om pluginet slås på medan man är inloggad.
		clientThread.invokeLater(() ->
		{
			boolean loggedIn = client.getGameState() == GameState.LOGGED_IN;
			// Pluginet kan slås på efter inloggning, då kommer inget VarbitChanged för kontotypen.
			if (loggedIn)
			{
				accountStatus.update(client.getVarbitValue(VarbitID.IRONMAN));
				// Ingen inloggning kommer som startar hämtningen.
				hiscoreFetchPending = true;
			}
			latestXp = Collections.emptyMap();
			latestItems = GameSnapshot.Items.UNKNOWN;
			latestAchievements = AchievementTracker.Achievements.NONE;
			latestCollectionLog = CollectionLogSnapshot.UNKNOWN;
			// Mitt i en laddningsskärm är man också inloggad; nästa LOGGED_IN är ingen ny inloggning.
			initialSync.onStartUp(loggedIn || client.getGameState() == GameState.LOADING);
			skillTracker.reset(loggedIn);
			itemTracker.reset(loggedIn);
			achievementTracker.reset();
			collectionLogTracker.reset();
			milestoneTracker.onStartUp(loggedIn);
		});

		BufferedImage icon = ImageUtil.loadImageResource(GielinorGoalsPlugin.class, "panel_icon.png");
		pluginIcon = icon;
		navigationButton = NavigationButton.builder()
			.tooltip("Gielinor Goals")
			.icon(icon)
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navigationButton);
		overlayManager.add(nextGoalOverlay);
		overlayManager.add(goalCompletedOverlay);
		startPinnedGoals(icon);

		// Mål som klarades medan pluginet var avstängt ska inte ge popups.
		initialSync.start();
		// Om pluginet slås på medan man redan är inloggad finns profilen redan.
		goalManager.loadProfile(configManager.getRSProfileKey());
	}

	@Override
	protected void shutDown() throws Exception
	{
		clientToolbar.removeNavigation(navigationButton);
		if (mapWindow != null)
		{
			mapWindow.close();
			mapWindow = null;
		}
		milestoneTracker.setListener(view ->
		{
		});
		if (journalWindow != null)
		{
			journalWindow.close();
			journalWindow = null;
		}
		injector.getInstance(DialogServices.class).setMapOpener(id ->
		{
		});
		overlayManager.remove(nextGoalOverlay);
		overlayManager.remove(goalCompletedOverlay);
		stopPinnedGoals();
		completionNotifier.clear();
		nextGoalOverlay.setView(NextGoals.View.EMPTY);
		goalManager.setListener(() ->
		{
		});
		goalManager.setCompletionListener(goals ->
		{
		});
		customTemplates.removeListener(onTemplatesChanged);
		goalManager.unload();
		achievementTracker.setWatched(WatchedAchievements.NONE);
		navigationButton = null;
		panel = null;
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		// Eventet kan komma från klienttråden; modellen ägs av EDT.
		String newProfile = event.getNewProfile();
		SwingUtilities.invokeLater(() ->
		{
			// Notiser från förra profilen visas inte, och första synken för den nya är tyst.
			completionNotifier.clear();
			initialSync.start();
			goalManager.loadProfile(newProfile);
		});
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		skillTracker.onStatChanged(event.getSkill(), event.getXp());
		itemTracker.onStatChanged(event.getSkill(), event.getXp());
		milestoneTracker.onStatChanged();
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		itemTracker.onMenuOptionClicked(event.getMenuOption(), event.getMenuTarget(), event.getItemId(),
			event.getParam1());
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		if (event.getActor() == client.getLocalPlayer())
		{
			itemTracker.onLocalPlayerDeath();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		skillTracker.onGameStateChanged(event.getGameState());
		itemTracker.onGameStateChanged(event.getGameState());
		achievementTracker.onGameStateChanged(event.getGameState());
		collectionLogTracker.onGameStateChanged(event.getGameState());
		milestoneTracker.onGameStateChanged(event.getGameState());

		// Första synken efter inloggning, världsbyte och återanslutning ska bara bocka av tyst.
		// En regionladdning (LOADING → LOGGED_IN) startar inget nytt fönster.
		if (initialSync.onGameStateChanged(event.getGameState()))
		{
			hiscoreFetchPending = true;
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			completionNotifier.clear();
			accountStatus.reset();
		}
	}

	/**
	 * Läser en diary-journal när den öppnas. Högre prioritet än RuneLites Diary Requirements-plugin,
	 * så att texten läses innan den pluginen lägger till sina krav i raderna.
	 */
	@Subscribe(priority = 1)
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.OBJECTBOX)
		{
			itemTracker.onTextBoxOpened();
			return;
		}
		if (event.getGroupId() != InterfaceID.JOURNALSCROLL)
		{
			return;
		}

		Widget title = client.getWidget(InterfaceID.Journalscroll.TITLE);
		Widget textLayer = client.getWidget(InterfaceID.Journalscroll.TEXTLAYER);
		if (title == null || textLayer == null
			|| !Text.removeTags(title.getText()).toLowerCase(Locale.ROOT).startsWith("achievement diary"))
		{
			return;
		}

		Widget[] children = textLayer.getStaticChildren();
		if (children == null || children.length < 2)
		{
			return;
		}

		// Första raden är områdets rubrik, resten är nivåer och uppgifter.
		List<String> lines = new ArrayList<>();
		for (int i = 1; i < children.length; i++)
		{
			lines.add(children[i].getText());
		}
		DiaryJournal journal = DiaryJournalParser.parse(children[0].getText(), lines);
		if (journal != null && !journal.getMismatchedTiers().isEmpty())
		{
			// Felsökning om Jagex ändrar journalens format: vilka nivåer som inte gick att läsa.
			log.debug("Diary journal {} could not be read for tiers {}", journal.getArea(), journal.getMismatchedTiers());
		}
		if (journal == null)
		{
			return;
		}

		SwingUtilities.invokeLater(() ->
		{
			List<String> messages = goalManager.applyDiaryJournal(journal);
			messages.forEach(this::sendChatMessage);
		});
	}

	private void sendChatMessage(String text)
	{
		String message = new ChatMessageBuilder()
			.append(ChatColorType.HIGHLIGHT)
			.append("Gielinor Goals: ")
			.append(ChatColorType.NORMAL)
			.append(Text.escapeJagex(text))
			.build();
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage(message)
			.build());
	}

	/**
	 * Spelets räknemeddelanden (kill count, chest count och klarade clues, absoluta värden) och
	 * nya föremål i collection loggen.
	 */
	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}
		itemTracker.onChatMessage(event.getMessage());
		collectionLogTracker.onChatMessage(event.getMessage());
		KillCountMessages.Count count = KillCountMessages.parse(event.getMessage());
		if (count == null)
		{
			return;
		}
		String profile = configManager.getRSProfileKey();
		String key = KillCountRequirement.counterKey(KillCountRequirement.ActivityType.HISCORE, count.getSkill().name());
		SwingUtilities.invokeLater(() -> goalManager.recordChatCount(profile, key, count.getCount()));
	}

	/**
	 * En NPC dog och gav loot; räknar upp NPC-mål med samma namn.
	 */
	@Subscribe
	public void onNpcLootReceived(NpcLootReceived event)
	{
		String profile = configManager.getRSProfileKey();
		String name = event.getNpc().getName();
		SwingUtilities.invokeLater(() -> goalManager.recordNpcKill(profile, name));
	}

	// Körs på EDT efter varje ändring i målen. Har ett KC-mål för en hiscore-aktivitet
	// tillkommit hämtas hiscores, så att målet får ett startvärde.
	private void requestHiscoresForNewGoals()
	{
		Set<String> keys = new HashSet<>();
		for (String key : goalManager.watchedCounterKeys())
		{
			if (key.startsWith("hiscore:"))
			{
				keys.add(key);
			}
		}
		boolean added = watchedHiscoreKeys != null && !watchedHiscoreKeys.containsAll(keys);
		watchedHiscoreKeys = keys;
		if (added)
		{
			clientThread.invokeLater(() -> hiscoreFetcher.request(configManager.getRSProfileKey(), true));
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarbitId() == VarbitID.IRONMAN)
		{
			accountStatus.update(event.getValue());
		}
		// Kommer mycket ofta; trackern läser först vid nästa tick.
		achievementTracker.onVarChanged();
		itemTracker.onVarbitChanged(event.getVarbitId());
		milestoneTracker.onVarbitChanged(event.getVarbitId());
		// Varbit-event bär också varpens id men med varbitens värde.
		if (event.getVarbitId() == -1)
		{
			collectionLogTracker.onVarpChanged(event.getVarpId(), event.getValue());
		}
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		collectionLogTracker.onScriptPreFired(event);
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		itemTracker.onItemContainerChanged(event.getContainerId(), event.getItemContainer());
		collectionLogTracker.onItemContainerChanged(event.getContainerId(), event.getItemContainer());
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		// Profilen fångas här på klienttråden, tillsammans med datan den hör till.
		String profile = configManager.getRSProfileKey();

		// Spelarens namn finns först en bit efter inloggningen; cooldownen sköts av hämtaren.
		if (hiscoreFetchPending && profile != null && client.getLocalPlayer() != null
			&& client.getLocalPlayer().getName() != null)
		{
			hiscoreFetchPending = false;
			hiscoreFetcher.request(profile, false);
		}

		Map<Skill, Long> xp = skillTracker.onGameTick();
		GameSnapshot.Items items = itemTracker.onGameTick(profile);
		AchievementTracker.Achievements achievements = achievementTracker.onGameTick();
		CollectionLogSnapshot collectionLog = collectionLogTracker.onGameTick(profile);
		milestoneTracker.onGameTick(profile, collectionLog);
		if (xp == null && items == null && achievements == null && collectionLog == null)
		{
			return;
		}

		if (xp != null)
		{
			latestXp = xp;
		}
		if (items != null)
		{
			latestItems = items;
		}
		if (achievements != null)
		{
			latestAchievements = achievements;
		}
		if (collectionLog != null)
		{
			latestCollectionLog = collectionLog;
		}

		GameSnapshot snapshot = new GameSnapshot(latestXp, latestItems, latestAchievements,
			latestCollectionLog);
		SwingUtilities.invokeLater(() -> goalManager.updateGameData(profile, snapshot));
	}

	// Körs på EDT efter varje ändring i målen eller spelläget.
	private void onGoalsChanged()
	{
		if (panel != null)
		{
			panel.rebuild();
		}
		if (mapWindow != null)
		{
			mapWindow.refresh();
		}
		if (journalWindow != null)
		{
			journalWindow.refresh();
		}
		achievementTracker.setWatched(WatchedAchievements.from(goalManager.getTree(),
			questId -> QuestReadiness.prerequisites(questRequirements, questId)));
		requestHiscoresForNewGoals();
		nextGoalOverlay.setView(goalManager.hasProfile()
			? NextGoals.view(readyGoals.get(), goalManager::getProgress, config.overlayGoalCount())
			: NextGoals.View.EMPTY);
		updatePinnedGoals();
	}

	// Fästa mål. Lossning av klara mål styrs av config, som måste vara satt innan profilen laddas.
	private void startPinnedGoals(BufferedImage icon)
	{
		goalManager.setUnpinCompleted(config.unpinCompleted());
		pinnedDisplay = new PinnedGoalsDisplay(System::currentTimeMillis, delay ->
		{
			Timer timer = new Timer(delay + 50, e ->
			{
				if (pinnedDisplay != null)
				{
					pinnedDisplay.expire();
				}
			});
			timer.setRepeats(false);
			timer.start();
		});
		pinnedDisplay.addListener(this::showPinnedRows);
		pinnedGoalInfoBoxes.init(this, icon);
		pinnedIcons.setOnLoaded(pinnedGoalInfoBoxes::imageLoaded);
		pinnedGoalsOverlay.setEnabled(config.pinnedDisplay() == PinnedDisplay.OVERLAY);
		overlayManager.add(pinnedGoalsOverlay);
	}

	private void stopPinnedGoals()
	{
		overlayManager.remove(pinnedGoalsOverlay);
		pinnedGoalsOverlay.setRows(Collections.emptyList());
		pinnedGoalInfoBoxes.clear();
		pinnedIcons.setOnLoaded((id, image) ->
		{
		});
		pinnedIcons.clear();
		// En väntande timer gör inget när visningen är borta.
		pinnedDisplay = null;
	}

	// Räknas om när målen eller progressen ändras (t.ex. när inventory ändras vid crafting),
	// aldrig per frame. Oförändrade rader lämnas inte vidare. EDT.
	private void updatePinnedGoals()
	{
		if (pinnedDisplay == null)
		{
			return;
		}
		if (!goalManager.hasProfile())
		{
			pinnedDisplay.update(null, Collections.emptyList(), id -> null);
			return;
		}
		List<PinnedRow> rows = PinnedRows.build(goalManager.getPinnedGoals(), goalManager.getTree(),
			goalManager::getProgress, goalManager.getCounters()::value);
		pinnedDisplay.update(goalManager.getProfileKey(), rows, id ->
		{
			Goal goal = goalManager.getTree().find(id);
			return goal == null ? null : PinnedRows.row(goal, goalManager.getTree(), goalManager::getProgress,
				goalManager.getCounters()::value);
		}, initialSync.isActive());
	}

	// Nya rader till den visningsform som är vald. EDT.
	private void showPinnedRows(List<PinnedRow> rows)
	{
		pinnedIcons.prepare(rows);
		pinnedGoalsOverlay.setRows(rows);
		if (config.pinnedDisplay() == PinnedDisplay.INFOBOX)
		{
			pinnedGoalInfoBoxes.show(rows);
		}
		else
		{
			pinnedGoalInfoBoxes.clear();
		}
	}

	@Subscribe
	public void onInfoBoxMenuClicked(InfoBoxMenuClicked event)
	{
		if (event.getInfoBox() instanceof PinnedGoalInfoBoxes.PinnedInfoBox
			&& PinnedGoalInfoBoxes.UNPIN.equals(event.getEntry().getOption()))
		{
			String goalId = ((PinnedGoalInfoBoxes.PinnedInfoBox) event.getInfoBox()).getRow().getGoalId();
			SwingUtilities.invokeLater(() -> goalManager.unpin(goalId));
		}
	}

	// Knappen "Map" i panelen; ett nytt klick tar fram det befintliga fönstret. EDT.
	private void openMap()
	{
		mapWindow().open();
	}

	// "Show on map" från panelens meny och popupen. EDT.
	private void showOnMap(String goalId)
	{
		mapWindow().showGoal(goalId);
	}

	private GoalMapWindow mapWindow()
	{
		if (mapWindow == null)
		{
			mapWindow = new GoalMapWindow(goalManager, readyGoals, config, configManager,
				injector.getInstance(DialogServices.class), pluginIcon);
		}
		return mapWindow;
	}

	// Knappen "Journal" i Completed-fliken. EDT.
	private void openJournal()
	{
		if (journalWindow == null)
		{
			journalWindow = new JournalWindow(goalManager, () -> journalView, new JournalDays.Names()
			{
				@Override
				public String quest(int questId)
				{
					Quest quest = AchievementTracker.questsById().get(questId);
					return quest == null ? null : quest.getName();
				}

				@Override
				public int logItem(int itemId)
				{
					CollectionLogStructure structure = collectionLogCatalog.structureIfRead();
					return structure == null ? -1 : structure.canonical(itemId);
				}
			}, config, configManager, pluginIcon);
		}
		journalWindow.open();
	}

	private void onJournalChanged(JournalView view)
	{
		journalView = view;
		if (journalWindow != null)
		{
			journalWindow.refresh();
		}
	}

	@Subscribe
	public void onOverlayMenuClicked(OverlayMenuClicked event)
	{
		if (event.getOverlay() != goalCompletedOverlay
			|| !GoalCompletedOverlay.SHOW_ON_MAP.equals(event.getEntry().getOption()))
		{
			return;
		}
		String goalId = goalCompletedOverlay.getShownGoalId();
		if (goalId != null)
		{
			SwingUtilities.invokeLater(() -> showOnMap(goalId));
		}
	}

	// Anropas bara för automatiskt klarade mål; manuella bockar i panelen går inte hit.
	private void announceCompleted(List<Goal> goals)
	{
		completionNotifier.onAutoCompleted(goalManager.getTree(), goals);
		if (!config.notifyOnCompletion())
		{
			return;
		}

		for (Goal goal : goals)
		{
			String message = new ChatMessageBuilder()
				.append(ChatColorType.HIGHLIGHT)
				.append("Goal completed: ")
				.append(ChatColorType.NORMAL)
				.append(Text.escapeJagex(goal.getDisplayTitle()))
				.build();

			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.GAMEMESSAGE)
				.runeLiteFormattedMessage(message)
				.build());
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (GielinorGoalsConfig.GROUP.equals(event.getGroup())
			&& (GielinorGoalsConfig.PINNED_DISPLAY_KEY.equals(event.getKey())
			|| GielinorGoalsConfig.UNPIN_COMPLETED_KEY.equals(event.getKey())))
		{
			SwingUtilities.invokeLater(this::pinnedConfigChanged);
		}
		if (GielinorGoalsConfig.GROUP.equals(event.getGroup())
			&& (GielinorGoalsConfig.HIDE_COMPLETED_KEY.equals(event.getKey())
			|| GielinorGoalsConfig.OVERLAY_GOAL_COUNT_KEY.equals(event.getKey())
			|| GielinorGoalsConfig.SHOW_TIME_TO_COMPLETE_KEY.equals(event.getKey())))
		{
			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					onGoalsChanged();
				}
			});
		}
	}

	// Byte av visningsform eller unpinCompleted. EDT.
	private void pinnedConfigChanged()
	{
		if (pinnedDisplay == null)
		{
			return;
		}
		pinnedGoalsOverlay.setEnabled(config.pinnedDisplay() == PinnedDisplay.OVERLAY);
		// Slås lossningen på lossas redan klara mål, och lyssnaren ritar om.
		goalManager.setUnpinCompleted(config.unpinCompleted());
		showPinnedRows(pinnedDisplay.getRows());
	}

	@Provides
	GielinorGoalsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(GielinorGoalsConfig.class);
	}
}
