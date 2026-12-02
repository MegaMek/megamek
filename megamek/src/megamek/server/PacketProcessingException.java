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
package megamek.server;

import java.io.Serial;

/**
 * Indicates that a received packet was understood but its requested operation was rejected.
 */
public class PacketProcessingException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public PacketProcessingException(String message) {
        super(message);
    }

    public PacketProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
