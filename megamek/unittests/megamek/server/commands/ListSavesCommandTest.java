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

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.io.IOException;

import megamek.client.ui.Messages;
import megamek.server.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;

/**
 * Tests {@code /listSaves}: the list goes only to the player who asked.
 */
class ListSavesCommandTest {

    private static final int CONNECTION = 3;

    @TempDir
    File directory;

    private Server server;

    @BeforeEach
    void setUp() {
        server = mock(Server.class);
    }

    @Test
    void savesAreListedSortedToTheSenderOnly() throws IOException {
        assertTrue(new File(directory, "zulu.sav.gz").createNewFile());
        assertTrue(new File(directory, "alpha.sav").createNewFile());

        new ListSavesCommand(server, directory).run(CONNECTION, new String[] { "listSaves" });

        InOrder order = inOrder(server);
        order.verify(server).sendServerChat(CONNECTION, Messages.getString("ListSavesCommand.header", 2, 0));
        order.verify(server).sendServerChat(CONNECTION, "  alpha.sav");
        order.verify(server).sendServerChat(CONNECTION, "  zulu.sav.gz");
        order.verify(server).sendServerChat(CONNECTION, Messages.getString("ListSavesCommand.hint"));
        verify(server, never()).sendServerChat(anyString());
    }

    @Test
    void anEmptyDirectorySaysSo() {
        new ListSavesCommand(server, directory).run(CONNECTION, new String[] { "listSaves" });

        verify(server).sendServerChat(CONNECTION, Messages.getString("ListSavesCommand.none"));
    }

    @Test
    void aMissingDirectorySaysSo() {
        File missing = new File(directory, "missing");

        new ListSavesCommand(server, missing).run(CONNECTION, new String[] { "listSaves" });

        verify(server).sendServerChat(CONNECTION,
              Messages.getString("ListSavesCommand.noDirectory", missing.getAbsolutePath()));
    }

    @Test
    void foldersAreListedBeforeSavesAndCanBeOpened() throws IOException {
        File campaign = new File(directory, "campaign");
        assertTrue(campaign.mkdir());
        assertTrue(new File(campaign, "turn3.sav.gz").createNewFile());
        assertTrue(new File(campaign, "old").mkdir());
        assertTrue(new File(directory, "single.sav.gz").createNewFile());

        new ListSavesCommand(server, directory).run(CONNECTION, new String[] { "listSaves" });
        new ListSavesCommand(server, directory).run(CONNECTION, new String[] { "listSaves", "campaign" });

        InOrder order = inOrder(server);
        order.verify(server).sendServerChat(CONNECTION, "  campaign/");
        order.verify(server).sendServerChat(CONNECTION, "  single.sav.gz");
        order.verify(server).sendServerChat(CONNECTION,
              Messages.getString("ListSavesCommand.folderHeader", "campaign/", 1, 1));
        order.verify(server).sendServerChat(CONNECTION, "  campaign/old/");
        order.verify(server).sendServerChat(CONNECTION, "  campaign/turn3.sav.gz");
    }

    @Test
    void foldersOutsideTheDirectoryAreRefused() {
        new ListSavesCommand(server, directory).run(CONNECTION, new String[] { "listSaves", ".." });

        verify(server).sendServerChat(CONNECTION, Messages.getString("ListSavesCommand.outsideDirectory", ".."));
    }

    @Test
    void theCurrentFolderListsTheTopFolder() throws IOException {
        assertTrue(new File(directory, "game.sav.gz").createNewFile());

        new ListSavesCommand(server, directory).run(CONNECTION, new String[] { "listSaves", "." });

        verify(server).sendServerChat(CONNECTION, Messages.getString("ListSavesCommand.header", 1, 0));
        verify(server).sendServerChat(CONNECTION, "  game.sav.gz");
    }
}
