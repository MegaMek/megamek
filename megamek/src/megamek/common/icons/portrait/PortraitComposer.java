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
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import javax.imageio.ImageIO;

import jakarta.annotation.Nullable;
import megamek.common.icons.portrait.PortraitPartCatalog.Head;
import megamek.common.icons.portrait.PortraitPartCatalog.Uniform;
import megamek.logging.MMLogger;

/**
 * Stacks the parts of a {@link PortraitRecipe} into a finished picture. Drawing order: background, hair behind the
 * head, head, freckles, tattoo, scar, eyes, eyebrows, beard, moustache, shadow of the hair, arms of the
 * glasses, hair, front of the glasses, uniform, and the strip along the bottom edge.
 *
 * <p>Hair, eye and eyebrow pictures are grey and are tinted here. Heads are drawn at five angles; the one nearest to the
 * way the uniform holds its head is used, then moved and scaled about the chin to fit the collar.</p>
 *
 * <p>Most heads come in a younger and an older version with the same outline. In the years between, the two are
 * mixed, so a face changes a little at a time.</p>
 */
final class PortraitComposer {
    private static final MMLogger LOGGER = MMLogger.create(PortraitComposer.class);

    static final int WIDTH = 256;
    static final int HEIGHT = 320;
    private static final int PIXELS = WIDTH * HEIGHT;
    /** Parts that cover less than this are not worth coloring. */
    static final float VISIBLE = .004f;

    private static final int[] HEAD_ANGLES = { 0, 6, 15, 26 };

    private static final int CHIN_X = 128;
    private static final int CHIN_Y = 231;
    private static final double CHIN_SHIFT_PER_DEGREE = 1.6;

    /** Tall hair lowers the whole person, by this much at most, so that this gap is left above it. */
    private static final int MAXIMUM_DROP = 40;
    /** Hats are taller than hair, so they may lower the person further. */
    private static final int MAXIMUM_DROP_FOR_HAT = 60;
    /** A wider gap beside the head is not a gap, for example under an afro. */
    private static final int WIDEST_HAIR_GAP = 11;
    /** Hair this far inside the edge of the head does not slide. */
    private static final float SLIDE_FADES_WITHIN = 22;
    /** Gaps lower down are real ones, for example between a ponytail and the jaw. */
    private static final int LOWEST_FOREHEAD_ROW = 142;
    /** Every portrait gets the same grain, so that drawing one again gives the same picture. */
    private static final long GRAIN_SEED = 11;
    private static final int GAP_ABOVE_HAIR = 7;

    private static final float TINT_GAIN = 2.1f;
    private static final float TINT_SHINE = .10f;

    private static final int STRIP_TOP = 295;
    private static final int STRIP_BOTTOM = 315;
    private static final int STRIP_STEPS = 40;

    private static final String STUBBLE = "stubble";
    private static final String MARK_FOLDER = "mark";

    /** Pale, glowing eyes. Far brighter than any real eye color, so that they seem lit from within. */
    private static final float[] PALE_EYES = { .99f, 1.14f, 1.20f };

    /**
     * The implants in one face.
     *
     * @param picture  the implants, before they are moved to fit a uniform
     * @param hairless how much of each pixel is metal, where no hair grows
     */
    private record FaceImplants(PortraitLayer picture, float[] hairless) {}

    /**
     * The hat one person wears.
     *
     * @param picture  the hat and the shadow it casts on the face
     * @param hairMask its coverage says where hair can still be seen: not above the hat's lower edge, nor on the forehead
     */
    private record WornHat(PortraitLayer picture, PortraitLayer hairMask) {}

    /** Where the parts of one person go. */
    private record Placement(double shiftX, double shiftY, double scaleX, double scaleY, double chinX, double chinY) {
        Placement lowerBy(int pixels) {
            return new Placement(shiftX, shiftY + pixels, scaleX, scaleY, chinX, chinY + pixels);
        }
    }

    private final PortraitPartCatalog catalog;
    private float[][] stripCurves;

    PortraitComposer(PortraitPartCatalog catalog) {
        this.catalog = catalog;
    }

    /**
     * Builds a portrait.
     *
     * @param wanted the parts to use; parts that are not installed are swapped for others
     *
     * @return the finished picture, 256 by 320 pixels
     *
     * @throws IOException if a picture cannot be read
     */
    BufferedImage compose(PortraitRecipe wanted) throws IOException {
        PortraitRecipe recipe = catalog.withInstalledParts(wanted);
        Uniform uniform = catalog.findUniform(recipe.uniform());
        Head head = catalog.findHead(recipe.head());
        String angle = "_" + nearestAngle(uniform.headTurn());
        String hairName = (head.isFemale() ? "f-" : "m-") + recipe.hairstyle();

        PortraitLayer hairPart = load("hair", hairName + "-front" + angle);
        Placement upright = new Placement(uniform.shiftX(), uniform.shiftY(), uniform.widthScale(),
              uniform.heightScale(), CHIN_X + uniform.shiftX() + (CHIN_SHIFT_PER_DEGREE * uniform.headTurn()),
              CHIN_Y + uniform.shiftY());
        WornHat hat = loadHat(recipe, head, angle);
        int drop = (hat == null) ? dropForTallPart(hairPart, upright, MAXIMUM_DROP)
              : dropForTallPart(hat.picture(), upright, MAXIMUM_DROP_FOR_HAT);
        Placement placement = upright.lowerBy(drop);

        PortraitYouth youth = loadYouth(recipe, head, angle);

        float greyShare = PortraitAging.greyShare(head, recipe);
        PortraitLayer portrait = copyOf(load("background", recipe.background()));

        File hairBehind = partFile("hair", hairName + "-back" + angle);
        if (hairBehind.isFile()) {
            PortraitLayer hairBack = place(load(hairBehind), placement);
            PortraitGreying.color(hairBack, PortraitGreying.Place.HEAD, greyShare, recipe.hairColor()::hairTint);
            keepHairUnderHat(hairBack, hat, placement);
            drawOver(portrait, hairBack);
        }

        PortraitLayer bareHead = loadForAge("head", head, angle, recipe);
        PortraitMarkPainter markPainter = createMarkPainter(recipe, head, angle);
        FaceImplants implants = (markPainter == null) ? null : createImplants(markPainter, bareHead, recipe, head, angle);
        if (markPainter != null) {
            paintMarks(markPainter, bareHead, recipe, head);
        }
        File scar = (markPainter == null) ? null : scarFile(recipe, head);
        PortraitLayer face = placeOnFace(bareHead, placement, youth);
        paintOnFace(face, placeOnFace(loadForAge("iris", head, angle, recipe), placement, youth),
              recipe.marks().implants().has(PortraitImplant.PALE_EYES) ? PALE_EYES : recipe.eyeColor().tint());
        if (implants != null) {
            drawOver(face, placeOnFace(implants.picture(), placement, youth));
        }
        PortraitLayer brows = loadForAge("brow", head, angle, recipe);
        if (scar != null) {
            markPainter.removeHair(brows, scar);
        }
        removeHairUnder(brows, implants);
        PortraitLayer placedBrows = placeOnFace(brows, placement, youth);
        PortraitGreying.color(placedBrows, PortraitGreying.Place.FACE, greyShare, recipe.hairColor()::browTint);
        drawOver(face, placedBrows);
        addFacialHair(face, recipe, head, angle, placement, youth, markPainter, implants);

        PortraitLayer hair = place(hairPart, placement);
        PortraitGreying.color(hair, PortraitGreying.Place.HEAD, greyShare, recipe.hairColor()::hairTint);
        keepHairUnderHat(hair, hat, placement);
        closeGapBesideHead(hair, face);
        shadeFaceUnderHair(face, hair);

        File lining = partFile("uniform", uniform.name() + "-lining");
        if (lining.isFile()) {
            drawOver(portrait, moveDown(load(lining), drop));
        }
        drawOver(portrait, face);
        String glasses = "-" + recipe.glasses().part() + angle;
        boolean wearsGlasses = (recipe.glasses() != PortraitGlasses.NONE)
              && partFile("glasses", head.name() + glasses).isFile();
        PortraitLayer glassesPart = wearsGlasses ? loadForAge("glasses", head, glasses, recipe) : null;
        if (wearsGlasses) {
            drawOver(portrait, placeOnFace(rowsOf(glassesPart, HEIGHT, HEIGHT), placement, youth));
        }
        drawOver(portrait, hair);
        if (wearsGlasses) {
            drawOver(portrait, placeOnFace(rowsOf(glassesPart, 0, HEIGHT), placement, youth));
        }
        if ((hat != null) && !recipe.hat().isWornOverUniform()) {
            drawOver(portrait, place(hat.picture(), placement));
        }
        PortraitLayer wornUniform = moveDown(load("uniform", uniform.name()), drop);
        PortraitLayer helmet = ((hat != null) && recipe.hat().isWornOverUniform())
              ? place(hat.picture(), placement) : null;
        if (helmet != null) {
            keepUniformUnderHelmet(wornUniform, helmet);
        }
        shadeNeck(portrait, face, wornUniform);
        drawOver(portrait, wornUniform);
        if (helmet != null) {
            drawOver(portrait, helmet);
        }
        addFilmFinish(portrait);
        stampStrip(portrait);
        return portrait.toOpaqueImage();
    }

    /** @return how this person's face differs from the grown one, or {@code null} if they are grown up */
    private @Nullable PortraitYouth loadYouth(PortraitRecipe recipe, Head head, String angle) throws IOException {
        float share = PortraitAging.teenageShare(recipe.age());
        File shape = partFile("young", head.name() + angle);
        return ((share > 0) && shape.isFile()) ? new PortraitYouth(load(shape), share) : null;
    }

    /** @return the hat this person wears, or {@code null} if there is none or none fits this head */
    private @Nullable WornHat loadHat(PortraitRecipe recipe, Head head, String angle) throws IOException {
        if (recipe.hat() == PortraitHat.NONE) {
            return null;
        }
        // both versions of a head have the same outline, so they share their hats
        File file = partFile("hat", head.name() + "-" + recipe.hat().part() + angle);
        if (!file.isFile()) {
            LOGGER.debug("[PortraitBuilder] {} has no picture of the hat {}", head.name(), recipe.hat());
            return null;
        }
        // hats come as one picture with the hair mask below the hat
        PortraitLayer both = load(file);
        int height = both.height / 2;
        PortraitLayer hairMask = recipe.hat().hidesAllHair() ? new PortraitLayer(both.width, height)
              : rowsOf(both, height, height);
        return new WornHat(rowsOf(both, 0, height), hairMask);
    }

    /** Takes away what would show of the uniform inside the collar of a helmet that rests on the shoulders. */
    private static void keepUniformUnderHelmet(PortraitLayer uniform, PortraitLayer helmet) {
        for (int x = 0; x < uniform.width; x++) {
            float solidBelow = 0;
            for (int y = uniform.height - 1; y >= 0; y--) {
                int index = (y * uniform.width) + x;
                solidBelow = Math.max(solidBelow, helmet.alpha()[index]);
                for (float[] channel : uniform.channels) {
                    channel[index] *= 1 - solidBelow;
                }
            }
        }
    }

    private static void keepHairUnderHat(PortraitLayer hair, @Nullable WornHat hat, Placement placement) {
        if (hat == null) {
            return;
        }
        float[] shown = place(hat.hairMask(), placement).alpha();
        for (float[] channel : hair.channels) {
            for (int index = 0; index < channel.length; index++) {
                channel[index] *= shown[index];
            }
        }
    }

    /** @return what puts marks on this head, or {@code null} if there are no marks or none can be put on it */
    private @Nullable PortraitMarkPainter createMarkPainter(PortraitRecipe recipe, Head head, String angle)
          throws IOException {
        if (recipe.marks().equals(PortraitMarks.NONE)) {
            return null;
        }
        // both versions of a head have the same outline, so they share a map
        File faceMap = partFile("facemap", head.name() + angle);
        return faceMap.isFile() ? new PortraitMarkPainter(faceMap) : null;
    }

    private void paintMarks(PortraitMarkPainter painter, PortraitLayer face, PortraitRecipe recipe, Head head)
          throws IOException {
        PortraitMarks marks = recipe.marks();
        File freckles = partFile(MARK_FOLDER, marks.freckles().part());
        if ((marks.freckles() != PortraitFreckles.NONE) && freckles.isFile()) {
            painter.paintSkinMark(face, freckles);
        }
        File tattoo = partFile(MARK_FOLDER, marks.tattoo().part());
        if ((marks.tattoo() != PortraitTattoo.NONE) && tattoo.isFile()) {
            painter.paintTattoo(face, tattoo, marks.ink(), PortraitAging.olderShare(head, recipe.age()));
        }
        File scar = scarFile(recipe, head);
        if (scar != null) {
            painter.paintSkinMark(face, scar);
        }
    }

    /**
     * Draws all implants of a person but the pale eyes, which are only a color.
     *
     * @param bareHead the head before it gets any marks, so that a scar does not cast a shadow on metal
     *
     * @return the implants, or {@code null} if there are none to draw
     */
    private @Nullable FaceImplants createImplants(PortraitMarkPainter painter, PortraitLayer bareHead,
          PortraitRecipe recipe, Head head, String angle) throws IOException {
        if (recipe.marks().implants().isEmpty()) {
            return null;
        }
        float[] shades = painter.findShades(bareHead);
        File eyeMap = partFile("eyemap", head.name() + angle);
        PortraitLayer picture = new PortraitLayer(bareHead.width, bareHead.height);
        float[] hairless = new float[picture.alpha().length];
        for (PortraitImplant implant : recipe.marks().implants().worn()) {
            File flatPicture = partFile(MARK_FOLDER, implant.part());
            if (!flatPicture.isFile()) {
                continue;
            }
            float[] alphaBefore = picture.alpha().clone();
            painter.addImplant(picture, implant.glows() ? null : shades, flatPicture,
                  (implant.replacesEye() && eyeMap.isFile()) ? eyeMap : null);
            if (implant.stopsHair()) {
                addMetal(hairless, alphaBefore, picture.alpha());
            }
        }
        return new FaceImplants(picture, hairless);
    }

    /** Adds what one more implant covers, worked out from the coverage of all implants before and after it. */
    private static void addMetal(float[] hairless, float[] alphaBefore, float[] alphaAfter) {
        for (int index = 0; index < hairless.length; index++) {
            if (alphaBefore[index] < 1) {
                float uncovered = (1 - alphaAfter[index]) / (1 - alphaBefore[index]);
                hairless[index] = 1 - ((1 - hairless[index]) * uncovered);
            }
        }
    }

    /** Takes away the eyebrows and the facial hair where there is metal. */
    private static void removeHairUnder(PortraitLayer hair, @Nullable FaceImplants implants) {
        if ((implants == null) || (hair.width != implants.picture().width)) {
            return;
        }
        int pixels = Math.min(hair.alpha().length, implants.hairless().length);
        for (float[] channel : hair.channels) {
            for (int index = 0; index < pixels; index++) {
                channel[index] *= 1 - implants.hairless()[index];
            }
        }
    }

    /** @return the picture of the scar, which differs for dark skin, or {@code null} if there is none */
    private @Nullable File scarFile(PortraitRecipe recipe, Head head) {
        PortraitScar scar = recipe.marks().scar();
        if (scar == PortraitScar.NONE) {
            return null;
        }
        File onDarkSkin = partFile(MARK_FOLDER, scar.part() + "-dark");
        File picture = ((head.skin() == PortraitSkin.DARK) && onDarkSkin.isFile()) ? onDarkSkin
              : partFile(MARK_FOLDER, scar.part());
        return picture.isFile() ? picture : null;
    }

    static int nearestAngle(int headTurn) {
        int nearest = 0;
        for (int angle : HEAD_ANGLES) {
            if (Math.abs(angle - headTurn) < Math.abs(nearest - headTurn)) {
                nearest = angle;
            }
        }
        return nearest;
    }

    private File partFile(String folder, String name) {
        return new File(new File(catalog.directory(), folder), name + ".png");
    }

    private PortraitLayer load(String folder, String name) throws IOException {
        return load(partFile(folder, name));
    }

    private static PortraitLayer load(File file) throws IOException {
        BufferedImage image = ImageIO.read(file);
        if (image == null) {
            throw new IOException("Not a picture: " + file);
        }
        return PortraitLayer.of(image);
    }

    /**
     * Loads a part that is made for one head, as it looks at the person's age.
     *
     * @param nameEnd what follows the name of the head in the name of the part
     */
    private PortraitLayer loadForAge(String folder, Head head, String nameEnd, PortraitRecipe recipe)
          throws IOException {
        File younger = partFile(folder, head.name() + nameEnd);
        Head olderHead = catalog.olderVersionOf(head);
        float olderShare = PortraitAging.olderShare(head, recipe.age());
        if ((olderHead == null) || (olderShare == 0)) {
            return load(younger);
        }
        File older = partFile(folder, olderHead.name() + nameEnd);
        if (!older.isFile()) {
            return load(younger);
        }
        return (olderShare == 1) ? load(older) : mix(load(younger), load(older), olderShare);
    }

    /** Mixes two pictures of the same size. The colors already count the coverage, so soft edges stay clean. */
    private static PortraitLayer mix(PortraitLayer younger, PortraitLayer older, float olderShare) {
        if ((younger.width != older.width) || (younger.height != older.height)) {
            return (olderShare < .5f) ? younger : older;
        }
        for (int channel = 0; channel < younger.channels.length; channel++) {
            float[] mixed = younger.channels[channel];
            float[] added = older.channels[channel];
            for (int index = 0; index < mixed.length; index++) {
                mixed[index] = (mixed[index] * (1 - olderShare)) + (added[index] * olderShare);
            }
        }
        return younger;
    }

    /** Glasses come as one picture with the front above the arms, because hair goes between the two. */
    private static PortraitLayer rowsOf(PortraitLayer source, int firstRow, int height) {
        int width = source.width;
        PortraitLayer rows = new PortraitLayer(width, height);
        for (int channel = 0; channel < source.channels.length; channel++) {
            System.arraycopy(source.channels[channel], firstRow * width, rows.channels[channel], 0, height * width);
        }
        return rows;
    }

    private static PortraitLayer copyOf(PortraitLayer source) {
        PortraitLayer copy = new PortraitLayer(source.width, source.height);
        for (int channel = 0; channel < source.channels.length; channel++) {
            System.arraycopy(source.channels[channel], 0, copy.channels[channel], 0, source.channels[channel].length);
        }
        return copy;
    }

    /** Moves and scales a part about the chin. Parts can be larger than the portrait, with the extra on top. */
    private static PortraitLayer place(PortraitLayer part, Placement placement) {
        return placeOnFace(part, placement, null);
    }

    /**
     * Works like {@link #place(PortraitLayer, Placement)}, and gives the part the shape of a young face on the way.
     *
     * @param youth how the young face differs from the grown one, or {@code null} for a grown one
     */
    private static PortraitLayer placeOnFace(PortraitLayer part, Placement placement, @Nullable PortraitYouth youth) {
        PortraitLayer placed = new PortraitLayer(WIDTH, HEIGHT);
        int sideMargin = (part.width - WIDTH) / 2;
        int extraTop = part.height - HEIGHT - (2 * sideMargin);
        for (int y = 0; y < HEIGHT; y++) {
            double headY = ((y - placement.chinY()) / placement.scaleY()) + placement.chinY() - placement.shiftY();
            for (int x = 0; x < WIDTH; x++) {
                double headX = ((x - placement.chinX()) / placement.scaleX()) + placement.chinX()
                      - placement.shiftX();
                double sourceX = headX + sideMargin;
                double sourceY = headY + sideMargin + extraTop;
                if (youth != null) {
                    sourceX += youth.shiftX(headX, headY);
                    sourceY += youth.shiftY(headX, headY);
                }
                int left = (int) Math.floor(sourceX);
                int top = (int) Math.floor(sourceY);
                double rightShare = sourceX - left;
                double bottomShare = sourceY - top;
                int target = (y * WIDTH) + x;
                addSample(part, left, top, (1 - rightShare) * (1 - bottomShare), placed, target);
                addSample(part, left + 1, top, rightShare * (1 - bottomShare), placed, target);
                addSample(part, left, top + 1, (1 - rightShare) * bottomShare, placed, target);
                addSample(part, left + 1, top + 1, rightShare * bottomShare, placed, target);
            }
        }
        return placed;
    }

    private static void addSample(PortraitLayer part, int x, int y, double share, PortraitLayer placed, int target) {
        if ((share == 0) || (x < 0) || (y < 0) || (x >= part.width) || (y >= part.height)) {
            return;
        }
        int source = (y * part.width) + x;
        for (int channel = 0; channel < part.channels.length; channel++) {
            placed.channels[channel][target] += (float) (part.channels[channel][source] * share);
        }
    }

    /** Colors a grey part. Bright spots stay a little white, so hair keeps its shine. */
    private static void tint(PortraitLayer layer, float[] tint) {
        float[] alpha = layer.alpha();
        for (int index = 0; index < alpha.length; index++) {
            if (alpha[index] >= VISIBLE) {
                tintPixel(layer, index, tint);
            }
        }
    }

    static void tintPixel(PortraitLayer layer, int index, float[] tint) {
        float alpha = layer.alpha()[index];
        float brightness = (layer.channels[0][index] + layer.channels[1][index] + layer.channels[2][index]) / (3 * alpha);
        for (int color = 0; color < PortraitLayer.COLORS; color++) {
            float value = (TINT_GAIN * brightness * tint[color]) + (TINT_SHINE * brightness * brightness);
            layer.channels[color][index] = Math.min(1, value) * alpha;
        }
    }

    private static void drawOver(PortraitLayer below, PortraitLayer above) {
        for (int color = 0; color < PortraitLayer.COLORS; color++) {
            float[] target = below.channels[color];
            float[] source = above.channels[color];
            for (int index = 0; index < PIXELS; index++) {
                target[index] = source[index] + (target[index] * (1 - above.alpha()[index]));
            }
        }
    }

    private static void paintOnFace(PortraitLayer face, PortraitLayer part, float[] tint) {
        tint(part, tint);
        drawOver(face, part);
    }

    private void addFacialHair(PortraitLayer face, PortraitRecipe recipe, Head head, String angle,
          Placement placement, @Nullable PortraitYouth youth, @Nullable PortraitMarkPainter markPainter,
          @Nullable FaceImplants implants) throws IOException {
        File scar = (markPainter == null) ? null : scarFile(recipe, head);
        List<String> parts = new ArrayList<>(recipe.beard().parts());
        if (recipe.moustache() != PortraitMoustache.NONE) {
            if (parts.isEmpty()) {
                parts.add(STUBBLE);
            }
            parts.add(recipe.moustache().part());
        }
        float greyShare = PortraitAging.greyShare(head, recipe);
        Function<Float, float[]> tints = share -> recipe.hairColor().facialHairTint(recipe.lighterFacialHair(), share);
        for (String part : parts) {
            String partOfHead = "-" + part + angle;
            if (partFile("beard", head.name() + partOfHead).isFile()) {
                boolean isFaint = part.equals(STUBBLE) && (parts.size() > 1);
                PortraitLayer hair = loadForAge("beard", head, partOfHead, recipe);
                if (scar != null) {
                    markPainter.removeHair(hair, scar);
                }
                removeHairUnder(hair, implants);
                addFacialHairPart(face, placeOnFace(hair, placement, youth), tints, greyShare,
                      part.equals(STUBBLE), isFaint);
            }
        }
    }

    private static void addFacialHairPart(PortraitLayer face, PortraitLayer beard, Function<Float, float[]> tints,
          float greyShare, boolean isStubble, boolean isFaint) {
        float[] tint = tints.apply(greyShare);
        // Light beards lose some of their light and dark strands, which otherwise read as dirt.
        float tintBrightness = (tint[0] + tint[1] + tint[2]) / 3;
        float evenShare = Math.clamp((tintBrightness - .3f) * 1.6f, 0f, .5f);
        float[] beardAlpha = beard.alpha();
        for (int color = 0; color < PortraitLayer.COLORS; color++) {
            for (int index = 0; index < PIXELS; index++) {
                beard.channels[color][index] = (beard.channels[color][index] * (1 - evenShare))
                      + (.27f * beardAlpha[index] * evenShare);
            }
        }
        PortraitGreying.color(beard, PortraitGreying.Place.FACE, greyShare, tints);
        if (isFaint) {
            for (float[] channel : beard.channels) {
                for (int index = 0; index < PIXELS; index++) {
                    channel[index] *= .55f;
                }
            }
        }

        // The skin under a beard is darker than the skin beside it.
        float[] softAlpha = blur(beardAlpha, 1.4);
        float[] faceAlpha = face.alpha();
        for (int index = 0; index < PIXELS; index++) {
            float underShare = Math.clamp((softAlpha[index] * 1.1f) - .05f, 0f, 1f) * (isStubble ? .30f : .42f);
            float uncovered = 1 - beardAlpha[index];
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                float skin = (face.channels[color][index] * (1 - underShare))
                      + (tint[color] * .28f * underShare * faceAlpha[index]);
                face.channels[color][index] = beard.channels[color][index] + (skin * uncovered);
            }
            // Beard hairs reach past the jaw, where they have to cover the background as well.
            faceAlpha[index] = beardAlpha[index] + (faceAlpha[index] * uncovered);
        }
    }

    /**
     * Hair is made for one skull shape. Beside a narrower head that leaves a sliver of background, so the hair on that
     * side slides in until it touches the head. The top and the fringe stay where they are.
     */
    private static void closeGapBesideHead(PortraitLayer hair, PortraitLayer face) {
        slideHairToHead(hair, face, -1);
        slideHairToHead(hair, face, 1);
    }

    private static void slideHairToHead(PortraitLayer hair, PortraitLayer face, int side) {
        int[] edges = new int[HEIGHT];
        float[] gaps = new float[HEIGHT];
        boolean hasGap = false;
        for (int row = 0; row < HEIGHT; row++) {
            edges[row] = edgeOfHead(face, row, side);
            gaps[row] = ((row < LOWEST_FOREHEAD_ROW) && (edges[row] >= 0)) ? gapBesideHead(hair, row, edges[row], side) : 0;
            hasGap |= gaps[row] > 0;
        }
        if (!hasGap) {
            return;
        }
        float[] slides = smoothGaps(gaps);
        for (int row = 0; row < HEIGHT; row++) {
            if ((slides[row] > .05f) && (edges[row] >= 0)) {
                slideRow(hair, row, edges[row], slides[row], side);
            }
        }
    }

    /** @return the outermost column of the head in this row on the given side, or -1 if the head is not in this row */
    private static int edgeOfHead(PortraitLayer face, int row, int side) {
        for (int step = 0; step < WIDTH; step++) {
            int x = (side < 0) ? step : (WIDTH - 1 - step);
            if (face.alpha()[(row * WIDTH) + x] >= .5f) {
                return x;
            }
        }
        return -1;
    }

    /** @return how far the nearest hair is outside the head in this row, or 0 if it touches or is too far to belong there */
    private static float gapBesideHead(PortraitLayer hair, int row, int edge, int side) {
        for (int step = 0; step <= WIDEST_HAIR_GAP; step++) {
            int x = edge + (step * side);
            if ((x < 0) || (x >= WIDTH)) {
                return 0;
            }
            if (hair.alpha()[(row * WIDTH) + x] > .6f) {
                return (step == 0) ? 0 : step + 1;
            }
        }
        return 0;
    }

    /** Spreads the gaps over the rows around them, so that the hair bends instead of stepping. */
    private static float[] smoothGaps(float[] gaps) {
        float[] smooth = new float[HEIGHT];
        for (int row = 0; row < HEIGHT; row++) {
            for (int other = 0; other < HEIGHT; other++) {
                // hair further down follows the hair above it for longer than the hair further up does
                float reach = (other <= row) ? 34 : 16;
                float distance = Math.abs(other - row) / reach;
                if (distance < 1) {
                    smooth[row] = Math.max(smooth[row], gaps[other] * (1 - (distance * distance * (3 - (2 * distance)))));
                }
            }
        }
        return smooth;
    }

    private static void slideRow(PortraitLayer hair, int row, int edge, float slide, int side) {
        int start = row * WIDTH;
        float[] alpha = hair.alpha();
        float[] oldAlpha = Arrays.copyOfRange(alpha, start, start + WIDTH);
        float[][] oldColors = new float[PortraitLayer.COLORS][];
        for (int color = 0; color < PortraitLayer.COLORS; color++) {
            oldColors[color] = Arrays.copyOfRange(hair.channels[color], start, start + WIDTH);
        }
        for (int x = 0; x < WIDTH; x++) {
            float inside = (edge - x) * side;
            float share = 1 - Math.clamp((inside - slide) / SLIDE_FADES_WITHIN, 0f, 1f);
            float source = Math.clamp(x + (slide * share * side), 0f, WIDTH - 1.001f);
            int whole = (int) source;
            float rest = source - whole;
            alpha[start + x] = (oldAlpha[whole] * (1 - rest)) + (oldAlpha[whole + 1] * rest);
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                hair.channels[color][start + x] = (oldColors[color][whole] * (1 - rest)) + (oldColors[color][whole + 1] * rest);
            }
        }
    }

    /** Darkens the roots and drops a soft shadow of the hair on the face, so that the hair does not look stuck on. */
    private static void shadeFaceUnderHair(PortraitLayer face, PortraitLayer hair) {
        float[] hairAlpha = hair.alpha();
        float[] roots = blur(hairAlpha, 1.6);
        float[] shadow = new float[PIXELS];
        System.arraycopy(hairAlpha, 0, shadow, 3 * WIDTH, WIDTH * (HEIGHT - 3));
        shadow = blur(shadow, 3.5);

        float coverage = 0;
        float[] averageHair = new float[PortraitLayer.COLORS];
        for (int index = 0; index < PIXELS; index++) {
            coverage += hairAlpha[index];
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                averageHair[color] += hair.channels[color][index];
            }
        }

        float[] shadowStrength = { .85f, 1f, 1.1f };
        for (int index = 0; index < PIXELS; index++) {
            float rootShare = Math.clamp((roots[index] * 1.7f) - .54f, 0f, 1f) * .9f;
            float shadowShare = Math.min(1, shadow[index] * 1.1f) * .5f;
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                float shaded = face.channels[color][index] * Math.max(0, 1 - (shadowShare * shadowStrength[color]));
                float rootColor = (averageHair[color] / Math.max(coverage, 1)) * .55f;
                face.channels[color][index] = (shaded * (1 - rootShare))
                      + (rootColor * rootShare * face.alpha()[index]);
            }
        }
    }

    /** Darkens the neck close to the collar and gives it a little of the collar's color. */
    private static void shadeNeck(PortraitLayer portrait, PortraitLayer face, PortraitLayer uniform) {
        float[] closeShadow = blur(uniform.alpha(), 2.2);
        float[] wideShadow = blur(uniform.alpha(), 7);
        float[] shadowStrength = { .88f, 1f, 1.05f };
        for (int color = 0; color < PortraitLayer.COLORS; color++) {
            float[] collarLight = blur(uniform.channels[color], 7);
            float[] painted = portrait.channels[color];
            for (int index = 0; index < PIXELS; index++) {
                float skinShare = face.alpha()[index];
                float shadow = ((Math.min(1, closeShadow[index] * 1.7f) * .34f)
                      + (Math.min(1, wideShadow[index] * 1.6f) * .20f)) * skinShare;
                painted[index] = (painted[index] * (1 - (shadow * shadowStrength[color])))
                      + (collarLight[index] * .07f * skinShare);
            }
        }
    }

    /** Softer highlights, slightly lifted blacks and a fine grain over everything, so that the parts look like one picture. */
    private static void addFilmFinish(PortraitLayer portrait) {
        Random random = new Random(GRAIN_SEED);
        float[] lifts = { .008f, .010f, .016f };
        for (int index = 0; index < PIXELS; index++) {
            float grain = (float) random.nextGaussian() * .0055f;
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                float value = portrait.channels[color][index];
                if (value > .72f) {
                    value = .72f + ((value - .72f) * .70f);
                }
                portrait.channels[color][index] = Math.clamp(lifts[color] + (value * (1 - lifts[color])) + grain, 0f, 1f);
            }
        }
    }

    private static int dropForTallPart(PortraitLayer hair, Placement placement, int maximumDrop) {
        int sideMargin = (hair.width - WIDTH) / 2;
        int extraTop = hair.height - HEIGHT - (2 * sideMargin);
        for (int row = 0; row < hair.height; row++) {
            int solidPixels = 0;
            for (int x = 0; x < hair.width; x++) {
                if (hair.alpha()[(row * hair.width) + x] > .3f) {
                    solidPixels++;
                }
            }
            if (solidPixels > 6) {
                double top = ((row - sideMargin - extraTop + placement.shiftY() - placement.chinY())
                      * placement.scaleY()) + placement.chinY();
                return Math.clamp((int) Math.ceil(GAP_ABOVE_HAIR - top), 0, maximumDrop);
            }
        }
        return 0;
    }

    private static PortraitLayer moveDown(PortraitLayer layer, int rows) {
        if (rows == 0) {
            return layer;
        }
        PortraitLayer moved = new PortraitLayer(WIDTH, HEIGHT);
        for (int channel = 0; channel < layer.channels.length; channel++) {
            System.arraycopy(layer.channels[channel], 0, moved.channels[channel], rows * WIDTH,
                  (HEIGHT - rows) * WIDTH);
        }
        return moved;
    }

    /** Draws the name strip last, so that it stays put when the person is lowered. */
    private void stampStrip(PortraitLayer portrait) throws IOException {
        float[] letters = load(new File(catalog.directory(), "strip.png")).channels[0];
        float[][] curves = stripCurves();
        for (int index = STRIP_TOP * WIDTH; index < (STRIP_BOTTOM * WIDTH); index++) {
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                float position = Math.clamp(portrait.channels[color][index], 0f, 1f) * STRIP_STEPS;
                int step = Math.min(STRIP_STEPS - 1, (int) position);
                float share = position - step;
                float band = (curves[0][step] * (1 - share)) + (curves[0][step + 1] * share);
                float letter = (curves[1][step] * (1 - share)) + (curves[1][step + 1] * share);
                portrait.channels[color][index] = ((1 - letters[index]) * band) + (letters[index] * letter);
            }
        }
    }

    /**
     * @return how the strip changes brightness, in even steps from black to white: first the band, then the letters
     */
    private synchronized float[][] stripCurves() throws IOException {
        if (stripCurves == null) {
            List<String> lines = Files.readAllLines(new File(catalog.directory(), "strip.csv").toPath());
            float[][] curves = new float[2][STRIP_STEPS + 1];
            for (int line = 0; line < curves.length; line++) {
                String[] values = lines.get(line).split(",");
                for (int step = 0; step <= STRIP_STEPS; step++) {
                    curves[line][step] = Float.parseFloat(values[step + 1].trim());
                }
            }
            stripCurves = curves;
        }
        return stripCurves;
    }

    static float[] blur(float[] source, double sigma) {
        int radius = (int) ((3 * sigma) + 1);
        float[] kernel = new float[(2 * radius) + 1];
        float total = 0;
        for (int offset = -radius; offset <= radius; offset++) {
            kernel[offset + radius] = (float) Math.exp((-offset * offset) / (2 * sigma * sigma));
            total += kernel[offset + radius];
        }
        float[] sideways = new float[PIXELS];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                float sum = 0;
                for (int offset = -radius; offset <= radius; offset++) {
                    sum += kernel[offset + radius] * source[(y * WIDTH) + Math.clamp(x + offset, 0, WIDTH - 1)];
                }
                sideways[(y * WIDTH) + x] = sum / total;
            }
        }
        float[] blurred = new float[PIXELS];
        for (int y = 0; y < HEIGHT; y++) {
            for (int offset = -radius; offset <= radius; offset++) {
                int sourceRow = Math.clamp(y + offset, 0, HEIGHT - 1) * WIDTH;
                float weight = kernel[offset + radius] / total;
                for (int x = 0; x < WIDTH; x++) {
                    blurred[(y * WIDTH) + x] += weight * sideways[sourceRow + x];
                }
            }
        }
        return blurred;
    }
}
