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

import java.util.Vector;

import megamek.common.Report;
import megamek.common.compute.Compute;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Aero;
import megamek.common.units.Entity;
import megamek.common.units.IAero;
import megamek.common.units.LandAirMek;
import megamek.logging.MMLogger;

/**
 * The Fatal Threshold roll of capital fighters (SO:AAR p.30). After each attacking unit has finished its attacks, the
 * damage it did to each fighter is totalled. If that is equal to or more than the fighter's Fatal Threshold, the
 * fighter's player rolls 2D6, adding 1 for every full 2 points over the threshold. On a result of 10 or more the
 * fighter is destroyed.
 */
final class FatalThresholdHandler extends AbstractTWRuleHandler {
    private static final MMLogger LOGGER = MMLogger.create(FatalThresholdHandler.class);

    /** SO:AAR p.30: "On a result of 10+, the fighter is considered destroyed". */
    private static final int ROLL_THAT_DESTROYS = 10;

    /** SO:AAR p.30: "adding a +1 for every full 2 points over the Fatal Threshold". */
    private static final double DAMAGE_PER_BONUS_POINT = 2.0;

    /** With Aero Sanity a capital fighter's damage stays at standard scale, ten times the capital-scale number. */
    private static final double DAMAGE_PER_BONUS_POINT_AERO_SANITY = 20.0;

    /** The roll and its result; the last two entries are the outcomes it chooses between. */
    private static final int REPORT_FATAL_THRESHOLD_ROLL = 9066;

    private static final String DESTROYED_REASON = "fatal damage threshold";

    FatalThresholdHandler(TWGameManager gameManager) {
        super(gameManager);
    }

    /**
     * Makes the Fatal Threshold roll for every capital fighter that took enough damage from the attacker that has just
     * finished, and clears each fighter's count for the next attacker.
     *
     * @param nextAttackerId     the id of the attacker about to resolve, or {@link Entity#NONE} if nothing is checked
     * @param previousAttackerId the id of the attacker that has just finished, credited with any kill, or
     *                           {@link Entity#NONE}
     *
     * @return the reports of the rolls made and their results
     */
    Vector<Report> checkFatalThresholds(int nextAttackerId, int previousAttackerId) {
        Vector<Report> reports = new Vector<>();
        if (nextAttackerId == Entity.NONE) {
            return reports;
        }
        for (Entity entity : getGame().inGameTWEntities()) {
            if (entity.isCapitalFighter() && (entity instanceof IAero fighter)) {
                checkFighter(entity, fighter, previousAttackerId, reports);
            }
        }
        return reports;
    }

    private void checkFighter(Entity entity, IAero fighter, int previousAttackerId, Vector<Report> reports) {
        int damage = fighter.getCurrentDamage();
        fighter.setCurrentDamage(0);
        if (entity.isDestroyed() || entity.isDoomed()) {
            // Destroyed, or doomed to be, for example by losing its last armor (SO:AAR p.30): nothing to roll for
            LOGGER.debug("[SquadronDamage] {}: destroyed or doomed, no Fatal Threshold roll", entity.getShortName());
            return;
        }
        int fatalThreshold = fighter.getFatalThresh();
        if (damage < fatalThreshold) {
            return;
        }

        int bonus = (int) Math.floor((damage - fatalThreshold) / damagePerBonusPoint());
        int diceRoll = Compute.d6(2);
        boolean isDestroyed = (diceRoll + bonus) >= ROLL_THAT_DESTROYS;
        reports.add(rollReport(entity, damage, fatalThreshold, diceRoll, bonus, isDestroyed));
        LOGGER.debug("[SquadronDamage] {}: {} damage against Fatal Threshold {}, rolls {} + {}: {}",
              entity.getShortName(), damage, fatalThreshold, diceRoll, bonus, isDestroyed ? "destroyed" : "survives");
        if (!isDestroyed) {
            return;
        }

        if (ejectsWhenDestroyed(entity)) {
            reports.addAll(gameManager.ejectEntity(entity, true, false));
        }
        reports.addAll(gameManager.destroyEntity(entity, DESTROYED_REASON));
        fighter.doDisbandDamage();
        if (previousAttackerId != Entity.NONE) {
            gameManager.creditKill(entity, getGame().getEntity(previousAttackerId));
        }
    }

    private double damagePerBonusPoint() {
        boolean isAeroSanity = getGame().getOptions()
              .booleanOption(OptionsConstants.ADVANCED_AERO_RULES_AERO_SANITY);
        return isAeroSanity ? DAMAGE_PER_BONUS_POINT_AERO_SANITY : DAMAGE_PER_BONUS_POINT;
    }

    private static Report rollReport(Entity entity, int damage, int fatalThreshold, int diceRoll, int bonus,
          boolean isDestroyed) {
        Report report = new Report(REPORT_FATAL_THRESHOLD_ROLL);
        report.subject = entity.getId();
        report.indent(2);
        report.addDesc(entity);
        report.add(damage);
        report.add(fatalThreshold);
        report.add(ROLL_THAT_DESTROYS);
        report.add(diceRoll);
        report.add(bonus);
        report.choose(!isDestroyed);
        return report;
    }

    /**
     * @return {@code true} if the fighter's automatic ejection is on and, with Conditional Ejection in play, is set to
     *       fire when the unit is destroyed (a Land-Air Mek's center torso, any other fighter's Structural Integrity)
     */
    private boolean ejectsWhenDestroyed(Entity entity) {
        boolean usesConditionalEjection = getGame().getOptions()
              .booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION);
        if (entity instanceof LandAirMek landAirMek) {
            return landAirMek.isAutoEject() && (!usesConditionalEjection || landAirMek.isCondEjectCTDest());
        }
        if (entity instanceof Aero aero) {
            return aero.isAutoEject() && (!usesConditionalEjection || aero.isCondEjectSIDest());
        }
        return false;
    }
}
