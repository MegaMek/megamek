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

import java.util.List;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;

/**
 * What the colour key shows: each colour the map uses, with the shape drawn beside it and what it means. Every entry
 * pairs its colour with a shape, a dash, a letter or a number, so the key also shows that nothing is told by colour
 * alone.
 */
public final class ColourKey {

    /** How an entry's sample is drawn. */
    public enum Sample {
        /** A rectangle frame: a unit of the player's own force. */
        FRAME_OWN,
        /** A diamond frame: an enemy. */
        FRAME_ENEMY,
        /** A hollow dashed diamond with an age: an enemy last seen, not current. */
        LOST_TRACK,
        /** A dashed quatrefoil: a sensor contact of unknown kind. */
        SENSOR_CONTACT,
        /** A ring: a selected unit. */
        RING,
        /** A dashed line: a route, planned and not yet walked. */
        DASHED,
        /** A solid line with a bracket: an attack order. */
        PAIRING,
        /** A filled hex: hexes a route walks. */
        FILL,
        /** Four shades lettered S, M, L, E: range bands. */
        BANDS,
        /** Hatching: inside minimum range. */
        HATCH,
        /** Three bars of different length and notches: health. */
        HEALTH,
        /** A thin line between two shades: a change of ground level. */
        CONTOUR,
        /** A filled square with 1: the most urgent alert. */
        P1,
        /** A triangle with 2: a warning. */
        P2,
        /** A circle: news. */
        P3
    }

    /**
     * An entry of the key.
     *
     * @param sample how its sample is drawn
     * @param role   its colour
     * @param name   what it means, from the message bundle
     */
    public record Entry(Sample sample, Role role, String name) {}

    private ColourKey() {}

    /** @return the key's entries, top first */
    public static List<Entry> entries() {
        return List.of(entry(Sample.FRAME_OWN, Role.OWN, "own"),
              entry(Sample.FRAME_ENEMY, Role.ENEMY, "enemy"),
              entry(Sample.LOST_TRACK, Role.ENEMY, "lostTrack"),
              entry(Sample.SENSOR_CONTACT, Role.VALUE, "sensor"),
              entry(Sample.RING, Role.OWN_LINE, "selected"),
              entry(Sample.DASHED, Role.ROUTE, "route"),
              entry(Sample.FILL, Role.PATH_HEXES, "pathHexes"),
              entry(Sample.PAIRING, Role.ATTACK, "attack"),
              entry(Sample.BANDS, Role.OWN, "ownReach"),
              entry(Sample.BANDS, Role.ENEMY, "enemyReach"),
              entry(Sample.HATCH, Role.MINIMUM, "minimum"),
              entry(Sample.HEALTH, Role.HEALTH_WHOLE, "health"),
              entry(Sample.CONTOUR, Role.CONTOUR, "contour"),
              entry(Sample.P1, Role.ALERT_P1, "p1"),
              entry(Sample.P2, Role.ALERT_P2, "p2"),
              entry(Sample.P3, Role.ALERT_P3, "p3"));
    }

    private static Entry entry(Sample sample, Role role, String key) {
        return new Entry(sample, role, Messages.getString("Commander.key." + key));
    }
}
