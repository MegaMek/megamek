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

import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import jakarta.annotation.Nullable;
import megamek.client.ui.util.CommandAction;
import megamek.client.ui.util.KeyCommandBind;
import megamek.client.ui.util.MegaMekController;

/**
 * The Commander window's keys, all bound through {@link KeyCommandBind} so players can change them in the settings:
 * arrows pan the map, Esc clears the selection, Ctrl (or Cmd) and a number save the selection as a group, the number
 * selects it again and a quick second press centers the map on it.
 *
 * <p>No key acts while the player types in a text field, or while the window is not the active one.</p>
 */
public final class CommanderKeyBinds {

    /** Two presses of a group key this close together, in milliseconds, center the map on the group. */
    static final long DOUBLE_TAP_MILLIS = 400;
    /** How far one arrow key step pans the map, in panel pixels. */
    static final int PAN_STEP = 24;

    /**
     * What the keys do; the Commander window supplies it.
     */
    public interface Actions {
        void pan(int deltaX, int deltaY);

        void clearSelection();

        void saveGroup(int number);

        void selectGroup(int number);

        void addGroup(int number);

        void centerOnGroup(int number);

        /**
         * @param command a command from the command card, given by its key
         */
        default void command(CardCommand command) {}

        /**
         * @param held {@code true} when the enemy threat key goes down, {@code false} when it comes up
         */
        default void showThreat(boolean held) {}

        /** Switches the range bands of the player's own units on or off. */
        default void toggleOwnRanges() {}

        /**
         * @param held {@code true} when the measuring key goes down, {@code false} when it comes up
         */
        default void measure(boolean held) {}

        /** Shows or hides the colour key. */
        default void toggleColourKey() {}

        /** Jumps to the next open alert. */
        default void nextAlert() {}

        /** Explains why the selected unit does what it does. */
        default void why() {}

        /** Steps the declutter level: Full, Default, Overview. */
        default void declutter() {}

        /** Sends the staged orders. */
        default void go() {}

        /** Hides or shows the readouts, rulers and lists over the map. */
        default void hideHud() {}
    }

    private final Actions actions;
    private final BooleanSupplier isWindowActive;
    private final LongSupplier clock;
    private int lastGroupPressed = -1;
    private long lastGroupPressTime = Long.MIN_VALUE / 2;

    /**
     * @param actions        what the keys do
     * @param isWindowActive {@code true} while the Commander window is the active window
     * @param clock          the time in milliseconds
     */
    public CommanderKeyBinds(Actions actions, BooleanSupplier isWindowActive, LongSupplier clock) {
        this.actions = actions;
        this.isWindowActive = isWindowActive;
        this.clock = clock;
    }

    /**
     * Registers the keys with the controller that dispatches key binds.
     */
    public void register(MegaMekController controller) {
        controller.registerCommandAction(KeyCommandBind.COMMANDER_PAN_UP.cmd, action(() -> actions.pan(0, PAN_STEP)));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_PAN_DOWN.cmd,
              action(() -> actions.pan(0, -PAN_STEP)));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_PAN_LEFT.cmd,
              action(() -> actions.pan(PAN_STEP, 0)));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_PAN_RIGHT.cmd,
              action(() -> actions.pan(-PAN_STEP, 0)));
        controller.registerCommandAction(KeyCommandBind.CANCEL.cmd, action(actions::clearSelection));
        for (CardCommand command : CardCommand.values()) {
            controller.registerCommandAction(command.bind().cmd, action(() -> actions.command(command)));
        }
        // the threat shows while its key is held: on when it goes down, off when it comes up
        controller.registerCommandAction(KeyCommandBind.COMMANDER_THREAT.cmd, action(() -> actions.showThreat(true),
              () -> actions.showThreat(false)));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_OWN_RANGES.cmd, action(actions::toggleOwnRanges));
        // the measuring line shows while its key is held
        controller.registerCommandAction(KeyCommandBind.COMMANDER_MEASURE.cmd, action(() -> actions.measure(true),
              () -> actions.measure(false)));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_COLOUR_KEY.cmd, action(actions::toggleColourKey));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_NEXT_ALERT.cmd, action(actions::nextAlert));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_WHY.cmd, action(actions::why));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_DECLUTTER.cmd, action(actions::declutter));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_GO.cmd, action(actions::go));
        controller.registerCommandAction(KeyCommandBind.COMMANDER_HIDE_HUD.cmd, action(actions::hideHud));
        for (int number = UnitGroups.FIRST_GROUP; number <= UnitGroups.LAST_GROUP; number++) {
            int group = number;
            controller.registerCommandAction(KeyCommandBind.commanderGroup(group).cmd,
                  action(() -> groupPressed(group)));
            IntConsumer save = actions::saveGroup;
            controller.registerCommandAction(KeyCommandBind.commanderSaveGroup(group, false).cmd,
                  action(() -> save.accept(group)));
            controller.registerCommandAction(KeyCommandBind.commanderSaveGroup(group, true).cmd,
                  action(() -> save.accept(group)));
            controller.registerCommandAction(KeyCommandBind.commanderAddGroup(group).cmd,
                  action(() -> actions.addGroup(group)));
        }
    }

    /**
     * A group key was pressed: select the group, and center on it when it is the second press in a row.
     */
    void groupPressed(int number) {
        long now = clock.getAsLong();
        boolean isDoubleTap = (number == lastGroupPressed) && ((now - lastGroupPressTime) <= DOUBLE_TAP_MILLIS);
        actions.selectGroup(number);
        if (isDoubleTap) {
            actions.centerOnGroup(number);
            lastGroupPressed = -1;
        } else {
            lastGroupPressed = number;
            lastGroupPressTime = now;
        }
    }

    /**
     * @return {@code true} when the keys may act: the window is active and the player is not typing
     */
    boolean shouldAct() {
        if (!isWindowActive.getAsBoolean()) {
            return false;
        }
        Component focused = keySource();
        return !(focused instanceof JTextComponent textComponent) || !textComponent.isEditable();
    }

    /**
     * @return the component the key being handled was typed into - the focus owner, as the keyboard focus manager
     *       sends it there - or, with no key being handled, the focus owner
     */
    public static Component keySource() {
        if ((java.awt.EventQueue.getCurrentEvent() instanceof java.awt.event.KeyEvent key)
              && (key.getComponent() != null)) {
            return key.getComponent();
        }
        return KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
    }

    /**
     * @param window a window
     * @return {@code true} when the key being handled was typed in the window - or, with no key being handled, while
     *       the window is active
     */
    public static boolean isKeyFor(java.awt.Window window) {
        if ((java.awt.EventQueue.getCurrentEvent() instanceof java.awt.event.KeyEvent key)
              && (key.getComponent() != null)) {
            Component source = key.getComponent();
            return (source == window) || (javax.swing.SwingUtilities.getWindowAncestor(source) == window);
        }
        return window.isActive();
    }

    private CommandAction action(Runnable performer) {
        return action(performer, null);
    }

    private CommandAction action(Runnable performer, @Nullable Runnable release) {
        return new CommandAction() {
            @Override
            public boolean shouldReceiveAction() {
                return shouldAct();
            }

            @Override
            public void performAction() {
                // a held arrow key repeats from the controller's timer thread; the map lives on the EDT
                if (SwingUtilities.isEventDispatchThread()) {
                    performer.run();
                } else {
                    SwingUtilities.invokeLater(performer);
                }
            }

            @Override
            public void releaseAction() {
                if (release != null) {
                    SwingUtilities.invokeLater(release);
                }
            }
        };
    }
}
