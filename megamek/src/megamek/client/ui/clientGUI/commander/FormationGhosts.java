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
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.orders.FormationOrder;
import megamek.common.units.Entity;

/**
 * Formations on the map: while a move is aimed (Move armed, or the right button dragged), a ghost of each selected
 * unit at its place under the cursor, facing the way it will, the leader marked and a place it cannot reach crossed
 * out, with the formation's combined reach from there and its kill zone (hexes two or more of them can hit); and at all
 * times, a line from each unit in a formation to its leader, solid while it keeps its place and dashed when it has
 * fallen out of it.
 *
 * <p>Only painting lives here: the places come from the order sender's preview, which sends nothing.</p>
 */
public final class FormationGhosts implements BoardViewLessMinimapPanel.MapLayer {

    private final Supplier<Game> game;
    private final CommanderSide side;
    private final UnitSelection selection;
    private final CommanderOrderSender orders;
    private final Supplier<Coords> hoveredHex;
    private final BooleanSupplier aimingMove;
    private final Supplier<CommanderMapInput.RightDrag> rightDrag;
    private final WeaponReach reach;
    private final CommanderPalette palette;
    private final CommanderType type;
    private final List<Point2D.Double> leaderMarks = new ArrayList<>();
    private Object reachKey;
    private Object placementKey;
    private CommanderOrderSender.Placement placementShown;
    private Map<Coords, Integer> reachCount = Map.of();
    private Path2D.Double reachEdges = new Path2D.Double();
    private Path2D.Double killZone = new Path2D.Double();
    private @Nullable Point2D.Double dragLabelAt;
    private String dragLabel = "";

    /**
     * @param game        the game
     * @param side        whose units are the player's
     * @param selection   the selected units
     * @param orders      the order sender, for where a move would send each unit
     * @param hoveredHex  the hex under the mouse
     * @param aimingMove  {@code true} while Move is armed
     * @param rightDrag   the move being dragged with the right button, or {@code null}
     * @param reach       what weapons reach
     * @param palette     the colours
     * @param type        the type sizes
     */
    public FormationGhosts(Supplier<Game> game, CommanderSide side, UnitSelection selection,
          CommanderOrderSender orders, Supplier<Coords> hoveredHex, BooleanSupplier aimingMove,
          Supplier<CommanderMapInput.RightDrag> rightDrag, WeaponReach reach, CommanderPalette palette,
          CommanderType type) {
        this.game = game;
        this.side = side;
        this.selection = selection;
        this.orders = orders;
        this.hoveredHex = hoveredHex;
        this.aimingMove = aimingMove;
        this.rightDrag = rightDrag;
        this.reach = reach;
        this.palette = palette;
        this.type = type;
    }

    /**
     * @return {@code true} if a unit in formation keeps its place: no further from its leader than its slot allows,
     *       and a hex to spare
     */
    static boolean keepsPlace(Coords unit, Coords leader, FormationOrder order) {
        int allowed = (order.getSpacing() * Math.max(1, order.getSlot())) + 1;
        return unit.distance(leader) <= allowed;
    }

    /**
     * @return each hex any of the reaches covers, with how many of them cover it
     */
    static Map<Coords, Integer> coverage(List<Map<Coords, WeaponReach.Band>> reaches) {
        Map<Coords, Integer> counts = new HashMap<>();
        for (Map<Coords, WeaponReach.Band> bands : reaches) {
            bands.forEach((hex, band) -> {
                if (band != WeaponReach.Band.EXTREME) {
                    counts.merge(hex, 1, Integer::sum);
                }
            });
        }
        return counts;
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        leaderMarks.clear();
        dragLabelAt = null;
        double scale = Math.max(0.05, map.getViewport().getScale());
        double pixel = 1.0 / scale;
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        paintLeaderLinks(graphics, map, pixel);
        CommanderMapInput.RightDrag drag = rightDrag.get();
        Coords hex = (drag != null) ? drag.hex() : (aimingMove.getAsBoolean() ? hoveredHex.get() : null);
        if ((hex == null) || selection.isEmpty()) {
            return;
        }
        Game current = game.get();
        // the places, worked out again only when the selection, the hex or the drag changes
        List<Object> wanted = java.util.Arrays.asList(List.copyOf(selection.getIds()), hex,
              (drag == null) ? null : drag.heading(), (drag == null) ? null : drag.separation(),
              current.getCurrentRound(), current.getPhase());
        if (!wanted.equals(placementKey) || (placementShown == null)) {
            placementShown = orders.preview(selection.getIds(), hex, (drag == null) ? null : drag.heading(),
                  (drag == null) ? null : drag.separation());
            placementKey = wanted;
        }
        CommanderOrderSender.Placement placement = placementShown;
        if (placement.places().isEmpty()) {
            return;
        }
        Board board = current.getBoard();
        double radius = map.hexRadius();
        // the combined reach from the places, worked out again only when the places change
        Object key = List.of(placement.places(), placement.heading());
        if (!key.equals(reachKey)) {
            List<Map<Coords, WeaponReach.Band>> reaches = new ArrayList<>();
            placement.places().forEach((unitId, place) -> {
                Entity unit = current.getEntity(unitId);
                if (unit != null) {
                    reaches.add(reach.bandsAt(unit, board, place, placement.heading()));
                }
            });
            reachCount = coverage(reaches);
            reachEdges = new Path2D.Double();
            killZone = new Path2D.Double();
            int many = Math.min(2, reaches.size());
            for (Map.Entry<Coords, Integer> covered : reachCount.entrySet()) {
                if ((covered.getValue() >= many) && (many >= 2)) {
                    map.appendHexOutline(killZone, covered.getKey());
                }
                for (int direction = 0; direction < 6; direction++) {
                    if (!reachCount.containsKey(covered.getKey().translated(direction))) {
                        map.appendHexSide(reachEdges, covered.getKey(), direction);
                    }
                }
            }
            reachKey = key;
        }
        graphics.setColor(palette.colour(Role.OWN, 40));
        graphics.fill(killZone);
        graphics.setColor(palette.colour(Role.OWN_LINE, 170));
        graphics.setStroke(new BasicStroke((float) (1.2 * pixel), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
              new float[] { (float) (4 * pixel), (float) (3 * pixel) }, 0f));
        graphics.draw(reachEdges);
        // a ghost at each place: dashed, neutral, facing the way it will
        double half = radius * CommanderSymbols.FRAME;
        Color ghost = palette.colour(Role.STAGED);
        double angle = Math.toRadians(placement.heading() * 60);
        for (Map.Entry<Integer, Coords> place : placement.places().entrySet()) {
            Entity unit = current.getEntity(place.getKey());
            Point2D.Double at = map.hexCenter(place.getValue());
            Shape frame = CommanderSymbols.frameShape(CommanderSymbols.Frame.OWN, at, half);
            graphics.setColor(palette.colour(Role.HALO, 120));
            graphics.setStroke(new BasicStroke((float) (3 * pixel)));
            graphics.draw(frame);
            graphics.setColor(ghost);
            graphics.setStroke(new BasicStroke((float) (1.4 * pixel), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
                  new float[] { (float) (3 * pixel), (float) (2 * pixel) }, 0f));
            graphics.draw(frame);
            graphics.setStroke(new BasicStroke((float) (1.6 * pixel), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            graphics.draw(new Line2D.Double(at.x + (Math.sin(angle) * half * 1.05), at.y - (Math.cos(angle) * half
                  * 1.05), at.x + (Math.sin(angle) * half * 1.7), at.y - (Math.cos(angle) * half * 1.7)));
            if ((unit != null) && !orders.canReach(unit, place.getValue())) {
                // a place it cannot get to: crossed out
                graphics.setColor(palette.colour(Role.HEALTH_CRITICAL));
                graphics.setStroke(new BasicStroke((float) (2 * pixel)));
                graphics.draw(new Line2D.Double(at.x - half, at.y - half, at.x + half, at.y + half));
                graphics.draw(new Line2D.Double(at.x - half, at.y + half, at.x + half, at.y - half));
            }
            if (place.getKey() == placement.leaderId()) {
                leaderMarks.add(new Point2D.Double(at.x, at.y - (half * 1.9)));
            }
        }
        if (drag != null) {
            // the drag: the way they will face and how wide they spread
            dragLabelAt = map.getViewport().toWorld(drag.to().x, drag.to().y);
            dragLabel = Messages.getString("Commander.ghost.drag", drag.separation());
        }
    }

    /** From each unit in a formation to its leader: solid while it keeps its place, dashed when it has fallen out. */
    private void paintLeaderLinks(Graphics2D graphics, BoardViewLessMinimapPanel map, double pixel) {
        Game current = game.get();
        Path2D.Double kept = new Path2D.Double();
        Path2D.Double stretched = new Path2D.Double();
        for (Map.Entry<Integer, Point2D.Double> painted : map.paintedUnitCenters().entrySet()) {
            Entity unit = current.getEntity(painted.getKey());
            if ((unit == null) || !side.isOwnUnit(unit) || (unit.getPosition() == null)) {
                continue;
            }
            var formation = orders.effectiveOrders(unit).getFormation();
            if (formation.isEmpty() || (formation.get().getLeaderId() == unit.getId())) {
                continue;
            }
            Entity leader = current.getEntity(formation.get().getLeaderId());
            Point2D.Double leaderAt = (leader == null) ? null : map.paintedUnitCenter(leader.getId());
            if ((leaderAt == null) || (leader.getPosition() == null)) {
                continue;
            }
            Path2D.Double line = keepsPlace(unit.getPosition(), leader.getPosition(), formation.get()) ? kept
                  : stretched;
            line.moveTo(painted.getValue().x, painted.getValue().y);
            line.lineTo(leaderAt.x, leaderAt.y);
        }
        graphics.setColor(palette.colour(Role.OWN_LINE, 150));
        graphics.setStroke(new BasicStroke((float) (1.1 * pixel)));
        graphics.draw(kept);
        graphics.setStroke(new BasicStroke((float) (1.1 * pixel), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
              new float[] { (float) (3 * pixel), (float) (3 * pixel) }, 0f));
        graphics.draw(stretched);
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        CommanderMapInput.RightDrag drag = rightDrag.get();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (drag != null) {
            graphics.setColor(palette.colour(Role.HALO));
            graphics.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            graphics.drawLine(drag.from().x, drag.from().y, drag.to().x, drag.to().y);
            graphics.setColor(palette.colour(Role.OWN_LINE));
            graphics.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            graphics.drawLine(drag.from().x, drag.from().y, drag.to().x, drag.to().y);
        }
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        MapViewport viewport = map.getViewport();
        List<Point2D.Double> marks = new ArrayList<>(leaderMarks);
        for (Point2D.Double mark : marks) {
            Point2D.Double at = viewport.toScreen(mark.x, mark.y);
            String text = Messages.getString("Commander.ghost.leader");
            int width = metrics.stringWidth(text) + 6;
            graphics.setColor(palette.colour(Role.STRIP));
            graphics.fillRect((int) (at.x - (width / 2.0)), (int) at.y - metrics.getAscent(), width,
                  metrics.getHeight());
            graphics.setColor(palette.colour(Role.HEADING));
            graphics.drawString(text, (float) (at.x - (width / 2.0) + 3), (float) at.y);
        }
        Point2D.Double labelAt = dragLabelAt;
        if ((labelAt != null) && (drag != null)) {
            Point2D.Double at = viewport.toScreen(labelAt.x, labelAt.y);
            int width = metrics.stringWidth(dragLabel) + 8;
            graphics.setColor(palette.colour(Role.STRIP));
            graphics.fillRect((int) at.x + 10, (int) at.y - metrics.getAscent() - 4, width, metrics.getHeight() + 2);
            graphics.setColor(palette.colour(Role.VALUE));
            graphics.drawString(dragLabel, (float) at.x + 14, (float) at.y - 3);
        }
    }
}
