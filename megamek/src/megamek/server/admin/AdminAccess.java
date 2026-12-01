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
        NO_MASTER_PASSWORD
    }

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
    }

    private static String addressKey(@Nullable String address) {
        return (address == null) ? "unknown" : address;
    }
}
