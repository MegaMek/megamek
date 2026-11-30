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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import megamek.common.loaders.MekFileParser;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.scenario.editor.ScenarioConversion.Note;
import megamek.common.scenario.editor.ScenarioConversion.NoteKind;
import megamek.common.units.Entity;
import org.junit.jupiter.api.Test;

/**
 * The converter must write what the V1 loader would have set up, including the V1 defaults that differ from V2's.
 *
 * <p>Location numbers are for the Atlas AS7-D (HEAD 0, CT 1, RT 2, LT 3, RA 4, LA 5, RL 6, LL 7), a unit found both in
 * mm-data and in {@code testresources/data/mekfiles}.</p>
 */
class ScenarioV1ConverterTest {

    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());

    private static final String BASICS = """
          MMSVersion=1
          Name=Converter Test
          Description=Two sides
          Maps=AGoAC Maps/16x17 Grassland 2
          Factions=Hunters,Prey,Allies
          Location_Hunters=S
          Location_Prey=N
          team_Prey=2
          Unit_Hunters_10=Locust LCT-1V,Late Pilot,4,5,N,03,04
          Unit_Hunters_2=Atlas AS7-D,Second Pilot,3,4,SE,05,06
          Unit_Prey_1=Locust LCT-1V,Prey Pilot,4,5
          """;

    @Test
    void scenarioLevelKeysAndV1DefaultsAreWritten() throws Exception {
        JsonNode root = convertCleanly(BASICS);

        assertEquals(2, root.get("MMSVersion").asInt());
        assertEquals("Converter Test", root.get("name").asText());
        assertEquals("Two sides", root.get("description").asText());
        assertFalse(root.get("singleplayer").asBoolean(), "V1 is not single player unless it says so");
        assertFalse(root.get("FixedGameOptions").asBoolean(), "V1 shows the game options unless told not to");
        assertFalse(root.get("fixedplanetaryconditions").asBoolean());
        assertEquals("AGoAC Maps/16x17 Grassland 2.board", root.get("map").get("file").asText());
    }

    @Test
    void switchesThatAreOnStayOn() throws Exception {
        JsonNode root = convertCleanly(BASICS + """
              SinglePlayer=true
              FixedGameOptions=on
              FixedPlanetaryConditions=1
              GameOptionsFile=Example_options.xml
              ExternalId=7
              """);

        assertTrue(root.get("singleplayer").asBoolean());
        assertTrue(root.get("FixedGameOptions").asBoolean());
        assertTrue(root.get("fixedplanetaryconditions").asBoolean());
        assertEquals("Example_options.xml", root.get("options").get("file").asText());
        assertEquals(7, root.get("ExternalId").asInt());
    }

    @Test
    void teamsCountUpFromTheLastOneUsed() throws Exception {
        JsonNode factions = convertCleanly(BASICS).get("factions");

        assertEquals("Hunters", factions.get(0).get("name").asText());
        assertEquals(1, factions.get(0).get("team").asInt());
        assertEquals("S", factions.get(0).get("deploy").asText());
        assertEquals(2, factions.get(1).get("team").asInt());
        assertEquals(3, factions.get(2).get("team").asInt(), "no team of its own: one more than the last");
        assertFalse(factions.get(2).has("deploy"));
    }

    @Test
    void capitalizedTeamLinesAreAppliedAndNoted() throws Exception {
        ScenarioConversion conversion = convert(BASICS.replace("team_Prey=2", "Team_Prey=1") + "Team_Allies=1\n");
        JsonNode factions = YAML_MAPPER.readTree(conversion.yaml()).get("factions");

        assertEquals(1, factions.get(1).get("team").asInt(), "the V1 loader would have made this team 2");
        assertEquals(1, factions.get(2).get("team").asInt());
        assertEquals(List.of(NoteKind.TEAM_NOW_APPLIED, NoteKind.TEAM_NOW_APPLIED), kinds(conversion.notes()));
        assertFalse(conversion.notes().getFirst().isHarmless());
    }

    @Test
    void unitsComeInNumberOrderWithCrewAndPosition() throws Exception {
        JsonNode units = convertCleanly(BASICS).get("factions").get(0).get("units");

        assertEquals("Atlas AS7-D", units.get(0).get("fullname").asText(), "unit 2 comes before unit 10");
        assertEquals("Second Pilot", units.get(0).get("crew").get("name").asText());
        assertEquals(3, units.get(0).get("crew").get("gunnery").asInt());
        assertEquals(4, units.get(0).get("crew").get("piloting").asInt());
        assertEquals(5, units.get(0).get("at").get(0).asInt());
        assertEquals(6, units.get(0).get("at").get(1).asInt());
        assertEquals(2, units.get(0).get("facing").asInt(), "SE is facing 2");
        assertEquals("Locust LCT-1V", units.get(1).get("fullname").asText());
    }

    @Test
    void unitWithoutAPositionGetsNone() throws Exception {
        JsonNode preyUnit = convertCleanly(BASICS).get("factions").get(1).get("units").get(0);

        assertFalse(preyUnit.has("at"));
        assertFalse(preyUnit.has("facing"));
    }

    @Test
    void boardGridIsReorderedFromColumnsToRows() throws Exception {
        JsonNode map = convertCleanly(BASICS.replace("Maps=AGoAC Maps/16x17 Grassland 2",
              "Maps=a,rotate:b,c,RANDOM\nBoardWidth=2\nBoardHeight=2\nRandomDirs=dirOne,dirTwo\nBridgeCF=60"))
              .get("map");

        assertEquals(2, map.get("cols").asInt());
        JsonNode boards = map.get("boards");
        // V1 fills column by column: a top left, b below it, c top right, RANDOM below that
        assertEquals("a.board", boards.get(0).get("file").asText());
        assertEquals("c.board", boards.get(1).get("file").asText());
        assertEquals("b.board", boards.get(2).get("file").asText());
        assertEquals("rotate", boards.get(2).get("modify").asText());
        assertEquals("dirOne", boards.get(3).get("random").get(0).asText());
        assertEquals("dirTwo", boards.get(3).get("random").get(1).asText());
        assertEquals(60, boards.get(0).get("bridgecf").asInt());
        assertEquals(60, boards.get(3).get("bridgecf").asInt());
    }

    @Test
    void missingBoardsBecomeRandomBoardsFromTheBoardsFolder() throws Exception {
        JsonNode map = convertCleanly(BASICS.replace("Maps=AGoAC Maps/16x17 Grassland 2", "Maps=a\nBoardWidth=2"))
              .get("map");

        assertEquals("a.board", map.get("boards").get(0).get("file").asText());
        assertEquals("", map.get("boards").get(1).get("random").get(0).asText());
    }

    @Test
    void factionCamoAndMinefieldsAreCarried() throws Exception {
        JsonNode hunters = convertCleanly(BASICS + """
              Camo_Hunters=Clans/Wolf,Alpha Galaxy.jpg
              Minefields_Hunters=2,0,1
              """).get("factions").get(0);

        assertEquals("Clans/Wolf/Alpha Galaxy.jpg", hunters.get("camo").asText());
        assertEquals(2, hunters.get("minefields").get("conventional").asInt());
        assertEquals(0, hunters.get("minefields").get("command").asInt());
        assertEquals(1, hunters.get("minefields").get("vibra").asInt());
    }

    @Test
    void unitDamageCritsAndAmmoUseLocationNames() throws Exception {
        ScenarioConversion conversion = convert(BASICS + """
              Unit_Hunters_2_Damage=2
              Unit_Hunters_2_Damage=1
              Unit_Hunters_2_DamageSpecific=N3:10,R1:4,I5:0
              Unit_Hunters_2_CritHit=3:2
              Unit_Hunters_2_SetAmmoTo=3:9-2
              Unit_Hunters_2_SetAmmoType=3:9-IS Ammo LRM-20 Swarm
              """);
        JsonNode atlas = YAML_MAPPER.readTree(conversion.yaml()).get("factions").get(0).get("units").get(0);

        assertEquals(15, atlas.get("damagepoints").asInt(), "three hits of 5 points");
        assertEquals(10, atlas.get("remaining").get("armor").get("LT").asInt());
        assertEquals(4, atlas.get("remaining").get("armor").get("CTR").asInt());
        assertEquals(0, atlas.get("remaining").get("internal").get("LA").asInt());
        assertEquals(2, atlas.get("crits").get("LT").get(0).asInt());
        JsonNode ammoSlot = atlas.get("ammo").get("LT").get(0);
        assertEquals(1, atlas.get("ammo").get("LT").size(), "shots and type share one entry");
        assertEquals(9, ammoSlot.get("slot").asInt());
        assertEquals(2, ammoSlot.get("shots").asInt());
        assertEquals("IS Ammo LRM-20 Swarm", ammoSlot.get("type").asText());
        assertEquals(List.of(NoteKind.LOCATION_NOT_DESTROYED), kinds(conversion.notes()));
    }

    @Test
    void slotsTheV1LoaderSkipsAreLeftOutWithANote() throws Exception {
        // LT slot 1 of an Atlas holds an LRM 20, not ammo; slot 40 does not exist
        ScenarioConversion conversion = convert(BASICS + """
              Unit_Hunters_2_SetAmmoTo=3:1-2
              Unit_Hunters_2_CritHit=3:40
              """);
        JsonNode atlas = YAML_MAPPER.readTree(conversion.yaml()).get("factions").get(0).get("units").get(0);

        assertFalse(atlas.has("ammo"));
        assertFalse(atlas.has("crits"));
        assertEquals(List.of(NoteKind.BAD_VALUE, NoteKind.BAD_VALUE), kinds(conversion.notes()));
    }

    @Test
    void battleArmorTroopersSetToZeroAreDead() throws Exception {
        JsonNode elementals = convertCleanly(BASICS + """
              Unit_Prey_2=Elemental Battle Armor [Laser](Sqd5),Point Commander,4,5
              Unit_Prey_2_DamageSpecific=N1:0,N2:6
              """).get("factions").get(1).get("units").get(1);

        assertEquals(0, elementals.get("remaining").get("armor").elements().next().asInt());
        assertEquals(0, elementals.get("remaining").get("internal").elements().next().asInt());
        assertEquals(2, elementals.get("remaining").get("armor").size());
        assertEquals(1, elementals.get("remaining").get("internal").size());
    }

    @Test
    void crewAndUnitFlagsAreCarried() throws Exception {
        JsonNode atlas = convertCleanly(BASICS + """
              Unit_Hunters_2_PilotHits=7
              Unit_Hunters_2_Advantages=dodge_maneuver edge:3
              Unit_Hunters_2_Advantages=edge_when_tac:false
              Unit_Hunters_2_AutoEject=false
              Unit_Hunters_2_Commander=true
              Unit_Hunters_2_Camo=Clans/Wolf/,Alpha Galaxy.jpg
              """).get("factions").get(0).get("units").get(0);

        assertEquals(5, atlas.get("crew").get("hits").asInt(), "V1 caps pilot hits at 5");
        JsonNode abilities = atlas.get("crew").get("abilities");
        assertEquals("dodge_maneuver", abilities.get(0).asText());
        assertEquals(3, abilities.get(1).get("edge").asInt());
        assertFalse(abilities.get(2).get("edge_when_tac").asBoolean());
        assertFalse(atlas.get("autoeject").asBoolean());
        assertTrue(atlas.get("commander").asBoolean());
        assertEquals("Clans/Wolf/Alpha Galaxy.jpg", atlas.get("camo").asText());
    }

    @Test
    void lateArrivalLosesItsStartHexAsInV1() throws Exception {
        ScenarioConversion conversion = convert(BASICS + "Unit_Hunters_2_DeploymentRound=3\n");
        JsonNode atlas = YAML_MAPPER.readTree(conversion.yaml()).get("factions").get(0).get("units").get(0);

        assertEquals(3, atlas.get("deploymentround").asInt());
        assertFalse(atlas.has("at"));
        assertEquals(List.of(NoteKind.START_HEX_DROPPED), kinds(conversion.notes()));
        assertTrue(conversion.notes().getFirst().isHarmless());
    }

    @Test
    void planetaryConditionNumbersBecomeWords() throws Exception {
        ScenarioConversion conversion = convert(BASICS + """
              PlanetaryConditionsTemperature=-30
              PlanetaryConditionsGravity=1.2
              PlanetaryConditionsWind=2
              PlanetaryConditionsWindDir=3
              PlanetaryConditionsWeather=1
              PlanetaryConditionsFog=2
              PlanetaryConditionsAtmosphere=2
              PlanetaryConditionsLight=3
              PlanetaryConditionsEMI=true
              PlanetaryConditionsWindShiftingDir=true
              PlanetaryConditionsWindShiftingStr=true
              """);
        JsonNode conditions = YAML_MAPPER.readTree(conversion.yaml()).get("planetaryconditions");

        assertEquals(-30, conditions.get("temperature").asInt());
        assertEquals(1.2, conditions.get("gravity").asDouble(), 0.001);
        assertEquals("moderate gale", conditions.get("wind").get("strength").asText());
        assertEquals("N", conditions.get("wind").get("direction").asText(), "wind direction 3 is north");
        assertTrue(conditions.get("wind").get("shifting").asBoolean());
        assertEquals("light rain", conditions.get("weather").asText());
        assertEquals("heavy", conditions.get("fog").asText());
        assertEquals("thin", conditions.get("pressure").asText());
        assertTrue(conditions.get("emi").asBoolean());
        assertFalse(conditions.has("light"), "V2 has no word for glare");
        assertEquals(List.of(NoteKind.VALUE_NOT_IN_V2, NoteKind.NOT_IN_V2), kinds(conversion.notes()));
    }

    @Test
    void keysTheV1LoaderNeverReadAreNoted() throws Exception {
        ScenarioConversion conversion = convert(BASICS + """
              Unit_Hunters_2_camo=Clans/Wolf/,Alpha Galaxy.jpg
              Location=N
              a line without a value
              """);

        assertEquals(List.of(NoteKind.LINE_WITHOUT_VALUE, NoteKind.IGNORED_BY_V1, NoteKind.UNKNOWN_KEY),
              kinds(conversion.notes()));
        for (Note note : conversion.notes()) {
            assertTrue(note.isHarmless(), note.toString());
        }
    }

    @Test
    void factionNamesThatStartAlikeKeepTheirOwnUnits() throws Exception {
        JsonNode factions = convertCleanly("""
              MMSVersion=1
              Name=Alike
              Description=Two factions whose names start the same
              Maps=a
              Factions=Jade_Falcon,Jade_Falcon_ToP
              Unit_Jade_Falcon_1=Atlas AS7-D,First,4,5
              Unit_Jade_Falcon_ToP_1=Locust LCT-1V,Second,4,5
              Unit_Jade_Falcon_ToP_1_Damage=2
              """).get("factions");

        assertEquals(1, factions.get(0).get("units").size());
        assertEquals("Atlas AS7-D", factions.get(0).get("units").get(0).get("fullname").asText());
        assertEquals(1, factions.get(1).get("units").size());
        assertEquals(10, factions.get(1).get("units").get(0).get("damagepoints").asInt());
    }

    @Test
    void unitThatCannotBeLoadedLosesItsLocationDataWithANote() throws Exception {
        ScenarioConversion conversion = ScenarioV1Converter.convert(lines(BASICS + "Unit_Hunters_2_CritHit=3:2\n"),
              fullName -> null);
        JsonNode atlas = YAML_MAPPER.readTree(conversion.yaml()).get("factions").get(0).get("units").get(0);

        assertFalse(atlas.has("crits"));
        assertEquals(List.of(NoteKind.UNIT_NOT_FOUND), kinds(conversion.notes()));
        assertFalse(conversion.notes().getFirst().isHarmless());
    }

    @Test
    void convertedTextOpensInTheEditor() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(convert(BASICS).yaml());

        assertEquals("Converter Test", document.getName());
        assertEquals(3, document.getFactions().size());
        assertEquals(new HexPosition(5, 6), document.getFactions().getFirst().getUnits().getFirst().getPosition());
    }

    private JsonNode convertCleanly(String v1Text) throws Exception {
        ScenarioConversion conversion = convert(v1Text);
        assertEquals(List.of(), conversion.notes());
        return YAML_MAPPER.readTree(conversion.yaml());
    }

    private ScenarioConversion convert(String v1Text) {
        return ScenarioV1Converter.convert(lines(v1Text), ScenarioV1ConverterTest::loadUnit);
    }

    private static List<String> lines(String v1Text) {
        List<String> lines = new ArrayList<>();
        for (String line : v1Text.split("\n")) {
            if (!line.isBlank()) {
                lines.add(line);
            }
        }
        return lines;
    }

    private static Entity loadUnit(String fullName) {
        MekSummary summary = MekSummaryCache.getInstance().getMek(fullName);
        try {
            return new MekFileParser(summary.getSourceFile(), summary.getEntryName()).getEntity();
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot load " + fullName, exception);
        }
    }

    private static List<NoteKind> kinds(List<Note> notes) {
        List<NoteKind> kinds = new ArrayList<>();
        for (Note note : notes) {
            kinds.add(note.kind());
        }
        return kinds;
    }
}
