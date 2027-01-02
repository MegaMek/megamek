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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.LayoutManager;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.border.Border;
import javax.swing.tree.DefaultTreeCellRenderer;

import com.formdev.flatlaf.FlatClientProperties;
import jakarta.annotation.Nullable;
import megamek.client.ui.util.UIUtil;

/**
 * Builds the parts of a window in the heads-up-display look: the bar with its title at the top, the footer with its
 * buttons, captioned fields, and styled scroll panes and lists. Colors and fonts come from {@link HudStyle}.
 */
public final class Hud {
    private static final int SCROLLBAR_WIDTH = 10;

    private Hud() {}

    /**
     * @param layout the layout
     *
     * @return a panel that lets the surface behind it show
     */
    public static JPanel transparentPanel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    /**
     * The bar across the top of a window.
     *
     * @param eyebrow  the small line above the title
     * @param title    the title
     * @param subtitle the line below the title
     * @param selector the window's page selector, or {@code null} if it has none here
     *
     * @return the bar
     */
    public static JPanel commandBar(String eyebrow, String title, String subtitle,
          @Nullable JComponent selector) {
        JPanel identity = transparentPanel(null);
        identity.setLayout(new BoxLayout(identity, BoxLayout.Y_AXIS));
        identity.add(caption(eyebrow));
        identity.add(Box.createVerticalStrut(UIUtil.scaleForGUI(3)));
        JLabel titleLabel = new JLabel(title.toUpperCase(Locale.ROOT));
        titleLabel.setForeground(HudStyle.ACCENT_BRIGHT);
        titleLabel.setFont(HudStyle.hudFont(Font.BOLD, 1.35f, 0.16f));
        identity.add(titleLabel);
        identity.add(Box.createVerticalStrut(UIUtil.scaleForGUI(4)));
        JLabel subtitleLabel = new JLabel(subtitle);
        styleAsNote(subtitleLabel);
        identity.add(subtitleLabel);

        JPanel bar = new JPanel(new BorderLayout(0, UIUtil.scaleForGUI(12)));
        bar.setBackground(HudStyle.GROUND);
        bar.setBorder(BorderFactory.createCompoundBorder(
              BorderFactory.createMatteBorder(0, 0, UIUtil.scaleForGUI(1), 0, HudStyle.BORDER),
              padding(14, 16, 12, 16)));
        bar.add(identity, BorderLayout.CENTER);
        if (selector != null) {
            bar.add(selector, BorderLayout.SOUTH);
        }
        return bar;
    }

    /**
     * The bar along the bottom of a window.
     *
     * @param summary the line on the left, which gets its look here
     * @param actions the buttons on the right, left to right
     *
     * @return the footer
     */
    public static JPanel footer(JLabel summary, JComponent... actions) {
        styleAsNote(summary);
        JPanel actionRow = transparentPanel(null);
        actionRow.setLayout(new BoxLayout(actionRow, BoxLayout.X_AXIS));
        for (JComponent action : actions) {
            actionRow.add(Box.createHorizontalStrut(UIUtil.scaleForGUI(8)));
            actionRow.add(action);
        }
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(HudStyle.SURFACE_DEEP);
        footer.setBorder(BorderFactory.createCompoundBorder(
              BorderFactory.createMatteBorder(UIUtil.scaleForGUI(1), 0, 0, 0, HudStyle.BORDER),
              padding(10, 16, 10, 16)));
        footer.add(summary, BorderLayout.CENTER);
        footer.add(actionRow, BorderLayout.LINE_END);
        return footer;
    }

    private static void styleAsNote(JLabel label) {
        label.setForeground(HudStyle.TEXT_MUTED);
        label.setFont(HudStyle.hudFont(Font.PLAIN, 0.92f, 0.0f));
    }

    private static Border padding(int top, int left, int bottom, int right) {
        return BorderFactory.createEmptyBorder(UIUtil.scaleForGUI(top), UIUtil.scaleForGUI(left),
              UIUtil.scaleForGUI(bottom), UIUtil.scaleForGUI(right));
    }

    /**
     * @param text the text, shown in capitals
     *
     * @return a small, faint caption
     */
    public static JLabel caption(String text) {
        JLabel label = new JLabel(text.toUpperCase(Locale.ROOT));
        label.setForeground(HudStyle.TEXT_FAINT);
        label.setFont(HudStyle.hudFont(Font.BOLD, 0.7f, 0.14f));
        return label;
    }

    /**
     * @param caption the caption
     * @param control the control; its tooltip is also shown on the caption
     *
     * @return the control with its caption above it
     */
    public static JPanel field(String caption, JComponent control) {
        JLabel label = caption(caption);
        label.setLabelFor(control);
        label.setToolTipText(control.getToolTipText());
        JPanel field = transparentPanel(new BorderLayout(0, UIUtil.scaleForGUI(4)));
        field.add(label, BorderLayout.NORTH);
        field.add(control, BorderLayout.CENTER);
        field.setMaximumSize(new Dimension(field.getPreferredSize().width, Short.MAX_VALUE));
        return field;
    }

    /**
     * Gives a scroll pane a dark ground, a thin frame and a slim scroll bar.
     *
     * @param scrollPane the scroll pane
     */
    public static void styleScrollPane(JScrollPane scrollPane) {
        scrollPane.setBorder(BorderFactory.createLineBorder(HudStyle.BORDER, UIUtil.scaleForGUI(1)));
        scrollPane.setBackground(HudStyle.SURFACE_DEEP);
        scrollPane.getViewport().setBackground(HudStyle.SURFACE_DEEP);
        int barWidth = UIUtil.scaleForGUI(SCROLLBAR_WIDTH);
        scrollPane.getVerticalScrollBar().setUI(new HudScrollBarUI());
        scrollPane.getVerticalScrollBar().setPreferredSize(new Dimension(barWidth, 0));
        scrollPane.getVerticalScrollBar().setUnitIncrement(UIUtil.scaleForGUI(24));
        scrollPane.getHorizontalScrollBar().setUI(new HudScrollBarUI());
        scrollPane.getHorizontalScrollBar().setPreferredSize(new Dimension(0, barWidth));
    }

    /**
     * Gives a drop-down list the heads-up-display look.
     *
     * @param comboBox the list
     * @param textOf   gives the text for an entry
     * @param <T>      the type of the entries
     */
    public static <T> void styleComboBox(JComboBox<T> comboBox, Function<T, String> textOf) {
        comboBox.setBackground(HudStyle.SURFACE_DEEP);
        comboBox.setForeground(HudStyle.TEXT);
        comboBox.setFont(HudStyle.hudFont(Font.PLAIN, 0.92f, 0.0f));
        comboBox.setBorder(BorderFactory.createLineBorder(HudStyle.BORDER, UIUtil.scaleForGUI(1)));
        comboBox.putClientProperty(FlatClientProperties.STYLE, Map.of("buttonBackground", HudStyle.SURFACE,
              "buttonArrowColor", HudStyle.TEXT_MUTED, "buttonHoverArrowColor", HudStyle.ACCENT));
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        comboBox.setRenderer((list, entry, index, isSelected, hasFocus) -> {
            Component row = renderer.getListCellRendererComponent(list, textOf.apply(entry), index, isSelected,
                  hasFocus);
            row.setBackground(isSelected ? HudStyle.SURFACE_HIGHLIGHT : HudStyle.SURFACE_DEEP);
            row.setForeground(HudStyle.TEXT);
            renderer.setBorder(padding(3, 8, 3, 8));
            return row;
        });
    }

    /**
     * Gives a text field the heads-up-display look.
     *
     * @param field the text field
     * @param hint  the text shown while the field is empty
     */
    public static void styleTextField(JTextField field, String hint) {
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, hint);
        field.putClientProperty(FlatClientProperties.STYLE, Map.of("placeholderForeground", HudStyle.TEXT_FAINT));
        field.setBackground(HudStyle.SURFACE_DEEP);
        field.setForeground(HudStyle.TEXT);
        field.setCaretColor(HudStyle.ACCENT);
        field.setFont(HudStyle.hudFont(Font.PLAIN, 0.92f, 0.0f));
        field.setBorder(BorderFactory.createCompoundBorder(
              BorderFactory.createLineBorder(HudStyle.BORDER, UIUtil.scaleForGUI(1)), padding(4, 8, 4, 8)));
    }

    /**
     * Gives a tree the heads-up-display look.
     *
     * @param tree the tree
     */
    public static void styleTree(JTree tree) {
        tree.putClientProperty(FlatClientProperties.STYLE, Map.of(
              "selectionBackground", HudStyle.SURFACE_HIGHLIGHT, "selectionForeground", HudStyle.ACCENT_BRIGHT,
              "selectionInactiveBackground", HudStyle.SURFACE_HIGHLIGHT,
              "selectionInactiveForeground", HudStyle.ACCENT_BRIGHT,
              "icon.expandedColor", HudStyle.TEXT_MUTED, "icon.collapsedColor", HudStyle.TEXT_MUTED));
        tree.setBackground(HudStyle.SURFACE_DEEP);
        tree.setFont(HudStyle.hudFont(Font.PLAIN, 0.92f, 0.0f));
        tree.setRowHeight(UIUtil.scaleForGUI(24));
        DefaultTreeCellRenderer renderer = new DefaultTreeCellRenderer();
        renderer.setTextNonSelectionColor(HudStyle.TEXT_MUTED);
        renderer.setTextSelectionColor(HudStyle.ACCENT_BRIGHT);
        renderer.setBackgroundNonSelectionColor(HudStyle.SURFACE_DEEP);
        renderer.setBackgroundSelectionColor(HudStyle.SURFACE_HIGHLIGHT);
        renderer.setLeafIcon(null);
        renderer.setOpenIcon(null);
        renderer.setClosedIcon(null);
        tree.setCellRenderer(renderer);
    }

    /**
     * @param component a component on the screen the window belongs to
     * @param width     the width, before GUI scaling
     * @param height    the height, before GUI scaling
     *
     * @return the scaled size, but small enough to fit the screen
     */
    public static Dimension sizeWithinScreen(Component component, int width, int height) {
        Dimension screen = UIUtil.getScaledScreenSize(component);
        Dimension size = UIUtil.scaleForGUI(width, height);
        return new Dimension(Math.min(size.width, (screen.width * 9) / 10),
              Math.min(size.height, (screen.height * 8) / 10));
    }
}
