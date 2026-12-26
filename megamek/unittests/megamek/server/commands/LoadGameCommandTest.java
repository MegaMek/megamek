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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.server.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests {@code /load}: how the file name is resolved and what the players are told.
 */
class LoadGameCommandTest {

    private static final int CONNECTION = 0;
    private static final String PLAYER_NAME = "Davion Guards";

    @TempDir
    File directory;

    private Server server;
    private LoadGameCommand command;

    @BeforeEach
    void setUp() {
        Game game = new Game();
        Player player = new Player(CONNECTION, PLAYER_NAME);
        game.addPlayer(CONNECTION, player);
        server = mock(Server.class);
        when(server.getGame()).thenReturn(game);
        when(server.getPlayer(CONNECTION)).thenReturn(player);
        command = new LoadGameCommand(server, directory);
    }

    private void run(String commandText) {
        command.run(CONNECTION, commandText.substring(1).split(" "));
    }

    private File create(String name) throws IOException {
        File file = new File(directory, name);
        File folder = file.getParentFile();
        assertTrue(folder.isDirectory() || folder.mkdirs());
        assertTrue(file.createNewFile());
        // lookups return canonical files; temp directories can sit behind a link (e.g. /var on macOS)
        return file.getCanonicalFile();
    }

    @Test
    void anUncompressedSaveCanBeLoaded() throws IOException {
        File save = create("campaign.sav");
        when(server.loadGame(save, false)).thenReturn(true);

        run("/load campaign.sav");

        verify(server).loadGame(save, false);
        verify(server).sendServerChat(Messages.getString("LoadGameCommand.loaded", PLAYER_NAME, "campaign.sav"));
    }

    @Test
    void theExtensionIsOptional() throws IOException {
        File save = create("campaign.sav.gz");
        when(server.loadGame(save, false)).thenReturn(true);

        run("/load campaign");

        verify(server).loadGame(save, false);
    }

    @Test
    void namesWithSpacesAreJoined() throws IOException {
        File save = create("my campaign.sav.gz");
        when(server.loadGame(save, false)).thenReturn(true);

        run("/load my campaign");

        verify(server).loadGame(save, false);
    }

    @Test
    void aMissingSaveIsReportedToTheSenderOnly() {
        run("/load nothing");

        verify(server, never()).loadGame(any(File.class), anyBoolean());
        verify(server).sendServerChat(CONNECTION, Messages.getString("LoadGameCommand.notFound", "nothing"));
        verify(server, never()).sendServerChat(anyString());
    }

    @Test
    void aFailedLoadIsNotAnnouncedAsLoaded() throws IOException {
        File save = create("broken.sav.gz");
        when(server.loadGame(save, false)).thenReturn(false);

        run("/load broken");

        verify(server).sendServerChat(CONNECTION, Messages.getString("LoadGameCommand.failed", "broken.sav.gz"));
        verify(server, never()).sendServerChat(anyString());
        verify(server, never()).remapConnIds(any(), any());
    }

    @Test
    void namesLeadingOutsideTheDirectoryAreRefused() {
        run("/load ../campaign");

        verify(server, never()).loadGame(any(File.class), anyBoolean());
        verify(server).sendServerChat(eq(CONNECTION),
              eq(Messages.getString("LoadGameCommand.outsideDirectory", "../campaign")));
    }

    @Test
    void savesInFoldersCanBeLoaded() throws IOException {
        File save = create("campaign/turn3.sav.gz");
        when(server.loadGame(save, false)).thenReturn(true);

        run("/load campaign/turn3");

        verify(server).loadGame(save, false);
        verify(server).sendServerChat(
              Messages.getString("LoadGameCommand.loaded", PLAYER_NAME, "campaign/turn3.sav.gz"));
    }

    @Test
    void aPasswordedServerNeedsThePasswordAtTheEnd() throws IOException {
        File save = create("campaign.sav.gz");
        when(server.isPassworded()).thenReturn(true);
        when(server.isPassword("secret")).thenReturn(true);
        when(server.loadGame(save, false)).thenReturn(true);

        run("/load campaign secret");

        verify(server).loadGame(save, false);
    }

    @Test
    void theServerAdminNeedsNoPasswordButMayStillTypeIt() throws IOException {
        File save = create("campaign.sav.gz");
        when(server.isPassworded()).thenReturn(true);
        when(server.isPassword("secret")).thenReturn(true);
        when(server.isAdmin(CONNECTION)).thenReturn(true);
        when(server.loadGame(save, false)).thenReturn(true);

        run("/load campaign");
        run("/load campaign secret");

        verify(server, times(2)).loadGame(save, false);
    }

    @Test
    void aWrongOrMissingPasswordIsRefused() throws IOException {
        create("campaign.sav.gz");
        when(server.isPassworded()).thenReturn(true);
        when(server.isPassword("secret")).thenReturn(true);

        run("/load campaign");
        run("/load campaign wrong");

        verify(server, never()).loadGame(any(File.class), anyBoolean());
        verify(server, times(2)).sendServerChat(CONNECTION,
              Messages.getString("ServerCommand.passwordRequired", Messages.getString("LoadGameCommand.usage")));
    }

    @Test
    void aNameIsRequired() {
        run("/load");

        verify(server).sendServerChat(CONNECTION, Messages.getString("LoadGameCommand.noName"));
    }

    @Test
    void quotesAroundTheNameAreIgnored() throws IOException {
        File save = create("my campaign.sav.gz");
        when(server.loadGame(save, false)).thenReturn(true);

        run("/load \"my campaign\"");

        verify(server).loadGame(save, false);
    }
}
