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
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.rules.core.CoreRulesTerrain;
import megamek.common.rules.totalwarfare.TWRulesTerrain;
import megamek.common.units.Terrains;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Covers temperature limits for terrain under each ruleset. */
class TerrainTemperatureRulesTest {
    /**
     * Checks both sides of the Core ice and mud temperature limits.
     *
     * @param terrain the terrain type
     * @param temperature the temperature in Celsius
     * @param allowed whether the terrain is allowed
     */
    @ParameterizedTest
    @CsvSource({"ICE, 5, true", "ICE, 6, false", "ICE, -10, true",
          "MUD, -10, true", "MUD, -11, false", "MUD, 5, true"})
    void temperatureRestrictionsApplyOnlyToCore(String terrain, int temperature, boolean allowed) {
        int terrainType = terrain.equals("ICE") ? Terrains.ICE : Terrains.MUD;
        assertEquals(allowed, new CoreRulesTerrain().isTerrainAllowedAtTemperature(terrainType, temperature));
        assertTrue(new TWRulesTerrain().isTerrainAllowedAtTemperature(terrainType, temperature));
    }

    /**
     * Checks that other terrain is unaffected by the temperature limits.
     *
     * @param temperature the temperature in Celsius
     */
    @ParameterizedTest
    @CsvSource({"-100", "100"})
    void otherTerrainRemainsAllowed(int temperature) {
        assertTrue(new CoreRulesTerrain().isTerrainAllowedAtTemperature(Terrains.SNOW, temperature));
    }
}
