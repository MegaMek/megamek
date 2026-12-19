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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Vector;

import megamek.client.bot.AIType;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.enums.PlayerLeftChoice;
import megamek.common.net.packets.Packet;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Covers what happens to the force of a player who left mid-game: who is asked, who may answer, and each answer's
 * result. Answers go through {@link TWGameManager#handlePacket} so the packet path and its guard are exercised.
 */
class PlayerLeftHandlerTest {

    private static final int GAME_MASTER_ID = 1;
    private static final int LEAVER_ID = 2;
    private static final int TEAMMATE_ID = 3;
    private static final int ENEMY_ID = 4;
    private static final int TEAM = 1;
    private static final int ENEMY_TEAM = 2;

    private TWGameManager gameManager;
    private Game game;
    private FakeServer server;
    private PlayerLeftHandler handler;
    private Player gameMaster;
    private Player leaver;
    private Player teammate;
    private Entity deployedUnit;
    private Entity reserveUnit;
    private final List<Integer> promptedConnections = new ArrayList<>();
    private int closedPackets;

    /** Records what the handler asks of the server. */
    private static final class FakeServer implements PlayerLeftHandler.ServerLink {
        private final Set<Integer> admins = new HashSet<>();
        private final List<String> chat = new ArrayList<>();
        private boolean botConnects = true;
        private AIType connectedBot;

        @Override
        public boolean isAdmin(int connId) {
            return admins.contains(connId);
        }

        @Override
        public void sendServerChat(String message) {
            chat.add(message);
        }

        @Override
        public void sendServerChat(int connId, String message) {
            chat.add(connId + ": " + message);
        }

        @Override
        public boolean connectBot(AIType aiType, BehaviorSettings behavior, Player player) {
            connectedBot = aiType;
            return botConnects;
        }
    }

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        gameManager = Mockito.spy(new TWGameManager());
        Mockito.doAnswer(invocation -> {
            Packet packet = invocation.getArgument(1);
            if (packet.command() == PacketCommand.PLAYER_LEFT_PROMPT) {
                promptedConnections.add(invocation.getArgument(0));
            }
            return null;
        }).when(gameManager).send(anyInt(), any(Packet.class));
        Mockito.doAnswer(invocation -> {
            Packet packet = invocation.getArgument(0);
            if (packet.command() == PacketCommand.PLAYER_LEFT_CLOSED) {
                closedPackets++;
            }
            return null;
        }).when(gameManager).send(any(Packet.class));
        Mockito.doNothing().when(gameManager).entityUpdate(anyInt());
        Mockito.doReturn(new Vector<Report>()).when(gameManager)
              .destroyEntity(any(Entity.class), anyString(), anyBoolean(), anyBoolean());
        Mockito.doNothing().when(gameManager).settleTurnsAfterGamemasterAct(any(Entity.class));

        game = gameManager.getGame();
        gameMaster = addPlayer(GAME_MASTER_ID, "Gamemaster", TEAM);
        gameMaster.setGameMaster(true);
        leaver = addPlayer(LEAVER_ID, "Mike", TEAM);
        teammate = addPlayer(TEAMMATE_ID, "Hammer", TEAM);
        addPlayer(ENEMY_ID, "Enemy", ENEMY_TEAM);

        deployedUnit = addUnit(10, leaver, true);
        reserveUnit = addUnit(11, leaver, false);
        leaver.setGhost(true);

        server = new FakeServer();
        handler = new PlayerLeftHandler(gameManager, server);
        gameManager.usePlayerLeftHandler(handler);
    }

    private Player addPlayer(int id, String name, int team) {
        Player player = new Player(id, name);
        player.setTeam(team);
        game.addPlayer(id, player);
        return player;
    }

    private Entity addUnit(int id, Player owner, boolean deployed) {
        BipedMek mek = new BipedMek();
        mek.setId(id);
        mek.setOwner(owner);
        mek.setDeployed(deployed);
        game.addEntity(mek);
        return mek;
    }

    /** Answers the way the dialog does. */
    private void answer(int senderId, PlayerLeftChoice choice, int teammateId) {
        gameManager.handlePacket(senderId, new Packet(PacketCommand.PLAYER_LEFT_DECISION, LEAVER_ID, choice.name(),
              teammateId, "CASPAR", "DEFAULT"));
    }

    @Test
    void gameMasterIsAskedWhenAPlayerLeaves() {
        handler.playerLeft(leaver);

        assertEquals(List.of(GAME_MASTER_ID), promptedConnections);
        assertTrue(handler.undecidedPlayerIds().contains(LEAVER_ID));
    }

    @Test
    void adminIsAskedWhenThereIsNoGameMaster() {
        gameMaster.setGameMaster(false);
        server.admins.add(TEAMMATE_ID);

        handler.playerLeft(leaver);

        assertEquals(List.of(TEAMMATE_ID), promptedConnections);
    }

    @Test
    void adminIsNotAskedWhileAGameMasterIsConnected() {
        server.admins.add(TEAMMATE_ID);

        handler.playerLeft(leaver);

        assertEquals(List.of(GAME_MASTER_ID), promptedConnections);
    }

    @Test
    void withNobodyToAskTheForceWaitsAndALaterAdminIsAsked() {
        gameMaster.setGameMaster(false);

        handler.playerLeft(leaver);
        assertTrue(promptedConnections.isEmpty());

        server.admins.add(TEAMMATE_ID);
        gameManager.serverAdminLoggedIn(TEAMMATE_ID);

        assertEquals(List.of(TEAMMATE_ID), promptedConnections);
    }

    @Test
    void ordinaryPlayerCannotAnswer() {
        handler.playerLeft(leaver);

        answer(TEAMMATE_ID, PlayerLeftChoice.GIVE_TO_TEAMMATE, TEAMMATE_ID);

        assertTrue(handler.pendingHandovers().isEmpty());
        assertTrue(handler.undecidedPlayerIds().contains(LEAVER_ID));
    }

    @Test
    void adminCanAnswerWithoutBeingGameMaster() {
        gameMaster.setGameMaster(false);
        server.admins.add(ENEMY_ID);
        handler.playerLeft(leaver);

        answer(ENEMY_ID, PlayerLeftChoice.GIVE_TO_TEAMMATE, TEAMMATE_ID);

        assertEquals(TEAMMATE_ID, handler.pendingHandovers().get(LEAVER_ID));
    }

    @Test
    void givenForceChangesHandsAtTheEndOfTheRoundIncludingReserves() {
        handler.playerLeft(leaver);

        answer(GAME_MASTER_ID, PlayerLeftChoice.GIVE_TO_TEAMMATE, TEAMMATE_ID);
        assertEquals(LEAVER_ID, deployedUnit.getOwnerId(), "nothing changes hands before the end of the round");
        assertEquals(1, closedPackets);

        Vector<Report> reports = gameManager.resolveForceHandovers();

        assertEquals(TEAMMATE_ID, deployedUnit.getOwnerId());
        assertEquals(TEAMMATE_ID, reserveUnit.getOwnerId());
        assertEquals(1, reports.size());
        assertEquals(PlayerLeftHandler.REPORT_TAKES_COMMAND, reports.getFirst().messageId);
        assertTrue(handler.pendingHandovers().isEmpty());
    }

    @Test
    void forceCannotGoToAnEnemy() {
        handler.playerLeft(leaver);

        answer(GAME_MASTER_ID, PlayerLeftChoice.GIVE_TO_TEAMMATE, ENEMY_ID);

        assertTrue(handler.pendingHandovers().isEmpty());
        assertTrue(handler.undecidedPlayerIds().contains(LEAVER_ID));
    }

    @Test
    void returningBeforeTheEndOfTheRoundCancelsTheHandover() {
        handler.playerLeft(leaver);
        answer(GAME_MASTER_ID, PlayerLeftChoice.GIVE_TO_TEAMMATE, TEAMMATE_ID);

        leaver.setGhost(false);
        gameManager.playerReturned(leaver);
        gameManager.resolveForceHandovers();

        assertEquals(LEAVER_ID, deployedUnit.getOwnerId());
    }

    @Test
    void returningClosesTheOpenQuestion() {
        handler.playerLeft(leaver);

        leaver.setGhost(false);
        gameManager.playerReturned(leaver);

        assertFalse(handler.undecidedPlayerIds().contains(LEAVER_ID));
        assertEquals(1, closedPackets);
    }

    @Test
    void killInPlaceDestroysEveryUnit() {
        handler.playerLeft(leaver);

        answer(GAME_MASTER_ID, PlayerLeftChoice.KILL_IN_PLACE, Player.PLAYER_NONE);

        Mockito.verify(gameManager).destroyEntity(eq(deployedUnit), anyString(), eq(false), eq(false));
        Mockito.verify(gameManager).destroyEntity(eq(reserveUnit), anyString(), eq(false), eq(false));
        Mockito.verify(gameManager, Mockito.times(2)).settleTurnsAfterGamemasterAct(any(Entity.class));
        assertFalse(handler.undecidedPlayerIds().contains(LEAVER_ID));
    }

    @Test
    void replaceStartsTheChosenBot() {
        handler.playerLeft(leaver);

        answer(GAME_MASTER_ID, PlayerLeftChoice.REPLACE_WITH_BOT, Player.PLAYER_NONE);

        assertEquals(AIType.CASPAR, server.connectedBot);
        assertFalse(handler.undecidedPlayerIds().contains(LEAVER_ID));
    }

    @Test
    void aBotThatCannotConnectLeavesTheForceWaiting() {
        server.botConnects = false;
        handler.playerLeft(leaver);

        answer(GAME_MASTER_ID, PlayerLeftChoice.REPLACE_WITH_BOT, Player.PLAYER_NONE);

        assertTrue(handler.undecidedPlayerIds().contains(LEAVER_ID));
    }

    @Test
    void waitKeepsTheQuestionOpen() {
        handler.playerLeft(leaver);

        answer(GAME_MASTER_ID, PlayerLeftChoice.WAIT, Player.PLAYER_NONE);

        assertTrue(handler.undecidedPlayerIds().contains(LEAVER_ID));
        assertEquals(0, closedPackets);
    }

    @Test
    void answerAboutAPlayerWhoIsBackChangesNothing() {
        handler.playerLeft(leaver);
        leaver.setGhost(false);

        answer(GAME_MASTER_ID, PlayerLeftChoice.KILL_IN_PLACE, Player.PLAYER_NONE);

        Mockito.verify(gameManager, Mockito.never())
              .destroyEntity(any(Entity.class), anyString(), anyBoolean(), anyBoolean());
    }

    @Test
    void gameMasterCanAskAgainFromServerAdmin() {
        handler.playerLeft(leaver);
        answer(GAME_MASTER_ID, PlayerLeftChoice.WAIT, Player.PLAYER_NONE);

        gameManager.handlePacket(GAME_MASTER_ID, new Packet(PacketCommand.PLAYER_LEFT_PROMPT_REQUEST, LEAVER_ID));

        assertEquals(List.of(GAME_MASTER_ID, GAME_MASTER_ID), promptedConnections);
    }

    @Test
    void ordinaryPlayerCannotAskForThePrompt() {
        gameManager.handlePacket(TEAMMATE_ID, new Packet(PacketCommand.PLAYER_LEFT_PROMPT_REQUEST, LEAVER_ID));

        assertTrue(promptedConnections.isEmpty());
    }

    @Test
    void teammatesAreConnectedHumansOnTheSameTeamOnly() {
        Player bot = addPlayer(5, "Princess", TEAM);
        bot.setBot(true);

        // the Game Master is on the team too, so they could take it; the bot and the enemy cannot
        assertEquals(Set.of(GAME_MASTER_ID, TEAMMATE_ID), new HashSet<>(handler.teammatesOf(leaver)));
    }
}
