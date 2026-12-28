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
import java.nio.file.Path;
import java.util.Collections;
import javax.imageio.ImageIO;

/** Writes a tiny but complete set of portrait parts, so that the tests do not need the real pictures. */
final class SamplePortraitParts {
    private static final int[] ANGLES = { -8, 0, 6, 15, 26 };
    private static final int SKIN = 0xFFC09070;
    static final int ROAD = 0xFF302010;
    private static final int GREY = 0xFF606060;
    /** Lighter than the beards, so that a moustache can be told apart from the beard below it. */
    private static final int MOUSTACHE = 0xFF909090;

    private SamplePortraitParts() {}

    /** Adds an older version of the first man, in the given color. */
    static void addOlderManTo(Path directory, int skin) throws IOException {
        Path table = directory.resolve("heads.csv");
        Files.writeString(table, Files.readString(table) + "m-one-old,male,old,light,0,1,0\n");
        for (int angle : ANGLES) {
            writePicture(directory, "head/m-one-old_" + angle, skin, 80, 90);
            writePicture(directory, "iris/m-one-old_" + angle, GREY, 110, 150);
            writePicture(directory, "brow/m-one-old_" + angle, GREY, 120, 140);
        }
    }

    static void writeTo(Path directory) throws IOException {
        write(directory, "heads.csv", """
              name,sex,age,skin,asian,european,african
              f-one,female,young,light,0,1,0
              f-two,female,old,dark,0,0,1
              m-one,male,young,light,0,1,0
              m-two,male,old,tan,1,0,0
              """);
        write(directory, "hairstyles.csv", """
              name,sex,label,asian,european,african
              bob,female,Bob,1,1,1
              bun,female,Bun,1,1,1
              crew,male,Crew Cut,1,1,1
              """);
        write(directory, "uniforms.csv", """
              name,roles,head_turn,shift_x,shift_y,width_scale,height_scale
              pilot,MekWarrior;LAM Pilot,0,0,0,1,1
              tanker,Vehicle Crew,12,2,3,0.95,0.95
              """);
        write(directory, "backgrounds.csv", """
              name,roles
              hangar,MekWarrior
              road,Vehicle Crew;Soldier
              """);
        write(directory, "glasses.csv", """
              name,odds,oval,round,square,diamond,oblong,heart
              round,1,1,1,1,1,1,1
              """);
        String[] skins = { "light", "medium", "tan", "dark", "asian" };
        StringBuilder hairColors = new StringBuilder("skin,black,brown,blonde,red,light_brown\n");
        StringBuilder eyeColors = new StringBuilder("skin,brown,hazel,green,blue,grey\n");
        for (String skin : skins) {
            hairColors.append(skin).append(",5,3,1,1,1\n");
            eyeColors.append(skin).append(",5,1,1,1,1\n");
        }
        write(directory, "hair_colors.csv", hairColors.toString());
        write(directory, "eye_colors.csv", eyeColors.toString());
        write(directory, "name_origins.csv", "code,name,asian,european,african\n1,Somewhere,0,1,0\n");
        String straightCurve = ",0" + String.join("", Collections.nCopies(40, ",0.5"));
        write(directory, "strip.csv", "band" + straightCurve + "\nletters" + straightCurve + "\n");
        writePicture(directory, "strip", 0xFF000000, 0, 0);

        for (int angle : ANGLES) {
            for (String head : new String[] { "f-one", "f-two", "m-one", "m-two" }) {
                writePicture(directory, "head/" + head + "_" + angle, SKIN, 80, 90);
                // wider than the brows, which are drawn over them
                writePicture(directory, "iris/" + head + "_" + angle, GREY, 110, 150);
                writePicture(directory, "brow/" + head + "_" + angle, GREY, 120, 140);
                writeGlasses(directory, "glasses/" + head + "-round_" + angle);
            }
            for (String hairstyle : new String[] { "f-bob", "f-bun", "m-crew" }) {
                writePicture(directory, "hair/" + hairstyle + "-front_" + angle, GREY, 90, 60, 130);
            }
            for (PortraitBeard beard : PortraitBeard.values()) {
                for (String part : beard.parts()) {
                    writePicture(directory, "beard/m-one-" + part + "_" + angle, GREY, 100, 200);
                }
            }
            for (PortraitMoustache moustache : PortraitMoustache.values()) {
                if (moustache != PortraitMoustache.NONE) {
                    writePicture(directory, "beard/m-one-" + moustache.part() + "_" + angle, MOUSTACHE, 100, 200);
                }
            }
        }
        writePicture(directory, "uniform/pilot", 0xFF203040, 60, 240);
        writePicture(directory, "uniform/tanker", 0xFF405020, 60, 240);
        writePicture(directory, "background/hangar", 0xFF101820, 0, 0);
        writePicture(directory, "background/road", ROAD, 0, 0);
    }

    /** Writes glasses the way the real ones are stored: a narrow front, and below it, one picture down, the wide arms. */
    private static void writeGlasses(Path directory, String name) throws IOException {
        BufferedImage image = new BufferedImage(PortraitComposer.WIDTH, 2 * PortraitComposer.HEIGHT,
              BufferedImage.TYPE_INT_ARGB);
        for (int y = 100; y < 150; y++) {
            for (int x = 90; x < 166; x++) {
                boolean isFront = (x >= 105) && (x < 151);
                image.setRGB(x, isFront ? y : (y + PortraitComposer.HEIGHT), 0xFF2040A0);
            }
        }
        File file = directory.resolve(name + ".png").toFile();
        Files.createDirectories(file.getParentFile().toPath());
        ImageIO.write(image, "png", file);
    }

    private static void write(Path directory, String filename, String text) throws IOException {
        Files.writeString(directory.resolve(filename), text);
    }

    /** Writes a picture with a centered block of color that reaches the bottom edge. */
    private static void writePicture(Path directory, String name, int color, int left, int top) throws IOException {
        writePicture(directory, name, color, left, top, PortraitComposer.HEIGHT);
    }

    /** Writes a picture with a centered block of color. Hair has to end above the eyes, or it would hide the face. */
    private static void writePicture(Path directory, String name, int color, int left, int top, int bottom)
          throws IOException {
        BufferedImage image = new BufferedImage(PortraitComposer.WIDTH, PortraitComposer.HEIGHT,
              BufferedImage.TYPE_INT_ARGB);
        for (int y = top; y < bottom; y++) {
            for (int x = left; x < (image.getWidth() - left); x++) {
                image.setRGB(x, y, color);
            }
        }
        File file = directory.resolve(name + ".png").toFile();
        Files.createDirectories(file.getParentFile().toPath());
        ImageIO.write(image, "png", file);
    }
}
