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
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * The marks of an alert's priority, told apart by shape and number as well as colour: a filled square with 1 for the
 * most urgent (P1), a triangle with 2 for a warning (P2), a circle for news (P3).
 */
public final class PriorityGlyph {

    private PriorityGlyph() {}

    /**
     * Draws a priority's mark.
     *
     * @param graphics the graphics
     * @param priority 1, 2 or 3
     * @param centerX  where its middle goes
     * @param centerY  where its middle goes
     * @param size     its width and height
     * @param colour   its colour
     */
    public static void paint(Graphics2D graphics, int priority, double centerX, double centerY, double size,
          Color colour) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double half = size / 2;
            g.setStroke(new BasicStroke((float) Math.max(1.2, size / 9)));
            switch (priority) {
                case 1 -> {
                    Rectangle2D square = new Rectangle2D.Double(centerX - half, centerY - half, size, size);
                    g.setColor(colour);
                    g.fill(square);
                    g.setColor(Color.BLACK);
                    g.draw(square);
                    number(g, "1", centerX, centerY, size, Color.BLACK);
                }
                case 2 -> {
                    Path2D.Double triangle = new Path2D.Double();
                    triangle.moveTo(centerX, centerY - half);
                    triangle.lineTo(centerX + half, centerY + half);
                    triangle.lineTo(centerX - half, centerY + half);
                    triangle.closePath();
                    g.setColor(colour);
                    g.fill(triangle);
                    g.setColor(Color.BLACK);
                    g.draw(triangle);
                    number(g, "2", centerX, centerY + (size * 0.12), size * 0.8, Color.BLACK);
                }
                default -> {
                    Ellipse2D circle = new Ellipse2D.Double(centerX - half, centerY - half, size, size);
                    g.setColor(Color.BLACK);
                    g.fill(circle);
                    g.setColor(colour);
                    g.draw(circle);
                }
            }
        } finally {
            g.dispose();
        }
    }

    private static void number(Graphics2D graphics, String text, double centerX, double centerY, double size,
          Color colour) {
        graphics.setFont(graphics.getFont().deriveFont(Font.BOLD, (float) Math.max(8, size * 0.8)));
        FontMetrics metrics = graphics.getFontMetrics();
        graphics.setColor(colour);
        graphics.drawString(text, (float) (centerX - (metrics.stringWidth(text) / 2.0)),
              (float) (centerY + ((metrics.getAscent() - metrics.getDescent()) / 2.0)));
    }
}
