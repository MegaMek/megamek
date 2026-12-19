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
package megamek.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import megamek.client.ui.Messages;
import megamek.common.net.ScenarioListPacket;
import megamek.common.net.packets.InvalidPacketDataException;
import megamek.server.admin.AdminAccess;
import megamek.server.admin.MasterPasswordKey;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the server password and the admin login hooks on a real {@link Server}.
 */
class ServerPasswordTest {

    private Server server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.die();
        }
    }

    private Server startServer(String password) throws IOException {
        // Port 0 binds an ephemeral port, so the test never collides with a running server
        server = new Server(password, 0, new TWGameManager());
        return server;
    }

    @Test
    void theWelcomeMessageSaysWhetherThereIsAPassword() throws IOException {
        startServer("secret");
        assertEquals(Messages.getString("Server.passwordStatus.set"), server.passwordStatusMessage());

        server.setPassword(null);
        assertEquals(Messages.getString("Server.passwordStatus.none"), server.passwordStatusMessage());
        assertFalse(server.isPassworded());
    }

    @Test
    void thePasswordCanBeChangedWhileRunning() throws IOException {
        startServer(null);
        server.setPassword("newSecret");

        assertTrue(server.isPassworded());
        assertTrue(server.isPassword("newSecret"));
        assertFalse(server.isPassword("other"));
        assertFalse(server.isPassword(null));
    }

    @Test
    void aServerThatIsNotDedicatedHasNoAdminLogin() throws IOException {
        startServer("secret");

        assertFalse(server.hasAdminLogin());
        assertFalse(server.isDefaultAdminPassword());
        assertFalse(server.isAdmin(1));
    }

    @Test
    void theKeyStoreIsAskedAgainSoASavedPasswordAppliesWithoutARestart() throws IOException {
        startServer("secret");
        AtomicReference<Optional<MasterPasswordKey>> savedKey = new AtomicReference<>(Optional.empty());
        server.useAdminLogin(new AdminAccess.KeyStore() {
            @Override
            public Optional<MasterPasswordKey> read() {
                return savedKey.get();
            }

            @Override
            public void write(MasterPasswordKey key) {
                savedKey.set(Optional.of(key));
            }
        });
        assertTrue(server.hasAdminLogin());
        assertTrue(server.isDefaultAdminPassword());

        savedKey.set(Optional.of(MasterPasswordKey.fromPassword("owner-only".toCharArray())));

        assertFalse(server.isDefaultAdminPassword());
    }

    @Test
    void someoneWhoIsNotAdminStillNeedsTheServerPassword() throws IOException {
        startServer("secret");

        assertFalse(server.passwordAccepted(1, "wrong"));
        assertTrue(server.passwordAccepted(1, "secret"));
    }

    @Test
    void theScenarioListAsksForTheServerPasswordOnlyWhenTheServerHasOne() throws IOException,
          InvalidPacketDataException {
        startServer("secret");
        assertTrue(ScenarioListPacket.read(server.scenarioListPacket(1)).passwordNeeded());

        server.setPassword(null);
        assertFalse(ScenarioListPacket.read(server.scenarioListPacket(1)).passwordNeeded());
    }
}
