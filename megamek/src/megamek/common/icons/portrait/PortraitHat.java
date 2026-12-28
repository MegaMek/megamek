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

/**
 * The hats a portrait can have. They sit the way uniform rules of today's armed forces ask for: level, just above the
 * eyebrows, with no hair on the forehead below them. The constant names are part of saved portrait codes and must not
 * be renamed.
 */
public enum PortraitHat {
    NONE,
    BLACK_BERET,
    MAROON_BERET,
    GREEN_BERET,
    MOUNTAIN_BERET,
    WHITE_CAP,
    BLUE_CAP,
    GREEN_CAP,
    KEPI,
    SIDE_CAP;

    /**
     * @return the name of the pictures and of the table row for this hat
     */
    String part() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
