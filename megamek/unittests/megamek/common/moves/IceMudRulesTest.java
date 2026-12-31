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
package megamek.common.moves;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import megamek.client.ui.SharedUtility;
import megamek.common.GameBoardTestCase;
import megamek.common.Hex;
import megamek.common.Messages;
import megamek.common.battlefieldSupport.BFSSpecial;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.enums.MoveStepType;
import megamek.common.game.Game;
import megamek.common.rolls.PilotingRollData;
import megamek.common.rolls.TargetRoll;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Tank;
import megamek.common.units.Terrain;
import megamek.common.units.Terrains;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Covers Core and Total Warfare ice and mud behavior. */
class IceMudRulesTest extends GameBoardTestCase {
    static {
        initializeBoard("ICE_MUD", """
              size 1 4
              hex 0101 0 "mud:1" ""
              hex 0102 0 "ice:1;water:2" ""
              hex 0103 0 "mud:1" ""
              hex 0104 0 "" ""
              end""");
    }

    private RulesManager originalRules;

    /** Saves the selected ruleset and prepares a board. */
    @BeforeEach
    void setUpRules() {
        originalRules = Game.rulesManager;
        setBoard("ICE_MUD");
    }

    /** Restores the selected ruleset. */
    @AfterEach
    void restoreRules() {
        Game.rulesManager = originalRules;
    }

    /** Mek movement has no mud or ice surcharge under Core. */
    @Test
    void coreMekCrossesIceAndMudWithoutExtraMovementCost() {
        Game.rulesManager = new CoreRulesManager();
        BipedMek mek = new BipedMek();
        MovePath path = getMovePathFor(mek, MoveStepType.FORWARDS, MoveStepType.FORWARDS);
        assertEquals(2, path.getMpUsed());
        assertFalse(path.getStep(0).isDanger());
        assertTrue(SharedUtility.getPSRList(path).isEmpty());
    }

    /** Wheeled vehicle assets pay for ice unless they have the Snow Special. */
    @Test
    void wheeledAssetSnowSpecialRemovesIceCost() {
        Game.rulesManager = new CoreRulesManager();
        BattlefieldSupportAsset asset = new BattlefieldSupportAsset();
        asset.setMovementMode(EntityMovementMode.WHEELED);
        Terrain ice = new Terrain(Terrains.ICE, 1);
        assertEquals(1, ice.movementCost(asset));
        asset.setSpecials(List.of(BFSSpecial.of("Snow")));
        assertEquals(0, ice.movementCost(asset));
        asset.setMovementMode(EntityMovementMode.TRACKED);
        asset.setSpecials(List.of());
        assertEquals(0, ice.movementCost(asset));
    }

    /** Core ice still affects a wheeled asset following a road. */
    @Test
    void coreIceCostAppliesOnRoad() {
        Game.rulesManager = new CoreRulesManager();
        getGame().getBoard().setHex(0, 0, new Hex(0, "road:1", null));
        getGame().getBoard().setHex(0, 1, new Hex(0, "road:1;ice:1", null));
        BattlefieldSupportAsset asset = new BattlefieldSupportAsset();
        MovePath path = getMovePathFor(asset, EntityMovementMode.WHEELED, MoveStepType.FORWARDS);
        assertEquals(2, path.getMpUsed());
    }

    /** Mud and ice give different piloting and movement modifiers under the two rulesets. */
    @Test
    void terrainModifiersFollowRuleset() {
        BipedMek mek = new BipedMek();
        mek.setMovementMode(EntityMovementMode.BIPED);
        Terrain mud = new Terrain(Terrains.MUD, 1);
        Terrain ice = new Terrain(Terrains.ICE, 1);
        Game.rulesManager = new CoreRulesManager();
        PilotingRollData coreRoll = new PilotingRollData(1, 4, "base");
        mud.applyPilotingModifier(mek, coreRoll, false);
        ice.applyPilotingModifier(mek, coreRoll, false);
        assertEquals(5, coreRoll.getValue());
        assertEquals(0, mud.movementCost(mek));
        assertFalse(Game.rulesManager.getRulesTerrain().iceCanBeDestroyed());

        Game.rulesManager = new TWRulesManager();
        PilotingRollData twRoll = new PilotingRollData(1, 4, "base");
        mud.applyPilotingModifier(mek, twRoll, false);
        ice.applyPilotingModifier(mek, twRoll, false);
        assertEquals(9, twRoll.getValue());
        assertEquals(1, mud.movementCost(mek));
        assertTrue(Game.rulesManager.getRulesTerrain().iceCanBeDestroyed());
    }

    /** Turning while running in mud requires a -1 check only for Core Meks. */
    @Test
    void runningMudTurnRequiresCoreMekCheck() {
        Game.rulesManager = new CoreRulesManager();
        BipedMek mek = new BipedMek();
        getMovePathFor(mek);
        MoveStep turn = mock(MoveStep.class);
        when(turn.getFacing()).thenReturn(1);
        when(turn.getPosition()).thenReturn(mek.getPosition());
        when(turn.getBoardId()).thenReturn(mek.getBoardId());
        Hex mud = new Hex(0, "mud:1", null);
        PilotingRollData roll = mek.checkMudTurn(turn, null, 0, EntityMovementType.MOVE_RUN, mud);
        assertEquals(mek.getBasePilotingRoll(EntityMovementType.MOVE_RUN).getValue() - 1, roll.getValue());
        assertEquals(TargetRoll.CHECK_FALSE,
              mek.checkMudTurn(turn, null, 0, EntityMovementType.MOVE_WALK, mud).getValue());
        assertFalse(Game.rulesManager.getRulesTerrain().requiresMudTurnCheck(new Tank(), mud,
              EntityMovementType.MOVE_RUN));
        Game.rulesManager = new TWRulesManager();
        assertEquals(TargetRoll.CHECK_FALSE,
              mek.checkMudTurn(turn, null, 0, EntityMovementType.MOVE_RUN, mud).getValue());
    }

    /** A real running path highlights and previews the mud-turn check. */
    @Test
    void runningMudTurnIsMarkedAndPreviewed() {
        Game.rulesManager = new CoreRulesManager();
        BipedMek mek = new BipedMek();
        mek.setOriginalWalkMP(2);
        MovePath path = getMovePathFor(mek, MoveStepType.FORWARDS, MoveStepType.FORWARDS, MoveStepType.TURN_LEFT);
        assertEquals(EntityMovementType.MOVE_RUN, path.getLastStep().getMovementType(true));
        assertTrue(path.getLastStep().isDanger());
        assertTrue(SharedUtility.getPSRList(path).stream()
              .anyMatch(roll -> roll.getDesc().contains(Messages.getString("PilotingRoll.runningTurnInMud"))));
    }

    /** The ice modifier is applied only once to a Core Mek's piloting roll. */
    @Test
    void coreIceModifierIsNotDuplicated() {
        Game.rulesManager = new CoreRulesManager();
        BipedMek mek = new BipedMek();
        Hex ice = new Hex(0, "ice:1;water:2", null);
        PilotingRollData roll = new PilotingRollData(1, 4, "base");
        mek.addIcePilotingModifierIfNeeded(roll, ice, 0);
        mek.addIcePilotingModifierIfNeeded(roll, ice, 0);
        assertEquals(5, roll.getValue());
        PilotingRollData underwater = new PilotingRollData(1, 4, "base");
        mek.addIcePilotingModifierIfNeeded(underwater, ice, -1);
        assertEquals(4, underwater.getValue());
    }

    /** Units can move beneath Core ice but cannot cross it without an opening. */
    @Test
    void coreIceSeparatesTheSurfaceFromTheWaterBelow() {
        Hex ice = new Hex(0, "ice:1;water:2", null);
        Hex openWater = new Hex(0, "water:2", null);
        Game.rulesManager = new CoreRulesManager();
        assertTrue(Game.rulesManager.getRulesTerrain().canCrossIceSurface(ice, ice, -1, -2));
        assertFalse(Game.rulesManager.getRulesTerrain().canCrossIceSurface(ice, ice, -1, 0));
        assertFalse(Game.rulesManager.getRulesTerrain().canCrossIceSurface(ice, ice, 0, -1));
        assertTrue(Game.rulesManager.getRulesTerrain().canCrossIceSurface(ice, openWater, -1, 0));
        Game.rulesManager = new TWRulesManager();
        assertTrue(Game.rulesManager.getRulesTerrain().canCrossIceSurface(ice, ice, -1, 0));
    }
}
