/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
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
package megamek.server.commands;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

import megamek.common.Player;
import megamek.server.Server;

/**
 * Replaces the server's game (with a saved game or a scenario) while keeping the connected players connected: a
 * connected player whose name matches a player in the new game takes that player over; everyone else becomes an
 * observer. Used by {@code /load} and {@code /loadScenario}.
 */
final class GameReplacer {

    private GameReplacer() {
    }

    /**
     * @param server      the server
     * @param replacement puts the new game on the server and returns {@code true}, or returns {@code false} if it could not
     *
     * @return the result of the replacement
     */
    static boolean replace(Server server, BooleanSupplier replacement) {
        // Keep track of the current id to name mapping
        Map<String, Integer> nameToIdMap = new HashMap<>();
        Map<Integer, String> idToNameMap = new HashMap<>();
        for (Player p : server.getGame().getPlayersList()) {
            nameToIdMap.put(p.getName(), p.getId());
            idToNameMap.put(p.getId(), p.getName());
        }

        if (!replacement.getAsBoolean()) {
            return false;
        }
        server.remapConnIds(nameToIdMap, idToNameMap);
        // update all the clients with the new game info
        server.forEachConnection(conn -> server.sendCurrentInfo(conn.getId()));
        return true;
    }
}
