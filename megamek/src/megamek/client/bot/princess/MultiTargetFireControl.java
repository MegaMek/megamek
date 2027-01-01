/*
 * Copyright (C) 2019-2027 The MegaMek Team. All Rights Reserved.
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

package megamek.client.bot.princess;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.Mounted;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;
import megamek.common.units.Targetable;
import megamek.logging.MMLogger;

/**
 * Princess-Bot fire control class used to calculate firing plans for units that can shoot at multiple targets without
 * incurring a penalty.
 *
 * @author NickAragua
 */
public class MultiTargetFireControl extends FireControl {
    private final static MMLogger logger = MMLogger.create(MultiTargetFireControl.class);

    public MultiTargetFireControl(Princess owningPrincess) {
        super(owningPrincess);
    }

    /**
     * Calculates the best firing plan for a particular entity, assuming that everybody has already moved. Assumes no
     * restriction on number of units that may be targeted.
     */
    @Override
    public FiringPlan getBestFiringPlan(final Entity shooter,
          final IHonorUtil honorUtil,
          final Game game,
          final Map<WeaponMounted, Double> ammoConservation) {
        FiringPlan bestPlan = new FiringPlan();

        // optimal firing patterns for units such as DropShips, Thunderbolts with
        // multi-trac
        // units with 'multi-tasker' quirk, multi-gunner vehicles, etc.
        // are different (and easier to calculate) than optimal firing patterns for
        // other units
        // because there is no secondary target penalty.
        //
        // So, the basic algorithm is as follows:
        // For each weapon, calculate the easiest shot.
        // Then, solve the backpack problem.

        List<WeaponMounted> weaponList;

        if (shooter.usesWeaponBays()) {
            weaponList = shooter.getWeaponBayList();
        } else {
            weaponList = shooter.getWeaponList();
        }

        int originalFacing = shooter.getSecondaryFacing();

        // check all valid secondary facings (turret rotations/torso twists) and
        // arm/flip combination
        // to see if there's a better firing plan
        List<Integer> facingChanges = getValidFacingChanges(shooter);
        facingChanges.add(0); // "no facing change"

        for (int currentTwist : facingChanges) {
            shooter.setSecondaryFacing(correctFacing(originalFacing + currentTwist), false);

            FiringPlan currentPlan = calculateFiringPlan(shooter, weaponList);
            currentPlan.setTwist(currentTwist);

            if (currentPlan.getUtility() > bestPlan.getUtility()) {
                bestPlan = currentPlan;
            }

            // check the plan where the shooter flips its arms
            if (shooter.canFlipArms()) {
                shooter.setArmsFlipped(true);

                currentPlan = calculateFiringPlan(shooter, weaponList);
                currentPlan.setFlipArms(true);

                if (currentPlan.getUtility() > bestPlan.getUtility()) {
                    bestPlan = currentPlan;
                }

                // put it back as we found it
                shooter.setArmsFlipped(false);
            }
        }

        // put it back as we found it
        shooter.setSecondaryFacing(originalFacing, false);

        return bestPlan;
    }

    /**
     * Get me the best shot that this particular weapon can take.
     *
     * @param weapon Weapon to fire.
     *
     * @return The weapon fire info with the most expected damage - or, for a bot that follows unit orders, the shot at
     *       the enemy the player ordered the shooter to attack whenever the weapon can hurt it. Null if no such thing.
     */
    WeaponFireInfo getBestShot(Entity shooter, WeaponMounted weapon) {
        WeaponFireInfo bestShot = null;
        // the enemy the player ordered this shooter to attack, if any: each weapon that can hurt it shoots it, as the
        // single-target planner does
        final Integer orderedTargetId = owner.followsUnitOrders()
              ? owner.getUnitOrdersFollower().orderedTargetId(shooter).orElse(null) : null;
        WeaponFireInfo orderedShot = null;

        for (Targetable target : getTargetableEnemyEntities(shooter, owner.getGame(), owner.getFireControlState())) {
            WeaponFireInfo betterShot = null;
            final boolean isOrderedTarget = (orderedTargetId != null) && (target instanceof Entity)
                  && (target.getId() == orderedTargetId);
            final int ownerID = (target instanceof Entity) ? target.getOwnerId() : -1;
            if (!isOrderedTarget && owner.getHonorUtil().isEnemyBroken(target.getId(), ownerID,
                  owner.getBehaviorSettings().isForcedWithdrawal())) {
                logger.info("{} is broken - ignoring", target.getDisplayName());
                continue;
            }

            if (effectivelyAmmoless(weapon.getType())) {
                betterShot = buildWeaponFireInfo(shooter, target, weapon, null, owner.getGame(), false);
            } else {
                List<AmmoMounted> ammos;
                if (weapon.getBayWeapons().isEmpty()) {
                    ammos = shooter.getAmmo(weapon);
                } else {
                    ammos = new ArrayList<>();
                    ammos.add(null);
                }

                for (AmmoMounted ammo : ammos) {
                    WeaponFireInfo shot = buildWeaponFireInfo(shooter, target, weapon, ammo, owner.getGame(), false);
                    if (shot.getExpectedDamage() <= 0) {
                        shot = shotInOtherMissileMode(shooter, target, weapon, ammo, shot);
                    }

                    // this is a better shot if it has a chance of doing damage and the damage is
                    // better than the previous best shot
                    if ((shot.getExpectedDamage() > 0) &&
                          ((betterShot == null) || (shot.getExpectedDamage() > betterShot.getExpectedDamage()))) {
                        betterShot = shot;
                    }
                }
            }
            if (isOrderedTarget && (betterShot != null) && (betterShot.getExpectedDamage() > 0)) {
                orderedShot = betterShot;
            }
            // Now do the same comparison for the better shot of all these shots to
            // determine the *best* shot
            if ((betterShot != null && betterShot.getExpectedDamage() > 0) &&
                  ((bestShot == null) || (betterShot.getExpectedDamage() > bestShot.getExpectedDamage()))) {
                bestShot = betterShot;
            }
        }

        return (orderedShot != null) ? orderedShot : bestShot;
    }

    /**
     * Tries a missile weapon that has no shot in its current mode in its other one: a launcher with no line of sight
     * can still fire indirectly when a friendly unit is spotting the target. The single-target planner has always
     * done this; without it a gun emplacement, which plans through this class, never fired over an obstacle.
     *
     * @param shooter       the unit firing
     * @param target        the target
     * @param weapon        the weapon, switched to its other mode only if that gives it a shot
     * @param ammo          the ammunition to fire
     * @param shotAsIs      the shot in the weapon's current mode, which does no damage
     *
     * @return the shot in the other mode when that one can do damage, otherwise {@code shotAsIs}
     */
    private WeaponFireInfo shotInOtherMissileMode(Entity shooter, Targetable target, WeaponMounted weapon,
          AmmoMounted ammo, WeaponFireInfo shotAsIs) {
        int otherMode = switchMissileMode(weapon);
        if (otherMode < 0) {
            return shotAsIs;
        }
        WeaponFireInfo shotInOtherMode = buildWeaponFireInfo(shooter, target, weapon, ammo, owner.getGame(), false);
        if (shotInOtherMode.getExpectedDamage() > 0) {
            shotInOtherMode.setUpdatedFiringMode(otherMode);
            logger.trace("[IndirectFire] {}: {} has no direct shot at {}, switching mode gives {} expected damage",
                  shooter.getDisplayName(), weapon.getName(), target.getDisplayName(),
                  shotInOtherMode.getExpectedDamage());
            return shotInOtherMode;
        }
        // no better: put the weapon back in the mode it was in
        switchMissileMode(weapon);
        return shotAsIs;
    }

    /**
     * calculates the 'utility' of a firing plan. This particular function ignores any characteristics of the firing
     * plan that depend on having a single target.
     *
     * @param firingPlan        The {@link FiringPlan} to be calculated.
     * @param overheatTolerance How much overheat we're willing to forgive.
     * @param shooterIsAero     Set TRUE if the shooter is an Aero unit. Overheating Aero's take stiffer penalties.
     */
    /**
     * The attack-order bonus for a plan that may shoot several targets: a multi-target plan has no one target of its
     * own, so each shot's target is looked at.
     *
     * @return the bonus if any shot in the plan is at the enemy the player ordered the shooter to attack; 0 otherwise,
     *       or for a bot that does not follow unit orders
     */
    @Override
    protected double calcAttackOrderUtility(final FiringPlan firingPlan) {
        if (firingPlan.isEmpty() || !owner.followsUnitOrders()) {
            return 0;
        }
        double bonus = 0;
        for (WeaponFireInfo shot : firingPlan) {
            bonus = Math.max(bonus, owner.getUnitOrdersFollower().attackOrderFireBonus(shot.getShooter(),
                  shot.getTarget()));
        }
        return bonus;
    }

    @Override
    void calculateUtility(final FiringPlan firingPlan,
          final int overheatTolerance,
          final boolean shooterIsAero) {
        int overheat = 0;
        if (firingPlan.getHeat() > overheatTolerance) {
            overheat = firingPlan.getHeat() - overheatTolerance;
        }

        double modifier = 1;
        // eliminated calls to calcCommandUtility, calcStrategicBuildingTargetUtility,
        // calcPriorityUnitTargetUtility
        // but the player's attack order for this shooter still stands: of two plans - two twists or facings - the one
        // that shoots the ordered target is worth more
        modifier += calcAttackOrderUtility(firingPlan);

        double expectedDamage = firingPlan.getExpectedDamage();
        double utility = 0;
        utility += DAMAGE_UTILITY * expectedDamage;
        utility += CRITICAL_UTILITY * firingPlan.getExpectedCriticals();
        utility += KILL_UTILITY * firingPlan.getKillProbability();
        // eliminated calcTargetPotentialDamageMultiplier, calcDamageAllocationUtility,
        // calcCivilianTargetDisutility
        // Multiply the combined damage/crit/kill utility for a target by a log-scaled
        // factor based on the target's damage potential.
        utility *= modifier;
        utility -= (shooterIsAero ? OVERHEAT_DISUTILITY_AERO : OVERHEAT_DISUTILITY) * overheat;
        // eliminated ejected pilot disutility, as it's super flows - we will ignore
        // ejected MekWarriors altogether.
        firingPlan.setUtility(utility);
    }

    protected FiringPlan calculateFiringPlan(Entity shooter, List<WeaponMounted> weaponList) {
        FiringPlan retVal;

        List<WeaponFireInfo> shotList = new ArrayList<>();
        for (WeaponMounted weapon : weaponList) {
            WeaponFireInfo shot = getBestShot(shooter, weapon);
            if (shot != null) {
                shotList.add(shot);
            }
        }

        boolean shooterIsLarge = shooter.hasETypeFlag(Entity.ETYPE_DROPSHIP) ||
              shooter.hasETypeFlag(Entity.ETYPE_JUMPSHIP) ||
              shooter.hasETypeFlag(Entity.ETYPE_SMALL_CRAFT);

        // the logic is significantly different when heat is generated by firing arc,
        // rather than by individual weapon/bay
        if (!owner.getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_AERO_RULES_HEAT_BY_BAY)
              && shooterIsLarge) {
            retVal = calculatePerArcFiringPlan(shooter, shotList);
        } else {
            retVal = calculateIndividualWeaponFiringPlan(shooter, shotList, shooterIsLarge);
        }

        calculateUtility(retVal, calcHeatTolerance(shooter, shooter.isAero()), shooter.isAero());
        return retVal;
    }

    /**
     * Worker function that calculates a firing plan for a shooter under the "heat per weapon arc" rules (which are the
     * default), given a list of optimal shots for each weapon.
     *
     * @param shooter  The unit doing the shooting.
     * @param shotList The list of optimal weapon shots.
     *
     * @return An optimal firing plan.
     */
    FiringPlan calculatePerArcFiringPlan(Entity shooter, List<WeaponFireInfo> shotList) {
        FiringPlan retVal = new FiringPlan();

        // Arc # < 0 indicates that same arc, but rear firing
        // organize weapon fire infos: arc #, list of weapon fire info
        Map<Integer, List<WeaponFireInfo>> arcShots = new HashMap<>();
        // heat values by arc: arc #, arc heat.
        Map<Integer, Integer> arcHeat = new HashMap<>();
        // damage values by arc: arc #, arc damage
        Map<Integer, Double> arcDamage = new HashMap<>();

        int heatCapacity = shooter.getHeatCapacity();
        // account for artillery fired during the Targeting (offboard) phase; we reduce the heat capacity and treat
        // the arc's heat as 0 because this arc has already fired - so it can be included in the solution for "free"
        for (WeaponMounted weapon : shooter.getWeaponList().stream().filter(Mounted::isUsedThisRound).toList()) {
            int arc = weapon.isRearMounted() ? -shooter.getWeaponArc(weapon.getEquipmentNum()) :
                  shooter.getWeaponArc(weapon.getEquipmentNum());
            if (!arcShots.containsKey(arc)) {
                heatCapacity -= shooter.getHeatInArc(weapon.getLocation(), weapon.isRearMounted());
                arcShots.put(arc, new ArrayList<>());
                arcHeat.put(arc, 0);
                arcDamage.put(arc, 1.0);
            }
        }

        // assemble the data we'll need to solve the backpack problem
        for (WeaponFireInfo shot : shotList) {
            int arc = shooter.getWeaponArc(shooter.getEquipmentNum(shot.getWeapon()));
            // flip the # if it's a rear-mounted weapon
            if (shot.getWeapon().isRearMounted()) {
                arc = -arc;
            }

            if (!arcShots.containsKey(arc)) {
                arcShots.put(arc, new ArrayList<>());
                arcHeat.put(arc,
                      shooter.getHeatInArc(shot.getWeapon().getLocation(), shot.getWeapon().isRearMounted()));
                arcDamage.put(arc, 0.0);
            }

            arcShots.get(arc).add(shot);
            arcDamage.put(arc, arcDamage.get(arc) + shot.getExpectedDamage());
        }

        // initialize the backpack
        Map<Integer, Map<Integer, List<Integer>>> arcBackpack = new HashMap<>();
        for (int x = 0; x <= arcShots.size(); x++) {
            arcBackpack.put(x, new HashMap<>());

            for (int y = 0; y <= heatCapacity; y++) {
                arcBackpack.get(x).put(y, new ArrayList<>());
            }
        }

        double[][] damageBackpack = new double[arcShots.size() + 1][heatCapacity + 1];
        Integer[] arcHeatKeyArray = new Integer[arcHeat.size()];
        System.arraycopy(arcHeat.keySet().toArray(), 0, arcHeatKeyArray, 0, arcHeat.size());

        // now, we essentially solve the backpack problem, where the arcs are the items:
        // arc expected damage is the "value", and arc heat is the "weight", while the
        // backpack capacity is the unit's heat capacity.
        // while we're at it, we assemble the list of arcs fired for each cell
        for (int arcIndex = 0; arcIndex <= arcHeatKeyArray.length; arcIndex++) {
            for (int heatIndex = 0; heatIndex <= heatCapacity; heatIndex++) {
                int currentArc = arcIndex > 0 ? arcHeatKeyArray[arcIndex - 1] : 0;

                if (arcIndex == 0 || heatIndex == 0) {
                    damageBackpack[arcIndex][heatIndex] = 0;
                } else if (arcHeat.get(currentArc) <= heatIndex) {
                    int previousHeatIndex = heatIndex - arcHeat.get(currentArc);
                    double currentArcDamage = arcDamage.get(currentArc)
                          + damageBackpack[arcIndex - 1][previousHeatIndex];
                    double accumulatedPreviousArcDamage = damageBackpack[arcIndex - 1][heatIndex];

                    if (currentArcDamage > accumulatedPreviousArcDamage) {
                        // we can add this arc to the list and it'll improve the damage done
                        // so let's do it
                        damageBackpack[arcIndex][heatIndex] = currentArcDamage;
                        // make sure we don't accidentally update the cell we're examining
                        List<Integer> appendedArcList = new ArrayList<>(
                              arcBackpack.get(arcIndex - 1).get(previousHeatIndex));
                        appendedArcList.add(currentArc);
                        arcBackpack.get(arcIndex).put(heatIndex, appendedArcList);
                    } else {
                        // we *can* add this arc to the list, but it won't take us past the damage
                        // provided by the previous arc, so carry value from left to right
                        damageBackpack[arcIndex][heatIndex] = accumulatedPreviousArcDamage;
                        arcBackpack.get(arcIndex).put(heatIndex, arcBackpack.get(arcIndex - 1).get(heatIndex));
                    }

                } else {
                    // in this case, we're simply carrying the value from the left to the right
                    damageBackpack[arcIndex][heatIndex] = damageBackpack[arcIndex - 1][heatIndex];
                    arcBackpack.get(arcIndex).put(heatIndex, arcBackpack.get(arcIndex - 1).get(heatIndex));
                }
            }
        }

        // now, we look at the bottom right cell, which contains our optimal firing
        // solution
        // unless there is no firing solution at all, in which case we skip this part
        if (!arcBackpack.isEmpty()) {
            for (int arc : arcBackpack.get(arcBackpack.size() - 1).get(heatCapacity - 1)) {
                retVal.addAll(arcShots.get(arc));
            }
        }

        return retVal;
    }

    /**
     * Worker function that calculates a firing plan for a shooter under the "individual weapon heat" rules, given a
     * list of optimal shots for each weapon.
     *
     * @param shooter  The unit doing the shooting.
     * @param shotList The list of optimal weapon shots.
     *
     * @return An optimal firing plan.
     */
    FiringPlan calculateIndividualWeaponFiringPlan(Entity shooter, List<WeaponFireInfo> shotList,
          boolean shooterIsLarge) {
        FiringPlan retVal = new FiringPlan();

        // the 'heat capacity' is affected negatively by having existing heat and by
        // being an aerospace fighter
        // it is affected positively by being a mek (you can overheat a little)
        // and by having the combat computer quirk
        int heatCapacityModifier = -shooter.getHeat();
        heatCapacityModifier += shooter.isAero() ? 0 : 4;
        heatCapacityModifier += shooter.hasQuirk(OptionsConstants.QUIRK_POS_COMBAT_COMPUTER) ? 4 : 0;

        // if firing every gun won't bring heat above the shooter's heat capacity (this
        // includes non-heat-tracking units)
        // then we just return every shot to save ourselves a backpack problem
        int alphaStrikeHeat = 0;
        for (WeaponFireInfo shot : shotList) {
            alphaStrikeHeat += shot.getHeat();
        }

        if (alphaStrikeHeat < shooter.getHeatCapacity() - shooter.getHeat() + heatCapacityModifier) {
            retVal.addAll(shotList);

            return retVal;
        }

        // if we are a "large" craft that can't overheat, we simply cannot fire more
        // weapons than heat capacity
        // if we are an aerospace fighter or ground-based unit that tracks heat, we
        // totally can overheat and the "heat capacity"
        int actualHeatCapacity = shooter.getHeatCapacity();

        if (!shooterIsLarge) {
            actualHeatCapacity += heatCapacityModifier;
        }

        // initialize the backpack
        Map<Integer, Map<Integer, List<Integer>>> shotBackpack = new HashMap<>();
        for (int x = 0; x <= shotList.size(); x++) {
            shotBackpack.put(x, new HashMap<>());

            for (int y = 0; y < actualHeatCapacity; y++) {
                shotBackpack.get(x).put(y, new ArrayList<>());
            }
        }

        double[][] damageBackpack = new double[shotList.size() + 1][actualHeatCapacity];

        // like the above method, we solve the backpack problem here:
        // WeaponFireInfo are the items
        // expected damage is the "value", heat is the "weight", backpack capacity is
        // the unit's heat capacity
        // while we're at it, we assemble the list of shots fired for each cell
        for (int shotIndex = 0; shotIndex <= shotList.size(); shotIndex++) {
            for (int heatIndex = 0; heatIndex < actualHeatCapacity; heatIndex++) {
                if (shotIndex == 0 || heatIndex == 0) {
                    damageBackpack[shotIndex][heatIndex] = 0;
                } else if (shotList.get(shotIndex - 1).getHeat() <= heatIndex) {
                    int previousHeatIndex = heatIndex - shotList.get(shotIndex - 1).getHeat();
                    double currentShotDamage = shotList.get(shotIndex - 1).getExpectedDamage() +
                          damageBackpack[shotIndex - 1][previousHeatIndex];
                    double accumulatedPreviousShotDamage = damageBackpack[shotIndex - 1][heatIndex];

                    if (currentShotDamage > accumulatedPreviousShotDamage) {
                        // we can add this shot to the list and it'll improve the damage done
                        // so let's do it
                        damageBackpack[shotIndex][heatIndex] = currentShotDamage;
                        // make sure we don't accidentally update the cell we're examining
                        List<Integer> appendedShotList = new ArrayList<>(
                              shotBackpack.get(shotIndex - 1).get(previousHeatIndex));
                        appendedShotList.add(shotIndex - 1);
                        shotBackpack.get(shotIndex).put(heatIndex, appendedShotList);
                    } else {
                        // we *can* add this arc to the list, but it won't take us past the damage
                        // provided by the previous arc, so carry value from left to right
                        damageBackpack[shotIndex][heatIndex] = accumulatedPreviousShotDamage;
                        shotBackpack.get(shotIndex).put(heatIndex, shotBackpack.get(shotIndex - 1).get(heatIndex));
                    }

                } else {
                    // in this case, we're simply carrying the value from the left to the right
                    damageBackpack[shotIndex][heatIndex] = damageBackpack[shotIndex - 1][heatIndex];
                    shotBackpack.get(shotIndex).put(heatIndex, shotBackpack.get(shotIndex - 1).get(heatIndex));
                }
            }
        }

        // now, we look at the bottom right cell, which contains our optimal firing
        // solution
        for (int shotIndex : shotBackpack.get(shotBackpack.size() - 1).get(actualHeatCapacity - 1)) {
            retVal.add(shotList.get(shotIndex));
        }

        return retVal;
    }
}
