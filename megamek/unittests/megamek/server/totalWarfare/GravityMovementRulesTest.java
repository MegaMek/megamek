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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.moves.MoveStep;
import megamek.common.rolls.PilotingRollData;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.EntityMovementType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Checks server-side gravity movement roll selection. */
class GravityMovementRulesTest {
    private RulesManager previousRules;

    /** Saves the selected ruleset. */
    @BeforeEach
    void saveRules() {
        previousRules = Game.rulesManager;
    }

    /** Restores the selected ruleset. */
    @AfterEach
    void restoreRules() {
        Game.rulesManager = previousRules;
    }

    /**
     * Checks ground and jump overspeed rolls in the two rulesets.
     *
     * @param core whether to use Core rules
     * @param movement the movement type
     * @param expected whether an extreme-gravity roll is added
     */
    @ParameterizedTest
    @CsvSource({"true, MOVE_RUN, false", "true, MOVE_JUMP, false",
          "false, MOVE_RUN, true", "false, MOVE_JUMP, true"})
    void overspeedChecksFollowRuleset(boolean core, EntityMovementType movement, boolean expected) {
        TWGameManager manager = new TWGameManager();
        Game game = new Game();
        game.getPlanetaryConditions().setGravity(0.5f);
        manager.setGame(game);
        Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
        BipedMek mek = mock(BipedMek.class);
        MoveStep step = mock(MoveStep.class);
        when(step.getMpUsed()).thenReturn(6);
        when(mek.checkMovedTooFast(step, movement)).thenReturn(new PilotingRollData(1, 0, "overspeed"));
        manager.checkExtremeGravityMovement(mek, step, movement, new Coords(0, 0), 4);
        assertEquals(expected, game.getExtremeGravityPSRs().hasMoreElements());
    }
}
