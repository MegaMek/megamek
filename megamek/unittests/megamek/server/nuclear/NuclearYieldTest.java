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
package megamek.server.nuclear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.equipment.enums.NuclearBurstMode;
import org.junit.jupiter.api.Test;

/**
 * The Generic Nuclear Weapons Formulas (IO:AE p.171) and the Low-Altitude Table (TW p.81).
 */
class NuclearYieldTest {

    @Test
    void twentyKilotonGroundBurst() {
        // 200 x 20 = 4,000; 25 x cbrt(20) = 67.9, down to 67; 4,000 / 67 = 59.7, down to 59; crater 20^(1/4) = 2.1
        NuclearBlastProfile profile = NuclearYield.profile(20, NuclearBurstMode.GROUND);

        assertEquals(4_000, profile.impactDamage());
        assertEquals(67, profile.blastRadius());
        assertEquals(59, profile.damageReduction());
        assertEquals(134, profile.secondaryRadius());
        assertEquals(2, profile.craterDepth());
    }

    @Test
    void twentyKilotonAirBurst() {
        // Radius 67 x 1.33 = 89.1; drop 4,000 / 67 x 0.75 = 44.8; secondary 67 x 2.67 = 178.9; no crater
        NuclearBlastProfile profile = NuclearYield.profile(20, NuclearBurstMode.AIR);

        assertEquals(89, profile.blastRadius());
        assertEquals(44, profile.damageReduction());
        assertEquals(178, profile.secondaryRadius());
        assertEquals(0, profile.craterDepth());
    }

    @Test
    void fiveKilotonsGiveTheAlamoHeights() {
        // Secondary 42 x 2.67 = 112 hexes = 3,360 m: altitude 9; half of it, 1,680 m: altitude 8 (Alamo: 8 / 9)
        NuclearBlastProfile profile = NuclearYield.profile(5, NuclearBurstMode.GROUND);

        assertEquals(8, profile.blastHeight());
        assertEquals(9, profile.secondaryHeight());
    }

    @Test
    void fiftyKilotonsGiveTheSantaAnaHeights() {
        // Secondary 92 x 2.67 = 245 hexes = 7,350 m: altitude 10; 3,675 m: altitude 9 (Santa Ana: 9 / 10)
        NuclearBlastProfile profile = NuclearYield.profile(50, NuclearBurstMode.GROUND);

        assertEquals(9, profile.blastHeight());
        assertEquals(10, profile.secondaryHeight());
    }

    @Test
    void eliasSizedYieldMatchesTheTable() {
        // 0.05 kt: impact 10, radius 25 x 0.368 = 9.2, drop 10 / 9 = 1, secondary 18, no crater (Elias: 10, 9, 1, 18)
        NuclearBlastProfile profile = NuclearYield.profile(0.05, NuclearBurstMode.GROUND);

        assertEquals(10, profile.impactDamage());
        assertEquals(9, profile.blastRadius());
        assertEquals(1, profile.damageReduction());
        assertEquals(18, profile.secondaryRadius());
        assertEquals(0, profile.craterDepth());
    }

    @Test
    void lowAltitudeTableBands() {
        assertEquals(0, NuclearYield.altitudeFor(0));
        assertEquals(1, NuclearYield.altitudeFor(50));
        assertEquals(2, NuclearYield.altitudeFor(51));
        assertEquals(8, NuclearYield.altitudeFor(2_000));
        assertEquals(9, NuclearYield.altitudeFor(2_001));
        assertEquals(10, NuclearYield.altitudeFor(18_000));
        assertEquals(10, NuclearYield.altitudeFor(40_000), "the High Altitude Map reaches every altitude below it");
    }

    @Test
    void yieldMustBeInRange() {
        assertTrue(NuclearYield.isValidYield(0.01));
        assertTrue(NuclearYield.isValidYield(50_000));
        assertFalse(NuclearYield.isValidYield(0.001));
        assertFalse(NuclearYield.isValidYield(50_001));
        assertThrows(IllegalArgumentException.class, () -> NuclearYield.profile(0, NuclearBurstMode.GROUND));
    }

    @Test
    void handEnteredProfileStillBorrowsTheNearestWeaponsHeights() {
        // A custom 5,000-point device entered by hand takes the Alamo's 8 / 9
        NuclearBlastProfile profile = NuclearBlastProfile.custom(5_000, 23, 85, 1);

        assertEquals(8, profile.blastHeight());
        assertEquals(9, profile.secondaryHeight());
    }
}
