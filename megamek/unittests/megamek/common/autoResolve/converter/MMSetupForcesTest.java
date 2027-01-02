/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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


package megamek.common.autoResolve.converter;

import static megamek.testUtilities.MMTestUtilities.getEntityForUnitTesting;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.Player;
import megamek.common.autoResolve.acar.SimulationContext;
import megamek.common.autoResolve.acar.SimulationOptions;
import megamek.common.board.Board;
import megamek.common.copy.EntityRefBreakTest.UncopiableMek;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The auto resolve started from the MegaMek lobby fights with the units as they are - damaged, refitted, with their own
 * crews - and leaves the lobby's own units as they were.
 */
class MMSetupForcesTest {

    @BeforeAll
    static void setupClass() {
        EquipmentType.initializeTypes();
    }

    private static Entity mekOf(Player owner, int id) {
        Entity mek = getEntityForUnitTesting("Enforcer III ENF-6M", false);
        assertNotNull(mek);
        mek.setId(id);
        mek.setOwner(owner);
        mek.setCrew(new Crew(CrewType.SINGLE));
        return mek;
    }

    @Test
    void theBattleIsFoughtByCopiesThatKeepEachUnitsPresentState() {
        Game lobby = new Game();
        Player player = new Player(0, "Player");
        player.setTeam(1);
        lobby.addPlayer(0, player);
        Entity damaged = mekOf(player, 1);
        damaged.setArmor(1, Mek.LOC_CENTER_TORSO);
        damaged.getCrew().setHits(2, 0);
        damaged.setDeployRound(3);
        lobby.addEntity(damaged);

        SimulationContext simulation = new SimulationContext(SimulationOptions.empty(), new MMSetupForces(lobby),
              Board.createEmptyBoard(30, 30), new PlanetaryConditions());

        Entity inBattle = simulation.getEntity(1).orElseThrow();
        assertNotSame(damaged, inBattle, "the lobby's unit is not the one that fights");
        assertEquals(1, inBattle.getArmor(Mek.LOC_CENTER_TORSO), "its damage is kept");
        assertEquals(2, inBattle.getCrew().getHits(0), "its crew's wounds are kept");
        assertEquals(3, inBattle.getDeployRound(), "its deployment round is kept");
        assertEquals(0, inBattle.getOwnerId());
        assertFalse(simulation.getActiveFormations().isEmpty(), "and it became a formation");
        assertTrue(new MMSetupForces(lobby).isTeamPresent(1));
    }

    @Test
    void aUnitThatCannotBeCopiedIsLeftOutAndTheRestStillFight() {
        Game lobby = new Game();
        Player player = new Player(0, "Player");
        lobby.addPlayer(0, player);
        lobby.addEntity(mekOf(player, 1));
        Entity uncopiable = new UncopiableMek();
        uncopiable.setId(2);
        uncopiable.setOwner(player);
        lobby.addEntity(uncopiable);

        SimulationContext simulation = new SimulationContext(SimulationOptions.empty(), new MMSetupForces(lobby),
              Board.createEmptyBoard(30, 30), new PlanetaryConditions());

        assertTrue(simulation.getEntity(1).isPresent());
        assertTrue(simulation.getEntity(2).isEmpty());
    }
}
