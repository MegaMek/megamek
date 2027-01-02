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

import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

import jakarta.annotation.Nullable;
import megamek.common.Configuration;
import megamek.common.icons.Portrait;
import megamek.logging.MMLogger;

/**
 * Builds portraits from parts on demand. A built portrait is an ordinary {@link Portrait} in the {@link #CATEGORY}
 * category, whose file name is the code of a {@link PortraitRecipe}.
 */
public final class BuiltPortraits {
    private static final MMLogger LOGGER = MMLogger.create(BuiltPortraits.class);

    /** The portrait category that marks a built portrait. Part of saved games; must not change. */
    public static final String CATEGORY = "Built";

    private static final String PARTS_DIRECTORY = "portraitParts";
    private static final int MAXIMUM_CACHED_PORTRAITS = 500;

    /** Finished pictures, oldest use first. Java may drop any of them when memory runs short. */
    private static final Map<String, SoftReference<BufferedImage>> FINISHED = new LinkedHashMap<>(64, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, SoftReference<BufferedImage>> eldest) {
            return size() > MAXIMUM_CACHED_PORTRAITS;
        }
    };

    /** The codes of the pictures that are being built in the background. */
    private static final Set<String> IN_PREPARATION = new HashSet<>();

    private static PortraitPartCatalog catalog;
    private static PortraitComposer composer;

    private BuiltPortraits() {}

    /**
     * @return the installed portrait parts; check {@link PortraitPartCatalog#isComplete()} before using them
     */
    public static synchronized PortraitPartCatalog getCatalog() {
        if (catalog == null) {
            useParts(new File(Configuration.imagesDir(), PARTS_DIRECTORY));
        }
        return catalog;
    }

    /**
     * Reads the parts from the given folder.
     *
     * @param directory the folder that holds the part tables
     */
    static synchronized void useParts(File directory) {
        catalog = new PortraitPartCatalog(directory);
        composer = new PortraitComposer(catalog);
        synchronized (FINISHED) {
            FINISHED.clear();
        }
    }

    private static synchronized PortraitComposer getComposer() {
        getCatalog();
        return composer;
    }

    /**
     * @return {@code true} if portraits can be built, {@code false} if the parts are not installed
     */
    public static boolean isAvailable() {
        return getCatalog().isComplete();
    }

    /**
     * @param category a portrait category
     * @param filename a portrait file name
     *
     * @return the recipe they stand for, or {@code null} if this is a picture from a file
     */
    public static @Nullable PortraitRecipe getRecipe(@Nullable String category, @Nullable String filename) {
        return CATEGORY.equals(category) ? PortraitRecipe.parse(filename) : null;
    }

    /**
     * @param recipe the parts to use
     *
     * @return a portrait that shows the finished picture wherever portraits are shown
     */
    public static Portrait toPortrait(PortraitRecipe recipe) {
        return new Portrait(CATEGORY, recipe.toCode());
    }

    /**
     * Rolls a new face.
     *
     * @param subject what is known about the person
     *
     * @return the new portrait, or {@code null} if the parts are not installed
     */
    public static @Nullable Portrait createRandom(PortraitSubject subject) {
        PortraitPartCatalog parts = getCatalog();
        if (!parts.isComplete()) {
            LOGGER.debug("[PortraitBuilder] No random portrait: the portrait parts are not installed");
            return null;
        }
        PortraitRecipe recipe = new PortraitRandomizer(parts, new Random()).roll(subject);
        LOGGER.debug("[PortraitBuilder] Rolled {} for {}", recipe.toCode(), subject);
        return toPortrait(recipe);
    }

    /**
     * @param portrait a portrait, or {@code null}
     *
     * @return {@code true} if it is put together from parts, {@code false} if it is a picture from a file or missing
     */
    public static boolean isBuilt(@Nullable Portrait portrait) {
        return (portrait != null) && (getRecipe(portrait.getCategory(), portrait.getFilename()) != null);
    }

    /**
     * Dresses the person in a portrait for a job. The face and hair stay as they are, and so do clothes and a
     * background that already suit the job. A hat that people with that job do not wear is taken off.
     *
     * @param portrait the portrait as it is now
     * @param role     the job to dress for
     *
     * @return the changed portrait, or the same object if it is not a built one, already suits the job, or cannot be
     *       changed because the parts are not installed
     */
    public static Portrait dressForRole(Portrait portrait, PortraitRole role) {
        PortraitRecipe recipe = getRecipe(portrait.getCategory(), portrait.getFilename());
        PortraitPartCatalog parts = getCatalog();
        if ((recipe == null) || !parts.isComplete()) {
            return portrait;
        }
        PortraitPartCatalog.Uniform uniform = parts.findUniform(recipe.uniform());
        boolean uniformSuits = (uniform != null) && uniform.roles().contains(role);
        PortraitPartCatalog.Background background = parts.findBackground(recipe.background());
        boolean backgroundSuits = (background != null) && background.roles().contains(role);
        boolean hatSuits = recipe.hat().suits(role);
        if (uniformSuits && backgroundSuits && hatSuits) {
            return portrait;
        }
        PortraitRecipe outfit = new PortraitRandomizer(parts, new Random()).changeOutfit(recipe, role);
        PortraitRecipe dressed = recipe.withOutfit(uniformSuits ? recipe.uniform() : outfit.uniform(),
              backgroundSuits ? recipe.background() : outfit.background());
        if (!hatSuits) {
            dressed = dressed.withHat(PortraitHat.NONE);
        }
        LOGGER.debug("[PortraitBuilder] Dressed {} for {}: {}", recipe.toCode(), role, dressed.toCode());
        return toPortrait(dressed);
    }

    /**
     * Shows the person in a portrait at another age. Their face, hair and clothes stay their own.
     *
     * @param portrait the portrait as it is now
     * @param years    the person's age in years
     *
     * @return the changed portrait, or the same object if it is not a built one or already shows that age
     */
    public static Portrait ageTo(Portrait portrait, int years) {
        PortraitRecipe recipe = getRecipe(portrait.getCategory(), portrait.getFilename());
        if ((recipe == null) || Objects.equals(recipe.age(), years)) {
            return portrait;
        }
        LOGGER.debug("[PortraitBuilder] {} is now {} years old, was {}", recipe.toCode(), years, recipe.age());
        return toPortrait(recipe.withAge(years));
    }

    /**
     * Shows a change in someone's implants. Only what changed is added or taken away, so implants that were chosen by
     * hand stay. The person stays the same, but a lens in place of an eye takes off their glasses.
     *
     * @param portrait the portrait as it is now
     * @param before   the kinds of implants the person had
     * @param after    the kinds of implants the person has now
     *
     * @return the changed portrait, or the same object if it is not a built one, already shows the change, or cannot be
     *       changed because the parts are not installed
     */
    public static Portrait changeImplants(Portrait portrait, Set<PortraitImplantKind> before,
          Set<PortraitImplantKind> after) {
        PortraitRecipe recipe = getRecipe(portrait.getCategory(), portrait.getFilename());
        if ((recipe == null) || before.equals(after)) {
            return portrait;
        }
        PortraitPartCatalog parts = getCatalog();
        if (!parts.isComplete()) {
            return portrait;
        }
        PortraitImplants implants = recipe.marks().implants();
        for (PortraitImplantKind kind : before) {
            if (!after.contains(kind)) {
                implants = implants.withoutKind(kind);
            }
        }
        Set<PortraitImplantKind> gained = new HashSet<>(after);
        gained.removeAll(before);
        PortraitRecipe changed = new PortraitRandomizer(parts, new Random())
              .fitImplants(recipe.withMarks(recipe.marks().withImplants(implants)), gained);
        LOGGER.debug("[PortraitBuilder] Implants went from {} to {}: {} is now {}", before, after, recipe.toCode(),
              changed.toCode());
        return changed.equals(recipe) ? portrait : toPortrait(changed);
    }

    /**
     * Builds pictures in the background, so that a long list of people does not have to wait for them when it is first
     * shown. Stops when the memory for finished pictures is full.
     *
     * @param portraits the portraits that will be shown, most important first; those that are not built are skipped
     */
    public static void prepare(Collection<Portrait> portraits) {
        prepare(portraits, () -> {});
    }

    /**
     * Builds pictures in the background, like {@link #prepare(Collection)}, and says when they are done. Until then,
     * {@link #isInPreparation(Portrait)} tells which ones to wait for.
     *
     * @param portraits  the portraits that will be shown, most important first; those that are not built, already
     *                   finished or already being prepared are skipped
     * @param onFinished called from the background thread when all of them are done; not called if there is nothing to
     *                   do
     */
    public static void prepare(Collection<Portrait> portraits, Runnable onFinished) {
        if (!isAvailable()) {
            return;
        }
        List<PortraitRecipe> recipes = new ArrayList<>();
        for (Portrait portrait : portraits) {
            PortraitRecipe recipe = getRecipe(portrait.getCategory(), portrait.getFilename());
            if ((recipe != null) && (recipes.size() < MAXIMUM_CACHED_PORTRAITS)
                  && (findFinished(recipe.toCode()) == null) && startPreparing(recipe)) {
                recipes.add(recipe);
            }
        }
        if (recipes.isEmpty()) {
            return;
        }
        Thread worker = new Thread(() -> {
            long start = System.currentTimeMillis();
            try {
                for (PortraitRecipe recipe : recipes) {
                    getImage(recipe);
                    stopPreparing(recipe);
                }
            } finally {
                recipes.forEach(BuiltPortraits::stopPreparing);
            }
            LOGGER.debug("[PortraitBuilder] Prepared {} portraits in {} ms", recipes.size(),
                  System.currentTimeMillis() - start);
            onFinished.run();
        }, "Portrait preparation");
        worker.setDaemon(true);
        worker.setPriority(Thread.MIN_PRIORITY);
        worker.start();
    }

    /**
     * @param portrait a portrait
     *
     * @return {@code true} if its picture is being built in the background, so that asking for it now would only build
     *       it a second time
     */
    public static boolean isInPreparation(Portrait portrait) {
        PortraitRecipe recipe = getRecipe(portrait.getCategory(), portrait.getFilename());
        if (recipe == null) {
            return false;
        }
        synchronized (IN_PREPARATION) {
            return IN_PREPARATION.contains(recipe.toCode());
        }
    }

    /** @return {@code false} if the picture is already being prepared */
    private static boolean startPreparing(PortraitRecipe recipe) {
        synchronized (IN_PREPARATION) {
            return IN_PREPARATION.add(recipe.toCode());
        }
    }

    private static void stopPreparing(PortraitRecipe recipe) {
        synchronized (IN_PREPARATION) {
            IN_PREPARATION.remove(recipe.toCode());
        }
    }

    private static @Nullable BufferedImage findFinished(String code) {
        synchronized (FINISHED) {
            SoftReference<BufferedImage> reference = FINISHED.get(code);
            return (reference == null) ? null : reference.get();
        }
    }

    /**
     * Builds the picture for a recipe, or returns it from memory if it was built recently.
     *
     * @param recipe the parts to use
     *
     * @return the finished picture, or {@code null} if it cannot be built
     */
    public static @Nullable BufferedImage getImage(PortraitRecipe recipe) {
        if (!isAvailable()) {
            return null;
        }
        String code = recipe.toCode();
        BufferedImage finished = findFinished(code);
        if (finished != null) {
            return finished;
        }
        BufferedImage image = buildImage(recipe);
        if (image != null) {
            synchronized (FINISHED) {
                FINISHED.put(code, new SoftReference<>(image));
            }
        }
        return image;
    }

    /**
     * Builds the picture for a recipe without keeping it in memory. Meant for previews that are shown once.
     *
     * @param recipe the parts to use
     *
     * @return the finished picture, or {@code null} if it cannot be built
     */
    public static @Nullable BufferedImage buildImage(PortraitRecipe recipe) {
        if (!isAvailable()) {
            return null;
        }
        try {
            return getComposer().compose(recipe);
        } catch (Exception exception) {
            LOGGER.error(exception, "[PortraitBuilder] Could not build portrait {}", recipe.toCode());
            return null;
        }
    }
}
