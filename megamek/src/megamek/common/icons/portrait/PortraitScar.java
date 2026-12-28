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
 * The scars and healed burns a portrait can have. Left and right are as seen in the picture. The constant names are
 * part of saved portrait codes and must not be renamed.
 */
public enum PortraitScar {
    NONE,
    BROW_LEFT,
    BROW_RIGHT,
    CHEEK_LEFT,
    CHEEK_RIGHT,
    LIP_LEFT,
    LIP_RIGHT,
    JAW_LEFT,
    JAW_RIGHT,
    FOREHEAD_LEFT,
    FOREHEAD_RIGHT,
    NOSE,
    CLAWS_LEFT,
    CLAWS_RIGHT,
    BURN_CHEEK_LEFT,
    BURN_CHEEK_RIGHT,
    BURN_BROW_LEFT,
    BURN_BROW_RIGHT,
    BURN_SIDE_LEFT,
    BURN_SIDE_RIGHT;

    private static final String BURN = "BURN_";

    /**
     * @return the name of the picture and of the table row for this scar
     */
    String part() {
        String part = name().toLowerCase(Locale.ROOT).replace('_', '-');
        return name().startsWith(BURN) ? part : ("scar-" + part);
    }
}
