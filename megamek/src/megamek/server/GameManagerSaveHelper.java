/*
 * Copyright (C) 2024-2026 The MegaMek Team. All Rights Reserved.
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

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import megamek.MMConstants;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.common.util.SerializationHelper;
import megamek.logging.MMLogger;

public record GameManagerSaveHelper(AbstractGameManager gameManager) {
    private static final MMLogger LOGGER = MMLogger.create(GameManagerSaveHelper.class);

    /**
     * Added to a save file's name while it is being written. It does not end in {@code .sav.gz}, so a half-written
     * save never shows in the load dialog or the bug report bundle.
     */
    static final String TEMPORARY_FILE_SUFFIX = ".tmp";

    /**
     * Saves the game server-side. Will announce the save (or error) in chat if the given sendChat is true.
     *
     * @param fileName The filename to use
     * @param sendChat When true, the saving (or error) is announced in chat
     */
    void saveGame(String fileName, boolean sendChat) {
        // We need to strip the .gz if it exists, otherwise we'll double up on it.
        if (fileName.endsWith(MMConstants.GZ_FILE_EXT)) {
            fileName = fileName.substring(0, fileName.length() - MMConstants.GZ_FILE_EXT.length());
        }

        String finalFileName = fileName;
        if (!finalFileName.endsWith(MMConstants.SAVE_FILE_EXT)) {
            finalFileName = fileName + MMConstants.SAVE_FILE_EXT;
        }

        // the name may include folders below the savegames directory (e.g. campaign/turn3); create them as needed
        File saveFile = new File(MMConstants.SAVEGAME_DIR, finalFileName + MMConstants.GZ_FILE_EXT);
        File folder = saveFile.getParentFile();
        if ((folder != null) && !folder.isDirectory() && !folder.mkdirs()) {
            LOGGER.error("Unable to create the folder {} for saving the game", folder.getAbsolutePath());
        }

        try {
            writeSaveFileSafely(saveFile.toPath(),
                  writer -> SerializationHelper.getSaveGameXStream().toXML(gameManager.getGame(), writer));
        } catch (Exception exception) {
            String message = String.format("Unable to save file: %s", saveFile);
            LOGGER.error(exception, message);

            if (sendChat) {
                gameManager.sendChat("MegaMek", "Could not save the game to " + saveFile.getPath());
            }
            return;
        }

        if (sendChat) {
            gameManager.sendChat("MegaMek", "Game saved to " + saveFile.getPath());
        }
    }

    /**
     * Writes the content of a save file to a temporary file beside the target, then moves it over the target. If the
     * program dies or the write fails while the content is being written, the save that was already at the target is
     * left untouched. The move is atomic where the file system supports it; elsewhere it falls back to a plain
     * replace, which leaves only the brief move itself unprotected rather than the whole write. Any leftover temporary
     * file is removed when the write fails, and is overwritten by the next save if the program died.
     *
     * @param target        the save file to write, ending in {@code .gz}
     * @param contentWriter writes the uncompressed save content
     *
     * @throws IOException if the content cannot be written or moved into place; the target is then unchanged
     */
    static void writeSaveFileSafely(Path target, SaveContentWriter contentWriter) throws IOException {
        Path temporaryFile = target.resolveSibling(target.getFileName() + TEMPORARY_FILE_SUFFIX);
        boolean isMovedIntoPlace = false;
        try {
            try (OutputStream fileStream = Files.newOutputStream(temporaryFile);
                  OutputStream gzipStream = new GZIPOutputStream(fileStream);
                  Writer writer = new OutputStreamWriter(gzipStream, StandardCharsets.UTF_8)) {
                contentWriter.write(writer);
            }
            moveIntoPlace(temporaryFile, target);
            isMovedIntoPlace = true;
        } finally {
            if (!isMovedIntoPlace) {
                deleteTemporaryFile(temporaryFile);
            }
        }
    }

    /**
     * Removes the temporary file after a failed save. A failure here is only logged, so it never hides the error that
     * stopped the save.
     */
    private static void deleteTemporaryFile(Path temporaryFile) {
        try {
            Files.deleteIfExists(temporaryFile);
        } catch (IOException exception) {
            LOGGER.warn(exception, "Unable to delete temporary save file {}", temporaryFile);
        }
    }

    private static void moveIntoPlace(Path temporaryFile, Path target) throws IOException {
        try {
            Files.move(temporaryFile, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            LOGGER.debug("Atomic move not supported for {}, replacing it with a plain move", target);
            Files.move(temporaryFile, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Writes the uncompressed content of a save file. */
    @FunctionalInterface
    interface SaveContentWriter {
        /**
         * @param writer the writer to send the save content to; the caller closes it
         *
         * @throws IOException if the content cannot be written
         */
        void write(Writer writer) throws IOException;
    }

    /**
     * Saves the game and sends it to the specified connection
     *
     * @param connId    The <code>int</code> connection id to send to
     * @param fileName  The <code>String</code> filename to use
     * @param localPath The <code>String</code> path to the file to be used on the client
     */
    public void sendSaveGame(int connId, String fileName, String localPath) {
        // Logged for a player's own save only; autosaves come through saveGame and stay quiet
        gameManager.getGame().getForces().logTopLevelOrder("Saving game to " + fileName);
        saveGame(fileName, false);

        String finalFileName = fileName;
        if (!finalFileName.endsWith(MMConstants.SAVE_FILE_GZ_EXT)) {
            if (finalFileName.endsWith(MMConstants.SAVE_FILE_EXT)) {
                finalFileName = fileName + ".gz";
            } else {
                finalFileName = fileName + MMConstants.SAVE_FILE_GZ_EXT;
            }
        }

        localPath = localPath.replace("|", " ");
        String localFile = MMConstants.SAVEGAME_DIR + File.separator + finalFileName;

        try (InputStream in = new FileInputStream(localFile); InputStream bin = new BufferedInputStream(in)) {
            List<Integer> data = new ArrayList<>();
            int input;
            while ((input = bin.read()) != -1) {
                data.add(input);
            }
            gameManager.send(connId, new Packet(PacketCommand.SEND_SAVEGAME, finalFileName, data, localPath));
            gameManager.sendChat(connId, "***Server", "Save game has been sent to you.");
        } catch (Exception ex) {
            String message = String.format("Unable to load file: %s", localFile);
            LOGGER.error(ex, message);
        }
    }
}
