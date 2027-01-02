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
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.common.ToHitData;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.compute.ComputeArc;
import megamek.common.compute.TurretFacing;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.units.Entity;

/**
 * The arc view for the selected unit: the rays where its front and rear arcs begin, each arc shaded within its reach
 * (the front strongest), which of its weapons reach the hex under the mouse and in what band, and, for an enemy under
 * the mouse, the side of it this unit would hit.
 *
 * <p>Only painting lives here.</p>
 */
public final class ArcView implements BoardViewLessMinimapPanel.MapLayer {

    /** A unit's arcs. */
    public enum Arc { FRONT, LEFT, RIGHT, REAR }

    private final Supplier<Game> game;
    private final CommanderSide side;
    private final UnitSelection selection;
    private final OverlayOptions overlay;
    private final Supplier<Coords> hoveredHex;
    private final Supplier<Integer> hoveredUnit;
    private final CommanderPalette palette;
    private final CommanderType type;
    private List<String> weaponLines = List.of();
    private Object areasKey;
    private Map<Arc, Path2D.Double> areasBuilt = Map.of();
    private @Nullable Point2D.Double linesAt;

    /**
     * @param game        the game
     * @param side        whose units are the player's
     * @param selection   the selected units: the first one's arcs are drawn
     * @param overlay     whether the arc view is on
     * @param hoveredHex  the hex under the mouse
     * @param hoveredUnit the unit under the mouse
     * @param palette     the colours
     * @param type        the type sizes
     */
    public ArcView(Supplier<Game> game, CommanderSide side, UnitSelection selection, OverlayOptions overlay,
          Supplier<Coords> hoveredHex, Supplier<Integer> hoveredUnit, CommanderPalette palette, CommanderType type) {
        this.game = game;
        this.side = side;
        this.selection = selection;
        this.overlay = overlay;
        this.hoveredHex = hoveredHex;
        this.hoveredUnit = hoveredUnit;
        this.palette = palette;
        this.type = type;
    }

    /**
     * @return which arc of a unit standing at a place, facing a way, a hex is in
     */
    public static Arc arcOf(Coords position, int facing, Coords hex) {
        if (ComputeArc.isInArc(position, facing, hex, Compute.ARC_FORWARD)) {
            return Arc.FRONT;
        } else if (ComputeArc.isInArc(position, facing, hex, Compute.ARC_REAR)) {
            return Arc.REAR;
        } else if (ComputeArc.isInArc(position, facing, hex, Compute.ARC_LEFT_SIDE)) {
            return Arc.LEFT;
        }
        return Arc.RIGHT;
    }

    /**
     * @param side a side from the to-hit tables, such as {@link ToHitData#SIDE_FRONT}
     *
     * @return the hexsides of the target that side is, by their direction from it, relative to its facing
     */
    public static List<Integer> hexsidesOf(int side) {
        return switch (side) {
            case ToHitData.SIDE_FRONT -> List.of(0);
            case ToHitData.SIDE_REAR -> List.of(3);
            case ToHitData.SIDE_LEFT -> List.of(4, 5);
            case ToHitData.SIDE_RIGHT -> List.of(1, 2);
            case ToHitData.SIDE_FRONT_LEFT -> List.of(5);
            case ToHitData.SIDE_FRONT_RIGHT -> List.of(1);
            case ToHitData.SIDE_REAR_LEFT -> List.of(4);
            case ToHitData.SIDE_REAR_RIGHT -> List.of(2);
            default -> List.of();
        };
    }

    /**
     * @return each working weapon of the unit that reaches the hex, with its band, best first
     */
    public static List<String> weaponsReaching(Entity unit, Coords hex) {
        List<String> lines = new ArrayList<>();
        Coords position = unit.getPosition();
        if ((position == null) || position.equals(hex)) {
            return lines;
        }
        int distance = position.distance(hex);
        for (WeaponMounted weapon : unit.getWeaponList()) {
            if (weapon.isDestroyed() || weapon.isMissing() || weapon.isJammed() || weapon.isBreached()) {
                continue;
            }
            int[] ranges = weapon.getType().getRanges(weapon);
            int weaponId = unit.getEquipmentNum(weapon);
            int facing = TurretFacing.weaponFacing(unit, weaponId);
            if ((ranges.length < 4) || (ranges[3] <= 0) || (distance > ranges[3])
                  || !ComputeArc.isInArc(position, facing, hex, unit.getWeaponArc(weaponId))) {
                continue;
            }
            lines.add(Messages.getString("Commander.arc.weapon", weapon.getShortName(),
                  WeaponReach.bandAt(distance, ranges).label()));
        }
        return lines;
    }

    /** The arcs' shading, on the terrain under the units and everything else. */
    @Override
    public void paintBelowUnits(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        if (!overlay.showsArcView() || selection.isEmpty()) {
            return;
        }
        Game current = game.get();
        Entity unit = current.getEntity(selection.getIds().iterator().next());
        if ((unit == null) || (unit.getPosition() == null) || (current.getBoard() == null)) {
            return;
        }
        Map<Arc, Path2D.Double> areas = areasOf(unit, current, map);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        int[] alphas = { 46, 22, 22, 10 };
        for (Map.Entry<Arc, Path2D.Double> area : areas.entrySet()) {
            graphics.setColor(palette.colour(Role.OWN, alphas[area.getKey().ordinal()]));
            graphics.fill(area.getValue());
        }
    }

    /** The unit's longest reach, in hexes. */
    private static int reachOf(Entity unit) {
        int reach = 1;
        for (WeaponMounted weapon : unit.getWeaponList()) {
            int[] ranges = weapon.getType().getRanges(weapon);
            reach = Math.max(reach, (ranges.length > 3) ? ranges[3] : 1);
        }
        return reach;
    }

    /** The arcs' areas, worked out again only when the unit moves, turns or its reach changes. */
    private Map<Arc, Path2D.Double> areasOf(Entity unit, Game current, BoardViewLessMinimapPanel map) {
        Coords position = unit.getPosition();
        int facing = unit.getSecondaryFacing();
        int reach = reachOf(unit);
        List<Object> key = List.of(unit.getId(), position, facing, reach, current.getBoard());
        if (!key.equals(areasKey)) {
            Map<Arc, Path2D.Double> built = new EnumMap<>(Arc.class);
            for (Coords hex : position.allAtDistanceOrLess(reach)) {
                if (!hex.equals(position) && current.getBoard().contains(hex)) {
                    map.appendHexOutline(built.computeIfAbsent(arcOf(position, facing, hex),
                          arc -> new Path2D.Double()), hex);
                }
            }
            areasBuilt = built;
            areasKey = key;
        }
        return areasBuilt;
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        weaponLines = List.of();
        linesAt = null;
        if (!overlay.showsArcView() || selection.isEmpty()) {
            return;
        }
        Game current = game.get();
        Entity unit = current.getEntity(selection.getIds().iterator().next());
        if ((unit == null) || (unit.getPosition() == null) || current.getBoard() == null) {
            return;
        }
        Coords position = unit.getPosition();
        int facing = unit.getSecondaryFacing();
        int reach = reachOf(unit);
        double pixel = 1.0 / Math.max(0.05, map.getViewport().getScale());
        // the rays where the front and rear arcs begin, out to the longest reach
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Point2D.Double at = map.hexCenter(position);
        double length = reach * map.hexStep();
        graphics.setStroke(new BasicStroke((float) (1.4 * pixel), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
              new float[] { (float) (6 * pixel), (float) (3 * pixel) }, 0f));
        graphics.setColor(palette.colour(Role.OWN_LINE));
        for (int offset : new int[] { -60, 60, -120, 120 }) {
            double angle = Math.toRadians((facing * 60) + offset);
            graphics.draw(new Line2D.Double(at.x, at.y, at.x + (Math.sin(angle) * length),
                  at.y - (Math.cos(angle) * length)));
        }
        Coords hex = hoveredHex.get();
        if (hex != null) {
            weaponLines = weaponsReaching(unit, hex);
            linesAt = map.hexCenter(hex);
        }
        // an enemy under the mouse: the side this unit would hit
        Integer hovered = hoveredUnit.get();
        Entity target = (hovered == null) ? null : current.getEntity(hovered);
        if ((target != null) && side.isEnemy(target) && (target.getPosition() != null)) {
            Point2D.Double painted = map.paintedUnitCenter(target.getId());
            Point2D.Double center = (painted != null) ? painted : map.hexCenter(target.getPosition());
            int hit = target.sideTable(position);
            double ring = map.hexRadius() * 1.35;
            for (int hexside = 0; hexside < 6; hexside++) {
                double from = Math.toRadians(((target.getFacing() + hexside) * 60) - 30);
                double to = from + Math.toRadians(60);
                Path2D.Double segment = new Path2D.Double();
                segment.moveTo(center.x + (Math.sin(from) * ring), center.y - (Math.cos(from) * ring));
                segment.lineTo(center.x + (Math.sin(to) * ring), center.y - (Math.cos(to) * ring));
                boolean isHit = hexsidesOf(hit).contains(hexside);
                graphics.setColor(isHit ? palette.colour(Role.ENEMY) : palette.colour(Role.CHROME, 160));
                graphics.setStroke(new BasicStroke((float) ((isHit ? 4 : 1.4) * pixel), BasicStroke.CAP_ROUND,
                      BasicStroke.JOIN_ROUND));
                graphics.draw(segment);
            }
            List<String> lines = new ArrayList<>(weaponLines);
            lines.add(0, Messages.getString("Commander.arc.hits", Messages.getString("Commander.arc.side." + hit)));
            weaponLines = lines;
        }
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        Point2D.Double world = linesAt;
        List<String> lines = weaponLines;
        if ((world == null) || lines.isEmpty()) {
            return;
        }
        Point2D.Double at = map.getViewport().toScreen(world.x, world.y);
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, metrics.stringWidth(line));
        }
        int x = (int) at.x + 18;
        int y = (int) at.y + 18;
        x = Math.min(x, map.getWidth() - width - 30);
        graphics.setColor(palette.colour(Role.STRIP));
        Boxes.fill(graphics, x, y, width + 12, (lines.size() * metrics.getHeight()) + 8, 6, 6);
        graphics.setColor(palette.colour(Role.CHROME));
        Boxes.draw(graphics, x, y, width + 12, (lines.size() * metrics.getHeight()) + 8, 6, 6);
        for (int index = 0; index < lines.size(); index++) {
            ReadoutText.paint(graphics, lines.get(index), x + 6, y + 4 + metrics.getAscent()
                  + (index * metrics.getHeight()), palette.colour(Role.LABEL), palette.colour(Role.VALUE));
        }
    }
}
