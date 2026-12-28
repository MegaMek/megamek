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

import java.util.Locale;

import jakarta.annotation.Nullable;
import megamek.codeUtilities.MathUtility;

/**
 * The parts a built portrait is made of. A recipe is saved as a short code in the file name of a
 * {@link megamek.common.icons.Portrait}, so it travels wherever a portrait does: campaign files, unit lists and the
 * network. Every client builds the same picture from the same code, so no picture is ever sent.
 *
 * <p>Codes are kept forever in campaigns, so the names of parts that have shipped must never change. New fields go at
 * the end; a reader ignores fields it does not know.</p>
 *
 * @param head              the name of the head
 * @param hairstyle         the name of the hairstyle
 * @param hairColor         the hair color
 * @param eyeColor          the eye color
 * @param beard             the beard
 * @param moustache         the moustache
 * @param lighterFacialHair {@code true} if beard and moustache are a shade lighter than the hair, {@code false} if they
 *                          are a shade darker
 * @param uniform           the name of the uniform
 * @param background        the name of the background
 * @param glasses           the glasses
 * @param age               the person's age in years, which decides how old their face looks and how grey their hair is,
 *                          or {@code null} to show the head as it was made and the hair color as it was chosen
 */
public record PortraitRecipe(String head, String hairstyle, PortraitHairColor hairColor, PortraitEyeColor eyeColor,
      PortraitBeard beard, PortraitMoustache moustache, boolean lighterFacialHair, String uniform,
      String background, PortraitGlasses glasses, @Nullable Integer age) {

    private static final String VERSION = "1";
    private static final String SEPARATOR = "_";
    private static final String LIGHTER = "lighter";
    private static final String DARKER = "darker";
    private static final int FIELD_COUNT = 10;
    /** Left out of the code when no glasses are worn, so that codes from before there were glasses stay the same. */
    private static final int GLASSES_FIELD = 10;
    /** Left out of the code when no age is set, so that codes from before faces could age stay the same. */
    private static final int AGE_FIELD = 11;

    /**
     * @return the code for this recipe, for example
     *       {@code 1_f-2-06_bun_brown_green_none_none_darker_hex-grey_mekwarrior-04}
     */
    public String toCode() {
        String code = String.join(SEPARATOR,
              VERSION,
              head,
              hairstyle,
              toCode(hairColor),
              toCode(eyeColor),
              toCode(beard),
              toCode(moustache),
              lighterFacialHair ? LIGHTER : DARKER,
              uniform,
              background);
        if (age != null) {
            return String.join(SEPARATOR, code, toCode(glasses), age.toString());
        }
        return (glasses == PortraitGlasses.NONE) ? code : (code + SEPARATOR + toCode(glasses));
    }

    /**
     * Reads a portrait code. Whether the named parts are installed is not checked here.
     *
     * @param code the text to read
     *
     * @return the recipe, or {@code null} if the text is not a portrait code this version can read
     */
    public static @Nullable PortraitRecipe parse(@Nullable String code) {
        if (code == null) {
            return null;
        }
        String[] fields = code.trim().split(SEPARATOR);
        if ((fields.length < FIELD_COUNT) || !VERSION.equals(fields[0])) {
            return null;
        }
        return new PortraitRecipe(fields[1],
              fields[2],
              fromCode(PortraitHairColor.class, fields[3], PortraitHairColor.BROWN),
              fromCode(PortraitEyeColor.class, fields[4], PortraitEyeColor.BROWN),
              fromCode(PortraitBeard.class, fields[5], PortraitBeard.NONE),
              fromCode(PortraitMoustache.class, fields[6], PortraitMoustache.NONE),
              LIGHTER.equals(fields[7]),
              fields[8],
              fields[9],
              (fields.length > GLASSES_FIELD)
                    ? fromCode(PortraitGlasses.class, fields[GLASSES_FIELD], PortraitGlasses.NONE)
                    : PortraitGlasses.NONE,
              (fields.length > AGE_FIELD) ? readAge(fields[AGE_FIELD]) : null);
    }

    /** @return the age, or {@code null} if the text is not a number, which leaves the head as it was made */
    private static @Nullable Integer readAge(String text) {
        int years = MathUtility.parseInt(text, -1);
        return (years < 0) ? null : years;
    }

    /**
     * @param newUniform    the uniform to change into
     * @param newBackground the background to put behind the person
     *
     * @return the same person in another uniform, against another background
     */
    public PortraitRecipe withOutfit(String newUniform, String newBackground) {
        return new PortraitRecipe(head, hairstyle, hairColor, eyeColor, beard, moustache, lighterFacialHair,
              newUniform, newBackground, glasses, age);
    }

    /**
     * @param newHead the name of the head to use
     *
     * @return the same portrait with another face
     */
    public PortraitRecipe withHead(String newHead) {
        return new PortraitRecipe(newHead, hairstyle, hairColor, eyeColor, beard, moustache, lighterFacialHair, uniform,
              background, glasses, age);
    }

    /**
     * @param newHairstyle the name of the hairstyle to use
     *
     * @return the same person with other hair
     */
    public PortraitRecipe withHairstyle(String newHairstyle) {
        return new PortraitRecipe(head, newHairstyle, hairColor, eyeColor, beard, moustache, lighterFacialHair, uniform,
              background, glasses, age);
    }

    /**
     * @param newHairColor the hair color to use
     * @param newEyeColor  the eye color to use
     *
     * @return the same person in other colors
     */
    public PortraitRecipe withColors(PortraitHairColor newHairColor, PortraitEyeColor newEyeColor) {
        return new PortraitRecipe(head, hairstyle, newHairColor, newEyeColor, beard, moustache, lighterFacialHair,
              uniform, background, glasses, age);
    }

    /**
     * @param newBeard     the beard to use
     * @param newMoustache the moustache to use
     * @param isLighter    {@code true} for a shade lighter than the hair, {@code false} for a shade darker
     *
     * @return the same person with other facial hair
     */
    public PortraitRecipe withFacialHair(PortraitBeard newBeard, PortraitMoustache newMoustache, boolean isLighter) {
        return new PortraitRecipe(head, hairstyle, hairColor, eyeColor, newBeard, newMoustache, isLighter, uniform,
              background, glasses, age);
    }

    /**
     * @param newGlasses the glasses to put on, or {@link PortraitGlasses#NONE} to take them off
     *
     * @return the same person with other glasses
     */
    public PortraitRecipe withGlasses(PortraitGlasses newGlasses) {
        return new PortraitRecipe(head, hairstyle, hairColor, eyeColor, beard, moustache, lighterFacialHair, uniform,
              background, newGlasses, age);
    }

    /**
     * @param newAge the person's age in years, or {@code null} to show the head as it was made
     *
     * @return the same person at another age
     */
    public PortraitRecipe withAge(@Nullable Integer newAge) {
        return new PortraitRecipe(head, hairstyle, hairColor, eyeColor, beard, moustache, lighterFacialHair, uniform,
              background, glasses, newAge);
    }

    private static String toCode(Enum<?> choice) {
        return choice.name().toLowerCase(Locale.ROOT).replace(SEPARATOR, "-");
    }

    private static <E extends Enum<E>> E fromCode(Class<E> choices, String code, E fallback) {
        for (E choice : choices.getEnumConstants()) {
            if (toCode(choice).equals(code)) {
                return choice;
            }
        }
        return fallback;
    }
}
