package megamek.common.rules.totalwarfare;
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

import java.util.List;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.WeaponType;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.Weather;
import megamek.common.rules.RulesTerrain;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Mek;
import megamek.common.units.Terrain;
import megamek.common.units.Terrains;

public class TWRulesTerrain extends RulesTerrain {
    /** {@inheritDoc} */
    @Override
    public boolean isFireIgnitable(Hex hex) {
        return hex.isIgnitable();
    }

    /** {@inheritDoc} */
    @Override
    public boolean allowsAccidentalFireIgnition() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public int fireIgnitionHeatThreshold(Hex hex) {
        return 0;
    }

    /** {@inheritDoc} */
    @Override
    public boolean fireIgnitionThresholdMet(Hex hex, int heat, int missiles) {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesAccumulatedFireIgnition() {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public int fireIgnitionWeaponHeat(WeaponType weapon) {
        return 0;
    }

    /** {@inheritDoc} */
    @Override
    public boolean fireAndSmokeSpread(boolean tacOpsFireOption) {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public void applySnowfallTerrain(Hex hex, Weather weather) {}

    /** {@inheritDoc} */
    @Override
    public int snowMovementCost(Entity entity, int level) {
        EntityMovementMode mode = entity.getMovementMode();
        if (level == 2) {
            return mode.isHoverOrWiGE() ? 0 : 1;
        }
        return mode.isWheeled() || (entity.isConventionalInfantry()
              && (mode.isJumpOrLegInfantry() || mode.isMotorizedInfantry())) ? 1 : 0;
    }

    /** {@inheritDoc} */
    @Override
    public boolean snowPreventsMovement(Entity entity) {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesStandardSnowTerrainRules() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public int snowHeatDissipation(Mek mek, boolean endedMovementInSnow) {
        return 0;
    }


    /** {@inheritDoc} */
    @Override
    public List<Coords> avalancheStartDestinations(Board board, Entity entity, Coords position) {
        return List.of();
    }

    /** {@inheritDoc} */
    @Override
    public boolean avalancheContinues(Hex current, Hex next) {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isTerrainAllowedAtTemperature(int terrainType, int temperature) {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public int mudOrIceMovementCost(Entity entity, int terrainType) {
        if (entity.getMovementMode().isHoverOrWiGE()) {
            return 0;
        }
        if ((terrainType == Terrains.MUD)
              && (entity.isNaval() || entity.hasAbility(OptionsConstants.PILOT_TM_SWAMP_BEAST))) {
            return 0;
        }
        return 1;
    }

    /** {@inheritDoc} */
    @Override
    public int mudOrIcePilotingModifier(Entity entity, int terrainType) {
        if (entity.getMovementMode().isHoverOrWiGE()) {
            return 0;
        }
        return terrainType == Terrains.MUD ? 1 : 4;
    }

    /** {@inheritDoc} */
    @Override
    public boolean iceCanBeDestroyed() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean nonCarefulIceMovementDiscount() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean iceRequiresRecklessChecks() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean iceAffectsAllMekPilotingChecks() {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public boolean mudAndIceCostsApplyOnRoads() {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public boolean canCrossIceSurface(Hex source, Hex destination, int sourceElevation, int destinationElevation) {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean requiresMudTurnCheck(Entity entity, Hex hex, EntityMovementType movementType) {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public void applyRainTerrain(Hex hex, Weather weather) {
        if (weather.isModerateRainOrLightningStorm()) {
            if ((hex.terrainsPresent() == 0)
                  || (hex.containsTerrain(Terrains.WATER) && (hex.depth() == 0))
                  || (hex.containsTerrain(Terrains.ROAD)
                  && hex.terrainLevel(Terrains.ROAD) == Terrains.ROAD_LVL_DIRT)) {
                hex.addTerrain(new Terrain(Terrains.MUD, 1));
                if (hex.containsTerrain(Terrains.WATER)) {
                    hex.removeTerrain(Terrains.WATER);
                }
            }
        }

        if (weather.isHeavyRainOrGustingRain()) {
            if (hex.containsTerrain(Terrains.WATER) && !hex.containsTerrain(Terrains.RAPIDS)
                  && (hex.depth() > 0)) {
                hex.addTerrain(new Terrain(Terrains.RAPIDS, 1));
            } else if (!hex.containsTerrain(Terrains.BUILDING)
                  && !hex.containsTerrain(Terrains.PAVEMENT)
                  && (!hex.containsTerrain(Terrains.ROAD)
                  || hex.terrainLevel(Terrains.ROAD) == Terrains.ROAD_LVL_GRAVEL
                  || hex.terrainLevel(Terrains.ROAD) == Terrains.ROAD_LVL_DIRT)) {
                hex.addTerrain(new Terrain(Terrains.MUD, 1));
                if (hex.containsTerrain(Terrains.WATER)) {
                    hex.removeTerrain(Terrains.WATER);
                }
            }
        }

        if (weather.isDownpour()) {
            if (hex.containsTerrain(Terrains.WATER) && !(hex.terrainLevel(Terrains.RAPIDS) > 1)
                  && (hex.depth() > 0)) {
                hex.addTerrain(new Terrain(Terrains.RAPIDS, 2));
            } else if (hex.containsTerrain(Terrains.WATER)) {
                hex.addTerrain(new Terrain(Terrains.SWAMP, 1));
                hex.removeTerrain(Terrains.WATER);
            } else if (!hex.containsTerrain(Terrains.BUILDING)
                  && !hex.containsTerrain(Terrains.PAVEMENT)
                  && (!hex.containsTerrain(Terrains.ROAD)
                  || hex.terrainLevel(Terrains.ROAD) == Terrains.ROAD_LVL_GRAVEL
                  || hex.terrainLevel(Terrains.ROAD) == Terrains.ROAD_LVL_DIRT)) {
                hex.addTerrain(new Terrain(Terrains.MUD, 1));
            }
        }
    }

    /**
     * Do we change the road elevation cost? No
     *
     * @param srcHex the source hexagon
     * @param destHex the destination hexagon
     * @param deltaElevation the change in elevation
     * @return the road elevation cost difference
     */
    @Override
    public int getRoadElevationCostDifference(Hex srcHex, Hex destHex, int deltaElevation) { return 0; }

    /**
     * Can we change more levels than normally allowed? No
     *
     * @param srcHex the source hexagon
     * @param destHex the destination hexagon
     * @param maxElevationChange the maximum elevation change normally allowed
     * @return the adjusted maximum elevation change allowed
     */
    @Override
    public int getMaxElevationChangeAllowed(Hex srcHex, Hex destHex, int maxElevationChange) {
        return maxElevationChange;
    }
}
