/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import megamek.common.Hex;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.Tank;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The hexes the Commander window highlights as a unit's expected path: round what it cannot enter, through what is
 * cheap enough to cross, every waypoint in order, each hex next to the one before.
 */
class RoutePathPlannerTest {

    private static final int SIZE = 15;
    /** A wall of water down column 7, open only at the bottom two rows. */
    private static final int WATER_COLUMN = 7;
    private static final int GAP_FROM_ROW = 13;

    private Game game;
    private Player blue;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        Hex[] hexes = new Hex[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean water = (x == WATER_COLUMN) && (y < GAP_FROM_ROW);
                hexes[(y * SIZE) + x] = water ? new Hex(0, "water:1", "", new Coords(x, y))
                      : new Hex(0, "", "", new Coords(x, y));
            }
        }
        game.setBoard(0, new Board(SIZE, SIZE, hexes));
        blue = new Player(1, "Blue");
        game.addPlayer(1, blue);
    }

    private <T extends Entity> T place(T unit, int id, Coords position) {
        unit.setId(id);
        unit.setOwner(blue);
        game.addEntity(unit);
        unit.setPosition(position);
        return unit;
    }

    private Tank tank(Coords position) {
        Tank tank = place(new Tank(), 1, position);
        tank.setMovementMode(EntityMovementMode.TRACKED);
        return tank;
    }

    private static void assertConnected(List<Coords> path, Coords from, Coords to) {
        assertEquals(from, path.get(0), "starts where the unit stands");
        assertEquals(to, path.get(path.size() - 1), "ends at the last waypoint");
        for (int index = 1; index < path.size(); index++) {
            assertEquals(1, path.get(index - 1).distance(path.get(index)), "each hex is next to the one before");
        }
    }

    private static boolean crossesWater(List<Coords> path) {
        return path.stream().anyMatch(hex -> (hex.getX() == WATER_COLUMN) && (hex.getY() < GAP_FROM_ROW));
    }

    @Test
    void aTankGoesRoundWaterItCannotEnter() {
        Coords from = new Coords(2, 5);
        Coords to = new Coords(12, 5);

        List<Coords> path = RoutePathPlanner.plan(tank(from), from, List.of(to));

        assertConnected(path, from, to);
        assertFalse(crossesWater(path), "no water hex on a tank's path: " + path);
        assertTrue(path.stream().anyMatch(hex -> hex.getY() >= GAP_FROM_ROW), "through the gap: " + path);
    }

    @Test
    void aMekWadesShallowWaterRatherThanGoTheLongWayRound() {
        Coords from = new Coords(2, 5);
        Coords to = new Coords(12, 5);
        BipedMek mek = place(new BipedMek(), 2, from);

        List<Coords> path = RoutePathPlanner.plan(mek, from, List.of(to));

        assertConnected(path, from, to);
        assertTrue(crossesWater(path), "straight through the shallow water: " + path);
        assertTrue(path.size() <= 12, "no detour: " + path);
    }

    @Test
    void theWaypointsAreWalkedInOrder() {
        Coords from = new Coords(1, 1);
        Coords first = new Coords(5, 10);
        Coords second = new Coords(1, 12);
        BipedMek mek = place(new BipedMek(), 2, from);

        List<Coords> path = RoutePathPlanner.plan(mek, from, List.of(first, second));

        assertConnected(path, from, second);
        assertTrue(path.indexOf(first) > 0, "passes the first waypoint");
        assertTrue(path.indexOf(first) < path.lastIndexOf(second), "before the second");
    }

    @Test
    void aWaypointOutOfReachIsAStraightLine() {
        // the gap closed: a tank has no way over
        Board board = game.getBoard(0);
        for (int y = GAP_FROM_ROW; y < SIZE; y++) {
            board.setHex(new Coords(WATER_COLUMN, y), new Hex(0, "water:1", "", new Coords(WATER_COLUMN, y)));
        }
        Coords from = new Coords(2, 5);
        Coords to = new Coords(12, 5);
        Tank tank = tank(from);

        assertTrue(RoutePathPlanner.leg(tank, from, to).isEmpty());
        assertEquals(Coords.intervening(from, to), RoutePathPlanner.plan(tank, from, List.of(to)));
    }

    @Test
    void thePathIsWorkedOutInTheBackgroundAndKept() throws Exception {
        Coords from = new Coords(2, 5);
        Coords to = new Coords(12, 5);
        BipedMek mek = place(new BipedMek(), 2, from);
        CountDownLatch ready = new CountDownLatch(1);
        RoutePathPlanner planner = new RoutePathPlanner(() -> game, ready::countDown);
        try {
            Optional<List<Coords>> first = planner.pathOf(mek, List.of(to));
            assertTrue(ready.await(5, TimeUnit.SECONDS), "the map is told when the path is ready");
            Optional<List<Coords>> later = planner.pathOf(mek, List.of(to));

            assertTrue(first.isEmpty(), "a click never waits on the path");
            assertTrue(later.isPresent());
            assertConnected(later.get(), from, to);
            assertTrue(planner.pathOf(mek, List.of()).isEmpty(), "no route, no path");
        } finally {
            planner.shutdown();
        }
    }
}
