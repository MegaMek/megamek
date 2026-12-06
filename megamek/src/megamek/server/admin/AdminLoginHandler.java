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

import java.util.Optional;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.net.AdminLoginProof;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.logging.MMLogger;
import megamek.server.IGameManager;
import megamek.server.Server;

/**
 * Handles the admin login packets for the {@link Server}: hands out challenges, checks answers, tells the client the
 * result and announces a new admin to everyone. The checks themselves live in {@link AdminAccess}.
 */
public final class AdminLoginHandler {
    private static final MMLogger LOGGER = MMLogger.create(AdminLoginHandler.class);

    private final Server server;
    private final AdminAccess access;

    public AdminLoginHandler(Server server, AdminAccess access) {
        this.server = server;
        this.access = access;
    }

    /**
     * Answers {@link PacketCommand#ADMIN_CHALLENGE_REQUEST}: sends a challenge, or says why there is none.
     *
     * @param address the connection's network address
     */
    public void requestChallenge(int connId, @Nullable String address) {
        if (access.isAdmin(connId)) {
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.alreadyAdmin"));
            return;
        }
        if (!access.hasMasterPassword()) {
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.noMasterPassword"));
            return;
        }
        long secondsLeft = access.secondsLockedOut(address);
        if (secondsLeft > 0) {
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.lockedOut", minutes(secondsLeft)));
            return;
        }
        Optional<AdminAccess.Challenge> challenge = access.challenge(connId, address);
        if (challenge.isEmpty()) {
            sendStatus(connId);
            return;
        }
        server.send(connId, new Packet(PacketCommand.ADMIN_CHALLENGE,
              AdminLoginProof.encode(challenge.get().salt()), challenge.get().iterations(),
              AdminLoginProof.encode(challenge.get().challenge())));
    }

    /**
     * Checks {@link PacketCommand#ADMIN_LOGIN}.
     *
     * @param address the connection's network address
     * @param answer  the Base64 answer from the packet
     */
    public void login(int connId, @Nullable String address, @Nullable Object answer) {
        byte[] answerBytes;
        try {
            answerBytes = (answer instanceof String text) ? AdminLoginProof.decode(text) : new byte[0];
        } catch (IllegalArgumentException exception) {
            answerBytes = new byte[0];
        }
        AdminAccess.Result result = access.login(connId, address, answerBytes);
        String name = playerName(connId);
        switch (result) {
            case ACCEPTED -> {
                LOGGER.info("[Admin] {} (connection {}, {}) logged in as server admin", name, connId, address);
                server.sendServerChat(Messages.getString("AdminLogin.announce", name));
                tellGameManager(connId);
            }
            case WRONG -> {
                LOGGER.warn("[Admin] Wrong master password from {} (connection {}, {})", name, connId, address);
                server.sendServerChat(connId, Messages.getString("AdminLogin.wrong"));
            }
            case LOCKED_OUT -> {
                LOGGER.warn("[Admin] {} is locked out of the admin login after too many wrong master passwords "
                      + "(last try by {}, connection {})", address, name, connId);
                server.sendServerChat(connId, Messages.getString("AdminLogin.lockedOut",
                      minutes(access.secondsLockedOut(address))));
            }
            case NO_CHALLENGE -> server.sendServerChat(connId, Messages.getString("AdminLogin.expired"));
            case NO_MASTER_PASSWORD -> server.sendServerChat(connId, Messages.getString("AdminLogin.noMasterPassword"));
            // a login never gives these; they belong to the setup
            case SETUP_UNAVAILABLE -> server.sendServerChat(connId, Messages.getString("AdminLogin.expired"));
            case SAVE_FAILED -> server.sendServerChat(connId, Messages.getString("AdminLogin.expired"));
        }
        sendStatus(connId);
    }

    /**
     * Answers {@link PacketCommand#ADMIN_SETUP_REQUEST}: sends a setup challenge, or says why there is none.
     *
     * @param address the connection's network address
     */
    public void requestSetup(int connId, @Nullable String address) {
        if (!access.isSetupAvailable()) {
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.setupUnavailable"));
            return;
        }
        long secondsLeft = access.secondsLockedOut(address);
        if (secondsLeft > 0) {
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.lockedOut", minutes(secondsLeft)));
            return;
        }
        Optional<AdminAccess.SetupChallenge> challenge = access.setupChallenge(connId, address);
        if (challenge.isEmpty()) {
            sendStatus(connId);
            return;
        }
        server.send(connId, new Packet(PacketCommand.ADMIN_SETUP_CHALLENGE,
              AdminLoginProof.encode(challenge.get().newKeySalt()), challenge.get().iterations(),
              AdminLoginProof.encode(challenge.get().challenge())));
    }

    /**
     * Checks {@link PacketCommand#ADMIN_SETUP}.
     *
     * @param address the connection's network address
     * @param sealed  the sealed key from the packet
     */
    public void setup(int connId, @Nullable String address, @Nullable Object sealed) {
        AdminAccess.Result result = access.setup(connId, address, (sealed instanceof String text) ? text : null);
        String name = playerName(connId);
        switch (result) {
            case ACCEPTED -> {
                LOGGER.info("[Admin] {} (connection {}, {}) set the master password with the setup code and is now "
                      + "the server admin", name, connId, address);
                server.sendServerChat(Messages.getString("AdminLogin.setupDone", name));
                tellGameManager(connId);
            }
            case WRONG -> {
                LOGGER.warn("[Admin] Wrong setup code from {} (connection {}, {})", name, connId, address);
                server.sendServerChat(connId, Messages.getString("AdminLogin.wrongSetupCode"));
            }
            case LOCKED_OUT -> {
                LOGGER.warn("[Admin] {} is locked out of the admin setup after too many wrong setup codes "
                      + "(last try by {}, connection {})", address, name, connId);
                server.sendServerChat(connId, Messages.getString("AdminLogin.lockedOut",
                      minutes(access.secondsLockedOut(address))));
            }
            case SAVE_FAILED -> {
                LOGGER.error("[Admin] The master password key file could not be saved; setup stays open");
                server.sendServerChat(connId, Messages.getString("AdminLogin.setupFailed"));
            }
            case SETUP_UNAVAILABLE -> server.sendServerChat(connId,
                  Messages.getString("AdminLogin.setupUnavailable"));
            case NO_CHALLENGE -> server.sendServerChat(connId, Messages.getString("AdminLogin.expired"));
            // the setup never gives this; it says SETUP_UNAVAILABLE instead
            case NO_MASTER_PASSWORD -> server.sendServerChat(connId, Messages.getString("AdminLogin.expired"));
        }
        // every client learns that the server now has a master password and no setup
        server.getGame().getPlayersList().forEach(player -> sendStatus(player.getId()));
    }

    /**
     * Ends admin rights for a connection that closed.
     */
    public void connectionClosed(int connId) {
        if (access.remove(connId)) {
            LOGGER.info("[Admin] the admin on connection {} disconnected", connId);
        }
    }

    /**
     * Tells one client whether it is admin and whether the server has a master password.
     */
    public void sendStatus(int connId) {
        server.send(connId, new Packet(PacketCommand.ADMIN_STATUS, access.isAdmin(connId),
              access.hasMasterPassword(), access.isSetupAvailable()));
    }

    private static long minutes(long seconds) {
        return Math.max(1, (seconds + 59) / 60);
    }

    /** Lets the game ask the new admin about anything waiting for one, such as the force of a player who left. */
    private void tellGameManager(int connId) {
        IGameManager gameManager = server.getGameManager();
        if (gameManager != null) {
            gameManager.serverAdminLoggedIn(connId);
        }
    }

    private String playerName(int connId) {
        Player player = server.getPlayer(connId);
        return (player == null) ? "Connection " + connId : player.getName();
    }
}
