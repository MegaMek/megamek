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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class PortraitRecipeTest {
    private static final String SAVED_CODE = "1_m-2-05_buzz_light-brown_hazel_goatee_chevron_lighter_grey_yard-01";

    @Test
    void everyChoiceSurvivesTheTripThroughACode() {
        for (PortraitHairColor hairColor : PortraitHairColor.values()) {
            for (PortraitEyeColor eyeColor : PortraitEyeColor.values()) {
                for (PortraitBeard beard : PortraitBeard.values()) {
                    for (PortraitMoustache moustache : PortraitMoustache.values()) {
                        PortraitRecipe recipe = new PortraitRecipe("m-2-05", "buzz", hairColor, eyeColor, beard,
                              moustache, true, "grey", "yard-01", PortraitGlasses.NONE, null, PortraitMarks.NONE,
                              PortraitHat.NONE);
                        assertEquals(recipe, PortraitRecipe.parse(recipe.toCode()));
                    }
                }
            }
        }
    }

    /** Codes are kept in campaigns, so this one must be readable forever. */
    @Test
    void codeFromTheFirstReleaseStaysReadable() {
        PortraitRecipe expected = new PortraitRecipe("m-2-05", "buzz", PortraitHairColor.LIGHT_BROWN,
              PortraitEyeColor.HAZEL, PortraitBeard.GOATEE, PortraitMoustache.CHEVRON, true, "grey", "yard-01",
              PortraitGlasses.NONE, null, PortraitMarks.NONE, PortraitHat.NONE);
        assertEquals(expected, PortraitRecipe.parse(SAVED_CODE));
        assertEquals(SAVED_CODE, expected.toCode());
    }

    @Test
    void glassesSurviveTheTripThroughACode() {
        PortraitRecipe withoutGlasses = PortraitRecipe.parse(SAVED_CODE);
        assertNotNull(withoutGlasses);
        for (PortraitGlasses glasses : PortraitGlasses.values()) {
            PortraitRecipe recipe = withoutGlasses.withGlasses(glasses);
            assertEquals(recipe, PortraitRecipe.parse(recipe.toCode()));
        }
        assertEquals(SAVED_CODE + "_visor", withoutGlasses.withGlasses(PortraitGlasses.VISOR).toCode());
    }

    @Test
    void hatsSurviveTheTripThroughACodeWithAndWithoutOtherChoices() {
        PortraitRecipe person = PortraitRecipe.parse(SAVED_CODE);
        assertNotNull(person);
        PortraitRecipe marked = person.withAge(47)
              .withGlasses(PortraitGlasses.VISOR)
              .withMarks(PortraitMarks.NONE.withImplants(PortraitImplants.NONE.with(PortraitImplant.EYE_RIGHT)));
        for (PortraitHat hat : PortraitHat.values()) {
            assertEquals(person.withHat(hat), PortraitRecipe.parse(person.withHat(hat).toCode()));
            assertEquals(marked.withHat(hat), PortraitRecipe.parse(marked.withHat(hat).toCode()));
        }
        assertEquals(SAVED_CODE, person.withHat(PortraitHat.NONE).toCode());
        assertEquals(SAVED_CODE + "_none_none_none_none_black_none_none_side-cap",
              person.withHat(PortraitHat.SIDE_CAP).toCode());
    }

    @Test
    void ageSurvivesTheTripThroughACodeWithAndWithoutGlasses() {
        PortraitRecipe person = PortraitRecipe.parse(SAVED_CODE);
        assertNotNull(person);
        assertNull(person.age());
        PortraitRecipe aged = person.withAge(47);
        assertEquals(SAVED_CODE + "_none_47", aged.toCode());
        assertEquals(aged, PortraitRecipe.parse(aged.toCode()));
        PortraitRecipe agedWithGlasses = aged.withGlasses(PortraitGlasses.VISOR);
        assertEquals(agedWithGlasses, PortraitRecipe.parse(agedWithGlasses.toCode()));
        assertEquals(person, aged.withAge(null));
    }

    @Test
    void marksSurviveTheTripThroughACodeWithAndWithoutAge() {
        PortraitRecipe person = PortraitRecipe.parse(SAVED_CODE);
        assertNotNull(person);
        assertEquals(PortraitMarks.NONE, person.marks());
        for (PortraitScar scar : PortraitScar.values()) {
            for (PortraitTattoo tattoo : PortraitTattoo.values()) {
                for (PortraitInk ink : PortraitInk.values()) {
                    for (PortraitFreckles freckles : PortraitFreckles.values()) {
                        PortraitRecipe marked = person.withMarks(new PortraitMarks(scar, tattoo, ink, freckles));
                        assertEquals(marked, PortraitRecipe.parse(marked.toCode()));
                        assertEquals(marked.withAge(47), PortraitRecipe.parse(marked.withAge(47).toCode()));
                    }
                }
            }
        }
    }

    /** Codes are kept in campaigns, so this one must be readable forever. */
    @Test
    void codeWithMarksStaysReadable() {
        PortraitRecipe person = PortraitRecipe.parse(SAVED_CODE);
        assertNotNull(person);
        PortraitMarks marks = new PortraitMarks(PortraitScar.BURN_CHEEK_LEFT, PortraitTattoo.WING_RIGHT,
              PortraitInk.BLUE, PortraitFreckles.FEW);
        String code = SAVED_CODE + "_none_none_burn-cheek-left_wing-right_blue_few";
        assertEquals(person.withMarks(marks), PortraitRecipe.parse(code));
        assertEquals(code, person.withMarks(marks).toCode());
        assertEquals(marks, person.withMarks(marks).withOutfit("pilot", "hangar").withAge(60).marks());
    }

    @Test
    void newClothesHairAndFaceKeepTheAge() {
        PortraitRecipe person = PortraitRecipe.parse(SAVED_CODE + "_round_47");
        assertNotNull(person);
        assertEquals(47, person.withOutfit("pilot", "hangar").age());
        assertEquals(47, person.withHead("m-one").age());
        assertEquals(47, person.withHairstyle("crew").age());
        assertEquals(47, person.withColors(PortraitHairColor.RED, PortraitEyeColor.BLUE).age());
        assertEquals(47, person.withFacialHair(PortraitBeard.NONE, PortraitMoustache.NONE, false).age());
    }

    @Test
    void fieldsAddedLaterAreIgnored() {
        assertEquals(PortraitRecipe.parse(SAVED_CODE), PortraitRecipe.parse(SAVED_CODE + "_none_scar-2"));
        assertEquals(PortraitRecipe.parse(SAVED_CODE + "_round"), PortraitRecipe.parse(SAVED_CODE + "_round_scar-2"));
        assertEquals(PortraitRecipe.parse(SAVED_CODE + "_round_47"),
              PortraitRecipe.parse(SAVED_CODE + "_round_47_scar-2"));
    }

    @Test
    void unknownColorBecomesBrown() {
        PortraitRecipe recipe = PortraitRecipe.parse(SAVED_CODE.replace("light-brown", "purple"));
        assertNotNull(recipe);
        assertEquals(PortraitHairColor.BROWN, recipe.hairColor());
    }

    @Test
    void otherTextIsNotACode() {
        assertNull(PortraitRecipe.parse(null));
        assertNull(PortraitRecipe.parse(""));
        assertNull(PortraitRecipe.parse("MW_M_12.png"));
        assertNull(PortraitRecipe.parse("2" + SAVED_CODE.substring(1)));
    }

    /** Codes are kept in campaigns, so this one must be readable forever. */
    @Test
    void codeWithImplantsStaysReadable() {
        PortraitRecipe person = PortraitRecipe.parse(SAVED_CODE);
        assertNotNull(person);
        PortraitImplants implants = PortraitImplants.NONE.with(PortraitImplant.EYE_RIGHT)
              .with(PortraitImplant.SOCKETS_LEFT);
        String code = SAVED_CODE + "_none_none_none_none_black_none_sockets-left+eye-right";
        assertEquals(code, person.withMarks(PortraitMarks.NONE.withImplants(implants)).toCode());
        PortraitRecipe read = PortraitRecipe.parse(code);
        assertNotNull(read);
        assertEquals(implants, read.marks().implants());
        assertEquals(read, PortraitRecipe.parse(code + "+from-the-future"));
        assertEquals(read.withAge(50), PortraitRecipe.parse(read.withAge(50).toCode()));
    }

    @Test
    void everyImplantSurvivesTheTripThroughACode() {
        for (PortraitImplant implant : PortraitImplant.values()) {
            PortraitImplants implants = PortraitImplants.NONE.with(implant);
            assertEquals(implants, PortraitImplants.parse(implants.toCode()));
        }
    }

    @Test
    void maskTakesThePlaceOfTheLensUnderItAndOfTheOtherMask() {
        PortraitImplants lenses = PortraitImplants.NONE.with(PortraitImplant.EYE_LEFT).with(PortraitImplant.EYE_RIGHT);
        PortraitImplants masked = lenses.with(PortraitImplant.MASK_LEFT);
        assertEquals(PortraitImplants.NONE.with(PortraitImplant.EYE_RIGHT).with(PortraitImplant.MASK_LEFT), masked);
        assertEquals(PortraitImplants.NONE.with(PortraitImplant.MASK_RIGHT), masked.with(PortraitImplant.MASK_RIGHT));
    }
}
