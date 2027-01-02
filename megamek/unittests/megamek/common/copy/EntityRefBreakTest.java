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


package megamek.common.copy;

import static megamek.testUtilities.MMTestUtilities.getEntityForUnitTesting;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;

import megamek.common.equipment.EquipmentType;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A copy of an entity carries its present state and shares nothing with the original.
 */
public class EntityRefBreakTest {

    /** A Mek that cannot be serialized, so it cannot be copied. */
    public static class UncopiableMek extends BipedMek {
        @SuppressWarnings("unused")
        private final Object notSerializable = new Object();
    }

    @BeforeAll
    static void setupClass() {
        EquipmentType.initializeTypes();
    }

    @Test
    void theCopyKeepsTheDamageAndCrewOfTheOriginalAndLeavesItUntouched() {
        Entity original = getEntityForUnitTesting("Enforcer III ENF-6M", false);
        assertNotNull(original);
        original.setId(7);
        original.setCrew(new Crew(CrewType.SINGLE));
        original.getCrew().setHits(2, 0);
        original.setArmor(1, Mek.LOC_CENTER_TORSO);

        Entity copy = new EntityRefBreak(original).copy();

        assertNotNull(copy);
        assertNotSame(original, copy);
        assertNotSame(original.getCrew(), copy.getCrew());
        assertEquals(7, copy.getId());
        assertEquals(1, copy.getArmor(Mek.LOC_CENTER_TORSO));
        assertEquals(2, copy.getCrew().getHits(0));

        copy.setArmor(0, Mek.LOC_CENTER_TORSO);
        assertEquals(1, original.getArmor(Mek.LOC_CENTER_TORSO), "damage to the copy stays on the copy");
    }

    @Test
    void anEntityThatCannotBeCopiedGivesNull() {
        assertNull(new EntityRefBreak(new UncopiableMek()).copy());
    }
}
