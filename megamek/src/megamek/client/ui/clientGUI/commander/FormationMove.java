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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import megamek.client.bot.princess.FormationPlanner;
import megamek.common.board.Coords;
import megamek.common.orders.FormationShape;
import megamek.common.units.Entity;

/**
 * Lays out a move in formation: which selected unit leads, which place each other unit takes, and the way the
 * formation faces where it stops. The leader goes to the hex clicked and the formation forms round it facing the way
 * it moved, the same way the bot lays it out ({@link FormationPlanner}).
 *
 * <p>The unit nearest the click leads, so the formation forms where the player pointed as soon as it can; each place
 * after it goes to the unit nearest that place, so the units cross each other's paths as little as they can. The bot
 * may still swap two units' places on the way if that gets them there sooner.</p>
 */
public final class FormationMove {

    /**
     * A move in formation, laid out.
     *
     * @param leaderId    the unit that goes to the hex clicked
     * @param slots       each unit's place by unit ID, the leader 0, in place order
     * @param heading     the way the formation faces where it stops, 0-5
     * @param places      the hex each unit is meant to stand in, by unit ID
     * @param unreachable the units that cannot get to the hex at all, left out
     */
    public record Layout(int leaderId, Map<Integer, Integer> slots, int heading, Map<Integer, Coords> places,
          List<Entity> unreachable) {}

    private FormationMove() {}

    /**
     * @param units        the units ordered
     * @param destination  the hex clicked
     * @param shape        the formation's shape
     * @param separation   hexes between neighbouring units
     * @param reachability whether a unit can get to a hex
     *
     * @return the layout; its slots are empty when fewer than two units can get there
     */
    public static Layout layOut(List<Entity> units, Coords destination, FormationShape shape, int separation,
          DestinationSpreader.Reachability reachability) {
        return layOut(units, destination, shape, separation, reachability, null);
    }

    /**
     * @param units        the units ordered
     * @param destination  the hex clicked
     * @param shape        the formation's shape
     * @param separation   hexes between neighbouring units
     * @param reachability whether a unit can get to a hex
     * @param heading      the way the formation is to face where it stops, 0-5, as dragged; {@code null} for the
     *                     way the leader comes from
     *
     * @return the layout; its slots are empty when fewer than two units can get there
     */
    public static Layout layOut(List<Entity> units, Coords destination, FormationShape shape, int separation,
          DestinationSpreader.Reachability reachability, @jakarta.annotation.Nullable Integer heading) {
        List<Entity> able = new ArrayList<>();
        List<Entity> unreachable = new ArrayList<>();
        for (Entity unit : units) {
            if ((unit.getPosition() != null) && reachability.canReach(unit, destination)) {
                able.add(unit);
            } else {
                unreachable.add(unit);
            }
        }
        if (able.isEmpty()) {
            return new Layout(-1, Map.of(), 0, Map.of(), unreachable);
        }
        Entity leader = able.stream().min(Comparator.comparingInt((Entity unit) -> unit.getPosition()
              .distance(destination)).thenComparingInt(Entity::getId)).orElseThrow();
        int facing = (heading != null) ? heading : (leader.getPosition().equals(destination) ? leader.getFacing()
              : leader.getPosition().direction(destination));
        Map<Integer, Integer> slots = new LinkedHashMap<>();
        Map<Integer, Coords> places = new LinkedHashMap<>();
        slots.put(leader.getId(), 0);
        places.put(leader.getId(), destination);
        List<Entity> others = new ArrayList<>(able);
        others.remove(leader);
        for (int slot = 1; !others.isEmpty(); slot++) {
            Coords place = FormationPlanner.idealSlot(destination, facing, shape, separation, slot);
            Entity nearest = others.stream().min(Comparator.comparingInt((Entity unit) -> unit.getPosition()
                  .distance(place)).thenComparingInt(Entity::getId)).orElseThrow();
            others.remove(nearest);
            slots.put(nearest.getId(), slot);
            places.put(nearest.getId(), place);
        }
        return new Layout(leader.getId(), slots, facing, places, unreachable);
    }
}
