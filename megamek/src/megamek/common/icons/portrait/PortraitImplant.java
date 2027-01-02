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

import java.util.Locale;

/**
 * The implants a portrait can show, in the order they are drawn. Left and right are as seen in the picture. The
 * constant names are part of saved portrait codes and must not be renamed.
 */
public enum PortraitImplant {
    IMAGING_BLUE(PortraitImplantKind.IMAGING),
    IMAGING_GREEN(PortraitImplantKind.IMAGING),
    IMAGING_RED(PortraitImplantKind.IMAGING),
    ARMOR_LEFT(PortraitImplantKind.ARMOR),
    ARMOR_RIGHT(PortraitImplantKind.ARMOR),
    SOCKETS_LEFT(PortraitImplantKind.SOCKETS),
    SOCKETS_RIGHT(PortraitImplantKind.SOCKETS),
    EYE_LEFT(PortraitImplantKind.EYE),
    EYE_RIGHT(PortraitImplantKind.EYE),
    MASK_LEFT(PortraitImplantKind.MASK),
    MASK_RIGHT(PortraitImplantKind.MASK),
    PALE_EYES(PortraitImplantKind.PALE_EYES);

    private static final String LEFT_SIDE = "_LEFT";

    private final PortraitImplantKind kind;

    PortraitImplant(PortraitImplantKind kind) {
        this.kind = kind;
    }

    public PortraitImplantKind kind() {
        return kind;
    }

    /**
     * @return {@code true} if it is on the left side of the picture; {@code false} for the right side and for implants
     *       on both sides
     */
    boolean isOnLeft() {
        return name().endsWith(LEFT_SIDE);
    }

    /**
     * @return {@code true} if there is a lens where the eye would be
     */
    boolean replacesEye() {
        return (kind == PortraitImplantKind.EYE) || (kind == PortraitImplantKind.MASK);
    }

    /**
     * @return {@code true} if no hair grows where the implant is; the lines of Enhanced Imaging are too fine for that
     */
    boolean stopsHair() {
        return kind != PortraitImplantKind.IMAGING;
    }

    /**
     * @return {@code true} if it gives off light, so that shadows on the face do not darken it
     */
    boolean glows() {
        return kind == PortraitImplantKind.IMAGING;
    }

    /**
     * @param other another implant
     *
     * @return {@code true} if there is no room on the face for both
     */
    boolean excludes(PortraitImplant other) {
        boolean isOnlyOnce = (kind == PortraitImplantKind.MASK) || (kind == PortraitImplantKind.IMAGING);
        boolean areTheSameKind = isOnlyOnce && (kind == other.kind);
        boolean areOverTheSameEye = replacesEye() && other.replacesEye() && (isOnLeft() == other.isOnLeft());
        return (this != other) && (areTheSameKind || areOverTheSameEye);
    }

    /**
     * @return the name of the implant in a portrait code
     */
    String code() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * @return the name of the picture and of the table row for this implant
     */
    String part() {
        return "implant-" + code();
    }
}
