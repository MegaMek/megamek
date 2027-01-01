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
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.common.game.Game;
import megamek.common.orders.FormationShape;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;

/**
 * Lances when zoomed out: on a large board, too far out to tell units apart, each formation of the player's is drawn
 * as one bracket round its units with its shape, how many it has and an aggregate condition bar; its units shrink to
 * dots under it.
 *
 * <p>Only painting lives here.</p>
 */
public final class LanceAggregate implements BoardViewLessMinimapPanel.MapLayer {

    /** Hexes narrower than this on the screen, in pixels, aggregate formations into lances. */
    public static final double AGGREGATE_PIXELS = 13;

    private final Supplier<Game> game;
    private final CommanderSide side;
    private final Function<Entity, UnitOrders> orders;
    private final CommanderPalette palette;
    private final CommanderType type;
    private final List<Object[]> labels = new ArrayList<>();

    /**
     * @param game    the game
     * @param side    whose units are the player's
     * @param orders  each unit's orders as shown
     * @param palette the colours
     * @param type    the type sizes
     */
    public LanceAggregate(Supplier<Game> game, CommanderSide side, Function<Entity, UnitOrders> orders,
          CommanderPalette palette, CommanderType type) {
        this.game = game;
        this.side = side;
        this.orders = orders;
        this.palette = palette;
        this.type = type;
    }

    /**
     * @return {@code true} at a zoom where formations are drawn as lances
     */
    public static boolean aggregates(BoardViewLessMinimapPanel map) {
        return (map.hexStep() * map.getViewport().getScale()) < AGGREGATE_PIXELS;
    }

    /**
     * @return the player's formations of two or more units on the board, by leader
     */
    public static Map<Integer, List<Entity>> lances(Game game, CommanderSide side,
          Function<Entity, UnitOrders> orders) {
        Map<Integer, List<Entity>> lances = new LinkedHashMap<>();
        for (Entity unit : game.getEntitiesVector()) {
            if (side.isOwnUnit(unit) && (unit.getPosition() != null)) {
                orders.apply(unit).getFormation().ifPresent(formation -> lances.computeIfAbsent(
                      formation.getLeaderId(), leader -> new ArrayList<>()).add(unit));
            }
        }
        lances.values().removeIf(members -> members.size() < 2);
        return lances;
    }

    /**
     * @return a lance's condition: the mean share of armor and structure its units have left
     */
    public static double conditionOf(List<Entity> members) {
        return members.stream().mapToDouble(UnitHealth::fraction).average().orElse(0);
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        labels.clear();
        if (!aggregates(map)) {
            return;
        }
        double pixel = 1.0 / Math.max(0.05, map.getViewport().getScale());
        double radius = map.hexRadius();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Map.Entry<Integer, List<Entity>> lance : lances(game.get(), side, orders).entrySet()) {
            Rectangle2D.Double box = null;
            for (Entity unit : lance.getValue()) {
                Point2D.Double at = map.hexCenter(unit.getPosition());
                Rectangle2D.Double around = new Rectangle2D.Double(at.x - radius, at.y - radius, 2 * radius,
                      2 * radius);
                box = (box == null) ? around : (Rectangle2D.Double) box.createUnion(around);
            }
            if (box == null) {
                continue;
            }
            // the bracket: corners only, as a unit's frame grouped
            double arm = Math.min(box.width, box.height) * 0.35;
            java.awt.geom.Path2D.Double bracket = new java.awt.geom.Path2D.Double();
            for (int corner = 0; corner < 4; corner++) {
                double x = ((corner % 2) == 0) ? box.getMinX() : box.getMaxX();
                double y = (corner < 2) ? box.getMinY() : box.getMaxY();
                double dx = ((corner % 2) == 0) ? 1 : -1;
                double dy = (corner < 2) ? 1 : -1;
                bracket.moveTo(x + (dx * arm), y);
                bracket.lineTo(x, y);
                bracket.lineTo(x, y + (dy * arm));
            }
            graphics.setColor(palette.colour(Role.HALO));
            graphics.setStroke(new BasicStroke((float) (4 * pixel)));
            graphics.draw(bracket);
            graphics.setColor(palette.colour(Role.OWN_LINE));
            graphics.setStroke(new BasicStroke((float) (2 * pixel)));
            graphics.draw(bracket);
            double condition = conditionOf(lance.getValue());
            double barTop = box.getMaxY() + (2 * pixel);
            double barHeight = 4 * pixel;
            graphics.setColor(palette.colour(Role.HEALTH_BACK));
            graphics.fill(new Rectangle2D.Double(box.getMinX(), barTop, box.width, barHeight));
            graphics.setColor(palette.colour(switch (UnitHealth.band(condition)) {
                case HEALTHY -> Role.HEALTH_WHOLE;
                case WOUNDED -> Role.HEALTH_WOUNDED;
                case CRITICAL -> Role.HEALTH_CRITICAL;
            }));
            graphics.fill(new Rectangle2D.Double(box.getMinX(), barTop, box.width * condition, barHeight));
            FormationShape shape = orders.apply(lance.getValue().get(0)).getFormation().map(
                  megamek.common.orders.FormationOrder::getShape).orElse(null);
            labels.add(new Object[] { Messages.getString("Commander.lance.label", FormationChoice.displayName(shape),
                  lance.getValue().size()), new Point2D.Double(box.getCenterX(), box.getMinY()) });
        }
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        if (labels.isEmpty()) {
            return;
        }
        graphics.setFont(type.label());
        FontMetrics metrics = graphics.getFontMetrics();
        for (Object[] label : List.copyOf(labels)) {
            Point2D.Double world = (Point2D.Double) label[1];
            Point2D.Double at = map.getViewport().toScreen(world.x, world.y);
            String text = (String) label[0];
            int width = metrics.stringWidth(text) + 6;
            graphics.setColor(palette.colour(Role.STRIP));
            graphics.fillRect((int) (at.x - (width / 2.0)), (int) at.y - metrics.getHeight() - 2, width,
                  metrics.getHeight());
            graphics.setColor(palette.colour(Role.HEADING));
            graphics.drawString(text, (float) (at.x - (width / 2.0) + 3), (float) at.y - metrics.getDescent() - 2);
        }
    }
}
