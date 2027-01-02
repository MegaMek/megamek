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
import java.awt.Insets;
import java.awt.LayoutManager2;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lays out the Commander window's right-hand column so every part keeps its place, whatever is selected or logged:
 * fixed parts at their own height, the order log and reports at a fixed share of the column, the roster at half of
 * what is left, and the selection panel taking the other half.
 */
public final class CommanderColumnLayout implements LayoutManager2 {

    /** How a part of the column is sized. */
    public enum Part {
        /** Its own preferred height. */
        FIXED,
        /** Its preferred height, and half of what the fixed parts and the events leave over. */
        SELECTION,
        /** Half of what the fixed parts and the events leave over. */
        ROSTER,
        /** A fixed share of the column's height. */
        EVENTS
    }

    private final double eventsShare;
    private final Map<Component, Part> parts = new LinkedHashMap<>();

    /**
     * @param eventsShare the share of the column's height the events take, such as 0.2
     */
    public CommanderColumnLayout(double eventsShare) {
        this.eventsShare = eventsShare;
    }

    @Override
    public void addLayoutComponent(Component component, Object constraints) {
        parts.put(component, (constraints instanceof Part part) ? part : Part.FIXED);
    }

    @Override
    public void addLayoutComponent(String name, Component component) {
        parts.put(component, Part.FIXED);
    }

    @Override
    public void removeLayoutComponent(Component component) {
        parts.remove(component);
    }

    /**
     * @param height the column's inner height
     *
     * @return each part's height, in order
     */
    List<Integer> heights(int height) {
        int fixed = 0;
        for (Map.Entry<Component, Part> part : parts.entrySet()) {
            if ((part.getValue() == Part.FIXED) || (part.getValue() == Part.SELECTION)) {
                fixed += part.getKey().getPreferredSize().height;
            }
        }
        int events = (int) Math.round(height * eventsShare);
        int left = Math.max(0, height - fixed - events);
        List<Integer> heights = new ArrayList<>();
        for (Map.Entry<Component, Part> part : parts.entrySet()) {
            int preferred = part.getKey().getPreferredSize().height;
            heights.add(switch (part.getValue()) {
                case FIXED -> preferred;
                case SELECTION -> preferred + (left - (left / 2));
                case ROSTER -> left / 2;
                case EVENTS -> events;
            });
        }
        return heights;
    }

    @Override
    public void layoutContainer(Container parent) {
        Insets insets = parent.getInsets();
        int width = parent.getWidth() - insets.left - insets.right;
        List<Integer> heights = heights(parent.getHeight() - insets.top - insets.bottom);
        int y = insets.top;
        int index = 0;
        for (Component component : parts.keySet()) {
            int height = heights.get(index++);
            component.setBounds(insets.left, y, width, height);
            y += height;
        }
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        int width = 0;
        int height = 0;
        for (Component component : parts.keySet()) {
            width = Math.max(width, component.getPreferredSize().width);
            height += component.getPreferredSize().height;
        }
        Insets insets = parent.getInsets();
        return new Dimension(width + insets.left + insets.right, height + insets.top + insets.bottom);
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return preferredLayoutSize(parent);
    }

    @Override
    public Dimension maximumLayoutSize(Container target) {
        return new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    @Override
    public float getLayoutAlignmentX(Container target) {
        return 0;
    }

    @Override
    public float getLayoutAlignmentY(Container target) {
        return 0;
    }

    @Override
    public void invalidateLayout(Container target) {
        // nothing is kept between layouts
    }
}
