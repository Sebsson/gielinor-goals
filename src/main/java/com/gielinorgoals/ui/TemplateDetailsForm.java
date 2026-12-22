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

import com.gielinorgoals.template.GoalTemplate;
import java.util.List;
import javax.annotation.Nullable;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import net.runelite.client.ui.DynamicGridLayout;

/**
 * Namn, beskrivning och taggar för en egen template, när den sparas och när den ändras.
 */
final class TemplateDetailsForm extends JPanel
{
	private final JTextField nameField;
	private final JTextField descriptionField;
	private final JTextField tagsField;

	/**
	 * @param source templaten uppgifterna hämtas från, eller null för en ny
	 * @param defaultName namnet på en ny template
	 */
	TemplateDetailsForm(@Nullable GoalTemplate source, String defaultName)
	{
		super(new DynamicGridLayout(0, 2, 6, 4));
		nameField = addField("Name", source != null ? source.getName() : defaultName);
		descriptionField = addField("Description", source != null ? source.getDescription() : "");
		tagsField = addField("Tags (comma separated)", source != null ? String.join(", ", source.getTags()) : "");
	}

	private JTextField addField(String label, String text)
	{
		JTextField field = new JTextField(text, 28);
		add(new JLabel(label));
		add(field);
		return field;
	}

	String templateName()
	{
		return nameField.getText().trim();
	}

	String description()
	{
		return descriptionField.getText().trim();
	}

	List<String> tags()
	{
		return SaveTemplateDialog.parseTags(tagsField.getText());
	}
}
