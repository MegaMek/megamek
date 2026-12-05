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
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

import megamek.common.CriticalSlot;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.loaders.MekFileParser;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Aero;
import megamek.common.units.Entity;
import megamek.common.units.FighterSquadron;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests for #9663: a Weapon critical hit on a capital fighter damages only that fighter (SO:AAR p.31). The Cheetah F-11
 * carries one Small Pulse Laser in the nose and one Medium Pulse Laser in each wing, so each fighter has a nose group
 * of 1 and a wing group of 2.
 */
class CapitalFighterWeaponCriticalTest {

    private static final String FIGHTER_FILE = "testresources/data/mekfiles/Cheetah F-11.blk";

    private Game game;
    private Player player;
    private TWGameManager gameManager;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setPhase(GamePhase.LOUNGE);
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER).setValue(true);
        player = new Player(1, "Player");
        game.addPlayer(1, player);
        gameManager = new TWGameManager();
        gameManager.setGame(game);
    }

    @Test
    @DisplayName("A Nose hit destroys only that fighter's nose weapons")
    void noseHitDamagesOnlyThatFighter() {
        FighterSquadron squadron = createSquadron(3);
        List<Entity> fighters = squadron.getSubEntities();

        weaponCritical(fighters.get(0), Aero.LOC_NOSE);

        assertEquals(0, weaponsAt(fighters.get(0), Aero.LOC_NOSE));
        assertEquals(1, weaponsAt(fighters.get(1), Aero.LOC_NOSE));
        assertEquals(1, weaponsAt(fighters.get(2), Aero.LOC_NOSE));
        assertEquals(2, weaponsAt(squadron, Aero.LOC_NOSE));
        assertEquals(6, weaponsAt(squadron, Aero.LOC_WINGS));
    }

    @Test
    @DisplayName("Wing hits on two different fighters halve each one's wings, nothing more")
    void wingHitsOnTwoFightersHalveEach() {
        FighterSquadron squadron = createSquadron(3);
        List<Entity> fighters = squadron.getSubEntities();

        weaponCritical(fighters.get(0), Aero.LOC_LEFT_WING);
        weaponCritical(fighters.get(1), Aero.LOC_RIGHT_WING);

        assertEquals(1, weaponsAt(fighters.get(0), Aero.LOC_WINGS));
        assertEquals(1, weaponsAt(fighters.get(1), Aero.LOC_WINGS));
        assertEquals(2, weaponsAt(fighters.get(2), Aero.LOC_WINGS));
        assertEquals(4, weaponsAt(squadron, Aero.LOC_WINGS));
    }

    @Test
    @DisplayName("A fighter's second wing hit destroys its wing weapons")
    void secondWingHitOnSameFighterDestroys() {
        FighterSquadron squadron = createSquadron(3);
        Entity fighter = squadron.getSubEntities().getFirst();

        weaponCritical(fighter, Aero.LOC_LEFT_WING);
        weaponCritical(fighter, Aero.LOC_RIGHT_WING);

        assertEquals(0, weaponsAt(fighter, Aero.LOC_WINGS));
        assertEquals(4, weaponsAt(squadron, Aero.LOC_WINGS));
    }

    @Test
    @DisplayName("The damage lasts when the squadron rebuilds its groups next round")
    void damageSurvivesSquadronRebuild() {
        FighterSquadron squadron = createSquadron(3);
        List<Entity> fighters = squadron.getSubEntities();
        weaponCritical(fighters.get(0), Aero.LOC_NOSE);
        weaponCritical(fighters.get(1), Aero.LOC_LEFT_WING);

        squadron.updateWeaponGroups();

        assertEquals(2, weaponsAt(squadron, Aero.LOC_NOSE));
        assertEquals(5, weaponsAt(squadron, Aero.LOC_WINGS));
    }

    @Test
    @DisplayName("A wing hit on a squadron of one halves the fighter's wing weapons")
    void squadronOfOneWingHit() {
        Entity fighter = createSquadron(1).getSubEntities().getFirst();

        weaponCritical(fighter, Aero.LOC_LEFT_WING);

        assertEquals(1, weaponsAt(fighter, Aero.LOC_WINGS));
        assertEquals(1, weaponsAt(fighter, Aero.LOC_NOSE));
    }

    @Test
    @DisplayName("The report names the fighter that was hit")
    void reportNamesFighter() {
        FighterSquadron squadron = createSquadron(2);
        Entity fighter = squadron.getSubEntities().getFirst();

        Vector<Report> reports = weaponCritical(fighter, Aero.LOC_NOSE);

        assertEquals(9152, reports.getFirst().messageId);
        assertEquals(fighter.getId(), reports.getFirst().subject);
    }

    private Vector<Report> weaponCritical(Entity fighter, int location) {
        CriticalSlot weaponCritical = new CriticalSlot(CriticalSlot.TYPE_SYSTEM, Aero.CRIT_WEAPON);
        return gameManager.applyCriticalHit(fighter, location, weaponCritical, true, 0, false);
    }

    /** Working weapons in the location's groups (hit groups count as none). */
    private static int weaponsAt(Entity entity, int location) {
        int weapons = 0;
        for (WeaponMounted group : entity.getWeaponGroupList()) {
            if ((group.getLocation() == location) && !group.isHit()) {
                weapons += group.getNWeapons();
            }
        }
        return weapons;
    }

    private FighterSquadron createSquadron(int fighterCount) {
        List<Entity> fighters = new ArrayList<>();
        for (int i = 0; i < fighterCount; i++) {
            fighters.add(createFighter());
        }
        FighterSquadron squadron = new FighterSquadron("Alpha");
        squadron.setOwner(player);
        game.addEntity(squadron);
        for (Entity fighter : fighters) {
            squadron.load(fighter, false);
        }
        squadron.updateWeaponGroups();
        return squadron;
    }

    private Entity createFighter() {
        Entity fighter = null;
        try {
            fighter = new MekFileParser(new File(FIGHTER_FILE)).getEntity();
        } catch (Exception exception) {
            fail("Could not load " + FIGHTER_FILE + ": " + exception.getMessage());
        }
        fighter.setOwner(player);
        game.addEntity(fighter);
        ((Aero) fighter).updateWeaponGroups();
        return fighter;
    }
}
