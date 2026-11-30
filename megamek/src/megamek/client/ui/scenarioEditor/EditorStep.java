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
package megamek.client.ui.scenarioEditor;

import megamek.common.scenario.editor.ScenarioProblem;

/**
 * The steps of writing a scenario, in the order an author takes them. The editor's left rail lists them; any step
 * can be opened at any time.
 */
enum EditorStep {
    /** The idea: name, briefing, planet, one player or several. */
    STORY,
    /** The ground: which board. */
    BATTLEFIELD,
    /** Who fights: the sides and their units. */
    FORCES,
    /** Where they start: hexes, facings, start edges, arrival rounds. */
    DEPLOYMENT,
    /** How it is won: objective flags. */
    VICTORY,
    /** What happens along the way: messages and triggers. */
    EVENTS,
    /** Which game options are set. */
    RULES;

    /** @return the step's name as the rail shows it, with its number */
    String title() {
        return (ordinal() + 1) + "  " + Messages.getString("ScenarioEditor.step." + name());
    }

    /**
     * @param kind a problem kind
     *
     * @return the step where the player fixes that kind of problem
     */
    static EditorStep of(ScenarioProblem.Kind kind) {
        return switch (kind) {
            case NO_NAME, COMMENTS_DROPPED, LOAD_FAILED, LOADS, UNKNOWN_KEY, UNKNOWN_KEY_WITH_SUGGESTION -> STORY;
            case NO_MAP -> BATTLEFIELD;
            case NO_FACTIONS, FACTION_NO_NAME, DUPLICATE_FACTION_NAME, FACTION_NO_UNITS, UNIT_NO_NAME,
                 UNIT_NOT_FOUND, DUPLICATE_UNIT_ID -> FORCES;
            case OBJECTIVE_NO_NAME, OBJECTIVE_NO_HEX, OBJECTIVES_SHARE_HEX -> VICTORY;
        };
    }
}
