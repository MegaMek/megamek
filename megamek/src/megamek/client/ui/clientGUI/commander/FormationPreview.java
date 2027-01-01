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
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntFunction;

import jakarta.annotation.Nullable;
import megamek.client.bot.princess.FormationPlanner;
import megamek.common.board.Coords;
import megamek.common.orders.FormationOrder;
import megamek.common.orders.UnitOrders;
import megamek.common.orders.WaypointOrder;
import megamek.common.units.Entity;

/**
 * Where a unit in formation is meant to go, for the map: every unit of a formation is given its leader's route, and
 * stands in its own place round each of the leader's waypoints - laid out as the bot lays it out, facing the next
 * waypoint, and at the last one the way the route ends facing, or the way the leader came.
 */
public final class FormationPreview {

    private final IntFunction<Entity> unitOf;
    private final Function<Entity, UnitOrders> ordersOf;

    /**
     * @param unitOf   a unit by ID, or {@code null}
     * @param ordersOf a unit's orders as the map shows them, those just given included
     */
    public FormationPreview(IntFunction<Entity> unitOf, Function<Entity, UnitOrders> ordersOf) {
        this.unitOf = unitOf;
        this.ordersOf = ordersOf;
    }

    /**
     * @param unit   a unit
     * @param orders its orders as shown
     *
     * @return the hexes it is meant to go to in turn: for a unit following a formation leader its places round the
     *       leader's waypoints, for any other its own route
     */
    public List<Coords> shownRoute(Entity unit, UnitOrders orders) {
        Optional<FormationOrder> formation = orders.getFormation();
        if (formation.isEmpty() || (formation.get().getLeaderId() == unit.getId())) {
            return orders.getRoute();
        }
        Entity leader = unitOf.apply(formation.get().getLeaderId());
        if ((leader == null) || leader.isDestroyed() || (leader.getPosition() == null)) {
            return orders.getRoute();
        }
        UnitOrders leaderOrders = ordersOf.apply(leader);
        if (!leaderOrders.hasRoute()) {
            return orders.getRoute();
        }
        return places(leader.getPosition(), leader.getFacing(), leaderOrders, formation.get());
    }

    /**
     * @return the unit's place round each of the leader's waypoints
     */
    static List<Coords> places(Coords leaderPosition, int leaderFacing, UnitOrders leaderOrders,
          FormationOrder formation) {
        List<Coords> route = leaderOrders.getRoute();
        List<Coords> places = new ArrayList<>();
        for (int index = 0; index < route.size(); index++) {
            Coords waypoint = route.get(index);
            int heading = headingAt(index, leaderPosition, leaderFacing, route, leaderOrders.getWaypointOrder(index));
            places.add(FormationPlanner.idealSlot(waypoint, heading, formation.getShape(), formation.getSpacing(),
                  formation.getSlot()));
        }
        return places;
    }

    private static int headingAt(int index, Coords leaderPosition, int leaderFacing, List<Coords> route,
          @Nullable WaypointOrder order) {
        Coords waypoint = route.get(index);
        boolean isLast = index == (route.size() - 1);
        if (!isLast) {
            return waypoint.direction(route.get(index + 1));
        }
        if ((order != null) && (order.getFacing() != UnitOrders.FACING_AUTO)) {
            return order.getFacing();
        }
        Coords from = (index == 0) ? leaderPosition : route.get(index - 1);
        return from.equals(waypoint) ? leaderFacing : from.direction(waypoint);
    }
}
