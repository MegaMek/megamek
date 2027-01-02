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
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import jakarta.annotation.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PortraitRandomizerTest {
    private static final int ROLLS = 300;

    @TempDir
    Path directory;

    private PortraitRandomizer randomizer;

    @BeforeEach
    void loadParts() throws IOException {
        SamplePortraitParts.writeTo(directory);
        PortraitPartCatalog catalog = new PortraitPartCatalog(directory.toFile());
        assertTrue(catalog.isComplete());
        randomizer = new PortraitRandomizer(catalog, new Random(42));
    }

    @Test
    void womenGetWomensPartsAndNoFacialHair() {
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe recipe = randomizer.roll(new PortraitSubject(true, null, null, null));
            assertTrue(recipe.head().startsWith("f-"), recipe.toCode());
            assertNotEquals("crew", recipe.hairstyle());
            assertEquals(PortraitBeard.NONE, recipe.beard());
            assertEquals(PortraitMoustache.NONE, recipe.moustache());
        }
    }

    @Test
    void menGetMensPartsAndSometimesFacialHair() {
        Set<PortraitBeard> beards = EnumSet.noneOf(PortraitBeard.class);
        Set<PortraitMoustache> moustaches = EnumSet.noneOf(PortraitMoustache.class);
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe recipe = randomizer.roll(new PortraitSubject(false, null, null, null));
            assertTrue(recipe.head().startsWith("m-"), recipe.toCode());
            assertEquals("crew", recipe.hairstyle());
            beards.add(recipe.beard());
            moustaches.add(recipe.moustache());
        }
        assertEquals(EnumSet.allOf(PortraitBeard.class), beards);
        assertEquals(EnumSet.allOf(PortraitMoustache.class), moustaches);
    }

    @Test
    void uniformAndBackgroundSuitTheRole() {
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe recipe = randomizer.roll(
                  new PortraitSubject(true, null, PortraitRole.VEHICLE_CREW, null));
            assertEquals("tanker", recipe.uniform());
            assertEquals("road", recipe.background());
        }
    }

    @Test
    void partsWithoutMarksGiveClearSkin() {
        for (int i = 0; i < ROLLS; i++) {
            assertEquals(PortraitMarks.NONE, randomizer.roll(new PortraitSubject(true, null, null, null)).marks());
        }
    }

    @Test
    void aFewPeopleHaveScarsAndTattoosAndHiddenOnesAreNotRolled() throws IOException {
        PortraitRandomizer markRandomizer = createRandomizerWithMarks();
        int rolls = 20000;
        int scars = 0;
        int tattoos = 0;
        for (int i = 0; i < rolls; i++) {
            PortraitRecipe person = markRandomizer.roll(new PortraitSubject(i % 2 == 0, 30, null, null));
            scars += (person.marks().scar() == PortraitScar.NONE) ? 0 : 1;
            tattoos += (person.marks().tattoo() == PortraitTattoo.NONE) ? 0 : 1;
            // the tanker's head is turned far enough to hide the left cheek
            if (person.uniform().equals("tanker")) {
                assertNotEquals(PortraitScar.CHEEK_LEFT, person.marks().scar());
                assertNotEquals(PortraitTattoo.BARS_LEFT, person.marks().tattoo());
            }
        }
        assertEquals(0.04, scars / (double) rolls, 0.006);
        assertEquals(0.03, tattoos / (double) rolls, 0.006);
    }

    @Test
    void lockedMarksStayAndFrecklesBelongToTheFace() throws IOException {
        PortraitRandomizer markRandomizer = createRandomizerWithMarks();
        PortraitSubject subject = new PortraitSubject(true, 30, null, null);
        PortraitMarks marks = new PortraitMarks(PortraitScar.NOSE, PortraitTattoo.BARS_RIGHT, PortraitInk.RED,
              PortraitFreckles.FEW);
        PortraitRecipe current = markRandomizer.roll(subject).withMarks(marks);
        Set<PortraitSection> all = EnumSet.of(PortraitSection.FACE, PortraitSection.SCAR, PortraitSection.TATTOO);
        int keptScars = 0;
        int keptFreckles = 0;
        for (int i = 0; i < ROLLS; i++) {
            assertEquals(marks, markRandomizer.reroll(subject, current, all).marks());
            PortraitMarks tattooKept = markRandomizer.reroll(subject, current, EnumSet.of(PortraitSection.TATTOO))
                  .marks();
            assertEquals(PortraitTattoo.BARS_RIGHT, tattooKept.tattoo());
            assertEquals(PortraitInk.RED, tattooKept.ink());
            keptScars += (tattooKept.scar() == PortraitScar.NOSE) ? 1 : 0;
            keptFreckles += (tattooKept.freckles() == PortraitFreckles.FEW) ? 1 : 0;
        }
        assertTrue(keptScars < (ROLLS / 4), "scars: " + keptScars);
        assertTrue(keptFreckles < (ROLLS / 2), "freckles: " + keptFreckles);
    }

    private PortraitRandomizer createRandomizerWithMarks() throws IOException {
        SamplePortraitParts.addMarksTo(directory);
        return new PortraitRandomizer(new PortraitPartCatalog(directory.toFile()), new Random(42));
    }

    @Test
    void roleWithoutItsOwnUniformStillGetsOne() {
        PortraitRecipe recipe = randomizer.roll(new PortraitSubject(true, null, PortraitRole.DOCTOR, null));
        assertTrue(Set.of("pilot", "tanker").contains(recipe.uniform()));
    }

    @Test
    void youngPeopleNeverGetAnOldFace() {
        for (int i = 0; i < ROLLS; i++) {
            assertEquals("f-one", randomizer.roll(new PortraitSubject(true, 25, null, null)).head());
        }
    }

    @Test
    void manyOldHeadsDoNotMakeOldFacesCommon() throws IOException {
        StringBuilder heads = new StringBuilder("name,sex,age,skin,asian,european,african,shape\n")
              .append("f-one,female,young,light,0,1,0,oval\n")
              .append("f-two,female,middle,light,0,1,0,oval\n");
        for (int i = 0; i < 20; i++) {
            heads.append("f-old-").append(i).append(",female,old,light,0,1,0,oval\n");
        }
        Files.writeString(directory.resolve("heads.csv"), heads.toString());
        PortraitRandomizer ageRandomizer = new PortraitRandomizer(new PortraitPartCatalog(directory.toFile()),
              new Random(42));

        // about 4 in 100 without an age, 10 in 100 in middle age, 90 in 100 for the old
        int anyAge = countOldFaces(ageRandomizer, null);
        int middleAge = countOldFaces(ageRandomizer, 50);
        int oldAge = countOldFaces(ageRandomizer, 70);
        assertTrue((anyAge > 0) && (anyAge < (ROLLS * 0.12)), "any age: " + anyAge);
        assertTrue((middleAge > 0) && (middleAge < (ROLLS * 0.2)), "middle age: " + middleAge);
        assertTrue(oldAge > (ROLLS * 0.8), "old: " + oldAge);
    }

    private static int countOldFaces(PortraitRandomizer ageRandomizer, @Nullable Integer age) {
        int oldFaces = 0;
        for (int i = 0; i < ROLLS; i++) {
            if (ageRandomizer.roll(new PortraitSubject(true, age, null, null)).head().startsWith("f-old-")) {
                oldFaces++;
            }
        }
        return oldFaces;
    }

    @Test
    void knownAgeIsShownAndAnUnknownOneIsRolled() {
        PortraitRecipe known = randomizer.roll(new PortraitSubject(true, 47, null, null));
        assertEquals(47, known.age());
        Set<Integer> rolledAges = new HashSet<>();
        for (int i = 0; i < ROLLS; i++) {
            Integer age = randomizer.roll(new PortraitSubject(true, null, null, null)).age();
            assertNotNull(age);
            assertTrue((age >= 20) && (age <= 50), "age: " + age);
            rolledAges.add(age);
        }
        assertTrue(rolledAges.contains(20) && rolledAges.contains(50), "ages: " + rolledAges);
    }

    @Test
    void lockedFaceKeepsItsAgeUnlessTheRealOneIsKnown() {
        PortraitRecipe current = randomizer.roll(new PortraitSubject(true, 47, null, null));
        Set<PortraitSection> face = EnumSet.of(PortraitSection.FACE);
        assertEquals(47, randomizer.reroll(new PortraitSubject(true, null, null, null), current, face).age());
        assertEquals(52, randomizer.reroll(new PortraitSubject(true, 52, null, null), current, face).age());
        PortraitRecipe withoutAge = randomizer.reroll(new PortraitSubject(true, null, null, null),
              current.withAge(null), face);
        assertNull(withoutAge.age());
    }

    /** The older version of a head is the same person later on, so it is never rolled as somebody else. */
    @Test
    void olderVersionsAreNotSeparatePeople() throws IOException {
        Files.writeString(directory.resolve("heads.csv"), """
              name,sex,age,skin,asian,european,african
              f-one,female,young,light,0,1,0
              f-one-old,female,old,light,0,1,0
              f-old-1,female,old,light,0,1,0
              """);
        PortraitPartCatalog catalog = new PortraitPartCatalog(directory.toFile());
        PortraitRandomizer agingRandomizer = new PortraitRandomizer(catalog, new Random(42));
        Set<String> oldPeople = new HashSet<>();
        for (int i = 0; i < ROLLS; i++) {
            assertEquals("f-one", agingRandomizer.roll(new PortraitSubject(true, 50, null, null)).head());
            oldPeople.add(agingRandomizer.roll(new PortraitSubject(true, 70, null, null)).head());
        }
        assertEquals(Set.of("f-one", "f-old-1"), oldPeople);
    }

    @Test
    void headSuitsTheAncestryOfTheName() {
        PortraitAncestry african = new PortraitAncestry(0, 0, 1);
        int matches = 0;
        for (int i = 0; i < ROLLS; i++) {
            if (randomizer.roll(new PortraitSubject(true, 50, null, african)).head().equals("f-two")) {
                matches++;
            }
        }
        assertTrue(matches > (ROLLS * 0.8), matches + " of " + ROLLS);
    }

    @Test
    void hairstyleSuitsTheFaceShapeButOthersStayPossible() throws IOException {
        Files.writeString(directory.resolve("heads.csv"), """
              name,sex,age,skin,asian,european,african,shape
              f-one,female,young,light,0,1,0,oblong
              f-two,female,old,dark,0,0,1,round
              """);
        Files.writeString(directory.resolve("hairstyles.csv"), """
              name,sex,label,asian,european,african,oval,round,square,diamond,oblong,heart
              bob,female,Bob,1,1,1,1,0.25,1,1,4,1
              bun,female,Bun,1,1,1,1,1,1,1,1,1
              """);
        PortraitPartCatalog catalog = new PortraitPartCatalog(directory.toFile());
        PortraitRandomizer shapeRandomizer = new PortraitRandomizer(catalog, new Random(42));

        // 4 to 1 for the long face, 1 to 4 for the round one
        int bobsOnLongFace = countBobs(shapeRandomizer, 25);
        int bobsOnRoundFace = countBobs(shapeRandomizer, 70);
        assertTrue((bobsOnLongFace > (ROLLS * 0.7)) && (bobsOnLongFace < ROLLS), "long face: " + bobsOnLongFace);
        assertTrue((bobsOnRoundFace > 0) && (bobsOnRoundFace < (ROLLS * 0.3)), "round face: " + bobsOnRoundFace);
    }

    @Test
    void facialHairSuitsTheFaceShapeEvenWhenTheFaceIsLocked() throws IOException {
        Files.writeString(directory.resolve("heads.csv"), """
              name,sex,age,skin,asian,european,african,shape
              m-one,male,young,light,0,1,0,round
              m-two,male,old,tan,1,0,0,oblong
              """);
        Files.writeString(directory.resolve("facial_hair.csv"), """
              name,oval,round,square,diamond,oblong,heart
              goatee,1,1,1,1,0,1
              walrus,1,1,1,1,0,1
              """);
        PortraitPartCatalog catalog = new PortraitPartCatalog(directory.toFile());
        PortraitRandomizer shapeRandomizer = new PortraitRandomizer(catalog, new Random(42));
        PortraitSubject subject = new PortraitSubject(false, null, null, null);

        Set<PortraitBeard> beardsOnRoundFace = EnumSet.noneOf(PortraitBeard.class);
        PortraitRecipe longFace = null;
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe recipe = shapeRandomizer.roll(subject);
            if (recipe.head().equals("m-one")) {
                beardsOnRoundFace.add(recipe.beard());
            } else {
                longFace = recipe;
                assertNotEquals(PortraitBeard.GOATEE, recipe.beard());
                assertNotEquals(PortraitMoustache.WALRUS, recipe.moustache());
            }
        }
        assertEquals(EnumSet.allOf(PortraitBeard.class), beardsOnRoundFace);

        assertNotNull(longFace);
        Set<PortraitBeard> beardsOnLongFace = EnumSet.noneOf(PortraitBeard.class);
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe rolled = shapeRandomizer.reroll(subject, longFace, EnumSet.of(PortraitSection.FACE));
            assertEquals("m-two", rolled.head());
            beardsOnLongFace.add(rolled.beard());
            assertNotEquals(PortraitMoustache.WALRUS, rolled.moustache());
        }
        assertEquals(EnumSet.complementOf(EnumSet.of(PortraitBeard.GOATEE)), beardsOnLongFace);
    }

    @Test
    void someWearGlassesAndOlderPeopleMoreOften() {
        int young = countGlasses(randomizer, 25);
        int old = countGlasses(randomizer, 70);
        assertTrue(young > 0, "young: " + young);
        assertTrue((old > young) && (old < (ROLLS / 2)), "old: " + old);
    }

    @Test
    void glassesSuitTheFaceShape() throws IOException {
        Files.writeString(directory.resolve("glasses.csv"), """
              name,odds,oval,round,square,diamond,oblong,heart
              round,1,0,1,1,1,1,1
              visor,1,1,1,1,1,1,1
              """);
        PortraitRandomizer shapeRandomizer = new PortraitRandomizer(new PortraitPartCatalog(directory.toFile()),
              new Random(42));
        // the sample heads are oval, and round glasses never go with those here
        Set<PortraitGlasses> worn = EnumSet.noneOf(PortraitGlasses.class);
        for (int i = 0; i < ROLLS; i++) {
            worn.add(shapeRandomizer.roll(new PortraitSubject(true, null, null, null)).glasses());
        }
        assertEquals(EnumSet.of(PortraitGlasses.NONE, PortraitGlasses.VISOR), worn);
    }

    @Test
    void nobodyWearsGlassesThatAreNotInstalled() throws IOException {
        Files.delete(directory.resolve("glasses.csv"));
        PortraitPartCatalog catalog = new PortraitPartCatalog(directory.toFile());
        assertTrue(catalog.isComplete());
        assertEquals(0, countGlasses(new PortraitRandomizer(catalog, new Random(42)), 70));
    }

    private static int countGlasses(PortraitRandomizer glassesRandomizer, Integer age) {
        int wearers = 0;
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe recipe = glassesRandomizer.roll(new PortraitSubject(true, age, null, null));
            if (recipe.glasses() != PortraitGlasses.NONE) {
                wearers++;
            }
        }
        return wearers;
    }

    private static int countBobs(PortraitRandomizer shapeRandomizer, Integer age) {
        int bobs = 0;
        for (int i = 0; i < ROLLS; i++) {
            if (shapeRandomizer.roll(new PortraitSubject(true, age, null, null)).hairstyle().equals("bob")) {
                bobs++;
            }
        }
        return bobs;
    }

    @Test
    void tablesWithoutFaceShapesStillLoad() {
        PortraitPartCatalog catalog = new PortraitPartCatalog(directory.toFile());
        assertTrue(catalog.isComplete());
        assertEquals(PortraitFaceShape.OVAL, catalog.heads().getFirst().shape());
        for (PortraitFaceShape shape : PortraitFaceShape.values()) {
            assertEquals(1.0, catalog.hairstyles().getFirst().fitFor(shape));
            assertEquals(1.0, catalog.facialHairFit(PortraitBeard.FULL, shape));
        }
    }

    @Test
    void newJobChangesClothesButNotThePerson() {
        PortraitRecipe pilot = randomizer.roll(new PortraitSubject(false, null, PortraitRole.MEKWARRIOR, null));
        PortraitRecipe tanker = randomizer.changeOutfit(pilot, PortraitRole.VEHICLE_CREW);
        assertEquals("tanker", tanker.uniform());
        assertEquals("road", tanker.background());
        assertEquals(pilot, tanker.withOutfit(pilot.uniform(), pilot.background()));
    }

    @Test
    void lockedSectionsAreKept() {
        PortraitRecipe current = new PortraitRecipe("m-two", "crew", PortraitHairColor.RED, PortraitEyeColor.GREEN,
              PortraitBeard.FULL, PortraitMoustache.PENCIL, true, "tanker", "road", PortraitGlasses.ROUND, null,
              PortraitMarks.NONE, PortraitHat.BLACK_BERET);
        PortraitSubject subject = new PortraitSubject(false, null, null, null);
        assertEquals(current, randomizer.reroll(subject, current, EnumSet.allOf(PortraitSection.class)));

        Set<String> heads = new HashSet<>();
        Set<String> uniforms = new HashSet<>();
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe rolled = randomizer.reroll(subject, current,
                  EnumSet.of(PortraitSection.FACIAL_HAIR, PortraitSection.GLASSES, PortraitSection.BACKGROUND));
            assertEquals(PortraitGlasses.ROUND, rolled.glasses());
            assertEquals(PortraitHat.NONE, rolled.hat(), "hats are only chosen by hand");
            assertEquals(PortraitBeard.FULL, rolled.beard());
            assertEquals(PortraitMoustache.PENCIL, rolled.moustache());
            assertEquals("road", rolled.background());
            heads.add(rolled.head());
            uniforms.add(rolled.uniform());
        }
        assertEquals(2, heads.size());
        assertEquals(2, uniforms.size());
    }

    @Test
    void onlyPeopleWithImplantsShowThemAndALensNeedsNoGlasses() throws IOException {
        PortraitRandomizer markRandomizer = createRandomizerWithMarks();
        PortraitSubject augmented = new PortraitSubject(true, 60, null, null,
              EnumSet.of(PortraitImplantKind.SOCKETS, PortraitImplantKind.MASK));
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe ordinary = markRandomizer.roll(new PortraitSubject(true, 60, null, null));
            assertTrue(ordinary.marks().implants().isEmpty());

            PortraitRecipe person = markRandomizer.roll(augmented);
            PortraitImplants implants = person.marks().implants();
            assertTrue(implants.hasKind(PortraitImplantKind.SOCKETS));
            assertTrue(implants.hasKind(PortraitImplantKind.MASK));
            // the mask would hide them
            assertEquals(implants.has(PortraitImplant.MASK_LEFT), implants.has(PortraitImplant.SOCKETS_RIGHT));
            assertEquals(PortraitGlasses.NONE, person.glasses());
            if (person.uniform().equals("tanker")) {
                assertTrue(implants.has(PortraitImplant.MASK_RIGHT));
            }
        }
    }

    @Test
    void lockedImplantsStayAndOthersGoByWhatThePersonHas() throws IOException {
        PortraitRandomizer markRandomizer = createRandomizerWithMarks();
        PortraitSubject ordinary = new PortraitSubject(true, 30, null, null);
        PortraitImplants chosen = PortraitImplants.NONE.with(PortraitImplant.PALE_EYES);
        PortraitRecipe current = markRandomizer.roll(ordinary).withMarks(PortraitMarks.NONE.withImplants(chosen));
        assertEquals(chosen, markRandomizer.reroll(ordinary, current, EnumSet.of(PortraitSection.IMPLANT)).marks()
              .implants());
        assertTrue(markRandomizer.reroll(ordinary, current, EnumSet.of(PortraitSection.FACE)).marks().implants()
              .isEmpty());
    }

    @Test
    void armorKeepsClearOfTattoosAndLenses() throws IOException {
        PortraitRandomizer markRandomizer = createRandomizerWithMarks();
        PortraitRecipe facing = markRandomizer.roll(new PortraitSubject(true, 30, null, null))
              .withOutfit("pilot", "hangar");
        Set<PortraitImplantKind> armor = EnumSet.of(PortraitImplantKind.ARMOR);
        PortraitMarks lens = PortraitMarks.NONE.withImplants(PortraitImplants.NONE.with(PortraitImplant.EYE_RIGHT));
        for (int i = 0; i < 20; i++) {
            PortraitRecipe tattooed = facing.withMarks(PortraitMarks.NONE.withTattoo(PortraitTattoo.BARS_RIGHT,
                  PortraitInk.BLACK));
            assertTrue(markRandomizer.fitImplants(tattooed, armor).marks().implants().has(PortraitImplant.ARMOR_LEFT));
            assertTrue(markRandomizer.fitImplants(facing.withMarks(lens), armor).marks().implants()
                  .has(PortraitImplant.ARMOR_LEFT));
        }
    }

    @Test
    void imagingLinesAreGreenUnlessChosenByHand() throws IOException {
        PortraitRandomizer markRandomizer = createRandomizerWithMarks();
        Set<PortraitImplantKind> imaging = EnumSet.of(PortraitImplantKind.IMAGING);
        PortraitSubject subject = new PortraitSubject(true, 30, null, null, imaging);
        PortraitImplants green = PortraitImplants.NONE.with(PortraitImplant.IMAGING_GREEN);
        for (int i = 0; i < 100; i++) {
            assertEquals(green, markRandomizer.roll(subject).marks().implants());
        }
        // a color someone picked stays when more implants are fitted
        PortraitImplants red = PortraitImplants.NONE.with(PortraitImplant.IMAGING_RED);
        PortraitRecipe chosen = markRandomizer.roll(subject);
        chosen = chosen.withMarks(chosen.marks().withImplants(red));
        assertEquals(red, markRandomizer.fitImplants(chosen, imaging).marks().implants());
        assertEquals(PortraitImplants.NONE.with(PortraitImplant.IMAGING_RED),
              PortraitImplants.NONE.with(PortraitImplant.IMAGING_BLUE).with(PortraitImplant.IMAGING_RED));
    }
}
