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
package megamek.client.ui.hud;

import java.awt.Color;
import java.awt.Font;
import java.awt.font.TextAttribute;
import java.util.Map;
import javax.swing.JLabel;
import javax.swing.UIManager;

/**
 * The colors and fonts of the heads-up-display look: cyan on dark, with letter-spaced capitals. They match MekHQ's
 * Command Generator and its other newer windows. The colors are fixed and do not follow the player's theme.
 */
public final class HudStyle {
    public static final Color GROUND = new Color(5, 13, 23);
    public static final Color SURFACE = new Color(15, 30, 43);
    public static final Color SURFACE_DEEP = new Color(7, 16, 27);
    public static final Color SURFACE_HIGHLIGHT = new Color(18, 45, 56);
    public static final Color BORDER = new Color(35, 66, 82);
    public static final Color BORDER_CYAN = new Color(65, 210, 224, 107);
    public static final Color DIVIDER = new Color(65, 210, 224, 40);
    public static final Color ACCENT = new Color(65, 210, 224);
    public static final Color ACCENT_BRIGHT = new Color(125, 230, 238);
    public static final Color TEXT = new Color(218, 231, 235);
    public static final Color TEXT_MUTED = new Color(158, 179, 187);
    public static final Color TEXT_FAINT = new Color(132, 153, 161);
    public static final Color SCROLLBAR_THUMB = new Color(54, 101, 113);

    /** How much of a requested shrink is applied, so that small text stays readable. */
    private static final float SHRINK_KEPT = 0.3f;

    private HudStyle() {}

    /**
     * @param style      a {@link Font} style constant
     * @param sizeFactor how large the font is compared to the label font; factors below 1 are softened, so small text
     *                   stays readable
     * @param tracking   the letter spacing, {@code 0} for none
     *
     * @return a font based on the label font, which already follows the player's GUI scale. Its size is a whole number,
     *       because Windows spaces letters unevenly at other sizes
     */
    public static Font hudFont(int style, float sizeFactor, float tracking) {
        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = new JLabel().getFont();
        }
        float factor = (sizeFactor < 1.0f) ? (1.0f - ((1.0f - sizeFactor) * SHRINK_KEPT)) : sizeFactor;
        Font sized = base.deriveFont(style, (float) Math.max(1, Math.round(base.getSize2D() * factor)));
        return (tracking == 0.0f) ? sized : sized.deriveFont(Map.of(TextAttribute.TRACKING, tracking));
    }

    /**
     * @param color the base color
     * @param alpha the new alpha, from {@code 0} (invisible) to {@code 255} (solid)
     *
     * @return the color with the given alpha
     */
    public static Color translucent(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }
}
