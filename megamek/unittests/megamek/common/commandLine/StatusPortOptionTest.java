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

package megamek.common.commandLine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;

import org.junit.jupiter.api.Test;

class StatusPortOptionTest {

    private static ClientServerCommandLineParser dedicatedParser(String... args) {
        return new ClientServerCommandLineParser(args, "-dedicated", true, false, false);
    }

    @Test
    void statusPortIsOffWhenNotGiven() throws Exception {
        ClientServerCommandLineParser parser = dedicatedParser("-port", "2346");
        parser.parse();
        assertNull(parser.getStatusAddress());
    }

    @Test
    void statusPortIsReadAlongsideTheGamePort() throws Exception {
        ClientServerCommandLineParser parser = dedicatedParser("-port", "2346", "-statusport", "0.0.0.0:2347");
        parser.parse();

        InetSocketAddress address = parser.getStatusAddress();
        assertEquals(2347, address.getPort());
        assertTrue(address.getAddress().isAnyLocalAddress());
        assertEquals(2346, parser.getPort());
    }

    @Test
    void resolverCarriesTheStatusAddress() {
        ClientServerCommandLineParser parser = dedicatedParser("-statusport", "2347");
        ClientServerCommandLineParser.Resolver resolver = parser.getResolver(null, 2346, null, null);

        assertEquals(2347, resolver.statusAddress.getPort());
        assertTrue(resolver.statusAddress.getAddress().isLoopbackAddress());
    }

    @Test
    void badStatusPortIsAParseError() {
        assertThrows(AbstractCommandLineParser.ParseException.class,
              () -> dedicatedParser("-statusport", "abc").parse());
    }

    @Test
    void helpListsStatusPortForDedicatedServersOnly() {
        assertTrue(dedicatedParser().help().contains("-statusport"));
        ClientServerCommandLineParser clientParser = new ClientServerCommandLineParser(new String[0], "-client",
              false, true, false);
        assertFalse(clientParser.help().contains("-statusport"));
    }
}
