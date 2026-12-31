/*
 * Copyright (C) 2004,2005 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2012-2026 The MegaMek Team. All Rights Reserved.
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


package megamek.common.weapons.infantry;

import java.io.Serial;
import java.util.Vector;

import megamek.common.Hex;
import megamek.common.Report;
import megamek.common.ToHitData;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.compute.ComputeSideTable;
import megamek.common.equipment.InfantryWeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.game.Game;
import megamek.common.loaders.EntityLoadingException;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;
import megamek.common.units.IBuilding;
import megamek.common.weapons.DamageType;
import megamek.common.weapons.Weapon;
import megamek.server.totalWarfare.TWGameManager;


/**
 * @author Jay Lawson
 */
public class InfantryHeatWeaponHandler extends InfantryWeaponHandler {


    /**
     *
     */
    @Serial
    private static final long serialVersionUID = 8430370552107061610L;

    /**
     *
     */
    public InfantryHeatWeaponHandler(ToHitData toHitData, WeaponAttackAction weaponAttackAction, Game game,
          TWGameManager twGameManager) throws EntityLoadingException {
        super(toHitData, weaponAttackAction, game, twGameManager);
        bSalvo = true;
    }

    /** A platoon's heat comes from its flame-based weapon, whether that is its primary or its secondary one */
    @Override
    protected Report applyExternalHeat(Entity entityTarget, int heat) {
        WeaponType heatWeapon = ((weapon instanceof InfantryWeaponMounted platoonWeapons)
              && !((weaponType instanceof InfantryWeapon primary) && primary.isFlameBased())
              && platoonWeapons.getOtherWeapon().isFlameBased()) ? platoonWeapons.getOtherWeapon() : weaponType;
        return externalHeatReport(entityTarget, hit, heat, subjectId, heatWeapon);
    }

    /** {@inheritDoc} Core Rules p. 123 (Starting a Fire). */
    @Override
    protected void recordCoreFireIgnition(int hits) {
        gameManager.addFireIgnitionAttack(target.getPosition(), target.getBoardId(), nDamPerHit * hits, 0);
    }

    @Override
    protected void handleEntityDamage(Entity entityTarget, Vector<Report> vPhaseReport, IBuilding bldg, int hits,
          int nCluster, int bldgAbsorbs) {
        if (entityTarget.tracksHeat()) {
            Report.addNewline(vPhaseReport);
            // heat
            hit = entityTarget.rollHitLocation(toHit.getHitTable(),
                  toHit.getSideTable(), weaponAttackAction.getAimedLocation(), weaponAttackAction
                        .getAimingMode(), toHit.getCover());
            hit.setAttackerId(getAttackerId());

            Hex targetHex = game.getBoard().getHex(target.getPosition());
            boolean indirect = weapon.hasModes() && weapon.curMode().getName().equals(Weapon.MODE_INDIRECT_HEAT);
            boolean partialCoverForIndirectFire = indirect &&
                  (unitGainsPartialCoverFromWater(targetHex, entityTarget)
                        || (WeaponAttackAction.targetInShortCoverBuilding(target)
                        && entityTarget.locationIsLeg(hit.getLocation())));

            if ((!indirect || partialCoverForIndirectFire)
                  && entityTarget.removePartialCoverHits(hit.getLocation(), toHit
                        .getCover(),
                  ComputeSideTable.sideTable(attackingEntity, entityTarget, weapon.getCalledShot().getCall()))) {
                // Weapon strikes Partial Cover.
                handlePartialCoverHit(entityTarget, vPhaseReport, hit, bldg, hits,
                      nCluster, bldgAbsorbs);
                return;
            }

            int nDamage = nDamPerHit * Math.min(nCluster, hits);
            // Building may absorb some damage.
            boolean targetStickingOutOfBuilding = unitStickingOutOfBuilding(targetHex, entityTarget);
            nDamage = absorbBuildingDamage(nDamage, entityTarget, bldgAbsorbs,
                  vPhaseReport, bldg, targetStickingOutOfBuilding);
            nDamage = checkTerrain(nDamage, entityTarget, vPhaseReport);
            nDamage = checkLI(nDamage, entityTarget, vPhaseReport);
            nDamage = getBuildingDamageAdjustment(entityTarget, bldg, targetStickingOutOfBuilding, nDamage);

            Report heatReport = applyExternalHeat(entityTarget, nDamage);
            // If using BMM heat option, do damage as well as heat
            if (game.getOptions().booleanOption(OptionsConstants.BASE_INFANTRY_DAMAGE_HEAT)) {
                vPhaseReport.addAll(gameManager.damageEntity(entityTarget, hit, nDamage, false,
                      attackingEntity.getSwarmTargetId() == entityTarget.getId() ?
                            DamageType.IGNORE_PASSENGER :
                            damageType,
                      false, false, throughFront, underWater, nukeS2S));
            }
            vPhaseReport.add(heatReport);
        } else {
            // Only heat-tracking targets can be hurt by the heat itself. Against anything else - vehicles,
            // infantry, ProtoMeks - the attack falls back to ordinary damage, so say why rather than leaving the
            // player to wonder where the heat went. True Inferno effects are an SRM-only rule and are declared
            // before the battle; the F-tag support weapons are incendiary, not Inferno (TM pp. 350-352 errata).
            // Only on the first cluster: this method runs once per damage grouping, and the reason applies to the
            // whole attack rather than to each grouping.
            if (firstHit) {
                // super.handleEntityDamage() opens with Report.addNewline(vPhaseReport) on the salvo path,
                // and bSalvo is always true for this handler. That call breaks the LAST report in the vector,
                // so inserting the explanation first would hand it the line break meant for the line above it
                // and glue the two together. Give the preceding line its break here, and the explanation then
                // takes the one super adds.
                Report.addNewline(vPhaseReport);

                Report noHeatReport = new Report(3407);
                noHeatReport.subject = subjectId;
                noHeatReport.indent(2);
                noHeatReport.addDesc(entityTarget);
                vPhaseReport.addElement(noHeatReport);
            }

            super.handleEntityDamage(entityTarget, vPhaseReport, bldg, hits, nCluster, bldgAbsorbs);
        }
    }
}
