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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import megamek.client.ui.Messages;
import megamek.common.commandLine.ClientServerCommandLineParser;
import megamek.common.commandLine.MegaMekCommandLineFlag;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests the server password and the server owner's master password on a real {@link Server}, and reading the master
 * password from the dedicated server's command line.
 */
class ServerPasswordTest {

    @TempDir
    File directory;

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
    void theMasterPasswordIsSeparateFromTheServerPassword() throws IOException {
        startServer("secret");
        assertFalse(server.hasMasterPassword());
        assertFalse(server.isMasterPassword("secret"));

        server.setMasterPassword("owner-only");

        assertTrue(server.hasMasterPassword());
        assertTrue(server.isMasterPassword("owner-only"));
        assertFalse(server.isMasterPassword("secret"));
        assertFalse(server.isPassword("owner-only"));
    }

    private static ClientServerCommandLineParser parsed(String... args) throws Exception {
        ClientServerCommandLineParser parser = new ClientServerCommandLineParser(args,
              MegaMekCommandLineFlag.DEDICATED.toString(), true, false, false);
        parser.parse();
        return parser;
    }

    @Test
    void theMasterPasswordIsReadFromTheFirstLineOfItsFile() throws Exception {
        File file = new File(directory, "master.txt");
        Files.writeString(file.toPath(), "  owner-only  \nsecond line\n");

        assertEquals("owner-only", DedicatedServer.readMasterPassword(
              parsed("-master_password_file", file.getAbsolutePath())));
        assertEquals("direct", DedicatedServer.readMasterPassword(parsed("-master_password", "direct")));
    }

    @Test
    void bothMasterPasswordOptionsOrAnEmptyFileAreRefused() throws Exception {
        File empty = new File(directory, "empty.txt");
        Files.writeString(empty.toPath(), "\n");

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
              () -> DedicatedServer.readMasterPassword(parsed("-master_password", "a",
                    "-master_password_file", empty.getAbsolutePath())));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
              () -> DedicatedServer.readMasterPassword(parsed("-master_password_file", empty.getAbsolutePath())));
        org.junit.jupiter.api.Assertions.assertThrows(IOException.class,
              () -> DedicatedServer.readMasterPassword(parsed("-master_password_file",
                    new File(directory, "missing.txt").getAbsolutePath())));
    }
}
