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

import java.io.File;
import java.util.Arrays;
import java.util.List;

import megamek.client.ui.Messages;
import megamek.common.util.SaveGameFiles;
import megamek.server.ScenarioFiles;
import megamek.server.Server;

/**
 * Lists the scenarios and folders in the server's scenarios directory (or a folder inside it), to the player who
 * asked. Usage: {@code /listScenarios [folder]}. Only one folder level is shown at a time, as the scenarios directory
 * holds many scenarios.
 */
public class ListScenariosCommand extends ServerCommand {
    private final File scenarioDirectory;

    public ListScenariosCommand(Server server) {
        this(server, ScenarioFiles.scenarioDirectory());
    }

    /**
     * @param scenarioDirectory the directory to list; a parameter so that tests can use a temporary directory
     */
    ListScenariosCommand(Server server, File scenarioDirectory) {
        super(server, "listScenarios", Messages.getString("ListScenariosCommand.help"));
        this.scenarioDirectory = scenarioDirectory;
    }

    @Override
    public void run(int connId, String[] args) {
        String folderName = String.join(" ", Arrays.asList(args).subList(Math.min(1, args.length), args.length))
              .trim();
        File folder = folderName.isEmpty() ? scenarioDirectory
              : SaveGameFiles.resolveInside(scenarioDirectory, folderName);
        if (folder == null) {
            server.sendServerChat(connId, Messages.getString("ListScenariosCommand.outsideDirectory", folderName));
            return;
        }
        if (!folder.isDirectory()) {
            server.sendServerChat(connId, Messages.getString("ListScenariosCommand.noFolder",
                  folderName.isEmpty() ? scenarioDirectory.getAbsolutePath() : folderName));
            return;
        }
        List<String> folders = SaveGameFiles.listFolders(folder);
        List<String> scenarios = ScenarioFiles.list(folder);
        if (folders.isEmpty() && scenarios.isEmpty()) {
            server.sendServerChat(connId, Messages.getString("ListScenariosCommand.none"));
            return;
        }
        String prefix = folderName.isEmpty() ? "" : SaveGameFiles.displayName(scenarioDirectory, folder) + "/";
        server.sendServerChat(connId, Messages.getString("ListScenariosCommand.header",
              prefix.isEmpty() ? "scenarios" : prefix, scenarios.size(), folders.size()));
        for (String subFolder : folders) {
            server.sendServerChat(connId, "  " + prefix + subFolder + "/");
        }
        for (String scenario : scenarios) {
            server.sendServerChat(connId, "  " + prefix + scenario);
        }
        server.sendServerChat(connId, Messages.getString("ListScenariosCommand.hint"));
    }
}
