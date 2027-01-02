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
package megamek.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

import megamek.common.scenario.ScenarioSummary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScenarioFilesTest {

    @TempDir
    File directory;

    private File create(String name) throws IOException {
        File file = new File(directory, name);
        assertTrue(file.getParentFile().isDirectory() || file.getParentFile().mkdirs());
        assertTrue(file.createNewFile());
        // lookups return canonical files; temp directories can sit behind a link (e.g. /var on macOS)
        return file.getCanonicalFile();
    }

    @Test
    void aScenarioIsFoundWithItsFolderAndWithoutTheExtension() throws IOException {
        File scenario = create("Kell Hounds/Boom/LoweringTheBoom.mms");

        ScenarioFiles.Lookup lookup = ScenarioFiles.find(directory, "Kell Hounds/Boom/LoweringTheBoom");

        assertEquals(ScenarioFiles.Status.FOUND, lookup.status());
        assertEquals(scenario, lookup.file().getCanonicalFile());
    }

    @Test
    void aNameWithoutFolderIsSearchedForInAllFoldersIgnoringCase() throws IOException {
        File scenario = create("Kell Hounds/Boom/LoweringTheBoom.mms");

        ScenarioFiles.Lookup lookup = ScenarioFiles.find(directory, "loweringtheboom");

        assertEquals(ScenarioFiles.Status.FOUND, lookup.status());
        assertEquals(scenario, lookup.file().getCanonicalFile());
    }

    @Test
    void aNameFoundInSeveralFoldersIsAmbiguous() throws IOException {
        create("A/Duel.mms");
        create("B/Duel.mms");

        ScenarioFiles.Lookup lookup = ScenarioFiles.find(directory, "Duel");

        assertEquals(ScenarioFiles.Status.AMBIGUOUS, lookup.status());
        assertEquals(List.of("A/Duel.mms", "B/Duel.mms"), lookup.matches());
    }

    @Test
    void missingAndOutsideNamesAreReported() throws IOException {
        create("Duel.mms");

        assertEquals(ScenarioFiles.Status.NOT_FOUND, ScenarioFiles.find(directory, "Nothing").status());
        assertEquals(ScenarioFiles.Status.NOT_FOUND, ScenarioFiles.find(directory, "A/Duel").status());
        assertEquals(ScenarioFiles.Status.OUTSIDE_DIRECTORY, ScenarioFiles.find(directory, "../Duel").status());
    }

    @Test
    void listingShowsOnlyScenarios() throws IOException {
        create("b.mms");
        create("A.MMS");
        create("readme.txt");

        assertEquals(List.of("A.MMS", "b.mms"), ScenarioFiles.list(directory));
    }

    private void write(String name, String content) throws IOException {
        File file = new File(directory, name);
        assertTrue(file.getParentFile().isDirectory() || file.getParentFile().mkdirs());
        Files.writeString(file.toPath(), content);
    }

    @Test
    void theScenarioChooserListGivesEachTotalWarfareScenarioWithItsFolderTitleAndDescription() throws IOException {
        write("Kell Hounds/Boom/LoweringTheBoom.mms",
              "MMSVersion: 2\nname: Lowering the Boom\ndescription: A raid on a depot.\n");
        write("Basic.mms", "MMSVersion: 2\nname: Basic Duel\ndescription: Two units.\n");
        write("Strategic/Big.mms", "MMSVersion: 2\nname: Big\ndescription: Too big.\ngametype: SBF\n");
        write("Broken.mms", "no version here\n");
        write("readme.txt", "not a scenario\n");

        List<ScenarioSummary> scenarios = ScenarioFiles.describeAll(directory);

        assertEquals(List.of(new ScenarioSummary("Basic.mms", "Basic Duel", "Two units."),
              new ScenarioSummary("Kell Hounds/Boom/LoweringTheBoom.mms", "Lowering the Boom",
                    "A raid on a depot.")), scenarios);
    }

    @Test
    void theScenarioChooserListIsEmptyForAMissingDirectory() {
        assertEquals(List.of(), ScenarioFiles.describeAll(new File(directory, "missing")));
    }
}
