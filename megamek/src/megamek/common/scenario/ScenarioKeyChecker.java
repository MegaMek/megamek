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
package megamek.common.scenario;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;
import megamek.common.scenario.ScenarioKeys.Key;
import megamek.common.scenario.ScenarioKeys.Section;

/**
 * Finds the keys of a V2 scenario file that {@link ScenarioKeys} does not list. The loader ignores such a key
 * without a word, so a typo ({@code forcedwithdrawal} for {@code forcedwithdraw}) or a key in the wrong block
 * quietly does nothing. This check names them.
 *
 * <p>Blocks with free-form contents or their own small language are not looked into: messages, triggers, victory
 * conditions, events, hex areas, board post-processing and embedded boards, and the lists keyed by location or by
 * name (critical hits, ammo, bombs, abilities). Units of Alpha Strike and Strategic BattleForce scenarios are not
 * checked either; they have their own keys.</p>
 */
public final class ScenarioKeyChecker {

    private static final int MAX_TYPO_DISTANCE = 2;
    private static final String GAME_TYPE_TOTAL_WARFARE = "TW";

    /**
     * A key the format does not have.
     *
     * @param path       where the key is, such as {@code factions[1].bot}; empty for the top level
     * @param key        the key as the file writes it
     * @param section    the part of the file it is in
     * @param suggestion the key that was probably meant, or {@code null} when none is close
     */
    public record UnknownKey(String path, String key, Section section, @Nullable String suggestion) {

        /** @return the key with its place, such as {@code factions[1].bot.forcedwithdrawal} */
        public String location() {
            return path.isEmpty() ? key : (path + "." + key);
        }
    }

    private final List<UnknownKey> unknownKeys = new ArrayList<>();
    private final List<String> renamedKeys = new ArrayList<>();
    private final boolean isFixingCase;

    private ScenarioKeyChecker(boolean isFixingCase) {
        this.isFixingCase = isFixingCase;
    }

    /**
     * Renames the keys that are right but for upper and lower case, such as {@code controlradius} for
     * {@code controlRadius}, so the loader reads them. A key is left alone when the block already has the properly
     * written one.
     *
     * @param root a whole scenario file as a tree; it is changed in place
     *
     * @return the keys that were renamed, each as {@code place: written -> proper}
     */
    public static List<String> fixKeyCase(JsonNode root) {
        ScenarioKeyChecker checker = new ScenarioKeyChecker(true);
        checker.checkScenario(root);
        return List.copyOf(checker.renamedKeys);
    }

    /**
     * @param root a whole scenario file as a tree
     *
     * @return the keys the format does not have, in file order; empty when every key is known
     */
    public static List<UnknownKey> findUnknownKeys(JsonNode root) {
        ScenarioKeyChecker checker = new ScenarioKeyChecker(false);
        checker.checkScenario(root);
        return List.copyOf(checker.unknownKeys);
    }

    private void checkScenario(JsonNode root) {
        if (!root.isObject()) {
            return;
        }
        check(root, Section.SCENARIO, "");
        check(root.get("options"), Section.OPTIONS, "options");
        JsonNode conditions = root.get("planetaryconditions");
        check(conditions, Section.PLANETARY_CONDITIONS, "planetaryconditions");
        if (conditions != null) {
            check(conditions.get("wind"), Section.WIND, "planetaryconditions.wind");
        }
        checkMaps(root.get("map"), "map");
        checkMaps(root.get("maps"), "maps");
        checkList(root.get("victoryLevels"), Section.VICTORY_LEVEL, "victoryLevels");
        boolean hasTotalWarfareUnits = !root.has("gametype")
              || GAME_TYPE_TOTAL_WARFARE.equalsIgnoreCase(root.get("gametype").asText());
        JsonNode factions = root.get("factions");
        if ((factions != null) && factions.isArray()) {
            for (int index = 0; index < factions.size(); index++) {
                checkFaction(factions.get(index), "factions[" + index + "]", hasTotalWarfareUnits);
            }
        }
    }

    private void checkFaction(JsonNode faction, String path, boolean hasTotalWarfareUnits) {
        check(faction, Section.FACTION, path);
        if (!faction.isObject()) {
            return;
        }
        JsonNode deploy = faction.get("deploy");
        check(deploy, Section.DEPLOY, path + ".deploy");
        check(faction.get("bot"), Section.BOT, path + ".bot");
        checkList(faction.get("objectives"), Section.OBJECTIVE, path + ".objectives");
        checkList(faction.get("objects"), Section.OBJECT, path + ".objects");
        JsonNode units = faction.get("units");
        if (hasTotalWarfareUnits && (units != null) && units.isArray()) {
            for (int index = 0; index < units.size(); index++) {
                checkUnit(units.get(index), path + ".units[" + index + "]");
            }
        }
    }

    private void checkUnit(JsonNode unit, String path) {
        // a unit block of another game type can sit in a Total Warfare scenario; it names its type
        if (!unit.isObject() || unit.has("type")) {
            return;
        }
        check(unit, Section.UNIT, path);
        check(unit.get("at"), Section.UNIT_POSITION, path + ".at");
        check(unit.get("crew"), Section.CREW, path + ".crew");
        check(unit.get("remaining"), Section.REMAINING, path + ".remaining");
    }

    /**
     * @param unknownKeys the result of {@link #findUnknownKeys(JsonNode)}
     *
     * @return the keys in one line for a log, each with the key that was probably meant
     */
    public static String describe(List<UnknownKey> unknownKeys) {
        StringBuilder list = new StringBuilder();
        for (UnknownKey unknownKey : unknownKeys) {
            if (!list.isEmpty()) {
                list.append(", ");
            }
            list.append(unknownKey.location());
            if (unknownKey.suggestion() != null) {
                list.append(" (did you mean ").append(unknownKey.suggestion()).append("?)");
            }
        }
        return list.toString();
    }

    /** A map is a file name, one board block, or a list of board blocks; a board block may join more boards. */
    private void checkMaps(@Nullable JsonNode map, String path) {
        if (map == null) {
            return;
        }
        if (map.isArray()) {
            for (int index = 0; index < map.size(); index++) {
                checkMaps(map.get(index), path + "[" + index + "]");
            }
        } else if (map.isObject()) {
            check(map, Section.MAP, path);
            checkMaps(map.get("boards"), path + ".boards");
            checkMaps(map.get("surprise"), path + ".surprise");
        }
    }

    private void checkList(@Nullable JsonNode list, Section section, String path) {
        if ((list == null) || !list.isArray()) {
            return;
        }
        for (int index = 0; index < list.size(); index++) {
            check(list.get(index), section, path + "[" + index + "]");
        }
    }

    /** Compares the keys of one block with the section's list. A value that is not a block has no keys to check. */
    private void check(@Nullable JsonNode block, Section section, String path) {
        if ((block == null) || !block.isObject()) {
            return;
        }
        List<UnknownKey> unknownHere = new ArrayList<>();
        for (Map.Entry<String, JsonNode> entry : block.properties()) {
            if (ScenarioKeys.find(section, entry.getKey()) == null) {
                unknownHere.add(new UnknownKey(path, entry.getKey(), section, suggestionFor(section, entry.getKey())));
            }
        }
        for (UnknownKey unknownKey : unknownHere) {
            String proper = unknownKey.suggestion();
            boolean differsOnlyInCase = (proper != null) && proper.equalsIgnoreCase(unknownKey.key());
            boolean canBeRenamed = isFixingCase && differsOnlyInCase && !block.has(proper);
            if (canBeRenamed && (block instanceof ObjectNode objectBlock)) {
                objectBlock.set(proper, objectBlock.remove(unknownKey.key()));
                renamedKeys.add(unknownKey.location() + " -> " + proper);
            } else {
                unknownKeys.add(unknownKey);
            }
        }
    }

    /** @return the section's key that differs only in upper and lower case, or else by a letter or two */
    @Nullable
    private static String suggestionFor(Section section, String written) {
        String closest = null;
        int closestDistance = MAX_TYPO_DISTANCE + 1;
        for (Key key : ScenarioKeys.in(section)) {
            if (key.name().equalsIgnoreCase(written)) {
                return key.name();
            }
            int distance = editDistance(key.name().toLowerCase(), written.toLowerCase());
            if (distance < closestDistance) {
                closestDistance = distance;
                closest = key.name();
            }
        }
        return closest;
    }

    /** The number of single-letter changes that turn one word into the other. */
    private static int editDistance(String first, String second) {
        int[] previous = new int[second.length() + 1];
        for (int column = 0; column <= second.length(); column++) {
            previous[column] = column;
        }
        for (int row = 1; row <= first.length(); row++) {
            int[] current = new int[second.length() + 1];
            current[0] = row;
            for (int column = 1; column <= second.length(); column++) {
                int change = (first.charAt(row - 1) == second.charAt(column - 1)) ? 0 : 1;
                current[column] = Math.min(Math.min(current[column - 1] + 1, previous[column] + 1),
                      previous[column - 1] + change);
            }
            previous = current;
        }
        return previous[second.length()];
    }
}
