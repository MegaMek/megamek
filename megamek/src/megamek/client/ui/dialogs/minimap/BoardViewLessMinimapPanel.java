/*
 * Copyright (C) 2025-2027 The MegaMek Team. All Rights Reserved.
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

package megamek.client.ui.dialogs.minimap;

import static megamek.client.ui.dialogs.minimap.MinimapUnitSymbols.FACING_ARROW;
import static megamek.client.ui.dialogs.minimap.MinimapUnitSymbols.STRAT_BASE_RECT;
import static megamek.client.ui.dialogs.minimap.MinimapUnitSymbols.STRAT_CX;
import static megamek.client.ui.dialogs.minimap.MinimapUnitSymbols.STRAT_SYMBOL_SIZE;
import static megamek.common.units.Terrains.BUILDING;
import static megamek.common.units.Terrains.FUEL_TANK;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import javax.swing.JPanel;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;

import jakarta.annotation.Nullable;
import megamek.MMConstants;
import megamek.client.Client;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.client.ui.clientGUI.commander.MapViewport;
import megamek.client.ui.clientGUI.commander.MoveAnimator;
import megamek.client.ui.clientGUI.overlay.IFF;
import megamek.client.ui.clientGUI.overlay.OverlayPainter;
import megamek.client.ui.clientGUI.overlay.OverlayPanel;
import megamek.common.Hex;
import megamek.common.Player;
import megamek.common.actions.AttackAction;
import megamek.common.actions.EntityAction;
import megamek.common.board.Board;
import megamek.common.board.BoardLocation;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.event.GameListenerAdapter;
import megamek.common.event.GameNewActionEvent;
import megamek.common.event.GamePhaseChangeEvent;
import megamek.common.event.GameTurnChangeEvent;
import megamek.common.event.board.GameBoardChangeEvent;
import megamek.common.event.entity.GameEntityChangeEvent;
import megamek.common.event.entity.GameEntityRemoveEvent;
import megamek.common.game.Game;
import megamek.common.game.IGame;
import megamek.common.options.OptionsConstants;
import megamek.common.units.*;
import org.apache.commons.text.StringEscapeUtils;

/**
 * The Commander window's map. It draws the board, the units the local player can see, their recent moves and attacks,
 * in its own map pixels, through a {@link MapViewport} that pans and zooms it. Layers added with
 * {@link #addMapLayer(MapLayer)} draw on top, such as the Commander's selection and orders; the mouse and keys are
 * handled elsewhere and act on this map through {@link #coordsAt}, {@link #unitIdAt} and {@link #getViewport()}.
 */
public class BoardViewLessMinimapPanel extends JPanel implements OverlayPainter, HexPickingMap {
    private final Client client;
    private final IGame game;
    private final List<Blip> removedUnits;
    private final List<Line> lines;
    private final List<Line> attackActions;
    private final List<OverlayPanel> overlays;
    private final static int unitSize = 10;
    // how near a click must be to a unit symbol's center, in map pixels, to pick that unit
    private static final double UNIT_HIT_RADIUS = 10;

    private record Blip(int x, int y, String code, IFF iff, Color color, int round) {}

    private record Line(int x1, int y1, int x2, int y2, Color color, int round) {}

    // everything is drawn in map pixels; the viewport places and zooms them in the panel
    private final MapViewport viewport = new MapViewport(50, 50);
    private static final int xOffset = 0;
    private static final int yOffset = 0;
    // where each visible unit's symbol was drawn last, in map pixels, so a click picks exactly what is on screen
    private final Map<Integer, Point2D.Double> paintedUnitCenters = new LinkedHashMap<>();
    private final List<MapLayer> mapLayers = new ArrayList<>();
    private volatile @Nullable Function<MouseEvent, String> tipProvider;
    private volatile @Nullable MoveFilter moveFilter;
    private volatile @Nullable java.util.function.Supplier<Color> background;
    private volatile @Nullable IntFunction<Optional<MoveAnimator.Pose>> unitPoses;
    private volatile @Nullable Function<Entity, Color> unitColour;
    private volatile java.util.function.BooleanSupplier heightsShown = () -> true;
    // the background, terrain, heights and everything the layers draw under the units, as one picture
    private final ScreenLayerCache baseCache = new ScreenLayerCache(true);
    private int boardVersion;
    private volatile @Nullable UnitSymbolPainter symbolPainter;
    private volatile Color pickColour = Color.YELLOW;
    private volatile Color autoHitColour = Color.RED;

    private static final GUIPreferences GUIP = GUIPreferences.getInstance();
    private static final int[] UNIT_SCALE = { 7, 8, 9, 11, 12, 14, 16 };
    private final int heightDisplayMode = GUIP.getMinimapHeightDisplayMode();

    private static final int SHOW_NO_HEIGHT = 0;
    private static final int SHOW_GROUND_HEIGHT = 1;
    private static final int SHOW_BUILDING_HEIGHT = 2;
    private static final int SHOW_TOTAL_HEIGHT = 3;

    private int currentRound = -1;

    private final Map<Coords, Integer> multiUnits = new HashMap<>();
    private final List<Consumer<Coords>> hexClickListeners = new ArrayList<>();
    private List<Coords> pickedHexes = List.of();
    private boolean pickedHexesNumbered = false;
    private static final String[] STRAT_WEIGHTS = { "L", "L", "M", "H", "A", "A" };
    private static final int[] HEX_SIDE = { 2, 3, 5, 6, 8, 10, 12 };
    private static final int[] HEX_SIDE_BY_COS30 = { 2, 3, 4, 5, 7, 9, 10 };
    private static final int[] HEX_SIDE_BY_SIN30 = { 1, 2, 2, 3, 4, 5, 6 };
    private static final int[] FONT_SIZE = { 6, 6, 8, 10, 12, 14, 16 };

    private final int zoom = 6;
    private final int topMargin = 3;
    private final int leftMargin = 3;


    public BoardViewLessMinimapPanel(Client client) {
        super(new BorderLayout(), true);
        this.client = client;
        this.game = client.getGame();
        this.overlays = new ArrayList<>();
        this.removedUnits = new ArrayList<>();
        this.lines = new java.util.concurrent.CopyOnWriteArrayList<>();
        this.attackActions = new ArrayList<>();

        this.game.addGameListener(new GameListenerAdapter() {
            @Override
            public void gameBoardChanged(GameBoardChangeEvent e) {
                forceBoardRedraw();
            }

            @Override
            public void gamePhaseChange(GamePhaseChangeEvent e) {
                update();
            }

            @Override
            public void gameEntityRemove(GameEntityRemoveEvent e) {
                var coords = e.getEntity().getPosition();
                if (coords == null) {
                    return;
                }
                removedUnits.add(
                      new Blip(coords.getX(),
                            coords.getY(),
                            e.getEntity().getDisplayName() + " ID:" + e.getEntity().getId(),
                            IFF.getIFFStatus(e.getEntity(), client.getLocalPlayer()),
                            colourOf(e.getEntity()),
                            game.getCurrentRound()));
                update();
            }

            @Override
            public void gameTurnChange(GameTurnChangeEvent e) {
                currentRound = game.getCurrentRound();
                update();
            }

            @Override
            public void gameEntityChange(GameEntityChangeEvent e) {
                var movePath = e.getMovePath();
                if (movePath != null && !movePath.isEmpty()) {
                    MoveFilter filter = moveFilter;
                    if (filter == null) {
                        addMovePath(new ArrayList<>(movePath), e.getOldEntity());
                    } else {
                        // only the part of the move the filter lets the player see leaves a trail
                        addTrail(filter.shownSteps(e.getEntity(), e.getOldEntity(), new ArrayList<>(movePath)),
                              colourOf(e.getEntity()));
                    }
                }
            }

            @Override
            public void gameNewAction(GameNewActionEvent e) {
                EntityAction entityAction = e.getAction();
                if (entityAction instanceof AttackAction attackAction) {
                    Entity source = ((Game) game).getEntity(attackAction.getEntityId());
                    Targetable target = ((Game) game).getTarget(attackAction.getTargetType(),
                          attackAction.getTargetId());
                    // sanity check...
                    if ((source == null) || (target == null)) {
                        return;
                    }

                    if (attackAction.getTargetType() == Targetable.TYPE_I_NARC_POD) {
                        // iNarc pods don't have a position
                        return;
                    }
                    attackActions.add(new Line(source.getPosition().getX(), source.getPosition().getY(),
                          target.getPosition().getX(), target.getPosition().getY(),
                          colourOf(source),
                          game.getCurrentRound()));
                }

            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                // while an order asks for hexes, a left click picks one; otherwise the Commander input has the mouse
                if ((event.getButton() == MouseEvent.BUTTON1) && !hexClickListeners.isEmpty()) {
                    Coords coords = coordsAt(event.getX(), event.getY());
                    if (coords != null) {
                        notifyHexClicked(coords);
                    }
                }
            }
        });
        // tooltips come from getToolTipText(MouseEvent), which needs the component registered
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /**
     * Something drawn on top of the map, such as the Commander's selection and orders.
     */
    public interface MapLayer {
        /**
         * Draws in map pixels, under the viewport's pan and zoom.
         *
         * @param graphics the graphics, already transformed to map pixels
         * @param map      the map, for hex and unit positions
         */
        void paintWorld(Graphics2D graphics, BoardViewLessMinimapPanel map);

        /**
         * Draws in panel pixels, after the map, such as a selection box being dragged.
         *
         * @param graphics the panel's graphics
         * @param map      the map
         */
        default void paintScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {}

        /**
         * Draws in map pixels over the terrain and under the units, such as a tint or a grid.
         *
         * @param graphics the graphics, already transformed to map pixels
         * @param map      the map
         */
        default void paintUnderUnits(Graphics2D graphics, BoardViewLessMinimapPanel map) {}

        /**
         * Draws in panel pixels over the terrain and under the units, after every layer's
         * {@link #paintUnderUnits}, such as level numbers that keep their size at any zoom.
         *
         * @param graphics the panel's graphics
         * @param map      the map
         */
        default void paintUnderUnitsScreen(Graphics2D graphics, BoardViewLessMinimapPanel map) {}

        /**
         * Draws in map pixels over the terrain and under everything else the map draws - trails, attack lines, units -
         * every paint, not kept with the terrain: such as range and threat areas that change with the selection.
         *
         * @param graphics the graphics, already transformed to map pixels
         * @param map      the map
         */
        default void paintBelowUnits(Graphics2D graphics, BoardViewLessMinimapPanel map) {}

        /**
         * What this layer draws under the units depends on, besides the board, the pan and the zoom: the terrain
         * with everything under the units is kept as one picture and painted again only when this changes.
         *
         * @return a value equal to the last one while the layer would draw the same under the units
         */
        default Object underUnitsKey() {
            return "";
        }
    }

    /**
     * Draws a unit's symbol in place of the map's own counters.
     */
    public interface UnitSymbolPainter {
        /**
         * @param graphics   the graphics, in map pixels
         * @param unit       the unit, seen by the local player (by eye or on sensors)
         * @param center     its hex's center, or where it is on its way while it walks, in map pixels
         * @param facing     the way it faces, 0 to 5, or -1
         * @param stackIndex 0 for the first unit drawn in its hex, 1 for the next and so on
         * @param map        the map
         *
         * @return where its symbol was drawn, in map pixels, moved aside when it shares its hex, for picking it
         */
        Point2D.Double paint(Graphics2D graphics, Entity unit, Point2D.Double center, int facing, int stackIndex,
              BoardViewLessMinimapPanel map);
    }

    /**
     * How a unit is drawn: hidden, as a dot, or in full, and how opaque.
     *
     * @param hidden  {@code true} to leave it off the map (it can then not be clicked)
     * @param dot     {@code true} to draw only a dot of its colour
     * @param opacity 0 to 1
     */
    public record UnitLook(boolean hidden, boolean dot, float opacity) {
        /** Drawn in full. */
        public static final UnitLook FULL = new UnitLook(false, false, 1f);
    }

    private volatile @Nullable Function<Entity, UnitLook> unitLook;
    private volatile java.util.function.BooleanSupplier trailsShown = () -> true;

    /**
     * @param unitLook from now on, how each unit is drawn; {@code null} for all in full
     */
    public void setUnitLook(@Nullable Function<Entity, UnitLook> unitLook) {
        this.unitLook = unitLook;
        repaint();
    }

    /**
     * @param trailsShown from now on, whether the units' recent moves are drawn
     */
    public void setTrailsShown(java.util.function.BooleanSupplier trailsShown) {
        this.trailsShown = trailsShown;
    }

    /**
     * @param symbolPainter from now on, draws every unit's symbol; {@code null} for the map's own counters
     */
    public void setSymbolPainter(@Nullable UnitSymbolPainter symbolPainter) {
        this.symbolPainter = symbolPainter;
        repaint();
    }

    /**
     * @param unitColour from now on, the colour of a unit's symbol, trail and attack lines; {@code null} for the
     *                   players' colours as the preferences choose them
     */
    public void setUnitColour(@Nullable Function<Entity, Color> unitColour) {
        this.unitColour = unitColour;
        repaint();
    }

    /**
     * @param pick    from now on, the ring round each hex picked for a bot order
     * @param autoHit from now on, the crosshair on each artillery auto-hit hex
     */
    public void setMarkColours(Color pick, Color autoHit) {
        pickColour = pick;
        autoHitColour = autoHit;
        repaint();
    }

    /**
     * @param heightsShown from now on, whether the map writes each hex's height as the preferences choose; a layer
     *                     that writes the levels itself turns this off
     */
    public void setHeightsShown(java.util.function.BooleanSupplier heightsShown) {
        this.heightsShown = heightsShown;
    }

    /** The colour of a unit's symbol, trail and attack lines. */
    public Color colourOf(Entity entity) {
        Function<Entity, Color> chosen = unitColour;
        if (chosen != null) {
            return chosen.apply(entity);
        }
        Color iconColor = entity.getOwner().getColour().getColour(false);
        if (GUIP.getTeamColoring() && (client.getLocalPlayer() != null)) {
            boolean isLocalTeam = entity.getOwner().getTeam() == client.getLocalPlayer().getTeam();
            boolean isLocalPlayer = entity.getOwner().equals(client.getLocalPlayer());
            if (isLocalPlayer) {
                iconColor = GUIP.getMyUnitColor();
            } else if (isLocalTeam) {
                iconColor = GUIP.getAllyUnitColor();
            } else {
                iconColor = GUIP.getEnemyUnitColor();
            }
        }
        return iconColor;
    }

    /**
     * @param background from now on, the colour round the board; {@code null} for the look-and-feel's
     */
    public void setMapBackground(@Nullable java.util.function.Supplier<Color> background) {
        this.background = background;
    }

    /**
     * @return the distance between the centres of two neighbouring hexes, in map pixels: one hex, 30 metres
     */
    public double hexStep() {
        return 2.0 * HEX_SIDE_BY_COS30[zoom];
    }

    /**
     * @return a hex's width corner to corner, in map pixels: 36 metres
     */
    public double hexWidth() {
        return 2.0 * HEX_SIDE[zoom];
    }

    /**
     * @param layer drawn on top of the map from now on
     */
    public void addMapLayer(MapLayer layer) {
        mapLayers.add(layer);
    }

    /**
     * @return the map's pan and zoom
     */
    public MapViewport getViewport() {
        return viewport;
    }

    /**
     * @return {@code true} while an order is asking for hexes and a left click picks one
     */
    public boolean isPickingHexes() {
        return !hexClickListeners.isEmpty();
    }

    /**
     * @param hex a board hex
     *
     * @return its center in map pixels
     */
    public Point2D.Double hexCenter(Coords hex) {
        int[] center = projectToView(hex.getX(), hex.getY());
        return new Point2D.Double(center[0], center[1]);
    }

    /**
     * @return the map-pixel radius of a hex, for sizing marks
     */
    public double hexRadius() {
        return HEX_SIDE[zoom];
    }

    /**
     * Adds one side of a hex, in map pixels, to a path, for drawing the edge of an area of hexes.
     *
     * @param path      the path to add to
     * @param hex       a board hex
     * @param direction the side, 0 (north) to 5 (north-west) clockwise
     */
    public void appendHexSide(Path2D path, Coords hex, int direction) {
        Point2D.Double center = hexCenter(hex);
        double side = HEX_SIDE[zoom];
        double halfSide = HEX_SIDE_BY_SIN30[zoom];
        double halfHeight = HEX_SIDE_BY_COS30[zoom];
        // the corners clockwise from the west one; side d runs from corner d + 1 to corner d + 2
        double[] cornerX = { -side, -halfSide, halfSide, side, halfSide, -halfSide };
        double[] cornerY = { 0, -halfHeight, -halfHeight, 0, halfHeight, halfHeight };
        int from = (direction + 1) % 6;
        int to = (direction + 2) % 6;
        path.moveTo(center.x + cornerX[from], center.y + cornerY[from]);
        path.lineTo(center.x + cornerX[to], center.y + cornerY[to]);
    }

    /**
     * Adds a hex's outline, in map pixels, to a path, so many hexes can be filled in one pass.
     *
     * @param path the path to add to
     * @param hex  a board hex
     */
    public void appendHexOutline(Path2D path, Coords hex) {
        Point2D.Double center = hexCenter(hex);
        double side = HEX_SIDE[zoom];
        double halfSide = HEX_SIDE_BY_SIN30[zoom];
        double halfHeight = HEX_SIDE_BY_COS30[zoom];
        path.moveTo(center.x - side, center.y);
        path.lineTo(center.x - halfSide, center.y - halfHeight);
        path.lineTo(center.x + halfSide, center.y - halfHeight);
        path.lineTo(center.x + side, center.y);
        path.lineTo(center.x + halfSide, center.y + halfHeight);
        path.lineTo(center.x - halfSide, center.y + halfHeight);
        path.closePath();
    }

    /**
     * @param unitId a unit
     *
     * @return where its symbol was last drawn, in map pixels, or {@code null} when it was not drawn: off the board,
     *       or not seen by the local player
     */
    public @Nullable Point2D.Double paintedUnitCenter(int unitId) {
        return paintedUnitCenters.get(unitId);
    }

    /**
     * @return the IDs of the units drawn in the last paint, all of them seen by the local player
     */
    public Map<Integer, Point2D.Double> paintedUnitCenters() {
        return Collections.unmodifiableMap(paintedUnitCenters);
    }

    /**
     * Finds the unit under a panel point, among the units drawn: a unit the local player cannot see is never found.
     *
     * @param pixelX a point of the panel
     * @param pixelY a point of the panel
     *
     * @return the ID of the drawn unit nearest the point within its symbol, or {@code null}
     */
    public @Nullable Integer unitIdAt(int pixelX, int pixelY) {
        Point2D.Double world = viewport.toWorld(pixelX, pixelY);
        double hitRadius = UNIT_HIT_RADIUS;
        Integer nearest = null;
        double nearestDistance = hitRadius * hitRadius;
        for (Map.Entry<Integer, Point2D.Double> painted : paintedUnitCenters.entrySet()) {
            double distance = painted.getValue().distanceSq(world);
            if (distance <= nearestDistance) {
                nearestDistance = distance;
                nearest = painted.getKey();
            }
        }
        return nearest;
    }

    public void update() {
        updateUI();
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    static public void drawArrowHead(Graphics g, int x0, int y0, int x1,
          int y1, int headLength, int headAngle) {
        double offs = headAngle * Math.PI / 180.0;
        double angle = Math.atan2(y0 - y1, x0 - x1);
        int[] xs = { x1 + (int) (headLength * Math.cos(angle + offs)), x1,
                     x1 + (int) (headLength * Math.cos(angle - offs)) };
        int[] ys = { y1 + (int) (headLength * Math.sin(angle + offs)), y1,
                     y1 + (int) (headLength * Math.sin(angle - offs)) };
        g.drawPolyline(xs, ys, 3);
    }

    private BufferedImage boardImage = null;
    private boolean boardNeedsRedraw = true;
    int size = -1;

    @Override
    protected void paintComponent(Graphics screenGraphics) {
        super.paintComponent(screenGraphics);
        var height = getHeight();
        var width = getWidth();
        java.util.function.Supplier<Color> chosen = background;
        Color ground = (chosen == null) ? UIManager.getColor("Table.background") : chosen.get();
        // the background, terrain and all under the units, painted again only when one of them, the pan or the zoom
        // changes
        if (prepareBoardImage()) {
            List<Object> baseKey = new ArrayList<>();
            baseKey.add(boardImage);
            baseKey.add(boardVersion);
            baseKey.add(ground);
            baseKey.add(heightsShown.getAsBoolean());
            for (MapLayer layer : mapLayers) {
                baseKey.add(layer.underUnitsKey());
            }
            baseCache.draw((Graphics2D) screenGraphics, viewport.toScreenTransform(), width, height, baseKey,
                  base -> paintBase(base, ground, width, height));
        } else {
            screenGraphics.setColor(ground);
            screenGraphics.fillRect(0, 0, width, height);
        }
        Graphics2D g = (Graphics2D) screenGraphics.create();
        g.transform(viewport.toScreenTransform());
        try {
            // what lies on the terrain under everything else: range and threat areas
            for (MapLayer layer : mapLayers) {
                Graphics2D layerGraphics = (Graphics2D) g.create();
                layer.paintBelowUnits(layerGraphics, this);
                layerGraphics.dispose();
            }
            paintMap(g);
            for (MapLayer layer : mapLayers) {
                Graphics2D layerGraphics = (Graphics2D) g.create();
                layer.paintWorld(layerGraphics, this);
                layerGraphics.dispose();
            }
        } finally {
            g.dispose();
        }
        for (MapLayer layer : mapLayers) {
            Graphics2D layerGraphics = (Graphics2D) screenGraphics.create();
            layer.paintScreen(layerGraphics, this);
            layerGraphics.dispose();
        }
        paintOverlays(screenGraphics);
    }

    /**
     * Makes the terrain image if it is missing or the board changed.
     *
     * @return {@code false} while there is no board to draw
     */
    private boolean prepareBoardImage() {
        var board = client.getGame().getBoard();
        if ((board == null) || (board.getHeight() == 0) || (board.getWidth() == 0)) {
            return false;
        }
        if (boardImage == null || boardNeedsRedraw || size == -1) {
            boardNeedsRedraw = false;
            boardVersion++;
            boardImage = MinimapPanel.getMinimapImageMaxZoom(board);
            if (boardImage == null) {
                // no picture of the terrain could be made: nothing to draw it with yet
                boardNeedsRedraw = true;
                return false;
            }
            size = Math.min(boardImage.getHeight() / board.getHeight(), boardImage.getWidth() / board.getWidth());
        }
        return true;
    }

    /**
     * The picture under the units: the background, the terrain, the heights and what the layers draw under the
     * units.
     *
     * @param base the picture's graphics, in panel pixels
     */
    private void paintBase(Graphics2D base, Color ground, int width, int height) {
        base.setColor(ground);
        // the kept picture reaches past the panel by a margin: its clip
        java.awt.Rectangle area = base.getClipBounds();
        if (area == null) {
            base.fillRect(0, 0, width, height);
        } else {
            base.fillRect(area.x, area.y, area.width, area.height);
        }
        Graphics2D world = (Graphics2D) base.create();
        world.transform(viewport.toScreenTransform());
        try {
            paintTerrain(world);
        } finally {
            world.dispose();
        }
        for (MapLayer layer : mapLayers) {
            Graphics2D layerGraphics = (Graphics2D) base.create();
            layer.paintUnderUnitsScreen(layerGraphics, this);
            layerGraphics.dispose();
        }
    }

    /** The terrain, the heights and what the layers draw under the units, in map pixels. */
    private void paintTerrain(Graphics2D g) {
        var board = client.getGame().getBoard();
        // 2) Draw the pre-rendered board image; zoomed, each of its pixels stays a sharp block (nearest neighbour)
        // rather than smeared over its neighbours
        Object interpolation = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(boardImage, xOffset, yOffset, null);
        if (interpolation != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interpolation);
        }

        if (heightsShown.getAsBoolean()) {
            for (int j = 0; j < board.getWidth(); j++) {
                for (int k = 0; k < board.getHeight(); k++) {
                    Hex h = board.getHex(j, k);
                    paintHeight(g, h, j, k);
                }
            }
        }

        // 2b) what the layers draw over the terrain and under the units
        for (MapLayer layer : mapLayers) {
            Graphics2D layerGraphics = (Graphics2D) g.create();
            layer.paintUnderUnits(layerGraphics, this);
            layerGraphics.dispose();
        }
    }

    /** What is drawn over the kept terrain picture every paint: trails, attacks, the lost units and the units. */
    private void paintMap(Graphics2D g) {
        var board = client.getGame().getBoard();
        if ((boardImage == null) || (board == null) || (board.getWidth() == 0)) {
            return;
        }

        // 3) Movement lines
        Graphics2D g2d = (Graphics2D) g.create();
        Stroke dashed = new BasicStroke(3, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL,
              0, new float[] { 6 }, 3);
        g2d.setStroke(dashed);
        // the trails gathered into one shape for each colour and age, each step once, and drawn in one pass each:
        // a dashed line drawn step by step, for every unit over four rounds, was a large part of a busy paint
        Map<Color, Path2D.Double> trails = new LinkedHashMap<>();
        java.util.Set<Line> drawn = new java.util.HashSet<>();
        for (var line : List.copyOf(lines)) {
            if (!drawn.add(new Line(line.x1, line.y1, line.x2, line.y2, line.color, line.round))) {
                continue;
            }
            var delta = Math.max(1, (game.getCurrentRound() + 1 - line.round) * 2);
            var p1 = this.projectToView(line.x1, line.y1);
            var p2 = this.projectToView(line.x2, line.y2);
            Path2D.Double trail = trails.computeIfAbsent(fadeColor(line.color.darker(), delta),
                  color -> new Path2D.Double());
            trail.moveTo(p1[0] + xOffset, p1[1] + yOffset);
            trail.lineTo(p2[0] + xOffset, p2[1] + yOffset);
        }
        if (trailsShown.getAsBoolean()) {
            for (Map.Entry<Color, Path2D.Double> trail : trails.entrySet()) {
                g2d.setColor(trail.getKey());
                g2d.draw(trail.getValue());
            }
        }
        lines.removeIf(line -> line.round < currentRound - 4);
        g2d.dispose();


        for (var attackAction : attackActions) {
            paintAttack(g, attackAction);
        }

        attackActions.removeIf(timedAction -> timedAction.round < currentRound - 2);

        // 5) Draw destroyed units
        for (var blip : removedUnits) {
            var delta = Math.max(1, (game.getCurrentRound() + 1 - blip.round) * 2);
            var p1 = this.projectToView(blip.x, blip.y);
            g.setColor(fadeColor((unitColour == null) ? blip.iff().getDarkColor() : blip.color(), delta));
            g.drawRect(p1[0] - 4 + xOffset, p1[1] - 4 + yOffset, 9, 9);
            if (symbolPainter == null) {
                // the window's own symbols tell lost units in their own way, without names written over the map
                g.drawString(blip.code, p1[0] - 10 + xOffset, p1[1] - 15 + yOffset);
            }
        }

        // 7) Draw unit symbols
        multiUnits.clear();
        paintedUnitCenters.clear();
        Function<Entity, UnitLook> looks = unitLook;
        for (var inGameObject : game.getInGameObjects()) {
            if (inGameObject instanceof Entity entity) {
                UnitLook look = (looks == null) ? UnitLook.FULL : looks.apply(entity);
                if ((entity.getPosition() != null) && !look.hidden()) {
                    java.awt.Composite composite = g.getComposite();
                    if (look.opacity() < 1f) {
                        g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER,
                              look.opacity()));
                    }
                    if (look.dot()) {
                        paintDot(g, entity);
                    } else {
                        paintUnit(g, entity);
                    }
                    g.setComposite(composite);
                }
                if (entity.getPosition() != null) {
                    paintSensor(g, entity);
                }
            }
        }

        // 8) Draw artillery auto hit hexes
        Player localPlayer = client.getLocalPlayer();
        if (localPlayer != null) {
            for (BoardLocation autoHitHex : localPlayer.getArtyAutoHitHexes()) {
                drawAutoHit(g, autoHitHex.coords());
            }
        }

        // 9) Hexes picked for a bot order
        drawPickedHexes(g);
    }

    private void paintHeight(Graphics g, Hex h, int x, int y) {
        if (heightDisplayMode == SHOW_NO_HEIGHT) {
            return;
        }

        int height = 0;
        if ((heightDisplayMode == SHOW_BUILDING_HEIGHT) && h.containsTerrain(BUILDING)) {
            height = h.ceiling();
        } else if (heightDisplayMode == SHOW_GROUND_HEIGHT) {
            height = h.floor();
        } else if (heightDisplayMode == SHOW_TOTAL_HEIGHT) {
            height = (h.containsAnyTerrainOf(BUILDING, FUEL_TANK)) ? h.ceiling() : h.floor();
        }
        if (height != 0) {
            String sHeight = ((height > -1) && (height < 10)) ? " " + height : height + "";
            int baseX = (x * (HEX_SIDE[zoom] + HEX_SIDE_BY_SIN30[zoom])) + leftMargin;
            int baseY = (((2 * y) + 1 + (x % 2)) * HEX_SIDE_BY_COS30[zoom]) + topMargin;
            g.setColor(Color.white);
            g.drawString(sHeight, baseX + 5 + xOffset, baseY + 5 + yOffset);
        }
    }

    private void paintAttack(Graphics g, Line attackAction) {
        int[] xPoints = new int[4];
        int[] yPoints = new int[4];

        xPoints[0] = ((attackAction.x1 * (HEX_SIDE[zoom] + HEX_SIDE_BY_SIN30[zoom]))
              + leftMargin + ((int) (1.5 * HEX_SIDE[zoom]))) - 2 + xOffset;
        yPoints[0] = (((2 * attackAction.y1) + 1 + (attackAction.x1 % 2))
              * HEX_SIDE_BY_COS30[zoom]) + topMargin + yOffset;
        xPoints[1] = ((attackAction.x2 * (HEX_SIDE[zoom] + HEX_SIDE_BY_SIN30[zoom]))
              + leftMargin + ((int) (1.5 * HEX_SIDE[zoom]))) - 2 + xOffset;
        yPoints[1] = (((2 * attackAction.y2) + 1 + (attackAction.x2 % 2))
              * HEX_SIDE_BY_COS30[zoom]) + topMargin + yOffset;
        xPoints[2] = xPoints[1] + 2;
        xPoints[3] = xPoints[0] + 2;
        if (((attackAction.x1 > attackAction.x2) && (attackAction.y1 < attackAction.y2))
              || ((attackAction.x1 < attackAction.x2) && (attackAction.y1 > attackAction.y2))) {
            yPoints[3] = yPoints[0] + 2;
            yPoints[2] = yPoints[1] + 2;
        } else {
            yPoints[3] = yPoints[0] - 2;
            yPoints[2] = yPoints[1] - 2;
        }
        var delta = Math.max(1, (game.getCurrentRound() + 1 - attackAction.round) * 2);
        g.setColor(fadeColor(attackAction.color, delta));
        g.fillPolygon(xPoints, yPoints, 4);
        g.setColor(fadeColor(Color.black, delta));
        g.drawPolygon(xPoints, yPoints, 4);
    }

    private static Color fadeColor(Color color, double alphaDivisor) {
        return new Color(color.getRed(),
              color.getGreen(),
              color.getBlue(),
              (int) (color.getAlpha() / alphaDivisor));
    }

    /** Rings each hex picked for a bot order, numbered in pick order when it is a route. */
    private void drawPickedHexes(Graphics g) {
        if (pickedHexes.isEmpty()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setStroke(new BasicStroke(3));
        g2.setFont(new Font(MMConstants.FONT_SANS_SERIF, Font.BOLD, FONT_SIZE[zoom]));
        FontMetrics metrics = g2.getFontMetrics();
        int number = 1;
        for (Coords hex : pickedHexes) {
            int[] center = projectToView(hex.getX(), hex.getY());
            int centerX = center[0] + xOffset;
            int centerY = center[1] + yOffset;
            g2.setColor(pickColour);
            g2.drawOval(centerX - unitSize, centerY - unitSize, 2 * unitSize, 2 * unitSize);
            if (pickedHexesNumbered) {
                String label = String.valueOf(number);
                int labelX = centerX - (metrics.stringWidth(label) / 2);
                int labelY = centerY - unitSize - 2;
                g2.setColor(Color.BLACK);
                g2.drawString(label, labelX + 1, labelY + 1);
                g2.setColor(pickColour);
                g2.drawString(label, labelX, labelY);
            }
            number++;
        }
        g2.dispose();
    }

    @Override
    public void addHexClickListener(Consumer<Coords> listener) {
        hexClickListeners.add(listener);
    }

    @Override
    public void removeHexClickListener(Consumer<Coords> listener) {
        hexClickListeners.remove(listener);
    }

    @Override
    public void showPickedHexes(List<Coords> hexes, boolean numbered) {
        pickedHexes = List.copyOf(hexes);
        pickedHexesNumbered = numbered;
        repaint();
    }

    @Override
    public Board getPickingBoard() {
        return game.getBoard();
    }

    @Override
    public Component getPickingComponent() {
        return this;
    }

    /**
     * Tells the hex click listeners which hex was clicked. A listener may remove itself, so they are told from a
     * copy.
     *
     * @param coords the clicked hex
     */
    void notifyHexClicked(Coords coords) {
        for (Consumer<Coords> listener : List.copyOf(hexClickListeners)) {
            listener.accept(coords);
        }
    }

    /** Draws a red crosshair for artillery auto hit hexes (predesignated only). */
    private void drawAutoHit(Graphics g, Coords hex) {
        int baseX = (hex.getX() * (HEX_SIDE[zoom] + HEX_SIDE_BY_SIN30[zoom])) + leftMargin + HEX_SIDE[zoom] + xOffset;
        int baseY = (((2 * hex.getY()) + 1 + (hex.getX() % 2)) * HEX_SIDE_BY_COS30[zoom]) + topMargin + yOffset;

        g.setColor(autoHitColour);
        g.drawOval(baseX - (unitSize - 1), baseY - (unitSize - 1), (2 * unitSize) - 2, (2 * unitSize) - 2);
        g.drawLine(baseX - unitSize - 1, baseY, (baseX - unitSize) + 3, baseY);
        g.drawLine(baseX + unitSize + 1, baseY, (baseX + unitSize) - 3, baseY);
        g.drawLine(baseX, baseY - unitSize - 1, baseX, (baseY - unitSize) + 3);
        g.drawLine(baseX, baseY + unitSize + 1, baseX, (baseY + unitSize) - 3);
    }

    /** Draws a unit as a dot of its colour, for a kind of unit the player has shrunk to dots. */
    private void paintDot(Graphics2D g, Entity entity) {
        if (!(game instanceof Game twGame) || !EntityVisibilityUtils.detectedOrHasVisual(client.getLocalPlayer(),
              twGame, entity) || EntityVisibilityUtils.onlyDetectedBySensors(client.getLocalPlayer(), entity)) {
            return;
        }
        Point2D.Double center = hexCenter(entity.getPosition());
        double size = HEX_SIDE[zoom] * 0.45;
        g.setColor(Color.BLACK);
        g.fill(new java.awt.geom.Ellipse2D.Double(center.x - size - 1, center.y - size - 1, (2 * size) + 2,
              (2 * size) + 2));
        g.setColor(colourOf(entity));
        g.fill(new java.awt.geom.Ellipse2D.Double(center.x - size, center.y - size, 2 * size, 2 * size));
        paintedUnitCenters.put(entity.getId(), center);
    }

    /** Draws the symbol for a single entity. Checks visibility in double-blind. */
    private void paintUnit(Graphics g, Entity entity) {
        int x = entity.getPosition().getX();
        int y = entity.getPosition().getY();
        int facing = entity.getFacing();
        double baseX = x * (HEX_SIDE[zoom] + HEX_SIDE_BY_SIN30[zoom]) + leftMargin + HEX_SIDE[zoom] + xOffset;
        double baseY = (2 * y + 1 + (x % 2)) * HEX_SIDE_BY_COS30[zoom] + topMargin + yOffset;
        // a unit walking its move is drawn on its way, between the hex it leaves and the one it enters
        IntFunction<Optional<MoveAnimator.Pose>> poses = unitPoses;
        Optional<MoveAnimator.Pose> pose = (poses == null) ? Optional.empty() : poses.apply(entity.getId());
        if (pose.isPresent()) {
            int[] from = projectToView(pose.get().from().getX(), pose.get().from().getY());
            int[] to = projectToView(pose.get().to().getX(), pose.get().to().getY());
            double progress = pose.get().progress();
            baseX = from[0] + ((to[0] - from[0]) * progress) + xOffset;
            baseY = from[1] + ((to[1] - from[1]) * progress) + yOffset;
            facing = pose.get().facing();
        }

        UnitSymbolPainter painter = symbolPainter;
        if (painter != null) {
            // the window draws its own symbols: for every unit the player sees, by eye or only on sensors
            boolean sensorOnly = EntityVisibilityUtils.onlyDetectedBySensors(client.getLocalPlayer(), entity);
            if (!sensorOnly && (game instanceof Game twGame)
                  && !EntityVisibilityUtils.detectedOrHasVisual(client.getLocalPlayer(), twGame, entity)) {
                return;
            }
            Coords hex = entity.getPosition();
            int stack = pose.isPresent() ? 0 : multiUnits.getOrDefault(hex, 0);
            if (pose.isEmpty()) {
                multiUnits.put(hex, stack + 1);
            }
            Point2D.Double center = new Point2D.Double(baseX, baseY);
            Graphics2D symbolGraphics = (Graphics2D) g.create();
            try {
                Point2D.Double drawn = painter.paint(symbolGraphics, entity, center, facing, stack, this);
                if (!sensorOnly) {
                    paintedUnitCenters.put(entity.getId(), drawn);
                }
            } finally {
                symbolGraphics.dispose();
            }
            return;
        }
        if (EntityVisibilityUtils.onlyDetectedBySensors(client.getLocalPlayer(), entity)) {
            // This unit is visible only as a sensor Return
            String sensorReturn = "?";
            Font font = new Font(MMConstants.FONT_SANS_SERIF, Font.BOLD, FONT_SIZE[zoom]);
            int width = getFontMetrics(font).stringWidth(sensorReturn) / 2;
            int height = getFontMetrics(font).getHeight() / 2 - 2;
            g.setFont(font);
            g.setColor(colourOf(entity));
            g.drawString(sensorReturn, (int) Math.round(baseX - width), (int) Math.round(baseY + height));
            return;
        } else if (game instanceof Game twGame && !EntityVisibilityUtils.detectedOrHasVisual(client.getLocalPlayer(),
              twGame,
              entity)) {
            // This unit is not visible, don't draw it
            return;
        }

        Graphics2D g2 = (Graphics2D) g;
        Stroke saveStroke = g2.getStroke();
        AffineTransform saveTransform = g2.getTransform();
        // Choose player or team color depending on preferences
        Color iconColor = colourOf(entity);


        // Transform for placement and scaling
        var placement = AffineTransform.getTranslateInstance(baseX, baseY);
        placement.scale(UNIT_SCALE[zoom] / 100.0d, UNIT_SCALE[zoom] / 100.0d);
        g2.transform(placement);

        // Add a position shift if multiple units are present in this hex; a unit on its way stands in none
        Coords p = entity.getPosition();
        int eStack = pose.isPresent() ? 1 : (multiUnits.getOrDefault(p, 0) + 1);
        if (pose.isEmpty()) {
            multiUnits.put(p, eStack);
        }
        g2.translate(20 * (eStack - 1), -20 * (eStack - 1));
        double stackShift = 20 * (eStack - 1) * (UNIT_SCALE[zoom] / 100.0d);
        paintedUnitCenters.put(entity.getId(), new Point2D.Double(baseX + stackShift, baseY - stackShift));

        Path2D form = MinimapUnitSymbols.getForm(entity);

        Color borderColor = entity.moved != EntityMovementType.MOVE_NONE ? Color.BLACK : Color.WHITE;
        Color fontColor = Color.BLACK;

        float outerBorderWidth = 30f;
        float innerBorderWidth = 10f;
        float formStrokeWidth = 20f;

        // White border to set off the icon from the background
        g2.setStroke(new BasicStroke(outerBorderWidth, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_BEVEL));
        g2.setColor(Color.BLACK);
        g2.draw(STRAT_BASE_RECT);

        // Black background to fill forms like the DropShip
        g2.setColor(fontColor);
        g2.fill(STRAT_BASE_RECT);

        // Set a thin brush for filled areas (leave a thick brush for line symbols
        if ((entity instanceof Mek) || (entity instanceof ProtoMek)
              || (entity instanceof VTOL) || (entity.isAero())) {
            g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        } else {
            g2.setStroke(new BasicStroke(formStrokeWidth, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL));
        }

        // Fill the form in player color / team color
        g.setColor(iconColor);
        g2.fill(form);

        // Add the weight class or other lettering for certain units
        g.setColor(fontColor);
        if ((entity instanceof ProtoMek) || (entity instanceof Mek) || (entity instanceof Aero)) {
            String s = "";
            if (entity instanceof ProtoMek) {
                s = "P";
            } else if ((entity instanceof Mek) && ((Mek) entity).isIndustrial()) {
                s = "I";
            } else if (entity.getWeightClass() < 6) {
                s = STRAT_WEIGHTS[entity.getWeightClass()];
            }
            if (!s.isBlank()) {
                var fontContext = new FontRenderContext(null, true, true);
                var font = new Font(MMConstants.FONT_SANS_SERIF, Font.BOLD, 100);
                FontMetrics currentMetrics = getFontMetrics(font);
                int stringWidth = currentMetrics.stringWidth(s);
                GlyphVector gv = font.createGlyphVector(fontContext, s);
                g2.fill(gv.getOutline((int) STRAT_CX - (float) stringWidth / 2,
                      (float) STRAT_SYMBOL_SIZE.getHeight() / 3.0f));
            }
        } else if (entity instanceof MekWarrior) {
            g2.setColor(fontColor);
            g2.fillOval(-25, -25, 50, 50);
        }
        // Draw the unit icon in black
        g2.draw(form);
        g2.setStroke(new BasicStroke(innerBorderWidth, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL));

        // Rectangle border for all units
        g2.setColor(borderColor);
        g2.draw(STRAT_BASE_RECT);

        // This panel always draws the StratOps box, so the pip goes on the box corner
        if (MinimapDamagePip.shouldDraw(entity, client.getLocalPlayer(), GUIP.getShowDamageLevel(), false)) {
            MinimapDamagePip.draw(g2, entity, UNIT_SCALE[zoom] / 100.0d, true);
        }

        // Draw Facing Arrow
        if (facing > -1) {
            g2.setColor(Color.BLACK);
            g2.rotate(Math.toRadians(facing * 60));
            g2.draw(FACING_ARROW);
            g.setColor(iconColor);
            g2.fill(FACING_ARROW);
        }

        g2.setTransform(saveTransform);
        g2.setStroke(saveStroke);
    }


    /** Draws the symbol for a single entity. Checks visibility in double-blind. */
    private void paintSensor(Graphics g, Entity entity) {

        if (EntityVisibilityUtils.onlyDetectedBySensors(client.getLocalPlayer(), entity)) {
            // This unit is visible only as a sensor Return
            return;
        } else if (game instanceof Game twGame && !EntityVisibilityUtils.detectedOrHasVisual(client.getLocalPlayer(),
              twGame,
              entity)) {
            // This unit is not visible, don't draw it
            return;
        }

        Graphics2D g2 = (Graphics2D) g;
        Stroke saveStroke = g2.getStroke();
        Color iconColor = colourOf(entity);
        Color iconColorSemiTransparent = new Color(iconColor.getRed(), iconColor.getGreen(), iconColor.getBlue(), 200);
        // White border to set off the icon from the background
        g2.setStroke(new BasicStroke(2, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_BEVEL));
        g2.setColor(iconColorSemiTransparent);


        int maxSensorRange = 0;
        int minSensorRange = 0;

        if (game.getOptions().booleanOption(OptionsConstants.ADVANCED_TAC_OPS_SENSORS)) {
            int bracket = Compute.getSensorRangeBracket(entity, null, null);
            // noinspection ConstantConditions
            int range = Compute.getSensorRangeByBracket((Game) game, entity, null, null);

            maxSensorRange = bracket * range;
            minSensorRange = Math.max((bracket - 1) * range, 0);
            if (game.getOptions().booleanOption(OptionsConstants.ADVANCED_INCLUSIVE_SENSOR_RANGE)) {
                minSensorRange = 0;
            }
        }
        Coords origin = entity.getPosition();

        for (var sensorRange : List.of(minSensorRange, maxSensorRange)) {
            if (sensorRange <= 0) {
                continue;
            }

            int xo;
            int yo;
            var sensor = new Path2D.Double();

            var internalOrExternal = (sensorRange == minSensorRange) && (maxSensorRange != 0) ? -1 : 1;
            for (int i = 0; i < 6; i++) {
                var movingCoord = origin.translated(i, sensorRange + internalOrExternal);
                xo = coordsXToPixel(movingCoord.getX());
                yo = coordsYtoPixel(movingCoord.getY(), movingCoord.getX());
                if (i == 0) {
                    sensor.moveTo(xo + xOffset, yo + yOffset);
                } else {
                    sensor.lineTo(xo + xOffset, yo + yOffset);
                }
            }
            sensor.closePath();
            g2.draw(sensor);
        }
        g2.setStroke(saveStroke);
    }

    private int coordsYtoPixel(int y, int x) {
        return (2 * y + 1 + (x % 2)) * HEX_SIDE_BY_COS30[zoom] + topMargin;
    }

    private int coordsXToPixel(int x) {
        return x * (HEX_SIDE[zoom] + HEX_SIDE_BY_SIN30[zoom]) + leftMargin + HEX_SIDE[zoom];
    }

    public void forceBoardRedraw() {
        this.boardNeedsRedraw = true;
        repaint();
    }

    private int[] projectToView(int x, int y) {
        int baseX = x * (HEX_SIDE[zoom] + HEX_SIDE_BY_SIN30[zoom]) + leftMargin + HEX_SIDE[zoom];
        int baseY = (2 * y + 1 + (x % 2)) * HEX_SIDE_BY_COS30[zoom] + topMargin;
        return new int[] { baseX, baseY };
    }

    /**
     * Decides which part of each move the player sees: the trail it leaves, and (for a walk shown hex by hex) the way
     * it is drawn.
     */
    public interface MoveFilter {
        /**
         * @param unit   the unit as it is now
         * @param before the unit as it was before the move, or {@code null}
         * @param steps  the move's steps as the server sent them
         *
         * @return the hexes the player sees it pass, in order
         */
        List<UnitLocation> shownSteps(Entity unit, @Nullable Entity before, List<UnitLocation> steps);
    }

    /**
     * @param moveFilter from now on, decides which part of each move the player sees; {@code null} shows all of it
     */
    public void setMoveFilter(@Nullable MoveFilter moveFilter) {
        this.moveFilter = moveFilter;
    }

    /**
     * @param unitPoses from now on, where a unit walking its move is drawn, by unit ID; empty draws it where it
     *                  stands
     */
    public void setUnitPoses(@Nullable IntFunction<Optional<MoveAnimator.Pose>> unitPoses) {
        this.unitPoses = unitPoses;
    }

    /**
     * @param tipProvider from now on, picks the text shown with the mouse resting on the map; {@code null} from it shows
     *                    the hex's own text
     */
    public void setTipProvider(@Nullable Function<MouseEvent, String> tipProvider) {
        this.tipProvider = tipProvider;
    }

    /**
     * Shows the hex number under the mouse and the units the local player can see in that hex, with their IDs, so
     * orders that take a hex number or a unit ID can be given without counting hexes. With a tip provider set, its
     * text comes first.
     */
    @Override
    public @Nullable String getToolTipText(MouseEvent event) {
        Function<MouseEvent, String> provider = tipProvider;
        String provided = (provider == null) ? null : provider.apply(event);
        if (provided != null) {
            return provided;
        }
        Coords coords = coordsAt(event.getX(), event.getY());
        if (coords == null) {
            return null;
        }
        StringBuilder text = new StringBuilder("<html><b>")
              .append(Messages.getString("Minimap.tooltip.hex", coords.getBoardNum()))
              .append("</b>");
        for (var inGameObject : game.getInGameObjects()) {
            if (!(inGameObject instanceof Entity entity) || !coords.equals(entity.getPosition())) {
                continue;
            }
            if (EntityVisibilityUtils.onlyDetectedBySensors(client.getLocalPlayer(), entity)) {
                text.append("<br>").append(Messages.getString("Minimap.tooltip.sensorReturn"));
            } else if (!(game instanceof Game twGame)
                  || EntityVisibilityUtils.detectedOrHasVisual(client.getLocalPlayer(), twGame, entity)) {
                // the ID as text, so MessageFormat does not group it into "1,234"
                text.append("<br>").append(Messages.getString("Minimap.tooltip.unit",
                      String.valueOf(entity.getId()),
                      StringEscapeUtils.escapeHtml4(entity.getDisplayName())));
            }
        }
        return text.append("</html>").toString();
    }

    /**
     * Finds the board hex under a point of this panel.
     *
     * @param pixelX the x position in this panel
     * @param pixelY the y position in this panel
     *
     * @return the hex under the point, or {@code null} when the point is not over the board
     */
    public @Nullable Coords coordsAt(int pixelX, int pixelY) {
        Point2D.Double world = viewport.toWorld(pixelX, pixelY);
        return coordsAtWorld(world.x, world.y);
    }

    /**
     * Finds the board hex under a map point.
     *
     * @param worldX a point in map pixels
     * @param worldY a point in map pixels
     *
     * @return the hex under the point, or {@code null} when the point is not over the board
     */
    public @Nullable Coords coordsAtWorld(double worldX, double worldY) {
        var board = game.getBoard();
        if ((board.getWidth() == 0) || (board.getHeight() == 0)) {
            return null;
        }
        double pixelX = worldX;
        double pixelY = worldY;
        int columnWidth = HEX_SIDE[zoom] + HEX_SIDE_BY_SIN30[zoom];
        int roughX = (int) Math.round((pixelX - xOffset - leftMargin - HEX_SIDE[zoom]) / columnWidth);
        int roughY = (int) Math.round((((pixelY - yOffset - topMargin) / HEX_SIDE_BY_COS30[zoom])
              - 1 - Math.floorMod(roughX, 2)) / 2);

        // the hex is the one whose center is nearest; the rough guess is off by at most one hex either way
        Coords nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (int x = roughX - 1; x <= roughX + 1; x++) {
            for (int y = roughY - 1; y <= roughY + 1; y++) {
                if ((x < 0) || (y < 0) || (x >= board.getWidth()) || (y >= board.getHeight())) {
                    continue;
                }
                int[] center = projectToView(x, y);
                double deltaX = pixelX - (center[0] + xOffset);
                double deltaY = pixelY - (center[1] + yOffset);
                double distance = (deltaX * deltaX) + (deltaY * deltaY);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = new Coords(x, y);
                }
            }
        }
        // past the board edge the nearest center is still an edge hex; no point inside a hex is farther from its
        // center than one hex side
        long maxDistance = (long) (HEX_SIDE[zoom] + 1) * (HEX_SIDE[zoom] + 1);
        return (nearestDistance <= maxDistance) ? nearest : null;
    }

    /**
     * Draws a trail through hexes a unit passed, each step from the one before.
     *
     * @param steps the hexes, in order; fewer than two leave no trail
     */
    private void addTrail(List<UnitLocation> steps, Color colour) {
        for (int index = 1; index < steps.size(); index++) {
            Coords from = steps.get(index - 1).coords();
            Coords to = steps.get(index).coords();
            lines.add(new Line(from.getX(), from.getY(), to.getX(), to.getY(), colour, game.getCurrentRound()));
        }
    }

    public void addMovePath(List<UnitLocation> unitLocations, Entity entity) {
        Coords previousCoords = entity.getPosition();
        for (var unitLocation : unitLocations) {
            var coords = unitLocation.coords();
            lines.add(new Line(previousCoords.getX(), previousCoords.getY(),
                  coords.getX(), coords.getY(),
                  colourOf(entity),
                  game.getCurrentRound()));
            previousCoords = coords;
        }
    }

    @Override
    public void paintOverlays(Graphics g) {
        for (var overlay : overlays) {
            overlay.paint(g, getWidth(), getHeight());
        }
    }

    @Override
    public void addOverlay(OverlayPanel overlayPanel) {
        overlays.add(overlayPanel);
    }

    @Override
    public void addOverlay(OverlayPanel overlayPanel, int index) {
        overlays.add(index, overlayPanel);
    }

    @Override
    public void removeOverlay(OverlayPanel overlayPanel) {
        overlays.remove(overlayPanel);
    }

    @Override
    public void removeOverlay(int index) {
        overlays.remove(index);
    }

    @Override
    public void clearAllOverlays() {
        overlays.clear();
    }
}
