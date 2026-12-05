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
package megamek.common.moves;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.CriticalSlot;
import megamek.common.GameBoardTestCase;
import megamek.common.enums.MoveStepType;
import megamek.common.units.BipedMek;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Mek;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A `Mek with a destroyed gyro may still walk on from the map edge, but cannot move on from its entry hex (issue
 * 9901). Before the fix the walk-on step itself was illegal, so the client dropped it and the unit never arrived.
 */
class WalkOnDestroyedGyroTest extends GameBoardTestCase {

    static {
        initializeBoard("FLAT_COLUMN", """
              size 1 3
              hex 0101 0 "" ""
              hex 0102 0 "" ""
              hex 0103 0 "" ""
              end""");
    }

    private static BipedMek mekWithGyro(boolean isGyroDestroyed) {
        BipedMek mek = new BipedMek();
        mek.setGyroType(Mek.GYRO_STANDARD);
        for (int slot = 3; slot <= 6; slot++) {
            CriticalSlot gyroSlot = new CriticalSlot(CriticalSlot.TYPE_SYSTEM, Mek.SYSTEM_GYRO);
            gyroSlot.setHit(isGyroDestroyed);
            gyroSlot.setDestroyed(isGyroDestroyed);
            mek.setCritical(Mek.LOC_CENTER_TORSO, slot, gyroSlot);
        }
        return mek;
    }

    @Test
    @DisplayName("A Mek with a destroyed gyro may still walk on to its entry hex")
    void destroyedGyroMekCanWalkOn() {
        setBoard("FLAT_COLUMN");
        BipedMek mek = mekWithGyro(true);

        MovePath movePath = getMovePathFor(mek, MoveStepType.DEPLOY);

        assertTrue(mek.isGyroDestroyed(), "The test Mek should have a destroyed gyro");
        assertNotEquals(EntityMovementType.MOVE_ILLEGAL, movePath.getLastStep().getMovementType(true),
              "Walking on must stay legal, or the client drops the step and the unit never arrives");
        MovePath sentPath = movePath.clone();
        sentPath.clipToPossible();
        assertEquals(1, sentPath.length(), "The walk-on step must survive the clip the client makes before sending");
    }

    @Test
    @DisplayName("A Mek with a destroyed gyro cannot move on after walking on")
    void destroyedGyroMekCannotMoveAfterWalkingOn() {
        setBoard("FLAT_COLUMN");

        MovePath movePath = getMovePathFor(mekWithGyro(true), MoveStepType.DEPLOY, MoveStepType.FORWARDS);

        assertEquals(EntityMovementType.MOVE_ILLEGAL, movePath.getLastStep().getMovementType(true),
              "Only the walk-on step is exempt; the gyro rule still stops every step after it");
    }

    @Test
    @DisplayName("A Mek with a working gyro may walk on and keep moving")
    void workingGyroMekCanMoveAfterWalkingOn() {
        setBoard("FLAT_COLUMN");

        MovePath movePath = getMovePathFor(mekWithGyro(false), MoveStepType.DEPLOY, MoveStepType.FORWARDS);

        assertNotEquals(EntityMovementType.MOVE_ILLEGAL, movePath.getLastStep().getMovementType(true),
              "Control case: without gyro damage the step after walking on is legal");
    }
}
