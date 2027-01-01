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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import megamek.client.bot.princess.FormationPlanner;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.orders.FormationOrder;
import megamek.common.orders.FormationShape;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Moving the selected units in a formation from the Commander window: the formation order each unit gets, the route
 * they share, the way they face where they stop, and where the map shows each one going.
 */
class CommanderFormationTest {

    private static final Pattern SLOT = Pattern.compile("slot=(\\d+)");
    private static final Pattern LEADER = Pattern.compile("leader=(\\d+)");

    private CommanderTestGame test;
    private List<String> sent;
    private CommanderLog log;
    private CommanderOrderSender sender;
    private final Set<Entity> cannotGo = new HashSet<>();

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        test.mek(2, test.blue, "0403");
        test.mek(3, test.blue, "0503");
        test.mek(4, test.blue, "0603");
        sent = new ArrayList<>();
        log = new CommanderLog();
        sender = new CommanderOrderSender(sent::add, () -> test.game, () -> test.commander, test.side, log,
              (unit, hex) -> !cannotGo.contains(unit), new AtomicLong(1_000)::get);
    }

    private List<String> sentWith(String action) {
        return sent.stream().filter(command -> command.contains(" " + action + " ")).toList();
    }

    private static int number(Pattern pattern, String command) {
        Matcher matcher = pattern.matcher(command);
        assertTrue(matcher.find(), command);
        return Integer.parseInt(matcher.group(1));
    }

    private void formUp(FormationShape shape, int separation) {
        sender.getFormation().setSeparation(separation);
        assertTrue(sender.applyFormation(List.of(1, 2, 3, 4), shape));
    }

    @Test
    void pickingAShapeFormsTheSelectionUpAtOnce() {
        formUp(FormationShape.LINE, 2);

        List<String> formations = sentWith("FORMATION");
        assertEquals(4, formations.size(), sent.toString());
        Set<Integer> slots = new HashSet<>();
        Set<Integer> leaders = new HashSet<>();
        for (String command : formations) {
            assertTrue(command.contains("shape=LINE") && command.contains("spacing=2")
                  && command.contains("together=true"), command);
            slots.add(number(SLOT, command));
            leaders.add(number(LEADER, command));
        }
        assertEquals(Set.of(0, 1, 2, 3), slots, "each its own place");
        assertEquals(1, leaders.size(), "one leader");
        Entity leader = test.game.getEntity(leaders.iterator().next());
        for (int unitId = 1; unitId <= 4; unitId++) {
            assertEquals(List.of(leader.getPosition()), sender.effectiveOrders(test.game.getEntity(unitId))
                  .getRoute(), "forming up round the leader where it stands");
        }
        assertEquals(List.of("Formation: 4 unit(s) in Firing Line, 2 hex(es) apart"), log.getLines());
    }

    @Test
    void theFormationIsKeptOnEveryLaterMove() {
        formUp(FormationShape.WEDGE, 3);
        sent.clear();
        Coords destination = Coords.parseHexNumber("0912");

        sender.move(List.of(1, 2, 3, 4), destination, false);

        Entity nearest = test.game.getEntity(4);
        for (int unitId = 1; unitId <= 4; unitId++) {
            Entity unit = test.game.getEntity(unitId);
            FormationOrder order = sender.effectiveOrders(unit).getFormation().orElseThrow();
            assertEquals(FormationShape.WEDGE, order.getShape());
            assertEquals(3, order.getSpacing());
            assertEquals(nearest.getId(), order.getLeaderId(), "the unit nearest the click leads");
            assertEquals(List.of(destination), sender.effectiveOrders(unit).getRoute());
            assertEquals(nearest.getPosition().direction(destination),
                  sender.effectiveOrders(unit).getWaypointOrder(0).getFacing(), "facing the way the leader moved");
        }
        assertEquals(1, sentWith("MOVE").stream().map(command -> command.replaceFirst("/unitOrder \\d+ ", ""))
              .distinct().count(), "all on the leader's route");
        assertEquals("Move: 4 unit(s) to 0912 in V, 3 hex(es) apart", log.lastLine());
    }

    @Test
    void theMapShowsEachUnitGoingToItsOwnPlace() {
        formUp(FormationShape.DIAMOND, 3);
        Coords destination = Coords.parseHexNumber("0912");

        Map<Integer, Coords> places = sender.move(List.of(1, 2, 3, 4), destination, false);
        FormationPreview preview = new FormationPreview(test.game::getEntity, sender::effectiveOrders);

        Entity leader = test.game.getEntity(4);
        int heading = leader.getPosition().direction(destination);
        for (int unitId = 1; unitId <= 4; unitId++) {
            Entity unit = test.game.getEntity(unitId);
            FormationOrder order = sender.effectiveOrders(unit).getFormation().orElseThrow();
            Coords expected = (order.getSlot() == 0) ? destination
                  : FormationPlanner.idealSlot(destination, heading, FormationShape.DIAMOND, 3, order.getSlot());
            assertEquals(List.of(expected), preview.shownRoute(unit, sender.effectiveOrders(unit)), "unit " + unitId);
            assertEquals(expected, places.get(unitId));
        }
        assertEquals(4, new HashSet<>(places.values()).size(), "no two in one hex");
    }

    @Test
    void aShiftClickAddsAWaypointAndKeepsThePlaces() {
        formUp(FormationShape.SQUARE, 2);
        sender.move(List.of(1, 2, 3, 4), Coords.parseHexNumber("0912"), false);
        sent.clear();

        sender.move(List.of(1, 2, 3, 4), Coords.parseHexNumber("1212"), true);

        assertTrue(sentWith("FORMATION").isEmpty(), "the places are kept: " + sent);
        assertEquals(4, sentWith("EDIT_ROUTE").size());
        for (int unitId = 1; unitId <= 4; unitId++) {
            assertEquals(List.of(Coords.parseHexNumber("0912"), Coords.parseHexNumber("1212")),
                  sender.effectiveOrders(test.game.getEntity(unitId)).getRoute());
        }
        assertTrue(log.lastLine().startsWith("Waypoint: 4 unit(s) add 1212 in Square"), log.lastLine());
    }

    @Test
    void oneUnitOrderedOnItsOwnLeavesAndTheRestStayInFormation() {
        formUp(FormationShape.LINE, 2);
        sent.clear();

        sender.move(List.of(1), Coords.parseHexNumber("1212"), false);

        assertFalse(sender.effectiveOrders(test.game.getEntity(1)).getFormation().isPresent(), "it goes alone");
        Set<Integer> leaders = new HashSet<>();
        for (int unitId = 2; unitId <= 4; unitId++) {
            FormationOrder order = sender.effectiveOrders(test.game.getEntity(unitId)).getFormation().orElseThrow();
            assertEquals(FormationShape.LINE, order.getShape());
            leaders.add(order.getLeaderId());
        }
        assertEquals(1, leaders.size(), "the other three are still one formation");
        assertFalse(leaders.contains(1), "led by one of them");
    }

    @Test
    void breakingTheFormationSendsEveryUnitItsOwnWay() {
        formUp(FormationShape.COLUMN, 1);
        sent.clear();

        sender.breakFormation(List.of(1, 2, 3, 4));

        assertEquals(4, sentWith("FORMATION_OFF").size(), sent.toString());
        assertEquals("Formation broken: 4 unit(s) go their own way", log.lastLine());
        Map<Integer, Coords> destinations = sender.move(List.of(1, 2, 3, 4), Coords.parseHexNumber("1212"), false);
        assertEquals(4, new HashSet<>(destinations.values()).size(), "now spread out, each its own hex");
    }

    @Test
    void theSeparationChangesTheFormationWhereItStands() {
        formUp(FormationShape.LINE, 2);
        sent.clear();

        sender.setSeparation(List.of(1, 2, 3, 4), 4);

        assertEquals(4, sentWith("FORMATION").size());
        for (int unitId = 1; unitId <= 4; unitId++) {
            assertEquals(4, sender.effectiveOrders(test.game.getEntity(unitId)).getFormation().orElseThrow()
                  .getSpacing());
        }
        assertEquals(4, sender.getFormation().getSeparation(), "and new formations take it too");
    }

    @Test
    void aNewFormationStaysTogetherAtTheSlowestUnitsSpeed() {
        formUp(FormationShape.LINE, 2);

        List<String> formations = sentWith("FORMATION");
        assertEquals(4, formations.size(), sent.toString());
        assertTrue(formations.stream().allMatch(command -> command.contains("together=true")
              && command.contains("pace=RUN")), "held to the slowest unit, which goes as fast as it can: "
              + formations);
    }

    @Test
    void eachAtFullSpeedLetsEveryUnitGoAsFastAsItCan() {
        formUp(FormationShape.LINE, 2);
        sent.clear();

        sender.setSpeed(List.of(1, 2, 3, 4), FormationChoice.Speed.FULL_SPEED);

        List<String> formations = sentWith("FORMATION");
        assertEquals(4, formations.size(), sent.toString());
        assertTrue(formations.stream().allMatch(command -> command.contains("together=false")
              && command.contains("pace=RUN")), formations.toString());
        assertEquals(FormationChoice.Speed.FULL_SPEED, sender.speedOf(List.of(1)));
        assertEquals(FormationChoice.Speed.FULL_SPEED, sender.getFormation().getSpeed(),
              "new formations take it too");
    }

    @Test
    void withoutAFormationAMoveSpreadsTheUnitsOut() {
        Map<Integer, Coords> destinations = sender.move(List.of(1, 2, 3, 4), Coords.parseHexNumber("0912"), false);

        assertTrue(sentWith("FORMATION").isEmpty(), sent.toString());
        assertEquals(4, new HashSet<>(destinations.values()).size());
    }

    @Test
    void aUnitThatCannotGetThereIsLeftOutAndNamed() {
        formUp(FormationShape.COLUMN, 1);
        Entity stuck = test.game.getEntity(2);
        cannotGo.add(stuck);
        sent.clear();

        sender.move(List.of(1, 2, 3, 4), Coords.parseHexNumber("0912"), false);

        assertEquals(3, sentWith("MOVE").size(), sent.toString());
        assertTrue(log.lastLine().contains("cannot get there: " + stuck.getDisplayName()), log.lastLine());
    }

    @Test
    void oneUnitCannotFormAFormation() {
        assertFalse(sender.applyFormation(List.of(1), FormationShape.DIAMOND));

        assertTrue(sent.isEmpty());
        assertEquals("Formation refused: select two or more units", log.lastLine());
    }

    @Test
    void theSeparationIsOneToFiveHexes() {
        FormationChoice choice = new FormationChoice();
        choice.setSeparation(FormationChoice.MAXIMUM_SEPARATION);

        assertEquals(5, choice.getSeparation());
        assertThrows(IllegalArgumentException.class, () -> choice.setSeparation(0));
        assertThrows(IllegalArgumentException.class, () -> choice.setSeparation(6));
        assertEquals(8, FormationChoice.SHAPES.size(), "Diamond, Square, Firing Line, Line, V and three more");
    }

    @Test
    void theFormationMenuListsTheShapesWithTheSelectionsTicked() {
        UnitSelection selection = new UnitSelection();
        selection.replace(List.of(1, 2, 3, 4));
        formUp(FormationShape.VEE, 2);

        javax.swing.JPopupMenu menu = new CommanderFormationMenu(selection, sender).build();

        List<String> ticked = new ArrayList<>();
        int shapes = 0;
        for (java.awt.Component item : menu.getComponents()) {
            if ((item instanceof javax.swing.JRadioButtonMenuItem shape) && (shape.getName() != null)
                  && shape.getName().startsWith("formation-")) {
                shapes++;
                if (shape.isSelected()) {
                    ticked.add(shape.getText());
                }
            }
        }
        assertEquals(8, shapes);
        assertEquals(List.of("Inverted V"), ticked);
    }
}
