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

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Places unit labels on the screen so that none covers a symbol (the unit's identifier) or another label: each label
 * tries the places round its symbol in turn - right, left, above, below, then the corners - and takes the first that
 * is clear, most important labels first, then the same places further out, joined to the symbol by a leader line. A
 * label with no clear place is left out rather than drawn over something.
 */
public final class LabelPlacer {

    /**
     * A label to place.
     *
     * @param id       whose label it is
     * @param symbol   the symbol's box on the screen, which no label may cover
     * @param width    the label's width
     * @param height   the label's height
     * @param priority higher goes first: the selected and hovered units' labels are placed before the rest
     */
    public record Wanted(int id, Rectangle2D symbol, double width, double height, int priority) {}

    /** Space between a symbol and its label, in pixels. */
    static final double GAP = 3;

    private LabelPlacer() {}

    /**
     * @param wanted the labels
     *
     * @return where each label goes, by id; a label with no clear place is missing
     */
    public static Map<Integer, Rectangle2D> place(List<Wanted> wanted) {
        List<Rectangle2D> taken = new ArrayList<>();
        for (Wanted label : wanted) {
            taken.add(label.symbol());
        }
        List<Wanted> order = new ArrayList<>(wanted);
        order.sort((first, second) -> Integer.compare(second.priority(), first.priority()));
        Map<Integer, Rectangle2D> placed = new LinkedHashMap<>();
        for (Wanted label : order) {
            for (Rectangle2D candidate : candidates(label)) {
                if (taken.stream().noneMatch(other -> other.intersects(candidate))) {
                    placed.put(label.id(), candidate);
                    taken.add(candidate);
                    break;
                }
            }
        }
        return placed;
    }

    /** How many steps further out a label may go, a label's height each, when no place next to its symbol is clear. */
    static final int FURTHEST = 5;

    private static List<Rectangle2D> candidates(Wanted label) {
        List<Rectangle2D> all = new ArrayList<>();
        for (int step = 0; step <= FURTHEST; step++) {
            double out = step * (label.height() + GAP);
            Rectangle2D symbol = label.symbol();
            all.addAll(around(new Rectangle2D.Double(symbol.getX() - out, symbol.getY() - out,
                  symbol.getWidth() + (2 * out), symbol.getHeight() + (2 * out)), label.width(), label.height()));
        }
        return all;
    }

    /**
     * @return whether a label's box lies next to its symbol, or further out and so needs a leader line to it
     */
    public static boolean isAway(Rectangle2D symbol, Rectangle2D box) {
        Rectangle2D near = new Rectangle2D.Double(symbol.getX() - GAP - 1, symbol.getY() - GAP - 1,
              symbol.getWidth() + (2 * GAP) + 2, symbol.getHeight() + (2 * GAP) + 2);
        return !near.intersects(box);
    }

    private static List<Rectangle2D> around(Rectangle2D symbol, double width, double height) {
        double middleY = symbol.getCenterY() - (height / 2);
        double middleX = symbol.getCenterX() - (width / 2);
        return List.of(
              new Rectangle2D.Double(symbol.getMaxX() + GAP, middleY, width, height),
              new Rectangle2D.Double(symbol.getMinX() - GAP - width, middleY, width, height),
              new Rectangle2D.Double(middleX, symbol.getMinY() - GAP - height, width, height),
              new Rectangle2D.Double(middleX, symbol.getMaxY() + GAP, width, height),
              new Rectangle2D.Double(symbol.getMaxX() + GAP, symbol.getMinY() - GAP - height, width, height),
              new Rectangle2D.Double(symbol.getMaxX() + GAP, symbol.getMaxY() + GAP, width, height),
              new Rectangle2D.Double(symbol.getMinX() - GAP - width, symbol.getMinY() - GAP - height, width, height),
              new Rectangle2D.Double(symbol.getMinX() - GAP - width, symbol.getMaxY() + GAP, width, height));
    }
}
