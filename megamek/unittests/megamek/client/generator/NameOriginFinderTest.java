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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import megamek.common.util.weightedMaps.WeightedIntMap;
import org.junit.jupiter.api.Test;

class NameOriginFinderTest {
    private static final int DUTCH = 1;
    private static final int KOREAN = 2;
    private static final int ENGLISH = 3;

    private static WeightedIntMap<String> names(Object... weightsAndNames) {
        WeightedIntMap<String> names = new WeightedIntMap<>();
        for (int i = 0; i + 1 < weightsAndNames.length; i += 2) {
            names.add((int) weightsAndNames[i], (String) weightsAndNames[i + 1]);
        }
        return names;
    }

    private static NameOriginFinder finder(Map<Integer, Double> factionShares) {
        Map<Integer, WeightedIntMap<String>> surnames = Map.of(DUTCH, names(5, "van der Berg", 5, "Berg"),
              KOREAN, names(30, "Kim", 70, "Lee"),
              ENGLISH, names(10, "Lee", 90, "Smith"));
        Map<Integer, WeightedIntMap<String>> givenNames = Map.of(KOREAN, names(10, "Minji"),
              ENGLISH, names(10, "Harry"));
        return new NameOriginFinder(surnames, List.of(givenNames), factionShares);
    }

    @Test
    void sharesFollowTheWeights() {
        Map<String, Double> shares = NameOriginFinder.sharesOf(names(30, "Kim", 70, "Lee"));
        assertEquals(0.3, shares.get("Kim"), 0.0001);
        assertEquals(0.7, shares.get("Lee"), 0.0001);
        assertTrue(NameOriginFinder.sharesOf(null).isEmpty());
    }

    @Test
    void surnameOfOnePeopleGivesThatPeople() {
        NameOriginFinder finder = finder(Map.of(DUTCH, 0.4, KOREAN, 0.3, ENGLISH, 0.3));
        assertEquals(KOREAN, finder.roll("Anna Kim"));
        assertEquals(ENGLISH, finder.roll("Anna smith"));
        assertEquals(DUTCH, finder.roll("Anna Maria van der Berg"));
    }

    @Test
    void peopleTheFactionDoesNotListAreStillFound() {
        assertEquals(KOREAN, finder(Map.of(ENGLISH, 1.0)).roll("Anna Kim"));
    }

    @Test
    void sharedSurnameLeansTowardTheFactionsPeople() {
        Map<Integer, Double> scores = finder(Map.of(KOREAN, 0.01, ENGLISH, 0.9)).findScores("Anna Lee");
        // 90% of the faction and 10% of their surnames, against 1% of the faction and 70% of their surnames
        assertEquals(0.09 / 0.007, scores.get(ENGLISH) / scores.get(KOREAN), 0.01);
    }

    @Test
    void givenNameTipsASharedSurname() {
        NameOriginFinder finder = finder(Map.of(KOREAN, 0.5, ENGLISH, 0.5));
        Map<Integer, Double> minji = finder.findScores("Minji Lee");
        assertTrue(minji.get(KOREAN) > (100 * minji.get(ENGLISH)));
        Map<Integer, Double> harry = finder.findScores("Harry Lee");
        assertTrue(harry.get(ENGLISH) > (100 * harry.get(KOREAN)));
    }

    @Test
    void givenNameFromElsewhereDoesNotRuleOutThePeople() {
        assertEquals(KOREAN, finder(Map.of(KOREAN, 0.5, ENGLISH, 0.5)).roll("Harry Kim"));
    }

    @Test
    void givenNameDecidesWhenThereIsNoKnownSurname() {
        assertEquals(KOREAN, finder(Map.of(ENGLISH, 1.0)).roll("Minji"));
    }

    @Test
    void unknownNameGivesNothing() {
        NameOriginFinder finder = finder(Map.of(ENGLISH, 1.0));
        assertNull(finder.roll("Natasha"));
        assertNull(finder.roll("Natasha Kerensky"));
        assertNull(finder.roll(""));
    }
}
