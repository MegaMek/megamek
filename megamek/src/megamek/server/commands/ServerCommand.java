/*
 * Copyright (C) 2000-2002 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2002-2025 The MegaMek Team. All Rights Reserved.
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

import java.util.Arrays;
import java.util.List;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.options.OptionsConstants;
import megamek.server.Server;

/**
 * @author Ben
 * @since March 30, 2002, 6:55 PM
 */
public abstract class ServerCommand {

    protected Server server;

    private final String name;
    private final String helpText;

    /** Creates new ServerCommand */
    public ServerCommand(Server server, String name, String helpText) {
        this.server = server;
        this.name = name;
        this.helpText = helpText;
    }

    /**
     * Return the string trigger for this command
     */
    public String getName() {
        return name;
    }

    /**
     * Returns some help text for this command
     */
    public String getHelp() {
        return helpText;
    }

    /**
     * Run this command with the arguments supplied
     */
    public abstract void run(int connId, String[] args);

    /**
     * Utility Function for "Restricted Commands." Restricted commands are not password-protected, they are restricted
     * to non-Observers. In the case where there are only Ghosts and/or Observers, the Observers can run restricted
     * commands.
     */
    public boolean canRunRestrictedCommand(int connId) {
        if (!server.getGame().getOptions().booleanOption(
              OptionsConstants.BASE_RESTRICT_GAME_COMMANDS)) {
            return true;
        }

        // the server admin looks after the server, so is never held back as an observer
        if (server.isAdmin(connId)) {
            return true;
        }

        if (server.getPlayer(connId).isGhost()) {
            return false; // Just in case something funky happens
        }

        if (server.getPlayer(connId).isObserver()) {
            for (Player p : server.getGame().getPlayersList()) {
                if (!p.isObserver() && !p.isGhost()) {
                    // There are non-Observer, non-Ghosts in the game, so
                    // Observers are locked out.
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Password check for commands that replace the whole game (loading a saved game or a scenario). When the server
     * has a password, the last argument must be that password; otherwise there is nothing to check. The sender is
     * told when the password is missing or wrong.
     *
     * @param connId the sender
     * @param args   the command's arguments as given to {@link #run(int, String[])}; args[0] is the command name
     * @param usage  how to use the command, shown when the password is missing or wrong
     *
     * @return the arguments after the command name with the password removed, or {@code null} when the password check
     *       failed
     */
    protected @Nullable List<String> argumentsAfterServerPassword(int connId, String[] args, String usage) {
        List<String> arguments = Arrays.asList(args).subList(Math.min(1, args.length), args.length);
        if (!server.isPassworded()) {
            return arguments;
        }
        if (server.isAdmin(connId)) {
            // the admin needs no password, but may still have typed it out of habit
            boolean endsWithPassword = !arguments.isEmpty() && server.isPassword(arguments.get(arguments.size() - 1));
            return endsWithPassword ? arguments.subList(0, arguments.size() - 1) : arguments;
        }
        if (arguments.isEmpty() || !server.isPassword(arguments.get(arguments.size() - 1))) {
            server.sendServerChat(connId, Messages.getString("ServerCommand.passwordRequired", usage));
            return null;
        }
        return arguments.subList(0, arguments.size() - 1);
    }

    /**
     * @return the arguments after the command name (args[0])
     */
    protected static List<String> argumentsAfterCommand(String[] args) {
        return Arrays.asList(args).subList(Math.min(1, args.length), args.length);
    }

    /**
     * Joins the words of a file or folder name typed in chat. Names may contain spaces (which arrive as separate
     * arguments) and may be put in quotes, which are removed; {@code \} is read as {@code /}.
     *
     * @return the name, or an empty String when none was given
     */
    protected static String nameFrom(List<String> words) {
        String name = String.join(" ", words).trim();
        if ((name.length() >= 2) && ((name.startsWith("\"") && name.endsWith("\""))
              || (name.startsWith("'") && name.endsWith("'")))) {
            name = name.substring(1, name.length() - 1).trim();
        }
        return name.replace('\\', '/');
    }
}
