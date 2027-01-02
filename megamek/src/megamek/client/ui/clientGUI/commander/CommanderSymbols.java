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
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import megamek.MMConstants;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.common.Player;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;

/**
 * The tactical display's unit symbols, after the military symbol rules (MIL-STD-2525, APP-6): the frame's shape says
 * whose a unit is - a rectangle for the player's own force, a diamond for the enemy, a quatrefoil for an unknown
 * contact (a sensor return) - and is solid while the unit is seen, dashed when it is not current. Inside, one letter
 * for its kind; on its edge, a tick the way it faces; under it, a bar of its condition. A unit that shares its hex is
 * set aside along a line from the hex's middle, so no symbol hides another.
 *
 * <p>Only painting lives here.</p>
 */
public final class CommanderSymbols implements BoardViewLessMinimapPanel.UnitSymbolPainter {

    /** The frame's half width, in hexes' radii. */
    public static final double FRAME = 0.62;
    /** How far a stacked unit's symbol is set aside, in hexes' radii, for each unit before it in the hex. */
    static final double STACK_STEP = 1.05;

    /** Whose a frame shows. */
    public enum Frame { OWN, ENEMY, UNKNOWN }

    private final CommanderSide side;
    private final java.util.function.Supplier<Player> localPlayer;
    private final CommanderPalette palette;
    private static final Font BASE_FONT = new Font(MMConstants.FONT_SANS_SERIF, Font.BOLD, 10);
    private Font glyphFont;

    /**
     * @param side        who is the enemy
     * @param localPlayer the window's player
     * @param palette     the colours
     */
    public CommanderSymbols(CommanderSide side, java.util.function.Supplier<Player> localPlayer,
          CommanderPalette palette) {
        this.side = side;
        this.localPlayer = localPlayer;
        this.palette = palette;
    }

    /**
     * @return a unit's kind in a letter or two: M Mek, P ProtoMek, V vehicle, I infantry, BA battle armor, A aero
     */
    public static String glyphOf(Entity unit) {
        if (unit.isProtoMek()) {
            return "P";
        } else if (unit.isMek()) {
            return "M";
        } else if (unit.isBattleArmor()) {
            return "BA";
        } else if (unit.isInfantry()) {
            return "I";
        } else if (unit.isAero()) {
            return "A";
        } else if (unit.isVehicle()) {
            return "V";
        }
        return "U";
    }

    /**
     * @param isEnemy    an enemy of the player
     * @param sensorOnly known only as a sensor return
     *
     * @return the frame the unit is drawn in
     */
    public static Frame frameOf(boolean isEnemy, boolean sensorOnly) {
        if (sensorOnly) {
            return Frame.UNKNOWN;
        }
        return isEnemy ? Frame.ENEMY : Frame.OWN;
    }

    /**
     * @param stackIndex 0 for the first unit in a hex
     *
     * @return where a unit's symbol goes, set aside up and to the right for each unit drawn before it in the hex
     */
    public static Point2D.Double stacked(Point2D.Double center, int stackIndex, double hexRadius) {
        double step = STACK_STEP * hexRadius * stackIndex;
        return new Point2D.Double(center.x + (step * 0.8), center.y - (step * 0.6));
    }

    /**
     * @return the outline of a frame of the given half width round a point
     */
    public static Shape frameShape(Frame frame, Point2D.Double center, double half) {
        return switch (frame) {
            case OWN -> new Rectangle2D.Double(center.x - (half * 1.25), center.y - (half * 0.85), half * 2.5,
                  half * 1.7);
            case ENEMY -> {
                Path2D.Double diamond = new Path2D.Double();
                diamond.moveTo(center.x, center.y - (half * 1.2));
                diamond.lineTo(center.x + (half * 1.2), center.y);
                diamond.lineTo(center.x, center.y + (half * 1.2));
                diamond.lineTo(center.x - (half * 1.2), center.y);
                diamond.closePath();
                yield diamond;
            }
            case UNKNOWN -> {
                // four overlapping circles: the quatrefoil of an unknown contact
                double lobe = half * 0.62;
                Area foil = new Area();
                for (double[] offset : new double[][] { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } }) {
                    foil.add(new Area(new Ellipse2D.Double(center.x + (offset[0] * lobe * 0.95) - lobe,
                          center.y + (offset[1] * lobe * 0.95) - lobe, 2 * lobe, 2 * lobe)));
                }
                yield foil;
            }
        };
    }

    @Override
    public Point2D.Double paint(Graphics2D graphics, Entity unit, Point2D.Double center, int facing, int stackIndex,
          BoardViewLessMinimapPanel map) {
        double radius = map.hexRadius();
        Point2D.Double at = stacked(center, stackIndex, radius);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double scale = Math.max(0.05, map.getViewport().getScale());
        double pixel = 1.0 / scale;
        if (stackIndex > 0) {
            // the leader from the hex's middle to the symbol set aside
            graphics.setColor(palette.colour(Role.HALO));
            graphics.setStroke(new BasicStroke((float) (2.6 * pixel)));
            graphics.draw(new Line2D.Double(center, at));
            graphics.setColor(palette.colour(Role.VALUE));
            graphics.setStroke(new BasicStroke((float) (1.1 * pixel)));
            graphics.draw(new Line2D.Double(center, at));
        }
        boolean sensorOnly = EntityVisibilityUtils.onlyDetectedBySensors(localPlayer.get(), unit);
        boolean isEnemy = side.isEnemy(unit);
        Frame frame = frameOf(isEnemy, sensorOnly);
        double half = radius * FRAME;
        Shape outline = frameShape(frame, at, half);
        Color fill = switch (frame) {
            case OWN -> palette.colour(Role.OWN);
            case ENEMY -> palette.colour(Role.ENEMY);
            case UNKNOWN -> palette.colour(Role.STRIP);
        };
        graphics.setColor(fill);
        graphics.fill(outline);
        // a dark edge, then the frame line: solid while seen, dashed for a contact that is not current
        graphics.setColor(palette.colour(Role.HALO));
        graphics.setStroke(new BasicStroke((float) (3.0 * pixel)));
        graphics.draw(outline);
        Stroke line = (frame == Frame.UNKNOWN) ? new BasicStroke((float) (1.4 * pixel), BasicStroke.CAP_BUTT,
              BasicStroke.JOIN_ROUND, 1f, new float[] { (float) (3 * pixel), (float) (2.5 * pixel) }, 0f)
              : new BasicStroke((float) (1.2 * pixel));
        graphics.setColor((frame == Frame.UNKNOWN) ? palette.colour(Role.VALUE) : palette.colour(Role.HEADING));
        graphics.setStroke(line);
        graphics.draw(outline);
        // the way it faces: a tick from the frame's edge outward
        if ((facing >= 0) && (frame != Frame.UNKNOWN)) {
            double angle = Math.toRadians(facing * 60);
            double inner = half * 1.05;
            double outer = half * 1.75;
            Line2D.Double tick = new Line2D.Double(at.x + (Math.sin(angle) * inner), at.y - (Math.cos(angle) * inner),
                  at.x + (Math.sin(angle) * outer), at.y - (Math.cos(angle) * outer));
            graphics.setColor(palette.colour(Role.HALO));
            graphics.setStroke(new BasicStroke((float) (3.6 * pixel), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            graphics.draw(tick);
            graphics.setColor(palette.colour(Role.HEADING));
            graphics.setStroke(new BasicStroke((float) (1.6 * pixel), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            graphics.draw(tick);
        }
        // its kind, in the frame
        String glyph = sensorOnly ? "?" : glyphOf(unit);
        float size = (float) (half * 1.05);
        if ((glyphFont == null) || (glyphFont.getSize2D() != size)) {
            glyphFont = BASE_FONT.deriveFont(size);
        }
        Font font = glyphFont;
        graphics.setFont(font);
        FontMetrics metrics = graphics.getFontMetrics();
        graphics.setColor((frame == Frame.UNKNOWN) ? palette.colour(Role.VALUE) : Color.BLACK);
        graphics.drawString(glyph, (float) (at.x - (metrics.stringWidth(glyph) / 2.0)),
              (float) (at.y + ((metrics.getAscent() - metrics.getDescent()) / 2.0)));
        // its condition, under the frame: neutral when whole, amber, then vermilion, with notches at the thirds
        if (!sensorOnly) {
            paintCondition(graphics, unit, at, half, pixel);
        }
        return at;
    }

    private void paintCondition(Graphics2D graphics, Entity unit, Point2D.Double at, double half, double pixel) {
        double fraction = UnitHealth.fraction(unit);
        double width = half * 2.5;
        double height = Math.max(2.5 * pixel, half * 0.32);
        double left = at.x - (width / 2);
        double top = at.y + (half * 1.32);
        graphics.setColor(palette.colour(Role.HEALTH_BACK));
        graphics.fill(new Rectangle2D.Double(left - pixel, top - pixel, width + (2 * pixel), height + (2 * pixel)));
        graphics.setColor(palette.colour(switch (UnitHealth.band(fraction)) {
            case HEALTHY -> Role.HEALTH_WHOLE;
            case WOUNDED -> Role.HEALTH_WOUNDED;
            case CRITICAL -> Role.HEALTH_CRITICAL;
        }));
        graphics.fill(new Rectangle2D.Double(left, top, width * fraction, height));
        graphics.setColor(palette.colour(Role.HEALTH_BACK));
        for (double third : new double[] { UnitHealth.WOUNDED, UnitHealth.HEALTHY }) {
            graphics.fill(new Rectangle2D.Double(left + (width * third) - (pixel / 2), top, pixel, height));
        }
    }
}
