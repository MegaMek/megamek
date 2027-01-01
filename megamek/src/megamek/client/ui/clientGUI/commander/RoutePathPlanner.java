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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;

/**
 * The hexes a unit is expected to walk along its route: from where it stands to each waypoint in turn, the cheapest
 * way by movement points - round woods it would wade slowly through, round water a tank cannot enter, over hills only
 * where it can climb. It is the path the Commander window highlights, not a promise: the bot picks each turn's move
 * itself, and may step aside for cover.
 *
 * <p>Paths are worked out on a background thread, so a click never waits on them, and kept until the unit moves, its
 * route changes or a new round begins. Until a path is ready, or for a flier, there is none, and the route is shown as
 * straight lines.</p>
 */
public final class RoutePathPlanner {

    private static final MMLogger LOGGER = MMLogger.create(RoutePathPlanner.class);

    private record Key(int unitId, Coords from, List<Coords> route, int round) {}

    private final Supplier<Game> game;
    private final Runnable onPathReady;
    private final Map<Key, List<Coords>> paths = new ConcurrentHashMap<>();
    private final Set<Key> working = ConcurrentHashMap.newKeySet();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Commander route paths");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * @param game        the game
     * @param onPathReady called, on the background thread, when a new path is ready to be shown
     */
    public RoutePathPlanner(Supplier<Game> game, Runnable onPathReady) {
        this.game = game;
        this.onPathReady = onPathReady;
    }

    /**
     * @param unit  a unit
     * @param route its route's waypoints, in order
     *
     * @return the hexes it is expected to walk, from its own hex to its last waypoint; empty while the path is still
     *       being worked out, for a flier, or without a route
     */
    public Optional<List<Coords>> pathOf(Entity unit, List<Coords> route) {
        if (route.isEmpty() || (unit.getPosition() == null) || isFlier(unit)) {
            return Optional.empty();
        }
        Key key = new Key(unit.getId(), unit.getPosition(), List.copyOf(route), game.get().getCurrentRound());
        List<Coords> path = paths.get(key);
        if (path != null) {
            return Optional.of(path);
        }
        if (working.add(key)) {
            worker.execute(() -> {
                try {
                    // last round's paths, and those from where a unit no longer stands, are of no more use
                    paths.keySet().removeIf(old -> (old.round() != key.round()) || ((old.unitId() == key.unitId())
                          && !old.from().equals(key.from())));
                    paths.put(key, plan(unit, key.from(), key.route()));
                    onPathReady.run();
                } catch (RuntimeException failure) {
                    LOGGER.warn("Could not work out the path of {}: {}", unit.getDisplayName(), failure.toString());
                } finally {
                    working.remove(key);
                }
            });
        }
        return Optional.empty();
    }

    /**
     * Stops the background thread.
     */
    public void shutdown() {
        worker.shutdownNow();
    }

    /**
     * @param unit  a ground unit
     * @param from  where it starts
     * @param route its waypoints, in order
     *
     * @return the hexes from its start to its last waypoint, each next to the one before; a leg it has no way along
     *       is the straight line
     */
    static List<Coords> plan(Entity unit, Coords from, List<Coords> route) {
        List<Coords> path = new ArrayList<>();
        path.add(from);
        Coords start = from;
        for (Coords waypoint : route) {
            Coords legStart = start;
            List<Coords> leg = leg(unit, legStart, waypoint).orElseGet(() -> straightLine(legStart, waypoint));
            path.addAll(leg.subList(1, leg.size()));
            start = waypoint;
        }
        return Collections.unmodifiableList(path);
    }

    /**
     * The cheapest way from one hex to another by movement points (an A* search).
     *
     * @return the hexes from {@code from} to {@code to}, both included; empty if the unit has no way there
     */
    static Optional<List<Coords>> leg(Entity unit, Coords from, Coords to) {
        Board board = unit.getGame().getBoard(unit);
        if (from.equals(to)) {
            return Optional.of(List.of(from));
        }
        if (!board.contains(to)) {
            return Optional.empty();
        }
        record Step(Coords hex, int cost, int estimate) {}
        Map<Coords, Integer> costs = new HashMap<>();
        Map<Coords, Coords> cameFrom = new HashMap<>();
        PriorityQueue<Step> open = new PriorityQueue<>((first, second) -> (first.estimate() != second.estimate())
              ? Integer.compare(first.estimate(), second.estimate())
              : Integer.compare(second.cost(), first.cost()));
        costs.put(from, 0);
        open.add(new Step(from, 0, from.distance(to)));
        while (!open.isEmpty()) {
            Step step = open.poll();
            if (step.hex().equals(to)) {
                List<Coords> path = new ArrayList<>();
                for (Coords hex = to; hex != null; hex = cameFrom.get(hex)) {
                    path.add(hex);
                }
                Collections.reverse(path);
                return Optional.of(path);
            }
            if (step.cost() > costs.getOrDefault(step.hex(), Integer.MAX_VALUE)) {
                continue;
            }
            for (int direction = 0; direction < 6; direction++) {
                Coords next = step.hex().translated(direction);
                int stepCost = stepCost(unit, board, step.hex(), next);
                if (stepCost < 0) {
                    continue;
                }
                int cost = step.cost() + stepCost;
                if (cost < costs.getOrDefault(next, Integer.MAX_VALUE)) {
                    costs.put(next, cost);
                    cameFrom.put(next, step.hex());
                    // each hex costs at least 1, so the distance never overestimates what is left
                    open.add(new Step(next, cost, cost + next.distance(to)));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * @return the movement points to step from one hex into the next, the hex's own cost and its climb, or -1 if the
     *       unit cannot enter it from there
     */
    static int stepCost(Entity unit, Board board, Coords from, Coords to) {
        Hex hex = board.getHex(to);
        Hex fromHex = board.getHex(from);
        if ((hex == null) || (fromHex == null) || unit.isLocationProhibited(to)) {
            return -1;
        }
        int climb = Math.abs(hex.getLevel() - fromHex.getLevel());
        if (climb > unit.getMaxElevationChange()) {
            return -1;
        }
        return 1 + Math.max(0, hex.movementCost(unit)) + climb;
    }

    private static List<Coords> straightLine(Coords from, Coords to) {
        return Coords.intervening(from, to);
    }

    private static boolean isFlier(Entity unit) {
        return unit.isAirborne() || unit.isAirborneVTOLorWIGE();
    }
}
