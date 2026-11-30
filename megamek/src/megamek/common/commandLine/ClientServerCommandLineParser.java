/*
 * Copyright (C) 2022-2026 The MegaMek Team. All Rights Reserved.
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

package megamek.common.commandLine;

import java.io.File;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

import jakarta.annotation.Nullable;
import megamek.MMConstants;
import megamek.client.ui.Messages;
import megamek.common.Configuration;
import megamek.common.util.SaveGameFiles;
import megamek.logging.MMLogger;
import megamek.server.Server;
import megamek.server.status.ServerStatusService;

public class ClientServerCommandLineParser extends AbstractCommandLineParser {
    private static final MMLogger logger = MMLogger.create(ClientServerCommandLineParser.class);

    private String saveGameFileName;
    private String scenarioFileName;
    private String masterPassword;
    private String masterPasswordFile;
    private int port;
    private boolean useDefaults;
    private String password;
    private String announceUrl;
    private @Nullable InetSocketAddress statusAddress;
    private String mailProperties;
    private String serverAddress;
    private String playerName;

    private final String parent;
    private final boolean server;
    private final boolean client;
    private final boolean host;

    public ClientServerCommandLineParser(String[] args, String parent, boolean server, boolean client, boolean host) {
        super(args);
        this.server = server;
        this.client = client;
        this.host = host;
        this.parent = parent;
    }

    /**
     * @return port option value or <code>-1</code> if it wasn't set
     */
    public int getPort() {
        return port;
    }

    /**
     * @return the password option value, will be null if not set.
     */
    @Nullable
    public String getPassword() {
        return password;
    }

    @Nullable
    public String getAnnounceUrl() {
        return announceUrl;
    }

    /**
     * @return where the {@code -statusport} web service should listen, or {@code null} if it wasn't asked for
     */
    public @Nullable InetSocketAddress getStatusAddress() {
        return statusAddress;
    }

    public boolean getRegister() {
        return (announceUrl != null) && (!announceUrl.isBlank());
    }

    @Nullable
    public String getMailProperties() {
        return mailProperties;
    }

    @Nullable
    public String getPlayerName() {
        return playerName;
    }

    @Nullable
    public String getServerAddress() {
        return serverAddress;
    }

    public boolean getUseDefaults() {
        return useDefaults;
    }

    /**
     * @return the game file name option value or <code>null</code> if it wasn't set
     */
    public String getSaveGameFileName() {
        return saveGameFileName;
    }

    /**
     * @return the master password given with -master_password, or {@code null} if none was given
     */
    public @Nullable String getMasterPassword() {
        return masterPassword;
    }

    /**
     * @return the file named with -master_password_file, or {@code null} if none was given
     */
    public @Nullable String getMasterPasswordFile() {
        return masterPasswordFile;
    }

    /**
     * @return the scenario file name option value or {@code null} if it wasn't set
     */
    public @Nullable String getScenarioFileName() {
        return scenarioFileName;
    }

    /** Options whose value is secret and must never appear in logs. */
    private static final Set<String> SECRET_OPTIONS = Set.of(
          ClientServerCommandLineFlag.PASSWORD.name().toLowerCase(Locale.ROOT),
          ClientServerCommandLineFlag.MASTER_PASSWORD.name().toLowerCase(Locale.ROOT));

    /**
     * Returns the arguments for logging, with the value after {@code -password} and {@code -master_password}
     * replaced by {@code <redacted>}, so that passwords are never written to the log files.
     *
     * @param args the command line arguments
     *
     * @return the arguments as one String, safe to log
     */
    public static String redactedForLog(String... args) {
        String[] safe = args.clone();
        for (int i = 0; i < safe.length - 1; i++) {
            String option = safe[i].replaceFirst("^-+", "").toLowerCase(Locale.ROOT);
            if (safe[i].startsWith("-") && SECRET_OPTIONS.contains(option)) {
                safe[i + 1] = "<redacted>";
            }
        }
        return Arrays.toString(safe);
    }

    @Override
    public String help() {
        StringBuilder sb = new StringBuilder();
        sb.append(Messages.getString("MegaMek.Version", MMConstants.VERSION)).append("\n");
        sb.append(String.format("Help for %s\n", parent));
        for (ClientServerCommandLineFlag flag : ClientServerCommandLineFlag.values()) {
            if ((flag.isClientArg() && client) || (flag.isServerArg() && server) || (flag.isHostArg() && host)) {
                sb.append(String.format("-%s %s\n", flag.toString().toLowerCase(), flag.getHelpText()));
            }
        }
        return sb.toString();
    }

    @Override
    protected void start() throws ParseException {
        while (getTokenType() != TOK_EOF) {
            int tokenType = getTokenType();
            final String value = getTokenValue();
            switch (tokenType) {
                case TOK_OPTION:
                    try {
                        switch (ClientServerCommandLineFlag.parseFromString(value)) {
                            case HELP:
                                System.out.println(help());
                                System.exit(0);
                            case PORT:
                                nextToken();
                                parsePort();
                                break;
                            case ANNOUNCE:
                                nextToken();
                                parseAnnounce();
                                break;
                            case PASSWORD:
                                nextToken();
                                parsePassword();
                                break;
                            case STATUSPORT:
                                nextToken();
                                parseStatusPort();
                                break;
                            case MAIL:
                                nextToken();
                                parseMail();
                                break;
                            case PLAYER_NAME:
                                nextToken();
                                parsePlayerName();
                                break;
                            case SERVER:
                                nextToken();
                                parseServerAddress();
                                break;
                            case SAVEGAME:
                                nextToken();
                                parseSaveGame();
                                break;
                            case SCENARIO:
                                nextToken();
                                parseScenario();
                                break;
                            case MASTER_PASSWORD:
                                nextToken();
                                masterPassword = literal("master password expected");
                                break;
                            case MASTER_PASSWORD_FILE:
                                nextToken();
                                masterPasswordFile = literal("master password file name expected");
                                break;
                            case DATA_DIR:
                                nextToken();
                                processDataDir();
                                break;
                            case USE_DEFAULTS:
                                useDefaults = true;
                                break;
                        }
                    } catch (ParseException ex) {
                        logger.error("Incorrect arguments:" + ex.getMessage() + '\n' + help());
                        throw ex;
                    }
                    break;
                case TOK_LITERAL:
                    saveGameFileName = value;
                    nextToken();
                    break;
                case TOK_EOF:
                    // Do nothing, although this shouldn't happen
                    break;
                default:
                    throw new ParseException(String.format("Unexpected input %s", value));
            }
            nextToken();
        }
    }

    private void parsePort() throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            int newPort = -1;
            try {
                newPort = Integer.decode(getTokenValue());
            } catch (NumberFormatException ex) {
                throw new ParseException(String.format(
                      "port number must be a number. '%s' is not valid\n%s",
                      getTokenValue(), ex.getMessage()));
            }
            port = Server.validatePort(newPort);
        } else {
            throw new ParseException("port number expected");
        }
    }

    private void parseAnnounce() throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            announceUrl = getTokenValue();
        } else {
            throw new ParseException("meta server announce URL expected");
        }
    }

    private void parseStatusPort() throws ParseException {
        if (getTokenType() != TOK_LITERAL) {
            throw new ParseException("status port or host:port expected; options after -statusport were not read");
        }
        try {
            statusAddress = ServerStatusService.parseAddress(getTokenValue());
        } catch (IllegalArgumentException exception) {
            throw new ParseException("status port: " + exception.getMessage()
                  + "; options after -statusport were not read");
        }
    }

    private void parsePassword() throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            password = Server.validatePassword(getTokenValue());
        } else {
            throw new ParseException("password expected");
        }
    }

    private void parseMail() throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            mailProperties = getTokenValue();
        } else {
            throw new ParseException("mail properties expected");
        }
    }

    private void parsePlayerName() throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            playerName = Server.validatePlayerName(getTokenValue());
        } else {
            throw new ParseException("playerName expected");
        }
    }

    private void parseServerAddress() throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            serverAddress = Server.validateServerAddress(getTokenValue());
        } else {
            throw new ParseException("host name or url expected");
        }
    }

    private void parseSaveGame() throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            saveGameFileName = getTokenValue();
        } else {
            throw new ParseException("Saved game filename expected");
        }
    }

    private String literal(String errorMessage) throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            return getTokenValue();
        }
        throw new ParseException(errorMessage);
    }

    private void parseScenario() throws ParseException {
        if (getTokenType() == TOK_LITERAL) {
            scenarioFileName = getTokenValue();
        } else {
            throw new ParseException("Scenario filename expected");
        }
    }

    private void processDataDir() throws ParseException {
        String dataDirName;
        if (getTokenType() == TOK_LITERAL) {
            dataDirName = getTokenValue();
            nextToken();
            Configuration.setDataDir(new File(dataDirName));
        } else {
            throw new ParseException("directory name expected");
        }
    }

    public Resolver getResolver(String defaultPassword, int defaultPort,
          String defaultServerAddress, String defaultPlayerName) {
        return new Resolver(this, defaultPassword, defaultPort, defaultServerAddress, defaultPlayerName);
    }

    public class Resolver {
        public final String playerName, serverAddress, password, announceUrl, mailPropertiesFile;
        public final boolean registerServer;
        public final int port;
        /** Where the {@code -statusport} web service listens; {@code null} when it is off. */
        public final @Nullable InetSocketAddress statusAddress;
        protected final String saveGameFileName;
        protected final String scenarioFileName;

        public Resolver(ClientServerCommandLineParser parser, String defaultPassword, int defaultPort,
              String defaultServerAddress, String defaultPlayerName) {
            try {
                parser.parse();
            } catch (AbstractCommandLineParser.ParseException e) {
                logger.error("Incorrect arguments:" + e.getMessage() + '\n' + parser.help());
            }

            String playerName = parser.getPlayerName();
            String serverAddress = parser.getServerAddress();
            int port = parser.getPort();
            String password = parser.getPassword();
            String saveGameFileName = parser.getSaveGameFileName();
            String scenarioFileName = parser.getScenarioFileName();
            String announceUrl = parser.getAnnounceUrl();
            boolean registerServer = parser.getRegister();
            String mailPropertiesFile = parser.getMailProperties();

            // always fallback to last used player name
            if ((playerName == null) || playerName.isBlank()) {
                playerName = defaultPlayerName;
            }

            if (!parser.getUseDefaults()) {
                if (password == null) {
                    password = defaultPassword;
                }

                if (port <= 0) {
                    port = defaultPort;
                }

                if (serverAddress == null) {
                    serverAddress = defaultServerAddress;
                }
            }

            // use hard-coded defaults if not otherwise defined
            if (port <= 0) {
                port = MMConstants.DEFAULT_PORT;
            }

            if ((playerName == null) || playerName.isBlank()) {
                playerName = MMConstants.DEFAULT_PLAYER_NAME;
            }

            if ((serverAddress == null) || serverAddress.isBlank()) {
                serverAddress = MMConstants.LOCALHOST;
            }

            if ((password != null) && password.isBlank()) {
                password = null;
            }

            this.playerName = playerName;
            this.serverAddress = serverAddress;
            this.port = port;
            this.password = password;
            this.saveGameFileName = saveGameFileName;
            this.scenarioFileName = scenarioFileName;
            this.announceUrl = announceUrl;
            this.registerServer = registerServer;
            this.mailPropertiesFile = mailPropertiesFile;
            this.statusAddress = parser.getStatusAddress();
        }

        /**
         * Resolves the saveGameFileName arg if it was provided. The name may be given with or without its
         * {@code .sav} / {@code .sav.gz} extension (see {@link SaveGameFiles}). It is looked for as given (an
         * absolute path, or relative to the current working directory) and then, for a relative name, in
         * ./savegames/.
         *
         * @return File object if valid file, {@code null} if no saved game was requested or none could be found
         */
        public @Nullable File getSaveGameFile() {
            if (saveGameFileName == null) {
                return null;
            }
            File asGiven = new File(saveGameFileName);
            File found = findIn(asGiven);
            if (found != null) {
                return found;
            }
            String searched = '"' + asGiven.getAbsolutePath() + '"';
            if (!asGiven.isAbsolute()) {
                File inSaveGames = new File(MMConstants.SAVEGAME_DIR, saveGameFileName);
                found = findIn(inSaveGames);
                if (found != null) {
                    return found;
                }
                searched += " or \"" + inSaveGames.getAbsolutePath() + '"';
            }
            logger.error("Unable to find a readable saved game at {} (also tried adding .sav and .sav.gz)",
                  searched);
            return null;
        }

        private static @Nullable File findIn(File file) {
            return SaveGameFiles.findPath(file);
        }

        /**
         * @return the scenario file name given with -scenario, or {@code null} if none was given. The server looks it up
         *       (see {@link megamek.server.ScenarioFiles}).
         */
        public @Nullable String getScenarioFileName() {
            return scenarioFileName;
        }
    }
}
