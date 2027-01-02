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

import java.awt.Component;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.board.Coords;
import megamek.common.units.Entity;

/**
 * The menu Ctrl+right-click opens on the Commander map, as Homeworld's right-click menu: the orders for the selected
 * units at that spot, each entry showing the key or click that gives it at once, so the menu teaches the shortcuts.
 * A plain right click still moves or attacks at once.
 *
 * <p>This class only builds the menu; what each entry does is the window's to decide.</p>
 */
public final class CommanderContextMenu {

    /** What the menu's entries do. */
    public interface Actions {
        void moveHere(Coords hex, boolean addWaypoint);

        /**
         * @param enemy   the enemy
         * @param onMove  {@code true} to make it the units' target to fire at, keeping their orders and movement
         */
        void attack(Entity enemy, boolean onMove);

        void command(CardCommand command);

        /** Explains why the selected unit does what it does. */
        default void why() {}

        /** @param measure the control measure the selected units are sent to */
        default void toMeasure(ControlMeasures.Measure measure) {}
    }

    private java.util.function.Supplier<java.util.List<ControlMeasures.Measure>> measures = java.util.List::of;

    /**
     * @param measures from now on, the control measures offered as targets
     */
    public void setMeasures(java.util.function.Supplier<java.util.List<ControlMeasures.Measure>> measures) {
        this.measures = measures;
    }

    private final UnitSelection selection;
    private final CommanderFormationMenu formationMenu;
    private final Actions actions;

    /**
     * @param selection     the selected units
     * @param formationMenu the formation menu, offered as a submenu
     * @param actions       what the entries do
     */
    public CommanderContextMenu(UnitSelection selection, CommanderFormationMenu formationMenu, Actions actions) {
        this.selection = selection;
        this.formationMenu = formationMenu;
        this.actions = actions;
    }

    /**
     * @param hex   the hex under the cursor, or {@code null} off the board
     * @param enemy the visible enemy under the cursor, or {@code null}
     *
     * @return the menu for that spot
     */
    public JPopupMenu build(@Nullable Coords hex, @Nullable Entity enemy) {
        JPopupMenu menu = new JPopupMenu();
        menu.setName("commanderContextMenu");
        boolean any = !selection.isEmpty();
        JMenuItem title = new JMenuItem(any ? Messages.getString("Commander.context.title", selection.size())
              : Messages.getString("Commander.selection.none"));
        title.setEnabled(false);
        menu.add(title);
        menu.addSeparator();
        if (enemy != null) {
            menu.add(item("context-attack", Messages.getString("Commander.context.attack", enemy.getShortName()),
                  Messages.getString("Commander.context.rightClick"), any, () -> actions.attack(enemy, false)));
            menu.add(item("context-fireOnMove", Messages.getString("Commander.context.fireOnMove",
                  enemy.getShortName()), Messages.getString("Commander.context.shiftRightClick"), any,
                  () -> actions.attack(enemy, true)));
        }
        if (hex != null) {
            menu.add(item("context-move", Messages.getString("Commander.context.move", hex.getBoardNum()),
                  (enemy == null) ? Messages.getString("Commander.context.rightClick") : "", any,
                  () -> actions.moveHere(hex, false)));
            menu.add(item("context-waypoint", Messages.getString("Commander.context.waypoint", hex.getBoardNum()),
                  (enemy == null) ? Messages.getString("Commander.context.shiftRightClick") : "", any,
                  () -> actions.moveHere(hex, true)));
        }
        // the control measures as targets: advance to a phase line, hold at a battle position...
        java.util.List<ControlMeasures.Measure> targets = measures.get();
        if (!targets.isEmpty()) {
            JMenu to = new JMenu(Messages.getString("Commander.context.measures"));
            to.setName("context-measures");
            for (ControlMeasures.Measure measure : targets) {
                to.add(item("context-measure-" + measure.id(), Messages.getString("Commander.context.toMeasure."
                      + measure.kind().name(), measure.name()), "", any, () -> actions.toMeasure(measure)));
            }
            menu.add(to);
        }
        menu.add(item("context-why", Messages.getString("Commander.menu.why",
              CardCommand.keyText(megamek.client.ui.util.KeyCommandBind.COMMANDER_WHY)), "", any, actions::why));
        menu.addSeparator();
        for (CardCommand command : new CardCommand[] { CardCommand.HOLD, CardCommand.STOP, CardCommand.RESUME }) {
            menu.add(item("context-" + command.name(), stripKey(command), command.keyText(), any,
                  () -> actions.command(command)));
        }
        JMenu formation = new JMenu(Messages.getString("Commander.formation.button") + "   "
              + CardCommand.FORMATION.keyText());
        formation.setName("context-formation");
        for (Component entry : formationMenu.build().getComponents()) {
            formation.add(entry);
        }
        menu.add(formation);
        menu.add(item("context-CENTER", stripKey(CardCommand.CENTER), CardCommand.CENTER.keyText(), any,
              () -> actions.command(CardCommand.CENTER)));
        return menu;
    }

    static String stripKey(CardCommand command) {
        String text = command.buttonText();
        int key = text.lastIndexOf("  [");
        return (key < 0) ? text : text.substring(0, key);
    }

    static JMenuItem item(String name, String text, String shortcut, boolean enabled, Runnable action) {
        // the shortcut shown at the right of the entry, so the menu teaches it
        JMenuItem item = new JMenuItem(shortcut.isEmpty() ? text : "<html>" + escape(text)
              + "&nbsp;&nbsp;&nbsp;<font color='gray'>" + escape(shortcut) + "</font></html>");
        item.setName(name);
        item.setEnabled(enabled);
        item.addActionListener(event -> action.run());
        return item;
    }

    private static String escape(String text) {
        return org.apache.commons.text.StringEscapeUtils.escapeHtml4(text);
    }
}
