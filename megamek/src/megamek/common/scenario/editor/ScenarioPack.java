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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import megamek.logging.MMLogger;

/**
 * A scenario pack: one zip file holding a scenario and the files it needs, for handing a scenario to someone else.
 * Packing takes the scenario file and only the files it names that sit beside it (its board, game options, unit
 * files, included unit lists and camo), never the rest of the folder. Unpacking puts them back in a folder.
 */
public final class ScenarioPack {

    private static final MMLogger LOGGER = MMLogger.create(ScenarioPack.class);
    private static final String SCENARIO_SUFFIX = ".mms";
    /** A pack is a handful of small text files; anything far past that is not a scenario pack. */
    private static final long MAX_UNPACKED_BYTES = 200L * 1024 * 1024;
    private static final int MAX_ENTRIES = 2000;

    private ScenarioPack() {}

    /**
     * Writes a pack of a saved scenario.
     *
     * @param scenarioFile the scenario; it must be saved
     * @param packFile     the zip file to write
     *
     * @return the files that went into the pack, as their paths from the scenario's folder; the scenario is first
     *
     * @throws IOException             when a file cannot be read or the pack cannot be written
     * @throws ScenarioEditorException when the scenario file cannot be read as a scenario
     */
    public static List<String> pack(File scenarioFile, File packFile) throws IOException, ScenarioEditorException {
        File folder = scenarioFile.getAbsoluteFile().getParentFile();
        List<String> packed = new ArrayList<>();
        packed.add(scenarioFile.getName());
        packed.addAll(ScenarioDocument.load(scenarioFile).filesBesideTheScenario(folder));
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(packFile.toPath()))) {
            for (String relativePath : packed) {
                zip.putNextEntry(new ZipEntry(relativePath));
                Files.copy(new File(folder, relativePath).toPath(), zip);
                zip.closeEntry();
            }
        }
        LOGGER.info("[ScenarioPack] Packed {} with {} file(s) into {}", scenarioFile.getName(), packed.size(),
              packFile);
        return packed;
    }

    /**
     * Unpacks a pack into a folder.
     *
     * @param packFile     the zip file
     * @param targetFolder the folder to unpack into; it is made when missing
     *
     * @return the scenario file that was in the pack
     *
     * @throws IOException when the pack cannot be read, holds no scenario at its top level, is far larger than a
     *                     scenario pack can be, or names a file outside the target folder
     */
    public static File unpack(File packFile, File targetFolder) throws IOException {
        Path target = targetFolder.getAbsoluteFile().toPath().normalize();
        Files.createDirectories(target);
        Set<String> scenarios = new TreeSet<>();
        long unpackedBytes = 0;
        int entries = 0;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(packFile.toPath()))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                entries++;
                Path destination = target.resolve(entry.getName()).normalize();
                if (!destination.startsWith(target)) {
                    throw new IOException("The pack names a file outside its folder: " + entry.getName());
                }
                if (entries > MAX_ENTRIES) {
                    throw new IOException("The pack holds too many files to be a scenario pack");
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(destination);
                    continue;
                }
                Files.createDirectories(destination.getParent());
                unpackedBytes += copyWithLimit(zip, destination, MAX_UNPACKED_BYTES - unpackedBytes);
                boolean isAtTopLevel = destination.getParent().equals(target);
                if (isAtTopLevel && entry.getName().toLowerCase().endsWith(SCENARIO_SUFFIX)) {
                    scenarios.add(entry.getName());
                }
            }
        }
        if (scenarios.isEmpty()) {
            throw new IOException("The pack holds no scenario file");
        }
        LOGGER.info("[ScenarioPack] Unpacked {} file(s) from {} into {}", entries, packFile.getName(), target);
        return target.resolve(scenarios.iterator().next()).toFile();
    }

    /** Copies one entry and stops when the pack turns out larger than any scenario pack. */
    private static long copyWithLimit(InputStream input, Path destination, long bytesAllowed) throws IOException {
        long copied = 0;
        byte[] buffer = new byte[8192];
        try (OutputStream output = Files.newOutputStream(destination)) {
            for (int read = input.read(buffer); read >= 0; read = input.read(buffer)) {
                copied += read;
                if (copied > bytesAllowed) {
                    throw new IOException("The pack is too large to be a scenario pack");
                }
                output.write(buffer, 0, read);
            }
        }
        return copied;
    }
}
