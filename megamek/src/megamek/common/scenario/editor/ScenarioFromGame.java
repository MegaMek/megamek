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

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Vector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import megamek.client.bot.AIType;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.game.Game;
import megamek.common.icons.Camouflage;
import megamek.common.icons.Portrait;
import megamek.common.interfaces.IStartingPositions;
import megamek.common.loaders.MapSettings;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.options.GameOptions;
import megamek.common.options.IBasicOption;
import megamek.common.options.IOption;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.PlanetaryConditionsYamlWriter;
import megamek.common.scenario.Scenario;
import megamek.common.units.Crew;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import megamek.logging.MMLogger;
import megamek.server.ServerBoardHelper;

/**
 * Saves a game that is set up in the lobby as a V2 scenario file: the players become factions with their teams,
 * start edges, camo and units; the pilots keep their names, skills and abilities; the map, the weather and the game
 * options are saved with it.
 *
 * <p>Three files are written side by side: the scenario, the board (the map exactly as the lobby would build it, so
 * a random or generated map becomes a fixed one) and the game options. What a scenario file cannot hold is listed in
 * the {@link Note notes} of the result, never dropped silently.</p>
 */
public final class ScenarioFromGame {

    private static final MMLogger LOGGER = MMLogger.create(ScenarioFromGame.class);
    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String SCENARIO_SUFFIX = ".mms";
    private static final String BOARD_SUFFIX = ".board";
    private static final String OPTIONS_SUFFIX = "_options.xml";
    private static final String UNITS_SUFFIX = "_units";
    private static final int DEFAULT_START_WIDTH = 3;
    /** Lobby ids start at 0, which the editor reads as "no id", so every id in the file is one higher. */
    private static final int ID_SHIFT = 1;

    /** What the saved file does not hold, or holds differently from the lobby. */
    public enum NoteKind {
        /** The map was saved as its own board file beside the scenario. */
        BOARD_SAVED,
        /** The game is played on several boards; only the main one was saved. */
        ONE_BOARD_ONLY,
        /** A unit is destroyed or has left the board and was left out. Argument: the unit. */
        UNIT_OUT_OF_PLAY,
        /** Heat, movement and attacks of the current turn were not saved; units start the scenario fresh. */
        TURN_STATE,
        /** The map is in space or the atmosphere, so only its size was saved. */
        MAP_SIZE_ONLY,
        /** A player with no units was left out. Argument: the player. */
        PLAYER_WITHOUT_UNITS,
        /** A player deploys in an area this writer cannot describe; saved as "anywhere". Argument: the player. */
        CUSTOM_START_AREA,
        /** A player's minefields were not saved. Argument: the player. */
        MINEFIELDS,
        /** A bot runs on another computer, so its settings are not known here and were not saved. Argument: the bot. */
        BOT_SETTINGS,
        /** A unit is not in the unit list and its design could not be saved as a file either. Argument: the unit. */
        UNIT_NOT_IN_LIST,
        /** Ammo types and weapon settings changed in a unit's Customize window were not saved. */
        CUSTOMIZATION
    }

    /**
     * One thing to tell the player after saving.
     *
     * @param kind     what it is about
     * @param argument the player or unit it is about, or an empty string
     */
    public record Note(NoteKind kind, String argument) {}

    /**
     * What the player chose when saving.
     *
     * @param name          the scenario's name
     * @param description   the briefing; may be empty
     * @param singlePlayer  {@code true} for a scenario one player plays against bots
     * @param firstPlayerId the player whose side is written first, which makes it the human side of a single player
     *                      scenario; any other id keeps the lobby's order
     * @param bots          the bots whose settings are known, by player id; a bot not in the map is saved without
     *                      settings and reported
     * @param isInProgress  {@code true} to save a game that is being played: the board as it is now, and every unit
     *                      on the hex it stands on; {@code false} to save a lobby, where units have no hexes yet
     */
    public record Settings(String name, String description, boolean singlePlayer, int firstPlayerId,
          Map<Integer, BotSetup> bots, boolean isInProgress) {

        /** A save of a lobby with no bot settings known. */
        public Settings(String name, String description, boolean singlePlayer, int firstPlayerId) {
            this(name, description, singlePlayer, firstPlayerId, Map.of(), false);
        }

        /** A save of a lobby. */
        public Settings(String name, String description, boolean singlePlayer, int firstPlayerId,
              Map<Integer, BotSetup> bots) {
            this(name, description, singlePlayer, firstPlayerId, bots, false);
        }
    }

    /**
     * A bot as the lobby set it up.
     *
     * @param aiType   which bot runs the side
     * @param behavior how it behaves
     */
    public record BotSetup(AIType aiType, BehaviorSettings behavior) {}

    /**
     * What was written.
     *
     * @param scenarioFile the scenario file
     * @param notes        what the file does not hold; empty when everything was saved
     */
    public record Result(File scenarioFile, List<Note> notes) {}

    private final Game game;
    private final MapSettings mapSettings;
    private final Settings settings;
    private final List<Note> notes = new ArrayList<>();
    private final Set<NoteKind> generalNotes = new HashSet<>();
    private final List<Entity> writtenUnits = new ArrayList<>();
    private File unitFolder = new File(".");

    private ScenarioFromGame(Game game, MapSettings mapSettings, Settings settings) {
        this.game = game;
        this.mapSettings = mapSettings;
        this.settings = settings;
    }

    /**
     * Writes the scenario, its board and its game options.
     *
     * @param game         the game as the lobby shows it
     * @param mapSettings  the lobby's map settings
     * @param settings     the name and the other choices made when saving
     * @param scenarioFile where to write the scenario; the board and options files go beside it, named after it
     *
     * @return the file written and what it does not hold
     *
     * @throws IOException when a file cannot be written
     */
    public static Result write(Game game, MapSettings mapSettings, Settings settings, File scenarioFile)
          throws IOException {
        ScenarioFromGame export = new ScenarioFromGame(game, mapSettings, settings);
        File target = withSuffix(scenarioFile);
        ObjectNode root = export.buildTree(target);
        ScenarioDocument.ofTree(root).save(target);
        LOGGER.info("[SaveAsScenario] Saved {} with {} note(s): {}", target, export.notes.size(), export.notes);
        return new Result(target, List.copyOf(export.notes));
    }

    private static File withSuffix(File file) {
        if (file.getName().toLowerCase().endsWith(SCENARIO_SUFFIX)) {
            return file;
        }
        return new File(file.getAbsoluteFile().getParentFile(), file.getName() + SCENARIO_SUFFIX);
    }

    private static String baseName(File scenarioFile) {
        String name = scenarioFile.getName();
        return name.substring(0, name.length() - SCENARIO_SUFFIX.length());
    }

    private ObjectNode buildTree(File target) throws IOException {
        unitFolder = new File(target.getAbsoluteFile().getParentFile(), baseName(target) + UNITS_SUFFIX);
        ObjectNode root = NODES.objectNode();
        root.put(Scenario.MMS_VERSION, 2);
        root.put(Scenario.NAME, settings.name().trim());
        if (!settings.description().isBlank()) {
            root.put(Scenario.DESCRIPTION, settings.description().strip());
        }
        root.put(Scenario.PARAM_SINGLEPLAYER, settings.singlePlayer());
        root.set(ScenarioDocument.PARAM_MAP, writeMap(target));
        root.set("options", writeOptions(target));
        root.set(Scenario.MMS_PLANET_CONDITIONS,
              MAPPER.valueToTree(PlanetaryConditionsYamlWriter.toScenarioKeys(game.getPlanetaryConditions())));
        root.set(Scenario.PARAM_FACTIONS, writeFactions());
        ArrayNode c3Networks = ScenarioLinksWriter.c3Networks(writtenUnits, ID_SHIFT);
        if (c3Networks != null) {
            root.set("c3", c3Networks);
        }
        ObjectNode transports = ScenarioLinksWriter.transports(writtenUnits, ID_SHIFT);
        if (transports != null) {
            root.set("transports", transports);
        }
        return root;
    }

    // region Map and options

    /** Saves the map as the lobby would build it, so the scenario does not depend on a random or generated board. */
    private ObjectNode writeMap(File target) throws IOException {
        ObjectNode mapNode = NODES.objectNode();
        int width = mapSettings.getBoardWidth() * mapSettings.getMapWidth();
        int height = mapSettings.getBoardHeight() * mapSettings.getMapHeight();
        if (settings.isInProgress() && (game.getBoards().size() > 1)) {
            notes.add(new Note(NoteKind.ONE_BOARD_ONLY, ""));
        }
        if (mapSettings.getMedium() != MapSettings.MEDIUM_GROUND) {
            mapNode.put("type", (mapSettings.getMedium() == MapSettings.MEDIUM_SPACE) ? "space" : "lowaltitude");
            mapNode.put("width", width);
            mapNode.put("height", height);
            notes.add(new Note(NoteKind.MAP_SIZE_ONLY, ""));
            return mapNode;
        }
        Board board = settings.isInProgress() ? game.getBoard()
              : ServerBoardHelper.getPossibleGameBoard(MapSettings.getInstance(mapSettings), false);
        File boardFile = new File(target.getAbsoluteFile().getParentFile(), baseName(target) + BOARD_SUFFIX);
        try (OutputStream output = new FileOutputStream(boardFile)) {
            board.save(output);
        }
        mapNode.put(ScenarioDocument.MAP_FILE, boardFile.getName());
        notes.add(new Note(NoteKind.BOARD_SAVED, boardFile.getName()));
        return mapNode;
    }

    /** Saves every game option to a file beside the scenario; without one the loader uses the reader's own options. */
    private ObjectNode writeOptions(File target) {
        File optionsFile = new File(target.getAbsoluteFile().getParentFile(), baseName(target) + OPTIONS_SUFFIX);
        Vector<IBasicOption> options = new Vector<>();
        Enumeration<IOption> allOptions = game.getOptions().getOptions();
        while (allOptions.hasMoreElements()) {
            options.add(allOptions.nextElement());
        }
        GameOptions.saveOptions(options, optionsFile.getPath());
        ObjectNode optionsNode = NODES.objectNode();
        optionsNode.put("file", optionsFile.getName());
        return optionsNode;
    }

    // endregion

    // region Factions

    private ArrayNode writeFactions() {
        ArrayNode factions = NODES.arrayNode();
        Set<Integer> usedTeams = new HashSet<>();
        for (Player player : game.getPlayersList()) {
            if (player.getTeam() > Player.TEAM_NONE) {
                usedTeams.add(player.getTeam());
            }
        }
        for (Player player : playersInFileOrder()) {
            List<Entity> units = game.getPlayerEntities(player, false);
            if (player.isObserver() || units.isEmpty()) {
                notes.add(new Note(NoteKind.PLAYER_WITHOUT_UNITS, player.getName()));
                continue;
            }
            factions.add(writeFaction(player, units, usedTeams));
        }
        return factions;
    }

    private List<Player> playersInFileOrder() {
        List<Player> players = new ArrayList<>(game.getPlayersList());
        Player first = game.getPlayer(settings.firstPlayerId());
        if ((first != null) && players.remove(first)) {
            players.addFirst(first);
        }
        return players;
    }

    private ObjectNode writeFaction(Player player, List<Entity> units, Set<Integer> usedTeams) {
        ObjectNode faction = NODES.objectNode();
        faction.put(ScenarioFaction.NAME, player.getName());
        faction.put(ScenarioFaction.TEAM, teamOf(player, usedTeams));
        writeDeployment(faction, player);
        Camouflage camouflage = player.getCamouflage();
        if (!camouflage.isColourCamouflage() && !camouflage.isDefault()) {
            faction.put(Scenario.PARAM_CAMO, iconPath(camouflage.getCategory(), camouflage.getFilename()));
        }
        if (player.hasMinefields()) {
            notes.add(new Note(NoteKind.MINEFIELDS, player.getName()));
        }
        BotSetup botSetup = settings.bots().get(player.getId());
        if (botSetup != null) {
            faction.set("bot", ScenarioBotWriter.botSettings(botSetup.aiType(), botSetup.behavior()));
        } else if (player.isBot()) {
            notes.add(new Note(NoteKind.BOT_SETTINGS, player.getName()));
        }
        ArrayNode unitList = faction.putArray(ScenarioFaction.UNITS);
        List<Entity> ordered = new ArrayList<>(units);
        ordered.sort((first, second) -> Integer.compare(first.getId(), second.getId()));
        for (Entity unit : ordered) {
            boolean isOutOfPlay = unit.isDestroyed() || unit.isDoomed();
            if (settings.isInProgress() && isOutOfPlay) {
                notes.add(new Note(NoteKind.UNIT_OUT_OF_PLAY, unit.getShortNameRaw()));
            } else {
                unitList.add(writeUnit(unit));
            }
        }
        return faction;
    }

    /** A player on no team gets a team number nobody else uses, so they stay everyone's enemy. */
    private static int teamOf(Player player, Set<Integer> usedTeams) {
        if (player.getTeam() > Player.TEAM_NONE) {
            return player.getTeam();
        }
        int team = 1;
        while (usedTeams.contains(team)) {
            team++;
        }
        usedTeams.add(team);
        return team;
    }

    private void writeDeployment(ObjectNode faction, Player player) {
        int startingPosition = player.getStartingPos();
        String[] edgeNames = IStartingPositions.START_LOCATION_NAMES;
        if ((startingPosition < 0) || (startingPosition >= edgeNames.length)) {
            notes.add(new Note(NoteKind.CUSTOM_START_AREA, player.getName()));
            return;
        }
        if (startingPosition == 0) {
            writeStartRectangle(faction, player);
            return;
        }
        boolean hasDefaultZone = (player.getStartOffset() == 0) && (player.getStartWidth() == DEFAULT_START_WIDTH);
        if (hasDefaultZone) {
            faction.put(ScenarioFaction.DEPLOY, edgeNames[startingPosition]);
        } else {
            ObjectNode deploy = faction.putObject(ScenarioFaction.DEPLOY);
            deploy.put(ScenarioFaction.DEPLOY_EDGE, edgeNames[startingPosition]);
            deploy.put("offset", player.getStartOffset());
            deploy.put("width", player.getStartWidth());
        }
    }

    /**
     * A player who deploys "anywhere" can be held to a rectangle of the map. An edge of the rectangle that is not set
     * runs to the edge of the map.
     */
    private void writeStartRectangle(ObjectNode faction, Player player) {
        int west = player.getStartingAnyNWx();
        int north = player.getStartingAnyNWy();
        int east = player.getStartingAnySEx();
        int south = player.getStartingAnySEy();
        boolean hasNoRectangle = (west == Entity.STARTING_ANY_NONE) && (north == Entity.STARTING_ANY_NONE)
              && (east == Entity.STARTING_ANY_NONE) && (south == Entity.STARTING_ANY_NONE);
        if (hasNoRectangle) {
            return;
        }
        int lastColumn = (mapSettings.getBoardWidth() * mapSettings.getMapWidth()) - 1;
        int lastRow = (mapSettings.getBoardHeight() * mapSettings.getMapHeight()) - 1;
        ArrayNode rectangle = faction.putObject(ScenarioFaction.DEPLOY).putObject("area").putArray("rectangle");
        // the lobby counts these hexes from 0, the file from 1
        rectangle.addArray().add(((west == Entity.STARTING_ANY_NONE) ? 0 : west) + 1)
              .add(((north == Entity.STARTING_ANY_NONE) ? 0 : north) + 1);
        rectangle.addArray().add(((east == Entity.STARTING_ANY_NONE) ? lastColumn : east) + 1)
              .add(((south == Entity.STARTING_ANY_NONE) ? lastRow : south) + 1);
    }

    // endregion

    // region Units

    private ObjectNode writeUnit(Entity unit) {
        ObjectNode unitNode = NODES.objectNode();
        String fullName = (unit.getChassis() + " " + unit.getModel()).trim();
        unitNode.put(ScenarioUnit.FULL_NAME, fullName);
        unitNode.put(ScenarioUnit.ID, unit.getId() + ID_SHIFT);
        writtenUnits.add(unit);
        if (MekSummaryCache.getInstance().getMek(fullName) == null) {
            String unitFile = ScenarioUnitFileWriter.write(unit, fullName, unitFolder);
            if (unitFile == null) {
                notes.add(new Note(NoteKind.UNIT_NOT_IN_LIST, fullName));
            } else {
                unitNode.put("unitfile", unitFolder.getName() + "/" + unitFile);
            }
        } else {
            ScenarioUnitStateWriter.writeQuirks(unitNode, unit, MekSummary.loadEntity(fullName));
        }
        if (!unit.getCamouflage().hasDefaultCategory()) {
            unitNode.put(Scenario.PARAM_CAMO,
                  iconPath(unit.getCamouflage().getCategory(), unit.getCamouflage().getFilename()));
        }
        if (unit.getDeployRound() > 0) {
            unitNode.put(ScenarioUnit.DEPLOYMENT_ROUND, unit.getDeployRound());
        }
        String forceString = game.getForces().forceStringFor(unit);
        if (!forceString.isBlank()) {
            unitNode.put("force", forceString);
        }
        if (unit.isCommander()) {
            unitNode.put("commander", true);
        }
        if ((unit instanceof Mek mek) && !mek.isAutoEject()) {
            unitNode.put("autoeject", false);
        }
        ScenarioUnitStateWriter.writeStatus(unitNode, unit);
        ScenarioUnitStateWriter.writePlacement(unitNode, unit, mapSettings.getMedium() == MapSettings.MEDIUM_GROUND);
        if (settings.isInProgress()) {
            ScenarioUnitStateWriter.writePositionOnTheBoard(unitNode, unit);
            if (generalNotes.add(NoteKind.TURN_STATE)) {
                notes.add(new Note(NoteKind.TURN_STATE, ""));
            }
        }
        writeCrew(unitNode, unit);
        ScenarioUnitStateWriter.writeBombs(unitNode, unit);
        ScenarioUnitStateWriter.writeDamage(unitNode, unit);
        noteWhatAUnitLoses();
        return unitNode;
    }

    private void writeCrew(ObjectNode unitNode, Entity unit) {
        Crew crew = unit.getCrew();
        if (crew == null) {
            return;
        }
        ObjectNode crewNode = unitNode.putObject("crew");
        crewNode.put("name", crew.getName(0));
        if (!crew.getNickname(0).isBlank()) {
            crewNode.put("callsign", crew.getNickname(0));
        }
        crewNode.put("gunnery", crew.getGunnery(0));
        crewNode.put("piloting", crew.getPiloting(0));
        if (crew.getHits(0) > 0) {
            crewNode.put("hits", crew.getHits(0));
        }
        Portrait portrait = crew.getPortrait(0);
        if ((portrait != null) && !portrait.isDefault()) {
            crewNode.put("portrait", iconPath(portrait.getCategory(), portrait.getFilename()));
        }
        int edge = crew.getOptions().intOption(OptionsConstants.EDGE);
        if (edge > 0) {
            crewNode.put("edge", edge);
        }
        ArrayNode abilities = NODES.arrayNode();
        Enumeration<IOption> crewOptions = crew.getOptions().getOptions();
        while (crewOptions.hasMoreElements()) {
            writeAbility(abilities, crewOptions.nextElement());
        }
        if (!abilities.isEmpty()) {
            crewNode.set("abilities", abilities);
        }
        if (crew.getSlotCount() > 1) {
            ArrayNode others = crewNode.putArray("others");
            for (int seat = 1; seat < crew.getSlotCount(); seat++) {
                ObjectNode member = others.addObject();
                member.put("name", crew.getName(seat));
                if (!crew.getNickname(seat).isBlank()) {
                    member.put("callsign", crew.getNickname(seat));
                }
                member.put("gunnery", crew.getGunnery(seat));
                member.put("piloting", crew.getPiloting(seat));
                if (crew.getHits(seat) > 0) {
                    member.put("hits", crew.getHits(seat));
                }
            }
        }
    }

    /** Writes an ability that is on: just its name, or its name with the value it was given. */
    private static void writeAbility(ArrayNode abilities, IOption option) {
        if (OptionsConstants.EDGE.equals(option.getName())) {
            return;
        }
        switch (option.getType()) {
            case IOption.BOOLEAN -> {
                if (option.booleanValue()) {
                    abilities.add(option.getName());
                }
            }
            case IOption.INTEGER -> {
                if (option.intValue() != 0) {
                    abilities.addObject().put(option.getName(), option.intValue());
                }
            }
            case IOption.STRING, IOption.CHOICE -> {
                String value = option.stringValue();
                if ((value != null) && !value.isBlank() && !value.equals(option.getDefault())) {
                    abilities.addObject().put(option.getName(), value);
                }
            }
            default -> LOGGER.debug("[SaveAsScenario] Ability {} has a type that is not saved", option.getName());
        }
    }

    private void noteWhatAUnitLoses() {
        if (generalNotes.add(NoteKind.CUSTOMIZATION)) {
            notes.add(new Note(NoteKind.CUSTOMIZATION, ""));
        }
    }

    private static String iconPath(String category, String filename) {
        String folder = (category == null) ? "" : category.replace('\\', '/');
        if (!folder.isEmpty() && !folder.endsWith("/")) {
            folder += "/";
        }
        return folder + filename;
    }

    // endregion

    /** @return the notes of a result that say something was lost, leaving out the ones that only inform */
    public static List<Note> losses(Result result) {
        List<Note> losses = new ArrayList<>();
        for (Note note : result.notes()) {
            if ((note.kind() != NoteKind.BOARD_SAVED) && (note.kind() != NoteKind.CUSTOMIZATION)) {
                losses.add(note);
            }
        }
        return Collections.unmodifiableList(losses);
    }
}
