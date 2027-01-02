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

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.random.RandomGenerator;

import jakarta.annotation.Nullable;
import megamek.common.icons.portrait.PortraitPartCatalog.Background;
import megamek.common.icons.portrait.PortraitPartCatalog.Hairstyle;
import megamek.common.icons.portrait.PortraitPartCatalog.Head;
import megamek.common.icons.portrait.PortraitPartCatalog.Uniform;

/**
 * Rolls a person. The head comes first; hair, hair color and eye color follow from the head, and the uniform and
 * background follow from the job. The odds are in the part tables. They are choices to tune, not measured statistics.
 */
public final class PortraitRandomizer {
    /** How far a head's features may be from the name's before it becomes unlikely. */
    private static final double ANCESTRY_SPREAD = 0.4;
    /** The usual color of Enhanced Imaging lines. The others are only chosen by hand. */
    private static final PortraitImplant USUAL_IMAGING = PortraitImplant.IMAGING_GREEN;

    /** The colors people are born with, the darkest first. A darker one shows more often in a child. */
    private static final List<PortraitHairColor> HAIR_DARKER_FIRST = List.of(PortraitHairColor.BLACK,
          PortraitHairColor.BROWN, PortraitHairColor.LIGHT_BROWN, PortraitHairColor.RED, PortraitHairColor.BLONDE);
    private static final List<PortraitEyeColor> EYES_DARKER_FIRST = List.of(PortraitEyeColor.BROWN,
          PortraitEyeColor.HAZEL, PortraitEyeColor.GREEN, PortraitEyeColor.BLUE, PortraitEyeColor.GREY);

    /** Someone whose age is not known gets one from these years, every year as likely as the next. */
    /** How likely a head becomes when a close relative or in-law already has it; rare, but better than no head at all. */
    private static final double HEAD_IN_FAMILY_FIT = 0.02;
    private static final int YOUNGEST_ROLLED = 20;
    private static final int OLDEST_ROLLED = 50;

    private static final double BEARD_CHANCE = 0.25;
    private static final double MOUSTACHE_CHANCE = 0.20;
    /** How the moustaches share their chance, in the order of {@link PortraitMoustache}. */
    private static final double[] MOUSTACHE_SHARES = { 0, 0.42, 0.25, 0.13, 0.10, 0.10 };

    /** The share of adults who wear glasses today, from a German survey of 2024 (ZVA and Allensbach). */
    private static final double GLASSES_TODAY_YOUNG = 0.35;
    private static final double GLASSES_TODAY_MIDDLE = 0.64;
    private static final double GLASSES_TODAY_OLD = 0.90;
    /** How many of those still would a thousand years on, after better eye surgery. A choice, not a statistic. */
    private static final double GLASSES_STILL_WORN = 0.2;

    /** The share of people with a scar or healed burn on their face, and with a tattoo there. */
    private static final double SCAR_CHANCE = 0.04;
    private static final double TATTOO_CHANCE = 0.03;
    /** How often people with light skin have freckles that show. Red hair makes it likelier, darker skin rarer. */
    private static final double FRECKLES_CHANCE = 0.10;
    private static final double FRECKLES_RED_HAIR = 5;
    private static final double FRECKLES_DARKER_SKIN = 0.25;
    private static final double FRECKLES_IN_FAMILY = 4;
    /** A head turned this many degrees no longer shows a mark on its left side, so none is rolled there. */
    private static final int HIDES_LEFT_CHEEK = 11;
    private static final String LEFT_SIDE = "-left";

    private final PortraitPartCatalog catalog;
    private final RandomGenerator random;

    public PortraitRandomizer(PortraitPartCatalog catalog, RandomGenerator random) {
        this.catalog = catalog;
        this.random = random;
    }

    /**
     * Rolls a new person. Nobody is given a hat, because those are only chosen by hand.
     *
     * @param subject what is known about the person
     *
     * @return the parts of their portrait
     */
    public PortraitRecipe roll(PortraitSubject subject) {
        int years = (subject.age() == null) ? random.nextInt(YOUNGEST_ROLLED, OLDEST_ROLLED + 1)
              : subject.age();
        PortraitAge age = PortraitAge.fromYears(years);
        PortraitFamily family = PortraitFamily.of(subject.parents(), catalog, random);
        Head head = rollHead(subject, age, family);
        PortraitRecipe person = new PortraitRecipe(head.name(),
              rollHairstyle(head),
              rollHairColor(head, family),
              rollEyeColor(head, family),
              PortraitBeard.NONE,
              PortraitMoustache.NONE,
              random.nextBoolean(),
              rollUniform(subject.role()),
              rollBackground(subject.role()),
              rollGlasses(head, age),
              years,
              PortraitMarks.NONE,
              PortraitHat.NONE);
        PortraitRecipe marked = withRandomFacialHair(person.withMarks(rollMarks(head, person, family)), head);
        return fitImplants(marked, subject.implants());
    }

    /**
     * Rolls again, but keeps the locked sections. New hair, beards and glasses are rolled to suit a locked face. The
     * age and the freckles belong to the face.
     *
     * @param subject what is known about the person
     * @param current the portrait as it is now
     * @param locked  the sections to keep
     *
     * @return the new portrait
     */
    public PortraitRecipe reroll(PortraitSubject subject, PortraitRecipe current, Set<PortraitSection> locked) {
        PortraitRecipe fresh = roll(subject);
        PortraitFamily family = PortraitFamily.of(subject.parents(), catalog, random);
        Head currentHead = catalog.findHead(current.head());
        boolean keepsFace = locked.contains(PortraitSection.FACE) && (currentHead != null);
        Head head = keepsFace ? currentHead : Objects.requireNonNull(catalog.findHead(fresh.head()));

        Integer age = (keepsFace && (subject.age() == null)) ? current.age() : fresh.age();
        PortraitAge ageGroup = (age == null) ? head.age() : PortraitAge.fromYears(age);

        boolean keepsHair = locked.contains(PortraitSection.HAIR)
              && (catalog.findHairstyle(current.hairstyle(), head.isFemale()) != null);
        boolean keepsFacialHair = locked.contains(PortraitSection.FACIAL_HAIR);
        PortraitRecipe facialHair = keepsFacialHair ? current : withRandomFacialHair(fresh, head);
        PortraitRecipe person = new PortraitRecipe(head.name(),
              keepsHair ? current.hairstyle() : rollHairstyle(head),
              keepsHair ? current.hairColor() : rollHairColor(head, family),
              keepsFace ? current.eyeColor() : fresh.eyeColor(),
              facialHair.beard(),
              facialHair.moustache(),
              facialHair.lighterFacialHair(),
              locked.contains(PortraitSection.UNIFORM) ? current.uniform() : fresh.uniform(),
              locked.contains(PortraitSection.BACKGROUND) ? current.background() : fresh.background(),
              locked.contains(PortraitSection.GLASSES) ? current.glasses() : rollGlasses(head, ageGroup),
              age,
              PortraitMarks.NONE,
              locked.contains(PortraitSection.HAT) ? current.hat() : PortraitHat.NONE);
        PortraitMarks marks = keepMarks(current.marks(), rollMarks(head, person, family), locked, keepsFace);
        if (locked.contains(PortraitSection.IMPLANT)) {
            return person.withMarks(marks.withImplants(current.marks().implants()));
        }
        PortraitRecipe fitted = fitImplants(person.withMarks(marks), subject.implants());
        return locked.contains(PortraitSection.GLASSES) ? fitted.withGlasses(current.glasses()) : fitted;
    }

    private static PortraitMarks keepMarks(PortraitMarks current, PortraitMarks fresh, Set<PortraitSection> locked,
          boolean keepsFace) {
        PortraitMarks tattooed = locked.contains(PortraitSection.TATTOO) ? current : fresh;
        return new PortraitMarks(locked.contains(PortraitSection.SCAR) ? current.scar() : fresh.scar(),
              tattooed.tattoo(),
              tattooed.ink(),
              keepsFace ? current.freckles() : fresh.freckles());
    }

    /**
     * Gives someone implants of the kinds they do not show yet, on the side of the face that shows best. A lens in
     * place of an eye takes off their glasses.
     *
     * @param recipe the person as they are now
     * @param kinds  the kinds of implants they have
     *
     * @return the same person with implants of at least those kinds
     */
    PortraitRecipe fitImplants(PortraitRecipe recipe, Set<PortraitImplantKind> kinds) {
        PortraitImplants worn = recipe.marks().implants();
        List<PortraitImplantKind> missing = new ArrayList<>();
        for (PortraitImplantKind kind : PortraitImplantKind.values()) {
            if (kinds.contains(kind) && !worn.hasKind(kind)) {
                missing.add(kind);
            }
        }
        if (missing.isEmpty()) {
            return recipe;
        }
        boolean showsLeftCheek = showsLeftCheek(recipe);
        boolean hasMask = worn.hasKind(PortraitImplantKind.MASK) || missing.contains(PortraitImplantKind.MASK);
        boolean isMaskOnLeft = worn.has(PortraitImplant.MASK_LEFT)
              || (!worn.has(PortraitImplant.MASK_RIGHT) && showsLeftCheek && random.nextBoolean());
        PortraitImplants fitted = worn;
        for (PortraitImplantKind kind : missing) {
            if (kind == PortraitImplantKind.IMAGING) {
                fitted = catalog.hasImplant(USUAL_IMAGING) ? fitted.with(USUAL_IMAGING) : fitted;
                continue;
            }
            boolean isOnLeft;
            if (kind == PortraitImplantKind.MASK) {
                isOnLeft = isMaskOnLeft;
            } else if (hasMask) {
                // under the mask it would not be seen
                isOnLeft = !isMaskOnLeft;
            } else {
                isOnLeft = showsLeftCheek && isBetterOnLeft(kind, recipe.marks().tattoo(), fitted);
            }
            PortraitImplant implant = findInstalledImplant(kind, isOnLeft);
            fitted = (implant == null) ? fitted : fitted.with(implant);
        }
        PortraitRecipe person = recipe.withMarks(recipe.marks().withImplants(fitted));
        boolean hasNewLens = fitted.replacesEye() && !worn.replacesEye();
        return hasNewLens ? person.withGlasses(PortraitGlasses.NONE) : person;
    }

    /** Picks a side at random, unless the implant would land on a tattoo or on another implant there. */
    private boolean isBetterOnLeft(PortraitImplantKind kind, PortraitTattoo tattoo, PortraitImplants fitted) {
        boolean isLens = kind == PortraitImplantKind.EYE;
        boolean isOnCheek = kind == PortraitImplantKind.ARMOR;
        if (isLens && fitted.hasKind(PortraitImplantKind.ARMOR)) {
            return fitted.has(PortraitImplant.ARMOR_RIGHT);
        }
        if (isOnCheek && fitted.hasKind(PortraitImplantKind.EYE)) {
            return fitted.has(PortraitImplant.EYE_RIGHT);
        }
        if (isOnCheek && (tattoo != PortraitTattoo.NONE)) {
            return !tattoo.name().endsWith("_LEFT");
        }
        return random.nextBoolean();
    }

    private @Nullable PortraitImplant findInstalledImplant(PortraitImplantKind kind, boolean isOnLeft) {
        for (PortraitImplant implant : PortraitImplant.values()) {
            boolean isOnThatSide = (implant.isOnLeft() == isOnLeft) || (kind == PortraitImplantKind.PALE_EYES);
            if ((implant.kind() == kind) && isOnThatSide && catalog.hasImplant(implant)) {
                return implant;
            }
        }
        return null;
    }

    /**
     * Keeps the person and rolls new clothes, for someone who has changed jobs.
     *
     * @param recipe the person as they are now
     * @param role   the new job, or {@code null} for any uniform
     *
     * @return the same person, dressed for the new job
     */
    public PortraitRecipe changeOutfit(PortraitRecipe recipe, @Nullable PortraitRole role) {
        return recipe.withOutfit(rollUniform(role), rollBackground(role));
    }

    private Head rollHead(PortraitSubject subject, PortraitAge age, @Nullable PortraitFamily family) {
        PortraitAncestry ancestry = (family == null) ? subject.ancestry() : family.ancestry(subject.ancestry());
        List<Head> people = catalog.people();
        List<Head> choices = new ArrayList<>();
        Map<PortraitAge, Integer> headsPerAge = new EnumMap<>(PortraitAge.class);
        boolean canAge = false;
        for (Head head : people) {
            if (head.isFemale() == subject.isFemale()) {
                choices.add(head);
                canAge |= catalog.olderVersionOf(head) != null;
                headsPerAge.merge(head.age(), 1, Integer::sum);
            }
        }
        if (choices.isEmpty()) {
            return pick(people, head -> ancestryFit(head.ancestry(), ancestry));
        }
        // the heads of one age group share the chance of that group, so adding heads does not change the mix of ages
        double[] shares = canAge ? sharesOfAgingHeads(age) : sharesOfFixedHeads(age);
        return pick(choices, head -> (shares[head.age().ordinal()] / headsPerAge.get(head.age()))
              * ancestryFit(head.ancestry(), ancestry) * ((family == null) ? 1 : family.fitOf(head))
              * (subject.headsInFamily().contains(head.name()) ? HEAD_IN_FAMILY_FIT : 1));
    }

    /**
     * The shares of people who get a head that was made young, middle-aged or old, when heads can be shown at any age.
     * Heads that were made old cannot get younger, so only old people get those.
     */
    private static double[] sharesOfAgingHeads(PortraitAge age) {
        return switch (age) {
            case YOUNG -> new double[] { 0.85, 0.15, 0 };
            case MIDDLE -> new double[] { 0.60, 0.40, 0 };
            case OLD -> new double[] { 0.55, 0.25, 0.20 };
        };
    }

    /** The same shares when every head always looks the age it was made, as in parts from before faces could age. */
    private static double[] sharesOfFixedHeads(PortraitAge age) {
        return switch (age) {
            case YOUNG -> new double[] { 0.85, 0.15, 0 };
            case MIDDLE -> new double[] { 0.30, 0.60, 0.10 };
            case OLD -> new double[] { 0, 0.10, 0.90 };
        };
    }

    private static double ancestryFit(PortraitAncestry headAncestry, @Nullable PortraitAncestry wantedAncestry) {
        if (wantedAncestry == null) {
            return 1;
        }
        double distance = headAncestry.distanceTo(wantedAncestry) / ANCESTRY_SPREAD;
        return Math.exp(-0.5 * distance * distance);
    }

    private String rollHairstyle(Head head) {
        List<Hairstyle> choices = new ArrayList<>();
        for (Hairstyle hairstyle : catalog.hairstyles()) {
            if (hairstyle.isFemale() == head.isFemale()) {
                choices.add(hairstyle);
            }
        }
        return pick(choices.isEmpty() ? catalog.hairstyles() : choices,
              hairstyle -> hairstyle.fitFor(head.shape()) * head.ancestry()
                    .blend(hairstyle.asianOdds(), hairstyle.europeanOdds(), hairstyle.africanOdds())).name();
    }

    /** Rolls the color a person was born with; {@link PortraitAging} turns it grey as they get older. */
    private PortraitHairColor rollHairColor(Head head, @Nullable PortraitFamily family) {
        PortraitHairColor rolled = rollColor(head, catalog::hairColorOdds, PortraitHairColor.values());
        if (family == null) {
            return rolled;
        }
        PortraitHairColor inherited = family.inheritColor(PortraitRecipe::hairColor, rolled,
              HAIR_DARKER_FIRST);
        return isColorOf(head, catalog::hairColorOdds, inherited) ? inherited : rolled;
    }

    private PortraitEyeColor rollEyeColor(Head head, @Nullable PortraitFamily family) {
        PortraitEyeColor rolled = rollColor(head, catalog::eyeColorOdds, PortraitEyeColor.values());
        if (family == null) {
            return rolled;
        }
        PortraitEyeColor inherited = family.inheritColor(PortraitRecipe::eyeColor, rolled, EYES_DARKER_FIRST);
        return isColorOf(head, catalog::eyeColorOdds, inherited) ? inherited : rolled;
    }

    /** Says whether people who look like this can have a color at all, so that nobody inherits one that looks wrong. */
    private static boolean isColorOf(Head head, Function<String, double[]> oddsByRow, Enum<?> color) {
        int column = color.ordinal();
        double asianShare = Math.sqrt(head.ancestry().asian());
        double[] ofSkin = oddsByRow.apply(head.skin().name().toLowerCase(Locale.ROOT));
        double[] ofAsians = oddsByRow.apply(PortraitPartCatalog.ASIAN_ROW);
        return (((1 - asianShare) * ofSkin[column]) + (asianShare * ofAsians[column])) > 0;
    }

    /**
     * Rolls from the odds of the head's skin, or from the odds for Asian features. The more Asian the features, the
     * more often the second; the square root gives dark hair and eyes the upper hand in a mixed head.
     */
    private <T> T rollColor(Head head, Function<String, double[]> oddsByRow, T[] colors) {
        boolean usesAsianRow = random.nextDouble() < Math.sqrt(head.ancestry().asian());
        String row = usesAsianRow ? PortraitPartCatalog.ASIAN_ROW : head.skin().name().toLowerCase(Locale.ROOT);
        double[] odds = Objects.requireNonNull(oddsByRow.apply(row), () -> "No color odds for " + row);
        return colors[pickIndex(odds)];
    }

    /**
     * Rolls a beard, a moustache or neither. The ones that suit the shape of the face come up more often. Female
     * faces get neither.
     */
    private PortraitRecipe withRandomFacialHair(PortraitRecipe person, Head head) {
        PortraitBeard[] beards = PortraitBeard.values();
        PortraitMoustache[] moustaches = PortraitMoustache.values();
        // clean-shaven first, then the beards, then the moustaches; the first entry of both lists is "none"
        double[] weights = new double[beards.length + moustaches.length - 1];
        weights[0] = 1 - BEARD_CHANCE - MOUSTACHE_CHANCE;
        for (int i = 1; i < beards.length; i++) {
            weights[i] = (BEARD_CHANCE / (beards.length - 1)) * catalog.facialHairFit(beards[i], head.shape());
        }
        for (int i = 1; i < moustaches.length; i++) {
            weights[(beards.length - 1) + i] = MOUSTACHE_CHANCE * MOUSTACHE_SHARES[i]
                  * catalog.facialHairFit(moustaches[i], head.shape());
        }

        int roll = head.isFemale() ? 0 : pickIndex(weights);
        boolean isBeard = roll < beards.length;
        PortraitBeard beard = isBeard ? beards[roll] : PortraitBeard.NONE;
        PortraitMoustache moustache = isBeard ? PortraitMoustache.NONE : moustaches[roll - (beards.length - 1)];
        return person.withFacialHair(beard, moustache, person.lighterFacialHair());
    }

    /** Rolls whether someone wears glasses, more often the older they are, and then a frame that suits their face. */
    private PortraitGlasses rollGlasses(Head head, PortraitAge age) {
        double chanceToday = switch (age) {
            case YOUNG -> GLASSES_TODAY_YOUNG;
            case MIDDLE -> GLASSES_TODAY_MIDDLE;
            case OLD -> GLASSES_TODAY_OLD;
        };
        if (!catalog.hasGlasses() || (random.nextDouble() >= (chanceToday * GLASSES_STILL_WORN))) {
            return PortraitGlasses.NONE;
        }
        List<PortraitGlasses> frames = new ArrayList<>();
        for (PortraitGlasses glasses : PortraitGlasses.values()) {
            if ((glasses != PortraitGlasses.NONE) && catalog.hasGlasses(glasses)) {
                frames.add(glasses);
            }
        }
        return pick(frames, glasses -> catalog.glassesOdds(glasses, head.shape()));
    }

    /** Rolls the scar, the tattoo and the freckles, each on its own, so that a few people have more than one. */
    private PortraitMarks rollMarks(Head head, PortraitRecipe person, @Nullable PortraitFamily family) {
        if (!catalog.hasMarks()) {
            return PortraitMarks.NONE;
        }
        boolean showsLeftCheek = showsLeftCheek(person);
        PortraitScar scar = rollMark(PortraitScar.values(), PortraitScar::part, SCAR_CHANCE, showsLeftCheek);
        PortraitTattoo tattoo = rollMark(PortraitTattoo.values(), PortraitTattoo::part, TATTOO_CHANCE,
              showsLeftCheek);
        PortraitInk ink = (tattoo == PortraitTattoo.NONE) ? PortraitInk.BLACK
              : pick(List.of(PortraitInk.values()), color -> (color == PortraitInk.BLACK) ? 6 : 1);
        double frecklesChance = FRECKLES_CHANCE
              * ((person.hairColor() == PortraitHairColor.RED) ? FRECKLES_RED_HAIR : 1)
              * ((head.skin() == PortraitSkin.LIGHT) ? 1 : FRECKLES_DARKER_SKIN)
              * (((family != null) && family.hasFreckles()) ? FRECKLES_IN_FAMILY : 1);
        PortraitFreckles freckles = rollMark(PortraitFreckles.values(), PortraitFreckles::part, frecklesChance,
              true);
        return new PortraitMarks(scar, tattoo, ink, freckles);
    }

    private boolean showsLeftCheek(PortraitRecipe person) {
        Uniform uniform = catalog.findUniform(person.uniform());
        return (uniform == null) || (uniform.headTurn() < HIDES_LEFT_CHEEK);
    }

    /** Rolls whether someone has a kind of mark, and then which one. The first choice is to have none. */
    private <T> T rollMark(T[] choices, Function<T, String> partOf, double chance, boolean showsLeftCheek) {
        double[] odds = new double[choices.length];
        double total = 0;
        for (int i = 1; i < choices.length; i++) {
            String part = partOf.apply(choices[i]);
            boolean isHidden = !showsLeftCheek && part.endsWith(LEFT_SIDE);
            odds[i] = isHidden ? 0 : catalog.markOdds(part);
            total += odds[i];
        }
        if ((total == 0) || (random.nextDouble() >= chance)) {
            return choices[0];
        }
        return choices[pickIndex(odds)];
    }

    private String rollUniform(@Nullable PortraitRole role) {
        return pickForRole(catalog.uniforms(), role, Uniform::roles).name();
    }

    private String rollBackground(@Nullable PortraitRole role) {
        return pickForRole(catalog.backgrounds(), role, Background::roles).name();
    }

    private <T> T pickForRole(List<T> parts, @Nullable PortraitRole role, Function<T, Set<PortraitRole>> rolesOf) {
        List<T> choices = new ArrayList<>();
        for (T part : parts) {
            if ((role == null) || rolesOf.apply(part).contains(role)) {
                choices.add(part);
            }
        }
        List<T> usable = choices.isEmpty() ? parts : choices;
        return usable.get(random.nextInt(usable.size()));
    }

    private <T> T pick(List<T> choices, ToDoubleFunction<T> weightOf) {
        double[] weights = new double[choices.size()];
        for (int i = 0; i < weights.length; i++) {
            weights[i] = weightOf.applyAsDouble(choices.get(i));
        }
        return choices.get(pickIndex(weights));
    }

    private int pickIndex(double[] weights) {
        double total = 0;
        for (double weight : weights) {
            total += weight;
        }
        double roll = random.nextDouble() * total;
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) {
                return i;
            }
        }
        // only reached when every weight is 0
        return random.nextInt(weights.length);
    }
}
