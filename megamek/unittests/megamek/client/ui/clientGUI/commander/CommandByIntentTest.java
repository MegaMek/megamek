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
package megamek.client.ui.clientGUI.commander;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.orders.ContactRule;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Command by intent: the intent and its loss threshold, staged orders released by Go, control measures as targets and
 * decision points, the synchronisation strip's cells, lances when zoomed out, and the record for the after action.
 */
class CommandByIntentTest {

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    private static Coords hex(String number) {
        return Coords.parseHexNumber(number);
    }

    @Test
    void theLossThresholdIsReportedOnceWhenTheForceHasLostThatShare() {
        CommanderTestGame test = new CommanderTestGame();
        Entity first = test.mek(1, test.blue, "0505");
        test.mek(2, test.blue, "0506");
        CommanderIntent intent = new CommanderIntent();
        intent.setPurpose("  Hold the ford  ");
        assertEquals("Hold the ford", intent.getPurpose());
        assertEquals(-1, intent.thresholdReachedNow(test.game, test.side), "no threshold set");
        intent.setLossThreshold(50);
        assertEquals(-1, intent.thresholdReachedNow(test.game, test.side));
        first.setDestroyed(true);
        assertEquals(50, intent.thresholdReachedNow(test.game, test.side));
        assertEquals(-1, intent.thresholdReachedNow(test.game, test.side), "once");
        intent.setContactRule(ContactRule.HOLD);
        assertEquals(ContactRule.HOLD, intent.getContactRule());
    }

    @Test
    void stagedOrdersAreHeldDashedUntilGoSendsThemAll() {
        CommanderTestGame test = new CommanderTestGame();
        Entity unit = test.mek(1, test.blue, "0505");
        List<String> sent = new ArrayList<>();
        CommanderOrderSender orders = new CommanderOrderSender(sent::add, () -> test.game, () -> test.commander,
              test.side, new CommanderLog(), (mover, target) -> true, () -> 1000L);
        orders.setStaging(true);
        orders.move(List.of(1), hex("0510"), false);
        assertTrue(sent.isEmpty(), "held, not sent");
        assertEquals(1, orders.stagedCount());
        assertTrue(orders.isStaged(unit));
        assertEquals(List.of(hex("0510")), orders.effectiveOrders(unit).getRoute(), "shown as it will be");
        orders.setStaging(false);
        assertEquals(1, orders.stagedCount(), "switching staging off keeps what is held for Go");
        assertEquals(1, orders.go());
        assertEquals(1, sent.size());
        assertTrue(sent.get(0).startsWith("/unitOrder"), "through /unitOrder only: " + sent.get(0));
        assertFalse(orders.isStaged(unit));
        assertEquals(0, orders.go(), "nothing left");
    }

    @Test
    void controlMeasuresAreNamedInTurnAndAreTargetsAlongALineOrAtTheirMiddle() {
        ControlMeasures measures = new ControlMeasures();
        ControlMeasures.Measure line = measures.add(ControlMeasures.Kind.PHASE_LINE, List.of(hex("0310"),
              hex("0410"), hex("0510"), hex("0610")));
        ControlMeasures.Measure second = measures.add(ControlMeasures.Kind.PHASE_LINE, List.of(hex("0312")));
        ControlMeasures.Measure objective = measures.add(ControlMeasures.Kind.OBJECTIVE, List.of(hex("0808"),
              hex("0909")));
        assertEquals("PL ALPHA", line.name());
        assertEquals("PL BRAVO", second.name());
        assertEquals("OBJ 1", objective.name());
        assertEquals(List.of(hex("0808")), objective.hexes(), "an objective is one hex");
        CommanderTestGame test = new CommanderTestGame();
        Entity west = test.mek(1, test.blue, "0305");
        Entity east = test.mek(2, test.blue, "0611");
        Map<Integer, Coords> along = ControlMeasures.destinations(line, List.of(west, east));
        assertEquals(hex("0310"), along.get(1), "each to its nearest hex of the line");
        assertEquals(hex("0610"), along.get(2));
        assertEquals(hex("0808"), ControlMeasures.destinations(objective, List.of(west)).get(1));
    }

    @Test
    void anAreasPreparedOrderIsSentOnceWhenAnEnemyEntersIt() {
        ControlMeasures measures = new ControlMeasures();
        ControlMeasures.Measure area = measures.add(ControlMeasures.Kind.AREA, List.of(hex("1010"), hex("1011")));
        ControlMeasures.Measure position = measures.add(ControlMeasures.Kind.BATTLE_POSITION, List.of(hex("0808")));
        measures.setTrigger(area.id(), List.of(1, 2), position.id());
        assertTrue(measures.check(List.of(), Map.of(9, hex("1515"))).isEmpty(), "nobody in the area");
        List<ControlMeasures.Happening> entered = measures.check(List.of(), Map.of(9, hex("1011")));
        assertEquals(1, entered.size());
        assertNotNull(entered.get(0).fired());
        assertEquals(List.of(1, 2), entered.get(0).fired().unitIds());
        assertEquals(position.id(), entered.get(0).fired().targetId());
        assertTrue(measures.measure(area.id()).orElseThrow().trigger().fired());
        assertTrue(measures.check(List.of(), Map.of(9, hex("1011"))).stream().noneMatch(happening ->
              happening.fired() != null), "a decision point fires once");
    }

    @Test
    void crossingAPhaseLineAndLosingAnObjectiveAreReported() {
        CommanderTestGame test = new CommanderTestGame();
        Entity unit = test.mek(1, test.blue, "0305");
        ControlMeasures measures = new ControlMeasures();
        measures.add(ControlMeasures.Kind.PHASE_LINE, List.of(hex("0306"), hex("0406")));
        measures.add(ControlMeasures.Kind.OBJECTIVE, List.of(hex("1212")));
        assertTrue(measures.check(List.of(unit), Map.of()).isEmpty());
        unit.setPosition(hex("0306"));
        List<ControlMeasures.Happening> crossed = measures.check(List.of(unit), Map.of());
        assertEquals(1, crossed.size());
        assertTrue(crossed.get(0).text().contains("PL ALPHA"));
        assertTrue(measures.check(List.of(unit), Map.of()).isEmpty(), "once");
        List<ControlMeasures.Happening> lost = measures.check(List.of(unit), Map.of(9, hex("1212")));
        assertTrue(lost.stream().anyMatch(happening -> happening.text().contains("OBJ 1")));
    }

    @Test
    void aPhaseLineIsCrossedByAMoveOverItNotByStandingOnItAtTheStart() {
        CommanderTestGame test = new CommanderTestGame();
        Entity onTheLine = test.mek(1, test.blue, "0306");
        Entity before = test.mek(2, test.blue, "0702");
        ControlMeasures measures = new ControlMeasures();
        // a line across column 7 at rows 4 to 6
        measures.add(ControlMeasures.Kind.PHASE_LINE, List.of(hex("0306"), hex("0704"), hex("0705"),
              hex("0706")));

        assertTrue(measures.check(List.of(onTheLine, before), Map.of()).isEmpty(),
              "standing on the line at the first look is not a crossing");
        // one move straight over the line, stopping beyond it
        before.setPosition(hex("0709"));
        List<ControlMeasures.Happening> crossed = measures.check(List.of(onTheLine, before), Map.of());

        assertEquals(1, crossed.size(), crossed.toString());
        assertEquals(List.of(2), crossed.get(0).unitIds(), "passed over in one move, it crossed");
        assertFalse(ControlMeasures.movedAcross(null, hex("0705"), java.util.Set.of(hex("0705"))));
        assertFalse(ControlMeasures.movedAcross(hex("0705"), hex("0705"), java.util.Set.of(hex("0705"))));
    }

    @Test
    void theSyncStripShowsWhatHappenedAndWhereTheRouteTakesTheUnitRoundByRound() {
        UnitOrders route = UnitOrders.NONE.withRoute(List.of(hex("0515")));
        List<Coords> path = new ArrayList<>();
        for (int row = 5; row <= 15; row++) {
            path.add(new Coords(4, row - 1));
        }
        List<SyncPlan.Cell> cells = SyncPlan.cells(route, Optional.of(path), 4, 6, hex("0504"), null);
        assertEquals(SyncPlan.AHEAD + 2, cells.size());
        assertFalse(cells.get(0).planned(), "last round happened");
        assertEquals("0504", cells.get(0).text());
        assertEquals(5, cells.get(0).round());
        assertTrue(cells.get(1).planned());
        assertEquals(path.get(4).getBoardNum(), cells.get(1).text(), "four move points along the path");
        assertEquals(path.get(8).getBoardNum(), cells.get(2).text());
        assertTrue(cells.get(3).text().endsWith("end"), "it arrives two rounds on: " + cells.get(3).text());
        assertTrue(cells.get(4).text().startsWith("at "), cells.get(4).text());
        assertEquals("FREE", SyncPlan.cells(UnitOrders.NONE, Optional.empty(), 4, 6, null, null).get(1).text());
        assertEquals("ATK Archer", SyncPlan.cells(UnitOrders.NONE.withAttack(3), Optional.empty(), 4, 6, null,
              "Archer").get(2).text());
    }

    @Test
    void formationsAggregateIntoLancesWithTheirMeanCondition() {
        CommanderTestGame test = new CommanderTestGame();
        Entity leader = test.mek(1, test.blue, "0505");
        Entity wing = test.mek(2, test.blue, "0506");
        Entity alone = test.mek(3, test.blue, "0909");
        megamek.common.orders.FormationOrder lead = new megamek.common.orders.FormationOrder(
              megamek.common.orders.FormationShape.LINE, 1, 1, 0, megamek.common.orders.FormationPace.WALK,
              ContactRule.TURN_AND_FIRE, true);
        megamek.common.orders.FormationOrder follow = new megamek.common.orders.FormationOrder(
              megamek.common.orders.FormationShape.LINE, 1, 1, 1, megamek.common.orders.FormationPace.WALK,
              ContactRule.TURN_AND_FIRE, true);
        leader.setUnitOrders(UnitOrders.NONE.withFormation(lead));
        wing.setUnitOrders(UnitOrders.NONE.withFormation(follow));
        Map<Integer, List<Entity>> lances = LanceAggregate.lances(test.game, test.side, Entity::getUnitOrders);
        assertEquals(1, lances.size());
        assertEquals(2, lances.get(1).size());
        assertFalse(lances.values().stream().anyMatch(members -> members.contains(alone)));
        assertEquals(1.0, LanceAggregate.conditionOf(lances.get(1)), 1e-6);
    }

    @Test
    void everyRoundIsKeptAsPlannedAndAsItWentForTheAfterAction() {
        DeviationTracker tracker = new DeviationTracker();
        MoveProjection first = MoveProjection.of(List.of(hex("0505"), hex("0506")), 1);
        tracker.project(1, hex("0505"), first, 1);
        tracker.moved(1, List.of(hex("0506")), Optional.empty());
        tracker.project(1, hex("0506"), MoveProjection.of(List.of(hex("0506"), hex("0507")), 1), 2);
        List<DeviationTracker.RoundRecord> rounds = tracker.history();
        assertEquals(2, rounds.size());
        assertEquals(1, rounds.get(0).round());
        assertEquals(List.of(hex("0506")), rounds.get(0).executed().get(1));
        assertEquals(2, rounds.get(1).round(), "the round under way is there too");
    }

    @Test
    void thePurposeAndEndStateSetCasparsBehaviourDials() {
        var dials = CommanderIntent.dialsOf(CommanderIntent.Purpose.DESTROY, CommanderIntent.EndState.NONE);
        assertEquals(8, dials.get(megamek.client.bot.princess.ChatCommands.AGGRESSION));
        assertEquals(7, dials.get(megamek.client.bot.princess.ChatCommands.BRAVERY));
        var intact = CommanderIntent.dialsOf(CommanderIntent.Purpose.DESTROY, CommanderIntent.EndState.FORCE_INTACT);
        assertEquals(5, intact.get(megamek.client.bot.princess.ChatCommands.BRAVERY), "force intact: braver no more");
        assertEquals(5, intact.get(megamek.client.bot.princess.ChatCommands.AVOID));
        assertTrue(CommanderIntent.dialsOf(CommanderIntent.Purpose.NONE, CommanderIntent.EndState.FORCE_INTACT)
              .isEmpty(), "no purpose: the dials are left alone");
        for (CommanderIntent.Purpose purpose : CommanderIntent.Purpose.values()) {
            for (CommanderIntent.EndState end : CommanderIntent.EndState.values()) {
                CommanderIntent.dialsOf(purpose, end).values().forEach(value -> assertTrue((value >= 0)
                      && (value <= 10)));
            }
            assertFalse(purpose.tooltip().startsWith("!"));
        }
    }

    @Test
    void aUnitOnItsOwnTakesTheContactRuleAsAFormationOfOneThatMovesDoNotFormUp() {
        CommanderTestGame test = new CommanderTestGame();
        Entity first = test.mek(1, test.blue, "0505");
        Entity second = test.mek(2, test.blue, "0909");
        List<String> sent = new ArrayList<>();
        CommanderOrderSender orders = new CommanderOrderSender(sent::add, () -> test.game, () -> test.commander,
              test.side, new CommanderLog(), (mover, target) -> true, () -> 1000L);
        assertEquals(2, orders.applyContactRule(List.of(1, 2), ContactRule.HOLD));
        assertTrue(sent.stream().allMatch(line -> line.contains("contact=HOLD")), sent.toString());
        var alone = orders.effectiveOrders(first).getFormation().orElseThrow();
        assertEquals(ContactRule.HOLD, alone.getContactRule());
        assertTrue(orders.isAlone(first, alone));
        // moved together, they are spread, not formed into a line
        sent.clear();
        orders.move(List.of(1, 2), hex("0707"), false);
        assertTrue(sent.stream().noneMatch(line -> line.contains("shape=LINE") && line.contains("leader=1")
              && line.contains("slot=1")), sent.toString());
        assertEquals(ContactRule.HOLD, orders.effectiveOrders(second).getFormation().orElseThrow()
              .getContactRule(), "each keeps the contact rule after its move");
    }
}
