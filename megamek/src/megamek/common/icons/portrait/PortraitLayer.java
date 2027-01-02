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

import java.awt.image.BufferedImage;

/**
 * One picture while a portrait is being stacked: red, green, blue and coverage per pixel, from 0 to 1. The colors are
 * already multiplied by the coverage, so that layers can be moved, scaled and stacked without dark edges.
 */
final class PortraitLayer {
    static final int COLORS = 3;
    static final int ALPHA = 3;

    final int width;
    final int height;
    final float[][] channels;

    PortraitLayer(int width, int height) {
        this.width = width;
        this.height = height;
        channels = new float[COLORS + 1][width * height];
    }

    static PortraitLayer of(BufferedImage image) {
        PortraitLayer layer = new PortraitLayer(image.getWidth(), image.getHeight());
        int[] pixels = image.getRGB(0, 0, layer.width, layer.height, null, 0, layer.width);
        for (int index = 0; index < pixels.length; index++) {
            int pixel = pixels[index];
            float alpha = (pixel >>> 24) / 255f;
            layer.channels[ALPHA][index] = alpha;
            layer.channels[0][index] = (((pixel >> 16) & 0xFF) / 255f) * alpha;
            layer.channels[1][index] = (((pixel >> 8) & 0xFF) / 255f) * alpha;
            layer.channels[2][index] = ((pixel & 0xFF) / 255f) * alpha;
        }
        return layer;
    }

    float[] alpha() {
        return channels[ALPHA];
    }

    BufferedImage toOpaqueImage() {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = new int[width * height];
        for (int index = 0; index < pixels.length; index++) {
            int pixel = 0;
            for (int color = 0; color < COLORS; color++) {
                pixel = (pixel << 8) | Math.round(255 * Math.clamp(channels[color][index], 0f, 1f));
            }
            pixels[index] = pixel;
        }
        image.setRGB(0, 0, width, height, pixels, 0, width);
        return image;
    }
}
