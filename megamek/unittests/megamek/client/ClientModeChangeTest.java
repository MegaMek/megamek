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
package megamek.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import megamek.common.net.enums.PacketCommand;
import megamek.common.net.enums.PacketFailureCode;
import megamek.common.net.packets.Packet;
import org.junit.jupiter.api.Test;

class ClientModeChangeTest {

    @Test
    void ruleBlockedModeChangeIsNotRetried() {
        TestClient client = new TestClient();

        client.sendModeChange(1, 2, 3);
        client.responses.get(0).accept(new Packet(PacketCommand.PACKET_FAILURE, 1L,
              "blocked", PacketFailureCode.RULE_BLOCKED));

        assertEquals(1, client.responses.size());
    }

    @Test
    void otherModeChangeFailuresAreNotRetried() {
        TestClient client = new TestClient();

        client.sendModeChange(1, 2, 3);
        client.responses.get(0).accept(new Packet(PacketCommand.PACKET_FAILURE, 1L, "failed"));

        assertEquals(1, client.responses.size());
    }

    @Test
    void modeChangeTimeoutAndLateFailureAreNotRetried() {
        TestClient client = new TestClient();

        client.sendModeChange(1, 2, 3);
        client.responses.get(0).accept(new Packet(PacketCommand.PACKET_FAILURE, 1L,
              "The server is taking longer to respond.", PacketFailureCode.TIMEOUT));

        assertEquals(1, client.responses.size());

        client.responses.get(0).accept(new Packet(PacketCommand.PACKET_FAILURE, 1L, "rejected"));

        assertEquals(1, client.responses.size(), "A late server rejection should not trigger another request.");
    }

    @Test
    void confirmedModeChangeIsNotRetried() {
        TestClient client = new TestClient();

        client.sendModeChange(1, 2, 3);
        client.responses.get(0).accept(new Packet(PacketCommand.PACKET_CONFIRMATION, 1L));

        assertEquals(1, client.responses.size());
    }

    private static class TestClient extends Client {
        private final List<Consumer<Packet>> responses = new ArrayList<>();

        private TestClient() {
            super("Test", "localhost", 0);
        }

        @Override
        protected void send(Packet packet, Consumer<Packet> responseHandler) {
            responses.add(responseHandler);
        }
    }
}
