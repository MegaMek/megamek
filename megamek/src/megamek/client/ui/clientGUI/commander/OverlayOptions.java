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

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * What the Commander map draws besides the units and their orders; the bar above the map sets it.
 */
public final class OverlayOptions {

    private volatile boolean showsWeaponRanges = true;
    private volatile boolean paused;
    private volatile boolean tacticalDisplay = true;
    private volatile boolean threatHeld;
    private volatile boolean threatLatched;
    private volatile boolean showsColourKey;
    private volatile boolean showsTrackReach = true;
    private volatile boolean reducesFlashing;
    private volatile boolean showsIntent = true;
    private volatile boolean showsSyncStrip = true;
    private volatile boolean showsArcView;
    private volatile boolean showsOverview = true;
    private volatile boolean hidesHud;

    /** @return {@code true} while the selected unit's arcs are drawn */
    public boolean showsArcView() {
        return showsArcView;
    }

    /** @param shows {@code true} to draw the selected unit's arcs */
    public void setShowsArcView(boolean shows) {
        showsArcView = shows;
        listeners.forEach(Runnable::run);
    }

    /** @return {@code true} while the overview inset shows */
    public boolean showsOverview() {
        return showsOverview;
    }

    /** @param shows {@code true} to show the overview inset */
    public void setShowsOverview(boolean shows) {
        showsOverview = shows;
        listeners.forEach(Runnable::run);
    }

    /** @return {@code true} while the readouts, rulers and lists over the map are hidden, for a clean map */
    public boolean hidesHud() {
        return hidesHud;
    }

    /** @param hides {@code true} to hide the readouts, rulers and lists over the map */
    public void setHidesHud(boolean hides) {
        hidesHud = hides;
        listeners.forEach(Runnable::run);
    }

    /** @return {@code true} while the synchronisation strip shows under the map */
    public boolean showsSyncStrip() {
        return showsSyncStrip;
    }

    /** @param shows {@code true} to show the synchronisation strip */
    public void setShowsSyncStrip(boolean shows) {
        showsSyncStrip = shows;
        listeners.forEach(Runnable::run);
    }
    private volatile SymbolStyle symbolStyle = savedSymbolStyle();

    /** How units are drawn on the map. */
    public enum SymbolStyle {
        /** BattleTech's own counters, the standard of its grand-strategy play: the default. */
        STANDARD,
        /** Military symbols (NATO APP-6 / MIL-STD-2525 style): frames by side, a letter for the kind. */
        TACTICAL;

        /** @return the style's name in the menu */
        public String displayName() {
            return megamek.client.ui.Messages.getString("Commander.symbols." + name());
        }
    }

    /** The preference that keeps the symbol style between games. */
    static final String SYMBOL_PREFERENCE = "CommanderSymbolStyle";

    private static SymbolStyle savedSymbolStyle() {
        try {
            String saved = megamek.client.ui.clientGUI.GUIPreferences.getInstance().getString(SYMBOL_PREFERENCE);
            if ((saved != null) && !saved.isBlank()) {
                return SymbolStyle.valueOf(saved);
            }
        } catch (RuntimeException ignored) {
            // no preference store, or an old name: the default
        }
        return SymbolStyle.STANDARD;
    }

    /** @return how units are drawn on the map */
    public SymbolStyle getSymbolStyle() {
        return symbolStyle;
    }

    /**
     * @param style how units are drawn from now on; kept for later games
     */
    public void setSymbolStyle(SymbolStyle style) {
        if (symbolStyle != style) {
            symbolStyle = style;
            try {
                megamek.client.ui.clientGUI.GUIPreferences.getInstance().setValue(SYMBOL_PREFERENCE, style.name());
            } catch (RuntimeException ignored) {
                // without a preference store the choice lasts for this window only
            }
            listeners.forEach(Runnable::run);
        }
    }

    /** @return {@code true} while units are drawn as military symbols */
    public boolean showsTacticalSymbols() {
        return symbolStyle == SymbolStyle.TACTICAL;
    }
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    /**
     * @return {@code true} if the player's selected and hovered units show the range bands of their weapons
     */
    public boolean showsWeaponRanges() {
        return showsWeaponRanges;
    }

    /**
     * @param shows {@code true} to show the range bands of selected and hovered units' weapons
     */
    public void setShowsWeaponRanges(boolean shows) {
        showsWeaponRanges = shows;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} while the game is paused, for the banner on the map
     */
    public boolean isPaused() {
        return paused;
    }

    /**
     * @param paused {@code true} while the game is paused
     */
    public void setPaused(boolean paused) {
        this.paused = paused;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} for the dark command-and-control look: terrain dimmed, a grid every five hexes
     */
    public boolean isTacticalDisplay() {
        return tacticalDisplay;
    }

    /**
     * @param tactical {@code true} for the dark command-and-control look
     */
    public void setTacticalDisplay(boolean tactical) {
        tacticalDisplay = tactical;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} while the map shows what the seen enemies can hit: while the threat key is held, or the
     *       switch above the map is on
     */
    public boolean showsEnemyThreat() {
        return threatHeld || threatLatched;
    }

    /**
     * @param held {@code true} while the threat key is held down
     */
    public void setThreatHeld(boolean held) {
        if (threatHeld != held) {
            threatHeld = held;
            listeners.forEach(Runnable::run);
        }
    }

    /**
     * @return {@code true} if the switch above the map keeps the enemy threat shown
     */
    public boolean isThreatLatched() {
        return threatLatched;
    }

    /**
     * @param latched {@code true} to keep the enemy threat shown without holding the key, for players who cannot
     *                hold a key down
     */
    public void setThreatLatched(boolean latched) {
        threatLatched = latched;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} while the colour key shows at the left of the map
     */
    public boolean showsColourKey() {
        return showsColourKey;
    }

    /**
     * @param shows {@code true} to show the colour key
     */
    public void setShowsColourKey(boolean shows) {
        if (showsColourKey != shows) {
            showsColourKey = shows;
            listeners.forEach(Runnable::run);
        }
    }

    /**
     * @return {@code true} if each lost enemy track shows a dotted ring as far as it could have gone since
     */
    public boolean showsTrackReach() {
        return showsTrackReach;
    }

    /**
     * @param shows {@code true} to show lost tracks' reach rings
     */
    public void setShowsTrackReach(boolean shows) {
        showsTrackReach = shows;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} if alert marks show as a steady ring rather than flashing
     */
    public boolean reducesFlashing() {
        return reducesFlashing;
    }

    /**
     * @param reduces {@code true} for steady alert marks in place of flashing ones
     */
    public void setReducesFlashing(boolean reduces) {
        reducesFlashing = reduces;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} if the player's units show the bot's intent: badges, projections and arrows
     */
    public boolean showsIntent() {
        return showsIntent;
    }

    /**
     * @param shows {@code true} to show the bot's intent for the player's units
     */
    public void setShowsIntent(boolean shows) {
        showsIntent = shows;
        listeners.forEach(Runnable::run);
    }

    /**
     * @param listener called after an option changes
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }
}
