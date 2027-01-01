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

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The Ctrl+right-click menu: the orders for the spot under the cursor, each showing the click or key that gives it at
 * once, the same orders as the command card.
 */
class CommanderContextMenuTest {

    private final List<String> done = new ArrayList<>();
    private UnitSelection selection;
    private CommanderContextMenu menu;
    private Entity enemy;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        test.mek(2, test.blue, "0304");
        enemy = test.mek(9, test.red, "0310");
        selection = new UnitSelection();
        CommanderOrderSender sender = new CommanderOrderSender(command -> { }, () -> test.game, () -> test.commander,
              test.side, new CommanderLog(), (unit, hex) -> true, new AtomicLong(1_000)::get);
        menu = new CommanderContextMenu(selection, new CommanderFormationMenu(selection, sender),
              new CommanderContextMenu.Actions() {
                  @Override
                  public void moveHere(Coords hex, boolean addWaypoint) {
                      done.add((addWaypoint ? "waypoint " : "move ") + hex.getBoardNum());
                  }

                  @Override
                  public void attack(Entity target, boolean queue) {
                      done.add((queue ? "queue " : "attack ") + target.getId());
                  }

                  @Override
                  public void command(CardCommand command) {
                      done.add(command.name());
                  }
              });
    }

    private static JMenuItem entry(JPopupMenu popup, String name) {
        for (Component component : popup.getComponents()) {
            if (name.equals(component.getName())) {
                return (JMenuItem) component;
            }
        }
        return null;
    }

    @Test
    void overAnEnemyItOffersTheAttackAndTheMoveWithTheirShortcuts() {
        selection.replace(List.of(1, 2));

        JPopupMenu popup = menu.build(Coords.parseHexNumber("0310"), enemy);
        entry(popup, "context-attack").doClick();
        entry(popup, "context-fireOnMove").doClick();
        entry(popup, "context-move").doClick();
        entry(popup, "context-HOLD").doClick();

        assertEquals(List.of("attack 9", "queue 9", "move 0310", "HOLD"), done);
        assertTrue(entry(popup, "context-attack").getText().contains("right-click"), "teaches the shortcut");
        assertTrue(entry(popup, "context-HOLD").getText().contains("H"));
    }

    @Test
    void overOpenGroundItOffersTheMoveAndAWaypoint() {
        selection.replace(List.of(1));

        JPopupMenu popup = menu.build(Coords.parseHexNumber("0808"), null);
        entry(popup, "context-waypoint").doClick();

        assertEquals(List.of("waypoint 0808"), done);
        assertEquals(null, entry(popup, "context-attack"), "no attack without an enemy");
        JMenuItem formation = entry(popup, "context-formation");
        assertNotNull(formation);
        assertTrue(((JMenu) formation).getItemCount() >= 8, "the formation menu as a submenu");
    }

    @Test
    void withNothingSelectedTheOrdersAreGreyed() {
        JPopupMenu popup = menu.build(Coords.parseHexNumber("0808"), null);

        assertFalse(entry(popup, "context-move").isEnabled());
        assertFalse(entry(popup, "context-HOLD").isEnabled());
    }
}
