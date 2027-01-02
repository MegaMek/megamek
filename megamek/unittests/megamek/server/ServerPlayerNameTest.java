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
package megamek.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.io.IOException;

import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.net.connections.AbstractConnection;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests the name a joining player sends to the server, through the packet it arrives in. */
class ServerPlayerNameTest {

    private static final int CONNECTION_ID = 7;

    private Server server;
    private Game game;

    @BeforeEach
    void setUp() throws IOException {
        game = new Game();
        TWGameManager gameManager = new TWGameManager();
        gameManager.setGame(game);
        server = spy(new Server(null, 0, gameManager));

        AbstractConnection connection = mock(AbstractConnection.class);
        when(connection.getId()).thenReturn(CONNECTION_ID);
        doReturn(connection).when(server).getPendingConnection(CONNECTION_ID);
    }

    @AfterEach
    void tearDown() {
        server.die();
    }

    @Test
    void aNameWithTagsArrivesAsPlainText() {
        join("<i>Bob</i>");

        assertEquals("(i)Bob(/i)", game.getPlayer(CONNECTION_ID).getName());
    }

    @Test
    void anOrdinaryNameIsKept() {
        join("O'Brien & Sons");

        assertEquals("O'Brien & Sons", game.getPlayer(CONNECTION_ID).getName());
    }

    @Test
    void aReturningPlayerIsStillRecognised() {
        Player ghost = new Player(2, "<i>Bob</i>");
        ghost.setGhost(true);
        game.addPlayer(2, ghost);

        join("<i>Bob</i>");

        assertEquals(1, game.getPlayersList().size());
        assertFalse(game.getPlayer(2).isGhost());
    }

    private void join(String name) {
        server.handle(CONNECTION_ID, new Packet(PacketCommand.CLIENT_NAME, name, false));
    }
}
