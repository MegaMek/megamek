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

import static megamek.testUtilities.MMTestUtilities.getEntityForUnitTesting;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import megamek.client.Client;
import megamek.common.GameBoardTestCase;
import megamek.common.OffBoardDirection;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.BoardType;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.enums.MoveStepType;
import megamek.common.event.GameVictoryEvent;
import megamek.common.game.Game;
import megamek.common.interfaces.IEntityRemovalConditions;
import megamek.common.loaders.MULParser;
import megamek.common.moves.MovePath;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.common.planetaryConditions.Atmosphere;
import megamek.common.planetaryConditions.AtmosphericTaint;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rules.RulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.turns.SpecificEntityTurn;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.BipedMek;
import megamek.common.units.CombatVehicleEscapePod;
import megamek.common.units.ConvInfantry;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.EjectedCrew;
import megamek.common.units.Entity;
import megamek.common.units.EntityListFile;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.InfantryCompartment;
import megamek.common.units.Mek;
import megamek.common.units.MekWarrior;
import megamek.common.units.Tank;
import megamek.server.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/**
 * Sends a real deployment packet at the server, so the refusal is tested the way a client reaches it (issue 9580).
 * When the hex holds a unit the deploying player cannot see, the server must refuse, hand the turn back, and send
 * nothing that gives the unseen unit away.
 */
class DeploymentRefusalPacketTest extends GameBoardTestCase {

    private static final String BOARD_NAME = "EMPTY_5x5";
    private static final Coords TARGET_HEX = new Coords(2, 2);
    private static final int PLAYER_ID = 0;
    private static final int ENEMY_ID = 1;
    private static final int DEPLOYING_MEK_ID = 10;
    private static final int BLOCKING_MEK_ID = 11;
    private static final int TRAILER_ID = 12;
    private static final Coords OPEN_HEX = new Coords(1, 1);

    private MockedStatic<Server> mockedServer;
    private Server server;
    private TWGameManager gameManager;
    private Game game;
    private Mek deployingMek;
    private Mek blockingMek;

    static {
        StringBuilder boardText = new StringBuilder("size 5 5\n");
        for (int y = 1; y <= 5; y++) {
            for (int x = 1; x <= 5; x++) {
                boardText.append(String.format("hex %02d%02d 0 \"\" \"\"%n", x, y));
            }
        }
        boardText.append("end");
        initializeBoard(BOARD_NAME, boardText.toString());
        initializeBoard("DEPLOYMENT_SHELTER", """
              size 1 3
              hex 0101 0 "bldg_elev:2;building:2;bldg_cf:100;bldg_basement_type:1" ""
              hex 0102 0 "" ""
              hex 0103 0 "bldg_elev:1;building:5;bldg_cf:120;bldg_basement_type:1" ""
              end""");
    }

    @BeforeEach
    void beforeEach() {
        // every packet leaves through the server, whichever helper class sends it, so it is recorded there
        server = mock(Server.class);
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
        game.setPhase(GamePhase.DEPLOYMENT);

        blockingMek = addMek(BLOCKING_MEK_ID, ENEMY_ID, "Blocker");
        blockingMek.setPosition(TARGET_HEX);
        blockingMek.setDeployed(true);
        deployingMek = addMek(DEPLOYING_MEK_ID, PLAYER_ID, "Deployer");

        game.setTurnVector(List.of(new SpecificEntityTurn(PLAYER_ID, DEPLOYING_MEK_ID)));
        game.setTurnIndex(0, PLAYER_ID);
    }

    @AfterEach
    void afterEach() {
        mockedServer.close();
    }

    private Mek addMek(int entityId, int ownerId, String chassis) {
        Mek mek = new BipedMek();
        mek.setChassis(chassis);
        mek.setId(entityId);
        mek.setOwner(game.getPlayer(ownerId));
        game.addEntity(mek);
        return mek;
    }

    /** Hitches an undeployed trailer to the deploying unit. */
    private void hitchTrailer() {
        Tank trailer = new Tank();
        trailer.setChassis("Trailer");
        trailer.setMovementMode(EntityMovementMode.TRACKED);
        trailer.setWeight(10);
        trailer.setTrailer(true);
        trailer.setId(TRAILER_ID);
        trailer.setOwner(game.getPlayer(PLAYER_ID));
        game.addEntity(trailer);
        deployingMek.addTowedUnit(TRAILER_ID);
    }

    /** Sends the deployment the way a client does, and returns every packet the server sent that player back. */
    private List<Packet> deployOntoTheBlocker() {
        gameManager.handlePacket(PLAYER_ID,
              new Packet(PacketCommand.ENTITY_DEPLOY, DEPLOYING_MEK_ID, TARGET_HEX, 0, 0, 0, 0, false));
        return packetsSentToThePlayer();
    }

    /** Sends a walk-on into the blocker's hex, and returns every packet the server sent that player back. */
    private List<Packet> walkOnOntoTheBlocker() {
        game.setPhase(GamePhase.MOVEMENT);
        deployingMek.setCrew(new Crew(CrewType.SINGLE));
        // The client stands its own copy of the unit on the hex to build the path; the server's copy has no position
        deployingMek.setPosition(TARGET_HEX);
        MovePath walkOnPath = new MovePath(game, deployingMek);
        walkOnPath.addStep(MoveStepType.DEPLOY);
        deployingMek.setPosition(null);
        deployingMek.setDeployed(false);

        gameManager.handlePacket(PLAYER_ID, new Packet(PacketCommand.ENTITY_MOVE, DEPLOYING_MEK_ID, walkOnPath));
        return packetsSentToThePlayer();
    }

    private List<Packet> packetsSentToThePlayer() {
        ArgumentCaptor<Packet> sentPackets = ArgumentCaptor.forClass(Packet.class);
        verify(server, atLeast(0)).send(eq(PLAYER_ID), sentPackets.capture());
        return sentPackets.getAllValues();
    }

    private static List<Integer> unitIdsSentIn(List<Packet> packets) throws Exception {
        List<Integer> unitIds = new ArrayList<>();
        for (Packet packet : packets) {
            if (packet.command() == PacketCommand.ENTITY_UPDATE) {
                unitIds.add(packet.getIntValue(0));
            }
        }
        return unitIds;
    }

    private static boolean handsTheTurnBack(List<Packet> packets) {
        boolean sawTurnPacket = false;
        for (Packet packet : packets) {
            if (packet.command() == PacketCommand.TURN) {
                sawTurnPacket = true;
            }
        }
        return sawTurnPacket;
    }

    private void deployBeforeMek(Entity unit, int owner) {
        unit.setId(game.getNextEntityId());
        unit.setOwner(game.getPlayer(owner));
        unit.setStartingPos(Board.START_ANY);
        game.addEntity(unit);
        game.setTurnVector(List.of(new SpecificEntityTurn(owner, unit.getId()),
              new SpecificEntityTurn(PLAYER_ID, DEPLOYING_MEK_ID)));
        game.setTurnIndex(0, owner);
    }

    private Tank bulldog(int owner) {
        Tank tank = assertInstanceOf(Tank.class, getEntityForUnitTesting("Bulldog Medium Tank", true));
        deployBeforeMek(tank, owner);
        return tank;
    }

    private void deploy(Entity unit, Coords coords, int elevation) {
        gameManager.handlePacket(unit.getOwnerId(), new Packet(PacketCommand.ENTITY_DEPLOY, unit.getId(),
              coords, 0, 0, elevation, 0, false));
    }

    @Test
    void lethalDeploymentReturnsTheTurnAndRemovalLetsTheNextUnitPlay() {
        Tank tank = bulldog(PLAYER_ID);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        deploy(tank, OPEN_HEX, 0);
        assertFalse(tank.isDeployed());
        assertNull(tank.getPosition());
        assertTrue(handsTheTurnBack(packetsSentToThePlayer()));
        assertEquals(0, game.getTurnIndex());

        gameManager.handlePacket(PLAYER_ID, new Packet(PacketCommand.ENTITY_REMOVE, List.of(tank.getId())));
        assertEquals(IEntityRemovalConditions.REMOVE_NEVER_JOINED, tank.getRemovalCondition());
        assertTrue(game.getTurn().isValidEntity(deployingMek, game));
    }

    @Test
    void removingAnImpossibleTrainCostsOnlyItsOwnDeploymentTurn() {
        hitchTrailer();
        Mek next = addMek(game.getNextEntityId(), PLAYER_ID, "Next");
        game.setTurnVector(List.of(new SpecificEntityTurn(PLAYER_ID, DEPLOYING_MEK_ID),
              new SpecificEntityTurn(PLAYER_ID, next.getId())));
        game.setTurnIndex(0, PLAYER_ID);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        assertFalse(DeploymentServerHelper.canSurviveDeployment(game, deployingMek));
        gameManager.handlePacket(PLAYER_ID, new Packet(PacketCommand.ENTITY_REMOVE, List.of(DEPLOYING_MEK_ID)));
        assertNull(game.getEntity(TRAILER_ID));
        assertNull(game.getEntity(DEPLOYING_MEK_ID));
        assertTrue(game.getTurn().isValidEntity(next, game));
    }

    @Test
    void impossibleBotDeploymentExcludesCargoButNotLaterReinforcements() {
        game.setRoundCount(1);
        game.getPlayer(ENEMY_ID).setBot(true);
        Tank carrier = bulldog(ENEMY_ID);
        carrier.addTransporter(new InfantryCompartment(20));
        ConvInfantry passenger = new ConvInfantry();
        passenger.setMovementMode(EntityMovementMode.INF_LEG);
        deployBeforeMek(passenger, ENEMY_ID);
        carrier.load(passenger, false);
        passenger.setTransportId(carrier.getId());
        Tank reserve = bulldog(ENEMY_ID);
        reserve.setDeployRound(2);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.excludeImpossibleDeployments(GamePhase.DEPLOYMENT);
        GameVictoryEvent result = new GameVictoryEvent(this, game);
        assertNull(result.getEntity(carrier.getId()));
        assertNull(result.getEntity(passenger.getId()));
        assertEquals(reserve, game.getEntity(reserve.getId()));
        assertEquals(deployingMek, game.getEntity(DEPLOYING_MEK_ID));
    }

    @Test
    void fighterUnableToReturnKeepsItsEarlierSortieInTheResults() {
        AeroSpaceFighter fighter = new AeroSpaceFighter();
        deployBeforeMek(fighter, ENEMY_ID);
        fighter.setDeployed(true);
        fighter.setPosition(OPEN_HEX);
        fighter.setFlyingOff(OffBoardDirection.NORTH);
        fighter.setDeployRound(2);
        gameManager.processFlyingOff(fighter);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        game.setRoundCount(2);
        gameManager.excludeImpossibleDeployments(GamePhase.DEPLOYMENT);
        assertNull(game.getEntity(fighter.getId()));
        assertFalse(fighter.isRemovedByWind());
        GameVictoryEvent result = new GameVictoryEvent(this, game);
        assertEquals(List.of(fighter), Collections.list(result.getRetreatedEntities()));
    }

    @Test
    void lethalWalkOnIsExcludedBeforeAllocatingMovementTurns() {
        RulesManager original = Game.rulesManager;
        try {
            Game.rulesManager = new TWRulesManager();
            Game.rulesManager.getRulesGame().setWalkOnDeployment(true);
            game.setRoundCount(1);
            game.setPhase(GamePhase.MOVEMENT);
            Tank tank = bulldog(ENEMY_ID);
            tank.setStartingPos(Board.START_N);
            assertTrue(Game.rulesManager.getRulesGame().canWalkOnThisRound(tank));
            game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
            gameManager.excludeImpossibleDeployments(GamePhase.MOVEMENT);
            assertNull(new GameVictoryEvent(this, game).getEntity(tank.getId()));
            assertEquals(blockingMek, game.getEntity(BLOCKING_MEK_ID));
        } finally {
            Game.rulesManager = original;
        }
    }

    @Test
    void lethalScenarioPlacementsNeverEnterTheResults() {
        Tank tank = bulldog(ENEMY_ID);
        tank.setPosition(OPEN_HEX);
        tank.setDeployed(true);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.checkScenarioDeployments();
        assertEquals(IEntityRemovalConditions.REMOVE_NEVER_JOINED, tank.getRemovalCondition());
        assertFalse(tank.isRemovedByWind());
        assertNull(new GameVictoryEvent(this, game).getEntity(tank.getId()));
        assertEquals(blockingMek, game.getEntity(BLOCKING_MEK_ID));
    }

    @ParameterizedTest
    @ValueSource(ints = { PLAYER_ID, ENEMY_ID })
    void changingWindDevastatesAnIntactTankInTheScenarioResult(int owner) {
        Tank tank = bulldog(owner);
        int armor = tank.getTotalArmor();
        int internal = tank.getTotalInternal();
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F1_TO_F3);
        deploy(tank, OPEN_HEX, 0);
        assertTrue(tank.isDeployed());
        gameManager.checkForConditionDeath();
        assertFalse(tank.isDoomed());

        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.checkForConditionDeath();
        gameManager.resetEntityPhase(GamePhase.MOVEMENT);
        GameVictoryEvent result = new GameVictoryEvent(this, game);
        assertTrue(tank.isDestroyed());
        assertFalse(tank.isSalvage());
        assertFalse(tank.getCrew().isDead());
        assertEquals(armor, tank.getTotalArmor());
        assertEquals(internal, tank.getTotalInternal());
        assertEquals(IEntityRemovalConditions.REMOVE_DEVASTATED, tank.getRemovalCondition());
        assertEquals(List.of(tank), Collections.list(result.getDevastatedEntities()));
        assertTrue(result.getEntity(tank.getId()).isRemovedByWind());
        assertFalse(result.getGraveyardEntities().hasMoreElements());
        assertFalse(result.getRetreatedEntities().hasMoreElements());
        assertTrue(game.getWreckedEntities().hasMoreElements());
        assertFalse(blockingMek.isDoomed());
    }

    private MULParser saveAndReloadVictory(Path file) throws Exception {
        // The fixture Meks have no unit files to reload.
        game.removeEntities(List.of(DEPLOYING_MEK_ID, BLOCKING_MEK_ID), IEntityRemovalConditions.REMOVE_NEVER_JOINED);
        Client client = mock(Client.class);
        when(client.getGame()).thenReturn(game);
        when(client.playerExists(PLAYER_ID)).thenReturn(true);
        EntityListFile.saveTo(file.toFile(), client, game.getPlayer(PLAYER_ID));
        return new MULParser(file.toFile(), null);
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void victoryMulDistinguishesWindRemovalFromCombatDevastation(boolean wind, @TempDir Path tempDir) throws Exception {
        Tank tank = bulldog(ENEMY_ID);
        tank.setPosition(OPEN_HEX);
        tank.setDeployed(true);
        tank.setArmor(tank.getArmor(Tank.LOC_FRONT) - 4, Tank.LOC_FRONT);
        tank.getCrew().setHits(1, 0);
        if (!wind) {
            gameManager.destroyEntity(tank, "combat damage", true, false);
        }
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.checkForConditionDeath();
        gameManager.resetEntityPhase(GamePhase.MOVEMENT);
        assertEquals(IEntityRemovalConditions.REMOVE_DEVASTATED, tank.getRemovalCondition());
        assertEquals(wind, tank.isRemovedByWind());

        Path file = tempDir.resolve("victory.mul");
        MULParser reloaded = saveAndReloadVictory(file);
        assertEquals(wind, Files.readString(file).contains(MULParser.ATTR_REMOVED_BY_WIND));
        assertEquals(wind, reloaded.getKillCredits().isEmpty());
        assertEquals(1, reloaded.getDevastated().size());
        Entity wreck = reloaded.getDevastated().getFirst();
        assertEquals(wind, wreck.isRemovedByWind());
        assertEquals(tank.getOArmor(Tank.LOC_FRONT) - 4, wreck.getArmor(Tank.LOC_FRONT));
        assertFalse(wreck.getCrew().isDead());
        assertFalse(wreck.getCrew().isEjected());
        assertEquals(1, wreck.getCrew().getHits());
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void escapedCrewFacesTheWindSeparatelyFromItsVehicle(boolean inPod, @TempDir Path tempDir) throws Exception {
        Tank tank = bulldog(PLAYER_ID);
        tank.setPosition(OPEN_HEX);
        tank.setDeployed(true);
        tank.setExternalIdAsString(UUID.randomUUID().toString());
        tank.getCrew().setExternalIdAsString(UUID.randomUUID().toString(), 0);
        EjectedCrew crew = inPod ? new CombatVehicleEscapePod(tank, TARGET_HEX) : new EjectedCrew(tank);
        if (crew instanceof CombatVehicleEscapePod pod) {
            pod.applyDamage(2);
        }
        crew.initializeInternal(4, ConvInfantry.LOC_INFANTRY);
        crew.setInternal(3, ConvInfantry.LOC_INFANTRY);
        tank.getCrew().setEjected(true);
        crew.setId(game.getNextEntityId());
        crew.setPosition(TARGET_HEX);
        crew.setDeployed(true);
        game.addEntity(crew);
        gameManager.destroyEntity(tank, "abandoned", true, true);
        game.getPlanetaryConditions().setWind(Wind.STORM);
        gameManager.checkForConditionDeath();
        assertEquals(!inPod, crew.isRemovedByWind());
        assertEquals(!inPod, crew.isDoomed());
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.checkForConditionDeath();
        gameManager.resetEntityPhase(GamePhase.MOVEMENT);
        assertTrue(crew.isRemovedByWind());
        assertFalse(tank.isRemovedByWind());
        assertFalse(tank.getCrew().isDead());

        MULParser result = saveAndReloadVictory(tempDir.resolve("escape.mul"));
        assertEquals(1, result.getDevastated().size());
        EjectedCrew escapee = assertInstanceOf(EjectedCrew.class, result.getDevastated().getFirst());
        assertEquals(inPod, escapee instanceof CombatVehicleEscapePod);
        if (escapee instanceof CombatVehicleEscapePod pod) {
            assertTrue(pod.isCrewInside());
            assertEquals(2, pod.getCumulativeDamage());
        }
        assertEquals(3, escapee.getInternal(ConvInfantry.LOC_INFANTRY));
        assertTrue(escapee.isRemovedByWind());
        assertEquals(tank.getExternalIdAsString(), escapee.getOriginalRideExternalIdAsString());
        assertEquals(tank.getCrew().getExternalIdAsString(), escapee.getCrew().getExternalIdAsString());
        assertTrue(escapee.getCrew().isEjected());
        assertTrue(result.getSalvage().getFirst().getCrew().isEjected());
    }

    @Test
    void embeddedUnitsDoNotReplaceTheEscapePodForm(@TempDir Path tempDir) throws Exception {
        Tank tank = bulldog(PLAYER_ID);
        CombatVehicleEscapePod pod = new CombatVehicleEscapePod(tank, TARGET_HEX);
        pod.applyDamage(2);
        Path file = tempDir.resolve("pod.mul");
        EntityListFile.saveTo(file.toFile(), new ArrayList<>(List.of(pod)), true);
        String saved = Files.readString(file);
        assertFalse(saved.contains(MULParser.ELE_CONSTRUCTION_DATA));
        assertPodState(file);

        // Older writers could embed a generic unit even when the form identified an escape pod.
        Path other = tempDir.resolve("tank.mul");
        tank.setCanon(false);
        EntityListFile.saveTo(other.toFile(), new ArrayList<>(List.of(tank)), true);
        String embedded = Files.readString(other);
        String end = "</" + MULParser.ELE_CONSTRUCTION_DATA + ">";
        String data = embedded.substring(embedded.indexOf("<" + MULParser.ELE_CONSTRUCTION_DATA),
              embedded.indexOf(end) + end.length());
        Files.writeString(file, saved.replace("</entity>", data + "</entity>"));
        assertPodState(file);
    }

    private void assertPodState(Path file) throws Exception {
        MULParser parser = new MULParser(file.toFile(), null);
        CombatVehicleEscapePod pod = assertInstanceOf(CombatVehicleEscapePod.class, parser.getEntities().getFirst());
        assertTrue(pod.isCrewInside());
        assertEquals(2, pod.getCumulativeDamage());
    }

    @Test
    void exitingThePodExposesOnlyTheCrewToTheStorm(@TempDir Path tempDir) throws Exception {
        Tank tank = bulldog(PLAYER_ID);
        tank.setExternalIdAsString(UUID.randomUUID().toString());
        tank.getCrew().setEjected(true);
        CombatVehicleEscapePod pod = new CombatVehicleEscapePod(tank, OPEN_HEX);
        pod.setId(game.getNextEntityId());
        pod.setDeployed(true);
        game.addEntity(pod);
        gameManager.destroyEntity(tank, "abandoned", true, true);
        gameManager.exitEscapePod(pod);
        game.getPlanetaryConditions().setWind(Wind.STORM);
        gameManager.checkForConditionDeath();
        gameManager.resetEntityPhase(GamePhase.MOVEMENT);

        MULParser result = saveAndReloadVictory(tempDir.resolve("exit.mul"));
        assertEquals(2, result.getDevastated().size());
        for (Entity entity : result.getDevastated()) {
            EjectedCrew crew = assertInstanceOf(EjectedCrew.class, entity);
            assertEquals(tank.getExternalIdAsString(), crew.getOriginalRideExternalIdAsString());
            if (crew instanceof CombatVehicleEscapePod emptyPod) {
                assertFalse(emptyPod.isCrewInside());
                assertFalse(emptyPod.isRemovedByWind());
            } else {
                assertTrue(crew.isRemovedByWind());
            }
        }
    }

    @Test
    void shelteredOccupantsLeaveWithTheCarrierWithoutACrashOrWindLoss() {
        Tank carrier = bulldog(PLAYER_ID);
        carrier.setPosition(OPEN_HEX);
        carrier.setDeployed(true);
        carrier.addTransporter(new InfantryCompartment(20));
        ConvInfantry passenger = new ConvInfantry();
        passenger.setMovementMode(EntityMovementMode.INF_LEG);
        deployBeforeMek(passenger, PLAYER_ID);
        carrier.load(passenger, false);
        passenger.setTransportId(carrier.getId());
        MekWarrior pilot = new MekWarrior(deployingMek);
        pilot.setId(game.getNextEntityId());
        pilot.setPosition(OPEN_HEX);
        pilot.setDeployed(true);
        game.addEntity(pilot);
        carrier.pickUp(pilot);
        pilot.setPickedUpById(carrier.getId());
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.checkForConditionDeath();
        gameManager.resetEntityPhase(GamePhase.MOVEMENT);
        GameVictoryEvent result = new GameVictoryEvent(this, game);
        assertEquals(List.of(carrier), Collections.list(result.getDevastatedEntities()));
        assertTrue(carrier.isRemovedByWind());
        for (Entity occupant : List.of(passenger, pilot)) {
            assertFalse(occupant.isRemovedByWind());
            assertFalse(occupant.isDestroyed());
            assertFalse(occupant.getCrew().isDead());
            assertEquals(IEntityRemovalConditions.REMOVE_IN_RETREAT, occupant.getRemovalCondition());
        }
    }

    @Test
    void recoveredUnitDoesNotCarryAWindLossIntoAnotherBattle() {
        Tank tank = bulldog(PLAYER_ID);
        tank.setPosition(OPEN_HEX);
        tank.setDeployed(true);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.checkForConditionDeath();
        assertTrue(tank.isRemovedByWind());

        tank.clearGameState();
        assertFalse(tank.isRemovedByWind());
        assertTrue(tank.isSalvage());
        assertEquals(IEntityRemovalConditions.REMOVE_UNKNOWN, tank.getRemovalCondition());
    }

    @Test
    void windChangeAfterTurnAllocationSkipsOnlyTheLethalWalkOn() {
        Tank tank = bulldog(PLAYER_ID);
        game.setPhase(GamePhase.MOVEMENT);
        tank.setPosition(OPEN_HEX);
        MovePath path = new MovePath(game, tank);
        path.addStep(MoveStepType.DEPLOY);
        tank.setPosition(null);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.handlePacket(PLAYER_ID, new Packet(PacketCommand.ENTITY_MOVE, tank.getId(), path));
        assertNull(tank.getPosition());
        assertFalse(tank.isDeployed());
        assertEquals(IEntityRemovalConditions.REMOVE_NEVER_JOINED, tank.getRemovalCondition());
        assertNull(new GameVictoryEvent(this, game).getEntity(tank.getId()));
        assertEquals(1, game.getTurnIndex());
        assertTrue(game.getTurn().isValidEntity(deployingMek, game));
    }

    @Test
    void automaticEntryCannotUseShelterOnAnotherBoard() {
        game.setBoard(1, game.getBoard());
        game.setBoard(0, getBoard("DEPLOYMENT_SHELTER"));
        ConvInfantry infantry = new ConvInfantry();
        infantry.setMovementMode(EntityMovementMode.INF_LEG);
        deployBeforeMek(infantry, PLAYER_ID);
        game.getPlanetaryConditions().setTemperature(60);

        assertTrue(DeploymentServerHelper.canSurviveDeployment(game, infantry));
        infantry.setBoardId(1);
        assertFalse(DeploymentServerHelper.canSurviveDeployment(game, infantry));
    }

    @Test
    void extremeHeatChecksTheRequestedFloorNotTheUndeployedPosition() {
        game.setBoard(0, getBoard("DEPLOYMENT_SHELTER"));
        ConvInfantry infantry = new ConvInfantry();
        infantry.setMovementMode(EntityMovementMode.INF_LEG);
        deployBeforeMek(infantry, PLAYER_ID);
        game.getPlanetaryConditions().setTemperature(60);
        assertTrue(DeploymentServerHelper.canSurviveDeployment(game, infantry));
        Coords shelter = new Coords(0, 0);
        deploy(infantry, new Coords(0, 2), 0);
        assertFalse(infantry.isDeployed());
        gameManager.handlePacket(PLAYER_ID, new Packet(PacketCommand.ENTITY_DEPLOY, infantry.getId(),
              shelter, 0, 0, 0, 0, true));
        assertFalse(infantry.isDeployed());
        deploy(infantry, shelter, 2);
        assertFalse(infantry.isDeployed());
        deploy(infantry, shelter, 0);
        assertTrue(infantry.isDeployed());
        gameManager.checkForConditionDeath();
        assertFalse(infantry.isDoomed());
        game.getPlanetaryConditions().setWind(Wind.STORM);
        gameManager.checkForConditionDeath();
        assertTrue(infantry.isDoomed());
        assertFalse(infantry.isSalvage());
    }

    @Test
    void offBoardReservesAreNotExposedUntilTheyDeploy() {
        Tank tank = bulldog(PLAYER_ID);
        tank.setOffBoard(17, OffBoardDirection.NORTH);
        game.setRoundCount(1);
        game.getPlanetaryConditions().setAtmosphere(Atmosphere.VACUUM);
        gameManager.deployOffBoardEntities();
        gameManager.checkForConditionDeath();
        assertFalse(tank.isDeployed());
        assertFalse(tank.isDoomed());
        assertNull(game.getEntity(tank.getId()));
        game.getPlanetaryConditions().setAtmosphere(Atmosphere.STANDARD);
        tank = bulldog(PLAYER_ID);
        tank.setOffBoard(17, OffBoardDirection.NORTH);
        gameManager.deployOffBoardEntities();
        assertTrue(tank.isDeployed());
        game.getPlanetaryConditions().setAtmosphericTaint(AtmosphericTaint.TOXIC_POISON);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.checkForConditionDeath();
        assertTrue(tank.isDoomed());
        assertFalse(tank.isSalvage());
        assertFalse(tank.isRemovedByWind());
    }

    @Test
    void passengersAndPriorCombatLossesAreNotDevastated() {
        Tank passenger = bulldog(PLAYER_ID);
        passenger.setTransportId(blockingMek.getId());
        passenger.setDeployed(true);
        passenger.setPosition(TARGET_HEX);
        Tank wreck = bulldog(ENEMY_ID);
        wreck.setPosition(OPEN_HEX);
        wreck.setDeployed(true);
        gameManager.destroyEntity(wreck, "combat damage", true, true);
        game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
        gameManager.checkForConditionDeath();
        assertFalse(passenger.isDoomed());
        assertTrue(wreck.isSalvage());
        assertFalse(wreck.isRemovedByWind());
    }

    @ParameterizedTest
    @EnumSource(value = BoardType.class, names = { "SKY", "FAR_SPACE" })
    void incompatibleBoardsRejectDeploymentAndDevastateExposedUnits(BoardType boardType) {
        Tank tank = bulldog(PLAYER_ID);
        Board board = getBoard("DEPLOYMENT_SHELTER");
        BoardType original = board.getBoardType();
        try {
            board.setBoardType(boardType);
            game.setBoard(0, board);
            Coords coords = new Coords(0, 1);
            deploy(tank, coords, 0);
            assertFalse(tank.isDeployed());
            tank.setPosition(coords);
            tank.setDeployed(true);
            game.getPlanetaryConditions().setWind(Wind.TORNADO_F4);
            gameManager.checkForConditionDeath();
            gameManager.checkForAtmosphereDeath();
            gameManager.checkForSpaceDeath();
            assertTrue(tank.isDoomed());
            assertFalse(tank.isRemovedByWind());
            assertFalse(tank.isSalvage());
        } finally {
            board.setBoardType(original);
        }
    }

    @Test
    void aDeploymentOntoAHiddenEnemyIsRefusedWithoutSendingTheEnemy() throws Exception {
        blockingMek.setHidden(true);

        List<Packet> packets = deployOntoTheBlocker();

        assertFalse(deployingMek.isDeployed(), "the server must refuse to stack on the hidden unit");
        assertTrue(handsTheTurnBack(packets), "the turn is handed back so the player can pick another hex");
        assertEquals(List.of(DEPLOYING_MEK_ID), unitIdsSentIn(packets),
              "only the refused unit is resent; the hidden enemy must not reach the player");
    }

    /**
     * A unit walking on from the map edge deploys as part of its move. A refused walk-on must leave the turn where it
     * was. Before the fix the server handed the turn back and then ended it, so a bot answered a turn that had already
     * passed and the game hung.
     */
    @Test
    void aWalkOnOntoAnotherUnitIsRefusedWithoutEndingTheTurn() {
        List<Packet> packets = walkOnOntoTheBlocker();

        assertFalse(deployingMek.isDeployed(), "the server must refuse to stack on the unit in the hex");
        assertTrue(handsTheTurnBack(packets), "the turn is handed back to pick another hex");
        assertEquals(0, game.getTurnIndex(), "the turn that was handed back must not also be ended");
        assertEquals(GamePhase.MOVEMENT, game.getPhase());
    }

    /**
     * The client places the whole train while the player picks a hex, so a refusal must send the trailers back along
     * with the tractor, or they are left standing on the player's board.
     */
    @Test
    void aWalkOnRefusedForStackingSendsTheTrailersBackToo() throws Exception {
        hitchTrailer();

        List<Packet> packets = walkOnOntoTheBlocker();

        assertFalse(deployingMek.isDeployed(), "the server must refuse to stack on the unit in the hex");
        assertEquals(List.of(BLOCKING_MEK_ID, DEPLOYING_MEK_ID, TRAILER_ID), unitIdsSentIn(packets));
        assertTrue(handsTheTurnBack(packets), "the turn is handed back to pick another hex");
    }

    /** A hex outside the deployment zone is refused before stacking is looked at, so the blocker is not sent. */
    @Test
    void aWalkOnRefusedForAnIllegalHexSendsTheTrailersBackToo() throws Exception {
        hitchTrailer();
        deployingMek.setStartingPos(Board.START_ANY);
        deployingMek.setStartingAnyNWx(TARGET_HEX.getX() + 1);

        List<Packet> packets = walkOnOntoTheBlocker();

        assertFalse(deployingMek.isDeployed(), "the server must refuse a hex outside the deployment zone");
        assertEquals(List.of(DEPLOYING_MEK_ID, TRAILER_ID), unitIdsSentIn(packets));
        assertTrue(handsTheTurnBack(packets), "the turn is handed back to pick another hex");
        assertEquals(0, game.getTurnIndex(), "the turn that was handed back must not also be ended");
    }

    /** Before the fix the player got the turn back with nothing to say why. */
    @Test
    void aWalkOnRefusedForAnIllegalHexTellsThePlayer() {
        deployingMek.setStartingPos(Board.START_ANY);
        deployingMek.setStartingAnyNWx(TARGET_HEX.getX() + 1);

        walkOnOntoTheBlocker();

        ArgumentCaptor<String> chatLine = ArgumentCaptor.forClass(String.class);
        verify(server).sendServerChat(eq(PLAYER_ID), chatLine.capture());
        assertTrue(chatLine.getValue().contains(deployingMek.getShortName()), "the refused unit is named");
        assertTrue(chatLine.getValue().contains(TARGET_HEX.getBoardNum()), "the refused hex is named");
    }

    /** Refusals in the deployment phase have the same train to send back. */
    @Test
    void aRefusedDeploymentSendsTheTrailersBackToo() throws Exception {
        hitchTrailer();

        List<Packet> packets = deployOntoTheBlocker();

        assertFalse(deployingMek.isDeployed(), "the server must refuse to stack on the unit in the hex");
        assertEquals(List.of(BLOCKING_MEK_ID, DEPLOYING_MEK_ID, TRAILER_ID), unitIdsSentIn(packets));
    }

    @Test
    void aDeploymentOntoAnEnemyInPlainViewIsRefusedAndTheEnemyIsSent() throws Exception {
        List<Packet> packets = deployOntoTheBlocker();

        assertFalse(deployingMek.isDeployed());
        assertTrue(handsTheTurnBack(packets));
        assertEquals(List.of(BLOCKING_MEK_ID, DEPLOYING_MEK_ID), unitIdsSentIn(packets),
              "control: a blocker the player can see is still sent to them");
    }
}
