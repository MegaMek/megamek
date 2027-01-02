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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.orders.UnitOrderAction;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the Commander window's logic without a window: the map's camera, the selection and groups, who may be
 * ordered, how a move spreads its units, what the order sender sends and logs, and the group keys' double tap.
 */
class CommanderLogicTest {

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    // ---- MapViewport ----------------------------------------------------------------------------------------------

    @Test
    void theViewportTurnsMapPointsIntoPanelPointsAndBack() {
        MapViewport viewport = new MapViewport(50, 40);
        viewport.setScale(2.5, 0, 0);
        viewport.pan(13, -7);
        for (double[] point : new double[][] { { 0, 0 }, { 123.5, 77.25 }, { 640, 480 } }) {
            Point2D.Double screen = viewport.toScreen(point[0], point[1]);
            Point2D.Double back = viewport.toWorld(screen.x, screen.y);
            assertEquals(point[0], back.x, 1e-9);
            assertEquals(point[1], back.y, 1e-9);
        }
    }

    @Test
    void zoomingKeepsTheMapPointUnderTheCursor() {
        MapViewport viewport = new MapViewport(50, 50);
        Point2D.Double before = viewport.toWorld(311, 207);

        assertTrue(viewport.zoomAt(311, 207, 3));
        Point2D.Double after = viewport.toWorld(311, 207);

        assertEquals(before.x, after.x, 1e-9);
        assertEquals(before.y, after.y, 1e-9);
        assertEquals(Math.pow(MapViewport.ZOOM_STEP, 3), viewport.getScale(), 1e-9);
    }

    @Test
    void zoomStopsAtItsLimits() {
        MapViewport viewport = new MapViewport(0, 0);
        viewport.zoomAt(0, 0, 100);
        assertEquals(MapViewport.MAX_SCALE, viewport.getScale(), 1e-9);
        assertFalse(viewport.zoomAt(0, 0, 1));
        viewport.zoomAt(0, 0, -200);
        assertEquals(MapViewport.MIN_SCALE, viewport.getScale(), 1e-9);
    }

    @Test
    void centeringPutsTheMapPointInTheMiddle() {
        MapViewport viewport = new MapViewport(0, 0);
        viewport.setScale(1.7, 0, 0);
        viewport.centerOn(200, 100, 800, 600);
        Point2D.Double screen = viewport.toScreen(200, 100);
        assertEquals(400, screen.x, 1e-9);
        assertEquals(300, screen.y, 1e-9);
    }

    // ---- UnitSelection and UnitGroups ----------------------------------------------------------------------------

    @Test
    void theSelectionAddsTogglesClearsAndTellsListeners() {
        UnitSelection selection = new UnitSelection();
        List<Integer> told = new ArrayList<>();
        selection.addListener(() -> told.add(selection.size()));

        selection.replace(List.of(3, 1));
        selection.add(List.of(2));
        selection.toggle(1);
        selection.toggle(5);
        selection.retainOnly(id -> id != 2);
        selection.replace(List.of(3, 5));
        selection.clear();
        selection.clear();

        assertEquals(List.of(2, 3, 2, 3, 2, 0), told, "an unchanged selection tells nobody");
        assertTrue(selection.isEmpty());
    }

    @Test
    void groupsKeepTheirUnitsDropTheDeadAndRefuseBadNumbers() {
        UnitGroups groups = new UnitGroups();
        groups.save(1, List.of(4, 5, 6));
        groups.save(2, List.of(6));

        assertEquals(List.of(1, 2), groups.groupsOf(6));
        assertEquals(List.of(4, 6), groups.members(1, id -> id != 5));
        assertEquals(List.of(4, 6), groups.members(1, id -> true), "a dead unit stays out of the group");
        groups.prune(id -> id != 6);
        assertTrue(groups.groupsOf(6).isEmpty());
        assertTrue(groups.members(2, id -> true).isEmpty());
        groups.save(1, List.of());
        assertTrue(groups.members(1, id -> true).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> groups.save(0, List.of(1)));
        assertThrows(IllegalArgumentException.class, () -> groups.members(10, id -> true));
    }

    // ---- CommanderSide -------------------------------------------------------------------------------------------

    @Test
    void onlyTheCommandedBotsLivingOrderableUnitsCanBeOrdered() {
        CommanderTestGame test = new CommanderTestGame();
        Entity mine = test.mek(1, test.blue, "0505");
        Entity dead = test.mek(2, test.blue, "0506");
        dead.setDestroyed(true);
        Entity offBoard = test.mek(3, test.blue, "0507");
        offBoard.setPosition(null);
        Entity ally = test.mek(4, test.green, "0508");
        Entity enemy = test.mek(5, test.red, "1010");

        assertTrue(test.side.isOrderable(mine));
        assertFalse(test.side.isOrderable(dead));
        assertFalse(test.side.isOrderable(offBoard));
        assertFalse(test.side.isOrderable(ally));
        assertFalse(test.side.isOrderable(enemy));
        assertFalse(test.side.isOrderable(null));
        assertTrue(test.side.isEnemy(enemy));
        assertFalse(test.side.isEnemy(ally));
        assertTrue(test.side.refusalReason(dead).contains("destroyed"));
        assertTrue(test.side.refusalReason(ally).contains("not one of your units"));
    }

    @Test
    void withNoBotNamedEveryCasparBotOnTheTeamCounts() {
        CommanderTestGame test = new CommanderTestGame();
        test.side.setCommandedBotName(null);
        assertTrue(test.side.isOrderable(test.mek(1, test.blue, "0505")));
        assertFalse(test.side.isOrderable(test.mek(2, test.green, "0506")), "Green is Princess");
        assertFalse(test.side.isOrderable(test.mek(3, test.red, "0507")), "Red is the enemy");
    }

    // ---- DestinationSpreader -------------------------------------------------------------------------------------

    @Test
    void eachUnitGetsItsOwnReachableHexNearTheClick() {
        CommanderTestGame test = new CommanderTestGame();
        List<Entity> units = List.of(test.mek(1, test.blue, "0303"), test.mek(2, test.blue, "0304"),
              test.mek(3, test.blue, "0305"), test.mek(4, test.blue, "0306"), test.mek(5, test.blue, "0307"));
        Coords clicked = Coords.parseHexNumber("0909");
        Set<Coords> water = Set.of(clicked, Coords.parseHexNumber("0910"));

        DestinationSpreader.Spread spread = DestinationSpreader.spread(units, clicked, test.game.getBoard(0),
              Set.of(Coords.parseHexNumber("0908")), (unit, hex) -> !water.contains(hex));

        assertEquals(5, spread.destinations().size());
        assertEquals(5, new HashSet<>(spread.destinations().values()).size(), "no two units share a hex");
        int nextToTheClick = 0;
        for (Coords hex : spread.destinations().values()) {
            assertFalse(water.contains(hex));
            assertFalse(hex.equals(Coords.parseHexNumber("0908")), "a blocked hex is never given");
            assertTrue(hex.distance(clicked) <= 2, "the nearest free hexes are used first: " + hex);
            nextToTheClick += (hex.distance(clicked) == 1) ? 1 : 0;
        }
        // the click and one neighbour are water and one neighbour is blocked: four neighbours are left, and the fifth
        // unit goes one ring further out
        assertEquals(4, nextToTheClick);
        assertTrue(spread.unreachable().isEmpty());
        assertEquals(List.of(1, 2, 3, 4, 5), List.copyOf(spread.destinations().keySet()));
    }

    @Test
    void theClickedHexGoesToTheNearestUnit() {
        CommanderTestGame test = new CommanderTestGame();
        Entity far = test.mek(1, test.blue, "0101");
        Entity near = test.mek(2, test.blue, "0807");
        Coords clicked = Coords.parseHexNumber("0909");

        Map<Integer, Coords> destinations = DestinationSpreader.spread(List.of(far, near), clicked,
              test.game.getBoard(0), Set.of(), (unit, hex) -> true).destinations();

        assertEquals(clicked, destinations.get(near.getId()));
        assertEquals(1, destinations.get(far.getId()).distance(clicked));
    }

    @Test
    void aUnitThatCannotGetNearIsReportedNotDropped() {
        CommanderTestGame test = new CommanderTestGame();
        Entity mek = test.mek(1, test.blue, "0303");
        Entity tank = test.mek(2, test.blue, "0304");
        Coords clicked = Coords.parseHexNumber("0909");

        DestinationSpreader.Spread spread = DestinationSpreader.spread(List.of(mek, tank), clicked,
              test.game.getBoard(0), Set.of(), (unit, hex) -> unit != tank);

        assertEquals(Map.of(mek.getId(), clicked), spread.destinations());
        assertEquals(List.of(tank), spread.unreachable());
    }

    @Test
    void moreUnitsThanHexesAreReported() {
        CommanderTestGame test = new CommanderTestGame();
        Board tiny = new Board(1, 1);
        List<Entity> units = List.of(test.mek(1, test.blue, "0101"), test.mek(2, test.blue, "0101"));

        DestinationSpreader.Spread spread = DestinationSpreader.spread(units, new Coords(0, 0), tiny, Set.of(),
              (unit, hex) -> true);

        assertEquals(1, spread.destinations().size());
        assertEquals(1, spread.unreachable().size());
    }

    // ---- CommanderOrderSender ------------------------------------------------------------------------------------

    private record Sender(CommanderOrderSender sender, List<String> sent, CommanderLog log, AtomicLong clock) {}

    private static Sender sender(CommanderTestGame test, DestinationSpreader.Reachability reach) {
        List<String> sent = new ArrayList<>();
        CommanderLog log = new CommanderLog();
        AtomicLong clock = new AtomicLong(1_000);
        CommanderOrderSender sender = new CommanderOrderSender(sent::add, () -> test.game, () -> test.commander,
              test.side, log, reach, clock::get);
        return new Sender(sender, sent, log, clock);
    }

    @Test
    void aMoveSendsOneQuietUnitOrderPerUnitAndLogsOneLine() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        test.mek(2, test.blue, "0304");
        test.mek(3, test.blue, "0305");
        Sender sender = sender(test, (unit, hex) -> true);

        Map<Integer, Coords> destinations = sender.sender().move(List.of(1, 2, 3), Coords.parseHexNumber("0909"),
              false);

        assertEquals(3, sender.sent().size());
        for (String command : sender.sent()) {
            assertTrue(command.startsWith("/unitOrder "), command);
            assertTrue(command.contains(" MOVE hexes="), command);
            assertTrue(command.contains("quiet=true"), command);
        }
        assertEquals(3, new HashSet<>(destinations.values()).size());
        assertEquals(List.of("Move: 3 unit(s) to 0909"), sender.log().getLines());
    }

    @Test
    void aShiftMoveAddsAWaypoint() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        Sender sender = sender(test, (unit, hex) -> true);

        sender.sender().move(List.of(1), Coords.parseHexNumber("0909"), false);
        sender.sender().move(List.of(1), Coords.parseHexNumber("1212"), true);
        sender.sender().move(List.of(1), Coords.parseHexNumber("1515"), true);

        // each new hex is the held end of the route, and the one before is passed on the way
        assertEquals(List.of("/unitOrder 1 MOVE hexes=0909/1 quiet=true",
              "/unitOrder 1 EDIT_ROUTE hexes=0909-1212/1 quiet=true",
              "/unitOrder 1 EDIT_ROUTE hexes=0909-1212-1515/1 quiet=true"), sender.sent());
        assertTrue(sender.log().lastLine().startsWith("Waypoint:"));
    }

    @Test
    void aMoveNamesTheUnitsThatCannotGetThere() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        Entity tank = test.mek(2, test.blue, "0304");
        Sender sender = sender(test, (unit, hex) -> unit != tank);

        sender.sender().move(List.of(1, 2), Coords.parseHexNumber("0909"), false);

        assertEquals(1, sender.sent().size());
        assertEquals(1, sender.log().getLines().size());
        assertTrue(sender.log().lastLine().contains("cannot get there: " + tank.getDisplayName()),
              sender.log().lastLine());
    }

    @Test
    void aMoveNoUnitCanMakeIsRefusedSayingWhy() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        Sender sender = sender(test, (unit, hex) -> false);

        sender.sender().move(List.of(1), Coords.parseHexNumber("0909"), false);

        assertTrue(sender.sent().isEmpty());
        assertTrue(sender.log().lastLine().startsWith("Move refused"), sender.log().lastLine());
    }

    @Test
    void anOrderWithNothingSelectedOrForOthersUnitsIsRefused() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        Entity ally = test.mek(2, test.green, "0304");
        Sender sender = sender(test, (unit, hex) -> true);

        sender.sender().move(List.of(), Coords.parseHexNumber("0909"), false);
        sender.sender().move(List.of(1, ally.getId()), Coords.parseHexNumber("0909"), false);

        assertEquals("Order refused: no units selected", sender.log().getLines().get(0));
        assertTrue(sender.log().getLines().get(1).contains("not one of your units"));
        assertEquals(1, sender.sent().size(), "the ally gets no order");
    }

    @Test
    void anAttackGoesToEveryUnitWithOneLine() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        test.mek(2, test.blue, "0304");
        Entity enemy = test.mek(9, test.red, "1010");
        Sender sender = sender(test, (unit, hex) -> true);

        sender.sender().attack(List.of(1, 2), enemy, false);
        sender.sender().attack(List.of(1), enemy, true);

        assertEquals(List.of("/unitOrder 1 ATTACK target=9 quiet=true", "/unitOrder 2 ATTACK target=9 quiet=true",
              "/unitOrder 1 ATTACK_ADD target=9 quiet=true"), sender.sent());
        assertEquals(2, sender.log().getLines().size());
        assertTrue(sender.log().getLines().get(0).startsWith("Attack: 2 unit(s) on"));
        assertTrue(sender.log().getLines().get(1).startsWith("Queued attack: 1 unit(s) on"));
    }

    @Test
    void fireOnTheMoveAddsTheTargetAndKeepsEveryOrder() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        Entity enemy = test.mek(9, test.red, "1010");
        Sender sender = sender(test, (unit, hex) -> true);

        sender.sender().fireOnTheMove(List.of(1), enemy);

        assertEquals(List.of("/unitOrder 1 ATTACK_ON_MOVE target=9 quiet=true"), sender.sent());
        assertTrue(sender.log().lastLine().startsWith("Fire on the move: 1 unit(s) at"));
        // on the server: the route, its waypoints, the formation and a hold are kept; only the target is added
        megamek.common.orders.UnitOrders routed = megamek.common.orders.UnitOrders.NONE
              .withRoute(List.of(megamek.common.board.Coords.parseHexNumber("0808"),
                    megamek.common.board.Coords.parseHexNumber("1212")));
        megamek.common.orders.UnitOrders added = routed.withAttackOnTheMove(9);
        assertEquals(routed.getRoute(), added.getRoute());
        assertEquals(routed.getWaypointOrders(), added.getWaypointOrders());
        assertTrue(added.getAttackOrder().orElseThrow().isOnTheMove());
        assertEquals("RTE FOM", IntentPainter.badgeOf(added, java.util.Optional.empty(), false),
              "the badge keeps the order it follows, with the target added");
    }

    @Test
    void anAttackOnAFriendIsRefused() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        Entity ally = test.mek(2, test.green, "0304");
        Sender sender = sender(test, (unit, hex) -> true);

        sender.sender().attack(List.of(1), ally, false);

        assertTrue(sender.sent().isEmpty());
        assertTrue(sender.log().lastLine().startsWith("Attack refused"));
    }

    @Test
    void sentOrdersShowAtOnceUntilTheServerConfirmsThemOrTheyTimeOut() {
        CommanderTestGame test = new CommanderTestGame();
        Entity unit = test.mek(1, test.blue, "0303");
        Entity other = test.mek(2, test.blue, "0304");
        Sender sender = sender(test, (entity, hex) -> true);
        Coords hex = Coords.parseHexNumber("0909");

        sender.sender().mark(hex, false);
        sender.sender().move(List.of(1), hex, false);
        sender.sender().move(List.of(2), hex, false);

        assertEquals(List.of(hex), sender.sender().effectiveOrders(unit).getRoute(), "shown before the server");
        assertTrue(unit.getUnitOrders().isEmpty());
        assertFalse(sender.sender().currentMarkers().isEmpty());
        // the server's copy arrives
        unit.setUnitOrders(UnitOrderAction.MOVE.apply(UnitOrders.NONE, List.of(hex),
              List.of(CommanderOrderSender.ROUTE_END), null, -1, -1, null, 0, null, null));
        assertEquals(unit.getUnitOrders(), sender.sender().effectiveOrders(unit));
        // a refused order does not hang on for good
        sender.clock().addAndGet(CommanderOrderSender.PENDING_TIMEOUT_MILLIS + 1);
        assertTrue(sender.sender().effectiveOrders(other).isEmpty());
        assertTrue(sender.sender().currentMarkers().isEmpty());
        assertFalse(sender.sender().isAnimating());
    }

    @Test
    void theServersRefusalsAreRecognizedForTheLog() {
        assertTrue(CommanderInterface.isOrderRefusal(megamek.client.ui.Messages.getString(
              "UnitOrder.cmd.targetNotSeen", "Atlas AS7-D")));
        assertTrue(CommanderInterface.isOrderRefusal("Server: " + megamek.client.ui.Messages.getString(
              "UnitOrder.cmd.notCaspar", "Locust LCT-1V")));
        assertFalse(CommanderInterface.isOrderRefusal("Game saved to savegames/autosave.sav"));
    }

    // ---- CommanderKeyBinds ---------------------------------------------------------------------------------------

    @Test
    void aQuickSecondPressOfAGroupKeyCentersOnTheGroup() {
        List<String> done = new ArrayList<>();
        AtomicLong clock = new AtomicLong(10_000);
        CommanderKeyBinds keys = new CommanderKeyBinds(new CommanderKeyBinds.Actions() {
            @Override
            public void pan(int deltaX, int deltaY) {}

            @Override
            public void clearSelection() {}

            @Override
            public void saveGroup(int number) {}

            @Override
            public void selectGroup(int number) {
                done.add("select " + number);
            }

            @Override
            public void addGroup(int number) {
                done.add("add " + number);
            }

            @Override
            public void centerOnGroup(int number) {
                done.add("center " + number);
            }
        }, () -> true, clock::get);

        keys.groupPressed(3);
        clock.addAndGet(CommanderKeyBinds.DOUBLE_TAP_MILLIS - 50);
        keys.groupPressed(3);
        clock.addAndGet(100);
        keys.groupPressed(3);
        clock.addAndGet(CommanderKeyBinds.DOUBLE_TAP_MILLIS + 1);
        keys.groupPressed(3);
        clock.addAndGet(100);
        keys.groupPressed(4);

        assertEquals(List.of("select 3", "select 3", "center 3", "select 3", "select 3", "select 4"), done);
    }

    @Test
    void theKeysDoNothingWhileTheWindowIsNotActive() {
        CommanderKeyBinds keys = new CommanderKeyBinds(null, () -> false, () -> 0L);
        assertFalse(keys.shouldAct());
    }

    @Test
    void everyGroupHasItsOwnChangeableBinds() {
        for (int number = UnitGroups.FIRST_GROUP; number <= UnitGroups.LAST_GROUP; number++) {
            assertNotNull(megamek.client.ui.util.KeyCommandBind.commanderGroup(number));
            assertEquals(java.awt.event.InputEvent.SHIFT_DOWN_MASK,
                  megamek.client.ui.util.KeyCommandBind.commanderAddGroup(number).modifiers);
            assertEquals(megamek.client.ui.util.KeyCommandBind.commanderGroup(number).key,
                  megamek.client.ui.util.KeyCommandBind.commanderAddGroup(number).key, "the same number key");
            assertEquals(java.awt.event.InputEvent.CTRL_DOWN_MASK,
                  megamek.client.ui.util.KeyCommandBind.commanderSaveGroup(number, false).modifiers);
            assertEquals(java.awt.event.InputEvent.META_DOWN_MASK,
                  megamek.client.ui.util.KeyCommandBind.commanderSaveGroup(number, true).modifiers);
        }
    }
}
