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
package megamek.common.net.enums;

import jakarta.annotation.Nullable;

/**
 * What the Game Master or the server admin chose for the force of a player who left mid-game. Sent by name in
 * {@link PacketCommand#PLAYER_LEFT_DECISION}.
 */
public enum PlayerLeftChoice {
    /** A bot takes over the player's force, running inside the server. */
    REPLACE_WITH_BOT,
    /** A connected teammate takes the force at the end of the round. */
    GIVE_TO_TEAMMATE,
    /** Every unit of the force is destroyed where it stands. */
    KILL_IN_PLACE,
    /** Nothing changes; the force waits for the player, and the question can be asked again later. */
    WAIT;

    /**
     * @param name a choice's name as sent in a packet
     *
     * @return the choice, or {@code null} when the name is not one
     */
    public static @Nullable PlayerLeftChoice fromName(@Nullable String name) {
        for (PlayerLeftChoice choice : values()) {
            if (choice.name().equals(name)) {
                return choice;
            }
        }
        return null;
    }
}
