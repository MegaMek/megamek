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
package megamek.server.totalWarfare;

import java.util.Enumeration;
import java.util.List;
import java.util.Vector;

import megamek.common.TargetRollModifier;
import megamek.common.game.Game;
import megamek.common.rolls.PilotingRollData;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;

/**
 * The Advanced Atmospheric Control Rolls rule (SO:AAR p.85). A unit in atmosphere makes one control roll in a turn in
 * which it takes an Avionics or Control critical hit or a hit over a Damage Threshold, however many of those happen.
 * The rule changes when a roll is made, not its modifiers.
 */
final class AtmosphericControlRolls {
    private static final MMLogger LOGGER = MMLogger.create(AtmosphericControlRolls.class);

    private AtmosphericControlRolls() {}

    /**
     * Collects a unit's pending control rolls for the End Phase, merging the triggers that are a single roll per turn
     * under this rule, and adds every roll's modifiers to the unit's control roll.
     *
     * @param game    the game
     * @param entity  the unit whose pending rolls are being processed
     * @param rolls   the list the rolls to make are added to
     * @param reasons the text giving the reasons for the rolls
     * @param target  the unit's control roll, which receives the modifiers of the pending rolls
     */
    static void collect(Game game, Entity entity, Vector<PilotingRollData> rolls, StringBuilder reasons,
          PilotingRollData target) {
        // The triggers are combined here, in the End Phase, because the rolls are queued one at a time through the
        // round, before it is known how many critical hits or threshold hits the unit will take.
        PilotingRollData atmosphericControlRoll = null;
        int mergedTriggers = 0;
        for (Enumeration<PilotingRollData> pending = game.getControlRolls(); pending.hasMoreElements(); ) {
            PilotingRollData pendingRoll = pending.nextElement();
            if (pendingRoll.getEntityId() != entity.getId()) {
                continue;
            }
            if (isAtmosphericControlTrigger(pendingRoll)) {
                mergedTriggers++;
                appendMergedTrigger(target, pendingRoll);
                if (atmosphericControlRoll == null) {
                    atmosphericControlRoll = pendingRoll;
                } else {
                    // Add this trigger to the reasons of the one merged roll instead of adding another roll
                    addReason(reasons, pendingRoll);
                }
            } else {
                // Not a trigger of this rule, so it is rolled as normal
                rolls.addElement(pendingRoll);
                addReason(reasons, pendingRoll);
                target.append(pendingRoll);
            }
        }
        if (atmosphericControlRoll != null) {
            rolls.addElement(atmosphericControlRoll);
            addReason(reasons, atmosphericControlRoll);
        }
        if (!rolls.isEmpty()) {
            LOGGER.debug("[AtmosphericControl] {}: {} roll(s) to make, {} atmospheric trigger(s) found, target {} ({})",
                  entity.getShortName(), rolls.size(), mergedTriggers, target.getValueAsString(), target.getDesc());
        }
    }

    private static void addReason(StringBuilder reasons, PilotingRollData pendingRoll) {
        if (!reasons.isEmpty()) {
            reasons.append("; ");
        }
        reasons.append(pendingRoll.getPlainDesc());
    }

    /**
     * @return {@code true} if the pending roll is one of the triggers that Advanced Atmospheric Control Rolls merges
     *       into a single roll per turn: a Damage Threshold hit, an Avionics hit or a Control critical hit
     */
    private static boolean isAtmosphericControlTrigger(PilotingRollData pendingRoll) {
        String description = pendingRoll.getDesc();
        return description.contains("threshold")
              || description.contains("avionics hit")
              || description.contains("critical hit");
    }

    /**
     * Adds a merged trigger's modifiers to the single control roll. The trigger's own modifier always counts: the +1
     * for each fighter of a squadron that took a critical hit adds up (SO:AAR p.31). Any further modifier it carries
     * belongs to the unit (the Easy to Pilot quirk), so it counts once however many triggers carry it.
     */
    private static void appendMergedTrigger(PilotingRollData target, PilotingRollData trigger) {
        List<TargetRollModifier> triggerModifiers = trigger.getModifiers();
        for (int index = 0; index < triggerModifiers.size(); index++) {
            TargetRollModifier triggerModifier = triggerModifiers.get(index);
            if ((index == 0) || !hasModifier(target, triggerModifier.getDesc())) {
                target.addModifier(triggerModifier);
            }
        }
    }

    private static boolean hasModifier(PilotingRollData roll, String description) {
        for (TargetRollModifier existing : roll.getModifiers()) {
            if (existing.getDesc().equals(description)) {
                return true;
            }
        }
        return false;
    }
}
