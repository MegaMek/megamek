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
package megamek.common.scenario;

import jakarta.annotation.Nullable;

/**
 * What the scenario chooser shows for one scenario: its title and description, and the file to start when it is
 * chosen. A scenario on this computer carries its full path; a scenario on a server carries its path below the
 * server's scenarios folder, such as {@code Kell Hounds/LoweringTheBoom/LoweringTheBoom.mms}.
 *
 * @param fileName    the scenario file: a full path on this computer, or a path below the server's scenarios folder
 * @param name        the scenario's title
 * @param description the scenario's description (Markdown), or an empty text when it has none
 */
public record ScenarioSummary(String fileName, String name, String description) {

    /**
     * @return the title and description of a loaded scenario, for its file
     */
    public static ScenarioSummary of(String fileName, Scenario scenario) {
        return new ScenarioSummary(fileName, textOrEmpty(scenario.getName()), textOrEmpty(scenario.getDescription()));
    }

    private static String textOrEmpty(@Nullable String text) {
        return (text == null) ? "" : text;
    }
}
