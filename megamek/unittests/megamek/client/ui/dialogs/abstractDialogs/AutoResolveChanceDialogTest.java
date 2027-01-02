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


package megamek.client.ui.dialogs.abstractDialogs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import megamek.client.ui.dialogs.abstractDialogs.AutoResolveChanceDialog.SimulationScore;
import megamek.common.Player;
import megamek.server.victory.VictoryResult;
import org.junit.jupiter.api.Test;

/**
 * How the simulated battles are tallied into the chance to win: a draw is a draw, not a loss.
 */
class AutoResolveChanceDialogTest {

    private static final int OUR_TEAM = 1;
    private static final int THEIR_TEAM = 2;

    @Test
    void winsLossesAndDrawsAreCountedApart() {
        SimulationScore score = new SimulationScore(OUR_TEAM);

        score.addResult(new VictoryResult(true, 10, OUR_TEAM));
        score.addResult(new VictoryResult(true, 20, THEIR_TEAM));
        score.addResult(new VictoryResult(true, 20, THEIR_TEAM));
        score.addResult(VictoryResult.drawResult());
        score.addResult(VictoryResult.drawResult());
        score.addResult(VictoryResult.drawResult());

        assertEquals(1, score.getVictories());
        assertEquals(2, score.getLosses());
        assertEquals(3, score.getDraws(), "a battle nobody won is a draw");
        assertEquals(6, score.getRuns());
    }

    @Test
    void aBattleWonByAPlayerWithoutATeamIsALossNotADraw() {
        SimulationScore score = new SimulationScore(OUR_TEAM);

        score.addResult(new VictoryResult(true, 20, Player.TEAM_NONE));

        assertEquals(1, score.getLosses());
        assertEquals(0, score.getDraws());
    }
}
