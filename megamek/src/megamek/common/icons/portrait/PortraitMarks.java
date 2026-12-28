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

/**
 * What is on, or in, the skin of a portrait's face.
 *
 * @param scar     the scar or healed burn
 * @param tattoo   the tattoo
 * @param ink      the color of the tattoo; kept, but not shown, while there is no tattoo
 * @param freckles the freckles
 * @param implants the implants
 */
public record PortraitMarks(PortraitScar scar, PortraitTattoo tattoo, PortraitInk ink, PortraitFreckles freckles,
      PortraitImplants implants) {
    /** Clear skin. */
    public static final PortraitMarks NONE = new PortraitMarks(PortraitScar.NONE, PortraitTattoo.NONE,
          PortraitInk.BLACK, PortraitFreckles.NONE);

    /** Marks without implants. */
    public PortraitMarks(PortraitScar scar, PortraitTattoo tattoo, PortraitInk ink, PortraitFreckles freckles) {
        this(scar, tattoo, ink, freckles, PortraitImplants.NONE);
    }

    public PortraitMarks withScar(PortraitScar newScar) {
        return new PortraitMarks(newScar, tattoo, ink, freckles, implants);
    }

    public PortraitMarks withTattoo(PortraitTattoo newTattoo, PortraitInk newInk) {
        return new PortraitMarks(scar, newTattoo, newInk, freckles, implants);
    }

    public PortraitMarks withFreckles(PortraitFreckles newFreckles) {
        return new PortraitMarks(scar, tattoo, ink, newFreckles, implants);
    }

    public PortraitMarks withImplants(PortraitImplants newImplants) {
        return new PortraitMarks(scar, tattoo, ink, freckles, newImplants);
    }
}
