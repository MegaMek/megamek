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

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import megamek.client.ui.Messages;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;

/**
 * Where each of the player's orders stands, as an operations display tracks a tasking: issued (sent, not yet echoed
 * by the server), acknowledged, in progress (waypoint n of m), complete, blocked (with why), suspended by the contact
 * rule, or overridden by the bot. It keeps how many waypoints each route had when given, to count them off.
 */
public final class OrderStatus {

    /** The stages of an order. */
    public enum Stage {
        NONE, ISSUED, ACKNOWLEDGED, IN_PROGRESS, COMPLETE, BLOCKED, SUSPENDED, OVERRIDDEN;

        /** @return the stage's badge text */
        public String badge() {
            return Messages.getString("Commander.status." + name());
        }
    }

    /**
     * An order's stage.
     *
     * @param stage   the stage
     * @param reached waypoints reached
     * @param total   waypoints in the route as given
     * @param why     why it is blocked, suspended or overridden, in plain words, or an empty text
     */
    public record Status(Stage stage, int reached, int total, String why) {

        /** @return the stage as the badge and the lists show it, such as "IN PROGRESS 2/4" */
        public String text() {
            return (stage == Stage.IN_PROGRESS) ? Messages.getString("Commander.status.progress", reached, total)
                  : stage.badge();
        }
    }

    private final Map<Integer, Integer> totals = new HashMap<>();
    private final Map<Integer, Boolean> had = new HashMap<>();
    // the round a dropped route was found blocked, and why: shown as blocked until a new order
    private final Map<Integer, Integer> blockedRound = new HashMap<>();
    private final Map<Integer, String> blockedWhy = new HashMap<>();

    /**
     * @param unit      the unit
     * @param shown     its orders as the window shows them: those just sent while the server has not echoed them
     * @param isPending {@code true} while the window waits for the server to echo the orders it sent
     * @param decision  the rule that last decided the unit's move this round, if the bot is known
     * @param round     the current round
     *
     * @return where its order stands
     */
    public synchronized Status statusOf(Entity unit, UnitOrders shown, boolean isPending,
          Optional<BotView.Decision> decision, int round) {
        int id = unit.getId();
        boolean hasOrder = shown.hasRoute() || shown.hasAttackOrder() || shown.getFormation().isPresent();
        int left = shown.getRoute().size();
        int total = Math.max(totals.getOrDefault(id, 0), left);
        if (left > totals.getOrDefault(id, 0) || (left == 0)) {
            // a new route, or longer than the one counted: it is counted from here
            totals.put(id, left);
            total = left;
        }
        if (isPending) {
            had.put(id, hasOrder);
            return new Status(Stage.ISSUED, 0, total, "");
        }
        if (!hasOrder) {
            boolean before = had.getOrDefault(id, false);
            had.put(id, false);
            // a route CASPAR dropped this round because it could not get there was blocked, not carried out
            if (before && decision.isPresent() && (decision.get().round() == round)
                  && (BotReasons.deviationOf(decision.get().rule(), decision.get().detail())
                  == BotReasons.Deviation.FORCED)) {
                blockedRound.put(id, round);
                blockedWhy.put(id, BotReasons.sentence(decision.get().rule(), decision.get().detail()));
            }
            if (blockedRound.containsKey(id)) {
                // until the commander gives it a new order
                return new Status(Stage.BLOCKED, 0, 0, blockedWhy.getOrDefault(id, ""));
            }
            return new Status(before ? Stage.COMPLETE : Stage.NONE, 0, 0, "");
        }
        blockedRound.remove(id);
        had.put(id, true);
        if (decision.isPresent() && (decision.get().round() == round)) {
            BotView.Decision ruled = decision.get();
            String why = BotReasons.sentence(ruled.rule(), ruled.detail());
            switch (BotReasons.deviationOf(ruled.rule(), ruled.detail())) {
                case OVERRIDE -> {
                    return new Status(Stage.OVERRIDDEN, 0, total, why);
                }
                case FORCED -> {
                    return new Status(Stage.BLOCKED, 0, total, why);
                }
                case INITIATIVE -> {
                    return new Status(Stage.SUSPENDED, 0, total, why);
                }
                default -> {
                }
            }
        }
        if (shown.hasRoute()) {
            int reached = Math.max(0, total - left);
            return (reached == 0) ? new Status(Stage.ACKNOWLEDGED, 0, total, "")
                  : new Status(Stage.IN_PROGRESS, reached, total, "");
        }
        return new Status(Stage.ACKNOWLEDGED, 0, 0, "");
    }
}
