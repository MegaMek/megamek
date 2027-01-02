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

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import jakarta.annotation.Nullable;
import megamek.logging.MMLogger;

/**
 * The portrait parts that are installed, read from the tables in the portrait parts folder. The pictures themselves are
 * only loaded when a portrait is built.
 */
public final class PortraitPartCatalog {
    private static final MMLogger LOGGER = MMLogger.create(PortraitPartCatalog.class);

    static final String ASIAN_ROW = "asian";
    private static final String FACIAL_HAIR_TABLE = "facial_hair.csv";
    private static final String GLASSES_TABLE = "glasses.csv";
    private static final String HATS_TABLE = "hats.csv";
    private static final String MARKS_TABLE = "marks.csv";
    private static final String LIKENESS_TABLE = "likeness.csv";
    /** The older version of a head has the name of that head with this at the end. */
    private static final String OLDER_VERSION = "-old";

    /**
     * A head. Its color and hair odds follow from its skin and ancestry.
     *
     * @param name     the name of the part
     * @param isFemale {@code true} for a female head
     * @param age      the age it was made to look
     * @param skin     the skin tone
     * @param ancestry the mix of features
     * @param shape    the outline of the face; oval, which suits every hairstyle, if the table does not say
     */
    public record Head(String name, boolean isFemale, PortraitAge age, PortraitSkin skin, PortraitAncestry ancestry,
          PortraitFaceShape shape) {}

    /**
     * A hairstyle, cut to fit either the female or the male heads.
     *
     * @param name         the name of the part
     * @param isFemale     {@code true} if it fits the female heads
     * @param label        the name shown to the player
     * @param asianOdds    how often it is rolled for Asian features
     * @param europeanOdds how often it is rolled for European features
     * @param africanOdds  how often it is rolled for African features
     * @param shapeFit     how well it suits each face shape: 1 is neutral, more is rolled more often. A shape that is
     *                     not listed is neutral
     */
    public record Hairstyle(String name, boolean isFemale, String label, double asianOdds, double europeanOdds,
          double africanOdds, Map<PortraitFaceShape, Double> shapeFit) {

        /**
         * @param shape the outline of a face
         *
         * @return how well this hairstyle suits it, where 1 is neutral
         */
        double fitFor(PortraitFaceShape shape) {
            return shapeFit.getOrDefault(shape, 1.0);
        }
    }

    /**
     * A uniform, with the way the person in it holds their head.
     *
     * @param name        the name of the part
     * @param roles       the jobs it suits
     * @param headTurn    how far the head is turned, in degrees
     * @param shiftX      how far to move the head right, in pixels
     * @param shiftY      how far to move the head down, in pixels
     * @param widthScale  how much to stretch the head sideways
     * @param heightScale how much to stretch the head up and down
     */
    public record Uniform(String name, Set<PortraitRole> roles, int headTurn, int shiftX, int shiftY,
          double widthScale, double heightScale) {}

    /**
     * A background.
     *
     * @param name  the name of the part
     * @param roles the jobs it suits
     */
    public record Background(String name, Set<PortraitRole> roles) {}

    /**
     * How often a pair of glasses is rolled.
     *
     * @param odds     how popular it is
     * @param shapeFit how well it suits each face shape: 1 is neutral
     */
    private record Frame(double odds, Map<PortraitFaceShape, Double> shapeFit) {}

    private final File directory;
    private final List<Head> heads = new ArrayList<>();
    private final List<Hairstyle> hairstyles = new ArrayList<>();
    private final List<Uniform> uniforms = new ArrayList<>();
    private final List<Background> backgrounds = new ArrayList<>();
    private final Map<String, double[]> hairColorOdds = new HashMap<>();
    private final Map<String, double[]> eyeColorOdds = new HashMap<>();
    private final Map<Integer, PortraitAncestry> nameOrigins = new HashMap<>();
    private final Map<String, Map<PortraitFaceShape, Double>> facialHairFit = new HashMap<>();
    private final Map<PortraitGlasses, Frame> frames = new EnumMap<>(PortraitGlasses.class);
    private final Set<PortraitHat> hats = EnumSet.noneOf(PortraitHat.class);
    /** How often each mark is rolled, by the name of the part. */
    private final Map<String, Double> markOdds = new HashMap<>();
    /** The features of each head compared to the average for its sex, by the name of the head. */
    private final Map<String, double[]> features = new HashMap<>();
    private final boolean isComplete;

    PortraitPartCatalog(File directory) {
        this.directory = directory;
        boolean isLoaded = false;
        if (new File(directory, "heads.csv").isFile()) {
            try {
                load();
                isLoaded = !heads.isEmpty() && !hairstyles.isEmpty() && !uniforms.isEmpty() && !backgrounds.isEmpty();
            } catch (IOException | RuntimeException exception) {
                LOGGER.error(exception, "[PortraitBuilder] Could not read the portrait parts in {}", directory);
            }
        } else {
            LOGGER.info("[PortraitBuilder] No portrait parts installed in {}", directory);
        }
        isComplete = isLoaded;
        if (isLoaded) {
            LOGGER.info("[PortraitBuilder] Portrait parts: {} heads, {} hairstyles, {} uniforms, {} backgrounds",
                  heads.size(), hairstyles.size(), uniforms.size(), backgrounds.size());
        }
    }

    /**
     * @return {@code true} if there is at least one of every part a portrait needs
     */
    public boolean isComplete() {
        return isComplete;
    }

    public List<Head> heads() {
        return List.copyOf(heads);
    }

    /**
     * @return the heads to choose a person from: all of them, except those that are the older version of another head,
     *       which are reached by giving the person an age
     */
    public List<Head> people() {
        List<Head> people = new ArrayList<>();
        for (Head head : heads) {
            boolean isOlderVersion = head.name().endsWith(OLDER_VERSION)
                  && (findHead(head.name().substring(0, head.name().length() - OLDER_VERSION.length())) != null);
            if (!isOlderVersion) {
                people.add(head);
            }
        }
        return people;
    }

    /**
     * @param head a head
     *
     * @return the same person when they are old, or {@code null} if this head cannot age
     */
    @Nullable Head olderVersionOf(Head head) {
        return findHead(head.name() + OLDER_VERSION);
    }

    public List<Hairstyle> hairstyles() {
        return List.copyOf(hairstyles);
    }

    public List<Uniform> uniforms() {
        return List.copyOf(uniforms);
    }

    public List<Background> backgrounds() {
        return List.copyOf(backgrounds);
    }

    File directory() {
        return directory;
    }

    /**
     * @param head a head
     *
     * @return how its features differ from the average head of the same sex, in the order {@link PortraitFamily} reads
     *         them, or {@code null} if the parts are from before heads were measured
     */
    @Nullable double[] featuresOf(Head head) {
        String name = head.name();
        return features.get(name.endsWith(OLDER_VERSION) ? name.substring(0, name.length() - OLDER_VERSION.length())
              : name);
    }

    double[] hairColorOdds(String row) {
        return hairColorOdds.get(row);
    }

    double[] eyeColorOdds(String row) {
        return eyeColorOdds.get(row);
    }

    /**
     * @param facialHair a beard or a moustache
     * @param shape      the outline of a face
     *
     * @return how well the two go together: 1 is neutral, more is rolled more often
     */
    double facialHairFit(Enum<?> facialHair, PortraitFaceShape shape) {
        String row = facialHair.name().toLowerCase(Locale.ROOT);
        return facialHairFit.getOrDefault(row, Map.of()).getOrDefault(shape, 1.0);
    }

    /**
     * @return {@code true} if there are glasses to choose from, {@code false} if the parts are from before there were any
     */
    public boolean hasGlasses() {
        return !frames.isEmpty();
    }

    /**
     * @param glasses a pair of glasses
     *
     * @return {@code true} if it is installed; wearing none is always possible
     */
    public boolean hasGlasses(PortraitGlasses glasses) {
        return (glasses == PortraitGlasses.NONE) || frames.containsKey(glasses);
    }

    /**
     * @param glasses a pair of glasses
     * @param shape   the outline of a face
     *
     * @return how often people with such a face pick it, or 0 if it is not installed
     */
    double glassesOdds(PortraitGlasses glasses, PortraitFaceShape shape) {
        Frame frame = frames.get(glasses);
        return (frame == null) ? 0 : (frame.odds() * frame.shapeFit().getOrDefault(shape, 1.0));
    }

    /**
     * @return {@code true} if there are hats to choose from, {@code false} if the parts are from before there were any
     */
    public boolean hasHats() {
        return !hats.isEmpty();
    }

    /**
     * @param hat a hat
     *
     * @return {@code true} if it is installed; wearing none is always possible
     */
    public boolean hasHat(PortraitHat hat) {
        return (hat == PortraitHat.NONE) || hats.contains(hat);
    }

    /**
     * @return {@code true} if there are scars and tattoos to choose from, {@code false} if the parts are from before
     *       there were any
     */
    public boolean hasMarks() {
        return !markOdds.isEmpty();
    }

    /**
     * @param scar a scar or healed burn
     *
     * @return {@code true} if it is installed; having none is always possible
     */
    public boolean hasScar(PortraitScar scar) {
        return (scar == PortraitScar.NONE) || markOdds.containsKey(scar.part());
    }

    /**
     * @param tattoo a tattoo
     *
     * @return {@code true} if it is installed; having none is always possible
     */
    public boolean hasTattoo(PortraitTattoo tattoo) {
        return (tattoo == PortraitTattoo.NONE) || markOdds.containsKey(tattoo.part());
    }

    /**
     * @return {@code true} if there are implants to choose from, {@code false} if the parts are from before there were
     *       any
     */
    public boolean hasImplants() {
        for (PortraitImplant implant : PortraitImplant.values()) {
            if (hasImplant(implant)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param implant an implant
     *
     * @return {@code true} if it is installed
     */
    public boolean hasImplant(PortraitImplant implant) {
        return markOdds.containsKey(implant.part());
    }

    /**
     * @param part the name of a scar, a tattoo or a kind of freckles
     *
     * @return how often it is rolled compared to the others of its kind, or 0 if it is not installed
     */
    double markOdds(String part) {
        return markOdds.getOrDefault(part, 0.0);
    }

    private PortraitMarks withInstalledMarks(PortraitMarks marks) {
        PortraitMarks installed = marks;
        if (!hasScar(marks.scar())) {
            installed = installed.withScar(PortraitScar.NONE);
        }
        if (!hasTattoo(marks.tattoo())) {
            installed = installed.withTattoo(PortraitTattoo.NONE, marks.ink());
        }
        if ((marks.freckles() != PortraitFreckles.NONE) && !markOdds.containsKey(marks.freckles().part())) {
            installed = installed.withFreckles(PortraitFreckles.NONE);
        }
        for (PortraitImplant implant : marks.implants().worn()) {
            if (!hasImplant(implant)) {
                installed = installed.withImplants(installed.implants().without(implant));
            }
        }
        return installed;
    }

    /**
     * @param ethnicCode a code from the historical ethnicity list the random names use
     *
     * @return the mix of features that goes with names of that origin, or {@code null} if the origin is not listed
     */
    public @Nullable PortraitAncestry ancestryOfNames(int ethnicCode) {
        return nameOrigins.get(ethnicCode);
    }

    /**
     * Swaps any part that is not installed for one that is, so that a code from another version still gives a whole
     * person.
     *
     * @param recipe the recipe to check
     *
     * @return the recipe itself if every part is installed, otherwise the nearest one that can be built
     */
    public PortraitRecipe withInstalledParts(PortraitRecipe recipe) {
        Head head = findHead(recipe.head());
        if (head == null) {
            head = firstHead(recipe.head().startsWith("f"));
        }
        Hairstyle hairstyle = findHairstyle(recipe.hairstyle(), head.isFemale());
        if (hairstyle == null) {
            hairstyle = firstHairstyle(head.isFemale());
        }
        Uniform uniform = findUniform(recipe.uniform());
        if (uniform == null) {
            uniform = uniforms.getFirst();
        }
        Background background = findBackground(recipe.background());
        if (background == null) {
            background = backgrounds.getFirst();
        }
        PortraitRecipe result = new PortraitRecipe(head.name(), hairstyle.name(), recipe.hairColor(),
              recipe.eyeColor(), recipe.beard(), recipe.moustache(), recipe.lighterFacialHair(), uniform.name(),
              background.name(), hasGlasses(recipe.glasses()) ? recipe.glasses() : PortraitGlasses.NONE,
              recipe.age(), withInstalledMarks(recipe.marks()),
              hasHat(recipe.hat()) ? recipe.hat() : PortraitHat.NONE);
        if (!result.equals(recipe)) {
            LOGGER.debug("[PortraitBuilder] {} uses parts that are not installed, built as {}", recipe.toCode(),
                  result.toCode());
        }
        return result;
    }

    public @Nullable Head findHead(String name) {
        for (Head head : heads) {
            if (head.name().equals(name)) {
                return head;
            }
        }
        return null;
    }

    @Nullable Hairstyle findHairstyle(String name, boolean isFemale) {
        for (Hairstyle hairstyle : hairstyles) {
            if ((hairstyle.isFemale() == isFemale) && hairstyle.name().equals(name)) {
                return hairstyle;
            }
        }
        return null;
    }

    public @Nullable Uniform findUniform(String name) {
        for (Uniform uniform : uniforms) {
            if (uniform.name().equals(name)) {
                return uniform;
            }
        }
        return null;
    }

    @Nullable Background findBackground(String name) {
        for (Background background : backgrounds) {
            if (background.name().equals(name)) {
                return background;
            }
        }
        return null;
    }

    private Head firstHead(boolean isFemale) {
        for (Head head : heads) {
            if (head.isFemale() == isFemale) {
                return head;
            }
        }
        return heads.getFirst();
    }

    private Hairstyle firstHairstyle(boolean isFemale) {
        for (Hairstyle hairstyle : hairstyles) {
            if (hairstyle.isFemale() == isFemale) {
                return hairstyle;
            }
        }
        return hairstyles.getFirst();
    }

    private void load() throws IOException {
        for (String[] row : readTable("heads.csv")) {
            heads.add(new Head(row[0], isFemale(row[1]), PortraitAge.parse(row[2]), PortraitSkin.parse(row[3]),
                  readAncestry(row, 4), (row.length > 7) ? PortraitFaceShape.parse(row[7]) : PortraitFaceShape.OVAL));
        }
        for (String[] row : readTable("hairstyles.csv")) {
            hairstyles.add(new Hairstyle(row[0], isFemale(row[1]), row[2], Double.parseDouble(row[3]),
                  Double.parseDouble(row[4]), Double.parseDouble(row[5]), readShapeFit(row, 6)));
        }
        for (String[] row : readTable("uniforms.csv")) {
            uniforms.add(new Uniform(row[0], readRoles(row[1]), Integer.parseInt(row[2]), Integer.parseInt(row[3]),
                  Integer.parseInt(row[4]), Double.parseDouble(row[5]), Double.parseDouble(row[6])));
        }
        for (String[] row : readTable("backgrounds.csv")) {
            backgrounds.add(new Background(row[0], readRoles(row[1])));
        }
        readOdds("hair_colors.csv", hairColorOdds);
        readOdds("eye_colors.csv", eyeColorOdds);
        for (String[] row : readTable("name_origins.csv")) {
            nameOrigins.put(Integer.parseInt(row[0]), readAncestry(row, 2));
        }
        // parts from before the face shapes were added do not have this table
        if (new File(directory, FACIAL_HAIR_TABLE).isFile()) {
            for (String[] row : readTable(FACIAL_HAIR_TABLE)) {
                facialHairFit.put(row[0], readShapeFit(row, 1));
            }
        }
        // nor do parts from before there were glasses
        if (new File(directory, GLASSES_TABLE).isFile()) {
            for (String[] row : readTable(GLASSES_TABLE)) {
                readFrame(row);
            }
        }
        // nor do parts from before there were hats
        if (new File(directory, HATS_TABLE).isFile()) {
            for (String[] row : readTable(HATS_TABLE)) {
                readHat(row[0]);
            }
        }
        // nor do parts from before there were scars, tattoos and freckles
        if (new File(directory, MARKS_TABLE).isFile()) {
            for (String[] row : readTable(MARKS_TABLE)) {
                markOdds.put(row[0], Double.parseDouble(row[1]));
            }
        }
        // nor do parts from before children took after their parents
        if (new File(directory, LIKENESS_TABLE).isFile()) {
            readOdds(LIKENESS_TABLE, features);
            features.values().removeIf(measured -> measured.length != PortraitFamily.FEATURES);
        }
    }

    private void readFrame(String[] row) {
        for (PortraitGlasses glasses : PortraitGlasses.values()) {
            if ((glasses != PortraitGlasses.NONE) && glasses.part().equals(row[0])) {
                frames.put(glasses, new Frame(Double.parseDouble(row[1]), readShapeFit(row, 2)));
                return;
            }
        }
        LOGGER.warn("[PortraitBuilder] Unknown glasses {} in the portrait part tables", row[0]);
    }

    private void readHat(String name) {
        for (PortraitHat hat : PortraitHat.values()) {
            if ((hat != PortraitHat.NONE) && hat.part().equals(name)) {
                hats.add(hat);
                return;
            }
        }
        LOGGER.warn("[PortraitBuilder] Unknown hat {} in the portrait part tables", name);
    }

    private void readOdds(String filename, Map<String, double[]> table) throws IOException {
        for (String[] row : readTable(filename)) {
            double[] odds = new double[row.length - 1];
            for (int i = 0; i < odds.length; i++) {
                odds[i] = Double.parseDouble(row[i + 1]);
            }
            table.put(row[0], odds);
        }
    }

    /** Reads a table without its header line. */
    private List<String[]> readTable(String filename) throws IOException {
        List<String> lines = Files.readAllLines(new File(directory, filename).toPath(), StandardCharsets.UTF_8);
        List<String[]> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            if (!lines.get(i).isBlank()) {
                rows.add(lines.get(i).trim().split(","));
            }
        }
        return rows;
    }

    private static boolean isFemale(String text) {
        return "female".equals(text);
    }

    private static PortraitAncestry readAncestry(String[] row, int column) {
        return new PortraitAncestry(Double.parseDouble(row[column]),
              Double.parseDouble(row[column + 1]),
              Double.parseDouble(row[column + 2]));
    }

    /** Reads one column for each face shape. Tables from before the shapes were added do not have them. */
    private static Map<PortraitFaceShape, Double> readShapeFit(String[] row, int column) {
        Map<PortraitFaceShape, Double> shapeFit = new EnumMap<>(PortraitFaceShape.class);
        for (PortraitFaceShape shape : PortraitFaceShape.values()) {
            int shapeColumn = column + shape.ordinal();
            if (shapeColumn < row.length) {
                shapeFit.put(shape, Double.parseDouble(row[shapeColumn]));
            }
        }
        return shapeFit;
    }

    private static Set<PortraitRole> readRoles(String text) {
        Set<PortraitRole> roles = EnumSet.noneOf(PortraitRole.class);
        for (String label : text.split(";")) {
            PortraitRole role = PortraitRole.fromLabel(label);
            if (role == null) {
                LOGGER.warn("[PortraitBuilder] Unknown role {} in the portrait part tables", label);
            } else {
                roles.add(role);
            }
        }
        return roles;
    }
}
