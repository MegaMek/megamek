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
package megamek.common.jacksonAdapters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import megamek.common.CriticalSlot;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.Test;

/**
 * A V2 scenario unit can start with critical hits, given as slot numbers under {@code crits:}. A hit on a system slot
 * other than the engine (life support, sensors, gyro, actuators) used to stop the scenario from loading, because such
 * a slot has no equipment mounted in it.
 */
class EntityDeserializerCritsTest {

    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());
    private static final String ATLAS = "fullname: Atlas AS7-D\n";

    @Test
    void criticalHitOnASystemSlotMarksTheSlotHit() throws Exception {
        Entity plainAtlas = readUnit(ATLAS);
        CriticalSlot lifeSupport = plainAtlas.getCritical(Mek.LOC_HEAD, 0);
        assertEquals(CriticalSlot.TYPE_SYSTEM, lifeSupport.getType(), "head slot 1 of an Atlas is life support");

        Entity atlas = readUnit(ATLAS + "crits:\n  HD: 1\n");

        assertTrue(atlas.getCritical(Mek.LOC_HEAD, 0).isHit());
    }

    @Test
    void criticalHitOnAnEquipmentSlotStillDestroysTheEquipment() throws Exception {
        Entity plainAtlas = readUnit(ATLAS);
        int equipmentSlot = firstEquipmentSlot(plainAtlas, Mek.LOC_LEFT_TORSO);

        Entity atlas = readUnit(ATLAS + "crits:\n  LT: " + (equipmentSlot + 1) + "\n");

        CriticalSlot hitSlot = atlas.getCritical(Mek.LOC_LEFT_TORSO, equipmentSlot);
        assertTrue(hitSlot.isHit());
        assertTrue(hitSlot.getMount().isDestroyed());
    }

    @Test
    void criticalHitOnAnEmptySlotStillStopsTheLoad() {
        // slot 12 of an Atlas head does not exist; the head has 6 slots
        assertThrows(Exception.class, () -> readUnit(ATLAS + "crits:\n  HD: 12\n"));
    }

    private int firstEquipmentSlot(Entity entity, int location) {
        for (int slot = 0; slot < entity.getNumberOfCriticalSlots(location); slot++) {
            CriticalSlot criticalSlot = entity.getCritical(location, slot);
            if ((criticalSlot != null) && (criticalSlot.getMount() != null)) {
                return slot;
            }
        }
        throw new IllegalStateException("No equipment slot in location " + location + " of " + entity);
    }

    private Entity readUnit(String yaml) throws Exception {
        return YAML_MAPPER.readValue(yaml, Entity.class);
    }
}
