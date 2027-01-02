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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import megamek.client.ui.clientGUI.commander.BotReasons.Deviation;
import megamek.client.ui.clientGUI.commander.OrderStatus.Stage;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Supervising the bot: its rules in plain words and their classes, where each order stands, the projection of this
 * round's move, planned against actual, and the answer to "Why?".
 */
class BotSupervisionTest {

    private static final List<String> RULES = List.of("ATTACK", "ESCORT", "ESCORT_FIGHT", "EXIT_BY_EDGE",
          "FLEE_ORDER", "FORCED_WITHDRAWAL", "FORMATION_HOLD", "GAMEMASTER_WITHDRAW", "INDUSTRIAL_WATER", "MOVE_TO_EDGE",
          "NO_ORDERS", "PLAYER_ROUTE", "PLAYER_WAYPOINT", "ROUTE_END", "UNDER_FIRE",
          "EXIT_BY_EDGE over FORCED_WITHDRAWAL");

    private CommanderTestGame test;
    private Entity unit;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        test = new CommanderTestGame();
        unit = test.mek(1, test.blue, "0805");
        test.game.setCurrentRound(3);
    }

    private static Coords hex(String number) {
        return Coords.parseHexNumber(number);
    }

    @Test
    void everyRuleTheBotCanFollowHasAPlainSentenceAndAClass() {
        for (String rule : RULES) {
            String sentence = BotReasons.sentence(rule, "");
            assertFalse(sentence.startsWith("!") || sentence.startsWith("Rule "), rule + ": " + sentence);
            assertFalse(sentence.contains("_"), "no rule id in the words: " + sentence);
        }
        assertEquals(Deviation.OVERRIDE, BotReasons.deviationOf("FORCED_WITHDRAWAL", ""));
        assertEquals(Deviation.OVERRIDE, BotReasons.deviationOf("FLEE_ORDER", ""));
        assertEquals(Deviation.INITIATIVE, BotReasons.deviationOf("UNDER_FIRE", ""));
        assertEquals(Deviation.FORCED, BotReasons.deviationOf("PLAYER_WAYPOINT", "no reachable waypoint left"));
        assertEquals(Deviation.NONE, BotReasons.deviationOf("PLAYER_ROUTE", "head 0812"));
        // CASPAR says route where Princess says waypoint
        assertEquals(Deviation.FORCED, BotReasons.deviationOf("PLAYER_ROUTE", "no reachable waypoint left"));
        assertTrue(BotReasons.sentence("PLAYER_ROUTE", "no reachable waypoint left").contains("None"));
        assertEquals(Deviation.OVERRIDE, BotReasons.deviationOf("GAMEMASTER_WITHDRAW", ""));
        assertTrue(BotReasons.sentence("PLAYER_WAYPOINT", "no reachable waypoint left").contains("None"));
        assertEquals("ENG", BotReasons.stanceOf("Engaged"));
    }

    @Test
    void anOrderGoesFromIssuedToAcknowledgedToInProgressToComplete() {
        OrderStatus status = new OrderStatus();
        UnitOrders route = UnitOrders.NONE.withRoute(List.of(hex("0807"), hex("0809"), hex("0811"), hex("0813")));
        assertEquals(Stage.ISSUED, status.statusOf(unit, route, true, Optional.empty(), 3).stage());
        assertEquals(Stage.ACKNOWLEDGED, status.statusOf(unit, route, false, Optional.empty(), 3).stage());
        UnitOrders twoLeft = route.withNextWaypointReached().withNextWaypointReached();
        OrderStatus.Status going = status.statusOf(unit, twoLeft, false, Optional.empty(), 3);
        assertEquals(Stage.IN_PROGRESS, going.stage());
        assertEquals(2, going.reached());
        assertEquals(4, going.total());
        assertEquals("IN PROGRESS 2/4", going.text());
        assertEquals(Stage.COMPLETE, status.statusOf(unit, UnitOrders.NONE, false, Optional.empty(), 3).stage());
        assertEquals(Stage.NONE, status.statusOf(unit, UnitOrders.NONE, false, Optional.empty(), 3).stage());
    }

    @Test
    void anOrderIsBlockedSuspendedOrOverriddenByTheBotsRuleThisRound() {
        OrderStatus status = new OrderStatus();
        UnitOrders route = UnitOrders.NONE.withRoute(List.of(hex("0811")));
        assertEquals(Stage.OVERRIDDEN, status.statusOf(unit, route, false,
              Optional.of(new BotView.Decision(3, "FORCED_WITHDRAWAL", "toward the north edge")), 3).stage());
        assertEquals(Stage.SUSPENDED, status.statusOf(unit, route, false,
              Optional.of(new BotView.Decision(3, "UNDER_FIRE", "")), 3).stage());
        OrderStatus.Status blocked = status.statusOf(unit, route, false,
              Optional.of(new BotView.Decision(3, "PLAYER_WAYPOINT", "no reachable waypoint left")), 3);
        assertEquals(Stage.BLOCKED, blocked.stage());
        assertFalse(blocked.why().isEmpty(), "a blocked order says why");
        assertEquals(Stage.ACKNOWLEDGED, status.statusOf(unit, route, false,
              Optional.of(new BotView.Decision(2, "FORCED_WITHDRAWAL", "")), 3).stage(), "last round's rule is old");

        // a route the bot drops because it cannot get there was blocked, not carried out, until a new order
        OrderStatus dropped = new OrderStatus();
        Optional<BotView.Decision> noWay = Optional.of(new BotView.Decision(4, "PLAYER_WAYPOINT",
              "no reachable waypoint left"));
        assertEquals(Stage.ACKNOWLEDGED, dropped.statusOf(unit, route, false, Optional.empty(), 4).stage());
        OrderStatus.Status skipped = dropped.statusOf(unit, UnitOrders.NONE, false, noWay, 4);
        assertEquals(Stage.BLOCKED, skipped.stage(), "dropped as unreachable");
        assertFalse(skipped.why().isEmpty());
        assertEquals(Stage.BLOCKED, dropped.statusOf(unit, UnitOrders.NONE, false, Optional.empty(), 5).stage(),
              "still blocked next round");
        assertEquals(Stage.ACKNOWLEDGED, dropped.statusOf(unit, route, false, Optional.empty(), 5).stage(),
              "a new order");
        OrderStatus finished = new OrderStatus();
        finished.statusOf(unit, route, false, Optional.empty(), 4);
        assertEquals(Stage.COMPLETE, finished.statusOf(unit, UnitOrders.NONE, false, Optional.empty(), 4).stage(),
              "a route walked to its end is complete");
    }

    @Test
    void theProjectionGoesAsFarAsTheMovePointsAlongThePathAndFacesTheLastStep() {
        List<Coords> path = List.of(hex("0805"), hex("0806"), hex("0807"), hex("0808"), hex("0809"), hex("0810"));
        MoveProjection projection = MoveProjection.of(path, 3);
        assertEquals(List.of(hex("0806"), hex("0807"), hex("0808")), projection.hexes());
        assertEquals(hex("0808"), projection.end());
        assertEquals(3, projection.endFacing(), "heading south");
        assertFalse(projection.endsRoute());
        assertTrue(MoveProjection.of(path, 9).endsRoute());
        assertEquals(-1, MoveProjection.of(List.of(hex("0805")), 4).endFacing(), "no move, no facing");
        assertEquals(0, projection.distanceFrom(hex("0807"), hex("0805")));
        assertEquals(2, projection.distanceFrom(hex("1007"), hex("0805")));
    }

    @Test
    void aMoveThatLeavesItsProjectionIsADeviationClassedByTheBotsRule() {
        DeviationTracker tracker = new DeviationTracker();
        MoveProjection projection = MoveProjection.of(List.of(hex("0805"), hex("0806"), hex("0807"), hex("0808")),
              3);
        tracker.project(1, hex("0805"), projection, 3);
        // another projection later in the round does not replace the first
        tracker.project(1, hex("0806"), MoveProjection.of(List.of(hex("0806"), hex("0906")), 1), 3);
        assertEquals(projection, tracker.projectionOf(1).orElseThrow());
        // along the projection, a hex aside allowed: no deviation
        assertTrue(tracker.moved(1, List.of(hex("0806"), hex("0907"), hex("0808")), Optional.empty()).isEmpty());
        // off it: where it parted, and the class from the rule
        DeviationTracker.Deviation away = tracker.moved(1, List.of(hex("0806"), hex("0706"), hex("0606"),
              hex("0506")), Optional.of(new BotView.Decision(3, "FORCED_WITHDRAWAL", ""))).orElseThrow();
        assertEquals(hex("0706"), away.at(), "the last hex still near the projection");
        assertEquals(hex("0506"), away.end());
        assertEquals(Deviation.OVERRIDE, away.kind());
        DeviationTracker.Deviation own = tracker.moved(1, List.of(hex("0806"), hex("0706"), hex("0606")),
              Optional.of(new BotView.Decision(3, "PLAYER_ROUTE", ""))).orElseThrow();
        assertEquals(Deviation.INITIATIVE, own.kind(), "a different way while following: its own initiative");
        // a new round forgets the old projections
        tracker.project(1, hex("0606"), MoveProjection.of(List.of(hex("0606"), hex("0607")), 1), 4);
        assertEquals(hex("0606"), tracker.projectionOf(1).orElseThrow().hexes().isEmpty() ? null
              : tracker.projectionOf(1).orElseThrow().hexes().get(0).translated(0));
    }

    @Test
    void whyAnswersAgainstThePlayersOrderInOneOrTwoCausesAndTheMoveTurnedDown() {
        UnitOrders route = UnitOrders.NONE.withRoute(List.of(hex("0811")));
        OrderStatus.Status status = new OrderStatus.Status(Stage.OVERRIDDEN, 0, 1, "");
        List<String> answer = WhyAnswer.answer(unit, route, status,
              Optional.of(new BotView.Decision(3, "FORCED_WITHDRAWAL", "toward the north edge")),
              Optional.of("ForcedWithdrawal"), Optional.of(new BotView.Alternative(3, hex("0804"), 57.4, hex("0809"),
                    41.2)), Optional.empty(), 2);
        assertTrue(answer.get(0).contains(unit.getShortName()));
        assertTrue(answer.get(1).startsWith("It put your order aside"), answer.toString());
        assertTrue(answer.get(2).contains("0811") && answer.get(2).contains("2"), "the threat at the waypoint");
        assertTrue(answer.get(answer.size() - 1).contains("0809") && answer.get(answer.size() - 1).contains("41")
              && answer.get(answer.size() - 1).contains("0804"), "the move it turned down");
        assertTrue(answer.size() <= 4, "a heading, at most two causes, the alternative");
        List<String> free = WhyAnswer.answer(unit, UnitOrders.NONE, new OrderStatus.Status(Stage.NONE, 0, 0, ""),
              Optional.of(new BotView.Decision(3, "NO_ORDERS", "enemy known: engaging")), Optional.of("Engaged"),
              Optional.empty(), Optional.empty(), 0);
        assertTrue(free.get(1).startsWith("You gave it no order"), free.toString());
    }

    @Test
    void aUnitsBadgeSaysItsOrderAndTheBotsStance() {
        assertEquals("FREE", IntentPainter.badgeOf(UnitOrders.NONE, Optional.empty()));
        assertEquals("RTE ENG", IntentPainter.badgeOf(UnitOrders.NONE.withRoute(List.of(hex("0811"))),
              Optional.of("Engaged")));
        assertEquals("ATK", IntentPainter.badgeOf(UnitOrders.NONE.withAttack(7), Optional.empty()));
    }
}
