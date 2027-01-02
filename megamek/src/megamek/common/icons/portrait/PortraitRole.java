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
package megamek.common.icons.portrait;

import jakarta.annotation.Nullable;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.units.Aero;
import megamek.common.units.ConvFighter;
import megamek.common.units.Dropship;
import megamek.common.units.Entity;
import megamek.common.units.Infantry;
import megamek.common.units.Jumpship;
import megamek.common.units.LandAirMek;
import megamek.common.units.ProtoMek;
import megamek.common.units.SmallCraft;

/**
 * The jobs that decide which uniforms and backgrounds suit a portrait. The label is the text used in the portrait part
 * tables, and matches the folder names of the installed portraits.
 */
public enum PortraitRole {
    MEKWARRIOR("MekWarrior"),
    LAM_PILOT("LAM Pilot"),
    PROTOMEK_PILOT("ProtoMek Pilot"),
    VEHICLE_CREW("Vehicle Crew"),
    AEROSPACE_PILOT("Aerospace Pilot"),
    CONVENTIONAL_AIRCRAFT_CREW("Conventional Aircraft Crew"),
    BATTLE_ARMOR_PILOT("Battle Armor Pilot"),
    ELEMENTAL("Elemental"),
    SOLDIER("Soldier"),
    VESSEL_PILOT("Vessel Pilot"),
    VESSEL_GUNNER("Vessel Gunner"),
    VESSEL_CREW("Vessel Crewmember"),
    HYPERSPACE_NAVIGATOR("Hyperspace Navigator"),
    MEK_TECH("MekTech"),
    MECHANIC("Mechanic"),
    AERO_TEK("AeroTek"),
    BATTLE_ARMOR_TECH("Battle Armor Tech"),
    ASTECH("Astech"),
    DOCTOR("Doctor"),
    MEDIC("Medic"),
    ADMINISTRATOR("Administrator"),
    CIVILIAN("Civilian");

    private final String label;

    PortraitRole(String label) {
        this.label = label;
    }

    /**
     * @return the name of this role in the portrait part tables and in lists shown to the player
     */
    public String getLabel() {
        return label;
    }

    static @Nullable PortraitRole fromLabel(String label) {
        for (PortraitRole role : values()) {
            if (role.label.equalsIgnoreCase(label.trim())) {
                return role;
            }
        }
        return null;
    }

    /**
     * @param entity a unit
     *
     * @return the role of the people who crew that unit
     */
    public static PortraitRole forCrewOf(Entity entity) {
        // Order matters: the more specific unit types come before the types they extend.
        if (entity instanceof ProtoMek) {
            return PROTOMEK_PILOT;
        } else if (entity instanceof LandAirMek) {
            return LAM_PILOT;
        } else if (entity instanceof BattleArmor) {
            return entity.isClan() ? ELEMENTAL : BATTLE_ARMOR_PILOT;
        } else if (entity instanceof Infantry) {
            return SOLDIER;
        } else if ((entity instanceof Jumpship) || (entity instanceof Dropship) || (entity instanceof SmallCraft)) {
            return VESSEL_PILOT;
        } else if (entity instanceof ConvFighter) {
            return CONVENTIONAL_AIRCRAFT_CREW;
        } else if (entity instanceof Aero) {
            return AEROSPACE_PILOT;
        }
        // vehicles, and buildings with weapons
        return entity.isMek() ? MEKWARRIOR : VEHICLE_CREW;
    }
}
