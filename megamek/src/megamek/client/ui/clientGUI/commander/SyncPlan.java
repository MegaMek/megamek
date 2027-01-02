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

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.board.Coords;
import megamek.common.orders.UnitOrders;

/**
 * A unit's row of the synchronisation strip: where it went last round, and where its orders take it this round and
 * the next three - as far as its move points go along its planned path each round. What has happened is a fact; what
 * is to come is a plan, and is drawn dashed.
 */
public final class SyncPlan {

    /** How many rounds ahead the strip looks. */
    public static final int AHEAD = 3;

    /**
     * A cell of the strip.
     *
     * @param round   its round
     * @param text    what the unit does in it
     * @param planned {@code true} for a plan, {@code false} for what happened
     */
    public record Cell(int round, String text, boolean planned) {}

    private SyncPlan() {}

    /**
     * @param orders      the unit's orders as shown
     * @param path        its planned path along its route, starting where it stands, if worked out
     * @param movePoints  its move points a round
     * @param round       the current round
     * @param lastWent    where it ended last round, if known
     * @param targetName  its attack target's name, if it has one
     *
     * @return last round's cell, this round's and the next ones'
     */
    public static List<Cell> cells(UnitOrders orders, Optional<List<Coords>> path, int movePoints, int round,
          @Nullable Coords lastWent, @Nullable String targetName) {
        List<Cell> cells = new ArrayList<>();
        cells.add(new Cell(round - 1, (lastWent == null) ? Messages.getString("Commander.sync.unknown")
              : lastWent.getBoardNum(), false));
        for (int ahead = 0; ahead <= AHEAD; ahead++) {
            cells.add(new Cell(round + ahead, planned(orders, path, movePoints, ahead, targetName), true));
        }
        return cells;
    }

    private static String planned(UnitOrders orders, Optional<List<Coords>> path, int movePoints, int ahead,
          @Nullable String targetName) {
        boolean onTheMove = orders.getAttackOrder().map(megamek.common.orders.AttackOrder::isOnTheMove)
              .orElse(false);
        if (orders.hasAttackOrder() && !(onTheMove && orders.hasRoute())) {
            return Messages.getString("Commander.sync.attack", (targetName == null) ? "?" : targetName);
        }
        if (!orders.hasRoute()) {
            return Messages.getString((orders.getHoldSinceRound() >= 0) || orders.isPaused()
                  ? "Commander.sync.hold" : "Commander.sync.free");
        }
        if (path.isEmpty() || (path.get().size() < 2)) {
            Coords next = orders.getRoute().get(0);
            return Messages.getString("Commander.sync.toward", next.getBoardNum());
        }
        List<Coords> steps = path.get();
        int step = Math.max(1, movePoints);
        int before = Math.min(steps.size() - 1, ahead * step);
        int after = Math.min(steps.size() - 1, (ahead + 1) * step);
        if (before == (steps.size() - 1)) {
            return Messages.getString("Commander.sync.there", steps.get(steps.size() - 1).getBoardNum());
        }
        Coords end = steps.get(after);
        return (after == (steps.size() - 1)) ? Messages.getString("Commander.sync.arrive", end.getBoardNum())
              : end.getBoardNum();
    }
}
