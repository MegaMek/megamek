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
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;

import jakarta.annotation.Nullable;
import megamek.client.ui.comboBoxes.SearchableComboBox;
import megamek.client.ui.dialogs.UnitLoadingDialog;
import megamek.client.ui.util.UIUtil;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.scenario.editor.HexPosition;
import megamek.common.scenario.editor.ScenarioFaction;
import megamek.common.scenario.editor.ScenarioUnit;
import megamek.common.scenario.editor.ScenarioUnit.DamageLevel;
import megamek.common.scenario.editor.ScenarioUnit.Status;
import megamek.logging.MMLogger;

/**
 * Step 3, who fights: the sides on the left, the selected side's roster in the middle with each unit's BV, and the
 * selected unit's details on the right. Where the units start is the next step's business.
 */
final class ForcesPanel extends JPanel implements StepPanel {

    private static final MMLogger LOGGER = MMLogger.create(ForcesPanel.class);
    private static final int MAX_TEAM = 8;
    private static final int MAX_ID = 99_999;
    private static final int SWATCH_SIZE = 12;

    private final EditorSession session;
    private final NumberFormat numberFormat = NumberFormat.getIntegerInstance();

    private final DefaultListModel<ScenarioFaction> sidesModel = new DefaultListModel<>();
    private final JList<ScenarioFaction> sidesList = new JList<>(sidesModel);
    private final JButton removeSideButton = new JButton(Messages.getString("ScenarioEditor.forces.removeSide"));

    private final JTextField sideNameField = new JTextField();
    private final JSpinner teamSpinner = new JSpinner(new SpinnerNumberModel(1, 1, MAX_TEAM, 1));
    private final JLabel playedByLabel = new JLabel(" ");

    private final RosterModel rosterModel = new RosterModel();
    private final JTable rosterTable = new JTable(rosterModel);
    private final JButton addUnitButton = new JButton(Messages.getString("ScenarioEditor.forces.addUnit"));
    private final JButton duplicateButton = new JButton(Messages.getString("ScenarioEditor.forces.duplicate"));
    private final JButton removeUnitButton = new JButton(Messages.getString("ScenarioEditor.forces.removeUnit"));

    private final JPanel unitPickerHolder = new JPanel(new BorderLayout());
    private final JLabel inFileLabel = new JLabel(" ");
    private final JSpinner idSpinner = new JSpinner(new SpinnerNumberModel(0, 0, MAX_ID, 1));
    private final JComboBox<String> damageCombo = new JComboBox<>(damageChoices());
    private final Map<Status, JCheckBox> statusBoxes = new EnumMap<>(Status.class);
    private final JPanel unitForm = new JPanel();
    private final JLabel noUnitLabel = FormLayout.note(Messages.getString("ScenarioEditor.forces.noUnit"));
    @Nullable
    private SearchableComboBox<String> unitCombo;
    @Nullable
    private List<String> shownUnitNames;

    private boolean isBinding = false;

    ForcesPanel(EditorSession session) {
        this.session = session;
        int gap = UIUtil.scaleForGUI(6);
        int padding = UIUtil.scaleForGUI(12);
        setLayout(new BorderLayout(gap, gap));
        setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));

        JSplitPane rosterAndUnit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, createRosterPanel(gap),
              createUnitPanel());
        rosterAndUnit.setResizeWeight(1.0);
        rosterAndUnit.setDividerLocation(UIUtil.scaleForGUI(520));
        JSplitPane sidesAndRest = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, createSidesPanel(gap), rosterAndUnit);
        sidesAndRest.setDividerLocation(UIUtil.scaleForGUI(210));
        add(sidesAndRest, BorderLayout.CENTER);
    }

    // region Layout

    private JPanel createSidesPanel(int gap) {
        sidesList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sidesList.setCellRenderer(new SideRenderer());
        sidesList.setToolTipText(Messages.getString("ScenarioEditor.forces.sides.tooltip"));
        sidesList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !isBinding) {
                showSide(null);
            }
        });
        JButton addSideButton = new JButton(Messages.getString("ScenarioEditor.forces.addSide"));
        addSideButton.addActionListener(event -> addSide());
        removeSideButton.addActionListener(event -> removeSide());
        JPanel buttons = new JPanel(new GridLayout(1, 2, gap, 0));
        buttons.add(addSideButton);
        buttons.add(removeSideButton);

        JLabel heading = new JLabel(Messages.getString("ScenarioEditor.forces.sides"));
        heading.setToolTipText(Messages.getString("ScenarioEditor.forces.sides.tooltip"));
        JPanel panel = new JPanel(new BorderLayout(0, gap));
        panel.add(heading, BorderLayout.NORTH);
        panel.add(new JScrollPane(sidesList), BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel createRosterPanel(int gap) {
        JPanel sideForm = new JPanel();
        FormLayout form = new FormLayout(sideForm);
        sideForm.setBorder(BorderFactory.createEmptyBorder(0, gap, 0, gap));
        form.addRow(Messages.getString("ScenarioEditor.forces.sideName"), sideNameField,
              Messages.getString("ScenarioEditor.forces.sideName.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.forces.team"), teamSpinner,
              Messages.getString("ScenarioEditor.forces.team.tooltip"));
        form.addWide(playedByLabel);
        FormLayout.onTextChange(sideNameField, () -> editSide(side -> side.setName(sideNameField.getText())));
        teamSpinner.addChangeListener(event -> editSide(side -> side.setTeam((Integer) teamSpinner.getValue())));

        rosterTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        rosterTable.setFillsViewportHeight(true);
        rosterTable.setRowHeight(UIUtil.scaleForGUI(24));
        rosterTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !isBinding) {
                showUnit();
            }
        });
        rosterTable.setTableHeader(new TooltipHeader(rosterTable));
        DefaultTableCellRenderer rightAligned = new DefaultTableCellRenderer();
        rightAligned.setHorizontalAlignment(JLabel.RIGHT);
        rosterTable.getColumnModel().getColumn(RosterModel.COLUMN_ID).setCellRenderer(rightAligned);
        rosterTable.getColumnModel().getColumn(RosterModel.COLUMN_BV).setCellRenderer(rightAligned);
        rosterTable.getColumnModel().getColumn(RosterModel.COLUMN_ID).setMaxWidth(UIUtil.scaleForGUI(50));
        rosterTable.getColumnModel().getColumn(RosterModel.COLUMN_UNIT).setPreferredWidth(UIUtil.scaleForGUI(220));

        addUnitButton.setToolTipText(Messages.getString("ScenarioEditor.forces.addUnit.tooltip"));
        addUnitButton.addActionListener(event -> addUnit());
        duplicateButton.addActionListener(event -> duplicateUnit());
        removeUnitButton.addActionListener(event -> removeUnit());
        duplicateButton.setToolTipText(Messages.getString("ScenarioEditor.forces.duplicate.tooltip"));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, gap, 0));
        buttons.add(addUnitButton);
        buttons.add(duplicateButton);
        buttons.add(removeUnitButton);

        JPanel panel = new JPanel(new BorderLayout(0, gap));
        panel.add(sideForm, BorderLayout.NORTH);
        panel.add(new JScrollPane(rosterTable), BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel createUnitPanel() {
        unitPickerHolder.add(new JLabel(Messages.getString("ScenarioEditor.forces.loadingUnits")),
              BorderLayout.CENTER);
        JPanel statusRow = new JPanel(new GridLayout(2, 2));
        for (Status status : Status.values()) {
            JCheckBox box = new JCheckBox(Messages.getString("ScenarioEditor.forces.status." + status.name()));
            box.addActionListener(event -> editUnit(this::writeStatus));
            statusBoxes.put(status, box);
            statusRow.add(box);
        }

        FormLayout form = new FormLayout(unitForm);
        form.addHeading(Messages.getString("ScenarioEditor.forces.unitHeading"));
        form.addRow(Messages.getString("ScenarioEditor.forces.unit"), unitPickerHolder,
              Messages.getString("ScenarioEditor.forces.unit.tooltip"));
        form.addWide(inFileLabel);
        form.addRow(Messages.getString("ScenarioEditor.forces.id"), idSpinner,
              Messages.getString("ScenarioEditor.forces.id.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.forces.damage"), damageCombo,
              Messages.getString("ScenarioEditor.forces.damage.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.forces.status"), statusRow,
              Messages.getString("ScenarioEditor.forces.status.tooltip"));
        form.addNote(Messages.getString("ScenarioEditor.forces.keptKeys"));
        form.finish();

        idSpinner.addChangeListener(event -> editUnit(unit -> {
            int id = (Integer) idSpinner.getValue();
            unit.setId((id == 0) ? null : id);
        }));
        damageCombo.addActionListener(event -> editUnit(unit -> {
            int index = damageCombo.getSelectedIndex();
            unit.setDamageLevel((index <= 0) ? null : DamageLevel.values()[index - 1]);
        }));

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(noUnitLabel, BorderLayout.NORTH);
        panel.add(new JScrollPane(unitForm), BorderLayout.CENTER);
        return panel;
    }

    // endregion

    // region Showing

    @Override
    public void refresh() {
        installUnitPicker();
        showSides(selectedSide());
    }

    /** Puts in the searchable unit picker once the unit list has loaded. */
    private void installUnitPicker() {
        List<String> unitNames = session.unitNames();
        if ((unitNames == null) || (unitNames == shownUnitNames)) {
            return;
        }
        shownUnitNames = unitNames;
        SearchableComboBox<String> picker = new SearchableComboBox<>("choScenarioUnit", unitNames,
              Function.identity());
        picker.addActionListener(event -> editUnit(this::writeFullName));
        FormLayout.setTooltip(picker, Messages.getString("ScenarioEditor.forces.unit.tooltip"));
        unitCombo = picker;
        unitPickerHolder.removeAll();
        unitPickerHolder.add(picker, BorderLayout.CENTER);
        unitPickerHolder.revalidate();
    }

    private void showSides(@Nullable ScenarioFaction toSelect) {
        isBinding = true;
        try {
            sidesModel.clear();
            sidesModel.addAll(session.document().getFactions());
            if ((toSelect != null) && sidesModel.contains(toSelect)) {
                sidesList.setSelectedValue(toSelect, true);
            } else if (!sidesModel.isEmpty()) {
                sidesList.setSelectedIndex(0);
            }
        } finally {
            isBinding = false;
        }
        showSide(selectedUnit());
    }

    private void showSide(@Nullable ScenarioUnit toSelect) {
        ScenarioFaction side = selectedSide();
        isBinding = true;
        try {
            boolean hasSide = side != null;
            sideNameField.setEnabled(hasSide);
            teamSpinner.setEnabled(hasSide);
            addUnitButton.setEnabled(hasSide);
            removeSideButton.setEnabled(hasSide);
            if (hasSide) {
                if (!sideNameField.getText().equals(side.getName())) {
                    sideNameField.setText(side.getName());
                }
                Integer team = side.getTeam();
                teamSpinner.setValue(((team != null) && (team >= 1) && (team <= MAX_TEAM)) ? team : 1);
                playedByLabel.setText(playedBy(side));
            } else {
                sideNameField.setText("");
                playedByLabel.setText(" ");
            }
            rosterModel.setUnits(hasSide ? side.getUnits() : List.of());
            int row = (toSelect == null) ? -1 : rosterModel.indexOf(toSelect);
            if (row >= 0) {
                rosterTable.setRowSelectionInterval(row, row);
            } else if (rosterModel.getRowCount() > 0) {
                rosterTable.setRowSelectionInterval(0, 0);
            }
        } finally {
            isBinding = false;
        }
        showUnit();
    }

    private void showUnit() {
        ScenarioUnit unit = selectedUnit();
        boolean hasUnit = unit != null;
        duplicateButton.setEnabled(hasUnit);
        removeUnitButton.setEnabled(hasUnit);
        noUnitLabel.setVisible(!hasUnit);
        unitForm.setVisible(hasUnit);
        if (!hasUnit) {
            return;
        }
        isBinding = true;
        try {
            String fullName = unit.getFullName();
            boolean isUnknown = session.isUnknownUnit(fullName);
            if (unitCombo != null) {
                unitCombo.setSelectedItem(isUnknown ? null : fullName);
            }
            inFileLabel.setText((isUnknown && !fullName.isBlank())
                  ? Messages.getString("ScenarioEditor.forces.inFile", fullName) : " ");
            Integer id = unit.getId();
            idSpinner.setValue(((id != null) && (id >= 0) && (id <= MAX_ID)) ? id : 0);
            DamageLevel damageLevel = unit.getDamageLevel();
            damageCombo.setSelectedIndex((damageLevel == null) ? 0 : (damageLevel.ordinal() + 1));
            Set<Status> status = unit.getStatus();
            for (Map.Entry<Status, JCheckBox> entry : statusBoxes.entrySet()) {
                entry.getValue().setSelected(status.contains(entry.getKey()));
            }
        } finally {
            isBinding = false;
        }
    }

    @Nullable
    private ScenarioFaction selectedSide() {
        return sidesList.getSelectedValue();
    }

    @Nullable
    private ScenarioUnit selectedUnit() {
        int row = rosterTable.getSelectedRow();
        return (row < 0) ? null : rosterModel.unitAt(row);
    }

    private String playedBy(ScenarioFaction side) {
        if (!session.document().isSinglePlayer()) {
            return Messages.getString("ScenarioEditor.forces.playedBy.anyone");
        }
        boolean isFirst = session.document().getFactions().indexOf(side) == 0;
        return Messages.getString(isFirst ? "ScenarioEditor.forces.playedBy.player"
              : "ScenarioEditor.forces.playedBy.bot");
    }

    // endregion

    // region Editing

    private interface SideEdit {
        void apply(ScenarioFaction side);
    }

    private interface UnitEdit {
        void apply(ScenarioUnit unit);
    }

    private void editSide(SideEdit change) {
        ScenarioFaction side = selectedSide();
        if (isBinding || (side == null)) {
            return;
        }
        change.apply(side);
        sidesList.repaint();
        session.changed();
    }

    private void editUnit(UnitEdit change) {
        ScenarioUnit unit = selectedUnit();
        if (isBinding || (unit == null)) {
            return;
        }
        change.apply(unit);
        rosterModel.fireTableRowsUpdated(rosterTable.getSelectedRow(), rosterTable.getSelectedRow());
        sidesList.repaint();
        session.changed();
    }

    private void writeFullName(ScenarioUnit unit) {
        String selected = (unitCombo == null) ? null : unitCombo.getSelectedItem();
        if ((selected != null) && !selected.equals(unit.getFullName())) {
            unit.setFullName(selected);
            inFileLabel.setText(" ");
        }
    }

    private void writeStatus(ScenarioUnit unit) {
        Set<Status> status = EnumSet.noneOf(Status.class);
        for (Map.Entry<Status, JCheckBox> entry : statusBoxes.entrySet()) {
            if (entry.getValue().isSelected()) {
                status.add(entry.getKey());
            }
        }
        unit.setStatus(status);
    }

    private void addSide() {
        int number = session.document().getFactions().size() + 1;
        ScenarioFaction side = session.document().addFaction(Messages.getString("ScenarioEditor.forces.newSide",
              number));
        LOGGER.debug("[ScenarioEditor] Added side {}", side.getName());
        showSides(side);
        session.changed();
    }

    private void removeSide() {
        ScenarioFaction side = selectedSide();
        if (side == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this,
              Messages.getString("ScenarioEditor.forces.removeSide.confirm", side.getName(), side.getUnits().size()),
              Messages.getString("ScenarioEditor.forces.removeSide"), JOptionPane.OK_CANCEL_OPTION,
              JOptionPane.QUESTION_MESSAGE);
        if (answer == JOptionPane.OK_OPTION) {
            session.document().removeFaction(side);
            LOGGER.debug("[ScenarioEditor] Removed side {}", side.getName());
            showSides(null);
            session.changed();
        }
    }

    /**
     * Opens MegaMek's unit selector, the one the lobby uses. Each unit picked there joins the selected side with the
     * next free ID.
     */
    private void addUnit() {
        ScenarioFaction side = selectedSide();
        if ((side == null) || !(SwingUtilities.getWindowAncestor(this) instanceof JFrame frame)) {
            return;
        }
        UnitLoadingDialog unitLoadingDialog = new UnitLoadingDialog(frame);
        if (!MekSummaryCache.getInstance().isInitialized()) {
            unitLoadingDialog.setVisible(true);
        }
        ScenarioUnitSelectorDialog selector = new ScenarioUnitSelectorDialog(frame, unitLoadingDialog,
              summaries -> addUnits(side, summaries));
        new Thread(selector, "Scenario Editor Unit Selector").start();
        selector.setVisible(true);
    }

    private void addUnits(ScenarioFaction side, List<MekSummary> summaries) {
        ScenarioUnit lastAdded = null;
        for (MekSummary summary : summaries) {
            lastAdded = side.addUnit(summary.getName(), session.document().nextFreeUnitId());
        }
        LOGGER.debug("[ScenarioEditor] Added {} units to {}", summaries.size(), side.getName());
        showSide(lastAdded);
        sidesList.repaint();
        session.changed();
    }

    private void duplicateUnit() {
        ScenarioFaction side = selectedSide();
        ScenarioUnit unit = selectedUnit();
        if ((side == null) || (unit == null)) {
            return;
        }
        ScenarioUnit copy = side.duplicateUnit(unit, session.document().nextFreeUnitId());
        // two units cannot share a hex they both start in, so the copy starts unplaced
        copy.setPosition(null);
        LOGGER.debug("[ScenarioEditor] Duplicated unit {} as {}", unit.getId(), copy.getId());
        showSide(copy);
        sidesList.repaint();
        session.changed();
    }

    private void removeUnit() {
        ScenarioFaction side = selectedSide();
        ScenarioUnit unit = selectedUnit();
        if ((side == null) || (unit == null)) {
            return;
        }
        side.removeUnit(unit);
        LOGGER.debug("[ScenarioEditor] Removed unit {} from {}", unit.getId(), side.getName());
        showSide(null);
        sidesList.repaint();
        session.changed();
    }

    // endregion

    /** "Not set", then the damage levels in enum order, so index - 1 is the level. */
    private static String[] damageChoices() {
        DamageLevel[] levels = DamageLevel.values();
        String[] choices = new String[levels.length + 1];
        choices[0] = Messages.getString("ScenarioEditor.forces.damage.notSet");
        for (DamageLevel level : levels) {
            choices[level.ordinal() + 1] = Messages.getString("ScenarioEditor.forces.damage." + level.name());
        }
        return choices;
    }

    /** The selected side's units, one per row. */
    private final class RosterModel extends AbstractTableModel {
        static final int COLUMN_ID = 0;
        static final int COLUMN_UNIT = 1;
        static final int COLUMN_BV = 2;
        static final int COLUMN_START = 3;
        static final int COLUMN_CONDITION = 4;
        private static final String[] COLUMN_KEYS = { "id", "unit", "bv", "start", "condition" };

        private List<ScenarioUnit> units = List.of();

        void setUnits(List<ScenarioUnit> units) {
            this.units = units;
            fireTableDataChanged();
        }

        ScenarioUnit unitAt(int row) {
            return units.get(row);
        }

        int indexOf(ScenarioUnit unit) {
            return units.indexOf(unit);
        }

        @Override
        public int getRowCount() {
            return units.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMN_KEYS.length;
        }

        @Override
        public String getColumnName(int column) {
            return Messages.getString("ScenarioEditor.forces.column." + COLUMN_KEYS[column]);
        }

        String columnTooltip(int column) {
            return Messages.getString("ScenarioEditor.forces.column." + COLUMN_KEYS[column] + ".tooltip");
        }

        @Override
        public Object getValueAt(int row, int column) {
            ScenarioUnit unit = units.get(row);
            return switch (column) {
                case COLUMN_ID -> (unit.getId() == null) ? "" : String.valueOf(unit.getId());
                case COLUMN_UNIT -> unit.getFullName().isBlank()
                      ? Messages.getString("ScenarioEditor.unnamed") : unit.getFullName();
                case COLUMN_BV -> {
                    int battleValue = session.battleValueOf(unit);
                    yield (battleValue == EditorSession.UNKNOWN_BV) ? "-" : numberFormat.format(battleValue);
                }
                case COLUMN_START -> startText(unit);
                case COLUMN_CONDITION -> conditionText(unit);
                default -> "";
            };
        }
    }

    /** @return where and when a unit starts, in a few words, for lists */
    static String startText(ScenarioUnit unit) {
        HexPosition position = unit.getPosition();
        String place;
        if (unit.isOffBoard()) {
            place = Messages.getString("ScenarioEditor.start.offBoard");
        } else if (position == null) {
            place = Messages.getString("ScenarioEditor.start.notPlaced");
        } else {
            place = Messages.getString("ScenarioEditor.start.hex", position.hexNumber());
        }
        int round = unit.getDeploymentRound();
        return (round > 0) ? Messages.getString("ScenarioEditor.start.round", place, round) : place;
    }

    private static String conditionText(ScenarioUnit unit) {
        StringBuilder text = new StringBuilder();
        DamageLevel damageLevel = unit.getDamageLevel();
        if ((damageLevel != null) && (damageLevel != DamageLevel.NONE)) {
            text.append(Messages.getString("ScenarioEditor.forces.damage." + damageLevel.name()));
        }
        for (Status status : unit.getStatus()) {
            if (!text.isEmpty()) {
                text.append(", ");
            }
            text.append(Messages.getString("ScenarioEditor.forces.status." + status.name()));
        }
        return text.toString();
    }

    /** Shows a tooltip for each column heading, since the heading is all that explains the column. */
    private final class TooltipHeader extends JTableHeader {
        TooltipHeader(JTable table) {
            super(table.getColumnModel());
        }

        @Override
        public String getToolTipText(MouseEvent event) {
            int column = columnAtPoint(event.getPoint());
            return (column < 0) ? null : rosterModel.columnTooltip(table.convertColumnIndexToModel(column));
        }
    }

    /** Shows a side with its colour, its unit count and its BV. */
    private final class SideRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
              boolean hasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, hasFocus);
            if (value instanceof ScenarioFaction side) {
                String name = side.getName().isBlank() ? Messages.getString("ScenarioEditor.unnamed")
                      : side.getName();
                setText(Messages.getString("ScenarioEditor.forces.sideLine", name, side.getUnits().size(),
                      numberFormat.format(session.battleValueOf(side))));
                setIcon(new ColorSwatch(session.colorOf(side), UIUtil.scaleForGUI(SWATCH_SIZE)));
            }
            return this;
        }
    }

    /** A small filled square in a side's colour. */
    record ColorSwatch(Color color, int size) implements Icon {
        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            graphics.setColor(color);
            graphics.fillRect(x, y, size, size);
            graphics.setColor(Color.DARK_GRAY);
            graphics.drawRect(x, y, size - 1, size - 1);
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}
