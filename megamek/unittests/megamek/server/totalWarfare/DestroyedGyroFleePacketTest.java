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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.util.ArrayList;
import java.util.List;

import megamek.common.CriticalSlot;
import megamek.common.GameBoardTestCase;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.enums.MoveStepType;
import megamek.common.game.Game;
import megamek.common.game.GameTurn;
import megamek.common.moves.MovePath;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.Mek;
import megamek.server.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/** The server refuses a flee move from a standing `Mek whose destroyed gyro holds it in place (issue #9940). */
class DestroyedGyroFleePacketTest extends GameBoardTestCase {
    private static final String BOARD_NAME = "EMPTY_5x5_GYRO_FLEE";
    private static final int PLAYER_ID = 0;
    private static final int ENEMY_ID = 1;
    private static final int FLEEING_MEK_ID = 1;
    private static final int ENEMY_MEK_ID = 11;
    private static final Coords EDGE_HEX = new Coords(2, 0);

    private MockedStatic<Server> mockedServer;
    private TWGameManager gameManager;
    private Game game;

    static {
        StringBuilder boardText = new StringBuilder("size 5 5\n");
        for (int y = 1; y <= 5; y++) {
            for (int x = 1; x <= 5; x++) {
                boardText.append(String.format("hex %02d%02d 0 \"\" \"\"%n", x, y));
            }
        }
        boardText.append("end");
        initializeBoard(BOARD_NAME, boardText.toString());
    }

    @BeforeEach
    void beforeEach() {
        Server server = mock(Server.class);
        mockedServer = mockStatic(Server.class);
        mockedServer.when(Server::getServerInstance).thenReturn(server);

        gameManager = new TWGameManager();
        game = gameManager.getGame();
        game.setBoard(0, getBoard(BOARD_NAME));
        Player player = new Player(PLAYER_ID, "Player");
        player.setTeam(1);
        game.addPlayer(PLAYER_ID, player);
        Player enemy = new Player(ENEMY_ID, "Enemy");
        enemy.setTeam(2);
        game.addPlayer(ENEMY_ID, enemy);
        game.setPhase(GamePhase.MOVEMENT);

        Mek enemyMek = new BipedMek();
        enemyMek.setChassis("Enemy");
        enemyMek.setId(ENEMY_MEK_ID);
        enemyMek.setOwner(enemy);
        enemyMek.setCrew(new Crew(CrewType.SINGLE));
        enemyMek.setPosition(new Coords(2, 4));
        enemyMek.setDeployed(true);
        game.addEntity(enemyMek);

        List<GameTurn> turns = new ArrayList<>();
        turns.add(new GameTurn(PLAYER_ID));
        turns.add(new GameTurn(ENEMY_ID));
        game.setTurnVector(turns);
        game.setTurnIndex(0, PLAYER_ID);
    }

    @AfterEach
    void afterEach() {
        mockedServer.close();
    }

    /** Puts a standing Griffin-sized Mek on the north edge and sends the flee move the way a client does. */
    private void sendFleeFor(boolean isGyroDestroyed) {
        Mek mek = new BipedMek();
        mek.setChassis("Griffin");
        mek.setId(FLEEING_MEK_ID);
        mek.setOwner(game.getPlayer(PLAYER_ID));
        mek.setCrew(new Crew(CrewType.SINGLE));
        mek.setWeight(55.0);
        mek.setOriginalWalkMP(5);
        mek.setGyroType(Mek.GYRO_STANDARD);
        for (int slot = 3; slot <= 6; slot++) {
            CriticalSlot gyroSlot = new CriticalSlot(CriticalSlot.TYPE_SYSTEM, Mek.SYSTEM_GYRO);
            gyroSlot.setHit(isGyroDestroyed);
            gyroSlot.setDestroyed(isGyroDestroyed);
            mek.setCritical(Mek.LOC_CENTER_TORSO, slot, gyroSlot);
        }
        mek.setPosition(EDGE_HEX);
        mek.setDeployed(true);
        game.addEntity(mek);

        MovePath fleePath = new MovePath(game, mek);
        fleePath.addStep(MoveStepType.FLEE);
        gameManager.handlePacket(PLAYER_ID, new Packet(PacketCommand.ENTITY_MOVE, FLEEING_MEK_ID, fleePath));
    }

    @Test
    @DisplayName("A Mek with a working gyro flees off the map")
    void workingGyroMekFlees() {
        sendFleeFor(false);

        assertNull(game.getEntity(FLEEING_MEK_ID), "Control case: the undamaged Mek leaves the map");
    }

    @Test
    @DisplayName("A standing Mek with a destroyed gyro stays on the map when it tries to flee")
    void destroyedGyroMekStays() {
        sendFleeFor(true);

        assertNotNull(game.getEntity(FLEEING_MEK_ID), "The gyro-less Mek cannot walk off, so it must stay");
        assertFalse(game.getEntity(FLEEING_MEK_ID).isProne(), "Setup check: it was standing");
    }
}
