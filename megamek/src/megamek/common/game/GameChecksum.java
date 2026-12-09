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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import megamek.common.util.SerializationHelper;

/**
 * Computes a SHA-256 checksum of a game's serialized in-memory state.
 */
public final class GameChecksum {

    private GameChecksum() {
    }

    public static String sha256(Game game) throws IOException {
        Game normalizedGame;
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
              ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(game);
            output.flush();
            try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                normalizedGame = (Game) input.readObject();
            } catch (ClassNotFoundException exception) {
                throw new IllegalStateException("Could not read the serialized game for checksum calculation",
                      exception);
            }
        }

        try {
            byte[] serializedGame = SerializationHelper.getSaveGameXStream().toXML(normalizedGame)
                  .getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(serializedGame));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
