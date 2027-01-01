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
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.GUIPreferences;

/**
 * Every colour the Commander window draws with, from one place, in named presets. The two tactical presets follow the
 * operations-display rules: chrome, grid, rulers and readout labels in neutral grey; one hue for the player's own
 * force (bluish green) and one for the enemy (orange); red only for the most urgent alerts. Meaning is never carried by
 * colour alone: the painters add a shape, a dash, a letter or a number to every colour code. {@link Preset#CLASSIC}
 * keeps the window's earlier look.
 *
 * <p>The alert colours are the same in every preset and cannot be changed.</p>
 */
public final class CommanderPalette {

    /** The preference that keeps the chosen preset between games. */
    static final String PREFERENCE = "CommanderPalette";

    /** A set of colours, chosen in View, Palette. */
    public enum Preset {
        /** For a lit room: a dark grey ground. The default. */
        TACTICAL_DARK_GREY,
        /** For a dark room: near black. */
        TACTICAL_BLACK,
        /** The window's look before the palette: cyan chrome, bright green selection. */
        CLASSIC;

        /** @return the preset's name in the menu */
        public String displayName() {
            return Messages.getString("Commander.palette." + name());
        }

        /** @return {@code true} for the presets that follow the operations-display colour rules */
        public boolean isTactical() {
            return this != CLASSIC;
        }
    }

    /** What a colour is for. Each holds its colour in the dark grey, black and classic presets, in that order. */
    public enum Role {
        /** Round the board. */
        BACKGROUND(rgb(30, 34, 38), rgb(8, 9, 10), rgb(7, 13, 18)),
        /** Laid over the terrain to dim it. */
        WASH(rgba(30, 34, 38, 150), rgba(0, 0, 0, 175), rgba(6, 16, 24, 135)),
        /** The faint grid every five hexes. */
        GRID(rgba(170, 176, 182, 60), rgba(150, 156, 162, 55), rgba(110, 200, 235, 55)),
        /** Lines of the chrome: ruler ticks, box edges, scale bars. */
        CHROME(rgb(128, 134, 140), rgb(110, 116, 122), rgb(120, 215, 245)),
        /** Field labels in the readouts, dimmer than their values. */
        LABEL(rgb(170, 176, 182), rgb(160, 166, 172), rgb(170, 232, 255)),
        /** Values in the readouts, and ruler numbers. */
        VALUE(rgb(232, 235, 238), rgb(220, 223, 226), rgb(170, 232, 255)),
        /** Headings and names, the brightest text. */
        HEADING(rgb(255, 255, 255), rgb(255, 255, 255), rgb(255, 255, 255)),
        /** The ground of the readout boxes and edge strips. */
        STRIP(rgba(18, 21, 24, 236), rgba(4, 4, 5, 240), rgba(4, 12, 18, 205)),
        /** Radio and server lines. */
        MESSAGE(rgb(214, 218, 222), rgb(200, 204, 208), rgba(200, 225, 235, 170)),
        /** The player's own force: its range bands and symbols. */
        OWN(rgb(0, 158, 115), rgb(0, 158, 115), rgb(0, 158, 115)),
        /** The own hue lightened for thin lines and rings, which read darker than fills. */
        OWN_LINE(rgb(72, 214, 172), rgb(60, 200, 160), rgb(80, 255, 120)),
        /** A route the player gave. */
        ROUTE(rgba(72, 214, 172, 220), rgba(60, 200, 160, 220), rgba(80, 255, 120, 210)),
        /** A route that waits while the unit attacks. */
        ROUTE_WAITING(rgba(72, 214, 172, 100), rgba(60, 200, 160, 100), rgba(80, 255, 120, 95)),
        /** The hexes a route is expected to walk: neutral, so they do not compete with the route. */
        PATH_HEXES(rgba(200, 204, 208, 62), rgba(190, 194, 198, 54), rgba(130, 225, 255, 105)),
        /** The hexes of a waiting route. */
        PATH_HEXES_WAITING(rgba(200, 204, 208, 26), rgba(190, 194, 198, 22), rgba(130, 225, 255, 45)),
        /** The ground of a waypoint's number. */
        WAYPOINT_FILL(rgba(18, 21, 24, 230), rgba(4, 4, 5, 235), rgba(20, 60, 30, 220)),
        /** An attack order: the own hue pairing the unit with its target's bracket, not red. */
        ATTACK(rgba(72, 214, 172, 235), rgba(60, 200, 160, 235), rgba(255, 70, 50, 230)),
        /** An attack on a target no longer seen, drawn dashed to its last known place. */
        ATTACK_LOST(rgba(72, 214, 172, 190), rgba(60, 200, 160, 190), rgba(255, 170, 60, 230)),
        /** The enemy: its reach, threat and symbols. */
        ENEMY(rgb(230, 159, 0), rgb(230, 159, 0), rgb(230, 159, 0)),
        /** A line from an enemy that can hit the hex under the mouse. */
        THREAT_LINE(rgba(230, 159, 0, 210), rgba(230, 159, 0, 210), rgba(230, 159, 0, 200)),
        /** The ground of a threat badge, a dark enemy hue under white text. */
        THREAT_BADGE(rgba(98, 60, 0, 235), rgba(90, 55, 0, 235), rgba(120, 60, 0, 225)),
        /** A unit whole or nearly: neutral, nothing to see. */
        HEALTH_WHOLE(rgb(205, 209, 213), rgb(195, 199, 203), rgb(70, 220, 90)),
        /** A unit wounded: amber. */
        HEALTH_WOUNDED(rgb(240, 196, 40), rgb(240, 196, 40), rgb(240, 200, 40)),
        /** A unit nearly lost: vermilion. */
        HEALTH_CRITICAL(rgb(232, 110, 20), rgb(232, 110, 20), rgb(235, 60, 45)),
        /** Behind a health bar. */
        HEALTH_BACK(rgba(8, 8, 8, 215), rgba(0, 0, 0, 220), rgba(20, 20, 20, 200)),
        /** The numbers of saved groups. */
        GROUP_TEXT(rgb(255, 255, 255), rgb(255, 255, 255), rgb(255, 255, 140)),
        /** The ground of the paused banner. */
        PAUSE_BACK(rgba(70, 75, 80, 240), rgba(58, 62, 66, 240), rgba(213, 94, 0, 225)),
        /** The paused banner's text. */
        PAUSE_TEXT(rgb(255, 255, 255), rgb(255, 255, 255), rgb(255, 255, 255)),
        /** A dark ground under text drawn over the terrain. */
        HALO(rgba(0, 0, 0, 215), rgba(0, 0, 0, 220), rgba(0, 0, 0, 190)),
        /** The line where a range band ends. */
        RANGE_EDGE(rgba(255, 255, 255, 110), rgba(255, 255, 255, 100), rgba(255, 255, 255, 110)),
        /** The selection box's fill while it is dragged. */
        BOX_FILL(rgba(72, 214, 172, 40), rgba(60, 200, 160, 40), rgba(80, 255, 120, 40)),
        /** The selection box's edge. */
        BOX_EDGE(rgba(72, 214, 172, 210), rgba(60, 200, 160, 210), rgba(80, 255, 120, 200)),
        /** Orders staged and not yet sent: neutral grey, dashed. */
        STAGED(rgb(184, 188, 192), rgb(170, 174, 178), rgb(200, 200, 200)),
        /** A one pixel line where the ground level changes. */
        CONTOUR(rgba(214, 218, 222, 95), rgba(200, 204, 208, 85), rgba(0, 0, 0, 0)),
        /** Lightens a hex a step for each level above the lowest. */
        RELIEF(rgba(255, 255, 255, 22), rgba(255, 255, 255, 20), rgba(0, 0, 0, 0)),
        /** The ground level numbers. */
        LEVEL_TEXT(rgb(190, 196, 202), rgb(176, 182, 188), rgb(255, 255, 255)),
        /** The measuring line and its readout. */
        MEASURE(rgb(240, 242, 244), rgb(230, 232, 234), rgb(255, 255, 255)),
        /** The inside of minimum range, hatched. */
        MINIMUM(rgb(213, 94, 0), rgb(213, 94, 0), rgb(213, 94, 0)),
        /** The most urgent alert (P1), the only red. Fixed. */
        ALERT_P1(rgb(255, 64, 64), rgb(255, 64, 64), rgb(255, 64, 64)),
        /** A warning (P2). Fixed. */
        ALERT_P2(rgb(244, 200, 66), rgb(244, 200, 66), rgb(244, 200, 66)),
        /** News (P3). Fixed. */
        ALERT_P3(rgb(205, 209, 213), rgb(205, 209, 213), rgb(205, 209, 213));

        private final Color[] colours;

        Role(Color darkGrey, Color black, Color classic) {
            colours = new Color[] { darkGrey, black, classic };
        }

        Color in(Preset preset) {
            return colours[preset.ordinal()];
        }
    }

    /**
     * A colour drawn on another: what the painters draw each text and symbol on, for the contrast rules. Text needs
     * 7:1 wherever the terrain can show through its ground, symbols and lines 3:1.
     *
     * @param foreground the text's or symbol's colour
     * @param ground     what it is drawn on: a box, a dark edge or a badge, itself over the dimmed terrain
     * @param isText     {@code true} for text, {@code false} for a symbol or line
     */
    public record Pairing(Role foreground, Role ground, boolean isText) {}

    /** Every text and symbol colour of the window with what it is drawn on. */
    public static final List<Pairing> PAIRINGS = List.of(
          // readouts, rulers, the clock, the measuring readout and the messages, in their boxes
          new Pairing(Role.VALUE, Role.STRIP, true),
          new Pairing(Role.LABEL, Role.STRIP, true),
          new Pairing(Role.HEADING, Role.STRIP, true),
          new Pairing(Role.MESSAGE, Role.STRIP, true),
          new Pairing(Role.MEASURE, Role.STRIP, true),
          // map labels: waypoint and group numbers, band letters, level numbers, with a dark edge round them
          new Pairing(Role.HEADING, Role.HALO, true),
          new Pairing(Role.GROUP_TEXT, Role.HALO, true),
          new Pairing(Role.LEVEL_TEXT, Role.HALO, true),
          new Pairing(Role.HEADING, Role.WAYPOINT_FILL, true),
          new Pairing(Role.HEADING, Role.THREAT_BADGE, true),
          new Pairing(Role.PAUSE_TEXT, Role.PAUSE_BACK, true),
          // symbols and lines, each with a dark edge under it
          new Pairing(Role.OWN, Role.HALO, false),
          new Pairing(Role.ENEMY, Role.HALO, false),
          new Pairing(Role.OWN_LINE, Role.HALO, false),
          new Pairing(Role.ROUTE, Role.HALO, false),
          new Pairing(Role.ATTACK, Role.HALO, false),
          new Pairing(Role.ATTACK_LOST, Role.HALO, false),
          new Pairing(Role.THREAT_LINE, Role.HALO, false),
          new Pairing(Role.STAGED, Role.HALO, false),
          new Pairing(Role.MEASURE, Role.HALO, false),
          new Pairing(Role.HEALTH_WHOLE, Role.HEALTH_BACK, false),
          new Pairing(Role.HEALTH_WOUNDED, Role.HEALTH_BACK, false),
          new Pairing(Role.HEALTH_CRITICAL, Role.HEALTH_BACK, false),
          new Pairing(Role.CHROME, Role.STRIP, false),
          new Pairing(Role.ALERT_P1, Role.STRIP, false),
          new Pairing(Role.ALERT_P2, Role.STRIP, false),
          new Pairing(Role.ALERT_P3, Role.STRIP, false));

    private volatile Preset preset;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    /** A palette with the preset the player chose last, or the default. */
    public CommanderPalette() {
        this(savedPreset());
    }

    /**
     * @param preset the preset to start with
     */
    public CommanderPalette(Preset preset) {
        this.preset = preset;
    }

    /** @return the preset in use */
    public Preset getPreset() {
        return preset;
    }

    /**
     * Switches the preset, keeps the choice for later games and tells the listeners.
     *
     * @param preset the preset to use from now on
     */
    public void setPreset(Preset preset) {
        if (this.preset != preset) {
            this.preset = preset;
            try {
                GUIPreferences.getInstance().setValue(PREFERENCE, preset.name());
            } catch (RuntimeException ignored) {
                // without a preference store the choice lasts for this window only
            }
            listeners.forEach(Runnable::run);
        }
    }

    /**
     * @param role what the colour is for
     *
     * @return its colour in the preset in use
     */
    public Color colour(Role role) {
        return role.in(preset);
    }

    /**
     * @param role  what the colour is for
     * @param alpha the opacity wanted, 0 to 255
     *
     * @return its colour in the preset in use, at that opacity
     */
    public Color colour(Role role, int alpha) {
        Color colour = role.in(preset);
        return new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), alpha);
    }

    /** @return {@code true} if the map shows the ground's levels by lightness and contour lines */
    public boolean showsRelief() {
        return preset.isTactical();
    }

    /**
     * @param listener called after the preset changes
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private static Preset savedPreset() {
        try {
            String saved = GUIPreferences.getInstance().getString(PREFERENCE);
            if ((saved != null) && !saved.isBlank()) {
                return Preset.valueOf(saved);
            }
        } catch (RuntimeException ignored) {
            // no preference store, or an old name: the default
        }
        return Preset.TACTICAL_DARK_GREY;
    }

    /**
     * @param top    a colour, perhaps see-through
     * @param bottom an opaque colour under it
     *
     * @return the opaque colour seen
     */
    public static Color over(Color top, Color bottom) {
        double share = top.getAlpha() / 255.0;
        return new Color(mix(top.getRed(), bottom.getRed(), share), mix(top.getGreen(), bottom.getGreen(), share),
              mix(top.getBlue(), bottom.getBlue(), share));
    }

    private static int mix(int top, int bottom, double share) {
        return (int) Math.round((top * share) + (bottom * (1 - share)));
    }

    /**
     * @return the relative luminance of an opaque colour, as WCAG 2 defines it
     */
    public static double luminance(Color colour) {
        return (0.2126 * linear(colour.getRed())) + (0.7152 * linear(colour.getGreen()))
              + (0.0722 * linear(colour.getBlue()));
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return (value <= 0.03928) ? (value / 12.92) : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    /**
     * @param foreground a colour, perhaps see-through, drawn over the background
     * @param background an opaque colour
     *
     * @return the WCAG contrast ratio of the two, 1 to 21
     */
    public static double contrast(Color foreground, Color background) {
        double first = luminance(over(foreground, background));
        double second = luminance(background);
        return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
    }

    private static Color rgb(int red, int green, int blue) {
        return new Color(red, green, blue);
    }

    private static Color rgba(int red, int green, int blue, int alpha) {
        return new Color(red, green, blue, alpha);
    }
}
