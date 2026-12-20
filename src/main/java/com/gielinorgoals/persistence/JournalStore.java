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
package com.gielinorgoals.persistence;

import com.gielinorgoals.GielinorGoalsConfig;
import com.google.gson.Gson;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

/**
 * Läser och sparar äventyrsdagboken per RS-profil. Den har en egen nyckel, så målfilen berörs inte.
 */
@Slf4j
@Singleton
public class JournalStore
{
	static final String KEY = "adventureJournal";
	static final String CORRUPT_BACKUP_KEY = "adventureJournalCorruptBackup";

	/**
	 * Var dagboken sparas. I pluginet är det ConfigManager; tester använder en karta.
	 */
	public interface Storage
	{
		@Nullable
		String get(String profileKey, String key);

		void set(String profileKey, String key, String value);
	}

	private final Storage storage;
	private final Gson gson;

	@Inject
	JournalStore(ConfigManager configManager, Gson gson)
	{
		this(new Storage()
		{
			@Override
			public String get(String profileKey, String key)
			{
				return configManager.getConfiguration(GielinorGoalsConfig.GROUP, profileKey, key);
			}

			@Override
			public void set(String profileKey, String key, String value)
			{
				configManager.setConfiguration(GielinorGoalsConfig.GROUP, profileKey, key, value);
			}
		}, gson);
	}

	public JournalStore(Storage storage, Gson gson)
	{
		this.storage = storage;
		this.gson = gson;
	}

	/**
	 * Laddar för att fortsätta skriva. Rådatan i en trasig fil sparas undan innan något skriver över den.
	 */
	public Journal load(String profileKey)
	{
		String json = storage.get(profileKey, KEY);
		Journal journal = Journal.fromJson(gson, json);
		if (journal.getStatus() == Journal.Status.CORRUPT)
		{
			log.warn("Could not read the adventure journal, keeping a backup");
			storage.set(profileKey, CORRUPT_BACKUP_KEY, json);
		}
		return journal;
	}

	/**
	 * Skriver aldrig över en fil från en nyare version.
	 */
	public void save(String profileKey, Journal journal)
	{
		if (journal.getStatus() != Journal.Status.NEWER_VERSION)
		{
			// ConfigManager håller värdet i minnet och skriver till disk själv i bakgrunden.
			storage.set(profileKey, KEY, journal.toJson(gson));
		}
	}
}
