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

import megamek.common.preference.PreferenceManager;

/**
 * Which parts of the team readout the Commander map shows; the View menu sets them. The bot's plan is a debug view:
 * it can be turned on only while debugging is enabled, by the client setting {@code DebugOutputOn} or the
 * {@value #DEBUG_PROPERTY} system property.
 */
public final class TeamReadoutOptions {

    /** The system property that enables the debug views, such as the bot's plan, when set to {@code true}. */
    public static final String DEBUG_PROPERTY = "megamek.commander.debug";

    private final boolean debugEnabled;
    private volatile boolean plan;
    private volatile boolean standingOrders;
    private volatile boolean behaviors;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    /**
     * Reads whether debugging is enabled from the client settings and the system property.
     */
    public TeamReadoutOptions() {
        this(Boolean.getBoolean(DEBUG_PROPERTY) || PreferenceManager.getClientPreferences().debugOutputOn());
    }

    /**
     * @param debugEnabled {@code true} if the debug views may be turned on
     */
    public TeamReadoutOptions(boolean debugEnabled) {
        this.debugEnabled = debugEnabled;
    }

    /**
     * @return {@code true} if debugging is enabled, so the bot's plan may be shown
     */
    public boolean isDebugEnabled() {
        return debugEnabled;
    }

    /**
     * @return {@code true} if the readout shows what the bot is thinking; never without debugging
     */
    public boolean showsPlan() {
        return plan && debugEnabled;
    }

    /**
     * @param shows {@code true} to show what the bot is thinking; ignored without debugging
     */
    public void setShowsPlan(boolean shows) {
        plan = shows && debugEnabled;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} if the readout shows each unit's standing orders
     */
    public boolean showsStandingOrders() {
        return standingOrders;
    }

    /**
     * @param shows {@code true} to show each unit's standing orders
     */
    public void setShowsStandingOrders(boolean shows) {
        standingOrders = shows;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} if the readout shows the bot's behaviour settings
     */
    public boolean showsBehaviors() {
        return behaviors;
    }

    /**
     * @param shows {@code true} to show the bot's behaviour settings
     */
    public void setShowsBehaviors(boolean shows) {
        behaviors = shows;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return {@code true} if any part is on
     */
    public boolean showsAny() {
        return showsPlan() || standingOrders || behaviors;
    }

    /**
     * @param listener called after a part is turned on or off
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }
}
