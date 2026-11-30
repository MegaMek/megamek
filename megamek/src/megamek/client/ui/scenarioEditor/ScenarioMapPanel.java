/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.scenarioEditor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import jakarta.annotation.Nullable;
import megamek.client.ui.dialogs.minimap.MinimapPanel;
import megamek.client.ui.util.UIUtil;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.scenario.editor.HexPosition;

/**
 * Shows a board as a picture scaled to fit, with the scenario's units, objective flags and start edges drawn on
 * top. The player clicks a hex, drags a marker to another hex, or turns the mouse wheel over the map; the panel
 * reports each of those to its {@link Listener} and changes nothing itself.
 */
final class ScenarioMapPanel extends JComponent {

    /** What the player did on the map. Every method has an empty default, so a step takes only what it needs. */
    interface Listener {
        /** The player clicked a hex that has no marker. */
        default void hexClicked(HexPosition hex) {}

        /** The player clicked a marker without moving it. */
        default void markerClicked(Object key) {}

        /** The player dragged a marker to another hex. */
        default void markerMoved(Object key, HexPosition hex) {}

        /** The player right-clicked a marker. */
        default void markerRightClicked(Object key) {}

        /** The player turned the mouse wheel; positive is clockwise. */
        default void wheelTurned(int steps) {}
    }

    /**
     * Something drawn on a hex.
     *
     * @param key        what the marker stands for; given back to the listener
     * @param hex        the hex, as the board shows it
     * @param color      the side's colour
     * @param label      a short text drawn on the marker
     * @param facing     0 (north) to 5 clockwise, or {@code null} to draw no facing
     * @param isFlag     {@code true} to draw an objective flag, {@code false} a unit
     * @param ringRadius for a flag, how many hexes around it are shaded; 0 for just its own hex
     */
    record Marker(Object key, HexPosition hex, Color color, String label, @Nullable Integer facing, boolean isFlag,
          int ringRadius) {}

    /**
     * A side's start edge, shaded on the map.
     *
     * @param edge  the edge as the file names it, such as {@code N} or {@code SW (deep)}
     * @param color the side's colour
     * @param name  the side's name, written in the shaded band
     */
    record StartEdge(String edge, Color color, String name) {}

    private static final int EDGE_DEPTH_HEXES = 3;
    private static final int ZONE_ALPHA = 60;
    private static final int RING_ALPHA = 70;
    private static final double MIN_SCALE = 0.05;
    private static final double MAX_SCALE = 3.0;
    private static final double COS_30 = Math.sqrt(3) / 2;
    private static final Color SELECTION_COLOR = new Color(255, 221, 51);

    private final List<Marker> markers = new ArrayList<>();
    private final List<StartEdge> startEdges = new ArrayList<>();
    @Nullable
    private Listener listener;
    @Nullable
    private Board board;
    @Nullable
    private BufferedImage boardImage;
    private String message = "";
    @Nullable
    private Object selectedKey;

    @Nullable
    private Marker draggedMarker;
    @Nullable
    private Point dragPoint;
    private boolean hasDragged = false;

    ScenarioMapPanel() {
        setOpaque(true);
        MouseAdapter mouse = new MapMouse();
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
        setToolTipText("");
    }

    void setListener(@Nullable Listener listener) {
        this.listener = listener;
    }

    /**
     * @param preview the board and its picture, or {@code null} to show the message instead
     */
    void setBoard(@Nullable BoardPreview preview) {
        board = (preview == null) ? null : preview.board();
        boardImage = (preview == null) ? null : preview.image();
        repaint();
    }

    /**
     * @param message shown in place of the map while there is no board
     */
    void setMessage(String message) {
        this.message = message;
        repaint();
    }

    void setMarkers(List<Marker> newMarkers) {
        markers.clear();
        markers.addAll(newMarkers);
        repaint();
    }

    void setStartEdges(List<StartEdge> newStartEdges) {
        startEdges.clear();
        startEdges.addAll(newStartEdges);
        repaint();
    }

    void setSelectedKey(@Nullable Object selectedKey) {
        this.selectedKey = selectedKey;
        repaint();
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        HexPosition hex = hexAt(event.getPoint());
        if (hex == null) {
            return null;
        }
        Marker marker = markerAt(event.getPoint());
        String hexText = Messages.getString("ScenarioEditor.map.hex", hex.hexNumber());
        return (marker == null) ? hexText : (marker.label() + " - " + hexText);
    }

    // region Geometry

    private double scale() {
        if (boardImage == null) {
            return 1.0;
        }
        double fitWidth = (double) getWidth() / boardImage.getWidth();
        double fitHeight = (double) getHeight() / boardImage.getHeight();
        return Math.clamp(Math.min(fitWidth, fitHeight), MIN_SCALE, MAX_SCALE);
    }

    private int offsetX() {
        return (boardImage == null) ? 0 : (int) ((getWidth() - (boardImage.getWidth() * scale())) / 2);
    }

    private int offsetY() {
        return (boardImage == null) ? 0 : (int) ((getHeight() - (boardImage.getHeight() * scale())) / 2);
    }

    /** @return the panel pixel at the centre of a hex given as the board shows it */
    private Point centerOf(HexPosition hex) {
        Point imagePoint = MinimapPanel.getMaxZoomImageHexCenter(hex.x() - 1, hex.y() - 1);
        return new Point(offsetX() + (int) Math.round(imagePoint.x * scale()),
              offsetY() + (int) Math.round(imagePoint.y * scale()));
    }

    private double hexSide() {
        return MinimapPanel.getMaxZoomImageHexSide() * scale();
    }

    /** @return the hex under a panel pixel, or {@code null} when the pixel is off the board */
    @Nullable
    private HexPosition hexAt(Point point) {
        if ((board == null) || (boardImage == null)) {
            return null;
        }
        double side = hexSide();
        int guessColumn = (int) ((point.x - offsetX()) / (side * 1.5));
        int guessRow = (int) ((point.y - offsetY()) / (side * 2 * COS_30));
        HexPosition nearest = null;
        double nearestDistance = side;
        for (int column = guessColumn - 1; column <= (guessColumn + 1); column++) {
            for (int row = guessRow - 1; row <= (guessRow + 1); row++) {
                HexPosition candidate = new HexPosition(column + 1, row + 1);
                if (!isOnBoard(candidate)) {
                    continue;
                }
                double distance = centerOf(candidate).distance(point);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = candidate;
                }
            }
        }
        return nearest;
    }

    @Nullable
    private Marker markerAt(Point point) {
        HexPosition hex = hexAt(point);
        if (hex == null) {
            return null;
        }
        Marker found = null;
        for (Marker marker : markers) {
            if (marker.hex().equals(hex) && isOnBoard(marker.hex())) {
                // the selected marker wins a shared hex; otherwise the one drawn last, which is on top
                if (marker.key().equals(selectedKey)) {
                    return marker;
                }
                found = marker;
            }
        }
        return found;
    }

    private boolean isOnBoard(HexPosition hex) {
        if (board == null) {
            return false;
        }
        boolean isColumnOnBoard = (hex.x() >= 1) && (hex.x() <= board.getWidth());
        boolean isRowOnBoard = (hex.y() >= 1) && (hex.y() <= board.getHeight());
        return isColumnOnBoard && isRowOnBoard;
    }

    private Polygon hexShape(HexPosition hex) {
        Point center = centerOf(hex);
        double side = hexSide();
        int halfSide = (int) Math.round(side / 2);
        int fullSide = (int) Math.round(side);
        int rise = (int) Math.round(side * COS_30);
        Polygon shape = new Polygon();
        shape.addPoint(center.x - fullSide, center.y);
        shape.addPoint(center.x - halfSide, center.y - rise);
        shape.addPoint(center.x + halfSide, center.y - rise);
        shape.addPoint(center.x + fullSide, center.y);
        shape.addPoint(center.x + halfSide, center.y + rise);
        shape.addPoint(center.x - halfSide, center.y + rise);
        return shape;
    }

    // endregion

    // region Painting

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            canvas.setColor(UIManager.getColor("Panel.background"));
            canvas.fillRect(0, 0, getWidth(), getHeight());
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if ((board == null) || (boardImage == null)) {
                paintMessage(canvas);
                return;
            }
            canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int width = (int) Math.round(boardImage.getWidth() * scale());
            int height = (int) Math.round(boardImage.getHeight() * scale());
            canvas.drawImage(boardImage, offsetX(), offsetY(), width, height, null);
            for (StartEdge startEdge : startEdges) {
                paintStartEdge(canvas, startEdge, width, height);
            }
            for (Marker marker : markers) {
                if (marker.isFlag() && isOnBoard(marker.hex())) {
                    paintControlRing(canvas, marker);
                }
            }
            Map<HexPosition, Integer> stackHeights = new HashMap<>();
            for (Marker marker : markers) {
                if (isOnBoard(marker.hex()) && (marker != draggedMarker)) {
                    int stackIndex = stackHeights.merge(marker.hex(), 1, Integer::sum) - 1;
                    Point center = centerOf(marker.hex());
                    int shift = stackIndex * UIUtil.scaleForGUI(4);
                    paintMarker(canvas, marker, new Point(center.x + shift, center.y - shift));
                }
            }
            if ((draggedMarker != null) && (dragPoint != null)) {
                paintMarker(canvas, draggedMarker, hasDragged ? dragPoint : centerOf(draggedMarker.hex()));
            }
        } finally {
            canvas.dispose();
        }
    }

    private void paintMessage(Graphics2D canvas) {
        canvas.setColor(UIManager.getColor("Label.disabledForeground"));
        canvas.setFont(UIManager.getFont("Label.font"));
        FontMetrics metrics = canvas.getFontMetrics();
        canvas.drawString(message, (getWidth() - metrics.stringWidth(message)) / 2, getHeight() / 2);
    }

    /** Shades the band of the board a side starts from. The band is a guide, not the exact legal hexes. */
    private void paintStartEdge(Graphics2D canvas, StartEdge startEdge, int width, int height) {
        String edge = startEdge.edge().toUpperCase().replace("(DEEP)", "").trim();
        int bandX = (int) Math.round(hexSide() * 1.5 * EDGE_DEPTH_HEXES);
        int bandY = (int) Math.round(hexSide() * 2 * COS_30 * EDGE_DEPTH_HEXES);
        int left = offsetX();
        int top = offsetY();
        Color fill = new Color(startEdge.color().getRed(), startEdge.color().getGreen(),
              startEdge.color().getBlue(), ZONE_ALPHA);
        canvas.setColor(fill);
        Point labelPoint;
        switch (edge) {
            case "N" -> {
                canvas.fillRect(left, top, width, bandY);
                labelPoint = new Point(left + (width / 2), top + (bandY / 2));
            }
            case "S" -> {
                canvas.fillRect(left, (top + height) - bandY, width, bandY);
                labelPoint = new Point(left + (width / 2), (top + height) - (bandY / 2));
            }
            case "W" -> {
                canvas.fillRect(left, top, bandX, height);
                labelPoint = new Point(left + (bandX / 2), top + (height / 2));
            }
            case "E" -> {
                canvas.fillRect((left + width) - bandX, top, bandX, height);
                labelPoint = new Point((left + width) - (bandX / 2), top + (height / 2));
            }
            case "NW", "NE", "SW", "SE" -> {
                boolean isNorth = edge.startsWith("N");
                boolean isWest = edge.endsWith("W");
                int cornerWidth = width / 2;
                int cornerHeight = height / 2;
                int bandLeft = isWest ? left : ((left + width) - cornerWidth);
                int bandTop = isNorth ? top : ((top + height) - bandY);
                canvas.fillRect(bandLeft, bandTop, cornerWidth, bandY);
                int sideLeft = isWest ? left : ((left + width) - bandX);
                int sideTop = isNorth ? (top + bandY) : ((top + height) - cornerHeight);
                canvas.fillRect(sideLeft, sideTop, bandX, cornerHeight - bandY);
                labelPoint = new Point(bandLeft + (cornerWidth / 2), bandTop + (bandY / 2));
            }
            case "EDG" -> {
                canvas.fillRect(left, top, width, bandY);
                canvas.fillRect(left, (top + height) - bandY, width, bandY);
                canvas.fillRect(left, top + bandY, bandX, height - (2 * bandY));
                canvas.fillRect((left + width) - bandX, top + bandY, bandX, height - (2 * bandY));
                labelPoint = new Point(left + (width / 2), top + (bandY / 2));
            }
            case "CTR" -> {
                canvas.fillRect(left + (width / 3), top + (height / 3), width / 3, height / 3);
                labelPoint = new Point(left + (width / 2), top + (height / 2));
            }
            default -> {
                return;
            }
        }
        canvas.setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD));
        FontMetrics metrics = canvas.getFontMetrics();
        int textX = labelPoint.x - (metrics.stringWidth(startEdge.name()) / 2);
        int textY = labelPoint.y + (metrics.getAscent() / 2);
        canvas.setColor(new Color(0, 0, 0, 160));
        canvas.drawString(startEdge.name(), textX + 1, textY + 1);
        canvas.setColor(Color.WHITE);
        canvas.drawString(startEdge.name(), textX, textY);
    }

    private void paintControlRing(Graphics2D canvas, Marker flag) {
        if (board == null) {
            return;
        }
        Coords flagCoords = new Coords(flag.hex().x() - 1, flag.hex().y() - 1);
        Color fill = new Color(flag.color().getRed(), flag.color().getGreen(), flag.color().getBlue(), RING_ALPHA);
        for (Coords coords : flagCoords.allAtDistanceOrLess(flag.ringRadius())) {
            HexPosition hex = new HexPosition(coords.getX() + 1, coords.getY() + 1);
            if (isOnBoard(hex)) {
                Polygon shape = hexShape(hex);
                canvas.setColor(fill);
                canvas.fillPolygon(shape);
                canvas.setColor(flag.color());
                canvas.setStroke(new BasicStroke(1f));
                canvas.drawPolygon(shape);
            }
        }
    }

    private void paintMarker(Graphics2D canvas, Marker marker, Point center) {
        int radius = (int) Math.max(UIUtil.scaleForGUI(8), Math.round(hexSide() * 0.72));
        boolean isSelected = marker.key().equals(selectedKey);
        if (marker.isFlag()) {
            paintFlag(canvas, marker, center, radius, isSelected);
        } else {
            paintUnit(canvas, marker, center, radius, isSelected);
        }
        canvas.setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD, Math.max(9f, radius * 0.95f)));
        FontMetrics metrics = canvas.getFontMetrics();
        String label = marker.label();
        canvas.setColor(readableOn(marker.color()));
        canvas.drawString(label, center.x - (metrics.stringWidth(label) / 2),
              (center.y + (metrics.getAscent() / 2)) - 1);
    }

    private void paintUnit(Graphics2D canvas, Marker marker, Point center, int radius, boolean isSelected) {
        if (marker.facing() != null) {
            double angle = Math.toRadians((marker.facing() * 60) - 90);
            double tipDistance = radius * 1.75;
            double baseDistance = radius * 0.95;
            Polygon arrow = new Polygon();
            arrow.addPoint(center.x + (int) Math.round(Math.cos(angle) * tipDistance),
                  center.y + (int) Math.round(Math.sin(angle) * tipDistance));
            arrow.addPoint(center.x + (int) Math.round(Math.cos(angle - 0.5) * baseDistance),
                  center.y + (int) Math.round(Math.sin(angle - 0.5) * baseDistance));
            arrow.addPoint(center.x + (int) Math.round(Math.cos(angle + 0.5) * baseDistance),
                  center.y + (int) Math.round(Math.sin(angle + 0.5) * baseDistance));
            canvas.setColor(isSelected ? SELECTION_COLOR : Color.WHITE);
            canvas.fillPolygon(arrow);
            canvas.setColor(Color.BLACK);
            canvas.setStroke(new BasicStroke(1f));
            canvas.drawPolygon(arrow);
        }
        canvas.setColor(marker.color());
        canvas.fillOval(center.x - radius, center.y - radius, 2 * radius, 2 * radius);
        canvas.setColor(isSelected ? SELECTION_COLOR : Color.WHITE);
        canvas.setStroke(new BasicStroke(isSelected ? UIUtil.scaleForGUI(3) : 1.5f));
        canvas.drawOval(center.x - radius, center.y - radius, 2 * radius, 2 * radius);
    }

    private void paintFlag(Graphics2D canvas, Marker marker, Point center, int radius, boolean isSelected) {
        Polygon diamond = new Polygon();
        int reach = (int) Math.round(radius * 1.25);
        diamond.addPoint(center.x, center.y - reach);
        diamond.addPoint(center.x + reach, center.y);
        diamond.addPoint(center.x, center.y + reach);
        diamond.addPoint(center.x - reach, center.y);
        canvas.setColor(marker.color());
        canvas.fillPolygon(diamond);
        canvas.setColor(isSelected ? SELECTION_COLOR : Color.WHITE);
        canvas.setStroke(new BasicStroke(isSelected ? UIUtil.scaleForGUI(3) : 1.5f));
        canvas.drawPolygon(diamond);
    }

    private static Color readableOn(Color background) {
        int brightness = ((background.getRed() * 299) + (background.getGreen() * 587) + (background.getBlue() * 114))
              / 1000;
        return (brightness > 150) ? Color.BLACK : Color.WHITE;
    }

    // endregion

    /** Turns presses, drags and wheel turns into the listener's calls. */
    private final class MapMouse extends MouseAdapter {
        @Override
        public void mousePressed(MouseEvent event) {
            requestFocusInWindow();
            Marker marker = markerAt(event.getPoint());
            if ((listener == null) || (marker == null)) {
                return;
            }
            if (SwingUtilities.isRightMouseButton(event)) {
                listener.markerRightClicked(marker.key());
            } else if (SwingUtilities.isLeftMouseButton(event)) {
                draggedMarker = marker;
                dragPoint = event.getPoint();
                hasDragged = false;
            }
        }

        @Override
        public void mouseDragged(MouseEvent event) {
            if (draggedMarker != null) {
                hasDragged = hasDragged || (event.getPoint().distance(dragPoint) > UIUtil.scaleForGUI(4));
                dragPoint = event.getPoint();
                repaint();
            }
        }

        @Override
        public void mouseReleased(MouseEvent event) {
            if ((listener == null) || !SwingUtilities.isLeftMouseButton(event)) {
                return;
            }
            Marker released = draggedMarker;
            boolean wasDragged = hasDragged;
            draggedMarker = null;
            dragPoint = null;
            hasDragged = false;
            HexPosition hex = hexAt(event.getPoint());
            if (released == null) {
                if (hex != null) {
                    listener.hexClicked(hex);
                }
            } else if (wasDragged && (hex != null) && !hex.equals(released.hex())) {
                listener.markerMoved(released.key(), hex);
            } else {
                listener.markerClicked(released.key());
            }
            repaint();
        }

        @Override
        public void mouseWheelMoved(MouseWheelEvent event) {
            if ((listener != null) && (event.getWheelRotation() != 0)) {
                listener.wheelTurned(Integer.signum(event.getWheelRotation()));
            }
        }
    }
}
