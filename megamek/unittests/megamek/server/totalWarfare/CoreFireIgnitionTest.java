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
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

import java.util.Vector;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.planetaryConditions.Weather;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.Terrains;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CoreFireIgnitionTest {
    private static final Coords FIRST = new Coords(0, 0);
    private static final Coords SECOND = new Coords(1, 0);
    private RulesManager previous;
    private TWGameManager manager;
    private Game game;

    @BeforeEach
    void setUp() {
        previous = Game.rulesManager;
        manager = spy(new TWGameManager());
        doNothing().when(manager).sendChangedHex(any(Coords.class), anyInt());
        game = manager.getGame();
        Board board = Board.createEmptyBoard(2, 1);
        board.setHex(0, 0, new Hex(0, "woods:1", null));
        board.setHex(1, 0, new Hex(0, "woods:1", null));
        game.setBoard(board);
        Game.rulesManager = new CoreRulesManager();
    }

    @AfterEach
    void tearDown() {
        Game.rulesManager = previous;
    }

    private boolean burning(Coords coords) {
        return game.getBoard().getHex(coords).containsTerrain(Terrains.FIRE);
    }

    @Test
    void heatAccumulatesPerHexAndIgnitesOnlyAtPhaseEnd() {
        manager.addFireIgnitionAttack(FIRST, 0, 2, 0);
        manager.addFireIgnitionAttack(SECOND, 0, 2, 0);
        manager.addFireIgnitionAttack(FIRST, 0, 2, 0);
        assertFalse(burning(FIRST));
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertTrue(burning(FIRST));
        assertFalse(burning(SECOND));
    }

    @Test
    void subthresholdAttacksDoNotCarryAcrossPhases() {
        manager.addFireIgnitionAttack(FIRST, 0, 2, 0);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        manager.addFireIgnitionAttack(FIRST, 0, 2, 0);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertFalse(burning(FIRST));
    }

    @Test
    void infernoMissilesAccumulateSeparatelyFromHeat() {
        manager.addFireIgnitionAttack(FIRST, 0, 3, 3);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertFalse(burning(FIRST));
        manager.addFireIgnitionAttack(FIRST, 0, 0, 2);
        manager.addFireIgnitionAttack(FIRST, 0, 0, 2);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertTrue(burning(FIRST));
    }

    @Test
    void buildingsUseTypeAndHeightForHeat() {
        game.getBoard().setHex(0, 0, new Hex(0, "building:2;bldg_elev:3", null));
        manager.addFireIgnitionAttack(FIRST, 0, 5, 0);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertFalse(burning(FIRST));
        manager.addFireIgnitionAttack(FIRST, 0, 4, 0);
        manager.addFireIgnitionAttack(FIRST, 0, 2, 0);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertTrue(burning(FIRST));
    }

    @Test
    void infernoHeatContributesToBuildingThreshold() {
        game.getBoard().setHex(0, 0, new Hex(0, "building:2;bldg_elev:3", null));
        manager.addFireIgnitionAttack(FIRST, 0, 2, 2);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertTrue(burning(FIRST));
    }

    @Test
    void rainAndTerrainPreventIgnition() {
        game.getBoard().setHex(0, 0, new Hex(0, "woods:1;mud:1", null));
        manager.addFireIgnitionAttack(FIRST, 0, 4, 0);
        game.getPlanetaryConditions().setWeather(Weather.HEAVY_RAIN);
        manager.addFireIgnitionAttack(SECOND, 0, 4, 0);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertFalse(burning(FIRST));
        assertFalse(burning(SECOND));
    }

    @Test
    void totalWarfareDoesNotUseTheCoreAccumulator() {
        Game.rulesManager = new TWRulesManager();
        manager.addFireIgnitionAttack(FIRST, 0, 4, 4);
        manager.resolveFireIgnitionAttacks(new Vector<>());
        assertFalse(burning(FIRST));
    }
}
