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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.CriticalSlot;
import megamek.common.GameBoardTestCase;
import megamek.common.Player;
import megamek.common.enums.MoveStepType;
import megamek.common.units.BipedMek;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.EntityMovementType;
import megamek.common.units.LandAirMek;
import megamek.common.units.Mek;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A standing `Mek with a destroyed gyro cannot walk, so it cannot flee either (issue #9940). It still may when it moves
 * on tracks or wheels, or is a Land-Air `Mek in fighter mode, the same exceptions the gyro rule makes for moving.
 */
class DestroyedGyroFleeTest extends GameBoardTestCase {

    static {
        initializeBoard("FLEE_EDGE", """
              size 1 3
              hex 0101 0 "" ""
              hex 0102 0 "" ""
              hex 0103 0 "" ""
              end""");
    }

    private static void setGyro(Mek mek, boolean isGyroDestroyed) {
        mek.setGyroType(Mek.GYRO_STANDARD);
        for (int slot = 3; slot <= 6; slot++) {
            CriticalSlot gyroSlot = new CriticalSlot(CriticalSlot.TYPE_SYSTEM, Mek.SYSTEM_GYRO);
            gyroSlot.setHit(isGyroDestroyed);
            gyroSlot.setDestroyed(isGyroDestroyed);
            mek.setCritical(Mek.LOC_CENTER_TORSO, slot, gyroSlot);
        }
    }

    /** Builds a standing Griffin-sized Mek on the board edge, owned by a player so the edge counts as a flee hex. */
    private BipedMek mekOnTheEdge(boolean isGyroDestroyed) {
        setBoard("FLEE_EDGE");
        Player owner = new Player(0, "Owner");
        getGame().addPlayer(0, owner);
        BipedMek mek = new BipedMek();
        mek.setOwner(owner);
        setGyro(mek, isGyroDestroyed);
        return mek;
    }

    @Test
    @DisplayName("A standing Mek with a working gyro may flee from the edge")
    void workingGyroMekCanFlee() {
        BipedMek mek = mekOnTheEdge(false);

        MovePath fleePath = getMovePathFor(mek, MoveStepType.FLEE);

        assertTrue(mek.canFlee(), "Control case: an undamaged Mek on the edge may flee");
        assertNotEquals(EntityMovementType.MOVE_ILLEGAL, fleePath.getLastStep().getMovementType(true),
              "Control case: the flee step is legal");
    }

    @Test
    @DisplayName("A standing Mek with a destroyed gyro cannot flee")
    void destroyedGyroMekCannotFlee() {
        BipedMek mek = mekOnTheEdge(true);

        MovePath fleePath = getMovePathFor(mek, MoveStepType.FLEE);

        assertFalse(mek.isProne(), "The Mek is standing, as one brought in already damaged can be");
        assertTrue(mek.getWalkMP() > 0, "A destroyed gyro does not lower walk MP, which is why it slipped through");
        assertTrue(mek.isHeldInPlaceByDestroyedGyro(), "The destroyed gyro holds the Mek in place");
        assertFalse(mek.canFlee(), "It cannot walk off the edge, so it cannot flee");
        assertEquals(EntityMovementType.MOVE_ILLEGAL, fleePath.getLastStep().getMovementType(true),
              "The flee step must be illegal");
    }

    @Test
    @DisplayName("A Mek with a destroyed gyro moving on tracks may still flee")
    void destroyedGyroMekOnTracksCanFlee() {
        BipedMek mek = mekOnTheEdge(true);

        getMovePathFor(mek, EntityMovementMode.TRACKED);

        assertFalse(mek.isHeldInPlaceByDestroyedGyro(), "Tracks do not need the gyro");
        assertTrue(mek.canFlee(), "A tracked Mek with a destroyed gyro can still move, so it can flee");
    }

    @Test
    @DisplayName("A Land-Air Mek in fighter mode is not held by a destroyed gyro, in Mek mode it is")
    void landAirMekFighterIsNotHeldByDestroyedGyro() {
        LandAirMek landAirMek = new LandAirMek(LandAirMek.GYRO_STANDARD, LandAirMek.COCKPIT_STANDARD,
              LandAirMek.LAM_STANDARD);
        setGyro(landAirMek, true);

        landAirMek.setConversionMode(LandAirMek.CONV_MODE_MEK);
        assertTrue(landAirMek.isHeldInPlaceByDestroyedGyro(), "In Mek mode it walks, so the gyro holds it");

        landAirMek.setConversionMode(LandAirMek.CONV_MODE_FIGHTER);
        assertFalse(landAirMek.isHeldInPlaceByDestroyedGyro(), "In fighter mode the gyro rule does not apply");
    }
}
