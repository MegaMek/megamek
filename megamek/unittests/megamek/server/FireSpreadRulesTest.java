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
package megamek.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.List;
import java.util.Vector;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FireSpreadRulesTest {
    @ParameterizedTest
    @CsvSource({"true, false, false", "true, true, true", "false, false, true", "false, true, true"})
    void spreadRespectsCoreOptionWithoutChangingTotalWarfare(boolean core, boolean option, boolean spread) {
        RulesManager previous = Game.rulesManager;
        try {
            TWGameManager manager = mock(TWGameManager.class);
            Game game = new Game();
            Board board = Board.createEmptyBoard(1, 1);
            Hex fire = new Hex(0, "woods:1;fire:1", null);
            fire.incrementFireTurn();
            board.setHex(0, 0, fire);
            game.setBoard(board);
            game.setRoundCount(2);
            game.addSmokeCloud(new SmokeCloud(List.of(new Coords(0, 0)), board.getBoardId(),
                  SmokeCloud.SMOKE_LIGHT, 2, 1));
            game.getOptions().getOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_START_FIRE).setValue(option);
            when(manager.getGame()).thenReturn(game);
            when(manager.getHexUpdateSet()).thenReturn(new HashSet<>());
            when(manager.getSmokeCloudList()).thenReturn(game.getSmokeCloudList());
            Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
            assertEquals(2, game.getRoundCount());
            assertEquals(1, game.getSmokeCloudList().getFirst().getRoundOfGeneration());

            FireProcessor processor = spy(new FireProcessor(manager));
            doNothing().when(processor).spreadFire(any(Board.class), anyInt(), anyInt(), any(), any());
            processor.doEndPhaseChanges(new Vector<>());

            verify(processor, times(spread ? 1 : 0)).spreadFire(any(Board.class), anyInt(), anyInt(), any(), any());
            verify(manager, times(spread ? 1 : 0)).addSmoke(any(), any(Board.class), anyBoolean());
            verify(processor, times(spread ? 1 : 0)).driftAddSmoke(any(), any(Board.class), any(), any());
        } finally {
            Game.rulesManager = previous;
        }
    }
}
