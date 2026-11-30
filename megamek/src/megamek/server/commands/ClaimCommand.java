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

import java.util.List;
import java.util.Optional;

import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.server.ScenarioFiles;
import megamek.server.Server;

/**
 * Lets a connected player take over a faction nobody is playing: an unclaimed scenario faction, or the player slot of
 * someone who left. Usage: {@code /claim <faction name> [password]}. The name is matched ignoring case and may contain
 * spaces. When the server has a password, it must be given as the last argument. {@code /claim} on its own lists the
 * factions nobody is playing, without a password.
 *
 * <p>Only a player without units can claim, so nobody can abandon their own force to take another. Every claim is
 * announced to all players and logged (by player name, never by address).</p>
 */
public class ClaimCommand extends ServerCommand {

    public static final String COMMAND_NAME = "claim";

    public ClaimCommand(Server server) {
        super(server, COMMAND_NAME, Messages.getString("ClaimCommand.help"));
    }

    @Override
    public void run(int connId, String[] args) {
        String unclaimed = ScenarioFiles.unclaimedFactions(server);
        if (argumentsAfterCommand(args).isEmpty()) {
            // listing the factions changes nothing (the lobby shows them too), so it needs no password
            server.sendServerChat(connId, unclaimed.isEmpty()
                  ? Messages.getString("ClaimCommand.noneUnclaimed")
                  : Messages.getString("ClaimCommand.noName", unclaimed));
            return;
        }
        List<String> arguments = argumentsAfterServerPassword(connId, args,
              Messages.getString("ClaimCommand.usage"));
        if (arguments == null) {
            return;
        }
        String name = nameFrom(arguments);
        if (name.isEmpty()) {
            server.sendServerChat(connId, Messages.getString("ClaimCommand.usage"));
            return;
        }

        Player claimer = server.getPlayer(connId);
        if ((claimer != null) && (server.getGame().getEntitiesOwnedBy(claimer) > 0)) {
            server.sendServerChat(connId, Messages.getString("ClaimCommand.hasUnits"));
            return;
        }

        Optional<Player> target = server.getGame().getPlayersList().stream()
              .filter(player -> player.getName().equalsIgnoreCase(name))
              .findFirst();
        if (target.isEmpty()) {
            server.sendServerChat(connId, unclaimed.isEmpty()
                  ? Messages.getString("ClaimCommand.noneUnclaimed")
                  : Messages.getString("ClaimCommand.notFound", name, unclaimed));
            return;
        }
        if (!target.get().isGhost()) {
            server.sendServerChat(connId, Messages.getString("ClaimCommand.alreadyPlayed", target.get().getName()));
            return;
        }

        String claimerName = (claimer == null) ? "?" : claimer.getName();
        String factionName = target.get().getName();
        if (server.claimPlayer(connId, target.get().getId())) {
            server.sendServerChat(Messages.getString("ClaimCommand.claimed", claimerName, factionName));
            server.sendServerChat(target.get().getId(), Messages.getString("ClaimCommand.reconnectHint", factionName));
        } else {
            server.sendServerChat(connId, Messages.getString("ClaimCommand.failed", factionName));
        }
    }
}
