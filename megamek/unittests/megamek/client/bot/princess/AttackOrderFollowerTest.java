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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import megamek.client.bot.AIType;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.orders.UnitOrderAction;
import megamek.common.orders.UnitOrders;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Tests how a bot unit carries out a player's attack order: where it heads, how it treats the target while it can see
 * it, when it is lost and when it is destroyed, and that it prefers to shoot the target while leaving every other unit
 * to choose freely.
 */
class AttackOrderFollowerTest {

    private Game game;
    private Princess bot;
    private UnitOrdersFollower orders;
    private AttackOrderFollower attacks;
    private Player botPlayer;
    private BipedMek unit;
    private BipedMek target;
    private BipedMek freeUnit;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setBoard(0, new Board(30, 30));
        botPlayer = new Player(1, "Blue");
        botPlayer.setBot(true);
        botPlayer.setTeam(1);
        Player enemy = new Player(2, "Red");
        enemy.setTeam(2);
        game.addPlayer(1, botPlayer);
        game.addPlayer(2, enemy);
        game.recordBotType("Blue", AIType.CASPAR);
        unit = mek(1, botPlayer, "0505");
        freeUnit = mek(2, botPlayer, "0506");
        target = mek(9, enemy, "0520");
        bot = Mockito.mock(Princess.class);
        Mockito.when(bot.getGame()).thenReturn(game);
        Mockito.when(bot.getLocalPlayer()).thenReturn(botPlayer);
        Mockito.when(bot.getEntitiesOwned()).thenReturn(List.of(unit, freeUnit));
        orders = Mockito.mock(UnitOrdersFollower.class);
        Mockito.when(orders.currentRound()).thenReturn(3);
        // the follower's change applies the order to the unit, as the real one does before telling the server
        Mockito.doAnswer(invocation -> {
            Entity entity = invocation.getArgument(0);
            UnitOrderAction action = invocation.getArgument(1);
            List<Coords> hexes = (invocation.getArguments().length > 2) ? invocation.getArgument(2) : List.of();
            entity.setUnitOrders(action.apply(entity.getUnitOrders(), hexes, megamek.common.OffBoardDirection.NONE,
                  UnitOrders.FACING_AUTO, UnitOrders.FACING_AUTO, null, 3));
            return null;
        }).when(orders).change(Mockito.any(), Mockito.any(), Mockito.any());
        Mockito.doAnswer(invocation -> {
            Entity entity = invocation.getArgument(0);
            UnitOrderAction action = invocation.getArgument(1);
            entity.setUnitOrders(action.apply(entity.getUnitOrders(), List.of(),
                  megamek.common.OffBoardDirection.NONE, UnitOrders.FACING_AUTO, UnitOrders.FACING_AUTO, null, 3));
            return null;
        }).when(orders).change(Mockito.any(), Mockito.any());
        attacks = new AttackOrderFollower(bot, orders);
        unit.setUnitOrders(UnitOrders.NONE.withAttack(target.getId()));
    }

    private BipedMek mek(int id, Player owner, String hex) {
        BipedMek mek = new BipedMek();
        mek.setId(id);
        mek.setOwner(owner);
        game.addEntity(mek);
        mek.setPosition(Coords.parseHexNumber(hex));
        return mek;
    }

    @Test
    void aUnitClosesToAGoodRangeOfAVisibleTarget() throws Exception {
        // a medium laser: short to 3, medium to 6, long to 9
        unit.addEquipment(EquipmentType.get("ISMediumLaser"), Mek.LOC_RIGHT_ARM);
        int range = AttackOrderFollower.computeGoodRange(unit);
        Optional<Coords> goal = attacks.attackGoal(unit);

        assertEquals(3, range, "a medium laser hits hardest at short range");
        assertTrue(goal.isPresent());
        assertEquals(range, goal.get().distance(target.getPosition()), "the goal is at the good range");
        assertTrue(goal.get().distance(unit.getPosition()) < target.getPosition().distance(unit.getPosition()),
              "on the unit's side of the target");
    }

    @Test
    void aLongRangeUnitHangsBack() throws Exception {
        unit.addEquipment(EquipmentType.get("ISLRM20"), Mek.LOC_LEFT_TORSO);
        assertTrue(AttackOrderFollower.computeGoodRange(unit) >= 7,
              "an LRM-20 stays out of its minimum range: " + AttackOrderFollower.computeGoodRange(unit));
    }

    @Test
    void aUnitAlreadyAtGoodRangeHoldsItsGround() throws Exception {
        unit.addEquipment(EquipmentType.get("ISMediumLaser"), Mek.LOC_RIGHT_ARM);
        unit.setPosition(Coords.parseHexNumber("0517"));

        assertEquals(unit.getPosition(), attacks.attackGoal(unit).orElseThrow());
    }

    @Test
    void whereTheTargetIsSeenIsNotedAndOutOfSightTheUnitGoesThere() {
        attacks.trackTargets();
        Coords seenAt = target.getPosition();
        assertEquals(seenAt, unit.getUnitOrders().getAttackOrder().orElseThrow().getLastSeen().orElseThrow());

        // the target moves away out of sight: under double blind, Blue's side has not seen it since
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        target.setPosition(Coords.parseHexNumber("2525"));
        attacks.trackTargets();

        assertEquals(Optional.of(seenAt), attacks.attackGoal(unit), "the unit goes to where it was last seen");
        assertEquals(seenAt, unit.getUnitOrders().getAttackOrder().orElseThrow().getLastSeen().orElseThrow(),
              "the hidden position is never noted");
    }

    @Test
    void aTargetNotFoundWhereItWasLastSeenEndsTheAttack() {
        attacks.trackTargets();
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        target.setPosition(Coords.parseHexNumber("2525"));
        unit.setPosition(Coords.parseHexNumber("0519"));

        attacks.trackTargets();

        assertTrue(unit.getUnitOrders().getAttackOrder().isEmpty());
    }

    @Test
    void aTargetNeverSeenEndsTheAttack() {
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);

        attacks.trackTargets();

        assertTrue(unit.getUnitOrders().getAttackOrder().isEmpty());
    }

    @Test
    void whenTheTargetIsDestroyedTheNextAttackOrTheRouteTakesOver() {
        BipedMek next = mek(10, target.getOwner(), "0810");
        unit.setUnitOrders(unit.getUnitOrders().withAttackQueued(next.getId()));
        target.setDestroyed(true);

        attacks.trackTargets();

        assertEquals(next.getId(), unit.getUnitOrders().getAttackOrder().orElseThrow().getTargetId());
    }

    @Test
    void firedAtOnTheMoveTheUnitKeepsToItsRouteAndStillPrefersItsTarget() throws Exception {
        unit.addEquipment(EquipmentType.get("ISMediumLaser"), Mek.LOC_RIGHT_ARM);
        List<Coords> route = List.of(Coords.parseHexNumber("0510"), Coords.parseHexNumber("1010"));
        UnitOrders routed = UnitOrders.NONE.withRoute(route);
        unit.setUnitOrders(UnitOrderAction.ATTACK_ON_MOVE.apply(routed, List.of(), List.of(),
              megamek.common.OffBoardDirection.NONE, UnitOrders.FACING_AUTO, UnitOrders.FACING_AUTO, null, 3, null,
              target.getId()));

        assertEquals(route, unit.getUnitOrders().getRoute(), "the route is kept");
        assertTrue(unit.getUnitOrders().getAttackOrder().orElseThrow().isOnTheMove());
        assertTrue(attacks.attackGoal(unit).isEmpty(), "the attack never says where to move: the route does");
        assertFalse(attacks.isAttacking(unit), "nor does it hold the route: its waypoints are still reached");
        assertEquals(AttackOrderFollower.ATTACK_ORDER_UTILITY, attacks.fireBonus(unit, target),
              "its fire still goes to the target first");
    }

    @Test
    void firedAtOnTheMoveATargetOutOfSightIsNotSearchedForAndOnlyItsEndEndsTheOrder() {
        unit.setUnitOrders(UnitOrders.NONE.withRoute(List.of(Coords.parseHexNumber("0510")))
              .withAttackOnTheMove(target.getId()));
        // never seen under double blind: an ordinary attack would end; this one waits for the target to come in sight
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        attacks.trackTargets();
        assertTrue(unit.getUnitOrders().getAttackOrder().isPresent(), "kept while the target is out of sight");
        assertTrue(attacks.attackGoal(unit).isEmpty(), "and never looked for");

        target.setDestroyed(true);
        attacks.trackTargets();
        assertTrue(unit.getUnitOrders().getAttackOrder().isEmpty(), "ended by the target's end");
        assertEquals(List.of(Coords.parseHexNumber("0510")), unit.getUnitOrders().getRoute(), "the route goes on");
    }

    @Test
    void theOrderedUnitPrefersItsTargetAndOtherUnitsChooseFreely() {
        BipedMek otherEnemy = mek(11, target.getOwner(), "0610");

        assertEquals(AttackOrderFollower.ATTACK_ORDER_UTILITY, attacks.fireBonus(unit, target));
        assertEquals(0, attacks.fireBonus(unit, otherEnemy));
        assertEquals(0, attacks.fireBonus(freeUnit, target), "a unit without an attack order is free");
        assertEquals(0, attacks.fireBonus(null, target));
        assertTrue(attacks.attackGoal(freeUnit).isEmpty());
    }

    @Test
    void theHexAtRangeLiesOnTheLineBetweenThem() {
        Coords from = Coords.parseHexNumber("1010");
        Coords to = Coords.parseHexNumber("1020");

        assertEquals(4, AttackOrderFollower.hexAtRange(from, to, 4).distance(from));
        assertEquals(6, AttackOrderFollower.hexAtRange(from, Coords.parseHexNumber("1012"), 6).distance(from),
              "too close: it steps back");
    }

    private static FiringPlan planAt(Entity aimedAt, double expectedDamage) {
        FiringPlan plan = Mockito.mock(FiringPlan.class);
        Mockito.when(plan.getTarget()).thenReturn(aimedAt);
        Mockito.when(plan.isEmpty()).thenReturn(false);
        Mockito.when(plan.getExpectedDamage()).thenReturn(expectedDamage);
        return plan;
    }

    @Test
    void aPoorShotAtTheOrderedTargetIsTakenRatherThanDroppedForSpotting() {
        // an AC/5 needing 11: about 0.4 expected damage, which Princess would drop to spot for indirect fire
        assertTrue(attacks.firesAtOrderedTarget(unit, planAt(target, 0.42)));
    }

    @Test
    void anyOtherShotIsLeftToPrincessToTakeOrDropForSpotting() {
        BipedMek otherEnemy = mek(10, game.getPlayer(2), "0525");

        assertFalse(attacks.firesAtOrderedTarget(unit, planAt(otherEnemy, 0.42)), "not the ordered target");
        assertFalse(attacks.firesAtOrderedTarget(freeUnit, planAt(target, 0.42)), "a unit without an attack order");
        assertFalse(attacks.firesAtOrderedTarget(unit, planAt(target, 0.0)), "a shot that cannot hit");
        assertFalse(attacks.firesAtOrderedTarget(unit, null), "no plan");
    }
}
