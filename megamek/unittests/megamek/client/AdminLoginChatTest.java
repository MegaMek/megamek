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
package megamek.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The client must recognise {@code /admin} lines, which hold the master password, so they are never sent as chat or
 * kept in a chat box's history.
 */
class AdminLoginChatTest {

    @Test
    void adminLinesAreRecognisedInAnyCase() {
        assertTrue(AbstractClient.isAdminLogin("/admin Owner-Only-1949"));
        assertTrue(AbstractClient.isAdminLogin("  /ADMIN  Owner-Only-1949  "));
        assertTrue(AbstractClient.isAdminLogin("/admin"));
    }

    @Test
    void otherCommandsAndChatAreNot() {
        assertFalse(AbstractClient.isAdminLogin("/administrator"));
        assertFalse(AbstractClient.isAdminLogin("/serverPassword set mekwarrior"));
        assertFalse(AbstractClient.isAdminLogin("I am the /admin here"));
        assertFalse(AbstractClient.isAdminLogin(null));
    }
}
