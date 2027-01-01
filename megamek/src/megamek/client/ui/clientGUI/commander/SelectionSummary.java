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
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntFunction;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.orders.AttackOrder;
import megamek.common.orders.FormationOrder;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;

/**
 * What the Commander window's selection panel says about each selected unit: its name, how whole it is, and what it
 * has been told to do - attack whom, move where, hold, or use its own judgement - and the formation it keeps.
 */
public final class SelectionSummary {

    /**
     * One selected unit, as the panel shows it.
     *
     * @param unitId the unit
     * @param name   its name
     * @param health the share of its armour and structure left, 0 to 1
     * @param order  what it is doing, in words
     */
    public record Row(int unitId, String name, double health, String order) {}

    private final IntFunction<Entity> unitOf;
    private final Function<Entity, UnitOrders> ordersOf;

    /**
     * @param unitOf   a unit by ID, or {@code null}
     * @param ordersOf a unit's orders as shown, those just given included
     */
    public SelectionSummary(IntFunction<Entity> unitOf, Function<Entity, UnitOrders> ordersOf) {
        this.unitOf = unitOf;
        this.ordersOf = ordersOf;
    }

    /**
     * @param unitIds the selected units
     *
     * @return a row for each that is still in the game, in selection order
     */
    public List<Row> rows(Collection<Integer> unitIds) {
        List<Row> rows = new ArrayList<>();
        for (int unitId : unitIds) {
            Entity unit = unitOf.apply(unitId);
            if (unit != null) {
                rows.add(new Row(unitId, unit.getShortName(), UnitHealth.fraction(unit), orderText(ordersOf.apply(unit))));
            }
        }
        return rows;
    }

    public String orderText(UnitOrders orders) {
        String doing;
        Optional<AttackOrder> attack = orders.getAttackOrder();
        if (attack.isPresent() && !attack.get().isOnTheMove()) {
            Entity target = unitOf.apply(attack.get().getTargetId());
            doing = Messages.getString("Commander.selection.attack", (target == null)
                  ? String.valueOf(attack.get().getTargetId()) : target.getShortName());
        } else if (orders.hasRoute()) {
            List<megamek.common.board.Coords> route = orders.getRoute();
            String end = route.get(route.size() - 1).getBoardNum();
            doing = (route.size() > 1) ? Messages.getString("Commander.selection.moveVia", end, route.size() - 1)
                  : Messages.getString("Commander.selection.move", end);
        } else if (orders.isPaused()) {
            doing = Messages.getString("Commander.selection.hold");
        } else {
            doing = Messages.getString("Commander.selection.free");
        }
        if (attack.isPresent() && attack.get().isOnTheMove()) {
            // fire on the move goes with whatever the unit is doing
            Entity target = unitOf.apply(attack.get().getTargetId());
            doing = Messages.getString("Commander.selection.fireOnMove", doing, (target == null)
                  ? String.valueOf(attack.get().getTargetId()) : target.getShortName());
        }
        @Nullable FormationOrder formation = orders.getFormation().orElse(null);
        return (formation == null) ? doing : Messages.getString("Commander.selection.inFormation", doing,
              FormationChoice.displayName(formation.getShape()));
    }
}
