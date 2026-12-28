/*
 * Copyright (C) 2020-2026 The MegaMek Team. All Rights Reserved.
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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.client.ui.hud.Hud;
import megamek.client.ui.hud.HudCheckBox;
import megamek.client.ui.hud.HudStyle;
import megamek.client.ui.panels.abstractPanels.abstractIconChooserPanel;
import megamek.client.ui.tileset.MMStaticDirectoryManager;
import megamek.client.ui.trees.PortraitChooserTree;
import megamek.client.ui.util.UIUtil;
import megamek.common.icons.AbstractIcon;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.util.fileUtils.AbstractDirectory;

/**
 * PortraitChooser is an implementation of AbstractIconChooser that is used to select a Portrait from the Portrait
 * Directory.
 *
 * @see abstractIconChooserPanel
 */
public class PortraitChooserPanel extends abstractIconChooserPanel {
    private static final int THUMBNAIL_SIZE = 120;
    private static final int CELL_WIDTH = 126;
    private static final int CELL_HEIGHT = 150;
    private static final int TREE_WIDTH = 230;

    //region Constructors
    public PortraitChooserPanel(final JFrame frame, final AbstractIcon icon) {
        super(frame, "PortraitChooser", new PortraitChooserTree(), icon);
    }
    //endregion Constructors

    //region Initialization
    @Override
    protected JPanel searchPanel() {
        final JTextField searchField = new JTextField(24);
        searchField.setName("searchField");
        searchField.setToolTipText(Messages.getString("PortraitChoiceDialog.search.toolTipText"));
        Hud.styleTextField(searchField, Messages.getString("PortraitChoiceDialog.search.hint"));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void changedUpdate(final DocumentEvent event) {
                updateSearch(searchField.getText());
            }

            @Override
            public void insertUpdate(final DocumentEvent event) {
                updateSearch(searchField.getText());
            }

            @Override
            public void removeUpdate(final DocumentEvent event) {
                updateSearch(searchField.getText());
            }
        });

        final HudCheckBox includeSubdirectories = new HudCheckBox(
              Messages.getString("PortraitChoiceDialog.includeSubdirectories.text"),
              Messages.getString("PortraitChoiceDialog.includeSubdirectories.toolTipText"));
        includeSubdirectories.setName("chkIncludeSubdirectories");
        includeSubdirectories.setSelected(true);
        includeSubdirectories.addActionListener(event -> updateSearch(searchField.getText()));
        setChkIncludeSubdirectories(includeSubdirectories);

        final JPanel searchRow = Hud.transparentPanel(new BorderLayout(UIUtil.scaleForGUI(16), 0));
        searchRow.add(searchField, BorderLayout.CENTER);
        searchRow.add(includeSubdirectories, BorderLayout.LINE_END);
        return Hud.commandBar(Messages.getString("PortraitBuilderDialog.eyebrow"),
              Messages.getString("PortraitChoiceDialog.select_portrait"),
              Messages.getString("PortraitChoiceDialog.subtitle"), searchRow);
    }

    /** Gives the panel its look before the player's saved divider position is applied. */
    @Override
    protected void finalizeInitialization() throws Exception {
        setPreferredSize(Hud.sizeWithinScreen(this, 980, 680));

        getImageList().setCellRenderer(new PortraitRenderer());
        getImageList().setBackground(HudStyle.SURFACE_DEEP);
        getImageList().setFixedCellWidth(UIUtil.scaleForGUI(CELL_WIDTH));
        getImageList().setFixedCellHeight(UIUtil.scaleForGUI(CELL_HEIGHT));
        Hud.styleScrollPane((JScrollPane) getSplitPane().getRightComponent());
        styleTree();

        final int margin = UIUtil.scaleForGUI(16);
        getSplitPane().setBorder(BorderFactory.createEmptyBorder(UIUtil.scaleForGUI(12), margin, margin, margin));
        getSplitPane().setBackground(HudStyle.GROUND);
        getSplitPane().setDividerSize(UIUtil.scaleForGUI(12));
        getSplitPane().setResizeWeight(0);
        getSplitPane().setDividerLocation(UIUtil.scaleForGUI(TREE_WIDTH));
        super.finalizeInitialization();
    }

    private void styleTree() {
        final JScrollPane scrollPane = (JScrollPane) getSplitPane().getLeftComponent();
        scrollPane.setMinimumSize(UIUtil.scaleForGUI(120, 100));
        Hud.styleScrollPane(scrollPane);
        Hud.styleTree(getTreeCategories());
    }
    //endregion Initialization

    @Override
    protected @Nullable AbstractDirectory getDirectory() {
        return MMStaticDirectoryManager.getPortraits();
    }

    @Override
    protected Portrait createIcon(String category, final String filename) {
        return new Portrait(category, filename);
    }

    @Override
    public @Nullable Portrait getSelectedItem() {
        final AbstractIcon icon = super.getSelectedItem();
        if (icon instanceof Portrait portrait) {
            return portrait;
        }
        // A built portrait is not in any folder, so it is never in the list. It stays until another one is picked.
        final boolean isOriginalBuilt = (getOriginalIcon() instanceof Portrait original)
              && (BuiltPortraits.getRecipe(original.getCategory(), original.getFilename()) != null);
        return isOriginalBuilt ? (Portrait) getOriginalIcon() : null;
    }

    @Override
    public void refreshDirectory() {
        MMStaticDirectoryManager.refreshPortraitDirectory();
        final int dividerLocation = getSplitPane().getDividerLocation();
        refreshDirectory(new PortraitChooserTree());
        styleTree();
        getSplitPane().setDividerLocation(dividerLocation);
    }

    /**
     * @param icon the portrait
     *
     * @return its file name without the file type
     */
    static String nameOf(final AbstractIcon icon) {
        final String filename = icon.getFilename();
        final int typeStart = filename.lastIndexOf('.');
        return (typeStart > 0) ? filename.substring(0, typeStart) : filename;
    }

    /** Draws a portrait with its name below it. */
    private static class PortraitRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
              final boolean isSelected, final boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            final AbstractIcon portrait = (AbstractIcon) value;
            setText(nameOf(portrait));
            setIcon(portrait.getImageIcon(UIUtil.scaleForGUI(THUMBNAIL_SIZE)));
            setToolTipText(portrait.getCategory() + portrait.getFilename());
            setFont(HudStyle.hudFont(Font.PLAIN, 0.88f, 0.0f));
            setHorizontalAlignment(SwingConstants.CENTER);
            setHorizontalTextPosition(SwingConstants.CENTER);
            setVerticalTextPosition(SwingConstants.BOTTOM);
            setBackground(isSelected ? HudStyle.SURFACE_HIGHLIGHT : HudStyle.SURFACE_DEEP);
            setForeground(isSelected ? HudStyle.TEXT : HudStyle.TEXT_MUTED);
            final int frame = UIUtil.scaleForGUI(3);
            setBorder(isSelected ? BorderFactory.createLineBorder(HudStyle.ACCENT, frame)
                  : BorderFactory.createEmptyBorder(frame, frame, frame, frame));
            return this;
        }
    }
}
