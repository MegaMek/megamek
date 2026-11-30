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

package megamek.server.status;

import megamek.common.Player;
import megamek.common.enums.GamePhase;
import megamek.common.game.IGame;

/**
 * A snapshot of what a server is doing, shared by {@link ServerStatusService} as JSON so a web page can show whether
 * anyone is playing. It holds counts only, never player names.
 *
 * @param version     the MegaMek version the server runs
 * @param phase       the current game phase, by enum name (for example {@code LOUNGE} or {@code FIRING})
 * @param inLobby     {@code true} while the game is still in the lobby
 * @param round       the current game round; {@code 0} in the lobby
 * @param players     connected human players, not counting observers
 * @param bots        bot players
 * @param observers   connected human observers
 * @param ghosts      players who dropped out and have not reconnected
 * @param connections open client connections, bots included; {@code 0} means nobody is on the server
 * @param passworded  {@code true} if the server needs a password to join
 */
public record ServerStatus(String version, String phase, boolean inLobby, int round, int players, int bots,
      int observers, int ghosts, int connections, boolean passworded) {

    /**
     * Builds a status snapshot from a game. Safe to call from a thread other than the server's: it only reads simple
     * values and a copy of the player list.
     *
     * @param game        the server's game
     * @param connections the number of open client connections
     * @param passworded  whether the server needs a password
     * @param version     the MegaMek version text
     *
     * @return the snapshot
     */
    public static ServerStatus of(IGame game, int connections, boolean passworded, String version) {
        int humanCount = 0;
        int botCount = 0;
        int observerCount = 0;
        int ghostCount = 0;
        for (Player player : game.getPlayersList()) {
            if (player.isGhost()) {
                ghostCount++;
            } else if (player.isBot()) {
                botCount++;
            } else if (player.isObserver()) {
                observerCount++;
            } else {
                humanCount++;
            }
        }
        GamePhase phase = game.getPhase();
        boolean isInLobby = phase.isLounge() || phase.isUnknown();
        int round = isInLobby ? 0 : game.getCurrentRound();
        return new ServerStatus(version, phase.name(), isInLobby, round, humanCount, botCount, observerCount,
              ghostCount, connections, passworded);
    }
}
