/*
 * Copyright (C) 2000-2002 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2008-2025 The MegaMek Team. All Rights Reserved.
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

import java.io.File;
import java.util.List;

import megamek.client.ui.Messages;
import megamek.common.util.SaveGameFiles;
import megamek.server.Server;

/**
 * Loads a saved game from the server's savegames directory, or a folder inside it. The name may be given with or
 * without its {@code .sav} / {@code .sav.gz} extension; see {@link SaveGameFiles}. When the server has a password, it
 * must be given as the last argument.
 *
 * @author Taharqa
 * @since November 19, 2008
 */
public class LoadGameCommand extends ServerCommand {
    private final File saveGameDirectory;

    public LoadGameCommand(Server server) {
        this(server, SaveGameFiles.saveGameDirectory());
    }

    /**
     * @param saveGameDirectory the directory to load from; a parameter so that tests can use a temporary directory
     */
    LoadGameCommand(Server server, File saveGameDirectory) {
        super(server, "load", Messages.getString("LoadGameCommand.help"));
        this.saveGameDirectory = saveGameDirectory;
    }

    /**
     * Run this command with the arguments supplied
     */
    @Override
    public void run(int connId, String[] args) {
        if (!canRunRestrictedCommand(connId)) {
            server.sendServerChat(connId, Messages.getString("LoadGameCommand.restricted"));
            return;
        }
        List<String> arguments = argumentsAfterServerPassword(connId, args,
              Messages.getString("LoadGameCommand.usage"));
        if (arguments == null) {
            return;
        }
        if (arguments.isEmpty()) {
            server.sendServerChat(connId, Messages.getString("LoadGameCommand.noName"));
            return;
        }
        // file names may contain spaces, which arrive here as separate arguments
        String name = String.join(" ", arguments).trim();
        if (SaveGameFiles.resolveInside(saveGameDirectory, name) == null) {
            server.sendServerChat(connId, Messages.getString("LoadGameCommand.outsideDirectory", name));
            return;
        }
        File file = SaveGameFiles.find(saveGameDirectory, name);
        if (file == null) {
            server.sendServerChat(connId, Messages.getString("LoadGameCommand.notFound", name));
            return;
        }
        load(file, connId);
    }

    private void load(File f, int connId) {
        String loaderName = server.getPlayer(connId).getName();
        if (GameReplacer.replace(server, () -> server.loadGame(f, false))) {
            server.sendServerChat(Messages.getString("LoadGameCommand.loaded", loaderName,
                  SaveGameFiles.displayName(saveGameDirectory, f)));
        } else {
            server.sendServerChat(connId, Messages.getString("LoadGameCommand.failed",
                  SaveGameFiles.displayName(saveGameDirectory, f)));
        }
    }
}
