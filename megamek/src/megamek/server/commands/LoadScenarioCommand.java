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
import java.util.List;

import megamek.client.ui.Messages;
import megamek.common.util.SaveGameFiles;
import megamek.logging.MMLogger;
import megamek.server.ScenarioFiles;
import megamek.server.Server;
import megamek.server.totalWarfare.TWGameManager;

/**
 * Starts a scenario (.mms) from the server's scenarios directory in place of the current game. Usage:
 * {@code /loadScenario <name> [password]}. The name may include its folder and may leave out {@code .mms}; see
 * {@link ScenarioFiles}. When the server has a password, it must be given as the last argument.
 *
 * <p>Connected players whose name matches a scenario faction take that faction over; everyone else becomes an
 * observer. Unclaimed factions can be claimed by connecting with their name or handed to a bot with
 * {@code /replacePlayer}.</p>
 */
public class LoadScenarioCommand extends ServerCommand {
    private static final MMLogger LOGGER = MMLogger.create(LoadScenarioCommand.class);

    private final TWGameManager gameManager;
    private final File scenarioDirectory;

    public LoadScenarioCommand(Server server, TWGameManager gameManager) {
        this(server, gameManager, ScenarioFiles.scenarioDirectory());
    }

    /**
     * @param scenarioDirectory the directory to load from; a parameter so that tests can use a temporary directory
     */
    LoadScenarioCommand(Server server, TWGameManager gameManager, File scenarioDirectory) {
        super(server, "loadScenario", Messages.getString("LoadScenarioCommand.help"));
        this.gameManager = gameManager;
        this.scenarioDirectory = scenarioDirectory;
    }

    @Override
    public void run(int connId, String[] args) {
        if (!canRunRestrictedCommand(connId)) {
            server.sendServerChat(connId, Messages.getString("LoadScenarioCommand.restricted"));
            return;
        }
        List<String> arguments = argumentsAfterServerPassword(connId, args,
              Messages.getString("LoadScenarioCommand.usage"));
        if (arguments == null) {
            return;
        }
        if (arguments.isEmpty()) {
            server.sendServerChat(connId, Messages.getString("LoadScenarioCommand.noName"));
            return;
        }
        String name = String.join(" ", arguments).trim();
        ScenarioFiles.Lookup lookup = ScenarioFiles.find(scenarioDirectory, name);
        switch (lookup.status()) {
            case OUTSIDE_DIRECTORY ->
                  server.sendServerChat(connId, Messages.getString("LoadScenarioCommand.outsideDirectory", name));
            case NOT_FOUND -> server.sendServerChat(connId, Messages.getString("LoadScenarioCommand.notFound", name));
            case AMBIGUOUS -> {
                server.sendServerChat(connId, Messages.getString("LoadScenarioCommand.ambiguous", name));
                for (String match : lookup.matches()) {
                    server.sendServerChat(connId, "  " + match);
                }
            }
            case FOUND -> start(connId, lookup.file());
        }
    }

    private void start(int connId, File file) {
        String loaderName = server.getPlayer(connId).getName();
        String shownName = SaveGameFiles.displayName(scenarioDirectory, file);
        String[] failure = new String[1];
        boolean started = GameReplacer.replace(server, () -> {
            try {
                ScenarioFiles.start(server, gameManager, file);
                return true;
            } catch (Exception e) {
                LOGGER.error(e, "Unable to start scenario {}", file);
                failure[0] = (e.getMessage() == null) ? e.getClass().getSimpleName() : e.getMessage();
                return false;
            }
        });
        if (started) {
            server.sendServerChat(Messages.getString("LoadScenarioCommand.loaded", loaderName, shownName));
            server.sendServerChat(Messages.getString("LoadScenarioCommand.factions",
                  ScenarioFiles.unclaimedFactions(server)));
        } else {
            server.sendServerChat(connId, Messages.getString("LoadScenarioCommand.failed", shownName, failure[0]));
        }
    }
}
