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
package megamek.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveGameFilesTest {

    @TempDir
    File directory;

    private File create(String name) throws IOException {
        File file = new File(directory, name);
        assertTrue(file.createNewFile());
        return file;
    }

    @Test
    void aNameWithoutExtensionFindsTheCompressedSave() throws IOException {
        File save = create("campaign.sav.gz");

        assertEquals(save, SaveGameFiles.find(directory, "campaign"));
    }

    @Test
    void aNameWithoutExtensionFindsAnUncompressedSave() throws IOException {
        File save = create("campaign.sav");

        assertEquals(save, SaveGameFiles.find(directory, "campaign"));
    }

    @Test
    void anUncompressedSaveIsFoundByItsFullName() throws IOException {
        File save = create("campaign.sav");

        assertEquals(save, SaveGameFiles.find(directory, "campaign.sav"));
    }

    @Test
    void aSavNameFallsBackToTheCompressedTwin() throws IOException {
        File save = create("campaign.sav.gz");

        assertEquals(save, SaveGameFiles.find(directory, "campaign.sav"));
    }

    @Test
    void theFullCompressedNameIsFound() throws IOException {
        File save = create("campaign.sav.gz");

        assertEquals(save, SaveGameFiles.find(directory, "campaign.sav.gz"));
    }

    @Test
    void aMissingSaveIsNotFound() {
        assertNull(SaveGameFiles.find(directory, "campaign"));
    }

    @Test
    void namesWithAFolderAreNotPlainFileNames() {
        assertFalse(SaveGameFiles.isPlainFileName("../campaign"));
        assertFalse(SaveGameFiles.isPlainFileName("other/campaign"));
        assertFalse(SaveGameFiles.isPlainFileName("other\\campaign"));
        assertFalse(SaveGameFiles.isPlainFileName(" "));
        assertTrue(SaveGameFiles.isPlainFileName("my campaign.sav.gz"));
    }

    @Test
    void listingShowsOnlySavesSortedIgnoringCase() throws IOException {
        create("zulu.sav.gz");
        create("Alpha.sav");
        create("notes.txt");
        assertTrue(new File(directory, "folder.sav").mkdir());

        assertEquals(List.of("Alpha.sav", "zulu.sav.gz"), SaveGameFiles.list(directory));
    }

    @Test
    void listingAMissingDirectoryIsEmpty() {
        assertEquals(List.of(), SaveGameFiles.list(new File(directory, "missing")));
    }
}
