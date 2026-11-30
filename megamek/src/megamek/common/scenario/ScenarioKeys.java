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
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import jakarta.annotation.Nullable;

/**
 * The one list of every key a V2 scenario file can have: where the key goes, what it means, and which of MegaMek's
 * own tools write it. The loader uses it to warn about keys it does not know, the Scenario Editor to say what a file
 * holds, and the key reference in the documentation is written from it, so the three cannot drift apart.
 *
 * <p>A key belongs to a {@link Section}, the place in the file where it may appear. The inside of some blocks is
 * free-form or has its own small language (messages, triggers, hex areas, the lists of critical hits and bombs);
 * those blocks are listed as one key and their contents are not checked.</p>
 *
 * <p>When a reader learns a new key, add it here in the same change. {@code ScenarioKeysTest} loads every shipped
 * scenario and fails when a file uses a key this list does not have.</p>
 */
public final class ScenarioKeys {

    /** A place in a scenario file where keys appear. */
    public enum Section {
        /** The top level of the file. */
        SCENARIO("the top level of the file"),
        /** One entry of {@code factions:}. */
        FACTION("a faction"),
        /** A faction's {@code deploy:} block. */
        DEPLOY("a faction's deploy block"),
        /** A faction's {@code bot:} block. */
        BOT("a faction's bot block"),
        /** One entry of a faction's {@code units:}. */
        UNIT("a unit"),
        /** A unit's {@code at:} written as a block. */
        UNIT_POSITION("a unit's at block"),
        /** A unit's {@code crew:} block. */
        CREW("a unit's crew block"),
        /** A unit's {@code remaining:} block. */
        REMAINING("a unit's remaining block"),
        /** The {@code map:} block, or one board inside it. */
        MAP("the map, or a board in it"),
        /** The {@code options:} block. */
        OPTIONS("the options block"),
        /** The {@code planetaryconditions:} block. */
        PLANETARY_CONDITIONS("the planetary conditions block"),
        /** The {@code wind:} block of the planetary conditions. */
        WIND("the wind block"),
        /** One entry of a faction's {@code objectives:}. */
        OBJECTIVE("an objective"),
        /** One entry of a faction's {@code objects:}. */
        OBJECT("a carryable object"),
        /** One entry of {@code victoryLevels:}. */
        VICTORY_LEVEL("a victory level");

        private final String place;

        Section(String place) {
            this.place = place;
        }

        /** @return where the section is, in a few words, for messages */
        public String place() {
            return place;
        }
    }

    /** A MegaMek tool that writes scenario files. */
    public enum Writer {
        /** The Scenario Editor has a field for the key. */
        EDITOR,
        /** The lobby's "Save Lobby as Scenario" writes the key. */
        LOBBY_SAVE
    }

    /**
     * One key of the scenario format.
     *
     * @param section   where the key may appear
     * @param name      the key as the file writes it; upper and lower case matter
     * @param meaning   what the key does, in one sentence
     * @param writtenBy the tools that write the key; empty for a key only a text editor can set today
     */
    public record Key(Section section, String name, String meaning, Set<Writer> writtenBy) {}

    private static final Set<Writer> BY_HAND = EnumSet.noneOf(Writer.class);
    private static final Set<Writer> EDITOR = EnumSet.of(Writer.EDITOR);
    private static final Set<Writer> LOBBY = EnumSet.of(Writer.LOBBY_SAVE);
    private static final Set<Writer> BOTH = EnumSet.allOf(Writer.class);

    private static final List<Key> ALL_KEYS = buildKeys();

    private ScenarioKeys() {}

    /** @return every key of the format, grouped by section in the order the documentation lists them */
    public static List<Key> all() {
        return ALL_KEYS;
    }

    /**
     * @param section a section of the file
     *
     * @return the keys that may appear there
     */
    public static List<Key> in(Section section) {
        List<Key> result = new ArrayList<>();
        for (Key key : ALL_KEYS) {
            if (key.section() == section) {
                result.add(key);
            }
        }
        return result;
    }

    /**
     * @param section a section of the file
     * @param name    a key as a file writes it
     *
     * @return the key, or {@code null} when that section has no key of that exact name
     */
    @Nullable
    public static Key find(Section section, String name) {
        for (Key key : ALL_KEYS) {
            if ((key.section() == section) && key.name().equals(name)) {
                return key;
            }
        }
        return null;
    }

    private static List<Key> buildKeys() {
        List<Key> keys = new ArrayList<>();
        addScenarioKeys(keys);
        addFactionKeys(keys);
        addUnitKeys(keys);
        addMapKeys(keys);
        addConditionKeys(keys);
        addObjectiveKeys(keys);
        return Collections.unmodifiableList(keys);
    }

    private static void add(List<Key> keys, Section section, String name, Set<Writer> writtenBy, String meaning) {
        keys.add(new Key(section, name, meaning, writtenBy));
    }

    private static void addScenarioKeys(List<Key> keys) {
        Section section = Section.SCENARIO;
        add(keys, section, "MMSVersion", BOTH, "Must be 2; marks the file as a V2 scenario.");
        add(keys, section, "name", BOTH, "The scenario's name, as the scenario list shows it.");
        add(keys, section, "description", BOTH, "The briefing shown when the scenario is chosen.");
        add(keys, section, "planet", EDITOR, "Where the fight happens; shown with the briefing.");
        add(keys, section, "gametype", BY_HAND, "TW (the default), AS for Alpha Strike or SBF for Strategic "
              + "BattleForce.");
        add(keys, section, "singleplayer", BOTH, "true: the first faction is the player and bots run the rest. "
              + "false: the game opens the lobby.");
        add(keys, section, "map", BOTH, "The board: a board file name, or a block of the map keys.");
        add(keys, section, "maps", BY_HAND, "Several boards at once, each a block of the map keys.");
        add(keys, section, "options", LOBBY, "The game options; see the options keys.");
        add(keys, section, "FixedGameOptions", BY_HAND, "false lets the player change the game options before "
              + "play.");
        add(keys, section, "planetaryconditions", LOBBY, "Weather, light and the rest; see the planetary "
              + "conditions keys.");
        add(keys, section, "fixedplanetaryconditions", BY_HAND, "false lets the player change the planetary "
              + "conditions before play.");
        add(keys, section, "factions", BOTH, "The sides; a list of faction blocks.");
        add(keys, section, "messages", BY_HAND, "Messages shown to the player when their trigger fires.");
        add(keys, section, "end", BY_HAND, "Triggers that end the game.");
        add(keys, section, "victory", BY_HAND, "Victory conditions that apply to every faction.");
        add(keys, section, "victoryLevels", BY_HAND, "Names for ranges of victory points, such as a marginal "
              + "victory.");
        add(keys, section, "events", BY_HAND, "Things that happen when a trigger fires, such as new bot "
              + "settings.");
        add(keys, section, "scanTargets", BY_HAND, "The ids of units that count as scan targets.");
        add(keys, section, "c3", LOBBY, "C3 networks: a list of networks, each naming unit ids.");
        add(keys, section, "transports", LOBBY, "Units that start carried: carrier id, then the ids it "
              + "carries.");
        add(keys, section, "ExternalId", BY_HAND, "An id another program uses to find the game again.");

        section = Section.OPTIONS;
        add(keys, section, "file", LOBBY, "A game options file beside the scenario. Without it the reader's "
              + "own saved options are used.");
        add(keys, section, "on", BY_HAND, "Game options to switch on, by their option names.");
        add(keys, section, "off", BY_HAND, "Game options to switch off, by their option names.");
        add(keys, section, "locked", BY_HAND, "Game options the player may not change.");

        section = Section.VICTORY_LEVEL;
        add(keys, section, "upTo", BY_HAND, "The highest victory point total this level covers.");
        add(keys, section, "name", BY_HAND, "What the level is called.");
    }

    private static void addFactionKeys(List<Key> keys) {
        Section section = Section.FACTION;
        add(keys, section, "name", BOTH, "The faction's name; it becomes the player name.");
        add(keys, section, "team", BOTH, "Factions with the same team number are allies.");
        add(keys, section, "deploy", BOTH, "Where the faction deploys: an edge name, or a block of the deploy "
              + "keys.");
        add(keys, section, "camo", LOBBY, "The faction's camo: an image beside the scenario or a path in the "
              + "camo folder.");
        add(keys, section, "bot", LOBBY, "How a bot plays this faction; see the bot keys.");
        add(keys, section, "units", BOTH, "The faction's units; a list of unit blocks.");
        add(keys, section, "objectives", EDITOR, "Objective flags this faction owns; a list of objective "
              + "blocks.");
        add(keys, section, "objects", BY_HAND, "Carryable objects placed for this faction.");
        add(keys, section, "victory", BY_HAND, "Victory conditions for this faction.");
        add(keys, section, "fleefrom", BY_HAND, "The area of the board this faction's units flee from.");
        add(keys, section, "startingVictoryPoints", BY_HAND, "Victory points the faction starts with.");
        add(keys, section, "minefields", BY_HAND, "Minefields the faction places before play.");

        section = Section.DEPLOY;
        add(keys, section, "edge", BOTH, "The board edge the faction deploys from, such as N or SW.");
        add(keys, section, "offset", LOBBY, "How many hexes in from the edge the deployment zone starts.");
        add(keys, section, "width", LOBBY, "How many hexes deep the deployment zone is.");
        add(keys, section, "area", LOBBY, "A deployment area drawn with the hex area keys, in place of an "
              + "edge.");

        section = Section.BOT;
        add(keys, section, "ai", LOBBY, "Which bot plays the faction: princess or caspar.");
        add(keys, section, "selfpreservation", LOBBY, "0 to 10: how much the bot protects its own units.");
        add(keys, section, "fallshame", LOBBY, "0 to 10: how much the bot avoids moves that may make it fall.");
        add(keys, section, "hyperaggression", LOBBY, "0 to 10: how hard the bot presses toward the enemy.");
        add(keys, section, "mutualsupport", LOBBY, "0 to 10: how closely the bot's units stay together.");
        add(keys, section, "herdmentality", BY_HAND, "The old name of mutualsupport; still read.");
        add(keys, section, "bravery", LOBBY, "0 to 10: how much damage the bot accepts to deal damage.");
        add(keys, section, "posture", LOBBY, "attack, defend or auto.");
        add(keys, section, "forcedwithdraw", LOBBY, "true: crippled units withdraw.");
        add(keys, section, "withdrawto", LOBBY, "The edge crippled units withdraw to.");
        add(keys, section, "flee", LOBBY, "true: the whole force leaves the board.");
        add(keys, section, "fleeto", LOBBY, "The edge the force leaves by.");
        add(keys, section, "prioritytargets", BY_HAND, "Units the bot goes for first, by unit id.");
        add(keys, section, "description", BY_HAND, "A name for this set of bot settings.");
    }

    private static void addUnitKeys(List<Key> keys) {
        Section section = Section.UNIT;
        add(keys, section, "fullname", BOTH, "Which unit this is: chassis and model, as the unit list names it.");
        add(keys, section, "type", BY_HAND, "The kind of unit block, for Alpha Strike and Strategic BattleForce "
              + "units.");
        add(keys, section, "include", BY_HAND, "A file beside the scenario that holds more unit blocks.");
        add(keys, section, "id", BOTH, "The unit's number in this scenario; other keys name units by it.");
        add(keys, section, "at", EDITOR, "The hex the unit starts on, as [column, row] counted from 1.");
        add(keys, section, "x", BY_HAND, "The start column, counted from 1; used with y in place of at.");
        add(keys, section, "y", BY_HAND, "The start row, counted from 1; used with x in place of at.");
        add(keys, section, "board", BY_HAND, "The id of the board the unit starts on, when there are several.");
        add(keys, section, "facing", EDITOR, "0 (north) to 5, clockwise.");
        add(keys, section, "deploymentround", BOTH, "The round the unit enters; 0 or missing means from the "
              + "start.");
        add(keys, section, "offboard", LOBBY, "The unit starts off the board in this direction: NORTH, SOUTH, "
              + "EAST or WEST.");
        add(keys, section, "distance", LOBBY, "How many hexes off the board an off-board unit is.");
        add(keys, section, "elevation", LOBBY, "The unit's starting elevation, for VTOLs and the like.");
        add(keys, section, "altitude", LOBBY, "0 (landed) to 10, for aerospace units.");
        add(keys, section, "velocity", LOBBY, "The starting velocity of an aerospace unit.");
        add(keys, section, "status", BOTH, "States the unit starts in: prone, hidden, shutdown, hulldown.");
        add(keys, section, "force", LOBBY, "The force the unit belongs to, as a force string.");
        add(keys, section, "commander", LOBBY, "true: the unit is its force's commander.");
        add(keys, section, "autoeject", LOBBY, "false switches automatic ejection off.");
        add(keys, section, "crew", LOBBY, "The pilot or crew; see the crew keys.");
        add(keys, section, "camo", LOBBY, "The unit's own camo, as a path in the camo folder; without it the "
              + "unit uses its faction's.");
        add(keys, section, "unitfile", LOBBY, "A unit file kept with the scenario, for a design that is not in "
              + "the unit list.");
        add(keys, section, "quirks", LOBBY, "The unit's quirks, by their option names; quirks left out are "
              + "switched off.");
        add(keys, section, "damage", EDITOR, "A starting damage level: none, light, moderate, heavy or random.");
        add(keys, section, "damagepoints", BY_HAND, "Random starting damage, as a number of 5-point hits.");
        add(keys, section, "remaining", LOBBY, "Armor and structure left, by location; see the remaining keys.");
        add(keys, section, "crits", LOBBY, "Critical slots that start hit, by location.");
        add(keys, section, "ammo", LOBBY, "Shots left in ammo bins, by location and slot.");
        add(keys, section, "bombs", LOBBY, "The bomb load of a fighter.");
        add(keys, section, "fleefrom", BY_HAND, "The area of the board this unit flees from.");

        section = Section.UNIT_POSITION;
        add(keys, section, "x", BY_HAND, "The start column, counted from 1.");
        add(keys, section, "y", BY_HAND, "The start row, counted from 1.");
        add(keys, section, "board", BY_HAND, "The id of the board the unit starts on.");

        section = Section.CREW;
        add(keys, section, "name", LOBBY, "The pilot's name.");
        add(keys, section, "callsign", LOBBY, "The pilot's callsign.");
        add(keys, section, "gunnery", LOBBY, "The gunnery skill, 0 to 8.");
        add(keys, section, "piloting", LOBBY, "The piloting skill, 0 to 8.");
        add(keys, section, "hits", LOBBY, "Hits the pilot has already taken, 0 to 6.");
        add(keys, section, "portrait", LOBBY, "The pilot's portrait, as a path in the portraits folder.");
        add(keys, section, "edge", LOBBY, "Edge points; used only when the Edge game option is on.");
        add(keys, section, "abilities", LOBBY, "Special pilot abilities, by their option names.");
        add(keys, section, "others", LOBBY, "The crew members after the first, in seat order, each with the "
              + "crew keys.");
        add(keys, section, "skill", BY_HAND, "A single skill value, for Alpha Strike and Strategic BattleForce "
              + "units.");

        section = Section.REMAINING;
        add(keys, section, "armor", LOBBY, "Armor points left, by location abbreviation; add R for rear armor.");
        add(keys, section, "internal", LOBBY, "Internal structure left, by location abbreviation.");
    }

    private static void addMapKeys(List<Key> keys) {
        Section section = Section.MAP;
        add(keys, section, "file", BOTH, "A board file, looked for beside the scenario first and then in the "
              + "boards folder.");
        add(keys, section, "boards", BY_HAND, "Several boards joined into one map, row by row.");
        add(keys, section, "cols", BY_HAND, "How many boards wide a joined map is.");
        add(keys, section, "modify", BY_HAND, "Changes to a board: rotate, fliph or flipv.");
        add(keys, section, "surprise", BY_HAND, "A list of boards; one is picked at random.");
        add(keys, section, "random", BY_HAND, "Folders of boards; one board is picked at random.");
        add(keys, section, "bridgecf", BY_HAND, "The construction factor every bridge on the board gets.");
        add(keys, section, "type", LOBBY, "A map with no board file: sky, lowaltitude, atmospheric, space or "
              + "highaltitude.");
        add(keys, section, "width", LOBBY, "The width in hexes of a map with no board file.");
        add(keys, section, "height", LOBBY, "The height in hexes of a map with no board file.");
        add(keys, section, "id", BY_HAND, "The board's id, when the scenario has several boards.");
        add(keys, section, "name", BY_HAND, "The board's name, shown in the game.");
        add(keys, section, "postprocess", BY_HAND, "Changes made to the terrain after the board loads.");
        add(keys, section, "embed", BY_HAND, "Other boards placed inside this one, by board id and hex.");
    }

    private static void addConditionKeys(List<Key> keys) {
        Section section = Section.PLANETARY_CONDITIONS;
        add(keys, section, "temperature", LOBBY, "Degrees Celsius.");
        add(keys, section, "gravity", LOBBY, "Gravity in G, such as 1.0.");
        add(keys, section, "pressure", LOBBY, "vacuum, trace, thin, standard, high or very high.");
        add(keys, section, "taint", LOBBY, "breathable, or a tainted or toxic atmosphere.");
        add(keys, section, "light", LOBBY, "none (day), dusk, full moon, moonless or pitchblack.");
        add(keys, section, "weather", LOBBY, "none, or a kind of rain, snow, hail or sleet.");
        add(keys, section, "fog", LOBBY, "none, light or heavy.");
        add(keys, section, "emi", LOBBY, "true: electromagnetic interference.");
        add(keys, section, "blowingsand", LOBBY, "true: blowing sand.");
        add(keys, section, "terrainchanges", LOBBY, "true: weather changes the terrain during play.");
        add(keys, section, "wind", LOBBY, "The wind; see the wind keys.");

        section = Section.WIND;
        add(keys, section, "strength", LOBBY, "none, light gale, moderate gale, strong gale, storm, tornado or "
              + "tornado f4.");
        add(keys, section, "minimum", LOBBY, "The weakest the wind may become.");
        add(keys, section, "maximum", LOBBY, "The strongest the wind may become.");
        add(keys, section, "direction", LOBBY, "N, NE, SE, S, SW, NW or random.");
        add(keys, section, "shifting", LOBBY, "true: the wind direction may change.");
    }

    private static void addObjectiveKeys(List<Key> keys) {
        Section section = Section.OBJECTIVE;
        add(keys, section, "name", EDITOR, "What the objective is called.");
        add(keys, section, "at", EDITOR, "The old way to give the flag's hex: [column, row] counted from 0. Use hex in new "
              + "files.");
        add(keys, section, "hex", EDITOR, "The hex the flag stands on as the board shows it: [column, row] "
              + "counted from 1, or the hex number in quotes.");
        add(keys, section, "x", BY_HAND, "The flag's column, counted from 0; used with y in place of at.");
        add(keys, section, "y", BY_HAND, "The flag's row, counted from 0; used with x in place of at.");
        add(keys, section, "vp", EDITOR, "The victory points the objective is worth; 1 when missing.");
        add(keys, section, "controlRadius", EDITOR, "0 to 2: how far from the flag a unit may stand and hold "
              + "it.");
        add(keys, section, "scheme", EDITOR, "How it scores: standard, raid, hold, defend, capture or scan.");
        add(keys, section, "payout", BY_HAND, "When a raid or scan objective pays its points.");
        add(keys, section, "turns", BY_HAND, "How many turns a hold objective must be held.");
        add(keys, section, "counting", BY_HAND, "Whether hold turns count consecutive or cumulative.");
        add(keys, section, "grip", BY_HAND, "The owner's starting grip on a defend objective.");
        add(keys, section, "drain", BY_HAND, "How fast enemies drain a defend objective's grip.");
        add(keys, section, "points", BY_HAND, "The progress a capture objective needs.");
        add(keys, section, "rate", BY_HAND, "How fast a capture objective gains progress.");
        add(keys, section, "reveals", BY_HAND, "A note shown to the side that scans the objective.");
        add(keys, section, "destructible", BY_HAND, "false: the objective cannot be destroyed.");
        add(keys, section, "variants", BY_HAND, "Any of potential, false, fragile and mobile.");

        section = Section.OBJECT;
        add(keys, section, "name", BY_HAND, "What the object is called.");
        add(keys, section, "weight", BY_HAND, "The object's weight in tons.");
        add(keys, section, "at", BY_HAND, "The hex the object lies on, as [column, row] counted from 0.");
        add(keys, section, "hex", BY_HAND, "The hex the object lies on as the board shows it: [column, row] "
              + "counted from 1, or the hex number in quotes.");
        add(keys, section, "x", BY_HAND, "The object's column, counted from 0.");
        add(keys, section, "y", BY_HAND, "The object's row, counted from 0.");
        add(keys, section, "status", BY_HAND, "invulnerable: the object cannot be destroyed.");
    }
}
