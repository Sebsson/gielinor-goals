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

import java.awt.Dimension;
import java.awt.Insets;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;

/**
 * En HTML-etikett som radbryts efter den bredd den faktiskt får, i stället för en fast
 * CSS-bredd. En fast {@code width:Npx} skalas av Swing (1 CSS-px blir 1,3 px) och gör
 * raden bredare än sidopanelen (#26). Höjden räknas om när bredden ändras.
 */
class WrappingLabel extends JLabel
{
	private final int widthHint;

	/**
	 * @param widthHint önskad bredd i pixlar, innan etiketten har fått en riktig bredd
	 */
	WrappingLabel(int widthHint)
	{
		this.widthHint = widthHint;
	}

	/**
	 * Sätter texten som HTML, utan bredd. {@code html} ska redan vara escapad.
	 */
	void setHtml(String html)
	{
		setText(html.isEmpty() ? "" : "<html>" + html + "</html>");
	}

	@Override
	public Dimension getPreferredSize()
	{
		if (isPreferredSizeSet())
		{
			return super.getPreferredSize();
		}
		int width = getWidth() > 0 ? getWidth() : widthHint;
		return new Dimension(Math.min(widthHint, super.getPreferredSize().width), heightAt(width));
	}

	@Override
	public Dimension getMinimumSize()
	{
		if (isMinimumSizeSet())
		{
			return super.getMinimumSize();
		}
		return new Dimension(0, getPreferredSize().height);
	}

	@Override
	public Dimension getMaximumSize()
	{
		if (isMaximumSizeSet())
		{
			return super.getMaximumSize();
		}
		return new Dimension(Short.MAX_VALUE, getPreferredSize().height);
	}

	@Override
	public void setBounds(int x, int y, int width, int height)
	{
		int oldWidth = getWidth();
		super.setBounds(x, y, width, height);
		// Smalare bredd kan ge fler rader; då behöver raden göras om med den nya höjden.
		if (width != oldWidth && heightAt(width) != height)
		{
			revalidate();
		}
	}

	/**
	 * Höjden som texten behöver i den här bredden.
	 */
	int heightAt(int width)
	{
		Dimension single = super.getPreferredSize();
		View view = (View) getClientProperty(BasicHTML.propertyKey);
		if (view == null)
		{
			return single.height;
		}
		Insets insets = getInsets();
		Icon icon = getIcon();
		int iconWidth = icon == null ? 0 : icon.getIconWidth() + getIconTextGap();
		int textWidth = Math.max(1, width - insets.left - insets.right - iconWidth);
		view.setSize(textWidth, 0);
		int textHeight = (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS));
		int iconHeight = icon == null ? 0 : icon.getIconHeight();
		return Math.max(textHeight, iconHeight) + insets.top + insets.bottom;
	}
}
