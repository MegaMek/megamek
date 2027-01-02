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
package megamek.client.ui.panels.phaseDisplay.lobby;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.SwingUtilities;

import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.units.Crew;
import megamek.common.units.Entity;

/**
 * Has the pictures of built portraits drawn in the background, so that the lobby does not stop while a large force gets
 * new faces. Must only be used on the event thread.
 */
class LobbyPortraitLoader {
    private final Runnable refresh;

    /**
     * The portraits asked for so far. Each is only asked for once: if Java drops a picture from memory, or it cannot be
     * drawn, refreshing the lobby again and again would not help.
     */
    private final Set<Portrait> requested = new HashSet<>();

    /**
     * @param refresh shows the units again once the pictures are ready
     */
    LobbyPortraitLoader(Runnable refresh) {
        this.refresh = refresh;
    }

    /**
     * Starts drawing the portraits of the given units that have not been drawn yet.
     *
     * @param entities the units that are about to be shown
     */
    void load(Collection<Entity> entities) {
        List<Portrait> portraits = new ArrayList<>();
        for (Entity entity : entities) {
            Crew crew = entity.getCrew();
            for (int slot = 0; slot < crew.getSlotCount(); slot++) {
                Portrait portrait = crew.getPortrait(slot);
                if (BuiltPortraits.isBuilt(portrait) && requested.add(portrait)) {
                    portraits.add(portrait);
                }
            }
        }
        if (!portraits.isEmpty()) {
            BuiltPortraits.prepare(portraits, () -> SwingUtilities.invokeLater(refresh));
        }
    }
}
