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
package megamek.client.ui.panels.phaseDisplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.File;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import javax.swing.SwingUtilities;

import megamek.client.Client;
import megamek.client.ui.clientGUI.ClientGUI;
import megamek.client.ui.clientGUI.CommonMenuBar;
import megamek.client.ui.clientGUI.MegaMekGUI;
import megamek.client.ui.dialogs.unitDisplay.UnitDisplayDialog;
import megamek.client.ui.dialogs.unitDisplay.UnitDisplayPanel;
import megamek.client.ui.dialogs.unitDisplay.WeaponPanel;
import megamek.client.ui.util.MegaMekController;
import megamek.common.Player;
import megamek.common.actions.EntityAction;
import megamek.common.actions.TorsoTwistAction;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.event.GameListenerAdapter;
import megamek.common.event.GameTurnChangeEvent;
import megamek.common.game.Game;
import megamek.common.game.GameTurn;
import megamek.common.loaders.MekFileParser;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.Entity;
import megamek.server.Server;
import megamek.server.totalWarfare.TWGameManager;
import megamek.utils.BoardLoader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/**
 * Network harness for simultaneous firing: one real server and three or four real clients talking over localhost,
 * each with its own real firing panel. Players declare shots, another player fires out of turn order, and the harness
 * checks whether every declared shot survives the turn packets that follow.
 */
class SimultaneousFiringNetworkTest {
    private static final String UNIT_FILE = "testresources/data/mekfiles/Atlas AS7-D.mtf";
    private static final String[] NAMES = { "Alice", "Bob", "Carol", "Dave" };
    /** Bob, who fires out of turn order; Alice holds turn slot 0. */
    private static final int SHOOTER = 1;
    /** A blank board wide enough to stand four units five hexes apart. */
    private static final String BOARD = "size 24 17\nend\n";

    private final List<Peer> peers = new ArrayList<>();
    /** Written on the Swing thread, where clients handle packets, and read on the test thread. */
    private final List<String> eventLog = new CopyOnWriteArrayList<>();
    private Server server;
    private MockedStatic<MegaMekGUI> mockedMegaMekGUI;

    /** A real networked client that counts the turn packets it has received. */
    private static final class Peer extends Client {
        private final AtomicInteger turnPackets = new AtomicInteger();
        private FiringDisplay display;

        Peer(String name, int port) {
            super(name, "localhost", port);
        }

        @Override
        protected boolean keepGameLog() {
            return false;
        }

        /** Report icons are never shown here, and unit images cannot be built on a machine without a screen. */
        @Override
        protected void cacheImgTag(Entity entity) {}

        @Override
        protected void handlePacket(Packet packet) {
            super.handlePacket(packet);
            if (packet.command() == PacketCommand.TURN) {
                turnPackets.incrementAndGet();
            }
        }
    }

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @AfterEach
    void stop() throws Exception {
        for (Peer peer : peers) {
            peer.die();
        }
        peers.clear();
        if (server != null) {
            server.die();
            server = null;
        }
        if (mockedMegaMekGUI != null) {
            mockedMegaMekGUI.close();
        }
        SwingUtilities.invokeAndWait(() -> { });
    }

    /**
     * Turn order runs Alice, Bob, Carol (and Dave). Everyone but Bob lines up an attack, then Bob fires before his
     * slot while Alice still holds slot 0. Every declared attack must survive. The four-player case matches the
     * playtest report: two bystanders, Carol and Dave, both lose their shots on the broken code.
     */
    @ParameterizedTest(name = "{0} players")
    @ValueSource(ints = { 3, 4 })
    void declaredShotsSurviveAnotherPlayerFiringOutOfOrder(int playerCount) throws Exception {
        TWGameManager manager = new TWGameManager();
        Game serverGame = manager.getGame();
        serverGame.getOptions().initialize();
        serverGame.getOptions().getOption(OptionsConstants.INIT_SIMULTANEOUS_FIRING).setValue(true);
        serverGame.setBoard(BoardLoader.initializeBoard(BOARD));
        serverGame.setPhase(GamePhase.LOUNGE);
        serverGame.setRoundCount(1);

        int[] unitIds = new int[playerCount];
        List<GameTurn> turnOrder = new ArrayList<>();
        for (int playerId = 0; playerId < playerCount; playerId++) {
            Player player = new Player(playerId, NAMES[playerId]);
            player.setTeam(playerId + 1);
            player.setGhost(true);
            serverGame.addPlayer(playerId, player);
        }
        for (int playerId = 0; playerId < playerCount; playerId++) {
            Entity unit = new MekFileParser(new File(UNIT_FILE)).getEntity();
            unit.setGame(serverGame);
            unit.setCrew(new Crew(CrewType.SINGLE));
            unit.setOwner(serverGame.getPlayer(playerId));
            unit.setDeployed(true);
            serverGame.addEntity(unit);
            unit.setPosition(new Coords(2 + (5 * playerId), 8));
            unitIds[playerId] = unit.getId();
            // One turn per unit, in player order, as the server hands out a simultaneous firing phase
            turnOrder.add(new GameTurn(playerId));
        }

        serverGame.setPhase(GamePhase.FIRING);
        serverGame.setTurnVector(turnOrder);
        serverGame.setTurnIndex(0, Player.PLAYER_NONE);
        server = new Server(null, 0, manager);

        mockedMegaMekGUI = mockStatic(MegaMekGUI.class);
        mockedMegaMekGUI.when(MegaMekGUI::getKeyDispatcher).thenReturn(mock(MegaMekController.class));
        for (int playerId = 0; playerId < playerCount; playerId++) {
            Peer peer = new Peer(NAMES[playerId], server.getPort());
            peer.display = createFiringDisplay(peer);
            peers.add(peer);
        }
        for (Peer peer : peers) {
            assertTrue(peer.connect(), "local test client must connect");
        }
        Peer bob = peers.get(SHOOTER);
        List<Peer> declarers = new ArrayList<>(peers);
        declarers.remove(bob);

        for (Peer peer : peers) {
            awaitOnEdt(() -> peer.getGame().getPhase().isFiring()
                  && (peer.getGame().getTurnsList().size() == playerCount)
                  && (peer.turnPackets.get() > 0) && (peer.display.getCurrentEntity() != Entity.NONE),
                  peer.getName() + " receives the firing turn and selects a unit");
        }

        // Everyone but Bob lines up an attack, as a player does before pressing Fire
        int[] packetsBefore = new int[playerCount];
        SwingUtilities.invokeAndWait(() -> {
            for (Peer peer : declarers) {
                peer.display.addAttack(new TorsoTwistAction(peer.display.getCurrentEntity(), 1));
                log(peer, "declares an attack with unit " + peer.display.getCurrentEntity());
            }
            for (int index = 0; index < playerCount; index++) {
                packetsBefore[index] = peers.get(index).turnPackets.get();
            }
            log(bob, "fires unit " + unitIds[SHOOTER] + " out of turn order");
        });

        // Bob fires before his slot (Alice holds slot 0), exactly what the Fire button sends
        bob.sendAttackData(unitIds[SHOOTER], new Vector<EntityAction>());

        for (int index = 0; index < playerCount; index++) {
            Peer peer = peers.get(index);
            int before = packetsBefore[index];
            awaitOnEdt(() -> (peer.getGame().getTurnsList().size() == (playerCount - 1))
                        && (peer.turnPackets.get() > before),
                  peer.getName() + " receives the turn packets that follow Bob's attack");
        }

        List<String> lostAttacks = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            for (Peer peer : peers) {
                int attacksLeft = peer.display.attacks.size();
                log(peer, "after Bob fired: " + attacksLeft + " declared attack(s), unit "
                      + peer.display.getCurrentEntity() + " selected, turn index " + peer.getGame().getTurnIndex());
                if (declarers.contains(peer) && (attacksLeft != 1)) {
                    lostAttacks.add(peer.getName());
                }
            }
        });
        // The event log is only printed when the test fails, as part of the failure message
        assertEquals(List.of(), lostAttacks,
              () -> "these players lost their declared attack when Bob fired out of turn order:"
                    + System.lineSeparator() + String.join(System.lineSeparator(), eventLog));
    }

    private FiringDisplay createFiringDisplay(Peer peer) throws ReflectiveOperationException {
        ClientGUI gui = mock(ClientGUI.class);
        gui.controller = mock(MegaMekController.class);
        when(gui.getClient()).thenReturn(peer);
        when(gui.getMenuBar()).thenReturn(mock(CommonMenuBar.class));
        when(gui.getUnitDisplayDialog()).thenReturn(mock(UnitDisplayDialog.class));
        // A real weapon panel, so the turn-start code that fills it in runs as it does in a game. The rest of the
        // unit display is mocked: its other tabs build AWT components that cannot be created without a screen.
        UnitDisplayPanel unitDisplay = mock(UnitDisplayPanel.class);
        when(unitDisplay.getClientGUI()).thenReturn(gui);
        Constructor<WeaponPanel> weaponPanelConstructor =
              WeaponPanel.class.getDeclaredConstructor(UnitDisplayPanel.class, Client.class);
        weaponPanelConstructor.setAccessible(true);
        unitDisplay.wPan = weaponPanelConstructor.newInstance(unitDisplay, peer);
        when(gui.getUnitDisplay()).thenReturn(unitDisplay);
        FiringDisplay display = new FiringDisplay(gui);
        peer.getGame().addGameListener(new GameListenerAdapter() {
            @Override
            public void gameTurnChange(GameTurnChangeEvent event) {
                log(peer, "turn change: index " + peer.getGame().getTurnIndex() + ", caused by player "
                      + event.getPreviousPlayerId() + ", selected unit " + display.getCurrentEntity()
                      + ", declared attacks " + display.attacks.size());
            }
        });
        return display;
    }

    private void log(Peer peer, String message) {
        eventLog.add("[SimFireHarness] " + peer.getName() + ": " + message);
    }

    private static void awaitOnEdt(BooleanSupplier condition, String description) throws Exception {
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(15);
        while (System.currentTimeMillis() < deadline) {
            boolean[] met = new boolean[1];
            SwingUtilities.invokeAndWait(() -> met[0] = condition.getAsBoolean());
            if (met[0]) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Timed out waiting: " + description);
    }
}
