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
package megamek.common.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.equipment.GunEmplacement;
import megamek.common.game.Game;
import megamek.common.rules.core.CoreRulesGame;
import megamek.common.rules.totalwarfare.TWRulesGame;
import megamek.common.units.BipedMek;
import megamek.common.units.BuildingEntity;
import megamek.common.units.Entity;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

/**
 * Issue #9960: with walk-on deployment, gun emplacements in an edge zone skipped the deployment phase to walk on, which
 * a building cannot do, so they never reached the board. Buildings and both kinds of gun emplacement must deploy in
 * their full zone instead.
 */
class WalkOnBuildingDeploymentTest {

    private static RulesGame walkOnRules(boolean isCoreRules) {
        if (isCoreRules) {
            return new CoreRulesGame();
        }
        TWRulesGame totalWarfare = new TWRulesGame();
        totalWarfare.setWalkOnDeployment(true);
        return totalWarfare;
    }

    private static <T extends Entity> T undeployedOnEastEdge(Class<T> unitClass) {
        Game game = Mockito.mock(Game.class);
        Mockito.when(game.getCurrentRound()).thenReturn(1);
        T unit = Mockito.mock(unitClass);
        Mockito.when(unit.getGame()).thenReturn(game);
        Mockito.when(unit.getDeployRound()).thenReturn(0);
        Mockito.when(unit.isDeployed()).thenReturn(false);
        Mockito.when(unit.getStartingPos()).thenReturn(Board.START_E);
        Mockito.when(unit.getOwner()).thenReturn(Mockito.mock(Player.class));
        Mockito.when(unit.isBuildingEntityOrGunEmplacement()).thenCallRealMethod();
        return unit;
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void buildingOnAnEdgeDoesNotWalkOn(boolean isCoreRules) {
        BuildingEntity emplacement = undeployedOnEastEdge(BuildingEntity.class);

        assertFalse(walkOnRules(isCoreRules).canWalkOnThisRound(emplacement),
              "a building cannot walk on, so it must take a deployment-phase turn");
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void olderGunEmplacementOnAnEdgeDoesNotWalkOn(boolean isCoreRules) {
        GunEmplacement emplacement = undeployedOnEastEdge(GunEmplacement.class);

        assertFalse(walkOnRules(isCoreRules).canWalkOnThisRound(emplacement),
              "the older vehicle-based gun emplacement, MekHQ's default, must also take a deployment-phase turn");
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void mekOnTheSameEdgeStillWalksOn(boolean isCoreRules) {
        BipedMek mek = undeployedOnEastEdge(BipedMek.class);

        assertTrue(walkOnRules(isCoreRules).canWalkOnThisRound(mek),
              "a Mek in the same zone must still walk on, or the test above passes for the wrong reason");
    }
}
