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

import megamek.client.ui.clientGUI.commander.DisplayFilter.Kind;
import megamek.client.ui.clientGUI.commander.DisplayFilter.Layer;
import megamek.client.ui.clientGUI.commander.DisplayFilter.Level;
import megamek.client.ui.clientGUI.commander.DisplayFilter.Show;
import megamek.client.ui.clientGUI.commander.DisplayFilter.Side;
import megamek.common.equipment.EquipmentType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Decluttering: the levels, the layers, the slicer and the dimming of what a selection leaves out. */
class DeclutterTest {

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void oneKeyCyclesFullDefaultAndOverview() {
        DisplayFilter filter = new DisplayFilter();
        assertEquals(Level.DEFAULT, filter.getLevel());
        filter.cycleLevel();
        assertEquals(Level.OVERVIEW, filter.getLevel());
        filter.cycleLevel();
        assertEquals(Level.FULL, filter.getLevel());
        filter.cycleLevel();
        assertEquals(Level.DEFAULT, filter.getLevel());
    }

    @Test
    void eachLevelShowsLessThanTheOneBefore() {
        DisplayFilter filter = new DisplayFilter();
        filter.setLevel(Level.FULL);
        assertTrue(filter.labels(false) && filter.labelsAtAnyZoom() && filter.intent(false));
        filter.setLevel(Level.DEFAULT);
        assertTrue(filter.labels(false) && !filter.labelsAtAnyZoom() && filter.intent(false));
        filter.setLevel(Level.OVERVIEW);
        assertFalse(filter.labels(false), "only the selected are named");
        assertTrue(filter.labels(true));
        assertFalse(filter.intent(false));
        assertTrue(filter.intent(true));
        assertFalse(filter.shows(Layer.LEVELS), "no level numbers in the overview");
    }

    @Test
    void layersSwitchOffAndTheSlicerShowsEachSideAndKindAsChosen() {
        DisplayFilter filter = new DisplayFilter();
        int[] told = { 0 };
        filter.addListener(() -> told[0]++);
        filter.setShows(Layer.TRAILS, false);
        assertFalse(filter.shows(Layer.TRAILS));
        assertTrue(filter.shows(Layer.RANGES));
        assertEquals(Show.VISIBLE, filter.showOf(Side.ENEMY, Kind.VEHICLE));
        filter.setShow(Side.ENEMY, Kind.VEHICLE, Show.DOT);
        filter.setShow(Side.OWN, Kind.INFANTRY, Show.HIDDEN);
        assertEquals(Show.DOT, filter.showOf(Side.ENEMY, Kind.VEHICLE));
        assertEquals(Show.VISIBLE, filter.showOf(Side.OWN, Kind.VEHICLE), "each side on its own");
        assertEquals(Show.HIDDEN, filter.showOf(Side.OWN, Kind.INFANTRY));
        assertEquals(3, told[0]);
        CommanderTestGame test = new CommanderTestGame();
        assertEquals(Kind.MEK, Kind.of(test.mek(1, test.blue, "0505")));
    }

    @Test
    void aSelectionDimsEverythingElseToAThird() {
        assertEquals(1f, DisplayFilter.opacity(false, false));
        assertEquals(1f, DisplayFilter.opacity(true, true));
        assertEquals(0.33f, DisplayFilter.opacity(false, true), 0.01f);
    }

    @Test
    void theCodesWindowExplainsEveryCodeTheMapWritesAndEveryKey() {
        java.util.List<CodeBook.Section> sections = CodeBook.sections();
        java.util.Set<String> codes = new java.util.HashSet<>();
        for (CodeBook.Section section : sections) {
            for (CodeBook.Entry entry : section.entries()) {
                assertFalse(entry.meaning().startsWith("!") || entry.meaning().isBlank(), "explained: " + entry);
                assertFalse(entry.code().startsWith("!"), "named: " + entry);
                codes.add(entry.code());
            }
        }
        // every badge the map can write, every stance, every stage
        for (megamek.common.orders.UnitOrders given : java.util.List.of(megamek.common.orders.UnitOrders.NONE,
              megamek.common.orders.UnitOrders.NONE.withAttack(3),
              megamek.common.orders.UnitOrders.NONE.withRoute(java.util.List.of(new megamek.common.board.Coords(1,
                    1))))) {
            assertTrue(codes.contains(IntentPainter.badgeOf(given, java.util.Optional.empty())), given.toString());
        }
        for (String stance : java.util.List.of("Engaged", "MoveToContact", "MoveToDestination", "ForcedWithdrawal",
              "NoPathToDestination")) {
            assertTrue(codes.contains(BotReasons.stanceOf(stance)), stance);
        }
        for (OrderStatus.Stage stage : OrderStatus.Stage.values()) {
            assertTrue(codes.contains(stage.badge()), stage.name());
        }
        for (String glyph : java.util.List.of("M", "P", "V", "I", "BA", "A", "U", "?", "P1", "P2", "P3", "STALE",
              "HEX", "BRG", "LVL", "S", "M", "L", "E")) {
            assertTrue(codes.contains(glyph), glyph);
        }
        // the keys as they are bound now
        assertTrue(codes.contains(CardCommand.keyText(megamek.client.ui.util.KeyCommandBind.COMMANDER_WHY)));
        assertTrue(codes.contains(CardCommand.keyText(megamek.client.ui.util.KeyCommandBind.COMMANDER_DECLUTTER)));
        assertTrue(CommanderCodesDialog.html().contains("<table>"));
    }
}
