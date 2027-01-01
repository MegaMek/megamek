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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import megamek.MMConstants;
import megamek.client.ui.Messages;
import megamek.client.ui.util.UIUtil;

/**
 * The selected units, under the status strip: each one's name, a health bar and what it has been told to do, so the
 * player sees what the selection is about to be ordered and what it is doing without hovering. Only painting lives
 * here; {@link SelectionSummary} says what each row holds.
 *
 * <p>Every selected unit has a row; {@link #inScrollPane()} puts the rows in a box of fixed height that scrolls, as
 * the roster and the log do, with the count of selected units above them, where it stays.</p>
 */
public final class CommanderSelectionPanel extends JPanel implements Scrollable {

    /** The rows the panel is at least tall enough for; the column may give it room for more. */
    static final int MINIMUM_ROWS = 4;

    private final UnitSelection selection;
    private final SelectionSummary summary;
    private final Font font = new Font(MMConstants.FONT_SANS_SERIF, Font.PLAIN, UIUtil.scaleForGUI(12));
    private final Font boldFont = font.deriveFont(Font.BOLD);

    private volatile @jakarta.annotation.Nullable CommanderPalette palette;

    /**
     * @param palette from now on, the colours of the health bars
     */
    public void setPalette(CommanderPalette palette) {
        this.palette = palette;
        repaint();
    }

    /**
     * @param selection the selected units
     * @param summary   what each selected unit's row says
     */
    public CommanderSelectionPanel(UnitSelection selection, SelectionSummary summary) {
        this.selection = selection;
        this.summary = summary;
        setName("commanderSelectionRows");
        setBorder(BorderFactory.createEmptyBorder(2, 6, 4, 6));
        header.setName("commanderSelectionHeader");
        header.setFont(boldFont);
        header.setBorder(BorderFactory.createEmptyBorder(4, 6, 2, 6));
        header.setText(Messages.getString("Commander.selection.none"));
        // the rows grow with the selection; the box round them keeps its height, so nothing else in the column moves
        selection.addListener(() -> SwingUtilities.invokeLater(this::selectionChanged));
    }

    private final JLabel header = new JLabel();

    private void selectionChanged() {
        int count = selection.size();
        header.setText((count == 0) ? Messages.getString("Commander.selection.none")
              : Messages.getString("Commander.selection.header", count));
        revalidate();
        repaint();
    }

    /**
     * @return the rows in a box that scrolls, the selection's count above them; the box takes the height the column
     *       gives it
     */
    public JScrollPane inScrollPane() {
        JScrollPane scroll = new JScrollPane(this, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
              ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setName("commanderSelectionPanel");
        scroll.setColumnHeaderView(header);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        // the column's own colour behind the rows and the count, never the scroll box's white
        scroll.getViewport().setBackground(getBackground());
        scroll.getColumnHeader().setBackground(getBackground());
        scroll.setBackground(getBackground());
        header.setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(rowHeight());
        return scroll;
    }

    private int rowHeight() {
        return getFontMetrics(font).getHeight() + UIUtil.scaleForGUI(4);
    }

    @Override
    public Dimension getPreferredSize() {
        // a row for every selected unit, and at least the fewest the box shows
        int rows = Math.max(MINIMUM_ROWS, selection.size());
        Insets insets = getInsets();
        return new Dimension(UIUtil.scaleForGUI(300), (rowHeight() * rows) + insets.top + insets.bottom);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        Insets insets = getInsets();
        return new Dimension(UIUtil.scaleForGUI(300), (rowHeight() * MINIMUM_ROWS) + insets.top + insets.bottom);
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return rowHeight();
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(rowHeight(), visible.height - rowHeight());
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        // a short list still fills its box, so the box shows no background of its own below the rows
        return (getParent() instanceof javax.swing.JViewport viewport)
              && (viewport.getHeight() > getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics;
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        CommanderPalette colours = palette;
        // on the window's dark ground in the tactical palettes, the palette's text colour
        Color text = ((colours != null) && colours.getPreset().isTactical()) ? colours.colour(
              CommanderPalette.Role.VALUE) : UIManager.getColor("Label.foreground");
        List<SelectionSummary.Row> rows = summary.rows(selection.getIds());
        FontMetrics metrics = g.getFontMetrics(font);
        int rowHeight = metrics.getHeight() + UIUtil.scaleForGUI(4);
        int x = getInsets().left;
        int y = getInsets().top + metrics.getAscent() - rowHeight;
        g.setFont(font);
        int barWidth = UIUtil.scaleForGUI(46);
        int nameWidth = UIUtil.scaleForGUI(110);
        // only the rows in view are drawn
        Rectangle visible = g.getClipBounds();
        for (SelectionSummary.Row row : rows) {
            y += rowHeight;
            if ((visible != null) && ((y + rowHeight < visible.y) || (y - rowHeight > visible.y + visible.height))) {
                continue;
            }
            g.setColor(text);
            g.drawString(clip(metrics, row.name(), nameWidth), x, y);
            int barX = x + nameWidth + 6;
            int barY = y - metrics.getAscent() + 2;
            int barHeight = metrics.getAscent() - 3;
            g.setColor(Color.DARK_GRAY);
            g.fillRect(barX, barY, barWidth, barHeight);
            g.setColor((colours != null) ? colours.colour(switch (UnitHealth.band(row.health())) {
                case HEALTHY -> CommanderPalette.Role.HEALTH_WHOLE;
                case WOUNDED -> CommanderPalette.Role.HEALTH_WOUNDED;
                case CRITICAL -> CommanderPalette.Role.HEALTH_CRITICAL;
            }) : switch (UnitHealth.band(row.health())) {
                case HEALTHY -> new Color(70, 200, 90);
                case WOUNDED -> new Color(230, 190, 40);
                case CRITICAL -> new Color(225, 60, 45);
            });
            g.fillRect(barX, barY, (int) Math.round(barWidth * row.health()), barHeight);
            g.setColor(text);
            g.drawString(clip(metrics, row.order(), getWidth() - barX - barWidth - 12 - getInsets().right),
                  barX + barWidth + 8, y);
        }
    }

    private static String clip(FontMetrics metrics, String text, int width) {
        if (metrics.stringWidth(text) <= width) {
            return text;
        }
        String shortened = text;
        while (!shortened.isEmpty() && (metrics.stringWidth(shortened + "…") > width)) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "…";
    }
}
