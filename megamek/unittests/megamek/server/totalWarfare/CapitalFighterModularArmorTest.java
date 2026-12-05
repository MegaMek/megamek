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

import java.io.File;
import java.io.IOException;

import megamek.common.DamageInfo;
import megamek.common.HitData;
import megamek.common.Player;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.loaders.MekFileParser;
import megamek.common.options.GameOptions;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Aero;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.FighterSquadron;
import megamek.server.Server;
import megamek.utils.ServerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A slot of Modular Armor absorbs 10 standard-scale points and is then used up (TO:AUE p.93). On a capital fighter the
 * damage is in capital scale by the time Modular Armor is applied, and a slot used to absorb 10 capital points: 100
 * standard-scale points, which made a fighter in a squadron close to invincible.
 */
class CapitalFighterModularArmorTest {

    private static final String FIGHTER_FILE = "testresources/megamek/common/units/Cheetah F-11.blk";
    private static final String MODULAR_ARMOR = "ISModularArmor";
    private static final int TWENTY_STANDARD_POINTS = 20;

    private final TWGameManager gameManager = new TWGameManager();
    private TWDamageManager damageManager;
    private Game game;
    private Player player;
    private Server server;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() throws IOException {
        game = gameManager.getGame();
        game.setOptions(new GameOptions());
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER).setValue(true);
        damageManager = new TWDamageManager(gameManager, game);
        gameManager.setDamageManager(damageManager);
        server = ServerFactory.createServer(gameManager);
        player = new Player(1, "Test");
        game.addPlayer(1, player);
    }

    @AfterEach
    void tearDown() {
        server.die();
    }

    @Test
    @DisplayName("A slot absorbs 10 points of a 20-point hit; the other 10 take off 1 capital armor")
    void slotAbsorbsTenStandardPointsOfACapitalFighterHit() throws Exception {
        AeroSpaceFighter fighter = loadFighterWithModularArmor();
        putInSquadronOfOne(fighter);
        int capitalArmorAtStart = fighter.getCapArmor();

        hitNose(fighter);

        assertEquals(1, capitalArmorAtStart - fighter.getCapArmor());
    }

    @Test
    @DisplayName("The slot is used up by the first hit, so the second 20-point hit takes off 2 capital armor")
    void usedUpSlotAbsorbsNothingMore() throws Exception {
        AeroSpaceFighter fighter = loadFighterWithModularArmor();
        putInSquadronOfOne(fighter);
        hitNose(fighter);
        int capitalArmorAfterFirstHit = fighter.getCapArmor();

        hitNose(fighter);

        assertEquals(2, capitalArmorAfterFirstHit - fighter.getCapArmor());
    }

    @Test
    @DisplayName("A standard fighter is unchanged: the slot absorbs 10 of 20 points and the nose loses 10 armor")
    void standardFighterIsUnchanged() throws Exception {
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER).setValue(false);
        AeroSpaceFighter fighter = loadFighterWithModularArmor();
        int noseArmorAtStart = fighter.getArmor(Aero.LOC_NOSE);

        hitNose(fighter);

        assertEquals(10, noseArmorAtStart - fighter.getArmor(Aero.LOC_NOSE));
    }

    private void hitNose(AeroSpaceFighter fighter) {
        damageManager.damageEntity(new DamageInfo(fighter, new HitData(Aero.LOC_NOSE), TWENTY_STANDARD_POINTS));
    }

    private AeroSpaceFighter loadFighterWithModularArmor() throws Exception {
        AeroSpaceFighter fighter = (AeroSpaceFighter) new MekFileParser(new File(FIGHTER_FILE)).getEntity();
        fighter.setId(game.getNextEntityId());
        fighter.setOwner(player);
        game.addEntity(fighter);
        fighter.addEquipment(EquipmentType.get(MODULAR_ARMOR), Aero.LOC_NOSE);
        return fighter;
    }

    /** Only a squadron and the fighters in it are capital fighters, so this makes the fighter one (SO:AAR p.26). */
    private void putInSquadronOfOne(AeroSpaceFighter fighter) {
        FighterSquadron squadron = new FighterSquadron("Alpha");
        squadron.setId(game.getNextEntityId());
        squadron.setOwner(player);
        game.addEntity(squadron);
        squadron.load(fighter, false);
        fighter.autoSetCapArmor();
        fighter.autoSetFatalThresh();
    }
}
