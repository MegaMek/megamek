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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests that a save is written to a temporary file and only then moved over the old save, so a save that fails partway
 * (issue #9904: the game died while writing the autosave) never destroys the previous one.
 */
class GameManagerSaveHelperTest {

    private static final String OLD_SAVE_CONTENT = "<game>round 6</game>";
    private static final String NEW_SAVE_CONTENT = "<game>round 7</game>";

    @TempDir
    Path saveDirectory;

    @Test
    void writesNewSaveAsReadableGzip() throws IOException {
        Path target = saveDirectory.resolve("autosave.sav.gz");

        GameManagerSaveHelper.writeSaveFileSafely(target, writer -> writer.write(NEW_SAVE_CONTENT));

        assertEquals(NEW_SAVE_CONTENT, readGzip(target));
        assertFalse(Files.exists(temporaryFileFor(target)));
    }

    @Test
    void replacesExistingSaveWhenWriteSucceeds() throws IOException {
        Path target = saveDirectory.resolve("autosave.sav.gz");
        writeGzip(target, OLD_SAVE_CONTENT);

        GameManagerSaveHelper.writeSaveFileSafely(target, writer -> writer.write(NEW_SAVE_CONTENT));

        assertEquals(NEW_SAVE_CONTENT, readGzip(target));
    }

    @Test
    void keepsOldSaveIntactWhenWriteFailsPartway() throws IOException {
        Path target = saveDirectory.resolve("autosave.sav.gz");
        writeGzip(target, OLD_SAVE_CONTENT);

        assertThrows(IOException.class, () -> GameManagerSaveHelper.writeSaveFileSafely(target, writer -> {
            writer.write("<game><entity>half written");
            writer.flush();
            throw new IOException("simulated failure partway through the save");
        }));

        assertEquals(OLD_SAVE_CONTENT, readGzip(target));
        assertFalse(Files.exists(temporaryFileFor(target)));
    }

    @Test
    void keepsOldSaveIntactWhenSerializationThrowsUncheckedException() throws IOException {
        Path target = saveDirectory.resolve("autosave.sav.gz");
        writeGzip(target, OLD_SAVE_CONTENT);

        assertThrows(IllegalStateException.class, () -> GameManagerSaveHelper.writeSaveFileSafely(target, writer -> {
            writer.write("<game>");
            throw new IllegalStateException("simulated serializer failure");
        }));

        assertEquals(OLD_SAVE_CONTENT, readGzip(target));
        assertFalse(Files.exists(temporaryFileFor(target)));
    }

    @Test
    void reportsSaveFailureRatherThanCleanupFailure() throws IOException {
        Path target = saveDirectory.resolve("autosave.sav.gz");
        writeGzip(target, OLD_SAVE_CONTENT);
        // A non-empty folder where the temporary file should go: the write fails, and so does deleting it afterwards
        Path blockingFolder = Files.createDirectory(temporaryFileFor(target));
        Files.writeString(blockingFolder.resolve("blocker.txt"), "keeps the folder from being deleted");

        IOException thrown = assertThrows(IOException.class,
              () -> GameManagerSaveHelper.writeSaveFileSafely(target, writer -> writer.write(NEW_SAVE_CONTENT)));

        assertFalse(thrown instanceof DirectoryNotEmptyException,
              "The cleanup failure replaced the error that stopped the save");
        assertEquals(OLD_SAVE_CONTENT, readGzip(target));
    }

    @Test
    void overwritesTemporaryFileLeftByEarlierCrash() throws IOException {
        Path target = saveDirectory.resolve("autosave.sav.gz");
        Files.writeString(temporaryFileFor(target), "cut-off leftover from a crash");

        GameManagerSaveHelper.writeSaveFileSafely(target, writer -> writer.write(NEW_SAVE_CONTENT));

        assertEquals(NEW_SAVE_CONTENT, readGzip(target));
        assertFalse(Files.exists(temporaryFileFor(target)));
    }

    private static Path temporaryFileFor(Path target) {
        return target.resolveSibling(target.getFileName() + GameManagerSaveHelper.TEMPORARY_FILE_SUFFIX);
    }

    private static void writeGzip(Path file, String content) throws IOException {
        try (OutputStream fileStream = Files.newOutputStream(file);
              OutputStream gzipStream = new GZIPOutputStream(fileStream);
              Writer writer = new OutputStreamWriter(gzipStream, StandardCharsets.UTF_8)) {
            writer.write(content);
        }
    }

    private static String readGzip(Path file) throws IOException {
        try (InputStream fileStream = Files.newInputStream(file);
              InputStream gzipStream = new GZIPInputStream(fileStream)) {
            return new String(gzipStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
