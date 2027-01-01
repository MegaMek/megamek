/*
 * Copyright (C) 2000-2005 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2008-2025 The MegaMek Team. All Rights Reserved.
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

package megamek.server;

import java.util.Vector;

import megamek.common.Hex;
import megamek.common.Report;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.planetaryConditions.Wind;
import megamek.common.units.Terrain;
import megamek.common.units.Terrains;
import megamek.server.totalWarfare.TWGameManager;

/**
 * Cycle through hexes on a map and make any necessary adjustments based on weather What will happen here: - add light
 * and heavy snow for snowfall - add ice for snowfall, sleet, and ice storm - add/take away(?) rapids and torrent for
 * winds - add mud, rapids, and torrent for rain (no that has to be done before play starts so it is in
 * server.applyBoardSettings() - put out fires (DONE)
 */
public class WeatherProcessor extends DynamicTerrainProcessor {

    private Game game;
    Vector<Report> vPhaseReport;

    //track turns of snow, sleet, and ice
    // do it this way because we may eventually implement more customizable conditions
    int modSnowTurn = 0;
    int heavySnowTurn = 0;
    int sleetTurn = 0;
    int iceTurn = 0;

    public WeatherProcessor(TWGameManager gameManager) {
        super(gameManager);
    }

    @Override
    public void doEndPhaseChanges(Vector<Report> vPhaseReport) {
        game = gameManager.getGame();
        this.vPhaseReport = vPhaseReport;
        for (Board board : gameManager.getGame().getBoards().values()) {
            if (board.isGround()) {
                resolveWeather(board);
            }
        }
        this.vPhaseReport = null;
    }

    private void resolveWeather(Board board) {
        PlanetaryConditions conditions = game.getPlanetaryConditions();
        int width = board.getWidth();
        int height = board.getHeight();
        boolean lightSnow = false;
        boolean deepSnow = false;
        boolean ice = false;

        if (!conditions.isTerrainAffected()) {
            return;
        }

        // first we need to increment the conditions
        if (conditions.getWeather().isModerateSnowOrSnowFlurries() && board.isGround()) {
            modSnowTurn = modSnowTurn + 1;
            if (modSnowTurn == 9) {
                lightSnow = true;
            }
            if (modSnowTurn == 19) {
                deepSnow = true;
                ice = true;
            }
        }
        if (conditions.getWeather().isHeavySnow() && board.isGround()
              && Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(conditions.getWeather())) {
            heavySnowTurn = heavySnowTurn + 1;
            if (heavySnowTurn == 4) {
                lightSnow = true;
            }
            if (heavySnowTurn == 14) {
                deepSnow = true;
            }
            if (heavySnowTurn == 19) {
                ice = true;
            }
        }
        if (conditions.getWeather().isSleet() && board.isGround()) {
            sleetTurn = sleetTurn + 1;
            if (sleetTurn == 14) {
                ice = true;
            }
        }
        if (conditions.getWeather().isIceStorm() && board.isGround()) {
            iceTurn = iceTurn + 1;
            if (iceTurn == 9) {
                ice = true;
            }
        }

        ice &= Game.rulesManager.getRulesTerrain()
              .isTerrainAllowedAtTemperature(Terrains.ICE, conditions.getTemperature());
        boolean mudAllowed = Game.rulesManager.getRulesTerrain()
              .isTerrainAllowedAtTemperature(Terrains.MUD, conditions.getTemperature());

        if (lightSnow) {
            Report r = new Report(5505, Report.PUBLIC);
            vPhaseReport.addElement(r);
        }
        if (deepSnow) {
            Report r = new Report(5510, Report.PUBLIC);
            vPhaseReport.addElement(r);
        }
        if (ice) {
            Report r = new Report(5515, Report.PUBLIC);
            vPhaseReport.addElement(r);
        }

        // Cycle through all hexes, checking for the appropriate weather changes
        for (int currentXCoord = 0; currentXCoord < width; currentXCoord++) {
            for (int currentYCoord = 0; currentYCoord < height; currentYCoord++) {
                Coords currentCoords = new Coords(currentXCoord, currentYCoord);
                Hex currentHex = board.getHex(currentXCoord, currentYCoord);

                if (!Game.rulesManager.getRulesTerrain().usesStandardSnowTerrainRules()
                      && !currentHex.containsTerrain(Terrains.SNOW)) {
                    Game.rulesManager.getRulesTerrain().applySnowfallTerrain(currentHex, conditions.getWeather());
                    if (currentHex.containsTerrain(Terrains.SNOW)) {
                        markHexUpdate(currentCoords, board);
                    }
                }

                // check for fires and potentially put them out
                if (currentHex.containsTerrain(Terrains.FIRE)) {
                    // only standard fires get put out
                    if (currentHex.terrainLevel(Terrains.FIRE)
                          == Terrains.FIRE_LVL_NORMAL) {
                        if (conditions.putOutFire()) {
                            gameManager.removeFire(board.getBoardId(), currentCoords, "weather conditions");
                        }
                        // Downgrade Inferno fires so they can burn out
                    } else if (currentHex.terrainLevel(Terrains.FIRE)
                          == Terrains.FIRE_LVL_INFERNO) {
                        //inferno fires should become regular fires
                        currentHex.removeTerrain(Terrains.FIRE);
                        currentHex.addTerrain(new Terrain(Terrains.FIRE, 1));
                        markHexUpdate(currentCoords, board);
                        // Check Inferno Bombs
                    } else if (currentHex.terrainLevel(Terrains.FIRE)
                          == Terrains.FIRE_LVL_INFERNO_BOMB) {
                        if (currentHex.getFireTurn() > 30) {
                            gameManager.removeFire(board.getBoardId(), currentCoords,
                                  "inferno bomb burning out");
                        }
                        markHexUpdate(currentCoords, board);
                    }
                    // Inferno IV doesn't burn out, TO pg 356
                }

                if (ice && !currentHex.containsTerrain(Terrains.ICE)
                      && currentHex.containsTerrain(Terrains.WATER)) {
                    currentHex.addTerrain(new Terrain(Terrains.ICE, 1));
                    markHexUpdate(currentCoords, board);
                }

                if (lightSnow
                      && !currentHex.containsTerrain(Terrains.SNOW)
                      && !(currentHex.containsTerrain(Terrains.WATER)
                      && !currentHex.containsTerrain(Terrains.ICE))
                      && !currentHex.containsTerrain(Terrains.MAGMA)) {
                    currentHex.addTerrain(new Terrain(Terrains.SNOW, 1));
                    markHexUpdate(currentCoords, board);
                }

                if (deepSnow && !(currentHex.terrainLevel(Terrains.SNOW) > 1)
                      && !(currentHex.containsTerrain(Terrains.WATER)
                      && !currentHex.containsTerrain(Terrains.ICE))
                      && !currentHex.containsTerrain(Terrains.MAGMA)) {
                    currentHex.addTerrain(new Terrain(Terrains.SNOW, 2));
                    markHexUpdate(currentCoords, board);
                }

                // check for the melting of any snow or ice
                if (currentHex.terrainLevel(Terrains.SNOW) > 1
                      && currentHex.containsTerrain(Terrains.FIRE)
                      && currentHex.getFireTurn() == 3) {
                    currentHex.removeTerrain(Terrains.SNOW);
                    markHexUpdate(currentCoords, board);
                    if (mudAllowed && !currentHex.containsTerrain(Terrains.MUD)
                          && !currentHex.containsTerrain(Terrains.WATER)) {
                        currentHex.addTerrain(new Terrain(Terrains.MUD, 1));
                        markHexUpdate(currentCoords, board);
                    }
                }

                if (currentHex.terrainLevel(Terrains.SNOW) == 1
                      && currentHex.containsTerrain(Terrains.FIRE)
                      && currentHex.getFireTurn() == 1) {
                    currentHex.removeTerrain(Terrains.SNOW);
                    markHexUpdate(currentCoords, board);
                    if (mudAllowed && !currentHex.containsTerrain(Terrains.MUD)
                          && !currentHex.containsTerrain(Terrains.WATER)) {
                        currentHex.addTerrain(new Terrain(Terrains.MUD, 1));
                        markHexUpdate(currentCoords, board);
                    }
                }

                if (Game.rulesManager.getRulesTerrain().iceCanBeDestroyed()
                      && currentHex.containsTerrain(Terrains.ICE)
                      && currentHex.containsTerrain(Terrains.FIRE)
                      && currentHex.getFireTurn() == 2) {
                    currentHex.removeTerrain(Terrains.ICE);
                    markHexUpdate(currentCoords, board);
                    if (mudAllowed && !currentHex.containsTerrain(Terrains.MUD)
                          && !currentHex.containsTerrain(Terrains.WATER)) {
                        currentHex.addTerrain(new Terrain(Terrains.MUD, 1));
                        markHexUpdate(currentCoords, board);
                    }
                }

                if (currentHex.containsTerrain(Terrains.BLACK_ICE)
                      && currentHex.containsTerrain(Terrains.FIRE)
                      && currentHex.getFireTurn() == 2) {
                    currentHex.removeTerrain(Terrains.BLACK_ICE);
                    markHexUpdate(currentCoords, board);
                }

                // check for rapids/torrents created by wind
                if (currentHex.terrainLevel(Terrains.WATER) > 0
                      && Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(conditions.getWeather())) {
                    if (conditions.getWind().isStrongerThan(Wind.STORM)) {
                        if (!(currentHex.terrainLevel(Terrains.RAPIDS) > 1)) {
                            currentHex.addTerrain(new Terrain(Terrains.RAPIDS, 2));
                            markHexUpdate(currentCoords, board);
                        }
                    } else if (conditions.getWind().isStrongerThan(Wind.MOD_GALE)) {
                        if (!currentHex.containsTerrain(Terrains.RAPIDS)) {
                            currentHex.addTerrain(new Terrain(Terrains.RAPIDS, 1));
                            markHexUpdate(currentCoords, board);
                        }
                    }
                }
            }
        }
    }
}
