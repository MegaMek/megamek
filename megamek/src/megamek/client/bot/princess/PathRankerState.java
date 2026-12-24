/*
 * Copyright (C) 2018-2025 The MegaMek Team. All Rights Reserved.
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

package megamek.client.bot.princess;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import megamek.common.board.Coords;
import megamek.common.moves.Key;
import megamek.common.moves.MovePath;
import megamek.common.rolls.TargetRoll;

/**
 * This class handles state information for Princess' path ranking algorithms, as the path ranker and its subclasses are
 * intended to be basically stateless.
 */
public class PathRankerState {
    private final Map<Key, Double> pathSuccessProbabilities = new HashMap<>();
    private final Map<Coords, Double> incomingFriendlyArtilleryDamage = new HashMap<>();
    private final Map<MovePath, List<TargetRoll>> pathPSRLists = new HashMap<>();

    /**
     * The map of success probabilities for given move paths. The calculation of a move success probability is pretty
     * complex, so we can cache them here.
     *
     * @return Map of path keys to success probabilities.
     */
    public Map<Key, Double> getPathSuccessProbabilities() {
        return pathSuccessProbabilities;
    }

    /**
     * Map of coordinates to known incoming artillery damage.
     *
     * @return Map of coordinates.
     */
    public Map<Coords, Double> getIncomingFriendlyArtilleryDamage() {
        return incomingFriendlyArtilleryDamage;
    }

    /**
     * Get the PSR list stored for the given path
     */
    public List<TargetRoll> getPSRList(MovePath path) {
    	return pathPSRLists.getOrDefault(path, null);
    }
    
    /**
     * Caches the given PSR list for the given path.
     */
    public void putPSRList(MovePath path, List<TargetRoll> psrList) {
    	pathPSRLists.put(path, psrList);
    }
    
    /**
     * This function clears the data that is only valid on a single pass through PathRanker.rankPaths
     */
    public void clearPerRankPathsData() {
    	pathSuccessProbabilities.clear();
    	pathPSRLists.clear();
    }
    
    /**
     * Convenience method that clears the current path ranker state entirely.
     */
    public void clearState() {
    	incomingFriendlyArtilleryDamage.clear();
        pathSuccessProbabilities.clear();
        incomingFriendlyArtilleryDamage.clear();
    }
}
