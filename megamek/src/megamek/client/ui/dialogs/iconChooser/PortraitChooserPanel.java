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
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeSelectionEvent;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.client.ui.hud.Hud;
import megamek.client.ui.hud.HudButton;
import megamek.client.ui.hud.HudCheckBox;
import megamek.client.ui.hud.HudSegmentedControl;
import megamek.client.ui.hud.HudStyle;
import megamek.client.ui.panels.abstractPanels.abstractIconChooserPanel;
import megamek.client.ui.tileset.MMStaticDirectoryManager;
import megamek.client.ui.trees.PortraitChooserTree;
import megamek.client.ui.util.UIUtil;
import megamek.common.icons.AbstractIcon;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.icons.portrait.PortraitSubject;
import megamek.common.util.fileUtils.AbstractDirectory;

/**
 * Lets the player choose a portrait: built from parts, which is how it opens, or one of the finished pictures from the
 * portrait folders on the left.
 *
 * @see abstractIconChooserPanel
 */
public class PortraitChooserPanel extends abstractIconChooserPanel {
    private static final int THUMBNAIL_SIZE = 120;
    private static final int CELL_WIDTH = 126;
    private static final int CELL_HEIGHT = 150;
    private static final int SOURCE_WIDTH = 230;
    private static final int GAP = 8;
    private static final String BUILDER = "builder";
    private static final String PICTURES = "pictures";

    /** Builds portraits from parts, or is {@code null} if the parts are not installed. */
    private final @Nullable PortraitBuilderPanel builder;
    private boolean isBuilding = false;

    private final CardLayout workLayout = new CardLayout();
    private final JPanel workArea = Hud.transparentPanel(workLayout);
    private final JPanel sources = Hud.transparentPanel(new BorderLayout(0, UIUtil.scaleForGUI(GAP)));
    private final JTextField searchField = new JTextField();
    private final JLabel summary = new JLabel();
    private HudSegmentedControl<Boolean> buildChoice;

    //region Constructors
    public PortraitChooserPanel(final JFrame frame, final @Nullable AbstractIcon icon) {
        this(frame, icon, null, false, false);
    }

    /**
     * @param frame      the frame this panel's window belongs to
     * @param icon       the person's portrait now; a built one can be changed, for others a new face is rolled
     * @param subject    what is known about the person, which a rolled face suits, or {@code null} for anyone
     * @param isAgeFixed {@code true} if a built portrait always shows the subject's age
     * @param hasOnlyOwnImplants {@code true} if a built portrait can only show the kinds of implants the subject has,
     *                           {@code false} if the player can choose any
     */
    public PortraitChooserPanel(final JFrame frame, final @Nullable AbstractIcon icon,
          final @Nullable PortraitSubject subject, final boolean isAgeFixed, final boolean hasOnlyOwnImplants) {
        super(frame, "PortraitChooser", new PortraitChooserTree(), icon, false);
        builder = BuiltPortraits.isAvailable()
              ? new PortraitBuilderPanel((icon instanceof Portrait portrait) ? portrait : null, subject, isAgeFixed,
              hasOnlyOwnImplants)
              : null;
        initialize();
        if (builder == null) {
            setSelection(icon);
        } else {
            showBuilder();
        }
        updateSummary();
    }
    //endregion Constructors

    //region Initialization
    @Override
    protected JPanel searchPanel() {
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

        return Hud.commandBar(Messages.getString("PortraitBuilder.eyebrow"),
              Messages.getString("PortraitChoiceDialog.select_portrait"),
              Messages.getString("PortraitChoiceDialog.subtitle"), null);
    }

    /** Gives the panel its look before the player's saved divider position is applied. */
    @Override
    protected void finalizeInitialization() throws Exception {
        setPreferredSize(Hud.sizeWithinScreen(this, 1220, 700));

        getImageList().setCellRenderer(new PortraitRenderer());
        getImageList().setBackground(HudStyle.SURFACE_DEEP);
        getImageList().setFixedCellWidth(UIUtil.scaleForGUI(CELL_WIDTH));
        getImageList().setFixedCellHeight(UIUtil.scaleForGUI(CELL_HEIGHT));
        final JScrollPane pictures = (JScrollPane) getSplitPane().getRightComponent();
        Hud.styleScrollPane(pictures);
        workArea.add(pictures, PICTURES);
        if (builder != null) {
            workArea.add(builder, BUILDER);
            builder.setSummaryListener(this::updateSummary);
        }
        getImageList().addListSelectionListener(event -> updateSummary());

        fillSources();
        placeTree();
        getSplitPane().setRightComponent(workArea);

        final int margin = UIUtil.scaleForGUI(16);
        getSplitPane().setBorder(BorderFactory.createEmptyBorder(UIUtil.scaleForGUI(12), margin, margin, margin));
        getSplitPane().setBackground(HudStyle.GROUND);
        getSplitPane().setDividerSize(UIUtil.scaleForGUI(12));
        getSplitPane().setResizeWeight(0);
        getSplitPane().setDividerLocation(UIUtil.scaleForGUI(SOURCE_WIDTH));
        super.finalizeInitialization();
    }

    /** Lays out what stands above and below the folders in the left column. */
    private void fillSources() {
        buildChoice = new HudSegmentedControl<>(List.of(true),
              value -> Messages.getString("PortraitChoiceDialog.build.text"), 10, value -> showBuilder());
        buildChoice.setName("buildPortrait");
        buildChoice.setSegmentEnabled(true, builder != null);
        buildChoice.setToolTipText(Messages.getString((builder == null) ? "PortraitChoiceDialog.build.unavailable"
              : "PortraitChoiceDialog.build.toolTipText"));

        final JPanel top = Hud.transparentPanel(null);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        final JComponent[] rows = { Hud.caption(Messages.getString("PortraitChoiceDialog.new.text")), buildChoice,
                                    Hud.caption(Messages.getString("PortraitChoiceDialog.pictures.text")),
                                    searchField, getChkIncludeSubdirectories() };
        for (final JComponent row : rows) {
            row.setAlignmentX(LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
            top.add(row);
            top.add(Box.createVerticalStrut(UIUtil.scaleForGUI((row == buildChoice) ? (2 * GAP) : GAP)));
        }
        sources.add(top, BorderLayout.NORTH);
        sources.add(new HudButton("btnRefresh", Messages.getString("PortraitChoiceDialog.refresh.text"),
              Messages.getString("PortraitChoiceDialog.refresh.toolTipText"), false, event -> refreshDirectory()),
              BorderLayout.SOUTH);
        sources.setMinimumSize(UIUtil.scaleForGUI(180, 100));
    }

    /** Moves the folders, which the parent class puts straight into the split pane, into the left column. */
    private void placeTree() {
        final JScrollPane scrollPane = (JScrollPane) getSplitPane().getLeftComponent();
        Hud.styleScrollPane(scrollPane);
        Hud.styleTree(getTreeCategories());
        if (sources.getLayout() instanceof BorderLayout layout) {
            final Component oldTree = layout.getLayoutComponent(BorderLayout.CENTER);
            if (oldTree != null) {
                sources.remove(oldTree);
            }
        }
        sources.add(scrollPane, BorderLayout.CENTER);
        getSplitPane().setLeftComponent(sources);
    }
    //endregion Initialization

    //region Builder or Pictures
    private void showBuilder() {
        isBuilding = true;
        // with no folder selected, a click on any folder brings up its pictures
        getTreeCategories().clearSelection();
        searchField.setText("");
        buildChoice.setSelected(true);
        workLayout.show(workArea, BUILDER);
        updateSummary();
    }

    private void showPictures() {
        isBuilding = false;
        buildChoice.setSelected(null);
        workLayout.show(workArea, PICTURES);
        updateSummary();
    }

    @Override
    public void valueChanged(final TreeSelectionEvent event) {
        // this is also called when a folder stops being selected
        if (getTreeCategories().getSelectionPath() != null) {
            super.valueChanged(event);
            showPictures();
        }
    }

    @Override
    protected void updateSearch(final String contents) {
        final boolean isSearching = contents.length() > 2;
        if (isBuilding && !isSearching) {
            return;
        }
        if (!isSearching && (getTreeCategories().getSelectionPath() == null)) {
            // a search that started from the builder has no folder to go back to, so this shows the top one
            getTreeCategories().setSelectionRow(0);
            return;
        }
        super.updateSearch(contents);
        showPictures();
    }

    /**
     * @return a label that always says what the window's main button will use
     */
    JLabel getSummary() {
        return summary;
    }

    private void updateSummary() {
        if (isBuilding && (builder != null)) {
            summary.setText(builder.getSummary());
            return;
        }
        final Portrait portrait = getSelectedItem();
        summary.setText((portrait == null) ? Messages.getString("PortraitChoiceDialog.selection.none")
              : nameOf(portrait));
    }

    /** Stops work in the background, for when the window closes. */
    void stopDrawing() {
        if (builder != null) {
            builder.stopDrawing();
        }
    }
    //endregion Builder or Pictures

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
        if (isBuilding && (builder != null)) {
            return builder.getPortrait();
        }
        return (super.getSelectedItem() instanceof Portrait portrait) ? portrait : null;
    }

    @Override
    public void refreshDirectory() {
        MMStaticDirectoryManager.refreshPortraitDirectory();
        final boolean wasBuilding = isBuilding;
        final int dividerLocation = getSplitPane().getDividerLocation();
        searchField.setText("");
        refreshDirectory(new PortraitChooserTree());
        placeTree();
        getSplitPane().setDividerLocation(dividerLocation);
        if (wasBuilding) {
            showBuilder();
        }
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
