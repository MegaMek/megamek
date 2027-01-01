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
import java.awt.FlowLayout;
import java.awt.Graphics;
import javax.swing.Icon;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import megamek.client.ui.Messages;
import megamek.client.ui.util.KeyCommandBind;
import megamek.client.ui.util.UIUtil;

/**
 * The bar above the Commander map: switches for what the map draws, with a key to the colours of the weapon range
 * bands. It only sets the {@link OverlayOptions}; the map reads them when it paints. Formations are on the Formation
 * button at the bottom ({@link CommanderFormationMenu}).
 *
 * <p>Its controls never take the keyboard, so the map's keys keep working after a click.</p>
 */
public final class CommanderMapBar extends JPanel {

    private final JCheckBox ranges = new JCheckBox();

    /**
     * @param overlay the map options the bar sets
     */
    public CommanderMapBar(OverlayOptions overlay) {
        super(new FlowLayout(FlowLayout.LEFT, 6, 2));
        ranges.setText(Messages.getString("Commander.ranges.toggle"));
        ranges.setToolTipText(Messages.getString("Commander.ranges.tooltip",
              CardCommand.keyText(KeyCommandBind.COMMANDER_OWN_RANGES)));
        ranges.setSelected(overlay.showsWeaponRanges());
        ranges.setFocusable(false);
        ranges.setName("commanderWeaponRanges");
        ranges.addActionListener(event -> overlay.setShowsWeaponRanges(ranges.isSelected()));
        add(ranges);
        JCheckBox threat = new JCheckBox(Messages.getString("Commander.threat.toggle"), overlay.isThreatLatched());
        threat.setToolTipText(Messages.getString("Commander.threat.tooltip",
              CardCommand.keyText(KeyCommandBind.COMMANDER_THREAT)));
        threat.setFocusable(false);
        threat.setName("commanderEnemyThreat");
        threat.addActionListener(event -> overlay.setThreatLatched(threat.isSelected()));
        add(threat);
        JCheckBox symbols = new JCheckBox(Messages.getString("Commander.symbols.toggle"),
              overlay.showsTacticalSymbols());
        symbols.setToolTipText(Messages.getString("Commander.symbols.tooltip"));
        symbols.setFocusable(false);
        symbols.setName("commanderTacticalSymbols");
        symbols.addActionListener(event -> overlay.setSymbolStyle(symbols.isSelected()
              ? OverlayOptions.SymbolStyle.TACTICAL : OverlayOptions.SymbolStyle.STANDARD));
        JCheckBox colourKey = new JCheckBox(Messages.getString("Commander.key.toggle"), overlay.showsColourKey());
        colourKey.setToolTipText(Messages.getString("Commander.key.tooltip",
              CardCommand.keyText(KeyCommandBind.COMMANDER_COLOUR_KEY)));
        colourKey.setFocusable(false);
        colourKey.setName("commanderColourKey");
        colourKey.addActionListener(event -> overlay.setShowsColourKey(colourKey.isSelected()));
        // the keys and the View menu set the same switches: the boxes follow them
        overlay.addListener(() -> javax.swing.SwingUtilities.invokeLater(() -> {
            ranges.setSelected(overlay.showsWeaponRanges());
            threat.setSelected(overlay.isThreatLatched());
            colourKey.setSelected(overlay.showsColourKey());
            symbols.setSelected(overlay.showsTacticalSymbols());
        }));
        JCheckBox tactical = new JCheckBox(Messages.getString("Commander.tactical.toggle"),
              overlay.isTacticalDisplay());
        tactical.setToolTipText(Messages.getString("Commander.tactical.tooltip"));
        tactical.setFocusable(false);
        tactical.setName("commanderTacticalDisplay");
        tactical.addActionListener(event -> overlay.setTacticalDisplay(tactical.isSelected()));
        // a key to the band colours, the player's own reach; an enemy's threat is the same ramp in orange
        for (WeaponReach.Band band : WeaponReach.Band.values()) {
            JLabel key = new JLabel(Messages.getString("Commander.ranges." + band.name()),
                  new BandSwatch(RangePalette.swatch(band)), SwingConstants.LEFT);
            key.setIconTextGap(3);
            add(key);
        }
        add(tactical);
        add(symbols);
        add(colourKey);
        javax.swing.JButton codes = new javax.swing.JButton(Messages.getString("Commander.codes.button"));
        codes.setName("commanderCodesButton");
        codes.setToolTipText(Messages.getString("Commander.codes.tooltip"));
        codes.setFocusable(false);
        codes.addActionListener(event -> {
            java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
            if (codesDialog == null) {
                codesDialog = new CommanderCodesDialog(owner);
            }
            codesDialog.setVisible(true);
        });
        add(codes);
        JCheckBox arcs = new JCheckBox(Messages.getString("Commander.arc.toggle"), overlay.showsArcView());
        arcs.setName("commanderArcView");
        arcs.setToolTipText(Messages.getString("Commander.arc.tooltip"));
        arcs.setFocusable(false);
        arcs.addActionListener(event -> overlay.setShowsArcView(arcs.isSelected()));
        add(arcs);
        javax.swing.JButton drawer = new javax.swing.JButton(Messages.getString("Commander.drawer.button"));
        drawer.setName("commanderDrawerButton");
        drawer.setToolTipText(Messages.getString("Commander.drawer.tooltip"));
        drawer.setFocusable(false);
        drawer.addActionListener(event -> {
            Runnable open = drawerOpener;
            if (open != null) {
                open.run();
            }
        });
        add(drawer);
        overlay.addListener(() -> javax.swing.SwingUtilities.invokeLater(() -> arcs.setSelected(
              overlay.showsArcView())));
    }

    private volatile Runnable drawerOpener;

    /** @param opener from now on, opens and closes the behaviour drawer */
    public void setDrawerOpener(Runnable opener) {
        drawerOpener = opener;
    }

    private CommanderCodesDialog codesDialog;

    /** A small square of a band's colour for the key. */
    private record BandSwatch(Color color) implements Icon {
        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            graphics.setColor(color);
            graphics.fillRect(x, y, getIconWidth(), getIconHeight());
            graphics.setColor(Color.GRAY);
            graphics.drawRect(x, y, getIconWidth() - 1, getIconHeight() - 1);
        }

        @Override
        public int getIconWidth() {
            return UIUtil.scaleForGUI(11);
        }

        @Override
        public int getIconHeight() {
            return UIUtil.scaleForGUI(11);
        }
    }
}
