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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * Om kravet för att kunna göra ett mål är uppfyllt, t.ex. skills och tidigare quests för ett
 * quest-mål. Skilt från målets egen progress: här gäller det om man kan börja.
 */
@Value
public class RequirementCheck
{
	public enum Status
	{
		// Måltypen har inga krav som kontrolleras.
		NOT_APPLICABLE,
		// Allt som går att kontrollera är uppfyllt.
		MET,
		// Inget saknas så vitt känt, men allt gick inte att kontrollera.
		UNVERIFIED,
		// Redan påbörjat i spelet, alltså möjligt, men något krav saknas för att bli klart.
		STARTED,
		// Minst ett krav saknas säkert.
		BLOCKED
	}

	/**
	 * Ett krav som saknas, t.ex. "70 Agility" med "you have 66".
	 */
	@Value
	public static class Missing
	{
		String text;
		@Nullable
		String detail;
	}

	public static final RequirementCheck NOT_APPLICABLE =
		new RequirementCheck(Status.NOT_APPLICABLE, Collections.emptyList(), Collections.emptyList());
	public static final RequirementCheck MET =
		new RequirementCheck(Status.MET, Collections.emptyList(), Collections.emptyList());

	Status status;
	// Bara för BLOCKED och STARTED.
	List<Missing> missing;
	// Krav som inte gick att kontrollera, t.ex. "70 Agility"; aldrig för MET.
	List<String> unknown;

	/**
	 * Något som saknas säkert vinner över det som är okänt.
	 */
	public static RequirementCheck of(List<Missing> missing, List<String> unknown)
	{
		if (missing.isEmpty() && unknown.isEmpty())
		{
			return MET;
		}
		return new RequirementCheck(missing.isEmpty() ? Status.UNVERIFIED : Status.BLOCKED,
			Collections.unmodifiableList(new ArrayList<>(missing)),
			Collections.unmodifiableList(new ArrayList<>(unknown)));
	}

	/**
	 * Samma kontroll för något som redan är påbörjat: det som saknas syns men blockerar inte.
	 */
	public RequirementCheck started()
	{
		return isBlocked() ? new RequirementCheck(Status.STARTED, missing, unknown) : this;
	}

	public boolean isBlocked()
	{
		return status == Status.BLOCKED;
	}

	/**
	 * T.ex. "Needs 70 Agility, Regicide, +2 more".
	 *
	 * @param limit högst så många krav skrivs ut
	 * @return texten, eller null om inget saknas
	 */
	@Nullable
	public String missingText(int limit)
	{
		if (missing.isEmpty())
		{
			return null;
		}
		List<String> parts = new ArrayList<>();
		for (Missing item : missing.subList(0, Math.min(limit, missing.size())))
		{
			parts.add(item.getText());
		}
		if (missing.size() > limit)
		{
			parts.add("+" + (missing.size() - limit) + " more");
		}
		return "Needs " + String.join(", ", parts);
	}
}
