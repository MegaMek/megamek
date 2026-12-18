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
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.concurrent.TimeUnit;

import megamek.common.GameBoardTestCase;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.enums.MoveStepType;
import megamek.common.moves.MovePath;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.common.turns.SpecificEntityTurn;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.VTOL;
import megamek.server.PacketProcessingException;
import megamek.server.Server;
import megamek.utils.ServerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * The server must refuse a path that deploys a unit already on the board (issue #9601). A DEPLOY step carries its own
 * hex, so before the fix a stale bot path put a landed fighter back at the map-edge hex it had walked on from.
 */
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class RepeatDeploymentRefusedTest extends GameBoardTestCase {

    private static final int PLAYER_ID = 0;
    private static final int ENTITY_ID = 1;
    private static final Coords CURRENT_HEX = new Coords(0, 0);
    private static final Coords OLD_ENTRY_HEX = new Coords(2, 0);

    private Server server;

    static {
        initializeBoard("REPEAT_DEPLOY_CLEAR", """
              size 3 1
              hex 0101 0 "" ""
              hex 0201 0 "" ""
              hex 0301 0 "" ""
              end""");
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.die();
        }
    }

    @Test
    void aPathThatDeploysADeployedUnitIsRefused() throws Exception {
        setBoard("REPEAT_DEPLOY_CLEAR");
        TWGameManager gameManager = spy(new TWGameManager());
        gameManager.setGame(getGame());
        server = ServerFactory.createServer(gameManager);
        Player player = new Player(PLAYER_ID, "Test");
        getGame().addPlayer(PLAYER_ID, player);

        VTOL unit = new VTOL();
        unit.setChassis("Test");
        unit.setModel("Deployed");
        unit.setMovementMode(EntityMovementMode.VTOL);
        unit.setCrew(new Crew(CrewType.CREW));
        unit.setOwner(player);
        unit.setId(ENTITY_ID);
        getGame().addEntity(unit);

        // A stale path, built while the unit stood at its old entry hex, that deploys it there
        unit.setPosition(OLD_ENTRY_HEX);
        MovePath stalePath = new MovePath(getGame(), unit);
        stalePath.addStep(MoveStepType.DEPLOY);

        // The unit is now on the board somewhere else
        unit.setPosition(CURRENT_HEX);
        unit.setDeployed(true);

        getGame().setPhase(GamePhase.MOVEMENT);
        getGame().setTurnVector(List.of(new SpecificEntityTurn(PLAYER_ID, ENTITY_ID)));
        getGame().setTurnIndex(0, PLAYER_ID);

        assertThrows(PacketProcessingException.class,
              () -> gameManager.handlePacket(PLAYER_ID, new Packet(PacketCommand.ENTITY_MOVE, ENTITY_ID, stalePath)));

        assertEquals(CURRENT_HEX, unit.getPosition(), "A deployed unit must not be moved back to a DEPLOY step's hex");
        verify(gameManager).send(eq(PLAYER_ID), argThat(packet -> packet.command() == PacketCommand.SENDING_TURNS));
        verify(gameManager).send(eq(PLAYER_ID), argThat(packet -> (packet.command() == PacketCommand.TURN)
              && Integer.valueOf(PLAYER_ID).equals(packet.getObject(1))));
    }
}
