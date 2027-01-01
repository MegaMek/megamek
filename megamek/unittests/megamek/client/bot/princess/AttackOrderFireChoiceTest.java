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

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.common.units.Targetable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Which enemy a bot unit fires at when the player has ordered it to attack one: the ordered enemy whenever it can be
 * hit at all, even when another is the easier shot; a unit without an order still picks the best shot.
 */
class AttackOrderFireChoiceTest {

    private Princess bot;
    private UnitOrdersFollower orders;
    private FireControl fireControl;
    private Entity shooter;
    private Entity easyTarget;
    private Entity hardTarget;
    private FiringPlan easyPlan;
    private FiringPlan hardPlan;
    private Game game;

    @BeforeEach
    void setUp() {
        bot = mock(Princess.class);
        orders = mock(UnitOrdersFollower.class);
        BehaviorSettings behavior = mock(BehaviorSettings.class);
        when(behavior.getIgnoredUnitTargets()).thenReturn(Set.of());
        when(bot.getBehaviorSettings()).thenReturn(behavior);
        when(bot.getPriorityUnitTargets()).thenReturn(Set.of());
        when(bot.getFireControlState()).thenReturn(new FireControlState());
        when(bot.followsUnitOrders()).thenReturn(true);
        when(bot.getUnitOrdersFollower()).thenReturn(orders);
        game = mock(Game.class);
        shooter = mock(Entity.class);
        when(shooter.getDisplayName()).thenReturn("Hunchback");
        easyTarget = enemy(21, "Commando");
        hardTarget = enemy(22, "Phoenix Hawk");
        easyPlan = plan(easyTarget, 32.7, 12.5);
        hardPlan = plan(hardTarget, 14.9, 2.1);
        fireControl = spy(new FireControl(bot));
        doReturn(List.of(easyTarget, hardTarget)).when(fireControl).getTargetableEnemyEntities(any(), any(), any());
        doReturn(1.0).when(fireControl).calcThreatMultiplier(any());
        doReturn(0.0).when(fireControl).calcOverkillFraction(any(), anyDouble());
        doReturn(easyPlan).when(fireControl).determineBestFiringPlan(org.mockito.ArgumentMatchers.argThat(
              parameters -> (parameters != null) && (parameters.getTarget() == easyTarget)));
        doReturn(hardPlan).when(fireControl).determineBestFiringPlan(org.mockito.ArgumentMatchers.argThat(
              parameters -> (parameters != null) && (parameters.getTarget() == hardTarget)));
    }

    private static Entity enemy(int id, String name) {
        Entity enemy = mock(Entity.class);
        when(enemy.getId()).thenReturn(id);
        when(enemy.getDisplayName()).thenReturn(name);
        return enemy;
    }

    private static FiringPlan plan(Targetable target, double utility, double expectedDamage) {
        FiringPlan plan = mock(FiringPlan.class);
        when(plan.getTarget()).thenReturn(target);
        when(plan.getUtility()).thenReturn(utility);
        when(plan.getExpectedDamage()).thenReturn(expectedDamage);
        return plan;
    }

    private FiringPlan choose() {
        return fireControl.getBestFiringPlan(shooter, mock(IHonorUtil.class), game, new HashMap<>());
    }

    @Test
    void aUnitWithoutAnOrderTakesTheBestShot() {
        when(orders.orderedTargetId(shooter)).thenReturn(Optional.empty());

        assertSame(easyPlan, choose());
    }

    @Test
    void anOrderedUnitShootsItsTargetEvenWhenAnotherIsEasier() {
        when(orders.orderedTargetId(shooter)).thenReturn(Optional.of(22));

        assertSame(hardPlan, choose());
    }

    @Test
    void anOrderedTargetThatCannotBeHitLeavesTheUnitFreeToShootAnother() {
        when(orders.orderedTargetId(shooter)).thenReturn(Optional.of(22));
        when(hardPlan.getExpectedDamage()).thenReturn(0.0);

        assertSame(easyPlan, choose());
    }
}
