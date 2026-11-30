/*
 * Copyright (C) 2000-2002 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2003-2025 The MegaMek Team. All Rights Reserved.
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


/*
 * SaveGameCommand.java
 *
 * Created on February 28, 2003, 4:55 PM
 */

package megamek.server.commands;

import java.util.Arrays;

import megamek.MMConstants;
import megamek.client.ui.Messages;
import megamek.common.util.SaveGameFiles;
import megamek.server.Server;

/**
 * Saves the current game in the server's savegames directory. The name may include folders, such as
 * {@code /save campaign/turn3}; missing folders are created. Names leading outside the savegames directory are
 * refused.
 *
 * @author Ben
 */
public class SaveGameCommand extends ServerCommand {

    /** Creates a new instance of SaveGameCommand */
    public SaveGameCommand(Server server) {
        super(server, "save", Messages.getString("SaveGameCommand.help"));
    }

    /**
     * Run this command with the arguments supplied
     */
    @Override
    public void run(int connId, String[] args) {
        String fileName = String.join(" ", Arrays.asList(args).subList(Math.min(1, args.length), args.length))
              .trim().replace('\\', '/');
        if (fileName.isEmpty()) {
            fileName = MMConstants.DEFAULT_SAVEGAME_NAME;
        }
        if (SaveGameFiles.resolveInside(SaveGameFiles.saveGameDirectory(), fileName) == null) {
            server.sendServerChat(connId, Messages.getString("SaveGameCommand.outsideDirectory", fileName));
            return;
        }
        server.saveGame(fileName);
    }
}
