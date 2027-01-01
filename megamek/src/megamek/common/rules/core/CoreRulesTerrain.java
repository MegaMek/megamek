package megamek.common.rules.core;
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

import java.util.ArrayList;
import java.util.List;

import megamek.common.Hex;
import megamek.common.battlefieldSupport.BFSAssetType;
import megamek.common.battlefieldSupport.BFSSpecialType;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.WeaponType;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.Weather;
import megamek.common.rules.RulesTerrain;
import megamek.common.units.Crew;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Mek;
import megamek.common.units.QuadVee;
import megamek.common.units.Tank;
import megamek.common.units.Terrain;
import megamek.common.units.Terrains;
import megamek.common.weapons.handlers.plasma.PlasmaRifleHandler;

public class CoreRulesTerrain extends RulesTerrain {
    /** {@inheritDoc} Core Rules p. 123 (Flammable Hexes). */
    @Override
    public boolean isFireIgnitable(Hex hex) {
        if (hex.containsTerrain(Terrains.BUILDING)) {
            return true;
        }
        return hex.containsAnyTerrainOf(Terrains.WOODS, Terrains.JUNGLE, Terrains.FOLIAGE_ELEV)
              && !hex.containsAnyTerrainOf(Terrains.ICE, Terrains.MUD, Terrains.SNOW, Terrains.SWAMP);
    }

    /** {@inheritDoc} Core Rules p. 123 (Starting a Fire). */
    @Override
    public boolean allowsAccidentalFireIgnition() {
        return false;
    }

    /** {@inheritDoc} Core Rules pp. 123 and 136 (Starting a Fire). */
    @Override
    public int fireIgnitionHeatThreshold(Hex hex) {
        if (!isFireIgnitable(hex)) {
            return 0;
        }
        if (hex.containsTerrain(Terrains.BUILDING)) {
            int buildingType = hex.terrainLevel(Terrains.BUILDING);
            int height = hex.terrainLevel(Terrains.BLDG_ELEV);
            return ((buildingType >= 1) && (buildingType <= 4) && (height > 0)) ? buildingType * height : 0;
        }
        return 4;
    }

    /** {@inheritDoc} Core Rules pp. 123 and 136 (Starting a Fire). */
    @Override
    public boolean fireIgnitionThresholdMet(Hex hex, int heat, int missiles) {
        int threshold = fireIgnitionHeatThreshold(hex);
        return (threshold > 0) && (hex.containsTerrain(Terrains.BUILDING)
              ? heat + (2 * missiles) >= threshold : (heat >= threshold) || (missiles >= 4));
    }

    /** {@inheritDoc} Core Rules p. 123 (Starting a Fire). */
    @Override
    public boolean usesAccumulatedFireIgnition() {
        return true;
    }

    /** {@inheritDoc} Core Rules pp. 123, 184 and 189 (Starting a Fire). */
    @Override
    public int fireIgnitionWeaponHeat(WeaponType weapon) {
        if (weapon.hasFlag(WeaponType.F_NO_FIRES)) {
            return 0;
        }
        if (weapon.hasFlag(WeaponType.F_FLAMER)) {
            int heat = weapon.getDamage();
            return weapon.hasFlag(WeaponType.F_ER_FLAMER) ? Math.max(1, heat / 2) : Math.max(0, heat);
        }
        if (weapon.hasFlag(WeaponType.F_PLASMA)) {
            return PlasmaRifleHandler.rollPlasmaHeat(weapon);
        }
        return weapon.hasFlag(WeaponType.F_PLASMA_MFUK) ? 5 : 0;
    }

    /** {@inheritDoc} Core Rules pp. 123-124 (Fire and Smoke). */
    @Override
    public boolean fireAndSmokeSpread(boolean tacOpsFireOption) {
        return tacOpsFireOption;
    }


    private static final int MAX_ICE_TEMPERATURE = 5;
    private static final int MIN_MUD_TEMPERATURE = -10;

    /**
     * {@inheritDoc}
     * Core Rules p. 125 (Avalanche), with errata p. 3.
     */
    @Override
    public List<Coords> avalancheStartDestinations(Board board, Entity entity, Coords position) {
        Hex start = board.getHex(position);
        if (!(entity instanceof Mek) || (start == null) || !start.containsTerrain(Terrains.SNOW)) {
            return List.of();
        }
        List<Coords> lower = new ArrayList<>();
        List<Coords> snowy = new ArrayList<>();
        for (int direction = 0; direction < 6; direction++) {
            Coords neighbor = position.translated(direction);
            Hex hex = board.getHex(neighbor);
            if ((hex != null) && (hex.getLevel() < start.getLevel())) {
                lower.add(neighbor);
                if (hex.containsTerrain(Terrains.SNOW)) {
                    snowy.add(neighbor);
                }
            }
        }
        return snowy.isEmpty() ? lower : snowy;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 125 (Avalanche), with errata p. 3.
     */
    @Override
    public boolean avalancheContinues(Hex current, Hex next) {
        return (current != null) && current.containsTerrain(Terrains.SNOW)
              && (next != null) && (next.getLevel() < current.getLevel());
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Ice and Mud). The temperature thresholds implement the rules' extreme temperature restrictions.
     */
    @Override
    public boolean isTerrainAllowedAtTemperature(int terrainType, int temperature) {
        return switch (terrainType) {
            case Terrains.ICE -> temperature <= MAX_ICE_TEMPERATURE;
            case Terrains.MUD -> temperature >= MIN_MUD_TEMPERATURE;
            default -> true;
        };
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Ice and Mud).
     */
    @Override
    public int mudOrIceMovementCost(Entity entity, int terrainType) {
        EntityMovementMode mode = entity.getMovementMode();
        if (terrainType == Terrains.MUD) {
            return (entity instanceof Mek) || mode.isHoverOrWiGE() || entity.isNaval() ? 0 : 1;
        }
        boolean vehicle = (entity instanceof Tank) || ((entity instanceof BattlefieldSupportAsset asset)
              && (asset.getAssetType() == BFSAssetType.VEHICLE));
        boolean snowSpecial = (entity instanceof BattlefieldSupportAsset asset)
              && asset.hasSpecial(BFSSpecialType.SNOW);
        return vehicle && (mode == EntityMovementMode.WHEELED) && !snowSpecial ? 1 : 0;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Ice), with errata p. 3.
     */
    @Override
    public int mudOrIcePilotingModifier(Entity entity, int terrainType) {
        return (terrainType == Terrains.ICE) && (entity instanceof Mek) ? 1 : 0;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Ice).
     */
    @Override
    public boolean iceCanBeDestroyed() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Ice).
     */
    @Override
    public boolean nonCarefulIceMovementDiscount() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Ice), with errata p. 3.
     */
    @Override
    public boolean iceRequiresRecklessChecks() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Ice), with errata p. 3.
     */
    @Override
    public boolean iceAffectsAllMekPilotingChecks() {
        return true;
    }

    /**
     * {@inheritDoc}
     * Core Rules pp. 53 and 124 (Road Movement, Ice and Mud).
     */
    @Override
    public boolean mudAndIceCostsApplyOnRoads() {
        return true;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Ice).
     */
    @Override
    public boolean canCrossIceSurface(Hex source, Hex destination, int sourceElevation, int destinationElevation) {
        return !(source.containsTerrain(Terrains.ICE) && source.containsTerrain(Terrains.WATER)
              && destination.containsTerrain(Terrains.ICE) && destination.containsTerrain(Terrains.WATER)
              && ((sourceElevation < 0) != (destinationElevation < 0)));
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 124 (Mud).
     */
    @Override
    public boolean requiresMudTurnCheck(Entity entity, Hex hex, EntityMovementType movementType) {
        return (entity instanceof Mek) && hex.containsTerrain(Terrains.MUD)
              && ((movementType == EntityMovementType.MOVE_RUN) || (movementType == EntityMovementType.MOVE_SPRINT));
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Rain).
     */
    @Override
    public void applyRainTerrain(Hex hex, Weather weather) {
        if ((weather.isHeavyRainOrDownpour() || weather.isGustingRain())
              && !(hex.containsTerrain(Terrains.WATER) && (hex.depth() > 0))
              && !hex.containsTerrain(Terrains.PAVEMENT)
              && !hex.containsTerrain(Terrains.ROAD)
              && !hex.containsTerrain(Terrains.BUILDING)) {
            hex.addTerrain(new Terrain(Terrains.MUD, 1));
        }
    }

    /** {@inheritDoc} Core Rules p. 121 (Snowfall). */
    @Override
    public void applySnowfallTerrain(Hex hex, Weather weather) {
        if ((weather.isHeavySnow() || weather.isBlizzard())
              && !(hex.containsTerrain(Terrains.WATER) && (hex.depth() > 0))
              && !hex.containsTerrain(Terrains.SNOW)) {
            hex.addTerrain(new Terrain(Terrains.SNOW, 2));
        }
    }

    /** {@inheritDoc} Core Rules p. 125 (Snow). */
    @Override
    public int snowMovementCost(Entity entity, int level) {
        boolean snowSpecial = (entity instanceof BattlefieldSupportAsset asset)
              && asset.hasSpecial(BFSSpecialType.SNOW);
        if (snowSpecial) {
            return 0;
        }
        EntityMovementMode mode = entity.getMovementMode();
        return ((entity instanceof Tank) || (entity instanceof QuadVee) || entity.isConventionalInfantry()
              || (entity instanceof BattlefieldSupportAsset)) && mode.isTrackedOrWheeled() ? 1 : 0;
    }

    /** {@inheritDoc} Core Rules p. 125 (Snow). */
    @Override
    public boolean snowPreventsMovement(Entity entity) {
        if (!entity.getMovementMode().isLegInfantry()) {
            return false;
        }
        if (entity instanceof BattlefieldSupportAsset asset) {
            return (asset.getAssetType() == BFSAssetType.CONV_INFANTRY) && !asset.hasSpecial(BFSSpecialType.SNOW);
        }
        return entity.isConventionalInfantry() && ((entity.getCrew() == null)
              || !entity.getCrew().getOptions().stringOption(OptionsConstants.MISC_ENV_SPECIALIST)
                    .equals(Crew.ENVIRONMENT_SPECIALIST_SNOW));
    }

    /** {@inheritDoc} Core Rules p. 125 (Snow). */
    @Override
    public boolean usesStandardSnowTerrainRules() {
        return false;
    }

    /** {@inheritDoc} Core Rules pp. 121 and 125 (Snowfall and Snow). */
    @Override
    public int snowHeatDissipation(Mek mek, boolean endedMovementInSnow) {
        if (!endedMovementInSnow) {
            return 0;
        }
        if (mek.isProne()) {
            return 4;
        }
        int legs = 0;
        for (int location = 0; location < mek.locations(); location++) {
            if (mek.locationIsLeg(location) && (mek.getInternal(location) > 0)) {
                legs++;
            }
        }
        return legs;
    }

    /**
     * {@inheritDoc}
     * Road to road elevation change is -1 MP. Core Rules p. 53 (Road Movement).
     */
    @Override
    public int getRoadElevationCostDifference(Hex srcHex, Hex destHex, int deltaElevation) {
        if (srcHex.containsTerrain(Terrains.ROAD) && destHex.containsTerrain(Terrains.ROAD) && deltaElevation > 0) {
            return 1;
        }
        return 0;
    }

    /**
     * {@inheritDoc}
     * Using roads can increase the max elevation change by 1. Core Rules p. 53 (Road Movement).
     */
    @Override
    public int getMaxElevationChangeAllowed(Hex srcHex, Hex destHex, int maxElevationChange) {
        if (srcHex.containsTerrain(Terrains.ROAD) && destHex.containsTerrain(Terrains.ROAD)) {
            return (maxElevationChange != Entity.UNLIMITED_JUMP_DOWN) ? maxElevationChange + 1 : maxElevationChange;
        }
        return maxElevationChange;
    }
}
