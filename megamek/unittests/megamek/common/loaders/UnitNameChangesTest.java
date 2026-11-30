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
package megamek.common.loaders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

/**
 * A unit renamed more than once leaves a chain in the rename list. The current name must be found whatever order the
 * lines are in; before, a chain only worked when the line for the newer name came first in the file.
 */
class UnitNameChangesTest {

    private static final Predicate<String> KNOWN_UNITS = Set.of("SturmFeur Heavy Tank", "Atlas AS7-D")::contains;

    @Test
    void singleRenameResolves() {
        Map<String, String> renames = UnitNameChanges.parse(List.of("Atlas AS7-D (Old)|Atlas AS7-D"));

        assertEquals("Atlas AS7-D", UnitNameChanges.resolve(renames, "Atlas AS7-D (Old)", KNOWN_UNITS));
    }

    @Test
    void chainResolvesWhenTheNewerRenameComesLaterInTheFile() {
        Map<String, String> renames = UnitNameChanges.parse(List.of(
              "Sturmfeur Heavy Tank (Standard)|SturmFeur Heavy Tank (Standard)",
              "SturmFeur Heavy Tank (Standard)|SturmFeur Heavy Tank"));

        assertEquals("SturmFeur Heavy Tank",
              UnitNameChanges.resolve(renames, "Sturmfeur Heavy Tank (Standard)", KNOWN_UNITS));
    }

    @Test
    void chainResolvesWhenTheNewerRenameComesEarlierInTheFile() {
        Map<String, String> renames = UnitNameChanges.parse(List.of(
              "SturmFeur Heavy Tank (Standard)|SturmFeur Heavy Tank",
              "Sturmfeur Heavy Tank (Standard)|SturmFeur Heavy Tank (Standard)"));

        assertEquals("SturmFeur Heavy Tank",
              UnitNameChanges.resolve(renames, "Sturmfeur Heavy Tank (Standard)", KNOWN_UNITS));
    }

    @Test
    void chainOfThreeRenamesResolves() {
        Map<String, String> renames = UnitNameChanges.parse(List.of("A|B", "B|C", "C|Atlas AS7-D"));

        assertEquals("Atlas AS7-D", UnitNameChanges.resolve(renames, "A", KNOWN_UNITS));
    }

    @Test
    void chainStopsAtTheFirstNameAUnitHas() {
        Map<String, String> renames = UnitNameChanges.parse(List.of("Old|Atlas AS7-D", "Atlas AS7-D|SturmFeur Heavy Tank"));

        assertEquals("Atlas AS7-D", UnitNameChanges.resolve(renames, "Old", KNOWN_UNITS));
    }

    @Test
    void chainThatEndsAtAnUnknownNameDoesNotResolve() {
        Map<String, String> renames = UnitNameChanges.parse(List.of("A|B", "B|No Such Unit"));

        assertNull(UnitNameChanges.resolve(renames, "A", KNOWN_UNITS));
    }

    @Test
    void chainThatLoopsDoesNotResolve() {
        Map<String, String> renames = UnitNameChanges.parse(List.of("A|B", "B|A"));

        assertNull(UnitNameChanges.resolve(renames, "A", KNOWN_UNITS));
    }

    @Test
    void nameThatIsNotInTheListDoesNotResolve() {
        Map<String, String> renames = UnitNameChanges.parse(List.of("A|Atlas AS7-D"));

        assertNull(UnitNameChanges.resolve(renames, "Never Renamed", KNOWN_UNITS));
    }

    @Test
    void unitCacheFindsAUnitThroughAChainInEitherOrder() {
        MekSummary sturmFeur = new MekSummary();
        Map<String, MekSummary> nameMap = new HashMap<>();
        nameMap.put("SturmFeur Heavy Tank", sturmFeur);

        int unresolved = MekSummaryCache.addLookupNames(nameMap, List.of(
              "Sturmfeur Heavy Tank (Standard)|SturmFeur Heavy Tank (Standard)",
              "SturmFeur Heavy Tank (Standard)|SturmFeur Heavy Tank",
              "Gone Unit|No Such Unit"));

        assertSame(sturmFeur, nameMap.get("Sturmfeur Heavy Tank (Standard)"));
        assertSame(sturmFeur, nameMap.get("SturmFeur Heavy Tank (Standard)"));
        assertEquals(1, unresolved);
    }

    @Test
    void unitCacheLeavesANameThatStillHasAUnitAlone() {
        MekSummary oldUnit = new MekSummary();
        MekSummary newUnit = new MekSummary();
        Map<String, MekSummary> nameMap = new HashMap<>();
        nameMap.put("Reused Name", oldUnit);
        nameMap.put("New Name", newUnit);

        MekSummaryCache.addLookupNames(nameMap, List.of("Reused Name|New Name"));

        assertSame(oldUnit, nameMap.get("Reused Name"));
    }

    @Test
    void commentsAndLinesWithoutASeparatorAreSkipped() {
        Map<String, String> renames = UnitNameChanges.parse(List.of(
              "# Old Name|New Name",
              "not a rename line",
              "|No Old Name",
              "A|Atlas AS7-D"));

        assertEquals(Map.of("A", "Atlas AS7-D"), renames);
    }

    @Test
    void firstLineWinsWhenAnOldNameIsListedTwice() {
        Map<String, String> renames = UnitNameChanges.parse(List.of("A|Atlas AS7-D", "A|SturmFeur Heavy Tank"));

        assertEquals("Atlas AS7-D", renames.get("A"));
    }
}
