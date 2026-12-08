/*
 * Portions of this file are derived from work by Federico Dossena
 * Copyright (C) 2015-2018 Federico Dossena
 *
 * Originally licensed under the GNU Lesser General Public License v2.1 or later.
 * Relicensed under the GNU General Public License v3 or later as permitted.
 *
 * Original repository: https://github.com/adolfintel/WaifUPnP
 *
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License, version 3
 * or (at your option) any later version.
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

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import megamek.logging.MMLogger;

/**
 * Searches local network interfaces for UPnP internet gateways.
 */
abstract class GatewayFinder {

    private static final MMLogger LOGGER = MMLogger.create(GatewayFinder.class);
    private static final int SEARCH_TIMEOUT_MILLIS = 3_000;
    private static final int MAX_RESPONSE_BYTES = 1_536;
    private static final InetSocketAddress SSDP_ADDRESS = new InetSocketAddress("239.255.255.250", 1900);
    private static final List<String> SEARCH_MESSAGES = List.of(
          "urn:schemas-upnp-org:device:InternetGatewayDevice:1",
          "urn:schemas-upnp-org:service:WANIPConnection:1",
          "urn:schemas-upnp-org:service:WANPPPConnection:1").stream()
          .map(type -> "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nST: " + type
                + "\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\n\r\n")
          .toList();

    private final List<Inet4Address> localAddresses;
    private CountDownLatch searchCompletion = new CountDownLatch(0);
    private boolean searchStarted;

    GatewayFinder() {
        localAddresses = getLocalAddresses();
    }

    final boolean isSearching() {
        startSearch();
        return searchCompletion.getCount() > 0;
    }

    final void awaitSearch() throws InterruptedException {
        startSearch();
        searchCompletion.await();
    }

    private synchronized void startSearch() {
        if (searchStarted) {
            return;
        }
        searchStarted = true;
        searchCompletion = new CountDownLatch(localAddresses.size() * SEARCH_MESSAGES.size());
        for (Inet4Address address : localAddresses) {
            for (String message : SEARCH_MESSAGES) {
                new GatewayListener(address, message).start();
            }
        }
    }

    abstract void gatewayFound(Gateway gateway);

    private final class GatewayListener extends Thread {

        private final Inet4Address localAddress;
        private final byte[] request;

        private GatewayListener(Inet4Address localAddress, String message) {
            super("UPnP Gateway Listener");
            this.localAddress = localAddress;
            request = message.getBytes(StandardCharsets.US_ASCII);
            setDaemon(true);
        }

        @Override
        public void run() {
            Gateway lastGateway = null;
            boolean foundExternalAddress = false;
            try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress(localAddress, 0))) {
                socket.setSoTimeout(SEARCH_TIMEOUT_MILLIS);
                socket.send(new DatagramPacket(request, request.length, SSDP_ADDRESS));
                while (true) {
                    DatagramPacket response = new DatagramPacket(new byte[MAX_RESPONSE_BYTES], MAX_RESPONSE_BYTES);
                    try {
                        socket.receive(response);
                    } catch (SocketTimeoutException exception) {
                        break;
                    }
                    try {
                        byte[] responseData = new byte[response.getLength()];
                        System.arraycopy(response.getData(), response.getOffset(), responseData, 0, response.getLength());
                        Gateway gateway = new Gateway(responseData, localAddress, response.getAddress());
                        lastGateway = gateway;
                        String externalAddress = gateway.getExternalIP();
                        if ((externalAddress != null) && !"0.0.0.0".equals(externalAddress)) {
                            gatewayFound(gateway);
                            foundExternalAddress = true;
                        }
                    } catch (Exception exception) {
                        LOGGER.debug("Ignoring invalid UPnP discovery response", exception);
                    }
                }
            } catch (IOException exception) {
                LOGGER.debug("UPnP discovery failed on network interface address {}", localAddress, exception);
            } finally {
                if (!foundExternalAddress && (lastGateway != null)) {
                    gatewayFound(lastGateway);
                }
                searchCompletion.countDown();
            }
        }
    }

    private static List<Inet4Address> getLocalAddresses() {
        List<Inet4Address> addresses = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) {
                return addresses;
            }
            while (interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                try {
                    if (!networkInterface.isUp()
                          || networkInterface.isLoopback()
                          || networkInterface.isVirtual()
                          || networkInterface.isPointToPoint()) {
                        continue;
                    }
                    Enumeration<InetAddress> interfaceAddresses = networkInterface.getInetAddresses();
                    while (interfaceAddresses.hasMoreElements()) {
                        InetAddress address = interfaceAddresses.nextElement();
                        if (address instanceof Inet4Address inet4Address) {
                            addresses.add(inet4Address);
                        }
                    }
                } catch (SocketException exception) {
                    LOGGER.debug("Could not inspect network interface {}", networkInterface.getName(), exception);
                }
            }
        } catch (SocketException exception) {
            LOGGER.debug("Could not enumerate local network interfaces", exception);
        }
        return addresses;
    }
}
