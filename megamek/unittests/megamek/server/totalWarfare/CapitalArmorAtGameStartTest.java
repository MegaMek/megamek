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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

import java.io.File;
import java.lang.reflect.Field;

import megamek.common.Player;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.loaders.MekFileParser;
import megamek.common.net.packets.Packet;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Aero;
import megamek.common.units.Entity;
import megamek.common.units.LandAirMek;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests for #9667: a capital fighter's armor is worked out from the armor it has when the game starts (SO:AAR p.26),
 * and damage it arrived with is not applied again when the game ends. The fighter is given the armor of the book's
 * example, an S-HA-OA Shade: 116 points, capital armor 12, Fatal Threshold 3.
 */
class CapitalArmorAtGameStartTest {

    private static final String FIGHTER_FILE = "testresources/data/mekfiles/Cheetah F-11.blk";
    private static final String LAM_FILE = "testresources/data/mekfiles/Shadow Hawk LAM SHD-X2.mtf";
    private static final int[] FACINGS = { Aero.LOC_NOSE, Aero.LOC_LEFT_WING, Aero.LOC_RIGHT_WING, Aero.LOC_AFT };
    private static final int FULL_ARMOR_PER_FACING = 29;
    /** Nose, left wing, right wing, aft: 58 points, half of 116 */
    private static final int[] HALF_ARMOR = { 15, 14, 14, 15 };

    private Game game;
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
        game.addPlayer(1, new Player(1, "Player"));
        gameManager = spy(new TWGameManager());
        gameManager.setGame(game);
        doNothing().when(gameManager).send(any(Packet.class));
    }

    @Test
    @DisplayName("A fighter at full armor gets the book's values")
    void fullArmorFighterGetsBookValues() {
        Aero fighter = createFighter();

        gameManager.checkEntityExchange();

        assertEquals(12, fighter.getCapArmor());
        assertEquals(12, fighter.getCap0Armor());
        assertEquals(3, fighter.getFatalThresh());
    }

    @Test
    @DisplayName("A fighter that starts the game at half armor gets half the capital armor")
    void damagedFighterGetsCapitalArmorFromCurrentArmor() {
        Aero fighter = createFighter();
        damageToHalf(fighter);

        gameManager.checkEntityExchange();

        assertEquals(6, fighter.getCapArmor());
        assertEquals(12, fighter.getCap0Armor());
        assertEquals(2, fighter.getFatalThresh());
    }

    @Test
    @DisplayName("Damage the fighter arrived with is not applied again when the game ends")
    void arrivalDamageIsNotAppliedAgainAtGameEnd() {
        Aero fighter = createFighter();
        damageToHalf(fighter);
        gameManager.checkEntityExchange();

        fighter.doDisbandDamage();

        assertEquals(58, fighter.getTotalArmor());
    }

    @Test
    @DisplayName("Capital damage taken in play is applied when the game ends")
    void damageTakenInPlayIsAppliedAtGameEnd() {
        Aero fighter = createFighter();
        damageToHalf(fighter);
        gameManager.checkEntityExchange();
        fighter.setCapArmor(fighter.getCapArmor() - 1);

        fighter.doDisbandDamage();

        assertEquals(48, fighter.getTotalArmor());
    }

    @Test
    @DisplayName("A game saved before this change still applies the damage taken in play at the end")
    void olderSaveStillAppliesDamageTakenInPlay() throws Exception {
        Aero fighter = createFighter();
        gameManager.checkEntityExchange();
        // An older save has no game-start value, so the field is loaded as 0
        Field atGameStart = Aero.class.getDeclaredField("capitalArmorAtGameStart");
        atGameStart.setAccessible(true);
        atGameStart.setInt(fighter, 0);
        fighter.setCapArmor(fighter.getCapArmor() - 1);

        fighter.doDisbandDamage();

        assertEquals(106, fighter.getTotalArmor(), "1 capital point taken in play is 10 standard points");
    }

    @Test
    @DisplayName("A Land-Air Mek that starts the game damaged gets capital armor from its current armor")
    void damagedLandAirMekGetsCapitalArmorFromCurrentArmor() throws Exception {
        LandAirMek landAirMek = (LandAirMek) new MekFileParser(new File(LAM_FILE)).getEntity();
        landAirMek.setOwner(game.getPlayer(1));
        landAirMek.setId(game.getNextEntityId());
        game.addEntity(landAirMek);
        int fullCapitalArmor = landAirMek.getCap0Armor();
        for (int location = 0; location < landAirMek.locations(); location++) {
            landAirMek.setArmor(0, location);
            if (landAirMek.hasRearArmor(location)) {
                landAirMek.setArmor(0, location, true);
            }
        }

        gameManager.checkEntityExchange();

        assertEquals(fullCapitalArmor, landAirMek.getCap0Armor());
        assertEquals(1, landAirMek.getCapArmor(), "no armor left gives the minimum capital armor of 1");
    }

    private Aero createFighter() {
        Entity fighter;
        try {
            fighter = new MekFileParser(new File(FIGHTER_FILE)).getEntity();
        } catch (Exception exception) {
            fail("Could not load " + FIGHTER_FILE + ": " + exception.getMessage());
            return null;
        }
        for (int facing : FACINGS) {
            fighter.initializeArmor(FULL_ARMOR_PER_FACING, facing);
        }
        fighter.setOwner(game.getPlayer(1));
        fighter.setId(game.getNextEntityId());
        game.addEntity(fighter);
        return (Aero) fighter;
    }

    private void damageToHalf(Aero fighter) {
        for (int index = 0; index < FACINGS.length; index++) {
            fighter.setArmor(HALF_ARMOR[index], FACINGS[index]);
        }
    }
}
