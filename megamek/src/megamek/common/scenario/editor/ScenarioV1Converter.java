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
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;
import megamek.codeUtilities.MathUtility;
import megamek.common.CriticalSlot;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.board.Board;
import megamek.common.equipment.AmmoType;
import megamek.common.loaders.EntityLoadingException;
import megamek.common.loaders.MekFileParser;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.planetaryConditions.Atmosphere;
import megamek.common.planetaryConditions.Fog;
import megamek.common.planetaryConditions.Light;
import megamek.common.planetaryConditions.Weather;
import megamek.common.planetaryConditions.Wind;
import megamek.common.planetaryConditions.WindDirection;
import megamek.common.scenario.Scenario;
import megamek.common.scenario.ScenarioV1;
import megamek.common.scenario.editor.ScenarioConversion.Note;
import megamek.common.scenario.editor.ScenarioConversion.NoteKind;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import megamek.logging.MMLogger;

/**
 * Rewrites a V1 scenario file (key=value lines) as a V2 scenario (YAML). It follows what the V1 loader does with each
 * key, including its defaults, so the converted scenario sets up the same game. Where V2 has no equal for something,
 * the result carries a {@link Note} saying what was left out.
 *
 * <p>V1 numbers armor locations and critical slots; V2 names locations ({@code LT}, {@code CT}). Translating them
 * needs the unit itself, so the converter loads each unit that has damage, critical hit or ammo lines.</p>
 */
public final class ScenarioV1Converter {

    private static final MMLogger LOGGER = MMLogger.create(ScenarioV1Converter.class);
    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private static final String UNIT_PREFIX = "Unit_";
    private static final String V1_RANDOM_MAP = "RANDOM";
    private static final String BOARD_SUFFIX = ".board";
    private static final String CONDITIONS_PREFIX = "PlanetaryConditions";
    private static final int V1_DAMAGE_BLOCK = 5;
    private static final int MAX_PILOT_HITS = 5;
    private static final int MAX_ALTITUDE = 10;
    private static final List<String> FACING_NAMES = List.of("N", "NE", "SE", "S", "SW", "NW");

    private static final Map<Atmosphere, String> PRESSURE_WORDS = new EnumMap<>(Map.of(
          Atmosphere.VACUUM, "vacuum", Atmosphere.TRACE, "trace", Atmosphere.THIN, "thin",
          Atmosphere.STANDARD, "standard", Atmosphere.HIGH, "high", Atmosphere.VERY_HIGH, "very high"));
    private static final Map<Fog, String> FOG_WORDS = new EnumMap<>(Map.of(
          Fog.FOG_NONE, "none", Fog.FOG_LIGHT, "light", Fog.FOG_HEAVY, "heavy"));
    private static final Map<Light, String> LIGHT_WORDS = new EnumMap<>(Map.of(
          Light.DAY, "none", Light.DUSK, "dusk", Light.FULL_MOON, "full moon",
          Light.MOONLESS, "moonless", Light.PITCH_BLACK, "pitchblack"));
    private static final Map<Wind, String> WIND_WORDS = new EnumMap<>(Map.of(
          Wind.CALM, "none", Wind.LIGHT_GALE, "light gale", Wind.MOD_GALE, "moderate gale",
          Wind.STRONG_GALE, "strong gale", Wind.STORM, "storm",
          Wind.TORNADO_F1_TO_F3, "tornado", Wind.TORNADO_F4, "tornado f4"));
    private static final Map<WindDirection, String> WIND_DIRECTION_WORDS = new EnumMap<>(Map.of(
          WindDirection.RANDOM, "random", WindDirection.NORTH, "N", WindDirection.NORTHEAST, "NE",
          WindDirection.SOUTHEAST, "SE", WindDirection.SOUTH, "S", WindDirection.SOUTHWEST, "SW",
          WindDirection.NORTHWEST, "NW"));
    private static final Map<Weather, String> WEATHER_WORDS = weatherWords();

    private final Map<String, List<String>> values = new LinkedHashMap<>();
    private final List<Note> notes = new ArrayList<>();
    /** Unit and unit data keys that some faction read. */
    private final List<String> claimedUnitKeys = new ArrayList<>();
    /** Keys that start like a faction's unit keys but that the faction could not read. */
    private final List<String> unreadUnitKeys = new ArrayList<>();
    private final Function<String, Entity> unitLoader;

    private ScenarioV1Converter(Function<String, Entity> unitLoader) {
        this.unitLoader = unitLoader;
    }

    /**
     * @param v1File a V1 scenario file
     *
     * @return the scenario as V2 YAML, with notes on anything that could not be carried over
     *
     * @throws IOException when the file cannot be read
     */
    public static ScenarioConversion convert(File v1File) throws IOException {
        return convert(ScenarioV1.readLines(v1File, line -> line.trim().startsWith(Scenario.COMMENT_MARK)),
              ScenarioV1Converter::loadUnit);
    }

    /**
     * @param lines      the lines of a V1 scenario file, without comments and blank lines
     * @param unitLoader loads a unit by its full name, or returns {@code null} when there is no such unit
     *
     * @return the scenario as V2 YAML, with notes on anything that could not be carried over
     */
    public static ScenarioConversion convert(List<String> lines, Function<String, Entity> unitLoader) {
        ScenarioV1Converter converter = new ScenarioV1Converter(unitLoader);
        converter.readLines(lines);
        ObjectNode root = converter.buildScenario();
        return new ScenarioConversion(ScenarioYamlWriter.write(root), converter.notes);
    }

    @Nullable
    private static Entity loadUnit(String fullName) {
        MekSummary summary = MekSummaryCache.getInstance().getMek(fullName);
        if (summary == null) {
            return null;
        }
        try {
            return new MekFileParser(summary.getSourceFile(), summary.getEntryName()).getEntity();
        } catch (EntityLoadingException exception) {
            LOGGER.warn("[ScenarioConvert] Could not load {}: {}", fullName, exception.getMessage());
            return null;
        }
    }

    // region Reading the V1 file

    private void readLines(List<String> lines) {
        for (String line : lines) {
            int separator = line.indexOf('=');
            if (separator < 0) {
                notes.add(Note.of(NoteKind.LINE_WITHOUT_VALUE, line.trim()));
                continue;
            }
            String key = line.substring(0, separator).trim();
            values.computeIfAbsent(key, unused -> new ArrayList<>()).add(line.substring(separator + 1).trim());
        }
    }

    /** @return every value given for the key, joined as the V1 loader joins them, or {@code null} without the key */
    @Nullable
    private String value(String key) {
        return value(key, ",");
    }

    @Nullable
    private String value(String key, String separator) {
        List<String> keyValues = values.get(key);
        return ((keyValues == null) || keyValues.isEmpty()) ? null : String.join(separator, keyValues);
    }

    /** Reads a switch the way the V1 loader does: {@code true}, {@code on} and {@code 1} are on. */
    private boolean flag(String key, boolean defaultValue) {
        String text = value(key);
        if (text == null) {
            return defaultValue;
        }
        return text.equalsIgnoreCase("true") || text.equalsIgnoreCase("on") || text.equals("1");
    }

    private static String textOrEmpty(@Nullable String text) {
        return (text == null) ? "" : text;
    }

    // endregion

    // region Scenario level

    private ObjectNode buildScenario() {
        List<String> handledKeys = new ArrayList<>(List.of(Scenario.MMS_VERSION, "Name", "Description",
              "SinglePlayer", "FixedGameOptions", "FixedPlanetaryConditions", "ExternalId", "GameOptionsFile",
              "Maps", "MapWidth", "MapHeight", "BoardWidth", "BoardHeight", "BridgeCF", "RandomDirs", "Factions"));

        ObjectNode root = NODES.objectNode();
        root.put(Scenario.MMS_VERSION, 2);
        root.put(Scenario.NAME, textOrEmpty(value("Name")));
        root.put(Scenario.DESCRIPTION, textOrEmpty(value("Description")));
        // V1 leaves these three off unless the file switches them on; V2 switches them on unless told otherwise
        root.put(Scenario.PARAM_SINGLEPLAYER, flag("SinglePlayer", false));
        root.put(Scenario.PARAM_GAME_OPTIONS_FIXED, flag("FixedGameOptions", false));
        root.put(Scenario.PARAM_PLANET_CONDITIONS_FIXED, flag("FixedPlanetaryConditions", false));
        if (value("ExternalId") != null) {
            root.put(Scenario.PARAM_GAME_EXTERNAL_ID, MathUtility.parseInt(value("ExternalId"), 0));
        }
        if (value("GameOptionsFile") != null) {
            root.putObject("options").put("file", value("GameOptionsFile"));
        }
        ObjectNode conditions = buildPlanetaryConditions(handledKeys);
        if (!conditions.isEmpty()) {
            root.set(Scenario.MMS_PLANET_CONDITIONS, conditions);
        }
        ObjectNode map = buildMap();
        if (map != null) {
            root.set(ScenarioDocument.PARAM_MAP, map);
        }
        root.set(Scenario.PARAM_FACTIONS, buildFactions(handledKeys));
        for (String key : unreadUnitKeys) {
            if (!claimedUnitKeys.contains(key)) {
                // the V1 loader only reads unit data keys that start with a capital letter
                notes.add(Note.of(NoteKind.IGNORED_BY_V1, key));
            }
        }
        for (String key : values.keySet()) {
            if (!handledKeys.contains(key)) {
                notes.add(Note.of(NoteKind.UNKNOWN_KEY, key));
            }
        }
        return root;
    }

    // endregion

    // region Map

    /**
     * Builds the map as the V1 loader does: {@code BoardWidth} x {@code BoardHeight} boards taken from {@code Maps},
     * with {@code RANDOM} for every board the list runs short of. V1 fills the grid column by column, V2 lists it row
     * by row, so the boards are put in a new order.
     */
    @Nullable
    private ObjectNode buildMap() {
        String mapsText = value("Maps");
        if (mapsText == null) {
            notes.add(Note.of(NoteKind.NO_MAPS));
            return null;
        }
        int columns = Math.max(MathUtility.parseInt(value("BoardWidth"), 1), 1);
        int rows = Math.max(MathUtility.parseInt(value("BoardHeight"), 1), 1);
        int bridgeConstructionFactor = MathUtility.parseInt(value("BridgeCF"), 0);
        String[] mapNames = mapsText.split(",", -1);

        ObjectNode[] grid = new ObjectNode[columns * rows];
        int next = 0;
        for (int column = 0; column < columns; column++) {
            for (int row = 0; row < rows; row++) {
                String mapName = (next < mapNames.length) ? mapNames[next].trim() : V1_RANDOM_MAP;
                next++;
                grid[(row * columns) + column] = buildBoard(mapName, bridgeConstructionFactor);
            }
        }
        if (grid.length == 1) {
            return grid[0];
        }
        ObjectNode map = NODES.objectNode();
        map.put("cols", columns);
        ArrayNode boards = map.putArray("boards");
        for (ObjectNode board : grid) {
            boards.add(board);
        }
        return map;
    }

    private ObjectNode buildBoard(String v1MapName, int bridgeConstructionFactor) {
        ObjectNode board = NODES.objectNode();
        boolean isRotated = v1MapName.startsWith(Board.BOARD_REQUEST_ROTATION);
        String mapName = isRotated ? v1MapName.substring(Board.BOARD_REQUEST_ROTATION.length()) : v1MapName;
        if (mapName.equals(V1_RANDOM_MAP)) {
            ArrayNode directories = board.putArray("random");
            String randomDirectories = value("RandomDirs");
            if (randomDirectories == null) {
                directories.add("");
            } else {
                for (String directory : randomDirectories.split(",", -1)) {
                    directories.add(directory.trim());
                }
            }
        } else {
            board.put("file", mapName + BOARD_SUFFIX);
        }
        if (isRotated) {
            board.put("modify", "rotate");
        }
        if (bridgeConstructionFactor > 0) {
            board.put("bridgecf", bridgeConstructionFactor);
        }
        return board;
    }

    // endregion

    // region Planetary conditions

    private ObjectNode buildPlanetaryConditions(List<String> handledKeys) {
        for (String suffix : List.of("Temperature", "Gravity", "Light", "Weather", "Wind", "WindDir", "Atmosphere",
              "Fog", "WindShiftingStr", "WindMin", "WindMax", "WindShiftingDir", "BlowingSand", "EMI",
              "AllowTerrainChanges")) {
            handledKeys.add(CONDITIONS_PREFIX + suffix);
        }
        ObjectNode conditions = NODES.objectNode();
        if (condition("Temperature") != null) {
            conditions.put("temperature", MathUtility.parseInt(condition("Temperature"), 0));
        }
        if (condition("Gravity") != null) {
            conditions.put("gravity", MathUtility.parseFloat(condition("Gravity"), 0.0f));
        }
        if (condition("EMI") != null) {
            conditions.put("emi", flag(CONDITIONS_PREFIX + "EMI", false));
        }
        if (condition("BlowingSand") != null) {
            conditions.put("blowingsand", flag(CONDITIONS_PREFIX + "BlowingSand", false));
        }
        if (condition("AllowTerrainChanges") != null) {
            conditions.put("terrainchanges", flag(CONDITIONS_PREFIX + "AllowTerrainChanges", true));
        }
        putConditionWord(conditions, "pressure", "Atmosphere", Atmosphere.values(), PRESSURE_WORDS);
        putConditionWord(conditions, "fog", "Fog", Fog.values(), FOG_WORDS);
        putConditionWord(conditions, "light", "Light", Light.values(), LIGHT_WORDS);
        putConditionWord(conditions, "weather", "Weather", Weather.values(), WEATHER_WORDS);

        ObjectNode wind = NODES.objectNode();
        putConditionWord(wind, "strength", "Wind", Wind.values(), WIND_WORDS);
        putConditionWord(wind, "minimum", "WindMin", Wind.values(), WIND_WORDS);
        putConditionWord(wind, "maximum", "WindMax", Wind.values(), WIND_WORDS);
        putConditionWord(wind, "direction", "WindDir", WindDirection.values(), WIND_DIRECTION_WORDS);
        if (condition("WindShiftingDir") != null) {
            wind.put("shifting", flag(CONDITIONS_PREFIX + "WindShiftingDir", false));
        }
        if (!wind.isEmpty()) {
            conditions.set("wind", wind);
        }
        if (flag(CONDITIONS_PREFIX + "WindShiftingStr", false)) {
            notes.add(Note.of(NoteKind.NOT_IN_V2, CONDITIONS_PREFIX + "WindShiftingStr"));
        }
        return conditions;
    }

    @Nullable
    private String condition(String suffix) {
        return value(CONDITIONS_PREFIX + suffix);
    }

    /** V1 gives a condition as the number of its value; V2 takes a word. Values V2 has no word for are noted. */
    private <E extends Enum<E>> void putConditionWord(ObjectNode target, String v2Key, String v1Suffix,
          E[] enumValues, Map<E, String> words) {
        String text = condition(v1Suffix);
        if (text == null) {
            return;
        }
        int index = MathUtility.parseInt(text, 0);
        String word = ((index >= 0) && (index < enumValues.length)) ? words.get(enumValues[index]) : null;
        if (word == null) {
            notes.add(Note.of(NoteKind.VALUE_NOT_IN_V2, CONDITIONS_PREFIX + v1Suffix, text));
        } else {
            target.put(v2Key, word);
        }
    }

    private static Map<Weather, String> weatherWords() {
        Map<Weather, String> words = new EnumMap<>(Weather.class);
        words.put(Weather.CLEAR, "none");
        words.put(Weather.LIGHT_RAIN, "light rain");
        words.put(Weather.MOD_RAIN, "moderate rain");
        words.put(Weather.HEAVY_RAIN, "heavy rain");
        words.put(Weather.GUSTING_RAIN, "gusting rain");
        words.put(Weather.DOWNPOUR, "downpour");
        words.put(Weather.LIGHT_SNOW, "light snow");
        words.put(Weather.MOD_SNOW, "moderate snow");
        words.put(Weather.SNOW_FLURRIES, "snow flurries");
        words.put(Weather.HEAVY_SNOW, "heavy snow");
        words.put(Weather.SLEET, "sleet");
        words.put(Weather.ICE_STORM, "ice storm");
        words.put(Weather.LIGHT_HAIL, "light hail");
        words.put(Weather.HEAVY_HAIL, "heavy hail");
        return words;
    }

    // endregion

    // region Factions

    private ArrayNode buildFactions(List<String> handledKeys) {
        ArrayNode factions = NODES.arrayNode();
        String factionsText = value("Factions");
        if ((factionsText == null) || factionsText.isEmpty()) {
            notes.add(Note.of(NoteKind.NO_FACTIONS));
            return factions;
        }
        int team = 0;
        for (String factionName : factionsText.split(",", -1)) {
            ObjectNode faction = factions.addObject();
            faction.put(ScenarioFaction.NAME, factionName);

            // V1 counts teams up from the last one used whenever a faction names no team of its own
            String teamText = value(factionKey(handledKeys, "team", factionName));
            String capitalizedTeamKey = factionKey(handledKeys, "Team", factionName);
            if ((teamText == null) && (value(capitalizedTeamKey) != null)) {
                // the V1 loader only reads team_Faction, so it ignores this line; the scenario clearly means it
                teamText = value(capitalizedTeamKey);
                notes.add(Note.of(NoteKind.TEAM_NOW_APPLIED, capitalizedTeamKey, teamText));
            }
            team = ((teamText != null) && teamText.matches("-?\\d+")) ? Integer.parseInt(teamText) : (team + 1);
            faction.put(ScenarioFaction.TEAM, team);

            String location = value(factionKey(handledKeys, "Location", factionName));
            if (location != null) {
                faction.put(ScenarioFaction.DEPLOY, location);
            }
            String camo = value(factionKey(handledKeys, "camo", factionName));
            String capitalizedCamo = value(factionKey(handledKeys, "Camo", factionName));
            putCamo(faction, (camo != null) ? camo : capitalizedCamo);
            putMinefields(faction, value(factionKey(handledKeys, "Minefields", factionName)));
            faction.set(ScenarioFaction.UNITS, buildUnits(factionName, handledKeys));
        }
        return factions;
    }

    private static String factionKey(List<String> handledKeys, String parameter, String factionName) {
        String key = parameter + "_" + factionName;
        handledKeys.add(key);
        return key;
    }

    /** V1 writes a camo as {@code Category,File}; V2 takes one path. */
    private void putCamo(ObjectNode target, @Nullable String v1Camo) {
        if ((v1Camo == null) || v1Camo.isBlank()) {
            return;
        }
        String[] parts = v1Camo.split(",", -1);
        if (parts.length != 2) {
            notes.add(Note.of(NoteKind.BAD_VALUE, "Camo", v1Camo));
            return;
        }
        String category = parts[0].trim();
        boolean needsSlash = !category.isEmpty() && !category.endsWith("/");
        target.put(Scenario.PARAM_CAMO, category + (needsSlash ? "/" : "") + parts[1].trim());
    }

    private void putMinefields(ObjectNode faction, @Nullable String v1Minefields) {
        if ((v1Minefields == null) || v1Minefields.isEmpty()) {
            return;
        }
        String[] counts = v1Minefields.split(",", -1);
        if (counts.length < 3) {
            notes.add(Note.of(NoteKind.BAD_VALUE, "Minefields", v1Minefields));
            return;
        }
        ObjectNode minefields = faction.putObject("minefields");
        minefields.put("conventional", MathUtility.parseInt(counts[0], 0));
        minefields.put("command", MathUtility.parseInt(counts[1], 0));
        minefields.put("vibra", MathUtility.parseInt(counts[2], 0));
    }

    // endregion

    // region Units

    /** Builds a faction's units in the order of their numbers, each with the data lines that belong to it. */
    private ArrayNode buildUnits(String factionName, List<String> handledKeys) {
        String prefix = UNIT_PREFIX + factionName + "_";
        Map<String, Map<String, String>> dataByUnit = new LinkedHashMap<>();
        List<String> unitKeys = new ArrayList<>();
        for (String key : values.keySet()) {
            if (!key.startsWith(prefix)) {
                continue;
            }
            handledKeys.add(key);
            String rest = key.substring(prefix.length());
            int separator = rest.indexOf('_');
            boolean isUnitLine = separator < 0;
            boolean isDataLine = !isUnitLine && (rest.indexOf('_', separator + 1) < 0)
                  && (rest.length() > (separator + 1)) && Character.isUpperCase(rest.charAt(separator + 1));
            if (isUnitLine || isDataLine) {
                claimedUnitKeys.add(key);
            } else {
                // may still belong to a faction with a longer name, such as Jade_Falcon_ToP next to Jade_Falcon
                unreadUnitKeys.add(key);
            }
            if (isUnitLine) {
                unitKeys.add(key);
            } else if (isDataLine) {
                dataByUnit.computeIfAbsent(prefix + rest.substring(0, separator), unused -> new LinkedHashMap<>())
                      .put(rest.substring(separator + 1), key);
            }
        }
        unitKeys.sort(Comparator.comparingInt((String key) -> MathUtility.parseInt(key.substring(prefix.length()),
              Integer.MAX_VALUE)).thenComparing(Comparator.naturalOrder()));

        ArrayNode units = NODES.arrayNode();
        for (String unitKey : unitKeys) {
            ObjectNode unit = buildUnit(unitKey);
            if (unit != null) {
                applyUnitData(unit, unitKey, dataByUnit.getOrDefault(unitKey, Map.of()));
                units.add(unit);
            }
        }
        for (String unitKey : dataByUnit.keySet()) {
            if (!unitKeys.contains(unitKey)) {
                notes.add(Note.of(NoteKind.DATA_WITHOUT_UNIT, unitKey));
            }
        }
        return units;
    }

    /**
     * Reads a unit line: {@code name,pilot,gunnery,piloting[,gender,clan pilot][,facing,x,y]}.
     */
    @Nullable
    private ObjectNode buildUnit(String unitKey) {
        String line = value(unitKey);
        String[] parts = (line == null) ? new String[0] : line.split(",", -1);
        if (parts.length < 4) {
            notes.add(Note.of(NoteKind.BAD_VALUE, unitKey, textOrEmpty(line)));
            return null;
        }
        ObjectNode unit = NODES.objectNode();
        unit.put(ScenarioUnit.FULL_NAME, parts[0]);
        int next = 4;
        if ((parts.length > 5) && parts[4].matches("-?\\d+")) {
            // V2 cannot set the pilot's gender or Clan flag
            notes.add(Note.of(NoteKind.NOT_IN_V2, unitKey + " (pilot gender and Clan flag)"));
            next = 6;
        }
        if ((parts.length >= 7) && (parts.length >= (next + 3))) {
            ArrayNode position = unit.putArray(ScenarioUnit.AT);
            position.add(MathUtility.parseInt(parts[next + 1], 1));
            position.add(MathUtility.parseInt(parts[next + 2], 1));
            int facing = FACING_NAMES.indexOf(parts[next].toUpperCase(Locale.ROOT));
            if (facing >= 0) {
                unit.put(ScenarioUnit.FACING, facing);
            }
        }
        ObjectNode crew = unit.putObject("crew");
        crew.put("name", parts[1]);
        crew.put("gunnery", MathUtility.parseInt(parts[2], 4));
        crew.put("piloting", MathUtility.parseInt(parts[3], 5));
        return unit;
    }

    private void applyUnitData(ObjectNode unit, String unitKey, Map<String, String> dataKeys) {
        ObjectNode crew = (ObjectNode) unit.get("crew");
        String fullName = unit.get(ScenarioUnit.FULL_NAME).asText();
        boolean needsLocations = dataKeys.containsKey("DamageSpecific") || dataKeys.containsKey("CriticalHit")
              || dataKeys.containsKey("CritHit") || dataKeys.containsKey("SetAmmoTo")
              || dataKeys.containsKey("SetAmmoType");
        Entity entity = needsLocations ? unitLoader.apply(fullName) : null;
        if (needsLocations && (entity == null)) {
            notes.add(Note.of(NoteKind.UNIT_NOT_FOUND, fullName, unitKey));
        }
        for (Map.Entry<String, String> data : dataKeys.entrySet()) {
            String key = data.getValue();
            String text = textOrEmpty(value(key));
            switch (data.getKey()) {
                case "Damage" -> putDamagePoints(unit, key);
                case "DamageSpecific" -> putSpecificDamage(unit, entity, key, text);
                case "CriticalHit", "CritHit" -> putCriticalHits(unit, entity, key, text);
                case "SetAmmoTo" -> putAmmo(unit, entity, key, text, "shots");
                case "SetAmmoType" -> putAmmo(unit, entity, key, text, "type");
                case "PilotHits" -> crew.put("hits", Math.min(MathUtility.parseInt(text, 0), MAX_PILOT_HITS));
                case "Advantages" -> putAbilities(crew, textOrEmpty(value(key, " ")));
                case "AutoEject" -> unit.put("autoeject", Boolean.parseBoolean(text));
                case "Commander" -> unit.put("commander", Boolean.parseBoolean(text));
                case "DeploymentRound" -> putDeploymentRound(unit, key, text);
                case "Camo" -> putCamo(unit, text);
                case "Altitude" -> unit.put("altitude", Math.min(MathUtility.parseInt(text, 0), MAX_ALTITUDE));
                case "ExternalID" -> notes.add(Note.of(NoteKind.NOT_IN_V2, key));
                default -> notes.add(Note.of(NoteKind.UNKNOWN_KEY, key));
            }
        }
    }

    /** V1 {@code Damage=N} is N hits of 5 points; several lines add up. */
    private void putDamagePoints(ObjectNode unit, String key) {
        int blocks = 0;
        for (String blockCount : values.get(key)) {
            blocks += Math.max(MathUtility.parseInt(blockCount, 0), 0);
        }
        if (blocks > 0) {
            unit.put("damagepoints", blocks * V1_DAMAGE_BLOCK);
        }
    }

    /** A late arrival has no start hex in V1, whatever its unit line says. */
    private void putDeploymentRound(ObjectNode unit, String key, String text) {
        int round = MathUtility.parseInt(text, 0);
        if (round <= 0) {
            return;
        }
        unit.put(ScenarioUnit.DEPLOYMENT_ROUND, round);
        if (unit.has(ScenarioUnit.AT)) {
            unit.remove(ScenarioUnit.AT);
            notes.add(Note.of(NoteKind.START_HEX_DROPPED, key));
        }
    }

    /**
     * Entries are {@code N<location>:<value>} for front armor, {@code R...} for rear armor and {@code I...} for
     * internal structure.
     */
    private void putSpecificDamage(ObjectNode unit, @Nullable Entity entity, String key, String text) {
        if (entity == null) {
            return;
        }
        for (String entry : text.split(",", -1)) {
            int separator = entry.indexOf(':');
            if (entry.isEmpty() || (separator < 1)) {
                continue;
            }
            int location = MathUtility.parseInt(entry.substring(1, separator), 0);
            int remaining = MathUtility.parseInt(entry.substring(separator + 1), 0);
            if ((location < 0) || (location >= entity.locations())) {
                notes.add(Note.of(NoteKind.BAD_VALUE, key, entry));
                continue;
            }
            boolean isInternal = (entry.charAt(0) == 'I') || entity.isConventionalInfantry();
            boolean isRear = (entry.charAt(0) == 'R') && entity.hasRearArmor(location);
            String abbreviation = entity.getLocationAbbr(location);
            ObjectNode remainingNode = childObject(unit, "remaining");
            if (isInternal) {
                childObject(remainingNode, "internal").put(abbreviation, remaining);
                if (remaining == 0) {
                    // V1 destroys the location; V2 only sets its structure to 0
                    notes.add(Note.of(NoteKind.LOCATION_NOT_DESTROYED, key, abbreviation));
                }
            } else if (entity instanceof BattleArmor) {
                // V1 counts a trooper's armor one too high, and reads 0 as "this trooper is dead"
                childObject(remainingNode, "armor").put(abbreviation, Math.max(remaining - 1, 0));
                if (remaining == 0) {
                    childObject(remainingNode, "internal").put(abbreviation, 0);
                }
            } else {
                childObject(remainingNode, "armor").put(isRear ? (abbreviation + "R") : abbreviation, remaining);
            }
        }
    }

    /** Entries are {@code <location>:<slot>}, slots counted from 1 in both formats. */
    private void putCriticalHits(ObjectNode unit, @Nullable Entity entity, String key, String text) {
        if (entity == null) {
            return;
        }
        if (!(entity instanceof Mek)) {
            // V2 reads slot numbers for Meks only
            notes.add(Note.of(NoteKind.NOT_IN_V2, key));
            return;
        }
        for (String entry : text.split(",", -1)) {
            int separator = entry.indexOf(':');
            if (separator < 1) {
                continue;
            }
            int location = MathUtility.parseInt(entry.substring(0, separator), 0);
            int slot = MathUtility.parseInt(entry.substring(separator + 1), 0);
            CriticalSlot criticalSlot = slotAt(entity, location, slot);
            if ((criticalSlot == null) || !criticalSlot.isHittable()) {
                // the V1 loader skips such a slot with an error in the log; the V2 loader would stop
                notes.add(Note.of(NoteKind.BAD_VALUE, key, entry));
                continue;
            }
            childArray(childObject(unit, "crits"), entity.getLocationAbbr(location)).add(slot);
        }
    }

    /**
     * Entries are {@code <location>:<slot>-<shots or ammo type>}. A slot with both a type and a shot count becomes one
     * V2 entry.
     */
    private void putAmmo(ObjectNode unit, @Nullable Entity entity, String key, String text, String v2Field) {
        if (entity == null) {
            return;
        }
        for (String entry : text.split(",", -1)) {
            int slotStart = entry.indexOf(':');
            int valueStart = entry.indexOf('-');
            if (entry.isEmpty() || (slotStart < 1) || (valueStart < slotStart)) {
                continue;
            }
            int location = MathUtility.parseInt(entry.substring(0, slotStart), 0);
            int slot = MathUtility.parseInt(entry.substring(slotStart + 1, valueStart), 0);
            CriticalSlot criticalSlot = slotAt(entity, location, slot);
            boolean holdsAmmo = (criticalSlot != null) && (criticalSlot.getMount() != null)
                  && (criticalSlot.getMount().getType() instanceof AmmoType);
            if (!(entity instanceof Mek) || !holdsAmmo) {
                // the V1 loader changes ammo on Meks only, and skips slots without ammo; the V2 loader would stop
                notes.add(Note.of(NoteKind.BAD_VALUE, key, entry));
                continue;
            }
            ArrayNode locationSlots = childArray(childObject(unit, "ammo"), entity.getLocationAbbr(location));
            ObjectNode slotNode = ammoSlot(locationSlots, slot);
            String entryValue = entry.substring(valueStart + 1);
            if (v2Field.equals("shots")) {
                slotNode.put(v2Field, MathUtility.parseInt(entryValue, 0));
            } else {
                slotNode.put(v2Field, entryValue);
            }
        }
    }

    /** @return the critical slot at a V1 location number and 1-based slot number, or {@code null} when there is none */
    @Nullable
    private static CriticalSlot slotAt(Entity entity, int location, int slot) {
        boolean isValid = (location >= 0) && (location < entity.locations()) && (slot >= 1)
              && (slot <= entity.getNumberOfCriticalSlots(location));
        return isValid ? entity.getCritical(location, slot - 1) : null;
    }

    private static ObjectNode ammoSlot(ArrayNode locationSlots, int slot) {
        for (int index = 0; index < locationSlots.size(); index++) {
            if (locationSlots.get(index).path("slot").asInt() == slot) {
                return (ObjectNode) locationSlots.get(index);
            }
        }
        ObjectNode slotNode = locationSlots.addObject();
        slotNode.put("slot", slot);
        return slotNode;
    }

    /** V1 lists abilities separated by spaces, each {@code name} or {@code name:value}. */
    private void putAbilities(ObjectNode crew, String text) {
        ArrayNode abilities = crew.putArray("abilities");
        for (String ability : text.split(" ", -1)) {
            if (ability.isBlank()) {
                continue;
            }
            int separator = ability.indexOf(':');
            if (separator < 0) {
                abilities.add(ability);
                continue;
            }
            String abilityName = ability.substring(0, separator);
            String abilityValue = ability.substring(separator + 1);
            ObjectNode withValue = abilities.addObject();
            if (abilityValue.matches("-?\\d+")) {
                withValue.put(abilityName, Integer.parseInt(abilityValue));
            } else if (abilityValue.equalsIgnoreCase("true") || abilityValue.equalsIgnoreCase("false")) {
                withValue.put(abilityName, Boolean.parseBoolean(abilityValue));
            } else {
                withValue.put(abilityName, abilityValue);
            }
        }
    }

    private static ObjectNode childObject(ObjectNode parent, String key) {
        return (parent.get(key) instanceof ObjectNode existing) ? existing : parent.putObject(key);
    }

    private static ArrayNode childArray(ObjectNode parent, String key) {
        return (parent.get(key) instanceof ArrayNode existing) ? existing : parent.putArray(key);
    }

    // endregion
}
