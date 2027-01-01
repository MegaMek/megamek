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

import java.awt.Font;
import java.util.function.DoubleSupplier;

import megamek.MMConstants;
import megamek.client.ui.clientGUI.GUIPreferences;

/**
 * The Commander window's type sizes, all scaled with the GUI scale and never under the floors that keep text readable
 * on an operations display: labels at least 11 pixels, the mission clock and alerts 16. Map labels (waypoint numbers,
 * group numbers, band letters) are drawn on the screen, not on the zoomed map, so they keep their size at any zoom.
 */
public final class CommanderType {

    /** The smallest text anywhere in the window, at a GUI scale of one, in pixels. */
    public static final int LABEL_FLOOR = 11;
    /** Readout values. */
    public static final int VALUE_SIZE = 12;
    /** The mission clock and the alerts. */
    public static final int CLOCK_SIZE = 16;

    private final DoubleSupplier scale;
    private double fontsScale = Double.NaN;
    private Font label;
    private Font labelBold;
    private Font value;
    private Font clock;
    private Font alert;

    /** Type scaled with the GUI scale in the preferences. */
    public CommanderType() {
        this(() -> GUIPreferences.getInstance().getGUIScale());
    }

    /**
     * @param scale the GUI scale, read each time the fonts are asked for
     */
    public CommanderType(DoubleSupplier scale) {
        this.scale = scale;
    }

    private void refresh() {
        double now = Math.max(1.0, scale.getAsDouble());
        if (now != fontsScale) {
            fontsScale = now;
            label = new Font(MMConstants.FONT_SANS_SERIF, Font.PLAIN, size(LABEL_FLOOR));
            labelBold = label.deriveFont(Font.BOLD);
            value = new Font(Font.MONOSPACED, Font.BOLD, size(VALUE_SIZE));
            clock = new Font(Font.MONOSPACED, Font.BOLD, size(CLOCK_SIZE));
            alert = new Font(MMConstants.FONT_SANS_SERIF, Font.BOLD, size(CLOCK_SIZE));
        }
    }

    /**
     * @param base a size at a GUI scale of one
     *
     * @return it at the GUI scale in use, never under the label floor
     */
    public int size(int base) {
        return (int) Math.max(LABEL_FLOOR, Math.round(base * Math.max(1.0, scale.getAsDouble())));
    }

    /** @return small text: ruler numbers, scale marks, messages */
    public Font label() {
        refresh();
        return label;
    }

    /** @return map labels: waypoint numbers, group numbers, band letters, badges */
    public Font mapLabel() {
        refresh();
        return labelBold;
    }

    /** @return readout lines, in a fixed-width face so values line up */
    public Font value() {
        refresh();
        return value;
    }

    /** @return the mission clock */
    public Font clock() {
        refresh();
        return clock;
    }

    /** @return alerts, toasts and the paused banner */
    public Font alert() {
        refresh();
        return alert;
    }
}
