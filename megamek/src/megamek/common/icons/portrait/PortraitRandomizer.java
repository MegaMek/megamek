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

    /** Someone whose age is not known gets one from these years, every year as likely as the next. */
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

    private final PortraitPartCatalog catalog;
    private final RandomGenerator random;

    public PortraitRandomizer(PortraitPartCatalog catalog, RandomGenerator random) {
        this.catalog = catalog;
        this.random = random;
    }

    /**
     * Rolls a new person.
     *
     * @param subject what is known about the person
     *
     * @return the parts of their portrait
     */
    public PortraitRecipe roll(PortraitSubject subject) {
        int years = (subject.age() == null) ? random.nextInt(YOUNGEST_ROLLED, OLDEST_ROLLED + 1)
              : subject.age();
        PortraitAge age = PortraitAge.fromYears(years);
        Head head = rollHead(subject, age);
        PortraitRecipe person = new PortraitRecipe(head.name(),
              rollHairstyle(head),
              rollHairColor(head),
              rollEyeColor(head),
              PortraitBeard.NONE,
              PortraitMoustache.NONE,
              random.nextBoolean(),
              rollUniform(subject.role()),
              rollBackground(subject.role()),
              rollGlasses(head, age),
              years);
        return withRandomFacialHair(person, head);
    }

    /**
     * Rolls again, but keeps the locked sections. New hair, beards and glasses are rolled to suit a locked face. The
     * age belongs to the face.
     *
     * @param subject what is known about the person
     * @param current the portrait as it is now
     * @param locked  the sections to keep
     *
     * @return the new portrait
     */
    public PortraitRecipe reroll(PortraitSubject subject, PortraitRecipe current, Set<PortraitSection> locked) {
        PortraitRecipe fresh = roll(subject);
        Head currentHead = catalog.findHead(current.head());
        boolean keepsFace = locked.contains(PortraitSection.FACE) && (currentHead != null);
        Head head = keepsFace ? currentHead : Objects.requireNonNull(catalog.findHead(fresh.head()));

        Integer age = (keepsFace && (subject.age() == null)) ? current.age() : fresh.age();
        PortraitAge ageGroup = (age == null) ? head.age() : PortraitAge.fromYears(age);

        boolean keepsHair = locked.contains(PortraitSection.HAIR)
              && (catalog.findHairstyle(current.hairstyle(), head.isFemale()) != null);
        boolean keepsFacialHair = locked.contains(PortraitSection.FACIAL_HAIR);
        PortraitRecipe facialHair = keepsFacialHair ? current : withRandomFacialHair(fresh, head);
        return new PortraitRecipe(head.name(),
              keepsHair ? current.hairstyle() : rollHairstyle(head),
              keepsHair ? current.hairColor() : rollHairColor(head),
              keepsFace ? current.eyeColor() : fresh.eyeColor(),
              facialHair.beard(),
              facialHair.moustache(),
              facialHair.lighterFacialHair(),
              locked.contains(PortraitSection.UNIFORM) ? current.uniform() : fresh.uniform(),
              locked.contains(PortraitSection.BACKGROUND) ? current.background() : fresh.background(),
              locked.contains(PortraitSection.GLASSES) ? current.glasses() : rollGlasses(head, ageGroup),
              age);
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

    private Head rollHead(PortraitSubject subject, PortraitAge age) {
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
            return pick(people, head -> ancestryFit(head.ancestry(), subject.ancestry()));
        }
        // the heads of one age group share the chance of that group, so adding heads does not change the mix of ages
        double[] shares = canAge ? sharesOfAgingHeads(age) : sharesOfFixedHeads(age);
        return pick(choices, head -> (shares[head.age().ordinal()] / headsPerAge.get(head.age()))
              * ancestryFit(head.ancestry(), subject.ancestry()));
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
    private PortraitHairColor rollHairColor(Head head) {
        return rollColor(head, catalog::hairColorOdds, PortraitHairColor.values());
    }

    private PortraitEyeColor rollEyeColor(Head head) {
        return rollColor(head, catalog::eyeColorOdds, PortraitEyeColor.values());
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
     * Rolls a beard, a moustache or neither. The ones that suit the shape of the face come up more often. Women get
     * neither.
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
