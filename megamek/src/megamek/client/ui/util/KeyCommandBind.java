/*
 * Copyright (c) 2000-2002 Ben Mazur (bmazur@sev.org)
 * Copyright (c) 2013 Nicholas Walczak (walczak@cs.umn.edu)
 * Copyright (C) 2014-2027 The MegaMek Team. All Rights Reserved.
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

package megamek.client.ui.util;

import static java.awt.event.KeyEvent.*;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.KeyStroke;

/**
 * This enum is a collection of commands that can be bound to a particular key.
 *
 * @author arlith
 */
public enum KeyCommandBind {

    SCROLL_NORTH("scrollN", true, VK_W),
    SCROLL_SOUTH("scrollS", true, VK_S),
    SCROLL_EAST("scrollE", true, VK_D),
    SCROLL_WEST("scrollW", true, VK_A),
    // Activates chat box
    TOGGLE_CHAT("toggleChat", VK_ENTER),
    // Activates chat box and adds the command character (/)
    TOGGLE_CHAT_CMD("toggleChatCmd", VK_SLASH),
    DEPLOY_TURN_UNIT("deployTurnUnit", VK_T, SHIFT_DOWN_MASK),
    // Move one hex forward
    MOVE_STEP_FORWARD("moveStepForward", VK_W, SHIFT_DOWN_MASK),
    // Move one hex backward (back up)
    MOVE_STEP_BACKWARD("moveStepBackward", VK_S, SHIFT_DOWN_MASK),
    // Change facing one hex side to the left
    TURN_LEFT("turnLeft", VK_A, SHIFT_DOWN_MASK),
    // Change facing one hex side to the right
    TURN_RIGHT("turnRight", VK_D, SHIFT_DOWN_MASK),
    // Change facing one hex side to the left
    TWIST_LEFT("twistLeft", VK_A, SHIFT_DOWN_MASK),
    // Change facing one hex side to the right
    TWIST_RIGHT("twistRight", VK_D, SHIFT_DOWN_MASK),
    // Fire the currently selected weapon
    FIRE("fire", VK_F),
    NEXT_WEAPON("nextWeapon", VK_DOWN),
    PREV_WEAPON("prevWeapon", VK_UP),
    NEXT_UNIT("nextUnit", VK_TAB),
    PREV_UNIT("prevUnit", VK_TAB, SHIFT_DOWN_MASK),
    NEXT_TARGET("nextTarget", VK_RIGHT),
    PREV_TARGET("prevTarget", VK_LEFT),
    NEXT_TARGET_VALID("nextTargetValid", VK_RIGHT, SHIFT_DOWN_MASK),
    PREV_TARGET_VALID("prevTargetValid", VK_LEFT, SHIFT_DOWN_MASK),
    NEXT_TARGET_NO_ALLIES("nextTargetNoAllies", VK_RIGHT, CTRL_DOWN_MASK),
    PREV_TARGET_NO_ALLIES("prevTargetNoAllies", VK_LEFT, CTRL_DOWN_MASK),
    NEXT_TARGET_VALID_NO_ALLIES("nextTargetValidNoAllies", VK_RIGHT, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    PREV_TARGET_VALID_NO_ALLIES("prevTargetValidNoAllies", VK_LEFT, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    PHYS_PUNCH("physPunch", VK_P),
    PHYS_KICK("physKick", VK_K),
    PHYS_PUSH("physPush", VK_P, SHIFT_DOWN_MASK),
    // Changes unit display to view acting unit and sets current viewed unit as target
    VIEW_ACTING_UNIT("viewActingUnit", VK_V),
    // Remove the last move step or the last added weapon fire
    UNDO_LAST_STEP("undoLastStep", VK_BACK_SPACE),
    // General Undo and Redo, e.g. for the Board Editor
    UNDO("undo", VK_Z, CTRL_DOWN_MASK),
    REDO("redo", VK_Y, CTRL_DOWN_MASK),
    /** Center on the currently selected unit. */
    CENTER_ON_SELECTED("centerOnSelected", VK_SPACE),
    AUTO_ARTY_DEPLOYMENT_ZONE("autoArtyDeployZone", VK_Z, SHIFT_DOWN_MASK),
    /** Used to cancel moves/fires/chatterbox */
    CANCEL("cancel", false, VK_ESCAPE, 0, true),
    DONE("done", false, VK_ENTER, CTRL_DOWN_MASK, true),
    DONE_NO_ACTION("doneNoAction", false, VK_ENTER, CTRL_DOWN_MASK | SHIFT_DOWN_MASK, true),
    // Used to select the tab in the unit display
    UD_GENERAL("udGeneral", VK_F1),
    UD_PILOT("udPilot", VK_F2),
    UD_ARMOR("udArmor", VK_F3),
    UD_WEAPONS("udWeapons", VK_F4),
    UD_SYSTEMS("udSystems", VK_F5),
    UD_EXTRAS("udExtras", VK_F6),
    /** Toggles between Jumping and Walk/Run, also acts as a reset when a unit cannot jump */
    TOGGLE_MOVE_MODE("toggleJump", VK_J),
    MOVE_BACKUP("moveBackUp", VK_B),
    MOVE_GO_PRONE("moveGoProne", VK_P),
    MOVE_GETUP("moveGetUp", VK_U),
    TOGGLE_CONVERSION_MODE("toggleConversion", VK_M),
    PREV_MODE("prevMode", VK_KP_DOWN),
    NEXT_MODE("nextMode", VK_KP_UP),
    // Called shots (TacOps). The direction keys map onto the called locations; pressing the direction that is
    // already selected clears the called shot back to none.
    CALLED_SHOT_HIGH("calledShotHigh", VK_UP, ALT_DOWN_MASK),
    CALLED_SHOT_LOW("calledShotLow", VK_DOWN, ALT_DOWN_MASK),
    CALLED_SHOT_LEFT("calledShotLeft", VK_LEFT, ALT_DOWN_MASK),
    CALLED_SHOT_RIGHT("calledShotRight", VK_RIGHT, ALT_DOWN_MASK),
    PAUSE("pause", VK_P, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    UNPAUSE("unpause", VK_P, CTRL_DOWN_MASK | ALT_DOWN_MASK),
    REPORT_KEY_NEXT("reportKeyNext", VK_N),
    REPORT_KEY_PREV("reportKeyPrev", VK_N, SHIFT_DOWN_MASK),
    REPORT_KEY_SELECT_NEXT("reportKeySelNext", VK_N, CTRL_DOWN_MASK),
    REPORT_KEY_SELECT_PREVIOUS("reportKeySelPrev", VK_N, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    REPORT_FILTER_KEY_SELECT_NEXT("reportFilterKeySelNext", VK_F, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    REPORT_KEY_FILTER("reportFilterKey", VK_F, SHIFT_DOWN_MASK),

    // --------- The Commander window, which plays like a real-time strategy game
    /**
     * Pans the Commander map; arrow keys by default. Each press pans a step at once; held down, the keyboard's own
     * repeat keeps it panning.
     */
    COMMANDER_PAN_UP("commanderPanUp", VK_UP),
    COMMANDER_PAN_DOWN("commanderPanDown", VK_DOWN),
    COMMANDER_PAN_LEFT("commanderPanLeft", VK_LEFT),
    COMMANDER_PAN_RIGHT("commanderPanRight", VK_RIGHT),
    /** Selects a saved unit group in the Commander window; pressed twice quickly, centers the map on it. */
    COMMANDER_GROUP_1("commanderGroup1", VK_1),
    COMMANDER_GROUP_2("commanderGroup2", VK_2),
    COMMANDER_GROUP_3("commanderGroup3", VK_3),
    COMMANDER_GROUP_4("commanderGroup4", VK_4),
    COMMANDER_GROUP_5("commanderGroup5", VK_5),
    COMMANDER_GROUP_6("commanderGroup6", VK_6),
    COMMANDER_GROUP_7("commanderGroup7", VK_7),
    COMMANDER_GROUP_8("commanderGroup8", VK_8),
    COMMANDER_GROUP_9("commanderGroup9", VK_9),
    /** Saves the selection as a unit group in the Commander window: Ctrl+number. */
    COMMANDER_SAVE_GROUP_1("commanderSaveGroup1", VK_1, CTRL_DOWN_MASK),
    COMMANDER_SAVE_GROUP_2("commanderSaveGroup2", VK_2, CTRL_DOWN_MASK),
    COMMANDER_SAVE_GROUP_3("commanderSaveGroup3", VK_3, CTRL_DOWN_MASK),
    COMMANDER_SAVE_GROUP_4("commanderSaveGroup4", VK_4, CTRL_DOWN_MASK),
    COMMANDER_SAVE_GROUP_5("commanderSaveGroup5", VK_5, CTRL_DOWN_MASK),
    COMMANDER_SAVE_GROUP_6("commanderSaveGroup6", VK_6, CTRL_DOWN_MASK),
    COMMANDER_SAVE_GROUP_7("commanderSaveGroup7", VK_7, CTRL_DOWN_MASK),
    COMMANDER_SAVE_GROUP_8("commanderSaveGroup8", VK_8, CTRL_DOWN_MASK),
    COMMANDER_SAVE_GROUP_9("commanderSaveGroup9", VK_9, CTRL_DOWN_MASK),
    /** Saves the selection as a unit group with Cmd+number, the Mac's way of saying Ctrl+number. */
    COMMANDER_SAVE_GROUP_CMD_1("commanderSaveGroupCmd1", VK_1, META_DOWN_MASK),
    COMMANDER_SAVE_GROUP_CMD_2("commanderSaveGroupCmd2", VK_2, META_DOWN_MASK),
    COMMANDER_SAVE_GROUP_CMD_3("commanderSaveGroupCmd3", VK_3, META_DOWN_MASK),
    COMMANDER_SAVE_GROUP_CMD_4("commanderSaveGroupCmd4", VK_4, META_DOWN_MASK),
    COMMANDER_SAVE_GROUP_CMD_5("commanderSaveGroupCmd5", VK_5, META_DOWN_MASK),
    COMMANDER_SAVE_GROUP_CMD_6("commanderSaveGroupCmd6", VK_6, META_DOWN_MASK),
    COMMANDER_SAVE_GROUP_CMD_7("commanderSaveGroupCmd7", VK_7, META_DOWN_MASK),
    COMMANDER_SAVE_GROUP_CMD_8("commanderSaveGroupCmd8", VK_8, META_DOWN_MASK),
    COMMANDER_SAVE_GROUP_CMD_9("commanderSaveGroupCmd9", VK_9, META_DOWN_MASK),
    /** Commander window: the next left click moves the selected units there, as a right click does. */
    COMMANDER_MOVE_MODE("commanderMoveMode", VK_M),
    /** Commander window: the next left click on an enemy orders the selected units to attack it. */
    COMMANDER_ATTACK_MODE("commanderAttackMode", VK_A),
    /**
     * Commander window: the next left click on an enemy orders the selected units to fire at it on the move, keeping
     * their routes.
     */
    COMMANDER_FIRE_ON_MOVE_MODE("commanderFireOnMoveMode", VK_A, SHIFT_DOWN_MASK),
    /** Commander window: the selected units hold where they stand. */
    COMMANDER_HOLD("commanderHold", VK_H),
    /** Commander window: the selected units drop their orders. */
    COMMANDER_STOP("commanderStop", VK_S),
    /** Commander window: held units carry on with their routes. */
    COMMANDER_RESUME("commanderResume", VK_R),
    /** Commander window: opens the formation menu for the selected units. */
    COMMANDER_FORMATION("commanderFormation", VK_F),
    /** Commander window: centres the map on the selected units. */
    COMMANDER_CENTER("commanderCenter", VK_C),
    /** Commander window: the unit readout steps to the next unit in the same hex. */
    COMMANDER_NEXT_IN_HEX("commanderNextInHex", VK_TAB),
    /** Commander window: while held, the map shows what the seen enemies can hit. */
    COMMANDER_THREAT("commanderThreat", VK_T),
    /** Commander window: switches the range bands of the player's own units on and off. */
    COMMANDER_OWN_RANGES("commanderOwnRanges", VK_Y),
    /** Commander window: measures range and bearing from the hex under the mouse while held. */
    COMMANDER_MEASURE("commanderMeasure", VK_Q),
    /** Commander window: shows or hides the colour key. */
    COMMANDER_COLOUR_KEY("commanderColourKey", VK_K),
    /** Commander window: jumps to the next open alert. */
    COMMANDER_NEXT_ALERT("commanderNextAlert", VK_N),
    /** Commander window: explains why the selected unit does what it does. */
    COMMANDER_WHY("commanderWhy", VK_W),
    /** Commander window: steps the declutter level, Full, Default, Overview. */
    COMMANDER_DECLUTTER("commanderDeclutter", VK_D),
    /** Commander window: sends the staged orders. */
    COMMANDER_GO("commanderGo", VK_G),
    /** Commander window: hides or shows the readouts, rulers and lists over the map. */
    COMMANDER_HIDE_HUD("commanderHideHud", VK_BACK_SLASH),
    /** Adds a unit group to the selection in the Commander window: Shift+number. */
    COMMANDER_ADD_GROUP_1("commanderAddGroup1", VK_1, SHIFT_DOWN_MASK),
    COMMANDER_ADD_GROUP_2("commanderAddGroup2", VK_2, SHIFT_DOWN_MASK),
    COMMANDER_ADD_GROUP_3("commanderAddGroup3", VK_3, SHIFT_DOWN_MASK),
    COMMANDER_ADD_GROUP_4("commanderAddGroup4", VK_4, SHIFT_DOWN_MASK),
    COMMANDER_ADD_GROUP_5("commanderAddGroup5", VK_5, SHIFT_DOWN_MASK),
    COMMANDER_ADD_GROUP_6("commanderAddGroup6", VK_6, SHIFT_DOWN_MASK),
    COMMANDER_ADD_GROUP_7("commanderAddGroup7", VK_7, SHIFT_DOWN_MASK),
    COMMANDER_ADD_GROUP_8("commanderAddGroup8", VK_8, SHIFT_DOWN_MASK),
    COMMANDER_ADD_GROUP_9("commanderAddGroup9", VK_9, SHIFT_DOWN_MASK),

    // --------- The following binds are used by the CommonMenuBar:
    // Toggles isometric view on/off
    TOGGLE_ISO(true, "toggleIso", VK_T),
    MOVE_ENVELOPE(true, "movementEnvelope", VK_Q, CTRL_DOWN_MASK),
    FIELD_FIRE(true, "fieldOfFire", VK_R),
    DRAW_LABELS(true, "toggleDrawLabels", VK_B, CTRL_DOWN_MASK),
    HEX_COORDS(true, "toggleHexCoords", VK_G, CTRL_DOWN_MASK),
    MINIMAP(true, "toggleMinimap", VK_M, CTRL_DOWN_MASK),
    LOS_SETTING(true, "viewLosSetting", VK_L),
    UNIT_DISPLAY(true, "toggleUnitDisplay", VK_D, CTRL_DOWN_MASK),
    UNIT_OVERVIEW(true, "toggleUnitOverview", VK_U, CTRL_DOWN_MASK),
    KEY_BINDS(true, "toggleKeybinds", VK_K, CTRL_DOWN_MASK),
    PLANETARY_CONDITIONS(true, "togglePlanetaryConditions", VK_P, CTRL_DOWN_MASK),
    TURN_DETAILS(true, "toggleTurnDetails", VK_T, CTRL_DOWN_MASK),
    CLIENT_SETTINGS(true, "clientSettings", VK_C, ALT_DOWN_MASK),
    INC_GUI_SCALE(true, "incGuiScale", VK_ADD, CTRL_DOWN_MASK),
    DEC_GUI_SCALE(true, "decGuiScale", VK_SUBTRACT, CTRL_DOWN_MASK),
    ROUND_REPORT(true, "roundReport", VK_R, CTRL_DOWN_MASK),
    ZOOM_IN(true, "zoomIn", VK_ADD),
    ZOOM_OUT(true, "zoomOut", VK_SUBTRACT),
    ZOOM_OVERVIEW_TOGGLE(true, "zoomOverviewToggle", VK_Z),
    QUICK_LOAD(true, "quickLoad", VK_L, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    QUICK_SAVE(true, "quickSave", VK_S, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    LOCAL_LOAD(true, "localLoad", VK_L, CTRL_DOWN_MASK),
    LOCAL_SAVE(true, "localSave", VK_S, CTRL_DOWN_MASK),
    REPLACE_PLAYER(true, "replacePlayer", VK_R, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    MOD_ENVELOPE(true, "viewModEnvelope", VK_W, CTRL_DOWN_MASK),
    SENSOR_RANGE(true, "sensorRange", VK_C),
    UNDO_SINGLE_STEP("undoSingleStep", VK_BACK_SPACE, CTRL_DOWN_MASK),
    FORCE_DISPLAY(true, "toggleForceDisplay", VK_F, CTRL_DOWN_MASK),
    EXTEND_TURN_TIMER("extendTurnTimer", VK_F4, CTRL_DOWN_MASK),
    BOT_COMMANDS(true, "toggleBotCommandsDisplay", VK_G, CTRL_DOWN_MASK | SHIFT_DOWN_MASK),
    FOV_SPOTTING(true, "toggleFovSpotting", VK_O, CTRL_DOWN_MASK),
    /** Toggles the objective overlays: control zone outlines and the scheme word on each flag. */
    SHOW_OBJECTS(true, "toggleShowObjects", VK_O);

    /** The command associated with this binding. */
    public String cmd;

    /** Defines the keycode for the command, e.g. KeyEvent.VK_X. */
    public int key;
    public int keyDefault;

    /** Modifiers to the key code, such as InputEvent.CTRL_DOWN_MASK. */
    public int modifiers;
    public int modifiersDefault;

    /**
     * Defines if an action is exclusive, which means that only one CommandAction will be performed for each key press.
     * The CommandAction that is performed will be the first one encountered. Exclusive binds can't share their key with
     * other binds.
     */
    public boolean isExclusive;

    /**
     * For a repeatable bind, when the key is pressed the action will be added to a timer and repeated until the key is
     * released.
     */
    public boolean isRepeatable;

    /**
     * When true, this keybind is used by the CommonMenuBar. Binding it with the MegaMekController like the other
     * keybinds is not necessary (and will not work, as the command will not be recognized in this way).
     */
    public boolean isMenuBar = false;

    KeyCommandBind(String command, int keyCode) {
        this(command, false, keyCode, 0, false);
    }

    KeyCommandBind(String command, int keyCode, int modifier) {
        this(command, false, keyCode, modifier, false);
    }

    KeyCommandBind(String command, boolean repeatable, int keyCode) {
        this(command, repeatable, keyCode, 0, false);
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    KeyCommandBind(String command, boolean repeatable, int keyCode, int modifier) {
        this(command, repeatable, keyCode, modifier, false);
    }

    // CommonMenuBar keybinds - these are exclusive, as multiple menu items on the same key don't work
    KeyCommandBind(boolean inMenuBar, String command, int keyCode, int modifier) {
        this(command, false, keyCode, modifier, true);
        isMenuBar = inMenuBar;
    }

    KeyCommandBind(boolean inMenuBar, String command, int keyCode) {
        this(command, false, keyCode, 0, true);
        isMenuBar = inMenuBar;
    }

    KeyCommandBind(String command, boolean repeatable, int keyCode, int modifier, boolean exclusive) {
        cmd = command;
        key = keyCode;
        keyDefault = keyCode;
        modifiers = modifier;
        modifiersDefault = modifier;
        isRepeatable = repeatable;
        isExclusive = exclusive;
    }

    /**
     * Returns a list of binds using the given keycode and modifier. Only lists those that are not used by the
     * CommonMenuBar!
     */
    public static List<KeyCommandBind> getBindByKey(int keycode, int modifiers) {
        return Stream.of(values())
              .filter(bind -> !bind.isMenuBar)
              .filter(bind -> bind.key == keycode)
              .filter(bind -> bind.modifiers == modifiers)
              .collect(Collectors.toList());
    }

    /**
     * @param number a Commander unit group, 1 to 9
     *
     * @return the bind that selects it
     */
    public static KeyCommandBind commanderGroup(int number) {
        return valueOf("COMMANDER_GROUP_" + number);
    }

    /**
     * @param number a Commander unit group, 1 to 9
     * @param isCommandKey {@code true} for the Cmd-key bind, {@code false} for the Ctrl-key one
     *
     * @return the bind that saves the selection as that group
     */
    public static KeyCommandBind commanderSaveGroup(int number, boolean isCommandKey) {
        return valueOf((isCommandKey ? "COMMANDER_SAVE_GROUP_CMD_" : "COMMANDER_SAVE_GROUP_") + number);
    }

    /**
     * @param number a Commander unit group, 1 to 9
     *
     * @return the bind that adds that group to the selection
     */
    public static KeyCommandBind commanderAddGroup(int number) {
        return valueOf("COMMANDER_ADD_GROUP_" + number);
    }

    /** Returns the bind identified by the given cmd or null if there is no such bind. */
    public static KeyCommandBind getBindByCmd(String cmd) {
        return Stream.of(values()).filter(bind -> bind.cmd.equals(cmd)).findAny().orElse(null);
    }

    /** Returns a KeyStroke for a given KeyCommandBind. */
    public static KeyStroke keyStroke(KeyCommandBind bind) {
        return KeyStroke.getKeyStroke(bind.key, bind.modifiers);
    }

    /** returns formatted mod + key for display */
    public static String getDesc(KeyCommandBind k) {
        String mod = getModifiersExText(k.modifiers);
        String key = getKeyText(k.key);
        return (mod.isEmpty() ? "" : mod + "+") + key;
    }
}
