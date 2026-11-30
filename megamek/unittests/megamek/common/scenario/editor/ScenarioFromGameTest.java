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
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import megamek.client.bot.AIType;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.client.bot.princess.CardinalEdge;
import megamek.client.bot.princess.CombatPosture;
import megamek.common.Configuration;
import megamek.common.CriticalSlot;
import megamek.common.OffBoardDirection;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.BombLoadout;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.enums.BombType.BombTypeEnum;
import megamek.common.game.Game;
import megamek.common.icons.Camouflage;
import megamek.common.jacksonAdapters.BotParser;
import megamek.common.jacksonAdapters.BotParser.PrincessRecord;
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
import megamek.common.scenario.editor.ScenarioFromGame.BotSetup;
import megamek.common.scenario.editor.ScenarioFromGame.Note;
import megamek.common.scenario.editor.ScenarioFromGame.NoteKind;
import megamek.common.scenario.editor.ScenarioFromGame.Result;
import megamek.common.scenario.editor.ScenarioFromGame.Settings;
import megamek.common.units.Entity;
import megamek.common.units.IAero;
import megamek.common.units.IBomber;
import megamek.common.units.Mek;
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

    @Test
    void unitStateAndLinksSurviveTheSave() throws Exception {
        Game lobby = lobbyGame();
        Player defenders = lobby.getPlayer(0);
        Entity atlas = lobby.getEntity(0);
        atlas.setArmor(atlas.getOArmor(Mek.LOC_CENTER_TORSO) - 7, Mek.LOC_CENTER_TORSO);
        atlas.setInternal(atlas.getOInternal(Mek.LOC_LEFT_ARM) - 2, Mek.LOC_LEFT_ARM);
        AmmoMounted firstBin = atlas.getAmmo().getFirst();
        firstBin.setShotsLeft(3);

        Entity master = loadUnit("Atlas AS7-CM");
        master.setOwner(defenders);
        master.setId(2);
        lobby.addEntity(master);
        Entity slave = loadUnit("Atlas AS7-C");
        slave.setOwner(defenders);
        slave.setId(3);
        lobby.addEntity(slave);
        slave.setC3Master(master, true);
        Entity spotter = loadUnit("Locust LCT-1V");
        spotter.setOwner(defenders);
        spotter.setId(4);
        spotter.setOffBoard(20, OffBoardDirection.SOUTH);
        lobby.addEntity(spotter);
        Entity fighter = loadUnit("Cheetah F-11");
        fighter.setOwner(defenders);
        fighter.setId(5);
        fighter.setAltitude(4);
        ((IAero) fighter).setCurrentVelocity(6);
        lobby.addEntity(fighter);
        File target = tempDir.resolve("State.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("State", "", true, 0), target);
        Game loaded = (Game) loadScenario(result.scenarioFile()).createGame();

        Entity loadedAtlas = loaded.getEntity(1);
        assertEquals(atlas.getOArmor(Mek.LOC_CENTER_TORSO) - 7, loadedAtlas.getArmor(Mek.LOC_CENTER_TORSO));
        assertEquals(atlas.getOInternal(Mek.LOC_LEFT_ARM) - 2, loadedAtlas.getInternal(Mek.LOC_LEFT_ARM));
        assertEquals(atlas.getOArmor(Mek.LOC_HEAD), loadedAtlas.getArmor(Mek.LOC_HEAD), "untouched armor");
        assertEquals(3, loadedAtlas.getAmmo().getFirst().getBaseShotsLeft());

        Entity loadedSlave = loaded.getEntity(4);
        assertNotNull(loadedSlave.getC3Master(), "the C3 slave is linked again");
        assertEquals(3, loadedSlave.getC3Master().getId(), "to the master, whose file id is one higher");

        Entity loadedSpotter = loaded.getEntity(5);
        assertTrue(loadedSpotter.isOffBoard());
        assertEquals(OffBoardDirection.SOUTH, loadedSpotter.getOffBoardDirection());
        assertEquals(20, loadedSpotter.getOffBoardDistance());

        Entity loadedFighter = loaded.getEntity(6);
        assertEquals(4, loadedFighter.getAltitude());
        assertEquals(6, ((IAero) loadedFighter).getCurrentVelocity());
        assertEquals(List.of(), ScenarioFromGame.losses(result), "nothing of this is reported as lost any more");
    }

    @Test
    void bombsAndCriticalHitsSurviveTheSave() throws Exception {
        Game lobby = lobbyGame();
        Entity atlas = lobby.getEntity(0);
        int hitSlot = firstEquipmentSlot(atlas, Mek.LOC_RIGHT_TORSO);
        atlas.getCritical(Mek.LOC_RIGHT_TORSO, hitSlot).setHit(true);
        Entity fighter = loadUnit("Cheetah F-11");
        fighter.setOwner(lobby.getPlayer(0));
        fighter.setId(2);
        BombLoadout bombs = new BombLoadout();
        bombs.put(BombTypeEnum.HE, 2);
        ((IBomber) fighter).setExtBombChoices(bombs);
        lobby.addEntity(fighter);
        File target = tempDir.resolve("Bombs.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("Bombs", "", true, 0), target);
        Game loaded = (Game) loadScenario(result.scenarioFile()).createGame();

        assertTrue(loaded.getEntity(1).getCritical(Mek.LOC_RIGHT_TORSO, hitSlot).isHit());
        assertFalse(loaded.getEntity(1).getCritical(Mek.LOC_RIGHT_TORSO, hitSlot + 1).isHit());
        JsonNode fighterNode = new ObjectMapper(new YAMLFactory()).readTree(result.scenarioFile())
              .get("factions").get(0).get("units").get(1);
        assertEquals(2, fighterNode.get("bombs").get("external").get("HE").asInt());
        assertEquals(2, loaded.getEntity(3).getBombs().size(), "the loader mounted both bombs");
    }

    private static int firstEquipmentSlot(Entity unit, int location) {
        for (int slot = 0; slot < unit.getNumberOfCriticalSlots(location); slot++) {
            CriticalSlot criticalSlot = unit.getCritical(location, slot);
            if ((criticalSlot != null) && (criticalSlot.getType() == CriticalSlot.TYPE_EQUIPMENT)) {
                return slot;
            }
        }
        throw new IllegalStateException("No equipment slot in location " + location);
    }

    @Test
    void secondCrewMemberOwnCamoAndChangedQuirksSurviveTheSave() throws Exception {
        Game lobby = lobbyGame();
        Entity dualCockpit = loadUnit("Atlas AS7-K-DC");
        dualCockpit.setOwner(lobby.getPlayer(0));
        dualCockpit.setId(2);
        dualCockpit.getCrew().setName("Lt. Imani Achterberg", 0);
        dualCockpit.getCrew().setName("WO Tevita Halloran", 1);
        dualCockpit.getCrew().setGunnery(2, 1);
        dualCockpit.getCrew().setPiloting(6, 1);
        dualCockpit.setCamouflage(new Camouflage("Clans/Wolf/", "Alpha Galaxy.jpg"));
        dualCockpit.getQuirks().getOption(OptionsConstants.QUIRK_POS_EASY_PILOT).setValue(true);
        lobby.addEntity(dualCockpit);
        File target = tempDir.resolve("Crew.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("Crew", "", true, 0), target);
        Game loaded = (Game) loadScenario(result.scenarioFile()).createGame();

        Entity loadedUnit = loaded.getEntity(3);
        assertEquals(2, loadedUnit.getCrew().getSlotCount());
        assertEquals("Lt. Imani Achterberg", loadedUnit.getCrew().getName(0));
        assertEquals("WO Tevita Halloran", loadedUnit.getCrew().getName(1));
        assertEquals(2, loadedUnit.getCrew().getGunnery(1));
        assertEquals(6, loadedUnit.getCrew().getPiloting(1));
        assertEquals("Alpha Galaxy.jpg", loadedUnit.getCamouflage().getFilename());
        assertTrue(loadedUnit.getQuirks().booleanOption(OptionsConstants.QUIRK_POS_EASY_PILOT));
        assertFalse(loaded.getEntity(1).getQuirks().booleanOption(OptionsConstants.QUIRK_POS_EASY_PILOT),
              "a unit whose quirks were not changed gets no quirks key");
        assertFalse(Files.readString(result.scenarioFile().toPath()).split("Atlas AS7-K-DC")[0].contains("quirks:"));
        assertEquals(List.of(), ScenarioFromGame.losses(result));
    }

    @Test
    void designThatIsNotInTheUnitListTravelsAsAUnitFile() throws Exception {
        Game lobby = lobbyGame();
        Entity custom = loadUnit("Atlas AS7-D");
        custom.setChassis("Ironclad");
        custom.setModel("ICL-1X");
        custom.setOwner(lobby.getPlayer(0));
        custom.setId(2);
        lobby.addEntity(custom);
        File target = tempDir.resolve("Custom.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("Custom", "", true, 0), target);
        Game loaded = (Game) loadScenario(result.scenarioFile()).createGame();

        assertTrue(Files.exists(tempDir.resolve("Custom_units/Ironclad ICL-1X.mtf")));
        assertEquals("Ironclad ICL-1X", loaded.getEntity(3).getShortNameRaw());
        assertEquals(custom.getWeight(), loaded.getEntity(3).getWeight());
        assertEquals(List.of(), ScenarioFromGame.losses(result));
    }

    @Test
    void gameInProgressIsSavedWithUnitsWhereTheyStand() throws Exception {
        Game running = lobbyGame();
        Entity atlas = running.getEntity(0);
        atlas.setPosition(new Coords(4, 6));
        atlas.setFacing(2);
        atlas.setDeployed(true);
        atlas.setProne(true);
        Entity locust = running.getEntity(1);
        locust.setPosition(new Coords(10, 2));
        locust.setFacing(5);
        locust.setDeployed(true);
        Entity wreck = loadUnit("Locust LCT-1V");
        wreck.setOwner(running.getPlayer(1));
        wreck.setId(2);
        wreck.setDestroyed(true);
        running.addEntity(wreck);
        File target = tempDir.resolve("Running.mms").toFile();

        Result result = ScenarioFromGame.write(running, mapSettings(), new Settings("Running", "", true, 0,
              Map.of(), true), target);
        Game loaded = (Game) loadScenario(result.scenarioFile()).createGame();

        assertEquals(2, loaded.getEntitiesVector().size(), "the destroyed unit is left out");
        Entity loadedAtlas = loaded.getEntity(1);
        assertEquals(new Coords(4, 6), loadedAtlas.getPosition());
        assertEquals(2, loadedAtlas.getFacing());
        assertTrue(loadedAtlas.isProne());
        Entity loadedLocust = loaded.getEntity(2);
        assertEquals(new Coords(10, 2), loadedLocust.getPosition());
        assertEquals(5, loadedLocust.getFacing());
        assertEquals(0, loadedLocust.getDeployRound(), "a unit already on the board is not a reinforcement");
        List<NoteKind> kinds = new ArrayList<>();
        for (Note note : ScenarioFromGame.losses(result)) {
            kinds.add(note.kind());
        }
        assertEquals(List.of(NoteKind.TURN_STATE, NoteKind.UNIT_OUT_OF_PLAY), kinds);
    }

    @Test
    void botSettingsAreWrittenAsTheLoaderReadsThem() throws Exception {
        BehaviorSettings behavior = new BehaviorSettings();
        behavior.setSelfPreservationIndex(8);
        behavior.setBraveryIndex(2);
        behavior.setForcedWithdrawal(false);
        behavior.setRetreatEdge(CardinalEdge.EAST);
        behavior.setCombatPosture(CombatPosture.DEFEND);
        Game lobby = lobbyGame();
        File target = tempDir.resolve("Bot.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("Bot", "", true, 0,
              Map.of(1, new BotSetup(AIType.CASPAR, behavior))), target);

        JsonNode botNode = new ObjectMapper(new YAMLFactory()).readTree(result.scenarioFile())
              .get("factions").get(1).get("bot");
        assertNotNull(botNode, "the second side carries a bot block");
        PrincessRecord read = (PrincessRecord) BotParser.parse(botNode);
        assertEquals(AIType.CASPAR, read.aiType());
        assertEquals(8, read.behaviorSettings().getSelfPreservationIndex());
        assertEquals(2, read.behaviorSettings().getBraveryIndex());
        assertFalse(read.behaviorSettings().isForcedWithdrawal());
        assertEquals(CardinalEdge.EAST, read.behaviorSettings().getRetreatEdge());
        assertEquals(CombatPosture.DEFEND, read.behaviorSettings().getCombatPosture());
        assertEquals(behavior.getFallShameIndex(), read.behaviorSettings().getFallShameIndex());
        loadScenario(result.scenarioFile()).createGame();
    }

    @Test
    void customStartRectangleBecomesADeploymentArea() throws Exception {
        Game lobby = lobbyGame();
        Player defenders = lobby.getPlayer(0);
        defenders.setStartingPos(0);
        defenders.setStartingAnyNWx(2);
        defenders.setStartingAnyNWy(3);
        defenders.setStartingAnySEx(9);
        File target = tempDir.resolve("Area.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("Area", "", true, 0), target);
        Game loaded = (Game) loadScenario(result.scenarioFile()).createGame();

        String yaml = Files.readString(result.scenarioFile().toPath());
        assertTrue(yaml.contains("rectangle:"), yaml);
        Player loadedDefenders = loaded.getPlayersList().getFirst();
        Board board = loaded.getBoard();
        assertTrue(board.isLegalDeployment(new Coords(2, 3), loadedDefenders), "the north-west corner");
        assertTrue(board.isLegalDeployment(new Coords(9, BOARD_HEIGHT - 1), loadedDefenders),
              "an edge that was not set runs to the edge of the map");
        assertFalse(board.isLegalDeployment(new Coords(1, 3), loadedDefenders), "west of the rectangle");
        assertFalse(board.isLegalDeployment(new Coords(10, 5), loadedDefenders), "east of the rectangle");
    }

    @Test
    void carriedUnitsAreWrittenUnderTheirCarrier() throws Exception {
        Game lobby = lobbyGame();
        lobby.getEntity(1).setTransportId(0);
        File target = tempDir.resolve("Carried.mms").toFile();

        Result result = ScenarioFromGame.write(lobby, mapSettings(), new Settings("Carried", "", true, 0), target);

        JsonNode transports = new ObjectMapper(new YAMLFactory()).readTree(result.scenarioFile()).get("transports");
        assertNotNull(transports);
        assertEquals(2, transports.get("1").get(0).asInt(), "carrier 0 and carried unit 1, both one higher");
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
