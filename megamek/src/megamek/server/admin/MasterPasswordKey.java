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
package megamek.server.admin;

import java.util.Arrays;

import megamek.common.net.AdminLoginProof;

/**
 * What the server keeps of the master password: a salt, a round count and the key derived from the password. The
 * password itself is never stored. Saved as one line, {@code pbkdf2-sha256$<rounds>$<salt>$<key>}, with the salt and
 * key in Base64.
 *
 * @param iterations the PBKDF2 round count
 * @param salt       the random salt
 * @param key        the derived key
 */
public record MasterPasswordKey(int iterations, byte[] salt, byte[] key) {
    static final String FORMAT = "pbkdf2-sha256";

    /**
     * Makes the key for a new master password with a fresh salt. The caller should clear the password array.
     */
    public static MasterPasswordKey fromPassword(char[] password) {
        byte[] salt = AdminLoginProof.randomBytes();
        return new MasterPasswordKey(AdminLoginProof.ITERATIONS, salt,
              AdminLoginProof.deriveKey(password, salt, AdminLoginProof.ITERATIONS));
    }

    /**
     * @param line a line written by {@link #toLine()}
     *
     * @return the key
     *
     * @throws IllegalArgumentException when the line is not a valid key
     */
    public static MasterPasswordKey parse(String line) {
        String[] parts = line.trim().split("\\$");
        if ((parts.length != 4) || !FORMAT.equals(parts[0])) {
            throw new IllegalArgumentException("Not a master password key file");
        }
        int iterations;
        try {
            iterations = Integer.parseInt(parts[1]);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("The round count in the master password key file is not a number");
        }
        if (iterations < AdminLoginProof.MINIMUM_ITERATIONS) {
            throw new IllegalArgumentException("The master password key file uses too few rounds");
        }
        byte[] salt = AdminLoginProof.decode(parts[2]);
        byte[] key = AdminLoginProof.decode(parts[3]);
        if ((salt.length == 0) || (key.length == 0)) {
            throw new IllegalArgumentException("The master password key file is incomplete");
        }
        return new MasterPasswordKey(iterations, salt, key);
    }

    /**
     * @return the line to save in the key file
     */
    public String toLine() {
        return FORMAT + "$" + iterations + "$" + AdminLoginProof.encode(salt) + "$" + AdminLoginProof.encode(key);
    }

    /**
     * @param challenge the one-time challenge sent to the client
     * @param answer    the client's answer
     *
     * @return {@code true} if the answer proves the client knows the master password
     */
    public boolean accepts(byte[] challenge, byte[] answer) {
        return AdminLoginProof.matches(AdminLoginProof.answer(key, challenge), answer);
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof MasterPasswordKey that) && (iterations == that.iterations)
              && Arrays.equals(salt, that.salt) && Arrays.equals(key, that.key);
    }

    @Override
    public int hashCode() {
        return (31 * ((31 * iterations) + Arrays.hashCode(salt))) + Arrays.hashCode(key);
    }

    /** Never shows the salt or key, so a stray log line cannot leak them. */
    @Override
    public String toString() {
        return "MasterPasswordKey[redacted]";
    }
}
