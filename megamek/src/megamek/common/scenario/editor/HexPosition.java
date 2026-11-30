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
package megamek.common.scenario.editor;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.Nullable;

/**
 * A hex as a scenario file writes it: 1-based column and row, so hex 0816 is {@code (8, 16)}. The game's
 * {@code Coords} are 0-based; the scenario loader does that conversion.
 *
 * @param x the column, from 1
 * @param y the row, from 1
 */
public record HexPosition(int x, int y) {

    /**
     * @param hexNumber four or more digits as the board shows them, such as {@code 0816} or {@code 1203}
     *
     * @return the hex, or {@code null} when the text is not a hex number
     */
    @Nullable
    public static HexPosition parse(@Nullable String hexNumber) {
        if (hexNumber == null) {
            return null;
        }
        String digits = hexNumber.trim();
        boolean hasHexNumberLength = (digits.length() >= 4) && ((digits.length() % 2) == 0);
        if (!hasHexNumberLength || !isAllDigits(digits)) {
            return null;
        }
        int half = digits.length() / 2;
        int column;
        int row;
        try {
            column = Integer.parseInt(digits.substring(0, half));
            row = Integer.parseInt(digits.substring(half));
        } catch (NumberFormatException exception) {
            // all digits, but too many of them to be a number
            return null;
        }
        if ((column < 1) || (row < 1)) {
            return null;
        }
        return new HexPosition(column, row);
    }

    /**
     * Reads a hex written as a list of two whole numbers, such as {@code [ 8, 16 ]}.
     *
     * @param pairNode the node to read, or {@code null}
     * @param shift    what to add to each number: 0 when the file counts from 1 as the board does, 1 when it
     *                 counts from 0
     *
     * @return the hex as the board shows it, or {@code null} when the node is not such a list
     */
    @Nullable
    static HexPosition fromPair(@Nullable JsonNode pairNode, int shift) {
        boolean isPair = (pairNode != null) && pairNode.isArray() && (pairNode.size() == 2);
        if (!isPair) {
            return null;
        }
        boolean hasWholeNumbers = pairNode.get(0).canConvertToInt() && pairNode.get(1).canConvertToInt();
        return hasWholeNumbers ? new HexPosition(pairNode.get(0).asInt() + shift, pairNode.get(1).asInt() + shift)
              : null;
    }

    private static boolean isAllDigits(String text) {
        for (int index = 0; index < text.length(); index++) {
            if (!Character.isDigit(text.charAt(index))) {
                return false;
            }
        }
        return true;
    }

    /** @return the hex number as the board shows it, such as {@code 0816} */
    public String hexNumber() {
        int digits = Math.max(2, Math.max(String.valueOf(x).length(), String.valueOf(y).length()));
        String format = "%0" + digits + "d%0" + digits + "d";
        return String.format(format, x, y);
    }
}
