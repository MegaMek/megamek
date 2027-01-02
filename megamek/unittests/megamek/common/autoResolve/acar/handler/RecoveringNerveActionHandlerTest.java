/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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


package megamek.common.autoResolve.acar.handler;

import static megamek.common.autoResolve.acar.AcarTestSupport.element;
import static megamek.common.autoResolve.acar.AcarTestSupport.formation;
import static megamek.common.autoResolve.acar.AcarTestSupport.managerOf;
import static megamek.common.autoResolve.acar.AcarTestSupport.rollOf;
import static megamek.common.autoResolve.acar.AcarTestSupport.simulationWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mockStatic;

import megamek.common.autoResolve.acar.SimulationContext;
import megamek.common.autoResolve.acar.action.RecoveringNerveAction;
import megamek.common.autoResolve.component.Formation;
import megamek.common.compute.Compute;
import megamek.common.rolls.Roll;
import megamek.common.strategicBattleSystems.SBFFormation.MoraleStatus;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * Recovering nerve is rolled like a morale check: the roll succeeds when it equals or exceeds the target number, and a
 * success improves morale by one level (Interstellar Operations: BattleForce p.174).
 */
class RecoveringNerveActionHandlerTest {

    /** A Regular formation: morale value 3 + skill 4, less 1 for its experience, so it needs a 6. */
    private static final int REGULAR_TARGET_NUMBER = 6;

    private static MoraleStatus moraleAfterRolling(MoraleStatus before, int roll) {
        Formation formation = formation(1, 10, element(5, 3, 2));
        formation.setMoraleStatus(before);
        SimulationContext game = simulationWith(2, formation);
        Roll rolled = rollOf(roll);
        try (MockedStatic<Compute> dice = mockStatic(Compute.class)) {
            dice.when(() -> Compute.rollD6(2)).thenReturn(rolled);
            new RecoveringNerveActionHandler(new RecoveringNerveAction(1), managerOf(game)).handle();
        }
        return formation.moraleStatus();
    }

    @Test
    void aRollThatMeetsTheTargetNumberImprovesMoraleByOneLevel() {
        assertEquals(MoraleStatus.NORMAL, moraleAfterRolling(MoraleStatus.SHAKEN, REGULAR_TARGET_NUMBER));
        assertEquals(MoraleStatus.UNSTEADY, moraleAfterRolling(MoraleStatus.BROKEN, 12));
    }

    @Test
    void aRollBelowTheTargetNumberLeavesMoraleAsItWas() {
        assertEquals(MoraleStatus.SHAKEN, moraleAfterRolling(MoraleStatus.SHAKEN, REGULAR_TARGET_NUMBER - 1));
        assertEquals(MoraleStatus.ROUTED, moraleAfterRolling(MoraleStatus.ROUTED, 2));
    }

    @Test
    void aFormationWithNormalMoraleHasNothingToRecover() {
        assertEquals(MoraleStatus.NORMAL, moraleAfterRolling(MoraleStatus.NORMAL, 2));
    }
}
