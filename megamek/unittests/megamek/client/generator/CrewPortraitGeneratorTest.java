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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.Set;

import megamek.common.icons.portrait.PortraitImplantKind;
import megamek.common.options.OptionsConstants;
import megamek.common.options.PilotOptions;
import org.junit.jupiter.api.Test;

/** Which of a crew's implants show in their portraits. */
class CrewPortraitGeneratorTest {
    private static Set<PortraitImplantKind> implantsOf(String... optionNames) {
        PilotOptions options = new PilotOptions();
        for (String name : optionNames) {
            options.getOption(name).setValue(true);
        }
        return CrewPortraitGenerator.findImplants(options);
    }

    @Test
    void implantsOnTheFaceShow() {
        assertEquals(EnumSet.of(PortraitImplantKind.IMAGING), implantsOf(OptionsConstants.MD_EI_IMPLANT));
        assertEquals(EnumSet.of(PortraitImplantKind.ARMOR), implantsOf(OptionsConstants.MD_DERMAL_ARMOR));
        assertEquals(EnumSet.of(PortraitImplantKind.ARMOR), implantsOf(OptionsConstants.MD_DERMAL_CAMO_ARMOR));
        assertEquals(EnumSet.of(PortraitImplantKind.SOCKETS), implantsOf(OptionsConstants.MD_VDNI));
        assertEquals(EnumSet.of(PortraitImplantKind.SOCKETS), implantsOf(OptionsConstants.MD_BVDNI));
        assertEquals(EnumSet.of(PortraitImplantKind.SOCKETS), implantsOf(OptionsConstants.MD_PROTO_DNI));
        assertEquals(EnumSet.of(PortraitImplantKind.EYE), implantsOf(OptionsConstants.MD_CYBER_IMP_VISUAL));
        assertEquals(EnumSet.of(PortraitImplantKind.EYE), implantsOf(OptionsConstants.MD_CYBER_IMP_LASER));
        assertEquals(EnumSet.of(PortraitImplantKind.EYE), implantsOf(OptionsConstants.MD_CYBER_IMP_TELE));
    }

    @Test
    void multiModalImplantTakesThePlaceOfASingleLens() {
        assertEquals(EnumSet.of(PortraitImplantKind.MASK, PortraitImplantKind.SOCKETS),
              implantsOf(OptionsConstants.MD_MM_IMPLANTS, OptionsConstants.MD_CYBER_IMP_LASER,
                    OptionsConstants.MD_VDNI));
        assertEquals(EnumSet.of(PortraitImplantKind.MASK), implantsOf(OptionsConstants.MD_ENH_MM_IMPLANTS));
    }

    @Test
    void implantsOutOfSightDoNotShow() {
        assertEquals(Set.of(), implantsOf());
        assertEquals(Set.of(), implantsOf(OptionsConstants.MD_PAIN_SHUNT, OptionsConstants.MD_CYBER_IMP_AUDIO,
              OptionsConstants.MD_TSM_IMPLANT, OptionsConstants.MD_PL_ENHANCED,
              OptionsConstants.MD_SUICIDE_IMPLANTS));
    }
}
