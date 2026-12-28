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
 * The tattoos a portrait can have. Left and right are as seen in the picture. The constant names are part of saved
 * portrait codes and must not be renamed.
 */
public enum PortraitTattoo {
    NONE,
    CHEVRONS_LEFT,
    CHEVRONS_RIGHT,
    BARS_LEFT,
    BARS_RIGHT,
    CIRCUIT_LEFT,
    CIRCUIT_RIGHT,
    HEXES_LEFT,
    HEXES_RIGHT,
    EYELINE_LEFT,
    EYELINE_RIGHT,
    PLANET_LEFT,
    PLANET_RIGHT,
    REACTOR_LEFT,
    REACTOR_RIGHT,
    WING_LEFT,
    WING_RIGHT,
    SWIRL_LEFT,
    SWIRL_RIGHT;

    /**
     * @return the name of the picture and of the table row for this tattoo
     */
    String part() {
        return "tattoo-" + name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
