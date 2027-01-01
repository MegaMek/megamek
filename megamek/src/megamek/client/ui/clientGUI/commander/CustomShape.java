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

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import megamek.common.board.Coords;
import megamek.common.board.CubeCoords;
import megamek.common.units.Entity;

/**
 * A Custom formation: the selected units' places as they stand now, kept as a shape round a leader, so the group can
 * be sent anywhere and arrive in the same shape, turned to the way it is sent. It is the window's own: each unit is sent
 * an ordinary move to its own place.
 *
 * @param leaderId the unit at the shape's reference point
 * @param offsets  each unit's place from the leader, as if the shape faced north
 */
public record CustomShape(int leaderId, Map<Integer, CubeCoords> offsets) {

    /**
     * Holds the units' places as they stand now as a shape, round the unit nearest their middle, facing the way that
     * leader faces.
     *
     * @param units the units, at least two on the board
     *
     * @return the shape
     */
    public static CustomShape of(List<Entity> units) {
        return of(units, leaderOf(units).getFacing());
    }

    /** @return the unit nearest the units' middle, the lowest ID on a tie: the shape's leader */
    private static Entity leaderOf(List<Entity> units) {
        CubeCoords middle = CubeCoords.mean(units.stream().map(unit -> unit.getPosition().toCube()).toList())
              .orElse(CubeCoords.ZERO);
        return units.stream().min(java.util.Comparator.comparingDouble((Entity unit) ->
              unit.getPosition().toCube().distanceTo(middle)).thenComparingInt(Entity::getId)).orElseThrow();
    }

    /**
     * Holds the units' places as they stand now as a shape, round the unit nearest their middle.
     *
     * @param units  the units, at least two on the board
     * @param facing the way the shape faces now, normally the leader's facing
     *
     * @return the shape
     */
    public static CustomShape of(List<Entity> units, int facing) {
        Entity leader = leaderOf(units);
        CubeCoords origin = leader.getPosition().toCube();
        Map<Integer, CubeCoords> offsets = new LinkedHashMap<>();
        for (Entity unit : units) {
            offsets.put(unit.getId(), rotate(unit.getPosition().toCube().subtract(origin), -facing));
        }
        return new CustomShape(leader.getId(), offsets);
    }

    /** @return the units in the shape */
    public Set<Integer> unitIds() {
        return new TreeSet<>(offsets.keySet());
    }

    /**
     * @return {@code true} if the units are exactly this shape's
     */
    public boolean isOf(Collection<Integer> unitIds) {
        return new TreeSet<>(unitIds).equals(unitIds());
    }

    /**
     * @param destination where the leader goes
     * @param heading     the way the shape faces there, 0-5
     *
     * @return each unit's place there
     */
    public Map<Integer, Coords> placesAt(Coords destination, int heading) {
        CubeCoords origin = destination.toCube();
        Map<Integer, Coords> places = new LinkedHashMap<>();
        offsets.forEach((unitId, offset) -> places.put(unitId, origin.add(rotate(offset, heading)).toOffset()));
        return places;
    }

    /**
     * @param offset a hex offset
     * @param steps  sixths of a turn clockwise, negative anticlockwise
     *
     * @return the offset turned
     */
    static CubeCoords rotate(CubeCoords offset, int steps) {
        int turns = ((steps % 6) + 6) % 6;
        CubeCoords turned = offset;
        for (int step = 0; step < turns; step++) {
            // one sixth clockwise: (q, r, s) to (-r, -s, -q)
            // 0.0 minus, not a minus sign: no negative zero, so equal offsets compare equal
            turned = new CubeCoords(0.0 - turned.r(), 0.0 - turned.s(), 0.0 - turned.q());
        }
        return turned;
    }
}
