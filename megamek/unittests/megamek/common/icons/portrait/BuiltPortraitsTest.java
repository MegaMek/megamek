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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.xml.parsers.DocumentBuilderFactory;

import megamek.common.Configuration;
import megamek.common.icons.Portrait;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;

class BuiltPortraitsTest {
    private static final PortraitRecipe RECIPE = new PortraitRecipe("m-one", "crew", PortraitHairColor.BLACK,
          PortraitEyeColor.BLUE, PortraitBeard.SHORT, PortraitMoustache.NATURAL, true, "tanker", "road",
          PortraitGlasses.NONE, null);

    @TempDir
    Path directory;

    @BeforeEach
    void useSampleParts() throws IOException {
        SamplePortraitParts.writeTo(directory);
        BuiltPortraits.useParts(directory.toFile());
    }

    @AfterEach
    void useInstalledParts() {
        BuiltPortraits.useParts(new File(Configuration.imagesDir(), "portraitParts"));
    }

    private static int[] pixelsOf(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @Test
    void portraitShowsThePictureBuiltFromItsCode() {
        Portrait portrait = BuiltPortraits.toPortrait(RECIPE);
        BufferedImage expected = BuiltPortraits.getImage(RECIPE);
        assertNotNull(expected);
        assertEquals(256, expected.getWidth());
        assertEquals(320, expected.getHeight());
        assertSame(expected, portrait.getBaseImage());
        assertFalse(portrait.isDefault());
    }

    @Test
    void newJobChangesTheClothesAndKeepsThePerson() {
        Portrait before = BuiltPortraits.toPortrait(RECIPE);
        Portrait after = BuiltPortraits.dressForRole(before, PortraitRole.MEKWARRIOR);
        assertEquals(RECIPE.withOutfit("pilot", "hangar"),
              BuiltPortraits.getRecipe(after.getCategory(), after.getFilename()));
    }

    @Test
    void clothesThatSuitTheNewJobAreKept() {
        Portrait before = BuiltPortraits.toPortrait(RECIPE);
        assertSame(before, BuiltPortraits.dressForRole(before, PortraitRole.VEHICLE_CREW));
    }

    @Test
    void pictureFromAFileIsNeverDressed() {
        Portrait picture = new Portrait("Male/MekWarrior/", "MW_M_1.png");
        assertFalse(BuiltPortraits.isBuilt(picture));
        assertSame(picture, BuiltPortraits.dressForRole(picture, PortraitRole.DOCTOR));
    }

    @Test
    void sameCodeAlwaysGivesTheSamePicture() {
        BufferedImage first = BuiltPortraits.buildImage(RECIPE);
        BufferedImage second = BuiltPortraits.buildImage(RECIPE);
        assertNotNull(first);
        assertNotNull(second);
        assertArrayEquals(pixelsOf(first), pixelsOf(second));
    }

    @Test
    void everyPartOfTheCodeShowsInThePicture() {
        assertPictureDiffers("head", withPerson("m-two", PortraitHairColor.BLACK, PortraitEyeColor.BLUE));
        assertPictureDiffers("hair color", withPerson("m-one", PortraitHairColor.BLONDE, PortraitEyeColor.BLUE));
        assertPictureDiffers("eye color", withPerson("m-one", PortraitHairColor.BLACK, PortraitEyeColor.BROWN));
        assertPictureDiffers("beard", withFacialHair(PortraitBeard.NONE, PortraitMoustache.NATURAL, true));
        assertPictureDiffers("moustache", withFacialHair(PortraitBeard.SHORT, PortraitMoustache.NONE, true));
        assertPictureDiffers("facial hair shade",
              withFacialHair(PortraitBeard.SHORT, PortraitMoustache.NATURAL, false));
        assertPictureDiffers("glasses", RECIPE.withGlasses(PortraitGlasses.ROUND));
        assertPictureDiffers("uniform", RECIPE.withOutfit("pilot", "road"));
        assertPictureDiffers("background", RECIPE.withOutfit("tanker", "hangar"));
    }

    @Test
    void backgroundIsSeenBesideThePerson() {
        BufferedImage image = BuiltPortraits.buildImage(RECIPE);
        assertNotNull(image);
        int seen = image.getRGB(5, 5);
        for (int shift : new int[] { 0, 8, 16 }) {
            int expected = (SamplePortraitParts.ROAD >> shift) & 0xFF;
            // the finish over the whole picture lifts dark colors a little
            assertEquals(expected, (seen >> shift) & 0xFF, 8);
        }
    }

    /** The sample hair covers everything above row 130, and the sample glasses reach from row 100 to row 150. */
    @Test
    void hairGoesOverTheArmsOfTheGlassesAndUnderTheFront() {
        BufferedImage without = BuiltPortraits.buildImage(RECIPE);
        BufferedImage with = BuiltPortraits.buildImage(RECIPE.withGlasses(PortraitGlasses.ROUND));
        assertNotNull(without);
        assertNotNull(with);
        int middle = 128 + 22;
        int besideTheFront = 100;
        assertNotEquals(without.getRGB(middle, 115), with.getRGB(middle, 115), "front over the hair");
        assertEquals(without.getRGB(besideTheFront, 115), with.getRGB(besideTheFront, 115), "arms under the hair");
        assertNotEquals(without.getRGB(besideTheFront, 142), with.getRGB(besideTheFront, 142), "arms over the face");
    }

    @Test
    void drawingTheSamePersonAgainGivesTheSamePicture() {
        BufferedImage first = BuiltPortraits.buildImage(RECIPE);
        BufferedImage second = BuiltPortraits.buildImage(RECIPE);
        assertNotNull(first);
        assertNotNull(second);
        assertArrayEquals(pixelsOf(first), pixelsOf(second));
    }

    private static PortraitRecipe withPerson(String head, PortraitHairColor hairColor, PortraitEyeColor eyeColor) {
        return RECIPE.withHead(head).withColors(hairColor, eyeColor);
    }

    private static PortraitRecipe withFacialHair(PortraitBeard beard, PortraitMoustache moustache,
          boolean isLighter) {
        return RECIPE.withFacialHair(beard, moustache, isLighter);
    }

    private static void assertPictureDiffers(String part, PortraitRecipe changed) {
        BufferedImage original = BuiltPortraits.buildImage(RECIPE);
        BufferedImage other = BuiltPortraits.buildImage(changed);
        assertNotNull(original);
        assertNotNull(other);
        assertFalse(Arrays.equals(pixelsOf(original), pixelsOf(other)), part);
    }

    @Test
    void preparedPicturesAreReadyWhenTheCallerIsTold() throws InterruptedException {
        Portrait portrait = BuiltPortraits.toPortrait(RECIPE);
        Portrait picture = new Portrait("Male/MekWarrior/", "MW_M_1.png");
        CountDownLatch finished = new CountDownLatch(1);
        BuiltPortraits.prepare(List.of(picture, portrait), finished::countDown);
        assertTrue(finished.await(30, TimeUnit.SECONDS));
        assertFalse(BuiltPortraits.isInPreparation(portrait));
        assertFalse(BuiltPortraits.isInPreparation(picture));

        // nothing is left to do, so nobody is told to refresh again
        AtomicBoolean isToldAgain = new AtomicBoolean(false);
        BuiltPortraits.prepare(List.of(portrait), () -> isToldAgain.set(true));
        assertFalse(BuiltPortraits.isInPreparation(portrait));
        Thread.sleep(200);
        assertFalse(isToldAgain.get());
    }

    @Test
    void missingPartsAreReplacedInsteadOfLosingThePicture() {
        PortraitRecipe unknownParts = new PortraitRecipe("f-later", "later", PortraitHairColor.RED,
              PortraitEyeColor.GREEN, PortraitBeard.NONE, PortraitMoustache.NONE, false, "later", "later",
              PortraitGlasses.VISOR, 47);
        PortraitRecipe replaced = BuiltPortraits.getCatalog().withInstalledParts(unknownParts);
        assertEquals("f-one", replaced.head());
        assertEquals("bob", replaced.hairstyle());
        assertEquals("pilot", replaced.uniform());
        assertEquals("hangar", replaced.background());
        assertEquals(PortraitHairColor.RED, replaced.hairColor());
        assertEquals(PortraitGlasses.NONE, replaced.glasses());
        assertEquals(47, replaced.age());
        assertNotNull(BuiltPortraits.getImage(unknownParts));
    }

    @Test
    void agingChangesOnlyTheAge() {
        Portrait before = BuiltPortraits.toPortrait(RECIPE);
        Portrait after = BuiltPortraits.ageTo(before, 47);
        assertEquals(RECIPE.withAge(47), BuiltPortraits.getRecipe(after.getCategory(), after.getFilename()));
        assertSame(after, BuiltPortraits.ageTo(after, 47));

        Portrait picture = new Portrait("Male/MekWarrior/", "MW_M_1.png");
        assertSame(picture, BuiltPortraits.ageTo(picture, 47));
    }

    /** The older face here is much darker, so its share shows in the brightness of a cheek. */
    @Test
    void faceMovesTowardsItsOlderVersionYearByYear() throws IOException {
        SamplePortraitParts.addOlderManTo(directory, 0xFF402010);
        BuiltPortraits.useParts(directory.toFile());
        PortraitRecipe shaven = RECIPE.withFacialHair(PortraitBeard.NONE, PortraitMoustache.NONE, false);

        int asMade = cheekBrightness(shaven);
        assertEquals(asMade, cheekBrightness(shaven.withAge(20)));
        assertEquals(asMade, cheekBrightness(shaven.withAge(35)));
        int previous = asMade;
        for (int age = 40; age <= 70; age += 5) {
            int brightness = cheekBrightness(shaven.withAge(age));
            assertTrue(brightness < previous, "at " + age + ": " + brightness + ", before: " + previous);
            previous = brightness;
        }
        assertEquals(previous, cheekBrightness(shaven.withAge(95)));
    }

    private static int cheekBrightness(PortraitRecipe recipe) {
        BufferedImage image = BuiltPortraits.getImage(recipe);
        assertNotNull(image);
        int pixel = image.getRGB(100, 190);
        return ((pixel >> 16) & 0xFF) + ((pixel >> 8) & 0xFF) + (pixel & 0xFF);
    }

    @Test
    void hairTurnsGreyGraduallyAndNotForEveryoneAtOnce() {
        Set<Integer> firstGreyAges = new HashSet<>();
        for (PortraitHairColor hairColor : PortraitHairColor.values()) {
            for (PortraitEyeColor eyeColor : PortraitEyeColor.values()) {
                PortraitRecipe person = RECIPE.withColors(hairColor, eyeColor);
                assertEquals(0, PortraitAging.greyShare(person));
                assertEquals(0, PortraitAging.greyShare(person.withAge(35)));
                assertEquals(1, PortraitAging.greyShare(person.withAge(84)));
                int age = 35;
                while (PortraitAging.greyShare(person.withAge(age)) == 0) {
                    age++;
                }
                firstGreyAges.add(age);
                // a haircut, a shave and a new job do not change when someone goes grey
                PortraitRecipe changed = person.withAge(60).withHairstyle("other").withOutfit("pilot", "hangar")
                      .withFacialHair(PortraitBeard.NONE, PortraitMoustache.NONE, false);
                assertEquals(PortraitAging.greyShare(person.withAge(60)), PortraitAging.greyShare(changed));
            }
        }
        assertTrue(firstGreyAges.size() > 5, "ages: " + firstGreyAges);
    }

    @Test
    void withoutPartsNothingIsBuilt() {
        BuiltPortraits.useParts(directory.resolve("nothing-here").toFile());
        assertFalse(BuiltPortraits.isAvailable());
        assertNull(BuiltPortraits.getImage(RECIPE));
        assertNull(BuiltPortraits.createRandom(new PortraitSubject(true, null, null, null)));
    }

    @Test
    void picturesInOtherFoldersAreNotRecipes() {
        assertNotNull(BuiltPortraits.getRecipe(BuiltPortraits.CATEGORY, RECIPE.toCode()));
        assertNull(BuiltPortraits.getRecipe("Male/MekWarrior/", RECIPE.toCode()));
        assertNull(BuiltPortraits.getRecipe(BuiltPortraits.CATEGORY, "my-picture.png"));
        assertNull(BuiltPortraits.getRecipe(null, null));
    }

    @Test
    void portraitSurvivesBeingSavedAndLoaded() throws Exception {
        StringWriter text = new StringWriter();
        BuiltPortraits.toPortrait(RECIPE).writeToXML(new PrintWriter(text), 0);
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
              .parse(new ByteArrayInputStream(text.toString().getBytes(StandardCharsets.UTF_8)));
        Portrait loaded = Portrait.parseFromXML(document.getDocumentElement());
        assertEquals(RECIPE, BuiltPortraits.getRecipe(loaded.getCategory(), loaded.getFilename()));
    }
}
