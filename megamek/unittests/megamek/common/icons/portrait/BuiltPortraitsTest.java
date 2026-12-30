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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.xml.parsers.DocumentBuilderFactory;

import megamek.common.Configuration;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.PortraitPartCatalog.Head;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;

class BuiltPortraitsTest {
    private static final PortraitRecipe RECIPE = new PortraitRecipe("m-one", "crew", PortraitHairColor.BLACK,
          PortraitEyeColor.BLUE, PortraitBeard.SHORT, PortraitMoustache.NATURAL, true, "tanker", "road",
          PortraitGlasses.NONE, null, PortraitMarks.NONE, PortraitHat.NONE);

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
    void aNeurohelmetComesOffWhenTheNewJobHasNone() {
        Portrait wearsHelmet = BuiltPortraits.toPortrait(RECIPE.withHat(PortraitHat.NEUROHELMET_REGULAR));
        Portrait asCrew = BuiltPortraits.dressForRole(wearsHelmet, PortraitRole.VEHICLE_CREW);
        assertEquals(RECIPE, BuiltPortraits.getRecipe(asCrew.getCategory(), asCrew.getFilename()));

        Portrait asPilot = BuiltPortraits.dressForRole(wearsHelmet, PortraitRole.MEKWARRIOR);
        assertEquals(RECIPE.withOutfit("pilot", "hangar").withHat(PortraitHat.NEUROHELMET_REGULAR),
              BuiltPortraits.getRecipe(asPilot.getCategory(), asPilot.getFilename()));

        Portrait wearsBeret = BuiltPortraits.toPortrait(RECIPE.withHat(PortraitHat.BLACK_BERET));
        assertSame(wearsBeret, BuiltPortraits.dressForRole(wearsBeret, PortraitRole.VEHICLE_CREW));
    }

    @Test
    void neurohelmetsAreForThePeopleWhoPilotWithThem() {
        assertTrue(PortraitHat.NEUROHELMET_CLAN.suits(PortraitRole.MEKWARRIOR));
        assertFalse(PortraitHat.NEUROHELMET_CLAN.suits(PortraitRole.AEROSPACE_PILOT));
        assertTrue(PortraitHat.NEUROHELMET_AEROSPACE.suits(PortraitRole.AEROSPACE_PILOT));
        assertFalse(PortraitHat.NEUROHELMET_AEROSPACE.suits(PortraitRole.MEKWARRIOR));
        assertTrue(PortraitHat.NEUROHELMET_AEROSPACE.suits(null), "the job is not known");
        for (PortraitHat hat : PortraitHat.values()) {
            assertTrue(hat.suits(PortraitRole.LAM_PILOT), hat::name);
            assertEquals(!hat.name().startsWith("NEUROHELMET"), hat.suits(PortraitRole.DOCTOR), hat::name);
        }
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
        assertPictureDiffers("hat", RECIPE.withHat(PortraitHat.BLACK_BERET));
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

    /** The sample beret reaches from row 50 to row 80, and its mask lets hair show below row 110 only. */
    @Test
    void noHairShowsAboveTheEdgeOfAHat() {
        PortraitRecipe darkHaired = RECIPE.withOutfit("pilot", "hangar");
        BufferedImage bare = BuiltPortraits.buildImage(darkHaired);
        BufferedImage withHat = BuiltPortraits.buildImage(darkHaired.withHat(PortraitHat.BLACK_BERET));
        BufferedImage inOtherColor = BuiltPortraits.buildImage(
              darkHaired.withColors(PortraitHairColor.BLONDE, PortraitEyeColor.BLUE)
                    .withHat(PortraitHat.BLACK_BERET));
        assertNotNull(bare);
        assertNotNull(withHat);
        assertNotNull(inOtherColor);
        assertNotEquals(bare.getRGB(128, 65), withHat.getRGB(128, 65), "the hat is drawn");
        assertEquals(withHat.getRGB(128, 65), inOtherColor.getRGB(128, 65), "no hair above the hat");
        assertNotEquals(bare.getRGB(128, 95), withHat.getRGB(128, 95), "the forehead is bare");
        assertEquals(withHat.getRGB(128, 95), inOtherColor.getRGB(128, 95), "no hair on the forehead");
        assertNotEquals(withHat.getRGB(128, 120), inOtherColor.getRGB(128, 120), "hair below the hat still shows");
    }

    /** The hair mask of the sample helmets lets hair show below row 110, as it does for a hat. */
    @Test
    void noHairShowsInsideANeurohelmet() {
        PortraitRecipe darkHaired = RECIPE.withOutfit("pilot", "hangar").withHat(PortraitHat.NEUROHELMET_CLAN);
        BufferedImage withHelmet = BuiltPortraits.buildImage(darkHaired);
        BufferedImage inOtherColor = BuiltPortraits.buildImage(
              darkHaired.withColors(PortraitHairColor.BLONDE, PortraitEyeColor.BLUE));
        assertNotNull(withHelmet);
        assertNotNull(inOtherColor);
        assertEquals(withHelmet.getRGB(128, 120), inOtherColor.getRGB(128, 120), "no hair on the forehead");
    }

    /** All sample helmets are the same picture, with a collar from row 270 down. The uniform starts at row 240. */
    @Test
    void onlyAHelmetThatRestsOnTheShouldersIsWornOverTheUniform() {
        PortraitRecipe pilot = RECIPE.withOutfit("pilot", "hangar");
        BufferedImage bare = BuiltPortraits.buildImage(pilot);
        BufferedImage onShoulders = BuiltPortraits.buildImage(pilot.withHat(PortraitHat.NEUROHELMET_REGULAR));
        BufferedImage aboveCollar = BuiltPortraits.buildImage(pilot.withHat(PortraitHat.NEUROHELMET_CLAN));
        assertNotNull(bare);
        assertNotNull(onShoulders);
        assertNotNull(aboveCollar);
        assertEquals(onShoulders.getRGB(128, 65), aboveCollar.getRGB(128, 65), "the same helmet");
        assertEquals(bare.getRGB(128, 290), aboveCollar.getRGB(128, 290), "under the uniform");
        assertNotEquals(bare.getRGB(128, 290), onShoulders.getRGB(128, 290), "over the uniform");
        assertEquals(bare.getRGB(128, 255), aboveCollar.getRGB(128, 255), "the uniform above the collar");
        assertNotEquals(bare.getRGB(128, 255), onShoulders.getRGB(128, 255), "no uniform inside the collar");
    }

    /** The second man has no hat pictures, as when a face is newer than the installed hats. */
    @Test
    void aHatThatDoesNotFitAFaceIsLeftOut() {
        PortraitRecipe other = RECIPE.withHead("m-two");
        BufferedImage bare = BuiltPortraits.buildImage(other);
        BufferedImage withHat = BuiltPortraits.buildImage(other.withHat(PortraitHat.BLACK_BERET));
        assertNotNull(bare);
        assertNotNull(withHat);
        assertArrayEquals(pixelsOf(bare), pixelsOf(withHat));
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
              PortraitGlasses.VISOR, 47, PortraitMarks.NONE, PortraitHat.KEPI);
        PortraitRecipe replaced = BuiltPortraits.getCatalog().withInstalledParts(unknownParts);
        assertEquals("f-one", replaced.head());
        assertEquals("bob", replaced.hairstyle());
        assertEquals("pilot", replaced.uniform());
        assertEquals("hangar", replaced.background());
        assertEquals(PortraitHairColor.RED, replaced.hairColor());
        assertEquals(PortraitGlasses.NONE, replaced.glasses());
        assertEquals(PortraitHat.NONE, replaced.hat());
        assertEquals(47, replaced.age());
        assertNotNull(BuiltPortraits.getImage(unknownParts));
    }

    @Test
    void marksShowOnTheFaceAndScarsThinTheHair() throws IOException {
        SamplePortraitParts.addMarksTo(directory);
        BuiltPortraits.useParts(directory.toFile());
        PortraitRecipe person = RECIPE.withOutfit("pilot", "hangar").withFacialHair(PortraitBeard.NONE,
              PortraitMoustache.NONE, false);
        int[] skin = { 100, 190 };
        int[] brow = { 128, 145 };
        PortraitMarks marks = PortraitMarks.NONE;
        int clearSkin = brightnessAt(person, skin);
        int scarredSkin = brightnessAt(person.withMarks(marks.withScar(PortraitScar.NOSE)), skin);
        assertTrue(scarredSkin < (clearSkin * 0.7), scarredSkin + " / " + clearSkin);
        assertTrue(brightnessAt(person.withMarks(marks.withFreckles(PortraitFreckles.FEW)), skin) < clearSkin);
        assertTrue(brightnessAt(person.withMarks(marks.withTattoo(PortraitTattoo.BARS_LEFT, PortraitInk.BLACK)),
              skin) < clearSkin);
        // both scars darken the skin the same, but only one of them leaves the eyebrow
        assertNotEquals(brightnessAt(person.withMarks(marks.withScar(PortraitScar.NOSE)), brow),
              brightnessAt(person.withMarks(marks.withScar(PortraitScar.CHEEK_LEFT)), brow));
    }

    private static int brightnessAt(PortraitRecipe recipe, int[] spot) {
        BufferedImage image = BuiltPortraits.buildImage(recipe);
        assertNotNull(image);
        return (image.getRGB(spot[0], spot[1]) >> 8) & 0xFF;
    }

    @Test
    void marksThatCannotBeShownDoNotLoseThePicture() throws IOException {
        SamplePortraitParts.addMarksTo(directory);
        BuiltPortraits.useParts(directory.toFile());
        // this scar is not installed, and there is no face map for this head
        assertEquals(PortraitMarks.NONE, BuiltPortraits.getCatalog().withInstalledParts(
              RECIPE.withMarks(PortraitMarks.NONE.withScar(PortraitScar.BURN_SIDE_LEFT))).marks());
        PortraitRecipe withoutMap = RECIPE.withHead("m-two");
        assertArrayEquals(pixelsOf(BuiltPortraits.buildImage(withoutMap)), pixelsOf(BuiltPortraits.buildImage(
              withoutMap.withMarks(PortraitMarks.NONE.withScar(PortraitScar.NOSE)))));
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

    @Test
    void faceGrowsUpYearByYear() throws IOException {
        SamplePortraitParts.addTeenageManTo(directory);
        BuiltPortraits.useParts(directory.toFile());
        PortraitRecipe shaven = RECIPE.withFacialHair(PortraitBeard.NONE, PortraitMoustache.NONE, false);

        int asMade = leftEdgeOfFace(shaven);
        int previous = leftEdgeOfFace(shaven.withAge(16));
        assertTrue(Math.abs((asMade - 12) - previous) <= 1, "at 16: " + previous + ", grown up: " + asMade);
        for (int age = 17; age <= 22; age++) {
            int edge = leftEdgeOfFace(shaven.withAge(age));
            assertTrue(edge > previous, "at " + age + ": " + edge + ", before: " + previous);
            previous = edge;
        }
        assertEquals(asMade, previous);
        assertEquals(asMade, leftEdgeOfFace(shaven.withAge(30)));
    }

    @Test
    void someoneWithoutATeenageFaceKeepsTheirOwn() throws IOException {
        SamplePortraitParts.addTeenageManTo(directory);
        BuiltPortraits.useParts(directory.toFile());
        PortraitRecipe other = RECIPE.withHead("m-two");
        assertArrayEquals(pixelsOf(BuiltPortraits.buildImage(other)), pixelsOf(BuiltPortraits.buildImage(other.withAge(16))));
    }

    /** The background is much darker than the face. */
    private static int leftEdgeOfFace(PortraitRecipe recipe) {
        BufferedImage image = BuiltPortraits.buildImage(recipe);
        assertNotNull(image);
        int x = 0;
        while (((image.getRGB(x, 190) >> 16) & 0xFF) < 100) {
            x++;
        }
        return x;
    }

    private static int cheekBrightness(PortraitRecipe recipe) {
        BufferedImage image = BuiltPortraits.getImage(recipe);
        assertNotNull(image);
        int pixel = image.getRGB(100, 190);
        return ((pixel >> 16) & 0xFF) + ((pixel >> 8) & 0xFF) + (pixel & 0xFF);
    }

    private static Head headOf(double asian, double european, double african) {
        return new Head("m-one", false, PortraitAge.YOUNG, PortraitSkin.MEDIUM, new PortraitAncestry(asian, european,
              african), PortraitFaceShape.OVAL);
    }

    /** @return the ages at which many different people find their first grey hair, youngest first */
    private static List<Integer> firstGreyAges(Head head) {
        List<Integer> ages = new ArrayList<>();
        for (int number = 0; number < 40; number++) {
            for (PortraitHairColor hairColor : PortraitHairColor.values()) {
                for (PortraitEyeColor eyeColor : PortraitEyeColor.values()) {
                    PortraitRecipe person = RECIPE.withHead("m-" + number).withColors(hairColor, eyeColor);
                    int age = 16;
                    while (PortraitAging.greyShare(head, person.withAge(age)) == 0) {
                        age++;
                    }
                    ages.add(age);
                }
            }
        }
        Collections.sort(ages);
        return ages;
    }

    @Test
    void mostPeopleTurnGreyAroundTheAverageAgeAndAFewMuchSoonerOrLater() {
        List<Integer> ages = firstGreyAges(headOf(0, 1, 0));
        assertEquals(34, ages.get(ages.size() / 2), 2);
        assertTrue(ages.getFirst() > 16, "earliest: " + ages.getFirst());
        assertTrue(ages.getFirst() < 25, "earliest: " + ages.getFirst());
        assertTrue(ages.getLast() > 50, "latest: " + ages.getLast());
        int nearTheAverage = 0;
        for (int age : ages) {
            if (Math.abs(age - 34) <= 10) {
                nearTheAverage++;
            }
        }
        assertEquals(.7, (double) nearTheAverage / ages.size(), .06);
    }

    @Test
    void theAverageAgeOfTheFirstGreyHairDependsOnAncestry() {
        List<Integer> asian = firstGreyAges(headOf(1, 0, 0));
        List<Integer> african = firstGreyAges(headOf(0, 0, 1));
        assertEquals(38, asian.get(asian.size() / 2), 2);
        assertEquals(44, african.get(african.size() / 2), 2);
    }

    @Test
    void hairOfTheSamePersonAlwaysTurnsGreyTheSameWay() {
        Head head = headOf(0, 1, 0);
        assertEquals(0, PortraitAging.greyShare(head, RECIPE));
        float previous = 0;
        for (int age = 16; age <= 125; age++) {
            float share = PortraitAging.greyShare(head, RECIPE.withAge(age));
            assertTrue(share >= previous, "age " + age);
            previous = share;
            // a haircut, a shave and a new job do not change when someone goes grey
            PortraitRecipe changed = RECIPE.withAge(age).withHairstyle("other").withOutfit("pilot", "hangar")
                  .withFacialHair(PortraitBeard.NONE, PortraitMoustache.NONE, false);
            assertEquals(share, PortraitAging.greyShare(head, changed));
        }
        assertEquals(1, previous);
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

    @Test
    void implantsCoverTheSkinAndStopHair() throws IOException {
        SamplePortraitParts.addMarksTo(directory);
        BuiltPortraits.useParts(directory.toFile());
        PortraitRecipe person = RECIPE.withOutfit("pilot", "hangar").withFacialHair(PortraitBeard.NONE,
              PortraitMoustache.NONE, false);
        int[] skin = { 100, 190 };
        int clearSkin = brightnessAt(person, skin);
        PortraitImplants armor = PortraitImplants.NONE.with(PortraitImplant.ARMOR_LEFT);
        PortraitRecipe armored = person.withMarks(PortraitMarks.NONE.withImplants(armor));
        assertTrue(brightnessAt(armored, skin) < (clearSkin * 0.5));
        // the metal hides the eyebrow, so the color of the hair no longer matters there
        int[] brow = { 128, 145 };
        PortraitRecipe armoredBlonde = armored.withColors(PortraitHairColor.BLONDE, armored.eyeColor());
        PortraitRecipe armoredBlack = armored.withColors(PortraitHairColor.BLACK, armored.eyeColor());
        assertEquals(brightnessAt(armoredBlack, brow), brightnessAt(armoredBlonde, brow));
    }

    @Test
    void onlyImplantsThatChangedAreAddedOrTakenAway() throws IOException {
        SamplePortraitParts.addMarksTo(directory);
        BuiltPortraits.useParts(directory.toFile());
        PortraitImplants pale = PortraitImplants.NONE.with(PortraitImplant.PALE_EYES);
        PortraitRecipe person = RECIPE.withGlasses(PortraitGlasses.ROUND).withMarks(PortraitMarks.NONE.withImplants(pale));
        Portrait before = BuiltPortraits.toPortrait(person);
        Set<PortraitImplantKind> none = Set.of();
        Set<PortraitImplantKind> eye = Set.of(PortraitImplantKind.EYE);

        Portrait withLens = BuiltPortraits.changeImplants(before, none, eye);
        PortraitRecipe changed = PortraitRecipe.parse(withLens.getFilename());
        assertNotNull(changed);
        assertEquals(PortraitGlasses.NONE, changed.glasses());
        assertTrue(changed.marks().implants().hasKind(PortraitImplantKind.EYE));
        assertTrue(changed.marks().implants().hasKind(PortraitImplantKind.PALE_EYES));
        assertEquals(changed.withGlasses(PortraitGlasses.ROUND).withMarks(person.marks()), person);

        PortraitRecipe removed = PortraitRecipe.parse(
              BuiltPortraits.changeImplants(withLens, eye, none).getFilename());
        assertNotNull(removed);
        assertEquals(pale, removed.marks().implants());
        assertSame(before, BuiltPortraits.changeImplants(before, eye, eye));
        Portrait picture = new Portrait("Male/MekWarrior/", "MW_M_1.png");
        assertSame(picture, BuiltPortraits.changeImplants(picture, none, eye));
    }
}
