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
 * One thing wrong with, or worth knowing about, a scenario being edited. The editor turns the kind and its arguments
 * into a translated sentence.
 *
 * @param kind      what is wrong
 * @param arguments the names and numbers the sentence needs, in order
 */
public record ScenarioProblem(Kind kind, List<String> arguments) {

    /** How much a problem matters. */
    public enum Severity {
        /** The scenario will not load. */
        ERROR,
        /** The scenario loads, but probably not as intended. */
        WARNING,
        /** Worth knowing; nothing is wrong. */
        INFO
    }

    /** Everything the quick check and the loader check can report. */
    public enum Kind {
        NO_NAME(Severity.ERROR),
        NO_MAP(Severity.ERROR),
        NO_FACTIONS(Severity.ERROR),
        FACTION_NO_NAME(Severity.ERROR),
        DUPLICATE_FACTION_NAME(Severity.ERROR),
        FACTION_NO_UNITS(Severity.WARNING),
        UNIT_NO_NAME(Severity.ERROR),
        UNIT_NOT_FOUND(Severity.ERROR),
        DUPLICATE_UNIT_ID(Severity.ERROR),
        OBJECTIVE_NO_NAME(Severity.ERROR),
        OBJECTIVE_NO_HEX(Severity.ERROR),
        OBJECTIVES_SHARE_HEX(Severity.ERROR),
        UNKNOWN_KEY(Severity.WARNING),
        UNKNOWN_KEY_WITH_SUGGESTION(Severity.WARNING),
        COMMENTS_DROPPED(Severity.INFO),
        LOAD_FAILED(Severity.ERROR),
        LOADS(Severity.INFO);

        private final Severity severity;

        Kind(Severity severity) {
            this.severity = severity;
        }

        public Severity severity() {
            return severity;
        }
    }

    public ScenarioProblem {
        arguments = List.copyOf(arguments);
    }

    /**
     * @param kind      what is wrong
     * @param arguments the names and numbers the sentence needs, in order
     *
     * @return the problem
     */
    public static ScenarioProblem of(Kind kind, String... arguments) {
        return new ScenarioProblem(kind, List.of(arguments));
    }

    public Severity severity() {
        return kind.severity();
    }
}
