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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.game.IGame;
import megamek.common.net.AdminLoginProof;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.server.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Tests the admin packet handler: who gets a password change challenge, and what a player hears when the change is
 * refused or logs them out.
 */
class AdminLoginHandlerTest {
    private static final int OWNER = 1;
    private static final int INTRUDER = 2;
    private static final String ADDRESS = "/203.0.113.7";

    private Server server;
    private AdminAccess access;
    private AdminLoginHandler handler;

    @BeforeEach
    void setUp() {
        server = mock(Server.class);
        IGame game = mock(IGame.class);
        Player owner = new Player(OWNER, "Hammer");
        Player intruder = new Player(INTRUDER, "Stranger");
        when(server.getGame()).thenReturn(game);
        when(game.getPlayersList()).thenReturn(List.of(owner, intruder));
        when(server.getPlayer(OWNER)).thenReturn(owner);
        when(server.getPlayer(INTRUDER)).thenReturn(intruder);
        access = new AdminAccess(new AdminAccess.KeyStore() {
            private Optional<MasterPasswordKey> saved = Optional.empty();

            @Override
            public Optional<MasterPasswordKey> read() {
                return saved;
            }

            @Override
            public void write(MasterPasswordKey key) throws IOException {
                saved = Optional.of(key);
            }
        }, System::currentTimeMillis);
        handler = new AdminLoginHandler(server, access);
    }

    /** Logs a connection in with the default password, the way the client answers. */
    private void logInWithDefault(int connId) {
        AdminAccess.Challenge challenge = access.challenge(connId, ADDRESS).orElseThrow();
        String answer = AdminLoginProof.answerFromPassword(AdminLoginProof.DEFAULT_PASSWORD.toCharArray(),
              challenge.salt(), challenge.iterations(), challenge.challenge());
        handler.login(connId, ADDRESS, answer);
    }

    private static boolean isCommand(Packet packet, PacketCommand command) {
        return (packet != null) && (packet.command() == command);
    }

    @Test
    void someoneWhoIsNotAdminGetsNoChangeChallenge() {
        handler.requestChange(INTRUDER, ADDRESS);

        verify(server, never()).send(anyInt(),
              argThat(packet -> isCommand(packet, PacketCommand.ADMIN_PASSWORD_CHANGE_CHALLENGE)));
        verify(server).sendServerChat(INTRUDER, Messages.getString("AdminLogin.changeNotAdmin"));
    }

    @Test
    void theAdminGetsAChangeChallenge() {
        logInWithDefault(OWNER);

        handler.requestChange(OWNER, ADDRESS);

        verify(server).send(eq(OWNER),
              argThat(packet -> isCommand(packet, PacketCommand.ADMIN_PASSWORD_CHANGE_CHALLENGE)));
    }

    @Test
    void loggingInWithTheDefaultWarnsTheAdmin() {
        logInWithDefault(OWNER);

        verify(server).sendServerChat(OWNER, Messages.getString("AdminLogin.usingDefault",
              AdminLoginProof.DEFAULT_PASSWORD));
    }

    @Test
    void aChangeTellsTheOtherAdminTheyAreLoggedOut() {
        logInWithDefault(OWNER);
        logInWithDefault(INTRUDER);
        handler.requestChange(OWNER, ADDRESS);
        ArgumentCaptor<Packet> sent = ArgumentCaptor.forClass(Packet.class);
        verify(server, atLeastOnce()).send(eq(OWNER), sent.capture());
        Packet challengePacket = null;
        for (Packet packet : sent.getAllValues()) {
            if (isCommand(packet, PacketCommand.ADMIN_PASSWORD_CHANGE_CHALLENGE)) {
                challengePacket = packet;
            }
        }
        assertNotNull(challengePacket);

        handler.change(OWNER, ADDRESS, sealFromPackets(challengePacket, "Brand-New-Master"));

        assertTrue(access.isAdmin(OWNER));
        assertFalse(access.isAdmin(INTRUDER));
        verify(server).sendServerChat(INTRUDER, Messages.getString("AdminLogin.loggedOutByChange"));
        verify(server).sendServerChat(OWNER, Messages.getString("AdminLogin.changed"));
    }

    /** Answers a change challenge packet the way the client does, from the default and the new password. */
    private static String sealFromPackets(Packet challengePacket, String newPassword) {
        try {
            byte[] currentSalt = AdminLoginProof.decode(challengePacket.getStringValue(0));
            int currentIterations = challengePacket.getIntValue(1);
            byte[] newKeySalt = AdminLoginProof.decode(challengePacket.getStringValue(2));
            int newIterations = challengePacket.getIntValue(3);
            byte[] challenge = AdminLoginProof.decode(challengePacket.getStringValue(4));
            byte[] currentKey = AdminLoginProof.deriveKey(AdminLoginProof.DEFAULT_PASSWORD.toCharArray(), currentSalt,
                  currentIterations);
            byte[] newKey = AdminLoginProof.deriveKey(newPassword.toCharArray(), newKeySalt, newIterations);
            return AdminLoginProof.seal(AdminLoginProof.changeSealKey(currentKey, challenge), challenge, newKey);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
