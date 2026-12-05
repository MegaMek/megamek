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
package megamek.server.commands;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import megamek.MMConstants;
import megamek.client.ui.Messages;
import megamek.server.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code /save}: names with folders are passed on, names leaving the savegames folder are refused.
 */
class SaveGameCommandTest {

    private static final int CONNECTION = 0;

    private Server server;
    private SaveGameCommand command;

    @BeforeEach
    void setUp() {
        server = mock(Server.class);
        command = new SaveGameCommand(server);
    }

    private void run(String commandText) {
        command.run(CONNECTION, commandText.substring(1).split(" "));
    }

    @Test
    void aNameWithFoldersIsSaved() {
        run("/save my campaign\\turn3");

        verify(server).saveGame("my campaign/turn3");
    }

    @Test
    void noNameUsesTheDefault() {
        run("/save");

        verify(server).saveGame(MMConstants.DEFAULT_SAVEGAME_NAME);
    }

    @Test
    void namesLeadingOutsideTheDirectoryAreRefused() {
        run("/save ../elsewhere");

        verify(server, never()).saveGame(anyString());
        verify(server).sendServerChat(CONNECTION, Messages.getString("SaveGameCommand.outsideDirectory", "../elsewhere"));
    }
}
