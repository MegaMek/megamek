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
package megamek.common.icons.portrait;

import java.util.Locale;

/** An age group: the rough age a portrait head was made to look, or the group a person's age falls in. */
public enum PortraitAge {
    YOUNG,
    MIDDLE,
    OLD;

    private static final int MIDDLE_AGE_STARTS = 40;
    private static final int OLD_AGE_STARTS = 60;

    /**
     * @param years a person's age in years
     *
     * @return the age group that person is in
     */
    public static PortraitAge fromYears(int years) {
        if (years >= OLD_AGE_STARTS) {
            return OLD;
        }
        return (years >= MIDDLE_AGE_STARTS) ? MIDDLE : YOUNG;
    }

    static PortraitAge parse(String text) {
        return valueOf(text.trim().toUpperCase(Locale.ROOT));
    }
}
