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

import java.util.Random;

import jakarta.annotation.Nullable;
import megamek.common.icons.portrait.PortraitPartCatalog.Head;

/**
 * How far along a person's face and hair are at a given age. Both change a little every year. The same person always
 * ages the same way, on every computer, because nothing here is random.
 */
final class PortraitAging {
    /** Up to this age a face looks as young as it gets. */
    private static final int FACE_IS_TEENAGE_UNTIL = 16;
    /** From this age on nothing of the teenage face is left. */
    private static final int FACE_IS_GROWN_UP_AT = 22;
    /** Up to this age a young head looks the way it was made. */
    private static final int YOUNG_HEAD_CHANGES_FROM = 35;
    /** Up to this age a middle-aged head looks the way it was made. */
    private static final int MIDDLE_HEAD_CHANGES_FROM = 50;
    /** From this age on a face has reached its older version. */
    private static final int FACE_IS_OLD_AT = 70;

    /** The average age of the first grey hair for each ancestry, from studies of real people. */
    private static final double FIRST_GREY_ASIAN = 38;
    private static final double FIRST_GREY_EUROPEAN = 34;
    private static final double FIRST_GREY_AFRICAN = 44;
    /** Two people in three find their first grey hair within this many years of the average. */
    private static final double FIRST_GREY_SPREAD = 9.6;
    private static final double EARLIEST_GREY = 20;
    private static final double LATEST_GREY = 65;
    /** From the first grey hair to the last dark one. */
    private static final double YEARS_TO_TURN_GREY = 42;
    private static final double YEARS_TO_TURN_GREY_SPREAD = 7;
    private static final double FASTEST_YEARS_TO_TURN_GREY = 25;
    private static final double SLOWEST_YEARS_TO_TURN_GREY = 60;
    /** Similar people need seeds that are far apart, or their random numbers are alike. */
    private static final long SEED_SPREAD = 0x9E3779B97F4A7C15L;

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
     * @param years the person's age in years, or {@code null} to leave the head as it was made
     *
     * @return how much of the way the face goes back to its teenage shape, from 0 for grown up to 1 for age 16
     */
    static float teenageShare(@Nullable Integer years) {
        return (years == null) ? 0 : shareOf(FACE_IS_GROWN_UP_AT - years, FACE_IS_GROWN_UP_AT - FACE_IS_TEENAGE_UNTIL);
    }

    /**
     * Most people turn grey around the average age for their ancestry, a few much sooner or later. The dice are always the
     * same for a person, so they look the same on every computer.
     *
     * @param head   the person's head
     * @param recipe the person
     *
     * @return how grey their hair has become, from 0 for their own color to 1 for all grey
     */
    static float greyShare(Head head, PortraitRecipe recipe) {
        if (recipe.age() == null) {
            return 0;
        }
        // built from the traits that a haircut, a shave or a new uniform do not change
        String person = recipe.head() + recipe.eyeColor().name() + recipe.hairColor().name();
        Random dice = new Random(person.hashCode() * SEED_SPREAD);
        double average = head.ancestry().blend(FIRST_GREY_ASIAN, FIRST_GREY_EUROPEAN, FIRST_GREY_AFRICAN);
        double start = Math.clamp(average + (FIRST_GREY_SPREAD * dice.nextGaussian()), EARLIEST_GREY, LATEST_GREY);
        double years = Math.clamp(YEARS_TO_TURN_GREY + (YEARS_TO_TURN_GREY_SPREAD * dice.nextGaussian()),
              FASTEST_YEARS_TO_TURN_GREY, SLOWEST_YEARS_TO_TURN_GREY);
        return shareOf(recipe.age() - start, years);
    }

    private static float shareOf(double yearsPassed, double yearsNeeded) {
        return (float) Math.clamp(yearsPassed / yearsNeeded, 0.0, 1.0);
    }
}
