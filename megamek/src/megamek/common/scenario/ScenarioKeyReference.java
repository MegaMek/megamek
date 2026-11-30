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

import megamek.common.scenario.ScenarioKeys.Key;
import megamek.common.scenario.ScenarioKeys.Section;
import megamek.common.scenario.ScenarioKeys.Writer;

/**
 * Writes the key reference of the V2 scenario format from {@link ScenarioKeys}, so the documentation lists exactly
 * the keys the loader knows. The result is kept in {@code docs/Customization/Scenarios/ScenarioV2 Keys.md};
 * {@code ScenarioKeysTest} fails when that file and this class disagree, and says how to write it again.
 */
public final class ScenarioKeyReference {

    private ScenarioKeyReference() {}

    /** @return the whole key reference as Markdown */
    public static String toMarkdown() {
        StringBuilder text = new StringBuilder();
        text.append("# MegaMek scenario files (V2): every key\n\n");
        text.append("This page is written from the loader's own list of keys (`ScenarioKeys`). ");
        text.append("Do not edit it by hand.\n\n");
        text.append("A key not on this page is ignored by MegaMek. ");
        text.append("The log and the Scenario Editor name such keys.\n\n");
        text.append("Upper and lower case matter. ");
        text.append("\"Written by\" says which MegaMek tool sets the key; ");
        text.append("a dash means only a text editor can.\n");
        for (Section section : Section.values()) {
            text.append("\n## Keys of ").append(section.place()).append("\n\n");
            text.append("| Key | What it does | Written by |\n|---|---|---|\n");
            for (Key key : ScenarioKeys.in(section)) {
                text.append("| `").append(key.name()).append("` | ").append(key.meaning()).append(" | ")
                      .append(writers(key)).append(" |\n");
            }
        }
        text.append("\n## Blocks this page does not list key by key\n\n");
        text.append("These have their own small language, described in `ScenarioV2 HowTo.mms`: ");
        text.append("messages, triggers, victory conditions, events, hex areas, board post-processing and ");
        text.append("embedded boards. ");
        text.append("Critical hits, ammo, bombs and pilot abilities are lists keyed by location or by name.\n");
        return text.toString();
    }

    private static String writers(Key key) {
        boolean byEditor = key.writtenBy().contains(Writer.EDITOR);
        boolean byLobby = key.writtenBy().contains(Writer.LOBBY_SAVE);
        if (byEditor && byLobby) {
            return "Scenario Editor, lobby save";
        }
        if (byEditor) {
            return "Scenario Editor";
        }
        return byLobby ? "Lobby save" : "-";
    }
}
