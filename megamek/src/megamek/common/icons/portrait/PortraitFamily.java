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
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.random.RandomGenerator;

import jakarta.annotation.Nullable;
import megamek.common.icons.portrait.PortraitPartCatalog.Head;

/**
 * What someone gets from their parents. The eyes, the nose, the mouth and the outline of the face each come from one of
 * them, so brothers and sisters look alike without being the same. The heads are a fixed set, so the child gets the one
 * that comes closest.
 *
 * <p>Features are measured against the average head of the same sex. A long nose for a woman is passed on to a son as
 * a long nose for a man.</p>
 */
final class PortraitFamily {
    /** Where each group of features ends in the likeness table: eyes, nose, mouth, outline of the face. */
    private static final int[] GROUP_ENDS = { 4, 7, 10, 13 };
    static final int FEATURES = GROUP_ENDS[GROUP_ENDS.length - 1];

    /** How far a head may be from the inherited features, and from the parents' skin, before it becomes unlikely. */
    private static final double LIKENESS_SPREAD = 0.35;
    private static final double SKIN_SPREAD = 0.6;
    /** How often a parent passes on their own hair or eye color, and not one from further back in the family. */
    private static final double OWN_COLOR_PASSED_ON = 0.92;
    /** How often the darker color shows in a child who gets two different ones. */
    private static final double DARKER_COLOR_SHOWS = 0.75;
    /** How many parents pass something on. */
    private static final int PARENTS = 2;

    private final List<PortraitRecipe> parents = new ArrayList<>();
    private final List<Head> heads = new ArrayList<>();
    private final PortraitPartCatalog catalog;
    private final RandomGenerator random;
    /** The inherited features. Those from a parent who is not known are not a number. */
    private final double[] features = new double[FEATURES];

    private PortraitFamily(PortraitPartCatalog catalog, RandomGenerator random) {
        this.catalog = catalog;
        this.random = random;
    }

    /**
     * Decides what a child gets from which parent.
     *
     * @param parents the portraits of the parents who have a built one
     * @param catalog the installed parts
     * @param random  the dice
     *
     * @return the inherited looks, or {@code null} if there is no parent to look like
     */
    static @Nullable PortraitFamily of(List<PortraitRecipe> parents, PortraitPartCatalog catalog,
          RandomGenerator random) {
        PortraitFamily family = new PortraitFamily(catalog, random);
        for (PortraitRecipe parent : parents) {
            Head head = catalog.findHead(parent.head());
            if (head != null) {
                family.parents.add(parent);
                family.heads.add(head);
            }
        }
        if (family.heads.isEmpty()) {
            return null;
        }
        family.inheritFeatures();
        return family;
    }

    private void inheritFeatures() {
        // the groups are dealt out in turn, so that a child gets something from both parents
        List<Integer> givers = new ArrayList<>();
        int parentCount = Math.max(PARENTS, heads.size());
        int firstGiver = random.nextInt(parentCount);
        for (int group = 0; group < GROUP_ENDS.length; group++) {
            givers.add((firstGiver + group) % parentCount);
        }
        for (int i = givers.size() - 1; i > 0; i--) {
            Collections.swap(givers, i, random.nextInt(i + 1));
        }
        int start = 0;
        for (int group = 0; group < GROUP_ENDS.length; group++) {
            int giver = givers.get(group);
            double[] given = (giver < heads.size()) ? catalog.featuresOf(heads.get(giver)) : null;
            for (int feature = start; feature < GROUP_ENDS[group]; feature++) {
                features[feature] = (given == null) ? Double.NaN : given[feature];
            }
            start = GROUP_ENDS[group];
        }
    }

    /**
     * @param ofName the mix of features that goes with the child's name, or {@code null} if it is not known
     *
     * @return the mix between those of the parents; the name stands in for a parent who is not known
     */
    PortraitAncestry ancestry(@Nullable PortraitAncestry ofName) {
        double asian = 0;
        double european = 0;
        double african = 0;
        List<PortraitAncestry> sources = new ArrayList<>();
        for (Head head : heads) {
            sources.add(head.ancestry());
        }
        if ((sources.size() < PARENTS) && (ofName != null)) {
            sources.add(ofName);
        }
        for (PortraitAncestry source : sources) {
            asian += source.asian() / sources.size();
            european += source.european() / sources.size();
            african += source.african() / sources.size();
        }
        return new PortraitAncestry(asian, european, african);
    }

    /**
     * @param head a head the child could get
     *
     * @return how well it goes with the parents, from 0 to 1; the head of a parent does not, because nobody is a copy
     *       of their mother or father
     */
    double fitOf(Head head) {
        double skin = 0;
        for (Head parentHead : heads) {
            if (parentHead.name().equals(head.name())) {
                return 0;
            }
            skin += (double) parentHead.skin().ordinal() / heads.size();
        }
        double skinDistance = (head.skin().ordinal() - skin) / SKIN_SPREAD;
        double likeness = distanceTo(catalog.featuresOf(head)) / LIKENESS_SPREAD;
        return Math.exp(-0.5 * ((skinDistance * skinDistance) + (likeness * likeness)));
    }

    private double distanceTo(@Nullable double[] headFeatures) {
        if (headFeatures == null) {
            return 0;
        }
        double sum = 0;
        int count = 0;
        for (int feature = 0; feature < FEATURES; feature++) {
            if (!Double.isNaN(features[feature])) {
                double gap = headFeatures[feature] - features[feature];
                sum += gap * gap;
                count++;
            }
        }
        return (count == 0) ? 0 : Math.sqrt(sum / count);
    }

    /**
     * Gives the child a color from both parents, one of which shows.
     *
     * @param colorOf     reads a color of a parent
     * @param fromFamily  the color that comes from further back in the family, or from a parent who is not known
     * @param darkerFirst the colors people are born with, the darkest first
     * @param <T>         the kind of color
     *
     * @return the color the child is born with
     */
    <T> T inheritColor(Function<PortraitRecipe, T> colorOf, T fromFamily, List<T> darkerFirst) {
        int first = random.nextInt(Math.max(PARENTS, parents.size()));
        int second = (first + 1) % Math.max(PARENTS, parents.size());
        T one = passOn(first, colorOf, fromFamily, darkerFirst);
        T other = passOn(second, colorOf, fromFamily, darkerFirst);
        boolean isOneDarker = darkerFirst.indexOf(one) <= darkerFirst.indexOf(other);
        boolean isDarkerShown = random.nextDouble() < DARKER_COLOR_SHOWS;
        return (isOneDarker == isDarkerShown) ? one : other;
    }

    private <T> T passOn(int giver, Function<PortraitRecipe, T> colorOf, T fromFamily, List<T> bornWith) {
        if ((giver >= parents.size()) || (random.nextDouble() >= OWN_COLOR_PASSED_ON)) {
            return fromFamily;
        }
        T color = colorOf.apply(parents.get(giver));
        return bornWith.contains(color) ? color : fromFamily;
    }

    /**
     * @return {@code true} if a parent has freckles
     */
    boolean hasFreckles() {
        for (PortraitRecipe parent : parents) {
            if (parent.marks().freckles() != PortraitFreckles.NONE) {
                return true;
            }
        }
        return false;
    }
}
