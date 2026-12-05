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
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

import java.io.File;
import java.util.Vector;

import megamek.common.Player;
import megamek.common.Report;
import megamek.common.compute.Compute;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.loaders.MekFileParser;
import megamek.common.net.packets.Packet;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Aero;
import megamek.common.units.Entity;
import megamek.common.units.FighterSquadron;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Tests for #9670: engine hits on a squadron's fighters heat the squadron (SO:AAR p.31), the Fatal Threshold does not
 * vary with damage (SO:AAR p.26), and a fighter that is already destroyed makes no Fatal Threshold roll (SO:AAR p.30).
 */
class SquadronDamageFollowUpsTest {

    private static final String FIGHTER_FILE = "testresources/data/mekfiles/Cheetah F-11.blk";
    private static final int ATTACKER_ID = 99;
    private static final int FATAL_THRESHOLD_ROLL_REPORT = 9066;

    private Game game;
    private Player player;
    private TWGameManager gameManager;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setPhase(GamePhase.LOUNGE);
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER).setValue(true);
        player = new Player(1, "Player");
        game.addPlayer(1, player);
        gameManager = spy(new TWGameManager());
        gameManager.setGame(game);
        doNothing().when(gameManager).send(any(Packet.class));
    }

    @Test
    @DisplayName("Each engine hit on a fighter adds 2 heat to its squadron")
    void squadronGainsHeatFromItsFightersEngineHits() {
        FighterSquadron squadron = createSquadron(3);
        ((Aero) squadron.getSubEntities().get(0)).setEngineHits(1);
        ((Aero) squadron.getSubEntities().get(1)).setEngineHits(2);

        assertEquals(6, squadron.getEngineCritHeat());
    }

    @Test
    @DisplayName("A destroyed fighter's engine hits no longer heat the squadron")
    void destroyedFighterAddsNoEngineHeat() {
        FighterSquadron squadron = createSquadron(3);
        ((Aero) squadron.getSubEntities().get(0)).setEngineHits(1);
        Aero destroyedFighter = (Aero) squadron.getSubEntities().get(1);
        destroyedFighter.setEngineHits(2);
        destroyedFighter.setDestroyed(true);

        assertEquals(2, squadron.getEngineCritHeat());
    }

    @Test
    @DisplayName("Variable Damage Thresholds does not lower the Fatal Threshold as armor is lost")
    void fatalThresholdDoesNotVaryWithDamage() {
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_VARIABLE_DAMAGE_THRESH).setValue(true);
        Aero fighter = createFighter();
        for (int facing : new int[] { Aero.LOC_NOSE, Aero.LOC_LEFT_WING, Aero.LOC_RIGHT_WING, Aero.LOC_AFT }) {
            fighter.initializeArmor(60, facing);
        }
        fighter.autoSetThresh();
        fighter.autoSetCapArmor();
        fighter.autoSetFatalThresh();
        int fatalThresholdAtStart = fighter.getFatalThresh();
        assertTrue(fatalThresholdAtStart > 2, "the test needs a Fatal Threshold above the minimum");

        fighter.setCapArmor(1);
        fighter.newRound(2);

        assertEquals(fatalThresholdAtStart, fighter.getFatalThresh());
    }

    @Test
    @DisplayName("A fighter that is already destroyed makes no Fatal Threshold roll")
    void destroyedFighterMakesNoFatalThresholdRoll() {
        Aero fighter = (Aero) createSquadron(1).getSubEntities().getFirst();
        fighter.autoSetCapArmor();
        fighter.autoSetFatalThresh();
        fighter.setCurrentDamage(fighter.getFatalThresh() + 10);
        int armorBefore = fighter.getTotalArmor();
        fighter.setDoomed(true);

        Vector<Report> reports;
        try (var dice = Mockito.mockStatic(Compute.class, Mockito.CALLS_REAL_METHODS)) {
            dice.when(() -> Compute.d6(2)).thenReturn(12);
            reports = gameManager.checkFatalThresholds(ATTACKER_ID, Entity.NONE);
        }

        assertTrue(reports.isEmpty());
        assertEquals(armorBefore, fighter.getTotalArmor(), "no second round of split damage");
        assertEquals(0, fighter.getCurrentDamage());
    }

    @Test
    @DisplayName("A live fighter over its Fatal Threshold still rolls")
    void liveFighterStillRollsItsFatalThreshold() {
        Aero fighter = (Aero) createSquadron(1).getSubEntities().getFirst();
        fighter.autoSetCapArmor();
        fighter.autoSetFatalThresh();
        fighter.setCurrentDamage(fighter.getFatalThresh() + 10);

        Vector<Report> reports;
        try (var dice = Mockito.mockStatic(Compute.class, Mockito.CALLS_REAL_METHODS)) {
            dice.when(() -> Compute.d6(2)).thenReturn(12);
            reports = gameManager.checkFatalThresholds(ATTACKER_ID, Entity.NONE);
        }

        assertFalse(reports.isEmpty());
        assertTrue(fighter.isDoomed() || fighter.isDestroyed());
    }

    @Test
    @DisplayName("The Fatal Threshold roll is reported when the fighter is destroyed")
    void fatalThresholdRollIsReportedWhenDestroyed() {
        Aero fighter = (Aero) createSquadron(1).getSubEntities().getFirst();
        fighter.autoSetCapArmor();
        fighter.autoSetFatalThresh();
        fighter.setCurrentDamage(fighter.getFatalThresh());

        Vector<Report> reports;
        try (var dice = Mockito.mockStatic(Compute.class, Mockito.CALLS_REAL_METHODS)) {
            dice.when(() -> Compute.d6(2)).thenReturn(10);
            reports = gameManager.checkFatalThresholds(ATTACKER_ID, Entity.NONE);
        }

        assertEquals(FATAL_THRESHOLD_ROLL_REPORT, reports.getFirst().messageId);
        assertTrue(fighter.isDoomed() || fighter.isDestroyed());
    }

    @Test
    @DisplayName("The Fatal Threshold roll is reported when the fighter survives")
    void fatalThresholdRollIsReportedWhenTheFighterSurvives() {
        Aero fighter = (Aero) createSquadron(1).getSubEntities().getFirst();
        fighter.autoSetCapArmor();
        fighter.autoSetFatalThresh();
        fighter.setCurrentDamage(fighter.getFatalThresh());

        Vector<Report> reports;
        try (var dice = Mockito.mockStatic(Compute.class, Mockito.CALLS_REAL_METHODS)) {
            dice.when(() -> Compute.d6(2)).thenReturn(9);
            reports = gameManager.checkFatalThresholds(ATTACKER_ID, Entity.NONE);
        }

        assertEquals(1, reports.size());
        assertEquals(FATAL_THRESHOLD_ROLL_REPORT, reports.getFirst().messageId);
        assertFalse(fighter.isDoomed() || fighter.isDestroyed());
        assertEquals(0, fighter.getCurrentDamage());
    }

    @Test
    @DisplayName("Damage under the Fatal Threshold makes no roll and no report")
    void damageUnderTheThresholdMakesNoRoll() {
        Aero fighter = (Aero) createSquadron(1).getSubEntities().getFirst();
        fighter.autoSetCapArmor();
        fighter.autoSetFatalThresh();
        fighter.setCurrentDamage(fighter.getFatalThresh() - 1);

        Vector<Report> reports = gameManager.checkFatalThresholds(ATTACKER_ID, Entity.NONE);

        assertTrue(reports.isEmpty());
        assertEquals(0, fighter.getCurrentDamage());
    }

    private FighterSquadron createSquadron(int fighterCount) {
        FighterSquadron squadron = new FighterSquadron("Alpha");
        squadron.setOwner(player);
        game.addEntity(squadron);
        for (int count = 0; count < fighterCount; count++) {
            squadron.load(createFighter(), false);
        }
        return squadron;
    }

    private Aero createFighter() {
        Entity fighter;
        try {
            fighter = new MekFileParser(new File(FIGHTER_FILE)).getEntity();
        } catch (Exception exception) {
            fail("Could not load " + FIGHTER_FILE + ": " + exception.getMessage());
            return null;
        }
        fighter.setOwner(player);
        game.addEntity(fighter);
        return (Aero) fighter;
    }
}
