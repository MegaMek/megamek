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
package megamek.common.icons.portrait;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import megamek.client.generator.CrewPortraitGenerator;
import megamek.common.Configuration;
import megamek.common.Player;
import megamek.common.enums.Gender;
import megamek.common.icons.Portrait;
import megamek.common.preference.PreferenceManager;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.Entity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The client setting that gives crew members without a portrait a random one. */
class MissingCrewPortraitTest {
    private boolean settingBefore;

    @TempDir
    Path directory;

    @BeforeEach
    void useSampleParts() throws IOException {
        SamplePortraitParts.writeTo(directory);
        BuiltPortraits.useParts(directory.toFile());
        settingBefore = PreferenceManager.getClientPreferences().generatePortraits();
        PreferenceManager.getClientPreferences().setGeneratePortraits(true);
    }

    @AfterEach
    void restore() {
        PreferenceManager.getClientPreferences().setGeneratePortraits(settingBefore);
        BuiltPortraits.useParts(new File(Configuration.imagesDir(), "portraitParts"));
    }

    private static Entity unitWithCrew(CrewType crewType) {
        Entity unit = new BipedMek();
        unit.setOwner(new Player(0, "Test"));
        unit.setCrew(new Crew(crewType));
        return unit;
    }

    private static boolean showsFemale(Crew crew, int slot) {
        PortraitRecipe recipe = BuiltPortraits.getRecipe(crew.getPortrait(slot).getCategory(),
              crew.getPortrait(slot).getFilename());
        return BuiltPortraits.getCatalog().findHead(recipe.head()).isFemale();
    }

    @Test
    void everyoneWithoutAPortraitGetsOneOfTheirGender() {
        for (Gender gender : List.of(Gender.FEMALE, Gender.MALE, Gender.OTHER_FEMALE, Gender.OTHER_MALE)) {
            Entity unit = unitWithCrew(CrewType.DUAL);
            unit.getCrew().setGender(gender, 0);
            unit.getCrew().setGender(gender, 1);
            CrewPortraitGenerator.fillInMissing(List.of(unit));
            for (int slot = 0; slot < 2; slot++) {
                assertTrue(BuiltPortraits.isBuilt(unit.getCrew().getPortrait(slot)));
                assertEquals(gender.isFemale(), showsFemale(unit.getCrew(), slot), gender.name());
                assertEquals(gender, unit.getCrew().getGender(slot));
            }
        }
    }

    @Test
    void anUnknownGenderIsRolledAndKept() {
        Entity unit = unitWithCrew(CrewType.SINGLE);
        unit.getCrew().setGender(Gender.RANDOMIZE, 0);
        CrewPortraitGenerator.fillInMissing(List.of(unit));
        assertNotEquals(Gender.RANDOMIZE, unit.getCrew().getGender(0));
        assertEquals(unit.getCrew().getGender(0).isFemale(), showsFemale(unit.getCrew(), 0));
    }

    @Test
    void portraitsPeopleAlreadyHaveStay() {
        Entity unit = unitWithCrew(CrewType.SINGLE);
        Portrait picture = new Portrait("Female/MekWarrior/", "MW_F_1.png");
        unit.getCrew().setPortrait(picture, 0);
        CrewPortraitGenerator.fillInMissing(List.of(unit));
        unit.getCrew().setGender(Gender.MALE, 0);
        CrewPortraitGenerator.replaceMismatched(unit);
        assertSame(picture, unit.getCrew().getPortrait(0));
    }

    @Test
    void nothingHappensWhenSwitchedOff() {
        PreferenceManager.getClientPreferences().setGeneratePortraits(false);
        Entity unit = unitWithCrew(CrewType.SINGLE);
        unit.getCrew().setGender(Gender.RANDOMIZE, 0);
        CrewPortraitGenerator.fillInMissing(List.of(unit));
        assertTrue(unit.getCrew().getPortrait(0).hasDefaultFilename());
        assertEquals(Gender.RANDOMIZE, unit.getCrew().getGender(0));
    }

    @Test
    void unitsWithoutACrewAreSkipped() {
        Entity unit = unitWithCrew(CrewType.NONE);
        CrewPortraitGenerator.fillInMissing(List.of(unit));
        assertTrue(unit.getCrew().getPortrait(0).hasDefaultFilename());
    }

    @Test
    void aBuiltPortraitIsReplacedOnlyWhenTheGenderChanged() {
        Entity unit = unitWithCrew(CrewType.SINGLE);
        Crew crew = unit.getCrew();
        crew.setGender(Gender.FEMALE, 0);
        CrewPortraitGenerator.fillInMissing(List.of(unit));
        Portrait first = crew.getPortrait(0);
        CrewPortraitGenerator.replaceMismatched(unit);
        assertSame(first, crew.getPortrait(0));

        crew.setGender(Gender.MALE, 0);
        CrewPortraitGenerator.replaceMismatched(unit);
        assertEquals(false, showsFemale(crew, 0));
    }

    @Test
    void newPortraitsForAWholeCrewKeepTheRolledGender() {
        // works with the client setting off too, because the player asked for these portraits
        PreferenceManager.getClientPreferences().setGeneratePortraits(false);
        for (int attempt = 0; attempt < 20; attempt++) {
            Entity unit = unitWithCrew(CrewType.DUAL);
            Crew crew = unit.getCrew();
            crew.setGender(Gender.RANDOMIZE, 0);
            crew.setGender(Gender.OTHER_FEMALE, 1);
            assertEquals(2, CrewPortraitGenerator.replaceAll(unit));
            assertNotEquals(Gender.RANDOMIZE, crew.getGender(0));
            assertEquals(Gender.OTHER_FEMALE, crew.getGender(1));
            assertEquals(crew.getGender(0).isFemale(), showsFemale(crew, 0));
            assertTrue(showsFemale(crew, 1));
        }
    }

    @Test
    void withoutThePartsNothingIsRolled() {
        BuiltPortraits.useParts(directory.resolve("missing").toFile());
        Entity unit = unitWithCrew(CrewType.SINGLE);
        unit.getCrew().setGender(Gender.RANDOMIZE, 0);
        assertEquals(0, CrewPortraitGenerator.replaceAll(unit));
        assertEquals(Gender.RANDOMIZE, unit.getCrew().getGender(0));
        assertTrue(unit.getCrew().getPortrait(0).hasDefaultFilename());
    }

    @Test
    void aRandomNameOfTheOtherGenderBringsANewPortrait() {
        Entity unit = unitWithCrew(CrewType.SINGLE);
        Crew crew = unit.getCrew();
        crew.setGender(Gender.FEMALE, 0);
        CrewPortraitGenerator.fillInMissing(List.of(unit));
        Portrait first = crew.getPortrait(0);
        assertSame(first, CrewPortraitGenerator.matchGender(unit, first, "Anna", Gender.FEMALE));

        crew.setPortrait(CrewPortraitGenerator.matchGender(unit, first, "John", Gender.MALE), 0);
        assertFalse(showsFemale(crew, 0));

        PreferenceManager.getClientPreferences().setGeneratePortraits(false);
        Portrait second = crew.getPortrait(0);
        assertSame(second, CrewPortraitGenerator.matchGender(unit, second, "Anna", Gender.FEMALE));
    }
}
