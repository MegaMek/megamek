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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Vector;
import java.util.stream.Stream;

import megamek.common.MMRandom;
import megamek.common.Report;
import megamek.common.compute.Compute;
import megamek.common.equipment.Engine;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.EquipmentTypeLookup;
import megamek.common.equipment.Mounted;
import megamek.common.game.Game;
import megamek.common.loaders.MekFileParser;
import megamek.common.moves.MovePath;
import megamek.common.options.OptionsConstants;
import megamek.common.options.PilotOptions;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * A failed MASC or Supercharger check may be rerolled with Edge. What the failure does (the 2d6 failure table, the
 * critical hits and the ICE stall roll) must only be rolled once the reroll has also failed (issue #9948).
 */
class MASCFailureEdgeRerollTest {

    /** The report that opens the 2d6 failure table. */
    private static final int FAILURE_TABLE_REPORT = 6310;

    private final TWGameManager gameManager = new TWGameManager();

    private final RulesManager originalRules = Game.rulesManager;

    /** Dice that always roll the same d6 result. */
    private static final class FixedDice extends MMRandom {
        private final int result;

        private FixedDice(int result) {
            this.result = result;
        }

        @Override
        public int randomInt(int maxValue) {
            return result - 1;
        }

        @Override
        public float randomFloat() {
            return 0.5f;
        }
    }

    @BeforeAll
    static void beforeAll() {
        EquipmentType.initializeTypes();
    }

    @AfterEach
    void restoreDiceAndRules() {
        Compute.setRNG(MMRandom.R_DEFAULT);
        Game.rulesManager = originalRules;
    }

    /** Both rulesets roll MASC failures through their own equipment rules. */
    static Stream<Arguments> rulesets() {
        return Stream.of(Arguments.of(Named.of("Core Rules", new CoreRulesManager())),
              Arguments.of(Named.of("Total Warfare", new TWRulesManager())));
    }

    @ParameterizedTest(name = "{0}: a failed MASC check on its own rolls no failure table and cannot stall an ICE Mek")
    @MethodSource("rulesets")
    void failedCheckRollsNoEffects(RulesManager rules) throws Exception {
        Game.rulesManager = rules;
        Mek mek = new BipedMek();
        mek.setWeight(50.0);
        mek.setEngine(new Engine(200, Engine.COMBUSTION_ENGINE, 0));
        Mounted<?> masc = mek.addEquipment(EquipmentType.get(EquipmentTypeLookup.IS_MASC), Mek.LOC_LEFT_TORSO);
        MekFileParser.postLoadInit(mek);
        masc.setMode("Armed");
        MovePath movePath = mock(MovePath.class);
        when(movePath.hasActiveMASC()).thenReturn(true);
        Vector<Report> reports = new Vector<>();
        // Every die is a 1: the MASC check rolls 2 and fails, and so would any stall roll
        Compute.setRNG(new FixedDice(1));

        boolean failed = mek.checkForMASCFailure(movePath, reports);

        assertTrue(failed, "A roll of 2 fails the MASC check");
        for (Report report : reports) {
            assertFalse(report.messageId == FAILURE_TABLE_REPORT,
                  "The failure table must wait until any Edge reroll is done");
        }
        assertFalse(mek.isStalled(), "The stall roll must wait until any Edge reroll is done");
    }

    @Test
    @DisplayName("MASC: an Edge reroll that passes means the failure is never resolved")
    void mascRerollPassesSkipsTheEffects() {
        Entity entity = unitWithEdge(true);
        when(entity.checkForMASCFailure(any(), any())).thenReturn(true, false);

        assertFalse(gameManager.checkMASCFailure(entity, mock(MovePath.class)));

        verify(entity.getCrew(), times(1)).decreaseEdge();
        verify(entity, never()).resolveMASCFailure(any(), any());
    }

    @Test
    @DisplayName("MASC: an Edge reroll that fails again resolves the failure exactly once")
    void mascRerollFailsResolvesOnce() {
        Entity entity = unitWithEdge(true);
        when(entity.checkForMASCFailure(any(), any())).thenReturn(true, true);

        assertTrue(gameManager.checkMASCFailure(entity, mock(MovePath.class)));

        verify(entity, times(1)).resolveMASCFailure(any(), any());
    }

    @Test
    @DisplayName("MASC: a failure with no Edge to spend is resolved exactly once")
    void mascWithoutEdgeResolvesOnce() {
        Entity entity = unitWithEdge(false);
        when(entity.checkForMASCFailure(any(), any())).thenReturn(true);

        assertTrue(gameManager.checkMASCFailure(entity, mock(MovePath.class)));

        verify(entity.getCrew(), never()).decreaseEdge();
        verify(entity, times(1)).resolveMASCFailure(any(), any());
    }

    @Test
    @DisplayName("Supercharger: an Edge reroll that passes means the failure is never resolved")
    void superchargerRerollPassesSkipsTheEffects() {
        Entity entity = unitWithEdge(true);
        when(entity.checkForSuperchargerFailure(any(), any())).thenReturn(true, false);

        assertFalse(gameManager.checkSuperchargerFailure(entity, mock(MovePath.class)));

        verify(entity.getCrew(), times(1)).decreaseEdge();
        verify(entity, never()).resolveSuperchargerFailure(any(), any());
    }

    @Test
    @DisplayName("Supercharger: an Edge reroll that fails again resolves the failure exactly once")
    void superchargerRerollFailsResolvesOnce() {
        Entity entity = unitWithEdge(true);
        when(entity.checkForSuperchargerFailure(any(), any())).thenReturn(true, true);

        assertTrue(gameManager.checkSuperchargerFailure(entity, mock(MovePath.class)));

        verify(entity, times(1)).resolveSuperchargerFailure(any(), any());
    }

    /**
     * Builds a mocked unit whose MASC Edge trigger is set as requested.
     */
    private Entity unitWithEdge(boolean mascTrigger) {
        Entity entity = mock(Entity.class);
        Crew crew = mock(Crew.class);
        PilotOptions crewOptions = mock(PilotOptions.class);
        lenient().when(crewOptions.intOption(OptionsConstants.EDGE)).thenReturn(1);
        lenient().when(crew.getOptions()).thenReturn(crewOptions);
        lenient().when(entity.getCrew()).thenReturn(crew);
        lenient().when(entity.shouldUseEdge(OptionsConstants.EDGE_WHEN_MASC_FAILS)).thenReturn(mascTrigger);
        return entity;
    }
}
