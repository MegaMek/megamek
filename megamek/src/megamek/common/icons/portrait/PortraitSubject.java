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
package megamek.common.icons.portrait;

import java.util.List;
import java.util.Set;

import jakarta.annotation.Nullable;

/**
 * What is known about the person a random portrait is for.
 *
 * @param isFemale {@code true} for a female face, {@code false} for a male one
 * @param age      the age in years, or {@code null} if it is not known. MekHQ knows it; MegaMek does not, because its
 *                 pilots have no age, and then one from 20 to 50 is rolled for the portrait
 * @param role     the person's job, or {@code null} for any uniform
 * @param ancestry the mix of features that goes with the person's name, or {@code null} for anyone
 * @param implants the kinds of implants the person has that would show in a portrait
 * @param parents  the built portraits of their parents, for someone who takes after them; empty if there are none
 * @param headsInFamily the names of the heads that close relatives and in-laws already have. They are avoided, so that
 *                 two people in one family tree do not look like twins
 */
public record PortraitSubject(boolean isFemale, @Nullable Integer age, @Nullable PortraitRole role,
      @Nullable PortraitAncestry ancestry, Set<PortraitImplantKind> implants,
      List<PortraitRecipe> parents, Set<String> headsInFamily) {

    public PortraitSubject {
        parents = List.copyOf(parents);
        headsInFamily = Set.copyOf(headsInFamily);
    }

    /** Someone without implants. */
    public PortraitSubject(boolean isFemale, @Nullable Integer age, @Nullable PortraitRole role,
          @Nullable PortraitAncestry ancestry) {
        this(isFemale, age, role, ancestry, Set.of());
    }

    /** Someone who does not take after anyone. */
    public PortraitSubject(boolean isFemale, @Nullable Integer age, @Nullable PortraitRole role,
          @Nullable PortraitAncestry ancestry, Set<PortraitImplantKind> implants) {
        this(isFemale, age, role, ancestry, implants, List.of(), Set.of());
    }

    /**
     * @param newParents the built portraits of their parents
     *
     * @return the same person, who takes after these parents
     */
    public PortraitSubject withParents(List<PortraitRecipe> newParents) {
        return new PortraitSubject(isFemale, age, role, ancestry, implants, newParents, headsInFamily);
    }

    /**
     * @param newHeadsInFamily the names of the heads that close relatives and in-laws already have
     *
     * @return the same person, who should not look like a twin of these relatives
     */
    public PortraitSubject withHeadsInFamily(Set<String> newHeadsInFamily) {
        return new PortraitSubject(isFemale, age, role, ancestry, implants, parents, newHeadsInFamily);
    }
}
