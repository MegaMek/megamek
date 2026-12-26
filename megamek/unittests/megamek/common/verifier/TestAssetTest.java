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
package megamek.common.verifier;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import megamek.common.battlefieldSupport.BFSAssetType;
import megamek.common.battlefieldSupport.BFSSpecial;
import megamek.common.battlefieldSupport.BFSSpecialType;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.equipment.EquipmentType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TestAssetTest {

    @BeforeAll
    static void initializeTypes() {
        EquipmentType.initializeTypes();
    }

    @ParameterizedTest
    @CsvSource({
          "MECHANIZED, VEHICLE, false",
          "MECHANIZED, CONV_INFANTRY, false",
          "MECHANIZED, BATTLE_ARMOR, true",
          "MECHANIZED, EMPLACEMENT, false",
          "SWARM, VEHICLE, false",
          "SWARM, CONV_INFANTRY, true",
          "SWARM, BATTLE_ARMOR, true",
          "SWARM, EMPLACEMENT, false",
          "ZIPLINE, VEHICLE, false",
          "ZIPLINE, CONV_INFANTRY, true",
          "ZIPLINE, BATTLE_ARMOR, true",
          "ZIPLINE, EMPLACEMENT, false",
          "POPUP, VEHICLE, false",
          "POPUP, CONV_INFANTRY, false",
          "POPUP, BATTLE_ARMOR, false",
          "POPUP, EMPLACEMENT, true"
    })
    void restrictedSpecialsFollowAssetTypes(BFSSpecialType specialType, BFSAssetType assetType, boolean valid) {
        BattlefieldSupportAsset asset = new BattlefieldSupportAsset();
        asset.setAssetType(assetType);
        asset.addSpecial(BFSSpecial.of(specialType.canonicalCode()));
        StringBuffer report = new StringBuffer();

        assertEquals(valid, new TestAsset(asset, new TestXMLOption(), null).correctEntity(report));
        assertEquals(valid, report.isEmpty());
        if (!valid) {
            assertTrue(report.toString().contains(specialType.canonicalCode()));
            assertTrue(report.toString().contains(assetType.displayName()));
        }
    }

    @Test
    void preservesMashNonstandardEcmAndUnknownSpecials() {
        BattlefieldSupportAsset asset = new BattlefieldSupportAsset();
        asset.setSpecials(List.of(BFSSpecial.of("MASH", 2), BFSSpecial.of("ECM", 4), BFSSpecial.of("Future Special")));
        StringBuffer report = new StringBuffer();

        assertTrue(new TestAsset(asset, new TestXMLOption(), null).correctEntity(report));
        assertTrue(report.isEmpty());
    }

    @Test
    void reportsAllViolationsWithoutChangingTheDesign() {
        BattlefieldSupportAsset asset = new BattlefieldSupportAsset();
        List<BFSSpecial> specials = List.of(
              BFSSpecial.of("Mechanized"), BFSSpecial.of("Swarm"), BFSSpecial.of("Popup"));
        asset.setSpecials(specials);
        StringBuffer report = new StringBuffer();

        assertFalse(new TestAsset(asset, new TestXMLOption(), null).correctEntity(report));
        assertEquals(3, report.toString().lines().count());
        assertEquals(specials, asset.getSpecials());
    }

    @Test
    void factoryRoutesAssetsToTheirVerifier() {
        BattlefieldSupportAsset asset = new BattlefieldSupportAsset();
        asset.addSpecial(BFSSpecial.of("Popup"));
        TestAsset verifier = assertInstanceOf(TestAsset.class, TestEntity.getEntityVerifier(asset));

        assertFalse(verifier.correctEntity(new StringBuffer()));
        assertTrue(verifier.printEntity().toString().contains("Popup is not allowed"));
        assertDoesNotThrow(verifier::printWeightCalculation);
    }
}
