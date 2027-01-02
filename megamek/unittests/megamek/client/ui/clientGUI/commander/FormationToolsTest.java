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
import java.util.Map;

import megamek.common.board.Coords;
import megamek.common.board.CubeCoords;
import megamek.common.equipment.EquipmentType;
import megamek.common.orders.ContactRule;
import megamek.common.orders.FormationOrder;
import megamek.common.orders.FormationPace;
import megamek.common.orders.FormationShape;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Formations finished: a Custom shape held and sent turned, the right-drag's heading and frontage, a member keeping its
 * place by its leader, the combined reach at the places, the roster's group headings.
 */
class FormationToolsTest {

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void aSixthOfATurnTakesEachHexDirectionToTheNext() {
        Coords center = new Coords(6, 6);
        for (int direction = 0; direction < 6; direction++) {
            CubeCoords step = center.translated(direction).toCube().subtract(center.toCube());
            CubeCoords next = center.translated((direction + 1) % 6).toCube().subtract(center.toCube());
            assertEquals(next, CustomShape.rotate(step, 1), "direction " + direction);
            assertEquals(step, CustomShape.rotate(next, -1));
        }
    }

    @Test
    void aCustomShapeIsHeldAsTheUnitsStandAndArrivesInTheSameShapeTurnedTheWayItGoes() {
        CommanderTestGame test = new CommanderTestGame();
        Entity first = test.mek(1, test.blue, "0505");
        Entity second = test.mek(2, test.blue, "0506");
        Entity third = test.mek(3, test.blue, "0507");
        for (Entity unit : List.of(first, second, third)) {
            unit.setFacing(0);
        }
        CustomShape shape = CustomShape.of(List.of(first, second, third), 0);
        assertEquals(2, shape.leaderId(), "the one in the middle");
        assertTrue(shape.isOf(List.of(3, 1, 2)));
        assertFalse(shape.isOf(List.of(1, 2)));
        // sent north: a column as they stood
        Map<Integer, Coords> north = shape.placesAt(new Coords(10, 10), 0);
        assertEquals(new Coords(10, 9), north.get(1));
        assertEquals(new Coords(10, 10), north.get(2));
        assertEquals(new Coords(10, 11), north.get(3));
        // sent south: the same column turned half round
        Map<Integer, Coords> south = shape.placesAt(new Coords(10, 10), 3);
        assertEquals(new Coords(10, 11), south.get(1));
        assertEquals(new Coords(10, 9), south.get(3));
    }

    @Test
    void aHexOffTheBoardOrWithoutGroundCannotBeReached() {
        CommanderTestGame test = new CommanderTestGame();
        Entity unit = test.mek(1, test.blue, "0505");
        ClusterReachability reach = new ClusterReachability();

        assertFalse(reach.canReach(unit, new Coords(-1, 3)), "past the board's edge, where the mouse can be");
        assertFalse(reach.canReach(unit, new Coords(40, 40)));
        assertFalse(reach.canReach(unit, null));
        assertFalse(reach.canReach(unit, new Coords(6, 6)), "a board hex with no ground yet");
    }

    @Test
    void aCustomShapeFacesTheWayItsLeaderFacesWhateverUnitWasSelectedFirst() {
        CommanderTestGame test = new CommanderTestGame();
        Entity first = test.mek(1, test.blue, "0505");
        Entity middle = test.mek(2, test.blue, "0506");
        Entity third = test.mek(3, test.blue, "0507");
        first.setFacing(0);
        middle.setFacing(3);
        third.setFacing(0);

        CustomShape shape = CustomShape.of(List.of(first, middle, third));

        assertEquals(2, shape.leaderId(), "the one in the middle leads");
        assertEquals(CustomShape.of(List.of(first, middle, third), 3), shape,
              "held as its leader faces, not as the first selected unit does");
    }

    @Test
    void aCustomShapeMovedOnKeepsTheForcesContactRule() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0505");
        test.mek(2, test.blue, "0506");
        List<String> sent = new java.util.ArrayList<>();
        CommanderOrderSender orders = new CommanderOrderSender(sent::add, () -> test.game, () -> test.commander,
              test.side, new CommanderLog(), (mover, target) -> true, () -> 1000L);
        orders.applyContactRule(List.of(1, 2), megamek.common.orders.ContactRule.HOLD);
        assertTrue(orders.holdCustomShape(List.of(1, 2)));
        sent.clear();

        orders.moveFacing(List.of(1, 2), new Coords(10, 10), 0, 2);

        assertEquals(2, sent.stream().filter(line -> line.contains(" MOVE ")).count(), sent.toString());
        assertEquals(2, sent.stream().filter(line -> line.contains("contact=HOLD")).count(),
              "each unit keeps the contact rule after its move: " + sent);
    }

    @Test
    void aRightDragThatCannotFormStillOrdersEveryUnitAndTakesThemOutOfTheirFormation() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0505");
        test.mek(2, test.blue, "0506");
        List<String> sent = new java.util.ArrayList<>();
        // no unit can reach any place: the formation cannot be laid out, the plain spread takes over
        CommanderOrderSender orders = new CommanderOrderSender(sent::add, () -> test.game, () -> test.commander,
              test.side, new CommanderLog(), (mover, target) -> true, () -> 1000L);
        orders.applyFormation(List.of(1, 2), megamek.common.orders.FormationShape.WEDGE);
        sent.clear();

        Map<Integer, Coords> placed = orders.moveFacing(List.of(1), new Coords(10, 10), 2, 2);

        assertEquals(java.util.Set.of(1), placed.keySet(), "the one unit dragged is sent");
        assertTrue(sent.stream().anyMatch(line -> line.startsWith("/unitOrder 1 FORMATION_OFF")),
              "it leaves its formation, so it does not follow its leader instead: " + sent);
        assertTrue(sent.stream().anyMatch(line -> line.startsWith("/unitOrder 1 MOVE")), sent.toString());
    }

    @Test
    void theRightDragGivesTheHeadingAndAFrontageSpreadAcrossTheUnits() {
        assertEquals(0, CommanderMapInput.headingOf(0, -50), "up the screen: north");
        assertEquals(3, CommanderMapInput.headingOf(0, 50));
        assertEquals(1, CommanderMapInput.headingOf(40, -25), "up and right: north-east");
        assertEquals(5, CommanderMapInput.headingOf(-40, -25));
        assertEquals(2, CommanderMapInput.separationOf(6, 4), "six hexes across three gaps");
        assertEquals(FormationChoice.MINIMUM_SEPARATION, CommanderMapInput.separationOf(0.2, 4));
        assertEquals(FormationChoice.MAXIMUM_SEPARATION, CommanderMapInput.separationOf(80, 2));
    }

    @Test
    void aMemberKeepsItsPlaceWhileNoFurtherFromItsLeaderThanItsSlotAllows() {
        FormationOrder second = new FormationOrder(FormationShape.LINE, 1, 2, 1, FormationPace.WALK,
              ContactRule.TURN_AND_FIRE, true);
        assertTrue(FormationGhosts.keepsPlace(new Coords(5, 5), new Coords(5, 8), second));
        assertFalse(FormationGhosts.keepsPlace(new Coords(5, 5), new Coords(5, 12), second));
    }

    @Test
    void theCombinedReachCountsHowManyCanHitEachHexForTheKillZone() {
        Coords hex = new Coords(3, 3);
        Coords other = new Coords(3, 4);
        Map<Coords, Integer> counts = FormationGhosts.coverage(List.of(
              Map.of(hex, WeaponReach.Band.SHORT, other, WeaponReach.Band.EXTREME),
              Map.of(hex, WeaponReach.Band.LONG)));
        assertEquals(2, counts.get(hex));
        assertFalse(counts.containsKey(other), "extreme range is not counted");
    }

    @Test
    void aUnitsReachCanBeWorkedOutWhereItWouldStandFacingAnotherWay() throws Exception {
        CommanderTestGame test = new CommanderTestGame();
        Entity mek = test.mek(1, test.blue, "0808");
        mek.addEquipment(EquipmentType.get("ISMediumLaser"), megamek.common.units.Mek.LOC_CENTER_TORSO, false);
        mek.setFacing(0);
        mek.setSecondaryFacing(0);
        WeaponReach reach = new WeaponReach();
        Map<Coords, WeaponReach.Band> here = reach.bandsOf(mek, test.game.getBoard());
        Map<Coords, WeaponReach.Band> there = reach.bandsAt(mek, test.game.getBoard(), new Coords(7, 7), 0);
        assertFalse(here.isEmpty());
        assertEquals(here.size(), there.size(), "the same reach, moved");
        Map<Coords, WeaponReach.Band> south = reach.bandsAt(mek, test.game.getBoard(), new Coords(7, 7), 3);
        assertTrue(south.containsKey(new Coords(7, 10)), "facing south it reaches south");
        assertFalse(there.containsKey(new Coords(7, 12)) && !south.containsKey(new Coords(7, 12)));
    }

    @Test
    void theRostersGroupHeadingsAreToldFromUnitRows() {
        assertTrue(CommanderUnitList.headerOf(0) < 0);
        assertEquals(7, CommanderUnitList.leaderOfHeader(CommanderUnitList.headerOf(7)));
    }
}
