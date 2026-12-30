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
package megamek.common;

import jakarta.annotation.Nullable;

/**
 * Keeps player, crew, force and unit names plain text. The user interface and the game reports treat many strings as
 * HTML, so a name must not be able to carry tags.
 */
public final class PlainNames {

    private PlainNames() {
    }

    /**
     * Replaces the angle brackets in a name with round ones, so that it can never form an HTML tag. All other
     * characters are kept, including apostrophes, ampersands and letters of any language.
     *
     * @param name the name as typed or received, or {@code null} for no name
     *
     * @return the name without angle brackets, or {@code null} if the given name was {@code null}
     */
    public static @Nullable String clean(@Nullable String name) {
        return (name == null) ? null : name.replace('<', '(').replace('>', ')');
    }
}
