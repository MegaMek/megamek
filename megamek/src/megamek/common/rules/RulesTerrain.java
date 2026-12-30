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
import megamek.common.planetaryConditions.Weather;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementType;

public abstract class RulesTerrain {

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
