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

import java.util.Map;
import java.util.Objects;

import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.pathfinder.BoardClusterTracker;
import megamek.common.pathfinder.BoardClusterTracker.BoardCluster;
import megamek.common.units.Entity;

/**
 * Whether a unit can get to a hex, by the board's movable areas: the connected stretches of ground a unit of its kind
 * can cross, the same areas the bot checks its waypoints against ({@link BoardClusterTracker}). A tank on one bank of
 * a river cannot reach the other bank without a bridge; a Mek can wade it.
 *
 * <p>The areas are worked out once per unit and position, and kept until the unit moves or the board changes, so a
 * click does not wait on them twice.</p>
 */
public final class ClusterReachability implements DestinationSpreader.Reachability {

    private record Key(int unitId, Coords position, int boardId) {}

    // read while the map paints and the player orders, on the Swing thread, and cleared when the phase changes, on the
    // client's network thread
    private final Map<Key, BoardCluster[]> clustersByUnit = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public boolean canReach(Entity unit, Coords hex) {
        // a hex off the board - the mouse past its edge while a move is aimed - is not there to reach
        Board board = (unit.getGame() == null) ? null : unit.getGame().getBoard(unit);
        if ((unit.getPosition() == null) || (hex == null) || (board == null) || !board.contains(hex)
              || (board.getHex(hex) == null) || unit.isLocationProhibited(hex)) {
            return false;
        }
        if (unit.isAirborne() || unit.isAirborneVTOLorWIGE()) {
            // a flier crosses anything; only where it may come down matters, which is checked above
            return true;
        }
        BoardCluster[] areas = clustersByUnit.computeIfAbsent(
              new Key(unit.getId(), unit.getPosition(), unit.getBoardId()), key -> areasOf(unit));
        for (BoardCluster area : areas) {
            if ((area != null) && area.contents.containsKey(hex)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Forgets every worked-out area, as when the board changes.
     */
    public void clear() {
        clustersByUnit.clear();
    }

    private static BoardCluster[] areasOf(Entity unit) {
        BoardClusterTracker tracker = new BoardClusterTracker();
        Coords position = Objects.requireNonNull(unit.getPosition());
        // without bridges, then crossing bridges, as the bot checks its own waypoints
        return new BoardCluster[] {
              tracker.generateClusters(unit, false, false).get(position),
              tracker.generateClusters(unit, false, true).get(position) };
    }
}
