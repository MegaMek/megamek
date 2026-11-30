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

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.server.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code /claim}: who may claim which faction, the password, and what everyone is told.
 */
class ClaimCommandTest {

    private static final int CLAIMER = 2;
    private static final int MARIK = 0;
    private static final int KELL = 1;

    private Server server;
    private Game game;
    private Player claimer;
    private ClaimCommand command;

    @BeforeEach
    void setUp() {
        game = spy(new Game());
        Player marik = new Player(MARIK, "Thirtieth Marik Militia");
        marik.setGhost(true);
        Player kell = new Player(KELL, "Kell Hounds, First Battalion");
        game.addPlayer(MARIK, marik);
        game.addPlayer(KELL, kell);
        claimer = new Player(CLAIMER, "Tester");
        game.addPlayer(CLAIMER, claimer);

        server = mock(Server.class);
        when(server.getGame()).thenReturn(game);
        when(server.getPlayer(CLAIMER)).thenReturn(claimer);
        command = new ClaimCommand(server);
    }

    private void run(String commandText) {
        command.run(CLAIMER, commandText.substring(1).split(" "));
    }

    @Test
    void anUnclaimedFactionIsClaimedIgnoringCaseAndAnnounced() {
        when(server.claimPlayer(CLAIMER, MARIK)).thenReturn(true);

        run("/claim thirtieth marik militia");

        verify(server).claimPlayer(CLAIMER, MARIK);
        verify(server).sendServerChat(Messages.getString("ClaimCommand.claimed", "Tester",
              "Thirtieth Marik Militia"));
        verify(server).sendServerChat(MARIK, Messages.getString("ClaimCommand.reconnectHint",
              "Thirtieth Marik Militia"));
    }

    @Test
    void aFactionSomeoneIsPlayingCannotBeClaimed() {
        run("/claim Kell Hounds, First Battalion");

        verify(server, never()).claimPlayer(anyInt(), anyInt());
        verify(server).sendServerChat(CLAIMER, Messages.getString("ClaimCommand.alreadyPlayed",
              "Kell Hounds, First Battalion"));
    }

    @Test
    void aPlayerWithUnitsCannotClaim() {
        doReturn(3).when(game).getEntitiesOwnedBy(claimer);

        run("/claim Thirtieth Marik Militia");

        verify(server, never()).claimPlayer(anyInt(), anyInt());
        verify(server).sendServerChat(CLAIMER, Messages.getString("ClaimCommand.hasUnits"));
    }

    @Test
    void anUnknownNameListsTheUnclaimedFactions() {
        run("/claim Davion");

        verify(server).sendServerChat(CLAIMER, Messages.getString("ClaimCommand.notFound", "Davion",
              "Thirtieth Marik Militia"));
        verify(server, never()).sendServerChat(anyString());
    }

    @Test
    void aPasswordedServerNeedsThePassword() {
        when(server.isPassworded()).thenReturn(true);
        when(server.isPassword("secret")).thenReturn(true);
        when(server.claimPlayer(CLAIMER, MARIK)).thenReturn(true);

        run("/claim Thirtieth Marik Militia");
        verify(server, never()).claimPlayer(anyInt(), anyInt());

        run("/claim Thirtieth Marik Militia secret");
        verify(server).claimPlayer(CLAIMER, MARIK);
    }

    @Test
    void aFailedClaimIsReportedToTheClaimerOnly() {
        when(server.claimPlayer(CLAIMER, MARIK)).thenReturn(false);

        run("/claim Thirtieth Marik Militia");

        verify(server).sendServerChat(CLAIMER, Messages.getString("ClaimCommand.failed", "Thirtieth Marik Militia"));
        verify(server, never()).sendServerChat(anyString());
    }

    @Test
    void claimOnItsOwnListsTheUnclaimedFactionsWithoutAPassword() {
        when(server.isPassworded()).thenReturn(true);

        run("/claim");

        verify(server).sendServerChat(CLAIMER, Messages.getString("ClaimCommand.noName", "Thirtieth Marik Militia"));
        verify(server, never()).claimPlayer(anyInt(), anyInt());
    }
}
