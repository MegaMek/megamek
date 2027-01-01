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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.annotation.Nullable;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.compute.ComputeArc;
import megamek.common.compute.TurretFacing;
import megamek.common.equipment.WeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;

/**
 * What a unit's weapons can reach from where it stands, for the range bands the Commander map draws round a selected
 * or hovered unit: each hex in the arc of at least one working weapon, in the best range bracket any of them has there
 * - short, medium or long, or inside the minimum range of every weapon that reaches it.
 *
 * <p>Each weapon is taken in its own arc and facing, the way the game resolves fire ({@link ComputeArc},
 * {@link TurretFacing}): a twisted torso, a turret, arm-mounted and rear-mounted weapons all count as they would.
 * Worked out once per unit, hex, facing and working weapons, and kept.</p>
 */
public final class WeaponReach {

    /**
     * A range bracket, best first: extreme only with the Tactical Operations range rule, and inside the minimum
     * range of every weapon that reaches the hex last.
     */
    public enum Band {
        SHORT("S"), MEDIUM("M"), LONG("L"), EXTREME("E"), MINIMUM("min");

        private final String label;

        Band(String label) {
            this.label = label;
        }

        /**
         * @return the bracket's short label, as the game's own field of fire labels it
         */
        public String label() {
            return label;
        }
    }

    private static final int MINIMUM = 0;
    private static final int SHORT = 1;
    private static final int MEDIUM = 2;
    private static final int LONG = 3;
    private static final int EXTREME = 4;

    private record Key(int unitId, Coords position, int facing, int secondaryFacing, List<Integer> weapons,
          boolean extreme) {}

    private final Map<Key, Map<Coords, Band>> reaches = new ConcurrentHashMap<>();

    /** A unit's weapons that count, and the plain state of its weapons they were worked out from, and when. */
    private record Counted(List<Integer> weapons, List<Object> state, long atNanos) {}

    private final Map<Integer, Counted> counted = new ConcurrentHashMap<>();

    /** How long the weapons that count are kept while no weapon is lost, jammed or reloaded: for a change of mode. */
    static final long COUNTED_FOR_NANOS = 250_000_000L;

    /**
     * The weapons that count for a unit's reach. Working that out asks each weapon its ranges, which is slow, and the
     * map asks many times a paint; so it is kept while each weapon's plain state - destroyed, missing, breached,
     * jammed, its ammunition - is the same, for a quarter of a second at most, in which a change of mode shows.
     */
    private List<Integer> weaponsThatCount(Entity unit) {
        List<Object> state = new ArrayList<>();
        for (WeaponMounted weapon : unit.getWeaponList()) {
            state.add((weapon.isDestroyed() ? 1 : 0) | (weapon.isMissing() ? 2 : 0) | (weapon.isBreached() ? 4 : 0)
                  | (weapon.isJammed() ? 8 : 0));
            state.add(System.identityHashCode(weapon.getLinked()));
        }
        long now = System.nanoTime();
        Counted known = counted.get(unit.getId());
        if ((known != null) && known.state().equals(state) && ((now - known.atNanos()) < COUNTED_FOR_NANOS)) {
            return known.weapons();
        }
        List<Integer> weapons = unit.getWeaponList().stream().filter(WeaponReach::counts)
              .map(unit::getEquipmentNum).toList();
        counted.put(unit.getId(), new Counted(weapons, state, now));
        return weapons;
    }

    /**
     * @param unit  a unit on the board
     * @param board its board
     *
     * @return the band of every hex its weapons reach; empty for a unit off the board or without working weapons
     */
    public Map<Coords, Band> bandsOf(Entity unit, @Nullable Board board) {
        if ((unit.getPosition() == null) || (board == null)) {
            return Map.of();
        }
        List<Integer> weapons = weaponsThatCount(unit);
        boolean extreme = usesExtremeRange(unit);
        Key key = new Key(unit.getId(), unit.getPosition(), unit.getFacing(), unit.getSecondaryFacing(), weapons,
              extreme);
        Map<Coords, Band> known = reaches.get(key);
        if (known == null) {
            // a unit that moved or turned, or lost a weapon, has an old reach that no longer counts
            reaches.keySet().removeIf(old -> old.unitId() == unit.getId());
            known = workOut(unit, board, extreme);
            reaches.put(key, known);
        }
        return known;
    }

    /**
     * What a unit's weapons would reach if it stood elsewhere, facing another way: for the reach of a formation at the
     * places it is being sent to. Kept for the last places asked.
     *
     * @param unit     a unit
     * @param board    its board
     * @param position where it would stand
     * @param facing   the way it would face, 0-5
     *
     * @return the band of every hex its weapons would reach
     */
    public Map<Coords, Band> bandsAt(Entity unit, @Nullable Board board, Coords position, int facing) {
        if (board == null) {
            return Map.of();
        }
        List<Object> key = List.of(unit.getId(), position, facing, unit.getWeaponList().size());
        Map<Coords, Band> known = hypothetical.get(key);
        if (known == null) {
            if (hypothetical.size() > 256) {
                hypothetical.clear();
            }
            known = workOut(unit, board, usesExtremeRange(unit), position, facing);
            hypothetical.put(key, known);
        }
        return known;
    }

    private final Map<List<Object>, Map<Coords, Band>> hypothetical = new java.util.concurrent.ConcurrentHashMap<>();

    static Map<Coords, Band> workOut(Entity unit, Board board) {
        return workOut(unit, board, usesExtremeRange(unit));
    }

    static Map<Coords, Band> workOut(Entity unit, Board board, boolean extreme) {
        return workOut(unit, board, extreme, unit.getPosition(), -1);
    }

    /**
     * @param position where the unit stands
     * @param facing   the way it would face, or -1 for the way it faces now
     */
    static Map<Coords, Band> workOut(Entity unit, Board board, boolean extreme, Coords position, int facing) {
        // a turn of the whole unit turns every weapon with it
        int turn = (facing < 0) ? 0 : (((facing - unit.getSecondaryFacing()) % 6) + 6) % 6;
        Map<Coords, Band> bands = new HashMap<>();
        for (WeaponMounted weapon : unit.getWeaponList()) {
            if (!counts(weapon)) {
                continue;
            }
            int weaponId = unit.getEquipmentNum(weapon);
            int[] ranges = weapon.getType().getRanges(weapon);
            int weaponFacing = (TurretFacing.weaponFacing(unit, weaponId) + turn) % 6;
            int arc = unit.getWeaponArc(weaponId);
            int reach = (extreme && (ranges.length > EXTREME)) ? Math.max(ranges[LONG], ranges[EXTREME]) : ranges[LONG];
            for (Coords hex : position.allAtDistanceOrLess(reach)) {
                if (hex.equals(position) || !board.contains(hex)
                      || !ComputeArc.isInArc(position, weaponFacing, hex, arc)) {
                    continue;
                }
                Band band = bandAt(position.distance(hex), ranges);
                Band before = bands.get(hex);
                if ((before == null) || (band.ordinal() < before.ordinal())) {
                    bands.put(hex, band);
                }
            }
        }
        return Collections.unmodifiableMap(bands);
    }

    static Band bandAt(int distance, int[] ranges) {
        if ((ranges[MINIMUM] > 0) && (distance <= ranges[MINIMUM])) {
            return Band.MINIMUM;
        }
        if (distance <= ranges[SHORT]) {
            return Band.SHORT;
        }
        if (distance <= ranges[MEDIUM]) {
            return Band.MEDIUM;
        }
        return (distance <= ranges[LONG]) ? Band.LONG : Band.EXTREME;
    }

    /**
     * @return {@code true} when the game uses the Tactical Operations extreme range bracket
     */
    static boolean usesExtremeRange(Entity unit) {
        return (unit.getGame() != null)
              && unit.getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_RANGE);
    }

    /**
     * A weapon counts when it works and fires at units on the map: not destroyed, missing, breached or jammed, and
     * not artillery (measured in map sheets), anti-missile defence or TAG.
     */
    private static boolean counts(WeaponMounted weapon) {
        WeaponType type = weapon.getType();
        return !weapon.isDestroyed() && !weapon.isMissing() && !weapon.isBreached() && !weapon.isJammed()
              && !type.hasFlag(WeaponType.F_ARTILLERY) && !type.hasFlag(WeaponType.F_AMS)
              && !type.hasFlag(WeaponType.F_TAG) && (type.getRanges(weapon)[LONG] > 0);
    }
}
