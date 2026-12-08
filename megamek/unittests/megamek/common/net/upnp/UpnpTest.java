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
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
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

package megamek.common.net.upnp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

class UpnpTest {

    private static final String SERVICE_TYPE = "urn:schemas-upnp-org:service:WANIPConnection:1";
    private static final int TEST_PORT = 12_345;

    private HttpServer server;
    private final List<String> soapRequests = new CopyOnWriteArrayList<>();
    private String deviceDescription;
    private String mappedInternalClient = "127.0.0.1";
    private int mappedInternalPort = TEST_PORT;

    @BeforeEach
    void startMockGateway() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/description.xml", this::serveDescription);
        server.createContext("/control", this::serveSoapResponse);
        server.start();
        deviceDescription = """
              <?xml version="1.0"?>
              <root xmlns="urn:schemas-upnp-org:device-1-0">
                <device><serviceList><service>
                  <serviceType>%s</serviceType>
                  <controlURL>/control</controlURL>
                </service></serviceList></device>
              </root>
              """.formatted(SERVICE_TYPE);
    }

    @AfterEach
    void stopMockGateway() {
        server.stop(0);
    }

    @Test
    void opensAndClosesTcpAndUdpPortMappings() throws Exception {
        Gateway gateway = createGateway();

        assertTrue(gateway.openPort(TEST_PORT, false), "TCP mapping should be created");
        assertTrue(gateway.openPort(TEST_PORT, true), "UDP mapping should be created");
        assertTrue(gateway.closePort(TEST_PORT, false), "TCP mapping should be removed");
        assertTrue(gateway.closePort(TEST_PORT, true), "UDP mapping should be removed");

        assertEquals(4, soapRequests.size());
        assertSoapRequest(soapRequests.get(0), "AddPortMapping", "TCP");
        assertSoapRequest(soapRequests.get(1), "AddPortMapping", "UDP");
        assertSoapRequest(soapRequests.get(2), "DeletePortMapping", "TCP");
        assertSoapRequest(soapRequests.get(3), "DeletePortMapping", "UDP");
    }

    @Test
    void rejectsGatewayDescriptionWithDoctype() throws Exception {
        deviceDescription = """
              <!DOCTYPE root [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
              <root xmlns="urn:schemas-upnp-org:device-1-0">&xxe;</root>
              """;

        assertThrows(SAXException.class, this::createGateway);
        assertTrue(soapRequests.isEmpty(), "Rejected descriptions must not trigger SOAP requests");
    }

    @Test
    void rejectsDescriptionUrlThatDoesNotPointToDiscoveredGateway() throws Exception {
        byte[] response = ("HTTP/1.1 200 OK\r\n"
              + "LOCATION: http://127.0.0.2:" + server.getAddress().getPort() + "/description.xml\r\n\r\n")
              .getBytes(StandardCharsets.US_ASCII);

        assertThrows(IOException.class, () -> new Gateway(response, loopbackAddress(), loopbackAddress()));
    }

    @Test
    void rejectsInvalidPorts() throws Exception {
        Gateway gateway = createGateway();

        assertThrows(IllegalArgumentException.class, () -> gateway.openPort(-1, false));
        assertThrows(IllegalArgumentException.class, () -> gateway.closePort(65_536, false));
    }

    @Test
    void identifiesTcpMappingOnlyWhenItTargetsThisMachineAndGamePort() throws Exception {
        Gateway gateway = createGateway();

        assertTrue(gateway.isMappedToLocalClient(TEST_PORT, false));

        mappedInternalClient = "127.0.0.2";
        assertFalse(gateway.isMappedToLocalClient(TEST_PORT, false));

        mappedInternalClient = "127.0.0.1";
        mappedInternalPort = TEST_PORT + 1;
        assertFalse(gateway.isMappedToLocalClient(TEST_PORT, false));
    }

    private Gateway createGateway() throws Exception {
        String location = "http://127.0.0.1:" + server.getAddress().getPort() + "/description.xml";
        byte[] response = ("HTTP/1.1 200 OK\r\nLOCATION: " + location + "\r\n\r\n")
              .getBytes(StandardCharsets.US_ASCII);
        return new Gateway(response, loopbackAddress(), loopbackAddress());
    }

    private static Inet4Address loopbackAddress() throws IOException {
        return (Inet4Address) InetAddress.getByName("127.0.0.1");
    }

    private void serveDescription(HttpExchange exchange) throws IOException {
        sendResponse(exchange, deviceDescription);
    }

    private void serveSoapResponse(HttpExchange exchange) throws IOException {
        String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        soapRequests.add(request);
        String response = request.contains("<u:GetSpecificPortMappingEntry")
              ? """
              <?xml version="1.0" encoding="UTF-8"?>
              <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
                <s:Body><u:GetSpecificPortMappingEntryResponse xmlns:u="%s">
                  <NewInternalClient>%s</NewInternalClient>
                  <NewInternalPort>%d</NewInternalPort>
                </u:GetSpecificPortMappingEntryResponse></s:Body>
              </s:Envelope>
              """.formatted(SERVICE_TYPE, mappedInternalClient, mappedInternalPort)
              : """
              <?xml version="1.0" encoding="UTF-8"?>
              <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
                <s:Body><u:ActionResponse xmlns:u="%s"/></s:Body>
              </s:Envelope>
              """.formatted(SERVICE_TYPE);
        sendResponse(exchange, response);
    }

    private static void sendResponse(HttpExchange exchange, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/xml; charset=utf-8");
        exchange.sendResponseHeaders(200, response.length);
        try (var output = exchange.getResponseBody()) {
            output.write(response);
        }
    }

    private static void assertSoapRequest(String request, String action, String protocol) {
        assertTrue(request.contains("<u:" + action), "SOAP action should be " + action);
        assertTrue(request.contains("<NewProtocol>" + protocol + "</NewProtocol>"));
        assertTrue(request.contains("<NewExternalPort>" + TEST_PORT + "</NewExternalPort>"));
        if ("AddPortMapping".equals(action)) {
            assertTrue(request.contains("<NewInternalPort>" + TEST_PORT + "</NewInternalPort>"));
            assertTrue(request.contains("<NewInternalClient>127.0.0.1</NewInternalClient>"));
        } else {
            assertFalse(request.contains("<NewInternalPort>"));
        }
    }
}
