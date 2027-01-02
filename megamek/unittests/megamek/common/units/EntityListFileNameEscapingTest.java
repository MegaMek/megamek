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
package megamek.common.units;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;

import megamek.common.Player;
import megamek.common.equipment.EquipmentType;
import megamek.common.force.Force;
import megamek.common.force.Forces;
import megamek.common.game.Game;
import megamek.common.icons.Camouflage;
import megamek.common.loaders.MULParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** A unit file must stay readable whatever a player types into a name. */
class EntityListFileNameEscapingTest {

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @ParameterizedTest
    @ValueSource(strings = { "Smith & Sons", "<i>Bob</i>", "O'Brien", "The \"Duke\"", "Tom &amp; Jerry",
                             "Jos\u00e9 \u0416", "Kai Allard-Liao" })
    @DisplayName("every name survives being written to a unit file and read back")
    void namesSurviveTheRoundTrip(String name) throws Exception {
        Entity entity = createEjectedPilot(name);

        MULParser parser = new MULParser(new ByteArrayInputStream(toMul(entity).getBytes(StandardCharsets.UTF_8)),
              null);

        assertEquals(1, parser.getEntities().size());
        Entity loaded = parser.getEntities().getFirst();
        assertEquals(name, loaded.getCrew().getName(0));
        assertEquals(name, loaded.getCrew().getNickname(0));
        assertEquals(name + "|0||", loaded.getForceString());
        assertEquals(name, loaded.getCrew().getExtraDataValue(0, Crew.MAP_SURNAME));
    }

    @ParameterizedTest
    @ValueSource(strings = { "Smith & Sons", "<i>Bob</i>", "O'Brien", "The \"Duke\"" })
    @DisplayName("unit names and camouflage names are written exactly once escaped")
    void unitAndCamouflageNamesAreEscaped(String name) throws Exception {
        Entity entity = createEjectedPilot("Alex");
        entity.setChassis(name);
        entity.setModel(name);
        entity.setCamouflage(new Camouflage(name, name));

        Document document = DocumentBuilderFactory.newInstance()
              .newDocumentBuilder()
              .parse(new ByteArrayInputStream(toMul(entity).getBytes(StandardCharsets.UTF_8)));
        Element element = (Element) document.getElementsByTagName(MULParser.ELE_ENTITY).item(0);

        assertEquals(name, element.getAttribute(MULParser.ATTR_CHASSIS));
        assertEquals(name, element.getAttribute(MULParser.ATTR_MODEL));
        assertEquals(name, element.getAttribute(MULParser.ATTR_CAMO_CATEGORY));
        assertEquals(name, element.getAttribute(MULParser.ATTR_CAMO_FILENAME));
    }

    @Test
    @DisplayName("a force made in the lobby keeps its name through the file")
    void lobbyForceNameSurvives() throws Exception {
        Entity entity = createEjectedPilot("Alex");
        entity.setForceString("");
        Game game = entity.getGame();
        game.addEntity(entity);
        int forceId = game.getForces().addTopLevelForce(new Force("Smith & Sons", 0, new Camouflage()),
              entity.getOwner());
        game.getForces().addEntity(entity, forceId);

        MULParser parser = new MULParser(new ByteArrayInputStream(toMul(entity).getBytes(StandardCharsets.UTF_8)),
              null);

        assertEquals("Smith & Sons",
              Forces.parseForceString(parser.getEntities().getFirst()).getFirst().getName());
    }

    @Test
    @DisplayName("a plain name is written unchanged")
    void plainNameIsWrittenUnchanged() throws Exception {
        assertTrue(toMul(createEjectedPilot("Alex")).contains(MULParser.ATTR_NAME + "=\"Alex\""));
    }

    private static Entity createEjectedPilot(String name) {
        Game game = new Game();
        game.addPlayer(0, new Player(0, "Test Player"));
        EjectedCrew pilot = new EjectedCrew();
        pilot.setGame(game);
        pilot.setId(game.getNextEntityId());
        pilot.setChassis(EjectedCrew.VEE_EJECT_NAME);
        pilot.setModel("");
        pilot.setOwner(game.getPlayer(0));
        pilot.setCrew(new Crew(CrewType.SINGLE));
        pilot.getCrew().setName(name, 0);
        pilot.getCrew().setNickname(name, 0);
        pilot.setForceString(name + "|0||");
        pilot.getCrew().setExtraDataForCrewMember(0, new HashMap<>(Map.of(Crew.MAP_SURNAME, name)));
        return pilot;
    }

    private static String toMul(Entity entity) throws Exception {
        StringWriter writer = new StringWriter();
        EntityListFile.writeEntityList(writer, new ArrayList<>(List.of(entity)));
        return "<unit version=\"0.51.0\">" + writer + "</unit>";
    }
}
