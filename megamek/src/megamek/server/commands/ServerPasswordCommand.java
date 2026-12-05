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

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.logging.MMLogger;
import megamek.server.Server;

/**
 * Lets the server admin set, change or remove the server password while the server runs. Usage:
 * <ul>
 *     <li>{@code /serverPassword set <new password>}</li>
 *     <li>{@code /serverPassword remove}</li>
 * </ul>
 *
 * <p>Only a connection that logged in as admin ({@code /admin}, see {@link megamek.server.admin.AdminAccess}) may
 * use it. The new password is never logged or shown to anyone else.</p>
 */
public class ServerPasswordCommand extends ServerCommand {
    private static final MMLogger LOGGER = MMLogger.create(ServerPasswordCommand.class);

    public static final String COMMAND_NAME = "serverPassword";

    public ServerPasswordCommand(Server server) {
        super(server, COMMAND_NAME, Messages.getString("ServerPasswordCommand.help"));
    }

    @Override
    public void run(int connId, String[] args) {
        if (!server.hasMasterPassword()) {
            server.sendServerChat(connId, Messages.getString("ServerPasswordCommand.noMasterPassword"));
            return;
        }
        if (!server.isAdmin(connId)) {
            server.sendServerChat(connId, Messages.getString("ServerPasswordCommand.notAdmin"));
            return;
        }
        String action = (args.length > 1) ? args[1] : "";
        if ("remove".equalsIgnoreCase(action) && (args.length == 2)) {
            server.setPassword(null);
            LOGGER.info("[Admin] The server password was removed by {} (connection {})", playerName(connId), connId);
            server.sendServerChat(Messages.getString("ServerPasswordCommand.removed"));
        } else if ("set".equalsIgnoreCase(action) && (args.length == 3)) {
            server.setPassword(args[2]);
            LOGGER.info("[Admin] The server password was changed by {} (connection {})", playerName(connId), connId);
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
