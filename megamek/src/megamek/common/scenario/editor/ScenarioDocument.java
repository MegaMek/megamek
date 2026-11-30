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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import jakarta.annotation.Nullable;
import megamek.common.Configuration;
import megamek.common.board.Board;
import megamek.common.jacksonAdapters.BoardDeserializer;
import megamek.common.scenario.Scenario;
import megamek.common.scenario.ScenarioKeyChecker;

/**
 * A V2 scenario file opened for editing. It holds the file's whole YAML tree; the getters and setters here and in
 * {@link ScenarioFaction} and {@link ScenarioUnit} read and change single keys of that tree. Keys the editor does not
 * know yet are never touched, so saving keeps a hand-written file's objectives, triggers, damage and crews.
 *
 * <p>Comments are the one thing that does not survive: the YAML reader drops them. {@link #getCommentLineCount()}
 * tells the editor how many the opened file had, so it can warn before saving.</p>
 */
public final class ScenarioDocument {

    static final String PARAM_MAP = "map";
    static final String PARAM_MAPS = "maps";
    static final String MAP_FILE = "file";
    /** The keys whose value names a file: a board, a list of boards, game options, a unit file and so on. */
    private static final Set<String> FILE_KEYS = Set.of(PARAM_MAP, PARAM_MAPS, MAP_FILE, "boards", "surprise",
          "unitfile", "include", "camo", "image");

    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());

    private final ObjectNode root;
    private final int commentLineCount;

    private ScenarioDocument(ObjectNode root, int commentLineCount) {
        this.root = root;
        this.commentLineCount = commentLineCount;
    }

    /**
     * @param root a whole scenario as a YAML tree, built in code
     *
     * @return the scenario, ready to edit or save
     */
    static ScenarioDocument ofTree(ObjectNode root) {
        return new ScenarioDocument(root, 0);
    }

    /**
     * @return a new scenario with a name, no factions and the single player setting on
     */
    public static ScenarioDocument createNew() {
        ObjectNode root = YAML_MAPPER.createObjectNode();
        root.put(Scenario.MMS_VERSION, 2);
        root.put(Scenario.NAME, "New Scenario");
        root.put(Scenario.DESCRIPTION, "");
        root.put(Scenario.PARAM_SINGLEPLAYER, true);
        root.putArray(Scenario.PARAM_FACTIONS);
        return new ScenarioDocument(root, 0);
    }

    /**
     * @param file a V2 scenario file
     *
     * @return the file, ready to edit
     *
     * @throws IOException             when the file cannot be read
     * @throws ScenarioEditorException when the file is not a V2 scenario or not valid YAML
     */
    public static ScenarioDocument load(File file) throws IOException, ScenarioEditorException {
        return fromYaml(Files.readString(file.toPath(), StandardCharsets.UTF_8));
    }

    /**
     * @param yaml the text of a V2 scenario file
     *
     * @return the scenario, ready to edit
     *
     * @throws ScenarioEditorException when the text is not a V2 scenario or not valid YAML
     */
    public static ScenarioDocument fromYaml(String yaml) throws ScenarioEditorException {
        JsonNode parsed;
        try {
            parsed = YAML_MAPPER.readTree(yaml);
        } catch (JsonProcessingException exception) {
            throw new ScenarioEditorException("The file is not valid YAML: " + exception.getOriginalMessage(),
                  exception);
        }
        if (!(parsed instanceof ObjectNode parsedRoot)) {
            throw new ScenarioEditorException("The file is not a V2 scenario: it has no keys at the top level");
        }
        if (parsedRoot.path(Scenario.MMS_VERSION).asInt(0) != 2) {
            throw new ScenarioEditorException("Only V2 scenario files (MMSVersion: 2) can be edited");
        }
        return new ScenarioDocument(parsedRoot, countCommentLines(yaml));
    }

    /** @return the scenario as YAML text, ready to save */
    public String toYaml() {
        return ScenarioYamlWriter.write(root);
    }

    /**
     * @param file the file to write; it is replaced when it exists
     *
     * @throws IOException when the file cannot be written
     */
    public void save(File file) throws IOException {
        Files.writeString(file.toPath(), toYaml(), StandardCharsets.UTF_8);
    }

    /** @return how many comment lines the opened file had; saving drops them */
    public int getCommentLineCount() {
        return commentLineCount;
    }

    public String getName() {
        return root.path(Scenario.NAME).asText("");
    }

    public void setName(String name) {
        root.put(Scenario.NAME, name.trim());
    }

    public String getDescription() {
        return root.path(Scenario.DESCRIPTION).asText("");
    }

    public void setDescription(String description) {
        root.put(Scenario.DESCRIPTION, description.strip());
    }

    public String getPlanet() {
        return root.path(Scenario.PLANET).asText("");
    }

    /**
     * @param planet the planet name; blank removes the key
     */
    public void setPlanet(String planet) {
        putOrRemoveText(Scenario.PLANET, planet);
    }

    /** @return {@code true} when one player plays against bots; the loader treats a missing key the same way */
    public boolean isSinglePlayer() {
        return root.path(Scenario.PARAM_SINGLEPLAYER).asBoolean(true);
    }

    public void setSinglePlayer(boolean singlePlayer) {
        root.put(Scenario.PARAM_SINGLEPLAYER, singlePlayer);
    }

    /**
     * @return {@code true} when the map is missing or a single board file; {@code false} for several boards, a
     *       generated map or board changes, which only the file can change for now
     */
    public boolean isMapFileEditable() {
        if (root.has(PARAM_MAPS)) {
            return false;
        }
        JsonNode mapNode = root.get(PARAM_MAP);
        if ((mapNode == null) || mapNode.isTextual()) {
            return true;
        }
        return mapNode.isObject() && (mapNode.size() == 1) && mapNode.path(MAP_FILE).isTextual();
    }

    /** @return the board file, such as {@code AGoAC Maps/16x17 Grassland 2.board}, or {@code null} when not set */
    @Nullable
    public String getMapFile() {
        JsonNode mapNode = root.get(PARAM_MAP);
        if (mapNode == null) {
            return null;
        }
        if (mapNode.isTextual()) {
            return mapNode.asText();
        }
        JsonNode fileNode = mapNode.get(MAP_FILE);
        return ((fileNode != null) && fileNode.isTextual()) ? fileNode.asText() : null;
    }

    /**
     * Sets the single board file, keeping whichever form ({@code map: x.board} or {@code map: {file: x.board}}) the
     * file already uses.
     *
     * @param boardFile the board file; blank removes the map
     */
    public void setMapFile(String boardFile) {
        if (!isMapFileEditable()) {
            throw new IllegalStateException("The map is more than one board file");
        }
        String trimmed = boardFile.trim();
        JsonNode mapNode = root.get(PARAM_MAP);
        if (trimmed.isEmpty()) {
            root.remove(PARAM_MAP);
        } else if (mapNode instanceof ObjectNode longForm) {
            longForm.put(MAP_FILE, trimmed);
        } else {
            root.put(PARAM_MAP, trimmed);
        }
    }

    /**
     * Loads the scenario's boards the way the game does, so a preview shows what the player will get. A map with a
     * {@code random:} board gives a different board each time.
     *
     * @param directory the folder the scenario is saved in, or {@code null} for a scenario not saved yet; board
     *                  files are looked for there first, then in the boards folder
     *
     * @return the boards, the first one being the main board; empty when the scenario has no map
     *
     * @throws ScenarioEditorException when a board cannot be loaded, with the loader's reason
     */
    public List<Board> loadBoards(@Nullable File directory) throws ScenarioEditorException {
        JsonNode mapNode = root.has(PARAM_MAPS) ? root.get(PARAM_MAPS) : root.get(PARAM_MAP);
        if ((mapNode == null) || mapNode.isNull()) {
            return List.of();
        }
        File basePath = (directory == null) ? Configuration.boardsDir() : directory;
        try {
            return BoardDeserializer.parse(mapNode.deepCopy(), basePath);
        } catch (RuntimeException exception) {
            throw new ScenarioEditorException(String.valueOf(exception.getMessage()), exception);
        }
    }

    /**
     * Finds the files this scenario names that sit in its own folder: boards, the game options file, unit files,
     * included unit lists and camo images. A file it names that is not there (a board from the boards folder, a camo
     * from the camo folder) is not listed.
     *
     * @param directory the folder the scenario is saved in
     *
     * @return the files' paths from that folder, with forward slashes, each once, in the order found
     */
    public List<String> filesBesideTheScenario(File directory) {
        List<String> named = new ArrayList<>();
        collectNamedFiles(root, false, named);
        List<String> found = new ArrayList<>();
        for (String name : named) {
            String relativePath = name.replace('\\', '/');
            boolean isInsideFolder = !relativePath.startsWith("/") && !relativePath.contains("..");
            if (isInsideFolder && !found.contains(relativePath) && new File(directory, relativePath).isFile()) {
                found.add(relativePath);
            }
        }
        return found;
    }

    /**
     * Collects the values of the keys that name a file. Under such a key a text names a file, alone or in a list;
     * elsewhere a text is just a text.
     */
    private static void collectNamedFiles(JsonNode node, boolean isUnderFileKey, List<String> named) {
        if (node.isTextual() && isUnderFileKey) {
            named.add(node.asText());
        } else if (node.isArray()) {
            for (JsonNode element : node) {
                collectNamedFiles(element, isUnderFileKey, named);
            }
        } else if (node.isObject()) {
            for (Map.Entry<String, JsonNode> entry : node.properties()) {
                collectNamedFiles(entry.getValue(), FILE_KEYS.contains(entry.getKey()), named);
            }
        }
    }

    /**
     * @return the keys of this scenario that the format does not have; the loader ignores them, so a typo among
     *       them quietly does nothing
     */
    public List<ScenarioKeyChecker.UnknownKey> unknownKeys() {
        return ScenarioKeyChecker.findUnknownKeys(root);
    }

    /**
     * @return the file's map keys as one line of text; it changes exactly when the map changes, so a preview knows
     *       when to draw the boards again
     */
    public String mapSignature() {
        return root.path(PARAM_MAP) + "|" + root.path(PARAM_MAPS);
    }

    /**
     * @param key a top-level key of the scenario file, such as {@code messages}
     *
     * @return how many entries the file has under that key: the list length, the number of keys of a map, 1 for a
     *       single value, 0 when the key is missing
     */
    public int sectionSize(String key) {
        JsonNode sectionNode = root.get(key);
        if ((sectionNode == null) || sectionNode.isNull()) {
            return 0;
        }
        return sectionNode.isContainerNode() ? sectionNode.size() : 1;
    }

    /** @return the factions, in file order; the first one is the human player in a single player scenario */
    public List<ScenarioFaction> getFactions() {
        List<ScenarioFaction> result = new ArrayList<>();
        JsonNode factionsNode = root.get(Scenario.PARAM_FACTIONS);
        if ((factionsNode != null) && factionsNode.isArray()) {
            for (JsonNode factionNode : factionsNode) {
                if (factionNode instanceof ObjectNode factionObject) {
                    result.add(new ScenarioFaction(factionObject));
                }
            }
        }
        return result;
    }

    /**
     * Adds a faction at the end, on a team of its own.
     *
     * @param name the faction name
     *
     * @return the new faction
     */
    public ScenarioFaction addFaction(String name) {
        int team = 1;
        for (ScenarioFaction faction : getFactions()) {
            Integer existingTeam = faction.getTeam();
            if ((existingTeam != null) && (existingTeam >= team)) {
                team = existingTeam + 1;
            }
        }
        ObjectNode factionNode = factionList().addObject();
        factionNode.put(ScenarioFaction.NAME, name.trim());
        factionNode.put(ScenarioFaction.TEAM, team);
        factionNode.putArray(ScenarioFaction.UNITS);
        return new ScenarioFaction(factionNode);
    }

    /**
     * @param faction the faction to remove, with all its units; nothing happens when it is not part of this scenario
     */
    public void removeFaction(ScenarioFaction faction) {
        ArrayNode factions = factionList();
        for (int index = 0; index < factions.size(); index++) {
            if (factions.get(index) == faction.node()) {
                factions.remove(index);
                return;
            }
        }
    }

    /** @return the lowest unit id above every id in the scenario, so a new unit never takes a used one */
    public int nextFreeUnitId() {
        int highest = 0;
        for (ScenarioFaction faction : getFactions()) {
            for (ScenarioUnit unit : faction.getUnits()) {
                Integer id = unit.getId();
                if ((id != null) && (id > highest)) {
                    highest = id;
                }
            }
        }
        return highest + 1;
    }

    private ArrayNode factionList() {
        JsonNode factionsNode = root.get(Scenario.PARAM_FACTIONS);
        if (factionsNode instanceof ArrayNode factions) {
            return factions;
        }
        return root.putArray(Scenario.PARAM_FACTIONS);
    }

    private void putOrRemoveText(String key, String value) {
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            root.remove(key);
        } else {
            root.put(key, trimmed);
        }
    }

    private static int countCommentLines(String yaml) {
        int count = 0;
        for (String line : yaml.split("\\R")) {
            if (line.trim().startsWith(Scenario.COMMENT_MARK)) {
                count++;
            }
        }
        return count;
    }
}
