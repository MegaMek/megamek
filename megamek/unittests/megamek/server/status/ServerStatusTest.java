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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.Player;
import megamek.common.enums.GamePhase;
import megamek.common.game.Game;
import org.junit.jupiter.api.Test;

class ServerStatusTest {
    private static final String VERSION = "0.51.02";

    @Test
    void emptyLobbyHasNoOneAndRoundZero() {
        Game game = new Game();
        game.setPhase(GamePhase.LOUNGE);

        ServerStatus status = ServerStatus.of(game, 0, false, VERSION);

        assertTrue(status.inLobby());
        assertEquals("LOUNGE", status.phase());
        assertEquals(0, status.round());
        assertEquals(0, status.players());
        assertEquals(0, status.bots());
        assertEquals(0, status.observers());
        assertEquals(0, status.ghosts());
        assertEquals(0, status.connections());
    }

    @Test
    void lobbyReportsRoundZeroEvenIfTheGameCountedRounds() {
        Game game = new Game();
        game.setPhase(GamePhase.LOUNGE);
        game.setCurrentRound(4);

        assertEquals(0, ServerStatus.of(game, 0, false, VERSION).round());
    }

    @Test
    void gameInProgressCountsEachKindOfPlayerOnce() {
        Game game = new Game();
        game.addPlayer(0, new Player(0, "Natasha Kerensky"));
        game.addPlayer(1, new Player(1, "Morgan Kell"));
        Player bot = new Player(2, "Princess");
        bot.setBot(true);
        game.addPlayer(2, bot);
        Player observer = new Player(3, "Watcher");
        observer.setObserver(true);
        game.addPlayer(3, observer);
        Player droppedPlayer = new Player(4, "Dropped");
        droppedPlayer.setGhost(true);
        game.addPlayer(4, droppedPlayer);
        game.setPhase(GamePhase.FIRING);
        game.setCurrentRound(6);

        ServerStatus status = ServerStatus.of(game, 4, true, VERSION);

        assertFalse(status.inLobby());
        assertEquals("FIRING", status.phase());
        assertEquals(6, status.round());
        assertEquals(2, status.players());
        assertEquals(1, status.bots());
        assertEquals(1, status.observers());
        assertEquals(1, status.ghosts());
        assertEquals(4, status.connections());
        assertTrue(status.passworded());
        assertEquals(VERSION, status.version());
    }

    @Test
    void jsonHasEveryFieldAndNoPlayerNames() {
        Game game = new Game();
        game.addPlayer(0, new Player(0, "Natasha Kerensky"));
        game.setPhase(GamePhase.MOVEMENT);
        game.setCurrentRound(2);

        String json = ServerStatusService.toJson(ServerStatus.of(game, 1, false, VERSION));

        assertEquals("{\"version\":\"0.51.02\",\"phase\":\"MOVEMENT\",\"inLobby\":false,\"round\":2,\"players\":1,"
              + "\"bots\":0,\"observers\":0,\"ghosts\":0,\"connections\":1,\"passworded\":false}", json);
        assertFalse(json.contains("Kerensky"));
    }
}
