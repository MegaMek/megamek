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

package megamek.common.net.marshalling;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import org.junit.jupiter.api.Test;

class NativeSerializationMarshallerTest {

    private final NativeSerializationMarshaller marshaller = new NativeSerializationMarshaller();

    @Test
    void packetNumberAndPayloadSurviveMarshalling() throws Exception {
        Packet packet = new Packet(PacketCommand.ENTITY_MOVE, 42, "payload").withPacketNumber(987654321L);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        marshaller.marshall(packet, output);

        Packet received = marshaller.unmarshall(new ByteArrayInputStream(output.toByteArray()));
        assertEquals(packet.packetNumber(), received.packetNumber());
        assertEquals(packet.command(), received.command());
        assertArrayEquals(packet.data(), received.data());

        ObjectInputStream oldPeerInput = new ObjectInputStream(new ByteArrayInputStream(output.toByteArray()));
        assertEquals(packet.command().ordinal(), oldPeerInput.readInt());
        assertArrayEquals(packet.data(), (Object[]) oldPeerInput.readObject());
    }

    @Test
    void packetsWithoutNumbersKeepTheDefaultNumber() {
        assertEquals(0, new Packet(PacketCommand.CHAT, "message").packetNumber());
    }

    @Test
    void packetsFromPeersWithoutNumberMetadataRemainReadable() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ObjectOutputStream oldPeerOutput = new ObjectOutputStream(output);
        oldPeerOutput.writeInt(PacketCommand.CHAT.ordinal());
        oldPeerOutput.writeObject(new Object[] { "message" });
        oldPeerOutput.flush();

        Packet received = marshaller.unmarshall(new ByteArrayInputStream(output.toByteArray()));
        assertEquals(0, received.packetNumber());
        assertArrayEquals(new Object[] { "message" }, received.data());
    }
}
