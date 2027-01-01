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

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;

import megamek.client.ui.Messages;
import megamek.client.ui.util.UIUtil;

/**
 * The alert settings, from View, Alerts: for each kind of event, whether it is only logged, raises a toast, or pauses
 * the game, as in a command system's message settings; whether warnings raise toasts too; and reduced flashing.
 */
public final class CommanderAlertSettings extends JDialog {

    /**
     * @param owner   the Commander window
     * @param events  the events whose handling is set
     * @param overlay the map options, for reduced flashing
     */
    public CommanderAlertSettings(Window owner, CommanderEvents events, OverlayOptions overlay) {
        super(owner, Messages.getString("Commander.alerts.settings"), ModalityType.MODELESS);
        setName("commanderAlertSettings");
        JPanel grid = new JPanel(new GridBagLayout());
        int edge = UIUtil.scaleForGUI(8);
        grid.setBorder(BorderFactory.createEmptyBorder(edge, edge, edge, edge));
        GridBagConstraints at = new GridBagConstraints();
        at.insets = new Insets(UIUtil.scaleForGUI(2), UIUtil.scaleForGUI(6), UIUtil.scaleForGUI(2),
              UIUtil.scaleForGUI(6));
        at.anchor = GridBagConstraints.WEST;
        at.gridy = 0;
        at.gridx = 0;
        grid.add(new JLabel(Messages.getString("Commander.alerts.kind")), at);
        for (CommanderEvents.Policy policy : CommanderEvents.Policy.values()) {
            at.gridx++;
            grid.add(new JLabel(policy.displayName()), at);
        }
        for (CommanderEvents.Type kind : CommanderEvents.Type.values()) {
            at.gridy++;
            at.gridx = 0;
            grid.add(new JLabel(Messages.getString("Commander.alerts.kindRow", kind.priority().number(),
                  kind.displayName())), at);
            ButtonGroup group = new ButtonGroup();
            for (CommanderEvents.Policy policy : CommanderEvents.Policy.values()) {
                at.gridx++;
                JRadioButton choice = new JRadioButton("", events.policyOf(kind) == policy);
                choice.setName("commanderAlertPolicy-" + kind.name() + "-" + policy.name());
                choice.addActionListener(event -> events.setPolicy(kind, policy));
                group.add(choice);
                grid.add(choice, at);
            }
        }
        JPanel options = new JPanel();
        JCheckBox warnings = new JCheckBox(Messages.getString("Commander.alerts.toastWarnings"),
              events.toastsWarnings());
        warnings.setName("commanderAlertToastWarnings");
        warnings.addActionListener(event -> events.setToastsWarnings(warnings.isSelected()));
        JCheckBox steady = new JCheckBox(Messages.getString("Commander.alerts.reduceFlashing"),
              overlay.reducesFlashing());
        steady.setName("commanderAlertReduceFlashing");
        steady.addActionListener(event -> overlay.setReducesFlashing(steady.isSelected()));
        options.add(warnings);
        options.add(steady);
        JButton close = new JButton(Messages.getString("Commander.alerts.close"));
        close.addActionListener(event -> setVisible(false));
        options.add(close);
        getContentPane().add(new JScrollPane(grid), BorderLayout.CENTER);
        getContentPane().add(options, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }
}
