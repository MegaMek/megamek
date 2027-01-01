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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.Vector;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.game.Game;
import megamek.common.planetaryConditions.Weather;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.Terrains;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Covers temperature restrictions on terrain created during play. */
class WeatherTerrainTemperatureTest {
    /**
     * Checks whether an ice storm can create ice at the selected temperature.
     *
     * @param core whether to use Core rules
     * @param temperature temperature in Celsius
     * @param expected whether ice should be created
     */
    @ParameterizedTest
    @CsvSource({"true, 5, true", "true, 6, false", "false, 6, true"})
    void iceStormRespectsTemperature(boolean core, int temperature, boolean expected) {
        RulesManager originalRules = Game.rulesManager;
        try {
            TWGameManager manager = mock(TWGameManager.class);
            when(manager.getGame()).thenReturn(new Game());
            when(manager.getHexUpdateSet()).thenReturn(new HashSet<>());
            Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
            Board board = Board.createEmptyBoard(1, 1);
            board.setHex(0, 0, new Hex(0, "water:1", null));
            manager.getGame().setBoard(board);
            var conditions = manager.getGame().getPlanetaryConditions();
            conditions.setTerrainAffected(true);
            conditions.setWeather(Weather.ICE_STORM);
            conditions.setTemperature(temperature);
            WeatherProcessor processor = new WeatherProcessor(manager);
            processor.iceTurn = 8;
            processor.doEndPhaseChanges(new Vector<>());
            assertEquals(expected, board.getHex(0, 0).containsTerrain(Terrains.ICE));
        } finally {
            Game.rulesManager = originalRules;
        }
    }

    /**
     * Checks whether burning snow can leave mud at the selected temperature.
     *
     * @param core whether to use Core rules
     * @param temperature temperature in Celsius
     * @param expected whether mud should be created
     */
    @ParameterizedTest
    @CsvSource({"true, -10, true", "true, -11, false", "false, -11, true"})
    void meltingSnowRespectsTemperature(boolean core, int temperature, boolean expected) {
        RulesManager originalRules = Game.rulesManager;
        try {
            TWGameManager manager = mock(TWGameManager.class);
            when(manager.getGame()).thenReturn(new Game());
            when(manager.getHexUpdateSet()).thenReturn(new HashSet<>());
            Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
            Board board = Board.createEmptyBoard(1, 1);
            Hex hex = new Hex(0, "snow:1;fire:1", null);
            hex.incrementFireTurn();
            board.setHex(0, 0, hex);
            manager.getGame().setBoard(board);
            var conditions = manager.getGame().getPlanetaryConditions();
            conditions.setTerrainAffected(true);
            conditions.setTemperature(temperature);
            new WeatherProcessor(manager).doEndPhaseChanges(new Vector<>());
            assertEquals(expected, hex.containsTerrain(Terrains.MUD));
        } finally {
            Game.rulesManager = originalRules;
        }

    }

    @ParameterizedTest
    @CsvSource({"true, HEAVY_SNOW, true", "true, BLIZZARD, true", "true, MOD_SNOW, false",
          "false, HEAVY_SNOW, false"})
    void snowfallWeatherChangesApplyAtEndPhase(boolean core, Weather weather, boolean expected) {
        RulesManager previous = Game.rulesManager;
        try {
            TWGameManager manager = mock(TWGameManager.class);
            when(manager.getGame()).thenReturn(new Game());
            when(manager.getHexUpdateSet()).thenReturn(new HashSet<>());
            Game.rulesManager = core ? new CoreRulesManager() : new TWRulesManager();
            Board board = Board.createEmptyBoard(1, 1);
            manager.getGame().setBoard(board);
            manager.getGame().getPlanetaryConditions().setWeather(weather);
            new WeatherProcessor(manager).doEndPhaseChanges(new Vector<>());
            assertEquals(expected, board.getHex(0, 0).containsTerrain(Terrains.SNOW));
        } finally {
            Game.rulesManager = previous;
        }
    }
}
