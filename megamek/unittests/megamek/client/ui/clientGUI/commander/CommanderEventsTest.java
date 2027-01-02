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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Vector;

import megamek.client.ui.clientGUI.commander.CommanderEvents.Event;
import megamek.client.ui.clientGUI.commander.CommanderEvents.Policy;
import megamek.client.ui.clientGUI.commander.CommanderEvents.Priority;
import megamek.client.ui.clientGUI.commander.CommanderEvents.Type;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.options.OptionsConstants;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The commander's alerts: their priorities, order in the list, pinning, merging, the round's toast budget, the
 * settings per kind, and the events read from the game.
 */
class CommanderEventsTest {

    private long now = 1000;
    private CommanderEvents events;
    private final List<Event> toasted = new ArrayList<>();
    private final List<Event> paused = new ArrayList<>();

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        events = new CommanderEvents(() -> now);
        events.addToastListener(toasted::add);
        events.addPauseListener(paused::add);
    }

    private Event raise(Type type, int unit, int round) {
        now += 10;
        return events.raise(type, List.of(unit), type.name() + " " + unit, "%d " + type.name(), round,
              GamePhase.MOVEMENT);
    }

    @Test
    void eachKindHasItsPriorityAndTheListIsUrgentFirstThenNewest() {
        assertEquals(Priority.P1, Type.UNIT_DESTROYED.priority());
        assertEquals(Priority.P2, Type.NEW_CONTACT.priority());
        assertEquals(Priority.P3, Type.ORDER_COMPLETE.priority());
        Event complete = raise(Type.ORDER_COMPLETE, 1, 1);
        Event contact = raise(Type.NEW_CONTACT, 2, 1);
        Event lost = raise(Type.UNIT_DESTROYED, 3, 1);
        Event newerContact = raise(Type.SHUTDOWN_RISK, 4, 1);
        assertEquals(List.of(lost.id(), newerContact.id(), contact.id(), complete.id()),
              events.listed().stream().map(Event::id).toList());
        assertEquals("R01 " + GamePhase.MOVEMENT.localizedName().toUpperCase(), lost.stamp());
    }

    @Test
    void anUrgentAlertStaysPinnedUntilAcknowledged() {
        Event lost = raise(Type.UNIT_DESTROYED, 3, 1);
        assertTrue(lost.isPinned());
        assertEquals(List.of(lost.id()), events.openFor(3).stream().map(Event::id).toList());
        events.acknowledge(lost.id());
        assertFalse(events.event(lost.id()).orElseThrow().isPinned());
        assertTrue(events.openFor(3).isEmpty(), "its marker stops");
        assertFalse(raise(Type.NEW_CONTACT, 5, 1).isPinned(), "a warning is never pinned");
    }

    @Test
    void acknowledgedAlertsAreDismissedOnASecondClickOrLeaveByThemselvesAndOldNewsGoes() {
        Event lost = raise(Type.UNIT_DESTROYED, 1, 1);
        Event news = raise(Type.ORDER_COMPLETE, 2, 1);
        Event warning = raise(Type.NEW_CONTACT, 3, 1);
        events.dismiss(lost.id());
        assertEquals(3, events.listed().size(), "an urgent alert cannot be dismissed before it is acknowledged");
        events.acknowledge(lost.id());
        assertEquals(3, events.listed().size(), "acknowledged, it stays a moment, dimmed");
        events.dismiss(lost.id());
        assertFalse(events.listed().stream().anyMatch(event -> event.id() == lost.id()), "the second click");
        events.acknowledge(warning.id());
        now += CommanderEvents.ACKNOWLEDGED_MILLIS;
        assertFalse(events.listed().stream().anyMatch(event -> event.id() == warning.id()), "gone by itself");
        now += CommanderEvents.NEWS_MILLIS;
        assertFalse(events.listed().stream().anyMatch(event -> event.id() == news.id()), "old news goes");
        Event urgent = raise(Type.UNIT_CRIPPLED, 4, 2);
        now += CommanderEvents.WARNING_MILLIS * 10;
        assertEquals(List.of(urgent.id()), events.listed().stream().map(Event::id).toList(),
              "an urgent alert stays until acknowledged");
        assertEquals(4, events.history().size(), "the record keeps them all");
    }

    @Test
    void urgentAlertsToastAndWarningsOnlyWhenTheCommanderWantsThem() {
        raise(Type.UNIT_CRIPPLED, 1, 1);
        raise(Type.NEW_CONTACT, 2, 1);
        assertEquals(List.of(Type.UNIT_CRIPPLED), toasted.stream().map(Event::type).toList());
        events.setToastsWarnings(true);
        raise(Type.CANNOT_COMPLY, 2, 1);
        assertEquals(Type.CANNOT_COMPLY, toasted.get(toasted.size() - 1).type());
        raise(Type.ORDER_COMPLETE, 2, 1);
        assertEquals(Type.CANNOT_COMPLY, toasted.get(toasted.size() - 1).type(), "news never toasts");
    }

    @Test
    void eventsOfOneKindInAPhaseAreMergedIntoOne() {
        raise(Type.SHUTDOWN_RISK, 1, 2);
        raise(Type.SHUTDOWN_RISK, 2, 2);
        Event merged = raise(Type.SHUTDOWN_RISK, 3, 2);
        assertEquals(1, events.listed().size());
        assertEquals(List.of(1, 2, 3), merged.unitIds());
        assertEquals("3 SHUTDOWN_RISK", merged.text());
        // a new round starts a new event
        raise(Type.SHUTDOWN_RISK, 1, 3);
        assertEquals(2, events.listed().size());
    }

    @Test
    void aBurstIsHeldToTheRoundsToastBudgetAndTheRestMergedIntoOneMoreToast() {
        for (int unit = 1; unit <= 6; unit++) {
            // each a different kind, so none merges: a real burst
            raise(List.of(Type.UNIT_DESTROYED, Type.UNIT_CRIPPLED, Type.AMMO_RISK, Type.PILOT_UNCONSCIOUS,
                  Type.BOT_OVERRIDE, Type.CONSENT_REQUEST).get(unit - 1), unit, 4);
        }
        List<Event> real = toasted.stream().filter(event -> event.id() != 0).toList();
        assertEquals(CommanderEvents.TOASTS_PER_ROUND, real.size());
        Event more = toasted.get(toasted.size() - 1);
        assertEquals(0, more.id(), "the rest are one merged toast");
        assertTrue(more.text().startsWith("3 "), more.text());
        assertEquals(6, events.listed().size(), "every one is listed all the same");
        // a new round has its budget again
        raise(Type.UNIT_DESTROYED, 9, 5);
        assertEquals(9, toasted.get(toasted.size() - 1).unitIds().get(0));
    }

    @Test
    void eachKindCanBeSetToLogToastOrPause() {
        events.setPolicy(Type.UNIT_DESTROYED, Policy.LOG);
        raise(Type.UNIT_DESTROYED, 1, 1);
        assertTrue(toasted.isEmpty());
        events.setPolicy(Type.NEW_CONTACT, Policy.AUTO_PAUSE);
        raise(Type.NEW_CONTACT, 2, 1);
        assertEquals(1, paused.size());
        assertEquals(1, toasted.size(), "pausing toasts too");
        assertEquals(Policy.TOAST, events.policyOf(Type.UNIT_CRIPPLED), "the others keep their default");
    }

    @Test
    void theNextAlertKeyCyclesThroughTheOpenAlertsWithUnits() {
        Event first = raise(Type.UNIT_DESTROYED, 1, 1);
        Event second = raise(Type.NEW_CONTACT, 2, 1);
        events.raise(Type.CANNOT_COMPLY, List.of(), "no unit", null, 1, GamePhase.MOVEMENT);
        assertEquals(first.id(), AlertMarkers.next(events.open(), null).id());
        assertEquals(second.id(), AlertMarkers.next(events.open(), first.id()).id());
        assertEquals(first.id(), AlertMarkers.next(events.open(), second.id()).id());
        events.acknowledgeAll();
        assertNull(AlertMarkers.next(events.open(), null));
    }

    @Test
    void marksFlashAtAboutTwoHertzAndEdgeArrowsStayOnTheScreen() {
        assertTrue(AlertMarkers.isLit(0));
        assertFalse(AlertMarkers.isLit(AlertMarkers.FLASH_MILLIS / 2));
        assertTrue(AlertMarkers.isLit(AlertMarkers.FLASH_MILLIS));
        assertEquals(500, AlertMarkers.FLASH_MILLIS, 0, "one on-and-off every half second: 2 Hz");
        Point2D.Double edge = AlertMarkers.edgePoint(new Point2D.Double(500, 300), new Point2D.Double(2500, 300), 30,
              1000, 600);
        assertEquals(970, edge.x, 1e-6);
        assertEquals(300, edge.y, 1e-6);
    }

    @Test
    void theGameRaisesEventsForTheSidesUnitsAndForContactsOnly() {
        CommanderTestGame test = new CommanderTestGame();
        test.game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        Entity own = test.mek(1, test.blue, "0805");
        Entity enemy = test.mek(2, test.red, "0812");
        Entity hidden = test.mek(3, test.red, "1515");
        test.game.setCurrentRound(1);
        TrackStore tracks = new TrackStore(() -> test.game, () -> test.commander, test.side, unit -> Optional.of(own),
              hex -> false, () -> 3);
        EventClassifier classifier = new EventClassifier(() -> test.game, test.side, unit -> UnitOrders.NONE,
              tracks, events);
        tracks.refresh();
        classifier.update();
        assertTrue(events.listed().isEmpty(), "the first look only learns the state");
        enemy.setWhoCanSee(new Vector<>(List.of(test.commander)));
        own.heat = EventClassifier.SHUTDOWN_HEAT;
        tracks.refresh();
        classifier.update();
        List<Type> kinds = events.listed().stream().map(Event::type).toList();
        assertTrue(kinds.contains(Type.NEW_CONTACT), kinds.toString());
        assertTrue(kinds.contains(Type.SHUTDOWN_RISK), kinds.toString());
        assertTrue(events.listed().stream().noneMatch(event -> event.unitIds().contains(hidden.getId())
              || event.text().contains(hidden.getShortName())), "nothing of the enemy never detected");
        own.setDestroyed(true);
        classifier.update();
        assertEquals(Type.UNIT_DESTROYED, events.listed().get(0).type());
        assertEquals(List.of(1), events.listed().get(0).unitIds());
    }
}
