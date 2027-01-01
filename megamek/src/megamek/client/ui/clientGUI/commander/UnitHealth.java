/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import megamek.common.units.Entity;

/**
 * How whole a unit still is, for the health bar under each of the player's units on the Commander map: its armor and
 * internal structure left, over what it started with.
 */
public final class UnitHealth {

    /** Above this share left, the bar is green. */
    static final double HEALTHY = 2.0 / 3.0;
    /** Above this share left, the bar is yellow; at or below it, red. */
    static final double WOUNDED = 1.0 / 3.0;

    /** The bar's colour band. */
    public enum Band { HEALTHY, WOUNDED, CRITICAL }

    private UnitHealth() {}

    /**
     * @param unit a unit
     *
     * @return the share of its armor and internal structure it has left, from 0 to 1; 0 if destroyed
     */
    public static double fraction(Entity unit) {
        if (unit.isDestroyed() || unit.isDoomed()) {
            return 0;
        }
        int start = Math.max(0, unit.getTotalOArmor()) + Math.max(0, unit.getTotalOInternal());
        if (start <= 0) {
            return 1;
        }
        int left = Math.max(0, unit.getTotalArmor()) + Math.max(0, unit.getTotalInternal());
        return Math.max(0, Math.min(1, (double) left / start));
    }

    /**
     * @param fraction a share left, as from {@link #fraction}
     *
     * @return the bar's colour band for it
     */
    public static Band band(double fraction) {
        if (fraction > HEALTHY) {
            return Band.HEALTHY;
        }
        return (fraction > WOUNDED) ? Band.WOUNDED : Band.CRITICAL;
    }
}
