/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JViewport;
import javax.swing.text.JTextComponent;

import jakarta.annotation.Nullable;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;

/**
 * Colours the whole Commander window from the palette: the panels round the map take its background and their text
 * its value colour, so the window reads as one display. Buttons, fields and lists keep the look and feel's frame but
 * take the same ground. The classic preset gives the window back its look and feel's own colours.
 */
public final class WindowTheme {

    /** Remembers that a component's colours were set here, to give them back for the classic preset. */
    private static final String THEMED = "commanderThemed";
    /** Text with less contrast than this against the ground is too dark to read on it. */
    static final double READABLE = 4.5;

    private WindowTheme() {}

    /**
     * Colours a part of the window and everything in it.
     *
     * @param root    the part, such as the frame's content pane
     * @param palette the colours
     */
    public static void apply(Component root, CommanderPalette palette) {
        boolean tactical = palette.getPreset().isTactical();
        apply(root, tactical ? palette.colour(Role.BACKGROUND) : null, tactical ? palette.colour(Role.VALUE) : null,
              tactical ? CommanderPalette.over(palette.colour(Role.STRIP), palette.colour(Role.BACKGROUND)) : null);
    }

    private static void apply(Component component, @Nullable Color ground, @Nullable Color text,
          @Nullable Color field) {
        if ((component instanceof JPanel) || (component instanceof JViewport) || (component instanceof JScrollPane)
              || (component instanceof JTabbedPane)) {
            component.setBackground(ground);
            if (component instanceof JTabbedPane) {
                component.setForeground(text);
            }
        } else if (component instanceof JLabel label) {
            label.setForeground(themedText(label, text));
        } else if ((component instanceof AbstractButton button) && !button.isContentAreaFilled()
              || (component instanceof javax.swing.JCheckBox) || (component instanceof javax.swing.JRadioButton)) {
            component.setBackground(ground);
            component.setForeground(text);
        } else if ((component instanceof JList<?>) || (component instanceof JTextComponent)) {
            component.setBackground(field);
            if (component instanceof JTextComponent textComponent) {
                textComponent.setForeground(text);
                textComponent.setCaretColor(text);
            } else if (component.getClass() != CommanderUnitList.class) {
                // the roster sets its own text colours, by side
                component.setForeground(text);
            }
        }
        if (component instanceof JComponent swing) {
            swing.putClientProperty(THEMED, Boolean.TRUE);
            // a framed panel's title in the text colour
            if ((text != null) && (swing.getBorder() instanceof javax.swing.border.TitledBorder titled)) {
                titled.setTitleColor(text);
            } else if ((text != null) && (swing.getBorder() instanceof javax.swing.border.CompoundBorder compound)
                  && (compound.getOutsideBorder() instanceof javax.swing.border.TitledBorder titled)) {
                titled.setTitleColor(text);
            }
            // whatever set it, text too dark to read on the dark ground is lightened
            if ((text != null) && (ground != null) && !(component instanceof AbstractButton button
                  && button.isContentAreaFilled()) && !(component instanceof javax.swing.JComboBox<?>)) {
                Color own = swing.getForeground();
                if ((own != null) && (CommanderPalette.contrast(own, ground) < READABLE)) {
                    swing.setForeground(text);
                }
            }
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                apply(child, ground, text, field);
            }
        }
    }

    /** A label keeps a colour of its own (a phase lit in the status strip, a heading) unless the theme set it. */
    private static @Nullable Color themedText(JLabel label, @Nullable Color text) {
        Color own = label.getForeground();
        boolean wasThemed = Boolean.TRUE.equals(label.getClientProperty(THEMED));
        boolean isDefault = (own == null) || (own instanceof javax.swing.plaf.UIResource) || wasThemed;
        return isDefault ? text : own;
    }
}
