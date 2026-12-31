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
 */
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

import megamek.common.Player;
import megamek.common.actions.EntityAction;
import megamek.common.actions.ManualStartupAction;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.game.Game;
import megamek.common.game.GameTurn;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.common.options.OptionsConstants;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.ProtoMek;
import megamek.utils.BoardLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ManualStartupTest {
    private static final int OWNER = 0;
    private static final int OTHER = 1;
    private TWGameManager manager;
    private Game game;
    private BipedMek mek;

    @BeforeEach
    void setUp() {
        manager = spy(new TWGameManager());
        doNothing().when(manager).send(any(Packet.class));
        doNothing().when(manager).send(anyInt(), any(Packet.class));
        doNothing().when(manager).sendServerChat(anyString());
        doNothing().when(manager).endCurrentTurn(any());
        game = manager.getGame();
        Player owner = new Player(OWNER, "Owner");
        owner.setTeam(1);
        game.addPlayer(OWNER, owner);
        Player other = new Player(OTHER, "Other");
        other.setTeam(2);
        game.addPlayer(OTHER, other);
        game.setupTeams();
        game.setBoard(BoardLoader.initializeBoard("size 8 8\nend"));
        game.setPhase(GamePhase.LOUNGE);
        mek = new BipedMek();
        mek.setGame(game);
        mek.setId(game.getNextEntityId());
        mek.setCrew(new Crew(CrewType.SINGLE));
        mek.setOwner(owner);
        mek.setPosition(new Coords(2, 2));
        mek.setDeployed(true);
        game.addEntity(mek);
    }

    @Test
    void initiallyShutdownUnitGetsItsOwnTurnAndStartsUp() {
        mek.performManualShutdown();
        game.setPhase(GamePhase.PREEND_DECLARATIONS);
        assertTrue(mek.isEligibleFor(GamePhase.PREEND_DECLARATIONS));
        assertTrue(mek.hasEntityScopedPreEndDeclaration());

        sendStartup(OWNER);

        assertFalse(mek.isManualShutdown());
        assertFalse(mek.isShutDown());
    }

    @Test
    void startupCancelsPendingAbandonment() {
        mek.performManualShutdown();
        mek.setPendingAbandon(true);
        game.setPhase(GamePhase.PREEND_DECLARATIONS);

        sendStartup(OWNER);

        assertFalse(mek.isShutDown());
        assertFalse(mek.isPendingAbandon());
    }

    @Test
    void startupBlockedByEmpDoesNotCancelAbandonment() {
        mek.performManualShutdown();
        mek.setEMPShutdownRounds(2);
        mek.setPendingAbandon(true);
        game.setPhase(GamePhase.PREEND_DECLARATIONS);

        sendStartup(OWNER);

        assertTrue(mek.isShutDown());
        assertTrue(mek.isPendingAbandon());
    }

    @Test
    void shutdownThisRoundRemainsIneligibleAcrossPhaseChanges() {
        game.setPhase(GamePhase.MOVEMENT);
        mek.performManualShutdown();
        mek.setShutDownThisPhase(false);
        game.setPhase(GamePhase.PREEND_DECLARATIONS);
        assertFalse(mek.canStartUpInPreEndDeclarations());
        assertFalse(mek.hasEntityScopedPreEndDeclaration());

        sendStartup(OWNER);
        assertTrue(mek.isManualShutdown());

        mek.newRound(2);
        assertTrue(mek.canStartUpInPreEndDeclarations());
        sendStartup(OWNER);
        assertFalse(mek.isShutDown());
    }

    @Test
    void involuntaryShutdownCannotStartUp() {
        mek.setShutDown(true);
        game.setPhase(GamePhase.PREEND_DECLARATIONS);
        assertFalse(mek.canStartUpInPreEndDeclarations());
        sendStartup(OWNER);
        assertTrue(mek.isShutDown());
    }

    @Test
    void anotherPlayerCannotStartUpTheUnit() {
        mek.performManualShutdown();
        game.setPhase(GamePhase.PREEND_DECLARATIONS);
        sendStartup(OTHER);
        assertTrue(mek.isManualShutdown());
    }

    @Test
    void startupActionIsRejectedOutsidePreEndDeclarations() {
        mek.performManualShutdown();
        game.setPhase(GamePhase.FIRING);
        sendStartup(OWNER);
        assertTrue(mek.isManualShutdown());
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void protoMeksInSamePointGetSeparateStartupTurns(boolean multiMove) {
        game.getOptions().getOption(OptionsConstants.INIT_PROTOMEKS_MOVE_MULTI).setValue(multiMove);
        List<ProtoMek> protos = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            ProtoMek proto = new ProtoMek();
            proto.setGame(game);
            proto.setId(game.getNextEntityId());
            proto.setCrew(new Crew(CrewType.SINGLE));
            proto.setOwner(game.getPlayer(OWNER));
            proto.setPosition(new Coords(3 + i, 2));
            proto.setDeployed(true);
            proto.performManualShutdown();
            game.addEntity(proto);
            protos.add(proto);
        }
        game.setPhase(GamePhase.PREEND_DECLARATIONS);
        manager.setIneligible(GamePhase.PREEND_DECLARATIONS);
        manager.determineTurnOrder(GamePhase.PREEND_DECLARATIONS);

        assertEquals(2, game.getTurnsList().stream().filter(turn -> turn.playerId() == OWNER).count());
        game.setTurnIndex(0, Player.PLAYER_NONE);
        doCallRealMethod().when(manager).endCurrentTurn(any());
        ProtoMek first = protos.getFirst();
        Vector<EntityAction> actions = new Vector<>();
        actions.add(new ManualStartupAction(first.getId()));
        manager.handlePacket(OWNER, new Packet(PacketCommand.ENTITY_ATTACK, first.getId(), actions));

        assertFalse(first.isShutDown());
        assertEquals(2, game.getTurnsList().size(), "ending the turn must not add point or multi-move turns");
        assertEquals(1, game.getTurnIndex());
    }

    private void sendStartup(int connection) {
        mek.setDone(false);
        game.setTurnVector(List.of(new GameTurn(OWNER)));
        game.setTurnIndex(0, Player.PLAYER_NONE);
        Vector<EntityAction> actions = new Vector<>();
        actions.add(new ManualStartupAction(mek.getId()));
        manager.handlePacket(connection, new Packet(PacketCommand.ENTITY_ATTACK, mek.getId(), actions));
    }
}
