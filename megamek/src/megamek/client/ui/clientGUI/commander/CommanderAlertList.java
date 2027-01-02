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

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.JComponent;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.util.UIUtil;

/**
 * The alert list over the bottom left of the map, in place of the radio lines: the commander's events, most urgent
 * first and newest first within a priority, each with its priority's mark, its round and phase, and what happened.
 * The box keeps one size, a few rows, and counts the rest; urgent alerts stay at the top until acknowledged, so none
 * needs scrolling to be seen. A click on an alert jumps to its unit; a click on its box acknowledges it and a second
 * click dismisses it; acknowledged alerts, old news and old warnings also leave by themselves. The mouse resting on an
 * alert shows its unit on the map.
 */
public final class CommanderAlertList extends JComponent {

    /** Rows shown at once: the box never grows past them; more wait behind a count. */
    static final int ROWS = 5;

    private final CommanderEvents events;
    private final CommanderPalette palette;
    private final CommanderType type;
    private final AlertActions actions;
    private List<CommanderEvents.Event> shown = List.of();
    private int hoveredRow = -1;

    /**
     * @param events  the events
     * @param palette the colours
     * @param type    the type sizes
     * @param actions what a click does
     */
    public CommanderAlertList(CommanderEvents events, CommanderPalette palette, CommanderType type,
          AlertActions actions) {
        this.events = events;
        this.palette = palette;
        this.type = type;
        this.actions = actions;
        setName("commanderAlertList");
        setOpaque(false);
        events.addListener(() -> javax.swing.SwingUtilities.invokeLater(this::repaint));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                int row = rowAt(event.getY());
                if ((row < 0) || (row >= shown.size())) {
                    return;
                }
                CommanderEvents.Event alert = shown.get(row);
                if (event.getX() >= (getWidth() - tickWidth())) {
                    // the tick: the first click acknowledges, the second dismisses
                    if (alert.acknowledged()) {
                        actions.dismiss(alert);
                    } else {
                        actions.acknowledge(alert);
                    }
                } else {
                    actions.goTo(alert);
                }
            }

            @Override
            public void mouseMoved(MouseEvent event) {
                int row = rowAt(event.getY());
                if (row != hoveredRow) {
                    hoveredRow = row;
                    actions.highlight(((row >= 0) && (row < shown.size())) ? shown.get(row).unitId().orElse(null)
                          : null);
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent event) {
                hoveredRow = -1;
                actions.highlight(null);
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /**
     * @return the middle of a row, in this component's pixels, for clicking it
     */
    public java.awt.Point rowCenter(int row) {
        return new java.awt.Point((getWidth() - tickWidth()) / 2, listTop() + headerHeight() + (row * rowHeight())
              + (rowHeight() / 2));
    }

    /** Where the drawn list starts: at the top of this component, which is always as tall as its rows. */
    private int listTop() {
        return getHeight() - (headerHeight() + (ROWS * rowHeight()) + 4);
    }

    private int rowAt(int y) {
        int inList = y - listTop() - headerHeight();
        return (inList < 0) ? -1 : (inList / rowHeight());
    }

    private int rowHeight() {
        // the alerts in the alert type, about 16 px: the header and each row's round and phase stay labels
        return getFontMetrics(type.alert()).getHeight() + UIUtil.scaleForGUI(5);
    }

    private int headerHeight() {
        return getFontMetrics(type.label()).getHeight() + UIUtil.scaleForGUI(4);
    }

    private int tickWidth() {
        return UIUtil.scaleForGUI(22);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(UIUtil.scaleForGUI(470), headerHeight() + (ROWS * rowHeight()) + 4);
    }

    @Override
    protected void paintComponent(Graphics screen) {
        // the urgent ones first: an unacknowledged P1 is never below the fold
        List<CommanderEvents.Event> all = events.listed();
        shown = all.subList(0, Math.min(ROWS, all.size()));
        Graphics2D graphics = (Graphics2D) screen.create();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                  RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            // always the same size, so it never grows over the map
            int height = headerHeight() + (ROWS * rowHeight()) + 4;
            int top = getHeight() - height;
            graphics.setColor(palette.colour(Role.STRIP));
            Boxes.fill(graphics, 0, top, getWidth() - 1, height - 1, 6, 6);
            graphics.setColor(palette.colour(Role.CHROME));
            Boxes.draw(graphics, 0, top, getWidth() - 1, height - 1, 6, 6);
            graphics.setFont(type.label());
            FontMetrics metrics = graphics.getFontMetrics();
            long open = all.stream().filter(event -> !event.acknowledged()).count();
            graphics.setColor(palette.colour(Role.HEADING));
            int waiting = all.size() - shown.size();
            graphics.drawString((waiting > 0) ? Messages.getString("Commander.alerts.titleMore", open, waiting)
                  : Messages.getString("Commander.alerts.title", open), 8, top + 3 + metrics.getAscent());
            if (shown.isEmpty()) {
                graphics.setColor(palette.colour(Role.LABEL));
                graphics.drawString(Messages.getString("Commander.alerts.none"), 8,
                      top + headerHeight() + metrics.getAscent());
                return;
            }
            int rowHeight = rowHeight();
            int glyph = Math.max(10, rowHeight - 6);
            for (int index = 0; index < shown.size(); index++) {
                CommanderEvents.Event event = shown.get(index);
                int rowTop = top + headerHeight() + (index * rowHeight);
                if (index == hoveredRow) {
                    graphics.setColor(palette.colour(Role.CHROME, 70));
                    graphics.fillRect(2, rowTop, getWidth() - 4, rowHeight);
                }
                PriorityGlyph.paint(graphics, event.priority().number(), 8 + (glyph / 2.0),
                      rowTop + (rowHeight / 2.0), glyph, palette.colour(alertRole(event.priority())));
                FontMetrics alert = graphics.getFontMetrics(type.alert());
                int baseline = rowTop + ((rowHeight + alert.getAscent() - alert.getDescent()) / 2);
                graphics.setFont(type.label());
                graphics.setColor(palette.colour(Role.LABEL));
                String stamp = event.stamp();
                graphics.drawString(stamp, 14 + glyph, baseline);
                int textX = 20 + glyph + metrics.stringWidth(stamp);
                graphics.setFont(type.alert());
                graphics.setColor(palette.colour(event.acknowledged() ? Role.LABEL : Role.VALUE));
                graphics.drawString(clip(alert, event.text(), getWidth() - textX - tickWidth() - 4), textX,
                      baseline);
                // the tick: acknowledged, or the place to click to acknowledge
                int tickX = getWidth() - tickWidth();
                graphics.setColor(palette.colour(event.acknowledged() ? Role.LABEL : Role.HEADING));
                // an open alert's box acknowledges it; once acknowledged, its cross dismisses it
                graphics.drawString(event.acknowledged() ? "\u2715" : "\u25A1", tickX + 5, baseline);
            }
        } finally {
            graphics.dispose();
        }
    }

    static Role alertRole(CommanderEvents.Priority priority) {
        return switch (priority) {
            case P1 -> Role.ALERT_P1;
            case P2 -> Role.ALERT_P2;
            case P3 -> Role.ALERT_P3;
        };
    }

    private static String clip(FontMetrics metrics, String text, int width) {
        if (metrics.stringWidth(text) <= width) {
            return text;
        }
        String cut = text;
        while (!cut.isEmpty() && (metrics.stringWidth(cut + "…") > width)) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "…";
    }
}
