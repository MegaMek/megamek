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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.UIManager;

import jakarta.annotation.Nullable;
import megamek.client.ui.scenarioEditor.ForcesPanel.ColorSwatch;
import megamek.client.ui.util.UIUtil;
import megamek.common.scenario.editor.HexPosition;
import megamek.common.scenario.editor.ScenarioFaction;
import megamek.common.scenario.editor.ScenarioObjective;
import megamek.common.scenario.editor.ScenarioObjective.Scheme;
import megamek.common.scenario.editor.ScenarioUnit;
import megamek.logging.MMLogger;

/**
 * Step 5, how it is won: the objective flags of the Objectives rules. A flag belongs to the side it is listed under.
 * Pick a flag and click a hex to stand it there; the hexes that count as holding it are shaded. The units are drawn
 * too, so the author can judge the distances.
 */
final class VictoryPanel extends JPanel implements StepPanel, ScenarioMapPanel.Listener {

    private static final MMLogger LOGGER = MMLogger.create(VictoryPanel.class);
    private static final int MAX_VICTORY_POINTS = 99;
    private static final int SWATCH_SIZE = 12;
    private static final List<String> KEPT_KEYS = List.of("victory", "end", "victoryLevels",
          "startingVictoryPoints", "scanTargets");

    private final EditorSession session;
    private final ScenarioMapPanel mapPanel = new ScenarioMapPanel();
    private final DefaultListModel<ScenarioObjective> flagsModel = new DefaultListModel<>();
    private final JList<ScenarioObjective> flagsList = new JList<>(flagsModel);
    private final JComboBox<ScenarioFaction> ownerCombo = new JComboBox<>();
    private final JButton addButton = new JButton(Messages.getString("ScenarioEditor.victory.add"));
    private final JButton removeButton = new JButton(Messages.getString("ScenarioEditor.victory.remove"));

    private final JPanel flagForm = new JPanel();
    private final JLabel ownerLabel = new JLabel(" ");
    private final JTextField nameField = new JTextField();
    private final JTextField hexField = new JTextField(6);
    private final JLabel hexErrorLabel = new JLabel(Messages.getString("ScenarioEditor.deploy.hex.invalid"));
    private final JSpinner pointsSpinner = new JSpinner(new SpinnerNumberModel(1, 0, MAX_VICTORY_POINTS, 1));
    private final JSpinner radiusSpinner = new JSpinner(
          new SpinnerNumberModel(0, 0, ScenarioObjective.MAX_CONTROL_RADIUS, 1));
    private final JComboBox<String> schemeCombo = new JComboBox<>(schemeChoices());
    private final JLabel unknownSchemeLabel = FormLayout.note(
          Messages.getString("ScenarioEditor.victory.scheme.unknown"));
    private final JLabel noFlagLabel = FormLayout.note(Messages.getString("ScenarioEditor.victory.noFlag"));
    private final JLabel keptLabel = FormLayout.hint("");

    private boolean isBinding = false;

    VictoryPanel(EditorSession session) {
        this.session = session;
        int gap = UIUtil.scaleForGUI(6);
        int padding = UIUtil.scaleForGUI(12);
        setLayout(new BorderLayout(gap, gap));
        setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));

        mapPanel.setListener(this);
        JPanel mapHolder = new JPanel(new BorderLayout(0, gap));
        mapHolder.add(FormLayout.hint(Messages.getString("ScenarioEditor.victory.hint")), BorderLayout.NORTH);
        mapHolder.add(mapPanel, BorderLayout.CENTER);
        mapHolder.add(keptLabel, BorderLayout.SOUTH);

        JSplitPane mapAndForm = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, mapHolder, createForm());
        mapAndForm.setResizeWeight(1.0);
        mapAndForm.setDividerLocation(UIUtil.scaleForGUI(560));
        JSplitPane all = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, createFlagsPanel(gap), mapAndForm);
        all.setDividerLocation(UIUtil.scaleForGUI(230));
        add(all, BorderLayout.CENTER);
    }

    private JPanel createFlagsPanel(int gap) {
        flagsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        flagsList.setCellRenderer(new FlagRenderer());
        flagsList.setToolTipText(Messages.getString("ScenarioEditor.victory.flags.tooltip"));
        flagsList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !isBinding) {
                showFlag();
            }
        });
        ownerCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                  boolean isSelected, boolean hasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, hasFocus);
                if (value instanceof ScenarioFaction side) {
                    setIcon(new ColorSwatch(session.colorOf(side), UIUtil.scaleForGUI(SWATCH_SIZE)));
                }
                return this;
            }
        });
        String ownerTooltip = Messages.getString("ScenarioEditor.victory.owner.tooltip");
        JLabel ownerHeading = new JLabel(Messages.getString("ScenarioEditor.victory.owner"));
        ownerHeading.setLabelFor(ownerCombo);
        ownerHeading.setToolTipText(ownerTooltip);
        FormLayout.setTooltip(ownerCombo, ownerTooltip);
        addButton.addActionListener(event -> addFlag());
        removeButton.addActionListener(event -> removeFlag());

        JPanel buttons = new JPanel(new GridLayout(1, 2, gap, 0));
        buttons.add(addButton);
        buttons.add(removeButton);
        JPanel bottom = new JPanel(new GridLayout(3, 1, 0, gap));
        bottom.add(ownerHeading);
        bottom.add(ownerCombo);
        bottom.add(buttons);

        JLabel heading = new JLabel(Messages.getString("ScenarioEditor.victory.flags"));
        heading.setToolTipText(Messages.getString("ScenarioEditor.victory.flags.tooltip"));
        JPanel panel = new JPanel(new BorderLayout(0, gap));
        panel.add(heading, BorderLayout.NORTH);
        panel.add(new JScrollPane(flagsList), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel createForm() {
        hexErrorLabel.setForeground(UIManager.getColor("Component.error.focusedBorderColor"));
        hexErrorLabel.setVisible(false);

        FormLayout form = new FormLayout(flagForm);
        form.addHeading(Messages.getString("ScenarioEditor.victory.heading"));
        form.addWide(ownerLabel);
        form.addRow(Messages.getString("ScenarioEditor.victory.name"), nameField,
              Messages.getString("ScenarioEditor.victory.name.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.deploy.hex"), hexField,
              Messages.getString("ScenarioEditor.victory.hex.tooltip"));
        form.addWide(hexErrorLabel);
        form.addRow(Messages.getString("ScenarioEditor.victory.points"), pointsSpinner,
              Messages.getString("ScenarioEditor.victory.points.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.victory.radius"), radiusSpinner,
              Messages.getString("ScenarioEditor.victory.radius.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.victory.scheme"), schemeCombo,
              Messages.getString("ScenarioEditor.victory.scheme.tooltip"));
        form.addWide(unknownSchemeLabel);
        form.addNote(Messages.getString("ScenarioEditor.victory.keptKeys"));
        form.finish();

        FormLayout.onTextChange(nameField, () -> edit(flag -> flag.setName(nameField.getText())));
        FormLayout.onTextChange(hexField, () -> edit(this::writeHex));
        pointsSpinner.addChangeListener(event -> edit(flag -> flag.setVictoryPoints(
              (Integer) pointsSpinner.getValue())));
        radiusSpinner.addChangeListener(event -> edit(flag -> flag.setControlRadius(
              (Integer) radiusSpinner.getValue())));
        schemeCombo.addActionListener(event -> edit(flag -> {
            flag.setScheme(Scheme.values()[schemeCombo.getSelectedIndex()]);
            unknownSchemeLabel.setVisible(false);
        }));

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(noFlagLabel, BorderLayout.NORTH);
        panel.add(new JScrollPane(flagForm), BorderLayout.CENTER);
        return panel;
    }

    // region Showing

    @Override
    public void refresh() {
        showFlags(flagsList.getSelectedValue());
        mapPanel.setMessage(session.boardMessage());
        mapPanel.setBoard(session.boardPreview());
        StringBuilder kept = new StringBuilder(Messages.getString("ScenarioEditor.victory.kept"));
        boolean hasKeptKeys = false;
        for (String key : KEPT_KEYS) {
            int size = session.document().sectionSize(key);
            if (size > 0) {
                hasKeptKeys = true;
                kept.append("  ").append(Messages.getString("ScenarioEditor.kept.line", key, size));
            }
        }
        keptLabel.setText(hasKeptKeys ? kept.toString() : " ");
    }

    private void showFlags(@Nullable ScenarioObjective toSelect) {
        List<ScenarioFaction> sides = session.document().getFactions();
        isBinding = true;
        try {
            Object selectedOwner = ownerCombo.getSelectedItem();
            ownerCombo.setModel(new DefaultComboBoxModel<>(sides.toArray(new ScenarioFaction[0])));
            if ((selectedOwner != null) && sides.contains(selectedOwner)) {
                ownerCombo.setSelectedItem(selectedOwner);
            }
            addButton.setEnabled(!sides.isEmpty());
            flagsModel.clear();
            for (ScenarioFaction side : sides) {
                flagsModel.addAll(side.getObjectives());
            }
            if ((toSelect != null) && flagsModel.contains(toSelect)) {
                flagsList.setSelectedValue(toSelect, true);
            } else if (!flagsModel.isEmpty()) {
                flagsList.setSelectedIndex(0);
            }
        } finally {
            isBinding = false;
        }
        showFlag();
    }

    private void showFlag() {
        ScenarioObjective flag = flagsList.getSelectedValue();
        boolean hasFlag = flag != null;
        removeButton.setEnabled(hasFlag);
        noFlagLabel.setVisible(!hasFlag);
        flagForm.setVisible(hasFlag);
        if (hasFlag) {
            isBinding = true;
            try {
                ScenarioFaction owner = ownerOf(flag);
                ownerLabel.setText((owner == null) ? " "
                      : Messages.getString("ScenarioEditor.victory.ownedBy", owner.getName()));
                ownerLabel.setIcon((owner == null) ? null
                      : new ColorSwatch(session.colorOf(owner), UIUtil.scaleForGUI(SWATCH_SIZE)));
                if (!nameField.getText().trim().equals(flag.getName())) {
                    nameField.setText(flag.getName());
                }
                HexPosition position = flag.getPosition();
                String hexText = (position == null) ? "" : position.hexNumber();
                if (!hexField.getText().trim().equals(hexText)) {
                    hexField.setText(hexText);
                }
                hexErrorLabel.setVisible(false);
                pointsSpinner.setValue(Math.clamp(flag.getVictoryPoints(), 0, MAX_VICTORY_POINTS));
                radiusSpinner.setValue(Math.clamp(flag.getControlRadius(), 0, ScenarioObjective.MAX_CONTROL_RADIUS));
                Scheme scheme = flag.getScheme();
                schemeCombo.setSelectedIndex((scheme == null) ? 0 : scheme.ordinal());
                unknownSchemeLabel.setVisible(scheme == null);
            } finally {
                isBinding = false;
            }
        }
        showMap();
    }

    private void showMap() {
        List<ScenarioMapPanel.Marker> markers = new ArrayList<>();
        for (ScenarioFaction side : session.document().getFactions()) {
            for (ScenarioUnit unit : side.getUnits()) {
                HexPosition position = unit.getPosition();
                if (position != null) {
                    markers.add(new ScenarioMapPanel.Marker(unit, position, session.colorOf(side),
                          EditorSession.markerLabel(unit), null, false, 0));
                }
            }
        }
        for (ScenarioFaction side : session.document().getFactions()) {
            for (ScenarioObjective flag : side.getObjectives()) {
                HexPosition position = flag.getPosition();
                if (position != null) {
                    markers.add(new ScenarioMapPanel.Marker(flag, position, session.colorOf(side),
                          String.valueOf(flag.getVictoryPoints()), null, true, flag.getControlRadius()));
                }
            }
        }
        mapPanel.setMarkers(markers);
        mapPanel.setSelectedKey(flagsList.getSelectedValue());
        flagsList.repaint();
    }

    @Nullable
    private ScenarioFaction ownerOf(ScenarioObjective flag) {
        for (ScenarioFaction side : session.document().getFactions()) {
            if (side.getObjectives().contains(flag)) {
                return side;
            }
        }
        return null;
    }

    // endregion

    // region Editing

    private interface FlagEdit {
        void apply(ScenarioObjective flag);
    }

    private void edit(FlagEdit change) {
        ScenarioObjective flag = flagsList.getSelectedValue();
        if (isBinding || (flag == null)) {
            return;
        }
        change.apply(flag);
        showMap();
        session.changed();
    }

    /** A typo or an empty field leaves the file alone and says so: a flag with no hex does not load. */
    private void writeHex(ScenarioObjective flag) {
        HexPosition position = HexPosition.parse(hexField.getText().trim());
        hexErrorLabel.setVisible(position == null);
        if (position != null) {
            flag.setPosition(position);
        }
    }

    private void addFlag() {
        if (!(ownerCombo.getSelectedItem() instanceof ScenarioFaction owner)) {
            return;
        }
        ScenarioObjective flag = owner.addObjective(Messages.getString("ScenarioEditor.victory.newFlag",
              flagsModel.size() + 1));
        LOGGER.debug("[ScenarioEditor] Added objective {} for {}", flag.getName(), owner.getName());
        showFlags(flag);
        session.changed();
    }

    private void removeFlag() {
        ScenarioObjective flag = flagsList.getSelectedValue();
        ScenarioFaction owner = (flag == null) ? null : ownerOf(flag);
        if (owner == null) {
            return;
        }
        owner.removeObjective(flag);
        LOGGER.debug("[ScenarioEditor] Removed objective {} of {}", flag.getName(), owner.getName());
        showFlags(null);
        session.changed();
    }

    private void moveFlag(ScenarioObjective flag, HexPosition hex) {
        flag.setPosition(hex);
        LOGGER.debug("[ScenarioEditor] Objective {} stands on hex {}", flag.getName(), hex.hexNumber());
        session.changed();
        flagsList.setSelectedValue(flag, true);
        showFlag();
    }

    @Override
    public void hexClicked(HexPosition hex) {
        ScenarioObjective flag = flagsList.getSelectedValue();
        if (flag != null) {
            moveFlag(flag, hex);
        }
    }

    @Override
    public void markerClicked(Object key) {
        if (key instanceof ScenarioObjective flag) {
            flagsList.setSelectedValue(flag, true);
        } else if ((key instanceof ScenarioUnit unit) && (unit.getPosition() != null)
              && (flagsList.getSelectedValue() != null)) {
            // a flag may stand in a hex a unit starts in
            moveFlag(flagsList.getSelectedValue(), unit.getPosition());
        }
    }

    @Override
    public void markerMoved(Object key, HexPosition hex) {
        if (key instanceof ScenarioObjective flag) {
            moveFlag(flag, hex);
        }
    }

    // endregion

    /** The schemes in enum order, so the index is the scheme. */
    private static String[] schemeChoices() {
        Scheme[] schemes = Scheme.values();
        String[] choices = new String[schemes.length];
        for (Scheme scheme : schemes) {
            choices[scheme.ordinal()] = Messages.getString("ScenarioEditor.victory.scheme." + scheme.name());
        }
        return choices;
    }

    /** Shows a flag with its owner's colour, its name, its hex and what it is worth. */
    private final class FlagRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
              boolean hasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, hasFocus);
            if (value instanceof ScenarioObjective flag) {
                ScenarioFaction owner = ownerOf(flag);
                HexPosition position = flag.getPosition();
                String place = (position == null) ? Messages.getString("ScenarioEditor.start.notPlaced")
                      : Messages.getString("ScenarioEditor.start.hex", position.hexNumber());
                String name = flag.getName().isBlank() ? Messages.getString("ScenarioEditor.unnamed")
                      : flag.getName();
                setText("<html>" + name + "<br><small>" + Messages.getString("ScenarioEditor.victory.flagLine",
                      place, flag.getVictoryPoints()) + "</small></html>");
                setIcon((owner == null) ? null
                      : new ColorSwatch(session.colorOf(owner), UIUtil.scaleForGUI(SWATCH_SIZE)));
            }
            return this;
        }
    }
}
