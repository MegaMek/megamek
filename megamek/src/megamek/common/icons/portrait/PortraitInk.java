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

/**
 * The colors a tattoo can have. The constant names are part of saved portrait codes and must not be renamed.
 */
public enum PortraitInk {
    BLACK(0.24f, 0.28f, 0.35f),
    BLUE(0.22f, 0.38f, 0.62f),
    RED(0.62f, 0.20f, 0.18f),
    GREEN(0.24f, 0.46f, 0.36f);

    private final float[] tint;

    PortraitInk(float red, float green, float blue) {
        tint = new float[] { red, green, blue };
    }

    /**
     * @return how much of the skin's red, green and blue still shows under fresh ink, from 0 to 1
     */
    float[] tint() {
        return tint.clone();
    }
}
