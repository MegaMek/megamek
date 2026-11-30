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

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import megamek.common.scenario.editor.ScenarioProblem.Kind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The quick check catches mistakes as they are made; the load check runs the real scenario loader.
 *
 * <p>The load check uses a board from the test resources and a unit found both in mm-data and in
 * {@code testresources/data/mekfiles}, because some test fixtures leave the shared unit cache pointed at the small
 * test set.</p>
 */
class ScenarioCheckerTest {

    private static final Predicate<String> KNOWN_UNITS = Set.of("Atlas AS7-D", "Locust LCT-1V")::contains;
    private static final File TEST_BOARD = new File("testresources/data/scenarios/test_setups/testiceonwater.board");

    @TempDir
    Path tempDir;

    @Test
    void completeScenarioHasNoProblems() {
        assertEquals(List.of(), kinds(ScenarioChecker.quickCheck(completeScenario(), KNOWN_UNITS)));
    }

    @Test
    void newScenarioNeedsAMapAndAFaction() {
        List<Kind> kinds = kinds(ScenarioChecker.quickCheck(ScenarioDocument.createNew(), KNOWN_UNITS));

        assertEquals(List.of(Kind.NO_MAP, Kind.NO_FACTIONS), kinds);
    }

    @Test
    void unknownUnitNameIsReported() {
        ScenarioDocument document = completeScenario();
        document.getFactions().getFirst().getUnits().getFirst().setFullName("Atlas AS7-Z");

        List<ScenarioProblem> problems = ScenarioChecker.quickCheck(document, KNOWN_UNITS);

        assertEquals(List.of(Kind.UNIT_NOT_FOUND), kinds(problems));
        assertEquals(List.of("Atlas AS7-Z"), problems.getFirst().arguments());
    }

    @Test
    void duplicateIdsAcrossFactionsAreReported() {
        ScenarioDocument document = completeScenario();
        document.getFactions().get(1).getUnits().getFirst().setId(1);

        assertEquals(List.of(Kind.DUPLICATE_UNIT_ID), kinds(ScenarioChecker.quickCheck(document, KNOWN_UNITS)));
    }

    @Test
    void emptyAndDuplicateFactionsAreReported() {
        ScenarioDocument document = completeScenario();
        document.addFaction("Raiders");

        List<Kind> kinds = kinds(ScenarioChecker.quickCheck(document, KNOWN_UNITS));

        assertEquals(List.of(Kind.DUPLICATE_FACTION_NAME, Kind.FACTION_NO_UNITS), kinds);
    }

    @Test
    void droppedCommentsAreMentioned() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(completeScenario().toYaml() + "# note one\n# note two\n");

        List<ScenarioProblem> problems = ScenarioChecker.quickCheck(document, KNOWN_UNITS);

        assertEquals(List.of(Kind.COMMENTS_DROPPED), kinds(problems));
        assertEquals(List.of("2"), problems.getFirst().arguments());
    }

    @Test
    void scenarioThatLoadsPassesTheLoadCheck() throws Exception {
        ScenarioDocument document = completeScenario();
        Files.copy(TEST_BOARD.toPath(), tempDir.resolve(TEST_BOARD.getName()));

        ScenarioProblem result = ScenarioChecker.loadCheck(document, tempDir.toFile());

        assertEquals(Kind.LOADS, result.kind(), String.valueOf(result.arguments()));
        assertEquals(List.of(TEST_BOARD.getName()), listFiles(tempDir), "the check file is deleted");
    }

    @Test
    void missingBoardFailsTheLoadCheckWithTheLoadersReason() {
        ScenarioDocument document = completeScenario();
        document.setMapFile("no such board.board");

        ScenarioProblem result = ScenarioChecker.loadCheck(document, tempDir.toFile());

        assertEquals(Kind.LOAD_FAILED, result.kind());
        assertTrue(result.arguments().getFirst().contains("no such board.board"), result.arguments().getFirst());
        assertEquals(List.of(), listFiles(tempDir), "the check file is deleted");
    }

    private static ScenarioDocument completeScenario() {
        ScenarioDocument document = ScenarioDocument.createNew();
        document.setName("Checker Test");
        document.setMapFile(TEST_BOARD.getName());
        ScenarioFaction commandLance = document.addFaction("Command Lance");
        commandLance.setDeployEdge("S");
        ScenarioUnit atlas = commandLance.addUnit("Atlas AS7-D", 1);
        atlas.setPosition(new HexPosition(3, 3));
        atlas.setFacing(0);
        ScenarioFaction raiders = document.addFaction("Raiders");
        raiders.setDeployEdge("N");
        raiders.addUnit("Locust LCT-1V", 2);
        return document;
    }

    private static List<Kind> kinds(List<ScenarioProblem> problems) {
        List<Kind> result = new ArrayList<>();
        for (ScenarioProblem problem : problems) {
            result.add(problem.kind());
        }
        return result;
    }

    private static List<String> listFiles(Path directory) {
        List<String> names = new ArrayList<>();
        File[] files = directory.toFile().listFiles();
        if (files != null) {
            for (File file : files) {
                names.add(file.getName());
            }
        }
        return names;
    }
}
