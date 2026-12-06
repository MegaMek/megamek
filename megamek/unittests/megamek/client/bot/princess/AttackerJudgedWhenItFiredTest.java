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
package megamek.client.bot.princess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Issue #9867: a player's Nightstar and a bot Tundra Wolf fired at each other in the same round, and the Tundra
 * Wolf's fire crippled the Nightstar. At the end of the round the bot saw a crippled unit among its attackers and
 * marked the player dishonored, then fired on the player's crippled units. The Nightstar fired as a healthy unit, so
 * its attack must be judged by how it stood when it fired.
 */
class AttackerJudgedWhenItFiredTest {

    private static final int TUNDRA_WOLF_ID = 10;
    private static final int NIGHTSTAR_ID = 50;
    private static final int PLAYER_ID = 2;

    private Princess princess;
    private Entity nightstar;

    @BeforeEach
    void setUp() {
        princess = spy(new Princess("TestPrincess", UUID.randomUUID().toString(), 1));
        princess.getBehaviorSettings().setForcedWithdrawal(true);

        Game mockGame = mock(Game.class);
        doReturn(mockGame).when(princess).getGame();
        List<Player> players = List.of(player(1), player(PLAYER_ID));
        when(mockGame.getPlayersList()).thenReturn(players);

        nightstar = mock(Mek.class);
        when(nightstar.getId()).thenReturn(NIGHTSTAR_ID);
        when(nightstar.getOwnerId()).thenReturn(PLAYER_ID);
        when(nightstar.isMilitary()).thenReturn(true);
        when(nightstar.getDisplayName()).thenReturn("Nightstar NSR-9J");
        when(mockGame.getEntity(NIGHTSTAR_ID)).thenReturn(nightstar);

        // The bot's Tundra Wolf is healthy, so being shot is only a dishonor if the shooter was crippled.
        Entity tundraWolf = mock(Mek.class);
        when(tundraWolf.getId()).thenReturn(TUNDRA_WOLF_ID);
        when(tundraWolf.getDisplayName()).thenReturn("Tundra Wolf 2");
        when(tundraWolf.getAttackedByThisTurn()).thenReturn(Set.of(NIGHTSTAR_ID));
        when(mockGame.getEntity(TUNDRA_WOLF_ID)).thenReturn(tundraWolf);
        doReturn(List.of(tundraWolf)).when(princess).getEntitiesOwned();
    }

    private static Player player(int id) {
        Player player = mock(Player.class);
        when(player.getId()).thenReturn(id);
        return player;
    }

    /** Applies damage that cripples the Nightstar, as the entity update packet does. */
    private void crippleNightstar() {
        when(nightstar.isCrippled()).thenReturn(true);
        princess.getHonorUtil().checkEnemyBroken(nightstar, true);
    }

    @Test
    void aUnitCrippledByTheFireItExchangedIsNoDishonor() {
        // Round 5 firing phase: the Nightstar is healthy when attacks are declared.
        princess.getHonorUtil().rememberBrokenEnemiesAtDeclaration();
        // The Tundra Wolf's fire takes off the Nightstar's arm during the same phase.
        crippleNightstar();

        princess.checkForDishonoredEnemies();

        assertTrue(princess.resolveDishonoredPlayerIds().isEmpty(),
              "the Nightstar fired as a healthy unit, so the player keeps the truce");
    }

    @Test
    void aUnitAlreadyCrippledWhenItFiresDishonorsItsSide() {
        // The positive case, so the test above cannot pass just because nothing is ever judged.
        crippleNightstar();
        princess.getHonorUtil().rememberBrokenEnemiesAtDeclaration();

        princess.checkForDishonoredEnemies();

        assertEquals(List.of(PLAYER_ID), princess.resolveDishonoredPlayerIds());
    }

    @Test
    void theSavedViewIgnoresDamageTakenAfterIt() {
        IHonorUtil honorUtil = princess.getHonorUtil();
        honorUtil.rememberBrokenEnemiesAtDeclaration();
        crippleNightstar();

        assertFalse(honorUtil.wasEnemyBrokenWhenAttacking(NIGHTSTAR_ID, PLAYER_ID));
        assertTrue(honorUtil.isEnemyBroken(NIGHTSTAR_ID, PLAYER_ID, true),
              "the Nightstar is still protected from now on, as a crippled unit");
    }

    @Test
    void theNextSavedViewIncludesTheUnitCrippledThisTurn() {
        // Round 6: the Nightstar was crippled last round, so firing now would break the truce.
        princess.getHonorUtil().rememberBrokenEnemiesAtDeclaration();
        crippleNightstar();
        princess.getHonorUtil().rememberBrokenEnemiesAtDeclaration();

        assertTrue(princess.getHonorUtil().wasEnemyBrokenWhenAttacking(NIGHTSTAR_ID, PLAYER_ID));
    }

    @Test
    void anUnarmedUnitThatAttacksDishonorsItsSide() {
        // Issue #9958: an unarmed unit is a non-combatant only until it strikes. The server now records the striker
        // of a kick or punch too, so this is how a civilian's melee attack reaches the bot.
        when(nightstar.isMilitary()).thenReturn(false);
        princess.getHonorUtil().rememberBrokenEnemiesAtDeclaration();

        princess.checkForDishonoredEnemies();

        assertEquals(List.of(PLAYER_ID), princess.resolveDishonoredPlayerIds());
    }
}
