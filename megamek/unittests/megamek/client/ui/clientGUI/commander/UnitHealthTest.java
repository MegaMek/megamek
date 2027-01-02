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
package megamek.client.ui.clientGUI.commander;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import megamek.common.units.Entity;
import org.junit.jupiter.api.Test;

/**
 * The health bar under each of the player's units: how much armor and structure is left, and the colour for it.
 */
class UnitHealthTest {

    private static Entity unit(int armor, int startArmor, int internal, int startInternal) {
        Entity unit = mock(Entity.class);
        when(unit.getTotalArmor()).thenReturn(armor);
        when(unit.getTotalOArmor()).thenReturn(startArmor);
        when(unit.getTotalInternal()).thenReturn(internal);
        when(unit.getTotalOInternal()).thenReturn(startInternal);
        return unit;
    }

    @Test
    void anUnhurtUnitIsFullAndGreen() {
        double fraction = UnitHealth.fraction(unit(152, 152, 91, 91));

        assertEquals(1.0, fraction, 1e-9);
        assertEquals(UnitHealth.Band.HEALTHY, UnitHealth.band(fraction));
    }

    @Test
    void armorAndStructureLostShortenTheBar() {
        // 100 of 200 armor and 50 of 100 structure left: half
        double fraction = UnitHealth.fraction(unit(100, 200, 50, 100));

        assertEquals(0.5, fraction, 1e-9);
        assertEquals(UnitHealth.Band.WOUNDED, UnitHealth.band(fraction));
    }

    @Test
    void aBadlyHurtUnitIsRed() {
        assertEquals(UnitHealth.Band.CRITICAL, UnitHealth.band(UnitHealth.fraction(unit(10, 200, 40, 100))));
    }

    @Test
    void aDestroyedUnitIsEmpty() {
        Entity wreck = unit(50, 200, 20, 100);
        when(wreck.isDestroyed()).thenReturn(true);

        assertEquals(0.0, UnitHealth.fraction(wreck), 1e-9);
    }

    @Test
    void negativeArmorValuesCountAsNone() {
        // destroyed locations report armor as a negative marker
        assertEquals(0.25, UnitHealth.fraction(unit(-1, 100, 25, 0)), 1e-9);
    }
}
