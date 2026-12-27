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

import java.util.List;
import javax.annotation.Nullable;
import lombok.*;

/**
 * En förberedd rad för ett fäst mål (D20). Oföränderlig, så att overlayen och infoboxarna
 * kan rita den på klienttråden utan att röra modellen. Räknas om på EDT när målen ändras.
 */
@Value
@Builder(toBuilder = true)
public class PinnedRow {
	String goalId;
	String title;
	// T.ex. "1,240 / 5,000"; null för manuella mål och när spelets data inte är känd.
	@Nullable
	String value;
	// Värdet utan procent, när raden är för smal för både titeln och hela värdet; annars null.
	@Nullable
	String compactValue;
	// Kort text för en infobox, t.ex. "25%".
	String shortValue;
	double fraction;
	// Typspecifika rader under värdet, t.ex. torrhetsmätaren. Senare även ETA (#7).
	List<String> extraLines;
	boolean completed;
	// Kravet eller den egna ikonen; används för att hämta och cacha ikonen.
	@Nullable
	Object iconSource;
	// Tooltip i RuneLites format ("</br>" mellan rader).
	String tooltip;
	// När ✓-pulsen började (epoch ms), 0 = ingen puls.
	long pulseStart;
	// Klart och redan lossat; visas bara under pulsen.
	boolean leaving;
}
