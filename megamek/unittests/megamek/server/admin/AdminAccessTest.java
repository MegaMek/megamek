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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

import megamek.common.net.AdminLoginProof;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the admin login: the default password until one is saved, the challenge and answer, single use, expiry, the
 * lockout after five wrong answers from one address, admin rights ending with the connection, and changing the
 * password from the game.
 */
class AdminAccessTest {
    private static final String MASTER = "Owner-Only-1949";
    private static final String DEFAULT = AdminLoginProof.DEFAULT_PASSWORD;
    private static final int CONNECTION = 3;
    private static final String ADDRESS = "/203.0.113.7";

    /** Deriving a key is slow on purpose, so the tests share one. */
    private static MasterPasswordKey key;

    private TestStore store;
    private long nowMillis;
    private AdminAccess access;

    /** A key store held in memory, which can be made to fail. */
    private static final class TestStore implements AdminAccess.KeyStore {
        private Optional<MasterPasswordKey> saved = Optional.empty();
        private boolean unreadable;
        private boolean unwritable;

        @Override
        public Optional<MasterPasswordKey> read() throws IOException {
            if (unreadable) {
                throw new IOException("disk error");
            }
            return saved;
        }

        @Override
        public void write(MasterPasswordKey newKey) throws IOException {
            if (unwritable) {
                throw new IOException("disk full");
            }
            saved = Optional.of(newKey);
        }
    }

    @BeforeAll
    static void makeKey() {
        key = MasterPasswordKey.fromPassword(MASTER.toCharArray());
    }

    @BeforeEach
    void setUp() {
        store = new TestStore();
        store.saved = Optional.of(key);
        nowMillis = 1_000_000;
        access = new AdminAccess(store, () -> nowMillis);
    }

    /** Asks for a challenge and answers it the way the client does, from the typed password. */
    private AdminAccess.Result logIn(int connId, String address, String password) {
        AdminAccess.Challenge challenge = access.challenge(connId, address).orElseThrow();
        String answer = AdminLoginProof.answerFromPassword(password.toCharArray(), challenge.salt(),
              challenge.iterations(), challenge.challenge());
        return access.login(connId, address, AdminLoginProof.decode(answer));
    }

    /** Asks for a change challenge and answers it the way the client does, from the two typed passwords. */
    private AdminAccess.Result change(int connId, String address, String currentPassword, String newPassword) {
        AdminAccess.ChangeChallenge challenge = access.changeChallenge(connId, address).orElseThrow();
        byte[] currentKey = AdminLoginProof.deriveKey(currentPassword.toCharArray(), challenge.currentSalt(),
              challenge.currentIterations());
        byte[] sealKey = AdminLoginProof.changeSealKey(currentKey, challenge.challenge());
        byte[] newKey = AdminLoginProof.deriveKey(newPassword.toCharArray(), challenge.newKeySalt(),
              challenge.newIterations());
        return access.change(connId, address, AdminLoginProof.seal(sealKey, challenge.challenge(), newKey));
    }

    @Test
    void theRightPasswordMakesTheConnectionAdmin() {
        assertEquals(AdminAccess.Result.ACCEPTED, logIn(CONNECTION, ADDRESS, MASTER));

        assertTrue(access.isAdmin(CONNECTION));
        assertFalse(access.isAdmin(CONNECTION + 1));
    }

    @Test
    void aWrongPasswordIsRefused() {
        assertEquals(AdminAccess.Result.WRONG, logIn(CONNECTION, ADDRESS, "owner-only-1949"));

        assertFalse(access.isAdmin(CONNECTION));
    }

    @Test
    void withNothingSavedTheDefaultPasswordLogsIn() {
        store.saved = Optional.empty();

        assertTrue(access.isDefaultPassword());
        assertEquals(AdminAccess.Result.WRONG, logIn(CONNECTION, ADDRESS, MASTER));
        assertEquals(AdminAccess.Result.ACCEPTED, logIn(CONNECTION, ADDRESS, DEFAULT));
        assertTrue(access.isAdmin(CONNECTION));
    }

    @Test
    void theDefaultPasswordStopsWorkingOnceOneIsSaved() {
        assertFalse(access.isDefaultPassword());

        assertEquals(AdminAccess.Result.WRONG, logIn(CONNECTION, ADDRESS, DEFAULT));
    }

    @Test
    void anUnreadableKeyFileLetsNobodyInNotEvenWithTheDefault() {
        store.unreadable = true;

        assertFalse(access.isDefaultPassword());
        assertTrue(access.challenge(CONNECTION, ADDRESS).isEmpty());
        assertEquals(AdminAccess.Result.NO_CHALLENGE, access.login(CONNECTION, ADDRESS, new byte[32]));
        assertFalse(access.isAdmin(CONNECTION));
    }

    @Test
    void anAnswerCannotBeReplayed() {
        AdminAccess.Challenge challenge = access.challenge(CONNECTION, ADDRESS).orElseThrow();
        byte[] answer = AdminLoginProof.decode(AdminLoginProof.answerFromPassword(MASTER.toCharArray(),
              challenge.salt(), challenge.iterations(), challenge.challenge()));
        assertEquals(AdminAccess.Result.ACCEPTED, access.login(CONNECTION, ADDRESS, answer));
        access.remove(CONNECTION);

        // someone who recorded the answer sends it again from another connection, and on the same one
        assertEquals(AdminAccess.Result.NO_CHALLENGE, access.login(CONNECTION + 1, ADDRESS, answer));
        assertEquals(AdminAccess.Result.NO_CHALLENGE, access.login(CONNECTION, ADDRESS, answer));
        assertFalse(access.isAdmin(CONNECTION));
    }

    @Test
    void anOldChallengeExpires() {
        AdminAccess.Challenge challenge = access.challenge(CONNECTION, ADDRESS).orElseThrow();
        nowMillis += AdminAccess.CHALLENGE_LIFETIME_MILLIS + 1;
        byte[] answer = AdminLoginProof.decode(AdminLoginProof.answerFromPassword(MASTER.toCharArray(),
              challenge.salt(), challenge.iterations(), challenge.challenge()));

        assertEquals(AdminAccess.Result.NO_CHALLENGE, access.login(CONNECTION, ADDRESS, answer));
    }

    @Test
    void fiveWrongAnswersLockTheAddressOutEvenOnANewConnection() {
        for (int attempt = 1; attempt < AdminAccess.MAXIMUM_FAILURES; attempt++) {
            assertEquals(AdminAccess.Result.WRONG, logIn(CONNECTION, ADDRESS, "guess" + attempt));
        }
        assertEquals(AdminAccess.Result.LOCKED_OUT, logIn(CONNECTION, ADDRESS, "guess5"));

        // reconnecting does not help, and neither does the right password while locked out
        assertTrue(access.challenge(CONNECTION + 1, ADDRESS).isEmpty());
        assertTrue(access.secondsLockedOut(ADDRESS) > 0);
        // another address is not affected
        assertEquals(AdminAccess.Result.ACCEPTED, logIn(CONNECTION + 2, "/198.51.100.4", MASTER));
    }

    @Test
    void theLockoutEndsAfterFifteenMinutes() {
        for (int attempt = 1; attempt <= AdminAccess.MAXIMUM_FAILURES; attempt++) {
            logIn(CONNECTION, ADDRESS, "guess" + attempt);
        }
        nowMillis += AdminAccess.LOCKOUT_MILLIS + 1;

        assertEquals(0, access.secondsLockedOut(ADDRESS));
        assertEquals(AdminAccess.Result.ACCEPTED, logIn(CONNECTION, ADDRESS, MASTER));
    }

    @Test
    void adminRightsEndWithTheConnection() {
        logIn(CONNECTION, ADDRESS, MASTER);

        assertTrue(access.remove(CONNECTION));

        assertFalse(access.isAdmin(CONNECTION));
    }

    @Test
    void adminRightsFollowTheConnectionWhenALoadRenumbersIt() {
        logIn(CONNECTION, ADDRESS, MASTER);

        access.renumber(Map.of(CONNECTION, 0, 7, CONNECTION));

        assertTrue(access.isAdmin(0));
        assertFalse(access.isAdmin(CONNECTION));
    }

    @Test
    void aServerWithoutAnAdminLoginLetsNobodyIn() {
        AdminAccess none = AdminAccess.none();

        assertFalse(none.hasAdminLogin());
        assertFalse(none.isDefaultPassword());
        assertTrue(none.challenge(CONNECTION, ADDRESS).isEmpty());
        assertEquals(AdminAccess.Result.NO_ADMIN_LOGIN, none.login(CONNECTION, ADDRESS, new byte[32]));
    }

    @Test
    void aNewMasterPasswordAppliesToTheNextLogin() {
        store.saved = Optional.of(MasterPasswordKey.fromPassword("Brand-New-Master".toCharArray()));

        assertEquals(AdminAccess.Result.WRONG, logIn(CONNECTION, ADDRESS, MASTER));
        assertEquals(AdminAccess.Result.ACCEPTED, logIn(CONNECTION, ADDRESS, "Brand-New-Master"));
    }

    @Test
    void theAdminChangesTheDefaultPasswordAndOtherAdminsAreLoggedOut() {
        store.saved = Optional.empty();
        logIn(CONNECTION, ADDRESS, DEFAULT);
        // someone else got in with the public default first
        logIn(CONNECTION + 1, "/198.51.100.4", DEFAULT);

        assertEquals(AdminAccess.Result.ACCEPTED, change(CONNECTION, ADDRESS, DEFAULT, "Brand-New-Master"));

        assertFalse(access.isDefaultPassword());
        assertTrue(access.isAdmin(CONNECTION));
        assertFalse(access.isAdmin(CONNECTION + 1));
        assertEquals(AdminAccess.Result.WRONG, logIn(CONNECTION + 1, "/198.51.100.4", DEFAULT));
        assertEquals(AdminAccess.Result.ACCEPTED, logIn(CONNECTION + 2, ADDRESS, "Brand-New-Master"));
    }

    @Test
    void onlyTheAdminCanChangeThePassword() {
        assertTrue(access.changeChallenge(CONNECTION, ADDRESS).isEmpty());
        assertEquals(AdminAccess.Result.NOT_ADMIN, access.change(CONNECTION, ADDRESS, "anything"));

        assertEquals(Optional.of(key), store.saved);
    }

    @Test
    void aWrongCurrentPasswordSavesNothingAndCountsTowardTheLockout() {
        logIn(CONNECTION, ADDRESS, MASTER);

        for (int attempt = 1; attempt < AdminAccess.MAXIMUM_FAILURES; attempt++) {
            assertEquals(AdminAccess.Result.WRONG, change(CONNECTION, ADDRESS, "guess" + attempt, "Brand-New-Master"));
        }
        assertEquals(AdminAccess.Result.LOCKED_OUT, change(CONNECTION, ADDRESS, "guess5", "Brand-New-Master"));

        assertEquals(Optional.of(key), store.saved);
        assertTrue(access.changeChallenge(CONNECTION, ADDRESS).isEmpty());
    }

    @Test
    void theDefaultCannotBeSetAgain() {
        logIn(CONNECTION, ADDRESS, MASTER);

        assertEquals(AdminAccess.Result.DEFAULT_REFUSED, change(CONNECTION, ADDRESS, MASTER, DEFAULT));

        assertEquals(Optional.of(key), store.saved);
    }

    @Test
    void aChangedSealedKeyIsRefused() {
        logIn(CONNECTION, ADDRESS, MASTER);
        AdminAccess.ChangeChallenge challenge = access.changeChallenge(CONNECTION, ADDRESS).orElseThrow();
        byte[] currentKey = AdminLoginProof.deriveKey(MASTER.toCharArray(), challenge.currentSalt(),
              challenge.currentIterations());
        byte[] sealKey = AdminLoginProof.changeSealKey(currentKey, challenge.challenge());
        byte[] sealed = AdminLoginProof.decode(AdminLoginProof.seal(sealKey, challenge.challenge(), new byte[32]));
        sealed[sealed.length - 1] ^= 1;

        assertEquals(AdminAccess.Result.WRONG, access.change(CONNECTION, ADDRESS, AdminLoginProof.encode(sealed)));
        assertEquals(Optional.of(key), store.saved);
    }

    @Test
    void aFailedSaveKeepsTheOldPassword() {
        logIn(CONNECTION, ADDRESS, MASTER);
        store.unwritable = true;

        assertEquals(AdminAccess.Result.SAVE_FAILED, change(CONNECTION, ADDRESS, MASTER, "Brand-New-Master"));

        assertEquals(Optional.of(key), store.saved);
        assertTrue(access.isAdmin(CONNECTION));
    }
}
