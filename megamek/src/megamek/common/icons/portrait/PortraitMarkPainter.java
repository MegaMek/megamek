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
import java.util.Arrays;
import javax.imageio.ImageIO;

import jakarta.annotation.Nullable;

/**
 * Puts scars, burns, tattoos, freckles and implants on a face. Every mark is one flat picture. A face map, made for each head at
 * each angle, says which spot of that flat picture belongs on every pixel of the head, so one picture fits every face
 * and bends around it.
 *
 * <p>A map is as large as a portrait. Its red and green, with four more bits each from its blue, are the column and
 * the row in the flat picture. Its coverage is how much of the pixel is skin.</p>
 */
final class PortraitMarkPainter {
    /** Marks are this many times as fine as the numbers in a face map. */
    private static final float MARK_PIXELS_PER_MAP_UNIT = 2;
    private static final float FINE_STEPS = 16;
    /** The value that leaves the skin as it is; brighter values make it lighter, darker values make it darker. */
    private static final float UNCHANGED = 128;
    /** How much of a tattoo is left on the oldest faces. */
    private static final float FADED_INK = 0.72f;
    /** How strongly the light and shadow on the face also fall on an implant; at 1 metal would look like skin. */
    private static final double IMPLANT_SHADING = 0.63;
    private static final float DARKEST_SHADE = 0.15f;
    private static final float BRIGHTEST_SHADE = 1.7f;

    private final BufferedImage faceMap;

    /**
     * @param faceMap the map for one head at one angle
     *
     * @throws IOException if the map cannot be read
     */
    PortraitMarkPainter(File faceMap) throws IOException {
        this.faceMap = read(faceMap);
    }

    /**
     * Puts a scar, a burn or freckles on a face.
     *
     * @param face the head, before it is moved to fit a uniform
     * @param mark the flat picture. Its colors are how much lighter or darker the skin gets
     *
     * @throws IOException if the mark cannot be read
     */
    void paintSkinMark(PortraitLayer face, File mark) throws IOException {
        paint(face, read(mark), null, 1);
    }

    /**
     * Puts a tattoo on a face.
     *
     * @param face       the head, before it is moved to fit a uniform
     * @param mark       the flat picture, white where the ink goes and black elsewhere
     * @param ink        the color of the ink
     * @param olderShare how old the face looks, from 0 to 1; ink fades over the years
     *
     * @throws IOException if the mark cannot be read
     */
    void paintTattoo(PortraitLayer face, File mark, PortraitInk ink, float olderShare) throws IOException {
        paint(face, read(mark), ink.tint(), 1 - ((1 - FADED_INK) * olderShare));
    }

    /**
     * Thins out hair where a scar or a burn stops it from growing.
     *
     * @param hair the eyebrows or the facial hair, before they are moved to fit a uniform
     * @param mark the flat picture of the scar, see-through where no hair grows
     *
     * @throws IOException if the mark cannot be read
     */
    void removeHair(PortraitLayer hair, File mark) throws IOException {
        BufferedImage picture = read(mark);
        if (!picture.getColorModel().hasAlpha()) {
            return;
        }
        float[] sample = new float[PortraitLayer.COLORS + 1];
        for (int index = 0; index < hair.alpha().length; index++) {
            if ((hair.alpha()[index] > 0) && (readMark(faceMap, picture, index, hair.width, sample, false) > 0)) {
                float grows = sample[PortraitLayer.ALPHA] / 255;
                for (float[] channel : hair.channels) {
                    channel[index] *= grows;
                }
            }
        }
    }

    /**
     * Puts an implant, which has its own colors, on top of the ones that are already there.
     *
     * @param implants the implants so far, as large as the head before it is moved to fit a uniform
     * @param shades   the light and shadow on the face, from {@link #findShades(PortraitLayer)}, or {@code null} for an
     *                 implant that glows
     * @param picture  the flat picture of the implant
     * @param eyeMap   the map of what lies inside the eyes, for an implant that covers an eye, or {@code null} for one
     *                 that is only in the skin
     *
     * @throws IOException if a picture cannot be read
     */
    void addImplant(PortraitLayer implants, @Nullable float[] shades, File picture, @Nullable File eyeMap)
          throws IOException {
        BufferedImage implant = read(picture);
        BufferedImage eyes = (eyeMap == null) ? null : read(eyeMap);
        float[] sample = new float[PortraitLayer.COLORS + 1];
        for (int index = 0; index < implants.alpha().length; index++) {
            float share = (eyes == null) ? 0 : readMark(eyes, implant, index, implants.width, sample, true);
            if (share == 0) {
                share = readMark(faceMap, implant, index, implants.width, sample, true);
            }
            float alpha = (share == 0) ? 0 : (share * (sample[PortraitLayer.ALPHA] / 255));
            if (alpha == 0) {
                continue;
            }
            float shade = (shades == null) ? 1 : shades[index];
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                float shaded = Math.min(share * (sample[color] / 255) * shade, alpha);
                float[] channel = implants.channels[color];
                channel[index] = shaded + (channel[index] * (1 - alpha));
            }
            implants.alpha()[index] = alpha + (implants.alpha()[index] * (1 - alpha));
        }
    }

    /**
     * Works out how bright each spot of a face is compared to the rest of it, without the fine detail of the skin.
     *
     * @param face the head, before it is moved to fit a uniform and before it gets any marks
     *
     * @return what to multiply the colors of an implant with, for every pixel
     */
    float[] findShades(PortraitLayer face) {
        int pixels = face.alpha().length;
        float[] brightness = new float[pixels];
        float[] skin = new float[pixels];
        float[] sorted = new float[pixels];
        int count = 0;
        for (int index = 0; index < pixels; index++) {
            int x = index % face.width;
            int y = index / face.width;
            boolean isInMap = (x < faceMap.getWidth()) && (y < faceMap.getHeight());
            if (isInMap && ((faceMap.getRGB(x, y) >>> 24) > 200)) {
                skin[index] = 1;
                brightness[index] = (.30f * face.channels[0][index]) + (.55f * face.channels[1][index])
                      + (.15f * face.channels[2][index]);
                sorted[count] = brightness[index];
                count++;
            }
        }
        float[] shades = new float[pixels];
        Arrays.fill(shades, 1);
        if (count == 0) {
            return shades;
        }
        Arrays.sort(sorted, 0, count);
        float usual = Math.max(sorted[(int) (.6 * (count - 1))], .01f);
        float[] softBrightness = PortraitComposer.blur(brightness, 1.2);
        float[] softSkin = PortraitComposer.blur(skin, 1.2);
        for (int index = 0; index < pixels; index++) {
            if (softSkin[index] > .05f) {
                float shade = softBrightness[index] / (softSkin[index] * usual);
                shades[index] = (float) Math.pow(Math.clamp(shade, DARKEST_SHADE, BRIGHTEST_SHADE), IMPLANT_SHADING);
            }
        }
        return shades;
    }

    private void paint(PortraitLayer face, BufferedImage mark, float[] ink, float strength) {
        float[] sample = new float[PortraitLayer.COLORS + 1];
        for (int index = 0; index < face.alpha().length; index++) {
            float alpha = face.alpha()[index];
            float skin = (alpha == 0) ? 0 : (readMark(faceMap, mark, index, face.width, sample, false) * strength);
            if (skin == 0) {
                continue;
            }
            for (int color = 0; color < PortraitLayer.COLORS; color++) {
                float change = (ink == null) ? ((sample[color] / UNCHANGED) - 1)
                      : ((ink[color] - 1) * (sample[color] / 255));
                float painted = face.channels[color][index] * (1 + (skin * change));
                face.channels[color][index] = Math.clamp(painted, 0, alpha);
            }
        }
    }

    /**
     * Reads the spot of a flat picture that belongs on one pixel of the face.
     *
     * @param map           the map to look the spot up in
     * @param sample        filled with the red, green, blue and coverage of that spot, from 0 to 255
     * @param isSeeThrough  {@code true} if the coverage says how solid the picture is, and the colors have to be
     *                      multiplied by it; {@code false} if it means something else
     *
     * @return how much of the pixel the map covers, from 0 to 1; the sample is only filled if it is more than 0
     */
    private static float readMark(BufferedImage map, BufferedImage mark, int index, int width, float[] sample,
          boolean isSeeThrough) {
        int x = index % width;
        int y = index / width;
        if ((x >= map.getWidth()) || (y >= map.getHeight())) {
            return 0;
        }
        int spot = map.getRGB(x, y);
        int skin = spot >>> 24;
        if (skin == 0) {
            return 0;
        }
        int fine = spot & 0xFF;
        float column = ((((spot >> 16) & 0xFF) + ((fine >> 4) / FINE_STEPS)) * MARK_PIXELS_PER_MAP_UNIT) - .5f;
        float row = ((((spot >> 8) & 0xFF) + ((fine & 0xF) / FINE_STEPS)) * MARK_PIXELS_PER_MAP_UNIT) - .5f;
        int left = Math.clamp((int) Math.floor(column), 0, mark.getWidth() - 2);
        int top = Math.clamp((int) Math.floor(row), 0, mark.getHeight() - 2);
        float rightShare = Math.clamp(column - left, 0f, 1f);
        float bottomShare = Math.clamp(row - top, 0f, 1f);
        Arrays.fill(sample, 0);
        addSample(mark.getRGB(left, top), (1 - rightShare) * (1 - bottomShare), sample, isSeeThrough);
        addSample(mark.getRGB(left + 1, top), rightShare * (1 - bottomShare), sample, isSeeThrough);
        addSample(mark.getRGB(left, top + 1), (1 - rightShare) * bottomShare, sample, isSeeThrough);
        addSample(mark.getRGB(left + 1, top + 1), rightShare * bottomShare, sample, isSeeThrough);
        return skin / 255f;
    }

    private static void addSample(int pixel, float share, float[] sample, boolean isSeeThrough) {
        float colorShare = isSeeThrough ? (share * ((pixel >>> 24) / 255f)) : share;
        sample[0] += colorShare * ((pixel >> 16) & 0xFF);
        sample[1] += colorShare * ((pixel >> 8) & 0xFF);
        sample[2] += colorShare * (pixel & 0xFF);
        sample[PortraitLayer.ALPHA] += share * (pixel >>> 24);
    }

    /** Reads a picture as plain colors. A grey picture would otherwise be brightened when its pixels are read. */
    private static BufferedImage read(File file) throws IOException {
        BufferedImage image = ImageIO.read(file);
        if (image == null) {
            throw new IOException("Not a picture: " + file);
        }
        if (image.getRaster().getNumBands() > 1) {
            return image;
        }
        BufferedImage colors = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int grey = image.getRaster().getSample(x, y, 0);
                colors.setRGB(x, y, (grey << 16) | (grey << 8) | grey);
            }
        }
        return colors;
    }
}
