/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version,
 * as published by the Free Software Foundation.
 *
 * MegaMek is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty
 * of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */
package megamek.client.ui.scenarioEditor;

import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import megamek.client.ui.util.UIUtil;

/**
 * Lays out the editor's forms: a heading, then label and field rows, each field filling the width. Also holds the
 * small listener helper the forms share.
 */
final class FormLayout {

    private static final int GAP = 6;
    private static final int PADDING = 12;
    private static final int NOTE_WIDTH = 200;

    private final JPanel panel;
    private int row = 0;

    FormLayout(JPanel panel) {
        this.panel = panel;
        panel.setLayout(new GridBagLayout());
        int padding = UIUtil.scaleForGUI(PADDING);
        panel.setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    /** Adds a bold heading across the form. */
    void addHeading(String text) {
        JLabel heading = new JLabel(text);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() * 1.25f));
        addWide(heading);
    }

    /**
     * Adds a label above a field that fills the width. Every field has a tooltip; it is put on the label, the field
     * and, for a box the player can type in, the part that takes the typing.
     *
     * @param labelText the label
     * @param field     the field
     * @param tooltip   what the field does, in a sentence or two
     */
    void addRow(String labelText, JComponent field, String tooltip) {
        JLabel label = new JLabel(labelText);
        label.setLabelFor(field);
        label.setToolTipText(tooltip);
        setTooltip(field, tooltip);
        addWide(label);
        addWide(field);
    }

    /**
     * Puts a tooltip on a field and on the parts inside it the mouse actually rests on.
     *
     * @param field   a field, or a panel holding one
     * @param tooltip the tooltip
     */
    static void setTooltip(JComponent field, String tooltip) {
        field.setToolTipText(tooltip);
        if ((field instanceof JComboBox<?> comboBox)
              && (comboBox.getEditor().getEditorComponent() instanceof JComponent editorComponent)) {
            editorComponent.setToolTipText(tooltip);
        }
        if ((field instanceof JSpinner spinner)
              && (spinner.getEditor() instanceof JSpinner.DefaultEditor spinnerEditor)) {
            spinnerEditor.getTextField().setToolTipText(tooltip);
        }
        if ((field instanceof JScrollPane scrollPane) && (scrollPane.getViewport().getView() instanceof JComponent view)) {
            view.setToolTipText(tooltip);
        }
    }

    /** Adds one line of greyed text that explains something, for a wide form. */
    void addHint(String text) {
        addWide(hint(text));
    }

    /** Adds greyed text that explains something and wraps, for a narrow side form. */
    void addNote(String text) {
        addWide(note(text));
    }

    /**
     * @param text a one-line hint
     *
     * @return a greyed label that stays on one line, for a hint above a map
     */
    static JLabel hint(String text) {
        JLabel hint = new JLabel(text);
        hint.setForeground(UIManager.getColor("Label.disabledForeground"));
        return hint;
    }

    /**
     * @param text the note; it wraps at a width that fits the editor's side forms
     *
     * @return a greyed label for explaining text
     */
    static JLabel note(String text) {
        JLabel note = new JLabel("<html><body style='width: " + UIUtil.scaleForGUI(NOTE_WIDTH) + "px'>" + text
              + "</body></html>");
        note.setForeground(UIManager.getColor("Label.disabledForeground"));
        return note;
    }

    /** Adds a component across the whole form. */
    void addWide(JComponent component) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = row++;
        constraints.weightx = 1.0;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.anchor = GridBagConstraints.NORTHWEST;
        int gap = UIUtil.scaleForGUI(GAP);
        constraints.insets = new Insets(gap, 0, 0, 0);
        panel.add(component, constraints);
    }

    /** Pushes everything added so far to the top of the form. Call once, after the last row. */
    void finish() {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = row++;
        constraints.weighty = 1.0;
        constraints.fill = GridBagConstraints.VERTICAL;
        panel.add(new JLabel(), constraints);
    }

    /**
     * @param field  a text field or area
     * @param action what to run after each edit
     */
    static void onTextChange(JTextComponent field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                action.run();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                action.run();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                action.run();
            }
        });
    }
}
