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
import megamek.common.equipment.enums.NuclearWeaponType;
import megamek.common.planetaryConditions.Atmosphere;
import org.junit.jupiter.api.Test;

/**
 * Blast geometry checked against the worked examples and the Standard Nuclear Weaponry Table of IO:AE 3rd printing,
 * pp. 164-165.
 */
class NuclearBlastProfileTest {

    @Test
    void typeIaEightHexesOutTakesSixty() {
        // IO:AE p.165: "a unit standing 8 hexes from the Ground Zero hex of a ground-bursting Type Ia nuclear weapon
        // would suffer 60 points of damage"
        NuclearBlastProfile profile = NuclearBlastProfile.groundBurst(NuclearWeaponType.DAVY_CROCKETT_I);

        assertEquals(100, profile.damageAt(0));
        assertEquals(60, profile.damageAt(8));
    }

    @Test
    void typeIIICraterShallowsOneLevelEveryTwoHexes() {
        // IO:AE p.164: a Type III reduces Ground Zero by 3 levels, 2 levels at 2 hexes, 1 level at 4 hexes, and is no
        // longer cratered at 6 hexes
        NuclearBlastProfile profile = NuclearBlastProfile.groundBurst(NuclearWeaponType.SANTA_ANA);
        int[] expectedDepths = { 3, 3, 2, 2, 1, 1, 0 };

        for (int distance = 0; distance < expectedDepths.length; distance++) {
            assertEquals(expectedDepths[distance], profile.craterDepthAt(distance), "depth at " + distance + " hexes");
        }
        assertEquals(6, profile.craterRadius());
    }

    @Test
    void alamoCraterIsOneLevelForTwoRings() {
        NuclearBlastProfile profile = NuclearBlastProfile.groundBurst(NuclearWeaponType.ALAMO);

        assertEquals(1, profile.craterDepthAt(0));
        assertEquals(1, profile.craterDepthAt(1));
        assertEquals(0, profile.craterDepthAt(2));
        assertEquals(2, profile.craterRadius());
    }

    @Test
    void santaAnaBlastReachesTheNinetyFirstRing() {
        // Blast radius 92, reduction 109: 10,000 - 91 x 109 = 81 damage at 91 hexes; at 92 hexes nothing is left
        int[] damages = NuclearBlastProfile.groundBurst(NuclearWeaponType.SANTA_ANA).blastDamageByDistance();

        assertEquals(92, damages.length);
        assertEquals(10_000, damages[0]);
        assertEquals(81, damages[91]);
    }

    @Test
    void alamoBlastReachesItsFullRadius() {
        // Blast radius 43, reduction 23: 1,000 - 43 x 23 = 11 damage at 43 hexes
        int[] damages = NuclearBlastProfile.groundBurst(NuclearWeaponType.ALAMO).blastDamageByDistance();

        assertEquals(44, damages.length);
        assertEquals(11, damages[43]);
    }

    @Test
    void peacemakerUsesThirdPrintingReduction() {
        // 3rd printing: reduction 504 per hex (HS:3070 used 505), blast radius 198
        NuclearBlastProfile profile = NuclearBlastProfile.groundBurst(NuclearWeaponType.PEACEMAKER);

        assertEquals(99_496, profile.damageAt(1));
        assertEquals(100_000 - (198 * 504), profile.damageAt(198));
        assertEquals(0, profile.damageAt(199));
        assertEquals(397, profile.secondaryRadius());
    }

    @Test
    void blastStopsWhereDamageRunsOut() {
        // Type Ib: 100 - 20 x 5 = 0 at the edge of its 20-hex radius, so the last damaging ring is 19
        int[] damages = NuclearBlastProfile.groundBurst(NuclearWeaponType.DAVY_CROCKETT_M).blastDamageByDistance();

        assertEquals(20, damages.length);
        assertEquals(5, damages[19]);
    }

    @Test
    void customProfileBlastLastsAsLongAsTheDamage() {
        NuclearBlastProfile profile = NuclearBlastProfile.custom(1_000, 23, 86, 1);

        assertEquals(43, profile.blastRadius());
        assertEquals(11, profile.damageAt(43));
        assertEquals(0, profile.damageAt(44));
    }

    @Test
    void customProfileTreatsZeroReductionAsOne() {
        NuclearBlastProfile profile = NuclearBlastProfile.custom(50, 0, 10, 0);

        assertEquals(1, profile.damageReduction());
        assertEquals(50, profile.blastRadius());
    }

    @Test
    void blastHeightComesFromTheTable() {
        assertEquals(6, NuclearBlastProfile.groundBurst(NuclearWeaponType.DAVY_CROCKETT_M).blastHeight());
        assertEquals(10, NuclearBlastProfile.groundBurst(NuclearWeaponType.PEACEMAKER).blastHeight());
    }

    @Test
    void customDeviceTakesTheBlastHeightOfTheClosestStandardWeapon() {
        // 5,000 is closer to the Alamo's 1,000 than to the Santa Ana's 10,000
        assertEquals(8, NuclearBlastProfile.custom(5_000, 50, 100, 0).blastHeight());
        assertEquals(10, NuclearBlastProfile.custom(1_000_000, 500, 400, 0).blastHeight());
    }

    @Test
    void secondaryHeightComesFromTheTable() {
        assertEquals(8, NuclearBlastProfile.groundBurst(NuclearWeaponType.DAVY_CROCKETT_M).secondaryHeight());
        assertEquals(9, NuclearBlastProfile.groundBurst(NuclearWeaponType.ALAMO).secondaryHeight());
        // A custom 5,000-point device is closest to the Alamo
        assertEquals(9, NuclearBlastProfile.custom(5_000, 50, 100, 0).secondaryHeight());
    }

    @Test
    void alamoAirBurstUsesTheAirColumnsAndMakesNoCrater() {
        // IO:AE p.164, Type II air burst: blast radius 58, reduction 18, secondary radius 114
        NuclearBlastProfile profile = NuclearBlastProfile.airBurst(NuclearWeaponType.ALAMO);

        assertTrue(profile.isAirBurst());
        assertEquals(58, profile.blastRadius());
        assertEquals(1_000 - (10 * 18), profile.damageAt(10));
        assertEquals(114, profile.secondaryRadius());
        assertEquals(0, profile.craterDepth());
        assertEquals(0, profile.craterRadius());
    }

    @Test
    void stukaExampleAirBurstFiguresMatch() {
        // IO:AE p.166 worked example: an air-burst Alamo has a blast radius of 58 and a reduction of 18
        NuclearBlastProfile profile = NuclearBlastProfile.of(NuclearWeaponType.ALAMO, NuclearBurstMode.AIR);

        assertEquals(58, profile.blastRadius());
        assertEquals(18, profile.damageReduction());
    }

    @Test
    void groundBurstIsTheDefault() {
        NuclearBlastProfile profile = NuclearBlastProfile.of(NuclearWeaponType.SANTA_ANA, NuclearBurstMode.GROUND);

        assertFalse(profile.isAirBurst());
        assertEquals(3, profile.craterDepth());
        assertEquals(NuclearBurstMode.GROUND, new NuclearBlastProfile(100, 5, 20, 40, 0).burstMode());
    }

    @Test
    void davyCrockettCannotAirBurst() {
        assertThrows(IllegalArgumentException.class,
              () -> NuclearBlastProfile.airBurst(NuclearWeaponType.DAVY_CROCKETT_M));
    }

    @Test
    void customAirBurstIgnoresItsCraterDepth() {
        NuclearBlastProfile profile = NuclearBlastProfile.custom(1_000, 18, 114, 1, NuclearBurstMode.AIR);

        assertTrue(profile.isAirBurst());
        assertEquals(0, profile.craterDepth());
    }

    @Test
    void profileWithoutAModeIsAGroundBurst() {
        // A save made before burst modes existed rebuilds the record with a null mode
        NuclearBlastProfile profile = new NuclearBlastProfile(1_000, 23, 43, 85, 1, null);

        assertEquals(NuclearBurstMode.GROUND, profile.burstMode());
        assertEquals(1, profile.craterDepth());
    }

    @Test
    void alamoAirBurstThreeLowAltitudeHexesFromAStukaDeals541() {
        // IO:AE p.166: 58 / 17 = 3.41, rounded up to 4 hexes; 3 x 8.5 x 18 = 459, and 1,000 - 459 = 541
        NuclearBlastProfile profile = NuclearBlastProfile.airBurst(NuclearWeaponType.ALAMO);

        assertEquals(4, profile.lowAltitudeRadius());
        assertEquals(541, profile.lowAltitudeDamageAt(3));
    }

    @Test
    void sameLowAltitudeHexCountsAsHalfAHexAway() {
        // 0.5 x 8.5 x 18 = 76.5, rounded up to 77
        assertEquals(923, NuclearBlastProfile.airBurst(NuclearWeaponType.ALAMO).lowAltitudeDamageAt(0));
    }

    @Test
    void lowAltitudeBlastStopsAtItsRadius() {
        NuclearBlastProfile profile = NuclearBlastProfile.airBurst(NuclearWeaponType.ALAMO);

        assertEquals(1_000 - 612, profile.lowAltitudeDamageAt(4), "4 x 8.5 x 18 = 612");
        assertEquals(0, profile.lowAltitudeDamageAt(5), "beyond the 4-hex radius");
    }

    @Test
    void groundBurstUsesItsOwnRadiusButTheAirBurstDamageReduction() {
        // The radius follows the detonation type (43 / 17 rounds up to 3); the reduction is the air-burst 18
        NuclearBlastProfile profile = NuclearBlastProfile.groundBurst(NuclearWeaponType.ALAMO);

        assertEquals(3, profile.lowAltitudeRadius());
        assertEquals(18, profile.lowAltitudeDamageReduction());
        assertEquals(541, profile.lowAltitudeDamageAt(3));
    }

    @Test
    void davyCrockettUsesItsGroundFigures() {
        // No air-burst figures: 20 / 17 rounds up to 2 hexes, and 1 x 8.5 x 5 = 42.5 rounds up to 43
        NuclearBlastProfile profile = NuclearBlastProfile.groundBurst(NuclearWeaponType.DAVY_CROCKETT_M);

        assertEquals(2, profile.lowAltitudeRadius());
        assertEquals(5, profile.lowAltitudeDamageReduction());
        assertEquals(57, profile.lowAltitudeDamageAt(1));
    }

    @Test
    void secondaryRadiusOnTheLowAltitudeMapIsAlsoDividedBy17() {
        // 114 / 17 = 6.7, rounded up to 7
        assertEquals(7, NuclearBlastProfile.airBurst(NuclearWeaponType.ALAMO).lowAltitudeSecondaryRadius());
    }

    @Test
    void customDeviceUsesTheReductionTheGameMasterEntered() {
        // 1,000 / 20 matches no standard weapon, so there is no air-burst figure to borrow
        NuclearBlastProfile profile = NuclearBlastProfile.custom(1_000, 20, 85, 1);

        assertEquals(20, profile.lowAltitudeDamageReduction());
    }

    @Test
    void atmosphereMultipliesTheDamageReduction() {
        // Alternative Environments Table, IO:AE p.167; fractions round up (23 x 0.67 = 15.41 becomes 16)
        NuclearBlastProfile alamo = NuclearBlastProfile.groundBurst(NuclearWeaponType.ALAMO);

        assertEquals(23, alamo.inAtmosphere(Atmosphere.STANDARD).effectiveDamageReduction());
        assertEquals(230, alamo.inAtmosphere(Atmosphere.VACUUM).effectiveDamageReduction());
        assertEquals(69, alamo.inAtmosphere(Atmosphere.TRACE).effectiveDamageReduction());
        assertEquals(35, alamo.inAtmosphere(Atmosphere.THIN).effectiveDamageReduction());
        assertEquals(16, alamo.inAtmosphere(Atmosphere.HIGH).effectiveDamageReduction());
        assertEquals(12, alamo.inAtmosphere(Atmosphere.VERY_HIGH).effectiveDamageReduction());
        assertEquals(23, alamo.inAtmosphere(null).effectiveDamageReduction());
    }

    @Test
    void vacuumBlastFadesOutAfterFourHexes() {
        // In vacuum an Alamo loses 230 a hex: 1,000 - 4 x 230 = 80 at 4 hexes, nothing at 5
        NuclearBlastProfile vacuum = NuclearBlastProfile.groundBurst(NuclearWeaponType.ALAMO)
              .inAtmosphere(Atmosphere.VACUUM);

        assertEquals(80, vacuum.damageAt(4));
        assertEquals(0, vacuum.damageAt(5));
        assertEquals(5, vacuum.blastDamageByDistance().length);
    }

    @Test
    void profileWithoutAnAtmosphereFactorUsesAStandardAtmosphere() {
        // A profile saved before the atmosphere counted reads back with a factor of 0
        NuclearBlastProfile oldSave = new NuclearBlastProfile(1_000, 23, 43, 85, 1, NuclearBurstMode.GROUND, 0);

        assertEquals(23, oldSave.effectiveDamageReduction());
        assertEquals(770, oldSave.damageAt(10));
    }

    @Test
    void underwaterGroundBurstHalvesTheReductionAndCountsDepth() {
        // Alternative Environments Table, IO:AE p.167. Depth 2, 10 hexes: 1,000 - (10 x 23 / 2 = 115) = 885.
        // Depth 5 adds a hex: 1,000 - (11 x 23 / 2 = 126.5, rounded up to 127) = 873.
        NuclearBlastProfile alamo = NuclearBlastProfile.groundBurst(NuclearWeaponType.ALAMO);

        assertEquals(885, alamo.underwaterDamageAt(10, 2));
        assertEquals(873, alamo.underwaterDamageAt(10, 5));
        assertEquals(0, alamo.underwaterDamageAt(44, 2), "outside the blast radius");
    }
    @Test
    void lowAltitudeDamageReductionFollowsTheAtmosphere() {
        // An Alamo ground burst borrows the air-burst 18 on the Low-Altitude Map; vacuum multiplies it by 10
        NuclearBlastProfile vacuum = NuclearBlastProfile.groundBurst(NuclearWeaponType.ALAMO)
              .inAtmosphere(Atmosphere.VACUUM);

        assertEquals(180, vacuum.lowAltitudeDamageReduction());
        assertEquals(1_000 - 765, vacuum.lowAltitudeDamageAt(0), "0.5 x 8.5 x 180 = 765");
    }
}
