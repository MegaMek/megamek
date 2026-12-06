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

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import megamek.common.equipment.AmmoType;
import megamek.common.equipment.WeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import megamek.common.units.Targetable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Under Forced Withdrawal, Princess must not fire on an unarmed (civilian) unit until its owner breaks the honor rules
 * (issue #9958). The civilian rule used to be only a score penalty, so with nothing but civilians in reach she shot the
 * one she disliked least.
 */
class CivilianTargetHonorTest {
    private static final int ENEMY_PLAYER_ID = 1;
    private static final double CIVILIAN_PLAN_SCORE = -245.0;
    private static final double ARMED_PLAN_SCORE = 5.0;

    private Princess owner;
    private BehaviorSettings behaviorSettings;
    private HonorUtil honorUtil;
    private Set<Integer> priorityTargets;
    private Game game;
    private Entity shooter;
    private Mek civilian;
    private Mek armedEnemy;

    @BeforeEach
    void setUp() {
        game = mock(Game.class);
        honorUtil = new HonorUtil();
        priorityTargets = new HashSet<>();

        behaviorSettings = mock(BehaviorSettings.class);
        when(behaviorSettings.isForcedWithdrawal()).thenReturn(true);
        when(behaviorSettings.getIgnoredUnitTargets()).thenReturn(new HashSet<>());

        owner = mock(Princess.class);
        when(owner.getGame()).thenReturn(game);
        when(owner.getBehaviorSettings()).thenReturn(behaviorSettings);
        when(owner.getForcedWithdrawal()).thenReturn(true);
        when(owner.getHonorUtil()).thenReturn(honorUtil);
        when(owner.getPriorityUnitTargets()).thenReturn(priorityTargets);

        shooter = mock(Entity.class);
        when(shooter.getDisplayName()).thenReturn("Marauder MAD-3R");

        civilian = enemyMek(2, "Charger CGR-1A1 (unarmed)", false);
        armedEnemy = enemyMek(3, "Wolverine WVR-6R", true);
    }

    private static Mek enemyMek(int id, String name, boolean isMilitary) {
        Mek mek = mock(Mek.class);
        when(mek.getId()).thenReturn(id);
        when(mek.getOwnerId()).thenReturn(ENEMY_PLAYER_ID);
        when(mek.getDisplayName()).thenReturn(name);
        when(mek.isMilitary()).thenReturn(isMilitary);
        return mek;
    }

    /**
     * A single-target planner that sees the given enemies and, for each, offers a plan scored as the real one would
     * be: deeply negative against a civilian, slightly positive against an armed unit. Only the target filtering under
     * test runs for real.
     */
    private FireControl singleTargetFireControl(Targetable... enemies) {
        FireControl fireControl = spy(new FireControl(owner));
        doReturn(List.of(enemies)).when(fireControl).getTargetableEnemyEntities(any(), any(), any());
        doAnswer(invocation -> {
            Targetable target = ((FiringPlanCalculationParameters) invocation.getArgument(0)).getTarget();
            FiringPlan plan = new FiringPlan(target);
            plan.setUtility((target == civilian) ? CIVILIAN_PLAN_SCORE : ARMED_PLAN_SCORE);
            return plan;
        }).when(fireControl).determineBestFiringPlan(any());
        doReturn(1.0).when(fireControl).calcThreatMultiplier(any());
        doReturn(0.0).when(fireControl).calcOverkillFraction(any(), anyDouble());
        return fireControl;
    }

    private FiringPlan bestPlan(FireControl fireControl) {
        return fireControl.getBestFiringPlan(shooter, honorUtil, game, new HashMap<>());
    }

    @Test
    void civilianAloneIsNotFiredOn() {
        FiringPlan plan = bestPlan(singleTargetFireControl(civilian));

        assertNull(plan, "With only a civilian in reach and no dishonor, Princess must hold her fire");
    }

    @Test
    void armedEnemyIsFiredOnBesideACivilian() {
        FiringPlan plan = bestPlan(singleTargetFireControl(civilian, armedEnemy));

        assertSame(armedEnemy, plan.getTarget());
    }

    @Test
    void civilianOfDishonoredPlayerIsFiredOn() {
        honorUtil.setEnemyDishonored(ENEMY_PLAYER_ID);

        FiringPlan plan = bestPlan(singleTargetFireControl(civilian));

        assertSame(civilian, plan.getTarget(), "A player who broke the honor rules loses the protection");
    }

    @Test
    void civilianPriorityTargetIsFiredOn() {
        priorityTargets.add(civilian.getId());

        FiringPlan plan = bestPlan(singleTargetFireControl(civilian));

        assertSame(civilian, plan.getTarget(), "A unit on the priority list is fair game");
    }

    @Test
    void civilianIsFiredOnWithoutForcedWithdrawal() {
        when(behaviorSettings.isForcedWithdrawal()).thenReturn(false);
        when(owner.getForcedWithdrawal()).thenReturn(false);

        FiringPlan plan = bestPlan(singleTargetFireControl(civilian));

        assertSame(civilian, plan.getTarget(), "A bot that ignores Forced Withdrawal has no honor rules to keep");
    }

    @Test
    void spottingCivilianIsFiredOn() {
        when(civilian.isSpotting()).thenReturn(true);

        FiringPlan plan = bestPlan(singleTargetFireControl(civilian));

        assertSame(civilian, plan.getTarget(), "A unit that spots for its side can be shot at");
    }

    /**
     * Multi-trac units and gun emplacements plan each weapon on its own, through a separate target loop.
     */
    private MultiTargetFireControl multiTargetFireControl(WeaponMounted weapon, Targetable... enemies) {
        MultiTargetFireControl fireControl = spy(new MultiTargetFireControl(owner));
        doReturn(List.of(enemies)).when(fireControl).getTargetableEnemyEntities(any(), any(), any());
        for (Targetable enemy : enemies) {
            WeaponFireInfo shot = mock(WeaponFireInfo.class);
            when(shot.getExpectedDamage()).thenReturn(5.0);
            doReturn(shot).when(fireControl).buildWeaponFireInfo(shooter, enemy, weapon, null, game, false);
        }
        return fireControl;
    }

    private static WeaponMounted energyWeapon() {
        WeaponType laserType = mock(WeaponType.class);
        when(laserType.getAmmoType()).thenReturn(AmmoType.AmmoTypeEnum.NA);
        WeaponMounted laser = mock(WeaponMounted.class);
        when(laser.getType()).thenReturn(laserType);
        return laser;
    }

    @Test
    void multiTargetPlannerSkipsACivilian() {
        WeaponMounted laser = energyWeapon();
        MultiTargetFireControl fireControl = multiTargetFireControl(laser, civilian);

        assertNull(fireControl.getBestShot(shooter, laser), "No weapon may be aimed at a protected civilian");
    }

    @Test
    void multiTargetPlannerFiresOnACivilianPriorityTarget() {
        priorityTargets.add(civilian.getId());
        WeaponMounted laser = energyWeapon();
        MultiTargetFireControl fireControl = multiTargetFireControl(laser, civilian);

        assertNotNull(fireControl.getBestShot(shooter, laser), "A unit on the priority list is fair game");
    }
}
