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
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;

/**
 * The alerts on the map: each unacknowledged alert's priority mark at its unit's corner, tied to it by a dotted line,
 * flashing about twice a second until acknowledged - or, with reduced flashing, a steady bright ring. An alert whose
 * unit is off the screen shows as an arrow on the edge ruler, pointing at it, with its mark. Text never flashes.
 *
 * <p>Only painting lives here.</p>
 */
public final class AlertMarkers implements BoardViewLessMinimapPanel.MapLayer {

    /** One flash, on then off, in milliseconds: about 2 Hz. */
    public static final long FLASH_MILLIS = 500;

    private final CommanderEvents events;
    private final CommanderPalette palette;
    private final CommanderType type;
    private final OverlayOptions overlay;
    private final LongSupplier clock;
    private final Supplier<Integer> highlighted;
    private volatile List<Rectangle> lastMarks = List.of();
    private volatile DisplayFilter filter = new DisplayFilter();

    /**
     * @param filter from now on, what the map leaves out: the alert marks are a layer
     */
    public void setFilter(DisplayFilter filter) {
        this.filter = filter;
    }

    /**
     * @param events      the alerts
     * @param palette     the colours
     * @param type        the type sizes
     * @param overlay     whether flashing is reduced
     * @param clock       the time in milliseconds
     * @param highlighted the unit of the alert under the mouse in the list, or {@code null}
     */
    public AlertMarkers(CommanderEvents events, CommanderPalette palette, CommanderType type, OverlayOptions overlay,
          LongSupplier clock, Supplier<Integer> highlighted) {
        this.events = events;
        this.palette = palette;
        this.type = type;
        this.overlay = overlay;
        this.clock = clock;
        this.highlighted = highlighted;
    }

    /**
     * @return {@code true} in the lit half of each flash
     */
    public static boolean isLit(long now) {
        return ((now / (FLASH_MILLIS / 2)) % 2) == 0;
    }

    /** @return where the marks were drawn last, on the screen, so a flash repaints only them */
    public List<Rectangle> lastMarks() {
        return lastMarks;
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        // everything is drawn on the screen, at a size that does not change with the zoom
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        List<Rectangle> marks = new ArrayList<>();
        if (!filter.shows(DisplayFilter.Layer.ALERT_MARKS)) {
            lastMarks = marks;
            return;
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        MapViewport viewport = map.getViewport();
        double radius = map.hexRadius() * viewport.getScale();
        int size = Math.max(type.label().getSize() + 2, (int) Math.round(radius * 0.9));
        boolean lit = overlay.reducesFlashing() || isLit(clock.getAsLong());
        java.util.Set<Integer> marked = new java.util.HashSet<>();
        for (CommanderEvents.Event event : events.open()) {
            for (int unitId : event.unitIds()) {
                // one mark a unit: its most urgent alert
                if (!marked.add(unitId)) {
                    continue;
                }
                Point2D.Double world = map.paintedUnitCenter(unitId);
                if (world == null) {
                    continue;
                }
                Point2D.Double at = viewport.toScreen(world.x, world.y);
                int priority = event.priority().number();
                java.awt.Color colour = palette.colour(CommanderAlertList.alertRole(event.priority()));
                int ruler = CommanderTacticalDisplay.RULER + 4;
                boolean onScreen = (at.x >= ruler) && (at.y >= ruler) && (at.x <= map.getWidth() - ruler)
                      && (at.y <= map.getHeight() - ruler);
                if (onScreen) {
                    Point2D.Double corner = new Point2D.Double(at.x + (radius * 1.15), at.y - (radius * 1.15));
                    // the dotted tie from the mark to its unit
                    graphics.setColor(colour);
                    graphics.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                          new float[] { 1f, 3f }, 0f));
                    graphics.draw(new Line2D.Double(at, corner));
                    if (overlay.reducesFlashing()) {
                        // a steady bright ring in place of the flash
                        graphics.setStroke(new BasicStroke(2.4f));
                        graphics.draw(new Ellipse2D.Double(at.x - (radius * 1.2), at.y - (radius * 1.2),
                              radius * 2.4, radius * 2.4));
                    }
                    if (lit) {
                        PriorityGlyph.paint(graphics, priority, corner.x, corner.y, size, colour);
                    }
                    marks.add(new Rectangle((int) (at.x - (radius * 1.3)) - 2, (int) (corner.y - size) - 2,
                          (int) (radius * 2.6) + size + 4, (int) (at.y - corner.y + (radius * 1.3)) + size + 4));
                } else {
                    marks.add(paintEdgeArrow(graphics, map, at, priority, colour, size, lit));
                }
            }
        }
        Integer hovered = highlighted.get();
        if (hovered != null) {
            Point2D.Double world = map.paintedUnitCenter(hovered);
            if (world != null) {
                Point2D.Double at = viewport.toScreen(world.x, world.y);
                graphics.setColor(palette.colour(Role.HEADING));
                graphics.setStroke(new BasicStroke(2f));
                graphics.draw(new Ellipse2D.Double(at.x - (radius * 1.5), at.y - (radius * 1.5), radius * 3,
                      radius * 3));
            }
        }
        lastMarks = marks;
    }

    /** An alert for a unit off the screen: an arrow on the edge ruler pointing at it, with its mark. */
    private Rectangle paintEdgeArrow(Graphics2D graphics, BoardViewLessMinimapPanel map, Point2D.Double at,
          int priority, java.awt.Color colour, int size, boolean lit) {
        double inset = CommanderTacticalDisplay.RULER + size;
        Point2D.Double middle = new Point2D.Double(map.getWidth() / 2.0, map.getHeight() / 2.0);
        Point2D.Double edge = edgePoint(middle, at, inset, map.getWidth(), map.getHeight());
        double angle = Math.atan2(at.y - middle.y, at.x - middle.x);
        Path2D.Double arrow = new Path2D.Double();
        double length = size * 0.9;
        arrow.moveTo(edge.x + (Math.cos(angle) * length), edge.y + (Math.sin(angle) * length));
        arrow.lineTo(edge.x + (Math.cos(angle + 2.5) * length * 0.6), edge.y + (Math.sin(angle + 2.5) * length * 0.6));
        arrow.lineTo(edge.x + (Math.cos(angle - 2.5) * length * 0.6), edge.y + (Math.sin(angle - 2.5) * length * 0.6));
        arrow.closePath();
        graphics.setColor(colour);
        graphics.fill(arrow);
        graphics.setColor(palette.colour(Role.HALO));
        graphics.setStroke(new BasicStroke(1f));
        graphics.draw(arrow);
        if (lit) {
            PriorityGlyph.paint(graphics, priority, edge.x - (Math.cos(angle) * size * 0.9),
                  edge.y - (Math.sin(angle) * size * 0.9), size, colour);
        }
        return new Rectangle((int) (edge.x - (2 * size)), (int) (edge.y - (2 * size)), 4 * size, 4 * size);
    }

    /**
     * @return where the line from the middle of the screen to a point off it crosses the edge, kept this far inside
     */
    static Point2D.Double edgePoint(Point2D.Double middle, Point2D.Double target, double inset, double width,
          double height) {
        double dx = target.x - middle.x;
        double dy = target.y - middle.y;
        double halfWidth = (width / 2.0) - inset;
        double halfHeight = (height / 2.0) - inset;
        double scale = Math.min((dx == 0) ? Double.MAX_VALUE : (halfWidth / Math.abs(dx)),
              (dy == 0) ? Double.MAX_VALUE : (halfHeight / Math.abs(dy)));
        scale = Math.min(1.0, scale);
        return new Point2D.Double(middle.x + (dx * scale), middle.y + (dy * scale));
    }

    /**
     * @return the open alert's unit after the given one, for the next-alert key, most urgent first; or the first
     */
    public static @Nullable CommanderEvents.Event next(List<CommanderEvents.Event> open,
          @Nullable Integer currentId) {
        List<CommanderEvents.Event> withUnits = open.stream().filter(event -> event.unitId().isPresent()).toList();
        if (withUnits.isEmpty()) {
            return null;
        }
        for (int index = 0; index < withUnits.size(); index++) {
            if ((currentId != null) && (withUnits.get(index).id() == currentId)) {
                return withUnits.get((index + 1) % withUnits.size());
            }
        }
        return withUnits.get(0);
    }
}
