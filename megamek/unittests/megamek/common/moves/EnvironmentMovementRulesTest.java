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

import megamek.client.ui.SharedUtility;
import megamek.common.GameBoardTestCase;
import megamek.common.Messages;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.board.Coords;
import megamek.common.enums.MoveStepType;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.EquipmentTypeLookup;
import megamek.common.exceptions.LocationFullException;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.Fog;
import megamek.common.planetaryConditions.Light;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rolls.TargetRoll;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Tank;
import megamek.common.units.VTOL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Verifies movement point and path effects of gravity and light for each ruleset.
 */
class EnvironmentMovementRulesTest extends GameBoardTestCase {
    static {
        initializeBoard("ENVIRONMENT_MOVEMENT", """
              size 1 4
              hex 0101 0 "" ""
              hex 0102 0 "" ""
              hex 0103 0 "" ""
              hex 0104 0 "" ""
              end""");
    }

    private RulesManager previousRules;

    /** Saves the selected ruleset and prepares a clear board. */
    @BeforeEach
    void setUpRules() {
        previousRules = Game.rulesManager;
        setBoard("ENVIRONMENT_MOVEMENT");
    }

    /** Restores the selected ruleset. */
    @AfterEach
    void restoreRules() {
        Game.rulesManager = previousRules;
    }

    /**
     * Checks walking and jumping MP at low and high gravity for both rulesets.
     *
     * @param core whether to use Core rules
     * @param gravity the planetary gravity
     * @param expectedWalk the expected walking MP
     * @param expectedJump the expected jumping MP
     */
    @ParameterizedTest
    @CsvSource({"true, 0.5, 4, 4", "true, 2.0, 4, 4",
          "false, 0.5, 8, 8", "false, 2.0, 2, 2"})
    void gravityChangesMovementOnlyInTotalWarfare(boolean core, float gravity, int expectedWalk, int expectedJump) {
        Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
        getGame().getPlanetaryConditions().setGravity(gravity);
        BattleArmor unit = new BattleArmor();
        unit.setOriginalWalkMP(4);
        unit.setOriginalJumpMP(4);
        getMovePathFor(unit, EntityMovementMode.INF_LEG);
        assertEquals(expectedWalk, unit.getWalkMP());
        assertEquals(expectedJump, unit.getJumpMP());
    }

    /**
     * Checks gravity-free Mek walk and jump MP under both low and high gravity.
     *
     * @param gravity the planetary gravity
     *
     * @throws LocationFullException if a test jump jet cannot be installed
     */
    @ParameterizedTest
    @CsvSource({"0.5", "2.0"})
    void coreMekWalkAndJumpMpIgnoreGravity(float gravity) throws LocationFullException {
        Game.rulesManager = new CoreRulesManager();
        getGame().getPlanetaryConditions().setGravity(gravity);
        BipedMek mek = new BipedMek();
        mek.setOriginalWalkMP(4);
        for (int i = 0; i < 3; i++) {
            mek.addEquipment(EquipmentType.get(EquipmentTypeLookup.JUMP_JET), BipedMek.LOC_CENTER_TORSO);
        }
        getMovePathFor(mek, EntityMovementMode.BIPED);
        assertEquals(4, mek.getWalkMP());
        assertEquals(3, mek.getJumpMP());
    }

    /**
     * Checks both the ordinary and Nightwalker light costs in Core and Total Warfare.
     *
     * @param core whether to use Core rules
     * @param lightOption whether the Core light override is enabled
     * @param nightwalker whether the pilot has the Nightwalker ability
     * @param expected the expected MP for two hexes
     */
    @ParameterizedTest
    @CsvSource({"true, false, false, 2", "true, true, false, 6", "false, false, false, 6",
          "true, false, true, 2", "true, true, true, 3", "false, false, true, 3"})
    void lightMovementCostsFollowRulesAndOverride(boolean core, boolean lightOption, boolean nightwalker,
          int expected) {
        Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
        getGame().getOptions().getOption(OptionsConstants.RULES_CORE_LIGHT).setValue(lightOption);
        getGame().getPlanetaryConditions().setLight(Light.MOONLESS);
        BipedMek mek = new BipedMek();
        mek.setOriginalWalkMP(1);
        mek.getCrew().getOptions().getOption(OptionsConstants.PILOT_TM_NIGHTWALKER).setValue(nightwalker);
        MovePath path = getMovePathFor(mek, MoveStepType.FORWARDS, MoveStepType.FORWARDS);
        assertEquals(expected, path.getMpUsed());
    }

    /**
     * Checks fog movement costs independently of the Core light override.
     *
     * @param core whether to use Core rules
     * @param override whether to use the standard light rules
     * @param fog the fog condition
     * @param expected the movement cost
     */
    @ParameterizedTest
    @CsvSource({"true, false, FOG_LIGHT, 1", "true, true, FOG_LIGHT, 1",
          "true, false, FOG_HEAVY, 1", "true, true, FOG_HEAVY, 1",
          "false, false, FOG_LIGHT, 2", "false, false, FOG_HEAVY, 3"})
    void fogMovementCostsFollowRuleset(boolean core, boolean override, Fog fog, int expected) {
        Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
        getGame().getOptions().getOption(OptionsConstants.RULES_CORE_LIGHT).setValue(override);
        getGame().getPlanetaryConditions().setFog(fog);
        MovePath path = getMovePathFor(new BipedMek(), MoveStepType.FORWARDS);
        assertEquals(expected, path.getMpUsed());
    }

    /** The existing no-night-penalty option still applies with the Core light override. */
    @Test
    void noNightMovementPenaltyOptionStillApplies() {
        Game.rulesManager = new CoreRulesManager();
        getGame().getOptions().getOption(OptionsConstants.RULES_CORE_LIGHT).setValue(true);
        getGame().getOptions().getOption(OptionsConstants.ADVANCED_GROUND_MOVEMENT_NO_NIGHT_MOVE_PEN).setValue(true);
        getGame().getPlanetaryConditions().setLight(Light.MOONLESS);
        MovePath path = getMovePathFor(new BipedMek(), MoveStepType.FORWARDS);
        assertEquals(1, path.getMpUsed());
    }

    /**
     * Reckless movement must follow both the light override and the ruleset's fog effects.
     *
     * @param core whether to use Core rules
     * @param override whether to use the standard light rules
     * @param light the light condition
     * @param fog the fog condition
     * @param expected whether a reckless-movement check applies
     */
    @ParameterizedTest
    @CsvSource({"true, false, MOONLESS, FOG_NONE, false",
          "true, true, MOONLESS, FOG_NONE, true",
          "false, false, MOONLESS, FOG_NONE, true",
          "true, false, DAY, FOG_HEAVY, false",
          "true, true, DAY, FOG_HEAVY, false",
          "false, false, DAY, FOG_HEAVY, true",
          "true, false, MOONLESS, FOG_HEAVY, false",
          "true, true, MOONLESS, FOG_HEAVY, true"})
    void recklessMovementFollowsLightAndFogRules(boolean core, boolean override, Light light, Fog fog,
          boolean expected) {
        Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
        getGame().getOptions().getOption(OptionsConstants.RULES_CORE_LIGHT).setValue(override);
        getGame().getPlanetaryConditions().setLight(light);
        getGame().getPlanetaryConditions().setFog(fog);
        BipedMek mek = new BipedMek();
        MovePath path = getMovePathFor(mek);
        path.setCareful(false);
        path.addStep(MoveStepType.FORWARDS);
        MoveStep step = path.getLastStep();
        Coords start = mek.getPosition();
        Coords destination = step.getPosition();
        var roll = mek.checkRecklessMove(step, EntityMovementType.MOVE_WALK,
              getGame().getBoard().getHex(destination), start, destination, getGame().getBoard().getHex(start));

        assertEquals(expected, getGame().getPlanetaryConditions().isRecklessConditions(getGame()));
        assertEquals(expected, roll.getValue() != TargetRoll.CHECK_FALSE);
    }

    /**
     * Checks each affected vehicle mode at and below the Core Wind threshold, and under Total Warfare.
     *
     * @param core whether to use Core rules
     * @param mode the vehicle movement mode
     * @param wind the wind strength
     * @param expected the cost for two entered hexes
     */
    @ParameterizedTest
    @CsvSource({"true, HOVER, CALM, 2", "true, HOVER, LIGHT_GALE, 2",
          "true, HOVER, MOD_GALE, 4", "true, HOVER, STRONG_GALE, 4",
          "true, WIGE, LIGHT_GALE, 2", "true, WIGE, MOD_GALE, 4",
          "true, VTOL, LIGHT_GALE, 2", "true, VTOL, MOD_GALE, 4",
          "true, TRACKED, MOD_GALE, 2", "false, HOVER, MOD_GALE, 2",
          "false, WIGE, MOD_GALE, 2", "false, VTOL, MOD_GALE, 2"})
    void windCostsPerVehicleHex(boolean core, EntityMovementMode mode, Wind wind, int expected) {
        Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
        getGame().getPlanetaryConditions().setWind(wind);
        Tank vehicle = (mode == EntityMovementMode.VTOL) ? new VTOL() : new Tank();
        int elevation = (mode == EntityMovementMode.WIGE || mode == EntityMovementMode.VTOL) ? 1 : 0;
        MovePath path = getMovePathFor(vehicle, elevation, mode, MoveStepType.FORWARDS, MoveStepType.FORWARDS);
        assertEquals(expected, path.getMpUsed());
    }

    /** Wind's per-hex cost does not apply to a turn within the same hex. */
    @Test
    void windDoesNotChargeForTurningInPlace() {
        Game.rulesManager = new CoreRulesManager();
        getGame().getPlanetaryConditions().setWind(Wind.MOD_GALE);
        MovePath path = getMovePathFor(new Tank(), EntityMovementMode.HOVER, MoveStepType.TURN_LEFT);
        assertEquals(1, path.getMpUsed());
    }

    /** Vehicle Assets use the same per-hex wind cost as full-scale vehicles. */
    @Test
    void coreWindAppliesToHoverVehicleAsset() {
        Game.rulesManager = new CoreRulesManager();
        getGame().getPlanetaryConditions().setWind(Wind.MOD_GALE);
        BattlefieldSupportAsset vehicle = new BattlefieldSupportAsset();
        MovePath path = getMovePathFor(vehicle, EntityMovementMode.HOVER, MoveStepType.FORWARDS);
        assertEquals(2, path.getMpUsed());
    }

    /** A jumping WiGE vehicle pays the wind cost once for each entered hex. */
    @Test
    void coreWindAppliesToJumpingWigeVehicle() {
        Game.rulesManager = new CoreRulesManager();
        getGame().getPlanetaryConditions().setWind(Wind.MOD_GALE);
        MovePath path = getMovePathFor(new Tank(), 1, EntityMovementMode.WIGE,
              MoveStepType.START_JUMP, MoveStepType.FORWARDS);
        assertEquals(2, path.getMpUsed());
    }

    /**
     * Core jumping still warns about its separate gravity landing check.
     *
     * @throws LocationFullException if the test jump jet cannot be installed
     */
    @Test
    void coreGravityJumpStillHasLandingWarning() throws LocationFullException {
        Game.rulesManager = new CoreRulesManager();
        getGame().getPlanetaryConditions().setGravity(0.5f);
        BipedMek mek = new BipedMek();
        mek.addEquipment(EquipmentType.get(EquipmentTypeLookup.JUMP_JET), BipedMek.LOC_CENTER_TORSO);
        MovePath path = getMovePathFor(mek, EntityMovementMode.BIPED,
              MoveStepType.START_JUMP, MoveStepType.FORWARDS);
        assertTrue(path.getLastStep().isDanger());
        assertTrue(SharedUtility.getPSRList(path).stream()
              .anyMatch(roll -> roll.getDesc().contains(Messages.getString("PilotingRoll.nonstandardGravityJump"))));
        assertFalse(SharedUtility.getPSRList(path).stream()
              .anyMatch(roll -> roll.getDesc().contains("moved too fast")));
    }

    /**
     * Wind creates a Core landing check and path warning, but does not add one in Total Warfare.
     *
     * @param core whether to use Core rules
     * @param wind the wind strength
     * @param expected whether the landing check applies
     */
    @ParameterizedTest
    @CsvSource({"true, CALM, false", "true, LIGHT_GALE, false", "true, MOD_GALE, true",
          "true, STORM, true", "false, MOD_GALE, false"})
    void windJumpHasRulesetSpecificLandingWarning(boolean core, Wind wind, boolean expected)
          throws LocationFullException {
        Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
        getGame().getPlanetaryConditions().setWind(wind);
        BipedMek mek = new BipedMek();
        mek.addEquipment(EquipmentType.get(EquipmentTypeLookup.JUMP_JET), BipedMek.LOC_CENTER_TORSO);
        MovePath path = getMovePathFor(mek, EntityMovementMode.BIPED,
              MoveStepType.START_JUMP, MoveStepType.FORWARDS);
        assertEquals(expected, path.getLastStep().isDanger());
        assertEquals(expected, SharedUtility.getPSRList(path).stream()
              .anyMatch(roll -> roll.getDesc().contains(Messages.getString("PilotingRoll.windJump"))));
        if (expected) {
            var roll = mek.checkLandingInWind(EntityMovementType.MOVE_JUMP);
            assertEquals(mek.getBasePilotingRoll(EntityMovementType.MOVE_JUMP).getValue(), roll.getValue());
            assertEquals(1, roll.getAdditionalFallLevels());
        }
    }
}
