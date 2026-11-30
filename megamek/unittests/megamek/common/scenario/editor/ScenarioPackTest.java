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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import megamek.common.scenario.editor.ScenarioProblem.Kind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A scenario pack must hold the scenario and exactly the files it needs from its folder, unpack into a scenario that
 * loads, and never write outside the folder it is unpacked into.
 */
class ScenarioPackTest {

    private static final File TEST_BOARD = new File("testresources/data/scenarios/test_setups/testiceonwater.board");

    @TempDir
    Path tempDir;

    @Test
    void packHoldsTheScenarioAndOnlyTheFilesItNames() throws Exception {
        File scenario = scenarioWithItsBoard(tempDir.resolve("source"));
        Files.writeString(tempDir.resolve("source/notes.txt"), "not part of the scenario");
        File pack = tempDir.resolve("Bridge.zip").toFile();

        List<String> packed = ScenarioPack.pack(scenario, pack);

        assertEquals(List.of("Bridge.mms", TEST_BOARD.getName()), packed);
    }

    @Test
    void unpackedPackLoadsAsAScenario() throws Exception {
        File pack = tempDir.resolve("Bridge.zip").toFile();
        ScenarioPack.pack(scenarioWithItsBoard(tempDir.resolve("source")), pack);
        File target = tempDir.resolve("unpacked").toFile();

        File unpacked = ScenarioPack.unpack(pack, target);

        assertEquals("Bridge.mms", unpacked.getName());
        assertTrue(new File(target, TEST_BOARD.getName()).isFile());
        ScenarioProblem result = ScenarioChecker.loadCheck(ScenarioDocument.load(unpacked), target);
        assertEquals(Kind.LOADS, result.kind(), String.valueOf(result.arguments()));
    }

    @Test
    void packThatNamesAFileOutsideItsFolderIsRefused() throws Exception {
        File pack = tempDir.resolve("evil.zip").toFile();
        writeZip(pack, "../escaped.mms", "MMSVersion: 2");

        assertThrows(IOException.class, () -> ScenarioPack.unpack(pack, tempDir.resolve("unpacked").toFile()));
        assertFalse(Files.exists(tempDir.resolve("escaped.mms")));
    }

    @Test
    void packWithNoScenarioIsRefused() throws Exception {
        File pack = tempDir.resolve("empty.zip").toFile();
        writeZip(pack, "readme.txt", "nothing here");

        IOException exception = assertThrows(IOException.class,
              () -> ScenarioPack.unpack(pack, tempDir.resolve("unpacked").toFile()));
        assertTrue(exception.getMessage().contains("no scenario"), exception.getMessage());
    }

    @Test
    void fileNamesInListsThatAreNotFileKeysAreNotTakenForFiles() throws Exception {
        Path folder = tempDir.resolve("source");
        File scenario = scenarioWithItsBoard(folder);
        Files.writeString(folder.resolve("double_blind"), "a file named like a game option");
        ScenarioDocument document = ScenarioDocument.fromYaml(Files.readString(scenario.toPath())
              + "options:\n  on: [ double_blind ]\n");

        assertEquals(List.of(TEST_BOARD.getName()), document.filesBesideTheScenario(folder.toFile()));
    }

    private static File scenarioWithItsBoard(Path folder) throws IOException {
        Files.createDirectories(folder);
        Files.copy(TEST_BOARD.toPath(), folder.resolve(TEST_BOARD.getName()));
        File scenario = folder.resolve("Bridge.mms").toFile();
        Files.writeString(scenario.toPath(), """
              MMSVersion: 2
              name: Bridge
              map: %s
              factions:
              - name: Defenders
                units:
                - fullname: Atlas AS7-D
                  id: 1
              - name: Raiders
                units:
                - fullname: Locust LCT-1V
                  id: 2
              """.formatted(TEST_BOARD.getName()));
        return scenario;
    }

    private static void writeZip(File zipFile, String entryName, String content) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(zipFile.toPath()))) {
            zip.putNextEntry(new ZipEntry(entryName));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }
}
