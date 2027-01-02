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
import java.awt.Stroke;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;

/**
 * The bot's intent for each of the player's units, on the map: a badge with its order and stance; a dashed projection
 * of this round's move along its route, with a tick where the round ends, the way it will face there and how many seen
 * enemies can hit that hex; for a unit without orders, a dashed arrow toward where the bot is taking it; and where a
 * unit left its projection this round, a mark with the deviation's class.
 *
 * <p>Only painting lives here: it reads the orders, the bot's view and the deviations, and changes nothing but the
 * projections it hands on to be compared after the move.</p>
 */
public final class IntentPainter implements BoardViewLessMinimapPanel.MapLayer {

    /** An intent arrow is no longer than this, in hexes. */
    static final int ARROW_HEXES = 3;
    /** Badges are written on every unit when a hex is at least this wide on the screen. */
    static final double BADGE_PIXELS = 22;

    /** Hands on a unit's projection, to be laid against its move afterwards. */
    public interface ProjectionSink {
        void projected(Entity unit, Coords start, MoveProjection projection);
    }

    private final Supplier<Game> game;
    private final CommanderSide side;
    private final Function<Entity, UnitOrders> orders;
    private final FormationPreview formations;
    private final RoutePathPlanner paths;
    private final Supplier<BotView> bot;
    private final DeviationTracker deviations;
    private final EnemyThreat threat;
    private final TrackStore tracks;
    private final OverlayOptions overlay;
    private final UnitSelection selection;
    private final CommanderPalette palette;
    private final CommanderType type;
    private final ProjectionSink sink;
    private final List<Badge> badges = new ArrayList<>();
    private volatile DisplayFilter filter = new DisplayFilter();
    private volatile java.util.function.Predicate<Entity> staged = unit -> false;

    /**
     * @param staged from now on, whether a unit's orders are held until Go: drawn dashed grey and marked STAGED
     */
    public void setStaged(java.util.function.Predicate<Entity> staged) {
        this.staged = staged;
    }

    /**
     * @param filter from now on, what the map leaves out
     */
    public void setFilter(DisplayFilter filter) {
        this.filter = filter;
    }

    /** The lines of one opacity: the selected units' at full strength, the rest dimmed while there is a selection. */
    private static final class Lines {
        final Path2D.Double projections = new Path2D.Double();
        final Path2D.Double ticks = new Path2D.Double();
        final Path2D.Double arrows = new Path2D.Double();
    }

    private record Badge(String text, Point2D.Double at, Color colour) {}

    /**
     * @param game        the game
     * @param side        whose units are the player's
     * @param orders      each unit's orders as shown
     * @param paths       the planned path along each route
     * @param bot         what the side's bot is known to intend
     * @param deviations  where units left their projections
     * @param threat      what the seen enemies can hit
     * @param tracks      what the side knows of the enemy
     * @param overlay     what the map shows
     * @param selection   the selected units
     * @param palette     the colours
     * @param type        the type sizes
     * @param sink        takes each projection before the unit moves
     */
    public IntentPainter(Supplier<Game> game, CommanderSide side, Function<Entity, UnitOrders> orders,
          RoutePathPlanner paths, Supplier<BotView> bot, DeviationTracker deviations, EnemyThreat threat,
          TrackStore tracks, OverlayOptions overlay, UnitSelection selection, CommanderPalette palette,
          CommanderType type, ProjectionSink sink) {
        this.game = game;
        this.side = side;
        this.orders = orders;
        this.formations = new FormationPreview(unitId -> game.get().getEntity(unitId), orders);
        this.paths = paths;
        this.bot = bot;
        this.deviations = deviations;
        this.threat = threat;
        this.tracks = tracks;
        this.overlay = overlay;
        this.selection = selection;
        this.palette = palette;
        this.type = type;
        this.sink = sink;
    }

    /**
     * @return a unit's badge as its label carries it: its order and the bot's stance, a formation of one counted as
     *       on its own
     */
    public static String badgeFor(Entity unit, UnitOrders given, Optional<String> behavior, Game game,
          Function<Entity, UnitOrders> orders) {
        boolean inFormation = given.getFormation().filter(formation -> (formation.getLeaderId() != unit.getId())
              || game.getEntitiesVector().stream().anyMatch(other -> (other.getId() != unit.getId())
              && orders.apply(other).getFormation().filter(theirs -> theirs.getLeaderId() == unit.getId())
              .isPresent())).isPresent();
        return badgeOf(given, behavior, inFormation);
    }

    /**
     * @return the unit's badge: its order and the bot's stance, such as "RTE ENG"
     */
    static String badgeOf(UnitOrders given, Optional<String> behavior) {
        return badgeOf(given, behavior, given.getFormation().isPresent());
    }

    /**
     * @param inFormation {@code false} for a unit alone, even one carrying the contact rule as a formation of one
     *
     * @return the unit's badge: its order and the bot's stance
     */
    static String badgeOf(UnitOrders given, Optional<String> behavior, boolean inFormation) {
        String order;
        if (inFormation) {
            order = Messages.getString("Commander.order.formation");
        } else if (given.hasAttackOrder() && !given.getAttackOrder().get().isOnTheMove()) {
            order = Messages.getString("Commander.order.attack");
        } else if (given.hasRoute()) {
            order = Messages.getString("Commander.order.route");
        } else if (given.getHoldSinceRound() >= 0) {
            order = Messages.getString("Commander.order.hold");
        } else {
            order = Messages.getString("Commander.order.none");
        }
        // fire on the move goes with whatever order it follows: that order's code, then FOM
        String shown = given.getAttackOrder().map(megamek.common.orders.AttackOrder::isOnTheMove).orElse(false)
              ? order + " " + Messages.getString("Commander.order.fireOnMove") : order;
        return behavior.map(stance -> Messages.getString("Commander.badge", shown, BotReasons.stanceOf(stance)))
              .orElse(shown);
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        badges.clear();
        if (!overlay.showsIntent()) {
            return;
        }
        paintUnion = threat.union();
        Game current = game.get();
        BotView view = bot.get();
        double radius = map.hexRadius();
        double scale = Math.max(0.05, map.getViewport().getScale());
        double pixel = 1.0 / scale;
        DisplayFilter shown = filter;
        boolean anySelected = !selection.isEmpty();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Lines strong = new Lines();
        Lines dimmed = new Lines();
        List<Point2D.Double> threatPlaces = new ArrayList<>();
        List<Integer> threatCounts = new ArrayList<>();
        for (Map.Entry<Integer, Point2D.Double> painted : map.paintedUnitCenters().entrySet()) {
            Entity unit = current.getEntity(painted.getKey());
            if ((unit == null) || !side.isOwnUnit(unit) || (unit.getPosition() == null)) {
                continue;
            }
            Point2D.Double center = painted.getValue();
            UnitOrders given = orders.apply(unit);
            boolean isSelected = selection.contains(unit.getId());
            if (!shown.intent(isSelected)) {
                continue;
            }
            Lines lines = (anySelected && !isSelected) ? dimmed : strong;
            Path2D.Double projections = lines.projections;
            Path2D.Double ticks = lines.ticks;
            Path2D.Double arrows = lines.arrows;
            if (staged.test(unit)) {
                // an order held until Go: dashed grey along its route, not yet given
                Path2D.Double held = new Path2D.Double();
                held.moveTo(center.x, center.y);
                for (Coords waypoint : given.getRoute()) {
                    held.lineTo(map.hexCenter(waypoint).x, map.hexCenter(waypoint).y);
                }
                graphics.setColor(palette.colour(Role.STAGED));
                graphics.setStroke(new BasicStroke((float) (2 * pixel), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND,
                      1f, new float[] { (float) (5 * pixel), (float) (4 * pixel) }, 0f));
                graphics.draw(held);
                badges.add(new Badge(Messages.getString("Commander.status.staged"), new Point2D.Double(center.x,
                      center.y - (radius * 2.3)), palette.colour(Role.STAGED)));
                continue;
            }
            // the order and stance badge is written in the unit's label, which is placed clear of every symbol
            List<Coords> route = formations.shownRoute(unit, given);
            Optional<List<Coords>> path = route.isEmpty() ? Optional.empty() : paths.pathOf(unit, route);
            if (path.isPresent() && (path.get().size() > 1)) {
                MoveProjection projection = MoveProjection.of(path.get(), Math.max(1, unit.getRunMP()));
                if (!unit.isDone()) {
                    sink.projected(unit, unit.getPosition(), projection);
                }
                // this round's part of the route, dashed: a projection, not a fact
                projections.moveTo(center.x, center.y);
                for (Coords step : projection.hexes()) {
                    Point2D.Double at = map.hexCenter(step);
                    projections.lineTo(at.x, at.y);
                }
                Point2D.Double end = map.hexCenter(projection.end());
                if (projection.endFacing() >= 0) {
                    double angle = Math.toRadians(projection.endFacing() * 60);
                    // the tick across the path where the round ends
                    double across = angle + (Math.PI / 2);
                    ticks.moveTo(end.x + (Math.sin(across) * radius * 0.6), end.y - (Math.cos(across) * radius * 0.6));
                    ticks.lineTo(end.x - (Math.sin(across) * radius * 0.6), end.y + (Math.cos(across) * radius * 0.6));
                    // and a chevron the way it will face
                    Point2D.Double tip = new Point2D.Double(end.x + (Math.sin(angle) * radius * 0.85),
                          end.y - (Math.cos(angle) * radius * 0.85));
                    ticks.moveTo(end.x + (Math.sin(angle - 0.6) * radius * 0.45),
                          end.y - (Math.cos(angle - 0.6) * radius * 0.45));
                    ticks.lineTo(tip.x, tip.y);
                    ticks.lineTo(end.x + (Math.sin(angle + 0.6) * radius * 0.45),
                          end.y - (Math.cos(angle + 0.6) * radius * 0.45));
                }
                int reaching = threatCount(projection.end());
                if (reaching > 0) {
                    threatPlaces.add(new Point2D.Double(end.x + (radius * 0.9), end.y + (radius * 0.9)));
                    threatCounts.add(reaching);
                }
            } else if (!given.hasRoute() && !given.hasAttackOrder()) {
                // no orders: an arrow toward where the bot takes it - its waypoint, or the nearest enemy it knows of
                Optional<Coords> toward = view.waypoint(unit.getId()).or(() -> nearestEnemy(unit));
                if (toward.isPresent() && !toward.get().equals(unit.getPosition())) {
                    Point2D.Double target = map.hexCenter(toward.get());
                    double dx = target.x - center.x;
                    double dy = target.y - center.y;
                    double length = Math.hypot(dx, dy);
                    double most = ARROW_HEXES * map.hexStep();
                    double share = Math.min(1.0, most / Math.max(1e-6, length));
                    Point2D.Double tip = new Point2D.Double(center.x + (dx * share), center.y + (dy * share));
                    arrows.moveTo(center.x, center.y);
                    arrows.lineTo(tip.x, tip.y);
                    double angle = Math.atan2(dy, dx);
                    arrows.moveTo(tip.x + (Math.cos(angle + 2.6) * radius * 0.6),
                          tip.y + (Math.sin(angle + 2.6) * radius * 0.6));
                    arrows.lineTo(tip.x, tip.y);
                    arrows.lineTo(tip.x + (Math.cos(angle - 2.6) * radius * 0.6),
                          tip.y + (Math.sin(angle - 2.6) * radius * 0.6));
                }
            }
        }
        java.awt.Composite composite = graphics.getComposite();
        graphics.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER,
              DisplayFilter.DIMMED));
        drawLines(graphics, dimmed, pixel);
        graphics.setComposite(composite);
        drawLines(graphics, strong, pixel);
        for (int index = 0; index < threatPlaces.size(); index++) {
            badges.add(new Badge(Messages.getString("Commander.threat.count", threatCounts.get(index), "")
                  .trim(), threatPlaces.get(index), palette.colour(Role.ENEMY)));
        }
        paintDeviations(graphics, map, pixel);
    }

    private void drawLines(Graphics2D graphics, Lines lines, double pixel) {
        Color own = palette.colour(Role.OWN_LINE);
        Stroke halo = new BasicStroke((float) (4.2 * pixel), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Stroke dashed = new BasicStroke((float) (2.2 * pixel), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
              new float[] { (float) (7 * pixel), (float) (4 * pixel) }, 0f);
        // the halo, a dark band under the dashed line, drawn without smoothing: its edge is not seen, and smoothing
        // such wide lines over the whole force was most of a busy paint's work
        Object smoothing = graphics.getRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING);
        graphics.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
              java.awt.RenderingHints.VALUE_ANTIALIAS_OFF);
        graphics.setColor(palette.colour(Role.HALO, 150));
        graphics.setStroke(halo);
        graphics.draw(lines.projections);
        graphics.draw(lines.arrows);
        graphics.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
              (smoothing == null) ? java.awt.RenderingHints.VALUE_ANTIALIAS_ON : smoothing);
        graphics.setColor(own);
        graphics.setStroke(dashed);
        graphics.draw(lines.projections);
        graphics.draw(lines.arrows);
        graphics.setStroke(new BasicStroke((float) (2 * pixel), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.draw(lines.ticks);
    }

    // how many seen enemies reach each end hex, kept while the enemies' reach is the same
    private Object threatFrom;
    private final Map<Coords, Integer> threatCounts = new java.util.HashMap<>();

    // the enemies' reach this paint: worked out once, not for each projection
    private Object paintUnion;

    private int threatCount(Coords hex) {
        Object union = (paintUnion != null) ? paintUnion : threat.union();
        if (union != threatFrom) {
            threatCounts.clear();
            threatFrom = union;
        }
        return threatCounts.computeIfAbsent(hex, end -> threat.reachingAt(end).size());
    }

    private Optional<Coords> nearestEnemy(Entity unit) {
        return tracks.tracks().stream().map(TrackStore.Track::hex)
              .min(java.util.Comparator.comparingInt(hex -> hex.distance(unit.getPosition())));
    }

    /** Where units left their projections this round: a ring with a slash, and the class of the deviation. */
    private void paintDeviations(Graphics2D graphics, BoardViewLessMinimapPanel map, double pixel) {
        int round = game.get().getCurrentRound();
        double radius = map.hexRadius();
        for (DeviationTracker.Deviation deviation : deviations.deviations()) {
            if (deviation.round() != round) {
                continue;
            }
            Point2D.Double at = map.hexCenter(deviation.at());
            Color colour = (deviation.kind() == BotReasons.Deviation.OVERRIDE) ? palette.colour(Role.ALERT_P1)
                  : palette.colour(Role.HEADING);
            graphics.setColor(palette.colour(Role.HALO));
            graphics.setStroke(new BasicStroke((float) (3.5 * pixel)));
            graphics.draw(new java.awt.geom.Ellipse2D.Double(at.x - (radius * 0.55), at.y - (radius * 0.55),
                  radius * 1.1, radius * 1.1));
            graphics.setColor(colour);
            graphics.setStroke(new BasicStroke((float) (1.6 * pixel)));
            graphics.draw(new java.awt.geom.Ellipse2D.Double(at.x - (radius * 0.55), at.y - (radius * 0.55),
                  radius * 1.1, radius * 1.1));
            graphics.draw(new Line2D.Double(at.x - (radius * 0.4), at.y + (radius * 0.4), at.x + (radius * 0.4),
                  at.y - (radius * 0.4)));
            badges.add(new Badge(deviation.kind().displayName().toUpperCase(), new Point2D.Double(at.x,
                  at.y - (radius * 1.0)), colour));
        }
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        if (badges.isEmpty()) {
            return;
        }
        MapViewport viewport = map.getViewport();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        for (Badge badge : List.copyOf(badges)) {
            Point2D.Double at = viewport.toScreen(badge.at().x, badge.at().y);
            int width = metrics.stringWidth(badge.text()) + 6;
            int x = (int) Math.round(at.x - (width / 2.0));
            int y = (int) Math.round(at.y);
            graphics.setColor(palette.colour(Role.STRIP));
            graphics.fillRect(x, y, width, metrics.getHeight());
            graphics.setColor(badge.colour());
            graphics.drawString(badge.text(), x + 3, y + metrics.getAscent());
        }
    }
}
