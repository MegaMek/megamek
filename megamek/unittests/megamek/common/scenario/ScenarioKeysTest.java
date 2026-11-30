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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import megamek.common.scenario.ScenarioKeyChecker.UnknownKey;
import megamek.common.scenario.ScenarioKeys.Key;
import megamek.common.scenario.ScenarioKeys.Section;
import org.junit.jupiter.api.Test;

/**
 * The key list must match what scenario files use, and the unknown-key check must name typos without raising false
 * alarms.
 */
class ScenarioKeysTest {

    private static final ObjectMapper YAML = new ObjectMapper(new YAMLFactory());
    private static final Path TEST_SCENARIOS = Path.of("testresources");
    private static final Path KEY_REFERENCE = Path.of("docs/Customization/Scenarios/ScenarioV2 Keys.md");

    private static final String WELL_FORMED = """
          MMSVersion: 2
          name: Keys
          map:
            cols: 2
            boards:
            - file: a.board
            - file: b.board
              modify: rotate
          options:
            on: [ double_blind ]
          planetaryconditions:
            light: dusk
            wind:
              strength: storm
          factions:
          - name: Defenders
            deploy:
              edge: S
              offset: 2
            bot:
              ai: caspar
              forcedwithdraw: false
            objectives:
            - name: Depot
              at: [ 8, 14 ]
              controlRadius: 1
            units:
            - fullname: Atlas AS7-D
              at: { x: 3, y: 4 }
              crew:
                name: Sgt. Adaeze Okonkwo
                gunnery: 3
              remaining:
                armor: { CT: 20 }
              crits:
                AnyWordHere: [ 1 ]
          messages:
          - anything: goes
            in: here
          """;

    @Test
    void wellFormedScenarioHasNoUnknownKeys() throws Exception {
        assertEquals(List.of(), ScenarioKeyChecker.findUnknownKeys(YAML.readTree(WELL_FORMED)));
    }

    @Test
    void typoIsNamedWithItsPlaceAndTheKeyThatWasMeant() throws Exception {
        JsonNode scenario = YAML.readTree(WELL_FORMED.replace("forcedwithdraw: false", "forcedwithdrawal: false"));

        List<UnknownKey> unknownKeys = ScenarioKeyChecker.findUnknownKeys(scenario);

        assertEquals(1, unknownKeys.size());
        assertEquals("factions[0].bot.forcedwithdrawal", unknownKeys.getFirst().location());
        assertEquals(Section.BOT, unknownKeys.getFirst().section());
        assertEquals("forcedwithdraw", unknownKeys.getFirst().suggestion());
    }

    @Test
    void wrongCaseIsAnUnknownKeyBecauseTheLoaderReadsExactNames() throws Exception {
        JsonNode scenario = YAML.readTree(WELL_FORMED.replace("controlRadius: 1", "controlradius: 1"));

        List<UnknownKey> unknownKeys = ScenarioKeyChecker.findUnknownKeys(scenario);

        assertEquals("factions[0].objectives[0].controlradius", unknownKeys.getFirst().location());
        assertEquals("controlRadius", unknownKeys.getFirst().suggestion());
    }

    @Test
    void keysWrittenInAnotherCaseAreRenamedSoTheLoaderReadsThem() throws Exception {
        JsonNode scenario = YAML.readTree(WELL_FORMED.replace("controlRadius: 1", "controlradius: 1")
              .replace("forcedwithdraw: false", "ForcedWithdraw: false"));

        List<String> renamed = ScenarioKeyChecker.fixKeyCase(scenario);

        assertEquals(List.of("factions[0].bot.ForcedWithdraw -> forcedwithdraw",
              "factions[0].objectives[0].controlradius -> controlRadius"), renamed);
        assertEquals(1, scenario.get("factions").get(0).get("objectives").get(0).get("controlRadius").asInt());
        assertEquals(List.of(), ScenarioKeyChecker.findUnknownKeys(scenario));
    }

    @Test
    void keyInAnotherCaseIsLeftAloneWhenTheProperOneIsThereToo() throws Exception {
        JsonNode scenario = YAML.readTree(WELL_FORMED.replace("controlRadius: 1", "controlRadius: 1\n"
              + "    controlradius: 2"));

        assertEquals(List.of(), ScenarioKeyChecker.fixKeyCase(scenario));
        assertEquals(1, scenario.get("factions").get(0).get("objectives").get(0).get("controlRadius").asInt());
    }

    @Test
    void keyInTheWrongBlockIsUnknownThere() throws Exception {
        JsonNode scenario = YAML.readTree(WELL_FORMED.replace("- name: Defenders", "- name: Defenders\n"
              + "  facing: 3"));

        List<UnknownKey> unknownKeys = ScenarioKeyChecker.findUnknownKeys(scenario);

        assertEquals("factions[0].facing", unknownKeys.getFirst().location());
    }

    @Test
    void keyNothingLikeAnyOtherGetsNoSuggestion() throws Exception {
        JsonNode scenario = YAML.readTree(WELL_FORMED + "boardrows: 2\n");

        List<UnknownKey> unknownKeys = ScenarioKeyChecker.findUnknownKeys(scenario);

        assertEquals("boardrows", unknownKeys.getFirst().location());
        assertNull(unknownKeys.getFirst().suggestion());
    }

    @Test
    void unitsOfOtherGameTypesAreNotChecked() throws Exception {
        JsonNode scenario = YAML.readTree("""
              MMSVersion: 2
              name: Alpha Strike
              gametype: AS
              map: a.board
              factions:
              - name: Side
                units:
                - fullname: Atlas AS7-D
                  skill: 4
                  anythingElse: 1
              """);

        assertEquals(List.of(), ScenarioKeyChecker.findUnknownKeys(scenario));
    }

    @Test
    void everyKeyIsListedOnceWithAMeaning() {
        Set<String> seen = new HashSet<>();
        for (Key key : ScenarioKeys.all()) {
            assertTrue(seen.add(key.section() + "/" + key.name()), key.name() + " is listed twice");
            assertTrue(key.meaning().endsWith("."), key.name() + " needs a meaning that is a sentence");
            assertNotNull(ScenarioKeys.find(key.section(), key.name()));
        }
        for (Section section : Section.values()) {
            assertTrue(!ScenarioKeys.in(section).isEmpty(), section + " has no keys");
        }
    }

    /** The scenarios in the test resources are loaded by other tests; none may use a key the list lacks. */
    @Test
    void scenariosInTheTestResourcesUseOnlyKnownKeys() throws Exception {
        List<String> found = new ArrayList<>();
        int filesChecked = 0;
        for (Path file : scenarioFiles(TEST_SCENARIOS)) {
            String text = Files.readString(file);
            if (text.contains("MMSVersion: 2")) {
                filesChecked++;
                for (UnknownKey unknownKey : ScenarioKeyChecker.findUnknownKeys(YAML.readTree(text))) {
                    found.add(file + ": " + unknownKey.location());
                }
            }
        }

        assertTrue(filesChecked > 0, "no V2 scenario was found under " + TEST_SCENARIOS.toAbsolutePath());
        assertEquals(List.of(), found, "either a typo in a test scenario, or a key missing from ScenarioKeys");
    }

    @Test
    void keyReferenceInTheDocsIsWrittenFromTheList() throws Exception {
        String expected = ScenarioKeyReference.toMarkdown();
        String inTheDocs = Files.exists(KEY_REFERENCE)
              ? Files.readString(KEY_REFERENCE).replace("\r\n", "\n") : "";

        assertEquals(expected, inTheDocs, "The key reference is out of date. Write it again with "
              + "ScenarioKeyReference.toMarkdown() to " + KEY_REFERENCE);
    }

    private static List<Path> scenarioFiles(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(file -> file.toString().endsWith(".mms")).sorted().toList();
        }
    }
}
