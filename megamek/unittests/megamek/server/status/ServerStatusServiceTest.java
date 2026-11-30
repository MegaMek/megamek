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

package megamek.server.status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ServerStatusServiceTest {
    private static final ServerStatus LOBBY_STATUS = new ServerStatus("0.51.02", "LOUNGE", true, 0, 2, 1, 0, 0, 3,
          false);

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private ServerStatusService service;

    @AfterEach
    void stopService() {
        if (service != null) {
            service.stop();
        }
    }

    // region parseAddress

    @Test
    void barePortListensOnLoopbackOnly() {
        InetSocketAddress address = ServerStatusService.parseAddress("2347");
        assertEquals(2347, address.getPort());
        assertEquals(InetAddress.getLoopbackAddress(), address.getAddress());
    }

    @Test
    void hostAndPortListensOnThatHost() {
        InetSocketAddress address = ServerStatusService.parseAddress("0.0.0.0:2347");
        assertEquals(2347, address.getPort());
        assertTrue(address.getAddress().isAnyLocalAddress());
    }

    @Test
    void bracketedIpv6HostIsRead() {
        InetSocketAddress address = ServerStatusService.parseAddress("[::1]:2347");
        assertEquals(2347, address.getPort());
        assertTrue(address.getAddress().isLoopbackAddress());
    }

    @Test
    void badValuesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress(""));
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress("status"));
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress("0"));
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress("70000"));
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress(":2347"));
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress("0.0.0.0:"));
    }

    @Test
    void ipv6WithoutBracketsIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress("::1:2347"));
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress("::2347"));
        assertThrows(IllegalArgumentException.class, () -> ServerStatusService.parseAddress("[::1]"));
    }

    // endregion parseAddress

    // region serving

    @Test
    void getStatusAnswersWithJson() throws Exception {
        startOnFreePort(() -> LOBBY_STATUS);

        HttpResponse<String> response = send("GET", ServerStatusService.STATUS_PATH);

        assertEquals(200, response.statusCode());
        assertEquals(ServerStatusService.toJson(LOBBY_STATUS), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        assertEquals("no-store", response.headers().firstValue("Cache-Control").orElse(""));
    }

    @Test
    void eachRequestReadsTheStatusAgain() throws Exception {
        ServerStatus inGame = new ServerStatus("0.51.02", "FIRING", false, 6, 4, 0, 0, 0, 4, false);
        ServerStatus[] current = { LOBBY_STATUS };
        startOnFreePort(() -> current[0]);

        assertEquals(ServerStatusService.toJson(LOBBY_STATUS), send("GET", "/status").body());
        current[0] = inGame;
        assertEquals(ServerStatusService.toJson(inGame), send("GET", "/status").body());
    }

    @Test
    void onlyTheStatusPathIsServed() throws Exception {
        startOnFreePort(() -> LOBBY_STATUS);

        assertEquals(404, send("GET", "/").statusCode());
        assertEquals(404, send("GET", "/status/extra").statusCode());
        assertEquals(404, send("GET", "/statusx").statusCode());
    }

    @Test
    void otherMethodsAreRefused() throws Exception {
        startOnFreePort(() -> LOBBY_STATUS);

        HttpResponse<String> response = send("POST", "/status");

        assertEquals(405, response.statusCode());
        assertEquals("GET, HEAD", response.headers().firstValue("Allow").orElse(""));
    }

    @Test
    void headAnswersWithoutABody() throws Exception {
        startOnFreePort(() -> LOBBY_STATUS);

        HttpResponse<String> response = send("HEAD", "/status");

        assertEquals(200, response.statusCode());
        assertEquals("", response.body());
    }

    @Test
    void aStatusThatFailsToBuildGivesServiceUnavailable() throws Exception {
        startOnFreePort(() -> {
            throw new IllegalStateException("game not ready");
        });

        assertEquals(503, send("GET", "/status").statusCode());
    }

    @Test
    void stopFreesThePort() throws Exception {
        startOnFreePort(() -> LOBBY_STATUS);
        InetSocketAddress address = service.getAddress();
        service.stop();
        service = null;

        service = ServerStatusService.start(address, () -> LOBBY_STATUS);
        assertEquals(200, send("GET", "/status").statusCode());
    }

    @Test
    void aClientThatNeverFinishesItsRequestDoesNotBlockOthers() throws Exception {
        startOnFreePort(() -> LOBBY_STATUS);
        InetSocketAddress address = service.getAddress();

        try (Socket stalledClient = new Socket(address.getAddress(), address.getPort())) {
            // Headers without the closing blank line: the JDK waits for the rest on a request thread.
            stalledClient.getOutputStream()
                  .write("GET /status HTTP/1.1\r\nHost: x\r\n".getBytes(StandardCharsets.US_ASCII));
            stalledClient.getOutputStream().flush();

            assertEquals(200, send("GET", "/status").statusCode());
        }
    }

    @Test
    void startingSetsARequestTimeLimit() throws Exception {
        startOnFreePort(() -> LOBBY_STATUS);

        assertNotNull(System.getProperty(ServerStatusService.REQUEST_TIMEOUT_PROPERTY));
    }

    // endregion serving

    private void startOnFreePort(Supplier<ServerStatus> statusSupplier) throws IOException {
        service = ServerStatusService.start(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
              statusSupplier);
    }

    private HttpResponse<String> send(String method, String path) throws IOException, InterruptedException {
        InetSocketAddress address = service.getAddress();
        URI uri = URI.create("http://" + address.getAddress().getHostAddress() + ':' + address.getPort() + path);
        HttpRequest request = HttpRequest.newBuilder(uri)
              .timeout(Duration.ofSeconds(5))
              .method(method, HttpRequest.BodyPublishers.noBody())
              .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
