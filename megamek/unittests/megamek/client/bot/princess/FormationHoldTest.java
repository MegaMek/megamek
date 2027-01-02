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
package megamek.client.bot.princess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import megamek.client.bot.princess.UnitBehavior.BehaviorType;
import megamek.common.board.Coords;
import megamek.common.orders.ContactRule;
import megamek.common.orders.FormationOrder;
import megamek.common.orders.FormationPace;
import megamek.common.orders.FormationShape;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * At the end of its route with an enemy in range, a unit in a formation the player keeps holds its place and fires
 * from it, as in Homeworld, where a unit on its own breaks off to engage.
 */
class FormationHoldTest {

    private static final Coords END = Coords.parseHexNumber("1010");

    private Princess bot;
    private UnitOrdersFollower orders;
    private FormationRoster roster;
    private Entity unit;
    private final UnitOrdersBehavior behavior = new UnitOrdersBehavior();

    @BeforeEach
    void setUp() {
        bot = mock(Princess.class);
        orders = mock(UnitOrdersFollower.class);
        roster = mock(FormationRoster.class);
        BehaviorSettings settings = mock(BehaviorSettings.class);
        ForcedWithdrawalTracker withdrawal = mock(ForcedWithdrawalTracker.class);
        when(bot.getBehaviorSettings()).thenReturn(settings);
        when(bot.getForcedWithdrawalTracker()).thenReturn(withdrawal);
        when(bot.getUnitOrdersFollower()).thenReturn(orders);
        when(orders.getOrderedEdge(any())).thenReturn(Optional.empty());
        when(orders.attackGoal(any())).thenReturn(Optional.empty());
        when(orders.getEscortPlace(any())).thenReturn(Optional.empty());
        when(orders.canReach(any(), any())).thenReturn(true);
        when(orders.isAtRouteEnd(any())).thenReturn(true);
        when(orders.isEnemyInRange(any())).thenReturn(true);
        when(orders.roster()).thenReturn(roster);
        unit = mock(Entity.class);
        when(unit.getId()).thenReturn(1);
        when(unit.getDisplayName()).thenReturn("Wolverine");
        megamek.common.game.Game game = mock(megamek.common.game.Game.class);
        when(game.getCurrentRound()).thenReturn(3);
        when(unit.getGame()).thenReturn(game);
        when(unit.getUnitOrders()).thenReturn(UnitOrders.NONE.withRoute(List.of(END), List.of()));
    }

    private void inFormation(ContactRule contactRule, int members) {
        FormationOrder formation = new FormationOrder(FormationShape.LINE, 2, 2, 1, FormationPace.WALK, contactRule,
              true);
        when(orders.activeFormation(unit)).thenReturn(Optional.of(formation));
        List<Entity> lance = new java.util.ArrayList<>();
        for (int index = 0; index < members; index++) {
            lance.add(mock(Entity.class));
        }
        when(roster.formationMembers(any(), anyInt())).thenReturn(lance);
    }

    @Test
    void aUnitInFormationKeepsItsPlaceAndFiresFromIt() {
        inFormation(ContactRule.TURN_AND_FIRE, 4);

        assertEquals(BehaviorType.MoveToDestination, behavior.calculateUnitBehavior(unit, bot));
    }

    @Test
    void aFormationSetToBreakAndFightStillEngages() {
        inFormation(ContactRule.BREAK, 4);

        assertEquals(BehaviorType.Engaged, behavior.calculateUnitBehavior(unit, bot));
    }

    @Test
    void aUnitOnItsOwnEngages() {
        when(orders.activeFormation(unit)).thenReturn(Optional.empty());

        assertEquals(BehaviorType.Engaged, behavior.calculateUnitBehavior(unit, bot));
    }

    @Test
    void aUnitLeftAloneInItsFormationEngages() {
        inFormation(ContactRule.TURN_AND_FIRE, 1);

        assertEquals(BehaviorType.Engaged, behavior.calculateUnitBehavior(unit, bot));
    }
}
