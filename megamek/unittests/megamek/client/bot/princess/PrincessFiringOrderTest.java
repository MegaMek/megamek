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

package megamek.client.bot.princess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.util.List;

import megamek.common.battleArmor.BattleArmor;
import megamek.common.game.GameTurn;
import megamek.common.units.Entity;
import megamek.common.units.ProtoMek;
import megamek.common.units.UnitNumberTurn;
import org.junit.jupiter.api.Test;

/**
 * Issue #9811: Princess builds her firing order once and uses it for several turns. Once one ProtoMek of a Point fires,
 * the server gives the next turns to the rest of that Point only. Princess used to send the next unit in her order
 * anyway (a Battle Armor squad), the server refused the attack, and the game stopped.
 */
class PrincessFiringOrderTest {

    private static final int BOT_PLAYER_ID = 2;
    private static final short POINT_UNIT_NUMBER = 3;

    private static Entity battleArmor() {
        BattleArmor squad = mock(BattleArmor.class);
        when(squad.getId()).thenReturn(10);
        when(squad.getOwnerId()).thenReturn(BOT_PLAYER_ID);
        when(squad.isSelectableThisTurn()).thenReturn(true);
        when(squad.getUnitNumber()).thenReturn((short) 1);
        when(squad.getDisplayName()).thenReturn("Fire Falcon B");
        return squad;
    }

    private static Entity protoMekOfThePoint() {
        ProtoMek protoMek = mock(ProtoMek.class);
        when(protoMek.getId()).thenReturn(20);
        when(protoMek.getOwnerId()).thenReturn(BOT_PLAYER_ID);
        when(protoMek.isSelectableThisTurn()).thenReturn(true);
        when(protoMek.getUnitNumber()).thenReturn(POINT_UNIT_NUMBER);
        when(protoMek.getDisplayName()).thenReturn("Centaur");
        return protoMek;
    }

    private static Princess princessOnTurn(GameTurn turn) {
        Princess princess = spy(new Princess("Bot", "localhost", 0));
        doReturn(turn).when(princess).getMyTurn();
        return princess;
    }

    @Test
    void aPointTurnFiresTheNextProtoMekOfThatPoint() {
        Entity squad = battleArmor();
        Entity protoMek = protoMekOfThePoint();
        Princess princess = princessOnTurn(new UnitNumberTurn(BOT_PLAYER_ID, POINT_UNIT_NUMBER));
        FireControlState fireControlState = new FireControlState();
        fireControlState.getOrderedFiringEntities().addAll(List.of(squad, protoMek));

        assertEquals(protoMek, princess.getEntityToFire(fireControlState),
              "only the rest of the Point may fire on this turn");
        assertEquals(List.of(squad), fireControlState.getOrderedFiringEntities(),
              "the squad keeps its place for a later turn");
    }

    @Test
    void anOpenTurnKeepsTheFiringOrder() {
        Entity squad = battleArmor();
        Entity protoMek = protoMekOfThePoint();
        Princess princess = princessOnTurn(new GameTurn(BOT_PLAYER_ID));
        FireControlState fireControlState = new FireControlState();
        fireControlState.getOrderedFiringEntities().addAll(List.of(squad, protoMek));

        assertEquals(squad, princess.getEntityToFire(fireControlState), "any unit may fire, so the order is kept");
        assertEquals(List.of(protoMek), fireControlState.getOrderedFiringEntities());
    }

    @Test
    void aTurnNoQueuedUnitCanTakeFallsBackToTheGame() {
        Entity squad = battleArmor();
        Princess princess = princessOnTurn(new UnitNumberTurn(BOT_PLAYER_ID, POINT_UNIT_NUMBER));
        FireControlState fireControlState = new FireControlState();
        fireControlState.getOrderedFiringEntities().add(squad);

        assertNull(princess.getEntityToFire(fireControlState),
              "the game has no unit for this turn either, so nothing fires");
        assertEquals(List.of(squad), fireControlState.getOrderedFiringEntities(),
              "a unit the turn does not accept is never handed out");
    }
}
