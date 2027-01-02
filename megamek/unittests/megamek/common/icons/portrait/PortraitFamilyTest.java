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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Children who take after their parents. */
class PortraitFamilyTest {
    private static final int ROLLS = 400;
    private static final PortraitAncestry EUROPEAN = new PortraitAncestry(0, 1, 0);

    @TempDir
    Path directory;

    private PortraitPartCatalog catalog;
    private PortraitRandomizer randomizer;

    @BeforeEach
    void loadParts() throws IOException {
        SamplePortraitParts.writeTo(directory);
        SamplePortraitParts.addMarksTo(directory);
        Files.writeString(directory.resolve("heads.csv"), """
              name,sex,age,skin,asian,european,african
              mother,female,young,light,0,1,0
              daughter-like,female,young,light,0,1,0
              daughter-unlike,female,young,light,0,1,0
              daughter-dark,female,young,dark,0,0,1
              father,male,young,light,0,1,0
              father-dark,male,young,dark,0,0,1
              son-like,male,young,light,0,1,0
              son-unlike,male,young,light,0,1,0
              """);
        writeLikeness("mother", 1, "father", 1, "father-dark", 1, "daughter-like", 1, "daughter-unlike", -1,
              "daughter-dark", 1, "son-like", 1, "son-unlike", -1);
        load();
    }

    private void writeLikeness(Object... headsAndValues) throws IOException {
        StringBuilder table = new StringBuilder("name,thirteen features\n");
        for (int i = 0; i + 1 < headsAndValues.length; i += 2) {
            table.append(headsAndValues[i]);
            table.append(("," + headsAndValues[i + 1]).repeat(PortraitFamily.FEATURES)).append('\n');
        }
        Files.writeString(directory.resolve("likeness.csv"), table);
    }

    private void load() {
        catalog = new PortraitPartCatalog(directory.toFile());
        assertTrue(catalog.isComplete());
        randomizer = new PortraitRandomizer(catalog, new Random(42));
    }

    private static PortraitRecipe parent(String head, PortraitHairColor hair, PortraitEyeColor eyes) {
        return new PortraitRecipe(head, "bob", hair, eyes, PortraitBeard.NONE, PortraitMoustache.NONE, false, "pilot",
              "hangar", PortraitGlasses.NONE, 45, PortraitMarks.NONE, PortraitHat.NONE);
    }

    private static final PortraitRecipe MOTHER = parent("mother", PortraitHairColor.RED, PortraitEyeColor.GREEN);
    private static final PortraitRecipe FATHER = parent("father", PortraitHairColor.BLONDE, PortraitEyeColor.BLUE);

    private static PortraitSubject child(boolean isFemale, PortraitRecipe... parents) {
        return new PortraitSubject(isFemale, 16, null, null).withParents(List.of(parents));
    }

    private Map<String, Integer> countHeads(PortraitSubject subject) {
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < ROLLS; i++) {
            counts.merge(randomizer.roll(subject).head(), 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void childrenGetTheHeadThatLooksLikeTheirParentsButNeverTheSameOne() {
        Map<String, Integer> daughters = countHeads(child(true, MOTHER, FATHER));
        assertNull(daughters.get("mother"));
        assertTrue(daughters.get("daughter-like") > (ROLLS * 0.95), daughters::toString);

        Map<String, Integer> sons = countHeads(child(false, MOTHER, FATHER));
        assertNull(sons.get("father"));
        assertTrue(sons.get("son-like") > (ROLLS * 0.95), sons::toString);
    }

    @Test
    void aFaceSomeoneInTheFamilyAlreadyHasIsAvoided() {
        PortraitSubject wife = new PortraitSubject(true, 30, null, EUROPEAN);
        assertTrue(countHeads(wife).getOrDefault("mother", 0) > (ROLLS / 5));

        Map<String, Integer> counts = countHeads(wife.withHeadsInFamily(Set.of("mother")));
        assertTrue(counts.getOrDefault("mother", 0) < (ROLLS / 20));
    }

    @Test
    void aFamilyThatHasEveryFaceStillGetsOne() {
        PortraitSubject wife = new PortraitSubject(true, 30, null, null)
              .withHeadsInFamily(Set.of("mother", "daughter-like", "daughter-unlike", "daughter-dark"));
        assertEquals(Set.of("mother", "daughter-like", "daughter-unlike", "daughter-dark"), countHeads(wife).keySet());
    }

    @Test
    void oneKnownParentIsEnough() {
        Map<String, Integer> sons = countHeads(child(false, MOTHER));
        // the father is not known, so a son can have the head of a man who looks like his mother
        assertNull(sons.get("son-unlike"), sons::toString);
        assertTrue(sons.get("son-like") > (ROLLS * 0.3), sons::toString);
    }

    @Test
    void someoneWithoutParentsCanLookLikeAnyone() {
        Map<String, Integer> women = countHeads(child(true));
        assertTrue(women.get("mother") > 0);
        assertTrue(women.get("daughter-unlike") > (ROLLS * 0.1), women::toString);
        assertEquals(4, women.size());
    }

    @Test
    void skinAndAncestryComeFromTheParentsAndNotFromTheName() {
        PortraitRecipe father = parent("father-dark", PortraitHairColor.BLACK, PortraitEyeColor.BROWN);
        PortraitRecipe mother = parent("daughter-dark", PortraitHairColor.BLACK, PortraitEyeColor.BROWN);
        PortraitSubject son = new PortraitSubject(false, 16, null, EUROPEAN).withParents(List.of(father, mother));
        PortraitFamily family = PortraitFamily.of(son.parents(), catalog, new Random(1));
        assertNotNull(family);
        assertEquals(new PortraitAncestry(0, 0, 1), family.ancestry(EUROPEAN));

        PortraitFamily oneParent = PortraitFamily.of(List.of(father), catalog, new Random(1));
        assertNotNull(oneParent);
        assertEquals(new PortraitAncestry(0, 0.5, 0.5), oneParent.ancestry(EUROPEAN));
        assertEquals(new PortraitAncestry(0, 0, 1), oneParent.ancestry(null));
    }

    @Test
    void hairAndEyesUsuallyComeFromAParent() {
        int hairFromParents = 0;
        int eyesFromParents = 0;
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe child = randomizer.roll(child(i % 2 == 0, MOTHER, FATHER));
            if ((child.hairColor() == MOTHER.hairColor()) || (child.hairColor() == FATHER.hairColor())) {
                hairFromParents++;
            }
            if ((child.eyeColor() == MOTHER.eyeColor()) || (child.eyeColor() == FATHER.eyeColor())) {
                eyesFromParents++;
            }
        }
        assertTrue((hairFromParents > (ROLLS * 0.8)) && (hairFromParents < ROLLS));
        assertTrue((eyesFromParents > (ROLLS * 0.8)) && (eyesFromParents < ROLLS));
    }

    @Test
    void theDarkerColorShowsMoreOften() {
        PortraitRecipe dark = parent("father", PortraitHairColor.BLACK, PortraitEyeColor.BROWN);
        PortraitRecipe fair = parent("mother", PortraitHairColor.BLONDE, PortraitEyeColor.GREY);
        int black = 0;
        int blonde = 0;
        for (int i = 0; i < ROLLS; i++) {
            PortraitHairColor hair = randomizer.roll(child(true, dark, fair)).hairColor();
            black += (hair == PortraitHairColor.BLACK) ? 1 : 0;
            blonde += (hair == PortraitHairColor.BLONDE) ? 1 : 0;
        }
        assertTrue(black > (2 * blonde), black + " black and " + blonde + " blonde");
        assertTrue(blonde > (ROLLS * 0.1), blonde + " blonde");
    }

    @Test
    void nobodyIsBornWithTheGreyHairOfAParent() {
        PortraitRecipe grey = parent("mother", PortraitHairColor.GREY, PortraitEyeColor.GREEN);
        for (int i = 0; i < ROLLS; i++) {
            assertNotEquals(PortraitHairColor.GREY, randomizer.roll(child(true, grey, grey)).hairColor());
        }
    }

    @Test
    void frecklesRunInTheFamilyButScarsAndTattoosDoNot() {
        PortraitRecipe marked = MOTHER.withMarks(new PortraitMarks(PortraitScar.NOSE, PortraitTattoo.BARS_RIGHT,
              PortraitInk.BLACK, PortraitFreckles.FEW));
        int withFreckles = 0;
        int withScar = 0;
        int withFrecklesOtherwise = 0;
        for (int i = 0; i < ROLLS; i++) {
            PortraitMarks marks = randomizer.roll(child(true, marked, FATHER)).marks();
            withFreckles += (marks.freckles() == PortraitFreckles.NONE) ? 0 : 1;
            withScar += (marks.scar() == PortraitScar.NONE) ? 0 : 1;
            withFrecklesOtherwise += (randomizer.roll(child(true, MOTHER, FATHER)).marks().freckles()
                  == PortraitFreckles.NONE) ? 0 : 1;
        }
        assertTrue(withFreckles > (1.5 * withFrecklesOtherwise), withFreckles + " and " + withFrecklesOtherwise);
        assertTrue(withScar < (ROLLS * 0.1));
    }

    @Test
    void partsFromBeforeHeadsWereMeasuredStillWork() throws IOException {
        Files.delete(directory.resolve("likeness.csv"));
        load();
        Map<String, Integer> daughters = countHeads(child(true, MOTHER, FATHER));
        assertNull(daughters.get("mother"));
        assertTrue(daughters.get("daughter-like") > 0);
        assertTrue(daughters.get("daughter-unlike") > 0);
    }

    @Test
    void parentsWhoseHeadIsNotInstalledAreLeftOut() {
        PortraitRecipe unknown = parent("x-9-99", PortraitHairColor.RED, PortraitEyeColor.GREEN);
        assertNull(PortraitFamily.of(List.of(unknown), catalog, new Random(1)));
        assertNotNull(randomizer.roll(child(true, unknown)));
    }
}
