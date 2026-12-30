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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.Vector;

import megamek.common.CriticalSlot;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.Engine;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.Mek;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Verifies extreme heat life-support damage through the heat phase. */
class ExtremeHeatLifeSupportTest {
    private RulesManager originalRules;
    private TWGameManager manager;
    private Mek mek;

    /** Initializes equipment used when constructing a Mek. */
    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    /** Creates a deployed Mek with no heat sinks and intercepts crew damage. */
    @BeforeEach
    void deploy() {
        originalRules = Game.rulesManager;
        manager = spy(new TWGameManager());
        doReturn(new Vector<>()).when(manager).damageCrew(any(), anyInt());
        Game game = manager.getGame();
        game.setBoard(Board.createEmptyBoard(1, 1));
        Player owner = new Player(0, "Player");
        game.addPlayer(0, owner);
        mek = new BipedMek();
        mek.setOwner(owner);
        mek.setPosition(new Coords(0, 0));
        mek.setWeight(50);
        mek.setEngine(new Engine(200, Engine.NORMAL_ENGINE, 0));
        mek.autoSetInternal();
        mek.setCritical(Mek.LOC_HEAD, 0, new CriticalSlot(CriticalSlot.TYPE_SYSTEM, Mek.SYSTEM_LIFE_SUPPORT));
        game.addEntity(mek);
        assertEquals(0, mek.getHeatCapacityWithWater());
    }

    /** Restores the selected ruleset. */
    @AfterEach
    void restoreRules() {
        Game.rulesManager = originalRules;
    }

    /**
     * Checks heat thresholds and all extreme heat levels through actual heat resolution.
     *
     * @param temperature ambient temperature in Celsius
     * @param finalHeat heat after the heat phase
     * @param expectedHits expected pilot hits
     */
    @ParameterizedTest
    @CsvSource({"34, 10, 1", "35, 9, 0", "35, 10, 2", "50, 19, 2",
          "51, 10, 3", "64, 19, 3", "65, 10, 4", "65, 20, 5"})
    void coreExtremeHeatAddsHitsAtLifeSupportHeatThresholds(int temperature, int finalHeat, int expectedHits) {
        Game.rulesManager = new CoreRulesManager();
        manager.getGame().getPlanetaryConditions().setTemperature(temperature);
        mek.getCritical(Mek.LOC_HEAD, 0).setHit(true);
        mek.heat = finalHeat - Game.rulesManager.getRulesEnvironment()
              .temperatureHeatChange(mek, manager.getGame().getPlanetaryConditions());

        new HeatResolver(manager).resolveHeat();

        assertEquals(finalHeat, mek.heat);
        if (expectedHits == 0) {
            verify(manager, never()).damageCrew(any(), anyInt());
        } else {
            verify(manager).damageCrew(mek, expectedHits);
        }
    }

    /** Intact life support prevents the extreme heat life-support damage. */
    @Test
    void intactLifeSupportDoesNotCausePilotHits() {
        Game.rulesManager = new CoreRulesManager();
        manager.getGame().getPlanetaryConditions().setTemperature(65);
        mek.heat = 4;
        new HeatResolver(manager).resolveHeat();
        assertEquals(10, mek.heat);
        verify(manager, never()).damageCrew(any(), anyInt());
    }

    /** The additional hits apply again in subsequent heat phases while the threshold is met. */
    @Test
    void extremeHeatDamageRepeatsEachHeatPhase() {
        Game.rulesManager = new CoreRulesManager();
        manager.getGame().getPlanetaryConditions().setTemperature(35);
        mek.getCritical(Mek.LOC_HEAD, 0).setHit(true);
        mek.heat = 8;
        new HeatResolver(manager).resolveHeat();
        new HeatResolver(manager).resolveHeat();
        assertEquals(12, mek.heat);
        verify(manager, times(2)).damageCrew(mek, 2);
    }

    /** Total Warfare does not add the Core extreme heat life-support hits. */
    @Test
    void totalWarfareDoesNotAddCoreExtremeHeatHits() {
        Game.rulesManager = new TWRulesManager();
        manager.getGame().getPlanetaryConditions().setTemperature(65);
        mek.getCritical(Mek.LOC_HEAD, 0).setHit(true);
        mek.heat = 15 - Game.rulesManager.getRulesEnvironment()
              .temperatureHeatChange(mek, manager.getGame().getPlanetaryConditions());
        new HeatResolver(manager).resolveHeat();
        assertEquals(15, mek.heat);
        verify(manager).damageCrew(mek, 1);
    }
}
