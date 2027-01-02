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

import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * The rounded boxes behind the map's readouts and lists, drawn without smoothing: a large smoothed fill is slow, and
 * the map draws several each paint; at these small corners the edge looks the same.
 */
final class Boxes {

    private Boxes() {}

    /** Fills a rounded box in the graphics' colour. */
    static void fill(Graphics2D graphics, int x, int y, int width, int height, int arcWidth, int arcHeight) {
        Object smoothing = graphics.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        graphics.fillRoundRect(x, y, width, height, arcWidth, arcHeight);
        restore(graphics, smoothing);
    }

    /** Outlines a rounded box in the graphics' colour and stroke. */
    static void draw(Graphics2D graphics, int x, int y, int width, int height, int arcWidth, int arcHeight) {
        Object smoothing = graphics.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        graphics.drawRoundRect(x, y, width, height, arcWidth, arcHeight);
        restore(graphics, smoothing);
    }

    private static void restore(Graphics2D graphics, Object smoothing) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
              (smoothing == null) ? RenderingHints.VALUE_ANTIALIAS_DEFAULT : smoothing);
    }
}
