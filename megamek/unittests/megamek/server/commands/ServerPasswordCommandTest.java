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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.server.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code /serverPassword}: only the master password can change or remove the server password, wrong guesses
 * are slowed down, and no password is ever echoed in chat.
 */
class ServerPasswordCommandTest {

    private static final int CONNECTION = 1;
    private static final String MASTER = "owner-only";

    private Server server;
    private ServerPasswordCommand command;
    private long nowMillis;

    @BeforeEach
    void setUp() {
        server = mock(Server.class);
        when(server.getPlayer(CONNECTION)).thenReturn(new Player(CONNECTION, "Owner"));
        when(server.hasMasterPassword()).thenReturn(true);
        when(server.isMasterPassword(MASTER)).thenReturn(true);
        nowMillis = 100_000;
        command = new ServerPasswordCommand(server, () -> nowMillis);
    }

    private void run(String commandText) {
        command.run(CONNECTION, commandText.substring(1).split(" "));
    }

    @Test
    void theMasterPasswordRemovesTheServerPassword() {
        run("/serverPassword owner-only remove");

        verify(server).setPassword(null);
        verify(server).sendServerChat(Messages.getString("ServerPasswordCommand.removed"));
    }

    @Test
    void theMasterPasswordSetsANewServerPasswordWithoutShowingIt() {
        run("/serverPassword owner-only set newSecret");

        verify(server).setPassword("newSecret");
        verify(server).sendServerChat(Messages.getString("ServerPasswordCommand.changed"));
        verify(server, never()).sendServerChat(org.mockito.ArgumentMatchers.contains("newSecret"));
        verify(server, never()).sendServerChat(any(Integer.class),
              org.mockito.ArgumentMatchers.contains("newSecret"));
    }

    @Test
    void aWrongMasterPasswordChangesNothingAndMustWaitBeforeTheNextTry() {
        run("/serverPassword guess remove");
        run("/serverPassword owner-only remove");

        verify(server).sendServerChat(CONNECTION, Messages.getString("ServerPasswordCommand.wrongMasterPassword"));
        verify(server).sendServerChat(CONNECTION, Messages.getString("ServerPasswordCommand.wait", 5L));
        verify(server, never()).setPassword(any());
    }

    @Test
    void afterTheWaitTheMasterPasswordWorksAgain() {
        run("/serverPassword guess remove");
        nowMillis += ServerPasswordCommand.RETRY_DELAY_MILLIS;
        run("/serverPassword owner-only remove");

        verify(server).setPassword(null);
    }

    @Test
    void withoutAMasterPasswordTheCommandIsUnavailable() {
        when(server.hasMasterPassword()).thenReturn(false);

        run("/serverPassword anything remove");

        verify(server).sendServerChat(CONNECTION, Messages.getString("ServerPasswordCommand.noMasterPassword"));
        verify(server, never()).isMasterPassword(anyString());
        verify(server, never()).setPassword(any());
    }

    @Test
    void anUnknownActionShowsTheUsage() {
        run("/serverPassword owner-only delete");
        run("/serverPassword owner-only set");

        verify(server, org.mockito.Mockito.times(2)).sendServerChat(CONNECTION,
              Messages.getString("ServerPasswordCommand.usage"));
        verify(server, never()).setPassword(any());
    }
}
