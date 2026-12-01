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

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.common.net.AdminLoginProof;

/**
 * Who is the server admin, and the login that makes them one.
 *
 * <p>A login is a challenge and an answer: {@link #challenge} hands a connection a one-time challenge and the key's
 * salt, and {@link #login} checks the answer (see {@link AdminLoginProof}). The master password never reaches the
 * server. A challenge can be answered once and only within {@link #CHALLENGE_LIFETIME_MILLIS}. After
 * {@link #MAXIMUM_FAILURES} wrong answers from one network address, that address is refused for
 * {@link #LOCKOUT_MILLIS}, whichever connection it uses. Admin rights end when the connection closes.</p>
 *
 * <p>The key is fetched again for every challenge, so a master password set or removed with the setup command applies
 * to the next login without restarting the server.</p>
 *
 * <p>A server started without a master password can be set up from the game: {@link #startSetup} makes a one-time
 * setup code that only the server's log shows. A client that knows the code sends the new master password's key
 * sealed with a key made from the code and a one-time challenge (see {@link AdminLoginProof#seal}), so neither the
 * password nor its key can be read off the network. Wrong codes count toward the same lockout.</p>
 */
public final class AdminAccess {
    /** Wrong answers allowed from one address before it is locked out. */
    public static final int MAXIMUM_FAILURES = 5;

    /** How long a locked-out address must wait. */
    public static final long LOCKOUT_MILLIS = 15 * 60 * 1000L;

    /** How long a challenge may be answered. */
    public static final long CHALLENGE_LIFETIME_MILLIS = 60 * 1000L;

    /** The outcome of a login. */
    public enum Result {
        /** The answer was right: the connection is now admin. */
        ACCEPTED,
        /** The answer was wrong. */
        WRONG,
        /** This address had too many wrong answers and must wait. */
        LOCKED_OUT,
        /** There was no open challenge for this connection, or it had expired. */
        NO_CHALLENGE,
        /** The server has no master password. */
        NO_MASTER_PASSWORD,
        /** Setup from the game is not open: there is a master password already, or no setup code was made. */
        SETUP_UNAVAILABLE,
        /** The setup was right but the key file could not be written. */
        SAVE_FAILED
    }

    /** Saves a new master password key, for the setup from the game. */
    @FunctionalInterface
    public interface KeyWriter {
        void write(MasterPasswordKey key) throws IOException;
    }

    /**
     * A setup challenge for the client: the salt and round count for the new master password key, and the one-time
     * challenge that seals it.
     */
    public record SetupChallenge(byte[] newKeySalt, int iterations, byte[] challenge) {}

    private record OpenSetup(byte[] newKeySalt, byte[] challenge, long expiresAt) {}

    /**
     * A challenge for the client to answer.
     *
     * @param salt       the key's salt
     * @param iterations the key's round count
     * @param challenge  the one-time challenge
     */
    public record Challenge(byte[] salt, int iterations, byte[] challenge) {}

    private record OpenChallenge(byte[] challenge, MasterPasswordKey key, long expiresAt) {}

    private static final class Failures {
        private int count;
        private long lockedUntil;
    }

    private final Supplier<Optional<MasterPasswordKey>> keySource;
    private final LongSupplier clock;
    private final Set<Integer> admins = new HashSet<>();
    private final Map<Integer, OpenChallenge> openChallenges = new HashMap<>();
    private final Map<String, Failures> failuresByAddress = new HashMap<>();
    private final Map<Integer, OpenSetup> openSetups = new HashMap<>();

    /** The one-time setup code, normalized; {@code null} when setup from the game is not open. */
    private char[] setupCode;
    private KeyWriter keyWriter;

    /**
     * @param keySource supplies the current master password key, or empty when there is none
     * @param clock     the current time in milliseconds; a parameter so tests can control it
     */
    public AdminAccess(Supplier<Optional<MasterPasswordKey>> keySource, LongSupplier clock) {
        this.keySource = keySource;
        this.clock = clock;
    }

    /**
     * @return {@code true} if the server owner has set a master password
     */
    public boolean hasMasterPassword() {
        return keySource.get().isPresent();
    }

    /**
     * @return {@code true} if this connection logged in as admin
     */
    public synchronized boolean isAdmin(int connId) {
        return admins.contains(connId);
    }

    /**
     * @return the number of seconds this address must still wait, or 0 when it may try
     */
    public synchronized long secondsLockedOut(@Nullable String address) {
        Failures failures = failuresByAddress.get(addressKey(address));
        long now = clock.getAsLong();
        if ((failures == null) || (failures.lockedUntil <= now)) {
            return 0;
        }
        return Math.max(1, (failures.lockedUntil - now + 999) / 1000);
    }

    /**
     * Opens a one-time challenge for this connection, replacing any earlier one.
     *
     * @param address the connection's network address, used for the lockout
     *
     * @return the challenge, or empty when the server has no master password or the address is locked out
     */
    public synchronized Optional<Challenge> challenge(int connId, @Nullable String address) {
        Optional<MasterPasswordKey> key = keySource.get();
        if (key.isEmpty() || (secondsLockedOut(address) > 0)) {
            openChallenges.remove(connId);
            return Optional.empty();
        }
        byte[] challenge = AdminLoginProof.randomBytes();
        openChallenges.put(connId,
              new OpenChallenge(challenge, key.get(), clock.getAsLong() + CHALLENGE_LIFETIME_MILLIS));
        return Optional.of(new Challenge(key.get().salt(), key.get().iterations(), challenge));
    }

    /**
     * Checks the answer to this connection's open challenge. The challenge is used up either way.
     *
     * @param address the connection's network address, used for the lockout
     * @param answer  the client's answer
     */
    public synchronized Result login(int connId, @Nullable String address, byte[] answer) {
        OpenChallenge open = openChallenges.remove(connId);
        if (!hasMasterPassword()) {
            return Result.NO_MASTER_PASSWORD;
        }
        if (secondsLockedOut(address) > 0) {
            return Result.LOCKED_OUT;
        }
        if ((open == null) || (open.expiresAt < clock.getAsLong())) {
            return Result.NO_CHALLENGE;
        }
        if (open.key.accepts(open.challenge, answer)) {
            failuresByAddress.remove(addressKey(address));
            admins.add(connId);
            return Result.ACCEPTED;
        }
        return recordFailure(address);
    }

    /**
     * Opens setup from the game when there is no master password: makes a new one-time setup code for the server's log.
     *
     * @param writer saves the master password key the setup makes
     *
     * @return the setup code to show in the server's log, or empty when the server already has a master password
     */
    public synchronized Optional<String> startSetup(KeyWriter writer) {
        if (hasMasterPassword()) {
            return Optional.empty();
        }
        String code = AdminLoginProof.newSetupCode();
        setupCode = AdminLoginProof.normalizeSetupCode(code.toCharArray());
        keyWriter = writer;
        return Optional.of(code);
    }

    /**
     * @return {@code true} if a client may set the master password with the setup code
     */
    public synchronized boolean isSetupAvailable() {
        return (setupCode != null) && !hasMasterPassword();
    }

    /**
     * Opens a one-time setup challenge for this connection.
     *
     * @return the challenge, or empty when setup is not open or the address is locked out
     */
    public synchronized Optional<SetupChallenge> setupChallenge(int connId, @Nullable String address) {
        if (!isSetupAvailable() || (secondsLockedOut(address) > 0)) {
            openSetups.remove(connId);
            return Optional.empty();
        }
        OpenSetup open = new OpenSetup(AdminLoginProof.randomBytes(), AdminLoginProof.randomBytes(),
              clock.getAsLong() + CHALLENGE_LIFETIME_MILLIS);
        openSetups.put(connId, open);
        return Optional.of(new SetupChallenge(open.newKeySalt, AdminLoginProof.ITERATIONS, open.challenge));
    }

    /**
     * Checks a setup answer: the new master password key sealed with the setup code. When it opens, the key is saved,
     * the setup code is used up and this connection becomes admin.
     *
     * @param sealed the sealed key from the client
     */
    public synchronized Result setup(int connId, @Nullable String address, @Nullable String sealed) {
        OpenSetup open = openSetups.remove(connId);
        if (!isSetupAvailable()) {
            return Result.SETUP_UNAVAILABLE;
        }
        if (secondsLockedOut(address) > 0) {
            return Result.LOCKED_OUT;
        }
        if ((open == null) || (open.expiresAt < clock.getAsLong()) || (sealed == null)) {
            return Result.NO_CHALLENGE;
        }
        byte[] newKey;
        byte[] sealKey = AdminLoginProof.deriveKey(setupCode, open.challenge, AdminLoginProof.ITERATIONS);
        try {
            newKey = AdminLoginProof.open(sealKey, open.challenge, sealed);
        } catch (IllegalArgumentException exception) {
            return recordFailure(address);
        } finally {
            Arrays.fill(sealKey, (byte) 0);
        }
        if (newKey.length != sealKey.length) {
            return recordFailure(address);
        }
        try {
            keyWriter.write(new MasterPasswordKey(AdminLoginProof.ITERATIONS, open.newKeySalt, newKey));
        } catch (IOException exception) {
            return Result.SAVE_FAILED;
        }
        Arrays.fill(setupCode, ' ');
        setupCode = null;
        openSetups.clear();
        failuresByAddress.remove(addressKey(address));
        admins.add(connId);
        return Result.ACCEPTED;
    }

    /**
     * Counts a wrong answer from this address and locks it out after {@link #MAXIMUM_FAILURES}.
     *
     * @return {@link Result#LOCKED_OUT} when this failure locked the address out, otherwise {@link Result#WRONG}
     */
    private Result recordFailure(@Nullable String address) {
        Failures failures = failuresByAddress.computeIfAbsent(addressKey(address), ignored -> new Failures());
        failures.count++;
        if (failures.count >= MAXIMUM_FAILURES) {
            failures.count = 0;
            failures.lockedUntil = clock.getAsLong() + LOCKOUT_MILLIS;
            return Result.LOCKED_OUT;
        }
        return Result.WRONG;
    }

    /**
     * Ends this connection's admin rights and drops its open challenge, when it disconnects or logs out.
     *
     * @return {@code true} if the connection was admin
     */
    public synchronized boolean remove(int connId) {
        openChallenges.remove(connId);
        openSetups.remove(connId);
        return admins.remove(connId);
    }

    /**
     * Moves admin rights when the server gives connections new ids, as loading a saved game does. Open challenges are
     * dropped; a client in the middle of logging in simply tries again.
     *
     * @param newIds each old connection id that still exists, mapped to its new id
     */
    public synchronized void renumber(Map<Integer, Integer> newIds) {
        Set<Integer> renumbered = new HashSet<>();
        for (int oldId : admins) {
            Integer newId = newIds.get(oldId);
            if (newId != null) {
                renumbered.add(newId);
            }
        }
        admins.clear();
        admins.addAll(renumbered);
        openChallenges.clear();
        openSetups.clear();
    }

    private static String addressKey(@Nullable String address) {
        return (address == null) ? "unknown" : address;
    }
}
