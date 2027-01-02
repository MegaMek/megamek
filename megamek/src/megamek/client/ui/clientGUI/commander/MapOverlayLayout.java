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
import java.awt.Container;
import java.awt.Dimension;
import java.awt.LayoutManager;

import megamek.client.ui.util.UIUtil;

/**
 * Lays the alert list and the toasts over the Commander map: the list at the bottom left, above the scale bar, where
 * the radio lines were; the toasts at the top in the middle, under the mission clock and the paused banner, where the
 * eye is.
 */
final class MapOverlayLayout implements LayoutManager {

    private final Component alertList;
    private final Component toasts;
    private final CommanderType type;
    private final java.util.List<Component> drawers = new java.util.ArrayList<>();

    MapOverlayLayout(Component alertList, Component toasts, CommanderType type) {
        this.alertList = alertList;
        this.toasts = toasts;
        this.type = type;
    }

    /** @param drawer laid along the map's right edge, under the readouts, when it shows */
    void addDrawer(Component drawer) {
        drawers.add(drawer);
    }

    @Override
    public void addLayoutComponent(String name, Component component) {}

    @Override
    public void removeLayoutComponent(Component component) {}

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        return parent.getSize();
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return new Dimension(0, 0);
    }

    @Override
    public void layoutContainer(Container parent) {
        int width = parent.getWidth();
        int height = parent.getHeight();
        int ruler = CommanderTacticalDisplay.RULER;
        Dimension list = alertList.getPreferredSize();
        int listWidth = Math.min(list.width, Math.max(0, width - (2 * ruler) - UIUtil.scaleForGUI(90)));
        int listBottom = height - ruler - UIUtil.scaleForGUI(48);
        alertList.setBounds(ruler + UIUtil.scaleForGUI(72), Math.max(ruler, listBottom - list.height), listWidth,
              list.height);
        Dimension cards = toasts.getPreferredSize();
        int cardsWidth = Math.min(cards.width, Math.max(0, width - (2 * ruler) - UIUtil.scaleForGUI(20)));
        // under the clock's row and the paused banner
        int top = ruler + UIUtil.scaleForGUI(6) + type.clock().getSize() + UIUtil.scaleForGUI(16)
              + type.alert().getSize() + UIUtil.scaleForGUI(22);
        toasts.setBounds((width - cardsWidth) / 2, top, cardsWidth, cards.height);
        for (Component drawer : drawers) {
            Dimension size = drawer.getPreferredSize();
            int drawerWidth = Math.min(size.width, Math.max(0, width / 3));
            drawer.setBounds(width - ruler - UIUtil.scaleForGUI(8) - drawerWidth, ruler + UIUtil.scaleForGUI(120),
                  drawerWidth,
                  Math.min(size.height, height - (2 * ruler) - UIUtil.scaleForGUI(140)));
        }
    }
}
