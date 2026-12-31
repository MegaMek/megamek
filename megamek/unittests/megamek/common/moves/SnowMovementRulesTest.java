/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version.
 */
package megamek.common.moves;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.GameBoardTestCase;
import megamek.common.Hex;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.board.Coords;
import megamek.common.enums.MoveStepType;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.ConvInfantry;
import megamek.common.units.Crew;
import megamek.common.units.EntityMovementMode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SnowMovementRulesTest extends GameBoardTestCase {
    static {
        initializeBoard("CORE_SNOW_MOVEMENT", """
              size 1 3
              hex 0101 0 "road:1;snow:2" ""
              hex 0102 0 "road:1;snow:2" ""
              hex 0103 0 "snow:2" ""
              end""");
    }

    private RulesManager previous;

    @BeforeEach
    void setUpRules() {
        previous = Game.rulesManager;
        Game.rulesManager = new CoreRulesManager();
        setBoard("CORE_SNOW_MOVEMENT");
    }

    @AfterEach
    void restoreRules() {
        Game.rulesManager = previous;
    }

    @Test
    void wheeledAssetsPaySnowCostOnAndOffRoad() {
        BattlefieldSupportAsset vehicle = new BattlefieldSupportAsset();
        MovePath path = getMovePathFor(vehicle, EntityMovementMode.WHEELED,
              MoveStepType.FORWARDS, MoveStepType.FORWARDS);
        assertEquals(2, path.getStep(0).getMp());
        assertEquals(4, path.getMpUsed());
    }

    @Test
    void footInfantryCanBeDeployedButCannotMoveWithoutSnowSpecialist() {
        ConvInfantry infantry = new ConvInfantry();
        MovePath blocked = getMovePathFor(infantry, EntityMovementMode.INF_LEG, MoveStepType.FORWARDS);
        assertFalse(infantry.isLocationProhibited(infantry.getPosition()));
        assertFalse(blocked.isMoveLegal());
        infantry.getCrew().getOptions().getOption(OptionsConstants.MISC_ENV_SPECIALIST)
              .setValue(Crew.ENVIRONMENT_SPECIALIST_SNOW);
        MovePath allowed = new MovePath(getGame(), infantry);
        allowed.addStep(MoveStepType.FORWARDS);
        assertTrue(allowed.isMoveLegal());
        Game.rulesManager = new TWRulesManager();
        infantry.getCrew().getOptions().getOption(OptionsConstants.MISC_ENV_SPECIALIST).setValue("");
        MovePath tw = new MovePath(getGame(), infantry);
        tw.addStep(MoveStepType.FORWARDS);
        assertTrue(tw.isMoveLegal());
    }

    @Test
    void snowDissipationUsesTheEndOfMovementRatherThanLaterDisplacement() {
        BipedMek mek = new BipedMek();
        getMovePathFor(mek);
        mek.setProne(true);
        mek.recordSnowAtMovementEnd();
        assertEquals(4, mek.getSnowHeatDissipation());
        Hex original = getGame().getBoard().getHex(0, 2);
        try {
            getGame().getBoard().setHex(0, 2, new Hex(0, "", null));
            mek.setPosition(new Coords(0, 2));
            assertEquals(4, mek.getSnowHeatDissipation());
            mek.recordSnowAtMovementEnd();
            assertEquals(0, mek.getSnowHeatDissipation());
        } finally {
            getGame().getBoard().setHex(0, 2, original);
        }
    }
}
