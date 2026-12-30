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
 * The shape of a teenage face, told as the way from it to the grown face of the same person. The grown head is bent into
 * this shape instead of being replaced, so everything on the face, from a scar to a pair of glasses, bends along, and
 * the face changes smoothly over the years.
 *
 * <p>The way is stored as a small picture with one pixel for every {@value #GRID_STEP} pixels of the head. Its red is the
 * distance to the right and its green the distance down, where {@value #NO_SHIFT} stands for none.</p>
 */
final class PortraitYouth {
    private static final int GRID_STEP = 8;
    private static final int NO_SHIFT = 128;
    /** This much color stands for one pixel. */
    private static final float COLOR_PER_PIXEL = 6;
    private static final float MAXIMUM_COLOR = 255;

    private final PortraitLayer grid;
    private final float share;

    /**
     * @param grid  the stored picture
     * @param share how much of the way back to the teenage face to go, from 0 for none of it to 1 for all of it
     */
    PortraitYouth(PortraitLayer grid, float share) {
        this.grid = grid;
        this.share = share;
    }

    /** @return how far to the right the grown head has what the young head has at this point, in pixels */
    double shiftX(double x, double y) {
        return shift(grid.channels[0], x, y);
    }

    /** @return how far down the grown head has what the young head has at this point, in pixels */
    double shiftY(double x, double y) {
        return shift(grid.channels[1], x, y);
    }

    private double shift(float[] colors, double x, double y) {
        double column = Math.clamp(x / GRID_STEP, 0, grid.width - 1.0);
        double row = Math.clamp(y / GRID_STEP, 0, grid.height - 1.0);
        int left = Math.min((int) column, grid.width - 2);
        int top = Math.min((int) row, grid.height - 2);
        double rightShare = column - left;
        double bottomShare = row - top;
        int index = (top * grid.width) + left;
        double upper = (colors[index] * (1 - rightShare)) + (colors[index + 1] * rightShare);
        double lower = (colors[index + grid.width] * (1 - rightShare)) + (colors[index + grid.width + 1] * rightShare);
        double color = ((upper * (1 - bottomShare)) + (lower * bottomShare)) * MAXIMUM_COLOR;
        return share * (color - NO_SHIFT) / COLOR_PER_PIXEL;
    }
}
