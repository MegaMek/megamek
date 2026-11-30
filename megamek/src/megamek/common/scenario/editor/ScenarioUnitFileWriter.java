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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import jakarta.annotation.Nullable;
import megamek.common.loaders.BLKFile;
import megamek.common.loaders.EntitySavingException;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import megamek.logging.MMLogger;

/**
 * Saves a unit's design as a unit file kept with a scenario, for a design that is not in the unit list: a unit made
 * in another program, or one another player brought to the lobby. A Mek is written as an {@code .mtf} file, every
 * other unit as a {@code .blk} file.
 */
final class ScenarioUnitFileWriter {

    private static final MMLogger LOGGER = MMLogger.create(ScenarioUnitFileWriter.class);

    private ScenarioUnitFileWriter() {}

    /**
     * @param unit     the unit whose design to save
     * @param fullName the unit's chassis and model, used for the file name
     * @param folder   the folder for the scenario's unit files; it is made when missing
     *
     * @return the name of the file written in that folder, or {@code null} when the design could not be saved
     */
    @Nullable
    static String write(Entity unit, String fullName, File folder) {
        String safeName = fullName.replaceAll("[^A-Za-z0-9 ._()\\-]", "_").trim();
        try {
            Files.createDirectories(folder.toPath());
            if (unit instanceof Mek mek) {
                String fileName = safeName + ".mtf";
                Files.writeString(new File(folder, fileName).toPath(), mek.getMtf(), StandardCharsets.UTF_8);
                return fileName;
            }
            String fileName = safeName + ".blk";
            BLKFile.encode(new File(folder, fileName), unit);
            return fileName;
        } catch (IOException | EntitySavingException | RuntimeException exception) {
            LOGGER.warn("[SaveAsScenario] Could not save the design of {} as a unit file: {}", fullName,
                  exception.getMessage());
            return null;
        }
    }
}
