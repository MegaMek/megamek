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
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.Vector;

import megamek.common.HitData;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.ToHitData;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.FighterSquadron;
import megamek.common.weapons.DamageType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests for #9664: where a hit lands on a squadron fighter, and so which critical hit it can cause, follows the side
 * the attack came from (SO:AAR p.30), not always the front table.
 */
class SquadronFighterHitSideTest {

    /** Enough rolls that every 2D6 result shows up; a missing result over this many is not a real chance. */
    private static final int ROLLS = 300;

    private Game game;
    private Player player;
    private TWDamageManager damageManager;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setPhase(GamePhase.LOUNGE);
        player = new Player(1, "Player");
        game.addPlayer(1, player);
        TWGameManager gameManager = new TWGameManager();
        gameManager.setGame(game);
        damageManager = new TWDamageManager(gameManager, game);
    }

    @Test
    @DisplayName("A squadron hit keeps the attack's hit table and side")
    void squadronHitKeepsTableAndSide() {
        FighterSquadron squadron = createSquadron(2);

        HitData hit = squadron.rollHitLocation(ToHitData.HIT_ABOVE, ToHitData.SIDE_LEFT);

        assertEquals(ToHitData.HIT_ABOVE, hit.getHitTable());
        assertEquals(ToHitData.SIDE_LEFT, hit.getAttackSide());
    }

    @Test
    @DisplayName("A side attack on a squadron fighter rolls criticals on the side table")
    void sideAttackUsesSideTable() {
        FighterSquadron squadron = createSquadron(1);
        AeroSpaceFighter fighter = (AeroSpaceFighter) squadron.getSubEntities().getFirst();
        Set<Integer> potentialCriticals = new HashSet<>();

        for (int i = 0; i < ROLLS; i++) {
            HitData squadronHit = squadron.rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_LEFT);
            damageManager.damageSquadronFighter(new Vector<Report>(), squadron, squadronHit, 0, false,
                  DamageType.NONE, false, false, false, false, false);
            potentialCriticals.add(fighter.getPotCrit());
        }

        // Heat Sink and FCS are only on the front table
        assertFalse(potentialCriticals.contains(AeroSpaceFighter.CRIT_HEATSINK), potentialCriticals.toString());
        assertFalse(potentialCriticals.contains(AeroSpaceFighter.CRIT_FCS), potentialCriticals.toString());
        // Crew, Bomb and Engine are on the side table but never on the front table
        assertTrue(potentialCriticals.contains(AeroSpaceFighter.CRIT_CREW), potentialCriticals.toString());
        assertTrue(potentialCriticals.contains(AeroSpaceFighter.CRIT_BOMB), potentialCriticals.toString());
        assertTrue(potentialCriticals.contains(AeroSpaceFighter.CRIT_ENGINE), potentialCriticals.toString());
    }

    @Test
    @DisplayName("A random side (orbital bombardment) uses the front table and sets a new potential critical")
    void randomSideUsesFrontTable() {
        FighterSquadron squadron = createSquadron(1);
        AeroSpaceFighter fighter = (AeroSpaceFighter) squadron.getSubEntities().getFirst();
        Set<Integer> potentialCriticals = new HashSet<>();

        for (int i = 0; i < ROLLS; i++) {
            // A stale critical from an earlier hit; the new roll must replace it
            fighter.setPotCrit(AeroSpaceFighter.CRIT_ENGINE);
            HitData squadronHit = squadron.rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_RANDOM);
            assertEquals(ToHitData.SIDE_FRONT, squadronHit.getAttackSide());
            damageManager.damageSquadronFighter(new Vector<Report>(), squadron, squadronHit, 0, false,
                  DamageType.NONE, false, false, false, false, false);
            potentialCriticals.add(fighter.getPotCrit());
        }

        // Crew, Bomb and Engine are never on the front table
        assertFalse(potentialCriticals.contains(AeroSpaceFighter.CRIT_ENGINE), potentialCriticals.toString());
        assertFalse(potentialCriticals.contains(AeroSpaceFighter.CRIT_CREW), potentialCriticals.toString());
        assertFalse(potentialCriticals.contains(AeroSpaceFighter.CRIT_BOMB), potentialCriticals.toString());
    }

    private FighterSquadron createSquadron(int fighterCount) {
        FighterSquadron squadron = new FighterSquadron("Alpha");
        squadron.setOwner(player);
        game.addEntity(squadron);
        for (int i = 0; i < fighterCount; i++) {
            AeroSpaceFighter fighter = new AeroSpaceFighter();
            fighter.setChassis("Shade");
            fighter.setOwner(player);
            game.addEntity(fighter);
            squadron.load(fighter, false);
        }
        return squadron;
    }
}
