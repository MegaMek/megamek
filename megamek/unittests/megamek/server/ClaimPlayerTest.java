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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.lang.reflect.Field;
import java.util.Map;

import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.net.connections.AbstractConnection;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link Server#claimPlayer}: a connected player without units takes over a ghost player slot.
 */
class ClaimPlayerTest {

    private static final int GHOST = 0;
    private static final int PLAYED = 1;
    private static final int CLAIMER = 2;

    private Server server;
    private AbstractConnection connection;

    @BeforeEach
    void setUp() throws Exception {
        // Port 0 binds an ephemeral port, so the test never collides with a running server
        server = new Server(null, 0, new TWGameManager());
        Game game = new Game();
        game.addPlayer(GHOST, new Player(GHOST, "Thirtieth Marik Militia"));
        game.addPlayer(PLAYED, new Player(PLAYED, "Kell Hounds"));
        server.setGame(game);
        // setGame marks everyone as a ghost; the Kell Hounds player is connected in this test
        server.getGame().getPlayer(PLAYED).setGhost(false);
        server.getGame().addPlayer(CLAIMER, new Player(CLAIMER, "Tester"));

        connection = mock(AbstractConnection.class);
        connectionIds().put(CLAIMER, connection);
    }

    @AfterEach
    void tearDown() {
        server.die();
    }

    @SuppressWarnings("unchecked")
    private Map<Integer, AbstractConnection> connectionIds() throws ReflectiveOperationException {
        Field field = Server.class.getDeclaredField("connectionIds");
        field.setAccessible(true);
        return (Map<Integer, AbstractConnection>) field.get(server);
    }

    @Test
    void theConnectionMovesToTheGhostAndTheOldPlayerLeaves() throws Exception {
        assertTrue(server.claimPlayer(CLAIMER, GHOST));

        assertSame(connection, connectionIds().get(GHOST));
        assertNull(connectionIds().get(CLAIMER));
        verify(connection).setId(GHOST);
        assertFalse(server.getGame().getPlayer(GHOST).isGhost());
        assertNull(server.getGame().getPlayer(CLAIMER));
    }

    @Test
    void aConnectedPlayerCannotBeClaimed() throws Exception {
        assertFalse(server.claimPlayer(CLAIMER, PLAYED));

        assertSame(connection, connectionIds().get(CLAIMER));
        verify(connection, never()).setId(PLAYED);
        assertTrue(server.getGame().getPlayer(CLAIMER) != null);
    }
}
