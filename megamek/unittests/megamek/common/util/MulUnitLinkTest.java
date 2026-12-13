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

package megamek.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import megamek.MMConstants;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Checks the Master Unit List links against real unit names. Every expected address here opened the unit's page on
 * the live site when this test was written.
 */
class MulUnitLinkTest {

    @Test
    @DisplayName("A plain chassis and model become a lower-case hyphenated name")
    void plainMek() {
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "highlander-hgn-733p", MulUnitLink.unitUrl("Highlander", "HGN" + "-733P"));
    }

    @Test
    @DisplayName("A Clan name goes after the chassis, as MegaMek and the Master Unit List both write it")
    void clanName() {
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "mad-cat-timber-wolf-prime",
              MulUnitLink.unitUrl("Mad Cat (Timber Wolf)", "Prime"));
    }

    @Test
    @DisplayName("Brackets in battle armor names become single hyphens")
    void battleArmorBrackets() {
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "elemental-battle-armor-laser-sqd5",
              MulUnitLink.unitUrl("Elemental Battle Armor", "[Laser](Sqd5)"));
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "afreet-medium-battle-armor-interdictor-sqd6",
              MulUnitLink.unitUrl("Afreet Medium Battle Armor", "(Interdictor)(Sqd6)"));
    }

    @Test
    @DisplayName("Apostrophes are dropped and other punctuation becomes a hyphen")
    void punctuation() {
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "warhammer-whm-x7-the-lich", MulUnitLink.unitUrl("Warhammer", "WHM-X7 'The Lich'"));
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "man-o-war-gargoyle-t", MulUnitLink.unitUrl("Man O' War "
                    + "(Gargoyle)", "T"));
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "st-florian-fln-366-firemech", MulUnitLink.unitUrl("St. Florian", "FLN-366 FireMech"));
    }

    @Test
    @DisplayName("A blank Clan name and a missing model leave no stray hyphens")
    void blankParts() {
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "harasser-missile-platform", MulUnitLink.unitUrl("Harasser "
              + "Missile Platform", null));
    }

    @Test
    @DisplayName("Slashes get deleted, not replaced by a hyphen.")
    void deleteSlashes() {
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "ac2-carrier", MulUnitLink.unitUrl("AC/2 Carrier", null));
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "grenadier-battle-armor-srmsl-sqd4", MulUnitLink.unitUrl("Grenadier Battle Armor", "[SRM/SL](Sqd4)"));
    }

    @Test
    @DisplayName("German 'Umlaute' get properly replaced (öäü) become (oau). In 'No.' the dot gets deleted!")
    void umlauteAndNumberDot() {
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "motuo-che-shang-no2", MulUnitLink.unitUrl("Mótuö Chë Shang No.2", null));
        assertEquals(MMConstants.MUL_UNIT_URL_PREFIX + "gotterdammerung-gtd-20s", MulUnitLink.unitUrl("Götterd"
              + "ämmerung", "GTD-20S"));

    }


}
