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
package megamek.server.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import megamek.common.net.AdminLoginProof;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests the master password key, its file and the {@code -set_master_password} setup: the password itself is never
 * stored, the file is readable by its owner only, and the setup asks twice and treats blank as "no master password".
 */
class MasterPasswordFileTest {
    private static final String MASTER = "Owner-Only-1949";

    @TempDir
    Path directory;

    @Test
    void theFileHoldsAKeyNotThePassword() throws IOException {
        Path file = directory.resolve("master_password.key");
        MasterPasswordKey key = MasterPasswordKey.fromPassword(MASTER.toCharArray());

        MasterPasswordFile.write(file, key);

        String content = Files.readString(file, StandardCharsets.UTF_8);
        assertFalse(content.contains(MASTER));
        assertTrue(content.startsWith("pbkdf2-sha256$" + AdminLoginProof.ITERATIONS + "$"));
        assertEquals(key, MasterPasswordFile.read(file).orElseThrow());
    }

    @Test
    void onlyTheOwnerCanReadTheFile() throws IOException {
        Path file = directory.resolve("master_password.key");
        MasterPasswordFile.write(file, MasterPasswordKey.fromPassword(MASTER.toCharArray()));

        PosixFileAttributeView posix = Files.getFileAttributeView(file, PosixFileAttributeView.class);
        if (posix != null) {
            assertEquals("rw-------", PosixFilePermissions.toString(posix.readAttributes().permissions()));
            return;
        }
        AclFileAttributeView acl = Files.getFileAttributeView(file, AclFileAttributeView.class);
        List<AclEntry> entries = acl.getAcl();
        assertEquals(1, entries.size());
        assertEquals(Files.getOwner(file), entries.get(0).principal());
    }

    @Test
    void noFileMeansNoMasterPasswordAndABrokenFileIsRefused() throws IOException {
        assertTrue(MasterPasswordFile.read(directory.resolve("missing.key")).isEmpty());

        Path broken = directory.resolve("broken.key");
        Files.writeString(broken, "Owner-Only-1949\n");
        assertThrows(IllegalArgumentException.class, () -> MasterPasswordFile.read(broken));
    }

    @Test
    void aKeyFileWithTooFewRoundsIsRefused() {
        MasterPasswordKey key = MasterPasswordKey.fromPassword(MASTER.toCharArray());
        String weakened = key.toLine().replace("$" + AdminLoginProof.ITERATIONS + "$", "$1000$");

        assertThrows(IllegalArgumentException.class, () -> MasterPasswordKey.parse(weakened));
    }

    @Test
    void theKeyNeverShowsInALogLine() {
        assertEquals("MasterPasswordKey[redacted]", MasterPasswordKey.fromPassword(MASTER.toCharArray()).toString());
    }

    /** Feeds typed lines to the setup and collects what it prints. */
    private static final class ScriptedTerminal implements MasterPasswordSetup.Terminal {
        private final Deque<String> typed = new ArrayDeque<>();
        private final StringWriter printed = new StringWriter();
        private final PrintWriter writer = new PrintWriter(printed);
        private final List<Boolean> hiddenPrompts = new ArrayList<>();

        ScriptedTerminal(String... lines) {
            typed.addAll(List.of(lines));
        }

        @Override
        public char[] read(String prompt, boolean hidden) {
            hiddenPrompts.add(hidden);
            String line = typed.poll();
            return (line == null) ? null : line.toCharArray();
        }

        @Override
        public PrintWriter writer() {
            return writer;
        }
    }

    @Test
    void theSetupSavesThePasswordWhenBothEntriesMatch() throws IOException {
        Path file = directory.resolve("master_password.key");
        ScriptedTerminal terminal = new ScriptedTerminal("", MASTER, MASTER);

        assertEquals(0, MasterPasswordSetup.run(file, terminal));

        assertTrue(MasterPasswordFile.read(file).isPresent());
        AdminAccess access = new AdminAccess(MasterPasswordFile.store(file), () -> 0L);
        assertFalse(access.isDefaultPassword());
        AdminAccess.Challenge challenge = access.challenge(1, "/127.0.0.1").orElseThrow();
        byte[] answer = AdminLoginProof.decode(AdminLoginProof.answerFromPassword(MASTER.toCharArray(),
              challenge.salt(), challenge.iterations(), challenge.challenge()));
        assertEquals(AdminAccess.Result.ACCEPTED, access.login(1, "/127.0.0.1", answer));
        // the password is typed hidden unless the owner asked to see it
        assertEquals(List.of(false, true, true), terminal.hiddenPrompts);
    }

    @Test
    void theSetupShowsThePasswordWhenAsked() {
        ScriptedTerminal terminal = new ScriptedTerminal("y", MASTER, MASTER);

        assertEquals(0, MasterPasswordSetup.run(directory.resolve("master_password.key"), terminal));

        assertEquals(List.of(false, false, false), terminal.hiddenPrompts);
    }

    @Test
    void entriesThatDoNotMatchChangeNothing() throws IOException {
        Path file = directory.resolve("master_password.key");

        assertEquals(1, MasterPasswordSetup.run(file, new ScriptedTerminal("", MASTER, "Owner-Only-1950")));

        assertFalse(Files.exists(file));
    }

    @Test
    void aShortPasswordIsRefused() {
        Path file = directory.resolve("master_password.key");

        assertEquals(1, MasterPasswordSetup.run(file, new ScriptedTerminal("", "short", "short")));

        assertFalse(Files.exists(file));
    }

    @Test
    void theDefaultPasswordIsRefused() {
        Path file = directory.resolve("master_password.key");
        String typed = AdminLoginProof.DEFAULT_PASSWORD.toUpperCase(Locale.ROOT);

        assertEquals(1, MasterPasswordSetup.run(file, new ScriptedTerminal("", typed, typed)));

        assertFalse(Files.exists(file));
    }

    @Test
    void blankEntriesGoBackToTheDefaultPassword() throws IOException {
        Path file = directory.resolve("master_password.key");
        MasterPasswordFile.write(file, MasterPasswordKey.fromPassword(MASTER.toCharArray()));

        assertEquals(0, MasterPasswordSetup.run(file, new ScriptedTerminal("", "", "")));

        assertFalse(Files.exists(file));
    }
}
