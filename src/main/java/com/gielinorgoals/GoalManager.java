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

import com.gielinorgoals.model.*;
import com.gielinorgoals.persistence.*;
import com.gielinorgoals.template.*;
import com.gielinorgoals.tracking.InitialSync;
import com.google.gson.Gson;
import java.time.*;
import java.util.*;
import java.util.function.*;
import javax.annotation.Nullable;
import javax.inject.*;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

/**
 * Äger målträdet för den aktiva RuneScape-profilen, utvärderar automatiska mål mot
 * senaste spelläget och sparar varje ändring via ConfigManager. Alla metoder anropas på EDT.
 */
@Slf4j
@Singleton
public class GoalManager {
	static final String GOALS_KEY = "goals";
	static final String CORRUPT_BACKUP_KEY = "goalsCorruptBackup";
	// Kopia av datan som den såg ut före migrering till version N.
	static final String MIGRATION_BACKUP_KEY_PREFIX = "goalsBackupBeforeV";

	/**
	 * Var målen sparas per profil. I pluginet är det ConfigManager; tester använder en karta.
	 */
	interface Storage {
		@Nullable
		String get(String profileKey, String key);

		void set(String profileKey, String key, String value);
	}

	private final Storage storage;
	private final GoalSerializer serializer;
	private final InitialSync initialSync;

	/**
	 * Räknas upp varje gång målen sparas eller en profil laddas, men inte när bara
	 * progressen ändras. Vyer som bara bryr sig om målen (t.ex. Completed-fliken)
	 * kan jämföra den för att slippa bygga om vid varje tick.
	 */
	@Getter
	private long revision;

	// Profilen fångas vid laddning så att ändringar efter utloggning hamnar rätt.
	@Getter
	@Nullable
	private String profileKey;
	@Getter
	private GoalTree tree = new GoalTree();
	// Nuvarande värden per aktivitet för den laddade profilen; sparas tillsammans med målen.
	@Getter
	private ActivityCounters counters = new ActivityCounters();
	@Getter
	private LoadResult.Status loadStatus = LoadResult.Status.OK;
	// Mål fästa på skärmen för den laddade profilen; sparas tillsammans med målen.
	private PinnedGoals pinned = new PinnedGoals();
	// Config unpinCompleted: klara mål lossas när de sparas.
	private boolean unpinCompleted = true;

	// Senaste spelläget och vilken profil det hör till.
	private GameData gameData = GameData.EMPTY;
	// Tester byter klockan.
	@Setter(AccessLevel.PACKAGE)
	private Clock clock = Clock.systemDefaultZone();
	@Nullable
	private String gameDataProfileKey;
	private Map<String, GoalProgress> progress = Collections.emptyMap();

	@Setter
	private Runnable listener = () -> {
	};
	/**
	 * Anropas med mål som bockats av automatiskt när spelläget ändrats.
	 */
	@Setter
	private Consumer<List<Goal>> completionListener = goals -> {
	};

	@Inject
	GoalManager(ConfigManager configManager, Gson gson, InitialSync initialSync) {
		this(new Storage() {
			@Override
			public String get(String profileKey, String key) {
				return configManager.getConfiguration(GielinorGoalsConfig.GROUP, profileKey, key);
			}

			@Override
			public void set(String profileKey, String key, String value) {
				configManager.setConfiguration(GielinorGoalsConfig.GROUP, profileKey, key, value);
			}
		}, gson, initialSync);
	}

	GoalManager(Storage storage, Gson gson, InitialSync initialSync) {
		this.storage = storage;
		this.serializer = new GoalSerializer(gson, new SchemaMigrator());
		this.initialSync = initialSync;
	}

	/**
	 * Dagens datum i lokal tid, som slutdatumen jämförs med.
	 */
	public LocalDate today() {
		return LocalDate.now(clock);
	}

	public boolean hasProfile() {
		return profileKey != null;
	}

	public boolean isEditable() {
		return hasProfile() && loadStatus != LoadResult.Status.NEWER_VERSION;
	}

	@Nullable
	public GoalProgress getProgress(String goalId) {
		return progress.get(goalId);
	}

	/**
	 * @return när banken senast sågs för den laddade profilen, eller null om det är okänt
	 */
	@Nullable
	public Long getBankSeenAt() {
		if (!hasProfile() || !Objects.equals(profileKey, gameDataProfileKey)) {
			return null;
		}
		return gameData.getBankSeenAt();
	}

	/**
	 * @return namnen på förvaringarna vars innehåll är känt för den laddade profilen (D44)
	 */
	public Set<String> getKnownStorages() {
		if (!hasProfile() || !Objects.equals(profileKey, gameDataProfileKey)) {
			return Collections.emptySet();
		}
		return gameData.getKnownStorages();
	}

	/**
	 * @return namnen på förvaringarna som bärs i en variant utan Check, för den laddade profilen (D46)
	 */
	public Set<String> getStoragesWithoutCheck() {
		if (!hasProfile() || !Objects.equals(profileKey, gameDataProfileKey)) {
			return Collections.emptySet();
		}
		return gameData.getStoragesWithoutCheck();
	}

	/**
	 * Senaste spelläget om det hör till den laddade profilen, annars ett tomt läge, tillsammans
	 * med profilens räknare.
	 */
	public GameData getCurrentGameData() {
		return new CountedGameData(hasGameData() ? gameData : GameData.EMPTY, counters);
	}

	/**
	 * @param exceptGoalId mål som inte räknas, t.ex. det som håller på att redigeras
	 */
	public boolean hasGoalWithRequirement(Requirement requirement, @Nullable String exceptGoalId) {
		for (Goal goal : tree.flatten()) {
			if (!goal.getId().equals(exceptGoalId) && requirement.equals(goal.getRequirement())) {
				return true;
			}
		}
		return false;
	}

	public boolean hasGameData() {
		return hasProfile() && Objects.equals(profileKey, gameDataProfileKey);
	}

	public void loadProfile(@Nullable String newProfileKey) {
		profileKey = newProfileKey;
		if (newProfileKey == null) {
			unload();
			return;
		}

		String json = storage.get(newProfileKey, GOALS_KEY);
		LoadResult result = serializer.deserialize(json);
		loadStatus = result.getStatus();
		tree = result.getTree();
		counters = result.getCounters();
		pinned = result.getPinned();

		if (result.getStatus() == LoadResult.Status.CORRUPT) {
			// Rådatan sparas undan innan något kan skriva över den.
			log.warn("Could not read saved goals, keeping a backup");
			storage.set(newProfileKey, CORRUPT_BACKUP_KEY, json);
		} else if (result.isMigrated()) {
			storage.set(newProfileKey,
				MIGRATION_BACKUP_KEY_PREFIX + SchemaMigrator.CURRENT_VERSION, json);
			save();
		}

		// Mål som nåtts medan pluginet var avstängt bockas av tyst, med ungefärligt datum.
		if (markApprox(evaluate())) {
			save();
		}
		revision++;
		listener.run();
	}

	public void unload() {
		counters = new ActivityCounters();
		pinned = new PinnedGoals();
		profileKey = null;
		tree = new GoalTree();
		loadStatus = LoadResult.Status.OK;
		progress = Collections.emptyMap();
		revision++;
		listener.run();
	}

	/**
	 * Nytt spelläge från trackers. Data från en annan profil än den laddade ignoreras.
	 */
	public void updateGameData(@Nullable String dataProfileKey, GameData data) {
		gameDataProfileKey = dataProfileKey;
		gameData = data;

		Map<String, GoalProgress> before = progress;
		List<Goal> completed = evaluate();
		if (!completed.isEmpty()) {
			// I första synken upptäcks mål som klarades offline; då är datumet ungefärligt.
			if (initialSync.isActive()) {
				markApprox(completed);
				save();
				completionListener.accept(completed);
			} else {
				List<Goal> announced = withoutFirstReadings(completed, before, data);
				save();
				if (!announced.isEmpty()) {
					completionListener.accept(announced);
				}
			}
		}
		listener.run();
	}

	/**
	 * Mål vars data lästes för första gången (t.ex. quests, diaries och combat achievements,
	 * som bara läses när de bevakas, alltså först ticket efter att en template satts in) var
	 * klara redan innan; de bockas av tyst med ungefärligt datum. Ett räknarmål som blev klart
	 * samtidigt annonseras bara om något av dess nyss klara delmål gör det. Övriga mål utan eget krav
	 * (doneWhen) följer med tyst om alla krav som klarades i samma utvärdering var sådana
	 * förstagångsläsningar, så att en insatt template inte ger en popup-flod.
	 *
	 * @return målen som ska annonseras
	 */
	private List<Goal> withoutFirstReadings(List<Goal> completed, Map<String, GoalProgress> before,
		GameData data) {
		List<Goal> announced = new ArrayList<>();
		List<Goal> quiet = new ArrayList<>();
		List<Goal> withoutRequirement = new ArrayList<>();
		for (Goal goal : completed) {
			if (goal.getRequirement() == null) {
				withoutRequirement.add(goal);
			} else if (completedNow(goal, before, data)) {
				announced.add(goal);
			} else {
				quiet.add(goal);
			}
		}
		boolean allQuiet = announced.isEmpty() && !quiet.isEmpty();
		// Delmål klaras före sina räknarmål, så de är redan fördelade.
		for (Goal goal : withoutRequirement) {
			List<Goal> children = tree.getChildren(goal);
			boolean isQuiet = allQuiet;
			if (goal.isAggregate() && !isDoneByOtherGoal(goal) && !Collections.disjoint(children, quiet)) {
				isQuiet = Collections.disjoint(children, announced);
			}
			(isQuiet ? quiet : announced).add(goal);
		}
		markApprox(quiet);
		// Samma ordning som utvärderingen gav.
		List<Goal> ordered = new ArrayList<>(completed);
		ordered.retainAll(announced);
		return ordered;
	}

	private static boolean completedNow(Goal goal, Map<String, GoalProgress> before, GameData data) {
		Boolean live = goal.getRequirement().isLive(data);
		return live != null ? live : before.containsKey(goal.getId());
	}

	/**
	 * Spelets eget räknemeddelande i chatten. Värdet är absolut och vinner alltid.
	 *
	 * @param dataProfileKey profilen när meddelandet kom; ignoreras om en annan profil är laddad
	 */
	public void recordChatCount(@Nullable String dataProfileKey, String counterKey, long value) {
		changeCounters(dataProfileKey, true, counters -> counters.applyChat(counterKey, value, System.currentTimeMillis()));
	}

	/**
	 * Värden från hiscores. Används bara där inget värde finns eller där hiscores är högre.
	 * De säger inte när antalet nåddes, så mål som klaras får alltid ungefärligt datum.
	 */
	public void recordHiscores(@Nullable String dataProfileKey, Map<String, Long> values) {
		changeCounters(dataProfileKey, false, counters -> {
			long now = System.currentTimeMillis();
			boolean changed = false;
			for (Map.Entry<String, Long> entry : values.entrySet()) {
				changed |= counters.applyHiscore(entry.getKey(), entry.getValue(), now);
			}
			return changed;
		});
	}

	/**
	 * En NPC dog och gav loot. Räknas bara om något mål följer just den NPC:n.
	 */
	public void recordNpcKill(@Nullable String dataProfileKey, @Nullable String npcName) {
		if (npcName == null) {
			return;
		}
		String key = KillCountRequirement.counterKey(KillCountRequirement.ActivityType.NPC, npcName);
		if (!watchedCounterKeys().contains(key)) {
			return;
		}
		changeCounters(dataProfileKey, true, counters -> {
			counters.addLoot(key, System.currentTimeMillis());
			return true;
		});
	}

	/**
	 * Användaren anger ett värde själv ("Set value...").
	 */
	public void setCounter(String counterKey, long value) {
		changeCounters(profileKey, true, counters -> counters.setManual(counterKey, value, System.currentTimeMillis()));
	}

	/**
	 * +1/−1 från användaren.
	 */
	public void adjustCounter(String counterKey, long delta) {
		changeCounters(profileKey, true, counters -> counters.adjustManual(counterKey, delta, System.currentTimeMillis()));
	}

	/**
	 * Räknarnycklar som något KC-mål följer.
	 */
	public Set<String> watchedCounterKeys() {
		Set<String> keys = new HashSet<>();
		for (Goal goal : tree.flatten()) {
			if (goal.getRequirement() instanceof KillCountRequirement) {
				keys.add(((KillCountRequirement) goal.getRequirement()).counterKey());
			}
			// Torrhetsmätaren behöver räknaren även utan KC-mål på aktiviteten.
			if (DryMeter.sourceOf(goal) != null && !goal.isCompleted()) {
				keys.add(goal.getDropSource().counterKey());
			}
		}
		return keys;
	}

	// Ändrar räknarna och kör sedan samma väg som ett nytt spelläge: utvärdering, popup
	// för mål som klarades (tyst med ungefärligt datum under första synken) och sparning.
	// exactTime: om det nya värdet nåddes just nu, till skillnad från ett som bara lästes.
	private void changeCounters(@Nullable String dataProfileKey, boolean exactTime,
		Predicate<ActivityCounters> change) {
		if (!isEditable() || !Objects.equals(profileKey, dataProfileKey) || !change.test(counters)) {
			return;
		}

		List<Goal> completed = evaluate();
		if (!exactTime || initialSync.isActive()) {
			markApprox(completed);
		}
		save();
		if (!completed.isEmpty()) {
			completionListener.accept(completed);
		}
		listener.run();
	}

	/**
	 * Lägger in uppgifterna från en öppnad diary-journal som delmål under de diary-mål
	 * som gäller samma område, och bockar av uppgifter som är överstrukna i journalen.
	 * Befintliga delmål matchas på text, så egna ändringar och manuella bockar finns kvar.
	 *
	 * @return meddelanden att visa i chatten (tomt om inget hände)
	 */
	public List<String> applyDiaryJournal(DiaryJournal journal) {
		List<String> messages = new ArrayList<>();
		if (!isEditable()) {
			return messages;
		}

		long now = System.currentTimeMillis();
		boolean changed = false;
		for (Goal goal : tree.flatten()) {
			if (!(goal.getRequirement() instanceof DiaryRequirement) || goal.isCompleted()) {
				continue;
			}
			DiaryRequirement diary = (DiaryRequirement) goal.getRequirement();
			if (diary.getArea() != journal.getArea()) {
				continue;
			}

			Integer mismatched = journal.getMismatchedTiers().get(diary.getTier());
			if (mismatched != null) {
				messages.add("Could not read the " + diary.describe() + " tasks (found " + mismatched + " of "
					+ diary.getArea().taskTotalFor(diary.getTier()) + ").");
				continue;
			}

			int added = 0;
			int ticked = 0;
			for (DiaryJournal.Task task : journal.tasks(diary.getTier())) {
				Goal child = findChildByTitle(goal, task.getText());
				if (child == null) {
					child = new Goal(task.getText());
					// Journalen säger bara att uppgiften är gjord, inte när.
					if (task.isDone()) {
						child.markCompleted(true, now, true);
					}
					tree.add(goal.getId(), child);
					added++;
				} else if (task.isDone() && !child.isCompleted()) {
					child.markCompleted(true, now, true);
					ticked++;
				}
			}

			if (added > 0) {
				messages.add("Added " + added + " tasks to " + goal.getDisplayTitle() + ".");
			}
			if (ticked > 0) {
				messages.add("Ticked off " + ticked + " " + diary.describe() + " tasks.");
			}
			changed |= added > 0 || ticked > 0;
		}

		if (changed) {
			markApprox(evaluate());
			save();
			listener.run();
		}
		return messages;
	}

	@Nullable
	private Goal findChildByTitle(Goal parent, String title) {
		for (Goal child : tree.getChildren(parent)) {
			if (title.equalsIgnoreCase(child.getTitle())) {
				return child;
			}
		}
		return null;
	}

	public void addGoal(@Nullable String parentId, String title, @Nullable String note, @Nullable Requirement requirement) {
		addGoal(parentId, title, note, requirement, false);
	}

	/**
	 * @param aggregate visa målet som räknare över sina delmål ("X/Y")
	 */
	public void addGoal(@Nullable String parentId, String title, @Nullable String note, @Nullable Requirement requirement,
		boolean aggregate) {
		addGoal(parentId, title, note, requirement, aggregate, null);
	}

	/**
	 * @param dropSource var föremålet droppar; ignoreras om kravet inte är ett föremål
	 */
	public void addGoal(@Nullable String parentId, String title, @Nullable String note, @Nullable Requirement requirement,
		boolean aggregate, @Nullable DropSource dropSource) {
		addGoal(parentId, title, note, requirement, aggregate, dropSource, null);
	}

	public void addGoal(@Nullable String parentId, String title, @Nullable String note, @Nullable Requirement requirement,
		boolean aggregate, @Nullable DropSource dropSource, @Nullable LocalDate deadline) {
		String trimmed = title.trim();
		if (trimmed.isEmpty() && requirement == null) {
			return;
		}

		Goal goal = new Goal(trimmed);
		goal.setNote(emptyToNull(note));
		goal.setRequirement(requirement);
		goal.setAggregate(aggregate);
		goal.setDropSource(DryMeter.canHaveSource(requirement) ? dropSource : null);
		goal.setDeadline(deadline);
		apply(tree -> tree.add(parentId, goal));
	}

	public void editGoal(String id, String title, @Nullable String note, @Nullable Requirement requirement) {
		Goal goal = tree.find(id);
		editGoal(id, title, note, requirement, goal != null && goal.isAggregate());
	}

	public void editGoal(String id, String title, @Nullable String note, @Nullable Requirement requirement,
		boolean aggregate) {
		Goal goal = tree.find(id);
		editGoal(id, title, note, requirement, aggregate, goal == null ? null : goal.getDropSource());
	}

	/**
	 * @param dropSource var föremålet droppar; tas bort om kravet inte är ett föremål
	 */
	public void editGoal(String id, String title, @Nullable String note, @Nullable Requirement requirement,
		boolean aggregate, @Nullable DropSource dropSource) {
		Goal goal = tree.find(id);
		editGoal(id, title, note, requirement, aggregate, dropSource, goal == null ? null : goal.getDeadline());
	}

	public void editGoal(String id, String title, @Nullable String note, @Nullable Requirement requirement,
		boolean aggregate, @Nullable DropSource dropSource, @Nullable LocalDate deadline) {
		String trimmed = title.trim();
		if (trimmed.isEmpty() && requirement == null) {
			return;
		}

		apply(tree -> {
			Goal goal = tree.find(id);
			if (goal == null) {
				return false;
			}

			// Ett nytt krav kan vara olöst, så då börjar målet om som ej klart.
			if (!Objects.equals(goal.getRequirement(), requirement) && requirement != null) {
				goal.markCompleted(false, 0L);
			}
			goal.setTitle(trimmed);
			goal.setNote(emptyToNull(note));
			goal.setRequirement(requirement);
			goal.setDropSource(DryMeter.canHaveSource(requirement) ? dropSource : null);
			goal.setDeadline(deadline);
			applyAggregate(goal, aggregate);
			return true;
		});
	}

	/**
	 * @param deadline nytt slutdatum, eller null för att ta bort det
	 */
	public void setDeadline(String id, @Nullable LocalDate deadline) {
		apply(tree -> {
			Goal goal = tree.find(id);
			if (goal == null || Objects.equals(goal.getDeadline(), deadline)) {
				return false;
			}
			goal.setDeadline(deadline);
			return true;
		});
	}

	/**
	 * Slår på eller av räknarvisningen. Påslagen fälls målet ihop, eftersom poängen är
	 * att se "142/170" i stället för alla delmål.
	 */
	public void setAggregate(String id, boolean aggregate) {
		apply(tree -> {
			Goal goal = tree.find(id);
			if (goal == null || goal.isAggregate() == aggregate) {
				return false;
			}
			applyAggregate(goal, aggregate);
			return true;
		});
	}

	/**
	 * Kopplar ett mål till en egen template som just sparats från det, så att "Update from
	 * template" fungerar. Mål i delgrafen utan nod-nyckel får nyckeln för sin nod i templaten;
	 * befintliga nycklar (t.ex. från en annan template) behålls.
	 *
	 * @param keys mål-id → nod-nyckel, från {@link com.gielinorgoals.template.TemplateExport}
	 */
	public void adoptTemplate(String rootId, String templateId, Map<String, String> keys) {
		apply(tree -> {
			Goal root = tree.find(rootId);
			if (root == null) {
				return false;
			}
			root.setTemplateId(templateId);
			root.setTemplateParams(new LinkedHashMap<>(Map.of(TemplateUpdates.QUEST_CHAINS_PARAM, 0)));
			root.setTemplateChoices(null);
			root.setTemplateIgnoredKeys(null);
			for (Map.Entry<String, String> entry : keys.entrySet()) {
				Goal goal = tree.find(entry.getKey());
				if (goal != null && goal != root && goal.getTemplateNodeKey() == null) {
					goal.setTemplateNodeKey(entry.getValue());
				}
			}
			return true;
		});
	}

	/**
	 * En egen template har ändrats eller tagits bort: uppdateringsmärkena räknas om.
	 */
	public void templatesChanged() {
		revision++;
		listener.run();
	}

	private static void applyAggregate(Goal goal, boolean aggregate) {
		if (aggregate && !goal.isAggregate()) {
			goal.setExpanded(false);
		}
		goal.setAggregate(aggregate);
	}

	/**
	 * Kopplar ett befintligt mål under ytterligare en förälder. Vägrar om det skulle bli en cykel.
	 */
	public void link(String parentId, String childId) {
		apply(tree -> tree.link(parentId, childId));
	}

	/**
	 * Tar bort kopplingen till en förälder; utan föräldrar kvar blir målet ett rotmål.
	 */
	public void unlink(String parentId, String childId) {
		apply(tree -> tree.unlink(parentId, childId));
	}

	public void removeGoal(String id) {
		apply(tree -> tree.remove(id));
	}

	/**
	 * Om målet är klart för att ett mål det nämner i {@code doneWhen} är klart. Ett sådant
	 * mål går inte att avmarkera: utvärderingen skulle bocka av det igen direkt, och då med
	 * dagens datum som ungefärligt i stället för det riktiga.
	 */
	public boolean isDoneByOtherGoal(Goal goal) {
		if (!goal.isCompleted() || goal.getDoneWhen() == null || goal.getDoneWhen().isEmpty()) {
			return false;
		}
		Set<String> keys = new HashSet<>(goal.getDoneWhen());
		for (Goal other : tree.flatten()) {
			if (other != goal && other.isCompleted() && keys.contains(TemplateKeys.of(other))) {
				return true;
			}
		}
		return false;
	}

	public void setCompleted(String id, boolean completed) {
		Goal target = tree.find(id);
		if (!completed && target != null && isDoneByOtherGoal(target)) {
			return;
		}
		apply(tree -> {
			if (!tree.setCompleted(id, completed, System.currentTimeMillis())) {
				return false;
			}
			if (completed) {
				recordObtainedKc(List.of(tree.find(id)));
			} else if (!isMetInGame(id)) {
				// Är kravet redan uppfyllt klaras målet igen direkt; då rörs inte föräldrarna,
				// så att de varken får popup eller nytt datum.
				reopenCounterAncestors(tree, id);
			}
			return true;
		});
	}

	// Om målets progress från senaste utvärderingen visar att det är uppfyllt.
	private boolean isMetInGame(String id) {
		GoalProgress current = progress.get(id);
		return current != null && current.isComplete();
	}

	/**
	 * Räknarmål (aggregat utan eget krav och utan doneWhen) ovanför ett avmarkerat mål öppnas
	 * igen när inte längre alla deras delmål är klara, så att de klaras och annonseras
	 * tillsammans med delmålet nästa gång. Mål med eget krav eller doneWhen rörs inte.
	 */
	private static void reopenCounterAncestors(GoalTree tree, String id) {
		List<String> pending = new ArrayList<>(List.of(id));
		Set<String> visited = new HashSet<>();
		while (!pending.isEmpty()) {
			for (Goal parent : tree.getParents(pending.remove(pending.size() - 1))) {
				if (visited.add(parent.getId()) && parent.isCompleted() && parent.isAggregate()
					&& parent.getRequirement() == null
					&& (parent.getDoneWhen() == null || parent.getDoneWhen().isEmpty())
					&& !GoalEvaluator.aggregateProgress(tree, parent).isComplete()) {
					parent.markCompleted(false, 0);
					pending.add(parent.getId());
				}
			}
		}
	}

	/**
	 * Sparar räknarens värde på mål med drop-källa som just klarades, för "Got it at 1,240 kc".
	 */
	private void recordObtainedKc(List<Goal> completed) {
		for (Goal goal : completed) {
			DropSource source = DryMeter.sourceOf(goal);
			if (source != null && goal.isCompleted()) {
				long kc = counters.value(source.counterKey());
				goal.setObtainedAtKc(kc < 0 ? null : kc);
			}
		}
	}

	/**
	 * Fäller ihop alla mål som har delmål, i en ändring och en sparning.
	 */
	public void collapseAll() {
		apply(tree -> {
			boolean changed = false;
			for (Goal goal : tree.flatten()) {
				if (goal.hasChildren() && goal.isExpanded()) {
					goal.setExpanded(false);
					changed = true;
				}
			}
			return changed;
		});
	}

	public void toggleExpanded(String id) {
		apply(tree -> {
			Goal goal = tree.find(id);
			if (goal == null) {
				return false;
			}
			goal.setExpanded(!goal.isExpanded());
			return true;
		});
	}

	/**
	 * Sätter in ett template-förslag som ett nytt rotmål, med befintliga mål med samma
	 * krav inkopplade i stället för dubbletter. Allt sker i en operation: en utvärdering,
	 * en sparning och en ombyggnad av panelen. Mål som redan är uppfyllda bockas av tyst
	 * med ungefärligt datum, som när ett redan uppfyllt mål läggs till, och ger ingen popup.
	 *
	 * @return vad som skapades och kopplades in, eller null om målen inte går att ändra
	 */
	@Nullable
	public TemplateInserter.Result insertTemplate(TemplateNode template) {
		return insertTemplate(null, template);
	}

	/**
	 * Som {@link #insertTemplate(TemplateNode)}, men roten läggs under {@code parentId}.
	 */
	@Nullable
	public TemplateInserter.Result insertTemplate(@Nullable String parentId, TemplateNode template) {
		if (!isEditable()) {
			return null;
		}

		if (parentId != null && tree.find(parentId) == null) {
			return null;
		}
		TemplateInserter.Result result = TemplateInserter.insert(tree, template, parentId);
		// Ingen completionListener här: inga popups eller chattmeddelanden för en insättning.
		markApprox(evaluate());
		save();
		listener.run();
		return result;
	}

	/**
	 * Slår ihop importerade mål med profilens ({@link TemplateInserter#merge}): delmålen till
	 * {@code container} blir rotmål, befintliga mål återanvänds och inget ersätts. Som vid en
	 * insättning bockas redan uppfyllda mål av tyst, utan popups.
	 *
	 * @return vad som skapades och kopplades in, eller null om målen inte går att ändra
	 */
	@Nullable
	public TemplateInserter.Result importGoals(TemplateNode container) {
		if (!isEditable()) {
			return null;
		}
		TemplateInserter.Result result = TemplateInserter.merge(tree, container);
		markApprox(evaluate());
		save();
		listener.run();
		return result;
	}

	/**
	 * Uppdaterar en insatt template med det användaren valde: tillägg sätts in under sina
	 * föräldrar (med samma dubblettregel som vid insättning), valda borttagna noder tas bort
	 * från templaten, och tillägg som användaren bockade ur sparas som bortvalda så att de
	 * inte föreslås igen. En utvärdering, en sparning, inga popups.
	 *
	 * @param removeGoalIds mål som ska tas bort ur templaten; bara de användaren valde
	 */
	public void applyTemplateUpdate(String rootId, List<TemplateUpdates.Addition> additions, List<String> removeGoalIds,
		List<String> declinedKeys) {
		applyTemplateUpdate(rootId, additions, removeGoalIds, declinedKeys, null);
	}

	/**
	 * @param templateVersion templatens version efter uppdateringen, eller null för oförändrad
	 */
	public void applyTemplateUpdate(String rootId, List<TemplateUpdates.Addition> additions, List<String> removeGoalIds,
		List<String> declinedKeys, @Nullable Integer templateVersion) {
		applyTemplateUpdate(rootId, additions, removeGoalIds, declinedKeys, templateVersion, List.of());
	}

	/**
	 * @param changes befintliga mål vars krav uppdateras där de står (t.ex. nya motsvarigheter)
	 */
	public void applyTemplateUpdate(String rootId, List<TemplateUpdates.Addition> additions, List<String> removeGoalIds,
		List<String> declinedKeys, @Nullable Integer templateVersion, List<TemplateUpdates.Change> changes) {
		Goal root = tree.find(rootId);
		if (!isEditable() || root == null) {
			return;
		}
		for (TemplateUpdates.Change change : changes) {
			Goal goal = tree.find(change.getGoal().getId());
			if (goal == null) {
				continue;
			}
			// Samma nyckel, så kravet byts bara när det är samma mål med nya motsvarigheter.
			if (change.getNode().getRequirement() != null && goal.getRequirement() != null
				&& change.getNode().getRequirement().isSameGoal(goal.getRequirement())) {
				goal.setRequirement(change.getNode().getRequirement());
			}
			goal.setDoneWhen(change.getNode().getDoneWhen() == null ? null : new ArrayList<>(change.getNode().getDoneWhen()));
			goal.setDoneWhenAll(change.getNode().isDoneWhenAll() ? Boolean.TRUE : null);
		}
		if (templateVersion != null) {
			root.setTemplateVersion(templateVersion);
		}

		for (TemplateUpdates.Addition addition : additions) {
			Goal parent = tree.find(addition.getParentGoalId());
			if (parent != null) {
				TemplateInserter.Result inserted = TemplateInserter.insertUnder(tree, parent, List.of(addition.getNode()));
				if (addition.getReplaces() != null && removeGoalIds.contains(addition.getReplaces().getId())) {
					keepDeadline(addition, inserted);
				}
			}
		}

		Set<String> inTemplate = new HashSet<>();
		inTemplate.add(rootId);
		for (Goal goal : descendants(root)) {
			inTemplate.add(goal.getId());
		}
		for (String id : removeGoalIds) {
			removeFromTemplate(id, inTemplate);
		}

		if (!declinedKeys.isEmpty()) {
			List<String> ignored = root.getTemplateIgnoredKeys() == null
				? new ArrayList<>()
				: new ArrayList<>(root.getTemplateIgnoredKeys());
			for (String key : declinedKeys) {
				if (!ignored.contains(key)) {
					ignored.add(key);
				}
			}
			root.setTemplateIgnoredKeys(ignored);
		}

		markApprox(evaluate());
		save();
		listener.run();
	}

	// Målet som ersätter ett annat i templaten tar över dess slutdatum, om det inte har ett eget.
	private void keepDeadline(TemplateUpdates.Addition addition, TemplateInserter.Result inserted) {
		Goal goal;
		if (!inserted.getCreated().isEmpty()) {
			// Noden själv är först.
			goal = inserted.getCreated().get(0);
		} else {
			// Målet fanns redan, kanske till och med under samma förälder.
			goal = TemplateInserter.findTemplateRoot(tree, addition.getNode());
			if (goal == null) {
				goal = TemplateInserter.findExisting(tree.flatten(), addition.getNode().getRequirement());
			}
		}
		if (goal != null && goal.getDeadline() == null) {
			goal.setDeadline(addition.getReplaces().getDeadline());
		}
	}

	// Ett mål som bara finns i templaten tas bort; finns det även under andra mål tas bara
	// kopplingarna inom templaten bort, så att det inte försvinner därifrån.
	private void removeFromTemplate(String goalId, Set<String> inTemplate) {
		List<Goal> parents = tree.getParents(goalId);
		List<Goal> templateParents = new ArrayList<>();
		for (Goal parent : parents) {
			if (inTemplate.contains(parent.getId())) {
				templateParents.add(parent);
			}
		}
		if (templateParents.size() == parents.size()) {
			tree.remove(goalId);
			return;
		}
		for (Goal parent : templateParents) {
			tree.unlink(parent.getId(), goalId);
		}
	}

	private List<Goal> descendants(Goal root) {
		List<Goal> out = new ArrayList<>();
		Set<String> visited = new HashSet<>();
		Deque<Goal> stack = new ArrayDeque<>(tree.getChildren(root));
		while (!stack.isEmpty()) {
			Goal goal = stack.pop();
			if (visited.add(goal.getId())) {
				out.add(goal);
				stack.addAll(tree.getChildren(goal));
			}
		}
		return out;
	}

	/**
	 * Fäller ut alla förfäder så att målet syns i trädet.
	 *
	 * @return false om målet inte finns
	 */
	public boolean reveal(String id) {
		if (tree.find(id) == null) {
			return false;
		}
		apply(tree -> expandAncestors(tree, id));
		return true;
	}

	private static boolean expandAncestors(GoalTree tree, String id) {
		boolean changed = false;
		for (Goal parent : tree.getParents(id)) {
			if (!parent.isExpanded()) {
				parent.setExpanded(true);
				changed = true;
			}
			changed |= expandAncestors(tree, parent.getId());
		}
		return changed;
	}

	// Flyttningarna gäller bara kopplingen i föräldern raden visas under (null = rotnivå).

	public void moveUp(@Nullable String parentId, String id) {
		apply(tree -> tree.moveUp(parentId, id));
	}

	public void moveDown(@Nullable String parentId, String id) {
		apply(tree -> tree.moveDown(parentId, id));
	}

	/**
	 * Dra och släpp: flyttar målet till platsen före {@code beforeSiblingId} (null = sist)
	 * under föräldern raden visas under. En sparning och en ombyggnad.
	 */
	public void moveWithinParent(@Nullable String parentId, String id, @Nullable String beforeSiblingId) {
		apply(tree -> tree.moveWithinParent(parentId, id, beforeSiblingId));
	}

	public void indent(@Nullable String parentId, String id) {
		apply(tree -> tree.indent(parentId, id));
	}

	public void outdent(@Nullable String grandparentId, String parentId, String id) {
		apply(tree -> tree.outdent(grandparentId, parentId, id));
	}

	// Kör en ändring, och sparar och uppdaterar UI:t bara om något faktiskt ändrades.
	// Mål som blir klara direkt av användarens ändring ger inget chattmeddelande.
	private void apply(Predicate<GoalTree> change) {
		if (!isEditable()) {
			return;
		}

		if (change.test(tree)) {
			// Ett mål med krav som blir klart direkt av ändringen var redan uppfyllt när det
			// lades till, så datumet är ungefärligt. Ett räknarmål som blir klart för att
			// användaren bockade av sista delmålet klarades däremot just nu, och får popup.
			// Ett mål som blir klart via doneWhen när användaren bockar av det senare målet
			// klarades också just nu, men utan popup så att en hel kedja inte ger en flod.
			List<Goal> completed = evaluate();
			List<Goal> counters = new ArrayList<>();
			List<Goal> others = new ArrayList<>();
			for (Goal goal : completed) {
				if (goal.isAggregate() && goal.getRequirement() == null) {
					counters.add(goal);
				} else if (!isDoneByOtherGoal(goal)) {
					others.add(goal);
				}
			}
			markApprox(others);
			save();
			if (!counters.isEmpty()) {
				completionListener.accept(counters);
			}
			listener.run();
		}
	}

	/**
	 * Utvärderar automatiska mål mot senaste spelläget, om det hör till aktuell profil.
	 *
	 * @return mål som just bockades av
	 */
	private List<Goal> evaluate() {
		if (!isEditable()) {
			progress = Collections.emptyMap();
			return Collections.emptyList();
		}

		// Utan spelläge för profilen ger kraven ingen progress, men räknarmål räknas ändå,
		// eftersom de bara beror på delmålen.
		GameData data = Objects.equals(profileKey, gameDataProfileKey) ? gameData : GameData.EMPTY;
		// Räknarna hör till profilen och finns även utan spelläge.
		GoalEvaluator.Result result = GoalEvaluator.evaluate(tree, new CountedGameData(data, counters),
			System.currentTimeMillis(), TemplateKeys::of);
		progress = result.getProgress();
		List<Goal> obtainedNow = new ArrayList<>(result.getNewlyCompleted());
		// Ett föremål som bara lästes ur collection loggen kan ha kommit vid vilket kc som helst.
		obtainedNow.removeIf(goal -> goal.getRequirement() != null
			&& Boolean.FALSE.equals(goal.getRequirement().isLive(data)));
		recordObtainedKc(obtainedNow);
		return result.getNewlyCompleted();
	}

	/**
	 * Markerar datumet som ungefärligt på mål som just bockades av.
	 *
	 * @return true om listan inte var tom
	 */
	private static boolean markApprox(List<Goal> completed) {
		for (Goal goal : completed) {
			goal.setCompletedAtApprox(true);
		}
		return !completed.isEmpty();
	}

	private void save() {
		if (!isEditable()) {
			return;
		}

		// Alla ändringar sparas härifrån, så borttagna och klara mål lossas på ett ställe.
		releasePins();
		// ConfigManager håller värdet i minnet och skriver till disk själv i bakgrunden.
		storage.set(profileKey, GOALS_KEY,
			serializer.serialize(tree, counters, pinned));
		revision++;
		// En lyckad sparning ersätter korrupt data, så varningen behövs inte längre.
		loadStatus = LoadResult.Status.OK;
	}

	/**
	 * Fäster målet sist bland de fästa.
	 */
	public PinnedGoals.PinResult pin(String id) {
		Goal goal = tree.find(id);
		if (!isEditable() || goal == null) {
			return PinnedGoals.PinResult.UNAVAILABLE;
		}
		if (goal.isCompleted()) {
			return PinnedGoals.PinResult.COMPLETED;
		}
		PinnedGoals.PinResult result = pinned.pin(id);
		if (result == PinnedGoals.PinResult.PINNED) {
			pinsChanged();
		}
		return result;
	}

	public boolean unpin(String id) {
		if (!isEditable() || !pinned.unpin(id)) {
			return false;
		}
		pinsChanged();
		return true;
	}

	/**
	 * Flyttar ett fäst mål {@code delta} steg i visningsordningen (negativt = uppåt).
	 */
	public boolean movePin(String id, int delta) {
		if (!isEditable() || !pinned.move(id, delta)) {
			return false;
		}
		pinsChanged();
		return true;
	}

	public boolean isPinned(String id) {
		return pinned.contains(id);
	}

	public boolean canPinMore() {
		return pinned.size() < PinnedGoals.MAX;
	}

	/**
	 * De fästa målen i visningsordning.
	 */
	public List<Goal> getPinnedGoals() {
		List<Goal> goals = new ArrayList<>();
		for (String id : pinned.getIds()) {
			Goal goal = tree.find(id);
			if (goal != null) {
				goals.add(goal);
			}
		}
		return goals;
	}

	/**
	 * Config unpinCompleted. Slås den på lossas fästa mål som redan är klara direkt.
	 */
	public void setUnpinCompleted(boolean unpinCompleted) {
		boolean wasOff = !this.unpinCompleted;
		this.unpinCompleted = unpinCompleted;
		if (wasOff && unpinCompleted && isEditable() && releasePins()) {
			pinsChanged();
		}
	}

	// Lossar borttagna mål, och klara mål om unpinCompleted är på.
	private boolean releasePins() {
		return pinned.retainOnly(id -> {
			Goal goal = tree.find(id);
			return goal != null && !(unpinCompleted && goal.isCompleted());
		});
	}

	private void pinsChanged() {
		save();
		listener.run();
	}

	@Nullable
	private static String emptyToNull(@Nullable String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
