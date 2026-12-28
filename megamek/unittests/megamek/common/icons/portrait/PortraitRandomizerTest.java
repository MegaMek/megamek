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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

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
    void roleWithoutItsOwnUniformStillGetsOne() {
        PortraitRecipe recipe = randomizer.roll(new PortraitSubject(true, null, PortraitRole.DOCTOR, null));
        assertTrue(Set.of("pilot", "tanker").contains(recipe.uniform()));
    }

    @Test
    void youngPeopleNeverGetAnOldFace() {
        for (int i = 0; i < ROLLS; i++) {
            assertEquals("f-one", randomizer.roll(new PortraitSubject(true, PortraitAge.YOUNG, null, null)).head());
        }
    }

    @Test
    void headSuitsTheAncestryOfTheName() {
        PortraitAncestry african = new PortraitAncestry(0, 0, 1);
        int matches = 0;
        for (int i = 0; i < ROLLS; i++) {
            if (randomizer.roll(new PortraitSubject(true, null, null, african)).head().equals("f-two")) {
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
        int bobsOnLongFace = countBobs(shapeRandomizer, PortraitAge.YOUNG);
        int bobsOnRoundFace = countBobs(shapeRandomizer, PortraitAge.OLD);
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
        int young = countGlasses(randomizer, PortraitAge.YOUNG);
        int old = countGlasses(randomizer, PortraitAge.OLD);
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
        assertEquals(0, countGlasses(new PortraitRandomizer(catalog, new Random(42)), PortraitAge.OLD));
    }

    private static int countGlasses(PortraitRandomizer glassesRandomizer, PortraitAge age) {
        int wearers = 0;
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe recipe = glassesRandomizer.roll(new PortraitSubject(true, age, null, null));
            if (recipe.glasses() != PortraitGlasses.NONE) {
                wearers++;
            }
        }
        return wearers;
    }

    private static int countBobs(PortraitRandomizer shapeRandomizer, PortraitAge age) {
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
              PortraitBeard.FULL, PortraitMoustache.PENCIL, true, "tanker", "road", PortraitGlasses.ROUND);
        PortraitSubject subject = new PortraitSubject(false, null, null, null);
        assertEquals(current, randomizer.reroll(subject, current, EnumSet.allOf(PortraitSection.class)));

        Set<String> heads = new HashSet<>();
        Set<String> uniforms = new HashSet<>();
        for (int i = 0; i < ROLLS; i++) {
            PortraitRecipe rolled = randomizer.reroll(subject, current,
                  EnumSet.of(PortraitSection.FACIAL_HAIR, PortraitSection.GLASSES, PortraitSection.BACKGROUND));
            assertEquals(PortraitGlasses.ROUND, rolled.glasses());
            assertEquals(PortraitBeard.FULL, rolled.beard());
            assertEquals(PortraitMoustache.PENCIL, rolled.moustache());
            assertEquals("road", rolled.background());
            heads.add(rolled.head());
            uniforms.add(rolled.uniform());
        }
        assertEquals(2, heads.size());
        assertEquals(2, uniforms.size());
    }
}
