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
package megamek.common.scenario.editor;

import java.util.List;

/**
 * A V1 scenario rewritten as V2.
 *
 * @param yaml  the V2 scenario text
 * @param notes what could not be carried over, or was read differently; empty when the conversion is complete
 */
public record ScenarioConversion(String yaml, List<Note> notes) {

    /** What a conversion note is about. The editor turns the kind and its arguments into a translated sentence. */
    public enum NoteKind {
        /** A line without {@code =}; the V1 loader skips it too. */
        LINE_WITHOUT_VALUE,
        /** A key neither the V1 loader nor the converter knows. */
        UNKNOWN_KEY,
        /** A unit data key the V1 loader never read (it must start with a capital letter). */
        IGNORED_BY_V1,
        /** Unit data for a unit that has no unit line. */
        DATA_WITHOUT_UNIT,
        /** A value that could not be read. */
        BAD_VALUE,
        /** The scenario has no {@code Maps} line. */
        NO_MAPS,
        /** The scenario has no {@code Factions} line. */
        NO_FACTIONS,
        /** A unit whose locations had to be looked up is not in the unit list; its damage, crits and ammo are lost. */
        UNIT_NOT_FOUND,
        /** A key V2 has no equal for. */
        NOT_IN_V2,
        /** A value V2 has no word for. */
        VALUE_NOT_IN_V2,
        /** A late arrival's start hex was left out, as the V1 loader ignores it. */
        START_HEX_DROPPED,
        /** V1 destroys a location whose structure is set to 0; V2 only sets the structure. */
        LOCATION_NOT_DESTROYED,
        /**
         * A {@code Team_Faction} line. The V1 loader only reads {@code team_Faction}, so it ignored the line and gave
         * the faction a team of its own; the converted scenario uses the team the line asks for.
         */
        TEAM_NOW_APPLIED
    }

    /**
     * @param kind      what the note is about
     * @param arguments the keys and values it concerns, in order
     */
    public record Note(NoteKind kind, List<String> arguments) {

        public Note {
            arguments = List.copyOf(arguments);
        }

        static Note of(NoteKind kind, String... arguments) {
            return new Note(kind, List.of(arguments));
        }

        /** @return {@code true} when the converted scenario still plays like the original */
        public boolean isHarmless() {
            return switch (kind) {
                case LINE_WITHOUT_VALUE, UNKNOWN_KEY, IGNORED_BY_V1, DATA_WITHOUT_UNIT, START_HEX_DROPPED -> true;
                default -> false;
            };
        }
    }

    public ScenarioConversion {
        notes = List.copyOf(notes);
    }
}
