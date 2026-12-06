/*
 * Copyright (C) 2025, 2026 The MegaMek Team. All Rights Reserved.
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

import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.CriticalSlot;
import megamek.common.DamageInfo;
import megamek.common.Hex;
import megamek.common.HexTarget;
import megamek.common.HitData;
import megamek.common.Report;
import megamek.common.ToHitData;
import megamek.common.actions.SuicideImplantsAttackAction;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.enums.HitDamageType;
import megamek.common.equipment.*;
import megamek.common.equipment.enums.BombType;
import megamek.common.game.Game;
import megamek.common.options.IOption;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.Atmosphere;
import megamek.common.planetaryConditions.AtmosphericTaint;
import megamek.common.planetaryConditions.TaintedAtmosphereRules;
import megamek.common.rolls.PilotingRollData;
import megamek.common.rolls.Roll;
import megamek.common.rolls.TargetRoll;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.units.*;
import megamek.common.weapons.DamageType;
import megamek.common.weapons.TeleMissile;
import megamek.logging.MMLogger;
import megamek.server.IDamageManager;
import megamek.server.ServerHelper;

public class TWDamageManager implements IDamageManager {
    private static final MMLogger logger = MMLogger.create(TWDamageManager.class);

    /** Dedicated Bridge-Layer (AVLB) diagnostics logger; see {@link BridgeLayerState#DIAGNOSTIC_LOGGER_NAME}. */
    private static final MMLogger AVLB_LOGGER = MMLogger.create(BridgeLayerState.DIAGNOSTIC_LOGGER_NAME);

    /** SO:AAR p.30: one point of capital-scale armor stands for 10 standard-scale points. */
    private static final int STANDARD_POINTS_PER_CAPITAL_POINT = 10;
    protected TWGameManager manager = null;
    protected Game game = null;
    protected boolean initialized = false;

    public TWDamageManager() {}

    public TWDamageManager(TWGameManager manager) {
        setManager(manager);
    }

    public TWDamageManager(TWGameManager manager, Game game) {
        setManager(manager);
        setGame(game);
    }

    public void setGame(Game game) {
        IOption rules_system = null;
        if (this.game != null) {
            rules_system = game.getOptions().getOption(OptionsConstants.RULES_SYSTEM);
        }
        this.game = game;
        initialized = (manager != null);
        if (rules_system == null) {
            rules_system = game.getOptions().getOption(OptionsConstants.RULES_SYSTEM);
        }
        String loadedOption = (game.rulesManager instanceof CoreRulesManager) ?
              OptionsConstants.RULES_CORE : OptionsConstants.RULES_TW;
        if (rules_system == null) {
            game.initializeRulesManager(OptionsConstants.RULES_CORE);
        } else if (!rules_system.stringValue().equals(loadedOption)) {
            game.initializeRulesManager(rules_system.stringValue());
        }
    }

    public void setManager(TWGameManager manager) {
        this.manager = manager;
        initialized = (game != null);
    }

    /**
     * Unpacks DamageInfo Record into arguments and checks that the Game Manager and Game are initialized
     *
     * @param damageInfo {@link megamek.common.DamageInfo}  for details
     *
     * @return Vector of reports detailing damage dealt.
     */
    @Override
    public Vector<Report> damageEntity(DamageInfo damageInfo) {
        if (!initialized) {
            String message = (game == null && manager == null) ? "Game Manager and Game not initialized" :
                  (manager == null) ? "Game Manager not initialized" : "Game not initialized";
            throw new RuntimeException(message);
        }

        Vector<Report> vDesc = new Vector<>();
        return damageEntity(
              damageInfo.entity(),
              damageInfo.hit(),
              damageInfo.damage(),
              damageInfo.ammoExplosion(),
              damageInfo.damageType(),
              damageInfo.damageIS(),
              damageInfo.areaSatArty(),
              damageInfo.throughFront(),
              damageInfo.underWater(),
              damageInfo.nukeS2S(),
              vDesc
        );
    }

    /**
     * Top-level damage function; calls specialized functions to deal with damage to specific unit types.
     *
     * @param entity        Entity being damaged
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param damageIS      Whether damage is going straight to the internal structure
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     *
     * @return A Vector of {@link Report} objects
     */
    public Vector<Report> damageEntity(Entity entity, HitData hit, int damage, boolean ammoExplosion,
          DamageType damageType, boolean damageIS, boolean areaSatArty, boolean throughFront, boolean underWater,
          boolean nukeS2S, Vector<Report> reportVec) {

        Report report;
        int entityId = entity.getId();

        // A bulldozer is destroyed on a 2D6 roll of 2 each time damage is dealt to the location mounting it (TacOps).
        if ((damage > 0) && (entity instanceof Tank bulldozerTank)) {
            BulldozerRules.rollDestructionFromLocationDamage(bulldozerTank, hit.getLocation())
                  .ifPresent(reportVec::add);
        }

        // If this unit is hit in the arm, and it's carrying something that should be damaged on arm hits, let's roll
        // and determine if the unit being carried is hit instead
        if ((hit.getLocation() == Mek.LOC_LEFT_ARM || hit.getLocation() == Mek.LOC_RIGHT_ARM)) {
            ICarryable carryable = entity.getDistinctCarriedObjects()
                  .stream()
                  .filter(o -> o.getCarriedObjectDamageAllocation().isCarryableDamageOnArmHit())
                  .findFirst()
                  .orElse(null);
            if (carryable != null) {
                Roll doesAttackHitCarriedUnitInstead = Compute.rollD6(1);

                int TARGET = carryable.targetForArmHitToHitCarriedObject();

                boolean hitsOtherUnit = doesAttackHitCarriedUnitInstead.isTargetRollSuccess(TARGET);
                Report chanceToHitCarriedUnit = new Report(2600);
                chanceToHitCarriedUnit.subject(entityId);
                chanceToHitCarriedUnit.add(entity.getDisplayName());
                chanceToHitCarriedUnit.add(TARGET);
                chanceToHitCarriedUnit.add(doesAttackHitCarriedUnitInstead.getIntValue());
                chanceToHitCarriedUnit.choose(hitsOtherUnit);
                reportVec.addElement(chanceToHitCarriedUnit);
                if (hitsOtherUnit) {
                    if (carryable instanceof Entity otherEntity) {
                        return damageEntity(otherEntity, otherEntity.rollHitLocation(0, 0), damage, ammoExplosion,
                              damageType, damageIS, areaSatArty, throughFront, underWater,
                              nukeS2S, reportVec);
                    } else {
                        logger.error("Entity " + entityId + " is carrying something that is not an Entity but should "
                              + "be damaged on arm hits. This should not happen!");
                    }
                }
            }
        }

        // For any transporter that should always damage its carryables & isn't empty:
        for (Transporter transporter :
              entity.getTransports()
                    .stream()
                    .filter(t -> t.alwaysDamageCargoIfTransportHit() && !t.getCarryables().isEmpty())
                    .toList()) {
            for (ICarryable carryable : transporter.getCarryables()) {
                if (carryable instanceof Entity transportedEntity) {
                    Report chanceToHitCarriedUnit = new Report(2610);
                    chanceToHitCarriedUnit.subject(entityId);
                    chanceToHitCarriedUnit.add(entity.getDisplayName());

                    reportVec.addElement(chanceToHitCarriedUnit);
                    damageEntity(transportedEntity, transportedEntity.rollHitLocation(0, 0), damage,
                          ammoExplosion,
                          damageType, damageIS, areaSatArty, throughFront, underWater,
                          nukeS2S, reportVec);
                } else {
                    damageCargo(reportVec, entity, carryable, damage, entityId);
                }
            }
        }

        // if this is a fighter squadron, then pick an active fighter and pass on the damage
        if (entity instanceof FighterSquadron) {
            damageSquadronFighter(reportVec,
                  entity,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  damageIS,
                  areaSatArty,
                  throughFront,
                  underWater,
                  nukeS2S);
            return reportVec;
        }

        // show Locations which have rerolled with Edge
        HitData undoneLocation = hit.getUndoneLocation();
        while (undoneLocation != null) {
            report = new Report(6500);
            report.subject = entityId;
            report.indent(2);
            report.addDesc(entity);
            report.add(entity.getLocationAbbr(undoneLocation));
            reportVec.addElement(report);
            undoneLocation = undoneLocation.getUndoneLocation();
        }
        // if Edge was used, give overview of remaining Edge at the end
        if (hit.getUndoneLocation() != null) {
            report = new Report(6510);
            report.subject = entityId;
            report.indent(2);
            report.addDesc(entity);
            report.add(entity.getCrew().getOptions().intOption(OptionsConstants.EDGE));
            reportVec.addElement(report);
        }

        // Critical checks from the hit location table
        int crits;
        if ((hit.getEffect() & HitData.EFFECT_CRITICAL) == HitData.EFFECT_CRITICAL) {
            // Special armor only works while the location or facing struck has armor left (Core p.201)
            if (hit.isThroughArmorCritical() && (entity.getArmor(hit) > 0)
                  && Game.rulesManager.getRulesArmor().blockTAC(entity.getArmorType(hit.getLocation()))
                  && Game.rulesManager.getRulesArmor().criticalProtectionsApplyAgainst(hit.getGeneralDamageType())) {
                crits = 0;
                Report tacBlockedReport = new Report(6266);
                tacBlockedReport.subject = entityId;
                tacBlockedReport.indent(2);
                reportVec.addElement(tacBlockedReport);
            } else {
                crits = 1;
            }
            // Damage Interrupt Circuit (IO p.39) is disabled by any hit that rolls "2" on
            // the hit location table (TAC), regardless of whether a critical actually occurs
            if (hit.isThroughArmorCritical() && (entity instanceof Mek mek) && mek.hasDamageInterruptCircuit()
                  && !mek.isDICDisabled()) {
                mek.setDICDisabled(true);
                Report damageInterruptCircuitReport = new Report(6268);
                damageInterruptCircuitReport.subject = entity.getId();
                damageInterruptCircuitReport.indent(2);
                reportVec.addElement(damageInterruptCircuitReport);
            }
        } else {
            crits = 0;
        }

        // Store information to pass around
        ModsInfo mods = createDamageModifiers(entity, hit, damageIS, damage, crits);
        mods.critBonus = calcCritBonus(game.getEntity(hit.getAttackerId()), entity, damage, areaSatArty);
        // Hardened armor protects the struck facing at impact (Core p.91, errata v0.2; TO:AUE p.93).
        if (mods.hardenedArmor && (entity.getArmor(hit) > 0)
              && Game.rulesManager.getRulesArmor().criticalProtectionsApplyAgainst(hit.getGeneralDamageType())) {
            mods.locationCritModifier = Game.rulesManager.getRulesArmor().hardenedLocationCriticalModifier(hit);
        }

        // Battle Armor takes full damage to each trooper from area-effect.
        if (areaSatArty && (entity instanceof BattleArmor)) {
            damageMultipleBAs(reportVec,
                  entity,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  damageIS,
                  areaSatArty,
                  throughFront,
                  underWater,
                  nukeS2S,
                  mods);
            return reportVec;
        }

        // Some "hits" on a ProtoMek are actually misses.
        if ((entity instanceof ProtoMek proto) && (hit.getLocation() == ProtoMek.LOC_NEAR_MISS)) {
            report = new Report(6035);
            report.subject = entity.getId();
            report.indent(2);
            if (proto.isGlider()) {
                report.messageId = 6036;
                proto.setWingHits(proto.getWingHits() + 1);
            }
            reportVec.add(report);
            return reportVec;
        }


        // Allocate the damage
        // Use different damageX methods to deal damage here
        // Don't pass reportVec back and forth, that's wasteful.
        switch (entity) {
            case ProtoMek teCast -> damageProtoMek(reportVec,
                  teCast,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  areaSatArty,
                  throughFront,
                  underWater,
                  nukeS2S,
                  mods);
            case Mek teCast -> damageMek(reportVec,
                  teCast,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  areaSatArty,
                  throughFront,
                  underWater,
                  nukeS2S,
                  mods);
            case Aero teCast -> damageAeroSpace(reportVec,
                  teCast,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  areaSatArty,
                  throughFront,
                  underWater,
                  nukeS2S,
                  mods);
            case Tank teCast -> damageTank(reportVec,
                  teCast,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  areaSatArty,
                  throughFront,
                  underWater,
                  nukeS2S,
                  mods);
            case BattleArmor teCast -> damageBA(reportVec,
                  teCast,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  areaSatArty,
                  throughFront,
                  underWater,
                  nukeS2S,
                  mods);
            case CombatVehicleEscapePod cvep -> {
                // CVEP uses parent's specialized handler (2-damage threshold breach model per TO:AUE p.121)
                return handleCombatVehicleEscapePodDamage(cvep, damage, reportVec);
                // CVEP uses parent's specialized handler (2-damage threshold breach model per TO:AUE p.121)
            }
            case ConvInfantry teCast  -> damageInfantry(reportVec,
                  teCast,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  areaSatArty,
                  mods);
            case HandheldWeapon teCast -> damageHandheldWeapon(reportVec,
                  teCast,
                  hit,
                  damage,
                  ammoExplosion,
                  damageType,
                  areaSatArty,
                  throughFront,
                  underWater,
                  nukeS2S,
                  mods);
            case AbstractBuildingEntity buildingEntity -> damageBuildingEntity(reportVec, buildingEntity, hit, damage);
            default -> logger.error(new UnknownEntityTypeException(entity.toString()));
        }

        boolean tookInternalDamage = mods.tookInternalDamage;

        // if using VDNI (but not buffered), check for damage on an internal hit
        // When tracking neural interface hardware, require DNI cockpit mod for feedback
        if (tookInternalDamage &&
              entity.hasActiveDNI() &&
              entity.hasAbility(OptionsConstants.MD_VDNI) &&
              !entity.hasAbility(OptionsConstants.MD_BVDNI) &&
              !entity.hasAbility(OptionsConstants.MD_PAIN_SHUNT)) {
            Report.addNewline(reportVec);
            Roll diceRoll = Compute.rollD6(2);
            report = new Report(3580);
            report.subject = entity.getId();
            report.addDesc(entity);
            report.add(7);
            report.add(diceRoll);
            report.choose(diceRoll.getIntValue() >= 8);
            report.indent(2);
            reportVec.add(report);

            if (diceRoll.getIntValue() >= 8) {
                reportVec.addAll(manager.damageCrew(entity, 1));
            }
        }

        if (tookInternalDamage) {
            applyEnhancedImagingFeedback(reportVec, entity);
        }

        // TacOps p.78 Ammo booms can hurt other units in the same and adjacent hexes, But this does not apply to
        // CASE'd units, and it only applies if the ammo explosion destroyed the unit.
        // For `Meks we care whether there was CASE specifically in the location that went boom...
        // ...but vehicles and ASFs just have one CASE item for the whole unit, so we need to look at whether there's
        // CASE anywhere at all.
        if (ammoExplosion &&
              game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_AMMUNITION) &&
              !(entity.locationHasCase(hit.getLocation()) || entity.hasCASEII(hit.getLocation())) &&
              !(((entity instanceof Tank) || (entity instanceof Aero)) && entity.hasCase()) &&
              (entity.isDestroyed() || entity.isDoomed()) &&
              (damage > 0) &&
              ((damage / 10) > 0)) {
            Report.addNewline(reportVec);
            report = new Report(5068, Report.PUBLIC);
            report.subject = entity.getId();
            report.addDesc(entity);
            report.indent(2);
            reportVec.add(report);
            Report.addNewline(reportVec);
            report = new Report(5400, Report.PUBLIC);
            report.subject = entity.getId();
            report.indent(2);
            reportVec.add(report);
            int[] damages = { (int) Math.floor(damage / 10.0), (int) Math.floor(damage / 20.0) };
            manager.doExplosion(damages, false, entity.getPosition(), 0, true,
                  reportVec,
                  null,
                  5,
                  entity.getId(),
                  false,
                  false);
            Report.addNewline(reportVec);
            report = new Report(5410, Report.PUBLIC);
            report.subject = entity.getId();
            report.indent(2);
            reportVec.add(report);
        }

        // This flag indicates the hit was directly to IS
        if (mods.wasDamageIS) {
            Report.addNewline(reportVec);
        }

        // A Directional Torso Mount is destroyed and its weapon locked in its current arc on a 2D6 roll of 9+ each
        // time its location takes a hit (BMM p.83). Rolled after the location's damage is reported so the mount
        // report reads in order, following the "takes damage / armor remaining" line for this hit.
        if ((damage > 0) && (entity instanceof Mek directionalMountMek)) {
            DirectionalTorsoMountRules.rollLockFromLocationDamage(directionalMountMek, hit.getLocation())
                  .ifPresent(reportVec::add);
        }
        return reportVec;
    }

    /**
     * Resolves Enhanced Imaging feedback for a single instance of internal structure damage (IO p.69).
     *
     * <p>Per the rule, any time an EI-equipped Mek unit suffers damage to its internal structure its controlling
     * player rolls 2D6 against a target number of 7. A failed roll inflicts one point of pilot damage and the
     * consciousness check that follows from it. One hit produces at most one roll no matter how many points of
     * internal structure it strips, but each separate hit that reaches internal structure rolls again. The rule is
     * limited to Mek units, so battle armor carrying an EI Interface takes no feedback damage.</p>
     *
     * <p>An Artificial Pain Shunt blocks the feedback entirely. The rules text mentions only VDNI, but Xotl confirmed
     * on 13 April 2021 that it applies to EI implants as well:
     * <a href="https://battletech.com/forums/index.php?topic=73224.0">(Answered) IO - Enhanced Imaging Implants and
     * Artificial Pain Shunts</a>.</p>
     *
     * @param reportVec the report vector to append the feedback reports to
     * @param entity    the unit that just suffered internal structure damage
     */
    private void applyEnhancedImagingFeedback(Vector<Report> reportVec, Entity entity) {
        boolean isMekUnit = (entity instanceof Mek) || (entity instanceof ProtoMek);
        if (!isMekUnit) {
            return;
        }
        if (!entity.hasActiveEiCockpit()) {
            if (entity.hasEiCockpit()) {
                logger.debug("[EnhancedImaging] {}: no feedback roll - EI interface is not active (shut down: {})",
                      entity.getShortName(), entity.isEiShutdown());
            }
            return;
        }

        Report.addNewline(reportVec);

        if (entity.hasAbility(OptionsConstants.MD_PAIN_SHUNT)) {
            logger.debug("[EnhancedImaging] {}: no feedback roll - Artificial Pain Shunt blocks EI feedback",
                  entity.getShortName());
            Report painShuntReport = new Report(3594);
            painShuntReport.subject = entity.getId();
            painShuntReport.addDesc(entity);
            painShuntReport.indent(2);
            reportVec.add(painShuntReport);
            return;
        }

        Roll diceRoll = Compute.rollD6(2);
        boolean avoidedFeedback = diceRoll.getIntValue() >= 7;
        Report feedbackReport = new Report(3593);
        feedbackReport.subject = entity.getId();
        feedbackReport.addDesc(entity);
        feedbackReport.add(7);
        feedbackReport.add(diceRoll);
        // choose(true) shows "takes a hit!", choose(false) shows "no damage."
        feedbackReport.choose(!avoidedFeedback);
        feedbackReport.indent(2);
        reportVec.add(feedbackReport);

        if (!avoidedFeedback) {
            reportVec.addAll(manager.damageCrew(entity, 1));
        }
    }

    /**
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     * @param proto         ProtoMek entity we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     * @param mods          damage modifiers and state tracking
     */
    public void damageProtoMek(Vector<Report> reportVec, ProtoMek proto, HitData hit, int damage, boolean ammoExplosion,
          DamageType damageType, boolean areaSatArty, boolean throughFront, boolean underWater, boolean nukeS2S,
          ModsInfo mods) {
        int entityId = proto.getId();
        Report report;
        boolean autoEject = false;
        HitData nextHit = null;
        boolean damageIS = mods.damageIS;

        while (damage > 0) {
            boolean destroyedBeforeThisDamage = proto.getInternal(hit) <= 0;
            // Apply damage to armor
            damage = applyEntityArmorDamage(proto, hit, damage, ammoExplosion, damageIS, areaSatArty, reportVec, mods);

            // is there damage remaining?
            if (damage > 0) {

                // is there internal structure in the location hit?
                if (proto.getInternal(hit) > 0) {

                    // Now we need to consider alternate structure types!
                    if ((proto.getInternal(hit) > damage)) {
                        // internal structure absorbs all damage
                        proto.setInternal(proto.getInternal(hit) - damage, hit);
                        // Triggers a critical hit on Vehicles and Meks.
                        mods.crits++;
                        mods.tookInternalDamage = true;
                        // Alternate structures don't affect our damage total
                        // for later PSR purposes, so use the previously stored
                        // value here as necessary.
                        proto.damageThisPhase += damage;
                        damage = 0;
                        report = new Report(6100);
                        report.subject = entityId;
                        report.indent(3);
                        report.add(proto.getInternal(hit));
                        reportVec.addElement(report);
                    } else {
                        // Triggers a critical hit on Vehicles and Meks.
                        mods.crits++;
                        // damage transfers, maybe
                        int absorbed = Math.max(proto.getInternal(hit), 0);

                        // Handle ProtoMek pilot damage
                        // due to location destruction
                        int hits = ProtoMek.POSSIBLE_PILOT_DAMAGE[hit.getLocation()] -
                              proto.getPilotDamageTaken(hit.getLocation());
                        if (hits > 0) {
                            reportVec.addAll(manager.damageCrew(proto, hits));
                            proto.setPilotDamageTaken(hit.getLocation(),
                                  ProtoMek.POSSIBLE_PILOT_DAMAGE[hit.getLocation()]);
                        }

                        // Platoon, Trooper, or Section Destroyed message
                        report = new Report(1210);
                        report.subject = entityId;
                        report.messageId = 6115;
                        report.indent(3);
                        reportVec.addElement(report);

                        // Mark off the internal structure here, but *don't* destroy the location just yet -- there
                        // are checks still to run!
                        proto.setInternal(0, hit);
                        proto.damageThisPhase += absorbed;
                        damage -= absorbed;
                    }
                }

                if (proto.getInternal(hit) <= 0) {
                    // the internal structure is gone, what are the transfer potentials?
                    nextHit = keepArmorPiercingCheck(hit, proto.getTransferLocation(hit), destroyedBeforeThisDamage);
                    if (nextHit.getLocation() == Entity.LOC_DESTROYED) {

                        // No engine explosions for ProtoMeks
                        // Entity destroyed.
                        // Ammo explosions are neither survivable nor salvageable.
                        // Only ammo explosions in the CT are devastating.
                        reportVec.addAll(manager.destroyEntity(proto,
                              "damage",
                              !ammoExplosion,
                              !(ammoExplosion || areaSatArty)));
                        // If the head is destroyed, kill the crew.

                        if ((hit.getLocation() == Mek.LOC_HEAD) ||
                              ((hit.getLocation() == Mek.LOC_CENTER_TORSO) &&
                                    ((ammoExplosion && !autoEject) || areaSatArty))) {
                            proto.getCrew().setDoomed(true);
                        }
                        if (manager.shouldAutoEjectOnDestruction()) {
                            reportVec.addAll(manager.abandonEntity(proto));
                        }

                        // nowhere for further damage to go
                        damage = 0;
                    } else if (nextHit.getLocation() == Entity.LOC_NONE) {
                        // The rest of the damage is wasted.
                        damage = 0;
                    } else if (ammoExplosion && proto.locationHasCase(hit.getLocation())) {
                        // Remaining damage prevented by CASE
                        report = new Report(6125);
                        report.subject = entityId;
                        report.add(damage);
                        report.indent(3);
                        reportVec.addElement(report);

                        // The target takes no more damage from the explosion.
                        damage = 0;
                    } else if (damage > 0) {
                        // remaining damage transfers
                        report = new Report(6130);
                        report.subject = entityId;
                        report.indent(2);
                        report.add(damage);
                        report.add(proto.getLocationAbbr(nextHit));
                        reportVec.addElement(report);

                        // If there are split weapons in this location, mark it as a hit, even if it took no criticalSlots.
                        for (WeaponMounted m : proto.getWeaponList()) {
                            if (m.isSplit()) {
                                if ((m.getLocation() == hit.getLocation()) ||
                                      (m.getLocation() == nextHit.getLocation())) {
                                    proto.setWeaponHit(m);
                                }
                            }
                        }
                        // if this is damage from a nail/rivet gun, and we transfer to a location that has armor, and
                        // BAR >=5, no damage
                        if ((damageType == DamageType.NAIL_RIVET) &&
                              (proto.getArmor(nextHit.getLocation()) > 0) &&
                              (proto.getBARRating(nextHit.getLocation()) >= 5)) {
                            damage = 0;
                            report = new Report(6065);
                            report.subject = entityId;
                            report.indent(2);
                            reportVec.add(report);
                        }
                    }
                }
            } else if (hit.getSpecCrit()) {
                // ok, we dealt damage but didn't go on to internal
                // we get a chance of a crit, using Armor Piercing.
                // unless the armor negates it
                if (Game.rulesManager.getRulesArmor().allowArmorPiercing(mods, hit.getGeneralDamageType())) {
                    mods.specCrits = mods.specCrits + 1;
                }
            }

            // check for breaching
            reportVec.addAll(manager.breachCheck(proto, hit.getLocation(), null, underWater));

            // Deal special effect damage and crits
            dealSpecialCritEffects(proto, reportVec, hit, mods, damageType);

            // If the location has run out of internal structure, finally actually
            // destroy it here.
            //
            // *EXCEPTION:* Aero units have 0 internal structures in every location by default and are handled
            // elsewhere, so they get a bye.
            if ((proto.getInternal(hit) <= 0)) {
                proto.destroyLocation(hit.getLocation());
            }

            // If damage remains, loop to the next location; if not, be sure to stop here because we may need to refer
            // back to the last *damaged* location again later. (This is safe because at damage <= 0 the loop
            // terminates anyway.)
            if (damage > 0) {
                hit = nextHit;
                updateArmorTypeMap(mods, proto, hit);
            }
            if (damageIS) {
                mods.wasDamageIS = true;
                damageIS = false;
            }
        }

    }

    /**
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     * @param mek           Mek entity we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     * @param mods          damage modifiers and state tracking
     */
    public void damageMek(Vector<Report> reportVec, Mek mek, HitData hit, int damage, boolean ammoExplosion,
          DamageType damageType, boolean areaSatArty, boolean throughFront, boolean underWater, boolean nukeS2S,
          ModsInfo mods) {
        // This is good for shields if a shield absorbs the hit it shouldn't affect the pilot. TC SRM's that hit the
        // head do external and internal damage, but it's one hit and shouldn't cause 2 hits to the pilot.
        mods.isHeadHit = (!mek.hasTorsoMountedCockpit() &&
              (hit.getLocation() == Mek.LOC_HEAD) &&
              ((hit.getEffect() & HitData.EFFECT_NO_CRITICAL_SLOTS) != HitData.EFFECT_NO_CRITICAL_SLOTS));
        int entityId = mek.getId();
        Entity attacker = game.getEntity(hit.getAttackerId());
        Report report;
        boolean autoEject = false;
        boolean damageIS = mods.damageIS;

        if (ammoExplosion) {
            if (mek.isAutoEject() &&
                  (!game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) ||
                        (game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) &&
                              mek.isCondEjectAmmo()))) {
                autoEject = true;
                reportVec.addAll(manager.ejectEntity(mek, true));
            }
        }

        HitData nextHit = null;

        damage = manageDamageTypeReports(mek, reportVec, damage, damageType, hit, false, mods);

        // Set when the rules cap this internal explosion; its armor is vented where the last point lands
        boolean cappedExplosion = false;
        boolean sharedCompositePip = false;

        // Allocate the damage
        while (damage > 0) {
            boolean destroyedBeforeThisDamage = mek.getInternal(hit) <= 0;

            // damage some cargo if we're taking damage
            // maybe move past "exterior passenger" check
            for (ICarryable cargo : mek.getDistinctCarriedObjects()) {
                // This is handling damaged cargo per TW 261. Other carried objects are damaged elsewhere.
                if (cargo.isInvulnerable() || !cargo.getCarriedObjectDamageAllocation()
                      .isCarryableAlwaysDamaged()) {
                    continue;
                } else {
                    if (!ammoExplosion) {
                        damageCargo(reportVec, mek, cargo, damage, entityId);
                    }
                }
            }

            if (ammoExplosion && Game.rulesManager.getRulesExplosions().explosionsAreReduced()) {
                boolean cased = mek.locationHasCase(hit.getLocation());
                boolean caseIId = mek.hasCASEII(hit.getLocation());
                int reducedDamage = damage;
                if (cased && damage > 10) {
                    reducedDamage = 10;
                } else if (caseIId) {
                    reducedDamage = 1;
                } else if (damage > 20) {
                    reducedDamage = 20;
                }

                // Report this either way
                report = new Report(6129);
                report.subject = entityId;
                report.indent(2);
                report.addDesc(mek);
                report.add(damage);
                report.add(mek.getLocationAbbr(hit));
                report.add(reducedDamage);
                reportVec.addElement(report);
            } else {
                // Report this either way
                report = new Report(6065);
                report.subject = entityId;
                report.indent(2);
                report.addDesc(mek);
                report.add(damage);
                if (damageIS) {
                    report.messageId = 6070;
                }
                report.add(mek.getLocationAbbr(hit));
                reportVec.addElement(report);
            }

            if (ammoExplosion) {
                if (mek instanceof LandAirMek lam) {
                    // LAMs eject if the CT-destroyed switch is on
                    if (lam.isAutoEject() &&
                          (!game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) ||
                                (game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) &&
                                      lam.isCondEjectCTDest()))) {
                        reportVec.addAll(manager.ejectEntity(mek, true, false));
                    }
                }
            }

            // was the section destroyed earlier this phase?
            if (mek.getInternal(hit) == IArmorState.ARMOR_DOOMED) {
                // cannot transfer a through armor crit if so
                mods.clearCriticalChecks();
            }

            // here goes the fun :)
            // Shields take damage first, then cowls, then armor where Shield does not protect from ammo explosions
            // or falls.
            if (!ammoExplosion &&
                  !hit.isFallDamage() &&
                  !damageIS &&
                  mek.hasShield() &&
                  ((hit.getEffect() & HitData.EFFECT_NO_CRITICAL_SLOTS) != HitData.EFFECT_NO_CRITICAL_SLOTS)) {
                int damageNew = mek.shieldAbsorptionDamage(damage, hit.getLocation(), hit.isRear());
                // if a shield absorbed the damage, then let's tell the world about it.
                if (damageNew != damage) {
                    int absorb = damage - damageNew;
                    mek.damageThisPhase += absorb;
                    damage = damageNew;

                    report = new Report(3530);
                    report.subject = entityId;
                    report.indent(3);
                    report.add(absorb);
                    reportVec.addElement(report);

                    if (damage <= 0) {
                        mods.clearCriticalChecks();
                        mods.specCrits = 0;
                        mods.isHeadHit = false;
                    }
                }
            }

            // A carried Bridge-Layer (AVLB) folding bridge absorbs hits to its location before armor (TM p.242 / TW).
            damage = applyBridgeLayerAbsorption(mek, hit, damage, ammoExplosion, mods, reportVec);

            // Armored Cowl may absorb some damage from a hit
            if (mek.hasCowl() &&
                  (hit.getLocation() == Mek.LOC_HEAD) &&
                  ((mek.getPosition() == null) ||
                        (attacker == null) ||
                        !mek.getPosition().isOnHexRow(mek.getSecondaryFacing(), attacker.getPosition()))) {
                int excessDamage = mek.damageCowl(damage);
                int blockedByCowl = damage - excessDamage;
                report = new Report(3520).subject(entityId).indent(3).add(blockedByCowl);
                reportVec.addElement(report);
                mek.damageThisPhase += blockedByCowl;
                damage = excessDamage;
            }

            damage = applyModularArmor(mek, hit, damage, ammoExplosion, damageIS, reportVec);

            // Destroy searchlights on 7+ (torso hits on meks). Only when damage actually reached the location: a hit
            // fully absorbed by a carried bridge (or shield/modular armor) hit that protection, not the searchlight.
            if (mek.hasSearchlight() && (damage > 0)) {
                boolean spotlightHittable = true;
                int loc = hit.getLocation();
                if ((loc != Mek.LOC_CENTER_TORSO) && (loc != Mek.LOC_LEFT_TORSO) && (loc != Mek.LOC_RIGHT_TORSO)) {
                    spotlightHittable = false;
                }

                if (spotlightHittable) {
                    Roll diceRoll = Compute.rollD6(2);
                    report = new Report(6072);
                    report.indent(2);
                    report.subject = entityId;
                    report.add("7+");
                    report.add("Searchlight");
                    report.add(diceRoll);
                    reportVec.addElement(report);

                    if (diceRoll.getIntValue() >= 7) {
                        report = new Report(6071);
                        report.subject = entityId;
                        report.indent(2);
                        report.add("Searchlight");
                        reportVec.addElement(report);
                        mek.destroyOneSearchlight();
                    }
                }
            }

            if (!damageIS) {
                // Does an exterior passenger absorb some damage?
                damage = handleExternalPassengerDamage(mek, hit, damage, ammoExplosion, damageType, reportVec);
                if (damage == 0) {
                    // Return
                    return;
                }
                // is this a mek dumping ammo being hit in the rear torso?
                if (hit.isRear() && List.of(Mek.LOC_CENTER_TORSO, Mek.LOC_RIGHT_TORSO, Mek.LOC_LEFT_TORSO)
                      .contains(hit.getLocation())) {
                    for (Mounted<?> mAmmo : mek.getAmmo()) {
                        if (mAmmo.isDumping() && !mAmmo.isDestroyed() && !mAmmo.isHit()) {
                            // doh. explode it
                            reportVec.addAll(manager.explodeEquipment(mek, mAmmo.getLocation(), mAmmo));
                            mAmmo.setHit(true);
                        }
                    }
                }
            }

            // Apply damage to armor
            damage = applyEntityArmorDamage(mek, hit, damage, ammoExplosion, damageIS, areaSatArty, reportVec, mods);

            // Apply damage reductions (max damage, CASE, CASEII)
            int uncappedDamage = damage;
            damage = Game.rulesManager.getRulesExplosions().explosionDamageReduction(mek, hit, damage, ammoExplosion, reportVec);
            cappedExplosion |= (damage < uncappedDamage) && !mek.locationHasCase(hit.getLocation())
                  && !mek.hasCASEII(hit.getLocation());
            mods.critBonus +=
                  Game.rulesManager.getRulesExplosions().explosionCASEIImod(mek.hasCASEII(hit.getLocation()),
                              ammoExplosion);

            // if damage has not all been absorbed, continue dealing with damage internally
            if (damage > 0) {
                // is there internal structure in the location hit?
                if (mek.getInternal(hit) > 0) {

                    // Now we need to consider alternate structure types!
                    int tmpDamageHold = -1;
                    int reinforcedCapacity = 0;
                    boolean hasCompositeStructure = mek.hasCompositeStructure(hit.getLocation());
                    boolean hasReinforcedStructure = mek.hasReinforcedStructure(hit.getLocation());
                    if (hasCompositeStructure) {
                        tmpDamageHold = damage;
                        damage *= 2;
                        // A point shared with the previous location has only one pip left. If CASE capped the
                        // incoming damage again, the excess already accounts for that spent pip.
                        if (sharedCompositePip && tmpDamageHold == uncappedDamage) {
                            damage--;
                        }
                        sharedCompositePip = false;
                        report = new Report(6091);
                        report.subject = entityId;
                        report.indent(3);
                        reportVec.add(report);
                    }
                    if (hasReinforcedStructure) {
                        // Count the damage in the pips it destroys; a single point is recorded on a pip
                        tmpDamageHold = damage;
                        reinforcedCapacity = mek.getReinforcedStructureCapacity(hit.getLocation());
                        damage = (tmpDamageHold < reinforcedCapacity)
                              ? mek.getInternal(hit) - ((reinforcedCapacity - tmpDamageHold + 1) / 2)
                              : mek.getInternal(hit);
                        report = new Report(6092);
                        report.subject = entityId;
                        report.indent(3);
                        reportVec.add(report);
                    }
                    if (mek.getInternal(hit) > damage) {
                        // internal structure absorbs all damage
                        mek.setInternal(mek.getInternal(hit) - damage, hit);
                        if (hasReinforcedStructure) {
                            mek.setReinforcedStructureDamaged(hit.getLocation(),
                                  ((reinforcedCapacity - tmpDamageHold) % 2) > 0);
                        }
                        // Triggers a critical hit on Vehicles and Meks.
                        mods.crits++;
                        mods.tookInternalDamage = true;
                        // Composite structure doesn't affect our damage total for later PSR purposes, so use the
                        // previously stored value here. Reinforced structure counts only the full pips removed
                        // (Core p.205; TO:AUE p.155).
                        mek.damageThisPhase += hasCompositeStructure ? tmpDamageHold : damage;
                        damage = 0;
                        report = new Report(6100);
                        report.subject = entityId;
                        report.indent(3);
                        // Infantry platoons have men not "Internals".
                        report.add(mek.getInternal(hit));
                        reportVec.addElement(report);
                        // A location with CASE or CASE II handles transferred explosion damage itself (Core p.97)
                        if (cappedExplosion && !mek.locationHasCase(hit.getLocation())
                              && !mek.hasCASEII(hit.getLocation())) {
                            Game.rulesManager.getRulesExplosions().ventCappedExplosion(mek, hit, reportVec);
                        }
                    } else if (damage > 0) {
                        // Triggers a critical hit on Vehicles and Meks.
                        mods.crits++;
                        // damage transfers, maybe
                        int absorbed = Math.max(mek.getInternal(hit), 0);

                        // Platoon, Trooper, or Section Destroyed message
                        report = new Report(1210);
                        report.subject = entityId;
                        report.messageId = 6115;
                        report.indent(3);
                        reportVec.addElement(report);

                        // If a side torso got destroyed, and the corresponding arm is not yet destroyed, add it as a
                        // club to that hex (p.35 BMRr)
                        if ((((hit.getLocation() == Mek.LOC_RIGHT_TORSO) && (mek.getInternal(Mek.LOC_RIGHT_ARM) > 0)) ||
                              ((hit.getLocation() == Mek.LOC_LEFT_TORSO) && (mek.getInternal(Mek.LOC_LEFT_ARM) > 0)))) {
                            int blownOffLocation;
                            if (hit.getLocation() == Mek.LOC_RIGHT_TORSO) {
                                blownOffLocation = Mek.LOC_RIGHT_ARM;
                            } else {
                                blownOffLocation = Mek.LOC_LEFT_ARM;
                            }
                            mek.destroyLocation(blownOffLocation, true);
                            report = new Report(6120);
                            report.subject = entityId;
                            report.add(mek.getLocationName(blownOffLocation));
                            reportVec.addElement(report);
                            Hex h = game.getBoard().getHex(mek.getPosition());
                            if (h != null) {
                                if (mek instanceof BipedMek) {
                                    if (!h.containsTerrain(Terrains.ARMS)) {
                                        h.addTerrain(new Terrain(Terrains.ARMS, 1));
                                    } else {
                                        h.addTerrain(new Terrain(Terrains.ARMS, h.terrainLevel(Terrains.ARMS) + 1));
                                    }
                                } else if (!h.containsTerrain(Terrains.LEGS)) {
                                    h.addTerrain(new Terrain(Terrains.LEGS, 1));
                                } else {
                                    h.addTerrain(new Terrain(Terrains.LEGS, h.terrainLevel(Terrains.LEGS) + 1));
                                }
                                manager.sendChangedHex(mek.getPosition());
                            }
                        }

                        // Troopers riding on a location
                        // all die when the location is destroyed.
                        Entity passenger = mek.getExteriorUnitAt(hit.getLocation(), hit.isRear());
                        if ((passenger != null) && !passenger.isDoomed()) {
                            HitData passHit = passenger.getTrooperAtLocation(hit, mek);
                            // ensures a kill
                            passHit.setEffect(HitData.EFFECT_CRITICAL);
                            if (passenger.getInternal(passHit) > 0) {
                                reportVec.addAll(damageEntity(new DamageInfo(passenger, passHit, damage)));
                            }
                            passHit = new HitData(hit.getLocation(), !hit.isRear());
                            passHit = passenger.getTrooperAtLocation(passHit, mek);
                            // ensures a kill
                            passHit.setEffect(HitData.EFFECT_CRITICAL);
                            if (passenger.getInternal(passHit) > 0) {
                                reportVec.addAll(damageEntity(new DamageInfo(passenger, passHit, damage)));
                            }
                        }

                        // Mark off the internal structure here, but *don't*
                        // destroy the location just yet -- there are checks
                        // still to run!
                        mek.setInternal(0, hit);
                        mek.damageThisPhase += absorbed;
                        damage -= absorbed;

                        // Now we need to consider alternate structure types!
                        if (tmpDamageHold > 0) {
                            if (hasCompositeStructure) {
                                sharedCompositePip = (damage % 2 != 0) && Game.rulesManager.getRulesUnits()
                                      .transfersCompositePip(mek, hit, ammoExplosion);
                                damage = damage / 2 + (sharedCompositePip ? 1 : 0);
                            } else if (hasReinforcedStructure) {
                                damage = tmpDamageHold - reinforcedCapacity;
                            }
                        }
                    }
                }

                if (mek.getInternal(hit) <= 0) {
                    // the internal structure is gone, what are the transfer potentials?
                    nextHit = keepArmorPiercingCheck(hit, mek.getTransferLocation(hit), destroyedBeforeThisDamage);
                    if (nextHit.getLocation() == Entity.LOC_DESTROYED) {
                        // Start with the number of engine crits in this location, if any...
                        mek.engineHitsThisPhase += mek.getNumberOfCriticalSlots(CriticalSlot.TYPE_SYSTEM,
                              Mek.SYSTEM_ENGINE,
                              hit.getLocation());
                        // ...then deduct the ones destroyed previously or critically hit this round already. That
                        // leaves the ones actually destroyed with the location.
                        mek.engineHitsThisPhase -= mek.getHitCriticalSlots(CriticalSlot.TYPE_SYSTEM,
                              Mek.SYSTEM_ENGINE,
                              hit.getLocation());

                        boolean engineExploded = manager.checkEngineExplosion(mek, reportVec, mek.engineHitsThisPhase);

                        if (!engineExploded) {
                            // Entity destroyed. Ammo explosions are
                            // neither survivable nor salvageable.
                            // Only ammo explosions in the CT are devastating.
                            reportVec.addAll(manager.destroyEntity(mek,
                                  "damage",
                                  !ammoExplosion,
                                  !((ammoExplosion || areaSatArty) && (hit.getLocation() == Mek.LOC_CENTER_TORSO))));
                            // If the head is destroyed, kill the crew.
                            if ((hit.getLocation() == Mek.LOC_HEAD) &&
                                  !mek.getCrew().isDead() &&
                                  !mek.getCrew().isDoomed() &&
                                  game.getOptions()
                                        .booleanOption(OptionsConstants.ADVANCED_TAC_OPS_SKIN_OF_THE_TEETH_EJECTION)) {
                                if (mek.isAutoEject() &&
                                      (!game.getOptions()
                                            .booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) ||
                                            (game.getOptions()
                                                  .booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) &&
                                                  mek.isCondEjectHeadshot()))) {
                                    autoEject = true;
                                    reportVec.addAll(manager.ejectEntity(mek, true, true));
                                }
                            }

                            if ((hit.getLocation() == Mek.LOC_CENTER_TORSO) &&
                                  !mek.getCrew().isDead() &&
                                  !mek.getCrew().isDoomed()) {
                                if (mek.isAutoEject() &&
                                      game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) &&
                                      mek.isCondEjectCTDest()) {
                                    if (mek.getCrew().getHits() < 5) {
                                        Report.addNewline(reportVec);
                                        mek.setDoomed(false);
                                        mek.setDoomed(true);
                                    }
                                    autoEject = true;
                                    reportVec.addAll(manager.ejectEntity(mek, true));
                                }
                            }

                            if ((hit.getLocation() == Mek.LOC_HEAD) ||
                                  ((hit.getLocation() == Mek.LOC_CENTER_TORSO) &&
                                        ((ammoExplosion && !autoEject) || areaSatArty))) {
                                mek.getCrew().setDoomed(true);
                            }
                            if (manager.shouldAutoEjectOnDestruction()) {
                                reportVec.addAll(manager.abandonEntity(mek));
                            }
                        }

                        // nowhere for further damage to go
                        damage = 0;
                    } else if (nextHit.getLocation() == Entity.LOC_NONE) {
                        // The rest of the damage is wasted.
                        damage = 0;
                    } else if (ammoExplosion && (mek.locationHasCase(hit.getLocation())
                          || mek.hasCASEII(hit.getLocation()))) {
                        // Remaining damage prevented by CASE
                        report = new Report(6125);
                        report.subject = entityId;
                        report.add(damage);
                        report.indent(3);
                        reportVec.addElement(report);

                        // The target takes no more damage from the explosion.
                        damage = 0;
                    } else if (damage > 0) {
                        // remaining damage transfers
                        report = new Report(6130);
                        report.subject = entityId;
                        report.indent(2);
                        report.add(damage);
                        report.add(mek.getLocationAbbr(nextHit));
                        reportVec.addElement(report);

                        // If there are split weapons in this location, mark it as a hit, even if it took no criticalSlots.
                        for (WeaponMounted m : mek.getWeaponList()) {
                            if (m.isSplit()) {
                                if ((m.getLocation() == hit.getLocation()) ||
                                      (m.getLocation() == nextHit.getLocation())) {
                                    mek.setWeaponHit(m);
                                }
                            }
                        }
                        // if this is damage from a nail/rivet gun, and we transfer to a location that has armor, and
                        // BAR >=5, no damage
                        if ((damageType == DamageType.NAIL_RIVET) &&
                              (mek.getArmor(nextHit.getLocation()) > 0) &&
                              (mek.getBARRating(nextHit.getLocation()) >= 5)) {
                            damage = 0;
                            report = new Report(6065);
                            report.subject = entityId;
                            report.indent(2);
                            reportVec.add(report);
                        }
                    }
                }
            } else if (hit.getSpecCrit()) {
                // ok, we dealt damage but didn't go on to internal
                // we get a chance of a crit, using Armor Piercing.
                // unless the armor negates it
                if (Game.rulesManager.getRulesArmor().allowArmorPiercing(mods, hit.getGeneralDamageType())) {
                    mods.specCrits = mods.specCrits + 1;
                }
            }

            // check for breaching
            reportVec.addAll(manager.breachCheck(mek, hit.getLocation(), null, underWater));

            // Deal special effect damage and crits
            dealSpecialCritEffects(mek, reportVec, hit, mods, damageType);

            if (mods.isHeadHit) {
                if (mek.hasAbility(OptionsConstants.MD_DERMAL_ARMOR)
                      || mek.hasAbility(OptionsConstants.MD_DERMAL_CAMO_ARMOR)) {
                    Report r = new Report(6651);
                    r.subject = mek.getId();
                    reportVec.add(r);
                } else {
                    Report.addNewline(reportVec);
                    reportVec.addAll(manager.damageCrew(mek, 1));
                    // Caustic tainted air gets into the damaged cockpit and burns the MekWarrior a second time
                    // (TO:AR p.54).
                    reportVec.addAll(new TaintedAtmosphereHandler(manager).resolveExtraCockpitCrewHit(mek));
                }
            }

            // If the location has run out of internal structure, finally
            // actually
            // destroy it here.
            if ((mek.getInternal(hit) <= 0)) {
                mek.destroyLocation(hit.getLocation());

                // Check for possible engine destruction here
                if (((hit.getLocation() == Mek.LOC_RIGHT_TORSO) || (hit.getLocation() == Mek.LOC_LEFT_TORSO))) {

                    int numEngineHits = mek.getEngineHits();
                    boolean engineExploded = manager.checkEngineExplosion(mek, reportVec, numEngineHits);

                    int hitsToDestroy = 3;
                    if (mek.isSuperHeavy() &&
                          mek.hasEngine() &&
                          (mek.getEngine().getEngineType() == Engine.COMPACT_ENGINE)) {
                        hitsToDestroy = 2;
                    }

                    if (!engineExploded && (numEngineHits >= hitsToDestroy)) {
                        // the third engine hit
                        reportVec.addAll(manager.destroyEntity(mek, "engine destruction"));
                        if (manager.shouldAutoEjectOnDestruction()) {
                            reportVec.addAll(manager.abandonEntity(mek));
                        }
                        mek.setSelfDestructing(false);
                        mek.setSelfDestructInitiated(false);
                    }

                    // Torso destruction in airborne LAM causes immediate crash.
                    if ((mek instanceof LandAirMek) && !mek.isDestroyed() && !mek.isDoomed()) {
                        report = new Report(9710);
                        report.subject = mek.getId();
                        report.addDesc(mek);
                        if (mek.isAirborneVTOLorWIGE()) {
                            reportVec.add(report);
                            manager.crashAirMek(mek,
                                  new PilotingRollData(mek.getId(), TargetRoll.AUTOMATIC_FAIL, "side torso destroyed"),
                                  reportVec);
                        } else if (mek.isAirborne() && mek.isAero()) {
                            reportVec.add(report);
                            reportVec.addAll(manager.processCrash(mek,
                                  ((IAero) mek).getCurrentVelocity(),
                                  mek.getPosition()));
                        }
                    }
                }
            }

            // If damage remains, loop to the next location; if not, be sure to stop here because we may need to
            // refer back to the last *damaged* location again later. (This is safe because at damage <= 0 the loop
            // terminates anyway.)
            if (damage > 0) {
                hit = nextHit;
                updateArmorTypeMap(mods, mek, hit);
            }
            if (damageIS) {
                mods.wasDamageIS = true;
                damageIS = false;
            }
        }
    }

    /**
     * @param reportVec Vector of Reports containing prior reports; usually modded and returned
     * @param entity    Entity carrying the cargo
     * @param cargo     ICarryable being damaged
     * @param damage    Actual amount of incoming damage
     * @param entityId  ID of entity (above)
     */
    private void damageCargo(Vector<Report> reportVec, Entity entity, ICarryable cargo, int damage, int entityId) {
        Report report;
        int damageLeftToCargo = damage;

        double tonnage = cargo.getTonnage();
        boolean cargoDestroyed = cargo.damage(damageLeftToCargo);
        damageLeftToCargo -= (int) Math.ceil(tonnage);

        // if we have destroyed the cargo, remove it, add a report
        // and move on to the next piece of cargo
        if (cargoDestroyed) {
            entity.dropCarriedObject(cargo, false);

            report = new Report(6721);
            report.subject = entityId;
            report.indent(2);
            report.add(cargo.generalName());
            // we have not destroyed the cargo means there is no damage left to report and stop destroying
            // cargo
        } else {
            report = new Report(6720);
            report.subject = entityId;
            report.indent(2);
            report.add(cargo.generalName());
            report.add(Double.toString(cargo.getTonnage()));
        }
        reportVec.addElement(report);
    }

    /**
     * Applies damage to an aerospace unit (fighter, small craft, dropship, etc.).
     *
     * <p>Per Strategic Operations p.116, when a weapon group/bay fires multiple weapons,
     * the threshold critical check uses only a single weapon's damage value (stored in {@link HitData#getSingleAV()}),
     * NOT the total damage from all weapons. The full damage is still applied to the target, but threshold is checked
     * against the single weapon value. This prevents unrealistic threshold criticals from massed small weapons like 22
     * medium lasers (110 damage total, but threshold check uses only 5 damage from one laser).</p>
     *
     * @param reportVec     the vector to add combat reports to
     * @param aero          the aerospace unit taking damage
     * @param hit           the hit location data, including singleAV for weapon groups
     * @param damage        the total damage to apply
     * @param ammoExplosion true if this damage is from an ammo explosion
     * @param damageType    the type of damage (standard, armor-piercing, etc.)
     * @param areaSatArty   true if this is area saturation artillery
     * @param throughFront  true if attack came through front arc
     * @param underWater    true if target is underwater
     * @param nukeS2S       true if this is ship-to-ship nuclear damage
     * @param mods          damage modifiers and state tracking
     */
    public void damageAeroSpace(Vector<Report> reportVec, Aero aero, HitData hit, int damage, boolean ammoExplosion,
          DamageType damageType, boolean areaSatArty, boolean throughFront, boolean underWater, boolean nukeS2S,
          ModsInfo mods) {
        int entityId = aero.getId();
        Report report;
        boolean damageIS = mods.damageIS;

        if (ammoExplosion) {
            if (aero.isAutoEject() &&
                  (!game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) ||
                        (game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) &&
                              aero.isCondEjectAmmo()))) {
                reportVec.addAll(manager.ejectEntity(aero, true, false));
            }
        }

        // booleans to indicate criticalSlots for AT2
        boolean critSI = false;
        boolean critThresh = false;

        // save the relevant damage for damage thresholding
        int damageThisAttack = aero.damageThisPhase;

        // Per SO p.116: For weapon groups/bays, threshold critical checks use only the
        // damage of a SINGLE weapon (singleAV), not the combined damage from all weapons
        // that hit. This prevents massed small weapons from always triggering threshold
        // criticals. The full damage is still applied to the target.
        int threshDamage = damage;
        if ((hit.getSingleAV() > -1) && !game.getOptions()
              .booleanOption(OptionsConstants.ADVANCED_AERO_RULES_AERO_SANITY)) {
            threshDamage = hit.getSingleAV();
        }

        // is this capital-scale damage
        boolean isCapital = hit.isCapital();

        // check capital/standard damage
        if (isCapital && !hit.isDamageInStandardScale() &&
              (!aero.isCapitalScale() ||
                    game.getOptions().booleanOption(OptionsConstants.ADVANCED_AERO_RULES_AERO_SANITY))) {
            damage = 10 * damage;
            threshDamage = 10 * threshDamage;
        }
        if (!isCapital &&
              aero.isCapitalScale() &&
              !game.getOptions().booleanOption(OptionsConstants.ADVANCED_AERO_RULES_AERO_SANITY)) {
            damage = (int) Math.round(damage / 10.0);
            threshDamage = (int) Math.round(threshDamage / 10.0);
        }
        int damage_orig = damage;

        damage = manageDamageTypeReports(aero, reportVec, damage, damageType, hit, false, mods);

        if (ammoExplosion && aero.hasCase()) {
            // damage should be reduced by a factor of 2 for ammo explosions, according to p. 161, TW
            damage /= 2;
            report = new Report(9010);
            report.subject = entityId;
            report.add(damage);
            report.indent(3);
            reportVec.addElement(report);
        }

        damage = applyModularArmorToAero(aero, hit, damage, ammoExplosion, damageIS, reportVec);

        // Allocate the damage
        // first check for ammo explosions on aeros separately, because it must be done before standard to
        // capital damage conversions
        if ((hit.getLocation() == Aero.LOC_AFT) && !damageIS) {
            for (Mounted<?> mAmmo : aero.getAmmo()) {
                if (mAmmo.isDumping() &&
                      !mAmmo.isDestroyed() &&
                      !mAmmo.isHit() &&
                      !(mAmmo.getType() instanceof BombType)) {
                    // doh. explode it
                    reportVec.addAll(manager.explodeEquipment(aero, mAmmo.getLocation(), mAmmo));
                    mAmmo.setHit(true);
                }
            }
        }

        // Report this either way
        if (!ammoExplosion) {
            report = new Report(6065);
            report.subject = entityId;
            report.indent(2);
            report.addDesc(aero);
            report.add(damage);
            if (damageIS) {
                report.messageId = 6070;
            }
            report.add(aero.getLocationAbbr(hit));
            reportVec.addElement(report);
        }

        // Capital fighters receive damage differently
        if (aero.isCapitalFighter()) {
            aero.setCurrentDamage(aero.getCurrentDamage() + damage);
            aero.setCapArmor(aero.getCapArmor() - damage);
            report = new Report(9065);
            report.subject = entityId;
            report.indent(2);
            report.newlines = 0;
            report.addDesc(aero);
            report.add(damage);
            reportVec.addElement(report);
            report = new Report(6085);
            report.subject = entityId;
            report.add(Math.max(aero.getCapArmor(), 0));
            reportVec.addElement(report);
            // check to see if this destroyed the entity
            if (aero.getCapArmor() <= 0) {
                // Lets auto-eject if we can!
                // Aeros eject if the SI Destroyed switch is on
                if (aero.isAutoEject() &&
                      (!game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) ||
                            (game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) &&
                                  aero.isCondEjectSIDest()))) {
                    reportVec.addAll(manager.ejectEntity(aero, true, false));
                }
                reportVec.addAll(manager.destroyEntity(aero, "Structural Integrity Collapse"));
                aero.doDisbandDamage();
                aero.setCapArmor(0);
                if (hit.getAttackerId() != Entity.NONE) {
                    manager.creditKill(aero, game.getEntity(hit.getAttackerId()));
                }
            }
            // chance of critical hit if damage exceeds threshold
            if (threshDamage > aero.getThresh(hit.getLocation())) {
                critThresh = true;
                aero.setCritThresh(true);
            }
            // check for aero crits from natural 12 or threshold; LAMs take damage as meks
            int armorDamage = damage + aero.damageThisPhase - damageThisAttack;
            if (armorDamage > 0 && aero.getCapArmor() > 0) {
                checkAeroArmorPiercing(reportVec, aero, hit, armorDamage, mods);
            }
            manager.checkAeroCrits(reportVec, aero, hit, damage_orig, critThresh, critSI, ammoExplosion, nukeS2S);

            // Return early
            return;
        }

        damage = applyEntityArmorDamage(aero, hit, damage, ammoExplosion, damageIS, areaSatArty, reportVec, mods);
        int armorDamage = aero.damageThisPhase - damageThisAttack;
        if (damage == 0 && armorDamage > 0) {
            checkAeroArmorPiercing(reportVec, aero, hit, armorDamage, mods);
        }

        if (damage > 0) {
            // If this is an Aero, then I need to apply internal damage
            // to the SI after halving it. Return from here to prevent
            // further processing

            // check for large craft ammo explosions here: damage vented through armor, excess
            // dissipating, much like Tank CASE.
            if (ammoExplosion && aero.isLargeCraft()) {
                aero.damageThisPhase += damage;
                report = new Report(6128);
                report.subject = entityId;
                report.indent(2);
                report.add(damage);
                int loc = hit.getLocation();
                //Roll for broadside weapons so fore/aft side armor facing takes the damage
                if (loc == Warship.LOC_LBS) {
                    int locRoll = Compute.d6();
                    if (locRoll < 4) {
                        loc = Jumpship.LOC_FLS;
                    } else {
                        loc = Jumpship.LOC_ALS;
                    }
                }
                if (loc == Warship.LOC_RBS) {
                    int locRoll = Compute.d6();
                    if (locRoll < 4) {
                        loc = Jumpship.LOC_FRS;
                    } else {
                        loc = Jumpship.LOC_ARS;
                    }
                }
                report.add(aero.getLocationAbbr(loc));
                reportVec.add(report);
                if (damage > aero.getArmor(loc)) {
                    aero.setArmor(IArmorState.ARMOR_DESTROYED, loc);
                    report = new Report(6090);
                } else {
                    aero.setArmor(aero.getArmor(loc) - damage, loc);
                    report = new Report(6085);
                    report.add(aero.getArmor(loc));
                }
                report.subject = entityId;
                report.indent(3);
                reportVec.add(report);
                damage = 0;
            }

            // check for overpenetration
            if (game.getOptions().booleanOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_OVER_PENETRATE)) {
                int opRoll = Compute.d6(1);
                if (((aero instanceof Jumpship) && !(aero instanceof Warship) && (opRoll > 3)) ||
                      ((aero instanceof Dropship) && (opRoll > 4)) ||
                      ((aero instanceof Warship) && (aero.getOSI() <= 30) && (opRoll > 5))) {
                    // over-penetration happened
                    report = new Report(9090);
                    report.subject = entityId;
                    report.newlines = 0;
                    reportVec.addElement(report);
                    int new_loc = aero.getOppositeLocation(hit.getLocation());
                    damage = Math.min(damage, aero.getArmor(new_loc));
                    // We don't want to deal negative damage
                    damage = Math.max(damage, 0);
                    report = new Report(6065);
                    report.subject = entityId;
                    report.indent(2);
                    report.newlines = 0;
                    report.addDesc(aero);
                    report.add(damage);
                    report.add(aero.getLocationAbbr(new_loc));
                    reportVec.addElement(report);
                    aero.setArmor(aero.getArmor(new_loc) - damage, new_loc);
                    if ((aero instanceof Warship) || (aero instanceof Dropship)) {
                        damage = 2;
                    } else {
                        damage = 0;
                    }
                }
            }

            // divide damage in half
            // do not divide by half if it is an ammo explosion
            // Minimum SI damage is now 1 (per errata: https://bg.battletech.com/forums/index.php?topic=81913.0 )
            if (!ammoExplosion &&
                  !nukeS2S &&
                  !game.getOptions().booleanOption(OptionsConstants.ADVANCED_AERO_RULES_AERO_SANITY)) {
                damage = (int) Math.round(damage / 2.0);
                critSI = true;
            }

            // Now apply damage to the structural integrity
            aero.setSI(aero.getSI() - damage);
            aero.damageThisPhase += damage;
            // send the report
            report = new Report(1210);
            report.subject = entityId;
            report.newlines = 1;
            if (!ammoExplosion) {
                report.messageId = 9005;
            }
            //Only for fighters
            if (ammoExplosion && !aero.isLargeCraft()) {
                report.messageId = 9006;
            }
            report.add(damage);
            report.add(Math.max(aero.getSI(), 0));
            reportVec.addElement(report);
            // check to see if this would destroy the ASF
            if (aero.getSI() <= 0) {
                // Lets auto-eject if we can!
                if (aero.isAutoEject() &&
                      (!game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) ||
                            (game.getOptions().booleanOption(OptionsConstants.RPG_CONDITIONAL_EJECTION) &&
                                  aero.isCondEjectSIDest()))) {
                    reportVec.addAll(manager.ejectEntity(aero, true, false));
                } else {
                    reportVec.addAll(manager.destroyEntity(aero,
                          "Structural Integrity Collapse",
                          damageType != DamageType.CRASH));
                }
                aero.setSI(0);
                if (hit.getAttackerId() != Entity.NONE) {
                    manager.creditKill(aero, game.getEntity(hit.getAttackerId()));
                }
            }
        }

        // Damage _applied_ by this attack should be original damageThisPhase minus current value
        damageThisAttack = aero.damageThisPhase - damageThisAttack;

        // chance of critical hit if damage exceeds threshold
        // Per SO p.116: For weapon groups, use singleAV for threshold check (single weapon damage)
        // For non-weapon-groups, use actual damage applied (which accounts for armor reductions)
        int threshCheckDamage = (hit.getSingleAV() > -1) ? threshDamage : damageThisAttack;
        if (threshCheckDamage > aero.getThresh(hit.getLocation())) {
            critThresh = true;
            aero.setCritThresh(true);
        }

        manager.checkAeroCrits(reportVec, aero, hit, damageThisAttack, critThresh, critSI, ammoExplosion, nukeS2S);
    }

    /** Core p.191 adds an independent ammo check using the struck location's aerospace critical (TW pp.237-239). */
    private void checkAeroArmorPiercing(Vector<Report> reports, Aero aero, HitData hit, int damage, ModsInfo mods) {
        if (hit.getSpecCrit() && hit.getGeneralDamageType() == HitDamageType.DAMAGE_ARMOR_PIERCING
              && Game.rulesManager.getRulesAmmo().armorPiercingAffectsAerospace()
              && Game.rulesManager.getRulesArmor().allowArmorPiercing(mods, hit.getGeneralDamageType())) {
            reports.addAll(manager.criticalAero(aero, hit.getLocation(), hit.getSpecCritMod(),
                  "Armor-piercing ammunition", 8, damage, hit.isCapital()));
        }
    }

    /**
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     * @param tank          Tank entity we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     * @param mods          damage modifiers and state tracking
     */
    public void damageTank(Vector<Report> reportVec, Tank tank, HitData hit, int damage, boolean ammoExplosion,
          DamageType damageType, boolean areaSatArty, boolean throughFront, boolean underWater, boolean nukeS2S,
          ModsInfo mods) {
        int entityId = tank.getId();
        boolean damageIS = mods.damageIS;
        Report report;

        HitData nextHit = null;

        damage = manageDamageTypeReports(tank, reportVec, damage, damageType, hit, false, mods);

        // adjust VTOL rotor damage
        if ((tank instanceof VTOL) &&
              (hit.getLocation() == VTOL.LOC_ROTOR) &&
            (hit.getGeneralDamageType() != HitDamageType.DAMAGE_PHYSICAL
             && hit.getGeneralDamageType() != HitDamageType.DAMAGE_PHYSICAL_NONATTACK) &&
              !game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_FULL_ROTOR_HITS)) {
            damage = (damage + 9) / 10;
        }

        // Allocate the damage
        while (damage > 0) {

            // Report this either way
            report = new Report(6065);
            report.subject = entityId;
            report.indent(2);
            report.addDesc(tank);
            report.add(damage);
            if (damageIS) {
                report.messageId = 6070;
            }
            report.add(tank.getLocationAbbr(hit));
            reportVec.addElement(report);

            // A carried Bridge-Layer (AVLB) folding bridge absorbs hits to its location - or, on a Support Vehicle, to
            // the turret - before armor (TM p.242 / TW).
            damage = applyBridgeLayerAbsorption(tank, hit, damage, ammoExplosion, mods, reportVec);

            damage = applyModularArmor(tank, hit, damage, ammoExplosion, damageIS, reportVec);

            // Destroy searchlights on 7+ (torso hits on meks). Only when damage actually reached the location: a hit
            // fully absorbed by a carried bridge (or modular armor) hit that protection, not the location's equipment.
            if (tank.hasSearchlight() && (damage > 0)) {
                boolean spotlightHittable = isSpotlightHittable(tank, hit);
                if (spotlightHittable) {
                    Roll diceRoll = Compute.rollD6(2);
                    report = new Report(6072);
                    report.indent(2);
                    report.subject = entityId;
                    report.add("7+");
                    report.add("Searchlight");
                    report.add(diceRoll);
                    reportVec.addElement(report);

                    if (diceRoll.getIntValue() >= 7) {
                        report = new Report(6071);
                        report.subject = entityId;
                        report.indent(2);
                        report.add("Searchlight");
                        reportVec.addElement(report);
                        tank.destroyOneSearchlight();
                    }
                }
            }

            if (!damageIS) {
                // Does an exterior passenger absorb some damage?
                damage = handleExternalPassengerDamage(tank, hit, damage, ammoExplosion, damageType, reportVec);
                if (damage == 0) {
                    // Return our description.
                    return;
                }
                // is this a mek/tank dumping ammo being hit in the rear torso?
                if (hit.getLocation() == (tank instanceof SuperHeavyTank ? SuperHeavyTank.LOC_REAR : Tank.LOC_REAR)) {
                    for (Mounted<?> mAmmo : tank.getAmmo()) {
                        if (mAmmo.isDumping() && !mAmmo.isDestroyed() && !mAmmo.isHit()) {
                            // doh. explode it
                            reportVec.addAll(manager.explodeEquipment(tank, mAmmo.getLocation(), mAmmo));
                            mAmmo.setHit(true);
                        }
                    }
                }
            }

            damage = applyEntityArmorDamage(tank, hit, damage, ammoExplosion, damageIS, areaSatArty, reportVec, mods);

            // Apply CASE II first
            damage = Game.rulesManager.getRulesExplosions().applyCASEIIDamageReduction(tank, hit, damage, ammoExplosion,
                  reportVec);

            // Apply Tank CASE here
            damage = applyTankCASEDamageReduction(tank, hit, damage, ammoExplosion, reportVec);

            // is there damage remaining?
            if (damage > 0) {

                // is there internal structure in the location hit?
                if (tank.getInternal(hit) > 0) {

                    // Now we need to consider alternate structure types!
                    if ((tank.getInternal(hit) > damage)) {
                        // internal structure absorbs all damage
                        tank.setInternal(tank.getInternal(hit) - damage, hit);
                        // Triggers a critical hit on Vehicles and Meks.
                        mods.crits++;
                        mods.tookInternalDamage = true;
                        // Alternate structures don't affect our damage total
                        // for later PSR purposes, so use the previously stored
                        // value here as necessary.
                        tank.damageThisPhase += damage;
                        damage = 0;
                        report = new Report(6100);
                        report.subject = entityId;
                        report.indent(3);
                        report.add(tank.getInternal(hit));
                        reportVec.addElement(report);
                    } else {
                        // Triggers a critical hit on Vehicles and Meks.
                        mods.crits++;
                        // damage transfers, maybe
                        int absorbed = Math.max(tank.getInternal(hit), 0);

                        // Platoon, Trooper, or Section Destroyed message
                        report = new Report(1210);
                        report.subject = entityId;
                        report.messageId = 6115;
                        report.indent(3);
                        reportVec.addElement(report);

                        // Troopers riding on a location
                        // all die when the location is destroyed.
                        Entity passenger = tank.getExteriorUnitAt(hit.getLocation(), hit.isRear());
                        if ((passenger != null) && !passenger.isDoomed()) {
                            HitData passHit = passenger.getTrooperAtLocation(hit, tank);
                            // ensures a kill
                            passHit.setEffect(HitData.EFFECT_CRITICAL);
                            if (passenger.getInternal(passHit) > 0) {
                                reportVec.addAll(damageEntity(new DamageInfo(passenger, passHit, damage)));
                            }
                            passHit = new HitData(hit.getLocation(), !hit.isRear());
                            passHit = passenger.getTrooperAtLocation(passHit, tank);
                            // ensures a kill
                            passHit.setEffect(HitData.EFFECT_CRITICAL);
                            if (passenger.getInternal(passHit) > 0) {
                                reportVec.addAll(damageEntity(new DamageInfo(passenger, passHit, damage)));
                            }
                        }

                        // Mark off the internal structure here, but *don't*
                        // destroy the location just yet -- there are checks
                        // still to run!
                        tank.setInternal(0, hit);
                        tank.damageThisPhase += absorbed;
                        damage -= absorbed;
                    }
                }

                if (tank.getInternal(hit) <= 0) {
                    // the internal structure is gone, what are the transfer potentials?
                    nextHit = tank.getTransferLocation(hit);
                    if (nextHit.getLocation() == Entity.LOC_DESTROYED) {

                        boolean engineExploded = manager.checkEngineExplosion(tank,
                              reportVec,
                              tank.engineHitsThisPhase);

                        if (!engineExploded) {
                            // Entity destroyed. Ammo explosions are
                            // neither survivable nor salvageable.
                            // Only ammo explosions in the CT are devastating.
                            reportVec.addAll(manager.destroyEntity(tank,
                                  "damage",
                                  !ammoExplosion,
                                  !((ammoExplosion || areaSatArty))));

                            if ((hit.getLocation() == Mek.LOC_HEAD) ||
                                  ((hit.getLocation() == Mek.LOC_CENTER_TORSO) && (ammoExplosion || areaSatArty))) {
                                tank.getCrew().setDoomed(true);
                            }
                            if (manager.shouldAutoEjectOnDestruction()) {
                                reportVec.addAll(manager.abandonEntity(tank));
                            }
                        }

                        // nowhere for further damage to go
                        damage = 0;
                    } else if (nextHit.getLocation() == Entity.LOC_NONE) {
                        // The rest of the damage is wasted.
                        damage = 0;
                    } else if (ammoExplosion && tank.locationHasCase(hit.getLocation())) {
                        // Remaining damage prevented by CASE
                        report = new Report(6125);
                        report.subject = entityId;
                        report.add(damage);
                        report.indent(3);
                        reportVec.addElement(report);

                        // The target takes no more damage from the explosion.
                        damage = 0;
                    } else if (damage > 0) {
                        // remaining damage transfers
                        report = new Report(6130);
                        report.subject = entityId;
                        report.indent(2);
                        report.add(damage);
                        report.add(tank.getLocationAbbr(nextHit));
                        reportVec.addElement(report);

                        // If there are split weapons in this location, mark it as a hit, even if it took no criticalSlots.
                        for (WeaponMounted m : tank.getWeaponList()) {
                            if (m.isSplit()) {
                                if ((m.getLocation() == hit.getLocation()) ||
                                      (m.getLocation() == nextHit.getLocation())) {
                                    tank.setWeaponHit(m);
                                }
                            }
                        }
                        // if this is damage from a nail/rivet gun, and we transfer to a location that has armor, and
                        // BAR >=5, no damage
                        if ((damageType == DamageType.NAIL_RIVET) &&
                              (tank.getArmor(nextHit.getLocation()) > 0) &&
                              (tank.getBARRating(nextHit.getLocation()) >= 5)) {
                            damage = 0;
                            report = new Report(6065);
                            report.subject = entityId;
                            report.indent(2);
                            reportVec.add(report);
                        }
                    }
                }
            } else if (hit.getSpecCrit()) {
                // ok, we dealt damage but didn't go on to internal
                // we get a chance of a crit, using Armor Piercing.
                // unless the armor negates it
                if (Game.rulesManager.getRulesArmor().allowArmorPiercing(mods, hit.getGeneralDamageType())) {
                    mods.specCrits = mods.specCrits + 1;
                }
            }

            // check for breaching
            reportVec.addAll(manager.breachCheck(tank, hit.getLocation(), null, underWater));

            // Deal special effect damage and crits
            dealSpecialCritEffects(tank, reportVec, hit, mods, damageType);

            // If the location has run out of internal structure, finally actually destroy it here. *EXCEPTION:* Aero
            // units have 0 internal structure in every location by default and are handled elsewhere, so they get a
            // bye.
            if ((tank.getInternal(hit) <= 0)) {
                tank.destroyLocation(hit.getLocation());
            }

            // If damage remains, loop to the next location; if not, be sure to stop here because we may need to
            // refer back to the last *damaged* location again later. (This is safe because at damage <= 0 the loop
            // terminates anyway.)
            if (damage > 0) {
                hit = nextHit;
                updateArmorTypeMap(mods, tank, hit);
            }
            if (damageIS) {
                mods.wasDamageIS = true;
                damageIS = false;
            }
        }
    }

    /**
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     * @param hhw           HandheldWeapon entity we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     * @param mods          damage modifiers and state tracking
     */
    /**
     * Applies weapon damage to an Advanced Building entity (TO:AR p. 118). The building's armour and Construction
     * Factor live per hex, so the hit is resolved through the same building damage method map buildings use, which
     * also makes the damage threshold critical hit check for the hex.
     *
     * @param reportVec the phase report to add to
     * @param building  the building entity that was hit
     * @param hit       the hit data; its location selects the hex and level, and its attacker id is used to pick the
     *                  nearest standing hex of a multi-hex building
     * @param damage    the damage to apply
     */
    private void damageBuildingEntity(Vector<Report> reportVec, AbstractBuildingEntity building, HitData hit,
          int damage) {
        Coords hitCoords = resolveBuildingHitCoords(building, hit);
        if (hitCoords == null) {
            logger.warn("[BuildingDamage] {} has no standing hex for hit location {}; {} damage discarded",
                  building.getShortName(), hit.getLocation(), damage);
            return;
        }
        int level = building.getLocationLevel(hit.getLocation());
        logger.debug("[BuildingDamage] {} takes {} damage in hex {} level {}", building.getShortName(), damage,
              hitCoords, level);
        reportVec.addAll(manager.damageBuilding(building, damage, " takes ", hitCoords, level));
    }

    /**
     * Picks the hex of a building entity that a hit lands in. Single-hex buildings and hits with no known attacker use
     * the hex the hit location belongs to. For a multi-hex building the attacker strikes the standing hex nearest to
     * it, with ties broken at random.
     *
     * @return the hex to damage, or {@code null} if the building has no standing hex left
     */
    private @Nullable Coords resolveBuildingHitCoords(AbstractBuildingEntity building, HitData hit) {
        List<Coords> standingHexes = building.getCoordsList().stream()
              .filter(building::hasCFIn)
              .toList();
        Coords locationCoords = building.getLocationCoords(hit.getLocation());
        Entity attacker = game.getEntity(hit.getAttackerId());
        boolean attackerPositionKnown = (attacker != null) && (attacker.getPosition() != null);
        if (!attackerPositionKnown || (standingHexes.size() <= 1)) {
            if (locationCoords != null) {
                return locationCoords;
            }
            return standingHexes.isEmpty() ? null : standingHexes.getFirst();
        }
        Coords attackerPosition = attacker.getPosition();
        int nearestDistance = standingHexes.stream()
              .mapToInt(hex -> hex.distance(attackerPosition))
              .min()
              .orElse(0);
        List<Coords> nearestHexes = standingHexes.stream()
              .filter(hex -> hex.distance(attackerPosition) == nearestDistance)
              .toList();
        return nearestHexes.get(Compute.randomInt(nearestHexes.size()));
    }

    public void damageHandheldWeapon(Vector<Report> reportVec, HandheldWeapon hhw, HitData hit, int damage,
          boolean ammoExplosion,
          DamageType damageType, boolean areaSatArty, boolean throughFront, boolean underWater, boolean nukeS2S,
          ModsInfo mods) {
        int entityId = hhw.getId();
        boolean damageIS = mods.damageIS;
        Report report;

        HitData nextHit = null;

        damage = manageDamageTypeReports(hhw, reportVec, damage, damageType, hit, false, mods);

        // Allocate the damage
        while (damage > 0) {

            // Report this either way
            report = new Report(6065);
            report.subject = entityId;
            report.indent(2);
            report.addDesc(hhw);
            report.add(damage);
            if (damageIS) {
                report.messageId = 6070;
            }
            report.add(hhw.getLocationAbbr(hit));
            reportVec.addElement(report);

            damage = applyModularArmor(hhw, hit, damage, ammoExplosion, damageIS, reportVec);

            damage = applyEntityArmorDamage(hhw, hit, damage, ammoExplosion, damageIS, areaSatArty, reportVec, mods);

            // Apply CASE II first
            damage = Game.rulesManager.getRulesExplosions().applyCASEIIDamageReduction(hhw, hit, damage, ammoExplosion,
                  reportVec);

            // is there damage remaining?
            if (damage > 0) {

                if (hhw.getInternal(hit) <= 0) {
                    // the internal structure is gone, what are the transfer potentials?
                    nextHit = hhw.getTransferLocation(hit);
                    if ((nextHit.getLocation() == Entity.LOC_DESTROYED) || (nextHit.getLocation() == Entity.LOC_NONE)) {
                        // TODO: Implement HHW Damage Transfer - what if on lift hoist?
                        //  I think it might be better to rework HHWs form standalone Entitys to a collection of
                        //  Mounted that can be added to another unit's Mounted, which would remove the need for
                        //  complicated handling here.
                    }
                }
            } else if (hit.getSpecCrit()) {
                // ok, we dealt damage but didn't go on to internal
                // we get a chance of a crit, using Armor Piercing.
                // unless the armor negates it
                if (Game.rulesManager.getRulesArmor().allowArmorPiercing(mods, hit.getGeneralDamageType())) {
                    mods.specCrits = mods.specCrits + 1;
                }
            }

            // Deal special effect damage and crits
            dealSpecialCritEffects(hhw, reportVec, hit, mods, damageType);

            // If the location has run out of internal structure, finally actually destroy it here. *EXCEPTION:* Aero
            // units have 0 internal structure in every location by default and are handled elsewhere, so they get a
            // bye.
            if ((hhw.getInternal(hit) <= 0) && damage > 0) {
                damage = 0;
                hhw.destroyLocation(hit.getLocation());
            }

            // If damage remains, loop to the next location; if not, be sure to stop here because we may need to
            // refer back to the last *damaged* location again later. (This is safe because at damage <= 0 the loop
            // terminates anyway.)
            if (damage > 0) {
                hit = nextHit;
            }
            if (damageIS) {
                mods.wasDamageIS = true;
                damageIS = false;
            }
        }
    }

    /**
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     * @param entity        Squadron Fighter entity we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param damageIS      Whether damage is going straight to the internal structure
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     */
    public void damageSquadronFighter(Vector<Report> reportVec, Entity entity, HitData hit, int damage,
          boolean ammoExplosion, DamageType damageType, boolean damageIS, boolean areaSatArty, boolean throughFront,
          boolean underWater, boolean nukeS2S) {
        List<Entity> fighters = entity.getActiveSubEntities();

        if (fighters.isEmpty()) {
            return;
        }
        Entity fighter = fighters.get(hit.getLocation());
        HitData newHit = fighter.rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_FRONT);
        newHit.setBoxCars(hit.rolledBoxCars());
        newHit.setGeneralDamageType(hit.getGeneralDamageType());
        newHit.setCapital(hit.isCapital());
        newHit.setDamageInStandardScale(hit.isDamageInStandardScale());
        newHit.setCapMisCritMod(hit.getCapMisCritMod());
        newHit.setSingleAV(hit.getSingleAV());
        newHit.setFirstHit(hit.isFirstHit());
        if (hit.getSpecCrit()) {
            newHit.setSpecCriticalModifier(hit.getSpecCritMod());
        }
        newHit.setAttackerId(hit.getAttackerId());
        damageEntity(fighter,
              newHit,
              damage,
              ammoExplosion,
              damageType,
              damageIS,
              areaSatArty,
              throughFront,
              underWater,
              nukeS2S,
              reportVec);
    }

    /**
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     * @param entity        BA squad entity we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param damageIS      Whether damage is going straight to the internal structure
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     * @param mods          damage modifiers and state tracking
     */
    public void damageMultipleBAs(Vector<Report> reportVec, Entity entity, HitData hit, int damage,
          boolean ammoExplosion, DamageType damageType, boolean damageIS, boolean areaSatArty, boolean throughFront,
          boolean underWater, boolean nukeS2S, ModsInfo mods) {
        BattleArmor battleArmor = (BattleArmor) entity;
        Report report;
        report = new Report(6044);
        report.subject = entity.getId();
        report.indent(2);
        reportVec.add(report);
        for (int i = 0; i < (battleArmor).getSquadSize(); i++) {
            hit.setLocation(BattleArmor.LOC_TROOPER_1 + i);
            if (battleArmor.getInternal(hit) > 0) {
                // damageBA writes to reportVec on its own.
                damageBA(reportVec,
                      battleArmor,
                      hit,
                      damage,
                      ammoExplosion,
                      damageType,
                      areaSatArty,
                      throughFront,
                      underWater,
                      nukeS2S,
                      mods);
            }
        }
    }

    /**
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     * @param battleArmor   BA entity we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     * @param mods          damage modifiers and state tracking
     */
    public void damageBA(Vector<Report> reportVec, BattleArmor battleArmor, HitData hit, int damage,
          boolean ammoExplosion, DamageType damageType, boolean areaSatArty, boolean throughFront, boolean underWater,
          boolean nukeS2S, ModsInfo mods) {
        final boolean eiStatus = battleArmor.hasActiveEiCockpit();
        final boolean vacuum = game.getPlanetaryConditions().getAtmosphere().isLighterThan(Atmosphere.THIN);
        int entityId = battleArmor.getId();
        boolean damageIS = mods.damageIS;
        HitData nextHit = null;
        Report report;

        // check for critical hit/miss vs. a BA
        if (mods.crits > 0) {
            // possible critical miss if the rerolled location isn't alive
            if ((hit.getLocation() >= battleArmor.locations()) || (battleArmor.getInternal(hit.getLocation()) <= 0)) {
                report = new Report(6037);
                report.add(hit.getLocation());
                report.subject = entityId;
                report.indent(2);
                reportVec.addElement(report);
                return;
            }
            // otherwise critical hit
            report = new Report(6225);
            report.add(battleArmor.getLocationAbbr(hit));
            report.subject = entityId;
            report.indent(2);
            reportVec.addElement(report);

            mods.clearCriticalChecks();

            damage = Math.max(battleArmor.getInternal(hit.getLocation()) + battleArmor.getArmor(hit.getLocation()),
                  damage);
        }

        // Is the squad in vacuum?
        if (!battleArmor.isDestroyed() && !battleArmor.isDoomed() && vacuum) {
            // PBI. Double damage.
            damage *= 2;
            report = new Report(6041);
            report.subject = entityId;
            report.indent(2);
            reportVec.addElement(report);
        }

        damage = manageDamageTypeReports(battleArmor, reportVec, damage, damageType, hit, false, mods);

        // BA using EI implants receive +1 damage from attacks
        damage += (eiStatus) ? 1 : 0;

        // Allocate the damage
        while (damage > 0) {

            // was the section destroyed earlier this phase?
            if (battleArmor.getInternal(hit) == IArmorState.ARMOR_DOOMED) {
                // cannot transfer a through armor crit if so
                mods.clearCriticalChecks();
            }
            if (!ammoExplosion && (battleArmor.getArmor(hit) > 0) && !damageIS) {
                damage = applyEntityArmorDamage(battleArmor,
                      hit,
                      damage,
                      false,
                      damageIS,
                      areaSatArty,
                      reportVec,
                      mods);
            }

            if (damage > 0) {

                // Report this either way
                report = new Report(6065);
                report.subject = entityId;
                report.indent(2);
                report.addDesc(battleArmor);
                report.add(damage);
                if (damageIS) {
                    report.messageId = 6070;
                }
                report.add(battleArmor.getLocationAbbr(hit));
                reportVec.addElement(report);

                // is there internal structure in the location hit?
                if (battleArmor.getInternal(hit) > 0) {
                    // Now we need to consider alternate structure types!
                    if ((battleArmor.getInternal(hit) > damage)) {
                        // internal structure absorbs all damage
                        battleArmor.setInternal(battleArmor.getInternal(hit) - damage, hit);
                        mods.tookInternalDamage = true;
                        battleArmor.damageThisPhase = damage;
                        damage = 0;
                        report = new Report(6100);
                        report.subject = entityId;
                        report.indent(3);
                        report.add(battleArmor.getInternal(hit));
                        reportVec.addElement(report);
                    } else {
                        // damage transfers, maybe
                        int absorbed = Math.max(battleArmor.getInternal(hit), 0);

                        // Platoon, Trooper, or Section Destroyed message
                        report = new Report(1210);
                        report.subject = entityId;
                        report.messageId = 6110;
                        report.indent(3);
                        reportVec.addElement(report);

                        // BA inferno explosions
                        int infernos = 0;
                        for (Mounted<?> m : battleArmor.getEquipment()) {
                            if (m.getType() instanceof AmmoType at) {
                                if (((at.getAmmoType() == AmmoType.AmmoTypeEnum.SRM) || (at.getAmmoType()
                                      == AmmoType.AmmoTypeEnum.MML)) &&
                                      (at.getMunitionType().contains(AmmoType.Munitions.M_INFERNO))) {
                                    infernos += at.getRackSize() * m.getHittableShotsLeft();
                                }
                            } else if (m.getType().hasFlag(MiscType.F_FIRE_RESISTANT)) {
                                // immune to inferno explosion
                                infernos = 0;
                                break;
                            }
                        }
                        if (infernos > 0) {
                            Roll diceRoll = Compute.rollD6(2);
                            report = new Report(6680);
                            report.add(diceRoll);
                            reportVec.add(report);

                            if (diceRoll.getIntValue() >= 8) {
                                Coords c = battleArmor.getPosition();
                                if (c == null) {
                                    Entity transport = game.getEntity(battleArmor.getTransportId());
                                    if (transport != null) {
                                        c = transport.getPosition();
                                    }
                                    manager.getMainPhaseReport()
                                          .addAll(manager.deliverInfernoMissiles(battleArmor, battleArmor, infernos));
                                }
                                if (c != null) {
                                    manager.getMainPhaseReport()
                                          .addAll(manager.deliverInfernoMissiles(battleArmor,
                                                new HexTarget(c, Targetable.TYPE_HEX_ARTILLERY),
                                                infernos));
                                }
                            }
                        }

                        // Mark off the internal structure here, but *don't*
                        // destroy the location just yet -- there are checks
                        // still to run!
                        battleArmor.setInternal(0, hit);
                        battleArmor.damageThisPhase += absorbed;
                        damage -= absorbed;
                    }
                }
                if (battleArmor.getInternal(hit) <= 0) {
                    // the internal structure is gone, what are the transfer
                    // potentials?
                    nextHit = battleArmor.getTransferLocation(hit);
                    if (nextHit.getLocation() == Entity.LOC_DESTROYED) {

                        // Entity destroyed.
                        reportVec.addAll(
                              manager.destroyEntity(battleArmor, "damage", true, false)
                        );

                        // nowhere for further damage to go
                        damage = 0;
                    } else if (nextHit.getLocation() == Entity.LOC_NONE) {
                        // The rest of the damage is wasted.
                        damage = 0;
                    } else if (ammoExplosion && battleArmor.locationHasCase(hit.getLocation())) {
                        // Remaining damage prevented by CASE
                        report = new Report(6125);
                        report.subject = entityId;
                        report.add(damage);
                        report.indent(3);
                        reportVec.addElement(report);

                        // The target takes no more damage from the explosion.
                        damage = 0;
                    } else if (damage > 0) {
                        // remaining damage transfers
                        report = new Report(6130);
                        report.subject = entityId;
                        report.indent(2);
                        report.add(damage);
                        report.add(battleArmor.getLocationAbbr(nextHit));
                        reportVec.addElement(report);

                        // If there are split weapons in this location, mark it
                        // as a hit, even if it took no criticalSlots.
                        for (WeaponMounted m : battleArmor.getWeaponList()) {
                            if (m.isSplit()) {
                                if ((m.getLocation() == hit.getLocation()) ||
                                      (m.getLocation() == nextHit.getLocation())) {
                                    battleArmor.setWeaponHit(m);
                                }
                            }
                        }
                        // if this is damage from a nail/rivet gun, and we
                        // transfer
                        // to a location that has armor, and BAR >=5, no damage
                        if ((damageType == DamageType.NAIL_RIVET) &&
                              (battleArmor.getArmor(nextHit.getLocation()) > 0) &&
                              (battleArmor.getBARRating(nextHit.getLocation()) >= 5)) {
                            damage = 0;
                            report = new Report(6065);
                            report.subject = entityId;
                            report.indent(2);
                            reportVec.add(report);
                        }
                    }
                }
            } else if (hit.getSpecCrit()) {
                // ok, we dealt damage but didn't go on to internal
                // we get a chance of a crit, using Armor Piercing.
                // unless the armor negates it
                if (Game.rulesManager.getRulesArmor().allowArmorPiercing(mods, hit.getGeneralDamageType())) {
                    mods.specCrits = mods.specCrits + 1;
                }
            }
            // check for breaching
            reportVec.addAll(manager.breachCheck(battleArmor, hit.getLocation(), null, underWater));

            // A damaged suit lets a toxic atmosphere in, which can kill the trooper whatever armor is left (TO:AR
            // p.54).
            reportVec.addAll(new TaintedAtmosphereHandler(manager).resolveBattleArmorSuitBreach(battleArmor,
                  hit.getLocation()));

            // Special crits
            dealSpecialCritEffects(battleArmor, reportVec, hit, mods, damageType);

            // If the location has run out of internal structure, finally actually destroy it here. *EXCEPTION:* Aero
            // units have 0 internal structure in every location by default and are handled elsewhere, so they get a
            // bye.
            if ((battleArmor.getInternal(hit) <= 0)) {
                battleArmor.destroyLocation(hit.getLocation());
            }

            // If damage remains, loop to the next location; if not, be sure to stop here because we may need to
            // refer back to the last *damaged* location again later. (This is safe because at damage <= 0 the loop
            // terminates anyway.)
            if (damage > 0) {
                hit = nextHit;
                // Need to update armor status for the new location
                updateArmorTypeMap(mods, battleArmor, hit);
            }
            if (damageIS) {
                mods.wasDamageIS = true;
                damageIS = false;
            }
        }
    }

    /**
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     * @param infantry      Infantry squad/platoon entity we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Type of damage, mainly used for specialized armor
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param throughFront  Through front arc or no, for some specialized armors
     * @param underWater    Whether damage is being dealt underwater, for breach check
     * @param nukeS2S       Whether damage is from a nuclear weapon
     * @param mods          damage modifiers and state tracking
     */
    /**
     * Applies what a tainted atmosphere does to damage a conventional infantry platoon is taking, TO:AR p.54.
     * Radiological or poisonous tainted air doubles the damage the way a vacuum already does, and caustic tainted air
     * adds 1D6 on top of any weapon attack. Neither applies to damage that is already infantry-origin - the platoon's
     * own exposure damage, for instance - which is what {@link HitData#isIgnoreInfantryDoubleDamage()} marks.
     *
     * @param infantry  the platoon taking the damage
     * @param reportVec the phase reports, appended to when the atmosphere changes the damage
     * @param damage    the damage worked out so far
     * @param hit       the hit being resolved
     *
     * @return the damage after the atmosphere has had its say
     */
    private int applyAtmosphericTaintToInfantryDamage(ConvInfantry infantry, Vector<Report> reportVec, int damage,
          HitData hit) {
        if (infantry.isDestroyed() || infantry.isDoomed() || hit.isIgnoreInfantryDoubleDamage()) {
            return damage;
        }
        AtmosphericTaint atmosphericTaint = game.getPlanetaryConditions().getAtmosphericTaint();

        if (TaintedAtmosphereRules.doublesInfantryDamage(atmosphericTaint)) {
            damage *= 2;
            Report report = new Report(7717);
            report.subject = infantry.getId();
            report.indent(2);
            reportVec.addElement(report);
        }

        int extraDamageDice = TaintedAtmosphereRules.getExtraInfantryAttackDamageDice(atmosphericTaint);
        if (extraDamageDice > 0) {
            int extraDamage = Compute.d6(extraDamageDice);
            damage += extraDamage;
            Report report = new Report(7718);
            report.subject = infantry.getId();
            report.indent(2);
            report.add(extraDamage);
            reportVec.addElement(report);
        }
        return damage;
    }

    private int adjustInfantryDamage(ConvInfantry infantry, HitData hit, int damage, boolean ammoExplosion,
          DamageType damageType, boolean areaSatArty, Vector<Report> reportVec, ModsInfo mods) {
        Report report;
        int entityId = infantry.getId();
        // Infantry with TSM implants get 2d6 burst damage from ATSM munitions
        if (damageType.equals(DamageType.ANTI_TSM) &&
              infantry.isConventionalInfantry() &&
              infantry.antiTSMVulnerable()) {
            Roll diceRoll = Compute.rollD6(2);
            report = new Report(6434);
            report.subject = entityId;
            report.add(diceRoll);
            report.indent(2);
            reportVec.addElement(report);
            damage += diceRoll.getIntValue();
        }

        // area effect against infantry is double damage
        if (areaSatArty) {
            // PBI. Double damage.
            damage *= 2;
            report = new Report(6039);
            report.subject = entityId;
            report.indent(2);
            reportVec.addElement(report);
        }

        // Handle damage type effects (flechette, fragmentation, etc.) before situational modifiers
        damage = manageDamageTypeReports(infantry, reportVec, damage, damageType, hit, true, mods);

        // Is the infantry in the open?
        if (ServerHelper.infantryInOpen(infantry,
              game.getHexOf(infantry),
              game,
              true,
              ammoExplosion,
              hit.isIgnoreInfantryDoubleDamage())) {
            // PBI. Damage is doubled.
            damage *= 2;
            report = new Report(6040);
            report.subject = entityId;
            report.indent(2);
            reportVec.addElement(report);
        }

        // Is the infantry in vacuum?
        if (!infantry.isDestroyed() &&
              !infantry.isDoomed() &&
              game.getPlanetaryConditions().getAtmosphere().isLighterThan(Atmosphere.THIN)) {
            // PBI. Double damage.
            damage *= 2;
            report = new Report(6041);
            report.subject = entityId;
            report.indent(2);
            reportVec.addElement(report);
        }

        damage = applyAtmosphericTaintToInfantryDamage(infantry, reportVec, damage, hit);

        // infantry armor can reduce damage
        if (infantry.calcDamageDivisor() != 1.0) {
            report = new Report(6074);
            report.subject = entityId;
            report.indent(2);
            report.add(damage);
            damage = (int) Math.ceil((damage) / infantry.calcDamageDivisor());
            report.add(damage);
            reportVec.addElement(report);
        }
        return damage;
    }

    public void damageInfantry(Vector<Report> reportVec, ConvInfantry infantry, HitData hit, int damage,
          boolean ammoExplosion, DamageType damageType, boolean areaSatArty, ModsInfo mods) {
        int entityId = infantry.getId();
        boolean damageIS = mods.damageIS;
        Report report;

        // Track initial trooper count for suicide implant reactive damage (IO pg 83)
        // Only track if: conventional infantry, has suicide implants, and this is NOT reactive damage
        boolean hasSuicideImplants = infantry.hasAbility(OptionsConstants.MD_SUICIDE_IMPLANTS);
        boolean checkSuicideImplantReaction = infantry.isConventionalInfantry()
              && hasSuicideImplants
              && !damageType.equals(DamageType.SUICIDE_IMPLANT_REACTION);
        int initialTroopers = checkSuicideImplantReaction ? infantry.getInternal(ConvInfantry.LOC_INFANTRY) : -1;

        boolean taserHit = hit.getGeneralDamageType() == HitDamageType.DAMAGE_TASER;
        if (taserHit) {
            damage = 1;
            damageIS = true;
        } else {
            damage = adjustInfantryDamage(infantry, hit, damage, ammoExplosion, damageType, areaSatArty, reportVec, mods);
        }

        HitData nextHit;

        // Allocate the damage
        while (damage > 0) {
            int tmpDamageHold = -1;

            // Report this either way
            report = new Report(6065);
            report.subject = entityId;
            report.indent(2);
            report.addDesc(infantry);
            report.add(damage);
            if (damageIS) {
                report.messageId = 6070;
            }
            report.add(infantry.getLocationAbbr(hit));
            reportVec.addElement(report);

            if (!ammoExplosion && (infantry.getArmor(hit) > 0) && !damageIS) {

                // infantry armor works differently
                int armor = infantry.getArmor(hit);
                int men = infantry.getInternal(hit);
                tmpDamageHold = damage % 2;
                damage /= 2;
                if ((tmpDamageHold == 1) && (armor >= men)) {
                    // extra 1 point of damage to armor
                    tmpDamageHold = damage;
                    damage++;
                } else {
                    // extra 0 or 1 points of damage to men
                    tmpDamageHold += damage;
                }

                int armorThreshold = infantry.getArmor(hit);
                if (armorThreshold >= damage) {
                    infantry.setArmor(infantry.getArmor(hit) - damage, hit);

                    infantry.damageThisPhase += tmpDamageHold;
                    damage = 0;
                    if (!infantry.isHardenedArmorDamaged(hit)) {
                        report = new Report(6085);
                    } else {
                        report = new Report(6086);
                    }

                    report.subject = entityId;
                    report.indent(3);
                    report.add(infantry.getArmor(hit));
                    reportVec.addElement(report);
                }

                if ((tmpDamageHold > 0)) {
                    damage = tmpDamageHold;
                }
            }

            // is there damage remaining?
            if (damage > 0) {

                // is there internal structure in the location hit?
                if (infantry.getInternal(hit) > 0) {

                    // Now we need to consider alternate structure types!
                    if (infantry.getInternal(hit) > damage) {
                        // internal structure absorbs all damage
                        infantry.setInternal(infantry.getInternal(hit) - damage, hit);
                        mods.tookInternalDamage = true;
                        // Alternate structures don't affect our damage total
                        // for later PSR purposes, so use the previously stored
                        // value here as necessary.
                        infantry.damageThisPhase += (tmpDamageHold > -1) ? tmpDamageHold : damage;
                        damage = 0;
                        report = new Report(6095);
                        report.subject = entityId;
                        report.indent(3);
                        report.add(infantry.getInternal(hit));
                        reportVec.addElement(report);
                    } else {
                        // damage transfers, maybe
                        int absorbed = Math.max(infantry.getInternal(hit), 0);

                        // Platoon, Trooper, or Section Destroyed message
                        report = new Report(1210);
                        report.subject = entityId;
                        // Infantry have only one section, and are therefore destroyed.
                        if (infantry.isSquad()) {
                            report.messageId = 6106; // Squad Killed
                        } else {
                            report.messageId = 6105; // Platoon Killed
                        }
                        report.indent(3);
                        reportVec.addElement(report);

                        // Mark off the internal structure here, but *don't*
                        // destroy the location just yet -- there are checks
                        // still to run!
                        infantry.setInternal(0, hit);
                        infantry.damageThisPhase += absorbed;
                        damage -= absorbed;
                    }
                }

                if (infantry.getInternal(hit) <= 0) {
                    // the internal structure is gone, what are the transfer
                    // potentials?
                    nextHit = infantry.getTransferLocation(hit);
                    if (nextHit.getLocation() == Entity.LOC_DESTROYED) {
                        // No engine explosions for infantry
                        // Entity destroyed. Ammo explosions are
                        // neither survivable nor salvageable.
                        // Only ammo explosions in the CT are devastating.
                        reportVec.addAll(manager.destroyEntity(infantry,
                              "damage",
                              !ammoExplosion,
                              !((ammoExplosion || areaSatArty))));
                        // If the head is destroyed, kill the crew.

                        if ((hit.getLocation() == Mek.LOC_HEAD) ||
                              ((hit.getLocation() == Mek.LOC_CENTER_TORSO) && (ammoExplosion || areaSatArty))) {
                            infantry.getCrew().setDoomed(true);
                        }
                        if (manager.shouldAutoEjectOnDestruction()) {
                            reportVec.addAll(manager.abandonEntity(infantry));
                        }

                        // nowhere for further damage to go
                        damage = 0;
                    } else if (nextHit.getLocation() == Entity.LOC_NONE) {
                        // The rest of the damage is wasted.
                        damage = 0;
                    } else if (damage > 0) {
                        // remaining damage transfers
                        report = new Report(6130);
                        report.subject = entityId;
                        report.indent(2);
                        report.add(damage);
                        report.add(infantry.getLocationAbbr(nextHit));
                        reportVec.addElement(report);

                        // If there are split weapons in this location, mark it as a hit, even if it took no criticalSlots.
                        for (WeaponMounted m : infantry.getWeaponList()) {
                            if (m.isSplit()) {
                                if ((m.getLocation() == hit.getLocation()) ||
                                      (m.getLocation() == nextHit.getLocation())) {
                                    infantry.setWeaponHit(m);
                                }
                            }
                        }
                        // if this is damage from a nail/rivet gun, and we transfer to a location that has armor, and
                        // BAR >=5, no damage
                        if ((damageType == DamageType.NAIL_RIVET) &&
                              (infantry.getArmor(nextHit.getLocation()) > 0) &&
                              (infantry.getBARRating(nextHit.getLocation()) >= 5)) {
                            damage = 0;
                            report = new Report(6065);
                            report.subject = entityId;
                            report.indent(2);
                            reportVec.add(report);
                        }
                    }
                }
            } else if (hit.getSpecCrit()) {
                // ok, we dealt damage but didn't go on to internal
                // we get a chance of a crit, using Armor Piercing.
                // unless the armor negates it
                if (Game.rulesManager.getRulesArmor().allowArmorPiercing(mods, hit.getGeneralDamageType())) {
                    mods.specCrits = mods.specCrits + 1;
                }
            }
        }

        // Suicide Implant Reactive Damage (IO pg 83)
        // When conventional infantry with suicide implants loses troopers, they automatically
        // deal 0.57 damage per dead trooper to all opposing units in the hex
        if (checkSuicideImplantReaction && initialTroopers > 0) {
            int currentTroopers = Math.max(0, infantry.getInternal(ConvInfantry.LOC_INFANTRY));
            int deadTroopers = initialTroopers - currentTroopers;
            if (deadTroopers > 0) {
                reportVec.addAll(applySuicideImplantReaction(infantry, deadTroopers));
            }
        }
    }

    /**
     * Applies suicide implant reactive damage when conventional infantry troopers are killed. Per IO pg 83:
     * "Conventional infantry equipped with suicide implants will also deliver an automatic 'attack' against all
     * opposing units in the same hex for every trooper they lose during the same attack."
     *
     * @param infantry     The infantry unit that lost troopers
     * @param deadTroopers The number of troopers killed
     *
     * @return Vector of reports describing the reactive damage
     */
    protected Vector<Report> applySuicideImplantReaction(Entity infantry, int deadTroopers) {
        Vector<Report> reports = new Vector<>();
        Coords position = infantry.getPosition();

        if (position == null) {
            return reports;
        }

        // Calculate damage: 0.57 per dead trooper
        int damage = (int) Math.round(deadTroopers * SuicideImplantsAttackAction.DAMAGE_PER_TROOPER);
        if (damage <= 0) {
            return reports;
        }

        // First, find all valid enemy targets in the hex
        List<Entity> validTargets = new ArrayList<>();
        for (Entity target : game.getEntitiesVector(position, infantry.getBoardId())) {
            // Skip the infantry itself
            if (target.getId() == infantry.getId()) {
                continue;
            }
            // Only damage opposing (enemy) units
            if (!target.isEnemyOf(infantry)) {
                continue;
            }
            // Skip already destroyed units
            if (target.isDestroyed() || target.isDoomed()) {
                continue;
            }
            validTargets.add(target);
        }

        // If no enemies in hex, reactive detonation has no effect - skip reporting
        if (validTargets.isEmpty()) {
            return reports;
        }

        // Report the reactive detonation
        Report report = new Report(4596);
        report.subject = infantry.getId();
        report.add(deadTroopers);
        report.add(damage);
        reports.add(report);

        // Apply damage to all valid enemy targets
        for (Entity target : validTargets) {
            // Report damage to this target
            Report targetReport = new Report(4583);
            targetReport.subject = target.getId();
            targetReport.indent(2);
            targetReport.add(target.getDisplayName());
            targetReport.add(damage);
            reports.add(targetReport);

            // Apply damage using SUICIDE_IMPLANT_REACTION type to prevent recursion
            HitData hit = new HitData(target.rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_FRONT).getLocation());
            hit.setGeneralDamageType(HitDamageType.DAMAGE_PHYSICAL);
            reports.addAll(damageEntity(target, hit, damage, false,
                  DamageType.SUICIDE_IMPLANT_REACTION, false, false, true, false, false, new Vector<>()));
        }

        return reports;
    }

    /**
     * Checks if spotlight is hittable on a tank-type entity; mek check is a simpler inline check.
     *
     * @param tank Vehicle that we are damaging
     * @param hit  HitData recording aspects of the incoming damage
     *
     * @return boolean true if is hittable, false if not
     */
    private static boolean isSpotlightHittable(Tank tank, HitData hit) {
        boolean spotlightHittable = true;
        int loc = hit.getLocation();
        if (tank instanceof SuperHeavyTank) {
            if ((loc != Tank.LOC_FRONT) &&
                  (loc != SuperHeavyTank.LOC_FRONT_RIGHT) &&
                  (loc != SuperHeavyTank.LOC_FRONT_LEFT) &&
                  (loc != SuperHeavyTank.LOC_REAR_RIGHT) &&
                  (loc != SuperHeavyTank.LOC_REAR_LEFT)) {
                spotlightHittable = false;
            }
        } else if (tank instanceof LargeSupportTank) {
            if ((loc != Tank.LOC_FRONT) &&
                  (loc != LargeSupportTank.LOC_FRONT_RIGHT) &&
                  (loc != LargeSupportTank.LOC_FRONT_LEFT) &&
                  (loc != LargeSupportTank.LOC_REAR_RIGHT) &&
                  (loc != LargeSupportTank.LOC_REAR_LEFT)) {
                spotlightHittable = false;
            }
        } else {
            if ((loc != Tank.LOC_FRONT) && (loc != Tank.LOC_RIGHT) && (loc != Tank.LOC_LEFT)) {
                spotlightHittable = false;
            }
        }
        return spotlightHittable;
    }


    /**
     * Handles damage to a Combat Vehicle Escape Pod per TO:AUE p.121. The pod is breached (and occupants killed) after
     * sustaining more than 2 points of damage.
     *
     * @param cvep      the escape pod taking damage
     * @param damage    the amount of damage
     * @param reportVec the report vector for game log
     *
     * @return the updated report vector
     */
    private Vector<Report> handleCombatVehicleEscapePodDamage(CombatVehicleEscapePod cvep, int damage,
          Vector<Report> reportVec) {
        Report report;

        // Report damage taken
        report = new Report(5342);
        report.subject = cvep.getId();
        report.addDesc(cvep);
        report.add(damage);
        report.add(cvep.getCumulativeDamage());
        report.add(cvep.getCumulativeDamage() + damage);
        reportVec.add(report);

        // Apply damage and check for breach
        boolean wasBreached = cvep.applyDamage(damage);

        if (wasBreached) {
            // Pod breached - crew killed
            report = new Report(5343);
            report.subject = cvep.getId();
            report.addDesc(cvep);
            reportVec.add(report);

            // Kill the crew
            if (cvep.getCrew() != null) {
                cvep.getCrew().setDead(true);
            }

            // Destroy the pod
            reportVec.addAll(manager.destroyEntity(cvep,
                  Messages.getString("MovementDisplay.CVEP.destroyReason.hullBreach"), false, false));
        } else {
            // Pod damaged but not breached
            report = new Report(5344);
            report.subject = cvep.getId();
            report.add(CombatVehicleEscapePod.BREACH_THRESHOLD - cvep.getCumulativeDamage());
            reportVec.add(report);
        }

        return reportVec;
    }

    /**
     * Determines what, if any, additional critical damage will be applied by this damage instance
     *
     * @param attacker       Entity attacking the target (needed for ability checks)
     * @param entity         Entity being attacked
     * @param damageOriginal Original damage amount
     * @param areaSatArty    Whether damage is being dealt by area saturation artillery
     *
     * @return int             number of bonus crits to deal to entity
     */
    public int calcCritBonus(Entity attacker, Entity entity, int damageOriginal, boolean areaSatArty) {
        // the bonus to the crit roll if using the
        // "advanced determining critical hits rule"
        int critBonus = 0;
        if (game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_CRIT_ROLL) &&
              (damageOriginal > 0) &&
              ((entity instanceof Mek) || (entity instanceof ProtoMek))) {
            critBonus = Math.min((damageOriginal - 1) / 5, 4);
        }

        // Find out if Human TRO plays a part it crit bonus
        if ((attacker != null) && !areaSatArty) {
            if ((entity instanceof Mek) && attacker.hasAbility(OptionsConstants.MISC_HUMAN_TRO, Crew.HUMAN_TRO_MEK)) {
                critBonus += 1;
            } else if ((entity instanceof Aero) &&
                  attacker.hasAbility(OptionsConstants.MISC_HUMAN_TRO, Crew.HUMAN_TRO_AERO)) {
                critBonus += 1;
            } else if ((entity instanceof Tank) &&
                  attacker.hasAbility(OptionsConstants.MISC_HUMAN_TRO, Crew.HUMAN_TRO_VEE)) {
                critBonus += 1;
            } else if ((entity instanceof BattleArmor) &&
                  attacker.hasAbility(OptionsConstants.MISC_HUMAN_TRO, Crew.HUMAN_TRO_BA)) {
                critBonus += 1;
            }
        }
        return critBonus;
    }

    /**
     * Applies Modular Armor to a hit on an aerospace unit. A slot of Modular Armor absorbs 10 standard-scale points
     * (TO:AUE p.93). A capital fighter's damage is already in capital scale by this point, so it is turned back into
     * standard-scale points for the slot, and what the slot does not absorb goes back to capital scale. Without this a
     * slot absorbed 10 capital points, which is 100 standard-scale points.
     *
     * @param aero          the unit being damaged
     * @param hit           the hit, with its location
     * @param damage        the damage, in the scale the unit takes it in
     * @param ammoExplosion {@code true} if the damage is from an ammunition explosion
     * @param damageIS      {@code true} if the damage goes straight to the structure
     * @param reportVec     the reports, added to in place
     *
     * @return the damage left after Modular Armor, in the same scale as {@code damage}
     */
    private int applyModularArmorToAero(Aero aero, HitData hit, int damage, boolean ammoExplosion, boolean damageIS,
          Vector<Report> reportVec) {
        boolean takesDamageInCapitalScale = aero.isCapitalScale()
              && !game.getOptions().booleanOption(OptionsConstants.ADVANCED_AERO_RULES_AERO_SANITY);
        if (!takesDamageInCapitalScale || !aero.hasModularArmor(hit.getLocation())) {
            return applyModularArmor(aero, hit, damage, ammoExplosion, damageIS, reportVec);
        }

        int damageThisPhaseBefore = aero.damageThisPhase;
        int standardScaleDamage = damage * STANDARD_POINTS_PER_CAPITAL_POINT;
        int standardScaleDamageLeft = applyModularArmor(aero, hit, standardScaleDamage, ammoExplosion, damageIS,
              reportVec);
        int damageLeft = (int) Math.round(standardScaleDamageLeft / (double) STANDARD_POINTS_PER_CAPITAL_POINT);
        // applyModularArmor counted the absorbed points in standard scale; the unit counts capital points
        aero.damageThisPhase = damageThisPhaseBefore + (damage - damageLeft);
        if (standardScaleDamageLeft < standardScaleDamage) {
            logger.debug("[ModularArmor] {}: capital hit of {} is {} standard points, {} left after Modular Armor = {}",
                  aero.getShortName(), damage, standardScaleDamage, standardScaleDamageLeft, damageLeft);
        }
        return damageLeft;
    }

    /**
     * Determines if the entity being damaged has Ferro-Fibrous armor of any kind.
     *
     * @param entity entity that we are damaging
     * @param hit    HitData recording aspects of the incoming damage
     *
     * @return boolean      true if FF armor found, otherwise false
     */
    public boolean checkFerroFibrous(Entity entity, HitData hit) {
        return ((entity.getArmor(hit) > 0) &&
              ((entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_FERRO_FIBROUS) ||
                    (entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_LIGHT_FERRO) ||
                    (entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_HEAVY_FERRO)));
    }

    public int applyModularArmor(Entity entity, HitData hit, int damage, boolean ammoExplosion, boolean damageIS,
          Vector<Report> reportVec) {

        // modular armor might absorb some damage if the location mounts any.
        if (!ammoExplosion &&
              !damageIS &&
              ((hit.getEffect() & HitData.EFFECT_NO_CRITICAL_SLOTS) != HitData.EFFECT_NO_CRITICAL_SLOTS)) {
            int damageNew = entity.getDamageReductionFromModularArmor(hit, damage, reportVec);
            int damageDiff = damage - damageNew;
            entity.damageThisPhase += damageDiff;
            damage = damageNew;
        }
        return damage;
    }

    /**
     * Applies a carried Bridge-Layer (AVLB) folding bridge as damage protection, TM p.242 / TW: an attack that would
     * hit the location where the bridge is mounted (or, on a Support Vehicle, the turret) hits the bridge instead,
     * reducing its Construction Factor by the damage. Once the bridge's CF reaches 0 it is destroyed and any remaining
     * damage passes to the location normally. A critical hit while the bridge is still carried disables the deploy
     * mechanism (the first one; further crits have no effect) and does not carry through to the location. The carried
     * bridge does not protect against ammo explosions or damage applied directly to internal structure.
     *
     * @param entity        the unit being damaged
     * @param hit           the incoming hit
     * @param damage        the incoming damage
     * @param ammoExplosion whether the damage is from an ammo explosion (not absorbed)
     * @param mods          damage modifiers; critical-hit flags are cleared when a crit is consumed by the bridge
     * @param reportVec     the running report list, appended to with absorption/destruction/crit reports
     *
     * @return the damage remaining after the bridge absorbs what it can
     */
    public int applyBridgeLayerAbsorption(Entity entity, HitData hit, int damage, boolean ammoExplosion,
          ModsInfo mods, Vector<Report> reportVec) {
        if (ammoExplosion || mods.damageIS) {
            return damage;
        }
        MiscMounted bridgeLayer = BridgeLayerLogic.getBridgeLayerForHit(entity, hit);
        if (bridgeLayer == null) {
            logBridgeAbsorptionMiss(entity, hit);
            return damage;
        }
        BridgeLayerState bridgeState = bridgeLayer.getBridgeLayerState();
        int currentCF = bridgeState.getCurrentCF();
        int absorbed = Math.min(currentCF, damage);
        AVLB_LOGGER.debug("[AVLB] {}: bridge at loc {} absorbs hit to loc {} ({} dmg, CF {} -> {})",
              entity.getShortName(), bridgeLayer.getLocation(), hit.getLocation(), absorbed, currentCF,
              currentCF - absorbed);
        int remainingCF = currentCF - absorbed;
        bridgeState.setCurrentCF(remainingCF);
        entity.damageThisPhase += absorbed;

        Report absorbReport = new Report(4296);
        absorbReport.subject = entity.getId();
        absorbReport.indent(3);
        absorbReport.addDesc(entity);
        absorbReport.add(absorbed);
        absorbReport.add(remainingCF);
        reportVec.addElement(absorbReport);

        // A critical hit to the carried bridge disables the deploy mechanism (the first one); further crits have no
        // effect while the bridge is carried, and the crit does not carry through to the location.
        if ((hit.getEffect() & HitData.EFFECT_CRITICAL) == HitData.EFFECT_CRITICAL) {
            if (!bridgeState.isDeployMechanismDisabled()) {
                bridgeState.setDeployMechanismDisabled(true);
                Report critReport = new Report(4298);
                critReport.subject = entity.getId();
                critReport.indent(3);
                critReport.addDesc(entity);
                reportVec.addElement(critReport);
            }
            mods.clearCriticalChecks();
            mods.specCrits = 0;
        }

        if (remainingCF <= 0) {
            Report destroyedReport = new Report(4297);
            destroyedReport.subject = entity.getId();
            destroyedReport.indent(3);
            destroyedReport.addDesc(entity);
            reportVec.addElement(destroyedReport);
        }
        return damage - absorbed;
    }

    /**
     * Logs (at debug, [AVLB]) why a hit was NOT absorbed by a carried bridge when the unit carries one or more
     * bridgelayers - listing the hit location and each bridgelayer's location and state - so a playtest can tell a
     * deployed/destroyed bridge from a location mismatch. Does nothing for units with no bridgelayer.
     *
     * @param entity the unit being damaged
     * @param hit    the incoming hit that was not absorbed
     */
    private void logBridgeAbsorptionMiss(Entity entity, HitData hit) {
        for (MiscMounted misc : entity.getMisc()) {
            BridgeLayerState bridgeState = misc.getBridgeLayerState();
            if (bridgeState == null) {
                continue;
            }
            AVLB_LOGGER.debug("[AVLB] {}: hit to loc {} NOT absorbed; bridgelayer at loc {} (deployed={}, CF={}, "
                        + "mechanismDisabled={}, missing={})", entity.getShortName(), hit.getLocation(), misc.getLocation(),
                  bridgeState.isDeployed(), bridgeState.getCurrentCF(), bridgeState.isDeployMechanismDisabled(),
                  misc.isMissing());
        }
    }

    /**
     * Determine how much damage will be reduced by tank CASE equipment
     *
     * @param tank          Tank entity that we are damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     *
     * @return int          total of damage remaining after reduction by CASE
     */
    public int applyTankCASEDamageReduction(Tank tank, HitData hit, int damage, boolean ammoExplosion,
          Vector<Report> reportVec) {
        // check for tank CASE here: damage to rear armor, excess
        // dissipating, and a crew stunned crit
        int entityId = tank.getId();
        Report report;

        if (ammoExplosion && tank.locationHasCase(Tank.LOC_BODY)) {
            tank.damageThisPhase += damage;
            report = new Report(6124);
            report.subject = entityId;
            report.indent(2);
            report.add(damage);
            reportVec.add(report);
            int loc = (tank instanceof SuperHeavyTank) ?
                  SuperHeavyTank.LOC_REAR :
                  (tank instanceof LargeSupportTank) ? LargeSupportTank.LOC_REAR : Tank.LOC_REAR;
            if (damage > tank.getArmor(loc)) {
                tank.setArmor(IArmorState.ARMOR_DESTROYED, loc);
                report = new Report(6090);
            } else {
                tank.setArmor(tank.getArmor(loc) - damage, loc);
                report = new Report(6085);
                report.add(tank.getArmor(loc));
            }
            report.subject = entityId;
            report.indent(3);
            reportVec.add(report);
            damage = 0;
            int critIndex;
            if (tank.isCommanderHit() && tank.isDriverHit()) {
                critIndex = Tank.CRIT_CREW_KILLED;
            } else {
                critIndex = Tank.CRIT_CREW_STUNNED;
            }
            reportVec.addAll(manager.applyCriticalHit(tank,
                  Entity.NONE,
                  new CriticalSlot(0, critIndex),
                  true,
                  0,
                  false));
        }
        return damage;
    }

    /**
     * Deals special critical damage effects to the entity taking damage.
     *
     * @param entity     Entity we are damaging
     * @param reportVec  Vector of Reports containing prior reports; usually modded and returned
     * @param hit        HitData recording aspects of the incoming damage
     * @param mods       damage modifiers and state tracking
     * @param damageType Type of damage, mainly used for specialized armor
     */
    public void dealSpecialCritEffects(Entity entity, Vector<Report> reportVec, HitData hit, ModsInfo mods,
          DamageType damageType) {

        int crits = mods.crits;

        // resolve special results
        if ((hit.getEffect() & HitData.EFFECT_VEHICLE_MOVE_DAMAGED) == HitData.EFFECT_VEHICLE_MOVE_DAMAGED) {
            reportVec.addAll(manager.vehicleMotiveDamage((Tank) entity, hit.getMotiveMod()));
        }
        // Damage from any source can break spikes
        if (entity.hasWorkingMisc(MiscType.F_SPIKES, null, hit.getLocation())) {
            reportVec.add(manager.checkBreakSpikes(entity, hit.getLocation()));
        }

        // While the location struck keeps armor, ablation armor modifies the armor-piercing checks and the critical
        // check for a hit location roll of 2, not the critical check of a swarm attack (IO:AE p.80; TW p.223)
        int ablationModifier = (mods.abaArmor && (entity.getArmor(hit) > 0))
              ? Game.rulesManager.getRulesArmor().ablationArmorPiercingModifier() : 0;

        // roll all critical hits against this location
        // unless the section destroyed in a previous phase?
        // Cause a crit.
        if ((entity.getInternal(hit) != IArmorState.ARMOR_DESTROYED) &&
              ((hit.getEffect() & HitData.EFFECT_NO_CRITICAL_SLOTS) != HitData.EFFECT_NO_CRITICAL_SLOTS)) {
            // The first check comes from the hit location table. Structure damage has its own check.
            int locationModifier = mods.locationCritModifier + (hit.isThroughArmorCritical() ? ablationModifier : 0);
            for (int i = 0; i < crits; i++) {
                reportVec.addAll(manager.criticalEntity(entity,
                      hit.getLocation(),
                      hit.isRear(),
                      hit.glancingMod() + mods.critBonus + (i < mods.locationCrits ? locationModifier : 0),
                      mods.damageOriginal,
                      damageType));
            }
            crits = 0;
            mods.locationCrits = 0;

            for (int i = 0; i < mods.specCrits; i++) {
                // against BAR or reflective armor, we get a +2 mod
                int critMod = entity.hasBARArmor(hit.getLocation()) ? 2 : 0;
                critMod += ((Game.rulesManager.getRulesArmor().reflectiveAP(mods.reflectiveArmor)) && !(mods.isBattleArmor)) ?
                      2 :
                      0; // BA

                // Check for impact armor
                critMod += (mods.impactArmor) ? Game.rulesManager.getRulesArmor().impactArmorMod() : 0;

                // hardened armor has no crit penalty
                if (!mods.hardenedArmor) {
                    // non-hardened armor gets modifiers
                    critMod += hit.getSpecCritMod();
                    critMod += hit.glancingMod();
                }
                reportVec.addAll(manager.criticalEntity(entity,
                      hit.getLocation(),
                      hit.isRear(),
                      critMod + mods.critBonus + ablationModifier,
                      mods.damageOriginal));
            }
            mods.specCrits = 0;
        }
        mods.crits = crits;
    }

    /**
     * A tandem-charge missile passing through an already destroyed location makes its check where it strikes armor
     * (TO:AUE p.184). For armor-piercing autocannon ammunition this depends on the rules in play.
     *
     * @param hit                       the hit on the location the damage leaves
     * @param transferHit               the hit on the location the damage transfers to
     * @param destroyedBeforeThisDamage true if the location was already destroyed when this damage reached it
     * @return the transfer hit
     */
    private static HitData keepArmorPiercingCheck(HitData hit, HitData transferHit, boolean destroyedBeforeThisDamage) {
        if (destroyedBeforeThisDamage && hit.getSpecCrit()
              && (hit.getGeneralDamageType() == HitDamageType.DAMAGE_ARMOR_PIERCING_MISSILE
                    || Game.rulesManager.getRulesArmor().armorPiercingCheckPassesDestroyedLocation())) {
            transferHit.setSpecCriticalModifier(hit.getSpecCritMod());
        }
        return transferHit;
    }

    /**
     *
     * @param entity         Entity we are damaging
     * @param hit            HitData recording aspects of the incoming damage
     * @param damageIS       Whether damage is going straight to the internal structure
     * @param damageOriginal Original damage value being applied to the entity, before mods and armor
     * @param crits          "Baked in" crits; this is modified as damage is applied.
     *
     * @return ModsInfo     object storing various values for other code to use and modify
     */
    protected ModsInfo createDamageModifiers(Entity entity, HitData hit, boolean damageIS, int damageOriginal,
          int crits) {
        // Map that stores various values for passing and mutating.
        ModsInfo mods = new ModsInfo();

        mods.crits = crits;
        mods.locationCrits = crits;
        mods.damageOriginal = damageOriginal;
        mods.damageIS = damageIS;
        mods.tookInternalDamage = damageIS;
        updateArmorTypeMap(mods, entity, hit);
        return mods;
    }

    /**
     * Modifies various armor-tracking fields in mods depending on damaged entity and location
     *
     * @param mods   damage modifiers and state tracking
     * @param entity Entity we are damaging
     * @param hit    HitData recording aspects of the incoming damage
     */
    protected void updateArmorTypeMap(ModsInfo mods, Entity entity, HitData hit) {
        boolean isBattleArmor = (entity instanceof BattleArmor);

        mods.isBattleArmor = isBattleArmor;

        mods.ferroFibrousArmor = (checkFerroFibrous(entity, hit));
        mods.bar5 = (entity.getBARRating(hit.getLocation()) <= 5);
        mods.ballisticArmor = ((entity instanceof Mek) || (entity instanceof Tank) || (entity instanceof Aero)) &&
              (entity.getArmorType(hit.getLocation()) ==
                    EquipmentType.T_ARMOR_BALLISTIC_REINFORCED);
        mods.ferroLamellorArmor = ((entity instanceof Mek) || (entity instanceof Tank) || (entity instanceof Aero)) &&
              (entity.getArmorType(hit.getLocation()) ==
                    EquipmentType.T_ARMOR_FERRO_LAMELLOR);
        mods.hardenedArmor = ((entity instanceof Mek) || (entity instanceof Tank) || (entity instanceof Aero)) &&
              (entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_HARDENED);
        mods.impactArmor = (entity instanceof Mek) &&
              (entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_IMPACT_RESISTANT);
        mods.reactiveArmor = (((entity instanceof Mek) || (entity instanceof Tank) || (entity instanceof Aero)) &&
              (entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_REACTIVE)) ||
              (isBattleArmor &&
                    (entity.getArmorType(hit.getLocation()) ==
                          EquipmentType.T_ARMOR_BA_REACTIVE));
        mods.reflectiveArmor = (((entity instanceof Mek) || (entity instanceof Tank) || (entity instanceof Aero)) &&
              (entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_REFLECTIVE)) ||
              isBattleArmor &&
                    (entity.getArmorType(hit.getLocation()) ==
                          EquipmentType.T_ARMOR_BA_REFLECTIVE);
        mods.heatArmor = (entity instanceof Mek) &&
              (entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_HEAT_DISSIPATING);
        mods.abaArmor = ((entity instanceof Mek) || (entity instanceof Tank) || (entity instanceof Aero)) &&
              (entity.getArmorType(hit.getLocation()) == EquipmentType.T_ARMOR_ANTI_PENETRATIVE_ABLATION);
    }

    /**
     * Reports on special damage-modifying effects and returns any remaining damage that should be applied to the entity
     * in question.
     *
     * @param entity     Entity we are damaging
     * @param reportVec  Vector of Reports containing prior reports; usually modded and returned
     * @param damage     Actual amount of incoming damage
     * @param damageType Type of damage, mainly used for specialized armor
     * @param hit        HitData recording aspects of the incoming damage
     * @param isPlatoon  Whether the entity being damaged is an infantry group
     * @param mods       damage modifiers and state tracking
     *
     * @return int          Any remaining damage that must be processed further
     */
    public int manageDamageTypeReports(Entity entity, Vector<Report> reportVec, int damage, DamageType damageType,
          HitData hit, boolean isPlatoon, ModsInfo mods) {
        Report report;
        int entityId = entity.getId();

        switch (damageType) {
            case FRAGMENTATION:
                // Fragmentation missiles deal full damage to conventional infantry (only) and no damage to other
                // target types.
                if (!isPlatoon) {
                    damage = 0;
                    report = new Report(6050); // For some reason this report never
                    // actually shows up...
                } else {
                    report = new Report(6045); // ...but this one displays just fine.
                }

                report.subject = entityId;
                report.indent(2);
                reportVec.addElement(report);
                break;
            case NONPENETRATING:
                if (!isPlatoon) {
                    damage = 0;
                    report = new Report(6051);
                    report.subject = entityId;
                    report.indent(2);
                    reportVec.addElement(report);
                }
                break;
            case FLECHETTE:
                // Fléchette ammo deals full damage to conventional infantry and half-damage to other targets
                // (including battle armor).
                if (!isPlatoon) {
                    damage /= 2;
                    report = new Report(6060);
                } else {
                    report = new Report(6055);
                }

                report.subject = entityId;
                report.indent(2);
                reportVec.addElement(report);
                break;
            case ACID:
                if (mods.ferroFibrousArmor ||
                      mods.reactiveArmor ||
                      mods.reflectiveArmor ||
                      mods.ferroLamellorArmor ||
                      mods.bar5) {
                    if (entity.getArmor(hit) <= 0) {
                        break; // hitting IS, not acid-affected armor
                    }
                    damage = Math.min(entity.getArmor(hit), 3);
                    report = new Report(6061);
                    report.subject = entityId;
                    report.indent(2);
                    report.add(damage);
                    reportVec.addElement(report);
                } else if (isPlatoon) {
                    damage = (int) Math.ceil(damage * 1.5);
                    report = new Report(6062);
                    report.subject = entityId;
                    report.indent(2);
                    reportVec.addElement(report);
                }
                break;
            case INCENDIARY:
                // Incendiary AC ammo does +2 damage to unarmored infantry
                if (isPlatoon) {
                    damage += 2;
                    report = new Report(6064);
                    report.subject = entityId;
                    report.indent(2);
                    reportVec.addElement(report);
                }
                break;
            case NAIL_RIVET:
                // no damage against armor of BAR rating >=5
                if ((entity.getBARRating(hit.getLocation()) >= 5) && (entity.getArmor(hit.getLocation()) > 0)) {
                    damage = 0;
                    report = new Report(6063);
                    report.subject = entityId;
                    report.indent(2);
                    reportVec.add(report);
                }
                break;
            default:
                // We can ignore this.
                break;
        }
        return damage;
    }

    /**
     * Deals damage to external passengers (BAs, infantry, etc.) on a unit that is receiving external damage.
     *
     * @param entity        Entity that we are in the process of damaging
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageType    Special damage type info that determines how passengers may be affected
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     *
     * @return int          total of damage remaining after pasengers absorb damage
     */
    public int handleExternalPassengerDamage(Entity entity, HitData hit, int damage, boolean ammoExplosion,
          DamageType damageType, Vector<Report> reportVec) {
        int entityId = entity.getId();
        Report report;
        int extantDamage = damage;
        int nLoc = hit.getLocation();
        Entity passenger = entity.getExteriorUnitAt(nLoc, hit.isRear());
        // Does an exterior passenger absorb some damage?
        if (!ammoExplosion &&
            (passenger != null) &&
              !passenger.isDoomed() &&
              (damageType != DamageType.IGNORE_PASSENGER)) {
            extantDamage = manager.damageExternalPassenger(entity, hit, damage, reportVec, passenger);
        }

        boolean bTorso = (nLoc == Mek.LOC_CENTER_TORSO) || (nLoc == Mek.LOC_RIGHT_TORSO) || (nLoc
              == Mek.LOC_LEFT_TORSO);

        // Does a swarming unit absorb damage?
        int swarmer = entity.getSwarmAttackerId();
        if ((!(entity instanceof Mek) || bTorso) &&
              (swarmer != Entity.NONE) &&
              ((hit.getEffect() & HitData.EFFECT_CRITICAL) == 0) &&
              (Compute.d6() >= 5) &&
              (damageType != DamageType.IGNORE_PASSENGER) &&
              !ammoExplosion) {
            Entity swarm = game.getEntity(swarmer);

            if (swarm != null) {
                // Yup. Roll up some hit data for that passenger.
                report = new Report(6076);
                report.subject = swarmer;
                report.indent(3);
                report.addDesc(swarm);
                reportVec.addElement(report);

                HitData passHit = swarm.rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_FRONT);

                // How much damage will the swarm absorb?
                int absorb = 0;
                HitData nextPassHit = passHit;
                do {
                    if (0 < swarm.getArmor(nextPassHit)) {
                        absorb += swarm.getArmor(nextPassHit);
                    }
                    if (0 < swarm.getInternal(nextPassHit)) {
                        absorb += swarm.getInternal(nextPassHit);
                    }
                    nextPassHit = swarm.getTransferLocation(nextPassHit);
                } while ((extantDamage > absorb) && (nextPassHit.getLocation() >= 0));


                // Damage the swarm.
                int absorbedDamage = Math.min(extantDamage, absorb);
                Vector<Report> newReports = damageEntity(new DamageInfo(swarm, passHit, absorbedDamage));
                for (Report newReport : newReports) {
                    newReport.indent(2);
                }
                reportVec.addAll(newReports);

                // Did some damage pass on?
                if (extantDamage > absorb) {
                    // Yup. Remove the absorbed damage.
                    extantDamage -= absorb;
                    report = new Report(6080);
                    report.subject = entityId;
                    report.indent(2);
                    report.add(extantDamage);
                    report.addDesc(entity);
                    reportVec.addElement(report);
                }
            }
        }
        return Math.max(extantDamage, 0);
    }

    /**
     * Apply damage to the armor in the hit location; remaining damage will be applied elsewhere.
     *
     * @param entity        Entity being damaged
     * @param hit           HitData recording aspects of the incoming damage
     * @param damage        Actual amount of incoming damage
     * @param ammoExplosion Whether damage was caused by an ammo explosion
     * @param damageIS      Whether damage is going straight to the internal structure
     * @param areaSatArty   Whether damage is caused by AE attack
     * @param reportVec     Vector of Reports containing prior reports; usually modded and returned
     *
     * @return Remaining damage not absorbed by armor
     */
    public int applyEntityArmorDamage(Entity entity, HitData hit, int damage, boolean ammoExplosion, boolean damageIS,
          boolean areaSatArty, Vector<Report> reportVec, ModsInfo mods) {
        boolean ferroLamellorArmor = mods.ferroLamellorArmor;
        boolean ballisticArmor = mods.ballisticArmor;
        HitDamageType hitType = hit.getGeneralDamageType();
        boolean hardenedAbsorbsTwoPerPip = mods.hardenedArmor && hitType != HitDamageType.DAMAGE_ARMOR_PIERCING
              && hitType != HitDamageType.DAMAGE_ARMOR_PIERCING_MISSILE && !hitType.ignoresArmorDamageReduction();
        boolean impactArmor = mods.impactArmor;
        boolean reflectiveArmor = mods.reflectiveArmor;
        boolean reactiveArmor = mods.reactiveArmor;
        boolean isBattleArmor = (entity instanceof BattleArmor);
        boolean heatArmor = mods.heatArmor;
        int damageOriginal = mods.damageOriginal;
        int critBonus = mods.critBonus;

        int entityId = entity.getId();
        Report report;

        // is there armor in the location hit?
        if (!ammoExplosion && (entity.getArmor(hit) > 0) && !damageIS) {
            int tmpDamageHold = -1;
            int origDamage = damage;
            // Each pip of ballistic-reinforced, laser-reflective or reactive armor absorbs up to two points of damage
            // (Core pp.201-202; IO:AE p.81; TO:AUE pp.93-94), so damage beyond that capacity reaches the structure
            boolean absorbsTwoPerPip = false;

            if (ferroLamellorArmor
                  && Game.rulesManager.getRulesArmor().ferroLamellorArmorReduces(hit.getGeneralDamageType())) {
                tmpDamageHold = damage;
                damage = (int) Math.floor((((double) damage) * 4) / 5);
                if (damage <= 0) {
                    // An attack reduced to zero damages no armor, so it makes no armor-piercing check either (Core
                    // pp.191, 202)
                    mods.isHeadHit = false;
                    mods.clearCriticalChecks();
                    hit.clearArmorPiercing();
                }
                report = new Report(6073);
                report.subject = entityId;
                report.indent(3);
                report.add(damage);
                reportVec.addElement(report);
            } else if (ballisticArmor
                  && Game.rulesManager.getRulesArmor().ballisticReinforcedArmorReduces(hit.getGeneralDamageType())) {
                tmpDamageHold = damage;
                damage = Game.rulesManager.getRulesArmor().ballisticReinforcedArmorReduction(damage);
                absorbsTwoPerPip = true;
                report = new Report(6088);
                report.subject = entityId;
                report.indent(3);
                report.add(damage);
                reportVec.addElement(report);
            } else if (impactArmor && (hit.getGeneralDamageType() == HitDamageType.DAMAGE_PHYSICAL || hit.getGeneralDamageType() == HitDamageType.DAMAGE_PHYSICAL_NONATTACK)) {
                damage = Game.rulesManager.getRulesArmor().reduceImpactDamage(entityId, hit, damage, reportVec,
                      hit.getGeneralDamageType());
            } else if (reflectiveArmor &&
                       (hit.getGeneralDamageType() == HitDamageType.DAMAGE_PHYSICAL || hit.getGeneralDamageType() == HitDamageType.DAMAGE_PHYSICAL_NONATTACK) &&
                  !isBattleArmor) { // BA reflect does not receive extra physical damage
                tmpDamageHold = damage;
                int currArmor = entity.getArmor(hit);
                int dmgToDouble = Math.min(damage, currArmor / 2);
                damage += dmgToDouble;
                report = new Report(6066);
                report.subject = entityId;
                report.indent(3);
                report.add(currArmor);
                report.add(tmpDamageHold);
                report.add(dmgToDouble);
                report.add(damage);
                reportVec.addElement(report);
            } else if (reflectiveArmor && areaSatArty && !isBattleArmor) {
                tmpDamageHold = damage; // BA reflect does not receive extra AE damage
                int currArmor = entity.getArmor(hit);
                int dmgToDouble = Math.min(damage, currArmor / 2);
                damage += dmgToDouble;
                report = new Report(6087);
                report.subject = entityId;
                report.indent(3);
                report.add(currArmor);
                report.add(tmpDamageHold);
                report.add(dmgToDouble);
                report.add(damage);
                reportVec.addElement(report);
            } else if (reflectiveArmor && (hit.getGeneralDamageType() == HitDamageType.DAMAGE_ENERGY || hit.getGeneralDamageType() == HitDamageType.DAMAGE_HEAT)) {
                tmpDamageHold = damage;
                damage = Game.rulesManager.getRulesArmor().reflectiveArmorReduction(damage);
                absorbsTwoPerPip = true;
                if (tmpDamageHold == 1) {
                    damage = 1;
                }
                report = new Report(6067);
                report.subject = entityId;
                report.indent(3);
                report.add(damage);
                reportVec.addElement(report);
            } else if (reactiveArmor &&
                       ((hit.getGeneralDamageType() == HitDamageType.DAMAGE_MISSILE) ||
                        (hit.getGeneralDamageType() == HitDamageType.DAMAGE_ARMOR_PIERCING_MISSILE) ||
                        areaSatArty)) {
                tmpDamageHold = damage;
                damage = Game.rulesManager.getRulesArmor().reactiveArmorReduction(damage);
                absorbsTwoPerPip = true;
                if (tmpDamageHold == 1) {
                    damage = 1;
                }
                report = new Report(6068);
                report.subject = entityId;
                report.indent(3);
                report.add(damage);
                reportVec.addElement(report);
            } else if (heatArmor && hit.getHeatWeapon() ) {
                tmpDamageHold = damage;
                damage = (int) Math.ceil((((double) damage) / 2));
                if (tmpDamageHold == 1) {
                    damage = 1;
                }
                report = new Report(6093);
                report.subject = entityId;
                report.indent(3);
                report.add(tmpDamageHold);
                report.add(damage);
                reportVec.addElement(report);
            } else if (hit.getGeneralDamageType() == HitDamageType.DAMAGE_AX) {
                tmpDamageHold = Game.rulesManager.getRulesAmmo().getAXMissileDamage(entity.getArmor(hit), mods, damage);
                if (tmpDamageHold != damage) {
                    damage = tmpDamageHold;
                    report = new Report();
                    report.subject = entityId;
                    report.indent(3);
                    report.add(getArmorFriendlyName(mods));
                    reportVec.addElement(report);
                }
            }

            // if there's a mast mount in the rotor, it and all other equipment on it get destroyed if it takes
            // any amount of damage (0 is no damage)
            if ((entity instanceof VTOL) &&
                  (hit.getLocation() == VTOL.LOC_ROTOR) &&
                  entity.hasWorkingMisc(MiscType.F_MAST_MOUNT, null, VTOL.LOC_ROTOR) &&
                  (damage > 0)) {
                report = new Report(6081);
                report.subject = entityId;
                report.indent(2);
                reportVec.addElement(report);
                for (Mounted<?> mount : entity.getMisc()) {
                    if (mount.getLocation() == VTOL.LOC_ROTOR) {
                        mount.setHit(true);
                    }
                }
            }
            // Need to account for the possibility of hardened armor here
            int armorThreshold = entity.getArmor(hit);
            if (hardenedAbsorbsTwoPerPip) {
                armorThreshold *= 2;
                armorThreshold -= (entity.isHardenedArmorDamaged(hit)) ? 1 : 0;
                reportVec.lastElement().newlines = 0;
                report = new Report(6069);
                report.subject = entityId;
                report.indent(3);
                int reportedDamage = damage / 2;
                if ((damage % 2) > 0) {
                    report.add(reportedDamage + ".5");
                } else {
                    report.add(reportedDamage);
                }

                reportVec.addElement(report);
            }

            // Two-per-pip armor holds while its pips can absorb the original damage
            boolean armorAbsorbsAll = absorbsTwoPerPip
                  ? ((2 * entity.getArmor(hit)) >= tmpDamageHold)
                  : (armorThreshold >= damage);
            if (armorAbsorbsAll) {

                // armor absorbs all damage
                // Hardened armor deals with damage in its own fashion...
                if (hardenedAbsorbsTwoPerPip) {
                    int armorBefore = entity.getArmor(hit);
                    armorThreshold -= damage;
                    entity.setHardenedArmorDamaged(hit, (armorThreshold % 2) > 0);
                    entity.setArmor((armorThreshold / 2) + (armorThreshold % 2), hit);
                    // Only the full pips removed count toward the 20-damage PSR (Core p.201; TO:AUE p.93)
                    damage = armorBefore - entity.getArmor(hit);
                } else {
                    entity.setArmor(entity.getArmor(hit) - damage, hit);
                }

                // set "armor damage" flag for HarJel II/III
                // we only care about this if there is armor remaining,
                // so don't worry about the case where damage exceeds
                // armorThreshold
                if ((entity instanceof Mek) && (damage > 0)) {
                    ((Mek) entity).setArmorDamagedThisTurn(hit.getLocation(), true);
                }

                // We should only record the applied damage, although original and tmpDamageHold
                // damage may be needed for other calculations
                entity.damageThisPhase += damage;

                damage = 0;
                // Use trooper-specific messages for Battle Armor
                if (entity instanceof BattleArmor) {
                    report = new Report(entity.isHardenedArmorDamaged(hit) ? 6097 : 6096);
                    report.add(entity.getLocationAbbr(hit));
                    report.add(entity.getArmor(hit));
                } else {
                    report = new Report(entity.isHardenedArmorDamaged(hit) ? 6086 : 6085);
                    report.add(entity.getArmor(hit));
                }

                report.subject = entityId;
                report.indent(3);
                reportVec.addElement(report);

                // teleMissiles are destroyed if they lose all armor
                if ((entity instanceof TeleMissile) && (entity.getArmor(hit) == damage)) {
                    reportVec.addAll(manager.destroyEntity(entity, "damage", false));
                }

            } else {
                // damage goes on to internal
                int absorbed = Math.max(entity.getArmor(hit), 0);
                int pipsRemoved = absorbed;
                if (hardenedAbsorbsTwoPerPip) {
                    absorbed = (absorbed * 2) - ((entity.isHardenedArmorDamaged(hit)) ? 1 : 0);
                }
                if (reflectiveArmor && (hit.getGeneralDamageType() == HitDamageType.DAMAGE_PHYSICAL || hit.getGeneralDamageType() == HitDamageType.DAMAGE_PHYSICAL_NONATTACK)
                      && !isBattleArmor) {
                    absorbed = (int) Math.ceil(absorbed / 2.0);
                    damage = tmpDamageHold;
                    tmpDamageHold = 0;
                }
                entity.setArmor(IArmorState.ARMOR_DESTROYED, hit);
                // Only the armor pips removed count toward the 20-damage PSR, for armor that absorbs two points per
                // pip as for any other (Core p.201; TO:AUE p.93)
                entity.damageThisPhase += pipsRemoved;
                damage = absorbsTwoPerPip ? (tmpDamageHold - (2 * absorbed)) : (damage - absorbed);
                report = new Report(6090);
                report.subject = entityId;
                report.indent(3);
                reportVec.addElement(report);
                if (entity.isBuildingEntityOrGunEmplacement()) {
                    // gun emplacements have no internal,
                    // destroy the section
                    entity.destroyLocation(hit.getLocation());
                    report = new Report(6115);
                    report.subject = entityId;
                    reportVec.addElement(report);

                    if (entity.getTransferLocation(hit).getLocation() == Entity.LOC_DESTROYED) {
                        reportVec.addAll(manager.destroyEntity(entity, "damage", false));
                    }
                }
            }

            // targets with BAR armor get crits, depending on damage and BAR rating
            if (entity.hasBARArmor(hit.getLocation())) {
                if (origDamage > entity.getBARRating(hit.getLocation())) {
                    if (entity.hasArmoredChassis()) {
                        // crit roll with -1 mod
                        reportVec.addAll(manager.criticalEntity(entity,
                              hit.getLocation(),
                              hit.isRear(),
                              -1 + critBonus,
                              damageOriginal));
                    } else {
                        reportVec.addAll(manager.criticalEntity(entity,
                              hit.getLocation(),
                              hit.isRear(),
                              critBonus,
                              damageOriginal));
                    }
                }
            }
        }
        return damage;
    }

    // Get the friendly name for armors
    public String getArmorFriendlyName(ModsInfo mods) {
        if (mods.reflectiveArmor) {
            return ArmorType.getArmorTypeName(ArmorType.T_ARMOR_REFLECTIVE);
        }
        if (mods.ballisticArmor) {
            return ArmorType.getArmorTypeName(ArmorType.T_ARMOR_BALLISTIC_REINFORCED);
        }
        if (mods.hardenedArmor) {
            return ArmorType.getArmorTypeName(ArmorType.T_ARMOR_HARDENED);
        }
        if (mods.abaArmor) {
            return ArmorType.getArmorTypeName(ArmorType.T_ARMOR_ANTI_PENETRATIVE_ABLATION);
        }
        if (mods.ferroLamellorArmor) {
            return ArmorType.getArmorTypeName(ArmorType.T_ARMOR_FERRO_LAMELLOR);
        }
        if (mods.reactiveArmor) {
            return ArmorType.getArmorTypeName(ArmorType.T_ARMOR_REACTIVE);
        }
        return "";
    }

    /**
     * Record-type class that various methods pass around and modify
     */
    public static class ModsInfo {
        public boolean ballisticArmor = false;
        public boolean ferroFibrousArmor = false;
        public boolean ferroLamellorArmor = false;
        public boolean hardenedArmor = false;
        public boolean impactArmor = false;
        public boolean reactiveArmor = false;
        public boolean reflectiveArmor = false;
        public boolean isBattleArmor = false;
        public boolean isHeadHit = false;
        public boolean damageIS = false;
        public boolean wasDamageIS = false;
        public boolean bar5 = false;
        public boolean tookInternalDamage = false;
        public int critBonus = 0;
        public int crits = 0;
        /** Number of critical checks from the hit location table, before any structure damage */
        public int locationCrits = 0;
        /** Modifier to a location critical check from the armor struck */
        public int locationCritModifier = 0;
        public int specCrits = 0;
        public int damageOriginal = 0;
        public boolean heatArmor = false;
        public boolean abaArmor = false;

        private void clearCriticalChecks() {
            crits = 0;
            locationCrits = 0;
        }
    }
}
