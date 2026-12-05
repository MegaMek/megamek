/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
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
package megamek.common.compute;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;

import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.utils.BoardLoader;
import org.junit.jupiter.api.Test;

/**
 * Tests the TO:AR p.152 hill rule as engine explosions use it (TO:AR p.76): a hill on the line between the blast hex
 * and a unit, higher than both the blast hex's ground and the unit's top, blocks all damage.
 */
class ExplosionHillCoverTest {

    private static final int STANDING_MEK_HEIGHT = 1;
    private static final int PRONE_MEK_HEIGHT = 0;

    /** Issue #9917: Wasp explodes in 1114 (level -5), Dragon stands in 0812 (level -4), hill in 1013 (level -2). */
    @Test
    void issue9917HillBetweenBlastAndDragonShieldsIt() {
        Board board = buildBoard(12, 15, -5, Map.of("1013", -2, "0913", -3, "0812", -4));

        Coords hill = ExplosionHillCover.findShieldingHill(board, new Coords(10, 13), new Coords(7, 11),
              STANDING_MEK_HEIGHT);

        assertEquals(new Coords(9, 12), hill);
    }

    @Test
    void flatGroundGivesNoCover() {
        Board board = buildBoard(6, 6, 0, Map.of());

        assertNull(ExplosionHillCover.findShieldingHill(board, new Coords(1, 0), new Coords(1, 3),
              STANDING_MEK_HEIGHT));
    }

    /** Line 0201 to 0204 runs through 0202 and 0203. A level 1 hill is level with a standing Mek's top. */
    @Test
    void hillLevelWithStandingMekTopGivesNoCover() {
        Board board = buildBoard(6, 6, 0, Map.of("0202", 1));

        assertNull(ExplosionHillCover.findShieldingHill(board, new Coords(1, 0), new Coords(1, 3),
              STANDING_MEK_HEIGHT));
    }

    @Test
    void sameHillShieldsProneMek() {
        Board board = buildBoard(6, 6, 0, Map.of("0202", 1));

        Coords hill = ExplosionHillCover.findShieldingHill(board, new Coords(1, 0), new Coords(1, 3),
              PRONE_MEK_HEIGHT);

        assertEquals(new Coords(1, 1), hill);
    }

    @Test
    void hillNotHigherThanBlastGroundGivesNoCover() {
        Board board = buildBoard(6, 6, 0, Map.of("0201", 3, "0202", 2));

        assertNull(ExplosionHillCover.findShieldingHill(board, new Coords(1, 0), new Coords(1, 3),
              STANDING_MEK_HEIGHT));
    }

    @Test
    void unitStandingAboveTheHillGetsNoCover() {
        Board board = buildBoard(6, 6, 0, Map.of("0202", 2, "0204", 3));

        assertNull(ExplosionHillCover.findShieldingHill(board, new Coords(1, 0), new Coords(1, 3),
              STANDING_MEK_HEIGHT));
    }

    @Test
    void vtolAboveTheHillGetsNoCover() {
        Board board = buildBoard(6, 6, 0, Map.of("0202", 2));

        assertNull(ExplosionHillCover.findShieldingHill(board, new Coords(1, 0), new Coords(1, 3), 3));
    }

    @Test
    void adjacentUnitHasNoHexBetweenToShieldIt() {
        Board board = buildBoard(6, 6, 0, Map.of("0202", 5));

        assertNull(ExplosionHillCover.findShieldingHill(board, new Coords(1, 0), new Coords(1, 1),
              PRONE_MEK_HEIGHT));
    }

    /** Line 0303 to 0503 runs along the hexside between 0402 and 0403. A hill in 0402 alone is enough. */
    @Test
    void hillInFirstHexOfSplitShields() {
        Board board = buildBoard(6, 6, 0, Map.of("0402", 2));

        Coords hill = ExplosionHillCover.findShieldingHill(board, new Coords(2, 2), new Coords(4, 2),
              STANDING_MEK_HEIGHT);

        assertEquals(new Coords(3, 1), hill);
    }

    /** Line 0303 to 0503 runs along the hexside between 0402 and 0403. A hill in 0403 alone is enough. */
    @Test
    void hillInSecondHexOfSplitShields() {
        Board board = buildBoard(6, 6, 0, Map.of("0403", 2));

        Coords hill = ExplosionHillCover.findShieldingHill(board, new Coords(2, 2), new Coords(4, 2),
              STANDING_MEK_HEIGHT);

        assertEquals(new Coords(3, 2), hill);
    }

    /**
     * Builds a board with every hex at the base level except the listed ones.
     *
     * @param levels hex board numbers (such as "1013") mapped to their level
     */
    private static Board buildBoard(int width, int height, int baseLevel, Map<String, Integer> levels) {
        StringBuilder data = new StringBuilder("size " + width + " " + height + "\n");
        for (int row = 1; row <= height; row++) {
            for (int column = 1; column <= width; column++) {
                String boardNumber = String.format("%02d%02d", column, row);
                int level = levels.getOrDefault(boardNumber, baseLevel);
                data.append("hex ").append(boardNumber).append(' ').append(level).append(" \"\" \"\"\n");
            }
        }
        data.append("end");
        return BoardLoader.initializeBoard(data.toString());
    }
}
