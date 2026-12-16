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
package com.gielinorgoals.ui;

import com.gielinorgoals.model.GoalIcon;
import com.gielinorgoals.model.Requirement;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;

/**
 * Ikoner för fästa mål, hämtade en gång när raderna ändras och lästa från klienttråden när
 * overlayen ritas. Laddas på EDT; bilderna kan komma senare från en annan tråd.
 */
@Singleton
public class PinnedIcons
{
	private final GoalIcons icons;
	// Mål-id → ikonkällan bilden hämtades för (krav eller egen ikon).
	private final Map<String, Object> sources = new ConcurrentHashMap<>();
	private final Map<String, BufferedImage> images = new ConcurrentHashMap<>();
	// Anropas på EDT när en bild laddats, t.ex. för att byta bild på en infobox.
	private BiConsumer<String, BufferedImage> onLoaded = (id, image) ->
	{
	};

	@Inject
	PinnedIcons(GoalIcons icons)
	{
		this.icons = icons;
	}

	public void setOnLoaded(BiConsumer<String, BufferedImage> onLoaded)
	{
		this.onLoaded = onLoaded;
	}

	/**
	 * Hämtar ikoner för nya rader och rader vars ikonkälla ändrats; glömmer övriga.
	 */
	public void prepare(List<PinnedRow> rows)
	{
		Set<String> ids = new HashSet<>();
		for (PinnedRow row : rows)
		{
			String id = row.getGoalId();
			ids.add(id);
			Object source = row.getIconSource();
			if (source == null)
			{
				sources.remove(id);
				images.remove(id);
				continue;
			}
			if (Objects.equals(sources.get(id), source))
			{
				continue;
			}
			sources.put(id, source);
			images.remove(id);
			BiConsumerOnce loaded = new BiConsumerOnce(id, source);
			if (source instanceof Requirement)
			{
				icons.loadImage((Requirement) source, loaded::accept);
			}
			else if (source instanceof GoalIcon)
			{
				icons.loadImage((GoalIcon) source, loaded::accept);
			}
		}
		sources.keySet().retainAll(ids);
		images.keySet().retainAll(ids);
	}

	@Nullable
	public BufferedImage get(String goalId)
	{
		return images.get(goalId);
	}

	public void clear()
	{
		sources.clear();
		images.clear();
	}

	// Bilden sparas bara om målet fortfarande har samma ikonkälla när den kommer.
	private final class BiConsumerOnce
	{
		private final String id;
		private final Object source;

		BiConsumerOnce(String id, Object source)
		{
			this.id = id;
			this.source = source;
		}

		void accept(BufferedImage image)
		{
			if (image == null || !Objects.equals(sources.get(id), source))
			{
				return;
			}
			images.put(id, image);
			SwingUtilities.invokeLater(() -> onLoaded.accept(id, image));
		}
	}
}
