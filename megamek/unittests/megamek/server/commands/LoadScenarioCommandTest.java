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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.game.IGame;
import megamek.server.Server;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests {@code /loadScenario}: finding the scenario, the password, and what the players are told. Starting a real
 * scenario is covered by the scenario loader's own tests.
 */
class LoadScenarioCommandTest {

    private static final int CONNECTION = 0;

    @TempDir
    File directory;

    private Server server;
    private LoadScenarioCommand command;

    @BeforeEach
    void setUp() {
        Game game = new Game();
        Player player = new Player(CONNECTION, "Davion Guards");
        game.addPlayer(CONNECTION, player);
        server = mock(Server.class);
        when(server.getGame()).thenReturn(game);
        when(server.getPlayer(CONNECTION)).thenReturn(player);
        command = new LoadScenarioCommand(server, mock(TWGameManager.class), directory);
    }

    private void run(String commandText) {
        command.run(CONNECTION, commandText.substring(1).split(" "));
    }

    @Test
    void aMissingScenarioIsReportedToTheSenderOnly() {
        run("/loadScenario Nothing");

        verify(server).sendServerChat(CONNECTION, Messages.getString("LoadScenarioCommand.notFound", "Nothing"));
        verify(server, never()).sendServerChat(anyString());
        verify(server, never()).setGame(any(IGame.class));
    }

    @Test
    void anAmbiguousNameListsTheChoices() throws IOException {
        assertTrue(new File(directory, "A").mkdir());
        assertTrue(new File(directory, "B").mkdir());
        assertTrue(new File(directory, "A/Duel.mms").createNewFile());
        assertTrue(new File(directory, "B/Duel.mms").createNewFile());

        run("/loadScenario Duel");

        verify(server).sendServerChat(CONNECTION, Messages.getString("LoadScenarioCommand.ambiguous", "Duel"));
        verify(server).sendServerChat(CONNECTION, "  A/Duel.mms");
        verify(server).sendServerChat(CONNECTION, "  B/Duel.mms");
    }

    @Test
    void aBrokenScenarioIsReportedAndTheGameIsKept() throws IOException {
        Files.writeString(new File(directory, "Broken.mms").toPath(), "this is not a scenario");

        run("/loadScenario Broken");

        verify(server).sendServerChat(eq(CONNECTION), argThat((String message) -> message.startsWith(
              Messages.getString("LoadScenarioCommand.failed", "Broken.mms", "").trim())));
        verify(server, never()).remapConnIds(any(), any());
        verify(server, never()).sendServerChat(anyString());
    }

    @Test
    void aPasswordedServerRefusesAMissingPassword() throws IOException {
        assertTrue(new File(directory, "Duel.mms").createNewFile());
        when(server.isPassworded()).thenReturn(true);
        when(server.isPassword("secret")).thenReturn(true);

        run("/loadScenario Duel");

        verify(server).sendServerChat(CONNECTION, Messages.getString("ServerCommand.passwordRequired",
              Messages.getString("LoadScenarioCommand.usage")));
        verify(server, never()).setGame(any(IGame.class));
    }

    @Test
    void namesLeadingOutsideTheDirectoryAreRefused() {
        run("/loadScenario ../Duel");

        verify(server).sendServerChat(CONNECTION,
              Messages.getString("LoadScenarioCommand.outsideDirectory", "../Duel"));
    }
}
