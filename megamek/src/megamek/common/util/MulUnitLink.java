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

package megamek.common.util;

import java.util.Locale;

import jakarta.annotation.Nullable;
import megamek.MMConstants;

public final class MulUnitLink {
    private MulUnitLink() {}

    /**
     * Returns the Master Unit List page for a unit, built from its name the way MegaMek writes it:
     * {@code Chassis (Clan name) Model}.
     *
     * @param fullChassis  the unit's fullChassisName with Chassis name and if available Clan name in Brackets, e.g.
     * {@code Mad Cat (Timber Wolf)} or {@code
     * Atlas}
     * @param model    the unit's model, e.g. {@code Prime}, or {@code null} or blank if it has none
     *
     * @return the full address of the unit's page
     */
    public static String unitUrl(String fullChassis, @Nullable String model) {
        StringBuilder name = new StringBuilder(fullChassis);
        if ((model != null) && !model.isBlank()) {
            name.append(' ').append(model);
        }
        return MMConstants.MUL_UNIT_URL_PREFIX + slug(name.toString());
    }
        /**
     * Turns a unit name into the form the Master Unit List uses in its addresses: lower case, apostrophes removed, and
     * every run of characters that are not letters or digits replaced by one hyphen, with none at either end.
     *
     * @param name the unit's full name
     *
     * @return the name as it appears in the unit's address
     */
    static String slug(String name) {
        String lowerCase = name.toLowerCase(Locale.ROOT);
        lowerCase = lowerCase.replace("'", "");
        lowerCase = lowerCase.replace("/","");
        lowerCase = lowerCase.replace("ö","o");
        lowerCase = lowerCase.replace("ä","a");
        lowerCase = lowerCase.replace("ü","u");
        lowerCase = lowerCase.replace("ó","o");
        lowerCase = lowerCase.replace("ë","e");
        lowerCase = lowerCase.replace("no.","no");
        String hyphenated = lowerCase.replaceAll("[^a-z0-9]+", "-");
        return hyphenated.replaceAll("^-+|-+$", "");
    }
}
