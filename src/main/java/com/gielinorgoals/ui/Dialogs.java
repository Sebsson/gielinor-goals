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

import java.awt.*;
import javax.swing.*;
import javax.swing.event.*;

/**
 * Byggstenar som dialogerna och panelerna delar.
 */
final class Dialogs {
	private Dialogs() {
	}

	static void info(Component parent, String message, String title) {
		JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
	}

	static void warn(Component parent, String message, String title) {
		JOptionPane.showMessageDialog(parent, message, title, JOptionPane.WARNING_MESSAGE);
	}

	/**
	 * Text som bryts vid bredden i stället för att göra dialogen bredare.
	 *
	 * @param html redan escapad
	 */
	static JLabel wrapped(int width, String html) {
		return new JLabel(wrappedHtml(width, html));
	}

	static String wrappedHtml(int width, String html) {
		return "<html><body style='width:" + width + "px'>" + html + "</body></html>";
	}

	/**
	 * Som JOptionPane.showOptionDialog, men dialogen går att ändra storlek på och får inte bli
	 * högre än skärmen.
	 */
	static int showResizable(Component parent, JPanel content, String title, Object[] options) {
		JOptionPane pane = new JOptionPane(content, JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION, null, options,
			options[0]);
		JDialog window = pane.createDialog(parent, title);
		window.setResizable(true);
		Rectangle screen = window.getGraphicsConfiguration().getBounds();
		Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(window.getGraphicsConfiguration());
		int maxHeight = screen.height - insets.top - insets.bottom;
		if (window.getHeight() > maxHeight) {
			window.setSize(window.getWidth(), maxHeight);
			window.setLocationRelativeTo(parent);
		}
		window.setVisible(true);
		window.dispose();
		Object value = pane.getValue();
		for (int i = 0; i < options.length; i++) {
			if (options[i].equals(value)) {
				return i;
			}
		}
		return JOptionPane.CLOSED_OPTION;
	}

	/**
	 * Innehåll som får en rullningslist när dialogen är lägre än det, så att knapparna alltid syns.
	 */
	static JPanel scrolling(JPanel content) {
		JPanel view = new ViewportWidthPanel(new BorderLayout(), "Dialog");
		view.add(content, BorderLayout.CENTER);
		JScrollPane scroll = new JScrollPane(view, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
			ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		JPanel panel = new JPanel(new BorderLayout());
		panel.add(scroll, BorderLayout.CENTER);
		return panel;
	}

	/**
	 * Kör onChange vid varje ändring av texten i fältet.
	 */
	static void onTextChange(JTextField field, Runnable onChange) {
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				onChange.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				onChange.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				onChange.run();
			}
		});
	}
}
