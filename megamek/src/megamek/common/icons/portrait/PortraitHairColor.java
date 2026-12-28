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
 * The hair colors a portrait can have. Eyebrows and facial hair sit one shade away from the hair, so each color carries
 * its own set. The constant names are part of saved portrait codes and must not be renamed.
 */
public enum PortraitHairColor {
    BLACK(rgb(.12f, .09f, .08f), rgb(.12f, .09f, .08f), rgb(.12f, .09f, .08f), rgb(.155f, .12f, .10f)),
    BROWN(rgb(.295f, .205f, .14f), rgb(.21f, .13f, .085f), rgb(.21f, .13f, .085f), rgb(.41f, .25f, .14f)),
    BLONDE(rgb(.70f, .53f, .31f), rgb(.43f, .31f, .19f), rgb(.56f, .39f, .20f), rgb(.74f, .59f, .38f)),
    RED(rgb(.45f, .215f, .125f), rgb(.36f, .17f, .10f), rgb(.35f, .14f, .075f), rgb(.55f, .295f, .17f)),
    LIGHT_BROWN(rgb(.50f, .34f, .20f), rgb(.34f, .22f, .13f), rgb(.37f, .24f, .14f), rgb(.57f, .39f, .21f)),
    GREY(rgb(.60f, .59f, .585f), rgb(.32f, .29f, .265f), rgb(.42f, .385f, .36f), rgb(.70f, .685f, .665f));

    private final float[] hairTint;
    private final float[] browTint;
    private final float[] darkFacialTint;
    private final float[] lightFacialTint;

    PortraitHairColor(float[] hairTint, float[] browTint, float[] darkFacialTint, float[] lightFacialTint) {
        this.hairTint = hairTint;
        this.browTint = browTint;
        this.darkFacialTint = darkFacialTint;
        this.lightFacialTint = lightFacialTint;
    }

    private static float[] rgb(float red, float green, float blue) {
        return new float[] { red, green, blue };
    }

    float[] hairTint() {
        return hairTint;
    }

    float[] browTint() {
        return browTint;
    }

    float[] facialHairTint(boolean isLighter) {
        return isLighter ? lightFacialTint : darkFacialTint;
    }
}
