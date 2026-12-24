/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version.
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
 */
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import megamek.common.GameBoardTestCase;
import megamek.common.Player;
import megamek.common.actions.DodgeAction;
import megamek.common.enums.GamePhase;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.common.turns.SpecificEntityTurn;
import megamek.common.units.BipedMek;
import megamek.server.PacketProcessingException;
import megamek.server.Server;
import megamek.utils.ServerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(value = 60, unit = TimeUnit.SECONDS)
class RefusedAttackResendsTurnTest extends GameBoardTestCase {

    private static final int PLAYER_ID = 0;
    private static final int INVALID_ENTITY_ID = 9999;
    private static final int ENTITY_ID = 1;

    private TWGameManager gameManager;
    private Server server;
    private BipedMek mek;

    @BeforeEach
    void setUp() throws IOException {
        gameManager = spy(new TWGameManager());
        gameManager.setGame(getGame());
        server = ServerFactory.createServer(gameManager);
        Player player = new Player(PLAYER_ID, "Test");
        getGame().addPlayer(PLAYER_ID, player);

        mek = new BipedMek();
        mek.setOwner(player);
        mek.setId(ENTITY_ID);
        getGame().addEntity(mek);

        getGame().setPhase(GamePhase.FIRING);
        getGame().setTurnVector(List.of(new SpecificEntityTurn(PLAYER_ID, ENTITY_ID)));
        getGame().setTurnIndex(0, PLAYER_ID);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.die();
        }
    }

    @Test
    void unknownAttackerEntityResendsTheTurnBeforeRejectingThePacket() {
        assertThrows(PacketProcessingException.class, () -> gameManager.handlePacket(PLAYER_ID,
              new Packet(PacketCommand.ENTITY_ATTACK, INVALID_ENTITY_ID, List.of())));

        verifyTurnResent();
    }

    @Test
    void invalidActionAttackerResendsTheTurnBeforeRejectingThePacket() {
        assertThrows(PacketProcessingException.class, () -> gameManager.handlePacket(PLAYER_ID,
              new Packet(PacketCommand.ENTITY_ATTACK, mek.getId(), List.of(new DodgeAction(INVALID_ENTITY_ID)))));

        verifyTurnResent();
    }

    private void verifyTurnResent() {
        verify(gameManager).send(eq(PLAYER_ID),
              argThat(packet -> packet.command() == PacketCommand.SENDING_TURNS));
        verify(gameManager).send(eq(PLAYER_ID),
              argThat(packet -> (packet.command() == PacketCommand.TURN)
                    && Integer.valueOf(PLAYER_ID).equals(packet.getObject(1))));
    }
}
