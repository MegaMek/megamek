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
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.Terrains;
import org.junit.jupiter.api.Test;

/** Covers the server's ice break-through handler. */
class IceBreakRulesTest {
    /** Core ice remains intact while Total Warfare ice can still break. */
    @Test
    void iceBreakFollowsSelectedRuleset() {
        RulesManager originalRules = Game.rulesManager;
        try {
            TWGameManager manager = spy(new TWGameManager());
            doNothing().when(manager).sendChangedHex(any(Coords.class), anyInt());
            Board board = Board.createEmptyBoard(1, 1);
            board.setHex(0, 0, new Hex(0, "ice:1;water:1", null));
            manager.getGame().setBoard(board);
            Coords position = new Coords(0, 0);

            Game.rulesManager = new CoreRulesManager();
            manager.resolveIceBroken(position);
            assertTrue(board.getHex(position).containsTerrain(Terrains.ICE));
            assertTrue(board.getHex(position).containsTerrain(Terrains.WATER));

            Game.rulesManager = new TWRulesManager();
            manager.resolveIceBroken(position);
            assertFalse(board.getHex(position).containsTerrain(Terrains.ICE));
            assertTrue(board.getHex(position).containsTerrain(Terrains.WATER));
        } finally {
            Game.rulesManager = originalRules;
        }
    }
}
