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

import java.util.Optional;

import megamek.common.board.Coords;

/**
 * What the window can read of the bot that plays the side, for the commander's view of its intent: the rule that last
 * decided each unit's move, the behavior it is in, its next waypoint, and the move it turned down. Read only; the bot
 * is ordered through {@code /unitOrder} alone.
 */
public interface BotView {

    /** A view of no bot: nothing is known. */
    BotView NONE = new BotView() {};

    /**
     * The rule that decided a unit's move.
     *
     * @param round  the round
     * @param rule   the rule's id, such as {@code PLAYER_ROUTE}
     * @param detail what the rule made of it
     */
    record Decision(int round, String rule, String detail) {}

    /**
     * The move a unit chose and the best one it turned down.
     *
     * @param round        the round
     * @param chosenEnd    where the chosen move ends
     * @param chosenRank   its score
     * @param rejectedEnd  where the move turned down ends
     * @param rejectedRank its score
     */
    record Alternative(int round, Coords chosenEnd, double chosenRank, Coords rejectedEnd, double rejectedRank) {}

    /** @return the rule that last decided the unit's move */
    default Optional<Decision> decision(int unitId) {
        return Optional.empty();
    }

    /** @return the behavior the bot has the unit in, such as {@code Engaged} */
    default Optional<String> behavior(int unitId) {
        return Optional.empty();
    }

    /** @return the bot's next waypoint for the unit */
    default Optional<Coords> waypoint(int unitId) {
        return Optional.empty();
    }

    /** @return the move the unit chose last and the best it turned down */
    default Optional<Alternative> alternative(int unitId) {
        return Optional.empty();
    }
}
