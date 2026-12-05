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
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import megamek.common.net.AdminLoginProof;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the admin login: the challenge and answer, single use, expiry, the lockout after five wrong answers from one
 * address, and admin rights ending with the connection.
 */
class AdminAccessTest {
    private static final String MASTER = "Owner-Only-1949";
    private static final int CONNECTION = 3;
    private static final String ADDRESS = "/203.0.113.7";

    /** Deriving a key is slow on purpose, so the tests share one. */
    private static MasterPasswordKey key;

    private Optional<MasterPasswordKey> currentKey;
    private long nowMillis;
    private AdminAccess access;

    @BeforeAll
    static void makeKey() {
        key = MasterPasswordKey.fromPassword(MASTER.toCharArray());
    }

    @BeforeEach
    void setUp() {
        currentKey = Optional.of(key);
        nowMillis = 1_000_000;
        access = new AdminAccess(() -> currentKey, () -> nowMillis);
    }

    /** Asks for a challenge and answers it the way the client does, from the typed password. */
    private AdminAccess.Result logIn(int connId, String address, String password) {
        AdminAccess.Challenge challenge = access.challenge(connId, address).orElseThrow();
        String answer = AdminLoginProof.answerFromPassword(password.toCharArray(), challenge.salt(),
              challenge.iterations(), challenge.challenge());
        return access.login(connId, address, AdminLoginProof.decode(answer));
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
    void withoutAMasterPasswordNobodyCanLogIn() {
        currentKey = Optional.empty();

        assertFalse(access.hasMasterPassword());
        assertTrue(access.challenge(CONNECTION, ADDRESS).isEmpty());
        assertEquals(AdminAccess.Result.NO_MASTER_PASSWORD, access.login(CONNECTION, ADDRESS, new byte[32]));
    }

    @Test
    void aNewMasterPasswordAppliesToTheNextLogin() {
        currentKey = Optional.of(MasterPasswordKey.fromPassword("Brand-New-Master".toCharArray()));

        assertEquals(AdminAccess.Result.WRONG, logIn(CONNECTION, ADDRESS, MASTER));
        assertEquals(AdminAccess.Result.ACCEPTED, logIn(CONNECTION, ADDRESS, "Brand-New-Master"));
    }

    /** Answers a setup challenge the way the client does, from the typed code and the new master password. */
    private AdminAccess.Result setUp(int connId, String address, String typedCode, String newPassword) {
        AdminAccess.SetupChallenge challenge = access.setupChallenge(connId, address).orElseThrow();
        byte[] sealKey = AdminLoginProof.deriveSetupKey(typedCode.toCharArray(), challenge.challenge());
        byte[] newKey = AdminLoginProof.deriveKey(newPassword.toCharArray(), challenge.newKeySalt(),
              challenge.iterations());
        return access.setup(connId, address, AdminLoginProof.seal(sealKey, challenge.challenge(), newKey));
    }

    private String startSetupWithoutMasterPassword() {
        currentKey = Optional.empty();
        return access.startSetup(newKey -> currentKey = Optional.of(newKey)).orElseThrow();
    }

    @Test
    void theRightSetupCodeSetsTheMasterPasswordAndMakesTheConnectionAdmin() {
        String code = startSetupWithoutMasterPassword();
        assertTrue(access.isSetupAvailable());

        // dashes, spaces and case do not matter when the code is typed
        String typed = code.toLowerCase(Locale.ROOT).replace("-", " ");
        assertEquals(AdminAccess.Result.ACCEPTED, setUp(CONNECTION, ADDRESS, typed, "Brand-New-Master"));

        assertTrue(access.isAdmin(CONNECTION));
        assertTrue(access.hasMasterPassword());
        assertFalse(access.isSetupAvailable());
        // the new master password now logs in, from another connection
        assertEquals(AdminAccess.Result.ACCEPTED, logIn(CONNECTION + 1, ADDRESS, "Brand-New-Master"));
    }

    @Test
    void aWrongSetupCodeSavesNothingAndCountsTowardTheLockout() {
        startSetupWithoutMasterPassword();

        for (int attempt = 1; attempt < AdminAccess.MAXIMUM_FAILURES; attempt++) {
            assertEquals(AdminAccess.Result.WRONG,
                  setUp(CONNECTION, ADDRESS, "AAAA-BBBB-CCCC-DDD" + attempt, "Brand-New-Master"));
        }
        assertEquals(AdminAccess.Result.LOCKED_OUT,
              setUp(CONNECTION, ADDRESS, "AAAA-BBBB-CCCC-DDDD", "Brand-New-Master"));

        assertFalse(access.hasMasterPassword());
        assertFalse(access.isAdmin(CONNECTION));
        assertTrue(access.setupChallenge(CONNECTION, ADDRESS).isEmpty());
    }

    @Test
    void aChangedSealedKeyIsRefused() {
        String code = startSetupWithoutMasterPassword();
        AdminAccess.SetupChallenge challenge = access.setupChallenge(CONNECTION, ADDRESS).orElseThrow();
        byte[] sealKey = AdminLoginProof.deriveSetupKey(code.toCharArray(), challenge.challenge());
        byte[] sealed = AdminLoginProof.decode(AdminLoginProof.seal(sealKey, challenge.challenge(), new byte[32]));
        sealed[sealed.length - 1] ^= 1;

        assertEquals(AdminAccess.Result.WRONG,
              access.setup(CONNECTION, ADDRESS, AdminLoginProof.encode(sealed)));
        assertFalse(access.hasMasterPassword());
    }

    @Test
    void aFailedSaveLeavesTheSetupOpen() {
        currentKey = Optional.empty();
        String code = access.startSetup(newKey -> {
            throw new IOException("disk full");
        }).orElseThrow();

        assertEquals(AdminAccess.Result.SAVE_FAILED, setUp(CONNECTION, ADDRESS, code, "Brand-New-Master"));

        assertFalse(access.isAdmin(CONNECTION));
        assertTrue(access.isSetupAvailable());
    }

    @Test
    void thereIsNoSetupWhenAMasterPasswordExists() {
        assertTrue(access.startSetup(newKey -> currentKey = Optional.of(newKey)).isEmpty());

        assertFalse(access.isSetupAvailable());
        assertTrue(access.setupChallenge(CONNECTION, ADDRESS).isEmpty());
        assertEquals(AdminAccess.Result.SETUP_UNAVAILABLE, access.setup(CONNECTION, ADDRESS, "anything"));
    }

    @Test
    void setupCodesAreThreeGroupsOfFourReadableCharacters() {
        String code = AdminLoginProof.newSetupCode();

        assertTrue(code.matches("[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){2}"), code);
    }
}
