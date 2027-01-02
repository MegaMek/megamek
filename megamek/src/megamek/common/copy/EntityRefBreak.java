/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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


package megamek.common.copy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import jakarta.annotation.Nullable;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;

/**
 * Copies an entity as it is now - its damage, ammunition, equipment and crew - into a new instance that shares nothing
 * with the original, so a simulation can damage the copy and leave the original as it was. The copy is made the way an
 * entity is sent between server and client, by serialization, so the entity's game and owner are not carried over.
 *
 * @param originalEntity the entity to copy
 */
public record EntityRefBreak(Entity originalEntity) implements RefBreak<Entity> {

    private static final MMLogger LOGGER = MMLogger.create(EntityRefBreak.class);

    /**
     * @return the copy, or {@code null} if the entity could not be copied
     */
    @Override
    public @Nullable Entity copy() {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
                out.writeObject(originalEntity);
            }
            try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                return (Entity) in.readObject();
            }
        } catch (Exception e) {
            LOGGER.error(e, "Could not copy entity {}", originalEntity);
            return null;
        }
    }
}
