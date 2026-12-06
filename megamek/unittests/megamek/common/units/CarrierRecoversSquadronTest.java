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

import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.Player;
import megamek.common.bays.ASFBay;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.options.GameOptions;
import megamek.common.options.OptionsConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A carrier recovers a fighter squadron into a fighter bay (#9946). A squadron is not itself a fighter, and the
 * carrier used to look in its fighter bays only for a fighter, so recovering a squadron threw and the move was lost.
 */
class CarrierRecoversSquadronTest {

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
        game.setPhase(GamePhase.MOVEMENT);
    }

    @Test
    @DisplayName("A carrier recovers a squadron of two into a two-fighter bay")
    void carrierRecoversASquadron() {
        Dropship carrier = addCarrierWithFighterBay(2);
        FighterSquadron squadron = addSquadronOf(addFighter(), addFighter());

        carrier.recover(squadron);

        assertTrue(carrier.getLoadedUnits().contains(squadron));
    }

    @Test
    @DisplayName("A carrier still recovers a single fighter")
    void carrierRecoversASingleFighter() {
        Dropship carrier = addCarrierWithFighterBay(2);
        AeroSpaceFighter fighter = addFighter();

        carrier.recover(fighter);

        assertTrue(carrier.getLoadedUnits().contains(fighter));
    }

    private Dropship addCarrierWithFighterBay(int fighters) {
        Dropship carrier = new Dropship();
        addToGame(carrier);
        carrier.addTransporter(new ASFBay(fighters, 1, 1));
        return carrier;
    }

    private AeroSpaceFighter addFighter() {
        AeroSpaceFighter fighter = new AeroSpaceFighter();
        addToGame(fighter);
        return fighter;
    }

    private FighterSquadron addSquadronOf(Entity... members) {
        FighterSquadron squadron = new FighterSquadron("Alpha");
        addToGame(squadron);
        for (Entity member : members) {
            squadron.load(member, false);
        }
        return squadron;
    }

    private void addToGame(Entity entity) {
        entity.setId(game.getNextEntityId());
        entity.setOwner(player);
        game.addEntity(entity);
    }
}
