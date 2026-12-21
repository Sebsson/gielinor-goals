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
package com.gielinorgoals.map;

import com.gielinorgoals.model.Goal;
import com.gielinorgoals.model.GoalTree;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * Vilka rötter kartan visar, både i rullgardinen "Show" och på kartan med "Alla mål" (D47).
 *
 * <p>Med "Dölj klara" döljs en rot som är klar och vars alla delmål, oavsett utfällning, också
 * är klara. En klar rot med något öppet delmål visas, så att vägen dit finns kvar. Används av
 * {@link MapGraph} och av kartfönstret, så att kartan och "Show" alltid är överens.
 */
public final class MapRoots
{
	private MapRoots()
	{
	}

	/**
	 * Rötterna som visas, i trädets ordning.
	 */
	public static List<Goal> shown(GoalTree tree, boolean hideCompleted)
	{
		Map<String, Boolean> open = new HashMap<>();
		List<Goal> shown = new ArrayList<>();
		for (Goal root : tree.getRoots())
		{
			if (isShown(tree, root, hideCompleted, open))
			{
				shown.add(root);
			}
		}
		return shown;
	}

	/**
	 * Vilken rot som ska väljas i "Show" när {@code wanted} önskas; null betyder "Alla mål".
	 * <ul>
	 * <li>"Alla mål" och en rot som visas behålls.</li>
	 * <li>En dold rot ger nästa rot som visas efter den i trädets ordning, annars "Alla mål".</li>
	 * <li>Ett mål som inte längre är en rot (borttaget eller flyttat) ger den första rot som
	 * visas, annars "Alla mål".</li>
	 * </ul>
	 */
	@Nullable
	public static String select(GoalTree tree, boolean hideCompleted, @Nullable String wanted)
	{
		if (wanted == null)
		{
			return null;
		}
		List<Goal> roots = tree.getRoots();
		List<Goal> shown = shown(tree, hideCompleted);
		int index = indexOf(roots, wanted);
		if (index < 0)
		{
			return shown.isEmpty() ? null : shown.get(0).getId();
		}
		for (int i = index; i < roots.size(); i++)
		{
			if (shown.contains(roots.get(i)))
			{
				return roots.get(i).getId();
			}
		}
		return null;
	}

	/**
	 * @param open minne för {@link #hasOpenGoal}, delas mellan anrop i samma genomgång
	 */
	static boolean isShown(GoalTree tree, Goal root, boolean hideCompleted, Map<String, Boolean> open)
	{
		return !hideCompleted || hasOpenGoal(tree, root, open);
	}

	// Om målet eller något mål under det är oklart. DAG:en gör att rekursionen tar slut.
	private static boolean hasOpenGoal(GoalTree tree, Goal goal, Map<String, Boolean> memo)
	{
		Boolean known = memo.get(goal.getId());
		if (known != null)
		{
			return known;
		}
		boolean open = !goal.isCompleted();
		if (!open)
		{
			for (Goal child : tree.getChildren(goal))
			{
				if (hasOpenGoal(tree, child, memo))
				{
					open = true;
					break;
				}
			}
		}
		memo.put(goal.getId(), open);
		return open;
	}

	private static int indexOf(List<Goal> roots, String id)
	{
		for (int i = 0; i < roots.size(); i++)
		{
			if (Objects.equals(roots.get(i).getId(), id))
			{
				return i;
			}
		}
		return -1;
	}
}
