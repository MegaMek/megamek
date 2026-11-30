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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.net.connections.AbstractConnection;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link Server#remapConnIds}, which keeps connected players connected when {@code /load} or
 * {@code /loadScenario} replaces the game. The old game here is a scenario whose factions nobody had claimed
 * (ghosts without a connection) plus one connected player.
 */
class RemapConnIdsTest {

    private static final int CONNECTED_ID = 2;

    private Server server;
    private AbstractConnection connection;
    private final Map<String, Integer> nameToId = new HashMap<>();
    private final Map<Integer, String> idToName = new HashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        TWGameManager gameManager = new TWGameManager();
        // Port 0 binds an ephemeral port, so the test never collides with a running server
        server = new Server(null, 0, gameManager);
        server.setGame(gameWith("Thirtieth Marik Militia", "Kell Hounds"));
        Player connected = new Player(CONNECTED_ID, "Tester");
        server.getGame().addPlayer(CONNECTED_ID, connected);

        connection = mock(AbstractConnection.class);
        connectionIds().put(CONNECTED_ID, connection);
        for (Player player : server.getGame().getPlayersList()) {
            nameToId.put(player.getName(), player.getId());
            idToName.put(player.getId(), player.getName());
        }
    }

    @AfterEach
    void tearDown() {
        server.die();
    }

    /** Two unclaimed factions with ids 0 and 1, as a freshly started scenario has. */
    private static Game gameWith(String firstFaction, String secondFaction) {
        Game game = new Game();
        game.addPlayer(0, new Player(0, firstFaction));
        game.addPlayer(1, new Player(1, secondFaction));
        return game;
    }

    @SuppressWarnings("unchecked")
    private Map<Integer, AbstractConnection> connectionIds() throws ReflectiveOperationException {
        Field field = Server.class.getDeclaredField("connectionIds");
        field.setAccessible(true);
        return (Map<Integer, AbstractConnection>) field.get(server);
    }

    @Test
    void aConnectedPlayerNotInTheNewGameStaysConnectedAsAnObserver() throws Exception {
        server.setGame(gameWith("Strike", "Assault"));

        server.remapConnIds(nameToId, idToName);

        Player tester = server.getGame().getPlayersList().stream()
              .filter(player -> player.getName().equals("Tester"))
              .findFirst().orElse(null);
        assertNotNull(tester);
        assertTrue(tester.isObserver());
        assertSame(connection, connectionIds().get(tester.getId()));
        verify(connection).setId(tester.getId());
        assertEquals(1, connectionIds().size());
    }

    @Test
    void aConnectedPlayerTakesOverTheFactionWithTheirName() throws Exception {
        server.setGame(gameWith("Tester", "Assault"));

        server.remapConnIds(nameToId, idToName);

        Player faction = server.getGame().getPlayer(0);
        assertEquals("Tester", faction.getName());
        assertFalse(faction.isGhost());
        assertSame(connection, connectionIds().get(0));
        verify(connection).setId(0);
        assertEquals(1, connectionIds().size());
        assertTrue(server.getGame().getPlayer(1).isGhost());
    }
}
