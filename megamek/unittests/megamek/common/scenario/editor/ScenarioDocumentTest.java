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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

/**
 * The editor keeps a scenario as its YAML tree and changes single keys. Keys it does not handle must survive a save
 * unchanged, and the saved text must read back as the same tree.
 */
class ScenarioDocumentTest {

    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());

    /** A file using keys the stage 1 editor does not handle: damage, crew, objectives, end triggers, transports. */
    private static final String HAND_WRITTEN = """
          # A comment the YAML reader drops
          MMSVersion: 2
          name: Test - Round Trip
          description: >
            Two lines of text
            folded into one.
          map: AGoAC Maps/16x17 Grassland 2.board
          end:
            - trigger:
                type: roundend
                round: 8
          factions:
            - name: Command Lance
              team: 1
              deploy: S
              units:
                - fullname: Atlas AS7-D
                  id: 101
                  at: [ 8, 16 ]
                  facing: 0
                  damage: moderate
                  crew:
                    name: Cpt. Test Ace
                    edge: 3
                    abilities:
                      - dodge_maneuver
                      - weapon_specialist: Medium Laser
            - name: Raiders
              team: 2
              deploy:
                edge: N
                offset: 2
              objectives:
                - name: Woods Crossing
                  at: [ 8, 9 ]
                  vp: 3
              units:
                - fullname: Locust LCT-1V
                  id: 205
                  at:
                    x: 10
                    y: 2
                    board: 0
                  status: shutdown
          transports:
            104: 105
          """;

    @Test
    void savingWithoutChangesKeepsEveryKey() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);

        assertEquals(YAML_MAPPER.readTree(HAND_WRITTEN), YAML_MAPPER.readTree(document.toYaml()));
    }

    @Test
    void changingOneKeyLeavesTheOthersAlone() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);
        ScenarioUnit atlas = document.getFactions().getFirst().getUnits().getFirst();
        atlas.setFacing(3);

        JsonNode expected = YAML_MAPPER.readTree(HAND_WRITTEN);
        ((ObjectNode) expected.get("factions").get(0).get("units").get(0))
              .put("facing", 3);
        assertEquals(expected, YAML_MAPPER.readTree(document.toYaml()));
    }

    @Test
    void shortListsAreWrittenOnOneLine() throws Exception {
        String yaml = ScenarioDocument.fromYaml(HAND_WRITTEN).toYaml();

        assertTrue(yaml.contains("at: [8, 16]"), yaml);
        assertTrue(yaml.contains("  - name: Command Lance"), yaml);
    }

    @Test
    void textWithLineBreaksIsWrittenAsABlock() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);
        document.setDescription("First line\nSecond line");

        String yaml = document.toYaml();
        assertTrue(yaml.contains("description: |-\n  First line\n  Second line"), yaml);
        assertEquals("First line\nSecond line", ScenarioDocument.fromYaml(yaml).getDescription());
    }

    @Test
    void commentLinesAreCounted() throws Exception {
        assertEquals(1, ScenarioDocument.fromYaml(HAND_WRITTEN).getCommentLineCount());
        assertEquals(0, ScenarioDocument.createNew().getCommentLineCount());
    }

    @Test
    void onlyVersionTwoFilesOpen() {
        assertThrows(ScenarioEditorException.class, () -> ScenarioDocument.fromYaml("MMSVersion: 1\nname: Old\n"));
        assertThrows(ScenarioEditorException.class, () -> ScenarioDocument.fromYaml("MMSVersion=1\nName=Old\n"));
        assertThrows(ScenarioEditorException.class, () -> ScenarioDocument.fromYaml("name: [unclosed\n"));
    }

    @Test
    void newScenarioReadsBackTheSame() throws Exception {
        ScenarioDocument document = ScenarioDocument.createNew();
        document.setMapFile("AGoAC Maps/16x17 Grassland 2.board");
        ScenarioFaction faction = document.addFaction("Command Lance");
        faction.addUnit("Atlas AS7-D", document.nextFreeUnitId());

        ScenarioDocument reread = ScenarioDocument.fromYaml(document.toYaml());
        assertEquals("New Scenario", reread.getName());
        assertEquals("AGoAC Maps/16x17 Grassland 2.board", reread.getMapFile());
        assertEquals("Atlas AS7-D", reread.getFactions().getFirst().getUnits().getFirst().getFullName());
        assertEquals(1, reread.getFactions().getFirst().getUnits().getFirst().getId());
    }

    @Test
    void newFactionsGetTheirOwnTeam() {
        ScenarioDocument document = ScenarioDocument.createNew();

        assertEquals(1, document.addFaction("First").getTeam());
        assertEquals(2, document.addFaction("Second").getTeam());
    }

    @Test
    void positionKeepsTheLongFormAndItsBoard() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);
        ScenarioUnit locust = document.getFactions().get(1).getUnits().getFirst();
        assertEquals(new HexPosition(10, 2), locust.getPosition());

        locust.setPosition(new HexPosition(11, 3));

        JsonNode atNode = YAML_MAPPER.readTree(document.toYaml()).get("factions").get(1).get("units").get(0).get("at");
        assertEquals(11, atNode.get("x").asInt());
        assertEquals(3, atNode.get("y").asInt());
        assertEquals(0, atNode.get("board").asInt());
    }

    @Test
    void positionCanBeRemoved() throws Exception {
        ScenarioUnit atlas = ScenarioDocument.fromYaml(HAND_WRITTEN).getFactions().getFirst().getUnits().getFirst();
        atlas.setPosition(null);

        assertNull(atlas.getPosition());
    }

    @Test
    void statusReadsASingleWordAndWritesAList() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);
        ScenarioUnit locust = document.getFactions().get(1).getUnits().getFirst();
        assertEquals(EnumSet.of(ScenarioUnit.Status.SHUTDOWN), locust.getStatus());

        locust.setStatus(EnumSet.of(ScenarioUnit.Status.PRONE, ScenarioUnit.Status.HIDDEN));

        assertTrue(document.toYaml().contains("status: [prone, hidden]"), document.toYaml());
        locust.setStatus(Set.of());
        assertFalse(document.toYaml().contains("status"));
    }

    @Test
    void damageLevelIsReadSetAndRemoved() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);
        ScenarioUnit atlas = document.getFactions().getFirst().getUnits().getFirst();
        assertEquals(ScenarioUnit.DamageLevel.MODERATE, atlas.getDamageLevel());

        atlas.setDamageLevel(ScenarioUnit.DamageLevel.RANDOM);
        assertTrue(document.toYaml().contains("damage: random"), document.toYaml());

        atlas.setDamageLevel(null);
        assertNull(atlas.getDamageLevel());
        assertFalse(document.toYaml().contains("damage:"));
    }

    @Test
    void deploymentRoundZeroMeansFromTheStart() throws Exception {
        ScenarioUnit atlas = ScenarioDocument.fromYaml(HAND_WRITTEN).getFactions().getFirst().getUnits().getFirst();
        atlas.setDeploymentRound(2);
        assertEquals(2, atlas.getDeploymentRound());

        atlas.setDeploymentRound(0);
        assertEquals(0, atlas.getDeploymentRound());
    }

    @Test
    void deployEdgeKeepsTheOffset() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);
        ScenarioFaction raiders = document.getFactions().get(1);
        assertEquals("N", raiders.getDeployEdge());

        raiders.setDeployEdge("NE");

        JsonNode deployNode = YAML_MAPPER.readTree(document.toYaml()).get("factions").get(1).get("deploy");
        assertEquals("NE", deployNode.get("edge").asText());
        assertEquals(2, deployNode.get("offset").asInt());
    }

    @Test
    void deploymentAreaCannotBeEditedAsAnEdge() throws Exception {
        ScenarioFaction faction = ScenarioDocument.fromYaml("""
              MMSVersion: 2
              name: Area
              factions:
                - name: Raiders
                  deploy:
                    area:
                      circle:
                        center: [ 5, 5 ]
                        radius: 2
              """).getFactions().getFirst();

        assertFalse(faction.isDeployEdgeEditable());
        assertThrows(IllegalStateException.class, () -> faction.setDeployEdge("N"));
    }

    @Test
    void duplicateKeepsEveryKeyAndTakesANewId() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);
        ScenarioFaction commandLance = document.getFactions().getFirst();
        ScenarioUnit atlas = commandLance.getUnits().getFirst();

        ScenarioUnit copy = commandLance.duplicateUnit(atlas, document.nextFreeUnitId());

        List<ScenarioUnit> units = commandLance.getUnits();
        assertEquals(2, units.size());
        assertEquals(copy, units.get(1));
        assertEquals(206, copy.getId());
        assertEquals("Atlas AS7-D", copy.getFullName());
        assertEquals(new HexPosition(8, 16), copy.getPosition());
    }

    @Test
    void removingAUnitOrFactionTakesOnlyThatOne() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml(HAND_WRITTEN);
        ScenarioFaction raiders = document.getFactions().get(1);
        raiders.removeUnit(raiders.getUnits().getFirst());
        assertTrue(raiders.getUnits().isEmpty());

        document.removeFaction(raiders);
        assertEquals(1, document.getFactions().size());
        assertEquals("Command Lance", document.getFactions().getFirst().getName());
    }

    @Test
    void mapWithBoardChangesIsNotEditableAsAFile() throws Exception {
        ScenarioDocument document = ScenarioDocument.fromYaml("""
              MMSVersion: 2
              name: Map
              map:
                file: AGoAC Maps/16x17 Grassland 2.board
                postprocess:
                  - type: settheme
                    theme: snow
              """);

        assertFalse(document.isMapFileEditable());
        assertEquals("AGoAC Maps/16x17 Grassland 2.board", document.getMapFile());
    }

    @Test
    void hexNumbersParseAndPrint() {
        assertEquals(new HexPosition(8, 16), HexPosition.parse("0816"));
        assertEquals(new HexPosition(12, 3), HexPosition.parse(" 1203 "));
        assertEquals(new HexPosition(105, 7), HexPosition.parse("105007"));
        assertNull(HexPosition.parse("816"));
        assertNull(HexPosition.parse("08a6"));
        assertNull(HexPosition.parse("0016"));
        assertEquals("0816", new HexPosition(8, 16).hexNumber());
        assertEquals("105007", new HexPosition(105, 7).hexNumber());
    }
}
