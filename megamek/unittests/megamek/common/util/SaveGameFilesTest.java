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
        // lookups return canonical files; temp directories can sit behind a link (e.g. /var on macOS)
        return file.getCanonicalFile();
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
    void savesInFoldersAreFound() throws IOException {
        File folder = new File(directory, "campaign");
        assertTrue(folder.mkdir());
        File save = new File(folder, "turn3.sav.gz");
        assertTrue(save.createNewFile());

        assertEquals(save.getCanonicalFile(), SaveGameFiles.find(directory, "campaign/turn3"));
        assertEquals(save.getCanonicalFile(), SaveGameFiles.find(directory, "campaign\\turn3"));
    }

    @Test
    void namesLeadingOutsideTheDirectoryAreRefused() throws IOException {
        File inside = new File(directory, "inside");
        assertTrue(inside.mkdir());
        create("outside.sav.gz");

        assertNull(SaveGameFiles.resolveInside(inside, "../outside"));
        assertNull(SaveGameFiles.resolveInside(inside, "a/../../outside"));
        assertNull(SaveGameFiles.resolveInside(inside, new File(directory, "outside").getAbsolutePath()));
        assertNull(SaveGameFiles.resolveInside(inside, " "));
        assertNull(SaveGameFiles.find(inside, "../outside"));
    }

    @Test
    void namesInsideTheDirectoryAreAllowed() throws IOException {
        assertEquals(new File(directory, "a/b c").getCanonicalFile(),
              SaveGameFiles.resolveInside(directory, "a/x/../b c"));
    }

    @Test
    void displayNamesAreRelativeWithSlashes() throws IOException {
        File folder = new File(directory, "campaign");
        assertTrue(folder.mkdir());
        File save = new File(folder, "turn3.sav.gz");
        assertTrue(save.createNewFile());

        assertEquals("campaign/turn3.sav.gz", SaveGameFiles.displayName(directory, save));
    }

    @Test
    void commandLinePathsFillInTheExtension() throws IOException {
        File save = create("campaign.sav.gz");

        assertEquals(save, SaveGameFiles.findPath(new File(directory, "campaign")).getCanonicalFile());
        assertNull(SaveGameFiles.findPath(new File(directory, "missing")));
    }

    @Test
    void foldersAreListedSeparately() throws IOException {
        assertTrue(new File(directory, "zulu").mkdir());
        assertTrue(new File(directory, "Alpha").mkdir());
        create("game.sav.gz");

        assertEquals(List.of("Alpha", "zulu"), SaveGameFiles.listFolders(directory));
        assertEquals(List.of("game.sav.gz"), SaveGameFiles.list(directory));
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
