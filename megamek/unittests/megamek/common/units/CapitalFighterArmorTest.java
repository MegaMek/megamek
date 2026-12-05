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
package megamek.common.units;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for #9667: capital armor and Fatal Threshold as SO:AAR p.26 gives them. 116 armor is the book's own example (an
 * S-HA-OA Shade: capital armor 12, Fatal Threshold 3).
 */
class CapitalFighterArmorTest {

    @ParameterizedTest(name = "{0} armor is {1} capital armor")
    @DisplayName("Armor is divided by 10 and rounded to the nearest, with a minimum of 1")
    @CsvSource({ "116, 12", "58, 6", "55, 6", "54, 5", "5, 1", "4, 1", "1, 1", "0, 1" })
    void capitalArmorIsATenthWithAMinimumOfOne(int totalArmor, int expectedCapitalArmor) {
        assertEquals(expectedCapitalArmor, CapitalFighterArmor.capitalArmor(totalArmor, false));
    }

    @ParameterizedTest(name = "{0} capital armor is Fatal Threshold {1}")
    @DisplayName("Fatal Threshold is capital armor divided by 4, rounded up, with a minimum of 2")
    @CsvSource({ "12, 3", "13, 4", "8, 2", "6, 2", "1, 2" })
    void fatalThresholdIsAQuarterRoundedUpWithAMinimumOfTwo(int capitalArmor, int expectedThreshold) {
        assertEquals(expectedThreshold, CapitalFighterArmor.fatalThreshold(capitalArmor, false));
    }

    @ParameterizedTest(name = "{0} armor stays {1} with Aero Sanity")
    @DisplayName("Aero Sanity keeps the armor at standard scale")
    @CsvSource({ "116, 116", "58, 58", "0, 1" })
    void aeroSanityKeepsStandardScale(int totalArmor, int expectedCapitalArmor) {
        assertEquals(expectedCapitalArmor, CapitalFighterArmor.capitalArmor(totalArmor, true));
    }

    @ParameterizedTest(name = "{0} armor is Fatal Threshold {1} with Aero Sanity")
    @DisplayName("Aero Sanity has a minimum Fatal Threshold of 20")
    @CsvSource({ "116, 29", "58, 20" })
    void aeroSanityFatalThreshold(int capitalArmor, int expectedThreshold) {
        assertEquals(expectedThreshold, CapitalFighterArmor.fatalThreshold(capitalArmor, true));
    }
}
