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
package megamek.client.ui.dialogs.iconChooser;

import java.awt.Component;
import java.awt.Font;
import java.awt.Image;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JList;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;

import jakarta.annotation.Nullable;
import megamek.client.ui.hud.HudStyle;
import megamek.client.ui.util.UIUtil;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.icons.portrait.PortraitRecipe;

/**
 * A grid of small pictures that shows the person being built with each choice for one part, for example with every
 * hairstyle. The pictures are built in the background and appear one after the other.
 */
class PortraitOptionList extends JList<PortraitOptionList.Option> {
    private static final int THUMBNAIL_WIDTH = 96;
    private static final int THUMBNAIL_HEIGHT = 120;
    private static final int CELL_PADDING = 4;

    /**
     * One choice in the grid.
     *
     * @param recipe the whole portrait to show for this choice
     * @param label  the text under the picture, which may be empty
     * @param result the portrait the player gets with a click
     * @param isWorn {@code true} to highlight the choice as one of several that are made now
     */
    record Option(PortraitRecipe recipe, String label, PortraitRecipe result, boolean isWorn) {
        /** A choice that gives the portrait it shows. */
        Option(PortraitRecipe recipe, String label) {
            this(recipe, label, recipe, false);
        }
    }

    /** A finished thumbnail on its way from the background to the grid. */
    private record Thumbnail(int index, ImageIcon icon) {}

    private final DefaultListModel<Option> options = new DefaultListModel<>();
    private final List<ImageIcon> thumbnails = new ArrayList<>();
    private SwingWorker<Void, Thumbnail> thumbnailWorker;
    private boolean isUpdating = false;

    /**
     * @param name     the component name
     * @param onChosen what to do with the portrait the player picks
     */
    PortraitOptionList(String name, Consumer<PortraitRecipe> onChosen) {
        setName(name);
        setModel(options);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setLayoutOrientation(JList.HORIZONTAL_WRAP);
        setVisibleRowCount(-1);
        setBackground(HudStyle.SURFACE_DEEP);
        setFont(HudStyle.hudFont(Font.PLAIN, 0.88f, 0.0f));
        setCellRenderer(new OptionRenderer());
        setFixedCellWidth(UIUtil.scaleForGUI(THUMBNAIL_WIDTH + (2 * CELL_PADDING)));
        addComponentListener(new ComponentAdapter() {
            private int lastWidth = 0;

            @Override
            public void componentResized(ComponentEvent event) {
                if (getWidth() != lastWidth) {
                    boolean isFirstLayout = lastWidth == 0;
                    lastWidth = getWidth();
                    // Swing keeps the old number of columns until the next painting; this makes it count them again now
                    PortraitOptionList.this.firePropertyChange("fixedCellWidth", 0, getFixedCellWidth());
                    revalidate();
                    if (isFirstLayout) {
                        scrollToSelection();
                    }
                }
            }
        });
        addListSelectionListener(event -> {
            Option option = getSelectedValue();
            if (!isUpdating && !event.getValueIsAdjusting() && (option != null)) {
                onChosen.accept(option.result());
            }
        });
    }

    /**
     * Shows a new set of choices.
     *
     * @param newOptions the choices, in display order
     * @param current    the portrait as it is now; its choice is highlighted
     */
    void showOptions(List<Option> newOptions, PortraitRecipe current) {
        stopDrawing();
        isUpdating = true;
        options.clear();
        thumbnails.clear();
        for (Option option : newOptions) {
            options.addElement(option);
            thumbnails.add(null);
        }
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).result().equals(current)) {
                setSelectedIndex(i);
            }
        }
        scrollToSelection();
        isUpdating = false;
        thumbnailWorker = new ThumbnailWorker(newOptions);
        thumbnailWorker.execute();
    }

    /** Brings the current choice into view. Before the window is laid out there is no telling where that is. */
    private void scrollToSelection() {
        if ((getWidth() > 0) && !isSelectionEmpty()) {
            ensureIndexIsVisible(getSelectedIndex());
        }
    }

    /** Stops building pictures, for when the grid is about to change or close. */
    void stopDrawing() {
        if (thumbnailWorker != null) {
            thumbnailWorker.cancel(false);
        }
    }

    private class ThumbnailWorker extends SwingWorker<Void, Thumbnail> {
        private final List<Option> work;
        private final int width = UIUtil.scaleForGUI(THUMBNAIL_WIDTH);
        private final int height = UIUtil.scaleForGUI(THUMBNAIL_HEIGHT);

        ThumbnailWorker(List<Option> work) {
            this.work = work;
        }

        @Override
        protected @Nullable Void doInBackground() {
            for (int i = 0; (i < work.size()) && !isCancelled(); i++) {
                BufferedImage image = BuiltPortraits.buildImage(work.get(i).recipe());
                if (image != null) {
                    ImageIcon icon = new ImageIcon(image.getScaledInstance(width, height, Image.SCALE_SMOOTH));
                    publish(new Thumbnail(i, icon));
                }
            }
            return null;
        }

        @Override
        protected void process(List<Thumbnail> finished) {
            // a worker that had just finished can no longer be cancelled, but its pictures belong to the old choices
            if (isCancelled() || (thumbnailWorker != this)) {
                return;
            }
            for (Thumbnail thumbnail : finished) {
                thumbnails.set(thumbnail.index(), thumbnail.icon());
            }
            repaint();
        }
    }

    private class OptionRenderer extends DefaultListCellRenderer {
        private final ImageIcon placeholder = new ImageIcon(new BufferedImage(UIUtil.scaleForGUI(THUMBNAIL_WIDTH),
              UIUtil.scaleForGUI(THUMBNAIL_HEIGHT), BufferedImage.TYPE_INT_ARGB));

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
              boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            Option option = (Option) value;
            boolean isHighlighted = isSelected || option.isWorn();
            ImageIcon thumbnail = (index < thumbnails.size()) ? thumbnails.get(index) : null;
            // an empty text would leave the cells of an unlabelled grid without a fixed height
            setText(option.label().isEmpty() ? null : option.label());
            setIcon((thumbnail == null) ? placeholder : thumbnail);
            setHorizontalAlignment(SwingConstants.CENTER);
            setHorizontalTextPosition(SwingConstants.CENTER);
            setVerticalTextPosition(SwingConstants.BOTTOM);
            setBackground(isHighlighted ? HudStyle.SURFACE_HIGHLIGHT : HudStyle.SURFACE_DEEP);
            setForeground(isHighlighted ? HudStyle.TEXT : HudStyle.TEXT_MUTED);
            int padding = UIUtil.scaleForGUI(CELL_PADDING);
            setBorder(isHighlighted
                  ? BorderFactory.createLineBorder(HudStyle.ACCENT, padding)
                  : BorderFactory.createEmptyBorder(padding, padding, padding, padding));
            return this;
        }
    }
}
