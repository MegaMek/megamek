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

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import jakarta.annotation.Nullable;
import megamek.MMConstants;

/**
 * Finds and lists saved game files. Shared by the dedicated server's command line, {@code /load} and
 * {@code /listSaves} so that they all agree on what counts as a saved game and how a name is turned into a file.
 *
 * <p>A saved game can be named with or without its extension: {@code mygame}, {@code mygame.sav} and
 * {@code mygame.sav.gz} all find {@code mygame.sav.gz}, and {@code mygame} also finds an uncompressed
 * {@code mygame.sav}.</p>
 */
public final class SaveGameFiles {

    private SaveGameFiles() {
    }

    /**
     * @return true when the file name ends in {@code .sav} or {@code .sav.gz} (ignoring case)
     */
    public static boolean isSaveGameName(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        return lower.endsWith(MMConstants.SAVE_FILE_EXT) || lower.endsWith(MMConstants.SAVE_FILE_GZ_EXT);
    }

    /**
     * Returns the file names to try, in order, for a saved game name typed by a player.
     */
    static List<String> candidateNames(String name) {
        List<String> candidates = new ArrayList<>();
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(MMConstants.SAVE_FILE_GZ_EXT)) {
            candidates.add(name);
        } else if (lower.endsWith(MMConstants.SAVE_FILE_EXT)) {
            // prefer the file exactly as typed, then its compressed twin
            candidates.add(name);
            candidates.add(name + MMConstants.GZ_FILE_EXT);
        } else {
            candidates.add(name + MMConstants.SAVE_FILE_GZ_EXT);
            candidates.add(name + MMConstants.SAVE_FILE_EXT);
            candidates.add(name);
        }
        return candidates;
    }

    /**
     * Looks for the named saved game in the given directory.
     *
     * @param directory the directory to look in
     * @param name      the saved game name, with or without {@code .sav} / {@code .sav.gz}
     *
     * @return the readable file, or null if there is none
     */
    @Nullable
    public static File find(File directory, String name) {
        for (String candidate : candidateNames(name)) {
            File file = new File(directory, candidate);
            if (file.isFile() && file.canRead()) {
                return file;
            }
        }
        return null;
    }

    /**
     * @return true when the name has no directory part (no slashes, no "..")
     */
    public static boolean isPlainFileName(String name) {
        return !name.isBlank() && !name.contains("/") && !name.contains("\\") && !name.contains("..");
    }

    /**
     * @return the names of the saved games in the directory, sorted alphabetically (ignoring case); empty if the
     *       directory does not exist
     */
    public static List<String> list(File directory) {
        File[] files = directory.listFiles(file -> file.isFile() && isSaveGameName(file.getName()));
        if (files == null) {
            return List.of();
        }
        return Arrays.stream(files)
              .map(File::getName)
              .sorted(String.CASE_INSENSITIVE_ORDER)
              .toList();
    }

    /**
     * @return the directory chat commands load from and list: {@code savegames} in the server's working directory
     */
    public static File saveGameDirectory() {
        return new File(MMConstants.SAVEGAME_DIR);
    }
}
