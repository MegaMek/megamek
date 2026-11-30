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
package megamek.common.scenario.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;

import megamek.common.Player;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.game.IGame;
import megamek.common.options.IOption;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.scenario.Scenario;
import megamek.common.scenario.ScenarioLoader;
import megamek.common.units.Entity;
import megamek.common.units.IAero;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The save-load-compare harness: a scenario opened in the editor's model and saved again, with nothing changed, must
 * load as the same game as the file it came from. That is the proof that the editor loses nothing it does not show.
 *
 * <p>It runs over every V2 scenario in the test resources and, where the game data is present, over the shipped
 * scenarios too. Each file is loaded a few times first; whatever differs between those loads is random (a surprise
 * board, a random pilot name) and is left out of the comparison.</p>
 */
class ScenarioRoundTripTest {

    private static final Path TEST_SCENARIOS = Path.of("testresources");
    private static final Path SHIPPED_SCENARIOS = Path.of("data/scenarios");
    /** How often a file is loaded to find what is random in it. The wind direction, rolled at load, is left out. */
    private static final int BASELINE_LOADS = 3;
    /** The test resources hold more V2 scenarios than this; fewer compared means the harness went blind. */
    private static final int MIN_TEST_SCENARIOS = 20;

    /**
     * What happened to the scenarios of one folder.
     *
     * @param compared   how many loaded and were compared
     * @param notLoading the files whose original does not load, which is not this harness's business
     * @param different  one line per difference found
     */
    private record Outcome(int compared, List<String> notLoading, List<String> different) {}

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void scenariosInTheTestResourcesSurviveTheEditor() throws Exception {
        Outcome outcome = roundTripAll(TEST_SCENARIOS);

        assertEquals(List.of(), outcome.different(), "the editor changed what these scenarios load as");
        assertTrue(outcome.compared() >= MIN_TEST_SCENARIOS, "only " + outcome.compared()
              + " scenarios were compared; not loading: " + outcome.notLoading());
    }

    @Test
    void shippedScenariosSurviveTheEditor() throws Exception {
        assumeTrue(Files.isDirectory(SHIPPED_SCENARIOS),
              "the game data is not here, so the shipped scenarios cannot be checked");

        Outcome outcome = roundTripAll(SHIPPED_SCENARIOS);

        assertEquals(List.of(), outcome.different(), "the editor changed what these scenarios load as");
        assertTrue(outcome.compared() > 0, "no scenario was compared; not loading: " + outcome.notLoading());
    }

    private static Outcome roundTripAll(Path folder) throws IOException {
        int compared = 0;
        List<String> notLoading = new ArrayList<>();
        List<String> different = new ArrayList<>();
        for (Path file : v2Scenarios(folder)) {
            List<String> first;
            List<String> stable;
            try {
                first = describe(file.toFile());
                // what loads of the same file disagree on is random, and cannot be compared
                stable = new ArrayList<>(first);
                for (int load = 1; load < BASELINE_LOADS; load++) {
                    stable.retainAll(describe(file.toFile()));
                }
            } catch (Exception | LinkageError exception) {
                notLoading.add(file.toString());
                continue;
            }
            File copy = new File(file.toFile().getParentFile(), "round-trip-" + file.getFileName());
            try {
                ScenarioDocument.load(file.toFile()).save(copy);
                List<String> afterEditor = describe(copy);
                compared++;
                for (String line : stable) {
                    if (!afterEditor.contains(line)) {
                        different.add(file + " lost: " + line);
                    }
                }
                if (afterEditor.size() != first.size()) {
                    different.add(file + " has " + afterEditor.size() + " facts after the editor, was "
                          + first.size());
                }
            } catch (Exception | LinkageError exception) {
                different.add(file + " no longer loads after the editor: " + exception);
            } finally {
                Files.deleteIfExists(copy.toPath());
            }
        }
        return new Outcome(compared, notLoading, different);
    }

    private static List<Path> v2Scenarios(Path folder) throws IOException {
        List<Path> result = new ArrayList<>();
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".mms")).sorted().toList()) {
                if (Files.readString(file).contains("MMSVersion: 2")) {
                    result.add(file);
                }
            }
        }
        return result;
    }

    /** Loads a scenario and lists what the game holds, one fact per line. */
    private static List<String> describe(File file) throws Exception {
        Scenario scenario = new ScenarioLoader(file).load();
        IGame loaded = scenario.createGame();
        List<String> facts = new ArrayList<>();
        facts.add("single player " + scenario.isSinglePlayer() + ", fixed options "
              + scenario.hasFixedGameOptions() + ", fixed conditions " + scenario.hasFixedPlanetaryConditions());
        if (!(loaded instanceof Game game)) {
            facts.add("game type " + loaded.getClass().getSimpleName() + " with "
                  + loaded.getInGameObjects().size() + " units");
            return facts;
        }
        facts.add("board " + game.getBoard().getWidth() + "x" + game.getBoard().getHeight() + ", "
              + game.getBoards().size() + " boards");
        PlanetaryConditions conditions = game.getPlanetaryConditions();
        facts.add("conditions " + conditions.getTemperature() + " " + conditions.getGravity() + " "
              + conditions.getLight() + " " + conditions.getWeather() + " " + conditions.getFog() + " "
              + conditions.getAtmosphere() + " " + conditions.getWind());
        TreeSet<String> optionsOn = new TreeSet<>();
        Enumeration<IOption> options = game.getOptions().getOptions();
        while (options.hasMoreElements()) {
            IOption option = options.nextElement();
            if ((option.getType() == IOption.BOOLEAN) && option.booleanValue()) {
                optionsOn.add(option.getName());
            }
        }
        facts.add("options on " + optionsOn);
        for (Player player : game.getPlayersList()) {
            facts.add("player " + player.getName() + " team " + player.getTeam() + " start "
                  + player.getStartingPos() + "/" + player.getStartOffset() + "/" + player.getStartWidth()
                  + " camo " + player.getCamouflage().getFilename() + " bot "
                  + (scenario.getBotInfo(player.getName()) != null));
        }
        for (Entity unit : game.getEntitiesVector()) {
            facts.add(describe(game, unit));
        }
        facts.add("ground objects " + game.getGroundObjects().size());
        return facts;
    }

    private static String describe(Game game, Entity unit) {
        StringBuilder fact = new StringBuilder("unit ").append(unit.getId()).append(' ')
              .append(unit.getShortNameRaw()).append(" of ").append(game.getPlayer(unit.getOwnerId()).getName());
        fact.append(" at ").append(unit.getPosition()).append(" board ").append(unit.getBoardId())
              .append(" facing ").append(unit.getFacing()).append(" round ").append(unit.getDeployRound())
              .append(" elevation ").append(unit.getElevation()).append(" offboard ").append(unit.isOffBoard());
        if (unit instanceof IAero aero) {
            fact.append(" altitude ").append(unit.getAltitude()).append(" velocity ")
                  .append(aero.getCurrentVelocity());
        }
        if (unit.getCrew() != null) {
            fact.append(" pilot ").append(unit.getCrew().getName(0)).append(' ')
                  .append(unit.getCrew().getGunnery(0)).append('/').append(unit.getCrew().getPiloting(0))
                  .append(" hits ").append(unit.getCrew().getHits(0));
        }
        fact.append(" armor");
        for (int location = 0; location < unit.locations(); location++) {
            fact.append(' ').append(unit.getArmor(location)).append('/').append(unit.getInternal(location));
        }
        fact.append(" master ").append((unit.getC3Master() == null) ? "-" : unit.getC3Master().getId())
              .append(" carried by ").append(unit.getTransportId()).append(" commander ")
              .append(unit.isCommander()).append(" prone ").append(unit.isProne()).append(" hidden ")
              .append(unit.isHidden());
        return fact.toString();
    }
}
