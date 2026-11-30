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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.scenario.ScenarioLoader;
import megamek.common.scenario.editor.ScenarioObjective.Scheme;
import megamek.common.scenario.editor.ScenarioProblem.Kind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Objective flags are read and written without touching the keys the editor does not show, and the hex is given as
 * the board shows it although the file counts it from zero.
 */
class ScenarioObjectiveTest {

    private static final File TEST_BOARD = new File("testresources/data/scenarios/test_setups/testiceonwater.board");

    private static final String WITH_OBJECTIVES = """
          MMSVersion: 2
          name: Flags
          map: board.board
          factions:
          - name: Defenders
            objectives:
            - name: Supply Depot
              at: [ 8, 14 ]
              controlRadius: 1
              vp: 3
              scheme: hold
              turns: 4
              variants: [ fragile ]
            units:
            - fullname: Atlas AS7-D
              id: 1
          - name: Raiders
            units:
            - fullname: Locust LCT-1V
              id: 2
          """;

    @TempDir
    Path tempDir;

    @Test
    void readsAnObjectiveWithTheHexAsTheBoardShowsIt() throws Exception {
        ScenarioObjective depot = firstObjective(ScenarioDocument.fromYaml(WITH_OBJECTIVES));

        assertEquals("Supply Depot", depot.getName());
        assertEquals(new HexPosition(9, 15), depot.getPosition(), "the file's [8, 14] is hex 0915");
        assertEquals(3, depot.getVictoryPoints());
        assertEquals(1, depot.getControlRadius());
        assertEquals(Scheme.HOLD, depot.getScheme());
    }

    @Test
    void movingAnObjectiveKeepsTheKeysTheEditorDoesNotShow() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES);
        firstObjective(document).setPosition(new HexPosition(3, 4));
        firstObjective(document).setVictoryPoints(5);

        ScenarioDocument reread = ScenarioDocument.fromYaml(document.toYaml());
        ScenarioObjective depot = firstObjective(reread);

        assertEquals(new HexPosition(3, 4), depot.getPosition());
        assertEquals(5, depot.getVictoryPoints());
        assertTrue(document.toYaml().contains("at: [2, 3]"), document.toYaml());
        assertTrue(document.toYaml().contains("turns: 4"), document.toYaml());
        assertTrue(document.toYaml().contains("variants: [fragile]"), document.toYaml());
    }

    @Test
    void defaultsAreNotWrittenToTheFile() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES);
        ScenarioObjective depot = firstObjective(document);
        depot.setScheme(Scheme.STANDARD);
        depot.setControlRadius(0);

        assertFalse(document.toYaml().contains("scheme:"), document.toYaml());
        assertFalse(document.toYaml().contains("controlRadius:"), document.toYaml());
        assertEquals(Scheme.STANDARD, depot.getScheme());
        assertEquals(0, depot.getControlRadius());
    }

    @Test
    void unknownSchemeIsReportedAsUnknownAndKept() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES.replace("scheme: hold",
              "scheme: siege"));

        assertNull(firstObjective(document).getScheme());
        assertTrue(document.toYaml().contains("scheme: siege"), document.toYaml());
    }

    @Test
    void addedObjectiveLoadsAndRemovingTheLastRemovesTheKey() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES);
        ScenarioFaction raiders = document.getFactions().get(1);
        ScenarioObjective relay = raiders.addObjective("Comms Relay");
        relay.setPosition(new HexPosition(2, 2));
        relay.setScheme(Scheme.RAID);

        assertEquals(List.of(relay), raiders.getObjectives());
        assertTrue(document.toYaml().contains("scheme: raid"), document.toYaml());

        raiders.removeObjective(relay);

        assertEquals(List.of(), raiders.getObjectives());
        assertEquals(1, document.toYaml().split("objectives:", -1).length - 1, "only the Defenders keep the key");
    }

    @Test
    void scenarioWithEditedObjectivesPassesTheLoadCheck() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES.replace("board.board",
              TEST_BOARD.getName()));
        Files.copy(TEST_BOARD.toPath(), tempDir.resolve(TEST_BOARD.getName()));
        firstObjective(document).setPosition(new HexPosition(4, 4));
        ScenarioObjective relay = document.getFactions().get(1).addObjective("Comms Relay");
        relay.setPosition(new HexPosition(6, 6));
        relay.setScheme(Scheme.RAID);

        ScenarioProblem result = ScenarioChecker.loadCheck(document, tempDir.toFile());

        assertEquals(Kind.LOADS, result.kind(), String.valueOf(result.arguments()));
    }

    @Test
    void newFlagIsWrittenWithTheHexKeyThatCountsLikeTheBoard() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES);
        ScenarioObjective relay = document.getFactions().get(1).addObjective("Comms Relay");
        relay.setPosition(new HexPosition(9, 15));

        assertTrue(document.toYaml().contains("hex: [9, 15]"), document.toYaml());
        assertEquals(new HexPosition(9, 15), relay.getPosition());
        assertEquals(new HexPosition(9, 15), firstObjective(document).getPosition(),
              "and the old at: [8, 14] of the first flag is the same hex");
    }

    @Test
    void hexKeyIsReadAsAListOrAsTheHexNumberInQuotes() throws Exception {
        ScenarioDocument asList = ScenarioDocument.fromYaml(WITH_OBJECTIVES.replace("at: [ 8, 14 ]",
              "hex: [ 9, 15 ]"));
        ScenarioDocument asNumber = ScenarioDocument.fromYaml(WITH_OBJECTIVES.replace("at: [ 8, 14 ]",
              "hex: \"0915\""));

        assertEquals(new HexPosition(9, 15), firstObjective(asList).getPosition());
        assertEquals(new HexPosition(9, 15), firstObjective(asNumber).getPosition());
    }

    @Test
    void loaderPutsAHexKeyFlagOnTheHexTheBoardShows() throws Exception {
        Files.copy(TEST_BOARD.toPath(), tempDir.resolve(TEST_BOARD.getName()));
        File file = tempDir.resolve("hex.mms").toFile();
        Files.writeString(file.toPath(), WITH_OBJECTIVES.replace("board.board", TEST_BOARD.getName())
              .replace("at: [ 8, 14 ]", "hex: \"0304\""));

        Game game = (Game) new ScenarioLoader(file).load().createGame();

        assertEquals(1, game.getGroundObjects(new Coords(2, 3)).size(), "hex 0304 is column 3, row 4");
    }

    @Test
    void bareHexNumberIsRefusedBecauseYamlMayReadItInBaseEight() throws Exception {
        Files.copy(TEST_BOARD.toPath(), tempDir.resolve(TEST_BOARD.getName()));
        File file = tempDir.resolve("bare.mms").toFile();
        Files.writeString(file.toPath(), WITH_OBJECTIVES.replace("board.board", TEST_BOARD.getName())
              .replace("at: [ 8, 14 ]", "hex: 0304"));

        ScenarioProblem result = ScenarioChecker.loadCheck(ScenarioDocument.load(file), tempDir.toFile());

        assertEquals(Kind.LOAD_FAILED, result.kind());
    }

    @Test
    void quickCheckReportsFlagsTheLoaderWouldRefuse() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES);
        ScenarioFaction raiders = document.getFactions().get(1);
        raiders.addObjective("No Hex Yet");
        raiders.addObjective("Same Hex").setPosition(new HexPosition(9, 15));
        raiders.addObjective("").setPosition(new HexPosition(1, 1));

        List<Kind> kinds = new ArrayList<>();
        for (ScenarioProblem problem : ScenarioChecker.quickCheck(document, fullName -> true)) {
            kinds.add(problem.kind());
        }

        assertEquals(List.of(Kind.OBJECTIVE_NO_HEX, Kind.OBJECTIVES_SHARE_HEX, Kind.OBJECTIVE_NO_NAME), kinds);
    }

    @Test
    void loadsTheBoardForThePreviewAndCountsKeptSections() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES.replace("board.board",
              TEST_BOARD.getName()) + "messages:\n- text: one\n- text: two\n");
        Files.copy(TEST_BOARD.toPath(), tempDir.resolve(TEST_BOARD.getName()));

        List<Board> boards = document.loadBoards(tempDir.toFile());

        assertEquals(1, boards.size());
        assertTrue(boards.getFirst().getWidth() > 0);
        assertEquals(2, document.sectionSize("messages"));
        assertEquals(0, document.sectionSize("options"));
    }

    @Test
    void missingBoardGivesTheLoadersReasonAndMapSignatureFollowsTheMap() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(WITH_OBJECTIVES);
        String before = document.mapSignature();

        ScenarioEditorException exception = assertThrows(
              ScenarioEditorException.class, () -> document.loadBoards(tempDir.toFile()));
        assertTrue(exception.getMessage().contains("board.board"), exception.getMessage());

        document.setMapFile("other.board");
        assertFalse(before.equals(document.mapSignature()));
    }

    private static ScenarioObjective firstObjective(ScenarioDocument document) {
        return document.getFactions().getFirst().getObjectives().getFirst();
    }
}
