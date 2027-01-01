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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.client.ui.util.UIUtil;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;

/**
 * Makes the Commander map read as a command-and-control display: the terrain dimmed under a dark wash with a faint
 * grid every five hexes, scale marks along all four edges with the hex column and row numbers (the left edge's rows
 * those of the odd columns, the right edge's those of the even columns, half a hex lower), scale bars of ten hexes
 * across (36 m a hex, corner to corner) and up (30 m a hex, flat to flat), a mission clock, and a readout of the hex under the
 * mouse at the top right and of the selected unit at the bottom right. Only painting lives here; {@link HexReadout}
 * and {@link UnitReadout} say what the readouts hold.
 */
public final class CommanderTacticalDisplay implements BoardViewLessMinimapPanel.MapLayer {

    /** Hexes along the scale bars. */
    static final int SCALE_HEXES = 10;
    /** The marks along the scale bars, in hexes from their start. */
    static final int[] SCALE_MARKS = { 0, 1, SCALE_HEXES / 2, SCALE_HEXES };
    /** A hex corner to corner, the way hexes lie across this map, in metres (30 m flat to flat, rounded). */
    static final int HORIZONTAL_METRES_PER_HEX = 36;
    /** The edge strips' depth, in panel pixels, scaled with the GUI so the ruler numbers fit. */
    public static final int RULER = Math.max(16, UIUtil.scaleForGUI(16));
    /** Label steps for the edge marks, the first that leaves labels this far apart is used. */
    private static final int[] LABEL_STEPS = { 1, 2, 5, 10, 20 };
    private static final int LABEL_SPACING = 28;
    private static final int GRID_EVERY = 5;

    /** Level numbers are written on every hex off the flat ground when a hex is at least this wide on the screen. */
    static final double ALL_LEVELS_PIXELS = 40;
    /** Below this width on the screen, only the spot heights get their level. */
    static final double SPOT_LEVELS_PIXELS = 18;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Supplier<Game> game;
    private final OverlayOptions overlay;
    private final Supplier<Coords> hoveredHex;
    private final UnitSelection selection;
    private final HexReadout readout;
    private final UnitReadout unitReadout;
    private volatile Supplier<List<String>> messages = List::of;

    private volatile Supplier<List<String>> unitLines = List::of;
    private volatile Supplier<List<TeamReadout.Section>> teamSections = List::of;
    private volatile Supplier<List<String>> whyLines = List::of;

    /**
     * @param whyLines from now on, the "Why?" answer to show under the hex readout, its first line its heading
     */
    public void setWhyLines(Supplier<List<String>> whyLines) {
        this.whyLines = whyLines;
    }
    private final LongSupplier clock;
    private final CommanderPalette palette;
    private final CommanderType type;
    private final MeasureTool measure;
    private long battleStart = -1;
    // the ground's shape, worked out once for each board
    private Board reliefBoard;
    private TerrainRelief relief;
    private Map<Integer, Path2D.Double> reliefSteps = Map.of();
    private Path2D.Double contours = new Path2D.Double();

    /**
     * @param game       the game
     * @param overlay    whether the dark tactical look is on
     * @param hoveredHex the hex under the mouse, or {@code null}
     * @param selection  the selected units
     * @param readout     what the readout says about a hex
     * @param unitReadout what the readout says about the selected unit
     * @param clock       the time in milliseconds
     * @param palette     the colours
     * @param type        the type sizes
     * @param measure     the measuring tool, drawn while its key is held
     */
    public CommanderTacticalDisplay(Supplier<Game> game, OverlayOptions overlay, Supplier<Coords> hoveredHex,
          UnitSelection selection, HexReadout readout, UnitReadout unitReadout, LongSupplier clock,
          CommanderPalette palette, CommanderType type, MeasureTool measure) {
        this.palette = palette;
        this.type = type;
        this.measure = measure;
        this.unitReadout = unitReadout;
        this.game = game;
        this.overlay = overlay;
        this.hoveredHex = hoveredHex;
        this.selection = selection;
        this.readout = readout;
        this.clock = clock;
        this.hexSteady = new SteadyLines(READOUT_REFRESH_MILLIS, clock);
        this.unitSteady = new SteadyLines(READOUT_REFRESH_MILLIS, clock);
    }

    /**
     * @param teamSections from now on, the parts of the team readout that are on, drawn under the hex readout
     */
    public void setTeamSections(Supplier<List<TeamReadout.Section>> teamSections) {
        this.teamSections = teamSections;
    }

    /**
     * @param unitLines from now on, the unit readout's lines: the unit under the mouse, clicked, or selected
     */
    public void setUnitLines(Supplier<List<String>> unitLines) {
        this.unitLines = unitLines;
    }

    /** The server and radio messages shown at the bottom of the map. */
    static final int MESSAGE_LINES = 8;

    /**
     * @param messages from now on, the server and radio messages, oldest first; the newest {@link #MESSAGE_LINES}
     *                 show at the bottom of the map
     */
    public void setMessages(Supplier<List<String>> messages) {
        this.messages = messages;
    }

    /**
     * @return the colour round the board: the palette's with the tactical look on, else {@code null} for the default
     */
    public @Nullable Color background() {
        return overlay.isTacticalDisplay() ? palette.colour(Role.BACKGROUND) : null;
    }

    private volatile DisplayFilter filter = new DisplayFilter();

    /**
     * @param filter from now on, what the map leaves out: the grid and the level numbers are layers
     */
    public void setFilter(DisplayFilter filter) {
        this.filter = filter;
    }

    @Override
    public Object underUnitsKey() {
        return List.of(overlay.isTacticalDisplay(), palette.getPreset(), filter.shows(DisplayFilter.Layer.GRID),
              filter.shows(DisplayFilter.Layer.LEVELS));
    }

    /** The ground's shape for the board, worked out again only when the board changes. */
    private TerrainRelief reliefOf(Board board, BoardViewLessMinimapPanel map) {
        if ((relief == null) || (reliefBoard != board)) {
            relief = new TerrainRelief(board);
            reliefBoard = board;
            Map<Integer, Path2D.Double> steps = new java.util.HashMap<>();
            for (Map.Entry<Integer, List<Coords>> step : relief.steps().entrySet()) {
                Path2D.Double area = new Path2D.Double();
                step.getValue().forEach(hex -> map.appendHexOutline(area, hex));
                steps.put(step.getKey(), area);
            }
            reliefSteps = steps;
            Path2D.Double lines = new Path2D.Double();
            relief.contours().forEach(side -> map.appendHexSide(lines, side.hex(), side.direction()));
            contours = lines;
        }
        return relief;
    }

    /**
     * @return {@code true} while the map writes the levels itself, so the map's own height numbers are left out
     */
    public boolean writesLevels() {
        return overlay.isTacticalDisplay() && palette.showsRelief();
    }

    private boolean writesLevelNumbers() {
        return writesLevels() && filter.shows(DisplayFilter.Layer.LEVELS);
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        // everything is drawn over the terrain, under the units, or on the screen
    }

    @Override
    public void paintUnderUnits(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        Board board = game.get().getBoard();
        if (!overlay.isTacticalDisplay() || (board == null) || (board.getWidth() == 0)) {
            return;
        }
        double side = map.hexRadius();
        Point2D.Double first = map.hexCenter(new Coords(0, 0));
        Point2D.Double last = map.hexCenter(new Coords(board.getWidth() - 1, board.getHeight() - 1));
        double half = map.hexStep() / 2;
        Rectangle2D.Double area = new Rectangle2D.Double(first.x - side, first.y - half, (last.x - first.x)
              + (2 * side), (last.y - first.y) + (3 * half));
        graphics.setColor(palette.colour(Role.WASH));
        graphics.fill(area);
        if (palette.showsRelief()) {
            // the ground's levels by lightness, a step for each level above the lowest, and a thin line where it
            // changes: no hue spent on it
            reliefOf(board, map);
            Color step = palette.colour(Role.RELIEF);
            for (Map.Entry<Integer, Path2D.Double> level : reliefSteps.entrySet()) {
                graphics.setColor(new Color(step.getRed(), step.getGreen(), step.getBlue(),
                      Math.min(255, step.getAlpha() * level.getKey())));
                graphics.fill(level.getValue());
            }
            graphics.setColor(palette.colour(Role.CONTOUR));
            graphics.setStroke(new BasicStroke((float) (1.0 / Math.max(0.05, map.getViewport().getScale()))));
            graphics.draw(contours);
        }
        // a faint grid every five hexes, like the lines on a plotting board
        Path2D.Double grid = new Path2D.Double();
        for (int column = 0; column < board.getWidth(); column += GRID_EVERY) {
            double x = map.hexCenter(new Coords(column, 0)).x;
            grid.append(new Line2D.Double(x, area.y, x, area.y + area.height), false);
        }
        for (int row = 0; row < board.getHeight(); row += GRID_EVERY) {
            double y = map.hexCenter(new Coords(0, row)).y;
            grid.append(new Line2D.Double(area.x, y, area.x + area.width, y), false);
        }
        if (filter.shows(DisplayFilter.Layer.GRID)) {
            graphics.setColor(palette.colour(Role.GRID));
            graphics.setStroke(new BasicStroke((float) (0.8 / Math.max(0.05, map.getViewport().getScale()))));
            graphics.draw(grid);
        }
    }

    /** The level numbers, on the screen so they keep their size: the spot heights, and every level when zoomed in. */
    @Override
    public void paintUnderUnitsScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        Board board = game.get().getBoard();
        if (!writesLevelNumbers() || (board == null) || (board.getWidth() == 0)) {
            return;
        }
        TerrainRelief shape = reliefOf(board, map);
        MapViewport viewport = map.getViewport();
        double hexPixels = map.hexStep() * viewport.getScale();
        if (hexPixels < SPOT_LEVELS_PIXELS) {
            return;
        }
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        java.util.Collection<Coords> written = (hexPixels >= ALL_LEVELS_PIXELS) ? shape.levels().keySet()
              : shape.spotHeights();
        Color halo = palette.colour(Role.HALO);
        Color text = palette.colour(Role.LEVEL_TEXT);
        java.awt.Rectangle visible = graphics.getClipBounds();
        for (Coords hex : written) {
            int level = shape.levelOf(hex);
            // the flat ground at level 0 is left unwritten
            if (level == 0) {
                continue;
            }
            Point2D.Double center = viewport.toScreen(map.hexCenter(hex).x, map.hexCenter(hex).y);
            // the picture these go in reaches past the panel by its clip
            if ((visible != null) ? !visible.contains(center) : ((center.x < 0) || (center.y < 0)
                  || (center.x > map.getWidth()) || (center.y > map.getHeight()))) {
                continue;
            }
            String number = String.valueOf(level);
            // low in the hex, clear of a unit's symbol in its middle, with a dark edge over any ground
            float x = (float) (center.x - (metrics.stringWidth(number) / 2.0));
            float y = (float) (center.y + (hexPixels * 0.42));
            graphics.setColor(halo);
            graphics.drawString(number, x - 1, y);
            graphics.drawString(number, x + 1, y);
            graphics.drawString(number, x, y - 1);
            graphics.drawString(number, x, y + 1);
            graphics.setColor(text);
            graphics.drawString(number, x, y);
        }
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        Board board = game.get().getBoard();
        if ((board == null) || (board.getWidth() == 0)) {
            return;
        }
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (overlay.hidesHud()) {
            // a clean map: the measuring line stays, as it is asked for
            paintMeasure(graphics, map);
            return;
        }
        paintRulers(graphics, map, board);
        paintScaleBar(graphics, map);
        paintVerticalScale(graphics, map);
        paintMessages(graphics, map);
        paintClock(graphics);
        paintReadout(graphics, map);
        paintUnitReadout(graphics, map);
        paintMeasure(graphics, map);
        if (overlay.showsColourKey()) {
            paintColourKey(graphics, map);
        }
    }

    /** The measuring line while its key is held: from where it started to the hex under the mouse, with its range. */
    private void paintMeasure(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        java.util.Optional<MeasureTool.Measure> measured = measure.measure();
        if (measured.isEmpty()) {
            return;
        }
        MeasureTool.Measure result = measured.get();
        MapViewport viewport = map.getViewport();
        Point2D.Double from = viewport.toScreen(map.hexCenter(result.from()).x, map.hexCenter(result.from()).y);
        Point2D.Double to = viewport.toScreen(map.hexCenter(result.to()).x, map.hexCenter(result.to()).y);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Line2D.Double line = new Line2D.Double(from, to);
        // a dark edge keeps the line readable over any ground
        graphics.setColor(palette.colour(Role.HALO));
        graphics.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(line);
        graphics.setColor(palette.colour(Role.MEASURE));
        graphics.setStroke(new BasicStroke(1.6f));
        graphics.draw(line);
        double hexPixels = map.hexRadius() * viewport.getScale();
        for (Point2D.Double end : List.of(from, to)) {
            graphics.draw(new java.awt.geom.Ellipse2D.Double(end.x - (hexPixels * 0.6), end.y - (hexPixels * 0.6),
                  hexPixels * 1.2, hexPixels * 1.2));
        }
        String text = result.text();
        graphics.setFont(type.value());
        FontMetrics metrics = graphics.getFontMetrics();
        int width = metrics.stringWidth(text) + 12;
        int height = metrics.getHeight() + 6;
        int x = (int) Math.round(to.x + (hexPixels * 0.8));
        int y = (int) Math.round(to.y - (hexPixels * 0.8) - height);
        // kept on the screen
        x = Math.max(RULER + 8, Math.min(x, map.getWidth() - RULER - 8 - width));
        y = Math.max(RULER + 8, Math.min(y, map.getHeight() - RULER - 8 - height));
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, x, y, width, height, 6, 6);
        graphics.setColor(palette.colour(Role.MEASURE));
        Boxes.draw(graphics, x, y, width, height, 6, 6);
        ReadoutText.paint(graphics, text, x + 6, y + 3 + metrics.getAscent(), palette.colour(Role.LABEL),
              palette.colour(Role.MEASURE));
    }

    /** The colour key, at the left of the map: each colour with its shape and what it means. */
    private void paintColourKey(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        List<ColourKey.Entry> entries = ColourKey.entries();
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        int row = Math.max(metrics.getHeight() + 4, UIUtil.scaleForGUI(18));
        int sample = UIUtil.scaleForGUI(34);
        int width = 0;
        for (ColourKey.Entry entry : entries) {
            width = Math.max(width, metrics.stringWidth(entry.name()));
        }
        String title = Messages.getString("Commander.key.title");
        graphics.setFont(type.value());
        FontMetrics titleMetrics = graphics.getFontMetrics();
        width = Math.max(width + sample + 14, titleMetrics.stringWidth(title)) + 16;
        int height = (row * entries.size()) + titleMetrics.getHeight() + 14;
        int x = RULER + 10;
        int y = Math.max(clockBottom + 8, (map.getHeight() - height) / 2);
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, x, y, width, height, 6, 6);
        graphics.setColor(palette.colour(Role.CHROME));
        Boxes.draw(graphics, x, y, width, height, 6, 6);
        graphics.setColor(palette.colour(Role.HEADING));
        graphics.drawString(title, x + 8, y + 5 + titleMetrics.getAscent());
        graphics.setFont(type.label());
        int top = y + titleMetrics.getHeight() + 8;
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int index = 0; index < entries.size(); index++) {
            ColourKey.Entry entry = entries.get(index);
            int rowTop = top + (index * row);
            paintKeySample(graphics, entry, x + 8, rowTop + 2, sample, row - 4);
            graphics.setColor(palette.colour(Role.VALUE));
            graphics.drawString(entry.name(), x + 8 + sample + 8, rowTop + ((row + metrics.getAscent()) / 2) - 2);
        }
    }

    private void paintKeySample(Graphics2D graphics, ColourKey.Entry entry, int x, int y, int width, int height) {
        Color colour = palette.colour(entry.role());
        double middleX = x + (width / 2.0);
        double middleY = y + (height / 2.0);
        graphics.setStroke(new BasicStroke(1.5f));
        switch (entry.sample()) {
            case FRAME_OWN -> {
                graphics.setColor(colour);
                graphics.fillRect((int) middleX - 8, (int) middleY - 5, 16, 10);
                graphics.setColor(palette.colour(Role.HEADING));
                graphics.drawRect((int) middleX - 8, (int) middleY - 5, 16, 10);
            }
            case FRAME_ENEMY -> {
                Path2D.Double diamond = new Path2D.Double();
                diamond.moveTo(middleX, middleY - 7);
                diamond.lineTo(middleX + 7, middleY);
                diamond.lineTo(middleX, middleY + 7);
                diamond.lineTo(middleX - 7, middleY);
                diamond.closePath();
                graphics.setColor(colour);
                graphics.fill(diamond);
                graphics.setColor(palette.colour(Role.HEADING));
                graphics.draw(diamond);
            }
            case LOST_TRACK -> {
                java.awt.Shape diamond = CommanderSymbols.frameShape(CommanderSymbols.Frame.ENEMY,
                      new Point2D.Double(middleX - 6, middleY), 6);
                graphics.setColor(palette.colour(Role.ENEMY, 150));
                graphics.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
                      new float[] { 3f, 2f }, 0f));
                graphics.draw(diamond);
                graphics.setFont(type.label().deriveFont(Math.max(9f, type.label().getSize2D() - 2)));
                graphics.setColor(palette.colour(Role.ENEMY));
                graphics.drawString("-2R", (int) middleX + 2, (int) middleY + 4);
                graphics.setFont(type.label());
            }
            case SENSOR_CONTACT -> {
                java.awt.Shape foil = CommanderSymbols.frameShape(CommanderSymbols.Frame.UNKNOWN,
                      new Point2D.Double(middleX, middleY), 7);
                graphics.setColor(palette.colour(Role.STRIP));
                graphics.fill(foil);
                graphics.setColor(colour);
                graphics.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
                      new float[] { 3f, 2f }, 0f));
                graphics.draw(foil);
            }
            case RING -> {
                graphics.setColor(colour);
                graphics.setStroke(new BasicStroke(2f));
                graphics.drawOval((int) middleX - 6, (int) middleY - 6, 12, 12);
            }
            case DASHED -> {
                graphics.setColor(colour);
                graphics.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 1f,
                      new float[] { 5f, 4f }, 0f));
                graphics.drawLine(x, (int) middleY, x + width, (int) middleY);
            }
            case PAIRING -> {
                graphics.setColor(colour);
                graphics.drawLine(x, (int) middleY, x + width - 8, (int) middleY);
                graphics.drawLine(x + width - 8, (int) middleY - 5, x + width - 4, (int) middleY - 5);
                graphics.drawLine(x + width - 8, (int) middleY + 5, x + width - 4, (int) middleY + 5);
                graphics.drawLine(x + width - 4, (int) middleY - 5, x + width - 4, (int) middleY + 5);
            }
            case FILL -> {
                graphics.setColor(colour);
                graphics.fillRect(x, y + 2, width, height - 4);
            }
            case BANDS -> {
                int band = width / 4;
                boolean isEnemy = entry.role() == Role.ENEMY;
                for (WeaponReach.Band each : List.of(WeaponReach.Band.SHORT, WeaponReach.Band.MEDIUM,
                      WeaponReach.Band.LONG, WeaponReach.Band.EXTREME)) {
                    int left = x + ((each.ordinal() - WeaponReach.Band.SHORT.ordinal()) * band);
                    graphics.setPaint(RangePalette.fill(each, isEnemy));
                    graphics.fillRect(left, y + 1, band - 1, height - 2);
                    graphics.setColor(palette.colour(Role.HEADING));
                    graphics.setFont(type.label().deriveFont(java.awt.Font.BOLD,
                          Math.max(9f, type.label().getSize2D() - 2)));
                    FontMetrics metrics = graphics.getFontMetrics();
                    graphics.drawString(each.label(), left + ((band - metrics.stringWidth(each.label())) / 2),
                          (int) middleY + (metrics.getAscent() / 2) - 1);
                }
                graphics.setFont(type.label());
            }
            case HATCH -> {
                graphics.setPaint(RangePalette.fill(WeaponReach.Band.MINIMUM, false));
                graphics.fillRect(x, y + 1, width, height - 2);
            }
            case HEALTH -> {
                int barHeight = Math.max(3, height / 4);
                Role[] bands = { Role.HEALTH_WHOLE, Role.HEALTH_WOUNDED, Role.HEALTH_CRITICAL };
                double[] shares = { 0.9, 0.55, 0.2 };
                for (int index = 0; index < 3; index++) {
                    int top = y + (index * (barHeight + 1));
                    graphics.setColor(palette.colour(Role.HEALTH_BACK));
                    graphics.fillRect(x, top, width, barHeight);
                    graphics.setColor(palette.colour(bands[index]));
                    graphics.fillRect(x, top, (int) Math.round(width * shares[index]), barHeight);
                }
            }
            case CONTOUR -> {
                graphics.setColor(palette.colour(Role.RELIEF, 60));
                graphics.fillRect(x + (width / 2), y + 1, width / 2, height - 2);
                graphics.setColor(colour);
                graphics.setStroke(new BasicStroke(1f));
                graphics.drawLine(x + (width / 2), y + 1, x + (width / 2), y + height - 1);
            }
            case P1 -> PriorityGlyph.paint(graphics, 1, middleX, middleY, Math.min(14, height), colour);
            case P2 -> PriorityGlyph.paint(graphics, 2, middleX, middleY, Math.min(14, height), colour);
            case P3 -> PriorityGlyph.paint(graphics, 3, middleX, middleY, Math.min(12, height), colour);
        }
    }

    /** The selected unit, bottom right. */
    private void paintUnitReadout(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        // its first line names the unit: another unit is read out at once, the same one at most once a second
        List<String> now = unitLines.get();
        List<String> lines = unitSteady.lines(now.isEmpty() ? null : now.get(0), () -> now);
        if (lines.isEmpty()) {
            return;
        }
        graphics.setFont(type.value());
        FontMetrics metrics = graphics.getFontMetrics();
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, metrics.stringWidth(line));
        }
        int lineHeight = metrics.getHeight();
        int boxWidth = width + 16;
        int boxHeight = (lineHeight * lines.size()) + 10;
        int x = map.getWidth() - RULER - 10 - boxWidth;
        int y = map.getHeight() - RULER - 8 - boxHeight;
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, x, y, boxWidth, boxHeight, 6, 6);
        graphics.setColor(palette.colour(Role.CHROME));
        Boxes.draw(graphics, x, y, boxWidth, boxHeight, 6, 6);
        for (int index = 0; index < lines.size(); index++) {
            int baseline = y + 5 + metrics.getAscent() + (index * lineHeight);
            if (index == 0) {
                // the unit's name stands out
                graphics.setColor(palette.colour(Role.HEADING));
                graphics.drawString(lines.get(index), x + 8, baseline);
            } else {
                ReadoutText.paint(graphics, lines.get(index), x + 8, baseline, palette.colour(Role.LABEL),
                      palette.colour(Role.VALUE));
            }
        }
    }

    /** Scale marks along the four edges: column numbers top and bottom, row numbers left and right. */
    private void paintRulers(Graphics2D graphics, BoardViewLessMinimapPanel map, Board board) {
        int width = map.getWidth();
        int height = map.getHeight();
        graphics.setColor(palette.colour(Role.STRIP));
        graphics.fillRect(0, 0, width, RULER);
        graphics.fillRect(0, height - RULER, width, RULER);
        graphics.fillRect(0, RULER, RULER + 6, height - (2 * RULER));
        graphics.fillRect(width - RULER - 6, RULER, RULER + 6, height - (2 * RULER));
        MapViewport viewport = map.getViewport();
        double hexPixels = map.hexStep() * viewport.getScale();
        int step = labelStep(hexPixels);
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        graphics.setStroke(new BasicStroke(1f));
        for (int column = 0; column < board.getWidth(); column++) {
            double x = viewport.toScreen(map.hexCenter(new Coords(column, 0)).x, 0).x;
            if ((x < RULER + 6) || (x > width - RULER - 6)) {
                continue;
            }
            boolean labelled = ((column + 1) % step) == 0;
            int tick = labelled ? 6 : 3;
            graphics.setColor(palette.colour(Role.CHROME));
            graphics.drawLine((int) x, RULER - tick, (int) x, RULER);
            graphics.drawLine((int) x, height - RULER, (int) x, (height - RULER) + tick);
            if (labelled) {
                String text = String.format("%02d", column + 1);
                graphics.setColor(palette.colour(Role.VALUE));
                graphics.drawString(text, (int) x - (metrics.stringWidth(text) / 2), metrics.getAscent() - 1);
                graphics.drawString(text, (int) x - (metrics.stringWidth(text) / 2), height - 2);
            }
        }
        // the left ruler marks the rows of the odd columns (01, 03...); the right one those of the even columns (02,
        // 04...), which stand half a hex lower
        int evenColumn = Math.min(1, board.getWidth() - 1);
        for (int row = 0; row < board.getHeight(); row++) {
            boolean labelled = ((row + 1) % step) == 0;
            int tick = labelled ? 6 : 3;
            String text = String.format("%02d", row + 1);
            double left = viewport.toScreen(0, map.hexCenter(new Coords(0, row)).y).y;
            if ((left >= RULER + 4) && (left <= height - RULER - 4)) {
                graphics.setColor(palette.colour(Role.CHROME));
                graphics.drawLine(RULER + 6 - tick, (int) left, RULER + 6, (int) left);
                if (labelled) {
                    graphics.setColor(palette.colour(Role.VALUE));
                    graphics.drawString(text, 2, (int) left + (metrics.getAscent() / 2) - 1);
                }
            }
            double right = viewport.toScreen(0, map.hexCenter(new Coords(evenColumn, row)).y).y;
            if ((right >= RULER + 4) && (right <= height - RULER - 4)) {
                graphics.setColor(palette.colour(Role.CHROME));
                graphics.drawLine(width - RULER - 6, (int) right, (width - RULER - 6) + tick, (int) right);
                if (labelled) {
                    graphics.setColor(palette.colour(Role.VALUE));
                    graphics.drawString(text, width - metrics.stringWidth(text) - 2,
                          (int) right + (metrics.getAscent() / 2) - 1);
                }
            }
        }
    }

    /**
     * @return how many hexes apart the edge labels go so they do not crowd: 1, 2, 5, 10 or 20
     */
    static int labelStep(double hexPixels) {
        for (int step : LABEL_STEPS) {
            if ((step * hexPixels) >= LABEL_SPACING) {
                return step;
            }
        }
        return LABEL_STEPS[LABEL_STEPS.length - 1];
    }

    /**
     * Ten hexes across: a hex measured corner to corner, 36 m, which is how hexes lie along this map's width; marks at
     * one hex (36m), five (180m) and ten (360m).
     */
    private void paintScaleBar(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        double hexPixels = map.hexWidth() * map.getViewport().getScale();
        int left = RULER + 18;
        int baseline = map.getHeight() - RULER - 14;
        int length = (int) Math.round(hexPixels * SCALE_HEXES);
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, left - 8, baseline - 24, length + 48, 34, 6, 6);
        graphics.setColor(palette.colour(Role.CHROME));
        graphics.setStroke(new BasicStroke(1.5f));
        graphics.drawLine(left, baseline, left + length, baseline);
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        for (int hexes : SCALE_MARKS) {
            int x = left + (int) Math.round(hexPixels * hexes);
            graphics.setColor(palette.colour(Role.CHROME));
            graphics.drawLine(x, baseline - ((hexes == 0) ? 5 : 8), x, baseline + 3);
            String text = scaleLabel(hexes, HORIZONTAL_METRES_PER_HEX);
            if (text != null) {
                graphics.setColor(palette.colour(Role.VALUE));
                graphics.drawString(text, x - (metrics.stringWidth(text) / 2), baseline - 10);
            }
        }
        // the first hex filled: the step each mark counts in
        graphics.setColor(palette.colour(Role.CHROME, 120));
        graphics.fillRect(left, baseline - 2, (int) Math.round(hexPixels), 4);
    }

    /**
     * Ten hexes up the map: a hex is 30 m flat to flat, which on this map runs up and down, so each step of this bar is
     * exactly one row of hexes; marks at one hex (30m), five (150m) and ten (300m).
     */
    private void paintVerticalScale(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        double hexPixels = map.hexStep() * map.getViewport().getScale();
        int x = RULER + 18;
        int bottom = map.getHeight() - RULER - 14 - 30;
        int length = (int) Math.round(hexPixels * SCALE_HEXES);
        int top = Math.max(RULER + 40, bottom - length);
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, x - 8, top - 8, 52, (bottom - top) + 16, 6, 6);
        graphics.setColor(palette.colour(Role.CHROME));
        graphics.setStroke(new BasicStroke(1.5f));
        graphics.drawLine(x, bottom, x, top);
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        // a small tick at every row, the 30 m steps; the labelled ticks as on the bar along the bottom
        graphics.setStroke(new BasicStroke(1f));
        for (int hexes = 0; hexes <= SCALE_HEXES; hexes++) {
            int y = bottom - (int) Math.round(hexPixels * hexes);
            if (y < top) {
                break;
            }
            String text = scaleLabel(hexes, HexReadout.METRES_PER_HEX);
            boolean tall = (hexes == 0) || (scaleLabel(hexes, HexReadout.METRES_PER_HEX) != null);
            graphics.setColor(palette.colour(Role.CHROME));
            graphics.drawLine(x - ((tall) ? 6 : 3), y, x + 3, y);
            if (text != null) {
                graphics.setColor(palette.colour(Role.VALUE));
                graphics.drawString(text, x + 6, y + (metrics.getAscent() / 2) - 1);
            }
        }
    }

    /** The newest server and radio messages, bottom left, above the scale bar. */
    private void paintMessages(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        List<String> all = messages.get();
        List<String> newest = all.subList(Math.max(0, all.size() - MESSAGE_LINES), all.size());
        if (newest.isEmpty()) {
            return;
        }
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        int lineHeight = metrics.getHeight();
        int x = RULER + 82;
        int bottom = map.getHeight() - RULER - 14 - 34;
        int width = 0;
        for (String line : newest) {
            width = Math.max(width, metrics.stringWidth(line));
        }
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, x - 6, bottom - (newest.size() * lineHeight) - 2 + metrics.getDescent(), width + 12,
              (newest.size() * lineHeight) + 6, 6, 6);
        for (int index = 0; index < newest.size(); index++) {
            int y = bottom - ((newest.size() - 1 - index) * lineHeight);
            graphics.setColor(palette.colour(Role.MESSAGE));
            graphics.drawString(newest.get(index), x, y);
        }
    }

    /**
     * @param hexes         hexes from the bar's start
     * @param metresPerHex  the metres a hex stands for along the bar: 36 across, corner to corner; 30 up and down,
     *                      flat to flat
     *
     * @return the label of the mark that far along, or {@code null} where there is no labelled mark
     */
    static @Nullable String scaleLabel(int hexes, int metresPerHex) {
        if ((hexes == 1) || (hexes == (SCALE_HEXES / 2)) || (hexes == SCALE_HEXES)) {
            return Messages.getString("Commander.scale.metres", hexes * metresPerHex);
        }
        return null;
    }

    /** The mission clock: round and phase, the time of day, and the time since the battle began. */
    private void paintClock(Graphics2D graphics) {
        Game current = game.get();
        long now = clock.getAsLong();
        if ((battleStart < 0) && (current.getCurrentRound() >= 1)) {
            battleStart = now;
        }
        long elapsed = (battleStart < 0) ? 0 : (now - battleStart) / 1000;
        String text = Messages.getString("Commander.clock", String.format("%02d", Math.max(0,
                    current.getCurrentRound())), current.getPhase().localizedName().toUpperCase(),
              CLOCK.format(LocalTime.now()), String.format("%02d:%02d:%02d", elapsed / 3600, (elapsed / 60) % 60,
                    elapsed % 60));
        graphics.setFont(type.clock());
        FontMetrics metrics = graphics.getFontMetrics();
        int x = RULER + 10;
        int y = RULER + 6;
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, x - 6, y, metrics.stringWidth(text) + 12, metrics.getHeight() + 6, 6, 6);
        ReadoutText.paint(graphics, text, x, y + 3 + metrics.getAscent(), palette.colour(Role.LABEL),
              palette.colour(Role.VALUE));
        clockBottom = y + metrics.getHeight() + 6;
    }

    /**
     * The readouts are worked out again only when what they show changes - the hex, the selection, the unit - or
     * this often: values that change faster than once a second cannot be read.
     */
    static final long READOUT_REFRESH_MILLIS = 1000;
    // where the mission clock's box ends, for the boxes under it
    private int clockBottom = RULER + 30;
    private final SteadyLines hexSteady;
    private final SteadyLines unitSteady;

    /** The hex readout's lines, kept between paints: working them out reads every unit's reach. */
    private List<String> hexLines() {
        Coords hex = hoveredHex.get();
        List<Integer> selected = List.copyOf(selection.getIds());
        return hexSteady.lines(java.util.Arrays.asList(hex, selected), () -> readout.lines(hex, selected));
    }

    /** What is at the hex under the mouse, top right, with the team readout: its plan top left, the rest under it. */
    private void paintReadout(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        List<String> lines = hexLines();
        int bottom = RULER + 6;
        if (!lines.isEmpty()) {
            bottom = paintBox(graphics, map, lines, Set.of(), bottom, false);
        }
        List<String> why = whyLines.get();
        if (!why.isEmpty()) {
            bottom = paintBox(graphics, map, why, Set.of(0), bottom + 6, false);
        }
        List<TeamReadout.Section> sections = teamSections.get();
        paintSections(graphics, map, sections.stream().filter(section -> !section.topLeft()).toList(), false,
              bottom + 6);
        // the bot's plan at the top left, under the mission clock
        int underClock = clockBottom + 6;
        paintSections(graphics, map, sections.stream().filter(TeamReadout.Section::topLeft).toList(), true,
              underClock);
    }

    /**
     * @return a line cut at spaces into pieces no wider than the width, each after the first indented
     */
    static List<String> wrap(String line, FontMetrics metrics, int width) {
        if (metrics.stringWidth(line) <= width) {
            return List.of(line);
        }
        List<String> pieces = new java.util.ArrayList<>();
        StringBuilder piece = new StringBuilder();
        for (String word : line.split(" ")) {
            String candidate = piece.isEmpty() ? word : (piece + " " + word);
            if (!piece.isEmpty() && (metrics.stringWidth(candidate) > width)) {
                pieces.add(piece.toString());
                piece = new StringBuilder("  " + word);
            } else {
                piece = new StringBuilder(candidate);
            }
        }
        if (!piece.isEmpty()) {
            pieces.add(piece.toString());
        }
        return pieces;
    }

    /** Parts of the team readout in one box, each under its heading, at the left or right of the map. */
    private void paintSections(Graphics2D graphics, BoardViewLessMinimapPanel map,
          List<TeamReadout.Section> sections, boolean left, int top) {
        if (sections.isEmpty()) {
            return;
        }
        List<String> teamLines = new java.util.ArrayList<>();
        Set<Integer> headings = new java.util.HashSet<>();
        for (TeamReadout.Section section : sections) {
            headings.add(teamLines.size());
            teamLines.add(section.title());
            teamLines.addAll(section.lines());
        }
        paintBox(graphics, map, teamLines, headings, top, left);
    }

    /**
     * A box of lines at the left or right of the map, its top at {@code top}; the lines at the given places are
     * headings, drawn brighter.
     *
     * @return where the box ends
     */
    private int paintBox(Graphics2D graphics, BoardViewLessMinimapPanel map, List<String> given,
          Set<Integer> givenHeadings, int top, boolean left) {
        graphics.setFont(type.value());
        FontMetrics metrics = graphics.getFontMetrics();
        // lines too long for a third of the map are wrapped at a space, the rest indented
        int widest = Math.max(UIUtil.scaleForGUI(260), map.getWidth() / 3);
        List<String> lines = new java.util.ArrayList<>();
        Set<Integer> headings = new java.util.HashSet<>();
        for (int index = 0; index < given.size(); index++) {
            if (givenHeadings.contains(index)) {
                headings.add(lines.size());
            }
            lines.addAll(wrap(given.get(index), metrics, widest));
        }
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, metrics.stringWidth(line));
        }
        int lineHeight = metrics.getHeight();
        int boxWidth = width + 16;
        int boxHeight = (lineHeight * lines.size()) + 10;
        // on the left in line with the mission clock's box, on the right clear of the edge marks
        int x = left ? (RULER + 4) : (map.getWidth() - RULER - 10 - boxWidth);
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, x, top, boxWidth, boxHeight, 6, 6);
        graphics.setColor(palette.colour(Role.CHROME));
        Boxes.draw(graphics, x, top, boxWidth, boxHeight, 6, 6);
        for (int index = 0; index < lines.size(); index++) {
            int baseline = top + 5 + metrics.getAscent() + (index * lineHeight);
            if (headings.contains(index)) {
                graphics.setColor(palette.colour(Role.HEADING));
                graphics.drawString(lines.get(index), x + 8, baseline);
            } else {
                ReadoutText.paint(graphics, lines.get(index), x + 8, baseline, palette.colour(Role.LABEL),
                      palette.colour(Role.VALUE));
            }
        }
        return top + boxHeight;
    }
}
