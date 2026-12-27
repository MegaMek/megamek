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
package megamek.common.loaders;

import static java.nio.charset.StandardCharsets.UTF_8;
import static megamek.common.units.ConvInfantry.LOC_INFANTRY;
import static megamek.common.units.Crew.DEATH;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;

import megamek.common.units.EjectedCrew;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MULParserEjectedCrewTest {

    @ParameterizedTest
    @CsvSource({ "Pilot, 1, 0", "Vehicle Crew, 5, 2" })
    void damageSurvivesEitherElementOrder(String chassis, int original, int remaining) throws Exception {
        String location = """
              <location index="0"><armor points="%d" type="Internal"/></location>
              """.formatted(remaining);
        String strength = "<ONumberOfMen number=\"%d\"/>".formatted(original);

        for (String elements : new String[] { location + strength, strength + location }) {
            EjectedCrew crew = parse(chassis, elements);

            assertEquals(original, crew.getOInternal(LOC_INFANTRY));
            assertEquals(remaining, crew.getInternalForReal(LOC_INFANTRY));
            assertEquals(remaining, crew.getActiveTroopers());
            assertEquals(remaining, crew.getShootingStrength());
        }
    }

    @Test
    void woundedPilotWithoutLocationDamageRetainsFullStrength() throws Exception {
        EjectedCrew pilot = parse("Pilot", """
              <pilot name="Alex" gunnery="4" piloting="5" hits="2" ejected="true"/>
              <ONumberOfMen number="1"/>
              """);

        assertEquals(1, pilot.getOInternal(LOC_INFANTRY));
        assertEquals(1, pilot.getActiveTroopers());
        assertTrue(pilot.getCrew().isEjected());
        assertEquals(2, pilot.getCrew().getHits());
        assertFalse(pilot.getCrew().isDead());
    }

    @Test
    void deadPilotRemainsDeadAfterEjectionIsRestored() throws Exception {
        EjectedCrew pilot = parse("Pilot", """
              <pilot name="Alex" gunnery="4" piloting="5" hits="Dead" ejected="true"/>
              <ONumberOfMen number="1"/>
              """, "Alex is dead.\n");

        assertTrue(pilot.getCrew().isEjected());
        assertTrue(pilot.getCrew().isDead());
        assertEquals(DEATH, pilot.getCrew().getHits());
    }

    @Test
    void legacyPilotWithoutOriginalStrengthStillLoadsDamage() throws Exception {
        EjectedCrew pilot = parse("MekWarrior", """
              <location index="0"><armor points="0" type="Internal"/></location>
              """);

        assertEquals(0, pilot.getActiveTroopers());
    }

    private static EjectedCrew parse(String chassis, String elements) throws Exception {
        return parse(chassis, elements, null);
    }

    private static EjectedCrew parse(String chassis, String elements, String expectedWarning) throws Exception {
        String mul = """
              <record version="0.47.6">
                  <survivors>
                      <entity chassis="%s">%s</entity>
                  </survivors>
              </record>
              """.formatted(chassis, elements);
        MULParser parser = new MULParser(new ByteArrayInputStream(mul.getBytes(UTF_8)), null);
        assertEquals(expectedWarning, parser.getWarningMessage());
        return assertInstanceOf(EjectedCrew.class, parser.getSurvivors().getFirst());
    }
}
