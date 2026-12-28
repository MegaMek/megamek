/*
 * Copyright (C) 2018-2025 The MegaMek Team. All Rights Reserved.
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

package megamek.client.bot.princess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;

import megamek.common.board.Coords;
import megamek.common.moves.Key;
import megamek.common.moves.MovePath;
import megamek.common.rolls.TargetRoll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PathRankerStateTest {
	private PathRankerState pathRankerState;
	MovePath fakePath;

	@BeforeEach
    void beforeEach() {
		// these values don't matter, we just need something in there
		Coords fake = new Coords(0, 0);
		Coords fake2 = new Coords(0, 1);
		Key fakeKey = new Key(fake2, 0, 1);
		List<TargetRoll> fakeList = new ArrayList<>();
		fakePath = mock(MovePath.class);

		pathRankerState = new PathRankerState();
		pathRankerState.getIncomingFriendlyArtilleryDamage().put(fake, 1.1);
		pathRankerState.getPathSuccessProbabilities().put(fakeKey, 2.2);
		pathRankerState.putPSRList(fakePath, fakeList);
	}

	@Test
	void testSmallClear() {
		pathRankerState.clearPerRankPathsData();
		assertEquals(pathRankerState.getIncomingFriendlyArtilleryDamage().size(), 1);
		assertEquals(pathRankerState.getPathSuccessProbabilities().size(), 0);
		assertEquals(pathRankerState.getPSRList(fakePath), null);
	}

	@Test
	void testFullClear() {
		pathRankerState.clearState();
		assertEquals(pathRankerState.getIncomingFriendlyArtilleryDamage().size(), 0);
		assertEquals(pathRankerState.getPathSuccessProbabilities().size(), 0);
		assertEquals(pathRankerState.getPSRList(fakePath), null);
	}
}
