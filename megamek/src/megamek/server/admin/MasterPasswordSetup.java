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

import java.io.Console;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import megamek.client.ui.Messages;
import megamek.common.net.AdminLoginProof;
import megamek.logging.MMLogger;

/**
 * The {@code -set_master_password} setup: asks the server owner for the master password twice in the terminal and
 * saves only its key (see {@link MasterPasswordKey}). Leaving both blank removes it, so the admin password goes back to
 * the default, {@link AdminLoginProof#DEFAULT_PASSWORD}. A running server reads the file at every login, so no restart
 * is needed.
 */
public final class MasterPasswordSetup {
    private static final MMLogger LOGGER = MMLogger.create(MasterPasswordSetup.class);

    /** Shorter master passwords are refused. */
    public static final int MINIMUM_LENGTH = AdminLoginProof.MINIMUM_PASSWORD_LENGTH;

    /** Reads one line from the owner, hidden or shown as typed. */
    public interface Terminal {
        /**
         * @return the typed line, or {@code null} at end of input
         */
        char[] read(String prompt, boolean hidden);

        PrintWriter writer();
    }

    private MasterPasswordSetup() {}

    /**
     * Runs the setup in the program's own terminal.
     *
     * @param path the key file to write
     *
     * @return the exit code: 0 when the master password was saved or removed, 1 otherwise
     */
    public static int runInConsole(Path path) {
        Console console = System.console();
        if (console == null) {
            System.err.println(Messages.getString("MasterPasswordSetup.noTerminal"));
            return 1;
        }
        return run(path, new Terminal() {
            @Override
            public char[] read(String prompt, boolean hidden) {
                if (hidden) {
                    return console.readPassword("%s", prompt);
                }
                String line = console.readLine("%s", prompt);
                return (line == null) ? null : line.toCharArray();
            }

            @Override
            public PrintWriter writer() {
                return console.writer();
            }
        });
    }

    /**
     * @return the exit code: 0 when the master password was saved or removed, 1 otherwise
     */
    static int run(Path path, Terminal terminal) {
        PrintWriter out = terminal.writer();
        out.println(Messages.getString("MasterPasswordSetup.intro", path.toAbsolutePath()));
        char[] showAnswer = terminal.read(Messages.getString("MasterPasswordSetup.askShow") + " ", false);
        boolean hidden = (showAnswer == null) || !new String(showAnswer).trim().toLowerCase(Locale.ROOT).startsWith("y");

        char[] first = terminal.read(Messages.getString("MasterPasswordSetup.askPassword") + " ", hidden);
        char[] second = terminal.read(Messages.getString("MasterPasswordSetup.askAgain") + " ", hidden);
        try {
            if ((first == null) || (second == null)) {
                out.println(Messages.getString("MasterPasswordSetup.nothingChanged"));
                return 1;
            }
            char[] password = trim(first);
            char[] confirmation = trim(second);
            try {
                if (!Arrays.equals(password, confirmation)) {
                    out.println(Messages.getString("MasterPasswordSetup.mismatch"));
                    return 1;
                }
                if (password.length == 0) {
                    boolean removed = MasterPasswordFile.delete(path);
                    LOGGER.info("Master password {} by the setup; the default applies", removed ? "removed" : "left unset");
                    out.println(Messages.getString("MasterPasswordSetup.removed", AdminLoginProof.DEFAULT_PASSWORD));
                    return 0;
                }
                if (password.length < MINIMUM_LENGTH) {
                    out.println(Messages.getString("MasterPasswordSetup.tooShort", MINIMUM_LENGTH));
                    return 1;
                }
                if (AdminLoginProof.isDefaultPassword(password)) {
                    out.println(Messages.getString("MasterPasswordSetup.isDefault",
                          AdminLoginProof.DEFAULT_PASSWORD));
                    return 1;
                }
                MasterPasswordFile.write(path, MasterPasswordKey.fromPassword(password));
                LOGGER.info("Master password set by the setup (key file {})", path.toAbsolutePath());
                out.println(Messages.getString("MasterPasswordSetup.saved", path.toAbsolutePath()));
                return 0;
            } finally {
                Arrays.fill(password, ' ');
                Arrays.fill(confirmation, ' ');
            }
        } catch (IOException exception) {
            LOGGER.error("Could not save the master password key file {}", path.toAbsolutePath(), exception);
            out.println(Messages.getString("MasterPasswordSetup.failed", exception.getMessage()));
            return 1;
        } finally {
            if (first != null) {
                Arrays.fill(first, ' ');
            }
            if (second != null) {
                Arrays.fill(second, ' ');
            }
            out.flush();
        }
    }

    /** Leading and trailing spaces are dropped, the same as for the server password. */
    private static char[] trim(char[] text) {
        int start = 0;
        int end = text.length;
        while ((start < end) && Character.isWhitespace(text[start])) {
            start++;
        }
        while ((end > start) && Character.isWhitespace(text[end - 1])) {
            end--;
        }
        return Arrays.copyOfRange(text, start, end);
    }
}
