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
package megamek.client.bot.princess;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.annotation.Nullable;
import megamek.common.board.Coords;
import megamek.common.equipment.WeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.game.Game;
import megamek.common.orders.AttackOrder;
import megamek.common.orders.UnitOrderAction;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;
import megamek.common.units.Targetable;
import megamek.logging.MMLogger;

/**
 * Carries out a player's attack orders for the bot's units ({@link AttackOrder}): the unit heads for a hex at a good
 * range for its weapons from the target, follows it as it moves, and prefers to shoot it. Out of sight, the unit goes to
 * where its side last saw the target; destroyed, or not found there, the attack is done and the unit takes up its next
 * attack, its route, or its own judgement. Given on the move, the order leaves the unit to its route and only makes
 * it prefer to shoot the target whenever it is in range; only the target's end ends it.
 *
 * <p>Everything here goes by what the bot's own client sees, never the server's view, so an attack order can never
 * lead a unit to an enemy its side has not seen.</p>
 */
final class AttackOrderFollower {

    private static final MMLogger LOGGER = MMLogger.create(AttackOrderFollower.class);

    /**
     * The fire bonus for shooting the unit's ordered target: added to the attack's utility modifier, so the target is
     * preferred well over anything else in reach, but a target it cannot hit still leaves it free to shoot another.
     */
    static final double ATTACK_ORDER_UTILITY = 3.0;
    /** Within this many hexes of where its target was last seen, a unit that still cannot see it gives up. */
    static final int LAST_SEEN_SEARCH_RADIUS = 1;
    /** A unit this close to its good range counts as at it. */
    static final int RANGE_SLACK = 1;

    private record RangeKey(int unitId, int round) {}

    private final Princess owner;
    private final UnitOrdersFollower follower;
    private final Map<RangeKey, Integer> goodRanges = new HashMap<>();

    AttackOrderFollower(Princess owner, UnitOrdersFollower follower) {
        this.owner = owner;
        this.follower = follower;
    }

    /**
     * @param unit a unit of the bot
     *
     * @return {@code true} if the unit is carrying out an attack order that moves it, and its route waits; an attack
     *       given on the move only picks whom it shoots, and the unit goes on with its route
     */
    boolean isAttacking(Entity unit) {
        return unit.getUnitOrders().getAttackOrder().map(attack -> !attack.isOnTheMove()).orElse(false);
    }

    /**
     * @param unit a unit of the bot
     *
     * @return the target of its attack order if its side can see it now, else empty
     */
    Optional<Entity> visibleTarget(Entity unit) {
        Optional<AttackOrder> attack = unit.getUnitOrders().getAttackOrder();
        if (attack.isEmpty()) {
            return Optional.empty();
        }
        Entity target = owner.getGame().getEntity(attack.get().getTargetId());
        return isSeen(target) ? Optional.of(target) : Optional.empty();
    }

    /**
     * @param unit a unit of the bot with an attack order
     *
     * @return where the unit heads for its attack: a hex at its good range from a visible target, on the side the unit
     *       is on, or where the target was last seen; empty with no attack order, or one given on the move, which
     *       leaves the unit to its route
     */
    Optional<Coords> attackGoal(Entity unit) {
        Optional<AttackOrder> attack = unit.getUnitOrders().getAttackOrder();
        if (attack.isEmpty() || attack.get().isOnTheMove() || (unit.getPosition() == null)) {
            return Optional.empty();
        }
        Optional<Entity> target = visibleTarget(unit);
        if (target.isEmpty()) {
            return attack.get().getLastSeen();
        }
        Coords targetHex = target.get().getPosition();
        int range = goodRange(unit);
        int distance = unit.getPosition().distance(targetHex);
        if (Math.abs(distance - range) <= RANGE_SLACK) {
            return Optional.of(unit.getPosition());
        }
        return Optional.of(hexAtRange(targetHex, unit.getPosition(), range));
    }

    /**
     * Notes where each attacked target is seen and ends attacks that are over, once before and once after the bot's
     * units move.
     */
    void trackTargets() {
        Game game = owner.getGame();
        for (Entity unit : owner.getEntitiesOwned()) {
            Optional<AttackOrder> attack = unit.getUnitOrders().getAttackOrder();
            if (attack.isEmpty() || (unit.getPosition() == null)) {
                continue;
            }
            int targetId = attack.get().getTargetId();
            Entity target = game.getEntity(targetId);
            if (isGone(game, target, targetId)) {
                LOGGER.info("[BotOrders] ATTACK {} (ID {}) round {}: target {} is destroyed; the attack is done",
                      unit.getDisplayName(), unit.getId(), follower.currentRound(), targetId);
                follower.change(unit, UnitOrderAction.ATTACK_DONE);
                continue;
            }
            if (isSeen(target)) {
                Coords seenAt = target.getPosition();
                if (!attack.get().getLastSeen().map(seenAt::equals).orElse(false)) {
                    follower.change(unit, UnitOrderAction.ATTACK_SEEN, List.of(seenAt));
                }
                continue;
            }
            if (attack.get().isOnTheMove()) {
                // fired at on the move, the target is never searched for: out of sight, it is shot again when the
                // route brings it back into sight; only its end ends the order
                continue;
            }
            Optional<Coords> lastSeen = attack.get().getLastSeen();
            if (lastSeen.isEmpty()) {
                LOGGER.info("[BotOrders] ATTACK {} (ID {}) round {}: target {} was never seen by this side; the "
                      + "attack is done", unit.getDisplayName(), unit.getId(), follower.currentRound(), targetId);
                follower.change(unit, UnitOrderAction.ATTACK_DONE);
            } else if (unit.getPosition().distance(lastSeen.get()) <= LAST_SEEN_SEARCH_RADIUS) {
                LOGGER.info("[BotOrders] ATTACK {} (ID {}) round {}: target {} is not where it was last seen, {}; "
                            + "the attack is done", unit.getDisplayName(), unit.getId(), follower.currentRound(),
                      targetId, lastSeen.get().getBoardNum());
                follower.change(unit, UnitOrderAction.ATTACK_DONE);
            }
        }
    }

    /**
     * @param shooter the unit about to fire
     * @param target  what it would fire at
     *
     * @return the extra utility for shooting its ordered target, 0 for any other
     */
    double fireBonus(@Nullable Entity shooter, @Nullable Targetable target) {
        if ((shooter == null) || !(target instanceof Entity)) {
            return 0;
        }
        Optional<AttackOrder> attack = shooter.getUnitOrders().getAttackOrder();
        return (attack.isPresent() && (attack.get().getTargetId() == target.getId())) ? ATTACK_ORDER_UTILITY : 0;
    }

    /**
     * Whether a firing plan is the shooter's shot at the enemy the player ordered it to attack. Such a shot is taken
     * however poor its odds, rather than dropped for spotting for indirect fire, which Princess does with a shot it
     * expects little damage from.
     *
     * @param shooter the unit about to fire
     * @param plan    its firing plan
     *
     * @return {@code true} if the plan fires at least one weapon at the shooter's ordered target
     */
    boolean firesAtOrderedTarget(Entity shooter, @Nullable FiringPlan plan) {
        if ((plan == null) || plan.isEmpty() || (plan.getExpectedDamage() <= 0)
              || (fireBonus(shooter, plan.getTarget()) <= 0)) {
            return false;
        }
        LOGGER.info("[BotOrders] ATTACK {} (ID {}) round {}: takes its shot at its ordered target {} ({} expected "
                    + "damage) instead of spotting", shooter.getDisplayName(), shooter.getId(),
              follower.currentRound(), plan.getTarget().getDisplayName(),
              String.format("%.2f", plan.getExpectedDamage()));
        return true;
    }

    /**
     * The range at which the unit's weapons do the most damage, counting a hit at short range as likelier than at
     * medium, and medium than long, and staying out of minimum ranges. A unit with long-range guns hangs back; one
     * with short-range guns closes in.
     *
     * @param unit a unit
     *
     * @return the good range in hexes, at least 1
     */
    int goodRange(Entity unit) {
        int round = follower.currentRound();
        // weapons are lost and ammunition runs out: worked out afresh each round, and last round's forgotten
        goodRanges.keySet().removeIf(key -> key.round() != round);
        return goodRanges.computeIfAbsent(new RangeKey(unit.getId(), round), key -> computeGoodRange(unit));
    }

    static int computeGoodRange(Entity unit) {
        List<WeaponMounted> weapons = unit.getWeaponList();
        int longest = 1;
        for (WeaponMounted weapon : weapons) {
            if (isUsable(weapon)) {
                longest = Math.max(longest, weapon.getType().getRanges(weapon)[RangeType.LONG]);
            }
        }
        int bestRange = 1;
        double bestScore = -1;
        for (int range = 1; range <= longest; range++) {
            double score = 0;
            for (WeaponMounted weapon : weapons) {
                if (isUsable(weapon)) {
                    score += expectedDamage(weapon, range);
                }
            }
            // at a tie, the longer range: as much damage, and less coming back
            if (score >= bestScore) {
                bestScore = score;
                bestRange = range;
            }
        }
        return bestRange;
    }

    private static boolean isUsable(WeaponMounted weapon) {
        return !weapon.isDestroyed() && !weapon.isMissing() && !weapon.isBreached() && !weapon.isJammed();
    }

    /**
     * @return a rough damage the weapon does at a range, weighed by how hard the range bracket is to hit at
     */
    private static double expectedDamage(WeaponMounted weapon, int range) {
        WeaponType type = weapon.getType();
        int[] ranges = type.getRanges(weapon);
        double bracketWeight;
        if (range > ranges[RangeType.LONG]) {
            return 0;
        } else if (range > ranges[RangeType.MEDIUM]) {
            bracketWeight = 0.35;
        } else if (range > ranges[RangeType.SHORT]) {
            bracketWeight = 0.65;
        } else {
            bracketWeight = 1.0;
        }
        if ((ranges[RangeType.MINIMUM] > 0) && (range <= ranges[RangeType.MINIMUM])) {
            // each hex inside the minimum range is one more to-hit penalty
            bracketWeight *= Math.max(0.1, 1.0 - (0.2 * (ranges[RangeType.MINIMUM] - range + 1)));
        }
        int damage = type.getDamage(range);
        double perShot = (damage > 0) ? damage : ((type.getRackSize() > 0) ? type.getRackSize() * 0.6 : 5);
        return perShot * bracketWeight;
    }

    /**
     * @return the hex at the given range from the target, on the line from the target to the unit
     */
    static Coords hexAtRange(Coords target, Coords unit, int range) {
        int distance = target.distance(unit);
        if (distance <= range) {
            // too close: step back along the same line, beyond the unit
            Coords away = unit;
            int direction = target.direction(unit);
            while (away.distance(target) < range) {
                away = away.translated(direction);
            }
            return away;
        }
        for (Coords hex : Coords.intervening(target, unit)) {
            if (hex.distance(target) == range) {
                return hex;
            }
        }
        return unit;
    }

    private boolean isSeen(@Nullable Entity target) {
        if ((target == null) || (target.getPosition() == null) || target.isDestroyed() || target.isDoomed()) {
            return false;
        }
        return EntityVisibilityUtils.detectedOrHasVisual(owner.getLocalPlayer(), owner.getGame(), target)
              && !EntityVisibilityUtils.onlyDetectedBySensors(owner.getLocalPlayer(), target);
    }

    private static boolean isGone(Game game, @Nullable Entity target, int targetId) {
        if (target != null) {
            return target.isDestroyed() || target.isDoomed();
        }
        // a unit that has left the game - destroyed, or off the board - is in the graveyard for this client
        return game.getOutOfGameEntity(targetId) != null;
    }

    /** The places of a weapon's range brackets in {@link WeaponType#getRanges}. */
    private static final class RangeType {
        static final int MINIMUM = 0;
        static final int SHORT = 1;
        static final int MEDIUM = 2;
        static final int LONG = 3;
    }
}
