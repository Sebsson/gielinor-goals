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

import com.gielinorgoals.model.KillCountRequirement;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;

/**
 * Spelets egna hiscore-ikoner för KC-mål, ur RuneLites {@link HiscoreSkill}. Bossar
 * utan egen ikon får combat-ikonen.
 */
final class KillCountIcons
{
	private KillCountIcons()
	{
	}

	static int spriteFor(KillCountRequirement requirement)
	{
		switch (requirement.getActivityType())
		{
			case NPC:
				return SpriteID.SideIcons.COMBAT;
			case MANUAL:
				return SpriteID.SideIcons.STATS;
			default:
				HiscoreSkill skill = requirement.hiscoreSkill();
				return skill == null ? SpriteID.SideIcons.COMBAT : spriteFor(skill);
		}
	}

	static int spriteFor(HiscoreSkill skill)
	{
		if (skill.getType() != HiscoreSkillType.BOSS && skill.getType() != HiscoreSkillType.ACTIVITY)
		{
			return SpriteID.SideIcons.COMBAT;
		}
		// Alla clue-nivåer delar clue-ikonen; RuneLite har ingen egen sprite för dem.
		if (skill.name().startsWith("CLUE_SCROLL_"))
		{
			return SpriteID.IconActivities25x25.CLUE_SCROLL_ALL;
		}
		return skill.getSpriteId() < 0 ? SpriteID.SideIcons.COMBAT : skill.getSpriteId();
	}
}
