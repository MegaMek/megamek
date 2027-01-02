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
package megamek.client.ui.hud;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;

import jakarta.annotation.Nullable;
import megamek.client.ui.util.UIUtil;

/**
 * A row of joined cells of which one is chosen, in the heads-up-display look. It serves as a page selector or as a
 * choice between a few values. The chosen cell is raised and has a glowing line beneath it.
 *
 * <p>Only the player's own choices reach the listener, not {@link #setSelected}.</p>
 *
 * @param <T> the type of value the cells stand for
 */
public class HudSegmentedControl<T> extends JPanel {
    private final Map<T, Cell> cells = new LinkedHashMap<>();
    private transient T selected;

    /**
     * @param values          the values to choose from, left to right
     * @param textOf          gives the label for a value
     * @param verticalPadding the space above and below the labels, before GUI scaling
     * @param onChosen        told the value the player chooses
     */
    public HudSegmentedControl(List<T> values, Function<T, String> textOf, int verticalPadding,
          Consumer<T> onChosen) {
        super(new GridLayout(1, 0));
        setBackground(HudStyle.SURFACE_DEEP);
        setBorder(BorderFactory.createLineBorder(HudStyle.BORDER, UIUtil.scaleForGUI(1)));
        for (T value : values) {
            Cell cell = new Cell(value, textOf.apply(value), verticalPadding, !cells.isEmpty());
            cell.addActionListener(event -> {
                setSelected(value);
                onChosen.accept(value);
            });
            cells.put(value, cell);
            add(cell);
        }
    }

    /**
     * Chooses a value without telling the listener.
     *
     * @param value the value, or {@code null} for none
     */
    public void setSelected(@Nullable T value) {
        selected = value;
        for (Cell cell : cells.values()) {
            cell.refreshForeground();
        }
        repaint();
    }

    /**
     * Makes a cell available or not. An unavailable cell is dimmed and ignores clicks.
     *
     * @param value     the value the cell stands for
     * @param isEnabled {@code true} to let the player choose it
     */
    public void setSegmentEnabled(T value, boolean isEnabled) {
        Cell cell = cells.get(value);
        cell.setEnabled(isEnabled);
        cell.refreshForeground();
    }

    /** Sets the tooltip of every cell; the cells cover the whole control. */
    @Override
    public void setToolTipText(String text) {
        super.setToolTipText(text);
        for (Cell cell : cells.values()) {
            cell.setToolTipText(text);
        }
    }

    private final class Cell extends JButton {
        private final transient T value;
        private final boolean hasDivider;

        private Cell(T value, String text, int verticalPadding, boolean hasDivider) {
            super(text);
            this.value = value;
            this.hasDivider = hasDivider;
            setName(String.valueOf(value));
            setFont(HudStyle.hudFont(Font.BOLD, 0.85f, 0.06f));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setOpaque(false);
            int vertical = UIUtil.scaleForGUI(verticalPadding);
            int horizontal = UIUtil.scaleForGUI(10);
            setBorder(BorderFactory.createEmptyBorder(vertical, horizontal, vertical, horizontal));
            refreshForeground();
            getModel().addChangeListener(event -> refreshForeground());
        }

        private boolean isChosen() {
            return Objects.equals(selected, value);
        }

        private void refreshForeground() {
            setForeground((isChosen() || getModel().isRollover()) ? HudStyle.TEXT : HudStyle.TEXT_MUTED);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Color background = HudStyle.SURFACE_DEEP;
            if (isChosen()) {
                background = HudStyle.SURFACE_HIGHLIGHT;
            } else if (isEnabled() && getModel().isRollover()) {
                background = HudStyle.SURFACE;
            }
            graphics.setColor(background);
            graphics.fillRect(0, 0, getWidth(), getHeight());
            if (hasDivider) {
                graphics.setColor(HudStyle.BORDER);
                graphics.fillRect(0, 0, UIUtil.scaleForGUI(1), getHeight());
            }
            if (isChosen()) {
                int underline = UIUtil.scaleForGUI(2);
                graphics.setColor(HudStyle.ACCENT);
                graphics.fillRect(0, getHeight() - underline, getWidth(), underline);
            }
            if (isFocusOwner()) {
                graphics.setColor(HudStyle.BORDER_CYAN);
                graphics.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
            }
            super.paintComponent(graphics);
        }
    }
}
