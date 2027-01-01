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
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 */
package megamek.common.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.rules.core.CoreRulesTerrain;
import megamek.common.rules.totalwarfare.TWRulesTerrain;
import megamek.common.units.BipedMek;
import megamek.common.units.Tank;
import org.junit.jupiter.api.Test;

/** Covers the Core and Total Warfare avalanche terrain rules. */
class AvalancheTerrainRulesTest {
    private final CoreRulesTerrain core = new CoreRulesTerrain();
    private final TWRulesTerrain tw = new TWRulesTerrain();
    private final Board board = Board.createEmptyBoard(5, 5);
    private final Coords start = new Coords(2, 2);

    /**
     * Sets the level and terrain of one hex.
     *
     * @param coords the hex to update
     * @param level the surface level
     * @param terrain the terrain specification
     */
    private void setHex(Coords coords, int level, String terrain) {
        board.setHex(coords, new Hex(level, terrain, null));
    }

    /** Snowy lower neighbors take priority without regard to the size of the drop. */
    @Test
    void firstDisplacementPrefersSnowAndPreservesAllTies() {
        setHex(start, 3, "snow:1");
        Coords snowA = start.translated(0);
        Coords snowB = start.translated(2);
        Coords clear = start.translated(4);
        setHex(snowA, 2, "snow:1");
        setHex(snowB, -1, "snow:2;woods:2");
        setHex(clear, -2, "");
        assertEquals(Set.of(snowA, snowB),
              Set.copyOf(core.avalancheStartDestinations(board, new BipedMek(), start)));

        setHex(snowA, 2, "");
        setHex(snowB, -1, "");
        assertEquals(Set.of(start.translated(0), start.translated(1), start.translated(2),
                    start.translated(3), start.translated(4), start.translated(5)),
              Set.copyOf(core.avalancheStartDestinations(board, new BipedMek(), start)));
    }

    /** Only a Mek falling in snow under Core rules can start an avalanche. */
    @Test
    void firstDisplacementRequiresCoreMekAndSnow() {
        setHex(start, 3, "snow:1");
        assertFalse(core.avalancheStartDestinations(board, new BipedMek(), start).isEmpty());
        assertTrue(core.avalancheStartDestinations(board, new Tank(), start).isEmpty());
        assertTrue(tw.avalancheStartDestinations(board, new BipedMek(), start).isEmpty());
        setHex(start, 3, "");
        assertTrue(core.avalancheStartDestinations(board, new BipedMek(), start).isEmpty());
        setHex(start, 0, "snow:1");
        assertTrue(core.avalancheStartDestinations(board, new BipedMek(), start).isEmpty());
    }

    /** The next hex must be lower, but need not itself contain snow. */
    @Test
    void continuationRequiresSnowHereAndLowerNextHex() {
        Hex snow = new Hex(2, "snow:1", null);
        Hex lowerClear = new Hex(1, "", null);
        Hex equal = new Hex(2, "snow:1", null);
        assertTrue(core.avalancheContinues(snow, lowerClear));
        assertFalse(core.avalancheContinues(snow, equal));
        assertFalse(core.avalancheContinues(lowerClear, new Hex(0, "", null)));
        assertFalse(core.avalancheContinues(snow, null));
        assertFalse(tw.avalancheContinues(snow, lowerClear));
    }
}
