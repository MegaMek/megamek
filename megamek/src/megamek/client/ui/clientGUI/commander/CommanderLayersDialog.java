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
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

import megamek.client.ui.Messages;

/**
 * The layer manager, from View, Layers: the declutter level, a switch for each of the map's layers, and for each side
 * and kind of unit whether it is drawn, shown as a dot, or hidden.
 */
public final class CommanderLayersDialog extends JDialog {

    /**
     * @param owner  the Commander window
     * @param filter what the map leaves out
     */
    public CommanderLayersDialog(Window owner, DisplayFilter filter) {
        super(owner, Messages.getString("Commander.layers.title"), ModalityType.MODELESS);
        setName("commanderLayers");
        JPanel levels = new JPanel(new GridLayout(1, 0, 6, 0));
        levels.setBorder(BorderFactory.createTitledBorder(Messages.getString("Commander.layers.level")));
        ButtonGroup levelGroup = new ButtonGroup();
        for (DisplayFilter.Level level : DisplayFilter.Level.values()) {
            JRadioButton choice = new JRadioButton(level.displayName(), filter.getLevel() == level);
            choice.setName("commanderLevel-" + level.name());
            choice.addActionListener(event -> filter.setLevel(level));
            levelGroup.add(choice);
            levels.add(choice);
        }
        filter.addListener(() -> javax.swing.SwingUtilities.invokeLater(() -> {
            for (java.awt.Component child : levels.getComponents()) {
                if (child instanceof JRadioButton button) {
                    button.setSelected(("commanderLevel-" + filter.getLevel().name()).equals(button.getName()));
                }
            }
        }));
        JPanel layers = new JPanel(new GridLayout(0, 2, 6, 2));
        layers.setBorder(BorderFactory.createTitledBorder(Messages.getString("Commander.layers.layers")));
        for (DisplayFilter.Layer layer : DisplayFilter.Layer.values()) {
            JCheckBox eye = new JCheckBox(layer.displayName(), filter.shows(layer));
            eye.setName("commanderLayer-" + layer.name());
            eye.addActionListener(event -> filter.setShows(layer, eye.isSelected()));
            layers.add(eye);
        }
        JPanel slicer = new JPanel(new GridBagLayout());
        slicer.setBorder(BorderFactory.createTitledBorder(Messages.getString("Commander.layers.units")));
        GridBagConstraints at = new GridBagConstraints();
        at.insets = new Insets(2, 4, 2, 4);
        at.gridy = 0;
        at.gridx = 1;
        for (DisplayFilter.Side side : DisplayFilter.Side.values()) {
            slicer.add(new JLabel(Messages.getString("Commander.layers.side." + side.name())), at);
            at.gridx++;
        }
        for (DisplayFilter.Kind kind : DisplayFilter.Kind.values()) {
            at.gridy++;
            at.gridx = 0;
            at.anchor = GridBagConstraints.WEST;
            slicer.add(new JLabel(kind.displayName()), at);
            for (DisplayFilter.Side side : DisplayFilter.Side.values()) {
                at.gridx++;
                JComboBox<DisplayFilter.Show> show = new JComboBox<>(DisplayFilter.Show.values());
                show.setName("commanderShow-" + side.name() + "-" + kind.name());
                show.setSelectedItem(filter.showOf(side, kind));
                show.setRenderer(new javax.swing.DefaultListCellRenderer() {
                    @Override
                    public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
                          int index, boolean isSelected, boolean cellHasFocus) {
                        return super.getListCellRendererComponent(list, (value instanceof DisplayFilter.Show choice)
                              ? choice.displayName() : value, index, isSelected, cellHasFocus);
                    }
                });
                show.addActionListener(event -> filter.setShow(side, kind,
                      (DisplayFilter.Show) show.getSelectedItem()));
                slicer.add(show, at);
            }
        }
        JPanel body = new JPanel(new BorderLayout(6, 6));
        body.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        body.add(levels, BorderLayout.NORTH);
        body.add(layers, BorderLayout.CENTER);
        body.add(slicer, BorderLayout.SOUTH);
        JButton close = new JButton(Messages.getString("Commander.alerts.close"));
        close.addActionListener(event -> setVisible(false));
        JPanel buttons = new JPanel();
        buttons.add(close);
        getContentPane().add(body, BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }
}
