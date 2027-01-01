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
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.units.Entity;

/**
 * Gives each unit of a move order its own hex near the clicked one, so a lance sent to a hex spreads round it instead
 * of every unit fighting for the same spot. Each hex goes to one unit only, and only to a unit that can get there; a
 * unit with no such hex within {@link #SEARCH_RADIUS} of the click is reported, not left out quietly.
 *
 * <p>The units nearest the click choose first, and each takes the free hex nearest the click it can reach, so the
 * clicked hex goes to whoever can get there soonest and the rest ring it.</p>
 */
public final class DestinationSpreader {

    /** How far from the clicked hex a unit's own hex may be. */
    public static final int SEARCH_RADIUS = 4;

    /**
     * Whether a unit can get to a hex at all, over ground it can cross.
     */
    @FunctionalInterface
    public interface Reachability {
        boolean canReach(Entity unit, Coords hex);
    }

    /**
     * What a spread order came to.
     *
     * @param destinations each unit's hex, by unit ID, in the order the units were given
     * @param unreachable  the units with no hex they can reach near the click
     */
    public record Spread(Map<Integer, Coords> destinations, List<Entity> unreachable) {}

    private DestinationSpreader() {}

    /**
     * @param units    the units ordered to move, each on the board
     * @param clicked  the hex clicked
     * @param board    the board
     * @param blocked  hexes no unit may be sent to, such as those of visible enemies
     * @param reach    whether a unit can get to a hex
     *
     * @return each unit's own hex, and the units that cannot get near the click
     */
    public static Spread spread(List<Entity> units, Coords clicked, Board board, Set<Coords> blocked,
          Reachability reach) {
        List<Coords> candidates = candidates(clicked, board, blocked);
        List<Entity> choosingOrder = new ArrayList<>(units);
        choosingOrder.sort(Comparator.comparingInt((Entity unit) -> unit.getPosition().distance(clicked))
              .thenComparingInt(Entity::getId));
        Set<Coords> taken = new HashSet<>();
        Map<Integer, Coords> chosen = new LinkedHashMap<>();
        List<Entity> unreachable = new ArrayList<>();
        for (Entity unit : choosingOrder) {
            Coords own = null;
            for (Coords candidate : candidates) {
                if (!taken.contains(candidate) && reach.canReach(unit, candidate)) {
                    own = candidate;
                    break;
                }
            }
            if (own == null) {
                unreachable.add(unit);
            } else {
                taken.add(own);
                chosen.put(unit.getId(), own);
            }
        }
        // report in the order the units were given, not the order they chose in
        Map<Integer, Coords> destinations = new LinkedHashMap<>();
        for (Entity unit : units) {
            if (chosen.containsKey(unit.getId())) {
                destinations.put(unit.getId(), chosen.get(unit.getId()));
            }
        }
        unreachable.sort(Comparator.comparingInt(units::indexOf));
        return new Spread(destinations, unreachable);
    }

    /**
     * @return the board hexes within {@link #SEARCH_RADIUS} of the click, nearest first; at the same distance, in a
     *       fixed order round the click so the same click always spreads the same way
     */
    static List<Coords> candidates(Coords clicked, Board board, Set<Coords> blocked) {
        List<Coords> candidates = new ArrayList<>();
        for (int radius = 0; radius <= SEARCH_RADIUS; radius++) {
            for (Coords hex : clicked.allAtDistance(radius)) {
                if (board.contains(hex) && !blocked.contains(hex)) {
                    candidates.add(hex);
                }
            }
        }
        return candidates;
    }
}
