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
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntPredicate;

/**
 * The player's numbered unit groups, 1 to 9, as in a real-time strategy game: Ctrl+number saves the selection as a
 * group and the number selects it again. Groups last the whole game, held by the window rather than the units, and drop
 * a unit once it is destroyed.
 */
public final class UnitGroups {

    /** The lowest group number. */
    public static final int FIRST_GROUP = 1;
    /** The highest group number. */
    public static final int LAST_GROUP = 9;

    private final Map<Integer, List<Integer>> groups = new TreeMap<>();

    /**
     * Saves units as a group, replacing what the group held. Saving no units empties the group.
     *
     * @param number  the group, 1 to 9
     * @param unitIds the units
     */
    public void save(int number, Collection<Integer> unitIds) {
        checkNumber(number);
        if (unitIds.isEmpty()) {
            groups.remove(number);
        } else {
            groups.put(number, List.copyOf(unitIds));
        }
    }

    /**
     * @param number the group, 1 to 9
     * @param alive  the test a unit must pass to stay in the group: still in the game
     *
     * @return the group's units still alive; the dead ones are dropped from the group for good
     */
    public List<Integer> members(int number, IntPredicate alive) {
        checkNumber(number);
        List<Integer> members = groups.getOrDefault(number, List.of());
        List<Integer> living = new ArrayList<>();
        for (int unitId : members) {
            if (alive.test(unitId)) {
                living.add(unitId);
            }
        }
        if (living.size() != members.size()) {
            save(number, living);
        }
        return living;
    }

    /**
     * @param unitId a unit
     *
     * @return the numbers of the groups the unit is in, lowest first
     */
    public List<Integer> groupsOf(int unitId) {
        List<Integer> numbers = new ArrayList<>();
        for (Map.Entry<Integer, List<Integer>> group : groups.entrySet()) {
            if (group.getValue().contains(unitId)) {
                numbers.add(group.getKey());
            }
        }
        return numbers;
    }

    /**
     * Drops units that fail the test from every group, such as once a round to forget destroyed units.
     */
    public void prune(IntPredicate alive) {
        for (int number : List.copyOf(groups.keySet())) {
            members(number, alive);
        }
    }

    private static void checkNumber(int number) {
        if ((number < FIRST_GROUP) || (number > LAST_GROUP)) {
            throw new IllegalArgumentException("Group numbers run from 1 to 9, was " + number);
        }
    }
}
