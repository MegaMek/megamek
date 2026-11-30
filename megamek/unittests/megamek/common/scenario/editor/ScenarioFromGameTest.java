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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import megamek.common.Configuration;
import megamek.common.Player;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.loaders.MapSettings;
import megamek.common.loaders.MekFileParser;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.Light;
import megamek.common.planetaryConditions.Weather;
import megamek.common.planetaryConditions.Wind;
import megamek.common.scenario.Scenario;
import megamek.common.scenario.ScenarioLoader;
import megamek.common.scenario.editor.ScenarioFromGame.Note;
import megamek.common.scenario.editor.ScenarioFromGame.NoteKind;
import megamek.common.scenario.editor.ScenarioFromGame.Result;
import megamek.common.scenario.editor.ScenarioFromGame.Settings;
import megamek.common.units.Entity;
import megamek.server.ServerBoardHelper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A lobby saved as a scenario must load again, through the real scenario loader, as the same game: the same sides,
 * teams and start edges, the same units and pilots, the same map size, weather and game options.
 */
class ScenarioFromGameTest {

    private static final File TEST_BOARDS = new File("testresources/data/scenarios/test_setups");
    private static final String TEST_BOARD = "testiceonwater";
    private static final int BOARD_WIDTH = 26;
    private static final int BOARD_HEIGHT = 12;
    private static File boardsDirBefore;

    @TempDir
    Path tempDir;

    @BeforeAll
    static void useTheTestBoards() {
        EquipmentType.initializeTypes();
        boardsDirBefore = Configuration.boardsDir();
        Configuration.setBoardsDir(TEST_BOARDS);
    }

    @AfterAll
    static void restoreTheBoards() {
        Configuration.setBoardsDir(boardsDirBefore);
    }

    @Test
    void savedLobbyLoadsAsTheSameGame() throws Exception {
        Game lobby = lobbyGame();
        File target = tempDir.resolve("Saved Lobby.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("Saved Lobby",
              "A lance meets a scout.", true, 0), target);
        Game loaded = (Game) loadScenario(result.scenarioFile()).createGame();

        assertEquals(List.of("Defenders", "Raiders"), playerNames(loaded));
        Player defenders = loaded.getPlayersList().getFirst();
        Player raiders = loaded.getPlayersList().get(1);
        assertEquals(1, defenders.getTeam());
        assertEquals(2, raiders.getTeam());
        assertEquals(6, defenders.getStartingPos(), "S");
        assertEquals(2, raiders.getStartingPos(), "N");
        assertEquals(2, raiders.getStartOffset());
        assertEquals(5, raiders.getStartWidth());

        assertEquals(2, loaded.getEntitiesVector().size());
        Entity atlas = loaded.getPlayerEntities(defenders, false).getFirst();
        assertEquals("Atlas AS7-D", atlas.getShortNameRaw());
        assertEquals("Sgt. Adaeze Okonkwo", atlas.getCrew().getName(0));
        assertEquals("Anvil", atlas.getCrew().getNickname(0));
        assertEquals(3, atlas.getCrew().getGunnery(0));
        assertEquals(4, atlas.getCrew().getPiloting(0));
        assertEquals(2, atlas.getCrew().getOptions().intOption(OptionsConstants.EDGE));
        assertTrue(atlas.getCrew().getOptions().booleanOption(OptionsConstants.PILOT_DODGE_MANEUVER));
        assertTrue(atlas.isCommander());
        Entity locust = loaded.getPlayerEntities(raiders, false).getFirst();
        assertEquals("Locust LCT-1V", locust.getShortNameRaw());
        assertEquals(3, locust.getDeployRound());

        assertEquals(lobby.getBoard().getWidth(), loaded.getBoard().getWidth());
        assertEquals(lobby.getBoard().getHeight(), loaded.getBoard().getHeight());
        assertEquals(Light.DUSK, loaded.getPlanetaryConditions().getLight());
        assertEquals(Weather.HEAVY_RAIN, loaded.getPlanetaryConditions().getWeather());
        assertEquals(Wind.STRONG_GALE, loaded.getPlanetaryConditions().getWind());
        assertEquals(-15, loaded.getPlanetaryConditions().getTemperature());
        assertTrue(loaded.getOptions().booleanOption(OptionsConstants.ADVANCED_DOUBLE_BLIND));
        assertTrue(loaded.getOptions().booleanOption(OptionsConstants.EDGE));
    }

    @Test
    void writesTheBoardAndTheOptionsBesideTheScenario() throws Exception {
        File target = tempDir.resolve("Two Files More").toFile();

        Result result = ScenarioFromGame.write(lobbyGame(), mapSettings(), new Settings("Two Files More", "",
              false, 0), target);

        assertEquals("Two Files More.mms", result.scenarioFile().getName(), "the suffix is added");
        assertTrue(Files.exists(tempDir.resolve("Two Files More.board")));
        assertTrue(Files.exists(tempDir.resolve("Two Files More_options.xml")));
        String yaml = Files.readString(result.scenarioFile().toPath());
        assertTrue(yaml.contains("MMSVersion: 2"), yaml);
        assertTrue(yaml.contains("singleplayer: false"), yaml);
        assertFalse(yaml.contains("description:"), "an empty briefing is left out");
    }

    @Test
    void chosenPlayerIsWrittenFirstSoSinglePlayerGivesThemTheHumanSide() throws Exception {
        File target = tempDir.resolve("Raiders First.mms").toFile();

        Result result = ScenarioFromGame.write(lobbyGame(), mapSettings(), new Settings("Raiders First", "",
              true, 1), target);

        ScenarioDocument document = ScenarioDocument.load(result.scenarioFile());
        assertEquals("Raiders", document.getFactions().getFirst().getName());
        assertEquals("Defenders", document.getFactions().get(1).getName());
    }

    @Test
    void whatTheFileCannotHoldIsReported() throws Exception {
        Game lobby = lobbyGame();
        Player observer = new Player(2, "Watcher");
        lobby.addPlayer(2, observer);
        lobby.getPlayer(1).setNbrMFConventional(3);
        File target = tempDir.resolve("Losses.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("Losses", "", true, 0), target);

        List<NoteKind> kinds = new ArrayList<>();
        for (Note note : ScenarioFromGame.losses(result)) {
            kinds.add(note.kind());
        }
        assertEquals(List.of(NoteKind.MINEFIELDS, NoteKind.PLAYER_WITHOUT_UNITS), kinds);
        assertEquals(2, ScenarioDocument.load(result.scenarioFile()).getFactions().size(), "no Watcher side");
    }

    @Test
    void savedScenarioOpensInTheEditorWithNoProblems() throws Exception {
        File target = tempDir.resolve("Editor.mms").toFile();
        Result result = ScenarioFromGame.write(lobbyGame(), mapSettings(), new Settings("Editor", "", true, 0),
              target);

        ScenarioDocument document = ScenarioDocument.load(result.scenarioFile());

        assertEquals(List.of(), ScenarioChecker.quickCheck(document, fullName -> true));
        assertEquals(1, document.getFactions().getFirst().getUnits().getFirst().getId(), "lobby id 0 becomes 1");
        assertEquals(1, document.loadBoards(tempDir.toFile()).size());
    }

    private static Game lobbyGame() throws Exception {
        Game game = new Game();
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        game.getOptions().getOption(OptionsConstants.EDGE).setValue(true);
        game.getOptions().getOption(OptionsConstants.RPG_PILOT_ADVANTAGES).setValue(true);
        game.getPlanetaryConditions().setLight(Light.DUSK);
        game.getPlanetaryConditions().setWeather(Weather.HEAVY_RAIN);
        game.getPlanetaryConditions().setWind(Wind.STRONG_GALE);
        game.getPlanetaryConditions().setTemperature(-15);

        Player defenders = new Player(0, "Defenders");
        defenders.setTeam(1);
        defenders.setStartingPos(6);
        game.addPlayer(0, defenders);
        Player raiders = new Player(1, "Raiders");
        raiders.setTeam(2);
        raiders.setStartingPos(2);
        raiders.setStartOffset(2);
        raiders.setStartWidth(5);
        game.addPlayer(1, raiders);

        Entity atlas = loadUnit("Atlas AS7-D");
        atlas.setOwner(defenders);
        atlas.setId(0);
        atlas.getCrew().setName("Sgt. Adaeze Okonkwo", 0);
        atlas.getCrew().setNickname("Anvil", 0);
        atlas.getCrew().setGunnery(3, 0);
        atlas.getCrew().setPiloting(4, 0);
        atlas.getCrew().getOptions().getOption(OptionsConstants.EDGE).setValue(2);
        atlas.getCrew().getOptions().getOption(OptionsConstants.PILOT_DODGE_MANEUVER).setValue(true);
        atlas.setCommander(true);
        game.addEntity(atlas);

        Entity locust = loadUnit("Locust LCT-1V");
        locust.setOwner(raiders);
        locust.setId(1);
        locust.setDeployRound(3);
        game.addEntity(locust);

        game.setBoard(ServerBoardHelper.getPossibleGameBoard(mapSettings(), false));
        return game;
    }

    private static MapSettings mapSettings() {
        MapSettings mapSettings = MapSettings.getInstance();
        mapSettings.setBoardSize(BOARD_WIDTH, BOARD_HEIGHT);
        mapSettings.setMapSize(1, 1);
        mapSettings.setBoardsSelectedVector(new ArrayList<>(List.of(TEST_BOARD)));
        return mapSettings;
    }

    private static Entity loadUnit(String fullName) throws Exception {
        MekSummary summary = MekSummaryCache.getInstance().getMek(fullName);
        assertNotNull(summary, fullName);
        return new MekFileParser(summary.getSourceFile(), summary.getEntryName()).getEntity();
    }

    private static Scenario loadScenario(File file) throws Exception {
        return new ScenarioLoader(file).load();
    }

    private static List<String> playerNames(Game game) {
        List<String> names = new ArrayList<>();
        for (Player player : game.getPlayersList()) {
            names.add(player.getName());
        }
        return names;
    }
}
