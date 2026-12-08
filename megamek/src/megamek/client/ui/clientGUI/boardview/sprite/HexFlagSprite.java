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
package megamek.client.ui.clientGUI.boardview.sprite;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;

import jakarta.annotation.Nullable;
import megamek.client.ui.clientGUI.boardview.BoardView;
import megamek.client.ui.tileset.HexTileset;
import megamek.client.ui.util.StringDrawer;
import megamek.client.ui.util.UIUtil;
import megamek.common.board.Coords;

/**
 * Marks a hex with a flag symbol. Used for hexes designated as objectives / victory hexes, with the banner filled in
 * the owning player's color so each side can tell whose designation it is. The flag is drawn as a plain Java2D shape
 * (a dark pole with a solidly filled, outlined banner), so it stays clearly visible on any terrain, scales cleanly
 * with the board zoom and needs no image file. (The bundled Material Symbols font only renders its outlined
 * variants, which playtesting showed are too faint to spot on the board.) A destroyed objective is drawn as a wreck
 * instead, with a snapped pole and a torn banner ({@link #snappedFlag}).
 */
public class HexFlagSprite extends HexSprite {

    // flag geometry in unscaled hex coordinates (a hex image is 84 x 72)
    private static final int POLE_X = 32;
    private static final int POLE_TOP_Y = 16;
    private static final int POLE_BOTTOM_Y = 56;
    private static final int BANNER_RIGHT_X = 58;
    private static final int BANNER_BOTTOM_Y = 32;

    // snapped flag geometry, same coordinates: the pole breaks at SNAPPED_BREAK_Y, the broken half falls over to
    // the tip, and the torn banner hangs from the hang point to the tip, its bottom edge ragged
    private static final int SNAPPED_BREAK_Y = 30;
    private static final int SNAPPED_HALF_START_X = 34;
    private static final int SNAPPED_HALF_START_Y = 31;
    private static final int SNAPPED_TIP_X = 55;
    private static final int SNAPPED_TIP_Y = 38;
    private static final int SNAPPED_BANNER_HANG_X = 41;
    private static final int SNAPPED_BANNER_HANG_Y = 33;
    private static final int SPLINTER_SIZE = 3;
    private static final int[][] SNAPPED_BANNER_TORN_EDGE = {
          { 55, 44 }, { 52, 41 }, { 50, 46 }, { 47, 42 }, { 45, 47 }, { 42, 42 } };

    private static final Color POLE_COLOR = new Color(40, 40, 40, 230);
    private static final Color OUTLINE_COLOR = new Color(40, 40, 40, 220);
    private static final BasicStroke POLE_STROKE =
          new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke OUTLINE_STROKE =
          new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    // Both lines must sit inside the hex image, which is HexTileset.HEX_H (72) tall: anything drawn
    // below that is silently clipped and simply never appears. These are the centre points of the text,
    // so half the glyph height falls below them - leave room for the descenders of the lower line, or
    // the counter is drawn with its bottom shaved off.
    private static final int LABEL_FONT_SIZE = 13;
    private static final int LABEL_Y = 53;
    private static final int PROGRESS_FONT_SIZE = 13;
    private static final int PROGRESS_Y = 66;
    private static final Color LABEL_COLOR = new Color(255, 255, 255, 230);

    /** No facing arrow on the hex edge. */
    public static final int NO_FACING = -1;

    // facing arrow geometry: how far inside the hex edge its tip and base sit, and its half width
    private static final double ARROW_TIP_INSET = 2;
    private static final double ARROW_BASE_INSET = 13;
    private static final double ARROW_HALF_WIDTH = 7;
    private static final int FACING_COUNT = 6;
    private static final double DEGREES_PER_FACING = 60;

    private final Color flagColor;
    // the one-word scheme label under the flag; null for no label (MM @Nullable is not applicable to fields)
    private final String label;
    // the counter under the label, e.g. "2/3"; null for a scheme with nothing to count
    private final String progress;
    // the hex edge an arrow points out of, 0-5, or NO_FACING
    private final int facing;
    // true for the wreck of a destroyed objective, drawn with a snapped pole
    private final boolean isSnapped;

    /**
     * @param boardView the board view this sprite is displayed on
     * @param location  the hex to mark with the flag
     * @param flagColor the fill color of the flag's banner, usually the owning player's color
     * @param label     a short word drawn under the flag (the point's scheme), or {@code null} for none
     */
    public HexFlagSprite(BoardView boardView, Coords location, Color flagColor, @Nullable String label) {
        this(boardView, location, flagColor, label, null);
    }

    /**
     * @param boardView The board view to draw on
     * @param location  The hex the flag stands in
     * @param flagColor The banner colour, the owning player's
     * @param label     A short word drawn under the flag (the point's scheme), or {@code null} for none
     * @param progress  A counter drawn under the label, e.g. {@code "2/3"}, or {@code null} for none
     */
    public HexFlagSprite(BoardView boardView, Coords location, Color flagColor, @Nullable String label,
          @Nullable String progress) {
        this(boardView, location, flagColor, label, progress, NO_FACING);
    }

    /**
     * @param boardView The board view to draw on
     * @param location  The hex the flag stands in
     * @param flagColor The banner colour
     * @param label     A short word drawn under the flag, or {@code null} for none
     * @param progress  A counter drawn under the label, or {@code null} for none
     * @param facing    The hex edge (0-5) an arrow in the banner colour points out of, e.g. the way a unit will face
     *                  on this hex; {@link #NO_FACING} for none
     */
    public HexFlagSprite(BoardView boardView, Coords location, Color flagColor, @Nullable String label,
          @Nullable String progress, int facing) {
        this(boardView, location, flagColor, label, progress, facing, false);
    }

    private HexFlagSprite(BoardView boardView, Coords location, Color flagColor, @Nullable String label,
          @Nullable String progress, int facing, boolean isSnapped) {
        super(boardView, location);
        this.flagColor = flagColor;
        this.label = label;
        this.progress = progress;
        this.facing = facing;
        this.isSnapped = isSnapped;
    }

    /**
     * A wrecked flag for a destroyed objective: the pole is snapped halfway and its top leans over, with a torn
     * banner hanging from it, so the wreck cannot be mistaken for a live point at any zoom.
     *
     * @param boardView The board view to draw on
     * @param location  The hex the wreck lies in
     * @param flagColor The banner colour, a grey that belongs to nobody
     * @param label     A short word drawn under the flag (the point's scheme), or {@code null} for none
     * @param status    A word drawn under the label, e.g. "DESTROYED", or {@code null} for none
     *
     * @return the wrecked flag sprite
     */
    public static HexFlagSprite snappedFlag(BoardView boardView, Coords location, Color flagColor,
          @Nullable String label, @Nullable String status) {
        return new HexFlagSprite(boardView, location, flagColor, label, status, NO_FACING, true);
    }

    @Override
    public void prepare() {
        updateBounds();
        image = createNewHexImage();
        Graphics2D graph = (Graphics2D) image.getGraphics();
        UIUtil.setHighQualityRendering(graph);
        graph.scale(bv.getScale(), bv.getScale());

        if (isSnapped) {
            drawSnappedFlag(graph);
        } else {
            drawStandingFlag(graph);
        }
        drawLabels(graph);
        graph.dispose();
    }

    /**
     * Draws the live flag: a straight pole with the banner flying from its top, and the facing arrow if any.
     */
    private void drawStandingFlag(Graphics2D graph) {
        // banner: solidly filled in the player color, dark outline for contrast on light terrain
        Path2D.Float banner = new Path2D.Float();
        banner.moveTo(POLE_X + 1, POLE_TOP_Y);
        banner.lineTo(BANNER_RIGHT_X, POLE_TOP_Y + 2);
        banner.lineTo(BANNER_RIGHT_X, BANNER_BOTTOM_Y - 2);
        banner.lineTo(POLE_X + 1, BANNER_BOTTOM_Y);
        banner.closePath();
        graph.setColor(flagColor);
        graph.fill(banner);
        graph.setColor(OUTLINE_COLOR);
        graph.setStroke(OUTLINE_STROKE);
        graph.draw(banner);

        if ((facing >= 0) && (facing < FACING_COUNT)) {
            drawFacingArrow(graph);
        }

        // pole: a thick dark line the banner hangs from
        graph.setColor(POLE_COLOR);
        graph.setStroke(POLE_STROKE);
        graph.drawLine(POLE_X, POLE_TOP_Y, POLE_X, POLE_BOTTOM_Y);
    }

    /**
     * Draws the wreck: the lower half of the pole still standing with a splintered top, the upper half leaning over
     * from the break, and a torn banner hanging down from it.
     */
    private void drawSnappedFlag(Graphics2D graph) {
        // torn banner hanging from the leaning half, drawn first so the pole lies over its top edge
        Path2D.Float banner = new Path2D.Float();
        banner.moveTo(SNAPPED_BANNER_HANG_X, SNAPPED_BANNER_HANG_Y);
        banner.lineTo(SNAPPED_TIP_X, SNAPPED_TIP_Y);
        for (int[] tornPoint : SNAPPED_BANNER_TORN_EDGE) {
            banner.lineTo(tornPoint[0], tornPoint[1]);
        }
        banner.closePath();
        graph.setColor(flagColor);
        graph.fill(banner);
        graph.setColor(OUTLINE_COLOR);
        graph.setStroke(OUTLINE_STROKE);
        graph.draw(banner);

        graph.setColor(POLE_COLOR);
        graph.setStroke(POLE_STROKE);
        // the half still standing, splintered where it broke
        graph.drawLine(POLE_X, SNAPPED_BREAK_Y, POLE_X, POLE_BOTTOM_Y);
        graph.setStroke(OUTLINE_STROKE);
        graph.drawLine(POLE_X, SNAPPED_BREAK_Y, POLE_X - SPLINTER_SIZE, SNAPPED_BREAK_Y - SPLINTER_SIZE);
        graph.drawLine(POLE_X, SNAPPED_BREAK_Y, POLE_X + SPLINTER_SIZE, SNAPPED_BREAK_Y - SPLINTER_SIZE);
        // the half that broke off, leaning over from the break
        graph.setStroke(POLE_STROKE);
        graph.drawLine(SNAPPED_HALF_START_X, SNAPPED_HALF_START_Y, SNAPPED_TIP_X, SNAPPED_TIP_Y);
    }

    /**
     * Draws the scheme word and the counter or status line under the flag.
     */
    private void drawLabels(Graphics2D graph) {
        if (label != null) {
            // the point's scheme in one word under the flag, e.g. "Raid" or "Defend"
            new StringDrawer(label)
                  .at(HexTileset.HEX_W / 2, LABEL_Y)
                  .color(LABEL_COLOR)
                  .fontSize(LABEL_FONT_SIZE)
                  .absoluteCenter().outline(OUTLINE_COLOR, 1.5f)
                  .draw(graph);
        }

        if (progress != null) {
            // how far along this point is, under its scheme word - the reading a player would otherwise
            // have to wait for the End Phase report to see
            new StringDrawer(progress)
                  .at(HexTileset.HEX_W / 2, PROGRESS_Y)
                  .color(LABEL_COLOR)
                  .fontSize(PROGRESS_FONT_SIZE)
                  .absoluteCenter().outline(OUTLINE_COLOR, 1.5f)
                  .draw(graph);
        }
    }

    /**
     * Draws an arrow just inside the hex edge the facing points through, in the banner colour.
     */
    private void drawFacingArrow(Graphics2D graph) {
        double radians = Math.toRadians(facing * DEGREES_PER_FACING);
        double outwardX = Math.sin(radians);
        double outwardY = -Math.cos(radians);
        double centreX = HexTileset.HEX_W / 2.0;
        double centreY = HexTileset.HEX_H / 2.0;
        // a hex edge's midpoint lies the inner radius from the centre, measured toward that edge
        double innerRadius = HexTileset.HEX_H / 2.0;
        double edgeX = centreX + (outwardX * innerRadius);
        double edgeY = centreY + (outwardY * innerRadius);
        Path2D.Double arrow = new Path2D.Double();
        arrow.moveTo(edgeX - (outwardX * ARROW_TIP_INSET), edgeY - (outwardY * ARROW_TIP_INSET));
        double baseX = edgeX - (outwardX * ARROW_BASE_INSET);
        double baseY = edgeY - (outwardY * ARROW_BASE_INSET);
        arrow.lineTo(baseX - (outwardY * ARROW_HALF_WIDTH), baseY + (outwardX * ARROW_HALF_WIDTH));
        arrow.lineTo(baseX + (outwardY * ARROW_HALF_WIDTH), baseY - (outwardX * ARROW_HALF_WIDTH));
        arrow.closePath();
        graph.setColor(flagColor);
        graph.fill(arrow);
        graph.setColor(OUTLINE_COLOR);
        graph.setStroke(OUTLINE_STROKE);
        graph.draw(arrow);
    }

    /** The flag should be displayed on top of buildings and bridges in isometric view. */
    @Override
    public boolean isBehindTerrain() {
        return false;
    }
}
