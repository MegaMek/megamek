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
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import jakarta.annotation.Nullable;
import megamek.MMConstants;

/**
 * Finds and lists saved game files. Shared by the dedicated server's command line, {@code /save}, {@code /load},
 * {@code /listSaves} and {@code /localload} so that they all agree on what counts as a saved game and how a name is
 * turned into a file.
 *
 * <p>A saved game can be named with or without its extension: {@code mygame}, {@code mygame.sav} and
 * {@code mygame.sav.gz} all find {@code mygame.sav.gz}, and {@code mygame} also finds an uncompressed
 * {@code mygame.sav}.</p>
 *
 * <p>Names typed by players may include folders below the saved games directory, such as
 * {@code campaign/turn3}. Both {@code /} and {@code \} separate folders. A name that would lead outside the directory
 * (such as {@code ../other}, or an absolute path) is refused: see {@link #resolveInside(File, String)}.</p>
 */
public final class SaveGameFiles {

    private SaveGameFiles() {
    }

    /**
     * @return {@code true} when the file name ends in {@code .sav} or {@code .sav.gz} (ignoring case)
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
     * Turns a name typed by a player, which may contain folders, into a file inside the given directory.
     *
     * @param directory the directory the name must stay inside (it need not exist yet)
     * @param name      a relative name such as {@code turn3} or {@code campaign/turn3}
     *
     * @return the file, or {@code null} when the name is blank, absolute, or leads outside the directory
     */
    @Nullable
    public static File resolveInside(File directory, String name) {
        if ((name == null) || name.isBlank()) {
            return null;
        }
        String relative = name.trim().replace('\\', '/');
        if (relative.startsWith("/") || new File(relative).isAbsolute() || relative.matches("^[A-Za-z]:.*")) {
            return null;
        }
        try {
            File root = directory.getCanonicalFile();
            File resolved = new File(root, relative).getCanonicalFile();
            return isInside(root, resolved) ? resolved : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static boolean isInside(File root, File file) {
        for (File current = file; current != null; current = current.getParentFile()) {
            if (current.equals(root)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Looks for the named saved game. The name may include folders below the directory but may not lead outside it.
     *
     * @param directory the directory to look in
     * @param name      the saved game name, with or without {@code .sav} / {@code .sav.gz}, e.g.
     *                  {@code campaign/turn3}
     *
     * @return the readable file, or {@code null} if there is none (or the name leads outside the directory)
     */
    @Nullable
    public static File find(File directory, String name) {
        File named = resolveInside(directory, name);
        if ((named == null) || (named.getParentFile() == null)) {
            return null;
        }
        for (String candidate : candidateNames(named.getName())) {
            File file = new File(named.getParentFile(), candidate);
            if (file.isFile() && file.canRead()) {
                return file;
            }
        }
        return null;
    }

    /**
     * Looks for a saved game given on the command line, which may be any path the person starting the server can
     * read. Only the extension is filled in; no directory restriction applies.
     *
     * @return the readable file, or {@code null} if there is none
     */
    @Nullable
    public static File findPath(File path) {
        File directory = path.getAbsoluteFile().getParentFile();
        if (directory == null) {
            return null;
        }
        for (String candidate : candidateNames(path.getName())) {
            File file = new File(directory, candidate);
            if (file.isFile() && file.canRead()) {
                return file;
            }
        }
        return null;
    }

    /**
     * @return the names of the saved games directly in the directory, sorted alphabetically (ignoring case); empty if
     *       the directory does not exist
     */
    public static List<String> list(File directory) {
        return sortedNames(directory.listFiles(file -> file.isFile() && isSaveGameName(file.getName())));
    }

    /**
     * @return the names of the folders directly in the directory, sorted alphabetically (ignoring case); empty if the
     *       directory does not exist
     */
    public static List<String> listFolders(File directory) {
        return sortedNames(directory.listFiles(File::isDirectory));
    }

    /**
     * @return the names of the given files sorted alphabetically (ignoring case); empty for {@code null}
     */
    public static List<String> sortedNames(@Nullable File[] files) {
        if (files == null) {
            return List.of();
        }
        return Arrays.stream(files)
              .map(File::getName)
              .sorted(String.CASE_INSENSITIVE_ORDER)
              .toList();
    }

    /**
     * @return a file's path relative to the directory, with {@code /} between folders, for showing to players; empty
     *       for the directory itself
     */
    public static String displayName(File directory, File file) {
        try {
            File root = directory.getCanonicalFile();
            File canonical = file.getCanonicalFile();
            if (canonical.equals(root)) {
                return "";
            } else if (isInside(root, canonical)) {
                return root.toPath().relativize(canonical.toPath()).toString().replace('\\', '/');
            }
        } catch (IOException ignored) {
            // fall through to the plain name
        }
        return file.getName();
    }

    /**
     * @return the directory chat commands load from and list: {@code savegames} in the server's working directory
     */
    public static File saveGameDirectory() {
        return new File(MMConstants.SAVEGAME_DIR);
    }
}
