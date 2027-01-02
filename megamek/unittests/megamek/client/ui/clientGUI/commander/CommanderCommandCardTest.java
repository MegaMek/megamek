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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import megamek.common.equipment.EquipmentType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The command card: every command has its own changeable key and shows it, and Hold, Stop and Resume reach the
 * selected units as unit orders.
 */
class CommanderCommandCardTest {

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void everyCommandHasItsOwnKeyAndShowsIt() {
        Set<String> keys = new HashSet<>();
        for (CardCommand command : CardCommand.values()) {
            assertTrue(keys.add(command.bind().cmd), command + " has its own bind");
            assertTrue(command.buttonText().contains("[" + command.keyText() + "]"), command.buttonText());
            assertTrue(command.tooltip().contains(command.keyText()), command.tooltip());
        }
        assertEquals("Hold  [H]", CardCommand.HOLD.buttonText());
    }

    @Test
    void holdStopAndResumeReachTheSelectedUnits() {
        CommanderTestGame test = new CommanderTestGame();
        test.mek(1, test.blue, "0303");
        test.mek(2, test.blue, "0304");
        List<String> sent = new ArrayList<>();
        CommanderLog log = new CommanderLog();
        CommanderOrderSender sender = new CommanderOrderSender(sent::add, () -> test.game, () -> test.commander,
              test.side, log, (unit, hex) -> true, new AtomicLong(1_000)::get);

        sender.hold(List.of(1, 2));
        sender.resume(List.of(1));
        sender.stop(List.of(2));

        assertEquals(List.of("/unitOrder 1 HOLD_POSITION quiet=true", "/unitOrder 2 HOLD_POSITION quiet=true",
              "/unitOrder 1 RESUME quiet=true", "/unitOrder 2 STOP quiet=true"), sent);
        assertEquals(List.of("Hold: 2 unit(s) hold where they stand", "Resume: 1 unit(s) carry on",
              "Stop: 1 unit(s) dropped their orders"), log.getLines());
        assertTrue(sender.effectiveOrders(test.game.getEntity(2)).getRoute().isEmpty());
    }

    @Test
    void theCardHasAButtonForEveryCommand() {
        List<CardCommand> given = new ArrayList<>();
        CommanderCommandCard card = new CommanderCommandCard(given::add);

        List<CardCommand> onCard = new ArrayList<>();
        for (CardCommand command : CardCommand.values()) {
            if (command.isOnCard()) {
                card.button(command).doClick();
                onCard.add(command);
            }
        }

        assertEquals(onCard, given);
        assertEquals(null, card.button(CardCommand.NEXT_IN_HEX), "Tab has a key and no button");
        assertEquals("commanderFormationButton", card.button(CardCommand.FORMATION).getName());
    }

    @Test
    void shiftIsAttacksModifierFireOnTheMoveWithNoButtonOfItsOwn() {
        List<CardCommand> given = new ArrayList<>();
        CommanderCommandCard card = new CommanderCommandCard(given::add);
        assertEquals(null, card.button(CardCommand.FIRE_ON_MOVE), "no button: Shift on Attack gives it");
        // Shift+A: the keyboard writes Shift as the platform does, "Shift" or the Mac's arrow
        assertEquals(java.awt.event.KeyEvent.VK_A, CardCommand.FIRE_ON_MOVE.bind().key);
        assertEquals(java.awt.event.InputEvent.SHIFT_DOWN_MASK, CardCommand.FIRE_ON_MOVE.bind().modifiers);
        assertEquals(CardCommand.ATTACK.bind().key, CardCommand.FIRE_ON_MOVE.bind().key, "Attack's own key");

        javax.swing.AbstractButton attack = card.button(CardCommand.ATTACK);
        for (java.awt.event.ActionListener listener : attack.getActionListeners()) {
            listener.actionPerformed(new java.awt.event.ActionEvent(attack, java.awt.event.ActionEvent.ACTION_PERFORMED,
                  "", java.awt.event.ActionEvent.SHIFT_MASK));
            listener.actionPerformed(new java.awt.event.ActionEvent(attack, java.awt.event.ActionEvent.ACTION_PERFORMED,
                  "", 0));
        }

        assertEquals(List.of(CardCommand.FIRE_ON_MOVE, CardCommand.ATTACK), given,
              "a Shift-click on Attack fires on the move; a plain one attacks");
        assertTrue(CardCommand.ATTACK.tooltip().contains("Shift"), "Attack's tooltip tells of its modifier");
    }
}
