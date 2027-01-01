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
package megamek.client.ui.dialogs.minimap;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import jakarta.annotation.Nullable;

/**
 * A picture of part of a map kept between paints, at the screen's own pixel size, and drawn again only when what it
 * shows changes: its key, the zoom, the panel's size or the screen's scale - or a pan past the margin it is painted
 * with round the panel; a smaller pan only moves it. Painted once and then only copied,
 * a full screen of terrain or of range bands costs a fraction of a millisecond a paint instead of several.
 */
public final class ScreenLayerCache {

    private final boolean opaque;
    private @Nullable BufferedImage image;
    private @Nullable List<Object> key;
    private int builds;

    /**
     * @param opaque {@code true} for a picture that covers the whole panel, such as the terrain: kept without alpha,
     *               which copies faster
     */
    public ScreenLayerCache(boolean opaque) {
        this.opaque = opaque;
    }

    /**
     * Draws the kept picture, painting it again first if anything it depends on has changed.
     *
     * @param screen      the panel's graphics, as handed to it to paint, with no pan or zoom applied
     * @param worldToPanel the map's pan and zoom, from map pixels to panel pixels
     * @param width       the panel's width
     * @param height      the panel's height
     * @param content     what the picture shows; the picture is painted again whenever this is not equal to the last
     * @param painter     paints the picture, handed graphics in panel pixels at the screen's scale
     */
    public void draw(Graphics2D screen, AffineTransform worldToPanel, int width, int height, Object content,
          Consumer<Graphics2D> painter) {
        AffineTransform device = screen.getTransform();
        double scaleX = device.getScaleX();
        double scaleY = device.getScaleY();
        double[] matrix = new double[6];
        worldToPanel.getMatrix(matrix);
        // the pan is left out of the key: a picture with a margin round the panel is moved, not painted again, until
        // the pan carries it past its margin
        List<Object> wanted = List.of(content, scaleX, scaleY, matrix[0], matrix[1], matrix[2], matrix[3], width,
              height);
        double shiftX = matrix[4] - builtPanX;
        double shiftY = matrix[5] - builtPanY;
        if ((image == null) || !Objects.equals(wanted, key) || (Math.abs(shiftX) > margin)
              || (Math.abs(shiftY) > margin)) {
            margin = marginFor(width, height);
            int pixelWidth = Math.max(1, (int) Math.ceil((width + (2 * margin)) * scaleX));
            int pixelHeight = Math.max(1, (int) Math.ceil((height + (2 * margin)) * scaleY));
            if ((image == null) || (image.getWidth() != pixelWidth) || (image.getHeight() != pixelHeight)) {
                image = new BufferedImage(pixelWidth, pixelHeight, opaque ? BufferedImage.TYPE_INT_RGB
                      : BufferedImage.TYPE_INT_ARGB_PRE);
            }
            Graphics2D graphics = image.createGraphics();
            try {
                if (!opaque) {
                    graphics.setComposite(AlphaComposite.Clear);
                    graphics.fillRect(0, 0, pixelWidth, pixelHeight);
                    graphics.setComposite(AlphaComposite.SrcOver);
                }
                graphics.scale(scaleX, scaleY);
                // the picture's corner is the margin up and left of the panel's; its clip is all it holds
                graphics.translate(margin, margin);
                graphics.setClip(-margin, -margin, width + (2 * margin), height + (2 * margin));
                painter.accept(graphics);
            } finally {
                graphics.dispose();
            }
            key = wanted;
            builtPanX = matrix[4];
            builtPanY = matrix[5];
            shiftX = 0;
            shiftY = 0;
            builds++;
        }
        Graphics2D copy = (Graphics2D) screen.create();
        try {
            // one picture pixel to one screen pixel: no scaling, so the copy is exact and fast; moved by the pan since
            // it was painted, to a whole screen pixel
            double left = Math.round((shiftX - margin) * scaleX);
            double top = Math.round((shiftY - margin) * scaleY);
            copy.setTransform(AffineTransform.getTranslateInstance(device.getTranslateX() + left,
                  device.getTranslateY() + top));
            copy.drawImage(image, 0, 0, null);
        } finally {
            copy.dispose();
        }
    }

    /** @return the margin round the panel a picture is painted with, in panel pixels */
    public static int marginFor(int width, int height) {
        return Math.max(MIN_MARGIN, Math.min(MAX_MARGIN, Math.max(width, height) / 4));
    }

    private static final int MIN_MARGIN = 160;
    private static final int MAX_MARGIN = 400;
    private int margin;
    private double builtPanX;
    private double builtPanY;

    /** Forgets the kept picture, so the next draw paints it again. */
    public void invalidate() {
        key = null;
    }

    /** @return how many times the picture has been painted, for the tests of when it is painted again */
    public int getBuilds() {
        return builds;
    }
}
