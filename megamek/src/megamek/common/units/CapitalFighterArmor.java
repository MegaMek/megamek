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
package megamek.common.units;

import megamek.logging.MMLogger;

/**
 * The capital-scale armor and Fatal Threshold of a capital fighter (SO:AAR p.26).
 */
public final class CapitalFighterArmor {
    private static final MMLogger LOGGER = MMLogger.create(CapitalFighterArmor.class);

    /** SO:AAR p.26: capital-scale armor is the fighter's armor divided by 10. */
    private static final double STANDARD_POINTS_PER_CAPITAL_POINT = 10.0;

    /** SO:AAR p.26: capital-scale armor has a minimum value of 1. */
    private static final int MINIMUM_CAPITAL_ARMOR = 1;

    /** SO:AAR p.26: the Fatal Threshold is the capital-scale armor divided by 4, rounded up. */
    private static final double CAPITAL_ARMOR_PER_THRESHOLD_POINT = 4.0;

    /** SO:AAR p.26: the Fatal Threshold has a minimum value of 2. */
    private static final int MINIMUM_FATAL_THRESHOLD = 2;

    /** The minimum Fatal Threshold when Aero Sanity keeps a capital fighter's armor at standard scale. */
    private static final int MINIMUM_FATAL_THRESHOLD_AERO_SANITY = 20;

    private CapitalFighterArmor() {}

    /**
     * Converts a fighter's armor to capital-scale armor: divided by 10, rounded to the nearest whole number, with a
     * minimum of 1 (SO:AAR p.26). With Aero Sanity the armor stays at standard scale.
     *
     * @param totalArmor   the armor on all of the fighter's facings, in standard-scale points
     * @param isAeroSanity {@code true} if the Aero Sanity option is on
     *
     * @return the fighter's capital armor, never less than 1
     */
    public static int capitalArmor(int totalArmor, boolean isAeroSanity) {
        int converted = isAeroSanity ? totalArmor : (int) Math.round(totalArmor / STANDARD_POINTS_PER_CAPITAL_POINT);
        return Math.max(MINIMUM_CAPITAL_ARMOR, converted);
    }

    /**
     * Works out a fighter's Fatal Threshold: its capital armor divided by 4, rounded up, with a minimum of 2 (SO:AAR
     * p.26). With Aero Sanity the minimum is 20.
     *
     * @param capitalArmor the fighter's capital armor
     * @param isAeroSanity {@code true} if the Aero Sanity option is on
     *
     * @return the Fatal Threshold
     */
    public static int fatalThreshold(int capitalArmor, boolean isAeroSanity) {
        int minimum = isAeroSanity ? MINIMUM_FATAL_THRESHOLD_AERO_SANITY : MINIMUM_FATAL_THRESHOLD;
        return Math.max(minimum, (int) Math.ceil(capitalArmor / CAPITAL_ARMOR_PER_THRESHOLD_POINT));
    }

    /**
     * Works out a fighter's capital armor and Fatal Threshold again from the armor it has now. Units are built at full
     * armor, and damage from a campaign or the lobby is added afterwards, so this is done as the game starts.
     *
     * @param fighter the fighter; a squadron is skipped, because its armor is the sum of its fighters'
     */
    public static void recalculateAtGameStart(Entity fighter) {
        if (!(fighter instanceof IAero aero) || (fighter instanceof FighterSquadron)) {
            return;
        }
        aero.autoSetCapArmor();
        aero.autoSetFatalThresh();
        LOGGER.debug("[CapitalArmor] {}: armor {} of {}, capital armor {} of {}, fatal threshold {}",
              fighter.getShortName(), fighter.getTotalArmor(), fighter.getTotalOArmor(), aero.getCapArmor(),
              aero.getCap0Armor(), aero.getFatalThresh());
    }
}
