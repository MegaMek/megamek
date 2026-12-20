/*
 * Copyright (C) 2025 The MegaMek Team. All Rights Reserved.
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Vector;

import megamek.client.Client;
import megamek.client.ui.clientGUI.ClientGUI;
import megamek.client.ui.clientGUI.CommonMenuBar;
import megamek.client.ui.clientGUI.MegaMekGUI;
import megamek.client.ui.clientGUI.boardview.BoardView;
import megamek.client.ui.util.MegaMekController;
import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.enums.MoveStepType;
import megamek.common.game.Game;
import megamek.common.moves.MovePath;
import megamek.common.moves.MoveStep;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Mek;
import megamek.common.units.Targetable;
import megamek.common.units.Terrain;
import megamek.common.units.Terrains;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

@DisplayName("MovementDisplay Unit Tests")
class MovementDisplayTest {

    private MovementDisplay movementDisplay;
    private ClientGUI mockClientGUI;
    private Client mockClient;
    private MockedStatic<MegaMekGUI> mockedMegaMekGUI;
    private Game game;

    @BeforeEach
    void beforeEach() {
        MegaMekController mockController = mock(MegaMekController.class);
        mockedMegaMekGUI = mockStatic(MegaMekGUI.class);
        mockedMegaMekGUI.when(MegaMekGUI::getKeyDispatcher).thenReturn(mockController);

        Board board = new Board(4, 4);
        for (int x = 0; x < board.getWidth(); x++) {
            for (int y = 0; y < board.getHeight(); y++) {
                board.setHex(x, y, new Hex());
            }
        }

        mockClientGUI = mock(ClientGUI.class);
        mockClient = mock(Client.class);
        game = new Game(board);
        BoardView boardView = mock(BoardView.class);
        CommonMenuBar menuBar = mock(CommonMenuBar.class);
        mockClientGUI.controller = mockController;

        when(mockClientGUI.getClient()).thenReturn(mockClient);
        when(mockClient.getGame()).thenReturn(game);
        when(mockClientGUI.boardViews()).thenReturn(List.of());
        when(mockClientGUI.getMenuBar()).thenReturn(menuBar);
        when(mockClientGUI.getBoardView((Targetable) any())).thenReturn(boardView);
        when(mockClientGUI.getBoardView(anyInt())).thenReturn(boardView);

        movementDisplay = new MovementDisplay(mockClientGUI);
    }

    @AfterEach
    void tearDown() {
        if (mockedMegaMekGUI != null) {
            mockedMegaMekGUI.close();
        }
    }

    @Test
    @DisplayName("clear resets a walk-on movement path without losing deployment")
    void clearWithWalkPathKeepsDeploymentAnchored() throws Exception {
        BipedMek mek = new BipedMek();
        mek.setGame(game);
        mek.setPosition(new Coords(0, 0));
        mek.setBoardId(game.getBoard().getBoardId());
        game.addEntity(mek);
        movementDisplay.currentEntity = mek.getId();

        MovePath walkPath = new MovePath(game, mek);
        walkPath.addStep(MoveStepType.DEPLOY);
        setField(movementDisplay, "cmd", walkPath);
        setField(movementDisplay, "gear", MovementDisplay.GEAR_LAND);

        movementDisplay.clear();

        assertTrue(mek.isDeployed(), "Walk-on clear should keep the deployment anchor intact.");
        assertEquals(MovementDisplay.GEAR_LAND, readField(movementDisplay, "gear"),
                     "clear should reset gear to walk after a walk-on move path.");

        MovePath refreshed = (MovePath) readField(movementDisplay, "cmd");
        assertNotNull(refreshed, "clear should rebuild the move path.");
        assertTrue(refreshed.getStepVector().stream().anyMatch(step -> step.getType() == MoveStepType.DEPLOY),
                   "clear should preserve the deployment step on a walk path.");
    }

    @Test
    @DisplayName("clear resets jump movement paths to the default gear while keeping deployment anchor")
    void clearWithJumpPathResetsToLandGear() throws Exception {
        BipedMek mek = new BipedMek();
        mek.setGame(game);
        mek.setPosition(new Coords(0, 0));
        mek.setBoardId(game.getBoard().getBoardId());
        game.addEntity(mek);
        movementDisplay.currentEntity = mek.getId();

        MovePath jumpPath = new MovePath(game, mek);
        jumpPath.addStep(MoveStepType.DEPLOY);
        setField(movementDisplay, "cmd", jumpPath);
        setField(movementDisplay, "gear", MovementDisplay.GEAR_JUMP);

        movementDisplay.clear();

        assertTrue(mek.isDeployed(), "clear should keep the deployed position for a jump path.");
        assertEquals(MovementDisplay.GEAR_JUMP, readField(movementDisplay, "gear"),
                     "clear should reset to jumping after reinitializing a jump path.");

        MovePath refreshed = (MovePath) readField(movementDisplay, "cmd");
        assertNotNull(refreshed, "clear should rebuild the jump path.");
        assertTrue(refreshed.getStepVector().stream().anyMatch(step -> step.getType() == MoveStepType.DEPLOY),
                   "clear should retain the deployment step before a jump move is reinitialized.");
    }

    @Test
    @DisplayName("clear declares the jump before the deploy step so the deploy hex is a jump hex")
    void clearWithJumpGearDeclaresTheJumpBeforeTheDeployStep() throws Exception {
        BipedMek mek = new BipedMek();
        mek.setGame(game);
        mek.setPosition(new Coords(0, 0));
        mek.setBoardId(game.getBoard().getBoardId());
        game.addEntity(mek);
        movementDisplay.currentEntity = mek.getId();

        MovePath jumpPath = new MovePath(game, mek);
        jumpPath.addStep(MoveStepType.DEPLOY);
        setField(movementDisplay, "cmd", jumpPath);
        setField(movementDisplay, "gear", MovementDisplay.GEAR_JUMP);

        movementDisplay.clear();

        MovePath refreshed = (MovePath) readField(movementDisplay, "cmd");
        assertNotNull(refreshed, "clear should rebuild the jump path.");
        assertEquals(MoveStepType.START_JUMP, refreshed.getStep(0).getType(),
              "The jump must be declared before the deploy step, as it leads every other jump path.");
        assertEquals(MoveStepType.DEPLOY, refreshed.getStep(1).getType(),
              "The deploy step follows the jump declaration.");
        assertTrue(refreshed.getStep(1).isJumping(),
              "A deploy step compiled after the jump declaration is a jump hex, costing 1 MP rather than terrain.");
    }

    @Test
    @DisplayName("clear preserves mechanical booster subgear for a deployed jump path")
    void clearWithMechanicalBoosterJumpPreservesSubGear() throws Exception {
        BipedMek mek = new BipedMek();
        mek.setGame(game);
        mek.setPosition(new Coords(0, 0));
        mek.setBoardId(game.getBoard().getBoardId());
        game.addEntity(mek);
        movementDisplay.currentEntity = mek.getId();

        MovePath jumpPath = new MovePath(game, mek);
        jumpPath.addStep(MoveStepType.DEPLOY);
        setField(movementDisplay, "cmd", jumpPath);
        setField(movementDisplay, "gear", MovementDisplay.GEAR_JUMP);
        setField(movementDisplay, "jumpSubGear", MovementDisplay.GEAR_SUB_MEK_BOOSTERS);

        movementDisplay.clear();

        assertEquals(MovementDisplay.GEAR_SUB_MEK_BOOSTERS, readField(movementDisplay, "jumpSubGear"),
                     "clear should preserve the selected mechanical booster subgear.");
        MovePath refreshed = (MovePath) readField(movementDisplay, "cmd");
        assertNotNull(refreshed, "clear should rebuild the jump path.");
        assertEquals(MoveStepType.START_JUMP, refreshed.getStep(0).getType());
        assertEquals(MoveStepType.JUMP_MEK_MECHANICAL_BOOSTER, refreshed.getStep(1).getType());
        assertEquals(MoveStepType.DEPLOY, refreshed.getStep(2).getType());
    }

    @Test
    @DisplayName("movement path rebuild keeps a deploy step for walk-on deployments")
    void clearRebuildsWalkOnMovementPathWithDeployStep() throws Exception {
        BipedMek mek = new BipedMek();
        mek.setGame(game);
        mek.setPosition(new Coords(0, 0));
        mek.setBoardId(game.getBoard().getBoardId());
        game.addEntity(mek);
        movementDisplay.currentEntity = mek.getId();

        MovePath walkPath = new MovePath(game, mek);
        walkPath.addStep(MoveStepType.DEPLOY);
        setField(movementDisplay, "cmd", walkPath);
        setField(movementDisplay, "gear", MovementDisplay.GEAR_LAND);

        movementDisplay.clear();

        MovePath refreshed = (MovePath) readField(movementDisplay, "cmd");
        assertNotNull(refreshed, "clear should rebuild the walk-on movement path.");
        assertTrue(refreshed.getStepVector().stream().anyMatch(step -> step.getType() == MoveStepType.DEPLOY),
                   "clear should preserve the deploy step when rebuilding a walk-on movement path.");
        assertTrue(mek.isDeployed(), "clear should keep the deployment anchor active for walk-on movement.");
    }

    @Test
    @DisplayName("clear keeps aerospace deployment at altitude 4, and a following UP raises it to 5")
    void clearWithAerospaceDeploymentPathCanRiseFromAltitudeFour() throws Exception {
        Game spiedGame = spy(game);
        when(spiedGame.getEntitiesVector(any(Coords.class))).thenReturn(List.of());
        setGameField(movementDisplay, spiedGame);

        AeroSpaceFighter fighter = new AeroSpaceFighter();
        fighter.setGame(game);
        fighter.setPosition(new Coords(0, 0));
        fighter.setBoardId(game.getBoard().getBoardId());
        fighter.setAltitude(4);
        game.addEntity(fighter);
        movementDisplay.currentEntity = fighter.getId();

        MovePath deployedPath = new MovePath(game, fighter);
        deployedPath.addStep(MoveStepType.DEPLOY);
        setField(movementDisplay, "cmd", deployedPath);
        setField(movementDisplay, "gear", MovementDisplay.GEAR_LAND);

        Method clearMethod = MovementDisplay.class.getDeclaredMethod("clear", boolean.class);
        clearMethod.setAccessible(true);
        clearMethod.invoke(movementDisplay, true);

        MovePath refreshed = (MovePath) readField(movementDisplay, "cmd");
        assertNotNull(refreshed, "clear should rebuild the aerospace deployment path.");
        assertEquals(4, refreshed.getFinalAltitude(),
                     "clear(true) must preserve a deployed aerospace unit at altitude 4.");

        refreshed.addStep(MoveStepType.UP);

        assertEquals(5, refreshed.getFinalAltitude(),
                     "A deployed aerospace unit cleared with clear(true) should rise from altitude 4 to 5 with UP.");
    }

    @Test
    @DisplayName("deployment position keeps the current facing when all facings remain valid")
    void determineDeploymentPositionPreservesCurrentFacingWhenFacingsAreValid() {
        Board board = new Board(7, 7);
        for (int x = 0; x < board.getWidth(); x++) {
            for (int y = 0; y < board.getHeight(); y++) {
                board.setHex(x, y, new Hex());
            }
        }

        BipedMek unit = new BipedMek();
        unit.setGame(game);
        unit.setStartingPos(Board.START_EDGE);
        unit.setFacing(3);
        Coords deploymentCoords = new Coords(0, 0);

        var result = new DeploymentHelper(mockClientGUI)
                .determineDeploymentPosition(unit, deploymentCoords, board, new HashSet<>(), null);

        assertNotNull(result, "A valid deployment should return a facing.");
        assertEquals(unit.getFacing(), result.facing(),
                     "Deployment helpers keep the unit's current facing when no facing restriction is applied.");
    }

    @Test
    @DisplayName("center deployment keeps the current facing when all facings remain valid")
    void determineDeploymentPositionKeepsCurrentFacingForCenterDeployment() {
        Board board = new Board(7, 7);
        for (int x = 0; x < board.getWidth(); x++) {
            for (int y = 0; y < board.getHeight(); y++) {
                board.setHex(x, y, new Hex());
            }
        }

        BipedMek unit = new BipedMek();
        unit.setGame(game);
        unit.setStartingPos(Board.START_CENTER);
        unit.setFacing(5);
        Coords deploymentCoords = new Coords(0, 0);

        var result = new DeploymentHelper(mockClientGUI)
                .determineDeploymentPosition(unit, deploymentCoords, board, new HashSet<>(), null);

        assertNotNull(result, "A valid center deployment should return a facing.");
        assertEquals(unit.getFacing(), result.facing(),
                     "Center deployments do not force a facing override when all facings remain valid.");
    }

    @Test
    @DisplayName("water-breach confirmation checks only a jump's landing hex")
    void waterBreachConfirmationChecksOnlyJumpLandingHex() throws Exception {
        setGameField(movementDisplay, game);
        BipedMek mek = mock(BipedMek.class);
        when(mek.getInternal(Mek.LOC_HEAD)).thenReturn(1);
        when(mek.getArmor(Mek.LOC_HEAD)).thenReturn(0);

        Coords crossedWater = new Coords(1, 1);
        Coords dryLanding = new Coords(2, 2);
        Coords waterLanding = new Coords(2, 1);
        game.getBoard().getHex(crossedWater).addTerrain(new Terrain(Terrains.WATER, 1));
        game.getBoard().getHex(waterLanding).addTerrain(new Terrain(Terrains.WATER, 1));

        MoveStep waterStep = moveStep(crossedWater, -1);
        MoveStep dryLandingStep = moveStep(dryLanding, 0);
        MovePath jumpOverWater = mock(MovePath.class);
        when(jumpOverWater.isJumping()).thenReturn(true);
        when(jumpOverWater.getLastStep()).thenReturn(dryLandingStep);
        when(jumpOverWater.getStepVector()).thenReturn(new Vector<>(List.of(waterStep, dryLandingStep)));

        assertFalse(waterBreachWarning(mek, jumpOverWater),
                    "Crossing water during a jump should not warn when the unit lands dry.");

        MoveStep waterLandingStep = moveStep(waterLanding, -1);
        MovePath jumpIntoWater = mock(MovePath.class);
        when(jumpIntoWater.isJumping()).thenReturn(true);
        when(jumpIntoWater.getLastStep()).thenReturn(waterLandingStep);
        when(jumpIntoWater.getStepVector()).thenReturn(new Vector<>(List.of(waterStep, waterLandingStep)));

        assertTrue(waterBreachWarning(mek, jumpIntoWater),
                   "A jump that lands underwater should still warn.");

        MovePath walkThroughWater = mock(MovePath.class);
        when(walkThroughWater.isJumping()).thenReturn(false);
        when(walkThroughWater.getStepVector()).thenReturn(new Vector<>(List.of(waterStep, dryLandingStep)));

        assertTrue(waterBreachWarning(mek, walkThroughWater),
                   "Non-jump movement should still warn when it enters water.");
    }

    @Test
    @DisplayName("illegal final step on a jump path remains exempt from the leap warning")
    void illegalFinalStepOnJumpPathIsStillAJumpStep() {
        MoveStep illegalJumpLanding = mock(MoveStep.class);
        when(illegalJumpLanding.getMovementType(true)).thenReturn(EntityMovementType.MOVE_ILLEGAL);
        when(illegalJumpLanding.isJumping()).thenReturn(false);
        MovePath jumpPath = mock(MovePath.class);
        when(jumpPath.isJumping()).thenReturn(true);

        assertTrue(MovementDisplay.isJumpStep(jumpPath, illegalJumpLanding),
                   "A jump path remains a jump even when its illegal landing step is not marked as one.");
    }

    private MoveStep moveStep(Coords position, int elevation) {
        MoveStep step = mock(MoveStep.class);
        when(step.getPosition()).thenReturn(position);
        when(step.getBoardId()).thenReturn(game.getBoard().getBoardId());
        when(step.getElevation()).thenReturn(elevation);
        return step;
    }

    private boolean waterBreachWarning(Entity entity, MovePath movePath) throws Exception {
        Method method = MovementDisplay.class.getDeclaredMethod("movesIntoWaterThatWouldDestroyIt",
                                                                 Entity.class, MovePath.class);
        method.setAccessible(true);
        return (boolean) method.invoke(movementDisplay, entity, movePath);
    }

    private static void setField(Object target,
                                 String fieldName,
                                 Object value) throws Exception {
        Field field = MovementDisplay.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void setGameField(MovementDisplay target,
                                    Game value) throws Exception {
        Field field = ActionPhaseDisplay.class.getDeclaredField("game");
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Object readField(Object target,
                                    String fieldName) throws Exception {
        Field field = MovementDisplay.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(target);
    }
}
