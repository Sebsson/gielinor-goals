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
package com.gielinorgoals.model;

import javax.annotation.Nullable;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Föremålet finns i collection loggen, oavsett om man har det kvar. Skilt från
 * {@link ItemRequirement}, som räknar det man äger just nu. Namnet sparas bara för visning.
 */
@Getter
@EqualsAndHashCode(callSuper = false)
public class CollectionLogItemRequirement extends Requirement
{
	private int itemId;
	private String itemName;

	// För Gson.
	CollectionLogItemRequirement()
	{
	}

	public CollectionLogItemRequirement(int itemId, String itemName)
	{
		this.itemId = itemId;
		this.itemName = itemName;
	}

	@Override
	public RequirementType getType()
	{
		return RequirementType.COLLECTION_LOG_ITEM;
	}

	@Override
	public String describe()
	{
		return "Log: " + (itemName == null || itemName.isEmpty() ? "Item " + itemId : itemName);
	}

	@Override
	public boolean isValid()
	{
		return itemId > 0;
	}

	@Nullable
	@Override
	public GoalProgress progress(GameData data)
	{
		// Null när sidan inte är läst: okänt är inte samma sak som att föremålet saknas.
		Boolean logged = data.isCollectionLogged(itemId);
		if (logged == null)
		{
			return null;
		}
		return new GoalProgress(logged ? 1 : 0, 1, logged, logged ? "Logged" : "Not logged");
	}

	@Override
	public String describeProgress(GoalProgress progress)
	{
		return progress.isComplete() ? "In your collection log" : "Not in your collection log yet";
	}

	@Override
	public String unknownHint()
	{
		return "Not read yet. Open this item's page in your collection log,\n"
			+ "or click Search in the log to read all of it.";
	}

	@Override
	public Boolean isLive(GameData data)
	{
		return data.isCollectionLogUnlockLive(itemId);
	}

	// Namnet är bara för visning.
	@Override
	public boolean isSameGoal(@Nullable Requirement other)
	{
		return other instanceof CollectionLogItemRequirement && ((CollectionLogItemRequirement) other).itemId == itemId;
	}
}
