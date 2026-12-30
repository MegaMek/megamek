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

import java.util.function.Function;

import jakarta.annotation.Nullable;

/**
 * Colors hair that is turning grey. Hair does not fade: each strand keeps its color until it turns, so a head of hair is
 * salt and pepper for years. A strand that is grey stays grey, because the order in which they turn never changes.
 */
final class PortraitGreying {
    /** Where on the head the hair grows. The sides of the head turn grey before the top does. */
    enum Place { HEAD, FACE }

    /** How far a strand is followed to either side, in pixels. */
    private static final int STRAND_REACH = 7;
    private static final int DIRECTION_BLUR = 3;
    /** How soon a strand goes from its own color to grey. Smaller numbers give a harder contrast between strands. */
    private static final float STRAND_SOFTNESS = 1.1f;
    /** How much the strands differ from each other: 0 is an even fade, 1 is black and white. */
    private static final float STRAND_CONTRAST = .7f;
    /** Strands are finer than a pixel, so what a pixel shows is a mix of neighbors. */
    private static final double STRAND_BLUR = .55;
    /** How much of the difference between strands is left after that blur. */
    private static final double LEFT_AFTER_BLUR = .9;
    /** How far the top of the head is behind the sides. */
    private static final float TOP_IS_BEHIND = .35f;
    private static final int TOP_OF_HEAD_ROW = 55;
    private static final int TEMPLE_ROW = 115;
    private static final int SHADES = 32;

    private PortraitGreying() {}

    /**
     * Colors a grey picture of hair.
     *
     * @param hair      the picture, which is changed
     * @param place     where the hair grows
     * @param greyShare how much of the hair is grey, from 0 to 1
     * @param tints     gives the color of a strand that is this grey, from 0 to 1
     */
    static void color(PortraitLayer hair, Place place, float greyShare, Function<Float, float[]> tints) {
        float[][] shades = new float[SHADES + 1][];
        for (int shade = 0; shade <= SHADES; shade++) {
            shades[shade] = tints.apply((float) shade / SHADES);
        }
        float[] turns = ((greyShare > 0) && (greyShare < 1)) ? findOrder(hair) : null;
        float[] alpha = hair.alpha();
        for (int index = 0; index < alpha.length; index++) {
            if (alpha[index] >= PortraitComposer.VISIBLE) {
                float strandShare = shareOfStrand(turns, index, index / hair.width, place, greyShare);
                PortraitComposer.tintPixel(hair, index, shades[Math.round(strandShare * SHADES)]);
            }
        }
    }

    private static float shareOfStrand(@Nullable float[] turns, int index, int row, Place place, float greyShare) {
        if (turns == null) {
            return greyShare;
        }
        float local = greyShare;
        if (place == Place.HEAD) {
            float height = Math.clamp((float) (TEMPLE_ROW - row) / (TEMPLE_ROW - TOP_OF_HEAD_ROW), 0f, 1f);
            local = Math.clamp((greyShare * (1 + TOP_IS_BEHIND)) - (TOP_IS_BEHIND * height), 0f, 1f);
        }
        float strand = Math.clamp(((local * (1 + STRAND_SOFTNESS)) - turns[index]) / STRAND_SOFTNESS, 0f, 1f);
        return local + ((strand - local) * STRAND_CONTRAST);
    }

    /** @return when the strand at each pixel turns grey, evenly spread from 0 for the first to 1 for the last */
    private static float[] findOrder(PortraitLayer hair) {
        int width = hair.width;
        int height = hair.height;
        float[] alpha = hair.alpha();
        float[][] direction = findDirections(hair);
        float[] order = new float[alpha.length];
        for (int index = 0; index < order.length; index++) {
            if (alpha[index] < PortraitComposer.VISIBLE) {
                continue;
            }
            int x = index % width;
            int y = index / width;
            float sum = strandNoise(x, y);
            float count = 1;
            for (int side = -1; side <= 1; side += 2) {
                float currentX = x;
                float currentY = y;
                float stepX = direction[0][index] * side;
                float stepY = direction[1][index] * side;
                for (int step = 0; step < STRAND_REACH; step++) {
                    currentX += stepX;
                    currentY += stepY;
                    int column = Math.round(currentX);
                    int row = Math.round(currentY);
                    if ((column < 0) || (row < 0) || (column >= width) || (row >= height)) {
                        break;
                    }
                    int next = (row * width) + column;
                    sum += strandNoise(column, row);
                    count++;
                    // a direction has no front, so take the one that goes on instead of turning back
                    float sign = ((direction[0][next] * stepX) + (direction[1][next] * stepY)) < 0 ? -1 : 1;
                    stepX = direction[0][next] * sign;
                    stepY = direction[1][next] * sign;
                }
            }
            order[index] = (float) (sum / Math.sqrt(count));
        }
        order = PortraitComposer.blur(order, STRAND_BLUR);
        for (int index = 0; index < order.length; index++) {
            // the sum of many random numbers bunches up around the middle; this spreads it evenly again
            order[index] = (float) (1 / (1 + Math.exp(-1.7 * order[index] / LEFT_AFTER_BLUR)));
        }
        return order;
    }

    /** @return the direction the hair runs in at each pixel, as steps to the right and down */
    private static float[][] findDirections(PortraitLayer hair) {
        int width = hair.width;
        int height = hair.height;
        float[] light = hair.channels[0];
        float[] acrossX = new float[light.length];
        float[] acrossY = new float[light.length];
        float[] both = new float[light.length];
        for (int y = 1; y < (height - 1); y++) {
            for (int x = 1; x < (width - 1); x++) {
                int index = (y * width) + x;
                if (hair.alpha()[index] < .9f) {
                    continue;
                }
                float changeX = light[index + 1] - light[index - 1];
                float changeY = light[index + width] - light[index - width];
                acrossX[index] = changeX * changeX;
                acrossY[index] = changeY * changeY;
                both[index] = changeX * changeY;
            }
        }
        acrossX = PortraitComposer.blur(acrossX, DIRECTION_BLUR);
        acrossY = PortraitComposer.blur(acrossY, DIRECTION_BLUR);
        both = PortraitComposer.blur(both, DIRECTION_BLUR);
        float[][] direction = new float[2][light.length];
        for (int index = 0; index < light.length; index++) {
            // brightness changes most across the strands
            double across = .5 * Math.atan2(2 * both[index], acrossX[index] - acrossY[index]);
            direction[0][index] = (float) -Math.sin(across);
            direction[1][index] = (float) Math.cos(across);
        }
        return direction;
    }

    /** @return a random number for this pixel, always the same one, with an average of 0 and a deviation of 1 */
    private static float strandNoise(int x, int y) {
        int hash = (x * 0x1F1F1F1F) ^ (y * 0x5F356495);
        hash = (hash ^ (hash >>> 15)) * 0x2C1B3C6D;
        hash = (hash ^ (hash >>> 12)) * 0x297A2D39;
        hash ^= hash >>> 15;
        return (((hash & 0xFFFF) / 65535f) - .5f) * 3.4641f;
    }
}
