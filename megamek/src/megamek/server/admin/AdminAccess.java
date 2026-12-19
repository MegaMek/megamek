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

import jakarta.annotation.Nullable;
import megamek.common.net.AdminLoginProof;
import megamek.logging.MMLogger;

/**
 * Who is the server admin, and the login that makes them one.
 *
 * <p>A login is a challenge and an answer: {@link #challenge} hands a connection a one-time challenge and the key's
 * salt, and {@link #login} checks the answer (see {@link AdminLoginProof}). The master password never reaches the
 * server. A challenge can be answered once and only within {@link #CHALLENGE_LIFETIME_MILLIS}. After
 * {@link #MAXIMUM_FAILURES} wrong answers from one network address, that address is refused for
 * {@link #LOCKOUT_MILLIS}, whichever connection it uses. Admin rights end when the connection closes.</p>
 *
 * <p>Until the owner saves a master password, the password is {@link AdminLoginProof#DEFAULT_PASSWORD}. It is public,
 * so the owner is told to change it before players connect. The saved key is read again for every challenge, so a
 * master password set with {@code -set_master_password} applies to the next login without restarting the server. If
 * the saved key cannot be read, nobody can log in: the server does not fall back to the default.</p>
 *
 * <p>The admin changes the password from the game with {@link #changeChallenge} and {@link #change}: the new key is
 * sealed with a key made from the current one (see {@link AdminLoginProof#changeSealKey}). A wrong current password
 * counts toward the same lockout. A change logs out every other admin, so whoever got in with the old password is
 * out.</p>
 */
public final class AdminAccess {
    private static final MMLogger LOGGER = MMLogger.create(AdminAccess.class);

    /** Wrong answers allowed from one address before it is locked out. */
    public static final int MAXIMUM_FAILURES = 5;

    /** How long a locked-out address must wait. */
    public static final long LOCKOUT_MILLIS = 15 * 60 * 1000L;

    /** How long a challenge may be answered. */
    public static final long CHALLENGE_LIFETIME_MILLIS = 60 * 1000L;

    /** The outcome of a login or a password change. */
    public enum Result {
        /** The answer was right: the connection is now admin, or the new password is saved. */
        ACCEPTED,
        /** The password was wrong. */
        WRONG,
        /** This address had too many wrong answers and must wait. */
        LOCKED_OUT,
        /** There was no open challenge for this connection, or it had expired. */
        NO_CHALLENGE,
        /** This server has no admin login: only a dedicated server has one. */
        NO_ADMIN_LOGIN,
        /** Only the admin may change the password. */
        NOT_ADMIN,
        /** The new password was the default one. */
        DEFAULT_REFUSED,
        /** The new password was right but the key file could not be written. */
        SAVE_FAILED
    }

    /** Where the master password key is saved. */
    public interface KeyStore {
        /**
         * @return the saved key, or empty when the owner has not saved one (the default password applies)
         *
         * @throws IOException              when the key cannot be read
         * @throws IllegalArgumentException when what is saved is not a valid key
         */
        Optional<MasterPasswordKey> read() throws IOException;

        /** Saves a new key, replacing any earlier one. */
        void write(MasterPasswordKey key) throws IOException;
    }

    /**
     * A challenge for the client to answer.
     *
     * @param salt       the key's salt
     * @param iterations the key's round count
     * @param challenge  the one-time challenge
     */
    public record Challenge(byte[] salt, int iterations, byte[] challenge) {}

    /**
     * A password change challenge for the admin's client.
     *
     * @param currentSalt       the current key's salt, so the client can make the current key from the typed password
     * @param currentIterations the current key's round count
     * @param newKeySalt        the salt for the new key
     * @param newIterations     the round count for the new key
     * @param challenge         the one-time challenge that seals the new key
     */
    public record ChangeChallenge(byte[] currentSalt, int currentIterations, byte[] newKeySalt, int newIterations,
          byte[] challenge) {}

    private record OpenChallenge(byte[] challenge, MasterPasswordKey key, long expiresAt) {}

    private record OpenChange(MasterPasswordKey currentKey, byte[] newKeySalt, byte[] challenge, long expiresAt) {}

    private static final class Failures {
        private int count;
        private long lockedUntil;
    }

    /** {@code null} when this server has no admin login. */
    private final @Nullable KeyStore store;
    /** The key of {@link AdminLoginProof#DEFAULT_PASSWORD}, used while nothing is saved; {@code null} without a store. */
    private final @Nullable MasterPasswordKey defaultKey;
    private final LongSupplier clock;
    private final Set<Integer> admins = new HashSet<>();
    private final Map<Integer, OpenChallenge> openChallenges = new HashMap<>();
    private final Map<Integer, OpenChange> openChanges = new HashMap<>();
    private final Map<String, Failures> failuresByAddress = new HashMap<>();

    /**
     * An admin login for a dedicated server.
     *
     * @param store where the master password key is saved
     * @param clock the current time in milliseconds; a parameter so tests can control it
     */
    public AdminAccess(KeyStore store, LongSupplier clock) {
        this.store = store;
        this.clock = clock;
        defaultKey = MasterPasswordKey.fromPassword(AdminLoginProof.DEFAULT_PASSWORD.toCharArray());
    }

    /**
     * No admin login, for a server that is not a dedicated server.
     */
    public static AdminAccess none() {
        return new AdminAccess();
    }

    private AdminAccess() {
        store = null;
        defaultKey = null;
        clock = System::currentTimeMillis;
    }

    /**
     * @return {@code true} if this server has an admin login (it is a dedicated server)
     */
    public boolean hasAdminLogin() {
        return store != null;
    }

    /**
     * @return {@code true} if the owner has not saved a master password yet, so the admin password is still
     *       {@link AdminLoginProof#DEFAULT_PASSWORD}
     */
    public boolean isDefaultPassword() {
        if (store == null) {
            return false;
        }
        try {
            return store.read().isEmpty();
        } catch (IOException | IllegalArgumentException exception) {
            return false;
        }
    }

    /**
     * @return the key logins are checked against: the saved key, or the default one when nothing is saved. Empty when
     *       there is no admin login, or when the saved key cannot be read (logged).
     */
    private Optional<MasterPasswordKey> currentKey() {
        if (store == null) {
            return Optional.empty();
        }
        try {
            Optional<MasterPasswordKey> saved = store.read();
            return saved.isPresent() ? saved : Optional.ofNullable(defaultKey);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.error("[Admin] Could not read the master password key, so nobody can log in as admin: {}",
                  exception.getMessage());
            return Optional.empty();
        }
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
     * @return the challenge, or empty when there is no usable key or the address is locked out
     */
    public synchronized Optional<Challenge> challenge(int connId, @Nullable String address) {
        openChallenges.remove(connId);
        if (secondsLockedOut(address) > 0) {
            return Optional.empty();
        }
        Optional<MasterPasswordKey> key = currentKey();
        if (key.isEmpty()) {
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
        if (!hasAdminLogin()) {
            return Result.NO_ADMIN_LOGIN;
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
     * Opens a one-time password change challenge for this connection, which must be the admin.
     *
     * @return the challenge, or empty when the connection is not the admin, there is no usable key or the address is
     *       locked out
     */
    public synchronized Optional<ChangeChallenge> changeChallenge(int connId, @Nullable String address) {
        openChanges.remove(connId);
        if (!isAdmin(connId) || (secondsLockedOut(address) > 0)) {
            return Optional.empty();
        }
        Optional<MasterPasswordKey> key = currentKey();
        if (key.isEmpty()) {
            return Optional.empty();
        }
        OpenChange open = new OpenChange(key.get(), AdminLoginProof.randomBytes(), AdminLoginProof.randomBytes(),
              clock.getAsLong() + CHALLENGE_LIFETIME_MILLIS);
        openChanges.put(connId, open);
        return Optional.of(new ChangeChallenge(key.get().salt(), key.get().iterations(), open.newKeySalt,
              AdminLoginProof.ITERATIONS, open.challenge));
    }

    /**
     * Checks a password change: the new key sealed with a key made from the current one. When it opens and is not the
     * default password, the new key is saved and every other admin is logged out.
     *
     * @param sealed the sealed key from the client
     */
    public synchronized Result change(int connId, @Nullable String address, @Nullable String sealed) {
        OpenChange open = openChanges.remove(connId);
        if ((store == null) || (defaultKey == null)) {
            return Result.NO_ADMIN_LOGIN;
        }
        if (!isAdmin(connId)) {
            return Result.NOT_ADMIN;
        }
        if (secondsLockedOut(address) > 0) {
            return Result.LOCKED_OUT;
        }
        if ((open == null) || (open.expiresAt < clock.getAsLong()) || (sealed == null)) {
            return Result.NO_CHALLENGE;
        }
        byte[] sealKey = AdminLoginProof.changeSealKey(open.currentKey.key(), open.challenge);
        byte[] newKey;
        try {
            newKey = AdminLoginProof.open(sealKey, open.challenge, sealed);
        } catch (IllegalArgumentException exception) {
            // the client made the sealing key from a wrong current password, or the message was changed
            return recordFailure(address);
        } finally {
            Arrays.fill(sealKey, (byte) 0);
        }
        try {
            if (newKey.length != open.currentKey.key().length) {
                return recordFailure(address);
            }
            byte[] defaultWithNewSalt = AdminLoginProof.deriveKey(AdminLoginProof.DEFAULT_PASSWORD.toCharArray(),
                  open.newKeySalt, AdminLoginProof.ITERATIONS);
            boolean isDefault = AdminLoginProof.matches(defaultWithNewSalt, newKey);
            Arrays.fill(defaultWithNewSalt, (byte) 0);
            if (isDefault) {
                return Result.DEFAULT_REFUSED;
            }
            store.write(new MasterPasswordKey(AdminLoginProof.ITERATIONS, open.newKeySalt, newKey.clone()));
        } catch (IOException exception) {
            LOGGER.error("[Admin] Could not save the new master password key: {}", exception.getMessage());
            return Result.SAVE_FAILED;
        } finally {
            Arrays.fill(newKey, (byte) 0);
        }
        failuresByAddress.remove(addressKey(address));
        admins.retainAll(Set.of(connId));
        openChallenges.clear();
        openChanges.clear();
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
     * Ends this connection's admin rights and drops its open challenges, when it disconnects or logs out.
     *
     * @return {@code true} if the connection was admin
     */
    public synchronized boolean remove(int connId) {
        openChallenges.remove(connId);
        openChanges.remove(connId);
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
        openChanges.clear();
    }

    private static String addressKey(@Nullable String address) {
        return (address == null) ? "unknown" : address;
    }
}
