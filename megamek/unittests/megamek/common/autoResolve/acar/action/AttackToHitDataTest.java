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


package megamek.common.autoResolve.acar.action;

import static megamek.common.autoResolve.acar.AcarTestSupport.element;
import static megamek.common.autoResolve.acar.AcarTestSupport.formation;
import static megamek.common.autoResolve.acar.AcarTestSupport.simulationWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

import megamek.common.alphaStrike.ASRange;
import megamek.common.autoResolve.component.Formation;
import megamek.common.strategicBattleSystems.SBFFormation.MoraleStatus;
import org.junit.jupiter.api.Test;

/**
 * The to-hit number is what 2D6 must equal or exceed, so a negative modifier makes the attack easier. A demoralized
 * target is easier to hit: Shaken -1, Broken -2, Routed -3 (Interstellar Operations: BattleForce p.170).
 */
class AttackToHitDataTest {

    private static int toHitAgainstTargetWith(MoraleStatus targetMorale) {
        Formation attacker = formation(1, 10, element(5, 3, 2));
        Formation target = formation(2, 10, element(5, 3, 2));
        target.setMoraleStatus(targetMorale);
        var attack = new StandardUnitAttack(1, 0, 2, ASRange.SHORT);
        return AttackToHitData.compileToHit(simulationWith(2, attacker, target), attack).getValue();
    }

    @Test
    void aDemoralizedTargetIsEasierToHit() {
        int steady = toHitAgainstTargetWith(MoraleStatus.NORMAL);

        assertEquals(steady - 1, toHitAgainstTargetWith(MoraleStatus.SHAKEN));
        assertEquals(steady - 1, toHitAgainstTargetWith(MoraleStatus.UNSTEADY), "no such level in the rules: as Shaken");
        assertEquals(steady - 2, toHitAgainstTargetWith(MoraleStatus.BROKEN));
        assertEquals(steady - 3, toHitAgainstTargetWith(MoraleStatus.ROUTED));
    }
}
