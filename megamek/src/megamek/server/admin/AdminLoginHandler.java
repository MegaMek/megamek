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

import java.util.ArrayList;
import java.util.List;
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
        if (!access.hasAdminLogin()) {
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.noAdminLogin"));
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
            LOGGER.warn("[Admin] No login challenge for connection {}: the master password key cannot be read",
                  connId);
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.keyUnreadable"));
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
                if (access.isDefaultPassword()) {
                    LOGGER.warn("[Admin] {} logged in with the default admin password; it is not changed yet", name);
                    server.sendServerChat(connId, Messages.getString("AdminLogin.usingDefault",
                          AdminLoginProof.DEFAULT_PASSWORD));
                }
                tellGameManager(connId);
            }
            case WRONG -> {
                LOGGER.warn("[Admin] Wrong admin password from {} (connection {}, {})", name, connId, address);
                server.sendServerChat(connId, Messages.getString("AdminLogin.wrong"));
            }
            case LOCKED_OUT -> {
                LOGGER.warn("[Admin] {} is locked out of the admin login after too many wrong admin passwords "
                      + "(last try by {}, connection {})", address, name, connId);
                server.sendServerChat(connId, Messages.getString("AdminLogin.lockedOut",
                      minutes(access.secondsLockedOut(address))));
            }
            case NO_ADMIN_LOGIN -> server.sendServerChat(connId, Messages.getString("AdminLogin.noAdminLogin"));
            // a login never gives the change results; a stale or missing challenge is the closest reason
            case NO_CHALLENGE, NOT_ADMIN, DEFAULT_REFUSED, SAVE_FAILED ->
                  server.sendServerChat(connId, Messages.getString("AdminLogin.expired"));
        }
        sendStatus(connId);
    }

    /**
     * Answers {@link PacketCommand#ADMIN_PASSWORD_CHANGE_REQUEST}: sends a change challenge to the admin, or says why
     * there is none.
     *
     * @param address the connection's network address
     */
    public void requestChange(int connId, @Nullable String address) {
        if (!access.isAdmin(connId)) {
            LOGGER.warn("[Admin] Refused a password change request from {} (connection {}): not the admin",
                  playerName(connId), connId);
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.changeNotAdmin"));
            return;
        }
        long secondsLeft = access.secondsLockedOut(address);
        if (secondsLeft > 0) {
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.lockedOut", minutes(secondsLeft)));
            return;
        }
        Optional<AdminAccess.ChangeChallenge> challenge = access.changeChallenge(connId, address);
        if (challenge.isEmpty()) {
            LOGGER.warn("[Admin] No change challenge for connection {}: the master password key cannot be read",
                  connId);
            sendStatus(connId);
            server.sendServerChat(connId, Messages.getString("AdminLogin.keyUnreadable"));
            return;
        }
        LOGGER.debug("[Admin] Sent a password change challenge to connection {}", connId);
        server.send(connId, new Packet(PacketCommand.ADMIN_PASSWORD_CHANGE_CHALLENGE,
              AdminLoginProof.encode(challenge.get().currentSalt()), challenge.get().currentIterations(),
              AdminLoginProof.encode(challenge.get().newKeySalt()), challenge.get().newIterations(),
              AdminLoginProof.encode(challenge.get().challenge())));
    }

    /**
     * Checks {@link PacketCommand#ADMIN_PASSWORD_CHANGE}. A change logs out every other admin, who is told why.
     *
     * @param address the connection's network address
     * @param sealed  the sealed key from the packet
     */
    public void change(int connId, @Nullable String address, @Nullable Object sealed) {
        List<Player> adminsBefore = new ArrayList<>();
        for (Player player : server.getGame().getPlayersList()) {
            if (access.isAdmin(player.getId())) {
                adminsBefore.add(player);
            }
        }
        AdminAccess.Result result = access.change(connId, address, (sealed instanceof String text) ? text : null);
        String name = playerName(connId);
        switch (result) {
            case ACCEPTED -> {
                LOGGER.info("[Admin] {} (connection {}, {}) changed the admin password", name, connId, address);
                server.sendServerChat(connId, Messages.getString("AdminLogin.changed"));
                for (Player player : adminsBefore) {
                    if (!access.isAdmin(player.getId())) {
                        LOGGER.info("[Admin] {} was logged out as admin by the password change", player.getName());
                        server.sendServerChat(player.getId(), Messages.getString("AdminLogin.loggedOutByChange"));
                    }
                }
            }
            case WRONG -> {
                LOGGER.warn("[Admin] Wrong current admin password in a change from {} (connection {}, {})", name,
                      connId, address);
                server.sendServerChat(connId, Messages.getString("AdminLogin.changeWrongCurrent"));
            }
            case LOCKED_OUT -> {
                LOGGER.warn("[Admin] {} is locked out after too many wrong admin passwords (last try a change by {}, "
                      + "connection {})", address, name, connId);
                server.sendServerChat(connId, Messages.getString("AdminLogin.lockedOut",
                      minutes(access.secondsLockedOut(address))));
            }
            case DEFAULT_REFUSED -> {
                LOGGER.info("[Admin] Refused a change by {} back to the default admin password", name);
                server.sendServerChat(connId, Messages.getString("AdminLogin.changeIsDefault",
                      AdminLoginProof.DEFAULT_PASSWORD));
            }
            case SAVE_FAILED -> server.sendServerChat(connId, Messages.getString("AdminLogin.changeFailed"));
            case NOT_ADMIN -> {
                LOGGER.warn("[Admin] Refused a password change from {} (connection {}): not the admin", name, connId);
                server.sendServerChat(connId, Messages.getString("AdminLogin.changeNotAdmin"));
            }
            case NO_ADMIN_LOGIN -> server.sendServerChat(connId, Messages.getString("AdminLogin.noAdminLogin"));
            case NO_CHALLENGE -> server.sendServerChat(connId, Messages.getString("AdminLogin.expired"));
        }
        // every client learns whether the default password is still in use, and the logged-out admins that they are out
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
     * Tells one client whether it is admin, whether the server has an admin login, and whether the admin password is
     * still the default.
     */
    public void sendStatus(int connId) {
        server.send(connId, new Packet(PacketCommand.ADMIN_STATUS, access.isAdmin(connId),
              access.hasAdminLogin(), access.isDefaultPassword()));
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
