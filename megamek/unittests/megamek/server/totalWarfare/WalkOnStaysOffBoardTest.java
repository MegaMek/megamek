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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.util.ArrayList;
import java.util.List;

import megamek.common.GameBoardTestCase;
import megamek.common.Player;
import megamek.common.board.Board;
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
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import megamek.server.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * A move with no walk-on step for a unit that has not walked on yet leaves it off the board. It must use up that
 * unit's turn, not one of its lance mates' turns (issue 9901).
 */
class WalkOnStaysOffBoardTest extends GameBoardTestCase {
    private static final String BOARD_NAME = "EMPTY_5x5_WALK_ON";
    private static final int PLAYER_ID = 0;
    private static final int ENEMY_ID = 1;
    private static final int FIRST_LANCE_ID = 1;
    private static final int LANCE_SIZE = 4;
    private static final int FIRST_ENEMY_ID = 11;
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
        game.setCurrentRound(1);

        for (int id = FIRST_LANCE_ID; id < (FIRST_LANCE_ID + LANCE_SIZE); id++) {
            Mek mek = new BipedMek();
            mek.setChassis("Lance" + id);
            mek.setId(id);
            mek.setOwner(player);
            mek.setCrew(new Crew(CrewType.SINGLE));
            mek.setStartingPos(Board.START_N);
            mek.setDeployRound(1);
            game.addEntity(mek);
        }

        // The enemy needs units of its own, or the server skips its turns and the turn count shows nothing
        for (int index = 0; index < LANCE_SIZE; index++) {
            Mek enemyMek = new BipedMek();
            enemyMek.setChassis("Enemy" + index);
            enemyMek.setId(FIRST_ENEMY_ID + index);
            enemyMek.setOwner(enemy);
            enemyMek.setCrew(new Crew(CrewType.SINGLE));
            enemyMek.setPosition(new Coords(index, 4));
            enemyMek.setDeployed(true);
            game.addEntity(enemyMek);
        }

        List<GameTurn> turns = new ArrayList<>();
        for (int turn = 0; turn < LANCE_SIZE; turn++) {
            turns.add(new GameTurn(PLAYER_ID));
            turns.add(new GameTurn(ENEMY_ID));
        }
        game.setTurnVector(turns);
        game.setTurnIndex(0, PLAYER_ID);
    }

    @AfterEach
    void afterEach() {
        mockedServer.close();
    }

    private void sendMove(MovePath movePath) {
        gameManager.handlePacket(PLAYER_ID, new Packet(PacketCommand.ENTITY_MOVE, FIRST_LANCE_ID, movePath));
    }

    @Test
    @DisplayName("A move with no walk-on step spends only the unit's own turn")
    void emptyMoveSpendsOnlyTheUnitsOwnTurn() {
        Entity skipper = game.getEntity(FIRST_LANCE_ID);
        assertTrue(Game.rulesManager.getRulesGame().canWalkOnThisRound(skipper),
              "Setup: the unit should be waiting to walk on");

        sendMove(new MovePath(game, skipper));

        assertFalse(skipper.isDeployed(), "The unit did not walk on, so it stays off the board");
        assertTrue(skipper.isDone(), "The unit used its turn; leaving it ready cost a lance mate's turn instead");
        assertEquals(1, game.getTurnIndex(), "Exactly one turn should have been spent");
        for (int id = FIRST_LANCE_ID + 1; id < (FIRST_LANCE_ID + LANCE_SIZE); id++) {
            assertFalse(game.getEntity(id).isDone(), "Lance mates keep their turns");
        }
    }

    @Test
    @DisplayName("A move with a walk-on step still puts the unit on the board")
    void walkOnMoveStillDeploys() {
        Entity walker = game.getEntity(FIRST_LANCE_ID);
        // The client stands its own copy of the unit on the hex to build the path; the server's copy has no position
        walker.setPosition(EDGE_HEX);
        MovePath walkOnPath = new MovePath(game, walker);
        walkOnPath.addStep(MoveStepType.DEPLOY);
        walker.setPosition(null);
        walker.setDeployed(false);

        sendMove(walkOnPath);

        assertTrue(walker.isDeployed(), "A real walk-on must not be caught by the stays-off-board check");
        assertEquals(EDGE_HEX, walker.getPosition(), "The unit should stand on the hex it walked on to");
    }
}
