/*
 * Copyright (C) 2005 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2005-2026 The MegaMek Team. All Rights Reserved.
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

package megamek.server;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;

import jakarta.annotation.Nullable;
import megamek.MMConstants;
import megamek.common.commandLine.AbstractCommandLineParser;
import megamek.common.commandLine.ClientServerCommandLineParser;
import megamek.common.commandLine.MegaMekCommandLineFlag;
import megamek.common.compute.Compute;
import megamek.common.preference.PreferenceManager;
import megamek.common.util.EmailService;
import megamek.logging.MMLogger;
import megamek.server.admin.MasterPasswordFile;
import megamek.server.admin.MasterPasswordKey;
import megamek.server.totalWarfare.TWGameManager;

public class DedicatedServer {
    private static final MMLogger logger = MMLogger.create(DedicatedServer.class);

    public static void start(String[] args) {
        ClientServerCommandLineParser parser = new ClientServerCommandLineParser(args,
              MegaMekCommandLineFlag.DEDICATED.toString(), true, false, false);
        try {
            parser.parse();
        } catch (AbstractCommandLineParser.ParseException e) {
            logger.error("Incorrect arguments:{}\n{}", e.getMessage(), parser.help());
            System.exit(1);
            return;
        }

        Path masterPasswordPath = (parser.getMasterPasswordFile() == null)
              ? MasterPasswordFile.DEFAULT_PATH
              : Path.of(parser.getMasterPasswordFile());
        try {
            boolean hasMasterPassword = MasterPasswordFile.read(masterPasswordPath).isPresent();
            if (hasMasterPassword) {
                logger.info("[Admin] Admin login is on (master password key file {})",
                      masterPasswordPath.toAbsolutePath());
            } else {
                logger.info("[Admin] Admin login is off: there is no master password key file at {}. Set one with "
                      + "-set_master_password.", masterPasswordPath.toAbsolutePath());
            }
        } catch (IllegalArgumentException | IOException e) {
            logger.error("Could not read the master password key file {}: {}. Set the master password again with "
                  + "-set_master_password.", masterPasswordPath.toAbsolutePath(), e.getMessage());
            System.exit(1);
            return;
        }

        if ((parser.getSaveGameFileName() != null) && (parser.getScenarioFileName() != null)) {
            logger.error("Give either a saved game or -scenario, not both.\n{}", parser.help());
            System.exit(1);
            return;
        }

        ClientServerCommandLineParser.Resolver resolver = parser.getResolver(
              PreferenceManager.getClientPreferences().getLastServerPass(),
              PreferenceManager.getClientPreferences().getLastServerPort(),
              null, null);

        EmailService mailer = null;
        if (resolver.mailPropertiesFile != null) {
            File propsFile = new File(parser.getMailProperties());
            try (var propsReader = new FileReader(propsFile)) {
                var mailProperties = new Properties();
                mailProperties.load(propsReader);
                mailer = new EmailService(mailProperties);
            } catch (Exception ex) {
                logger.error("Error: could not load mail properties file \"{}\"", propsFile.getAbsolutePath(), ex);
                return;
            }
        }

        // kick off a RNG check
        Compute.d6();

        // start server
        Server server;

        TWGameManager gameManager = new TWGameManager();
        try {
            server = new Server(resolver.password, resolver.port, gameManager, resolver.registerServer,
                  resolver.announceUrl, mailer, true);
        } catch (Exception ex) {
            logger.error("Error: could not start server at localhost:{}", resolver.port, ex);
            return;
        }
        server.setMasterPasswordKeySource(() -> readMasterPasswordKey(masterPasswordPath));
        server.startAdminSetup(key -> MasterPasswordFile.write(masterPasswordPath, key))
              .ifPresent(DedicatedServer::announceSetupCode);

        if (parser.getSaveGameFileName() != null) {
            loadStartupGame(server, resolver.getSaveGameFile(), parser.getSaveGameFileName());
        } else if (parser.getScenarioFileName() != null) {
            startStartupScenario(server, gameManager, parser.getScenarioFileName());
        }

        startStatusService(server, resolver.statusAddress);
    }

    /**
     * Starts the {@code -statusport} web service if it was asked for. A failure is logged and the game server keeps
     * running, since the status page is optional.
     */
    private static void startStatusService(Server server, @Nullable InetSocketAddress statusAddress) {
        if (statusAddress == null) {
            logger.debug("[ServerStatus] Not started: no -statusport given");
            return;
        }
        try {
            server.startStatusService(statusAddress);
        } catch (IOException exception) {
            logger.warn(exception,
                  "[ServerStatus] Could not listen on {}; the game server runs without /status. Is the port in use?",
                  statusAddress);
        }
    }

    /**
     * Starts the scenario named with -scenario. As with saved games, a dedicated server that cannot start the
     * requested scenario stops with an error instead of opening an empty lobby.
     */
    private static void startStartupScenario(Server server, TWGameManager gameManager, String requestedName) {
        ScenarioFiles.Lookup lookup = ScenarioFiles.findForCommandLine(requestedName);
        if (lookup.status() == ScenarioFiles.Status.AMBIGUOUS) {
            logger.error("Stopping the dedicated server: more than one scenario is named \"{}\". Give its folder "
                  + "too, one of: {}", requestedName, String.join(", ", lookup.matches()));
            stop(server);
            return;
        } else if (lookup.file() == null) {
            logger.error("Stopping the dedicated server: no scenario named \"{}\" was found in the current "
                  + "directory or in {}", requestedName, ScenarioFiles.scenarioDirectory().getAbsolutePath());
            stop(server);
            return;
        }
        try {
            ScenarioFiles.start(server, gameManager, lookup.file());
        } catch (Exception e) {
            logger.error(e, "Stopping the dedicated server: the scenario {} could not be started",
                  lookup.file().getAbsolutePath());
            stop(server);
            return;
        }
        logger.info("Started scenario {}. Players claim a faction by connecting with exactly its name: {}",
              lookup.file().getAbsolutePath(), describeWaitingPlayers(server));
    }

    /**
     * Shows the one-time admin setup code in the server log and on the server's console (so {@code docker logs}
     * shows it too). Only someone who can read these can set the master password from the game.
     */
    private static void announceSetupCode(String code) {
        String message = "[Admin] This server has no master password. To set one from the game, connect, open File > "
              + "Server Admin and enter this one-time setup code: " + code + " (It stops working once a master "
              + "password is set. You can also set it on this computer with -set_master_password.)";
        logger.warn(message);
        System.out.println(message);
    }

    /**
     * Reads the master password key for a login. It is read at every login, so the owner can set or remove the master
     * password with {@code -set_master_password} while the server runs.
     *
     * @return the key, or empty when there is none or the file cannot be read (logged)
     */
    private static Optional<MasterPasswordKey> readMasterPasswordKey(Path path) {
        try {
            return MasterPasswordFile.read(path);
        } catch (IllegalArgumentException | IOException e) {
            logger.error("[Admin] Could not read the master password key file {}: {}", path.toAbsolutePath(),
                  e.getMessage());
            return Optional.empty();
        }
    }

    private static void stop(Server server) {
        server.die();
        System.exit(1);
    }

    private static String describeWaitingPlayers(Server server) {
        String waitingFor = ScenarioFiles.unclaimedFactions(server);
        return waitingFor.isEmpty() ? "(none)" : waitingFor;
    }

    /**
     * Loads the saved game named on the command line. A dedicated server that was asked for a saved game but cannot
     * load it stops instead of silently opening an empty lobby, so the admin notices before players join.
     */
    private static void loadStartupGame(Server server, File gameFile, String requestedName) {
        if ((gameFile == null) || !server.loadGame(gameFile)) {
            logger.error("Stopping the dedicated server: the saved game \"{}\" could not be loaded. Check the "
                  + "name, and that the file is in the current directory or in ./{}/", requestedName,
                  MMConstants.SAVEGAME_DIR);
            stop(server);
            return;
        }
        logger.info("Loaded saved game {}. Players must reconnect with exactly these names: {}",
              gameFile.getAbsolutePath(), describeWaitingPlayers(server));
    }
}
