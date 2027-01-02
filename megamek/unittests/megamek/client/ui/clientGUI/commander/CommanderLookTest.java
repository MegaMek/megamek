/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import megamek.client.ui.clientGUI.commander.CommanderPalette.Pairing;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Preset;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.ScreenLayerCache;
import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import org.junit.jupiter.api.Test;

/**
 * The window's look: the palette's presets and contrast, the type floors, the readouts' labels, the ground's relief,
 * the measuring tool and the kept pictures of the map.
 */
class CommanderLookTest {

    /** The worst grounds the terrain gives under the wash: white, black and mid grey. */
    private static final List<Color> TERRAINS = List.of(Color.WHITE, Color.BLACK, new Color(128, 128, 128),
          new Color(60, 140, 60), new Color(70, 110, 200));

    @Test
    void everyTextAndSymbolStandsOutFromWhatItIsDrawnOnOverAnyTerrain() {
        List<String> failures = new ArrayList<>();
        for (Preset preset : Preset.values()) {
            if (!preset.isTactical()) {
                // the classic look is the window's earlier one, kept as it was
                continue;
            }
            CommanderPalette palette = new CommanderPalette(preset);
            for (Color terrain : TERRAINS) {
                Color washed = CommanderPalette.over(palette.colour(Role.WASH), terrain);
                for (Pairing pairing : CommanderPalette.PAIRINGS) {
                    Color ground = CommanderPalette.over(palette.colour(pairing.ground()), washed);
                    double contrast = CommanderPalette.contrast(palette.colour(pairing.foreground()), ground);
                    double needed = pairing.isText() ? 7.0 : 3.0;
                    if (contrast < needed) {
                        failures.add(preset + " " + pairing + " over " + terrain + ": " + contrast);
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    @Test
    void theTacticalPresetsKeepChromeNeutralOneHueEachForOwnAndEnemyAndRedOnlyForUrgentAlerts() {
        for (Preset preset : EnumSet.of(Preset.TACTICAL_DARK_GREY, Preset.TACTICAL_BLACK)) {
            CommanderPalette palette = new CommanderPalette(preset);
            for (Role neutral : List.of(Role.BACKGROUND, Role.GRID, Role.CHROME, Role.LABEL, Role.VALUE, Role.STRIP,
                  Role.PATH_HEXES, Role.STAGED, Role.HEALTH_WHOLE, Role.PAUSE_BACK, Role.GROUP_TEXT)) {
                assertTrue(chroma(palette.colour(neutral)) <= 12, preset + " " + neutral + " is grey");
            }
            float ownHue = hue(palette.colour(Role.OWN));
            for (Role own : List.of(Role.OWN_LINE, Role.ROUTE, Role.ATTACK, Role.ATTACK_LOST, Role.BOX_EDGE)) {
                assertEquals(ownHue, hue(palette.colour(own)), 0.03, preset + " " + own + " is the own hue");
            }
            float enemyHue = hue(palette.colour(Role.ENEMY));
            assertEquals(enemyHue, hue(palette.colour(Role.THREAT_LINE)), 0.01);
            // red: only the urgent alert
            for (Role role : Role.values()) {
                Color colour = palette.colour(role);
                boolean isRed = (saturation(colour) > 0.5) && ((hue(colour) < 0.03) || (hue(colour) > 0.97));
                assertEquals(role == Role.ALERT_P1, isRed, preset + " " + role);
            }
        }
    }

    @Test
    void theAlertColoursAreTheSameInEveryPreset() {
        for (Role alert : List.of(Role.ALERT_P1, Role.ALERT_P2, Role.ALERT_P3)) {
            Set<Color> colours = new java.util.HashSet<>();
            for (Preset preset : Preset.values()) {
                colours.add(new CommanderPalette(preset).colour(alert));
            }
            assertEquals(1, colours.size(), alert.name());
        }
    }

    @Test
    void theClassicPresetIsTheEarlierLook() {
        CommanderPalette classic = new CommanderPalette(Preset.CLASSIC);
        assertEquals(new Color(7, 13, 18), classic.colour(Role.BACKGROUND));
        assertEquals(new Color(120, 215, 245), classic.colour(Role.CHROME));
        assertEquals(new Color(80, 255, 120), classic.colour(Role.OWN_LINE));
        assertEquals(new Color(255, 70, 50, 230), classic.colour(Role.ATTACK));
        assertFalse(classic.showsRelief());
        assertTrue(new CommanderPalette(Preset.TACTICAL_DARK_GREY).showsRelief());
    }

    @Test
    void switchingThePresetTellsTheListenersOnce() {
        CommanderPalette palette = new CommanderPalette(Preset.TACTICAL_DARK_GREY);
        int[] told = { 0 };
        palette.addListener(() -> told[0]++);
        palette.setPreset(Preset.TACTICAL_BLACK);
        palette.setPreset(Preset.TACTICAL_BLACK);
        assertEquals(1, told[0]);
        assertEquals(Preset.TACTICAL_BLACK, palette.getPreset());
    }

    @Test
    void theColourKeyPairsEveryColourWithAShape() {
        List<ColourKey.Entry> entries = ColourKey.entries();
        assertTrue(entries.size() >= 10);
        assertEquals(entries.size(), entries.stream().map(entry -> entry.sample().name() + entry.role()).distinct()
              .count(), "no entry twice");
        for (ColourKey.Entry entry : entries) {
            assertFalse(entry.name().startsWith("!"), "every entry has its text: " + entry);
        }
        assertTrue(entries.stream().anyMatch(entry -> entry.sample() == ColourKey.Sample.P1));
    }

    @Test
    void typeScalesWithTheGuiAndNeverDropsUnderItsFloors() {
        CommanderType normal = new CommanderType(() -> 1.0);
        assertTrue(normal.label().getSize() >= CommanderType.LABEL_FLOOR);
        assertTrue(normal.mapLabel().getSize() >= CommanderType.LABEL_FLOOR);
        assertTrue(normal.value().getSize() >= CommanderType.LABEL_FLOOR);
        assertEquals(CommanderType.CLOCK_SIZE, normal.clock().getSize());
        assertEquals(CommanderType.CLOCK_SIZE, normal.alert().getSize());
        // a smaller GUI scale never shrinks text under the floors
        assertEquals(CommanderType.LABEL_FLOOR, new CommanderType(() -> 0.7).label().getSize());
        double[] scale = { 1.5 };
        CommanderType scaled = new CommanderType(() -> scale[0]);
        assertEquals(24, scaled.clock().getSize());
        assertEquals(17, scaled.label().getSize());
        scale[0] = 2.0;
        assertEquals(32, scaled.alert().getSize(), "the fonts follow a change of the scale");
    }

    @Test
    void readoutLabelsAreTheUpperCaseWordsAndEverythingElseIsAValue() {
        List<ReadoutText.Token> tokens = ReadoutText.tokens("HEX 0812   X 8  LVL 2   Light Woods");
        List<String> labels = tokens.stream().filter(ReadoutText.Token::isLabel).map(ReadoutText.Token::text)
              .toList();
        assertEquals(List.of("HEX", "LVL"), labels);
        assertEquals("HEX 0812   X 8  LVL 2   Light Woods", String.join("",
              tokens.stream().map(ReadoutText.Token::text).toList()), "nothing is lost");
        assertTrue(ReadoutText.tokens("BRG: 045").get(0).isLabel());
    }

    @Test
    void theReadoutsChangeAtMostOnceASecond() {
        assertTrue(CommanderTacticalDisplay.READOUT_REFRESH_MILLIS >= 1000);
        long[] now = { 0 };
        SteadyLines steady = new SteadyLines(CommanderTacticalDisplay.READOUT_REFRESH_MILLIS, () -> now[0]);
        assertEquals(List.of("HEAT 3"), steady.lines("Wolverine", () -> List.of("HEAT 3")));
        now[0] = 400;
        assertEquals(List.of("HEAT 3"), steady.lines("Wolverine", () -> List.of("HEAT 7")),
              "the same unit's values are held under a second");
        now[0] = 700;
        assertEquals(List.of("GRIFFIN"), steady.lines("Griffin", () -> List.of("GRIFFIN")),
              "another unit is read out at once");
        now[0] = 1200;
        assertEquals(List.of("GRIFFIN"), steady.lines("Griffin", () -> List.of("HEAT 9")));
        now[0] = 1700;
        assertEquals(List.of("HEAT 9"), steady.lines("Griffin", () -> List.of("HEAT 9")),
              "a second after it was last read out, the new value");
    }

    @Test
    void reliefStepsGoUpWithTheGroundAndContoursRunWhereTheLevelChanges() {
        // a hill of level 3 at 0303 on flat ground, with level 1 round it, and a pit of level -2 at 0707
        Hex[] hexes = new Hex[10 * 10];
        Coords hill = new Coords(3, 3);
        Coords pit = new Coords(7, 7);
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 10; x++) {
                Coords at = new Coords(x, y);
                int level = at.equals(hill) ? 3 : ((at.distance(hill) == 1) ? 1 : (at.equals(pit) ? -2 : 0));
                hexes[(y * 10) + x] = new Hex(level, "", "", at);
            }
        }
        TerrainRelief relief = new TerrainRelief(new Board(10, 10, hexes));
        assertEquals(-2, relief.lowest());
        assertEquals(3, relief.highest());
        assertEquals(0, relief.stepOf(pit), "the lowest ground is the darkest step");
        assertTrue(relief.stepOf(hill) > relief.stepOf(hill.translated(0)), "the hill is lighter than its foot");
        assertTrue(relief.stepOf(hill.translated(0)) > relief.stepOf(new Coords(0, 0)));
        assertTrue(relief.stepOf(new Coords(0, 0)) > relief.stepOf(pit));
        // the hill's six sides, the eighteen round the outside of its foot, and the pit's six
        assertEquals(6 + 18 + 6, relief.contours().size());
        for (TerrainRelief.Side side : relief.contours()) {
            assertNotEquals(relief.levelOf(side.hex()), relief.levelOf(side.hex().translated(side.direction())));
        }
        assertTrue(relief.spotHeights().contains(hill));
        assertTrue(relief.spotHeights().contains(pit));
        assertFalse(relief.spotHeights().contains(new Coords(0, 0)));
    }

    @Test
    void measuringGivesRangeInHexesAndMetresAndTheBearing() {
        MeasureTool tool = new MeasureTool();
        assertTrue(tool.measure().isEmpty());
        tool.start(new Coords(4, 4));
        tool.hover(new Coords(4, 0));
        MeasureTool.Measure north = tool.measure().orElseThrow();
        assertEquals(4, north.hexes());
        assertEquals(120, north.metres());
        assertEquals(0, north.bearing());
        // the key repeats while held: the start stays where it was
        tool.start(new Coords(9, 9));
        tool.hover(new Coords(4, 8));
        assertEquals(new Coords(4, 4), tool.measure().orElseThrow().from());
        assertEquals(180, tool.measure().orElseThrow().bearing());
        assertEquals("4 HEX  120 M  BRG 180", tool.measure().orElseThrow().text());
        assertEquals(60, MeasureTool.of(new Coords(0, 0), new Coords(0, 0).translated(1)).bearing());
        tool.stop();
        assertTrue(tool.measure().isEmpty());
        // started off the board, it begins at the first hex the mouse reaches
        tool.start(null);
        tool.hover(new Coords(2, 2));
        tool.hover(new Coords(5, 2));
        assertEquals(new Coords(2, 2), tool.measure().orElseThrow().from());
        assertEquals(3, tool.measure().orElseThrow().hexes());
    }

    @Test
    void aKeptPictureIsPaintedAgainOnlyWhenWhatItShowsThePanOrTheZoomChanges() {
        ScreenLayerCache cache = new ScreenLayerCache(false);
        BufferedImage screen = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = screen.createGraphics();
        AffineTransform view = AffineTransform.getScaleInstance(2, 2);
        int[] painted = { 0 };
        java.util.function.Consumer<Graphics2D> painter = picture -> {
            painted[0]++;
            picture.setColor(Color.RED);
            picture.fillRect(10, 10, 5, 5);
        };
        cache.draw(graphics, view, 200, 100, "a", painter);
        cache.draw(graphics, view, 200, 100, "a", painter);
        assertEquals(1, painted[0]);
        assertEquals(Color.RED.getRGB(), screen.getRGB(12, 12), "the copy lands where it was painted");
        cache.draw(graphics, view, 200, 100, "b", painter);
        assertEquals(2, painted[0], "what it shows changed");
        cache.draw(graphics, AffineTransform.getScaleInstance(3, 3), 200, 100, "b", painter);
        assertEquals(3, painted[0], "the zoom changed");
        cache.draw(graphics, AffineTransform.getScaleInstance(3, 3), 220, 100, "b", painter);
        assertEquals(4, painted[0], "the panel's size changed");
        cache.invalidate();
        cache.draw(graphics, AffineTransform.getScaleInstance(3, 3), 220, 100, "b", painter);
        assertEquals(5, painted[0]);
        assertEquals(5, cache.getBuilds());
        graphics.dispose();
    }

    @Test
    void aSmallPanMovesTheKeptPictureAndOnlyAPanPastItsMarginPaintsItAgain() {
        ScreenLayerCache cache = new ScreenLayerCache(false);
        BufferedImage screen = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = screen.createGraphics();
        AffineTransform[] view = { new AffineTransform() };
        int[] painted = { 0 };
        // a red square at map pixels 50-60, drawn through the pan it was painted with
        java.util.function.Consumer<Graphics2D> painter = picture -> {
            painted[0]++;
            picture.transform(view[0]);
            picture.setColor(Color.RED);
            picture.fillRect(50, 50, 10, 10);
        };
        cache.draw(graphics, view[0], 200, 100, "a", painter);
        view[0] = AffineTransform.getTranslateInstance(-30, -20);
        graphics.setComposite(java.awt.AlphaComposite.Clear);
        graphics.fillRect(0, 0, 200, 100);
        graphics.setComposite(java.awt.AlphaComposite.SrcOver);
        cache.draw(graphics, view[0], 200, 100, "a", painter);
        assertEquals(1, painted[0], "a pan inside the margin only moves the picture");
        assertEquals(Color.RED.getRGB(), screen.getRGB(25, 35), "the square where the pan takes it");
        assertEquals(0, screen.getRGB(55, 55), "and no longer where it was");
        int beyond = ScreenLayerCache.marginFor(200, 100) + 10;
        view[0] = AffineTransform.getTranslateInstance(-beyond, 0);
        cache.draw(graphics, view[0], 200, 100, "a", painter);
        assertEquals(2, painted[0], "a pan past the margin paints it again");
        graphics.dispose();
    }

    private static float hue(Color colour) {
        return Color.RGBtoHSB(colour.getRed(), colour.getGreen(), colour.getBlue(), null)[0];
    }

    /** How far a colour is from grey, 0 to 255. */
    private static int chroma(Color colour) {
        int max = Math.max(colour.getRed(), Math.max(colour.getGreen(), colour.getBlue()));
        int min = Math.min(colour.getRed(), Math.min(colour.getGreen(), colour.getBlue()));
        return max - min;
    }

    private static float saturation(Color colour) {
        return Color.RGBtoHSB(colour.getRed(), colour.getGreen(), colour.getBlue(), null)[1];
    }
}
