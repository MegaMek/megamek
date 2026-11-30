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
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */
package megamek.common.planetaryConditions;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Writes planetary conditions as the keys a V2 scenario file's {@code planetaryconditions:} block uses. It is the
 * reverse of {@link PlanetaryConditionsDeserializer} and uses the same word lists, so what one writes the other
 * reads.
 */
public final class PlanetaryConditionsYamlWriter {

    private PlanetaryConditionsYamlWriter() {}

    /**
     * @param conditions the conditions to write
     *
     * @return the scenario file keys and values, in the order the scenario documentation lists them; every setting is
     *       written, so the file does not depend on what the defaults are
     */
    public static Map<String, Object> toScenarioKeys(PlanetaryConditions conditions) {
        Map<String, Object> keys = new LinkedHashMap<>();
        keys.put(PlanetaryConditionsDeserializer.TEMPERATURE, conditions.getTemperature());
        keys.put(PlanetaryConditionsDeserializer.GRAVITY, conditions.getGravity());
        putWord(keys, PlanetaryConditionsDeserializer.PRESSURE, PlanetaryConditionsDeserializer.PRESSURE_VALUES,
              conditions.getAtmosphere());
        putWord(keys, PlanetaryConditionsDeserializer.TAINT, PlanetaryConditionsDeserializer.TAINT_VALUES,
              conditions.getAtmosphericTaint());
        putWord(keys, PlanetaryConditionsDeserializer.LIGHT, PlanetaryConditionsDeserializer.LIGHT_VALUES,
              conditions.getLight());
        putWord(keys, PlanetaryConditionsDeserializer.WEATHER, PlanetaryConditionsDeserializer.WEATHER_VALUES,
              conditions.getWeather());
        putWord(keys, PlanetaryConditionsDeserializer.FOG, PlanetaryConditionsDeserializer.FOG_VALUES,
              conditions.getFog());
        keys.put(PlanetaryConditionsDeserializer.EMI_TEXT, conditions.isEMI());
        keys.put(PlanetaryConditionsDeserializer.BLOWING_SAND, conditions.isBlowingSand());
        keys.put(PlanetaryConditionsDeserializer.ALLOW_TERRAIN_CHANGES, conditions.isTerrainAffected());

        Map<String, Object> wind = new LinkedHashMap<>();
        putWord(wind, PlanetaryConditionsDeserializer.WIND_STRENGTH, PlanetaryConditionsDeserializer.WIND_VALUES,
              conditions.getWind());
        putWord(wind, PlanetaryConditionsDeserializer.WIND_MIN, PlanetaryConditionsDeserializer.WIND_VALUES,
              conditions.getWindMin());
        putWord(wind, PlanetaryConditionsDeserializer.WIND_MAX, PlanetaryConditionsDeserializer.WIND_VALUES,
              conditions.getWindMax());
        putWord(wind, PlanetaryConditionsDeserializer.WIND_DIRECTION, PlanetaryConditionsDeserializer.DIR_VALUES,
              conditions.getWindDirection());
        wind.put(PlanetaryConditionsDeserializer.WIND_SHIFTING, conditions.shiftingWindDirection());
        keys.put(PlanetaryConditionsDeserializer.WIND, wind);
        return keys;
    }

    /** Writes the file word for a value; a value with no word in the list is left out, so the loader's default applies. */
    private static <T> void putWord(Map<String, Object> keys, String key, Map<String, T> words, T value) {
        for (Map.Entry<String, T> entry : words.entrySet()) {
            if (entry.getValue() == value) {
                keys.put(key, entry.getKey());
                return;
            }
        }
    }
}
