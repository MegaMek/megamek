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
package megamek.common.net;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The cryptography behind the server admin login, shared by the client and the server so the master password itself
 * never crosses the network.
 *
 * <p>The server stores only a key derived from the master password with PBKDF2 and a random salt. To log in, the
 * server sends the salt and a fresh one-time challenge; the client derives the same key from the typed password and
 * answers with an HMAC of the challenge. The server computes the same HMAC from its stored key and compares. Someone
 * reading the network traffic sees only the salt, the challenge and the answer, which cannot be reused because every
 * challenge is used once.</p>
 *
 * <p>To change the password, the client sends the new password's key sealed (AES-GCM) with a key made from the current
 * password's key and a one-time challenge (see {@link #changeSealKey}), so the new password is not sent either.</p>
 */
public final class AdminLoginProof {
    /** PBKDF2 rounds for a new master password: slow enough to make guessing a stolen key file expensive. */
    public static final int ITERATIONS = 210_000;

    /** The lowest round count accepted from a key file or a server, so a tampered value cannot weaken the key. */
    public static final int MINIMUM_ITERATIONS = 100_000;

    /** Master passwords shorter than this are refused by the setup command and the Server Admin dialog. */
    public static final int MINIMUM_PASSWORD_LENGTH = 8;

    /**
     * The server admin password of a dedicated server whose owner has not set one yet. It is public on purpose: until
     * the owner changes it, anyone who knows it can take control of the server.
     */
    public static final String DEFAULT_PASSWORD = "Password";

    /** Length of the salt and of the one-time challenge, in bytes. */
    public static final int RANDOM_BYTES = 16;

    private static final int KEY_BITS = 256;
    private static final String KEY_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String PROOF_ALGORITHM = "HmacSHA256";
    private static final SecureRandom RANDOM = new SecureRandom();

    private AdminLoginProof() {}

    /**
     * @return {@code true} if the typed password is the default one, {@link #DEFAULT_PASSWORD}, in any mix of upper and
     *       lower case. A new master password may not be the default.
     */
    public static boolean isDefaultPassword(char[] password) {
        return DEFAULT_PASSWORD.equalsIgnoreCase(new String(password));
    }

    /**
     * @return {@link #RANDOM_BYTES} bytes from a secure random source, for a salt or a challenge
     */
    public static byte[] randomBytes() {
        byte[] bytes = new byte[RANDOM_BYTES];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    /**
     * Derives the stored key from a password. The caller should clear the password array afterwards.
     *
     * @param password   the master password
     * @param salt       the salt stored with the key
     * @param iterations the PBKDF2 round count stored with the key
     *
     * @return the 32-byte key
     *
     * @throws IllegalArgumentException when the round count is below {@link #MINIMUM_ITERATIONS}
     */
    public static byte[] deriveKey(char[] password, byte[] salt, int iterations) {
        if (iterations < MINIMUM_ITERATIONS) {
            throw new IllegalArgumentException("Too few PBKDF2 iterations: " + iterations);
        }
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance(KEY_ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("PBKDF2 is not available in this Java runtime", exception);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * @param key       the key derived from the master password
     * @param challenge the server's one-time challenge
     *
     * @return the answer to the challenge
     */
    public static byte[] answer(byte[] key, byte[] challenge) {
        return hmac(key, "MegaMek admin login", challenge);
    }

    private static byte[] hmac(byte[] key, String label, byte[] data) {
        try {
            Mac mac = Mac.getInstance(PROOF_ALGORITHM);
            mac.init(new SecretKeySpec(key, PROOF_ALGORITHM));
            mac.update(label.getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(data);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HmacSHA256 is not available in this Java runtime", exception);
        }
    }

    /**
     * Client side: answers a challenge from the typed password, clearing the derived key afterwards.
     *
     * @return the answer, Base64 encoded for the packet
     */
    public static String answerFromPassword(char[] password, byte[] salt, int iterations, byte[] challenge) {
        byte[] key = deriveKey(password, salt, iterations);
        try {
            return encode(answer(key, challenge));
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    /**
     * Compares in time that does not depend on where the arrays differ, so response times do not help a guesser.
     */
    public static boolean matches(byte[] expected, byte[] given) {
        return MessageDigest.isEqual(expected, given);
    }

    private static final String SEAL_ALGORITHM = "AES/GCM/NoPadding";
    private static final int SEAL_IV_BYTES = 12;
    private static final int SEAL_TAG_BITS = 128;

    /**
     * Derives the key that seals a new master password key on its way to the server when the admin changes the
     * password. It is made from the current password's key and the server's one-time challenge, so the server can make
     * the same key from what it stores, and a sealed change cannot be replayed against another challenge.
     *
     * @param currentKey the key derived from the current master password
     * @param challenge  the server's one-time challenge
     *
     * @return the 32-byte sealing key
     */
    public static byte[] changeSealKey(byte[] currentKey, byte[] challenge) {
        return hmac(currentKey, "MegaMek admin password change", challenge);
    }

    /**
     * Encrypts and authenticates data with AES-GCM, bound to the challenge so it cannot be replayed with another one.
     *
     * @return the random IV followed by the encrypted data, Base64 encoded
     */
    public static String seal(byte[] key, byte[] challenge, byte[] data) {
        byte[] iv = new byte[SEAL_IV_BYTES];
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(SEAL_ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(SEAL_TAG_BITS, iv));
            cipher.updateAAD(challenge);
            byte[] sealed = cipher.doFinal(data);
            byte[] message = new byte[iv.length + sealed.length];
            System.arraycopy(iv, 0, message, 0, iv.length);
            System.arraycopy(sealed, 0, message, iv.length, sealed.length);
            return encode(message);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("AES-GCM is not available in this Java runtime", exception);
        }
    }

    /**
     * Opens what {@link #seal} made.
     *
     * @return the data
     *
     * @throws IllegalArgumentException when the key or challenge is wrong or the message was changed
     */
    public static byte[] open(byte[] key, byte[] challenge, String sealed) {
        byte[] message = decode(sealed);
        if (message.length <= SEAL_IV_BYTES) {
            throw new IllegalArgumentException("Sealed data is too short");
        }
        try {
            Cipher cipher = Cipher.getInstance(SEAL_ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                  new GCMParameterSpec(SEAL_TAG_BITS, message, 0, SEAL_IV_BYTES));
            cipher.updateAAD(challenge);
            return cipher.doFinal(message, SEAL_IV_BYTES, message.length - SEAL_IV_BYTES);
        } catch (AEADBadTagException exception) {
            throw new IllegalArgumentException("Sealed data does not match the key", exception);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("AES-GCM is not available in this Java runtime", exception);
        }
    }

    public static String encode(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    /**
     * @throws IllegalArgumentException when the text is not valid Base64
     */
    public static byte[] decode(String text) {
        return Base64.getDecoder().decode(text);
    }
}
