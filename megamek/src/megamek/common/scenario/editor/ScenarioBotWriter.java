/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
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
package megamek.common.scenario.editor;

import java.util.Locale;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import megamek.client.bot.AIType;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.client.bot.princess.CardinalEdge;


/**
 * Writes a bot's settings as the {@code bot:} block a V2 scenario file already reads: which bot runs the side and
 * how it behaves. Every setting is written, so the file does not depend on what a bot's defaults are.
 */
final class ScenarioBotWriter {

    private ScenarioBotWriter() {}

    /**
     * @param aiType   which bot runs the side
     * @param behavior how it behaves
     *
     * @return the {@code bot:} block
     */
    static ObjectNode botSettings(AIType aiType, BehaviorSettings behavior) {
        ObjectNode bot = JsonNodeFactory.instance.objectNode();
        bot.put("ai", aiType.name().toLowerCase(Locale.ROOT));
        bot.put("selfpreservation", behavior.getSelfPreservationIndex());
        bot.put("fallshame", behavior.getFallShameIndex());
        bot.put("hyperaggression", behavior.getHyperAggressionIndex());
        bot.put("mutualsupport", behavior.getMutualSupportIndex());
        bot.put("bravery", behavior.getBraveryIndex());
        bot.put("posture", behavior.getCombatPosture().name().toLowerCase(Locale.ROOT));
        bot.put("forcedwithdraw", behavior.isForcedWithdrawal());
        putEdge(bot, "withdrawto", behavior.getRetreatEdge());
        bot.put("flee", behavior.shouldAutoFlee());
        putEdge(bot, "fleeto", behavior.getDestinationEdge());
        return bot;
    }

    private static void putEdge(ObjectNode bot, String key, CardinalEdge edge) {
        if (edge != null) {
            bot.put(key, edge.name().toLowerCase(Locale.ROOT));
        }
    }
}
