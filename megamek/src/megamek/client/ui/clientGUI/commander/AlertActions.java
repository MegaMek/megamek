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

import jakarta.annotation.Nullable;

/**
 * What the commander can do from an alert, in the list, a toast or a key; the Commander window supplies it.
 */
public interface AlertActions {
    /**
     * Shows the alert's unit: the map centres on it and, if it is the player's, selects it.
     *
     * @param event the alert
     */
    void goTo(CommanderEvents.Event event);

    /**
     * @param event the alert, seen
     */
    void acknowledge(CommanderEvents.Event event);

    /**
     * @param event the alert, acknowledged and now taken out of the list
     */
    default void dismiss(CommanderEvents.Event event) {}

    /**
     * Does what the alert offers.
     *
     * @param event  the alert
     * @param remedy what to do
     */
    void remedy(CommanderEvents.Event event, CommanderEvents.Remedy remedy);

    /**
     * @param unitId the unit of the alert under the mouse, highlighted on the map, or {@code null}
     */
    void highlight(@Nullable Integer unitId);
}
