/*
 * Copyright (C) 2025-2026 The MegaMek Team. All Rights Reserved.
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.Player;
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
 * Tests for {@link Entity#isCapitalFighter()}. With the StratOps Capital Fighters option on, a fighter squadron and
 * the fighters in it are capital fighters; a fighter on its own stays a standard fighter. That used to depend on the
 * "Single Fighters not Capital" option (see GitHub issue #7935), which was removed when its behavior became the rule.
 */
class CapitalFighterOptionsTest {

    private Game game;
    private Player player;
    private AeroSpaceFighter fighter;

    @BeforeAll
    static void beforeAll() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setOptions(new GameOptions());
        player = new Player(1, "Test");
        game.addPlayer(1, player);
        fighter = addFighter();
    }

    private AeroSpaceFighter addFighter() {
        AeroSpaceFighter newFighter = new AeroSpaceFighter();
        newFighter.setId(game.getNextEntityId());
        newFighter.setOwner(player);
        game.addEntity(newFighter);
        return newFighter;
    }

    private FighterSquadron addSquadronOf(Entity... members) {
        FighterSquadron squadron = new FighterSquadron("Alpha");
        squadron.setId(game.getNextEntityId());
        squadron.setOwner(player);
        game.addEntity(squadron);
        for (Entity member : members) {
            squadron.load(member, false);
        }
        return squadron;
    }

    private void setCapitalFighterOption(boolean enabled) {
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER).setValue(enabled);
    }

    @Test
    @DisplayName("A fighter on its own is not capital, even with Capital Fighters on")
    void loneFighterIsNotCapital() {
        setCapitalFighterOption(true);

        assertFalse(fighter.isCapitalFighter());
    }

    @Test
    @DisplayName("A fighter in a squadron is capital with Capital Fighters on")
    void fighterInASquadronIsCapital() {
        setCapitalFighterOption(true);
        AeroSpaceFighter wingman = addFighter();
        FighterSquadron squadron = addSquadronOf(fighter, wingman);

        assertTrue(fighter.isCapitalFighter());
        assertTrue(wingman.isCapitalFighter());
        assertTrue(squadron.isCapitalFighter());
    }

    @Test
    @DisplayName("A squadron of one makes its single fighter capital")
    void squadronOfOneIsCapital() {
        setCapitalFighterOption(true);
        addSquadronOf(fighter);

        assertTrue(fighter.isCapitalFighter());
    }

    @Test
    @DisplayName("Nothing is capital with Capital Fighters off")
    void notCapitalWhenOptionOff() {
        setCapitalFighterOption(false);

        assertFalse(fighter.isCapitalFighter());
    }

    @Test
    @DisplayName("A lone fighter passes the lobby's loader filter, so it can carry units (#7935)")
    void loneFighterPassesTheLobbyLoaderFilter() {
        setCapitalFighterOption(true);

        // The lobby filter is: .filter(e -> !e.isCapitalFighter())
        assertFalse(fighter.isCapitalFighter());
    }

    @Test
    @DisplayName("In play, a lone fighter can take on another lone fighter to form a squadron")
    void loneFightersCanJoinInPlay() {
        setCapitalFighterOption(true);
        AeroSpaceFighter wingman = addFighter();
        game.setPhase(GamePhase.MOVEMENT);

        assertTrue(FighterSquadron.canFlyInSquadron(fighter));
        assertTrue(fighter.canLoad(wingman));
    }

    @Test
    @DisplayName("A lone fighter damaged in play keeps that damage as capital armor when it joins a squadron")
    void damagedLoneFighterJoinsWithItsDamage() {
        setCapitalFighterOption(true);
        int[] facings = { Aero.LOC_NOSE, Aero.LOC_LEFT_WING, Aero.LOC_RIGHT_WING, Aero.LOC_AFT };
        for (int facing : facings) {
            fighter.initializeArmor(29, facing);
        }
        // As the unit loader sets them: 116 armor is capital armor 12, Fatal Threshold 3
        fighter.autoSetCapArmor();
        fighter.autoSetFatalThresh();
        game.setPhase(GamePhase.MOVEMENT);
        // Damage taken alone is standard scale: 58 armor left, and the capital armor still reads 12
        int[] halfArmor = { 15, 14, 14, 15 };
        for (int index = 0; index < facings.length; index++) {
            fighter.setArmor(halfArmor[index], facings[index]);
        }

        addSquadronOf(fighter);

        assertEquals(6, fighter.getCapArmor(), "58 armor is capital armor 6");
        assertEquals(12, fighter.getCap0Armor(), "the full value is unchanged");
        assertEquals(2, fighter.getFatalThresh());
    }

    @Test
    @DisplayName("In play, a squadron can take on a lone fighter")
    void squadronCanTakeALoneFighterInPlay() {
        setCapitalFighterOption(true);
        FighterSquadron squadron = addSquadronOf(addFighter());
        game.setPhase(GamePhase.MOVEMENT);

        assertTrue(squadron.canLoad(fighter));
    }

    @Test
    @DisplayName("A squadron may itself join or be joined, although it is not a fighter")
    void squadronMayFlyInASquadron() {
        setCapitalFighterOption(true);
        FighterSquadron squadron = addSquadronOf(addFighter());

        assertFalse(squadron.isFighter(), "the check must not rely on isFighter() for a squadron");
        assertTrue(FighterSquadron.canFlyInSquadron(squadron));
    }

    @Test
    @DisplayName("A unit that is not a fighter or a squadron may not join one")
    void otherUnitsMayNotFlyInASquadron() {
        setCapitalFighterOption(true);
        Dropship dropShip = new Dropship();
        dropShip.setId(game.getNextEntityId());
        dropShip.setOwner(player);
        game.addEntity(dropShip);

        assertFalse(FighterSquadron.canFlyInSquadron(dropShip));
    }

    @Test
    @DisplayName("A lone fighter cannot take on another in the lobby or during deployment")
    void loneFightersCannotJoinBeforePlay() {
        setCapitalFighterOption(true);
        AeroSpaceFighter wingman = addFighter();

        game.setPhase(GamePhase.LOUNGE);
        assertFalse(fighter.canLoad(wingman));
        game.setPhase(GamePhase.DEPLOYMENT);
        assertFalse(fighter.canLoad(wingman));
    }

    @Test
    @DisplayName("With Capital Fighters off, fighters cannot join at all")
    void fightersCannotJoinWithTheOptionOff() {
        setCapitalFighterOption(false);
        AeroSpaceFighter wingman = addFighter();
        game.setPhase(GamePhase.MOVEMENT);

        assertFalse(FighterSquadron.canFlyInSquadron(fighter));
        assertFalse(fighter.canLoad(wingman));
    }

    @Test
    @DisplayName("A fighter that is not in a game yet can be asked without an error")
    void fighterOutsideAGameCannotJoinAndDoesNotFail() {
        AeroSpaceFighter outsideAnyGame = new AeroSpaceFighter();

        assertFalse(outsideAnyGame.canLoad(fighter));
    }

    @Test
    @SuppressWarnings("removal")
    @DisplayName("The removed option is no longer in the options list")
    void removedOptionIsNotRegistered() {
        assertNull(game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_SINGLE_NO_CAP));
    }
}
