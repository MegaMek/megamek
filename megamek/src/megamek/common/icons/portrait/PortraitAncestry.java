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
 * The mix of features a portrait head was modelled on, as shares that add up to about 1. It decides which heads suit a
 * name, and which hair and eye colors and hairstyles are likely on a head. Any combination can still be picked by hand.
 *
 * @param asian    the share of Asian features, from 0 to 1
 * @param european the share of European features, from 0 to 1
 * @param african  the share of African features, from 0 to 1
 */
public record PortraitAncestry(double asian, double european, double african) {

    /**
     * @param other the ancestry to compare with
     *
     * @return how far apart the two mixes are; 0 means the same
     */
    public double distanceTo(PortraitAncestry other) {
        double asianGap = asian - other.asian;
        double europeanGap = european - other.european;
        double africanGap = african - other.african;
        return Math.sqrt((asianGap * asianGap) + (europeanGap * europeanGap) + (africanGap * africanGap));
    }

    /**
     * Mixes three odds by these shares.
     *
     * @param asianOdds    the odds for a head with only Asian features
     * @param europeanOdds the odds for a head with only European features
     * @param africanOdds  the odds for a head with only African features
     *
     * @return the odds for this mix
     */
    double blend(double asianOdds, double europeanOdds, double africanOdds) {
        return (asian * asianOdds) + (european * europeanOdds) + (african * africanOdds);
    }
}
