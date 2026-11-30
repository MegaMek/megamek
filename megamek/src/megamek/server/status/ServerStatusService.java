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

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import megamek.MMConstants;
import megamek.logging.MMLogger;

/**
 * A tiny web service that answers {@code GET /status} with a {@link ServerStatus} as JSON. A dedicated server starts
 * it with the {@code -statusport} option so a web page can show whether anyone is playing.
 *
 * <p>It is meant to sit behind a web server on the same machine (nginx adds HTTPS and the browser access header), so
 * it binds to the loopback address unless told otherwise. It serves nothing but {@code /status}, never player names,
 * and its single thread is a daemon thread, so it can never keep the program running on its own.</p>
 */
public final class ServerStatusService {
    private static final MMLogger LOGGER = MMLogger.create(ServerStatusService.class);

    /** The only path this service answers. */
    public static final String STATUS_PATH = "/status";

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final int HTTP_OK = 200;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_METHOD_NOT_ALLOWED = 405;
    private static final int HTTP_UNAVAILABLE = 503;
    /** Tells {@code sendResponseHeaders} that the response has no body. */
    private static final int NO_BODY = -1;

    private final HttpServer httpServer;
    private final ExecutorService executor;

    private ServerStatusService(HttpServer httpServer, ExecutorService executor) {
        this.httpServer = httpServer;
        this.executor = executor;
    }

    /**
     * Starts the status service.
     *
     * @param address        where to listen, usually from {@link #parseAddress(String)}
     * @param statusSupplier called once per request for the current status
     *
     * @return the running service
     *
     * @throws IOException if the address can't be bound, for example because the port is in use
     */
    public static ServerStatusService start(InetSocketAddress address, Supplier<ServerStatus> statusSupplier)
          throws IOException {
        HttpServer httpServer = HttpServer.create(address, 0);
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Server Status");
            thread.setDaemon(true);
            return thread;
        });
        httpServer.setExecutor(executor);
        httpServer.createContext(STATUS_PATH, exchange -> handle(exchange, statusSupplier));
        httpServer.start();
        LOGGER.info("[ServerStatus] Serving {} on {}", STATUS_PATH, httpServer.getAddress());
        return new ServerStatusService(httpServer, executor);
    }

    /**
     * @return the address the service is listening on, with the real port if port {@code 0} was asked for
     */
    public InetSocketAddress getAddress() {
        return httpServer.getAddress();
    }

    /**
     * Stops the service and frees its port.
     */
    public void stop() {
        httpServer.stop(0);
        executor.shutdownNow();
        LOGGER.info("[ServerStatus] Stopped");
    }

    /**
     * Reads the {@code -statusport} value. A bare port listens on the loopback address only, which is the safe
     * choice behind a local web server. {@code host:port} listens on that address instead; inside a Docker container
     * this must be {@code 0.0.0.0:port}, because a port mapping can't reach the container's own loopback. IPv6
     * addresses go in brackets, as in {@code [::]:2347}.
     *
     * @param text the option value, for example {@code 2347} or {@code 0.0.0.0:2347}
     *
     * @return the address to listen on
     *
     * @throws IllegalArgumentException if the text is not a port or {@code host:port} with a port from 1 to 65535
     */
    public static InetSocketAddress parseAddress(String text) {
        if ((text == null) || text.isBlank()) {
            throw new IllegalArgumentException("a port or host:port is required");
        }
        String trimmed = text.trim();
        int separator = trimmed.lastIndexOf(':');
        boolean isIpv6WithoutPort = trimmed.startsWith("[") && trimmed.endsWith("]");
        if ((separator < 0) || isIpv6WithoutPort) {
            return new InetSocketAddress(InetAddress.getLoopbackAddress(), parsePort(trimmed));
        }
        String host = trimmed.substring(0, separator);
        if (host.startsWith("[") && host.endsWith("]")) {
            host = host.substring(1, host.length() - 1);
        }
        if (host.isBlank()) {
            throw new IllegalArgumentException("host is missing before ':' in '" + text + "'");
        }
        return new InetSocketAddress(host, parsePort(trimmed.substring(separator + 1)));
    }

    private static int parsePort(String portText) {
        int port;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("'" + portText + "' is not a port number", exception);
        }
        if ((port < MMConstants.MIN_PORT) || (port > MMConstants.MAX_PORT)) {
            throw new IllegalArgumentException("port " + port + " is outside 1 to 65535");
        }
        return port;
    }

    private static void handle(HttpExchange exchange, Supplier<ServerStatus> statusSupplier) throws IOException {
        try (exchange) {
            boolean isStatusPath = STATUS_PATH.equals(exchange.getRequestURI().getPath());
            if (!isStatusPath) {
                exchange.sendResponseHeaders(HTTP_NOT_FOUND, NO_BODY);
                return;
            }
            String method = exchange.getRequestMethod();
            boolean isHead = "HEAD".equals(method);
            if (!"GET".equals(method) && !isHead) {
                exchange.getResponseHeaders().set("Allow", "GET, HEAD");
                exchange.sendResponseHeaders(HTTP_METHOD_NOT_ALLOWED, NO_BODY);
                return;
            }

            byte[] body;
            try {
                body = toJson(statusSupplier.get()).getBytes(StandardCharsets.UTF_8);
            } catch (RuntimeException exception) {
                LOGGER.warn("[ServerStatus] Could not read the server status", exception);
                exchange.sendResponseHeaders(HTTP_UNAVAILABLE, NO_BODY);
                return;
            }

            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            if (isHead) {
                exchange.sendResponseHeaders(HTTP_OK, NO_BODY);
                return;
            }
            exchange.sendResponseHeaders(HTTP_OK, body.length);
            try (OutputStream responseBody = exchange.getResponseBody()) {
                responseBody.write(body);
            }
        }
    }

    /**
     * @param status the status to write
     *
     * @return the status as a single line of JSON
     */
    static String toJson(ServerStatus status) {
        try {
            return JSON_MAPPER.writeValueAsString(status);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not write the server status as JSON", exception);
        }
    }
}
