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
import java.util.Arrays;
import java.util.List;

import megamek.client.ui.Messages;
import megamek.common.util.SaveGameFiles;
import megamek.server.Server;

/**
 * Lists the saved games and folders in the server's savegames directory (or a folder inside it), to the player
 * who asked. Usage: {@code /listSaves [folder]}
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
        String folderName = String.join(" ", Arrays.asList(args).subList(Math.min(1, args.length), args.length))
              .trim();
        File folder = folderName.isEmpty() ? saveGameDirectory
              : SaveGameFiles.resolveInside(saveGameDirectory, folderName);
        if (folder == null) {
            server.sendServerChat(connId, Messages.getString("ListSavesCommand.outsideDirectory", folderName));
            return;
        }
        if (!folder.isDirectory()) {
            server.sendServerChat(connId, folderName.isEmpty()
                  ? Messages.getString("ListSavesCommand.noDirectory", saveGameDirectory.getAbsolutePath())
                  : Messages.getString("ListSavesCommand.noFolder", folderName));
            return;
        }
        List<String> folders = SaveGameFiles.listFolders(folder);
        List<String> saveGames = SaveGameFiles.list(folder);
        if (folders.isEmpty() && saveGames.isEmpty()) {
            server.sendServerChat(connId, Messages.getString("ListSavesCommand.none"));
            return;
        }
        // names are shown the way /load and /listSaves accept them, folder included
        String prefix = folderName.isEmpty() ? "" : SaveGameFiles.displayName(saveGameDirectory, folder) + "/";
        server.sendServerChat(connId, folderName.isEmpty()
              ? Messages.getString("ListSavesCommand.header", saveGames.size(), folders.size())
              : Messages.getString("ListSavesCommand.folderHeader", prefix, saveGames.size(), folders.size()));
        for (String subFolder : folders) {
            server.sendServerChat(connId, "  " + prefix + subFolder + "/");
        }
        for (String saveGame : saveGames) {
            server.sendServerChat(connId, "  " + prefix + saveGame);
        }
        server.sendServerChat(connId, Messages.getString("ListSavesCommand.hint"));
    }
}
