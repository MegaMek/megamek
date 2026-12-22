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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicInteger;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.net.connections.AbstractConnection;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.enums.PacketFailureCode;
import megamek.common.net.packets.Packet;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that a packet handler which throws cannot take down the server thread that dispatched the packet.
 * {@link Server#handle(int, Packet)} runs on the packet pump thread and on the connection receive thread; an
 * exception escaping it would end the pump loop, after which the server ignores every further packet from every
 * client without any indication that it has stopped listening.
 */
class ServerPacketHandlingTest {

    private static final int TEST_CONNECTION_ID = 0;
    private static final int INCOMING_CONNECTION_ID = 12;
    private static final int RETURNING_PLAYER_ID = 7;
    private static final String RETURNING_PLAYER_NAME = "Returning Player";

    private Server server;
    private TWGameManager gameManager;

    @BeforeEach
    void setUp() throws IOException {
        gameManager = spy(new TWGameManager());
        Game game = new Game();
        Player player = new Player(TEST_CONNECTION_ID, "Test Player");
        game.addPlayer(TEST_CONNECTION_ID, player);
        gameManager.setGame(game);

        // Port 0 binds an ephemeral port, so the test never collides with a running server
        server = new Server(null, 0, gameManager);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.die();
        }
    }

    @Test
    void anExceptionFromAPacketHandlerDoesNotEscapeTheDispatchingThread() {
        doThrow(new IllegalArgumentException("board is the wrong size, expected 2x2, got 0x0"))
              .when(gameManager).handlePacket(anyInt(), any());

        assertDoesNotThrow(() -> server.handle(TEST_CONNECTION_ID,
              new Packet(PacketCommand.LOBBY_GENERATE_BOARD)));
    }

    @Test
    void theServerKeepsHandlingPacketsAfterAHandlerThrew() {
        doThrow(new IllegalStateException("first packet fails"))
              .doNothing()
              .when(gameManager).handlePacket(anyInt(), any());

        server.handle(TEST_CONNECTION_ID, new Packet(PacketCommand.LOBBY_GENERATE_BOARD));

        // The dispatching thread survived the first packet, so the next one is still processed
        assertDoesNotThrow(() -> server.handle(TEST_CONNECTION_ID,
              new Packet(PacketCommand.LOBBY_GENERATE_BOARD)));

        // Not throwing is not enough on its own: an early return inside handle() would be just as silent.
        // Assert the second packet actually reached the handler.
        verify(gameManager, times(2)).handlePacket(anyInt(), any());
    }

    @Test
    void aTargetedServerChatIsConfirmedToTheSendingConnection() {
        server = spy(server);
        AbstractConnection sendingConnection = mock(AbstractConnection.class);
        doReturn(sendingConnection).when(server).getConnection(TEST_CONNECTION_ID);
        long packetNumber = 42L;
        Packet chat = new Packet(PacketCommand.CHAT, "Selected units", Player.PLAYER_NONE)
              .withPacketNumber(packetNumber);

        server.handle(TEST_CONNECTION_ID, chat);

        verify(sendingConnection).send(argThat(response ->
              response.command() == PacketCommand.PACKET_CONFIRMATION
                    && response.getObject(0).equals(packetNumber)));
    }

    @Test
    void aReturningPlayerNamePacketIsConfirmedUsingTheMatchedPlayerId() {
        Player returningPlayer = new Player(RETURNING_PLAYER_ID, RETURNING_PLAYER_NAME);
        returningPlayer.setGhost(true);
        gameManager.getGame().addPlayer(RETURNING_PLAYER_ID, returningPlayer);

        server = spy(server);
        AbstractConnection pendingConnection = mock(AbstractConnection.class);
        AtomicInteger connectionId = new AtomicInteger(INCOMING_CONNECTION_ID);
        when(pendingConnection.getId()).thenAnswer(invocation -> connectionId.get());
        doAnswer(invocation -> {
            connectionId.set(invocation.getArgument(0));
            return null;
        }).when(pendingConnection).setId(anyInt());
        doReturn(pendingConnection).when(server).getPendingConnection(INCOMING_CONNECTION_ID);
        doNothing().when(server).sendCurrentInfo(RETURNING_PLAYER_ID);

        long packetNumber = 48L;
        server.handle(INCOMING_CONNECTION_ID,
              new Packet(PacketCommand.CLIENT_NAME, RETURNING_PLAYER_NAME, false).withPacketNumber(packetNumber));

        assertFalse(returningPlayer.isGhost());
        assertEquals(RETURNING_PLAYER_ID, connectionId.get());
        assertNull(server.getConnection(INCOMING_CONNECTION_ID));
        assertEquals(pendingConnection, server.getConnection(RETURNING_PLAYER_ID));
        verify(pendingConnection).send(argThat(response ->
              response.command() == PacketCommand.PACKET_CONFIRMATION
                    && response.getObject(0).equals(packetNumber)));
    }

    @Test
    void aRejectedPacketReceivesAFailureResponse() {
        server = spy(server);
        AbstractConnection sendingConnection = mock(AbstractConnection.class);
        doReturn(sendingConnection).when(server).getConnection(TEST_CONNECTION_ID);
        doThrow(new PacketProcessingException(Messages.getString("Server.packet.moveRejected")))
                    .when(gameManager).handlePacket(anyInt(), any());
        long packetNumber = 43L;

        server.handle(TEST_CONNECTION_ID,
                    new Packet(PacketCommand.ENTITY_MOVE, 1, null).withPacketNumber(packetNumber));

        verify(sendingConnection).send(argThat(response ->
                    response.command() == PacketCommand.PACKET_FAILURE
                          && response.getObject(0).equals(packetNumber)
                          && response.getObject(1).equals(Messages.getString("Server.packet.moveRejected"))));
    }

    @Test
    void aRuleBlockedPacketIncludesItsFailureCode() {
        server = spy(server);
        AbstractConnection sendingConnection = mock(AbstractConnection.class);
        doReturn(sendingConnection).when(server).getConnection(TEST_CONNECTION_ID);
        doThrow(PacketProcessingException.ruleBlocked(Messages.getString("Server.packet.modeChangeBlocked")))
              .when(gameManager).handlePacket(anyInt(), any());
        long packetNumber = 46L;

        server.handle(TEST_CONNECTION_ID,
              new Packet(PacketCommand.ENTITY_MODE_CHANGE, 1, 2, 3).withPacketNumber(packetNumber));

        verify(sendingConnection).send(argThat(response ->
              response.command() == PacketCommand.PACKET_FAILURE
                    && response.getObject(0).equals(packetNumber)
                    && response.getObject(1).equals(Messages.getString("Server.packet.modeChangeBlocked"))
                    && response.getObject(2) == PacketFailureCode.RULE_BLOCKED));
    }

    @Test
    void packetsDiscardedByALobbyResetReceiveFailureResponses() throws Exception {
        server = spy(server);
        AbstractConnection sendingConnection = mock(AbstractConnection.class);
        doReturn(sendingConnection).when(server).getConnection(TEST_CONNECTION_ID);
        Field pauseGateField = Server.class.getDeclaredField("pauseGate");
        pauseGateField.setAccessible(true);
        PacketPauseGate pauseGate = (PacketPauseGate) pauseGateField.get(server);
        pauseGate.pause();

        long packetNumber = 47L;
        Packet heldMove = new Packet(PacketCommand.ENTITY_MOVE, 1, null).withPacketNumber(packetNumber);
        pauseGate.holdIfPaused(new Server.ReceivedPacket(TEST_CONNECTION_ID, heldMove));

        server.endPauseForLobby();

        verify(sendingConnection).send(argThat(response ->
              response.command() == PacketCommand.PACKET_FAILURE
                    && response.getObject(0).equals(packetNumber)
                    && response.getObject(1).equals(Messages.getString("Server.packet.discardedByLobby"))));
        assertFalse(pauseGate.isPaused());
    }

    @Test
    void aGameLoadWithoutAChecksumIsAccepted() {
        server = spy(server);
        AbstractConnection sendingConnection = mock(AbstractConnection.class);
        doReturn(sendingConnection).when(server).getConnection(TEST_CONNECTION_ID);
        clearInvocations(gameManager);
        long packetNumber = 44L;
        Game receivedGame = new Game();

        server.handle(TEST_CONNECTION_ID,
              new Packet(PacketCommand.LOAD_GAME, receivedGame).withPacketNumber(packetNumber));

        verify(sendingConnection).send(argThat(response ->
              response.command() == PacketCommand.PACKET_CONFIRMATION
                    && response.getObject(0).equals(packetNumber)));
        verify(gameManager).setGame(receivedGame);
    }

    @Test
    void aGameLoadWithAnInvalidLegacyChecksumIsAccepted() {
        server = spy(server);
        AbstractConnection sendingConnection = mock(AbstractConnection.class);
        doReturn(sendingConnection).when(server).getConnection(TEST_CONNECTION_ID);
        Game receivedGame = new Game();
        long packetNumber = 45L;

        server.handle(TEST_CONNECTION_ID,
              new Packet(PacketCommand.LOAD_GAME, receivedGame, "incorrect checksum").withPacketNumber(packetNumber));

        verify(sendingConnection).send(argThat(response ->
              response.command() == PacketCommand.PACKET_CONFIRMATION
                    && response.getObject(0).equals(packetNumber)));
        verify(gameManager).setGame(receivedGame);
    }
}
