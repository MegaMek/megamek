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

import java.util.ArrayList;
import java.util.List;

import megamek.client.ui.Messages;
import megamek.common.ToHitData;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.WeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.game.Game;
import megamek.common.rolls.TargetRoll;
import megamek.common.units.Entity;
import megamek.common.units.FighterSquadron;
import megamek.common.units.IAero;
import megamek.common.units.LandAirMek;
import megamek.common.weapons.Weapon;
import megamek.common.weapons.handlers.AttackHandler;
import megamek.logging.MMLogger;

/**
 * Turns a weapon attack into its attack handlers. Almost every attack is one handler. The exception is a fighter
 * squadron (or a lone capital fighter, a squadron of one) firing a weapon group at a ground target.
 * <p>
 * SO:AAR p.29: "Fighter Squadrons conducting Air-to-Ground Attacks are treated as individual Standard Rules fighters
 * each making a separate identical attack." Each fighter fires its own weapons, not a share of a weapon bay (rules
 * forum, "Squadron air-to-ground attacks"), and a Standard Rules fighter rolls to hit for each weapon (TW p.245) on its
 * own Gunnery Skill (TW p.243). So such an attack becomes one handler for each working weapon of each active fighter,
 * with that fighter's Gunnery. Bombing is not changed: it follows the standard bombing rules.
 */
final class SquadronGroundAttack {
    private static final MMLogger LOGGER = MMLogger.create(SquadronGroundAttack.class);

    /** A fighter with this many fire control hits can no longer fire (SO:AAR p.31). */
    private static final int FCS_HITS_THAT_STOP_FIRE = 3;

    /**
     * One fighter's share of a weapon group.
     *
     * @param fighter     the fighter
     * @param weaponCount how many weapons of the group it can fire
     */
    private record FighterWeapons(Entity fighter, int weaponCount) {}

    private SquadronGroundAttack() {}

    /**
     * Builds the attack handlers for a weapon attack.
     *
     * @param weaponType the type of the weapon fired
     * @param attack     the attack as declared
     * @param game       the game
     * @param manager    the game manager
     *
     * @return the handlers that resolve the attack; empty if the attack cannot be made
     */
    static List<AttackHandler> fire(Weapon weaponType, WeaponAttackAction attack, Game game, TWGameManager manager) {
        Entity attacker = game.getEntity(attack.getEntityId());
        if ((attacker == null) || !firesAsIndividualFighters(attacker, attack, game)) {
            AttackHandler handler = weaponType.fire(attack, game, manager);
            return (handler == null) ? List.of() : List.of(handler);
        }

        WeaponMounted group = (WeaponMounted) attacker.getEquipment(attack.getWeaponId());
        // A weapon critical hit may have cut the squadron's group below what its fighters' own groups still show
        int shotLimit = Math.min(weaponsTheAmmoAllows(attacker, group), group.getNWeapons());
        List<AttackHandler> handlers = new ArrayList<>();
        for (FighterWeapons share : sharesOf(attacker, group)) {
            int gunneryDifference = share.fighter().getCrew().getGunnery() - attacker.getCrew().getGunnery();
            for (int shot = 0; (shot < share.weaponCount()) && (handlers.size() < shotLimit); shot++) {
                WeaponAttackAction singleWeapon = new WeaponAttackAction(attack);
                boolean isFirstShot = handlers.isEmpty();
                singleWeapon.setSquadronFighterWeapon(share.fighter().getId(), isFirstShot);
                // The first shot checks in full that the group can fire (destroyed, jammed, already fired, crew).
                // The later shots are more weapons of the same group, so they skip those checks.
                ToHitData toHit = isFirstShot ? singleWeapon.toHit(game) : singleWeapon.toHit(game, true);
                if (toHit.getValue() == TargetRoll.IMPOSSIBLE) {
                    LOGGER.debug("[SquadronGroundAttack] {}: {} cannot be fired: {}", attacker.getShortName(),
                          group.getName(), toHit.getDesc());
                    return handlers;
                }
                if (gunneryDifference != 0) {
                    toHit.addModifier(gunneryDifference,
                          Messages.getString("WeaponAttackAction.SquadronFighterGunnery",
                                share.fighter().getShortName()));
                }
                AttackHandler handler = weaponType.getCorrectHandler(toHit, singleWeapon, game, manager);
                if (handler != null) {
                    handlers.add(handler);
                }
            }
        }
        LOGGER.debug("[SquadronGroundAttack] {}: {} fired at a ground target as {} single weapon(s)",
              attacker.getShortName(), group.getName(), handlers.size());
        return handlers;
    }

    /**
     * @return {@code true} if the attack is a capital fighter's or squadron's weapon group fired at a ground target,
     *       other than a bombing attack
     */
    private static boolean firesAsIndividualFighters(Entity attacker, WeaponAttackAction attack, Game game) {
        if (!attacker.isCapitalFighter() || !attack.isAirToGround(game)) {
            return false;
        }
        if (!(attacker.getEquipment(attack.getWeaponId()) instanceof WeaponMounted group) || !group.isWeaponGroup()) {
            return false;
        }
        WeaponType type = group.getType();
        boolean isBombingAttack = type.hasFlag(WeaponType.F_DIVE_BOMB)
              || type.hasFlag(WeaponType.F_ALT_BOMB)
              || type.hasFlag(WeaponType.F_SPACE_BOMB);
        return !isBombingAttack;
    }

    /**
     * Works out which fighters fire the group, and how many weapons each. A lone capital fighter fires its own group.
     * In a squadron, each active fighter that can still fire brings its own working weapons of that type in that arc,
     * so a fighter whose weapons were destroyed or halved by a critical hit brings fewer. The caller also caps the total
     * at the squadron group's own weapon count.
     */
    private static List<FighterWeapons> sharesOf(Entity attacker, WeaponMounted group) {
        List<FighterWeapons> shares = new ArrayList<>();
        if (!(attacker instanceof FighterSquadron squadron)) {
            shares.add(new FighterWeapons(attacker, group.getNWeapons()));
            return shares;
        }
        for (Entity fighter : squadron.getActiveSubEntities()) {
            if ((fighter instanceof IAero aero) && (aero.getFCSHits() >= FCS_HITS_THAT_STOP_FIRE)) {
                continue;
            }
            int weaponCount = 0;
            for (WeaponMounted fighterGroup : fighter.getWeaponGroupList()) {
                if (isSameGroup(fighter, fighterGroup, group) && !fighterGroup.isHit() && !fighterGroup.isDestroyed()) {
                    weaponCount += fighterGroup.getNWeapons();
                }
            }
            if (weaponCount > 0) {
                shares.add(new FighterWeapons(fighter, weaponCount));
            }
        }
        return shares;
    }

    private static boolean isSameGroup(Entity fighter, WeaponMounted fighterGroup, WeaponMounted squadronGroup) {
        int location = fighterGroup.getLocation();
        if (fighter instanceof LandAirMek) {
            location = LandAirMek.getAeroLocation(location);
        }
        return (location == squadronGroup.getLocation())
              && fighterGroup.getType().getInternalName().equals(squadronGroup.getType().getInternalName());
    }

    /**
     * @return how many weapons of the group can fire with the ammunition left; no limit for a weapon that uses none
     */
    private static int weaponsTheAmmoAllows(Entity attacker, WeaponMounted group) {
        boolean usesAmmo = group.getType().getAmmoType() != AmmoType.AmmoTypeEnum.NA;
        if (!usesAmmo || (group.getCurrentShots() <= 0)) {
            return Integer.MAX_VALUE;
        }
        if (!(group.getLinked() instanceof AmmoMounted)) {
            // Not loaded yet: load it, as the weapon's own handler would
            attacker.loadWeapon(group);
        }
        if (!(group.getLinked() instanceof AmmoMounted ammo)) {
            return 0;
        }
        return attacker.getTotalAmmoOfType(ammo.getType()) / group.getCurrentShots();
    }
}
