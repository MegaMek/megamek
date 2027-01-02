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
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.client.ui.dialogs.minimap.MinimapPanel;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.units.Entity;

/**
 * The overview inset: the whole board small, at the right of the map, with the part the map shows framed and a dot for
 * each unit the side sees, own and enemy in their hues; a click in it moves the map there.
 *
 * <p>Painting lives here; the click is handed back through {@link #worldAt}.</p>
 */
public final class OverviewInset implements BoardViewLessMinimapPanel.MapLayer {

    /** The inset's width, in pixels at a GUI scale of one. */
    static final int WIDTH = 180;

    private final Supplier<Game> game;
    private final CommanderSide side;
    private final OverlayOptions overlay;
    private final CommanderPalette palette;
    private Board imageBoard;
    private BufferedImage image;
    private BufferedImage scaled;
    private Object scaledKey;
    private volatile @Nullable Rectangle bounds;
    private volatile double worldPerPixel = 1;

    /**
     * @param game    the game
     * @param side    whose units are the player's
     * @param overlay whether the inset shows
     * @param palette the colours
     */
    public OverviewInset(Supplier<Game> game, CommanderSide side, OverlayOptions overlay, CommanderPalette palette) {
        this.game = game;
        this.side = side;
        this.overlay = overlay;
        this.palette = palette;
    }

    /**
     * @return the map point under a point of the inset, or {@code null} when the point is not on it
     */
    public @Nullable Point2D.Double worldAt(int screenX, int screenY) {
        Rectangle box = bounds;
        if ((box == null) || !box.contains(screenX, screenY)) {
            return null;
        }
        return new Point2D.Double((screenX - box.x) * worldPerPixel, (screenY - box.y) * worldPerPixel);
    }

    /** @return where the inset was drawn last, or {@code null} */
    public @Nullable Rectangle bounds() {
        return bounds;
    }

    @Override
    public void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        // drawn on the screen only
    }

    @Override
    public void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {
        Game current = game.get();
        Board board = current.getBoard();
        if (!overlay.showsOverview() || overlay.hidesHud() || (board == null) || (board.getWidth() == 0)) {
            bounds = null;
            return;
        }
        if ((image == null) || (imageBoard != board)) {
            image = MinimapPanel.getMinimapImageMaxZoom(board);
            imageBoard = board;
        }
        int width = megamek.client.ui.util.UIUtil.scaleForGUI(WIDTH);
        double scale = width / (double) image.getWidth();
        int height = (int) Math.round(image.getHeight() * scale);
        int x = map.getWidth() - CommanderTacticalDisplay.RULER - 12 - width;
        int y = (map.getHeight() - height) / 2;
        Rectangle box = new Rectangle(x, y, width, height);
        bounds = box;
        worldPerPixel = 1 / scale;
        // the board small, scaled and washed once for each board, size and palette, then only copied
        List<Object> key = List.of(image, width, height, palette.getPreset());
        if (!key.equals(scaledKey)) {
            scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D small = scaled.createGraphics();
            small.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            small.drawImage(image, 0, 0, width, height, null);
            small.setColor(palette.colour(Role.WASH));
            small.fillRect(0, 0, width, height);
            small.dispose();
            scaledKey = key;
        }
        graphics.drawImage(scaled, x, y, null);
        // the units the side sees, as dots
        for (Point2D.Double unitAt : map.paintedUnitCenters().values()) {
            graphics.setColor(palette.colour(Role.VALUE));
            graphics.fillRect(x + (int) (unitAt.x * scale) - 1, y + (int) (unitAt.y * scale) - 1, 3, 3);
        }
        for (var painted : map.paintedUnitCenters().entrySet()) {
            Entity unit = current.getEntity(painted.getKey());
            if (unit != null) {
                graphics.setColor(palette.colour(side.isEnemy(unit) ? Role.ENEMY : Role.OWN_LINE));
                graphics.fillRect(x + (int) (painted.getValue().x * scale) - 2, y + (int) (painted.getValue().y
                      * scale) - 2, 4, 4);
            }
        }
        // the part of the board the map shows
        MapViewport viewport = map.getViewport();
        Point2D.Double topLeft = viewport.toWorld(0, 0);
        Point2D.Double bottomRight = viewport.toWorld(map.getWidth(), map.getHeight());
        Rectangle2D.Double view = new Rectangle2D.Double(x + (topLeft.x * scale), y + (topLeft.y * scale),
              (bottomRight.x - topLeft.x) * scale, (bottomRight.y - topLeft.y) * scale);
        graphics.setStroke(new BasicStroke(1.5f));
        graphics.setColor(palette.colour(Role.HEADING));
        graphics.draw(view.createIntersection(new Rectangle2D.Double(x, y, width, height)));
        graphics.setColor(palette.colour(Role.CHROME));
        graphics.draw(box);
    }

    /**
     * @return the hex under a point of the inset, or {@code null}
     */
    public @Nullable Coords hexAt(BoardViewLessMinimapPanel map, int screenX, int screenY) {
        Point2D.Double world = worldAt(screenX, screenY);
        return (world == null) ? null : map.coordsAtWorld(world.x, world.y);
    }
}
