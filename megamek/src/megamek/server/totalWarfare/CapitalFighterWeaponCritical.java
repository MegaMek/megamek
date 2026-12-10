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
package megamek.server.totalWarfare;

import java.util.List;

import megamek.common.CriticalSlot;
import megamek.common.Report;
import megamek.common.equipment.MiscMounted;
import megamek.common.equipment.MiscType;
import megamek.common.equipment.Mounted;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.units.Aero;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.FighterSquadron;
import megamek.logging.MMLogger;

/**
 * Applies a Weapon critical hit to one capital fighter, alone or in a squadron (SO:AAR p.30-31). Only the fighter that
 * was hit loses weapons:
 * <ul>
 *     <li>Nose or Aft: its weapon groups in that arc are destroyed.</li>
 *     <li>Wing: the first hit halves its wing weapon groups (rounded down); its second wing hit destroys them.</li>
 * </ul>
 * The damage goes on the fighter's own weapon groups. A squadron rebuilds its groups from its fighters' groups, so the
 * squadron is rebuilt straight away and the damage lasts.
 */
final class CapitalFighterWeaponCritical {
    private static final MMLogger LOGGER = MMLogger.create(CapitalFighterWeaponCritical.class);

    private CapitalFighterWeaponCritical() {}

    /**
     * Applies the critical hit and returns the report line for it.
     *
     * @param game         the game
     * @param fighter      the capital fighter that took the critical hit; not a squadron
     * @param critLocation the location hit: {@link Aero#LOC_NOSE}, a wing, {@link Aero#LOC_AFT} or
     *                     {@link Aero#LOC_FUSELAGE}
     *
     * @return the report naming the fighter and the arc hit
     */
    static Report apply(Game game, Aero fighter, int critLocation) {
        boolean isWingHit = (critLocation == Aero.LOC_LEFT_WING) || (critLocation == Aero.LOC_RIGHT_WING);
        int groupLocation = isWingHit ? Aero.LOC_WINGS : critLocation;
        boolean destroysGroups = isWingHit ? fighter.areWingsHit() : isArcDestroyed(critLocation);
        if (isWingHit) {
            fighter.setWingsHit(true);
        }

        int changedGroups = 0;
        for (WeaponMounted group : fighter.getWeaponGroupList()) {
            if (group.getLocation() != groupLocation) {
                continue;
            }
            if (destroysGroups) {
                group.setHit(true);
            } else {
                group.setNWeapons(group.getNWeapons() / 2);
            }
            changedGroups++;
        }

        // Mark the fighter's own weapons and equipment too, so the damage is kept after the game (MekHQ)
        List<Integer> damagedLocations = (isWingHit && destroysGroups)
              ? List.of(Aero.LOC_LEFT_WING, Aero.LOC_RIGHT_WING)
              : List.of(critLocation);
        for (int location : damagedLocations) {
            damageEquipmentAt(fighter, location);
        }

        if (game.getEntity(fighter.getTransportId()) instanceof FighterSquadron squadron) {
            squadron.updateWeaponGroups();
            squadron.updateSensors();
        }

        LOGGER.debug("[CapitalFighterCrit] {}: weapon critical in the {}, {} {} weapon group(s)",
              fighter.getShortName(),
              fighter.getLocationName(groupLocation),
              destroysGroups ? "destroyed" : "halved",
              changedGroups);

        Report report = new Report(9152);
        report.subject = fighter.getId();
        report.add(fighter.getLocationName(groupLocation));
        return report;
    }

    /**
     * @return {@code true} if a weapon critical in this location destroys the arc's weapons outright (Nose and Aft);
     *       other non-wing locations halve them, as before
     */
    private static boolean isArcDestroyed(int critLocation) {
        return (critLocation == Aero.LOC_NOSE) || (critLocation == Aero.LOC_AFT);
    }

    private static void damageEquipmentAt(Aero fighter, int location) {
        if (fighter instanceof AeroSpaceFighter aerospaceFighter) {
            aerospaceFighter.damageLocation(location);
        }
        // ECM and BAP in the location are lost as well
        for (MiscMounted misc : fighter.getMisc()) {
            boolean isSensorOrEcm = misc.getType().hasFlag(MiscType.F_ECM)
                  || misc.getType().hasFlag(MiscType.F_ANGEL_ECM)
                  || misc.getType().hasFlag(MiscType.F_BAP);
            if (isSensorOrEcm && (misc.getLocation() == location)) {
                misc.setHit(true);
                hitCriticalSlotsOf(fighter, misc, location);
            }
        }
    }

    private static void hitCriticalSlotsOf(Aero fighter, Mounted<?> equipment, int location) {
        for (int slot = 0; slot < fighter.getNumberOfCriticalSlots(location); slot++) {
            CriticalSlot criticalSlot = fighter.getCritical(location, slot);
            if ((criticalSlot == null) || (criticalSlot.getType() == CriticalSlot.TYPE_SYSTEM)) {
                continue;
            }
            if (equipment.equals(criticalSlot.getMount())) {
                fighter.hitAllCriticalSlots(location, slot);
                return;
            }
        }
    }
}
