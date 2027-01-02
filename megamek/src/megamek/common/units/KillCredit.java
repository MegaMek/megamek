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
package megamek.common.units;

import jakarta.annotation.Nullable;
import megamek.common.loaders.MULParser;

/**
 * A unit lost in battle and the unit credited with destroying it. Names are for display only: two units in the same
 * battle can share one, so a victim is identified by its game ID.
 *
 * @param victimId   the victim's game ID, or {@link Entity#NONE} for results saved before the ID was recorded
 * @param victimName the victim's display name
 * @param killerId   the killer's external ID, or {@link MULParser#VALUE_NONE} if nobody gets the credit
 */
public record KillCredit(int victimId, String victimName, String killerId) {

    /**
     * @param killer the unit that destroyed the victim, or {@code null} if there is none. A killer without an external
     *               ID can't be credited.
     */
    public static KillCredit of(Entity victim, @Nullable Entity killer) {
        boolean creditable = (killer != null) && !killer.getExternalIdAsString().equals("-1");
        return new KillCredit(victim.getId(),
              victim.getDisplayName(),
              creditable ? killer.getExternalIdAsString() : MULParser.VALUE_NONE);
    }

    /**
     * @return {@code true} if both credits are for the same unit. Without IDs, the name is all there is to compare.
     */
    public boolean isSameVictimAs(KillCredit other) {
        return (victimId == other.victimId) &&
                     ((victimId != Entity.NONE) || victimName.equals(other.victimName));
    }
}
