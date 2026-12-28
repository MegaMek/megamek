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

import jakarta.annotation.Nullable;
import megamek.common.icons.portrait.PortraitPartCatalog.Head;

/**
 * How far along a person's face and hair are at a given age. Both change a little every year. The same person always
 * ages the same way, on every computer, because nothing here is random.
 */
final class PortraitAging {
    /** Up to this age a young head looks the way it was made. */
    private static final int YOUNG_HEAD_CHANGES_FROM = 35;
    /** Up to this age a middle-aged head looks the way it was made. */
    private static final int MIDDLE_HEAD_CHANGES_FROM = 50;
    /** From this age on a face has reached its older version. */
    private static final int FACE_IS_OLD_AT = 70;

    /** The first hairs turn grey somewhere in these years; when exactly differs from person to person. */
    private static final int EARLIEST_GREY = 35;
    private static final int LATEST_GREY = 62;
    private static final int YEARS_TO_TURN_GREY = 22;

    private PortraitAging() {}

    /**
     * @param head  the head
     * @param years the person's age in years, or {@code null} to leave the head as it was made
     *
     * @return how much of the head's older version shows, from 0 for none of it to 1 for nothing else
     */
    static float olderShare(Head head, @Nullable Integer years) {
        if (years == null) {
            return 0;
        }
        int start = (head.age() == PortraitAge.YOUNG) ? YOUNG_HEAD_CHANGES_FROM : MIDDLE_HEAD_CHANGES_FROM;
        return shareOf(years - start, FACE_IS_OLD_AT - start);
    }

    /**
     * @param recipe the person
     *
     * @return how grey their hair has become, from 0 for their own color to 1 for all grey
     */
    static float greyShare(PortraitRecipe recipe) {
        if (recipe.age() == null) {
            return 0;
        }
        // built from the traits that a haircut, a shave or a new uniform do not change
        String person = recipe.head() + recipe.eyeColor().name() + recipe.hairColor().name();
        int start = EARLIEST_GREY + Math.floorMod(person.hashCode(), (LATEST_GREY - EARLIEST_GREY) + 1);
        return shareOf(recipe.age() - start, YEARS_TO_TURN_GREY);
    }

    private static float shareOf(int yearsPassed, int yearsNeeded) {
        return Math.clamp((float) yearsPassed / yearsNeeded, 0f, 1f);
    }
}
