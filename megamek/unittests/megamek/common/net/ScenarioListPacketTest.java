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
package megamek.common.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.InvalidPacketDataException;
import megamek.common.net.packets.Packet;
import megamek.common.scenario.ScenarioSummary;
import org.junit.jupiter.api.Test;

class ScenarioListPacketTest {

    @Test
    void theScenariosArriveAsTheyWereSent() throws InvalidPacketDataException {
        List<ScenarioSummary> scenarios = List.of(new ScenarioSummary("Basic.mms", "Basic Duel", "Two units."),
              new ScenarioSummary("Kell Hounds/Boom/LoweringTheBoom.mms", "Lowering the Boom", ""));

        Packet packet = ScenarioListPacket.create(scenarios, true);
        ScenarioListPacket.Contents contents = ScenarioListPacket.read(packet);

        assertEquals(PacketCommand.SCENARIO_LIST, packet.command());
        assertEquals(scenarios, contents.scenarios());
        assertTrue(contents.passwordNeeded());
    }

    @Test
    void anEmptyListArrivesEmpty() throws InvalidPacketDataException {
        ScenarioListPacket.Contents contents = ScenarioListPacket.read(ScenarioListPacket.create(List.of(), false));

        assertEquals(List.of(), contents.scenarios());
        assertFalse(contents.passwordNeeded());
    }

    @Test
    void arraysOfDifferentLengthsAreRefused() {
        Packet packet = new Packet(PacketCommand.SCENARIO_LIST, new String[] { "a.mms" }, new String[0],
              new String[0], false);

        assertThrows(InvalidPacketDataException.class, () -> ScenarioListPacket.read(packet));
    }

    @Test
    void somethingOtherThanTextArraysIsRefused() {
        Packet packet = new Packet(PacketCommand.SCENARIO_LIST, "a.mms", "A", "B", false);

        assertThrows(InvalidPacketDataException.class, () -> ScenarioListPacket.read(packet));
    }
}
