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

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.game.Game;
import megamek.common.planetaryConditions.Weather;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.core.CoreRulesTerrain;
import megamek.common.rules.totalwarfare.TWRulesTerrain;
import megamek.common.units.Terrains;
import megamek.common.util.BoardUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Covers the ruleset-specific effects of rain on terrain. */
class RainTerrainRulesTest {
    /**
     * Checks the Core Rain condition and every terrain exclusion.
     *
     * @param weather the selected rain intensity
     * @param terrain the original hex terrain
     * @param mud whether mud should be added
     */
    @ParameterizedTest
    @CsvSource({"HEAVY_RAIN, '', true", "DOWNPOUR, woods:1, true",
          "HEAVY_RAIN, water:0, true", "DOWNPOUR, water:0, true",
          "HEAVY_RAIN, water:1, false", "DOWNPOUR, water:2, false",
          "HEAVY_RAIN, pavement:1, false", "DOWNPOUR, building:1, false",
          "HEAVY_RAIN, road:1, false", "DOWNPOUR, road:2, false",
          "HEAVY_RAIN, road:3, false", "DOWNPOUR, road:4, false"})
    void coreHeavyRainAddsMudExceptInExcludedHexes(Weather weather, String terrain, boolean mud) {
        Hex hex = new Hex(0, terrain, null);
        new CoreRulesTerrain().applyRainTerrain(hex, weather);
        assertEquals(mud, hex.containsTerrain(Terrains.MUD));
        assertFalse(hex.containsTerrain(Terrains.RAPIDS));
        assertFalse(hex.containsTerrain(Terrains.SWAMP));
        if (terrain.startsWith("water:")) {
            assertTrue(hex.containsTerrain(Terrains.WATER));
        }
    }

    /**
     * Moderate rain does not change any of the terrain types it affects under Total Warfare.
     *
     * @param terrain the original hex terrain
     */
    @ParameterizedTest
    @CsvSource({"''", "water:0", "road:3"})
    void coreModerateRainDoesNotAlterTerrain(String terrain) {
        Hex hex = new Hex(0, terrain, null);
        int terrainCount = hex.terrainsPresent();
        new CoreRulesTerrain().applyRainTerrain(hex, Weather.MOD_RAIN);
        assertEquals(terrainCount, hex.terrainsPresent());
        assertFalse(hex.containsTerrain(Terrains.MUD));
        if (terrain.startsWith("water:")) {
            assertTrue(hex.containsTerrain(Terrains.WATER));
        }
    }

    /**
     * Total Warfare retains its existing clear-hex rain conversion.
     *
     * @param weather the selected rain intensity
     */
    @ParameterizedTest
    @EnumSource(value = Weather.class, names = {"MOD_RAIN", "HEAVY_RAIN", "GUSTING_RAIN",
          "DOWNPOUR", "LIGHTNING_STORM"})
    void totalWarfareRainStillMakesClearHexesMuddy(Weather weather) {
        Hex hex = new Hex(0, "", null);
        new TWRulesTerrain().applyRainTerrain(hex, weather);
        assertTrue(hex.containsTerrain(Terrains.MUD));
    }

    /** Total Warfare still generates rapids and converts shallow water into swamp in a downpour. */
    @Test
    void totalWarfareRainRetainsWaterConversions() {
        TWRulesTerrain rules = new TWRulesTerrain();
        Hex deep = new Hex(0, "water:1", null);
        rules.applyRainTerrain(deep, Weather.HEAVY_RAIN);
        assertEquals(1, deep.terrainLevel(Terrains.RAPIDS));
        Hex downpour = new Hex(0, "water:1", null);
        rules.applyRainTerrain(downpour, Weather.DOWNPOUR);
        assertEquals(2, downpour.terrainLevel(Terrains.RAPIDS));
        Hex shallow = new Hex(0, "water:0", null);
        rules.applyRainTerrain(shallow, Weather.DOWNPOUR);
        assertTrue(shallow.containsTerrain(Terrains.SWAMP));
        assertFalse(shallow.containsTerrain(Terrains.WATER));
    }

    /** Wind-generated rapids remain independent of rain terrain changes. */
    @Test
    void windStillCreatesRapidsUnderCoreRules() {
        RulesManager originalRules = Game.rulesManager;
        try {
            Game.rulesManager = new CoreRulesManager();
            Board board = Board.createEmptyBoard(1, 1);
            board.setHex(0, 0, new Hex(0, "water:1", null));
            BoardUtilities.addWeatherConditions(board, Weather.MOD_RAIN, Wind.STRONG_GALE);
            assertTrue(board.getHex(0, 0).containsTerrain(Terrains.RAPIDS));
            assertFalse(board.getHex(0, 0).containsTerrain(Terrains.MUD));
        } finally {
            Game.rulesManager = originalRules;
        }
    }
}
