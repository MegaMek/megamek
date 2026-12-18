/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version.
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
 */
package megamek.common.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayOutputStream;

import megamek.common.net.enums.PacketCommand;
import megamek.common.net.marshalling.PacketMarshaller;
import megamek.common.net.marshalling.PacketMarshallerFactory;
import megamek.common.net.packets.Packet;
import org.junit.jupiter.api.Test;

class GameChecksumTest {

    @Test
    void checksumMatchesAfterNetworkStyleSerializationRoundTrip() throws Exception {
        Game original = new Game();
        original.setRoundCount(3);
        Packet packet = new Packet(PacketCommand.LOAD_GAME, original, GameChecksum.sha256(original));
        PacketMarshaller marshaller = PacketMarshallerFactory.getInstance()
              .getMarshaller(PacketMarshaller.NATIVE_SERIALIZATION_MARSHALING);
        assertNotNull(marshaller);
        Packet receivedPacket;
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            marshaller.marshall(packet, bytes);
            receivedPacket = marshaller.unmarshall(new java.io.ByteArrayInputStream(bytes.toByteArray()));
        }

        Game received = (Game) receivedPacket.getObject(0);
        assertEquals(packet.getObject(1), GameChecksum.sha256(received));
    }
}
