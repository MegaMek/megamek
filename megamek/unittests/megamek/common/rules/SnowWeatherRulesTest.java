/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version.
 */
package megamek.common.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import megamek.common.Hex;
import megamek.common.battlefieldSupport.BFSAssetType;
import megamek.common.battlefieldSupport.BFSSpecial;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.board.Board;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.planetaryConditions.Weather;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rolls.PilotingRollData;
import megamek.common.rules.core.CoreRulesEnvironment;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.core.CoreRulesTerrain;
import megamek.common.rules.totalwarfare.TWRulesEnvironment;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.rules.totalwarfare.TWRulesTerrain;
import megamek.common.units.BipedMek;
import megamek.common.units.ConvInfantry;
import megamek.common.units.Crew;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.Mek;
import megamek.common.units.Tank;
import megamek.common.units.Terrain;
import megamek.common.units.Terrains;
import megamek.common.util.BoardUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class SnowWeatherRulesTest {
    @ParameterizedTest
    @EnumSource(value = Weather.class, names = {"LIGHT_SNOW", "MOD_SNOW", "SNOW_FLURRIES", "HEAVY_SNOW"})
    void totalWarfareBlizzardIsDerivedWithoutReplacingSnowfall(Weather snow) {
        PlanetaryConditions conditions = new PlanetaryConditions();
        conditions.setWeather(snow);
        TWRulesEnvironment rules = new TWRulesEnvironment();
        conditions.setWind(Wind.LIGHT_GALE);
        assertFalse(rules.isBlizzard(conditions));
        conditions.setWind(Wind.MOD_GALE);
        assertTrue(rules.isBlizzard(conditions));
        assertEquals(snow, conditions.getWeather());
        conditions.setWind(Wind.STORM);
        assertTrue(rules.isBlizzard(conditions));
    }

    @Test
    void coreGustingRainAndBlizzardProvideWindEvenWithCalmWindSelected() {
        PlanetaryConditions conditions = new PlanetaryConditions();
        CoreRulesEnvironment rules = new CoreRulesEnvironment();
        Mek mek = mock(Mek.class);
        conditions.setWeather(Weather.GUSTING_RAIN);
        assertEquals(1, rules.windPilotingModifier(conditions, mek));
        assertFalse(rules.usesStandardWeatherRules(conditions.getWeather()));
        conditions.setWeather(Weather.BLIZZARD);
        assertTrue(rules.isBlizzard(conditions));
        assertEquals(1, rules.windPilotingModifier(conditions, mek));
        assertEquals(1, rules.lowVisibilityModifier(conditions, mek, null));
        assertEquals(1, rules.windMovementCost(conditions, new Tank(), EntityMovementMode.HOVER));
    }

    @ParameterizedTest
    @CsvSource({"GUSTING_RAIN, -30, false", "GUSTING_RAIN, -29, true", "GUSTING_RAIN, 34, true",
          "GUSTING_RAIN, 35, false", "HEAVY_SNOW, -100, true", "HEAVY_SNOW, 34, true",
          "HEAVY_SNOW, 35, false", "BLIZZARD, 35, false"})
    void coreWeatherTemperatureRestrictionsDoNotChangeTotalWarfare(Weather weather, int temperature,
          boolean allowed) {
        assertEquals(allowed, new CoreRulesEnvironment().weatherAllowedAtTemperature(weather, temperature));
        assertTrue(new TWRulesEnvironment().weatherAllowedAtTemperature(weather, temperature));
    }

    @ParameterizedTest
    @EnumSource(value = Weather.class, names = {"GUSTING_RAIN", "HEAVY_SNOW", "BLIZZARD"})
    void coreConditionsDoNotUseStandardWeatherModifiers(Weather weather) {
        RulesManager previous = Game.rulesManager;
        try {
            PlanetaryConditions conditions = new PlanetaryConditions();
            conditions.setWeather(weather);
            Mek mek = mock(Mek.class);
            when(mek.getGame()).thenReturn(new Game());
            Game.rulesManager = new CoreRulesManager();
            assertEquals(0, conditions.getWeatherHitPenalty(mek));
            assertEquals(0, conditions.getWeatherPilotPenalty());
            assertEquals(60, conditions.getVisualRange(mek, false));
            assertTrue(Game.rulesManager.getRulesEnvironment().weatherDisablesFire(weather));
        } finally {
            Game.rulesManager = previous;
        }
    }

    @ParameterizedTest
    @CsvSource({"HEAVY_SNOW, '', true", "BLIZZARD, road:1, true", "HEAVY_SNOW, building:1, true",
          "HEAVY_SNOW, water:0, true", "BLIZZARD, water:1, false", "MOD_SNOW, '', false"})
    void coreSnowfallAppliesSnowAtBoardCreation(Weather weather, String terrain, boolean snow) {
        Hex hex = new Hex(0, terrain, null);
        new CoreRulesTerrain().applySnowfallTerrain(hex, weather);
        assertEquals(snow, hex.containsTerrain(Terrains.SNOW));
    }

    @Test
    void gustingRainAppliesCoreRainTerrainWithoutChangingTotalWarfare() {
        Hex core = new Hex(0, "woods:1", null);
        new CoreRulesTerrain().applyRainTerrain(core, Weather.GUSTING_RAIN);
        assertTrue(core.containsTerrain(Terrains.MUD));
        Hex tw = new Hex(0, "", null);
        new TWRulesTerrain().applySnowfallTerrain(tw, Weather.HEAVY_SNOW);
        assertFalse(tw.containsTerrain(Terrains.SNOW));
    }

    @Test
    void coreBoardCreationAppliesSnowAndRainWithoutStandardWindRapids() {
        RulesManager previous = Game.rulesManager;
        try {
            Game.rulesManager = new CoreRulesManager();
            Board board = Board.createEmptyBoard(1, 2);
            board.setHex(0, 0, new Hex(0, "woods:1", null));
            board.setHex(0, 1, new Hex(0, "water:1", null));
            BoardUtilities.addWeatherConditions(board, Weather.GUSTING_RAIN, Wind.STRONG_GALE);
            assertTrue(board.getHex(0, 0).containsTerrain(Terrains.MUD));
            assertFalse(board.getHex(0, 1).containsTerrain(Terrains.RAPIDS));
            BoardUtilities.addWeatherConditions(board, Weather.BLIZZARD, Wind.MOD_GALE);
            assertTrue(board.getHex(0, 0).containsTerrain(Terrains.SNOW));
            assertFalse(board.getHex(0, 1).containsTerrain(Terrains.SNOW));
        } finally {
            Game.rulesManager = previous;
        }
    }

    @Test
    void snowCostsAndPilotingDependOnRuleset() {
        RulesManager previous = Game.rulesManager;
        try {
            Terrain snow = new Terrain(Terrains.SNOW, 2);
            BipedMek mek = new BipedMek();
            BattlefieldSupportAsset vehicle = new BattlefieldSupportAsset();
            vehicle.setMovementMode(EntityMovementMode.WHEELED);
            Game.rulesManager = new CoreRulesManager();
            assertEquals(0, snow.movementCost(mek));
            assertEquals(1, snow.movementCost(vehicle));
            vehicle.setSpecials(List.of(BFSSpecial.of("Snow")));
            assertEquals(0, snow.movementCost(vehicle));
            PilotingRollData coreRoll = new PilotingRollData(1, 4, "base");
            snow.applyPilotingModifier(mek, coreRoll, false);
            assertEquals(4, coreRoll.getValue());
            Game.rulesManager = new TWRulesManager();
            assertEquals(1, snow.movementCost(mek));
            PilotingRollData twRoll = new PilotingRollData(1, 4, "base");
            snow.applyPilotingModifier(mek, twRoll, false);
            assertEquals(5, twRoll.getValue());
        } finally {
            Game.rulesManager = previous;
        }
    }

    @Test
    void footInfantryRequiresSnowSpecialistOrSnowAssetSpecial() {
        CoreRulesTerrain core = new CoreRulesTerrain();
        ConvInfantry infantry = new ConvInfantry();
        infantry.setMovementMode(EntityMovementMode.INF_LEG);
        assertTrue(core.snowPreventsMovement(infantry));
        infantry.getCrew().getOptions().getOption(OptionsConstants.MISC_ENV_SPECIALIST)
              .setValue(Crew.ENVIRONMENT_SPECIALIST_SNOW);
        assertFalse(core.snowPreventsMovement(infantry));
        BattlefieldSupportAsset asset = new BattlefieldSupportAsset();
        asset.setAssetType(BFSAssetType.CONV_INFANTRY);
        asset.setMovementMode(EntityMovementMode.INF_LEG);
        assertTrue(core.snowPreventsMovement(asset));
        asset.setSpecials(List.of(BFSSpecial.of("Snow")));
        assertFalse(core.snowPreventsMovement(asset));
        assertFalse(new TWRulesTerrain().snowPreventsMovement(infantry));
    }

    @Test
    void snowDissipationRequiresExposureAndUsesSurvivingLegsOrProneBonus() {
        CoreRulesTerrain rules = new CoreRulesTerrain();
        Mek mek = mock(Mek.class);
        when(mek.locations()).thenReturn(2);
        when(mek.locationIsLeg(0)).thenReturn(true);
        when(mek.locationIsLeg(1)).thenReturn(true);
        when(mek.getInternal(0)).thenReturn(5);
        when(mek.getInternal(1)).thenReturn(5);
        assertEquals(2, rules.snowHeatDissipation(mek, true));
        when(mek.getInternal(0)).thenReturn(0);
        assertEquals(1, rules.snowHeatDissipation(mek, true));
        when(mek.isProne()).thenReturn(true);
        assertEquals(4, rules.snowHeatDissipation(mek, true));
        assertEquals(0, rules.snowHeatDissipation(mek, false));
        assertEquals(0, new TWRulesTerrain().snowHeatDissipation(mek, true));
    }
}
