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
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import megamek.client.ui.util.UIUtil;
import megamek.common.scenario.editor.ScenarioDocument;

/**
 * Step 2, the ground: which board the scenario is fought on, shown large so the author can read the terrain before
 * placing anything.
 */
final class BattlefieldPanel extends JPanel implements StepPanel {

    private final EditorSession session;
    private final JTextField boardField = new JTextField();
    private final JButton chooseButton = new JButton(Messages.getString("ScenarioEditor.battlefield.choose"));
    private final JLabel notEditableLabel = FormLayout.hint(
          Messages.getString("ScenarioEditor.battlefield.notEditable"));
    private final JLabel sizeLabel = new JLabel(" ");
    private final JLabel keptLabel = FormLayout.hint("");
    private final ScenarioMapPanel mapPanel = new ScenarioMapPanel();
    private boolean isBinding = false;

    BattlefieldPanel(EditorSession session) {
        this.session = session;
        int gap = UIUtil.scaleForGUI(6);
        int padding = UIUtil.scaleForGUI(12);
        setLayout(new BorderLayout(0, gap));
        setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));

        JPanel boardRow = new JPanel(new BorderLayout(gap, 0));
        boardRow.add(boardField, BorderLayout.CENTER);
        boardRow.add(chooseButton, BorderLayout.EAST);
        chooseButton.setToolTipText(Messages.getString("ScenarioEditor.battlefield.choose.tooltip"));

        JPanel top = new JPanel();
        FormLayout form = new FormLayout(top);
        top.setBorder(BorderFactory.createEmptyBorder());
        form.addHeading(Messages.getString("ScenarioEditor.battlefield.heading"));
        form.addRow(Messages.getString("ScenarioEditor.battlefield.board"), boardRow,
              Messages.getString("ScenarioEditor.battlefield.board.tooltip"));
        FormLayout.setTooltip(boardField, Messages.getString("ScenarioEditor.battlefield.board.tooltip"));
        form.addWide(notEditableLabel);
        form.addWide(sizeLabel);

        add(top, BorderLayout.NORTH);
        add(mapPanel, BorderLayout.CENTER);
        add(keptLabel, BorderLayout.SOUTH);

        FormLayout.onTextChange(boardField, this::writeBoard);
        chooseButton.addActionListener(event -> chooseBoard());
    }

    private ScenarioDocument document() {
        return session.document();
    }

    @Override
    public void refresh() {
        isBinding = true;
        try {
            boolean isEditable = document().isMapFileEditable();
            String mapFile = document().getMapFile();
            String shown = (mapFile == null) ? "" : mapFile;
            if (!boardField.getText().trim().equals(shown)) {
                boardField.setText(shown);
            }
            boardField.setEnabled(isEditable);
            chooseButton.setEnabled(isEditable);
            notEditableLabel.setVisible(!isEditable);
        } finally {
            isBinding = false;
        }
        BoardPreview preview = session.boardPreview();
        mapPanel.setMessage(session.boardMessage());
        mapPanel.setBoard(preview);
        sizeLabel.setText((preview == null) ? " " : Messages.getString("ScenarioEditor.battlefield.size",
              preview.board().getWidth(), preview.board().getHeight()));
        int conditions = document().sectionSize("planetaryconditions");
        keptLabel.setText(Messages.getString("ScenarioEditor.battlefield.kept", conditions));
    }

    private void writeBoard() {
        if (isBinding || !document().isMapFileEditable()) {
            return;
        }
        document().setMapFile(boardField.getText());
        session.changed();
    }

    private void chooseBoard() {
        BoardChooserDialog dialog = new BoardChooserDialog(SwingUtilities.getWindowAncestor(this),
              session.scenarioDirectory(), document().getMapFile());
        String chosen = dialog.chooseBoard();
        if (chosen != null) {
            boardField.setText(chosen);
        }
    }
}
