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
package megamek.client.ui.util;

/**
 * JVM-wide font rendering settings that must be in place before any font is used.
 *
 * <p>This class deliberately has no dependencies (no fonts, no Swing, no preferences), so calling it first thing in
 * a {@code main()} method cannot accidentally initialize the font system before the settings are applied.</p>
 *
 * @author Illiani
 * @since 0.51.01
 */
public final class FontRenderingDefaults {
    /**
     * The JDK's font scaler selection property. It is read once, when the JDK's font system first initializes.
     */
    static final String FONT_SCALER_PROPERTY = "sun.java2d.font.scaler";

    /** Selects the JDK's own glyph rasterizer instead of the platform one. */
    static final String JDK_FONT_SCALER = "jdk";

    private FontRenderingDefaults() {}

    /**
     * Makes the JDK draw glyphs with its own rasterizer instead of asking Windows (GDI) for them.
     *
     * <p>With ClearType (LCD) text antialiasing on Windows, the JDK takes each glyph image from GDI at the font size
     * truncated to a whole pixel, but places the glyphs using its own advances at the true, possibly fractional size.
     * At fractional sizes (Windows display scaling such as 125% or 150%, or fonts derived with a non-integer size) every
     * glyph image is slightly narrower than the slot it is drawn in, which shows up as uneven letter spacing, most
     * visibly around wide glyphs such as "m" ("m atch"). Using the JDK rasterizer keeps glyph images and advances in
     * agreement while still rendering subpixel (LCD) text. The property only affects Windows; other platforms ignore
     * it.</p>
     *
     * <p>This must be called before anything touches fonts or Swing. It is also passed as a JVM option by the
     * launchers; setting it here covers IDE runs and custom start scripts. A value already supplied on the command line
     * is left alone, so it can still be overridden, e.g. with {@code -Dsun.java2d.font.scaler=platform}.</p>
     *
     * @author Illiani
     * @since 0.51.01
     */
    public static void apply() {
        if (System.getProperty(FONT_SCALER_PROPERTY) == null) {
            System.setProperty(FONT_SCALER_PROPERTY, JDK_FONT_SCALER);
        }
    }
}
