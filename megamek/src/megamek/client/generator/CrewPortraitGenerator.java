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
package megamek.client.generator;

import jakarta.annotation.Nullable;
import megamek.common.enums.Gender;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.icons.portrait.PortraitAncestry;
import megamek.common.icons.portrait.PortraitRole;
import megamek.common.icons.portrait.PortraitSubject;
import megamek.common.units.Entity;

/** Builds random portraits for the crews of units, to suit their gender, their name and the unit they crew. */
public final class CrewPortraitGenerator {

    private CrewPortraitGenerator() {}

    /**
     * Builds a random portrait for one crew member.
     *
     * @param entity the unit they crew
     * @param name   their full name
     * @param gender their gender; if it was never set, one is rolled
     *
     * @return the portrait, or {@code null} if the portrait parts are not installed
     */
    public static @Nullable Portrait generate(Entity entity, String name, Gender gender) {
        Gender knownGender = (gender == Gender.RANDOMIZE) ? RandomGenderGenerator.generate() : gender;
        return BuiltPortraits.createRandom(new PortraitSubject(knownGender.isFemale(),
              null,
              PortraitRole.forCrewOf(entity),
              findAncestry(name, entity.getOwner().getName())));
    }

    /**
     * @param name    a full name, given name first
     * @param faction the faction the name was made for
     *
     * @return the mix of features that suits the name, or {@code null} if the name is not in the name lists
     */
    public static @Nullable PortraitAncestry findAncestry(String name, String faction) {
        Integer ethnicCode = RandomNameGenerator.getInstance().rollEthnicCodeOf(name, faction);
        return (ethnicCode == null) ? null : BuiltPortraits.getCatalog().ancestryOfNames(ethnicCode);
    }
}
