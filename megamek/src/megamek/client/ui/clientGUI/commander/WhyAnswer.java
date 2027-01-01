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

import megamek.client.ui.Messages;
import megamek.common.board.Coords;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;

/**
 * "Why?" for a unit: an answer against the player's own order, in one or two causes - what the bot is doing with the
 * order, what in the unit's situation stands against it (enemies that can hit the ordered hex, a waypoint dropped, the
 * bot putting the order aside) - and the move it weighed and turned down.
 */
public final class WhyAnswer {

    private WhyAnswer() {}

    /**
     * @param unit        the unit
     * @param orders      its orders as the window shows them
     * @param status      where its order stands
     * @param decision    the rule that last decided its move
     * @param behavior    the bot's behavior for it
     * @param alternative the move it chose and the best it turned down
     * @param deviation   its last deviation from the projection
     * @param threatAtOrdered how many seen enemies can hit the hex it was ordered to
     *
     * @return the answer: a heading line, then one or two causes, then the alternative if known
     */
    public static List<String> answer(Entity unit, UnitOrders orders, OrderStatus.Status status,
          Optional<BotView.Decision> decision, Optional<String> behavior, Optional<BotView.Alternative> alternative,
          Optional<DeviationTracker.Deviation> deviation, int threatAtOrdered) {
        int round = unit.getGame().getCurrentRound();
        // only this round's rule says what the bot does with the order now
        decision = decision.filter(ruled -> ruled.round() == round);
        boolean given = orders.hasRoute() || orders.hasAttackOrder() || orders.getFormation().isPresent();
        if (given && decision.isPresent() && "NO_ORDERS".equals(decision.get().rule())) {
            // decided before the order came: the bot has not planned with it yet
            decision = Optional.empty();
        }
        List<String> lines = new ArrayList<>();
        lines.add(Messages.getString("Commander.why.title", unit.getShortName()));
        boolean hasOrder = orders.hasRoute() || orders.hasAttackOrder() || orders.getFormation().isPresent();
        List<String> causes = new ArrayList<>();
        if (!hasOrder) {
            causes.add(Messages.getString("Commander.why.noOrder", behavior.map(BotReasons::stanceOf)
                  .orElse(Messages.getString("Commander.why.unknown"))));
        }
        if (decision.isPresent()) {
            BotView.Decision ruled = decision.get();
            BotReasons.Deviation kind = BotReasons.deviationOf(ruled.rule(), ruled.detail());
            String sentence = BotReasons.sentence(ruled.rule(), ruled.detail());
            String key = switch (kind) {
                case NONE -> "Commander.why.follows";
                case INITIATIVE -> "Commander.why.initiative";
                case FORCED -> "Commander.why.forced";
                case OVERRIDE -> "Commander.why.override";
            };
            if (hasOrder || (kind != BotReasons.Deviation.NONE)) {
                causes.add(Messages.getString(key, sentence));
            }
        } else if (hasOrder) {
            causes.add(Messages.getString("Commander.why.notYet", status.text()));
        }
        Optional<Coords> ordered = orders.getNextWaypoint();
        if (ordered.isPresent() && (threatAtOrdered > 0) && (causes.size() < 2)) {
            causes.add(Messages.getString("Commander.why.threat", ordered.get().getBoardNum(), threatAtOrdered));
        }
        if (deviation.isPresent() && (causes.size() < 2)) {
            DeviationTracker.Deviation strayed = deviation.get();
            causes.add(Messages.getString("Commander.why.strayed", strayed.at().getBoardNum(),
                  strayed.kind().displayName()));
        }
        causes.stream().limit(2).forEach(lines::add);
        alternative.ifPresent(weighed -> lines.add(Messages.getString("Commander.why.alternative",
              weighed.rejectedEnd().getBoardNum(), Math.round(weighed.rejectedRank()), weighed.chosenEnd().getBoardNum(),
              Math.round(weighed.chosenRank()))));
        return lines;
    }
}
