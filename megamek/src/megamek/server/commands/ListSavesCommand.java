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
 * Lists the saved games in the server's savegames directory, to the player who asked.
 *
 * @author Taharqa
 * @since March 30, 2002, 7:35 PM
 */
public class ListSavesCommand extends ServerCommand {
    private final File saveGameDirectory;

    public ListSavesCommand(Server server) {
        this(server, SaveGameFiles.saveGameDirectory());
    }

    /**
     * @param saveGameDirectory the directory to list; a parameter so that tests can use a temporary directory
     */
    ListSavesCommand(Server server, File saveGameDirectory) {
        super(server, "listSaves", Messages.getString("ListSavesCommand.help"));
        this.saveGameDirectory = saveGameDirectory;
    }

    @Override
    public void run(int connId, String[] args) {
        if (!saveGameDirectory.isDirectory()) {
            server.sendServerChat(connId,
                  Messages.getString("ListSavesCommand.noDirectory", saveGameDirectory.getAbsolutePath()));
            return;
        }
        List<String> saveGames = SaveGameFiles.list(saveGameDirectory);
        if (saveGames.isEmpty()) {
            server.sendServerChat(connId, Messages.getString("ListSavesCommand.none"));
            return;
        }
        server.sendServerChat(connId, Messages.getString("ListSavesCommand.header", saveGames.size()));
        for (String saveGame : saveGames) {
            server.sendServerChat(connId, "  " + saveGame);
        }
        server.sendServerChat(connId, Messages.getString("ListSavesCommand.hint"));
    }
}
