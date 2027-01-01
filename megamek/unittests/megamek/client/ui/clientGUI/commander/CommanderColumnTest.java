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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.orders.ContactRule;
import megamek.common.orders.FormationOrder;
import megamek.common.orders.FormationPace;
import megamek.common.orders.FormationShape;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The right-hand column's glanceable parts: the phase track in the status strip, and what the selection panel says
 * each selected unit is doing.
 */
class CommanderColumnTest {

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void everyPhaseOfARoundLightsOneStepOfTheTrack() {
        for (GamePhase phase : List.of(GamePhase.INITIATIVE, GamePhase.INITIATIVE_REPORT, GamePhase.MOVEMENT,
              GamePhase.MOVEMENT_REPORT, GamePhase.FIRING, GamePhase.FIRING_REPORT, GamePhase.PHYSICAL,
              GamePhase.PHYSICAL_REPORT, GamePhase.END, GamePhase.END_REPORT)) {
            long lit = CommanderStatusStrip.TRACK.stream().filter(step -> CommanderStatusStrip.isAt(phase, step))
                  .count();
            assertEquals(1, lit, phase + " lights one step");
        }
        assertTrue(CommanderStatusStrip.isAt(GamePhase.FIRING_REPORT, GamePhase.FIRING));
        assertFalse(CommanderStatusStrip.isAt(GamePhase.MOVEMENT, GamePhase.FIRING));
    }

    @Test
    void theSelectionPanelSaysWhatEachUnitIsDoing() {
        CommanderTestGame test = new CommanderTestGame();
        Entity mover = test.mek(1, test.blue, "0303");
        Entity attacker = test.mek(2, test.blue, "0304");
        Entity holder = test.mek(3, test.blue, "0305");
        Entity free = test.mek(4, test.blue, "0306");
        Entity enemy = test.mek(9, test.red, "0310");
        Map<Integer, UnitOrders> orders = new HashMap<>();
        orders.put(1, UnitOrders.NONE.withRoute(List.of(Coords.parseHexNumber("0808"), Coords.parseHexNumber("0912")),
              List.of()).withFormation(new FormationOrder(FormationShape.LINE, 1, 2, 0, FormationPace.WALK,
              ContactRule.TURN_AND_FIRE, true)));
        orders.put(2, UnitOrders.NONE.withAttack(enemy.getId()));
        orders.put(3, UnitOrders.NONE.withPaused(true));
        SelectionSummary summary = new SelectionSummary(test.game::getEntity,
              unit -> orders.getOrDefault(unit.getId(), UnitOrders.NONE));

        List<SelectionSummary.Row> rows = summary.rows(List.of(1, 2, 3, 4, 99));

        assertEquals(4, rows.size(), "a unit no longer in the game has no row");
        assertEquals("moving to 0912 via 1 waypoint(s), Firing Line", rows.get(0).order());
        assertEquals("attacking " + enemy.getShortName(), rows.get(1).order());
        assertEquals("holding", rows.get(2).order());
        assertEquals("own judgement", rows.get(3).order());
        assertEquals(mover.getShortName(), rows.get(0).name());
        assertEquals(1.0, rows.get(3).health(), 1e-9);
        assertTrue((attacker != null) && (holder != null) && (free != null));
    }

    @Test
    void theOrderLogShowsTheTimeBeforeEachLine() {
        java.util.concurrent.atomic.AtomicReference<java.time.LocalTime> now = new java.util.concurrent.atomic
              .AtomicReference<>(java.time.LocalTime.of(14, 2, 37));
        CommanderLog log = new CommanderLog(now::get);

        log.add("Move: 4 unit(s) to 0912");
        now.set(java.time.LocalTime.of(14, 3, 5));
        log.add("Hold: 1 unit(s) hold where they stand");

        assertEquals(List.of("[14:02:37] Move: 4 unit(s) to 0912", "[14:03:05] Hold: 1 unit(s) hold where they stand"),
              log.getStampedLines());
        assertEquals("Hold: 1 unit(s) hold where they stand", log.lastLine(), "the line itself unchanged");
    }

    @Test
    void theColumnKeepsEveryPartInPlaceAndTheEventsAFifth() {
        CommanderColumnLayout layout = new CommanderColumnLayout(0.2);
        javax.swing.JPanel column = new javax.swing.JPanel(layout);
        javax.swing.JComponent strip = sized(50);
        javax.swing.JComponent selection = sized(100);
        javax.swing.JComponent card = sized(80);
        javax.swing.JComponent roster = sized(10);
        javax.swing.JComponent events = sized(10);
        column.add(strip, CommanderColumnLayout.Part.FIXED);
        column.add(selection, CommanderColumnLayout.Part.SELECTION);
        column.add(card, CommanderColumnLayout.Part.FIXED);
        column.add(roster, CommanderColumnLayout.Part.ROSTER);
        column.add(events, CommanderColumnLayout.Part.EVENTS);

        // 1000 high: events 200; fixed 50 + 100 + 80 leave 570, half each to the selection and the roster
        assertEquals(List.of(50, 100 + 285, 80, 285, 200), layout.heights(1000));
        column.setSize(440, 1000);
        column.doLayout();
        assertEquals(800, events.getY(), "the events at the bottom");
        assertEquals(200, events.getHeight());
    }

    private static javax.swing.JComponent sized(int height) {
        javax.swing.JPanel part = new javax.swing.JPanel();
        part.setPreferredSize(new java.awt.Dimension(100, height));
        return part;
    }
}
