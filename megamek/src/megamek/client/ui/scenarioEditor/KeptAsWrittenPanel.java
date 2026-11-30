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

import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * A step the editor does not have a screen for yet. It says so, and counts what the open file already has for that
 * step, so the author can see that saving keeps it.
 */
final class KeptAsWrittenPanel extends JPanel implements StepPanel {

    private final EditorSession session;
    private final List<String> fileKeys;
    private final JLabel countsLabel = new JLabel();

    /**
     * @param session  the open scenario
     * @param step     the step this stands in for
     * @param fileKeys the top-level keys of the scenario file that belong to the step
     */
    KeptAsWrittenPanel(EditorSession session, EditorStep step, List<String> fileKeys) {
        this.session = session;
        this.fileKeys = fileKeys;
        FormLayout form = new FormLayout(this);
        form.addHeading(Messages.getString("ScenarioEditor.step." + step.name()));
        form.addHint(Messages.getString("ScenarioEditor.kept." + step.name()));
        form.addWide(countsLabel);
        form.addHint(Messages.getString("ScenarioEditor.kept.promise"));
        form.finish();
    }

    @Override
    public void refresh() {
        StringBuilder lines = new StringBuilder("<html>");
        for (String key : fileKeys) {
            int size = session.document().sectionSize(key);
            lines.append(Messages.getString("ScenarioEditor.kept.line", key, size)).append("<br>");
        }
        countsLabel.setText(lines.append("</html>").toString());
    }
}
