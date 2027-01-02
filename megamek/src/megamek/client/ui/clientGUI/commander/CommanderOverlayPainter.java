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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.client.ui.dialogs.minimap.ScreenLayerCache;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.orders.AttackOrder;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;

/**
 * Draws the Commander's layer over the map: a ring round each selected unit, the group numbers of grouped units, the
 * routes of the selected units with their waypoints numbered and the hexes each is expected to walk highlighted, a line to each one's attack target (or to where the
 * target was last seen), a health bar under each of the player's units, the marks of fresh clicks, and the selection
 * box while it is dragged.
 *
 * <p>Only painting lives here: it reads the selection, the groups and the orders, and changes nothing.</p>
 */
public final class CommanderOverlayPainter implements BoardViewLessMinimapPanel.MapLayer {

    private static final double[][] LABEL_OUTLINE = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } };
    private static final Stroke RANGE_EDGE_STROKE = new BasicStroke(1.0f);
    private static final Stroke THREAT_LINE_STROKE = new BasicStroke(1.2f);
    private static final float[] ROUTE_DASH = { 5f, 4f };
    private static final float[] LOST_DASH = { 3f, 3f };
    private static final Stroke ROUTE_HALO_STROKE = new BasicStroke(3.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL,
          1f, ROUTE_DASH, 0f);
    private static final Stroke ROUTE_STROKE = new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 1f,
          ROUTE_DASH, 0f);

    private final Supplier<Game> game;
    private final UnitSelection selection;
    private final UnitGroups groups;
    private final CommanderOrderSender orders;
    private final Supplier<Rectangle> selectionBox;
    private final CommanderSide side;
    private final RoutePathPlanner paths;
    private final FormationPreview formations;
    private final OverlayOptions overlay;
    private final Supplier<Integer> hoveredUnit;
    private final WeaponReach reach;
    private final EnemyThreat threat;
    private final Supplier<Coords> hoveredHex;
    private final BooleanSupplier aimingMove;
    private final CommanderPalette palette;
    private final CommanderType type;
    // the range and threat areas, kept as one picture until what they show, the pan or the zoom changes
    private final ScreenLayerCache areas = new ScreenLayerCache(false);
    // the labels of this paint's world, drawn on the screen afterwards so they keep their size at any zoom
    private final List<ScreenLabel> screenLabels = new ArrayList<>();

    /**
     * A label placed on the map and drawn on the screen.
     *
     * @param text    the text
     * @param at      where its middle goes, in map pixels
     * @param colour  its colour
     * @param outline {@code true} for a dark outline round the letters, {@code false} for a dark box behind them
     * @param centred {@code true} to centre the text on {@code at}, {@code false} to start it there
     */
    private record ScreenLabel(String text, Point2D.Double at, Color colour, boolean outline, boolean centred) {}
    // the enemy threat drawn, built once for each union of reaches
    private Map<Coords, EnemyThreat.Threat> threatBuiltFrom;
    private Map<WeaponReach.Band, Path2D.Double> threatAreas = Map.of();
    private Path2D.Double threatEdges = new Path2D.Double();
    // the player's own units' combined reach drawn, built once for each set of reaches
    private List<Map<Coords, WeaponReach.Band>> ownBuiltFrom = List.of();
    private ReachShapes ownShapes;
    // each unit's reach drawn, built once: the reach stays the same object until the unit moves, turns or loses a
    // weapon, and is then built again
    private final Map<Integer, ReachShapes> reachShapes = new java.util.HashMap<>();

    /**
     * A reach drawn: one area per band, the lines where a band ends, and each band's letter where it ends straight
     * ahead of the unit; {@code bands} is the reach it shows.
     */
    private record ReachShapes(Map<Coords, WeaponReach.Band> bands, Map<WeaponReach.Band, Path2D.Double> areas,
          Path2D.Double edges, Map<WeaponReach.Band, Point2D.Double> labelPlaces) {}

    /**
     * @param game         the game
     * @param side         whose units are the player's
     * @param selection    the selected units
     * @param groups       the unit groups
     * @param orders       the orders as last given, for routes shown before the server confirms them
     * @param selectionBox the box being dragged, or {@code null}
     * @param paths        the hexes each unit is expected to walk along its route
     * @param overlay      what else the map draws, such as weapon ranges
     * @param hoveredUnit  the unit under the mouse, or {@code null}
     * @param reach        what units' weapons reach
     * @param threat       what the seen enemies can hit
     * @param hoveredHex   the hex under the mouse, or {@code null}
     * @param aimingMove   {@code true} while a move order is armed and waits for its hex
     * @param palette      the colours
     * @param type         the type sizes
     */
    public CommanderOverlayPainter(Supplier<Game> game, CommanderSide side, UnitSelection selection,
          UnitGroups groups, CommanderOrderSender orders, Supplier<Rectangle> selectionBox, RoutePathPlanner paths,
          OverlayOptions overlay, Supplier<Integer> hoveredUnit, WeaponReach reach, EnemyThreat threat,
          Supplier<Coords> hoveredHex, BooleanSupplier aimingMove, CommanderPalette palette, CommanderType type) {
        this.palette = palette;
        this.type = type;
        this.reach = reach;
        this.threat = threat;
        this.hoveredHex = hoveredHex;
        this.aimingMove = aimingMove;
        this.paths = paths;
        this.overlay = overlay;
        this.hoveredUnit = hoveredUnit;
        // a unit in formation is shown going to its own place round its leader's waypoints
        this.formations = new FormationPreview(unitId -> game.get().getEntity(unitId), orders::effectiveOrders);
        this.game = game;
        this.side = side;
        this.selection = selection;
        this.groups = groups;
        this.orders = orders;
        this.selectionBox = selectionBox;
    }

    /**
     * Everything one paint draws for the selected units' orders, gathered into a few paths so each is drawn in one
     * pass: drawn shape by shape, a dozen units with their waypoints took over 100 ms a paint.
     */
    private static final class OrderShapes {
        final Path2D.Double routes = new Path2D.Double();
        final Path2D.Double waitingRoutes = new Path2D.Double();
        final Path2D.Double pathHexes = new Path2D.Double();
        final Path2D.Double waitingPathHexes = new Path2D.Double();
        final List<Point2D.Double> badgePlaces = new ArrayList<>();
        final Path2D.Double seenAttacks = new Path2D.Double();
        final Path2D.Double lostAttacks = new Path2D.Double();
        final List<Point2D.Double> ringPlaces = new ArrayList<>();
        final List<Point2D.Double> numberPlaces = new ArrayList<>();
        final List<String> numbers = new ArrayList<>();
        final List<Point2D.Double> lostPlaces = new ArrayList<>();
    }

    /**
     * The enemy threat and the weapon ranges, on the terrain under everything else - trails, units, routes, fire lines
     * - kept as one picture between paints.
     */
    @Override
    public void paintBelowUnits(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        // the units are drawn after this: where they were drawn last paint, which is where they are
        Map<Integer, Point2D.Double> painted = map.paintedUnitCenters();
        screenLabels.clear();
        DisplayFilter shown = filter;
        boolean threatShown = shown.shows(DisplayFilter.Layer.THREAT) && prepareEnemyThreat(map);
        List<ReachDrawn> reaches = shown.shows(DisplayFilter.Layer.RANGES) ? prepareWeaponRanges(map, painted)
              : List.of();
        if (threatShown || !reaches.isEmpty()) {
            List<Object> areasKey = new ArrayList<>();
            areasKey.add(palette.getPreset());
            areasKey.add(threatShown ? threatAreas : "");
            for (ReachDrawn drawn : reaches) {
                areasKey.add(drawn.shapes());
                areasKey.add(drawn.isEnemy());
            }
            AffineTransform toPanel = map.getViewport().toScreenTransform();
            Graphics2D screen = (Graphics2D) graphics.create();
            try {
                AffineTransform device = graphics.getTransform();
                device.concatenate(toPanel.createInverse());
                screen.setTransform(device);
                areas.draw(screen, toPanel, map.getWidth(), map.getHeight(), areasKey, picture -> {
                    picture.transform(toPanel);
                    if (threatShown) {
                        fillEnemyThreat(picture);
                    }
                    for (ReachDrawn drawn : reaches) {
                        fillReach(picture, drawn.shapes(), drawn.isEnemy());
                    }
                });
            } catch (java.awt.geom.NoninvertibleTransformException impossible) {
                // a zoom of nothing: nothing to draw
            } finally {
                screen.dispose();
            }
        }
        for (ReachDrawn drawn : reaches) {
            labelReach(drawn.shapes());
        }
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        Map<Integer, Point2D.Double> painted = map.paintedUnitCenters();
        paintThreatLines(graphics, map, painted);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double radius = map.hexRadius();
        OrderShapes shapes = new OrderShapes();
        for (int unitId : selection.getIds()) {
            Entity unit = game.get().getEntity(unitId);
            Point2D.Double center = painted.get(unitId);
            if ((unit == null) || (center == null)) {
                continue;
            }
            addOrders(shapes, map, unit, center, radius);
            shapes.ringPlaces.add(center);
        }
        if (!filter.shows(DisplayFilter.Layer.ROUTES)) {
            shapes.routes.reset();
            shapes.waitingRoutes.reset();
            shapes.pathHexes.reset();
            shapes.waitingPathHexes.reset();
            shapes.badgePlaces.clear();
            shapes.numberPlaces.clear();
            shapes.numbers.clear();
        }
        // dashed routes without antialiasing: smoothed, a dozen units' routes took most of a paint at high zoom
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        // the hexes under the routes first, each filled once however many routes cross it
        graphics.setColor(palette.colour(Role.PATH_HEXES_WAITING));
        graphics.fill(shapes.waitingPathHexes);
        graphics.setColor(palette.colour(Role.PATH_HEXES));
        graphics.fill(shapes.pathHexes);
        // a dark edge under the routes keeps them clear over light ground
        graphics.setStroke(ROUTE_HALO_STROKE);
        graphics.setColor(palette.colour(Role.HALO));
        graphics.draw(shapes.routes);
        graphics.setStroke(ROUTE_STROKE);
        graphics.setColor(palette.colour(Role.ROUTE_WAITING));
        graphics.draw(shapes.waitingRoutes);
        graphics.setColor(palette.colour(Role.ROUTE));
        graphics.draw(shapes.routes);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // an attack pairs the unit with its target's bracket in the own hue: red is kept for alerts
        graphics.setStroke(new BasicStroke(1.8f));
        graphics.setColor(palette.colour(Role.ATTACK));
        graphics.draw(shapes.seenAttacks);
        // a target no longer seen: dashed to where it was last seen, not current
        graphics.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 1f, LOST_DASH, 0f));
        graphics.setColor(palette.colour(Role.ATTACK_LOST));
        graphics.draw(shapes.lostAttacks);
        // badges and rings are stamped from images drawn once per zoom: smoothed circles drawn one by one, or as one
        // path the size of the map, were most of a busy paint
        double deviceScale = Math.abs(graphics.getTransform().getScaleX());
        stamp(graphics, badgeSprite(radius * 0.55, deviceScale), shapes.badgePlaces);
        stamp(graphics, ringSprite(radius * 0.95, deviceScale), shapes.ringPlaces);
        if (!overlay.showsTacticalSymbols()) {
            // the tactical symbols carry their own condition bars
            paintHealthBars(graphics, painted, radius);
        }
        paintLostTracks(graphics, map);
        for (int index = 0; index < shapes.numbers.size(); index++) {
            screenLabels.add(new ScreenLabel(shapes.numbers.get(index), shapes.numberPlaces.get(index),
                  palette.colour(Role.HEADING), true, true));
        }
        for (Point2D.Double lost : shapes.lostPlaces) {
            screenLabels.add(new ScreenLabel("?", lost, palette.colour(Role.ATTACK_LOST, 255), true, true));
        }
        for (Map.Entry<Integer, Point2D.Double> unit : painted.entrySet()) {
            List<Integer> unitGroups = groups.groupsOf(unit.getKey());
            if (!unitGroups.isEmpty() && side.isOwnUnit(game.get().getEntity(unit.getKey()))) {
                Point2D.Double center = unit.getValue();
                // the group number at the symbol's top left, outside its frame
                screenLabels.add(new ScreenLabel(groupText(unitGroups), new Point2D.Double(center.x - (radius * 1.3),
                      center.y - (radius * 0.75)), palette.colour(Role.GROUP_TEXT), false, true));
            }
        }
        for (CommanderOrderSender.ClickMarker marker : orders.currentMarkers()) {
            paintMarker(graphics, map, marker, radius);
        }
    }

    /**
     * What the seen enemies can hit, while the threat key is held or its switch is on: each hex shaded by the best
     * bracket any of them has on it, in the enemy's orange, with a line where each bracket ends.
     */
    private boolean prepareEnemyThreat(BoardViewLessMinimapPanel map) {
        if (!overlay.showsEnemyThreat()) {
            return false;
        }
        Map<Coords, EnemyThreat.Threat> union = threat.union();
        if (union != threatBuiltFrom) {
            threatAreas = new java.util.EnumMap<>(WeaponReach.Band.class);
            threatEdges = new Path2D.Double();
            for (Map.Entry<Coords, EnemyThreat.Threat> hex : union.entrySet()) {
                WeaponReach.Band band = hex.getValue().best();
                map.appendHexOutline(threatAreas.computeIfAbsent(band, key -> new Path2D.Double()), hex.getKey());
                for (int direction = 0; direction < 6; direction++) {
                    EnemyThreat.Threat next = union.get(hex.getKey().translated(direction));
                    if ((next == null) || (next.best().ordinal() > band.ordinal())) {
                        map.appendHexSide(threatEdges, hex.getKey(), direction);
                    }
                }
            }
            threatBuiltFrom = union;
        }
        return true;
    }

    private void fillEnemyThreat(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        for (Map.Entry<WeaponReach.Band, Path2D.Double> area : threatAreas.entrySet()) {
            graphics.setPaint(RangePalette.fill(area.getKey(), true));
            graphics.fill(area.getValue());
        }
        graphics.setStroke(RANGE_EDGE_STROKE);
        graphics.setColor(palette.colour(Role.RANGE_EDGE));
        graphics.draw(threatEdges);
    }

    /**
     * @return {@code true} when the hex under the mouse shows who can hit it: while the threat shows, or while a move
     *       is being aimed
     */
    private boolean showsThreatAtMouse() {
        return overlay.showsEnemyThreat() || aimingMove.getAsBoolean();
    }

    /**
     * A thin line to the hex under the mouse from each seen enemy that can hit it, so a move can be aimed away from
     * fire before it is given.
     */
    private void paintThreatLines(Graphics2D graphics, BoardViewLessMinimapPanel map,
          Map<Integer, Point2D.Double> painted) {
        Coords hex = hoveredHex.get();
        if ((hex == null) || !showsThreatAtMouse()) {
            return;
        }
        Point2D.Double to = map.hexCenter(hex);
        Path2D.Double lines = new Path2D.Double();
        for (EnemyThreat.Reaching reaching : threat.reachingAt(hex)) {
            Point2D.Double from = painted.get(reaching.enemy().getId());
            if (from != null) {
                lines.moveTo(from.x, from.y);
                lines.lineTo(to.x, to.y);
            }
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setStroke(THREAT_LINE_STROKE);
        graphics.setColor(palette.colour(Role.THREAT_LINE));
        graphics.draw(lines);
    }

    /**
     * At the hex under the mouse, how many seen enemies can hit it and their best bracket, and each line's bracket
     * near the enemy it comes from: on the screen, so it reads the same at any zoom.
     */
    private void paintThreatBadges(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        Coords hex = hoveredHex.get();
        if ((hex == null) || !showsThreatAtMouse()) {
            return;
        }
        List<EnemyThreat.Reaching> reaching = threat.reachingAt(hex);
        if (reaching.isEmpty()) {
            return;
        }
        MapViewport viewport = map.getViewport();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setFont(type.mapLabel());
        Point2D.Double to = viewport.toScreen(map.hexCenter(hex).x, map.hexCenter(hex).y);
        for (EnemyThreat.Reaching one : reaching) {
            Point2D.Double from = map.paintedUnitCenter(one.enemy().getId());
            if (from != null) {
                Point2D.Double screen = viewport.toScreen(from.x, from.y);
                // a quarter of the way from the enemy, clear of its symbol
                Point2D.Double at = new Point2D.Double(screen.x + ((to.x - screen.x) * 0.25),
                      screen.y + ((to.y - screen.y) * 0.25));
                paintBadge(graphics, one.band().label(), at, palette.colour(Role.THREAT_BADGE));
            }
        }
        String count = megamek.client.ui.Messages.getString("Commander.threat.count", reaching.size(),
              reaching.get(0).band().label());
        paintBadge(graphics, count, new Point2D.Double(to.x, to.y - (map.hexRadius()
              * viewport.getScale()) - 10), palette.colour(Role.THREAT_BADGE));
    }

    private void paintBadge(Graphics2D graphics, String text, Point2D.Double center, Color back) {
        FontMetrics metrics = graphics.getFontMetrics();
        int width = metrics.stringWidth(text) + 8;
        int height = metrics.getHeight() + 2;
        int left = (int) Math.round(center.x - (width / 2.0));
        int top = (int) Math.round(center.y - (height / 2.0));
        graphics.setColor(back);
        Boxes.fill(graphics, left, top, width, height, 6, 6);
        graphics.setColor(palette.colour(Role.HEADING));
        graphics.drawString(text, left + 4, top + 1 + metrics.getAscent());
    }

    /**
     * The range bands of the player's own units - the selected ones and the one under the mouse - while the My ranges
     * switch is on, as one area: each hex shaded by the best bracket any of them has on it, so several units close
     * together do not stack their bands. An enemy under the mouse shows its own reach, in orange, whatever the switch.
     */
    private List<ReachDrawn> prepareWeaponRanges(BoardViewLessMinimapPanel map,
          Map<Integer, Point2D.Double> painted) {
        List<ReachDrawn> drawn = new ArrayList<>();
        Game currentGame = game.get();
        Integer hovered = hoveredUnit.get();
        Entity hoveredEnemy = null;
        java.util.Set<Integer> own = new java.util.LinkedHashSet<>(selection.getIds());
        if (hovered != null) {
            Entity unit = currentGame.getEntity(hovered);
            if ((unit != null) && side.isEnemy(unit)) {
                hoveredEnemy = unit;
            } else {
                own.add(hovered);
            }
        }
        if (overlay.showsWeaponRanges()) {
            List<Map<Coords, WeaponReach.Band>> reaches = new ArrayList<>();
            Entity first = null;
            for (int unitId : own) {
                Entity unit = currentGame.getEntity(unitId);
                if (!isDrawnInSight(unit, painted)) {
                    continue;
                }
                Map<Coords, WeaponReach.Band> bands = reach.bandsOf(unit, currentGame.getBoard(unit));
                if (!bands.isEmpty()) {
                    reaches.add(bands);
                    first = (first == null) ? unit : first;
                }
            }
            if (first != null) {
                if ((ownShapes == null) || !sameMaps(reaches, ownBuiltFrom)) {
                    ownShapes = shapesOf(map, first.getPosition(), first.getSecondaryFacing(), unionOf(reaches));
                    ownBuiltFrom = reaches;
                }
                drawn.add(new ReachDrawn(ownShapes, false));
            }
        }
        if (isDrawnInSight(hoveredEnemy, painted)) {
            Map<Coords, WeaponReach.Band> bands = reach.bandsOf(hoveredEnemy, currentGame.getBoard(hoveredEnemy));
            if (!bands.isEmpty()) {
                ReachShapes shapes = reachShapes.get(hoveredEnemy.getId());
                if ((shapes == null) || (shapes.bands() != bands)) {
                    shapes = shapesOf(map, hoveredEnemy.getPosition(), hoveredEnemy.getSecondaryFacing(), bands);
                    reachShapes.put(hoveredEnemy.getId(), shapes);
                }
                drawn.add(new ReachDrawn(shapes, true));
            }
        }
        return drawn;
    }

    /** A reach to draw: whose it is decides its hue. */
    private record ReachDrawn(ReachShapes shapes, boolean isEnemy) {}

    /** Whether a unit is drawn on the map and seen by eye: one seen only on sensors shows no reach. */
    private boolean isDrawnInSight(@Nullable Entity unit, Map<Integer, Point2D.Double> painted) {
        return (unit != null) && painted.containsKey(unit.getId()) && !unit.isDestroyed()
              && !EntityVisibilityUtils.onlyDetectedBySensors(side.localPlayer(), unit);
    }

    /** Each hex at the best bracket any of the reaches has on it. */
    static Map<Coords, WeaponReach.Band> unionOf(List<Map<Coords, WeaponReach.Band>> reaches) {
        if (reaches.size() == 1) {
            return reaches.get(0);
        }
        Map<Coords, WeaponReach.Band> union = new java.util.HashMap<>();
        for (Map<Coords, WeaponReach.Band> bands : reaches) {
            for (Map.Entry<Coords, WeaponReach.Band> hex : bands.entrySet()) {
                union.merge(hex.getKey(), hex.getValue(), (before, added) -> (added.ordinal() < before.ordinal())
                      ? added : before);
            }
        }
        return union;
    }

    private static boolean sameMaps(List<Map<Coords, WeaponReach.Band>> first,
          List<Map<Coords, WeaponReach.Band>> second) {
        if (first.size() != second.size()) {
            return false;
        }
        for (int index = 0; index < first.size(); index++) {
            if (first.get(index) != second.get(index)) {
                return false;
            }
        }
        return true;
    }

    /** A reach drawn: its areas and the lines where each band ends. */
    private void fillReach(Graphics2D graphics, ReachShapes shapes, boolean isEnemy) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        for (Map.Entry<WeaponReach.Band, Path2D.Double> area : shapes.areas().entrySet()) {
            graphics.setPaint(RangePalette.fill(area.getKey(), isEnemy));
            graphics.fill(area.getValue());
        }
        graphics.setStroke(RANGE_EDGE_STROKE);
        graphics.setColor(palette.colour(Role.RANGE_EDGE));
        graphics.draw(shapes.edges());
    }

    /** Each band's letter where it ends ahead of the unit, so no band is known by colour alone. */
    private void labelReach(ReachShapes shapes) {
        for (Map.Entry<WeaponReach.Band, Point2D.Double> label : shapes.labelPlaces().entrySet()) {
            screenLabels.add(new ScreenLabel(label.getKey().label(), label.getValue(), palette.colour(Role.HEADING),
                  true, true));
        }
    }

    private static ReachShapes shapesOf(BoardViewLessMinimapPanel map, Coords position, int facing,
          Map<Coords, WeaponReach.Band> bands) {
        // the last hex of each band straight ahead, where its letter goes
        Map<WeaponReach.Band, Coords> labels = new java.util.EnumMap<>(WeaponReach.Band.class);
        Coords ahead = position.translated(facing);
        while (bands.containsKey(ahead)) {
            labels.put(bands.get(ahead), ahead);
            ahead = ahead.translated(facing);
        }
        Map<WeaponReach.Band, Path2D.Double> areas = new java.util.EnumMap<>(WeaponReach.Band.class);
        Path2D.Double edges = new Path2D.Double();
        for (Map.Entry<Coords, WeaponReach.Band> hex : bands.entrySet()) {
            map.appendHexOutline(areas.computeIfAbsent(hex.getValue(), band -> new Path2D.Double()), hex.getKey());
            for (int direction = 0; direction < 6; direction++) {
                Coords next = hex.getKey().translated(direction);
                WeaponReach.Band nextBand = bands.get(next);
                // a side where the band ends, drawn once: toward a worse band or out of reach, not round the unit
                if (!next.equals(position) && ((nextBand == null) || (nextBand.ordinal() > hex.getValue().ordinal()))) {
                    map.appendHexSide(edges, hex.getKey(), direction);
                }
            }
        }
        Map<WeaponReach.Band, Point2D.Double> labelPlaces = new java.util.EnumMap<>(WeaponReach.Band.class);
        labels.forEach((band, hex) -> labelPlaces.put(band, map.hexCenter(hex)));
        return new ReachShapes(bands, areas, edges, labelPlaces);
    }

    /**
     * A bar under each of the player's units, as long as the share of armor and structure it has left, green, then
     * yellow, then red as it goes: all the bars of one colour drawn in one pass.
     */
    private void paintHealthBars(Graphics2D graphics, Map<Integer, Point2D.Double> painted, double radius) {
        double width = radius * 1.5;
        double height = Math.max(2, radius * 0.3);
        Path2D.Double backs = new Path2D.Double();
        Path2D.Double notches = new Path2D.Double();
        double notch = Math.max(0.6, width * 0.04);
        Map<UnitHealth.Band, Path2D.Double> fills = new java.util.EnumMap<>(UnitHealth.Band.class);
        for (Map.Entry<Integer, Point2D.Double> placed : painted.entrySet()) {
            Entity unit = game.get().getEntity(placed.getKey());
            if ((unit == null) || !side.isOwnUnit(unit)) {
                continue;
            }
            double fraction = UnitHealth.fraction(unit);
            double left = placed.getValue().x - (width / 2);
            double top = placed.getValue().y + (radius * 0.75);
            backs.append(new java.awt.geom.Rectangle2D.Double(left - 0.5, top - 0.5, width + 1, height + 1), false);
            for (double third : new double[] { UnitHealth.WOUNDED, UnitHealth.HEALTHY }) {
                notches.append(new java.awt.geom.Rectangle2D.Double(left + (width * third) - (notch / 2), top,
                      notch, height), false);
            }
            fills.computeIfAbsent(UnitHealth.band(fraction), band -> new Path2D.Double())
                  .append(new java.awt.geom.Rectangle2D.Double(left, top, width * fraction, height), false);
        }
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        graphics.setColor(palette.colour(Role.HEALTH_BACK));
        graphics.fill(backs);
        for (Map.Entry<UnitHealth.Band, Path2D.Double> fill : fills.entrySet()) {
            graphics.setColor(palette.colour(switch (fill.getKey()) {
                case HEALTHY -> Role.HEALTH_WHOLE;
                case WOUNDED -> Role.HEALTH_WOUNDED;
                case CRITICAL -> Role.HEALTH_CRITICAL;
            }));
            graphics.fill(fill.getValue());
        }
        // notches at the thirds where the bar changes colour, so its band reads by length too
        graphics.setColor(palette.colour(Role.HEALTH_BACK));
        graphics.fill(notches);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private volatile @Nullable TrackStore tracks;
    private volatile DisplayFilter filter = new DisplayFilter();

    /**
     * @param filter from now on, what the map leaves out
     */
    public void setFilter(DisplayFilter filter) {
        this.filter = filter;
    }
    private volatile java.util.function.Function<Entity, String> extendedLabel = Entity::getShortName;
    private volatile java.util.function.Function<Entity, String> badges = unit -> null;

    /**
     * @param badges from now on, a unit's order and stance badge for its label, or {@code null} for none
     */
    public void setBadges(java.util.function.Function<Entity, String> badges) {
        this.badges = badges;
    }
    // the unit labels' places, worked out again only when the units move, the zoom changes or a label changes
    private List<Object> labelsKey = List.of();
    private Map<Integer, java.awt.geom.Rectangle2D> labelPlaces = Map.of();
    private Map<Integer, String> labelTexts = Map.of();
    private Map<Integer, java.awt.geom.Rectangle2D> labelSymbols = Map.of();

    /**
     * @param tracks        from now on, what the side knows of the enemies: lost tracks are drawn where last known
     * @param extendedLabel from now on, the long label of a selected or hovered unit, such as its name and order
     */
    public void setTracks(TrackStore tracks, java.util.function.Function<Entity, String> extendedLabel) {
        this.tracks = tracks;
        this.extendedLabel = extendedLabel;
    }

    /** Hexes on the screen under which no unit label is written, and only selected and hovered units are named. */
    static final double NORMAL_LABELS_PIXELS = 22;

    /**
     * Each lost track where the enemy was last seen: a hollow diamond, dimmed, its age, and (if wanted) a dotted ring
     * as far as it could have gone since. With the threat shown, what it could hit from there is outlined dashed:
     * stale, not current.
     */
    private void paintLostTracks(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        TrackStore known = tracks;
        if ((known == null) || !filter.shows(DisplayFilter.Layer.TRACKS)) {
            return;
        }
        List<TrackStore.Track> lost = known.tracks(TrackStore.State.LAST_KNOWN);
        if (lost.isEmpty()) {
            return;
        }
        int round = game.get().getCurrentRound();
        double radius = map.hexRadius();
        double pixel = 1.0 / Math.max(0.05, map.getViewport().getScale());
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color enemy = palette.colour(Role.ENEMY);
        Color dim = new Color(enemy.getRed(), enemy.getGreen(), enemy.getBlue(), 84);
        Stroke dashed = new BasicStroke((float) (1.6 * pixel), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
              new float[] { (float) (4 * pixel), (float) (3 * pixel) }, 0f);
        Stroke dotted = new BasicStroke((float) (1.2 * pixel), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
              new float[] { (float) (1 * pixel), (float) (4 * pixel) }, 0f);
        for (TrackStore.Track track : lost) {
            Point2D.Double at = map.hexCenter(track.hex());
            java.awt.Shape frame = CommanderSymbols.frameShape(CommanderSymbols.Frame.ENEMY, at,
                  radius * CommanderSymbols.FRAME);
            graphics.setColor(palette.colour(Role.HALO, 120));
            graphics.setStroke(new BasicStroke((float) (3 * pixel)));
            graphics.draw(frame);
            graphics.setColor(dim);
            graphics.setStroke(dashed);
            graphics.draw(frame);
            if (overlay.showsTrackReach() && (track.runMp() > 0)) {
                // as far as it can have gone since: its running move for each round unseen
                double reachHexes = track.runMp() * Math.max(1, track.age(round));
                double ring = reachHexes * map.hexStep();
                graphics.setStroke(dotted);
                graphics.draw(new java.awt.geom.Ellipse2D.Double(at.x - ring, at.y - ring, 2 * ring, 2 * ring));
            }
            screenLabels.add(new ScreenLabel(track.ageBadge(round), new Point2D.Double(at.x + (radius * 1.1),
                  at.y - (radius * 0.9)), palette.colour(Role.ENEMY), false, false));
            if (overlay.showsEnemyThreat()) {
                paintStaleThreat(graphics, map, track, pixel);
            }
        }
    }

    // each lost track's reach outlined, built once for each reach
    private final Map<Integer, ReachShapes> staleShapes = new java.util.HashMap<>();

    private void paintStaleThreat(Graphics2D graphics, BoardViewLessMinimapPanel map, TrackStore.Track track,
          double pixel) {
        Map<Coords, WeaponReach.Band> bands = reach.bandsOf(track.unit(), game.get().getBoard());
        if (bands.isEmpty()) {
            return;
        }
        ReachShapes shapes = staleShapes.get(track.unitId());
        if ((shapes == null) || (shapes.bands() != bands)) {
            shapes = shapesOf(map, track.hex(), Math.max(0, track.facing()), bands);
            staleShapes.put(track.unitId(), shapes);
        }
        graphics.setColor(palette.colour(Role.THREAT_LINE));
        graphics.setStroke(new BasicStroke((float) (1.3 * pixel), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
              new float[] { (float) (5 * pixel), (float) (4 * pixel) }, 0f));
        graphics.draw(shapes.edges());
        screenLabels.add(new ScreenLabel(megamek.client.ui.Messages.getString("Commander.track.stale"),
              new Point2D.Double(map.hexCenter(track.hex()).x, map.hexCenter(track.hex()).y + (map.hexRadius() * 1.5)),
              palette.colour(Role.THREAT_LINE, 255), true, true));
    }

    /**
     * The units' labels in three tiers by zoom: none when hexes are small, the model at a middle zoom, and the
     * selected and hovered units' long labels; placed so that none covers a symbol or another label.
     */
    private void paintUnitLabels(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        MapViewport viewport = map.getViewport();
        double scale = viewport.getScale();
        double hexPixels = map.hexStep() * scale;
        double half = map.hexRadius() * CommanderSymbols.FRAME * scale;
        graphics.setFont(type.mapLabel());
        FontMetrics metrics = graphics.getFontMetrics();
        Integer hovered = hoveredUnit.get();
        java.util.Set<Integer> chosen = new java.util.HashSet<>(selection.getIds());
        if (hovered != null) {
            chosen.add(hovered);
        }
        List<LabelPlacer.Wanted> wanted = new ArrayList<>();
        Map<Integer, String> texts = new java.util.HashMap<>();
        List<Object> key = new ArrayList<>();
        key.add(scale);
        for (Map.Entry<Integer, Point2D.Double> painted : map.paintedUnitCenters().entrySet()) {
            Entity unit = game.get().getEntity(painted.getKey());
            if (unit == null) {
                continue;
            }
            boolean isChosen = chosen.contains(unit.getId());
            if (!filter.labels(isChosen)) {
                continue;
            }
            boolean zoomedIn = filter.labelsAtAnyZoom() || (hexPixels >= NORMAL_LABELS_PIXELS);
            String text;
            if (isChosen && zoomedIn) {
                text = extendedLabel.apply(unit);
            } else if (isChosen || zoomedIn) {
                text = shortLabel(unit);
            } else {
                continue;
            }
            // the order and CASPAR's stance, in the label so it is placed clear of every symbol
            String badge = badges.apply(unit);
            if ((badge != null) && !badge.isEmpty()) {
                text = text + "  " + badge;
            }
            Point2D.Double at = viewport.toScreen(painted.getValue().x, painted.getValue().y);
            // the symbol's frame with its facing tick and condition bar: never covered
            java.awt.geom.Rectangle2D symbol = new java.awt.geom.Rectangle2D.Double(at.x - (half * 1.8),
                  at.y - (half * 1.8), half * 3.6, half * 3.6);
            wanted.add(new LabelPlacer.Wanted(unit.getId(), symbol, metrics.stringWidth(text) + 6,
                  metrics.getHeight(), isChosen ? 1 : 0));
            texts.put(unit.getId(), text);
            key.add(unit.getId());
            key.add(Math.round(at.x));
            key.add(Math.round(at.y));
            key.add(text);
        }
        if (!key.equals(labelsKey)) {
            labelPlaces = LabelPlacer.place(wanted);
            labelTexts = texts;
            Map<Integer, java.awt.geom.Rectangle2D> symbols = new java.util.HashMap<>();
            wanted.forEach(label -> symbols.put(label.id(), label.symbol()));
            labelSymbols = symbols;
            labelsKey = key;
        }
        for (Map.Entry<Integer, java.awt.geom.Rectangle2D> place : labelPlaces.entrySet()) {
            java.awt.geom.Rectangle2D box = place.getValue();
            String text = labelTexts.get(place.getKey());
            if (text == null) {
                continue;
            }
            java.awt.geom.Rectangle2D symbol = labelSymbols.get(place.getKey());
            if ((symbol != null) && LabelPlacer.isAway(symbol, box)) {
                // set further out: a leader to its symbol
                graphics.setColor(palette.colour(Role.VALUE));
                graphics.setStroke(new BasicStroke(1f));
                graphics.draw(new java.awt.geom.Line2D.Double(symbol.getCenterX(), symbol.getCenterY(),
                      box.getCenterX(), box.getCenterY()));
            }
            graphics.setColor(palette.colour(Role.STRIP));
            graphics.fill(box);
            graphics.setColor(palette.colour(chosen.contains(place.getKey()) ? Role.HEADING : Role.VALUE));
            graphics.drawString(text, (float) (box.getX() + 3), (float) (box.getY() + metrics.getAscent()));
        }
    }

    /** A unit's short label: its model, or its chassis when it has none. */
    static String shortLabel(Entity unit) {
        String model = unit.getModel();
        return ((model == null) || model.isBlank()) ? unit.getChassis() : model;
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        paintScreenLabels(graphics, map);
        paintUnitLabels(graphics, map);
        paintThreatBadges(graphics, map);
        if (overlay.isPaused()) {
            // a banner nobody can miss while orders are planned, at the top of the map
            String text = megamek.client.ui.Messages.getString("Commander.status.paused");
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setFont(type.alert());
            FontMetrics metrics = graphics.getFontMetrics();
            int width = metrics.stringWidth(text) + 24;
            int height = metrics.getHeight() + 8;
            int x = (map.getWidth() - width) / 2;
            // under the mission clock's row, clear of it
            int top = CommanderTacticalDisplay.RULER + 6 + type.clock().getSize() + 16;
            graphics.setColor(palette.colour(Role.PAUSE_BACK));
            Boxes.fill(graphics, x, top, width, height, 10, 10);
            graphics.setColor(palette.colour(Role.PAUSE_TEXT));
            graphics.drawString(text, x + 12, top + 4 + metrics.getAscent());
        }
        Rectangle box = selectionBox.get();
        if (box != null) {
            graphics.setColor(palette.colour(Role.BOX_FILL));
            graphics.fill(box);
            graphics.setColor(palette.colour(Role.BOX_EDGE));
            graphics.setStroke(new BasicStroke(1f));
            graphics.draw(box);
        }
    }

    private void addOrders(OrderShapes shapes, BoardViewLessMinimapPanel map, Entity unit, Point2D.Double center,
          double radius) {
        UnitOrders unitOrders = orders.effectiveOrders(unit);
        Optional<AttackOrder> attack = unitOrders.getAttackOrder();
        if (attack.isPresent()) {
            addAttack(shapes, map, attack.get(), center, radius);
        }
        List<Coords> route = formations.shownRoute(unit, unitOrders);
        // while attacking, the route waits: drawn fainter; fired on the move, the route is what the unit does
        boolean waiting = attack.isPresent() && !attack.get().isOnTheMove();
        Path2D.Double lines = waiting ? shapes.waitingRoutes : shapes.routes;
        Optional<List<Coords>> path = paths.pathOf(unit, route);
        if (path.isPresent()) {
            // along the hexes it is expected to walk, each one highlighted
            Path2D.Double hexes = waiting ? shapes.waitingPathHexes : shapes.pathHexes;
            List<Coords> walked = path.get();
            lines.moveTo(center.x, center.y);
            for (int index = 1; index < walked.size(); index++) {
                map.appendHexOutline(hexes, walked.get(index));
                Point2D.Double step = map.hexCenter(walked.get(index));
                lines.lineTo(step.x, step.y);
            }
        } else {
            // straight to each waypoint until the path is worked out, and always for a flier
            Point2D.Double from = center;
            for (Coords waypoint : route) {
                Point2D.Double to = map.hexCenter(waypoint);
                lines.moveTo(from.x, from.y);
                lines.lineTo(to.x, to.y);
                from = to;
            }
        }
        for (int index = 0; index < route.size(); index++) {
            Point2D.Double waypoint = map.hexCenter(route.get(index));
            shapes.badgePlaces.add(waypoint);
            shapes.numberPlaces.add(waypoint);
            shapes.numbers.add(String.valueOf(index + 1));
        }
    }

    private void addAttack(OrderShapes shapes, BoardViewLessMinimapPanel map, AttackOrder attack,
          Point2D.Double center, double radius) {
        // the target's symbol is only there when the player can see it; otherwise its last known place is shown
        Point2D.Double targetCenter = map.paintedUnitCenter(attack.getTargetId());
        boolean isSeen = targetCenter != null;
        if (!isSeen) {
            targetCenter = attack.getLastSeen().map(map::hexCenter).orElse(null);
        }
        if (targetCenter == null) {
            return;
        }
        Path2D.Double path = isSeen ? shapes.seenAttacks : shapes.lostAttacks;
        path.moveTo(center.x, center.y);
        path.lineTo(targetCenter.x, targetCenter.y);
        // the target's bracket: four corners round it
        double half = radius * 1.05;
        double arm = radius * 0.45;
        for (int corner = 0; corner < 4; corner++) {
            double dx = ((corner % 2) == 0) ? -1 : 1;
            double dy = (corner < 2) ? -1 : 1;
            double cornerX = targetCenter.x + (dx * half);
            double cornerY = targetCenter.y + (dy * half);
            path.moveTo(cornerX - (dx * arm), cornerY);
            path.lineTo(cornerX, cornerY);
            path.lineTo(cornerX, cornerY - (dy * arm));
        }
        if (!isSeen) {
            shapes.lostPlaces.add(targetCenter);
        }
    }

    private void paintMarker(Graphics2D graphics, BoardViewLessMinimapPanel map,
          CommanderOrderSender.ClickMarker marker, double radius) {
        Point2D.Double center = map.hexCenter(marker.hex());
        long age = System.currentTimeMillis() - marker.shownAt();
        float fade = Math.max(0f, 1f - ((float) age / CommanderOrderSender.MARKER_MILLIS));
        graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0.25f, fade)));
        graphics.setColor(palette.colour(marker.isAttack() ? Role.ATTACK : Role.OWN_LINE));
        graphics.setStroke(new BasicStroke(2.5f));
        double grow = radius * (0.6 + (0.6 * (1f - fade)));
        graphics.draw(circle(center, grow));
        graphics.draw(circle(center, grow * 0.45));
        graphics.setComposite(AlphaComposite.SrcOver);
    }

    private CommanderPalette.Preset badgePreset;
    private CommanderPalette.Preset ringPreset;
    private BufferedImage badgeImage;
    private double badgeImageScale = -1;
    private BufferedImage ringImage;
    private double ringImageScale = -1;

    /** A waypoint badge, drawn at the device's pixel size for this zoom. */
    private BufferedImage badgeSprite(double worldRadius, double deviceScale) {
        if ((badgeImage == null) || (badgeImageScale != deviceScale) || (badgePreset != palette.getPreset())) {
            badgePreset = palette.getPreset();
            badgeImage = sprite(worldRadius, deviceScale, (graphics, center, pixels) -> {
                Ellipse2D badge = circle(center, pixels - 1);
                graphics.setColor(palette.colour(Role.WAYPOINT_FILL));
                graphics.fill(badge);
                graphics.setStroke(new BasicStroke((float) Math.max(1, 1.2 * deviceScale)));
                graphics.setColor(palette.colour(Role.ROUTE));
                graphics.draw(badge);
            });
            badgeImageScale = deviceScale;
        }
        return badgeImage;
    }

    /** The ring round a selected unit, drawn at the device's pixel size for this zoom. */
    private BufferedImage ringSprite(double worldRadius, double deviceScale) {
        if ((ringImage == null) || (ringImageScale != deviceScale) || (ringPreset != palette.getPreset())) {
            ringPreset = palette.getPreset();
            ringImage = sprite(worldRadius, deviceScale, (graphics, center, pixels) -> {
                graphics.setStroke(new BasicStroke((float) Math.max(1, 2 * deviceScale)));
                // a dark edge outside the own-hue ring keeps it clear over light ground
                graphics.setColor(palette.colour(Role.HALO));
                graphics.setStroke(new BasicStroke((float) Math.max(1, 3.5 * deviceScale)));
                graphics.draw(circle(center, pixels - Math.max(1.5, 1.6 * deviceScale)));
                graphics.setStroke(new BasicStroke((float) Math.max(1, 2 * deviceScale)));
                graphics.setColor(palette.colour(Role.OWN_LINE));
                graphics.draw(circle(center, pixels - Math.max(1.5, 1.6 * deviceScale)));
            });
            ringImageScale = deviceScale;
        }
        return ringImage;
    }

    private interface SpritePainter {
        void paint(Graphics2D graphics, Point2D.Double center, double pixelRadius);
    }

    private static BufferedImage sprite(double worldRadius, double deviceScale, SpritePainter painter) {
        double pixelRadius = worldRadius * deviceScale;
        int size = Math.max(4, (int) Math.ceil(2 * pixelRadius) + 2);
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        painter.paint(graphics, new Point2D.Double(size / 2.0, size / 2.0), pixelRadius);
        graphics.dispose();
        return image;
    }

    /** Draws an image centered on each map point, at its world size, which is its own pixel size on the device. */
    private static void stamp(Graphics2D graphics, BufferedImage sprite, List<Point2D.Double> places) {
        double worldSize = sprite.getWidth() / Math.max(1e-6, Math.abs(graphics.getTransform().getScaleX()));
        for (Point2D.Double place : places) {
            AffineTransform at = AffineTransform.getTranslateInstance(place.x - (worldSize / 2), place.y
                  - (worldSize / 2));
            at.scale(worldSize / sprite.getWidth(), worldSize / sprite.getHeight());
            graphics.drawImage(sprite, at, null);
        }
    }

    private static String groupText(List<Integer> unitGroups) {
        StringBuilder text = new StringBuilder();
        for (int number : unitGroups) {
            text.append(number);
        }
        return text.toString();
    }

    /** This paint's map labels, on the screen at their places, at a size that does not change with the zoom. */
    private void paintScreenLabels(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        if (screenLabels.isEmpty()) {
            return;
        }
        MapViewport viewport = map.getViewport();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setFont(type.mapLabel());
        FontMetrics metrics = graphics.getFontMetrics();
        Color halo = palette.colour(Role.HALO);
        for (ScreenLabel label : List.copyOf(screenLabels)) {
            Point2D.Double at = viewport.toScreen(label.at().x, label.at().y);
            if ((at.x < -20) || (at.y < -20) || (at.x > map.getWidth() + 20) || (at.y > map.getHeight() + 20)) {
                continue;
            }
            int width = metrics.stringWidth(label.text());
            float x = (float) (label.centred() ? at.x - (width / 2.0) : at.x);
            float y = (float) (label.centred() ? at.y + ((metrics.getAscent() - metrics.getDescent()) / 2.0) : at.y);
            if (label.outline()) {
                // a dark outline keeps the letters readable on any ground
                graphics.setColor(halo);
                for (double[] offset : LABEL_OUTLINE) {
                    graphics.drawString(label.text(), (float) (x + offset[0]), (float) (y + offset[1]));
                }
            } else {
                graphics.setColor(halo);
                graphics.fill(new Rectangle((int) x - 2, (int) y - metrics.getAscent(), width + 4,
                      metrics.getHeight()));
            }
            graphics.setColor(label.colour());
            graphics.drawString(label.text(), x, y);
        }
    }

    private static Ellipse2D circle(Point2D.Double center, double radius) {
        return new Ellipse2D.Double(center.x - radius, center.y - radius, 2 * radius, 2 * radius);
    }
}
