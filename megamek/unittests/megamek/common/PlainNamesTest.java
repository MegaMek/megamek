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
package megamek.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;

import megamek.common.force.Force;
import megamek.common.icons.Camouflage;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.Dropship;
import megamek.common.units.Entity;
import megamek.common.units.LAMPilot;
import megamek.common.units.LandAirMek;
import megamek.common.util.SerializationHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Names must stay plain text however they reach the game: typed, received from another program or loaded. */
class PlainNamesTest {

    private static final String TAGGED = "<i>Bob</i>";
    private static final String CLEANED = "(i)Bob(/i)";
    private static final String PLACEHOLDER = "PlaceholderName";

    @ParameterizedTest
    @ValueSource(strings = { "", "O'Brien", "Smith & Sons", "The \"Duke\"", "Jos\u00e9 \u0416", "Tom &amp; Jerry" })
    void ordinaryNamesAreKept(String name) {
        assertEquals(name, PlainNames.clean(name));
    }

    @Test
    void tagsBecomePlainText() {
        assertEquals(CLEANED, PlainNames.clean(TAGGED));
        assertNull(PlainNames.clean(null));
    }

    @Test
    @DisplayName("names set in the program are cleaned")
    void settersClean() {
        assertEquals(CLEANED, new Player(0, TAGGED).getName());
        assertEquals(CLEANED, new Force(TAGGED, 0, new Camouflage()).getName());

        Crew crew = new Crew(CrewType.SINGLE);
        crew.setName(TAGGED, 0);
        crew.setNickname(TAGGED, 0);
        assertEquals(CLEANED, crew.getName(0));
        assertEquals(CLEANED, crew.getNickname(0));

        Entity unit = new BipedMek();
        unit.setChassis(TAGGED);
        unit.setModel(TAGGED);
        unit.setClanChassisName(TAGGED);
        assertEquals(CLEANED + " (" + CLEANED + ") " + CLEANED, unit.getShortNameRaw());
    }

    @Test
    @DisplayName("names in objects received over the network are cleaned")
    void receivedObjectsAreCleaned() throws Exception {
        Player player = new Player(0, "");
        setField(Player.class, player, "name", TAGGED);
        assertEquals(CLEANED, sendAndReceive(player).getName());

        Force force = new Force("Lance", 0, new Camouflage());
        setField(Force.class, force, "name", TAGGED);
        assertEquals(CLEANED, sendAndReceive(force).getName());

        for (Crew crew : new Crew[] { new Crew(CrewType.TRIPOD), new LAMPilot(new LandAirMek(0, 0, LandAirMek.LAM_STANDARD)) }) {
            int lastSlot = crew.getSlotCount() - 1;
            crew.getNames()[lastSlot] = TAGGED;
            crew.getNicknames()[lastSlot] = TAGGED;
            Crew received = sendAndReceive(crew);
            assertEquals(CLEANED, received.getName(lastSlot));
            assertEquals(CLEANED, received.getNickname(lastSlot));
        }

        for (Entity unit : new Entity[] { new BipedMek(), new Dropship() }) {
            setField(Entity.class, unit, "chassis", TAGGED);
            setField(Entity.class, unit, "model", TAGGED);
            setField(Entity.class, unit, "displayName", TAGGED);
            Entity received = sendAndReceive(unit);
            assertEquals(CLEANED, received.getChassis());
            assertEquals(CLEANED, received.getModel());
            assertEquals(CLEANED, received.getDisplayName());
        }
    }

    @Test
    @DisplayName("names in a saved game are cleaned when it loads")
    void loadedObjectsAreCleaned() {
        assertEquals(CLEANED, saveAndLoad(new Player(0, PLACEHOLDER)).getName());
        assertEquals(CLEANED, saveAndLoad(new Force(PLACEHOLDER, 0, new Camouflage())).getName());

        Entity unit = new BipedMek();
        unit.setChassis(PLACEHOLDER);
        unit.setModel("");
        unit.setCrew(new Crew(CrewType.SINGLE));
        unit.getCrew().setName(PLACEHOLDER, 0);
        Entity loaded = saveAndLoad(unit);
        assertEquals(CLEANED, loaded.getChassis());
        assertEquals(CLEANED, loaded.getCrew().getName(0));
    }

    @SuppressWarnings("unchecked")
    private static <T> T sendAndReceive(T object) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(object);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (T) input.readObject();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T saveAndLoad(T object) {
        String xml = SerializationHelper.getSaveGameXStream().toXML(object)
              .replace(PLACEHOLDER, "&lt;i&gt;Bob&lt;/i&gt;");
        return (T) SerializationHelper.getLoadSaveGameXStream().fromXML(xml);
    }

    private static void setField(Class<?> type, Object object, String fieldName, Object value) throws Exception {
        Field field = type.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(object, value);
    }
}
