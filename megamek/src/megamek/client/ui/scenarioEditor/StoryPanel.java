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

import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import megamek.common.scenario.editor.ScenarioDocument;

/**
 * Step 1, the idea: the scenario's name, where it happens, the briefing the player reads, and whether one player
 * fights bots or people take the sides.
 */
final class StoryPanel extends JPanel implements StepPanel {

    private static final int BRIEFING_ROWS = 12;

    private final EditorSession session;
    private final JTextField nameField = new JTextField();
    private final JTextField planetField = new JTextField();
    private final JTextArea briefingArea = new JTextArea(BRIEFING_ROWS, 40);
    private final JCheckBox singlePlayerBox = new JCheckBox(Messages.getString("ScenarioEditor.story.singlePlayer"));
    private boolean isBinding = false;

    StoryPanel(EditorSession session) {
        this.session = session;
        briefingArea.setLineWrap(true);
        briefingArea.setWrapStyleWord(true);

        FormLayout form = new FormLayout(this);
        form.addHeading(Messages.getString("ScenarioEditor.story.heading"));
        form.addHint(Messages.getString("ScenarioEditor.story.intro"));
        form.addRow(Messages.getString("ScenarioEditor.story.name"), nameField,
              Messages.getString("ScenarioEditor.story.name.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.story.planet"), planetField,
              Messages.getString("ScenarioEditor.story.planet.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.story.briefing"), new JScrollPane(briefingArea),
              Messages.getString("ScenarioEditor.story.briefing.tooltip"));
        singlePlayerBox.setToolTipText(Messages.getString("ScenarioEditor.story.singlePlayer.tooltip"));
        form.addWide(singlePlayerBox);
        form.finish();

        FormLayout.onTextChange(nameField, () -> edit(() -> document().setName(nameField.getText())));
        FormLayout.onTextChange(planetField, () -> edit(() -> document().setPlanet(planetField.getText())));
        FormLayout.onTextChange(briefingArea, () -> edit(() -> document().setDescription(briefingArea.getText())));
        singlePlayerBox.addActionListener(
              event -> edit(() -> document().setSinglePlayer(singlePlayerBox.isSelected())));
    }

    private ScenarioDocument document() {
        return session.document();
    }

    @Override
    public void refresh() {
        isBinding = true;
        try {
            nameField.setText(document().getName());
            planetField.setText(document().getPlanet());
            briefingArea.setText(document().getDescription().strip());
            briefingArea.setCaretPosition(0);
            singlePlayerBox.setSelected(document().isSinglePlayer());
        } finally {
            isBinding = false;
        }
    }

    private void edit(Runnable change) {
        if (isBinding) {
            return;
        }
        change.run();
        session.changed();
    }
}
