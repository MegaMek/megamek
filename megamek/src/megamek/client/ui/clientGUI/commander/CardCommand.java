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

import java.awt.event.KeyEvent;

import megamek.client.ui.Messages;
import megamek.client.ui.util.KeyCommandBind;

/**
 * The commands on the Commander window's command card, each with its key bind, so every command has a button and a
 * key and the button shows its key (Bycer's rule for strategy-game UI: every command a hotkey, every hotkey an icon).
 */
public enum CardCommand {
    MOVE(KeyCommandBind.COMMANDER_MOVE_MODE, "move"),
    ATTACK(KeyCommandBind.COMMANDER_ATTACK_MODE, "attack"),
    /** Not on the card: Attack with Shift, by its key or a Shift-click on Attack; fire on the move. */
    FIRE_ON_MOVE(KeyCommandBind.COMMANDER_FIRE_ON_MOVE_MODE, "fireOnMove"),
    HOLD(KeyCommandBind.COMMANDER_HOLD, "hold"),
    STOP(KeyCommandBind.COMMANDER_STOP, "stop"),
    RESUME(KeyCommandBind.COMMANDER_RESUME, "resume"),
    FORMATION(KeyCommandBind.COMMANDER_FORMATION, "formation"),
    CENTER(KeyCommandBind.COMMANDER_CENTER, "center"),
    /** Not on the card: steps the unit readout to the next unit in the same hex. */
    NEXT_IN_HEX(KeyCommandBind.COMMANDER_NEXT_IN_HEX, "nextInHex");

    private final KeyCommandBind bind;
    private final String key;

    CardCommand(KeyCommandBind bind, String key) {
        this.bind = bind;
        this.key = key;
    }

    /**
     * @return {@code true} if the command has a button on the card; the others have only their key
     */
    public boolean isOnCard() {
        return (this != NEXT_IN_HEX) && (this != FIRE_ON_MOVE);
    }

    /**
     * @return the key bind that gives this command; players can change it
     */
    public KeyCommandBind bind() {
        return bind;
    }

    /**
     * @return the key as the button shows it, from the bind as the player has it now
     */
    public String keyText() {
        return keyText(bind);
    }

    /**
     * @param bind a key bind
     *
     * @return its key as the keyboard names it, with any modifier, such as "Shift+T"
     */
    static String keyText(KeyCommandBind bind) {
        String modifiers = KeyEvent.getModifiersExText(bind.modifiers);
        String keyName = KeyEvent.getKeyText(bind.key);
        return modifiers.isEmpty() ? keyName : modifiers + "+" + keyName;
    }

    /**
     * @return the button's text, with its key
     */
    public String buttonText() {
        String name = (this == FORMATION) ? Messages.getString("Commander.formation.button")
              : Messages.getString("Commander.card." + key);
        return Messages.getString("Commander.card.label", name, keyText());
    }

    /**
     * @return the button's tooltip: what it does, with its key
     */
    public String tooltip() {
        return Messages.getString("Commander.card." + key + ".tooltip", keyText());
    }
}
