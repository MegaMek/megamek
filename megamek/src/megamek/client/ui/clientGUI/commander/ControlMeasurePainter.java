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
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.common.board.Coords;

/**
 * Draws the control measures over the map, in neutral white so they read as the commander's own overlay: a phase line
 * as a heavy line through its hexes with its name at both ends, an objective as a ringed hex, a battle position as a
 * bracketed hex, an area of interest outlined with its name and, if it holds a prepared order, where that sends. A
 * measure being drawn is shown dashed.
 *
 * <p>Only painting lives here.</p>
 */
public final class ControlMeasurePainter implements BoardViewLessMinimapPanel.MapLayer {

    private final ControlMeasures measures;
    private final Supplier<List<Coords>> drawing;
    private final CommanderPalette palette;
    private final CommanderType type;
    private final List<Object[]> labels = new ArrayList<>();

    /**
     * @param measures the control measures
     * @param drawing  the hexes of the measure being drawn, or an empty list
     * @param palette  the colours
     * @param type     the type sizes
     */
    public ControlMeasurePainter(ControlMeasures measures, Supplier<List<Coords>> drawing, CommanderPalette palette,
          CommanderType type) {
        this.measures = measures;
        this.drawing = drawing;
        this.palette = palette;
        this.type = type;
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        labels.clear();
        double pixel = 1.0 / Math.max(0.05, map.getViewport().getScale());
        double radius = map.hexRadius();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (ControlMeasures.Measure measure : measures.measures()) {
            List<Coords> hexes = measure.hexes();
            Point2D.Double first = map.hexCenter(hexes.get(0));
            switch (measure.kind()) {
                case PHASE_LINE -> {
                    Path2D.Double line = new Path2D.Double();
                    line.moveTo(first.x, first.y);
                    for (Coords hex : hexes.subList(1, hexes.size())) {
                        line.lineTo(map.hexCenter(hex).x, map.hexCenter(hex).y);
                    }
                    stroke(graphics, line, pixel, 3.2f, false);
                    Point2D.Double last = map.hexCenter(hexes.get(hexes.size() - 1));
                    labels.add(new Object[] { measure.name(), new Point2D.Double(first.x, first.y - radius) });
                    if (hexes.size() > 1) {
                        labels.add(new Object[] { measure.name(), new Point2D.Double(last.x, last.y - radius) });
                    }
                }
                case OBJECTIVE -> {
                    Ellipse2D ring = new Ellipse2D.Double(first.x - (radius * 1.1), first.y - (radius * 1.1),
                          radius * 2.2, radius * 2.2);
                    stroke(graphics, ring, pixel, 2.4f, false);
                    labels.add(new Object[] { measure.name(), new Point2D.Double(first.x, first.y - (radius * 1.4)) });
                }
                case BATTLE_POSITION -> {
                    Path2D.Double bracket = new Path2D.Double();
                    double size = radius * 1.15;
                    // a U open toward the front: the position's shape in the symbol rules
                    bracket.moveTo(first.x - size, first.y - size);
                    bracket.lineTo(first.x - size, first.y + size);
                    bracket.lineTo(first.x + size, first.y + size);
                    bracket.lineTo(first.x + size, first.y - size);
                    stroke(graphics, bracket, pixel, 2.4f, false);
                    labels.add(new Object[] { measure.name(), new Point2D.Double(first.x, first.y - (radius * 1.4)) });
                }
                case AREA -> {
                    Path2D.Double edges = new Path2D.Double();
                    java.util.Set<Coords> inside = new java.util.HashSet<>(hexes);
                    for (Coords hex : hexes) {
                        for (int direction = 0; direction < 6; direction++) {
                            if (!inside.contains(hex.translated(direction))) {
                                map.appendHexSide(edges, hex, direction);
                            }
                        }
                    }
                    stroke(graphics, edges, pixel, 2f, true);
                    String text = measure.name();
                    if (measure.trigger() != null) {
                        text = Messages.getString("Commander.measure.triggerLabel", measure.name(), measures
                              .measure(measure.trigger().targetId()).map(ControlMeasures.Measure::name).orElse("?"),
                              measure.trigger().fired() ? Messages.getString("Commander.measure.fired") : "");
                    }
                    labels.add(new Object[] { text, measure.center() == null ? first
                          : map.hexCenter(measure.center()) });
                }
            }
        }
        List<Coords> drawn = drawing.get();
        if (!drawn.isEmpty()) {
            Path2D.Double line = new Path2D.Double();
            Point2D.Double start = map.hexCenter(drawn.get(0));
            line.moveTo(start.x, start.y);
            for (Coords hex : drawn) {
                Point2D.Double at = map.hexCenter(hex);
                line.lineTo(at.x, at.y);
                line.append(new Ellipse2D.Double(at.x - (radius * 0.3), at.y - (radius * 0.3), radius * 0.6,
                      radius * 0.6), false);
                line.moveTo(at.x, at.y);
            }
            stroke(graphics, line, pixel, 2f, true);
        }
    }

    private void stroke(Graphics2D graphics, java.awt.Shape shape, double pixel, float width, boolean dashed) {
        graphics.setColor(palette.colour(Role.HALO, 170));
        graphics.setStroke(new BasicStroke((float) ((width + 2.4f) * pixel), BasicStroke.CAP_ROUND,
              BasicStroke.JOIN_ROUND));
        graphics.draw(shape);
        graphics.setColor(palette.colour(Role.HEADING));
        graphics.setStroke(dashed ? new BasicStroke((float) (width * pixel), BasicStroke.CAP_BUTT,
              BasicStroke.JOIN_ROUND, 1f, new float[] { (float) (6 * pixel), (float) (4 * pixel) }, 0f)
              : new BasicStroke((float) (width * pixel), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(shape);
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        if (labels.isEmpty()) {
            return;
        }
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setFont(type.mapLabel());
        FontMetrics metrics = graphics.getFontMetrics();
        for (Object[] label : List.copyOf(labels)) {
            String text = (String) label[0];
            Point2D.Double world = (Point2D.Double) label[1];
            Point2D.Double at = map.getViewport().toScreen(world.x, world.y);
            int width = metrics.stringWidth(text) + 8;
            int x = (int) Math.round(at.x - (width / 2.0));
            int y = (int) Math.round(at.y) - metrics.getHeight();
            graphics.setColor(palette.colour(Role.STRIP));
            graphics.fillRect(x, y, width, metrics.getHeight());
            graphics.setColor(palette.colour(Role.HEADING));
            graphics.drawRect(x, y, width, metrics.getHeight());
            graphics.drawString(text, x + 4, y + metrics.getAscent());
        }
    }
}
