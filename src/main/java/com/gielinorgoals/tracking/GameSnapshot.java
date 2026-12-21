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
package com.gielinorgoals.tracking;

import com.gielinorgoals.model.GameData;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import lombok.Value;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;

/**
 * Oföränderlig kombination av senaste data från alla trackers.
 */
public class GameSnapshot implements GameData
{
	/**
	 * Föremålsdelen: totalsummor per grundföremål och när banken senast sågs.
	 */
	@Value
	public static class Items
	{
		public static final Items UNKNOWN = new Items(null, null);

		// Null tills inventory har lästs efter inloggning.
		@Nullable
		Map<Integer, Long> totals;
		@Nullable
		Long bankSeenAt;
		// Förvaringarna vars innehåll är känt efter Check (D44).
		Set<StorageType> knownStorages;
		// Förvaringarna som bärs i en variant utan Check, t.ex. forestry basket (D46).
		Set<StorageType> storagesWithoutCheck;

		public Items(@Nullable Map<Integer, Long> totals, @Nullable Long bankSeenAt)
		{
			this(totals, bankSeenAt, Collections.emptySet(), Collections.emptySet());
		}

		public Items(@Nullable Map<Integer, Long> totals, @Nullable Long bankSeenAt, Set<StorageType> knownStorages,
			Set<StorageType> storagesWithoutCheck)
		{
			this.totals = totals;
			this.bankSeenAt = bankSeenAt;
			this.knownStorages = Collections.unmodifiableSet(knownStorages);
			this.storagesWithoutCheck = Collections.unmodifiableSet(storagesWithoutCheck);
		}
	}

	private final Map<Skill, Long> xp;
	private final Items items;
	private final AchievementTracker.Achievements achievements;
	private final CollectionLogSnapshot collectionLog;

	public GameSnapshot(Map<Skill, Long> xp, Items items, AchievementTracker.Achievements achievements)
	{
		this(xp, items, achievements, CollectionLogSnapshot.UNKNOWN);
	}

	public GameSnapshot(Map<Skill, Long> xp, Items items, AchievementTracker.Achievements achievements,
		CollectionLogSnapshot collectionLog)
	{
		this.xp = Collections.unmodifiableMap(xp);
		this.items = items;
		this.achievements = achievements;
		this.collectionLog = collectionLog;
	}

	@Nullable
	@Override
	public QuestState getQuestState(int questId)
	{
		return achievements.getQuests().get(questId);
	}

	@Override
	public int getVarbit(int varbitId)
	{
		return achievements.getVarbits().getOrDefault(varbitId, -1);
	}

	@Override
	public int getVarp(int varpId)
	{
		return achievements.getVarps().getOrDefault(varpId, -1);
	}

	@Override
	public int getQuestPoints()
	{
		return achievements.getQuestPoints();
	}

	@Nullable
	@Override
	public Boolean isCombatAchievementComplete(int taskId)
	{
		return achievements.getCombatAchievements().get(taskId);
	}

	@Override
	public long getXp(Skill skill)
	{
		return xp.getOrDefault(skill, -1L);
	}

	@Override
	public long getItemCount(int itemId)
	{
		Map<Integer, Long> totals = items.getTotals();
		return totals == null ? -1 : totals.getOrDefault(itemId, 0L);
	}

	@Nullable
	@Override
	public Long getBankSeenAt()
	{
		return items.getBankSeenAt();
	}

	@Override
	public Set<String> getKnownStorages()
	{
		Set<String> names = new HashSet<>();
		items.getKnownStorages().forEach(type -> names.add(type.name()));
		return names;
	}

	@Override
	public Set<String> getStoragesWithoutCheck()
	{
		Set<String> names = new HashSet<>();
		items.getStoragesWithoutCheck().forEach(type -> names.add(type.name()));
		return names;
	}

	@Nullable
	@Override
	public Boolean isCollectionLogged(int itemId)
	{
		return collectionLog.getLogged().get(itemId);
	}

	@Override
	public boolean isCollectionLogUnlockLive(int itemId)
	{
		return collectionLog.getLive().contains(itemId);
	}

	@Override
	public int getCollectionLogCount()
	{
		return collectionLog.getCount();
	}

	@Override
	public boolean isCollectionLogCountLive()
	{
		return collectionLog.isCountLive();
	}
}
