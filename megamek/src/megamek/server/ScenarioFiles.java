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
package megamek.server;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import jakarta.annotation.Nullable;
import megamek.SuiteConstants;
import megamek.common.Configuration;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.game.GameType;
import megamek.common.game.IGame;
import megamek.common.scenario.Scenario;
import megamek.common.scenario.ScenarioLoader;
import megamek.common.scenario.ScenarioSummary;
import megamek.common.util.SaveGameFiles;
import megamek.logging.MMLogger;
import megamek.server.totalWarfare.TWGameManager;

/**
 * Finds scenario files and starts them on a server without a GUI. Used by the dedicated server's {@code -scenario}
 * option and by {@code /listScenarios} and {@code /loadScenario}.
 *
 * <p>A scenario can be named with or without its {@code .mms} ending, and with its folder below the scenarios
 * directory ({@code Kell Hounds/LoweringTheBoom/LoweringTheBoom}). A name without a folder is also looked for in
 * every folder below the scenarios directory, so {@code LoweringTheBoom} finds the same file as long as only one
 * scenario has that name.</p>
 *
 * <p>Started this way, the scenario's game options and planetary conditions are used as the scenario file gives
 * them (there is nobody to show the options dialogs to), and every faction starts unclaimed: a player claims one by
 * connecting with exactly its name, and {@code /replacePlayer} can hand one to a bot.</p>
 */
public final class ScenarioFiles {
    private static final MMLogger LOGGER = MMLogger.create(ScenarioFiles.class);

    /** How deep below the scenarios directory a name without a folder is searched for. */
    private static final int SEARCH_DEPTH = 8;

    private ScenarioFiles() {
    }

    /** The outcome of looking up a scenario name. */
    public enum Status { FOUND, NOT_FOUND, AMBIGUOUS, OUTSIDE_DIRECTORY }

    /**
     * @param status  the outcome
     * @param file    the scenario file when found, otherwise {@code null}
     * @param matches for {@link Status#AMBIGUOUS}, the scenarios (relative to the directory) the name could mean
     */
    public record Lookup(Status status, @Nullable File file, List<String> matches) {
        static Lookup found(File file) {
            return new Lookup(Status.FOUND, file, List.of());
        }

        static Lookup of(Status status) {
            return new Lookup(status, null, List.of());
        }
    }

    /**
     * @return the directory scenarios are listed and loaded from: the data directory's {@code scenarios} folder
     */
    public static File scenarioDirectory() {
        return Configuration.scenariosDir();
    }

    /**
     * @return {@code true} when the file name ends in {@code .mms} (ignoring case)
     */
    public static boolean isScenarioName(String fileName) {
        return fileName.toLowerCase(Locale.ROOT).endsWith(SuiteConstants.SCENARIO_EXT);
    }

    private static String withExtension(String name) {
        return isScenarioName(name) ? name : name + SuiteConstants.SCENARIO_EXT;
    }

    /**
     * Looks up a scenario named by a player. See the class description for the accepted names.
     *
     * @param directory the scenarios directory
     * @param name      the name as typed
     */
    public static Lookup find(File directory, String name) {
        String relative = name.trim().replace('\\', '/');
        File named = SaveGameFiles.resolveInside(directory, withExtension(relative));
        if (named == null) {
            return Lookup.of(Status.OUTSIDE_DIRECTORY);
        }
        if (named.isFile() && named.canRead()) {
            return Lookup.found(named);
        }
        if (relative.contains("/")) {
            return Lookup.of(Status.NOT_FOUND);
        }
        String wanted = withExtension(relative);
        List<File> matches;
        try (Stream<Path> paths = Files.walk(directory.toPath(), SEARCH_DEPTH)) {
            matches = paths.map(Path::toFile)
                  .filter(File::isFile)
                  .filter(file -> file.getName().equalsIgnoreCase(wanted))
                  .toList();
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not search the scenarios directory {}: {}", directory, e.getMessage());
            return Lookup.of(Status.NOT_FOUND);
        }
        if (matches.size() == 1) {
            return Lookup.found(matches.get(0));
        } else if (matches.isEmpty()) {
            return Lookup.of(Status.NOT_FOUND);
        }
        return new Lookup(Status.AMBIGUOUS, null, matches.stream()
              .map(file -> SaveGameFiles.displayName(directory, file))
              .sorted(String.CASE_INSENSITIVE_ORDER)
              .toList());
    }

    /**
     * Looks up a scenario given on the command line: first as a path (absolute, or relative to the current working
     * directory, with or without {@code .mms}), then in the scenarios directory as {@link #find} does.
     */
    public static Lookup findForCommandLine(String name) {
        File asGiven = new File(withExtension(name.trim()));
        if (asGiven.isFile() && asGiven.canRead()) {
            return Lookup.found(asGiven);
        }
        if (asGiven.isAbsolute()) {
            return Lookup.of(Status.NOT_FOUND);
        }
        return find(scenarioDirectory(), name);
    }

    /**
     * @return the names of the scenario files directly in the directory, sorted alphabetically (ignoring case)
     */
    public static List<String> list(File directory) {
        return SaveGameFiles.sortedNames(directory.listFiles(file -> file.isFile() && isScenarioName(file.getName())));
    }

    /**
     * Reads every scenario the server can start, for the scenario chooser a player opens in the lobby: the Total
     * Warfare scenarios in the directory and its folders, each with its path below the directory, its title and its
     * description. A file that cannot be read, or that holds another game type, is left out.
     *
     * @param directory the scenarios directory
     *
     * @return the scenarios, sorted by path (ignoring case); empty when the directory cannot be read
     */
    public static List<ScenarioSummary> describeAll(File directory) {
        List<File> files;
        try (Stream<Path> paths = Files.walk(directory.toPath(), SEARCH_DEPTH)) {
            files = paths.map(Path::toFile).filter(File::isFile).filter(file -> isScenarioName(file.getName()))
                  .toList();
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read the scenarios directory {}: {}", directory, e.getMessage());
            return List.of();
        }
        List<ScenarioSummary> summaries = new ArrayList<>();
        int skipped = 0;
        for (File file : files) {
            ScenarioSummary summary = describe(directory, file);
            if (summary == null) {
                skipped++;
            } else {
                summaries.add(summary);
            }
        }
        summaries.sort((first, second) -> String.CASE_INSENSITIVE_ORDER.compare(first.fileName(), second.fileName()));
        LOGGER.debug("[ScenarioList] {} scenarios listed from {}, {} left out", summaries.size(), directory, skipped);
        return summaries;
    }

    /**
     * @return the scenario's path below the directory, title and description, or {@code null} when it cannot be read
     *       or is not a Total Warfare scenario
     */
    private static @Nullable ScenarioSummary describe(File directory, File file) {
        try {
            Scenario scenario = new ScenarioLoader(file).load();
            if (scenario.getGameType() != GameType.TW) {
                LOGGER.debug("[ScenarioList] {} left out: it is a {} scenario", file, scenario.getGameType());
                return null;
            }
            return ScenarioSummary.of(SaveGameFiles.displayName(directory, file), scenario);
        } catch (Exception e) {
            LOGGER.debug("[ScenarioList] {} left out: {}", file, e.getMessage());
            return null;
        }
    }

    /**
     * Loads the scenario and makes it the server's game. Connected players are not touched; callers that replace a
     * running game remap them afterwards.
     *
     * @return the loaded scenario
     *
     * @throws Exception when the file cannot be read or parsed, or is not a Total Warfare scenario
     */
    public static Scenario start(Server server, TWGameManager gameManager, File file) throws Exception {
        Scenario scenario = new ScenarioLoader(file).load();
        if (scenario.getGameType() != GameType.TW) {
            throw new IllegalArgumentException("Only Total Warfare scenarios can be run on a dedicated server; "
                  + file.getName() + " is " + scenario.getGameType());
        }
        IGame loadedGame = scenario.createGame();
        if (!(loadedGame instanceof Game game)) {
            throw new IllegalArgumentException("Only Total Warfare scenarios can be run on a dedicated server: "
                  + file.getName());
        }
        server.setGame(game);
        scenario.applyDamage(gameManager);
        gameManager.calculatePlayerInitialCounts();
        LOGGER.info("Started scenario {} from {}", scenario.getName(), file.getAbsolutePath());
        return scenario;
    }

    /**
     * @return the names of the factions in the server's game that nobody has claimed yet, joined with commas
     */
    public static String unclaimedFactions(Server server) {
        return String.join(", ", server.getGame().getPlayersList().stream()
              .filter(Player::isGhost)
              .map(Player::getName)
              .toList());
    }
}
