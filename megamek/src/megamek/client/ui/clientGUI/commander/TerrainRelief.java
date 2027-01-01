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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;

/**
 * The ground's shape for the dark map, without spending a hue on it: each hex a lightness step above the lowest
 * level (darker is lower), a contour line on every hex side where the level changes, and the spot heights - the hexes
 * higher or lower than all round them - that get their level written. Worked out once for a board.
 */
public final class TerrainRelief {

    /** No more lightness steps than this, however tall the board's hills. */
    public static final int MAX_STEPS = 8;

    /**
     * A hex side where the level changes.
     *
     * @param hex       the hex
     * @param direction the side, 0 (north) to 5
     */
    public record Side(Coords hex, int direction) {}

    private final Map<Coords, Integer> levels = new HashMap<>();
    private final Map<Integer, List<Coords>> steps = new HashMap<>();
    private final List<Side> contours = new ArrayList<>();
    private final List<Coords> spotHeights = new ArrayList<>();
    private final int lowest;
    private final int highest;

    /**
     * @param board the board
     */
    public TerrainRelief(Board board) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int x = 0; x < board.getWidth(); x++) {
            for (int y = 0; y < board.getHeight(); y++) {
                Hex hex = board.getHex(x, y);
                if (hex != null) {
                    levels.put(new Coords(x, y), hex.getLevel());
                    low = Math.min(low, hex.getLevel());
                    high = Math.max(high, hex.getLevel());
                }
            }
        }
        lowest = levels.isEmpty() ? 0 : low;
        highest = levels.isEmpty() ? 0 : high;
        // more levels than steps share steps evenly
        double perStep = Math.max(1.0, (highest - lowest) / (double) MAX_STEPS);
        for (Map.Entry<Coords, Integer> hex : levels.entrySet()) {
            int step = (int) Math.min(MAX_STEPS, Math.round((hex.getValue() - lowest) / perStep));
            if (step > 0) {
                steps.computeIfAbsent(step, key -> new ArrayList<>()).add(hex.getKey());
            }
            boolean higherThanAll = true;
            boolean lowerThanAll = true;
            boolean anyNeighbour = false;
            for (int direction = 0; direction < 6; direction++) {
                Integer next = levels.get(hex.getKey().translated(direction));
                if (next == null) {
                    continue;
                }
                anyNeighbour = true;
                higherThanAll &= hex.getValue() > next;
                lowerThanAll &= hex.getValue() < next;
                // each side once: from the hex on its north, north-east or south-east
                if ((direction < 3) && !next.equals(hex.getValue())) {
                    contours.add(new Side(hex.getKey(), direction));
                }
            }
            if (anyNeighbour && (higherThanAll || lowerThanAll)) {
                spotHeights.add(hex.getKey());
            }
        }
    }

    /** @return the board's lowest ground level */
    public int lowest() {
        return lowest;
    }

    /** @return the board's highest ground level */
    public int highest() {
        return highest;
    }

    /**
     * @return the hexes at each lightness step above the lowest, by step from 1 to {@link #MAX_STEPS}; the lowest
     *       ground is step 0 and left as it is
     */
    public Map<Integer, List<Coords>> steps() {
        return Collections.unmodifiableMap(steps);
    }

    /**
     * @return the hex's step, 0 for the lowest ground or a hex off the board
     */
    public int stepOf(Coords hex) {
        for (Map.Entry<Integer, List<Coords>> step : steps.entrySet()) {
            if (step.getValue().contains(hex)) {
                return step.getKey();
            }
        }
        return 0;
    }

    /** @return every hex side where the level changes, each once */
    public List<Side> contours() {
        return Collections.unmodifiableList(contours);
    }

    /** @return the hexes higher or lower than every hex next to them */
    public List<Coords> spotHeights() {
        return Collections.unmodifiableList(spotHeights);
    }

    /**
     * @return the hex's ground level, 0 off the board
     */
    public int levelOf(Coords hex) {
        return levels.getOrDefault(hex, 0);
    }

    /** @return every hex's ground level */
    public Map<Coords, Integer> levels() {
        return Collections.unmodifiableMap(levels);
    }
}
