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
package megamek.client.generator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.annotation.Nullable;
import megamek.common.compute.Compute;
import megamek.common.util.weightedMaps.WeightedIntMap;

/**
 * Works backwards from a name to the people it is common with, using the same lists the random names come from.
 */
class NameOriginFinder {
    /** Weight of a people the faction's own table leaves out, so that a rare name is still recognized. */
    private static final double SHARE_OF_UNLISTED_PEOPLE = 0.001;

    /**
     * Added to how common the given name is with each people, about the share of a rare name. Without it, a given name
     * from elsewhere would rule a people out, and "Anna Kim" could not be Korean.
     */
    private static final double GIVEN_NAME_FROM_ELSEWHERE = 0.0001;

    private final Map<Integer, WeightedIntMap<String>> surnames;
    private final List<Map<Integer, WeightedIntMap<String>>> givenNames;
    private final Map<Integer, Double> factionShares;

    /**
     * @param surnames      the surnames, by ethnic code
     * @param givenNames    the lists of given names, each by ethnic code
     * @param factionShares how large a share of the faction each ethnic code is
     */
    NameOriginFinder(Map<Integer, WeightedIntMap<String>> surnames,
          List<Map<Integer, WeightedIntMap<String>>> givenNames, Map<Integer, Double> factionShares) {
        this.surnames = surnames;
        this.givenNames = givenNames;
        this.factionShares = factionShares;
    }

    /**
     * Turns a weighted table into shares that add up to 1.
     *
     * @param table the table
     *
     * @return the share of each entry
     */
    static <T> Map<T, Double> sharesOf(@Nullable WeightedIntMap<T> table) {
        Map<T, Double> shares = new HashMap<>();
        if ((table == null) || table.isEmpty()) {
            return shares;
        }
        // The keys are running totals, so the weight of an entry is the step from the one before it.
        double total = table.lastKey();
        int previousKey = 0;
        for (Map.Entry<Integer, T> entry : table.entrySet()) {
            shares.merge(entry.getValue(), (entry.getKey() - previousKey) / total, Double::sum);
            previousKey = entry.getKey();
        }
        return shares;
    }

    /**
     * Rolls an origin for a name.
     *
     * @param fullName a full name, given name first
     *
     * @return the ethnic code, or {@code null} if no part of the name is known
     */
    @Nullable Integer roll(String fullName) {
        Map<Integer, Double> scores = findScores(fullName);
        double total = 0;
        for (double score : scores.values()) {
            total += score;
        }
        double roll = Compute.randomFloat() * total;
        Integer lastCode = null;
        for (Map.Entry<Integer, Double> entry : scores.entrySet()) {
            lastCode = entry.getKey();
            roll -= entry.getValue();
            if (roll < 0) {
                return lastCode;
            }
        }
        return lastCode;
    }

    /**
     * Scores every people that could have the name. The surname decides who is possible, and a fitting given name tips
     * the scales, so "Priya Patel" is rarely taken for English although Patel is a common surname in England. Without a
     * known surname, the given name decides.
     *
     * @param fullName a full name, given name first
     *
     * @return for each ethnic code that fits, how strongly it fits
     */
    Map<Integer, Double> findScores(String fullName) {
        String name = fullName.trim();
        Map<Integer, Double> surnameShares = findSurnameShares(name);
        Map<Integer, Double> givenNameShares = new HashMap<>();
        for (Map<Integer, WeightedIntMap<String>> nameList : givenNames) {
            findShares(nameList, name.split(" ")[0]).forEach(
                  (code, share) -> givenNameShares.merge(code, share, Double::sum));
        }

        Map<Integer, Double> scores = surnameShares.isEmpty() ? givenNameShares : surnameShares;
        if (!surnameShares.isEmpty()) {
            scores.replaceAll((code, share) -> share
                  * (givenNameShares.getOrDefault(code, 0.0) + GIVEN_NAME_FROM_ELSEWHERE));
        }
        scores.replaceAll((code, share) -> share * Math.max(SHARE_OF_UNLISTED_PEOPLE,
              factionShares.getOrDefault(code, 0.0)));
        return scores;
    }

    /** The longest surname that matches counts: "Anna van der Berg" is "van der Berg" before it is "Berg". */
    private Map<Integer, Double> findSurnameShares(String fullName) {
        String remaining = fullName;
        int space = remaining.indexOf(' ');
        while (space >= 0) {
            remaining = remaining.substring(space + 1).trim();
            Map<Integer, Double> shares = findShares(surnames, remaining);
            if (!shares.isEmpty()) {
                return shares;
            }
            space = remaining.indexOf(' ');
        }
        return new HashMap<>();
    }

    private static Map<Integer, Double> findShares(Map<Integer, WeightedIntMap<String>> nameList, String name) {
        Map<Integer, Double> shares = new HashMap<>();
        for (Map.Entry<Integer, WeightedIntMap<String>> people : nameList.entrySet()) {
            double share = findShare(people.getValue(), name);
            if (share > 0) {
                shares.put(people.getKey(), share);
            }
        }
        return shares;
    }

    private static double findShare(WeightedIntMap<String> names, String wantedName) {
        int previousKey = 0;
        for (Map.Entry<Integer, String> entry : names.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(wantedName)) {
                return (entry.getKey() - previousKey) / (double) names.lastKey();
            }
            previousKey = entry.getKey();
        }
        return 0;
    }
}
