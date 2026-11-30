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
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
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
import megamek.common.interfaces.IStartingPositions;
import megamek.common.scenario.editor.HexPosition;
import megamek.common.scenario.editor.ScenarioFaction;
import megamek.common.scenario.editor.ScenarioUnit;
import megamek.logging.MMLogger;

/**
 * Step 4, where everyone starts. The map is the workspace: pick a unit in the list, click a hex to put it there,
 * drag it to move it, turn the mouse wheel to face it. Each side's start edge is shaded. The form on the right shows
 * the same things as numbers, for typing.
 */
final class DeploymentPanel extends JPanel implements StepPanel, ScenarioMapPanel.Listener {

    private static final MMLogger LOGGER = MMLogger.create(DeploymentPanel.class);
    private static final int MAX_ROUND = 99;
    private static final int FACING_COUNT = 6;
    private static final int SWATCH_SIZE = 12;

    private final EditorSession session;
    private final ScenarioMapPanel mapPanel = new ScenarioMapPanel();
    private final DefaultListModel<ScenarioUnit> unitsModel = new DefaultListModel<>();
    private final JList<ScenarioUnit> unitsList = new JList<>(unitsModel);

    private final JPanel unitForm = new JPanel();
    private final JLabel unitLabel = new JLabel(" ");
    private final JLabel offBoardLabel = FormLayout.note(Messages.getString("ScenarioEditor.deploy.offBoard"));
    private final JTextField hexField = new JTextField(6);
    private final JLabel hexErrorLabel = new JLabel(Messages.getString("ScenarioEditor.deploy.hex.invalid"));
    private final JComboBox<String> facingCombo = new JComboBox<>(facingChoices());
    private final JSpinner roundSpinner = new JSpinner(new SpinnerNumberModel(0, 0, MAX_ROUND, 1));
    private final JButton takeOffButton = new JButton(Messages.getString("ScenarioEditor.deploy.takeOff"));
    private final JComboBox<String> edgeCombo = new JComboBox<>(edgeChoices());
    private final JLabel edgeAreaLabel = FormLayout.note(Messages.getString("ScenarioEditor.deploy.edge.area"));
    private final JLabel noUnitLabel = FormLayout.note(Messages.getString("ScenarioEditor.deploy.noUnit"));

    private boolean isBinding = false;

    DeploymentPanel(EditorSession session) {
        this.session = session;
        int gap = UIUtil.scaleForGUI(6);
        int padding = UIUtil.scaleForGUI(12);
        setLayout(new BorderLayout(gap, gap));
        setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));

        unitsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        unitsList.setCellRenderer(new UnitRenderer());
        unitsList.setToolTipText(Messages.getString("ScenarioEditor.deploy.units.tooltip"));
        unitsList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !isBinding) {
                showUnit();
            }
        });
        JLabel unitsHeading = new JLabel(Messages.getString("ScenarioEditor.deploy.units"));
        unitsHeading.setToolTipText(Messages.getString("ScenarioEditor.deploy.units.tooltip"));
        JPanel unitsPanel = new JPanel(new BorderLayout(0, gap));
        unitsPanel.add(unitsHeading, BorderLayout.NORTH);
        unitsPanel.add(new JScrollPane(unitsList), BorderLayout.CENTER);

        mapPanel.setListener(this);
        JPanel mapHolder = new JPanel(new BorderLayout(0, gap));
        mapHolder.add(FormLayout.hint(Messages.getString("ScenarioEditor.deploy.hint")), BorderLayout.NORTH);
        mapHolder.add(mapPanel, BorderLayout.CENTER);

        JSplitPane mapAndForm = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, mapHolder, createForm());
        mapAndForm.setResizeWeight(1.0);
        mapAndForm.setDividerLocation(UIUtil.scaleForGUI(560));
        JSplitPane all = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, unitsPanel, mapAndForm);
        all.setDividerLocation(UIUtil.scaleForGUI(230));
        add(all, BorderLayout.CENTER);
    }

    private JPanel createForm() {
        hexErrorLabel.setForeground(UIManager.getColor("Component.error.focusedBorderColor"));
        hexErrorLabel.setVisible(false);
        takeOffButton.setToolTipText(Messages.getString("ScenarioEditor.deploy.takeOff.tooltip"));

        FormLayout form = new FormLayout(unitForm);
        form.addHeading(Messages.getString("ScenarioEditor.deploy.heading"));
        form.addWide(unitLabel);
        form.addWide(offBoardLabel);
        form.addRow(Messages.getString("ScenarioEditor.deploy.hex"), hexField,
              Messages.getString("ScenarioEditor.deploy.hex.tooltip"));
        form.addWide(hexErrorLabel);
        form.addRow(Messages.getString("ScenarioEditor.deploy.facing"), facingCombo,
              Messages.getString("ScenarioEditor.deploy.facing.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.deploy.round"), roundSpinner,
              Messages.getString("ScenarioEditor.deploy.round.tooltip"));
        form.addWide(takeOffButton);
        form.addHeading(Messages.getString("ScenarioEditor.deploy.sideHeading"));
        form.addRow(Messages.getString("ScenarioEditor.deploy.edge"), edgeCombo,
              Messages.getString("ScenarioEditor.deploy.edge.tooltip"));
        form.addWide(edgeAreaLabel);
        form.finish();

        FormLayout.onTextChange(hexField, () -> edit(this::writeHex));
        facingCombo.addActionListener(event -> edit(unit -> {
            int index = facingCombo.getSelectedIndex();
            unit.setFacing((index <= 0) ? null : (index - 1));
        }));
        roundSpinner.addChangeListener(event -> edit(unit -> unit.setDeploymentRound(
              (Integer) roundSpinner.getValue())));
        takeOffButton.addActionListener(event -> edit(unit -> {
            unit.setPosition(null);
            hexField.setText("");
        }));
        edgeCombo.addActionListener(event -> edit(this::writeEdge));

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(noUnitLabel, BorderLayout.NORTH);
        panel.add(new JScrollPane(unitForm), BorderLayout.CENTER);
        return panel;
    }

    // region Showing

    @Override
    public void refresh() {
        ScenarioUnit selected = unitsList.getSelectedValue();
        isBinding = true;
        try {
            unitsModel.clear();
            for (ScenarioFaction side : session.document().getFactions()) {
                unitsModel.addAll(side.getUnits());
            }
            if ((selected != null) && unitsModel.contains(selected)) {
                unitsList.setSelectedValue(selected, true);
            } else {
                selectFirstUnplaced();
            }
        } finally {
            isBinding = false;
        }
        mapPanel.setMessage(session.boardMessage());
        mapPanel.setBoard(session.boardPreview());
        showUnit();
    }

    private void showUnit() {
        ScenarioUnit unit = unitsList.getSelectedValue();
        boolean hasUnit = unit != null;
        noUnitLabel.setVisible(!hasUnit);
        unitForm.setVisible(hasUnit);
        if (hasUnit) {
            isBinding = true;
            try {
                ScenarioFaction side = session.factionOf(unit);
                unitLabel.setText(EditorSession.listLabel(unit));
                unitLabel.setIcon((side == null) ? null
                      : new ColorSwatch(session.colorOf(side), UIUtil.scaleForGUI(SWATCH_SIZE)));
                boolean isOnBoard = !unit.isOffBoard();
                offBoardLabel.setVisible(!isOnBoard);
                hexField.setEnabled(isOnBoard);
                HexPosition position = unit.getPosition();
                String hexText = (position == null) ? "" : position.hexNumber();
                if (!hexField.getText().trim().equals(hexText)) {
                    hexField.setText(hexText);
                }
                hexErrorLabel.setVisible(false);
                takeOffButton.setEnabled(position != null);
                Integer facing = unit.getFacing();
                facingCombo.setSelectedIndex(((facing == null) || (facing < 0) || (facing >= FACING_COUNT))
                      ? 0 : (facing + 1));
                roundSpinner.setValue(Math.clamp(unit.getDeploymentRound(), 0, MAX_ROUND));
                boolean isEdgeEditable = (side != null) && side.isDeployEdgeEditable();
                edgeCombo.setEnabled(isEdgeEditable);
                edgeAreaLabel.setVisible((side != null) && !isEdgeEditable);
                edgeCombo.setSelectedIndex((side == null) ? 0 : edgeChoiceIndex(side.getDeployEdge()));
            } finally {
                isBinding = false;
            }
        }
        showMap();
    }

    private void showMap() {
        List<ScenarioMapPanel.Marker> markers = new ArrayList<>();
        List<ScenarioMapPanel.StartEdge> startEdges = new ArrayList<>();
        for (ScenarioFaction side : session.document().getFactions()) {
            String edge = side.getDeployEdge();
            if (edge != null) {
                startEdges.add(new ScenarioMapPanel.StartEdge(edge, session.colorOf(side), side.getName()));
            }
            for (ScenarioUnit unit : side.getUnits()) {
                HexPosition position = unit.getPosition();
                if (position != null) {
                    markers.add(new ScenarioMapPanel.Marker(unit, position, session.colorOf(side),
                          EditorSession.markerLabel(unit), unit.getFacing(), false, 0));
                }
            }
        }
        mapPanel.setStartEdges(startEdges);
        mapPanel.setMarkers(markers);
        mapPanel.setSelectedKey(unitsList.getSelectedValue());
        unitsList.repaint();
    }

    /** Selects the first unit that still needs a hex, so placing a force is click, click, click. */
    private void selectFirstUnplaced() {
        for (int index = 0; index < unitsModel.size(); index++) {
            ScenarioUnit unit = unitsModel.get(index);
            if ((unit.getPosition() == null) && !unit.isOffBoard()) {
                unitsList.setSelectedIndex(index);
                unitsList.ensureIndexIsVisible(index);
                return;
            }
        }
        if (!unitsModel.isEmpty() && (unitsList.getSelectedValue() == null)) {
            unitsList.setSelectedIndex(0);
        }
    }

    // endregion

    // region Editing

    private interface UnitEdit {
        void apply(ScenarioUnit unit);
    }

    private void edit(UnitEdit change) {
        ScenarioUnit unit = unitsList.getSelectedValue();
        if (isBinding || (unit == null)) {
            return;
        }
        change.apply(unit);
        takeOffButton.setEnabled(unit.getPosition() != null);
        showMap();
        session.changed();
    }

    /** An empty field takes the unit off the map; a typo leaves the file alone and says so. */
    private void writeHex(ScenarioUnit unit) {
        String text = hexField.getText().trim();
        if (text.isEmpty()) {
            hexErrorLabel.setVisible(false);
            unit.setPosition(null);
            return;
        }
        HexPosition position = HexPosition.parse(text);
        hexErrorLabel.setVisible(position == null);
        if (position != null) {
            unit.setPosition(position);
        }
    }

    private void writeEdge(ScenarioUnit unit) {
        ScenarioFaction side = session.factionOf(unit);
        if ((side == null) || !side.isDeployEdgeEditable()) {
            return;
        }
        side.setDeployEdge((edgeCombo.getSelectedIndex() <= 0) ? null : (String) edgeCombo.getSelectedItem());
    }

    private void place(ScenarioUnit unit, HexPosition hex) {
        if (unit.isOffBoard()) {
            LOGGER.debug("[ScenarioEditor] {} starts off the board and was not placed", unit.getId());
            return;
        }
        unit.setPosition(hex);
        LOGGER.debug("[ScenarioEditor] Placed unit {} on hex {}", unit.getId(), hex.hexNumber());
    }

    @Override
    public void hexClicked(HexPosition hex) {
        ScenarioUnit unit = unitsList.getSelectedValue();
        if (unit == null) {
            return;
        }
        boolean wasUnplaced = unit.getPosition() == null;
        place(unit, hex);
        session.changed();
        if (wasUnplaced) {
            // move on to the next unit that needs a hex; stay on this one when it was the last
            isBinding = true;
            try {
                selectFirstUnplaced();
            } finally {
                isBinding = false;
            }
        }
        showUnit();
    }

    @Override
    public void markerClicked(Object key) {
        unitsList.setSelectedValue(key, true);
    }

    @Override
    public void markerMoved(Object key, HexPosition hex) {
        if (key instanceof ScenarioUnit unit) {
            place(unit, hex);
            session.changed();
            unitsList.setSelectedValue(unit, true);
            showUnit();
        }
    }

    @Override
    public void markerRightClicked(Object key) {
        if (key instanceof ScenarioUnit unit) {
            unit.setPosition(null);
            LOGGER.debug("[ScenarioEditor] Took unit {} off the map", unit.getId());
            session.changed();
            unitsList.setSelectedValue(unit, true);
            showUnit();
        }
    }

    @Override
    public void wheelTurned(int steps) {
        ScenarioUnit unit = unitsList.getSelectedValue();
        if ((unit == null) || (unit.getPosition() == null)) {
            return;
        }
        Integer facing = unit.getFacing();
        unit.setFacing(Math.floorMod(((facing == null) ? 0 : facing) + steps, FACING_COUNT));
        session.changed();
        showUnit();
    }

    // endregion

    /** @return the combo index of an edge; an edge the list does not have shows as "not set" */
    private int edgeChoiceIndex(@Nullable String edge) {
        if (edge == null) {
            return 0;
        }
        for (int index = 1; index < edgeCombo.getItemCount(); index++) {
            if (edgeCombo.getItemAt(index).equalsIgnoreCase(edge.trim())) {
                return index;
            }
        }
        return 0;
    }

    /** "Not set", then the six facings from north clockwise, so index - 1 is the facing number. */
    private static String[] facingChoices() {
        String[] choices = new String[FACING_COUNT + 1];
        choices[0] = Messages.getString("ScenarioEditor.deploy.facing.none");
        for (int facing = 0; facing < FACING_COUNT; facing++) {
            choices[facing + 1] = Messages.getString("ScenarioEditor.facing." + facing);
        }
        return choices;
    }

    /** The first entry stands for "not set"; the rest are the edge names the loader reads. */
    private static String[] edgeChoices() {
        String[] names = IStartingPositions.START_LOCATION_NAMES;
        String[] choices = new String[names.length];
        choices[0] = Messages.getString("ScenarioEditor.deploy.edge.none");
        System.arraycopy(names, 1, choices, 1, names.length - 1);
        return choices;
    }

    /** Shows a unit with its side's colour, its id and name, and where it starts. */
    private final class UnitRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
              boolean hasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, hasFocus);
            if (value instanceof ScenarioUnit unit) {
                ScenarioFaction side = session.factionOf(unit);
                setText("<html>" + EditorSession.listLabel(unit) + "<br><small>" + ForcesPanel.startText(unit)
                      + "</small></html>");
                setIcon((side == null) ? null
                      : new ColorSwatch(session.colorOf(side), UIUtil.scaleForGUI(SWATCH_SIZE)));
            }
            return this;
        }
    }
}
