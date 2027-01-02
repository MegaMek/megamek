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

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

import jakarta.annotation.Nullable;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.units.Entity;

/**
 * The Commander map's mouse, as in a real-time strategy game:
 * <ul>
 *     <li>left drag draws a selection box; a left click picks one unit, or clears the selection on open ground;
 *     Shift adds the box to the selection, or adds or removes the clicked unit</li>
 *     <li>right click on the ground moves the selected units there, replacing their routes; Shift adds the hex to the
 *     end of their routes</li>
 *     <li>right click on a visible enemy attacks it; with Shift it becomes the units' target to fire at, while they
 *     keep their orders and movement</li>
 *     <li>middle drag pans; the wheel zooms at the cursor</li>
 * </ul>
 * With Move or Attack armed from the command card or its key, the next left click gives that order instead of
 * selecting; Shift keeps it armed for another, and a right click or Esc disarms it. While an order from the Bot Commands
 * panel is asking for hexes, a left click picks a hex instead, as before.
 *
 * <p>This class only reads the mouse and hands the result to the selection and the order sender; the map paints.</p>
 */
public final class CommanderMapInput extends MouseAdapter {

    /** How far the mouse may move between press and release and still count as a click, in panel pixels. */
    static final int CLICK_SLOP = 4;

    private final BoardViewLessMinimapPanel map;
    private final Supplier<Game> game;
    private final CommanderSide side;
    private final UnitSelection selection;
    private final CommanderOrderSender orders;

    private Point leftPress;
    private Point boxCorner;
    private Point panFrom;
    private Point rightPress;
    private volatile Armed armed = Armed.NONE;
    private volatile java.util.function.BiConsumer<MouseEvent, Entity> contextMenu;
    private volatile java.util.function.Consumer<Integer> inspect = unitId -> { };

    /** An order the next left click gives, armed from the command card or its key. */
    public enum Armed { NONE, MOVE, ATTACK, FIRE_ON_MOVE }

    /**
     * @param map       the map the mouse is on
     * @param game      the game
     * @param side      who may be selected and ordered
     * @param selection the selection the mouse changes
     * @param orders    where move and attack orders go
     */
    public CommanderMapInput(BoardViewLessMinimapPanel map, Supplier<Game> game, CommanderSide side,
          UnitSelection selection, CommanderOrderSender orders) {
        this.map = map;
        this.game = game;
        this.side = side;
        this.selection = selection;
        this.orders = orders;
    }

    /**
     * Starts listening to the map's mouse.
     */
    public void install() {
        map.addMouseListener(this);
        map.addMouseMotionListener(this);
        map.addMouseWheelListener(this);
    }

    /**
     * @return the selection box being dragged, in panel pixels, or {@code null} when none is
     */
    public @Nullable Rectangle getSelectionBox() {
        if ((leftPress == null) || (boxCorner == null)) {
            return null;
        }
        return box(leftPress, boxCorner);
    }

    /**
     * @param mode the order the next left click gives, or {@link Armed#NONE}
     */
    public void arm(Armed mode) {
        armed = mode;
        map.setCursor(java.awt.Cursor.getPredefinedCursor((mode == Armed.NONE) ? java.awt.Cursor.DEFAULT_CURSOR
              : java.awt.Cursor.CROSSHAIR_CURSOR));
    }

    /**
     * @param contextMenu from now on, shows the context menu for a Ctrl+right-click at a point, with the visible
     *                    enemy there or {@code null}
     */
    public void setContextMenu(java.util.function.BiConsumer<MouseEvent, Entity> contextMenu) {
        this.contextMenu = contextMenu;
    }

    /**
     * @param inspect from now on, told of the enemy a left click picks to read out, or {@code null} when the click
     *                picks none
     */
    public void setInspect(java.util.function.Consumer<Integer> inspect) {
        this.inspect = inspect;
    }

    /**
     * @return the order the next left click gives
     */
    public Armed getArmed() {
        return armed;
    }

    /**
     * @return {@code true} if an order was armed and is now not
     */
    public boolean disarm() {
        boolean wasArmed = armed != Armed.NONE;
        arm(Armed.NONE);
        return wasArmed;
    }

    private volatile java.util.function.BiPredicate<Integer, Integer> overviewClick = (x, y) -> false;

    /**
     * @param overviewClick from now on, takes a left press first: {@code true} if it was on the overview inset and
     *                      moved the map, so nothing else is done with it
     */
    public void setOverviewClick(java.util.function.BiPredicate<Integer, Integer> overviewClick) {
        this.overviewClick = overviewClick;
    }

    @Override
    public void mousePressed(MouseEvent event) {
        map.requestFocusInWindow();
        if (SwingUtilities.isLeftMouseButton(event) && overviewClick.test(event.getX(), event.getY())) {
            leftPress = null;
            return;
        }
        if (isMiddle(event)) {
            panFrom = event.getPoint();
        } else if (SwingUtilities.isRightMouseButton(event)) {
            rightPress = event.getPoint();
        } else if (SwingUtilities.isLeftMouseButton(event) && !map.isPickingHexes()) {
            leftPress = event.getPoint();
            boxCorner = null;
        }
    }

    /**
     * A move being dragged with the right button: to the hex pressed, facing the way of the drag, spread across the
     * frontage dragged.
     *
     * @param hex        the hex pressed
     * @param heading    the way of the drag, 0-5
     * @param separation hexes between neighbouring units, from the drag's length
     * @param from       where the drag began, on the screen
     * @param to         where the mouse is
     */
    public record RightDrag(Coords hex, int heading, int separation, Point from, Point to) {}

    private volatile @Nullable Point rightDragTo;
    // a control measure being drawn: its kind, its hexes so far, and what takes it once finished
    private volatile @Nullable ControlMeasures.Kind drawingKind;
    private final List<Coords> drawingHexes = new java.util.concurrent.CopyOnWriteArrayList<>();
    private volatile java.util.function.BiConsumer<ControlMeasures.Kind, List<Coords>> drawn = (kind, hexes) -> {};

    /**
     * Starts drawing a control measure: each left click adds a hex, a right click (or one click for an objective or a
     * battle position) finishes it, Esc gives it up.
     *
     * @param kind     the kind to draw
     * @param finished takes the measure's hexes once drawn
     */
    public void startDrawing(ControlMeasures.Kind kind,
          java.util.function.BiConsumer<ControlMeasures.Kind, List<Coords>> finished) {
        disarm();
        drawingKind = kind;
        drawingHexes.clear();
        drawn = finished;
        map.repaint();
    }

    /** @return the hexes of the measure being drawn, or an empty list */
    public List<Coords> drawingHexes() {
        return List.copyOf(drawingHexes);
    }

    /** @return {@code true} while a control measure is being drawn */
    public boolean isDrawing() {
        return drawingKind != null;
    }

    /** Gives up the measure being drawn. */
    public boolean cancelDrawing() {
        boolean was = drawingKind != null;
        drawingKind = null;
        drawingHexes.clear();
        map.repaint();
        return was;
    }

    private void finishDrawing() {
        ControlMeasures.Kind kind = drawingKind;
        List<Coords> hexes = List.copyOf(drawingHexes);
        drawingKind = null;
        drawingHexes.clear();
        if ((kind != null) && !hexes.isEmpty()) {
            drawn.accept(kind, hexes);
        }
        map.repaint();
    }

    /**
     * @return the move being dragged with the right button now, if any
     */
    public @Nullable RightDrag getRightDrag() {
        Point from = rightPress;
        Point to = rightDragTo;
        if ((from == null) || (to == null)) {
            return null;
        }
        Coords hex = map.coordsAt(from.x, from.y);
        if (hex == null) {
            return null;
        }
        double hexPixels = map.hexStep() * map.getViewport().getScale();
        int units = Math.max(2, selection.size());
        return new RightDrag(hex, headingOf(to.x - from.x, to.y - from.y),
              separationOf(from.distance(to) / Math.max(1, hexPixels), units), from, to);
    }

    /**
     * @return the hex direction, 0 (north) to 5 clockwise, nearest the way of a drag on the screen
     */
    static int headingOf(double dx, double dy) {
        double degrees = Math.toDegrees(Math.atan2(dx, -dy));
        return (int) Math.round(((degrees + 360) % 360) / 60.0) % 6;
    }

    /**
     * @param frontageHexes how far the drag went, in hexes
     * @param units         how many units spread over it
     *
     * @return the separation that spreads them over it, within the formation limits
     */
    static int separationOf(double frontageHexes, int units) {
        int separation = (int) Math.round(frontageHexes / Math.max(1, units - 1));
        return Math.max(FormationChoice.MINIMUM_SEPARATION, Math.min(FormationChoice.MAXIMUM_SEPARATION,
              separation));
    }

    @Override
    public void mouseDragged(MouseEvent event) {
        if ((rightPress != null) && SwingUtilities.isRightMouseButton(event)
              && (rightPress.distance(event.getPoint()) > CLICK_SLOP) && !selection.isEmpty()) {
            rightDragTo = event.getPoint();
            map.repaint();
            return;
        }
        if ((panFrom != null) && ((event.getModifiersEx() & InputEvent.BUTTON2_DOWN_MASK) != 0)) {
            map.getViewport().pan(event.getX() - panFrom.x, event.getY() - panFrom.y);
            panFrom = event.getPoint();
            map.repaint();
        } else if ((leftPress != null) && ((event.getModifiersEx() & InputEvent.BUTTON1_DOWN_MASK) != 0)) {
            if ((boxCorner != null) || (leftPress.distance(event.getPoint()) > CLICK_SLOP)) {
                boxCorner = event.getPoint();
                map.repaint();
            }
        }
    }

    @Override
    public void mouseReleased(MouseEvent event) {
        boolean isShift = event.isShiftDown();
        if (isMiddle(event)) {
            panFrom = null;
        } else if (SwingUtilities.isRightMouseButton(event) && (rightPress != null) && (drawingKind != null)) {
            // a right click finishes the measure being drawn
            rightPress = null;
            rightDragTo = null;
            finishDrawing();
        } else if (SwingUtilities.isRightMouseButton(event) && (rightPress != null)) {
            boolean isClick = rightPress.distance(event.getPoint()) <= CLICK_SLOP;
            RightDrag dragged = (rightDragTo == null) ? null : getRightDrag();
            rightPress = null;
            rightDragTo = null;
            if ((dragged != null) && !isClick) {
                // a dragged move: the hex pressed, facing the way dragged, spread across the frontage
                Set<Integer> selected = selection.getIds();
                orders.mark(dragged.hex(), false);
                map.repaint();
                SwingUtilities.invokeLater(() -> {
                    orders.moveFacing(selected, dragged.hex(), dragged.heading(), dragged.separation());
                    map.repaint();
                });
                return;
            }
            if (isClick && disarm()) {
                // a right click while an order is armed only disarms it
                orders.cancelArmed();
            } else if (isClick && event.isControlDown() && (contextMenu != null)) {
                // Ctrl+right-click: the menu of orders for this spot, each showing its shortcut
                Integer unitId = map.unitIdAt(event.getX(), event.getY());
                Entity clicked = (unitId == null) ? null : game.get().getEntity(unitId);
                contextMenu.accept(event, ((clicked != null) && side.isEnemy(clicked)) ? clicked : null);
            } else if (isClick) {
                order(event.getX(), event.getY(), isShift);
            }
        } else if (SwingUtilities.isLeftMouseButton(event) && (leftPress != null)) {
            Rectangle box = getSelectionBox();
            leftPress = null;
            boxCorner = null;
            if ((box == null) && (drawingKind != null)) {
                Coords hex = map.coordsAt(event.getX(), event.getY());
                if (hex != null) {
                    drawingHexes.add(hex);
                    if (drawingKind.isSingleHex()) {
                        finishDrawing();
                    }
                }
                map.repaint();
                return;
            }
            if ((box == null) && (armed != Armed.NONE)) {
                armedClick(event.getX(), event.getY(), isShift);
            } else if (box == null) {
                clickSelect(event.getX(), event.getY(), isShift);
            } else {
                boxSelect(box, isShift);
            }
            map.repaint();
        }
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent event) {
        // wheel up, away from the player, zooms in
        if (map.getViewport().zoomAt(event.getX(), event.getY(), -event.getPreciseWheelRotation())) {
            map.repaint();
        }
    }

    /**
     * Selects the unit under a point, or clears the selection over open ground.
     */
    void clickSelect(int pixelX, int pixelY, boolean isShift) {
        Integer unitId = map.unitIdAt(pixelX, pixelY);
        Entity unit = (unitId == null) ? null : game.get().getEntity(unitId);
        // a click on an enemy reads it out; anywhere else the readout goes back to the selection
        inspect.accept(((unit != null) && side.isEnemy(unit)) ? unit.getId() : null);
        if ((unit == null) || !side.isOrderable(unit)) {
            if (!isShift) {
                selection.clear();
            }
            return;
        }
        if (isShift) {
            selection.toggle(unit.getId());
        } else {
            selection.replace(List.of(unit.getId()));
        }
    }

    /**
     * Selects the player's orderable units drawn inside a box.
     */
    void boxSelect(Rectangle box, boolean isShift) {
        List<Integer> inBox = new ArrayList<>();
        for (Map.Entry<Integer, Point2D.Double> painted : map.paintedUnitCenters().entrySet()) {
            Point2D.Double screen = map.getViewport().toScreen(painted.getValue().x, painted.getValue().y);
            Entity unit = game.get().getEntity(painted.getKey());
            if (box.contains(screen) && side.isOrderable(unit)) {
                inBox.add(painted.getKey());
            }
        }
        if (isShift) {
            selection.add(inBox);
        } else {
            selection.replace(inBox);
        }
    }

    /**
     * Gives the armed order at a point: Move to the hex, or Attack the visible enemy there. Shift keeps it armed.
     */
    void armedClick(int pixelX, int pixelY, boolean isShift) {
        Armed mode = armed;
        if ((mode == Armed.ATTACK) || (mode == Armed.FIRE_ON_MOVE)) {
            Integer unitId = map.unitIdAt(pixelX, pixelY);
            Entity clickedUnit = (unitId == null) ? null : game.get().getEntity(unitId);
            if ((clickedUnit == null) || !side.isEnemy(clickedUnit)) {
                // armed for an attack, the click missed any enemy: say so and stay armed
                orders.noAttackTarget();
                return;
            }
        }
        if (!isShift) {
            arm(Armed.NONE);
        }
        Integer unitId = map.unitIdAt(pixelX, pixelY);
        Entity clickedUnit = (unitId == null) ? null : game.get().getEntity(unitId);
        if ((mode == Armed.FIRE_ON_MOVE) && (clickedUnit != null)) {
            // fire at the enemy clicked on the move: the units keep their routes
            orders.mark(clickedUnit.getPosition(), true);
            Set<Integer> selected = selection.getIds();
            map.repaint();
            SwingUtilities.invokeLater(() -> {
                orders.fireOnTheMove(selected, clickedUnit);
                map.repaint();
            });
            return;
        }
        if ((mode == Armed.MOVE) && (clickedUnit != null) && side.isEnemy(clickedUnit)) {
            // armed for a move, the click on an enemy moves to its hex rather than attacking it
            Coords hex = clickedUnit.getPosition();
            orders.mark(hex, false);
            Set<Integer> selected = selection.getIds();
            map.repaint();
            SwingUtilities.invokeLater(() -> {
                orders.move(selected, hex, isShift);
                map.repaint();
            });
            return;
        }
        order(pixelX, pixelY, isShift);
    }

    /**
     * Gives the selected units an order for a point: attack the visible enemy there, or move to the hex.
     */
    void order(int pixelX, int pixelY, boolean isShift) {
        Integer unitId = map.unitIdAt(pixelX, pixelY);
        Entity clickedUnit = (unitId == null) ? null : game.get().getEntity(unitId);
        Set<Integer> selected = selection.getIds();
        Runnable give;
        if ((clickedUnit != null) && side.isEnemy(clickedUnit)) {
            orders.mark(clickedUnit.getPosition(), true);
            // Shift adds the enemy as the target to fire at, keeping the units' orders and movement
            give = isShift ? () -> orders.fireOnTheMove(selected, clickedUnit)
                  : () -> orders.attack(selected, clickedUnit, false);
        } else {
            Coords hex = map.coordsAt(pixelX, pixelY);
            if (hex == null) {
                return;
            }
            orders.mark(hex, false);
            give = () -> orders.move(selected, hex, isShift);
        }
        // the mark is painted first; the order, which spreads the units over their hexes, is worked out after
        map.repaint();
        SwingUtilities.invokeLater(() -> {
            give.run();
            map.repaint();
        });
    }

    private static boolean isMiddle(MouseEvent event) {
        return SwingUtilities.isMiddleMouseButton(event);
    }

    private static Rectangle box(Point first, Point second) {
        int x = Math.min(first.x, second.x);
        int y = Math.min(first.y, second.y);
        return new Rectangle(x, y, Math.abs(first.x - second.x), Math.abs(first.y - second.y));
    }
}
