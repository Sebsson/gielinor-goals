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

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.runelite.client.util.Text;

/**
 * Spelets egna besked om ett nytt föremål i collection loggen: chattraden och popupen.
 * Spelaren kan ha stängt av båda, så de är bara en av flera källor.
 */
final class CollectionLogMessages
{
	private static final Pattern CHAT = Pattern.compile("^New item added to your collection log: (.+)$");
	private static final Pattern POPUP = Pattern.compile("^New item:\\s*(.+)$");
	private static final String POPUP_TITLE = "Collection log";

	private CollectionLogMessages()
	{
	}

	/**
	 * @return föremålets namn, eller null om meddelandet handlar om något annat
	 */
	@Nullable
	static String parseChat(@Nullable String message)
	{
		return match(CHAT, message);
	}

	@Nullable
	static String parsePopup(@Nullable String title, @Nullable String text)
	{
		if (title == null || !POPUP_TITLE.equalsIgnoreCase(Text.removeTags(title).trim()))
		{
			return null;
		}
		return match(POPUP, text);
	}

	@Nullable
	private static String match(Pattern pattern, @Nullable String text)
	{
		if (text == null)
		{
			return null;
		}
		String plain = Text.removeTags(text.replace("<br>", " ")).replace('\u00A0', ' ').trim();
		Matcher matcher = pattern.matcher(plain);
		return matcher.matches() ? matcher.group(1).trim() : null;
	}
}
