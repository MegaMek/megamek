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

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.logging.MMLogger;
import megamek.server.Server;

/**
 * Lets the server owner change or remove the server password with the master password set when the server was
 * started ({@code -master_password} / {@code -master_password_file}). Usage:
 * <ul>
 *     <li>{@code /serverPassword <master password> remove}</li>
 *     <li>{@code /serverPassword <master password> set <new password>}</li>
 * </ul>
 *
 * <p>Security and privacy: passwords are never logged or shown in chat. A failed attempt is logged with the player
 * name and connection number only (no address), and that connection must wait {@link #RETRY_DELAY_MILLIS} before
 * trying again, which makes guessing the master password slow.</p>
 */
public class ServerPasswordCommand extends ServerCommand {
    private static final MMLogger LOGGER = MMLogger.create(ServerPasswordCommand.class);

    public static final String COMMAND_NAME = "serverPassword";

    /** How long a connection must wait after a wrong master password before it may try again. */
    static final long RETRY_DELAY_MILLIS = 5000;

    private final LongSupplier clock;

    /** When each connection that gave a wrong master password may try again. */
    private final Map<Integer, Long> retryAllowedAt = new HashMap<>();

    public ServerPasswordCommand(Server server) {
        this(server, System::currentTimeMillis);
    }

    /**
     * @param clock the current time in milliseconds; a parameter so that tests can control it
     */
    ServerPasswordCommand(Server server, LongSupplier clock) {
        super(server, COMMAND_NAME, Messages.getString("ServerPasswordCommand.help"));
        this.clock = clock;
    }

    @Override
    public synchronized void run(int connId, String[] args) {
        if (!server.hasMasterPassword()) {
            server.sendServerChat(connId, Messages.getString("ServerPasswordCommand.noMasterPassword"));
            return;
        }
        long now = clock.getAsLong();
        Long allowedAt = retryAllowedAt.get(connId);
        if ((allowedAt != null) && (now < allowedAt)) {
            long secondsLeft = Math.max(1, (allowedAt - now + 999) / 1000);
            server.sendServerChat(connId, Messages.getString("ServerPasswordCommand.wait", secondsLeft));
            return;
        }
        if (args.length < 3) {
            server.sendServerChat(connId, Messages.getString("ServerPasswordCommand.usage"));
            return;
        }
        if (!server.isMasterPassword(args[1])) {
            retryAllowedAt.put(connId, now + RETRY_DELAY_MILLIS);
            LOGGER.warn("Wrong master password for /{} from {} (connection {})", COMMAND_NAME, playerName(connId),
                  connId);
            server.sendServerChat(connId, Messages.getString("ServerPasswordCommand.wrongMasterPassword"));
            return;
        }
        retryAllowedAt.remove(connId);

        String action = args[2];
        if ("remove".equalsIgnoreCase(action) && (args.length == 3)) {
            server.setPassword(null);
            LOGGER.info("The server password was removed by {} (connection {})", playerName(connId), connId);
            server.sendServerChat(Messages.getString("ServerPasswordCommand.removed"));
        } else if ("set".equalsIgnoreCase(action) && (args.length == 4)) {
            server.setPassword(args[3]);
            LOGGER.info("The server password was changed by {} (connection {})", playerName(connId), connId);
            server.sendServerChat(Messages.getString("ServerPasswordCommand.changed"));
            server.sendServerChat(connId, Messages.getString("ServerPasswordCommand.changedPrivate"));
        } else {
            server.sendServerChat(connId, Messages.getString("ServerPasswordCommand.usage"));
        }
    }

    private String playerName(int connId) {
        Player player = server.getPlayer(connId);
        return (player == null) ? "an unknown player" : player.getName();
    }
}
