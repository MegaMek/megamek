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

/**
 * Provides static access to UPnP port mappings on the default gateway.
 * Very important for when UPnP mapping already exists.
 */
public final class UPnP {

    private static volatile Gateway defaultGateway;
    private static final GatewayFinder FINDER = new GatewayFinder() {
        @Override
        public void gatewayFound(Gateway gateway) {
            synchronized (UPnP.class) {
                if (defaultGateway == null) {
                    defaultGateway = gateway;
                }
            }
        }
    };

    private UPnP() {
    }

    /**
     * Waits for gateway discovery to finish. UPnP operations call this automatically.
     */
    public static void waitInit() {
        try {
            FINDER.awaitSearch();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Checks whether a UPnP gateway was discovered. This may block until discovery finishes.
     *
     * @return {@code true} when a gateway is available
     */
    public static boolean isUPnPAvailable() {
        waitInit();
        return defaultGateway != null;
    }

    /**
     * Opens a TCP port on the gateway.
     *
     * @param port TCP port (0-65535)
     * @return {@code true} if the operation was successful
     */
    public static boolean openPortTCP(int port) {
        return isUPnPAvailable() && defaultGateway.openPort(port, false);
    }

    /**
     * Opens a UDP port on the gateway.
     *
     * @param port UDP port (0-65535)
     * @return {@code true} if the operation was successful
     */
    public static boolean openPortUDP(int port) {
        return isUPnPAvailable() && defaultGateway.openPort(port, true);
    }

    /**
     * Closes a TCP port mapping on the gateway.
     *
     * @param port TCP port (0-65535)
     * @return {@code true} if the operation was successful
     */
    public static boolean closePortTCP(int port) {
        return isUPnPAvailable() && defaultGateway.closePort(port, false);
    }

    /**
     * Closes a UDP port mapping on the gateway.
     *
     * @param port UDP port (0-65535)
     * @return {@code true} if the operation was successful
     */
    public static boolean closePortUDP(int port) {
        return isUPnPAvailable() && defaultGateway.closePort(port, true);
    }

    /**
     * Checks whether a TCP port is mapped.
     *
     * @param port TCP port (0-65535)
     * @return {@code true} if the port is mapped
     */
    public static boolean isMappedTCP(int port) {
        return isUPnPAvailable() && defaultGateway.isMapped(port, false);
    }

    /**
     * Checks whether a TCP port is mapped to this machine's address and port.
     *
     * @param port TCP port (0-65535)
     * @return {@code true} if the port maps to this machine
     */
    public static boolean isMappedTCPToLocalClient(int port) {
        return isUPnPAvailable() && defaultGateway.isMappedToLocalClient(port, false);
    }

    /**
     * Checks whether a UDP port is mapped.
     *
     * @param port UDP port (0-65535)
     * @return {@code true} if the port is mapped
     */
    public static boolean isMappedUDP(int port) {
        return isUPnPAvailable() && defaultGateway.isMapped(port, true);
    }

    /**
     * Gets the external IP address of the default gateway.
     *
     * @return the external IP address, or {@code null} if unavailable
     */
    public static String getExternalIP() {
        return isUPnPAvailable() ? defaultGateway.getExternalIP() : null;
    }

    /**
     * Gets the internal IP address of this machine.
     *
     * @return the internal IP address, or {@code null} if unavailable
     */
    public static String getLocalIP() {
        return isUPnPAvailable() ? defaultGateway.getLocalIP() : null;
    }

    /**
     * Gets the IP address of the router.
     *
     * @return the router IP address, or {@code null} if unavailable
     */
    public static String getDefaultGatewayIP() {
        return isUPnPAvailable() ? defaultGateway.getGatewayIP() : null;
    }
}
