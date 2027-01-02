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


package megamek.common.autoResolve.acar.phase;

import static megamek.common.autoResolve.acar.AcarTestSupport.managerOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import megamek.ai.utility.Memory;
import megamek.common.Player;
import megamek.common.alphaStrike.ASRange;
import megamek.common.autoResolve.acar.SimulationContext;
import megamek.common.autoResolve.acar.SimulationManager;
import megamek.common.autoResolve.acar.role.Role;
import megamek.common.autoResolve.component.Formation;
import megamek.common.autoResolve.component.FormationTurn;
import megamek.common.board.BoardLocation;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.units.Entity;
import megamek.common.units.UnitRole;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Where a formation moves: one whose role drops to cover when damaged does so the round after it is hit, from the
 * formation's own place on the board; otherwise it closes to its preferred range.
 */
class MovementPhaseTest {

    private static final int ROUND = 3;
    private static final int START = 10;
    private static final int MOVE = 6;

    /**
     * A formation of several units (so with no single entity) at hex 10, with 6 MP, moves in round 3 against an enemy
     * at hex 30.
     *
     * @param damagedAtRound the round in which it was last damaged, or -1 if never
     *
     * @return the hex it ends in
     */
    private static int hexAfterMoving(int damagedAtRound) {
        Player mover = new Player(1, "Mover");
        mover.setTeam(1);
        Player enemy = new Player(2, "Enemy");
        enemy.setTeam(2);

        Role role = mock(Role.class);
        when(role.dropToCoverIfDamaged()).thenReturn(true);
        when(role.moveThroughCover(any())).thenReturn(true);
        when(role.preferredRange()).thenReturn(ASRange.SHORT);

        Memory memory = new Memory();
        if (damagedAtRound >= 0) {
            memory.put("wasDamagedAtRound", damagedAtRound);
            memory.put("lastAttackerId", 2);
        }
        Formation formation = mock(Formation.class);
        when(formation.getId()).thenReturn(1);
        when(formation.getOwnerId()).thenReturn(1);
        when(formation.isEligibleForPhase(GamePhase.MOVEMENT)).thenReturn(true);
        when(formation.getCurrentMovement()).thenReturn(MOVE);
        when(formation.getRole()).thenReturn(role);
        when(formation.getMemory()).thenReturn(memory);
        when(formation.getTargetFormationId()).thenReturn(Entity.NONE);
        when(formation.getPosition()).thenReturn(BoardLocation.of(new Coords(START, 0), 0));
        when(formation.getEntity()).thenReturn(null);

        Role enemyRole = mock(Role.class);
        when(enemyRole.getRole()).thenReturn(UnitRole.BRAWLER);
        Formation target = mock(Formation.class);
        when(target.getId()).thenReturn(2);
        when(target.getOwnerId()).thenReturn(2);
        when(target.getRole()).thenReturn(enemyRole);
        when(target.getPosition()).thenReturn(BoardLocation.of(new Coords(30, 0), 0));

        SimulationContext game = mock(SimulationContext.class);
        when(game.getPhase()).thenReturn(GamePhase.MOVEMENT);
        when(game.getCurrentRound()).thenReturn(ROUND);
        when(game.hasMoreTurns()).thenReturn(true, false);
        when(game.changeToNextTurn()).thenReturn(Optional.of(new FormationTurn(1)));
        when(game.getPlayer(1)).thenReturn(mover);
        when(game.getPlayer(2)).thenReturn(enemy);
        when(game.getActiveFormations(mover)).thenReturn(List.of(formation));
        when(game.getActiveDeployedFormations()).thenReturn(List.of(formation, target));
        when(game.getFormation(1)).thenReturn(Optional.of(formation));
        when(game.getFormation(2)).thenReturn(Optional.of(target));
        when(game.clamp(any())).then(returnsFirstArg());
        SimulationManager manager = managerOf(game);

        new MovementPhase(manager).execute();

        ArgumentCaptor<BoardLocation> destination = ArgumentCaptor.forClass(BoardLocation.class);
        verify(manager).setFormationAt(eq(formation), destination.capture());
        return destination.getValue().coords().getX();
    }

    @Test
    void aFormationDamagedLastRoundDropsToCoverFromItsOwnPlaceOnTheBoard() {
        int hex = hexAfterMoving(ROUND - 1);

        // two thirds of its movement, to either side
        assertTrue(Set.of(START - 4, START + 4).contains(hex), "moved to hex " + hex);
    }

    @Test
    void aFormationDamagedLongAgoClosesToItsPreferredRange() {
        assertEquals(START + MOVE, hexAfterMoving(ROUND - 2));
    }

    @Test
    void aFormationNeverDamagedClosesToItsPreferredRange() {
        assertEquals(START + MOVE, hexAfterMoving(-1));
    }
}
