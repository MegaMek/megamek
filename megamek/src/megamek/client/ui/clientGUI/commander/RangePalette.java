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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/**
 * The colours of the weapon range bands on the Commander map, chosen to be told apart by players with the common
 * colour-vision deficiencies (Okabe and Ito's colour-universal-design palette): the player's own reach in bluish
 * green, an enemy's threat in orange, each bracket a step lighter than the one before, and the inside of minimum range
 * hatched in vermilion, so it is told apart by pattern as well as colour. Each band also carries its letter on the
 * map, so no band is known by colour alone.
 */
public final class RangePalette {

    private static final Color OWN = new Color(0, 158, 115);
    private static final Color ENEMY = new Color(230, 159, 0);
    private static final Color VERMILION = new Color(213, 94, 0);
    /** Opacity of each bracket, short first: a lightness ramp over the map. */
    private static final int[] ALPHAS = { 120, 80, 48, 26 };
    private static final int HATCH_SIZE = 6;

    private static final Paint MINIMUM_HATCH = hatch(new Color(VERMILION.getRed(), VERMILION.getGreen(),
          VERMILION.getBlue(), 170));

    private RangePalette() {}

    /**
     * @param band    a range band
     * @param isEnemy {@code true} for an enemy's threat, {@code false} for the player's own reach
     *
     * @return the paint the band's hexes are filled with
     */
    public static Paint fill(WeaponReach.Band band, boolean isEnemy) {
        if (band == WeaponReach.Band.MINIMUM) {
            return MINIMUM_HATCH;
        }
        Color base = isEnemy ? ENEMY : OWN;
        return new Color(base.getRed(), base.getGreen(), base.getBlue(), ALPHAS[band.ordinal()]);
    }

    /**
     * @param band a range band
     *
     * @return a solid colour for the band's swatch in the key above the map, the player's own reach
     */
    public static Color swatch(WeaponReach.Band band) {
        if (band == WeaponReach.Band.MINIMUM) {
            return VERMILION;
        }
        Color fill = (Color) fill(band, false);
        // the band as it looks over light ground
        double share = fill.getAlpha() / 255.0;
        return new Color(blend(fill.getRed(), share), blend(fill.getGreen(), share), blend(fill.getBlue(), share));
    }

    private static int blend(int channel, double share) {
        return (int) Math.round((channel * share) + (235 * (1 - share)));
    }

    private static Paint hatch(Color color) {
        BufferedImage tile = new BufferedImage(HATCH_SIZE, HATCH_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = tile.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(1.4f));
        graphics.drawLine(0, HATCH_SIZE, HATCH_SIZE, 0);
        graphics.drawLine(-1, 1, 1, -1);
        graphics.drawLine(HATCH_SIZE - 1, HATCH_SIZE + 1, HATCH_SIZE + 1, HATCH_SIZE - 1);
        graphics.dispose();
        return new TexturePaint(tile, new Rectangle2D.Double(0, 0, HATCH_SIZE, HATCH_SIZE));
    }
}
