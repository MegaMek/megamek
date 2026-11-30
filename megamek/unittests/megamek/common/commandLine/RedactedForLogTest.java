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

import org.junit.jupiter.api.Test;

/**
 * Passwords given on the command line must never reach the log files.
 */
class RedactedForLogTest {

    @Test
    void passwordValuesAreRedacted() {
        String logged = ClientServerCommandLineParser.redactedForLog("-port", "2346", "-password", "Pw-Secret-9",
              "-MASTER_PASSWORD", "owner-only", "game.sav.gz");

        assertEquals("[-port, 2346, -password, <redacted>, -MASTER_PASSWORD, <redacted>, game.sav.gz]", logged);
        assertFalse(logged.contains("Pw-Secret-9"));
        assertFalse(logged.contains("owner-only"));
    }

    @Test
    void otherArgumentsAndAFilePathAreKept() {
        assertEquals("[-master_password_file, /srv/mm/master.txt, -password]",
              ClientServerCommandLineParser.redactedForLog("-master_password_file", "/srv/mm/master.txt",
                    "-password"));
    }
}
