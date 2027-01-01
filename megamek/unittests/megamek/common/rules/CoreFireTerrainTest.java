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
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 */
package megamek.common.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;

import megamek.common.Hex;
import megamek.common.compute.Compute;
import megamek.common.rules.core.CoreRulesTerrain;
import megamek.common.rules.totalwarfare.TWRulesTerrain;
import megamek.common.weapons.ppc.clan.CLPlasmaCannon;
import megamek.common.weapons.ppc.innerSphere.ISHeavyPlasmaRifle;
import megamek.common.weapons.ppc.innerSphere.ISLightPlasmaRifle;
import megamek.common.weapons.ppc.innerSphere.ISPlasmaRifle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CoreFireTerrainTest {
    @ParameterizedTest
    @CsvSource(value = {
          "'', false",
          "'planted_fields:1', false",
          "'woods:1', true",
          "'jungle:1', true",
          "'woods:1;ice:1', false",
          "'woods:1;mud:1', false",
          "'woods:1;snow:1', false",
          "'jungle:1;swamp:1', false",
          "'building:1;ice:1;mud:1;snow:1;swamp:1', true"
    })
    void coreFlammability(String terrain, boolean expected) {
        assertEquals(expected, new CoreRulesTerrain().isFireIgnitable(new Hex(0, terrain, null)));
    }

    @Test
    void accidentalIgnitionRemainsAvailableOnlyForTotalWarfare() {
        assertFalse(new CoreRulesTerrain().allowsAccidentalFireIgnition());
        assertTrue(new TWRulesTerrain().allowsAccidentalFireIgnition());
        assertTrue(new TWRulesTerrain().isFireIgnitable(new Hex(0, "planted_fields:1", null)));
    }

    @Test
    void plasmaIgnitionUsesTheWeaponsHeatRoll() {
        CoreRulesTerrain rules = new CoreRulesTerrain();
        try (var dice = mockStatic(Compute.class, CALLS_REAL_METHODS)) {
            dice.when(Compute::d6).thenReturn(5);
            dice.when(() -> Compute.d6(2)).thenReturn(8);
            assertEquals(5, rules.fireIgnitionWeaponHeat(new ISPlasmaRifle()));
            assertEquals(3, rules.fireIgnitionWeaponHeat(new ISLightPlasmaRifle()));
            assertEquals(8, rules.fireIgnitionWeaponHeat(new ISHeavyPlasmaRifle()));
            assertEquals(8, rules.fireIgnitionWeaponHeat(new CLPlasmaCannon()));
        }
    }
}
