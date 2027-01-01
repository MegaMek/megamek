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

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes a readout line as an operations display does: field labels (the upper-case words, such as HEX, LVL or BRG)
 * dim, and their values bright, so the eye goes to the values.
 */
public final class ReadoutText {

    /** A piece of a line: a word or the spaces between words. */
    record Token(String text, boolean isLabel) {}

    private static final Pattern PIECES = Pattern.compile("\\S+|\\s+");
    private static final Pattern LABEL = Pattern.compile("[A-Z][A-Z/\\-]+:?");

    private ReadoutText() {}

    /**
     * @return the line cut into words and spaces, each word marked as a label or a value
     */
    static List<Token> tokens(String line) {
        List<Token> tokens = new ArrayList<>();
        Matcher matcher = PIECES.matcher(line);
        while (matcher.find()) {
            String piece = matcher.group();
            tokens.add(new Token(piece, LABEL.matcher(piece).matches()));
        }
        return tokens;
    }

    /**
     * Draws a line with its labels in one colour and its values in another.
     *
     * @param graphics the graphics, with the font set
     * @param line     the line
     * @param x        where it starts
     * @param baseline its baseline
     * @param label    the labels' colour
     * @param value    the values' colour
     */
    static void paint(Graphics2D graphics, String line, float x, float baseline, Color label, Color value) {
        FontMetrics metrics = graphics.getFontMetrics();
        float at = x;
        for (Token token : tokens(line)) {
            if (!token.text().isBlank()) {
                graphics.setColor(token.isLabel() ? label : value);
                graphics.drawString(token.text(), at, baseline);
            }
            at += metrics.stringWidth(token.text());
        }
    }
}
