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
import java.awt.LayoutManager;
import java.awt.Rectangle;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import lombok.extern.slf4j.Slf4j;

/**
 * Innehållet i en lodrät lista i sidopanelen. Panelen är alltid exakt lika bred som
 * vyporten, så att en rad aldrig kan bli bredare än sidopanelen. Utan det lägger
 * JViewport ut innehållet i dess önskade bredd, även när den horisontella
 * rullningslisten är avstängd, och raderna sticker ut till höger (#26).
 */
@Slf4j
class ViewportWidthPanel extends JPanel implements Scrollable
{
	private static final int UNIT_INCREMENT = 16;

	private final String listName;
	// Senast loggade skillnad, så att samma sak inte loggas vid varje layout.
	private int loggedWanted = -1;

	/**
	 * @param listName vilken lista det är, bara för loggen
	 */
	ViewportWidthPanel(LayoutManager layout, String listName)
	{
		super(layout);
		this.listName = listName;
	}

	@Override
	public void doLayout()
	{
		super.doLayout();
		int wanted = getPreferredSize().width;
		if (getParent() instanceof JViewport && wanted > getWidth() && getWidth() > 0)
		{
			if (wanted != loggedWanted)
			{
				loggedWanted = wanted;
				log.debug("{} list wants {} px but the viewport is {} px; rows are narrowed to fit",
					listName, wanted, getWidth());
			}
		}
		else
		{
			loggedWanted = -1;
		}
	}

	@Override
	public Dimension getPreferredScrollableViewportSize()
	{
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
	{
		return UNIT_INCREMENT;
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
	{
		return orientation == SwingConstants.VERTICAL ? visibleRect.height : visibleRect.width;
	}

	@Override
	public boolean getScrollableTracksViewportWidth()
	{
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight()
	{
		// Fyller vyporten när listan är kort, så att bakgrunden täcker hela ytan.
		return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
	}
}
