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

import java.util.Optional;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.board.Coords;

/**
 * The measuring tool: while its key is held, the range and bearing from the hex the mouse was on when the key went
 * down to the hex it is on now, in hexes and metres. Only the measuring lives here; the tactical display draws it.
 */
public final class MeasureTool {

    /**
     * A measurement.
     *
     * @param from    the hex measured from
     * @param to      the hex measured to
     * @param hexes   the range, in hexes
     * @param metres  the range, in metres
     * @param bearing the bearing from {@code from} to {@code to}, 0 to 359 degrees, 0 north and clockwise
     */
    public record Measure(Coords from, Coords to, int hexes, int metres, int bearing) {

        /** @return the measurement as the map writes it, such as "8 HEX  240 M  BRG 045" */
        public String text() {
            return Messages.getString("Commander.measure.text", hexes, metres, String.format("%03d", bearing));
        }
    }

    private boolean active;
    private @Nullable Coords from;
    private @Nullable Coords to;

    /**
     * The key went down. A key held down repeats; only its first press sets where the measuring starts.
     *
     * @param hex the hex under the mouse, or {@code null} when the mouse is off the board: the measuring then starts
     *            at the first hex it moves onto
     */
    public void start(@Nullable Coords hex) {
        if (!active) {
            active = true;
            from = hex;
            to = hex;
        }
    }

    /**
     * @param hex the hex the mouse is on now, or {@code null} off the board
     */
    public void hover(@Nullable Coords hex) {
        if (!active || (hex == null)) {
            return;
        }
        if (from == null) {
            from = hex;
        }
        to = hex;
    }

    /** The key came up. */
    public void stop() {
        active = false;
        from = null;
        to = null;
    }

    /** @return {@code true} while the key is held */
    public boolean isActive() {
        return active;
    }

    /** @return the measurement now, while the key is held and both hexes are known */
    public Optional<Measure> measure() {
        Coords start = from;
        Coords end = to;
        if (!active || (start == null) || (end == null)) {
            return Optional.empty();
        }
        return Optional.of(of(start, end));
    }

    /**
     * @return the measurement between two hexes
     */
    public static Measure of(Coords from, Coords to) {
        int hexes = from.distance(to);
        return new Measure(from, to, hexes, hexes * HexReadout.METRES_PER_HEX,
              from.equals(to) ? 0 : HexReadout.bearing(from, to));
    }
}
