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
package megamek.common.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.client.generator.TeamLoadOutGenerator;
import megamek.common.SimpleTechLevel;
import megamek.common.enums.TechRating;
import megamek.common.equipment.AmmoType.AmmoTypeEnum;
import megamek.common.equipment.AmmoType.Munitions;
import megamek.common.equipment.enums.BombType.BombTypeEnum;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Nuclear ammo is what the nuclear weapons game option controls. Davy Crockett-M rounds count as nuclear even though
 * they are a munition of ordinary Long Tom ammo and carry no nuclear flag.
 */
class NuclearAmmoTest {

    @BeforeAll
    static void beforeAll() {
        EquipmentType.initializeTypes();
    }

    private static AmmoType longTomMunition(Munitions munition) {
        for (AmmoType ammoType : AmmoType.getMunitionsFor(AmmoTypeEnum.LONG_TOM)) {
            if (ammoType.getMunitionType().contains(munition)) {
                return ammoType;
            }
        }
        return null;
    }

    private static boolean legalForLoadOut(AmmoType ammoType, boolean allowNukes) {
        return TeamLoadOutGenerator.checkLegality(ammoType, "FS", "IS", true, 3150, SimpleTechLevel.UNOFFICIAL,
              false, true, allowNukes);
    }

    @Test
    void davyCrockettRoundsAreNuclear() {
        AmmoType davyCrockett = longTomMunition(Munitions.M_DAVY_CROCKETT_M);
        assertNotNull(davyCrockett, "Long Tom has a Davy Crockett-M munition");
        assertFalse(davyCrockett.hasFlag(AmmoType.F_NUCLEAR), "the round carries no nuclear flag");
        assertTrue(davyCrockett.isNuclear());
    }

    @Test
    void nuclearCapitalMissilesAreNuclear() {
        assertTrue(((AmmoType) EquipmentType.get("Ammo Alamo")).isNuclear());
    }

    @Test
    void standardArtilleryIsNotNuclear() {
        assertFalse(longTomMunition(Munitions.M_STANDARD).isNuclear());
    }

    @Test
    void loadOutGeneratorLeavesDavyCrockettOutWhenNukesAreOff() {
        AmmoType davyCrockett = longTomMunition(Munitions.M_DAVY_CROCKETT_M);
        assertFalse(legalForLoadOut(davyCrockett, false), "nuclear weapons off: not loaded");
        assertTrue(legalForLoadOut(davyCrockett, true), "nuclear weapons on: may be loaded");
    }
    @Test
    void nuclearWeaponsHaveNoBattleValue() {
        // IO:AE p.160: nuclear weapons receive no Battle Value
        String[] nuclearAmmo = { "Ammo Alamo", "Ammo Santa Ana", "Ammo AR10 Santa Ana", "Ammo Peacemaker",
              "Ammo AR10 Peacemaker" };
        for (String internalName : nuclearAmmo) {
            assertEquals(0.0, EquipmentType.get(internalName).getBV(null), internalName);
        }
        assertEquals(0.0, EquipmentType.get(BombTypeEnum.ALAMO.getInternalName()).getBV(null), "Alamo bomb");

        AmmoType davyCrockett = longTomMunition(Munitions.M_DAVY_CROCKETT_M);
        davyCrockett.updateBV();
        assertEquals(0.0, davyCrockett.getBV(null), "Davy Crockett-M round");
    }

    @Test
    void oldSantaAnnaNamesStillFindTheAmmo() {
        // Saved units and MUL files written before the rename name the ammo "Santa Anna"
        EquipmentType santaAna = EquipmentType.get("Ammo Santa Ana");
        assertEquals("Santa Ana Ammo", santaAna.getName());
        assertSame(santaAna, EquipmentType.get("Ammo Santa Anna"));
        assertSame(EquipmentType.get("Ammo AR10 Santa Ana"), EquipmentType.get("Ammo AR10 Santa Anna"));
    }

    @Test
    void techDataFollowsTheAlternateErasTable() {
        // IO:AE p.57: Type Ib/Davy Crockett-M IS/E 2480 (TH); Type II/Alamo IS/E 2200 (TA)
        AmmoType davyCrockett = longTomMunition(Munitions.M_DAVY_CROCKETT_M);
        assertEquals(TechRating.E, davyCrockett.getTechRating());
        assertEquals(2480, davyCrockett.getPrototypeDate());
        EquipmentType alamoWeapon = EquipmentType.get(BombTypeEnum.ALAMO.getWeaponName());
        assertEquals(TechRating.E, alamoWeapon.getTechRating());
        assertEquals(2200, alamoWeapon.getPrototypeDate());
    }

    @Test
    void nuclearAmmoExplodesAsItsCarrierMissile() {
        // IO:AE pp.169-170: an ammo critical never sets off the warhead
        assertEquals(4, AmmoMounted.conventionalCarrierDamage((AmmoType) EquipmentType.get("Ammo Peacemaker")));
        assertEquals(4, AmmoMounted.conventionalCarrierDamage((AmmoType) EquipmentType.get("Ammo AR10 Peacemaker")));
        assertEquals(3, AmmoMounted.conventionalCarrierDamage((AmmoType) EquipmentType.get("Ammo Santa Ana")));
        assertEquals(2, AmmoMounted.conventionalCarrierDamage((AmmoType) EquipmentType.get("Ammo Alamo")));
    }
}
