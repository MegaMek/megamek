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


import java.math.BigDecimal;
import java.math.RoundingMode;

import megamek.common.battlefieldSupport.BFSAssetType;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.planetaryConditions.Weather;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rules.RulesEnvironment;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.Mek;
import megamek.common.units.Tank;
import megamek.common.units.Targetable;

public class CoreRulesEnvironment extends RulesEnvironment {

    /** {@inheritDoc} Core Rules p. 121 (Rain, Snowfall and Wind). */
    @Override
    public boolean usesStandardWeatherRules(Weather weather) {
        return !weather.isGustingRain() && !weather.isHeavySnow() && !weather.isBlizzard();
    }

    /** {@inheritDoc} Core Rules p. 121 (Low Visibility, Snowfall and Wind). */
    @Override
    public boolean isBlizzard(PlanetaryConditions conditions) {
        return conditions.getWeather().isBlizzard();
    }

    /** {@inheritDoc} Core Rules p. 121 (Rain and Snowfall). */
    @Override
    public boolean weatherDisablesFire(Weather weather) {
        return weather.isHeavyRainOrDownpour() || weather.isGustingRain() || weather.isHeavySnow()
              || weather.isBlizzard();
    }

    /** {@inheritDoc} Core Rules p. 121 (Rain and Snowfall). */
    @Override
    public boolean weatherAllowedAtTemperature(Weather weather, int temperature) {
        if (weather.isHeavyRainOrDownpour() || weather.isGustingRain()) {
            return (extremeColdLevel(temperature) == 0) && (extremeHeatLevel(temperature) == 0);
        }
        return !(weather.isHeavySnow() || weather.isBlizzard()) || (extremeHeatLevel(temperature) == 0);
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Night); the option enables the existing light rules instead.
     */
    @Override
    public boolean usesStandardLightRules(boolean coreLightOption) {
        return coreLightOption;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Low Visibility).
     */
    @Override
    public boolean usesStandardFogRules() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Low Visibility and Wind).
     */
    @Override
    public boolean usesStandardBlowingSandRules() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Wind).
     */
    @Override
    public boolean usesStandardWindRules() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Wind).
     */
    @Override
    public int windPilotingModifier(PlanetaryConditions conditions, Entity entity) {
        return hasWind(conditions) && (entity instanceof Mek) && !entity.isInBuilding() ? 1 : 0;
    }

    private boolean hasWind(PlanetaryConditions conditions) {
        return conditions.isBlowingSand() || conditions.getWeather().isGustingRain() || isBlizzard(conditions)
              || !conditions.getWind().isWeakerThan(Wind.MOD_GALE);
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Wind, Jumping).
     */
    @Override
    public boolean requiresWindJumpCheck(PlanetaryConditions conditions, Entity entity) {
        return (entity instanceof Mek) && !entity.isSpaceborne() && hasWind(conditions);
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Wind, DFA and Jumping).
     */
    @Override
    public int windJumpFallLevels(PlanetaryConditions conditions, Entity entity) {
        return requiresWindJumpCheck(conditions, entity) ? 1 : 0;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Low Visibility).
     */
    @Override
    public int lowVisibilityModifier(PlanetaryConditions conditions, Entity attacker, Targetable target) {
        if ((!conditions.isFog() && !conditions.isBlowingSand() && !isBlizzard(conditions)) || attacker.isSpaceborne()) {
            return 0;
        }
        if ((attacker instanceof Mek) && (target != null) && (attacker.getPosition() != null)
              && (target.getPosition() != null)
              && (attacker.getBoardId() == target.getBoardId()) && attacker.hasBAP()
              && (attacker.getPosition().distance(target.getPosition()) <= attacker.getBAPRange())) {
            return 0;
        }
        return 1;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Wind).
     */
    @Override
    public int windMovementCost(PlanetaryConditions conditions, Entity entity, EntityMovementMode movementMode) {
        boolean vehicle = (entity instanceof Tank) || ((entity instanceof BattlefieldSupportAsset asset)
              && (asset.getAssetType() == BFSAssetType.VEHICLE));
        return vehicle && movementMode.isHoverVTOLOrWiGE() && hasWind(conditions) ? 1 : 0;
    }

    public static final int EXTREME_COLD_LEVEL_ONE = -30;
    public static final int EXTREME_COLD_LEVEL_TWO = -51;
    public static final int EXTREME_COLD_LEVEL_THREE = -71;
    public static final int EXTREME_HEAT_LEVEL_ONE = 35;
    public static final int EXTREME_HEAT_LEVEL_TWO = 51;
    public static final int EXTREME_HEAT_LEVEL_THREE = 65;

    /**
     * Determines the Core extreme cold level for a temperature. The levels are described without exact temperatures
     * in Core Rules p. 120; the thresholds here are implementation choices.
     *
     * @param temperature the temperature in degrees Celsius
     *
     * @return the extreme cold level, or zero when it is not extremely cold
     */
    public int extremeColdLevel(int temperature) {
        if (temperature <= EXTREME_COLD_LEVEL_THREE) {
            return 3;
        } else if (temperature <= EXTREME_COLD_LEVEL_TWO) {
            return 2;
        } else if (temperature <= EXTREME_COLD_LEVEL_ONE) {
            return 1;
        }
        return 0;
    }

    /**
     * Determines the Core extreme heat level for a temperature. The levels are described without exact temperatures
     * in Core Rules pp. 120-121; the thresholds here are implementation choices.
     *
     * @param temperature the temperature in degrees Celsius
     *
     * @return the extreme heat level, or zero when it is not extremely hot
     */
    public int extremeHeatLevel(int temperature) {
        if (temperature >= EXTREME_HEAT_LEVEL_THREE) {
            return 3;
        } else if (temperature >= EXTREME_HEAT_LEVEL_TWO) {
            return 2;
        } else if (temperature >= EXTREME_HEAT_LEVEL_ONE) {
            return 1;
        }
        return 0;
    }

    /**
     * {@inheritDoc}
     * Core Rules pp. 120-121 (Extreme Temperatures).
     */
    @Override
    public int temperatureHeatChange(Entity entity, PlanetaryConditions conditions) {
        return 2 * temperatureAvoidModifier(entity, conditions);
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 120 (Cold).
     */
    @Override
    public boolean temperatureColdIsDissipation() {
        return true;
    }

    /**
     * {@inheritDoc}
     * Core Rules pp. 120-121 (Extreme Temperatures).
     */
    @Override
    public int temperatureAvoidModifier(Entity entity, PlanetaryConditions conditions) {
        if (!(entity instanceof Mek) || entity.isSpaceborne()) {
            return 0;
        }
        int temperature = conditions.getTemperature();
        return extremeHeatLevel(temperature) - extremeColdLevel(temperature);
    }

    /**
     * {@inheritDoc}
     * Core Rules pp. 120-121 (Cold and Heat, Life Support).
     */
    @Override
    public int lifeSupportDamage(int normalDamage, int heat, boolean torsoCockpit,
          PlanetaryConditions conditions) {
        int cold = extremeColdLevel(conditions.getTemperature());
        if ((cold > 0) && !torsoCockpit) {
            int protectedHits = (heat >= 21) ? 3 : (heat >= 11) ? 2 : (heat >= 5) ? 1 : 0;
            return Math.max(0, cold - protectedHits);
        }
        return normalDamage + ((normalDamage > 0) ? extremeHeatLevel(conditions.getTemperature()) : 0);
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Snowfall).
     */
    @Override
    public int temperatureForWeather(Weather weather, int temperature) {
        return switch (weather) {
            case LIGHT_SNOW, MOD_SNOW, HEAVY_SNOW, SNOW_FLURRIES, BLIZZARD -> temperature;
            default -> PlanetaryConditions.setTempFromWeather(weather, temperature);
        };
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Snowfall).
     */
    @Override
    public boolean usesStandardSnowTemperatureRestrictions() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Gravity).
     */
    @Override
    public float groundGravity(float gravity) {
        if (gravity <= 0) {
            return gravity;
        }
        return Math.max(0.1f, new BigDecimal(Float.toString(gravity))
              .setScale(1, RoundingMode.HALF_UP).floatValue());
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Gravity, Falling).
     */
    @Override
    public int gravityFallDamage(Entity entity, int damage, float gravity) {
        if ((!(entity instanceof Mek) && !entity.isBattlefieldSupportAsset()) || entity.isSpaceborne()
              || (gravity <= 0)) {
            return Math.round(damage * gravity);
        }
        return BigDecimal.valueOf(damage).multiply(new BigDecimal(Float.toString(groundGravity(gravity))))
              .setScale(0, RoundingMode.CEILING).intValue();
    }

    /**
     * {@inheritDoc}
     * Core Rules pp. 121 and 136 (Gravity, Building Collapse).
     */
    @Override
    public int gravityCollapseDamage(Entity entity, int damage, float gravity) {
        if ((!(entity instanceof Mek) && !entity.isBattlefieldSupportAsset()) || entity.isSpaceborne()
              || (gravity <= 0)) {
            return damage;
        }
        return gravityFallDamage(entity, damage, gravity);
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Gravity).
     */
    @Override
    public boolean usesGravityMovementEffects() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Gravity, Jumping).
     */
    @Override
    public boolean usesTacticalGravityJumpChecks(Entity entity) {
        return entity.isSpaceborne() || (!(entity instanceof Mek) && !entity.isBattlefieldSupportAsset());
    }

    /**
     * {@inheritDoc}
     * Core Rules p. 121 (Gravity, Jumping).
     */
    @Override
    public boolean requiresGravityJumpCheck(Entity entity, float gravity) {
        return (entity instanceof Mek) && !entity.isSpaceborne()
              && (gravity > 0) && (groundGravity(gravity) != 1.0f);
    }
}
