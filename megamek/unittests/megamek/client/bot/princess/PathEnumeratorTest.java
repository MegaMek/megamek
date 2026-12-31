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
package megamek.client.bot.princess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import jakarta.annotation.Nonnull;
import megamek.client.bot.princess.UnitBehavior.BehaviorType;
import megamek.client.bot.princess.geometry.CoordFacingCombo;
import megamek.common.BulldozerMovePath;
import megamek.common.Hex;
import megamek.common.MPCalculationSetting;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.BoardType;
import megamek.common.board.Coords;
import megamek.common.enums.MoveStepType;
import megamek.common.game.Game;
import megamek.common.moves.MovePath;
import megamek.common.pathfinder.BoardClusterTracker;
import megamek.common.rules.RulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link PathEnumerator#getEntitiesWithLocation(Coords, boolean)}, in particular that a unit is found at
 * a location regardless of which of the six hex facings its potential location uses (issue #8439).
 */
class PathEnumeratorTest {

    @Test
    void getEntitiesWithLocationDetectsEveryFacing() {
        Princess mockPrincess = mock(Princess.class);
        Game mockGame = mock(Game.class);
        PathEnumerator pathEnumerator = new PathEnumerator(mockPrincess, mockGame);

        Coords location = new Coords(3, 4);
        // Hex facings are 0-5. A unit whose only potential location at this hex uses a given facing must be found
        // for every facing; the old loop stopped at 4, so facing 5 (NW) was missed.
        for (int facing = 0; facing < 6; facing++) {
            int entityId = 10 + facing;
            Set<CoordFacingCombo> potentialLocations = new HashSet<>();
            potentialLocations.add(CoordFacingCombo.createCoordFacingCombo(location, facing));
            pathEnumerator.getUnitPotentialLocations().put(entityId, potentialLocations);

            assertTrue(pathEnumerator.getEntitiesWithLocation(location, false).contains(entityId),
                  "A unit whose only potential location faces " + facing + " must be found");
        }
    }

    @Test
    void getEntitiesWithLocationExcludesUnitAtAnotherHex() {
        Princess mockPrincess = mock(Princess.class);
        Game mockGame = mock(Game.class);
        PathEnumerator pathEnumerator = new PathEnumerator(mockPrincess, mockGame);

        Coords queriedLocation = new Coords(3, 4);
        Coords otherLocation = new Coords(9, 9);
        int entityId = 7;
        Set<CoordFacingCombo> potentialLocations = new HashSet<>();
        potentialLocations.add(CoordFacingCombo.createCoordFacingCombo(otherLocation, 2));
        pathEnumerator.getUnitPotentialLocations().put(entityId, potentialLocations);

        assertFalse(pathEnumerator.getEntitiesWithLocation(queriedLocation, false).contains(entityId),
              "A unit with no potential location at the queried hex must not be found");
    }

    @Test
    void longRangePathsAreBuiltOnFirstUseNotOnRecalculation() {
        Hex[] hexes = new Hex[20 * 20];
        for (int index = 0; index < hexes.length; index++) {
            hexes[index] = new Hex();
        }
        Board board = new Board(20, 20, hexes);
        board.setBoardType(BoardType.GROUND);
        Game game = new Game();
        game.setBoard(board);
        Player owner = new Player(1, "Owner");
        game.addPlayer(1, owner);

        // A subclass rather than a Mockito spy: the long-range search calls the Mek millions of times, and a spy
        // records every call, which made this test run for minutes and fill gigabytes of heap
        BipedMek mek = createMek(game, owner);
        game.addEntity(mek);

        // A unit with no enemy in sight moves to contact, across the board
        Princess princess = mock(Princess.class);
        UnitBehavior behaviorTracker = mock(UnitBehavior.class);
        when(princess.getLocalPlayer()).thenReturn(owner);
        when(princess.getGame()).thenReturn(game);
        when(princess.getUnitBehaviorTracker()).thenReturn(behaviorTracker);
        when(princess.getClusterTracker()).thenReturn(new BoardClusterTracker());
        when(princess.getEnemyHotSpots()).thenReturn(List.of());
        when(behaviorTracker.getBehaviorType(mek, princess)).thenReturn(BehaviorType.MoveToContact);
        when(behaviorTracker.getWaypointForEntity(mek)).thenReturn(Optional.empty());

        PathEnumerator pathEnumerator = new PathEnumerator(princess, game);
        pathEnumerator.recalculateMovesFor(mek);

        assertNotNull(pathEnumerator.getUnitPaths().get(mek.getId()), "the standard paths are still built at once");
        assertNull(pathEnumerator.getLongRangePaths().get(mek.getId()),
              "recalculating must not build the long-range paths, which most units never read");

        List<BulldozerMovePath> longRangePaths = pathEnumerator.getLongRangePathsFor(mek);
        assertNotNull(longRangePaths);
        assertFalse(longRangePaths.isEmpty(), "the first request builds the long-range paths");
        assertSame(longRangePaths, pathEnumerator.getLongRangePathsFor(mek), "a second request must not rebuild them");
    }

    private static @Nonnull BipedMek createMek(Game game, Player owner) {
        BipedMek mek = new BipedMek() {
            @Override
            public boolean isSelectableThisTurn() {
                return true;
            }
        };
        mek.setId(1);
        mek.setGame(game);
        mek.setOwner(owner);
        // Weight and internal structure, so the legs count as intact and the walk MP is real
        mek.setWeight(50);
        mek.autoSetInternal();
        mek.setOriginalWalkMP(4);
        mek.setPosition(new Coords(10, 18));
        mek.setFacing(0);
        mek.setDeployed(true);
        return mek;
    }

    /**
     * Issue #9265: at 0.04 g a 4 walk MP Mek has 100 walk MP. The backwards search used that figure and never finished,
     * so the bot never took its movement turn. Both searches are now capped at the gravity-free MP.
     * <p>
     * This regression applies only to Total Warfare, whose rules apply gravity to movement MP. Core rules do not apply
     * this gravity multiplier and therefore have no Core-side equivalent of this failure.
     */
    @Test
    void lowGravityDoesNotBlowUpThePathSearch() {
        RulesManager previous = Game.rulesManager;
        try {
            Game.rulesManager = new TWRulesManager();
        Hex[] hexes = new Hex[12 * 12];
        for (int index = 0; index < hexes.length; index++) {
            hexes[index] = new Hex();
        }
        Board board = new Board(12, 12, hexes);
        board.setBoardType(BoardType.GROUND);
        Game game = new Game();
        game.setBoard(board);
        game.getPlanetaryConditions().setGravity(0.04f);
        Player owner = new Player(1, "Owner");
        game.addPlayer(1, owner);

        // A real unit, not a spy: a spy's per-call overhead makes even a normal path search take a minute
        BipedMek mek = new BipedMek();
        mek.setId(1);
        mek.setGame(game);
        mek.setOwner(owner);
        mek.setWeight(50);
        mek.autoSetInternal();
        mek.setOriginalWalkMP(4);
        mek.setPosition(new Coords(6, 6));
        mek.setFacing(0);
        mek.setDeployed(true);
        game.addEntity(mek);
        assertTrue(mek.isSelectableThisTurn(), "the test needs the Mek to be able to move");
        assertEquals(100, mek.getWalkMP(), "the test needs the low gravity to multiply the walk MP");

        Princess princess = mock(Princess.class);
        UnitBehavior behaviorTracker = mock(UnitBehavior.class);
        when(princess.getLocalPlayer()).thenReturn(owner);
        when(princess.getGame()).thenReturn(game);
        when(princess.getUnitBehaviorTracker()).thenReturn(behaviorTracker);
        when(princess.getClusterTracker()).thenReturn(new BoardClusterTracker());
        when(princess.getEnemyHotSpots()).thenReturn(List.of());
        when(behaviorTracker.getBehaviorType(mek, princess)).thenReturn(BehaviorType.MoveToContact);
        when(behaviorTracker.getWaypointForEntity(mek)).thenReturn(Optional.empty());

        PathEnumerator pathEnumerator = new PathEnumerator(princess, game);
        assertTimeoutPreemptively(Duration.ofSeconds(60), () -> pathEnumerator.recalculateMovesFor(mek),
              "the path search must finish on a low gravity world");

        List<MovePath> paths = pathEnumerator.getUnitPaths().get(mek.getId());
        assertNotNull(paths);
        assertFalse(paths.isEmpty(), "the Mek still has moves to choose from");
        int gravityFreeRunMP = mek.getRunMP(MPCalculationSetting.NO_GRAVITY);
        for (MovePath path : paths) {
            assertTrue(path.getMpUsed() <= gravityFreeRunMP,
                  "no path may spend more than the gravity-free run MP, but one spent " + path.getMpUsed());
        }
        } finally {
            Game.rulesManager = previous;
        }
    }

    @Test
    void enumeratesMechanicalBoosterPathsWhenRegularJumpMpIsZero() {
        List<MovePath> paths = enumerateMekPaths(0, 4);

        assertTrue(paths.stream().anyMatch(path -> path.contains(MoveStepType.JUMP_MEK_MECHANICAL_BOOSTER)),
              "mechanical booster movement should be enumerated without regular jump MP");
        assertTrue(paths.stream()
                    .filter(path -> path.contains(MoveStepType.JUMP_MEK_MECHANICAL_BOOSTER))
                    .allMatch(MovePath::isMoveLegal),
              "the enumerated mechanical booster paths should be legal");
    }

    @Test
    void enumeratesRegularAndMechanicalBoosterPathsWhenBothAreAvailable() {
        Coords start = new Coords(6, 6);
        List<MovePath> paths = enumerateMekPaths(2, 4);

        assertTrue(paths.stream().anyMatch(path -> path.isJumping()
                    && !path.contains(MoveStepType.JUMP_MEK_MECHANICAL_BOOSTER)),
              "regular jump jet movement should still be enumerated");

        List<MovePath> boosterPaths = paths.stream()
              .filter(path -> path.contains(MoveStepType.JUMP_MEK_MECHANICAL_BOOSTER))
              .toList();
        assertFalse(boosterPaths.isEmpty(), "mechanical booster movement should also be enumerated");
        assertTrue(boosterPaths.stream().allMatch(MovePath::isMoveLegal),
              "the enumerated mechanical booster paths should be legal");
        assertTrue(boosterPaths.stream().anyMatch(path -> path.getFinalCoords().equals(start.translated(1))
                    && path.getFinalFacing() == 0),
              "booster paths should include a lateral landing without changing facing");
        assertTrue(boosterPaths.stream().anyMatch(path -> path.getFinalCoords().equals(start.translated(3))
                    && path.getFinalFacing() == 0),
              "booster paths should include a backward landing without changing facing");
    }

    private List<MovePath> enumerateMekPaths(int regularJumpMP, int mechanicalBoosterMP) {
        Hex[] hexes = new Hex[12 * 12];
        for (int index = 0; index < hexes.length; index++) {
            hexes[index] = new Hex();
        }
        Board board = new Board(12, 12, hexes);
        board.setBoardType(BoardType.GROUND);
        Game game = new Game();
        game.setBoard(board);
        Player owner = new Player(1, "Owner");
        game.addPlayer(1, owner);

        BipedMek mek = spy(new BipedMek());
        mek.setId(1);
        mek.setGame(game);
        mek.setOwner(owner);
        mek.setWeight(50);
        mek.autoSetInternal();
        mek.setOriginalWalkMP(2);
        mek.setOriginalJumpMP(regularJumpMP);
        mek.setPosition(new Coords(6, 6));
        mek.setFacing(0);
        mek.setDeployed(true);
        doReturn(regularJumpMP).when(mek).getJumpMP(any(MPCalculationSetting.class));
        doReturn(mechanicalBoosterMP).when(mek).getMechanicalJumpBoosterMP();
        doReturn(mechanicalBoosterMP).when(mek).getMechanicalJumpBoosterMP(any(MPCalculationSetting.class));
        game.addEntity(mek);

        Princess princess = mock(Princess.class);
        UnitBehavior behaviorTracker = mock(UnitBehavior.class);
        when(princess.getLocalPlayer()).thenReturn(owner);
        when(princess.getGame()).thenReturn(game);
        when(princess.getUnitBehaviorTracker()).thenReturn(behaviorTracker);
        when(princess.getClusterTracker()).thenReturn(new BoardClusterTracker());
        when(princess.getEnemyHotSpots()).thenReturn(List.of());
        when(behaviorTracker.getBehaviorType(mek, princess)).thenReturn(BehaviorType.MoveToContact);
        when(behaviorTracker.getWaypointForEntity(mek)).thenReturn(Optional.empty());

        PathEnumerator pathEnumerator = new PathEnumerator(princess, game);
        pathEnumerator.recalculateMovesFor(mek);
        return pathEnumerator.getUnitPaths().get(mek.getId());
    }
}
