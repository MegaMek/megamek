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

import megamek.client.ui.Messages;

/**
 * The bot's rules in plain words, for the commander: each rule that can decide a unit's move has a sentence, and a
 * class of deviation from the player's order - none (it follows the order), initiative (it chose to fight), forced (it
 * could not do as ordered), or override (it put the player's order aside). The raw rule ids stay in the debug Plan and
 * Reasoning view.
 */
public final class BotReasons {

    /** How a rule stands to the player's order. */
    public enum Deviation {
        /** It follows the order. */
        NONE,
        /** It chose to fight, as the contact rule lets it. */
        INITIATIVE,
        /** It could not do as ordered. */
        FORCED,
        /** It put the order aside: withdrawal, flight. */
        OVERRIDE;

        /** @return the class's name */
        public String displayName() {
            return Messages.getString("Commander.deviation." + name());
        }
    }

    private BotReasons() {}

    /**
     * @param rule   a rule id
     * @param detail what the rule made of it, or an empty text
     *
     * @return the rule's sentence, in plain words
     */
    public static String sentence(String rule, String detail) {
        // "EXIT_BY_EDGE over FORCED_WITHDRAWAL": the player's order, followed over the rule named after it
        if (rule.contains(" over ")) {
            return sentence(rule.substring(0, rule.indexOf(" over ")), detail);
        }
        String key = "Commander.reason." + rule;
        String text = Messages.getString(key);
        if (text.startsWith("!")) {
            return Messages.getString("Commander.reason.unknown", rule);
        }
        if ((rule.equals("PLAYER_WAYPOINT") || rule.equals("PLAYER_ROUTE")) && detail.contains("no reachable")) {
            return Messages.getString("Commander.reason.PLAYER_WAYPOINT.none");
        }
        return text;
    }

    /**
     * @param rule   a rule id
     * @param detail what the rule made of it
     *
     * @return how the rule stands to the player's order
     */
    public static Deviation deviationOf(String rule, String detail) {
        return switch (rule) {
            case "FORCED_WITHDRAWAL", "FLEE_ORDER", "GAMEMASTER_WITHDRAW" -> Deviation.OVERRIDE;
            case "UNDER_FIRE", "ESCORT_FIGHT" -> Deviation.INITIATIVE;
            case "INDUSTRIAL_WATER" -> Deviation.FORCED;
            // Princess names it a waypoint, CASPAR a route: either way, none of them can be reached
            case "PLAYER_WAYPOINT", "PLAYER_ROUTE" -> detail.contains("no reachable") ? Deviation.FORCED
                  : Deviation.NONE;
            default -> Deviation.NONE;
        };
    }

    /**
     * @param behavior the bot's behavior name for a unit, such as {@code Engaged}
     *
     * @return its stance in a few letters for the unit's badge, such as "ENG"
     */
    public static String stanceOf(String behavior) {
        String text = Messages.getString("Commander.stance." + behavior);
        return text.startsWith("!") ? behavior.substring(0, Math.min(3, behavior.length())).toUpperCase() : text;
    }
}
