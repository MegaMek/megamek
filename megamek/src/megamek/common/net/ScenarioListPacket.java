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

import java.util.ArrayList;
import java.util.List;

import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.InvalidPacketDataException;
import megamek.common.net.packets.Packet;
import megamek.common.scenario.ScenarioSummary;

/**
 * Packs and unpacks the {@link PacketCommand#SCENARIO_LIST} packet: the scenarios a server can start, for the scenario
 * chooser a player opens in the lobby. The scenarios travel as three plain text arrays, since only plain types pass
 * the network filter.
 */
public final class ScenarioListPacket {

    /**
     * The scenarios a server offers.
     *
     * @param scenarios      the scenarios, each with its path below the server's scenarios folder
     * @param passwordNeeded whether this player must give the server password to start one
     */
    public record Contents(List<ScenarioSummary> scenarios, boolean passwordNeeded) {}

    private ScenarioListPacket() {
    }

    /**
     * @return the {@link PacketCommand#SCENARIO_LIST} packet for the scenarios
     */
    public static Packet create(List<ScenarioSummary> scenarios, boolean passwordNeeded) {
        String[] fileNames = new String[scenarios.size()];
        String[] names = new String[scenarios.size()];
        String[] descriptions = new String[scenarios.size()];
        for (int i = 0; i < scenarios.size(); i++) {
            ScenarioSummary scenario = scenarios.get(i);
            fileNames[i] = scenario.fileName();
            names[i] = scenario.name();
            descriptions[i] = scenario.description();
        }
        return new Packet(PacketCommand.SCENARIO_LIST, fileNames, names, descriptions, passwordNeeded);
    }

    /**
     * @return the scenarios in a {@link PacketCommand#SCENARIO_LIST} packet
     *
     * @throws InvalidPacketDataException when the packet does not hold three text arrays of the same length and a
     *                                    {@code boolean}
     */
    public static Contents read(Packet packet) throws InvalidPacketDataException {
        String[] fileNames = textArray(packet, 0);
        String[] names = textArray(packet, 1);
        String[] descriptions = textArray(packet, 2);
        if ((names.length != fileNames.length) || (descriptions.length != fileNames.length)) {
            throw new InvalidPacketDataException("The scenario list arrays differ in length");
        }
        List<ScenarioSummary> scenarios = new ArrayList<>();
        for (int i = 0; i < fileNames.length; i++) {
            scenarios.add(new ScenarioSummary(fileNames[i], names[i], descriptions[i]));
        }
        return new Contents(scenarios, packet.getBooleanValue(3));
    }

    private static String[] textArray(Packet packet, int index) throws InvalidPacketDataException {
        if (packet.getObject(index) instanceof String[] texts) {
            return texts;
        }
        throw new InvalidPacketDataException("Expected a String[] at index " + index + " of the scenario list");
    }
}
