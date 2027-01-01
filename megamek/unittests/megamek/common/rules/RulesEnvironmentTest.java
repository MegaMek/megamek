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
 */
package megamek.common.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import megamek.common.ToHitData;
import megamek.common.actions.compute.ComputeEnvironmentalToHitMods;
import megamek.common.battlefieldSupport.BFSAssetType;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.board.Coords;
import megamek.common.equipment.WeaponType;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.BlowingSand;
import megamek.common.planetaryConditions.Fog;
import megamek.common.planetaryConditions.Light;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.planetaryConditions.Weather;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rolls.PilotingRollData;
import megamek.common.rolls.TargetRoll;
import megamek.common.rules.core.CoreRulesEnvironment;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesEnvironment;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Mek;
import megamek.common.units.Tank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Simple construct-and-inherit checks for environment rule implementations. Kept concise but adopting the
 * documented test layout used elsewhere: descriptive DisplayNames and clear messages for assertions.
 */
@DisplayName("RulesEnvironment rules variants")
class RulesEnvironmentTest {

    @Test
    @DisplayName("core and total warfare environment rule instances are constructible")
    void coreAndTotalWarfareEnvironmentRulesAreConstructible() {
        CoreRulesEnvironment core = new CoreRulesEnvironment();
        TWRulesEnvironment totalWarfare = new TWRulesEnvironment();

        assertNotNull(core, "Core rules implementation should be constructible.");
        assertNotNull(totalWarfare, "Total warfare rules implementation should be constructible.");
        assertInstanceOf(RulesEnvironment.class, core, "Core rules should extend the base rules type.");
        assertInstanceOf(RulesEnvironment.class, totalWarfare, "Total warfare rules should extend the base rules type.");
    }

    @Test
    void standardLightRulesRequireCoreOverrideButRemainStandardInTotalWarfare() {
        RulesEnvironment core = new CoreRulesEnvironment();
        RulesEnvironment tw = new TWRulesEnvironment();
        assertFalse(core.usesStandardLightRules(false));
        assertTrue(core.usesStandardLightRules(true));
        assertTrue(tw.usesStandardLightRules(false));
        assertTrue(tw.usesStandardLightRules(true));
    }

    @ParameterizedTest
    @CsvSource({
          "-72, 3", "-71, 3", "-70, 2", "-51, 2", "-50, 1", "-30, 1", "-29, 0"
    })
    void coreExtremeColdLevels(int temperature, int expectedLevel) {
        assertEquals(expectedLevel, new CoreRulesEnvironment().extremeColdLevel(temperature));
    }

    @ParameterizedTest
    @CsvSource({
          "34, 0", "35, 1", "50, 1", "51, 2", "64, 2", "65, 3", "66, 3"
    })
    void coreExtremeHeatLevels(int temperature, int expectedLevel) {
        assertEquals(expectedLevel, new CoreRulesEnvironment().extremeHeatLevel(temperature));
    }

    @Test
    void temperatureHeatAndAvoidNumbersDependOnRulesetAndUnit() {
        Mek mek = mock(Mek.class);
        Entity asset = mock(Entity.class);
        PlanetaryConditions conditions = new PlanetaryConditions();
        RulesEnvironment core = new CoreRulesEnvironment();
        RulesEnvironment tw = new TWRulesEnvironment();
        conditions.setTemperature(65);
        assertEquals(6, core.temperatureHeatChange(mek, conditions));
        assertEquals(3, core.temperatureAvoidModifier(mek, conditions));
        assertEquals(0, core.temperatureHeatChange(asset, conditions));
        assertEquals(2, tw.temperatureHeatChange(mek, conditions));
        assertEquals(0, tw.temperatureAvoidModifier(mek, conditions));
        conditions.setTemperature(-51);
        assertEquals(-4, core.temperatureHeatChange(mek, conditions));
        assertEquals(-2, core.temperatureAvoidModifier(mek, conditions));
        assertEquals(-3, tw.temperatureHeatChange(mek, conditions));
        when(mek.isSpaceborne()).thenReturn(true);
        assertEquals(0, core.temperatureHeatChange(mek, conditions));
        assertEquals(0, tw.temperatureHeatChange(mek, conditions));
    }

    @Test
    void coreLifeSupportUsesColdProtectionAndAddsExtremeHeatDamage() {
        CoreRulesEnvironment core = new CoreRulesEnvironment();
        PlanetaryConditions conditions = new PlanetaryConditions();
        conditions.setTemperature(-71);
        assertEquals(3, core.lifeSupportDamage(0, 4, false, conditions));
        assertEquals(2, core.lifeSupportDamage(0, 5, false, conditions));
        assertEquals(1, core.lifeSupportDamage(1, 11, false, conditions));
        assertEquals(0, core.lifeSupportDamage(2, 21, false, conditions));
        assertEquals(2, core.lifeSupportDamage(2, 21, true, conditions));
        conditions.setTemperature(65);
        assertEquals(0, core.lifeSupportDamage(0, 9, false, conditions));
        assertEquals(4, core.lifeSupportDamage(1, 10, false, conditions));
        assertEquals(5, core.lifeSupportDamage(2, 20, true, conditions));
    }

    @Test
    void coreSnowfallDoesNotAutomaticallyRequireExtremeCold() {
        assertEquals(0, new CoreRulesEnvironment().temperatureForWeather(Weather.HEAVY_SNOW, 0));
        assertEquals(-50, new TWRulesEnvironment().temperatureForWeather(Weather.HEAVY_SNOW, 0));
    }

    @Test
    void coreLightOverrideControlsVisualRangeWithoutChangingTotalWarfare() {
        RulesManager previous = Game.rulesManager;
        try {
            Game game = new Game();
            Mek mek = mock(Mek.class);
            when(mek.getGame()).thenReturn(game);
            PlanetaryConditions conditions = game.getPlanetaryConditions();
            conditions.setLight(Light.MOONLESS);
            Game.rulesManager = new CoreRulesManager();
            assertEquals(60, conditions.getVisualRange(mek, false));
            game.getOptions().getOption(OptionsConstants.RULES_CORE_LIGHT).setValue(true);
            assertEquals(5, conditions.getVisualRange(mek, false));
            game.getOptions().getOption(OptionsConstants.RULES_CORE_LIGHT).setValue(false);
            Game.rulesManager = new TWRulesManager();
            assertEquals(5, conditions.getVisualRange(mek, false));
        } finally {
            Game.rulesManager = previous;
        }
    }

    /**
     * Checks that Core fog does not limit visibility, while Total Warfare retains its existing ranges.
     *
     * @param fog the fog condition
     * @param totalWarfareRange the standard fog visibility range
     */
    @ParameterizedTest
    @CsvSource({"FOG_LIGHT, 30", "FOG_HEAVY, 5"})
    void fogVisibilityDependsOnRuleset(Fog fog, int totalWarfareRange) {
        RulesManager previous = Game.rulesManager;
        try {
            Game game = new Game();
            Mek mek = mock(Mek.class);
            when(mek.getGame()).thenReturn(game);
            game.getPlanetaryConditions().setFog(fog);
            Game.rulesManager = new CoreRulesManager();
            assertEquals(60, game.getPlanetaryConditions().getVisualRange(mek, false));
            assertFalse(game.getPlanetaryConditions().isRecklessConditions(game));
            Game.rulesManager = new TWRulesManager();
            assertEquals(totalWarfareRange, game.getPlanetaryConditions().getVisualRange(mek, false));
            assertTrue(game.getPlanetaryConditions().isRecklessConditions(game));
        } finally {
            Game.rulesManager = previous;
        }
    }

    /**
     * Checks fog's ranged modifier.
     *
     * @param fog the fog condition
     * @param core whether to use Core rules
     * @param energy whether the attack is an energy weapon
     * @param expected the expected ranged modifier
     */
    @ParameterizedTest
    @CsvSource({"FOG_LIGHT, true, false, 1", "FOG_LIGHT, true, true, 1",
          "FOG_HEAVY, true, false, 1", "FOG_HEAVY, true, true, 1",
          "FOG_LIGHT, false, false, 0", "FOG_LIGHT, false, true, 0",
          "FOG_HEAVY, false, false, 0", "FOG_HEAVY, false, true, 1"})
    void fogRangedModifierDependsOnRuleset(Fog fog, boolean core, boolean energy, int expected) {
        RulesManager previous = Game.rulesManager;
        try {
            Game game = new Game();
            Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
            game.getPlanetaryConditions().setFog(fog);
            Mek attacker = mock(Mek.class);
            Entity target = mock(Entity.class);
            WeaponType weapon = mock(WeaponType.class);
            when(weapon.hasFlag(WeaponType.F_ENERGY)).thenReturn(energy);
            ToHitData result = ComputeEnvironmentalToHitMods.compileEnvironmentalToHitMods(game, attacker, target,
                  weapon, null, new ToHitData(0, "base"), true);
            assertEquals(expected, result.getValue());
        } finally {
            Game.rulesManager = previous;
        }
    }

    /** A working, unjammed Mek probe ignores the fog modifier only within its range. */
    @Test
    void fogLowVisibilityRespectsProbeRangeAndEcm() {
        RulesEnvironment core = new CoreRulesEnvironment();
        PlanetaryConditions conditions = new PlanetaryConditions();
        conditions.setFog(Fog.FOG_HEAVY);
        Mek attacker = mock(Mek.class);
        Entity target = mock(Entity.class);
        when(attacker.getPosition()).thenReturn(new Coords(0, 0));
        when(target.getPosition()).thenReturn(new Coords(0, 3));
        when(attacker.hasBAP()).thenReturn(true);
        when(attacker.getBAPRange()).thenReturn(4);
        assertEquals(0, core.lowVisibilityModifier(conditions, attacker, target));
        when(attacker.getBAPRange()).thenReturn(2);
        assertEquals(1, core.lowVisibilityModifier(conditions, attacker, target));
        when(attacker.getBAPRange()).thenReturn(4);
        when(attacker.hasBAP()).thenReturn(false);
        assertEquals(1, core.lowVisibilityModifier(conditions, attacker, target));
    }

    /**
     * Sandstorms use one Core low-visibility modifier instead of the standard energy-weapon sand penalty.
     *
     * @param core whether to use Core rules
     * @param energy whether the attack uses an energy weapon
     * @param fog whether fog is also present
     * @param expected the ranged attack modifier
     */
    @ParameterizedTest
    @CsvSource({"true, false, false, 1", "true, true, false, 1", "true, true, true, 1",
          "false, false, false, 0", "false, true, false, 1", "false, true, true, 2"})
    void sandstormRangedModifiersFollowRuleset(boolean core, boolean energy, boolean fog, int expected) {
        RulesManager previous = Game.rulesManager;
        try {
            Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
            Game game = new Game();
            PlanetaryConditions conditions = game.getPlanetaryConditions();
            conditions.setBlowingSand(BlowingSand.BLOWING_SAND);
            conditions.setWind(Wind.MOD_GALE);
            if (fog) {
                conditions.setFog(Fog.FOG_HEAVY);
            }
            Mek attacker = mock(Mek.class);
            WeaponType weapon = mock(WeaponType.class);
            when(weapon.hasFlag(WeaponType.F_ENERGY)).thenReturn(energy);
            ToHitData result = ComputeEnvironmentalToHitMods.compileEnvironmentalToHitMods(game, attacker,
                  mock(Entity.class), weapon, null, new ToHitData(0, "base"), true);
            assertEquals(expected, result.getValue());
        } finally {
            Game.rulesManager = previous;
        }
    }

    /** Core sand uses the existing low-visibility probe and spaceborne exclusions. */
    @Test
    void sandstormLowVisibilityUsesProbeAndSpaceborneExclusions() {
        RulesEnvironment core = new CoreRulesEnvironment();
        PlanetaryConditions conditions = new PlanetaryConditions();
        conditions.setBlowingSand(BlowingSand.BLOWING_SAND);
        Mek attacker = mock(Mek.class);
        Entity target = mock(Entity.class);
        when(attacker.getPosition()).thenReturn(new Coords(0, 0));
        when(target.getPosition()).thenReturn(new Coords(0, 3));
        when(attacker.hasBAP()).thenReturn(true);
        when(attacker.getBAPRange()).thenReturn(4);
        assertEquals(0, core.lowVisibilityModifier(conditions, attacker, target));
        when(attacker.getBAPRange()).thenReturn(2);
        assertEquals(1, core.lowVisibilityModifier(conditions, attacker, target));
        when(attacker.isSpaceborne()).thenReturn(true);
        assertEquals(0, core.lowVisibilityModifier(conditions, attacker, target));
    }

    /** Core sand does not reduce visual range; Total Warfare retains its standard range limit. */
    @Test
    void sandstormVisibilityDependsOnRuleset() {
        RulesManager previous = Game.rulesManager;
        try {
            Game game = new Game();
            PlanetaryConditions conditions = game.getPlanetaryConditions();
            conditions.setBlowingSand(BlowingSand.BLOWING_SAND);
            conditions.setWind(Wind.MOD_GALE);
            Mek mek = mock(Mek.class);
            when(mek.getGame()).thenReturn(game);
            Game.rulesManager = new CoreRulesManager();
            assertEquals(60, conditions.getVisualRange(mek, false));
            Game.rulesManager = new TWRulesManager();
            assertEquals(10, conditions.getVisualRange(mek, false));
        } finally {
            Game.rulesManager = previous;
        }
    }

    /** A selected Core sandstorm applies its Wind movement cost even before wind is normalized. */
    @Test
    void coreSandstormTriggersWindMovementCost() {
        PlanetaryConditions conditions = new PlanetaryConditions();
        conditions.setBlowingSand(BlowingSand.BLOWING_SAND);
        conditions.setWind(Wind.CALM);
        assertEquals(1, new CoreRulesEnvironment().windMovementCost(conditions, new Tank(), EntityMovementMode.HOVER));
        assertEquals(0, new TWRulesEnvironment().windMovementCost(conditions, new Tank(), EntityMovementMode.HOVER));
    }

    /** A sandstorm applies the Core Wind piloting modifier to Meks outside buildings. */
    @Test
    void coreSandstormAppliesWindPilotingModifier() {
        PlanetaryConditions conditions = new PlanetaryConditions();
        conditions.setBlowingSand(BlowingSand.BLOWING_SAND);
        Mek mek = mock(Mek.class);
        assertEquals(1, new CoreRulesEnvironment().windPilotingModifier(conditions, mek));
        when(mek.isInBuilding()).thenReturn(true);
        assertEquals(0, new CoreRulesEnvironment().windPilotingModifier(conditions, mek));
        assertEquals(0, new CoreRulesEnvironment().windPilotingModifier(conditions, new Tank()));
        conditions.setBlowingSand(BlowingSand.BLOWING_SAND_NONE);
        when(mek.isInBuilding()).thenReturn(false);
        assertEquals(0, new CoreRulesEnvironment().windPilotingModifier(conditions, mek));
    }

    /** Core Wind adds no separate missile penalty on top of sandstorm low visibility. */
    @Test
    void coreSandstormDoesNotAddStandardWindMissilePenalty() {
        RulesManager previous = Game.rulesManager;
        try {
            Game game = new Game();
            game.getPlanetaryConditions().setBlowingSand(BlowingSand.BLOWING_SAND);
            game.getPlanetaryConditions().setWind(Wind.MOD_GALE);
            WeaponType missile = mock(WeaponType.class);
            when(missile.hasFlag(WeaponType.F_MISSILE)).thenReturn(true);
            Mek attacker = mock(Mek.class);
            Entity target = mock(Entity.class);
            Game.rulesManager = new CoreRulesManager();
            assertEquals(1, ComputeEnvironmentalToHitMods.compileEnvironmentalToHitMods(game, attacker, target,
                  missile, null, new ToHitData(0, "base"), true).getValue());
            Game.rulesManager = new TWRulesManager();
            assertEquals(1, ComputeEnvironmentalToHitMods.compileEnvironmentalToHitMods(game, attacker, target,
                  missile, null, new ToHitData(0, "base"), true).getValue());
        } finally {
            Game.rulesManager = previous;
        }
    }

    /** Core Wind applies to vehicles and vehicle Assets, not other units with similar movement modes. */
    @Test
    void coreWindCostRequiresVehicleAndAffectedMode() {
        RulesEnvironment core = new CoreRulesEnvironment();
        RulesEnvironment tw = new TWRulesEnvironment();
        PlanetaryConditions conditions = new PlanetaryConditions();
        conditions.setWind(Wind.MOD_GALE);
        BattlefieldSupportAsset asset = new BattlefieldSupportAsset();
        assertEquals(1, core.windMovementCost(conditions, asset, EntityMovementMode.HOVER));
        asset.setAssetType(BFSAssetType.CONV_INFANTRY);
        assertEquals(0, core.windMovementCost(conditions, asset, EntityMovementMode.VTOL));
        assertEquals(0, core.windMovementCost(conditions, mock(Mek.class), EntityMovementMode.WIGE));
        assertEquals(0, core.windMovementCost(conditions, new Tank(), EntityMovementMode.TRACKED));
        assertEquals(0, tw.windMovementCost(conditions, new Tank(), EntityMovementMode.HOVER));
    }

    /**
     * Checks decimal half-boundaries and the minimum positive Core gravity.
     */
    @ParameterizedTest
    @CsvSource({"0.01, 0.1", "0.94, 0.9", "0.95, 1.0", "1.04, 1.0", "1.05, 1.1", "1.14, 1.1",
          "1.15, 1.2", "0.0, 0.0"})
    void coreGravityRoundsToTenths(float gravity, float expected) {
        assertEquals(expected, new CoreRulesEnvironment().groundGravity(gravity));
    }

    /**
     * Checks fall and collapse damage against Total Warfare and unsupported units.
     */
    @Test
    void gravityDamageUsesRulesetAndUnit() {
        RulesEnvironment core = new CoreRulesEnvironment();
        RulesEnvironment tw = new TWRulesEnvironment();
        Mek mek = mock(Mek.class);
        Entity other = mock(Entity.class);
        assertEquals(6, core.gravityFallDamage(mek, 5, 1.05f));
        assertEquals(5, tw.gravityFallDamage(mek, 5, 1.05f));
        assertEquals(6, core.gravityCollapseDamage(mek, 5, 1.05f));
        assertEquals(5, tw.gravityCollapseDamage(mek, 5, 1.05f));
        assertEquals(5, core.gravityCollapseDamage(other, 5, 1.05f));
        when(mek.isSpaceborne()).thenReturn(true);
        assertEquals(5, core.gravityFallDamage(mek, 5, 1.05f));
        assertEquals(5, core.gravityCollapseDamage(mek, 5, 1.05f));
    }

    /**
     * Checks that only Core ground Meks jump with the new gravity check.
     */
    @Test
    void coreJumpChecksUseRoundedGravityAndPreserveTotalWarfare() {
        RulesEnvironment core = new CoreRulesEnvironment();
        RulesEnvironment tw = new TWRulesEnvironment();
        Mek mek = mock(Mek.class);
        assertFalse(core.requiresGravityJumpCheck(mek, 0.95f));
        assertFalse(core.requiresGravityJumpCheck(mek, 1.04f));
        assertTrue(core.requiresGravityJumpCheck(mek, 0.94f));
        assertTrue(core.requiresGravityJumpCheck(mek, 1.05f));
        assertFalse(core.requiresGravityJumpCheck(mek, 0));
        assertFalse(tw.requiresGravityJumpCheck(mek, 1.05f));
        assertFalse(core.usesTacticalGravityJumpChecks(mek));
        assertTrue(tw.usesTacticalGravityJumpChecks(mek));
        when(mek.isSpaceborne()).thenReturn(true);
        assertFalse(core.requiresGravityJumpCheck(mek, 1.05f));
        assertTrue(core.usesTacticalGravityJumpChecks(mek));
    }

    /**
     * Checks the actual jump landing roll and its nonstandard-gravity modifier.
     */
    @Test
    void coreGravityLandingRollHasMinusOneModifier() {
        RulesManager previous = Game.rulesManager;
        try {
            Game.rulesManager = new CoreRulesManager();
            Game game = new Game();
            game.getPlanetaryConditions().setGravity(1.05f);
            BipedMek mek = spy(new BipedMek());
            mek.setGame(game);
            doReturn(false).when(mek).isSpaceborne();
            doAnswer(invocation -> new PilotingRollData(mek.getId(), 5, "base"))
                  .when(mek).getBasePilotingRoll(any(EntityMovementType.class));
            doNothing().when(mek).addPilotingModifierForTerrain(any(PilotingRollData.class));
            assertEquals(4, mek.checkLandingInGravity(EntityMovementType.MOVE_JUMP).getValue());
            assertEquals(TargetRoll.CHECK_FALSE,
                  mek.checkLandingInGravity(EntityMovementType.MOVE_WALK).getValue());
            game.getPlanetaryConditions().setGravity(1.04f);
            assertEquals(TargetRoll.CHECK_FALSE,
                  mek.checkLandingInGravity(EntityMovementType.MOVE_JUMP).getValue());
            Game.rulesManager = new TWRulesManager();
            game.getPlanetaryConditions().setGravity(1.05f);
            assertEquals(TargetRoll.CHECK_FALSE,
                  mek.checkLandingInGravity(EntityMovementType.MOVE_JUMP).getValue());
        } finally {
            Game.rulesManager = previous;
        }
    }
}
