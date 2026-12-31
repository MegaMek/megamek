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

import java.util.List;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.WeaponType;
import megamek.common.planetaryConditions.Weather;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Mek;

public abstract class RulesTerrain {

    /**
     * Determines whether the terrain in a hex permits ordinary weapon ignition.
     *
     * @param hex the target hex
     * @return whether the terrain is flammable
     */
    public abstract boolean isFireIgnitable(Hex hex);

    /**
     * Determines whether an attack that did not deliberately target a hex can ignite it.
     *
     * @return whether accidental ignition is allowed
     */
    public abstract boolean allowsAccidentalFireIgnition();

    /**
     * Returns the heat required to ignite a hex, or zero when phase-accumulated ignition is not used.
     *
     * @param hex the target hex
     * @return the heat threshold
     */
    public abstract int fireIgnitionHeatThreshold(Hex hex);

    /**
     * Determines whether the attacks accumulated during a phase ignite a hex.
     *
     * @param hex the target hex
     * @param heat total heat dealt
     * @param missiles total inferno missiles that hit
     * @return whether the hex ignites
     */
    public abstract boolean fireIgnitionThresholdMet(Hex hex, int heat, int missiles);

    /**
     * Determines whether deliberate fire attacks accumulate during the phase.
     *
     * @return whether phase-accumulated ignition is used
     */
    public abstract boolean usesAccumulatedFireIgnition();

    /**
     * Determines the heat dealt to a hex by a successful ignition attack.
     *
     * @param weapon the weapon that struck
     * @return heat contributed by one weapon hit
     */
    public abstract int fireIgnitionWeaponHeat(WeaponType weapon);

    /**
     * Determines whether the normal fire and smoke spread processing is enabled.
     *
     * @param tacOpsFireOption whether the TacOps fire option is enabled
     * @return whether fire and smoke can spread
     */
    public abstract boolean fireAndSmokeSpread(boolean tacOpsFireOption);

    /**
     * Finds the eligible first destinations for an avalanche caused by a fall.
     *
     * @param board the board containing the fall
     * @param entity the falling unit
     * @param position the hex in which the unit falls
     * @return equally eligible first destinations, or an empty list if no avalanche starts
     */
    public abstract List<Coords> avalancheStartDestinations(Board board, Entity entity, Coords position);

    /**
     * Determines whether an avalanche can continue into the next hex in its original direction.
     *
     * @param current the current avalanche hex
     * @param next the next hex in the direction of travel, or null at the board edge
     * @return true if a piloting check is required to avoid displacement into the next hex
     */
    public abstract boolean avalancheContinues(Hex current, Hex next);

    /**
     * Determines whether a terrain type can exist at the given temperature.
     *
     * @param terrainType the terrain type
     * @param temperature the temperature in degrees Celsius
     * @return true if the terrain is compatible with the temperature
     */
    public abstract boolean isTerrainAllowedAtTemperature(int terrainType, int temperature);

    /**
     * Applies rain-related terrain changes to a hex during board creation.
     *
     * @param hex the hex to update
     * @param weather the selected weather
     */
    public abstract void applyRainTerrain(Hex hex, Weather weather);

    /**
     * Applies snowfall-related terrain changes during board creation.
     *
     * @param hex the hex to update
     * @param weather the selected weather
     */
    public abstract void applySnowfallTerrain(Hex hex, Weather weather);

    /**
     * Returns the additional movement cost of snow.
     *
     * @param entity the moving unit
     * @param level the snow terrain level
     * @return the additional movement points
     */
    public abstract int snowMovementCost(Entity entity, int level);

    /**
     * Determines whether snow prevents a unit from moving into or out of a snow hex.
     *
     * @param entity the moving unit
     * @return whether snow prevents movement
     */
    public abstract boolean snowPreventsMovement(Entity entity);

    /**
     * Determines whether the standard deep-snow restrictions and piloting modifiers apply.
     *
     * @return whether to use the standard deep-snow rules
     */
    public abstract boolean usesStandardSnowTerrainRules();

    /**
     * Calculates additional heat dissipation from snow.
     *
     * @param mek the Mek ending its movement in the hex
     * @param endedMovementInSnow whether the Mek ended movement exposed to snow
     * @return the additional heat dissipated
     */
    public abstract int snowHeatDissipation(Mek mek, boolean endedMovementInSnow);

    /**
     * Returns the additional movement cost of mud or ice.
     *
     * @param entity the moving unit
     * @param terrainType the terrain type
     * @return the additional movement points
     */
    public abstract int mudOrIceMovementCost(Entity entity, int terrainType);

    /**
     * Returns the piloting modifier for mud or ice.
     *
     * @param entity the unit making the piloting roll
     * @param terrainType the terrain type
     * @return the piloting modifier
     */
    public abstract int mudOrIcePilotingModifier(Entity entity, int terrainType);

    /**
     * Indicates whether ice can be broken or melted during play.
     *
     * @return true when ice can be destroyed
     */
    public abstract boolean iceCanBeDestroyed();

    /**
     * Indicates whether the Total Warfare non-careful movement discount applies on ice.
     *
     * @return true when non-careful ice movement is discounted
     */
    public abstract boolean nonCarefulIceMovementDiscount();

    /**
     * Indicates whether non-careful movement on ice requires the Total Warfare reckless movement check.
     *
     * @return true when the check applies
     */
    public abstract boolean iceRequiresRecklessChecks();

    /**
     * Indicates whether ice modifies every Mek piloting check in the hex.
     *
     * @return true when all such checks receive the ice modifier
     */
    public abstract boolean iceAffectsAllMekPilotingChecks();

    /**
     * Indicates whether mud and ice movement modifiers apply while following a road.
     *
     * @return true when the modifiers still apply
     */
    public abstract boolean mudAndIceCostsApplyOnRoads();

    /**
     * Determines whether movement may cross an ice surface between two iced water hexes.
     *
     * @param source the source hex
     * @param destination the destination hex
     * @param sourceElevation the elevation in the source hex
     * @param destinationElevation the elevation in the destination hex
     * @return true if the move is allowed by the ice rule
     */
    public abstract boolean canCrossIceSurface(Hex source, Hex destination, int sourceElevation,
          int destinationElevation);

    /**
     * Determines whether a facing change requires a mud piloting check.
     *
     * @param entity the turning unit
     * @param hex the hex where the unit turns
     * @param movementType the overall movement type
     * @return true when a mud check is required
     */
    public abstract boolean requiresMudTurnCheck(Entity entity, Hex hex, EntityMovementType movementType);

    /**
     * Do we change the road elevation cost.
     *
     * @param srcHex the source hexagon
     * @param destHex the destination hexagon
     * @param deltaElevation the change in elevation
     * @return the road elevation cost difference
     */
    public abstract int getRoadElevationCostDifference(Hex srcHex, Hex destHex, int deltaElevation);

    /**
     * Can we change more levels than normally allowed?
     *
     * @param srcHex the source hexagon
     * @param destHex the destination hexagon
     * @param maxElevationChange the maximum elevation change normally allowed
     * @return the adjusted maximum elevation change allowed
     */
    public abstract int getMaxElevationChangeAllowed(Hex srcHex, Hex destHex, int maxElevationChange);
}
