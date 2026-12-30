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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Hair that turns grey one strand at a time. */
class PortraitGreyingTest {
    private static final int WIDTH = 256;
    private static final int HEIGHT = 320;
    private static final PortraitHairColor BLACK = PortraitHairColor.BLACK;

    /** @return hair everywhere, with strands that run from top to bottom */
    private static PortraitLayer createHair() {
        PortraitLayer hair = new PortraitLayer(WIDTH, HEIGHT);
        for (int index = 0; index < (WIDTH * HEIGHT); index++) {
            float light = .4f + (.1f * (float) Math.sin(index % WIDTH));
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                hair.channels[color][index] = light;
            }
            hair.alpha()[index] = 1;
        }
        return hair;
    }

    private static float[] colorHair(PortraitGreying.Place place, float greyShare) {
        PortraitLayer hair = createHair();
        PortraitGreying.color(hair, place, greyShare, BLACK::hairTint);
        return hair.channels[0];
    }

    private static float averageOfRow(float[] light, int row) {
        float sum = 0;
        for (int x = 0; x < WIDTH; x++) {
            sum += light[(row * WIDTH) + x];
        }
        return sum / WIDTH;
    }

    @Test
    void someStrandsAreGreyWhileOthersKeepTheirColor() {
        float[] own = colorHair(PortraitGreying.Place.FACE, 0);
        float[] grey = colorHair(PortraitGreying.Place.FACE, 1);
        float[] half = colorHair(PortraitGreying.Place.FACE, .5f);
        int mostlyOwn = 0;
        int mostlyGrey = 0;
        for (int index = 0; index < half.length; index++) {
            float share = (half[index] - own[index]) / (grey[index] - own[index]);
            if (share < .35f) {
                mostlyOwn++;
            } else if (share > .65f) {
                mostlyGrey++;
            }
        }
        assertTrue(mostlyOwn > (half.length / 10), "own color: " + mostlyOwn);
        assertTrue(mostlyGrey > (half.length / 10), "grey: " + mostlyGrey);
    }

    @Test
    void aStrandNeverGoesBackToItsOwnColor() {
        float[] before = colorHair(PortraitGreying.Place.HEAD, 0);
        for (int step = 1; step <= 10; step++) {
            float[] after = colorHair(PortraitGreying.Place.HEAD, step / 10f);
            for (int index = 0; index < after.length; index++) {
                assertTrue(after[index] >= (before[index] - .0001f), "step " + step + ", pixel " + index);
            }
            before = after;
        }
    }

    @Test
    void theSidesOfTheHeadTurnGreyBeforeTheTop() {
        float[] own = colorHair(PortraitGreying.Place.HEAD, 0);
        float[] early = colorHair(PortraitGreying.Place.HEAD, .2f);
        float top = averageOfRow(early, 50) - averageOfRow(own, 50);
        float sides = averageOfRow(early, 140) - averageOfRow(own, 140);
        assertEquals(0, top, .001f);
        assertTrue(sides > .01f, "sides: " + sides);
    }
}
