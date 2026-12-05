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
package megamek.common.units;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import megamek.common.Player;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.loaders.MekFileParser;
import megamek.common.options.GameOptions;
import megamek.common.options.OptionsConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A fighter squadron is a military unit when its fighters are. It used to count as a civilian unit, because the
 * military flag is set when a unit file loads and a squadron is created in the lobby with no weapons of its own. The
 * honor warning and both bots read that flag.
 */
class FighterSquadronMilitaryTest {

    private static final String ARMED_FIGHTER_FILE = "testresources/megamek/common/units/Cheetah F-11.blk";

    private Game game;
    private Player player;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setOptions(new GameOptions());
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER).setValue(true);
        player = new Player(1, "Test");
        game.addPlayer(1, player);
    }

    @Test
    @DisplayName("A squadron of armed fighters is military")
    void squadronOfArmedFightersIsMilitary() throws Exception {
        Entity armedFighter = addArmedFighter();
        assertTrue(armedFighter.isMilitary(), "the test needs a fighter that is itself military");

        FighterSquadron squadron = addSquadronOf(armedFighter, addArmedFighter());

        assertTrue(squadron.isMilitary());
    }

    @Test
    @DisplayName("A squadron of unarmed fighters is not military")
    void squadronOfUnarmedFightersIsNotMilitary() {
        FighterSquadron squadron = addSquadronOf(addUnarmedFighter());

        assertFalse(squadron.isMilitary());
    }

    @Test
    @DisplayName("One armed fighter is enough")
    void oneArmedFighterIsEnough() throws Exception {
        FighterSquadron squadron = addSquadronOf(addUnarmedFighter(), addArmedFighter());

        assertTrue(squadron.isMilitary());
    }

    @Test
    @DisplayName("A destroyed fighter no longer counts")
    void destroyedFighterDoesNotCount() throws Exception {
        Entity armedFighter = addArmedFighter();
        FighterSquadron squadron = addSquadronOf(addUnarmedFighter(), armedFighter);

        armedFighter.setDestroyed(true);

        assertFalse(squadron.isMilitary());
    }

    private Entity addArmedFighter() throws Exception {
        Entity fighter = new MekFileParser(new File(ARMED_FIGHTER_FILE)).getEntity();
        return addToGame(fighter);
    }

    private Entity addUnarmedFighter() {
        return addToGame(new AeroSpaceFighter());
    }

    private Entity addToGame(Entity entity) {
        entity.setId(game.getNextEntityId());
        entity.setOwner(player);
        game.addEntity(entity);
        return entity;
    }

    private FighterSquadron addSquadronOf(Entity... members) {
        FighterSquadron squadron = new FighterSquadron("Alpha");
        addToGame(squadron);
        for (Entity member : members) {
            squadron.load(member, false);
        }
        return squadron;
    }
}
