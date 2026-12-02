/*
 * Copyright (c) 2000-2005 - Ben Mazur (bmazur@sev.org)
 * Copyright (c) 2013 - Edward Cullen (eddy@obsessedcomputers.co.uk)
 * Copyright (C) 2016-2025 The MegaMek Team. All Rights Reserved.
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.xml.bind.JAXBContext;
import org.junit.jupiter.api.Test;

/**
 * @author nderwin
 */
class EntityVerifierTest {

    @Test
    void testEmpty() {
        File file = new File(getClass().getResource("empty-verifier-options.xml").getFile());

        EntityVerifier result = EntityVerifier.getInstance(file);

        assertNotNull(result.aeroOption);
        assertNotNull(result.baOption);
        assertNotNull(result.mekOption);
        assertNotNull(result.tankOption);

        assertEquals(Ceil.HALF_TON, result.aeroOption.getWeightCeilingEngine());
        assertEquals(Ceil.HALF_TON, result.aeroOption.getWeightCeilingStructure());
        assertEquals(Ceil.HALF_TON, result.aeroOption.getWeightCeilingArmor());
        assertEquals(Ceil.HALF_TON, result.aeroOption.getWeightCeilingControls());
        assertEquals(Ceil.TON, result.aeroOption.getWeightCeilingWeapons());
        assertEquals(Ceil.TON, result.aeroOption.getWeightCeilingTargComp());
        assertEquals(Ceil.HALF_TON, result.aeroOption.getWeightCeilingTurret());
        assertEquals(Ceil.HALF_TON, result.aeroOption.getWeightCeilingLifting());
        assertEquals(Ceil.HALF_TON, result.aeroOption.getWeightCeilingPowerAmp());
        assertEquals(Ceil.HALF_TON, result.aeroOption.getWeightCeilingGyro());
        assertEquals(0.25f, result.aeroOption.getMaxOverweight(), 0.0f);
        assertTrue(result.aeroOption.showOverweightedEntity());
        assertEquals(1.0f, result.aeroOption.getMinUnderweight(), 0.0f);
        assertFalse(result.aeroOption.showUnderweightEntity());
        assertFalse(result.aeroOption.ignoreFailedEquip("Claw (THB)"));
        assertFalse(result.aeroOption.skip());
        assertTrue(result.aeroOption.showCorrectArmor());
        assertTrue(result.aeroOption.showCorrectCritical());
        assertTrue(result.aeroOption.showFailedEquip());
        assertEquals(0, result.aeroOption.getTargetingComputerCrits());
        assertEquals(70, result.aeroOption.getPrintSize());
    }

    private static EntityVerifier loadFromString(String xml) throws Exception {
        try (InputStream is = new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))) {
            return EntityVerifier.load(is);
        }
    }

    @Test
    void testInvalidWeightCeilingsAreRestoredToDefaults() throws Exception {
        String xml = """
              <entityverifier>
                  <mek>
                      <ceilWeight>
                          <engine>Half Ton</engine>
                          <structure></structure>
                          <armor>half_ton</armor>
                          <controls>HALF_TON</controls>
                          <weapons>NOT_A_CEIL</weapons>
                          <targcomp>TON</targcomp>
                          <gyro>   </gyro>
                      </ceilWeight>
                  </mek>
                  <tank>
                      <ceilWeight>
                          <turret>BAD</turret>
                          <lifting>BAD</lifting>
                          <poweramp>BAD</poweramp>
                      </ceilWeight>
                  </tank>
              </entityverifier>
              """;

        EntityVerifier result = loadFromString(xml);

        assertEquals(Ceil.HALF_TON, result.mekOption.getWeightCeilingEngine());
        assertEquals(Ceil.HALF_TON, result.mekOption.getWeightCeilingStructure());
        assertEquals(Ceil.HALF_TON, result.mekOption.getWeightCeilingArmor());
        assertEquals(Ceil.HALF_TON, result.mekOption.getWeightCeilingControls());
        assertEquals(Ceil.TON, result.mekOption.getWeightCeilingWeapons());
        assertEquals(Ceil.TON, result.mekOption.getWeightCeilingTargComp());
        assertEquals(Ceil.HALF_TON, result.mekOption.getWeightCeilingGyro());

        assertEquals(Ceil.HALF_TON, result.tankOption.getWeightCeilingTurret());
        assertEquals(Ceil.HALF_TON, result.tankOption.getWeightCeilingLifting());
        assertEquals(Ceil.HALF_TON, result.tankOption.getWeightCeilingPowerAmp());
    }

    @Test
    void testValidNonDefaultWeightCeilingsAreKept() throws Exception {
        String xml = """
              <entityverifier>
                  <protomek>
                      <ceilWeight>
                          <engine>KILO</engine>
                          <structure>KILO</structure>
                          <armor>KILO</armor>
                      </ceilWeight>
                  </protomek>
              </entityverifier>
              """;

        EntityVerifier result = loadFromString(xml);

        assertEquals(Ceil.KILO, result.protomekOption.getWeightCeilingEngine());
        assertEquals(Ceil.KILO, result.protomekOption.getWeightCeilingStructure());
        assertEquals(Ceil.KILO, result.protomekOption.getWeightCeilingArmor());
        assertTrue(result.protomekOption.restoreInvalidWeightCeilings().isEmpty());
    }

    @Test
    void testRestoreInvalidWeightCeilingsReportsRestoredValues() throws Exception {
        String xml = """
              <entityverifier>
                  <mek>
                      <ceilWeight>
                          <structure>NOT_A_CEIL</structure>
                      </ceilWeight>
                  </mek>
              </entityverifier>
              """;
        JAXBContext jc = JAXBContext.newInstance(EntityVerifier.class);
        EntityVerifier raw = (EntityVerifier) jc.createUnmarshaller()
              .unmarshal(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

        // Confirms the underlying problem: an unrecognized value is silently read as null
        assertNull(raw.mekOption.getWeightCeilingStructure());

        assertEquals(List.of("structure"), raw.mekOption.restoreInvalidWeightCeilings());
        assertEquals(Ceil.HALF_TON, raw.mekOption.getWeightCeilingStructure());
    }

    @Test
    void testLegacySpellingFromPre2025ConfigIsAccepted() throws Exception {
        // UnitVerifierOptions.xml shipped before September 2025 used HALFTON instead of HALF_TON
        // (see MegaMek/megameklab#2458)
        String xml = """
              <entityverifier>
                  <mek>
                      <ceilWeight>
                          <engine>HALFTON</engine>
                          <structure>HALFTON</structure>
                          <armor>HALFTON</armor>
                          <controls>HALFTON</controls>
                          <weapons>TON</weapons>
                          <targcomp>TON</targcomp>
                          <gyro>HALFTON</gyro>
                      </ceilWeight>
                  </mek>
                  <tank>
                      <ceilWeight>
                          <engine>HALFTON</engine>
                          <turret>HALFTON</turret>
                          <lifting>HALFTON</lifting>
                          <poweramp>HALFTON</poweramp>
                      </ceilWeight>
                  </tank>
              </entityverifier>
              """;
        JAXBContext jc = JAXBContext.newInstance(EntityVerifier.class);
        EntityVerifier raw = (EntityVerifier) jc.createUnmarshaller()
              .unmarshal(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

        // Read directly, with nothing needing to be restored
        assertTrue(raw.mekOption.restoreInvalidWeightCeilings().isEmpty());
        assertTrue(raw.tankOption.restoreInvalidWeightCeilings().isEmpty());
        assertEquals(Ceil.HALF_TON, raw.mekOption.getWeightCeilingEngine());
        assertEquals(Ceil.HALF_TON, raw.mekOption.getWeightCeilingStructure());
        assertEquals(Ceil.HALF_TON, raw.mekOption.getWeightCeilingGyro());
        assertEquals(Ceil.TON, raw.mekOption.getWeightCeilingWeapons());
        assertEquals(Ceil.HALF_TON, raw.tankOption.getWeightCeilingTurret());
        assertEquals(Ceil.HALF_TON, raw.tankOption.getWeightCeilingPowerAmp());
    }

    @Test
    void testCeilAdapterIsLenientButRejectsUnknownValues() {
        TestXMLOption.CeilAdapter adapter = new TestXMLOption.CeilAdapter();
        assertEquals(Ceil.HALF_TON, adapter.unmarshal("HALF_TON"));
        assertEquals(Ceil.HALF_TON, adapter.unmarshal("HALFTON"));
        assertEquals(Ceil.HALF_TON, adapter.unmarshal("  half_ton  "));
        assertEquals(Ceil.HALF_TON, adapter.unmarshal("Half Ton"));
        assertEquals(Ceil.QUARTER_TON, adapter.unmarshal("quarter-ton"));
        assertEquals(Ceil.TENTH_TON, adapter.unmarshal("TENTHTON"));
        assertEquals(Ceil.TON, adapter.unmarshal("ton"));
        assertEquals(Ceil.KILO, adapter.unmarshal("KILO"));
        assertNull(adapter.unmarshal("NOT_A_CEIL"));
        assertNull(adapter.unmarshal("HALF"));
        assertNull(adapter.unmarshal(""));
        assertNull(adapter.unmarshal("   "));
        assertNull(adapter.unmarshal(null));
        assertEquals("HALF_TON", adapter.marshal(Ceil.HALF_TON));
    }
}
