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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import megamek.common.Player;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.units.FighterSquadronRules.Refusal;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests for #9671: who may form or join a fighter squadron.
 */
class FighterSquadronRulesTest {

    private Game game;
    private Player player;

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
    }

    @Test
    @DisplayName("Six fighters may form a squadron; seven may not")
    void sizeLimit() {
        assertEquals(Refusal.NONE, FighterSquadronRules.checkNewSquadron(aerospaceFighters(6), 6));
        assertEquals(Refusal.TOO_MANY, FighterSquadronRules.checkNewSquadron(aerospaceFighters(7), 6));
    }

    @Test
    @DisplayName("Large squadrons raise the limit from 6 to 10")
    void largeSquadronOption() {
        assertEquals(6, FighterSquadronRules.maxSize(game.getOptions()));
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_ALLOW_LARGE_SQUADRONS).setValue(true);
        assertEquals(10, FighterSquadronRules.maxSize(game.getOptions()));
    }

    @Test
    @DisplayName("Conventional and aerospace fighters may not share a squadron")
    void mixedKindsRefused() {
        List<Entity> fighters = new ArrayList<>(aerospaceFighters(2));
        fighters.add(addFighter(new ConvFighter(), "Boeing Jump Bomber"));
        fighters.add(addFighter(new ConvFighter(), "Boeing Jump Bomber"));

        assertEquals(Refusal.MIXED_KINDS, FighterSquadronRules.checkNewSquadron(fighters, 6));
    }

    @Test
    @DisplayName("An all-conventional squadron is allowed")
    void conventionalOnlyAllowed() {
        List<Entity> fighters = List.of(addFighter(new ConvFighter(), "Boeing Jump Bomber"),
              addFighter(new ConvFighter(), "Boeing Jump Bomber"));

        assertEquals(Refusal.NONE, FighterSquadronRules.checkNewSquadron(fighters, 6));
    }

    @Test
    @DisplayName("Fixed-wing support vehicles may not join a squadron")
    void fixedWingSupportRefused() {
        List<Entity> fighters = List.of(addFighter(new ConvFighter(), "Boeing Jump Bomber"),
              addFighter(new FixedWingSupport(), "Cargo Plane"));

        assertEquals(Refusal.NOT_A_FIGHTER, FighterSquadronRules.checkNewSquadron(fighters, 6));
    }

    @Test
    @DisplayName("A new squadron may not be formed from another squadron")
    void squadronInNewSquadronRefused() {
        FighterSquadron squadron = createSquadron(2);

        assertEquals(Refusal.NOT_A_FIGHTER, FighterSquadronRules.checkNewSquadron(List.of(squadron), 6));
    }

    @Test
    @DisplayName("A full squadron may not join a lone fighter; a squadron of five may")
    void joinSizeLimit() {
        Entity loneFighter = aerospaceFighters(1).getFirst();

        assertEquals(Refusal.TOO_MANY, FighterSquadronRules.checkJoin(loneFighter, createSquadron(6), 6));
        assertEquals(Refusal.NONE, FighterSquadronRules.checkJoin(loneFighter, createSquadron(5), 6));
    }

    @Test
    @DisplayName("Two squadrons may merge only if their fighters fit in one")
    void squadronMergeSizeLimit() {
        assertEquals(Refusal.NONE, FighterSquadronRules.checkJoin(createSquadron(3), createSquadron(3), 6));
        assertEquals(Refusal.TOO_MANY, FighterSquadronRules.checkJoin(createSquadron(4), createSquadron(3), 6));
    }

    @Test
    @DisplayName("The squadron's own load check uses the same rules")
    void squadronCanLoadFollowsRules() {
        FighterSquadron squadron = createSquadron(6);
        Entity seventh = aerospaceFighters(1).getFirst();
        FighterSquadron aerospaceSquadron = createSquadron(2);
        Entity conventional = addFighter(new ConvFighter(), "Boeing Jump Bomber");

        assertFalse(squadron.canLoad(seventh, false));
        assertFalse(aerospaceSquadron.canLoad(conventional, false));
        assertTrue(aerospaceSquadron.canLoad(seventh, false));
    }

    @Test
    @DisplayName("Fighters without a same-type partner are listed for the warning")
    void unpairedTypesListed() {
        List<Entity> fighters = new ArrayList<>();
        fighters.add(addFighter(new AeroSpaceFighter(), "Shade"));
        fighters.add(addFighter(new AeroSpaceFighter(), "Shade"));
        fighters.add(addFighter(new AeroSpaceFighter(), "Rusalka"));

        assertEquals(List.of("Rusalka"), FighterSquadronRules.unpairedTypes(fighters));
        assertTrue(FighterSquadronRules.unpairedTypes(fighters.subList(0, 2)).isEmpty());
    }

    private List<Entity> aerospaceFighters(int count) {
        List<Entity> fighters = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            fighters.add(addFighter(new AeroSpaceFighter(), "Shade"));
        }
        return fighters;
    }

    private Entity addFighter(Entity fighter, String chassis) {
        fighter.setChassis(chassis);
        fighter.setOwner(player);
        game.addEntity(fighter);
        return fighter;
    }

    private FighterSquadron createSquadron(int fighterCount) {
        FighterSquadron squadron = new FighterSquadron("Test");
        squadron.setOwner(player);
        game.addEntity(squadron);
        for (Entity fighter : aerospaceFighters(fighterCount)) {
            squadron.load(fighter, false);
        }
        return squadron;
    }
}
