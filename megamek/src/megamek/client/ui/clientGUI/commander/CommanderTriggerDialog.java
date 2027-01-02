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

import java.awt.GridLayout;
import java.awt.Window;
import java.util.Collection;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import megamek.client.ui.Messages;
import megamek.client.ui.util.UIUtil;

/**
 * Prepares an order on an area of interest - a decision point: when an enemy enters the area, the selected units are
 * sent to the measure chosen.
 */
public final class CommanderTriggerDialog {

    private CommanderTriggerDialog() {}

    /**
     * Asks which area and which target, and sets the trigger.
     *
     * @param owner    the Commander window
     * @param measures the control measures
     * @param unitIds  the units the prepared order sends
     *
     * @return {@code true} if a trigger was set
     */
    public static boolean ask(Window owner, ControlMeasures measures, Collection<Integer> unitIds) {
        List<ControlMeasures.Measure> areas = measures.measures().stream()
              .filter(measure -> measure.kind() == ControlMeasures.Kind.AREA).toList();
        List<ControlMeasures.Measure> targets = measures.measures().stream()
              .filter(measure -> measure.kind() != ControlMeasures.Kind.AREA).toList();
        if (areas.isEmpty() || targets.isEmpty() || unitIds.isEmpty()) {
            JOptionPane.showMessageDialog(owner, Messages.getString("Commander.trigger.needs"));
            return false;
        }
        JComboBox<String> area = new JComboBox<>(areas.stream().map(ControlMeasures.Measure::name)
              .toArray(String[]::new));
        area.setName("commanderTriggerArea");
        JComboBox<String> target = new JComboBox<>(targets.stream().map(ControlMeasures.Measure::name)
              .toArray(String[]::new));
        target.setName("commanderTriggerTarget");
        JPanel form = new JPanel(new GridLayout(0, 2, UIUtil.scaleForGUI(6), UIUtil.scaleForGUI(4)));
        form.add(new JLabel(Messages.getString("Commander.trigger.area")));
        form.add(area);
        form.add(new JLabel(Messages.getString("Commander.trigger.target")));
        form.add(target);
        form.add(new JLabel(Messages.getString("Commander.trigger.units", unitIds.size())));
        int answer = JOptionPane.showConfirmDialog(owner, form, Messages.getString("Commander.trigger.title"),
              JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) {
            return false;
        }
        measures.setTrigger(areas.get(area.getSelectedIndex()).id(), unitIds,
              targets.get(target.getSelectedIndex()).id());
        return true;
    }
}
