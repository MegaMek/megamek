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
package megamek.common.loaders;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import jakarta.annotation.Nullable;

/**
 * Reads the unit rename list ({@code name_changes.txt}) and finds the current name of a renamed unit.
 *
 * <p>Each line of the list is {@code old name|new name}. A unit renamed more than once leaves a chain: its first name
 * points at its second name, and another line points the second name at the current one. The current name is found
 * by following that chain, whatever order the lines are in.</p>
 */
public final class UnitNameChanges {

    private static final String COMMENT_MARK = "#";
    private static final char SEPARATOR = '|';

    private UnitNameChanges() {}

    /**
     * @param lines the lines of the rename list; comment lines and lines without a separator are skipped
     *
     * @return the renames, old name to new name, in file order; when an old name is listed twice the first line wins
     */
    public static Map<String, String> parse(List<String> lines) {
        Map<String, String> renames = new LinkedHashMap<>();
        for (String line : lines) {
            if (line.startsWith(COMMENT_MARK)) {
                continue;
            }
            int separatorIndex = line.indexOf(SEPARATOR);
            if (separatorIndex > 0) {
                renames.putIfAbsent(line.substring(0, separatorIndex), line.substring(separatorIndex + 1));
            }
        }
        return renames;
    }

    /**
     * Follows the renames from an old name until it reaches a name that is in use.
     *
     * @param renames     the rename list, old name to new name
     * @param oldName     the name to start from
     * @param isKnownName tells whether a name belongs to a unit
     *
     * @return the name the unit goes by now, or {@code null} when the old name is not in the list, its chain ends at
     *       a name no unit has, or the chain loops
     */
    @Nullable
    public static String resolve(Map<String, String> renames, String oldName, Predicate<String> isKnownName) {
        Set<String> visitedNames = new HashSet<>();
        visitedNames.add(oldName);
        String currentName = renames.get(oldName);
        while (currentName != null) {
            if (isKnownName.test(currentName)) {
                return currentName;
            }
            if (!visitedNames.add(currentName)) {
                return null;
            }
            currentName = renames.get(currentName);
        }
        return null;
    }
}
