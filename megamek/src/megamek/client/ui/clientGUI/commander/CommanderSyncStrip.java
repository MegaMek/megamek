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
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.JComponent;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.util.UIUtil;
import megamek.common.game.Game;
import megamek.common.units.Entity;

/**
 * The synchronisation strip under the map: a row for each of the player's units, a column for last round, this round
 * and the next three, each cell what the unit does then - solid for what happened, dashed for the plan. A click on a
 * row selects its unit, and the selected units' rows stand out, as on the map and in the roster.
 */
public final class CommanderSyncStrip extends JComponent {

    /** Rows shown at once; more scroll with the mouse wheel. */
    static final int ROWS = 5;

    private final Supplier<Game> game;
    private final CommanderSide side;
    private final UnitSelection selection;
    private final Function<Entity, List<SyncPlan.Cell>> cellsOf;
    private final CommanderPalette palette;
    private final CommanderType type;
    private List<Integer> rows = List.of();
    private int first;

    /**
     * @param game      the game
     * @param side      whose units are the player's
     * @param selection the selected units
     * @param cellsOf   a unit's row of cells
     * @param palette   the colours
     * @param type      the type sizes
     */
    public CommanderSyncStrip(Supplier<Game> game, CommanderSide side, UnitSelection selection,
          Function<Entity, List<SyncPlan.Cell>> cellsOf, CommanderPalette palette, CommanderType type) {
        this.game = game;
        this.side = side;
        this.selection = selection;
        this.cellsOf = cellsOf;
        this.palette = palette;
        this.type = type;
        setName("commanderSyncStrip");
        setOpaque(true);
        selection.addListener(() -> javax.swing.SwingUtilities.invokeLater(this::repaint));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                int row = rowAt(event.getY());
                if ((row >= 0) && (row < rows.size())) {
                    if (event.isShiftDown()) {
                        selection.toggle(rows.get(row));
                    } else {
                        selection.replace(List.of(rows.get(row)));
                    }
                }
            }
        });
        addMouseWheelListener(event -> {
            first = Math.max(0, Math.min(Math.max(0, rows.size() - ROWS), first + event.getWheelRotation()));
            repaint();
        });
    }

    /** @return the units in the rows shown now, top first */
    public List<Integer> shownRows() {
        return rows.subList(Math.min(first, rows.size()), Math.min(rows.size(), first + ROWS));
    }

    /** @return the middle of a shown row, for clicking it */
    public java.awt.Point rowCenter(int row) {
        return new java.awt.Point(getWidth() / 2, rowHeight() * (row + 1) + (rowHeight() / 2));
    }

    private int rowHeight() {
        return getFontMetrics(type.label()).getHeight() + UIUtil.scaleForGUI(4);
    }

    private int rowAt(int y) {
        int row = (y / rowHeight()) - 1;
        return (row < 0) ? -1 : (row + first);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(UIUtil.scaleForGUI(600), rowHeight() * (ROWS + 1) + 2);
    }

    @Override
    protected void paintComponent(Graphics screen) {
        Graphics2D graphics = (Graphics2D) screen.create();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setColor(palette.colour(Role.BACKGROUND));
            graphics.fillRect(0, 0, getWidth(), getHeight());
            List<Integer> units = new ArrayList<>();
            for (Entity unit : game.get().getEntitiesVector()) {
                if (side.isOwnUnit(unit) && (unit.getPosition() != null)) {
                    units.add(unit.getId());
                }
            }
            // the selected first
            units.sort(java.util.Comparator.comparing((Integer id) -> !selection.contains(id)));
            rows = units;
            first = Math.max(0, Math.min(first, Math.max(0, rows.size() - ROWS)));
            graphics.setFont(type.label());
            FontMetrics metrics = graphics.getFontMetrics();
            int rowHeight = rowHeight();
            int nameWidth = UIUtil.scaleForGUI(150);
            int columns = SyncPlan.AHEAD + 2;
            int cellWidth = Math.max(40, (getWidth() - nameWidth - 8) / columns);
            int round = game.get().getCurrentRound();
            graphics.setColor(palette.colour(Role.LABEL));
            graphics.drawString(Messages.getString("Commander.sync.title"), 6, metrics.getAscent() + 2);
            for (int column = 0; column < columns; column++) {
                int roundOf = round - 1 + column;
                String head = (column == 1) ? Messages.getString("Commander.sync.now", roundOf)
                      : Messages.getString("Commander.sync.round", roundOf);
                graphics.drawString(head, nameWidth + (column * cellWidth) + 4, metrics.getAscent() + 2);
            }
            BasicStroke solid = new BasicStroke(1f);
            BasicStroke dashed = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f,
                  new float[] { 4f, 3f }, 0f);
            List<Integer> shown = shownRows();
            for (int index = 0; index < shown.size(); index++) {
                Entity unit = game.get().getEntity(shown.get(index));
                if (unit == null) {
                    continue;
                }
                int top = rowHeight * (index + 1);
                boolean chosen = selection.contains(unit.getId());
                if (chosen) {
                    graphics.setColor(palette.colour(Role.OWN, 70));
                    graphics.fillRect(0, top, getWidth(), rowHeight);
                }
                graphics.setColor(palette.colour(chosen ? Role.HEADING : Role.VALUE));
                graphics.drawString(CommanderOverlayPainter.shortLabel(unit), 6, top + metrics.getAscent() + 1);
                List<SyncPlan.Cell> cells = cellsOf.apply(unit);
                for (int column = 0; column < cells.size(); column++) {
                    SyncPlan.Cell cell = cells.get(column);
                    int left = nameWidth + (column * cellWidth);
                    graphics.setColor(palette.colour(cell.planned() ? Role.STAGED : Role.CHROME));
                    graphics.setStroke(cell.planned() ? dashed : solid);
                    graphics.drawRect(left + 1, top + 1, cellWidth - 3, rowHeight - 3);
                    graphics.setColor(palette.colour(cell.planned() ? Role.VALUE : Role.HEADING));
                    graphics.drawString(cell.text(), left + 4, top + metrics.getAscent() + 1);
                }
            }
            if (rows.size() > ROWS) {
                graphics.setColor(palette.colour(Role.LABEL));
                graphics.drawString(Messages.getString("Commander.sync.more", rows.size() - ROWS),
                      getWidth() - UIUtil.scaleForGUI(90), metrics.getAscent() + 2);
            }
        } finally {
            graphics.dispose();
        }
    }
}
