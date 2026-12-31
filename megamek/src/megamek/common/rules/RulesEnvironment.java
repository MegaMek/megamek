package megamek.common.rules;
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
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.Targetable;

public abstract class RulesEnvironment {
    /**
     * Determines whether the standard weather-specific modifiers apply to the selected weather.
     *
     * @param weather the selected weather
     * @return whether the standard modifiers apply
     */
    public abstract boolean usesStandardWeatherRules(Weather weather);

    /**
     * Determines whether the current conditions represent a blizzard.
     *
     * @param conditions the planetary conditions
     * @return whether the conditions represent a blizzard
     */
    public abstract boolean isBlizzard(PlanetaryConditions conditions);

    /**
     * Determines whether the selected weather disables normal fire creation.
     *
     * @param weather the selected weather
     * @return whether ordinary fire creation is disabled
     */
    public abstract boolean weatherDisablesFire(Weather weather);

    /**
     * Determines whether the selected weather is compatible with the temperature.
     *
     * @param weather the selected weather
     * @param temperature the temperature in degrees Celsius
     * @return whether the combination is permitted
     */
    public abstract boolean weatherAllowedAtTemperature(Weather weather, int temperature);

    /**
     * Determines whether the existing light and searchlight rules are in force.
     *
     * @param coreLightOption whether the Core light override is enabled
     *
     * @return whether the existing light and searchlight rules apply
     */
    public abstract boolean usesStandardLightRules(boolean coreLightOption);

    /**
     * Determines whether the existing fog movement, visibility and combat rules apply.
     *
     * @return whether to use the standard fog effects
     */
    public abstract boolean usesStandardFogRules();

    /**
     * Determines whether the existing blowing-sand effects apply.
     *
     * @return whether to use the standard blowing-sand effects
     */
    public abstract boolean usesStandardBlowingSandRules();

    /**
     * Determines whether the existing wind combat and specialist modifiers apply.
     *
     * @return whether to use the standard wind modifiers
     */
    public abstract boolean usesStandardWindRules();

    /**
     * Calculates the wind modifier to a piloting check.
     *
     * @param conditions the planetary conditions
     * @param entity the affected unit
     *
     * @return the wind piloting modifier
     */
    public abstract int windPilotingModifier(PlanetaryConditions conditions, Entity entity);

    /**
     * Determines whether a Mek jumping without a DFA must make a wind landing check.
     *
     * @param conditions the planetary conditions
     * @param entity the jumping unit
     *
     * @return whether a wind landing check is required
     */
    public abstract boolean requiresWindJumpCheck(PlanetaryConditions conditions, Entity entity);

    /**
     * Determines the additional fall levels for a failed wind landing or DFA.
     *
     * @param conditions the planetary conditions
     * @param entity the falling unit
     *
     * @return the additional fall levels
     */
    public abstract int windJumpFallLevels(PlanetaryConditions conditions, Entity entity);

    /**
     * Calculates the low-visibility modifier for a ranged attack.
     *
     * @param conditions the planetary conditions
     * @param attacker the attacking unit
     * @param target the target of the attack
     *
     * @return the low-visibility target-number modifier
     */
    public abstract int lowVisibilityModifier(PlanetaryConditions conditions, Entity attacker, Targetable target);

    /**
     * Calculates the additional wind movement cost for entering a hex.
     *
     * @param conditions the planetary conditions
     * @param entity the moving unit
     * @param movementMode the unit's movement mode for this step
     *
     * @return the additional movement points per hex
     */
    public abstract int windMovementCost(PlanetaryConditions conditions, Entity entity,
          EntityMovementMode movementMode);

    /**
     * Calculates the ambient temperature's heat effect before heat-dissipating armor.
     *
     * @param entity the affected unit
     * @param conditions the planetary conditions
     *
     * @return heat added as a positive value, or heat dissipated or removed as a negative value
     */
    public abstract int temperatureHeatChange(Entity entity, PlanetaryConditions conditions);

    /**
     * Determines how ambient cold is applied to heat.
     *
     * @return whether cold adds dissipation instead of reducing external heat
     */
    public abstract boolean temperatureColdIsDissipation();

    /**
     * Calculates the ambient temperature modifier to heat shutdown and ammunition explosion Avoid numbers.
     *
     * @param entity the affected unit
     * @param conditions the planetary conditions
     *
     * @return the signed Avoid number modifier
     */
    public abstract int temperatureAvoidModifier(Entity entity, PlanetaryConditions conditions);

    /**
     * Calculates crew damage from damaged life support after applying ambient temperature.
     *
     * @param normalDamage crew damage before the ambient temperature effect
     * @param heat the unit's heat after dissipation
     * @param torsoCockpit whether the cockpit is torso-mounted
     * @param conditions the planetary conditions
     *
     * @return the number of crew hits
     */
    public abstract int lifeSupportDamage(int normalDamage, int heat, boolean torsoCockpit,
          PlanetaryConditions conditions);

    /**
     * Determines the temperature after setting a weather condition.
     *
     * @param weather the selected weather
     * @param temperature the existing temperature in degrees Celsius
     *
     * @return the resulting temperature in degrees Celsius
     */
    public abstract int temperatureForWeather(Weather weather, int temperature);

    /**
     * Determines whether the existing snowfall temperature restrictions apply.
     *
     * @return whether the existing restrictions are used
     */
    public abstract boolean usesStandardSnowTemperatureRestrictions();

    /**
     * Determines the gravity used by the ruleset for ground environmental effects.
     *
     * @param gravity the configured gravity in G
     *
     * @return the gravity rating to use
     */
    public abstract float groundGravity(float gravity);

    /**
     * Calculates fall damage after applying gravity.
     *
     * @param entity the falling unit
     * @param damage the unmodified damage
     * @param gravity the configured gravity in G
     *
     * @return the gravity-adjusted damage
     */
    public abstract int gravityFallDamage(Entity entity, int damage, float gravity);

    /**
     * Calculates building collapse damage after applying gravity.
     *
     * @param entity the affected unit
     * @param damage the unmodified collapse damage
     * @param gravity the configured gravity in G
     *
     * @return the gravity-adjusted damage
     */
    public abstract int gravityCollapseDamage(Entity entity, int damage, float gravity);

    /**
     * Determines whether gravity changes available movement points or causes overspeed checks.
     *
     * @return whether the existing gravity movement effects apply
     */
    public abstract boolean usesGravityMovementEffects();

    /**
     * Determines whether the existing Tactical Operations gravity jump checks apply.
     *
     * @param entity the affected unit
     *
     * @return whether to use the existing gravity jump checks
     */
    public abstract boolean usesTacticalGravityJumpChecks(Entity entity);

    /**
     * Determines whether a Mek jumping on a ground map must make a Core gravity landing check.
     *
     * @param entity the jumping unit
     * @param gravity the configured gravity in G
     *
     * @return whether the jump requires a gravity landing check
     */
    public abstract boolean requiresGravityJumpCheck(Entity entity, float gravity);
}
