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
 */
public final class AdminLoginProof {
    /** PBKDF2 rounds for a new master password: slow enough to make guessing a stolen key file expensive. */
    public static final int ITERATIONS = 210_000;

    /** The lowest round count accepted from a key file or a server, so a tampered value cannot weaken the key. */
    public static final int MINIMUM_ITERATIONS = 100_000;

    /** Master passwords shorter than this are refused by the setup command and the Server Admin dialog. */
    public static final int MINIMUM_PASSWORD_LENGTH = 8;

    /** Length of the salt and of the one-time challenge, in bytes. */
    public static final int RANDOM_BYTES = 16;

    private static final int KEY_BITS = 256;
    private static final String KEY_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String PROOF_ALGORITHM = "HmacSHA256";
    private static final SecureRandom RANDOM = new SecureRandom();

    private AdminLoginProof() {}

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
        try {
            Mac mac = Mac.getInstance(PROOF_ALGORITHM);
            mac.init(new SecretKeySpec(key, PROOF_ALGORITHM));
            mac.update("MegaMek admin login".getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(challenge);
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

    /** Letters and digits a setup code is made of: no 0/O or 1/I, so it can be read off a log without mistakes. */
    private static final String SETUP_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    /**
     * Characters in a setup code: 12 from a 32-character alphabet is 60 random bits. Guessing live is stopped by the
     * lockout, but someone who records the setup traffic can try codes offline against the sealed key, where no
     * lockout applies; 60 bits keeps that out of reach while the code stays short enough to type.
     */
    public static final int SETUP_CODE_LENGTH = 12;

    private static final String SEAL_ALGORITHM = "AES/GCM/NoPadding";
    private static final int SEAL_IV_BYTES = 12;
    private static final int SEAL_TAG_BITS = 128;

    /**
     * @return a new one-time setup code, in groups of four such as {@code K7QM-2XRV-9PLA}
     */
    public static String newSetupCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < SETUP_CODE_LENGTH; i++) {
            if ((i > 0) && ((i % 4) == 0)) {
                code.append('-');
            }
            code.append(SETUP_CODE_ALPHABET.charAt(RANDOM.nextInt(SETUP_CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    /**
     * Reduces a typed setup code to its letters and digits in upper case, so dashes, spaces and case do not matter.
     */
    public static char[] normalizeSetupCode(char[] typed) {
        StringBuilder normalized = new StringBuilder();
        for (char character : typed) {
            if (Character.isLetterOrDigit(character)) {
                normalized.append(Character.toUpperCase(character));
            }
        }
        char[] result = new char[normalized.length()];
        normalized.getChars(0, normalized.length(), result, 0);
        normalized.setLength(0);
        return result;
    }

    /**
     * Derives the key that seals a new master password key during setup, from the setup code and the server's
     * one-time challenge. The caller should clear the code array afterwards.
     */
    public static byte[] deriveSetupKey(char[] setupCode, byte[] challenge) {
        char[] normalized = normalizeSetupCode(setupCode);
        try {
            return deriveKey(normalized, challenge, ITERATIONS);
        } finally {
            Arrays.fill(normalized, ' ');
        }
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
