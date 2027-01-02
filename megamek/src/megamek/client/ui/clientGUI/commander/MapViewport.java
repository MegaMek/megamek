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

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

/**
 * The Commander map's camera: where the map sits in the panel and how far it is zoomed. The map is drawn in its own
 * "world" pixels, the same at every zoom; this turns them into panel pixels and back, so painting and mouse picking
 * always agree on where a hex is.
 *
 * <p>Pure arithmetic with no Swing state, so it is tested without a window.</p>
 */
public final class MapViewport {

    /** The furthest out the map zooms. */
    public static final double MIN_SCALE = 0.3;
    /** The furthest in the map zooms. */
    public static final double MAX_SCALE = 5.0;
    /** How much one wheel notch zooms. */
    public static final double ZOOM_STEP = 1.15;

    private double offsetX;
    private double offsetY;
    private double scale = 1.0;

    /**
     * @param offsetX where the map's left edge starts in the panel, in panel pixels
     * @param offsetY where the map's top edge starts in the panel, in panel pixels
     */
    public MapViewport(double offsetX, double offsetY) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    /**
     * @return the zoom: 1 is the map's own size, 2 twice as big
     */
    public double getScale() {
        return scale;
    }

    public double getOffsetX() {
        return offsetX;
    }

    public double getOffsetY() {
        return offsetY;
    }

    /**
     * @param screenX a point of the panel
     * @param screenY a point of the panel
     *
     * @return the map point under it
     */
    public Point2D.Double toWorld(double screenX, double screenY) {
        return new Point2D.Double((screenX - offsetX) / scale, (screenY - offsetY) / scale);
    }

    /**
     * @param worldX a map point
     * @param worldY a map point
     *
     * @return where it is drawn in the panel
     */
    public Point2D.Double toScreen(double worldX, double worldY) {
        return new Point2D.Double((worldX * scale) + offsetX, (worldY * scale) + offsetY);
    }

    /**
     * Moves the map by a number of panel pixels, as a drag or an arrow key does.
     */
    public void pan(double deltaX, double deltaY) {
        offsetX += deltaX;
        offsetY += deltaY;
    }

    /**
     * Zooms by wheel notches, keeping the map point under the cursor where it is.
     *
     * @param screenX the cursor
     * @param screenY the cursor
     * @param notches positive to zoom in, negative to zoom out; fractions work for trackpads
     *
     * @return {@code true} if the zoom changed, {@code false} when it was already at its limit
     */
    public boolean zoomAt(double screenX, double screenY, double notches) {
        double newScale = clamp(scale * Math.pow(ZOOM_STEP, notches));
        if (newScale == scale) {
            return false;
        }
        Point2D.Double anchor = toWorld(screenX, screenY);
        scale = newScale;
        offsetX = screenX - (anchor.x * scale);
        offsetY = screenY - (anchor.y * scale);
        return true;
    }

    /**
     * Sets the zoom directly, keeping the map point at the given panel point where it is.
     */
    public void setScale(double newScale, double screenX, double screenY) {
        Point2D.Double anchor = toWorld(screenX, screenY);
        scale = clamp(newScale);
        offsetX = screenX - (anchor.x * scale);
        offsetY = screenY - (anchor.y * scale);
    }

    /**
     * Moves the map so a map point is in the middle of the panel.
     *
     * @param worldX the map point
     * @param worldY the map point
     * @param width  the panel's width
     * @param height the panel's height
     */
    public void centerOn(double worldX, double worldY, int width, int height) {
        offsetX = (width / 2.0) - (worldX * scale);
        offsetY = (height / 2.0) - (worldY * scale);
    }

    /**
     * @return the transform that draws map points at their panel position
     */
    public AffineTransform toScreenTransform() {
        AffineTransform transform = AffineTransform.getTranslateInstance(offsetX, offsetY);
        transform.scale(scale, scale);
        return transform;
    }

    private static double clamp(double value) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, value));
    }
}
