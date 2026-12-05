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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.server.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link ServerPasswordCommand}: only the logged-in server admin may set, change or remove the server password.
 */
class ServerPasswordCommandTest {
    private static final int CONNECTION = 1;

    private Server server;
    private ServerPasswordCommand command;

    @BeforeEach
    void setUp() {
        server = mock(Server.class);
        when(server.getPlayer(CONNECTION)).thenReturn(new Player(CONNECTION, "Owner"));
        when(server.hasMasterPassword()).thenReturn(true);
        command = new ServerPasswordCommand(server);
    }

    private void run(String commandText) {
        command.run(CONNECTION, commandText.substring(1).split(" "));
    }

    @Test
    void theAdminSetsANewServerPasswordWithoutShowingItToOthers() {
        when(server.isAdmin(CONNECTION)).thenReturn(true);

        run("/serverPassword set mekwarrior");

        verify(server).setPassword("mekwarrior");
        verify(server).sendServerChat(Messages.getString("ServerPasswordCommand.changed"));
        verify(server).sendServerChat(CONNECTION, Messages.getString("ServerPasswordCommand.changedPrivate"));
    }

    @Test
    void theAdminRemovesTheServerPassword() {
        when(server.isAdmin(CONNECTION)).thenReturn(true);

        run("/serverPassword remove");

        verify(server).setPassword(null);
        verify(server).sendServerChat(Messages.getString("ServerPasswordCommand.removed"));
    }

    @Test
    void someoneWhoIsNotAdminChangesNothing() {
        when(server.isAdmin(CONNECTION)).thenReturn(false);

        run("/serverPassword set mekwarrior");

        verify(server, never()).setPassword(any());
        verify(server).sendServerChat(CONNECTION, Messages.getString("ServerPasswordCommand.notAdmin"));
    }

    @Test
    void withoutAMasterPasswordTheCommandIsUnavailable() {
        when(server.hasMasterPassword()).thenReturn(false);
        when(server.isAdmin(CONNECTION)).thenReturn(false);

        run("/serverPassword remove");

        verify(server, never()).setPassword(any());
        verify(server).sendServerChat(CONNECTION, Messages.getString("ServerPasswordCommand.noMasterPassword"));
    }

    @Test
    void anUnknownActionOrAMissingPasswordShowsTheUsage() {
        when(server.isAdmin(CONNECTION)).thenReturn(true);

        run("/serverPassword change mekwarrior");
        run("/serverPassword set");

        verify(server, never()).setPassword(anyString());
        verify(server, never()).setPassword(null);
        verify(server, times(2))
              .sendServerChat(CONNECTION, Messages.getString("ServerPasswordCommand.usage"));
    }
}
