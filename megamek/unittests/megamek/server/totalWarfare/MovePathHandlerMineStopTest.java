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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import megamek.common.GameBoardTestCase;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.enums.MoveStepType;
import megamek.common.equipment.Minefield;
import megamek.common.moves.MovePath;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.Mek;
import megamek.utils.ServerFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A mine that goes off part way through a move stops the unit in the mined hex, so it can plot the rest of its move
 * again with the MP it has left. Through {@link MovePathHandler#processMovement()}.
 */
class MovePathHandlerMineStopTest extends GameBoardTestCase {

    private static final Coords MINED_HEX = new Coords(0, 1);

    static {
        // A straight column of clear hexes; the mover starts at (0,0) facing south and walks down it
        initializeBoard("MINE_STOP_COLUMN", """
              size 1 4
              hex 0101 0 "" ""
              hex 0102 0 "" ""
              hex 0103 0 "" ""
              hex 0104 0 "" ""
              end""");
    }

    @Test
    @DisplayName("A mine that goes off part way through a move stops the mover in the mined hex")
    void mineGoingOffMidMoveStopsTheMover() throws Exception {
        setBoard("MINE_STOP_COLUMN");
        Player moverPlayer = new Player(0, "Mover");
        moverPlayer.setTeam(1);
        getGame().addPlayer(0, moverPlayer);
        Player mineOwner = new Player(1, "Mine Owner");
        mineOwner.setTeam(2);
        getGame().addPlayer(1, mineOwner);
        getGame().addMinefield(Minefield.createMinefield(MINED_HEX, mineOwner.getId(), Minefield.TYPE_CONVENTIONAL,
              20));

        Mek mover = newMek(moverPlayer);
        MovePath movePath = getMovePathFor(mover, EntityMovementMode.BIPED, MoveStepType.FORWARDS,
              MoveStepType.FORWARDS, MoveStepType.FORWARDS);

        TWGameManager gameManager = spy(new TWGameManager());
        gameManager.setGame(getGame());
        // ServerFactory wires the Server singleton that entityUpdate -> send() needs
        ServerFactory.createServer(gameManager);
        // The mine always goes off; its damage is not what this test is about
        doReturn(true).when(gameManager).enterMinefield(any(), any(), anyInt(), anyBoolean(), any());

        new MovePathHandler(gameManager, mover, movePath, null).processMovement();

        assertEquals(MINED_HEX, mover.getPosition(), "The mover stops where the mine went off");
        assertEquals(1, mover.mpUsed, "Only the MP spent reaching the mined hex is used");
    }

    private Mek newMek(Player owner) {
        BipedMek mek = new BipedMek();
        mek.setChassis("Test");
        mek.setModel("Mover");
        mek.setOwner(owner);
        mek.setDeployed(true);
        mek.setCrew(new Crew(CrewType.SINGLE));
        mek.autoSetInternal();
        for (int location = 0; location < mek.locations(); location++) {
            mek.initializeArmor(10, location);
            if (mek.hasRearArmor(location)) {
                mek.initializeRearArmor(5, location);
            }
        }
        return mek;
    }
}
