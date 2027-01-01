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

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import megamek.client.ui.Messages;
import megamek.common.units.Entity;

/**
 * What the map leaves out, so the picture stays readable: the declutter level (Full, Default, Overview), which layers
 * are on, and for each side and kind of unit whether it is drawn, shown as a dot, or hidden (the "slicer" of ATAK). A
 * selection dims everything else to about a third.
 */
public final class DisplayFilter {

    /** How much the map shows. */
    public enum Level {
        /** Everything: every label, badge and projection at any zoom. */
        FULL,
        /** Labels and badges as the zoom allows; projections for every unit. */
        DEFAULT,
        /** Only the selected units' labels and projections; no level numbers. */
        OVERVIEW;

        /** @return the level's name */
        public String displayName() {
            return Messages.getString("Commander.declutter." + name());
        }

        /** @return the next level, for the declutter key */
        public Level next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** The map's layers, each with its switch. */
    public enum Layer {
        RANGES, THREAT, ROUTES, INTENT, LABELS, TRAILS, LEVELS, GRID, ALERT_MARKS, TRACKS;

        /** @return the layer's name */
        public String displayName() {
            return Messages.getString("Commander.layer." + name());
        }
    }

    /** How a unit is shown. */
    public enum Show {
        VISIBLE, DOT, HIDDEN;

        /** @return the choice's name */
        public String displayName() {
            return Messages.getString("Commander.show." + name());
        }
    }

    /** Whose a unit is, for the slicer. */
    public enum Side { OWN, ENEMY }

    /** A unit's kind, for the slicer. */
    public enum Kind {
        MEK, VEHICLE, INFANTRY, BATTLE_ARMOR, AERO, OTHER;

        /** @return the kind's name */
        public String displayName() {
            return Messages.getString("Commander.kind." + name());
        }

        /** @return a unit's kind */
        public static Kind of(Entity unit) {
            if (unit.isMek() || unit.isProtoMek()) {
                return MEK;
            } else if (unit.isBattleArmor()) {
                return BATTLE_ARMOR;
            } else if (unit.isInfantry()) {
                return INFANTRY;
            } else if (unit.isAero()) {
                return AERO;
            } else if (unit.isVehicle()) {
                return VEHICLE;
            }
            return OTHER;
        }
    }

    /** The opacity of what a selection leaves out. */
    public static final float DIMMED = 0.33f;

    private volatile Level level = Level.DEFAULT;
    private final Set<Layer> hidden = EnumSet.noneOf(Layer.class);
    private final Map<Side, Map<Kind, Show>> shows = new EnumMap<>(Side.class);
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    /** @return the declutter level */
    public Level getLevel() {
        return level;
    }

    /**
     * @param level the declutter level from now on
     */
    public void setLevel(Level level) {
        this.level = level;
        changed();
    }

    /** Steps to the next declutter level. */
    public void cycleLevel() {
        setLevel(level.next());
    }

    /**
     * @return {@code true} if the layer is on
     */
    public synchronized boolean shows(Layer layer) {
        if ((layer == Layer.LEVELS) && (level == Level.OVERVIEW)) {
            return false;
        }
        return !hidden.contains(layer);
    }

    /**
     * @param layer a layer
     * @param on    {@code true} to show it
     */
    public synchronized void setShows(Layer layer, boolean on) {
        if (on) {
            hidden.remove(layer);
        } else {
            hidden.add(layer);
        }
        changed();
    }

    /**
     * @return how units of a side and kind are shown
     */
    public synchronized Show showOf(Side side, Kind kind) {
        return shows.getOrDefault(side, Map.of()).getOrDefault(kind, Show.VISIBLE);
    }

    /**
     * @param side a side
     * @param kind a kind of unit
     * @param show how its units are shown from now on
     */
    public synchronized void setShow(Side side, Kind kind, Show show) {
        shows.computeIfAbsent(side, key -> new EnumMap<>(Kind.class)).put(kind, show);
        changed();
    }

    /**
     * @param isSelected   {@code true} for a selected unit
     * @param anySelected  {@code true} while any unit is selected
     *
     * @return how opaque a unit and its marks are drawn: dimmed when something else is selected
     */
    public static float opacity(boolean isSelected, boolean anySelected) {
        return (!anySelected || isSelected) ? 1f : DIMMED;
    }

    /**
     * @param isChosen {@code true} for a selected or hovered unit
     *
     * @return {@code true} if a unit's label and badge are written at this level, the zoom allowing
     */
    public boolean labels(boolean isChosen) {
        return switch (level) {
            case FULL, DEFAULT -> shows(Layer.LABELS);
            case OVERVIEW -> isChosen && shows(Layer.LABELS);
        };
    }

    /** @return {@code true} if labels go on every unit whatever the zoom */
    public boolean labelsAtAnyZoom() {
        return level == Level.FULL;
    }

    /**
     * @param isSelected {@code true} for a selected unit
     *
     * @return {@code true} if a unit's projection and intent are drawn at this level
     */
    public boolean intent(boolean isSelected) {
        return shows(Layer.INTENT) && ((level != Level.OVERVIEW) || isSelected);
    }

    /**
     * @param listener called after anything changes
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }
}
