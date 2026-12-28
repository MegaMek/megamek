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

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * The implants that show in one portrait. There can be several at once.
 *
 * @param worn the implants, in the order they are drawn
 */
public record PortraitImplants(Set<PortraitImplant> worn) {
    /** No implants. */
    public static final PortraitImplants NONE = new PortraitImplants(EnumSet.noneOf(PortraitImplant.class));

    /** Between the implants in a portrait code. Not used in any name, and allowed in file names. */
    private static final String SEPARATOR = "+";

    public PortraitImplants {
        Set<PortraitImplant> copy = EnumSet.noneOf(PortraitImplant.class);
        copy.addAll(worn);
        worn = Collections.unmodifiableSet(copy);
    }

    public boolean isEmpty() {
        return worn.isEmpty();
    }

    public boolean has(PortraitImplant implant) {
        return worn.contains(implant);
    }

    /**
     * @param kind a kind of implant
     *
     * @return {@code true} if there is one of that kind, on either side
     */
    public boolean hasKind(PortraitImplantKind kind) {
        for (PortraitImplant implant : worn) {
            if (implant.kind() == kind) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return {@code true} if there is a lens where an eye would be
     */
    public boolean replacesEye() {
        return hasKind(PortraitImplantKind.EYE) || hasKind(PortraitImplantKind.MASK);
    }

    /**
     * @param implant the implant to add
     *
     * @return these implants and the new one, which takes the place of any it leaves no room for
     */
    public PortraitImplants with(PortraitImplant implant) {
        Set<PortraitImplant> changed = EnumSet.of(implant);
        for (PortraitImplant other : worn) {
            if (!implant.excludes(other)) {
                changed.add(other);
            }
        }
        return new PortraitImplants(changed);
    }

    /**
     * @param implant the implant to take away
     *
     * @return the other implants
     */
    public PortraitImplants without(PortraitImplant implant) {
        Set<PortraitImplant> changed = EnumSet.noneOf(PortraitImplant.class);
        changed.addAll(worn);
        changed.remove(implant);
        return new PortraitImplants(changed);
    }

    /**
     * @param kind the kind of implant to take away
     *
     * @return the implants of other kinds
     */
    public PortraitImplants withoutKind(PortraitImplantKind kind) {
        PortraitImplants changed = this;
        for (PortraitImplant implant : worn) {
            if (implant.kind() == kind) {
                changed = changed.without(implant);
            }
        }
        return changed;
    }

    /**
     * @return the part of a portrait code that stands for these implants, for example {@code sockets-left+eye-right}
     */
    String toCode() {
        StringBuilder code = new StringBuilder();
        for (PortraitImplant implant : worn) {
            code.append(code.isEmpty() ? "" : SEPARATOR).append(implant.code());
        }
        return code.toString();
    }

    /**
     * @param code the part of a portrait code that stands for the implants
     *
     * @return the implants; ones that this version does not know are left out
     */
    static PortraitImplants parse(String code) {
        PortraitImplants implants = NONE;
        String searched = SEPARATOR + code + SEPARATOR;
        for (PortraitImplant implant : PortraitImplant.values()) {
            if (searched.contains(SEPARATOR + implant.code() + SEPARATOR)) {
                implants = implants.with(implant);
            }
        }
        return implants;
    }
}
