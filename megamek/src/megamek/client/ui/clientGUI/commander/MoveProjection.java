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
import java.util.List;

import megamek.common.board.Coords;

/**
 * This round's part of a unit's route: the hexes it should cover this round, as far as its move points take it along
 * the planned path, where it ends the round, and the way it faces there. It is a projection - one hex a move point,
 * the terrain not counted - and is drawn dashed and labelled as one.
 *
 * @param hexes      the hexes it should cover this round, without the one it stands in
 * @param end        where it should end the round
 * @param endFacing  the way it should face there, 0 to 5, or -1 if it does not move
 * @param endsRoute  {@code true} if the route ends this round
 */
public record MoveProjection(List<Coords> hexes, Coords end, int endFacing, boolean endsRoute) {

    /**
     * @param path        the planned path, starting at the hex the unit stands in
     * @param movePoints  its move points this round
     *
     * @return this round's part of the path
     */
    public static MoveProjection of(List<Coords> path, int movePoints) {
        if (path.isEmpty()) {
            throw new IllegalArgumentException("a path starts where the unit stands");
        }
        List<Coords> hexes = new ArrayList<>();
        for (int index = 1; (index < path.size()) && (hexes.size() < Math.max(0, movePoints)); index++) {
            hexes.add(path.get(index));
        }
        Coords end = hexes.isEmpty() ? path.get(0) : hexes.get(hexes.size() - 1);
        Coords before = (hexes.size() >= 2) ? hexes.get(hexes.size() - 2) : path.get(0);
        int facing = end.equals(before) ? -1 : before.direction(end);
        return new MoveProjection(List.copyOf(hexes), end, facing, hexes.size() == (path.size() - 1));
    }

    /**
     * @return how far a hex is from the projected path, in hexes: 0 on it
     */
    public int distanceFrom(Coords hex, Coords start) {
        int nearest = hex.distance(start);
        for (Coords step : hexes) {
            nearest = Math.min(nearest, hex.distance(step));
        }
        return nearest;
    }
}
