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


import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.planetaryConditions.Weather;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rules.RulesEnvironment;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.Targetable;

public class TWRulesEnvironment extends RulesEnvironment {
    /** {@inheritDoc} */
    @Override
    public boolean usesStandardWeatherRules(Weather weather) {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isBlizzard(PlanetaryConditions conditions) {
        Weather weather = conditions.getWeather();
        return (weather.isLightSnow() || weather.isModerateSnow() || weather.isSnowFlurries() || weather.isHeavySnow())
              && !conditions.getWind().isWeakerThan(Wind.MOD_GALE);
    }

    /** {@inheritDoc} */
    @Override
    public boolean weatherDisablesFire(Weather weather) {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public boolean weatherAllowedAtTemperature(Weather weather, int temperature) {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesStandardLightRules(boolean coreLightOption) {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesStandardFogRules() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesStandardBlowingSandRules() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesStandardWindRules() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public int windPilotingModifier(PlanetaryConditions conditions, Entity entity) {
        return conditions.getWindPilotPenalty(entity);
    }

    /** {@inheritDoc} */
    @Override
    public boolean requiresWindJumpCheck(PlanetaryConditions conditions, Entity entity) {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public int windJumpFallLevels(PlanetaryConditions conditions, Entity entity) {
        return 0;
    }

    /** {@inheritDoc} */
    @Override
    public int lowVisibilityModifier(PlanetaryConditions conditions, Entity attacker, Targetable target) {
        return 0;
    }

    /** {@inheritDoc} */
    @Override
    public int windMovementCost(PlanetaryConditions conditions, Entity entity, EntityMovementMode movementMode) {
        return 0;
    }

    /** {@inheritDoc} */
    @Override
    public int temperatureHeatChange(Entity entity, PlanetaryConditions conditions) {
        if (entity.isSpaceborne()) {
            return 0;
        }
        int difference = conditions.getTemperatureDifference(50, -30);
        return (conditions.getTemperature() > 50) ? difference : -difference;
    }

    /** {@inheritDoc} */
    @Override
    public boolean temperatureColdIsDissipation() {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public int temperatureAvoidModifier(Entity entity, PlanetaryConditions conditions) {
        return 0;
    }

    /** {@inheritDoc} */
    @Override
    public int lifeSupportDamage(int normalDamage, int heat, boolean torsoCockpit,
          PlanetaryConditions conditions) {
        return normalDamage;
    }

    /** {@inheritDoc} */
    @Override
    public int temperatureForWeather(Weather weather, int temperature) {
        return PlanetaryConditions.setTempFromWeather(weather, temperature);
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesStandardSnowTemperatureRestrictions() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public float groundGravity(float gravity) {
        return gravity;
    }

    /** {@inheritDoc} */
    @Override
    public int gravityFallDamage(Entity entity, int damage, float gravity) {
        return Math.round(damage * gravity);
    }

    /** {@inheritDoc} */
    @Override
    public int gravityCollapseDamage(Entity entity, int damage, float gravity) {
        return damage;
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesGravityMovementEffects() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean usesTacticalGravityJumpChecks(Entity entity) {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean requiresGravityJumpCheck(Entity entity, float gravity) {
        return false;
    }
}
