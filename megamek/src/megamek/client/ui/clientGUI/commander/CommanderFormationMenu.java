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

import java.util.List;
import java.util.Optional;
import javax.swing.ButtonGroup;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;

import megamek.client.ui.Messages;
import megamek.common.orders.FormationShape;

/**
 * The menu of the Commander window's Formation button, as Homeworld's: a shape puts the selected units in that
 * formation at once, and every later move of them keeps it until it is broken; the separation sets how far apart they
 * stand. The shape the selection is in is ticked.
 *
 * <p>This class only builds the menu and hands the choice to the order sender.</p>
 */
public final class CommanderFormationMenu {

    private final UnitSelection selection;
    private final CommanderOrderSender orders;

    /**
     * @param selection the selected units the menu orders
     * @param orders    where the formation orders go
     */
    public CommanderFormationMenu(UnitSelection selection, CommanderOrderSender orders) {
        this.selection = selection;
        this.orders = orders;
    }

    /**
     * @return the menu for the selection as it is now
     */
    public JPopupMenu build() {
        JPopupMenu menu = new JPopupMenu();
        List<Integer> selected = List.copyOf(selection.getIds());
        boolean canForm = selected.size() >= 2;
        Optional<FormationShape> current = orders.sharedShape(selected);
        JMenuItem title = new JMenuItem(canForm
              ? Messages.getString("Commander.formation.menu.title", selected.size())
              : Messages.getString("Commander.formation.menu.selectTwo"));
        title.setEnabled(false);
        menu.add(title);
        menu.addSeparator();
        ButtonGroup shapes = new ButtonGroup();
        for (FormationShape shape : FormationChoice.SHAPES) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(FormationChoice.displayName(shape));
            item.setName("formation-" + shape.name());
            item.setToolTipText(Messages.getString("Commander.formation." + shape.name() + ".tooltip"));
            item.setSelected(current.orElse(null) == shape);
            item.setEnabled(canForm);
            item.addActionListener(event -> orders.applyFormation(selected, shape));
            shapes.add(item);
            menu.add(item);
        }
        // a shape of their own: as they stand now
        JMenuItem custom = new JMenuItem(Messages.getString("Commander.formation.custom"));
        custom.setName("formation-CUSTOM");
        custom.setToolTipText(Messages.getString("Commander.formation.custom.tooltip"));
        custom.setEnabled(canForm);
        custom.addActionListener(event -> orders.holdCustomShape(selected));
        menu.add(custom);
        menu.addSeparator();
        int separationNow = orders.getFormation().getSeparation();
        JMenu separation = new JMenu(Messages.getString("Commander.formation.menu.separation", separationNow));
        separation.setName("formation-separation");
        ButtonGroup separations = new ButtonGroup();
        for (int hexes = FormationChoice.MINIMUM_SEPARATION; hexes <= FormationChoice.MAXIMUM_SEPARATION; hexes++) {
            int chosen = hexes;
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(Messages.getString(
                  "Commander.formation.menu.hexes", hexes));
            item.setName("separation-" + hexes);
            item.setSelected(hexes == separationNow);
            item.addActionListener(event -> orders.setSeparation(selected, chosen));
            separations.add(item);
            separation.add(item);
        }
        menu.add(separation);
        // how fast: all at the slowest unit's speed, or each as fast as it can go
        FormationChoice.Speed speedNow = orders.speedOf(selected);
        JMenu speed = new JMenu(Messages.getString("Commander.formation.menu.speed", speedNow.displayName()));
        speed.setName("formation-speed");
        ButtonGroup speeds = new ButtonGroup();
        for (FormationChoice.Speed choice : FormationChoice.Speed.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(choice.displayName());
            item.setName("speed-" + choice.name());
            item.setToolTipText(choice.tooltip());
            item.setSelected(choice == speedNow);
            item.addActionListener(event -> orders.setSpeed(selected, choice));
            speeds.add(item);
            speed.add(item);
        }
        menu.add(speed);
        JMenuItem breakUp = new JMenuItem(Messages.getString("Commander.formation.menu.break"));
        breakUp.setName("formation-break");
        breakUp.setEnabled(current.isPresent());
        breakUp.addActionListener(event -> orders.breakFormation(selected));
        menu.add(breakUp);
        return menu;
    }
}
