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

import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;

import megamek.client.ui.dialogs.UnitLoadingDialog;
import megamek.client.ui.dialogs.unitSelectorDialogs.AbstractUnitSelectorDialog;
import megamek.common.TechConstants;
import megamek.common.loaders.MekSummary;

/**
 * MegaMek's own unit selector, used by the Scenario Editor to add units to a side. It is the same window the lobby
 * uses, with its filters, advanced search and unit preview; a scenario has no game options yet, so every unit is
 * offered. Several units can be picked at once.
 */
final class ScenarioUnitSelectorDialog extends AbstractUnitSelectorDialog {

    private final transient Consumer<List<MekSummary>> onSelect;

    /**
     * @param frame             the editor window
     * @param unitLoadingDialog shown while the unit list is still loading
     * @param onSelect          called with the units the player picked, each time they choose Add
     */
    ScenarioUnitSelectorDialog(JFrame frame, UnitLoadingDialog unitLoadingDialog,
          Consumer<List<MekSummary>> onSelect) {
        super(frame, unitLoadingDialog, true);
        this.onSelect = onSelect;
        enableYearLimits = false;
        allowedYear = ALLOWED_YEAR_ANY;
        canonOnly = false;
        allowInvalid = true;
        gameTechLevel = TechConstants.T_SIMPLE_UNOFFICIAL;
        initialize();
    }

    @Override
    public void updateOptionValues() {}

    @Override
    protected JPanel createButtonsPanel() {
        buttonSelect = new JButton(Messages.getString("ScenarioEditor.units.add"));
        buttonSelect.setToolTipText(Messages.getString("ScenarioEditor.units.add.tooltip"));
        buttonSelect.addActionListener(this);
        buttonSelectClose = new JButton(Messages.getString("ScenarioEditor.units.addClose"));
        buttonSelectClose.addActionListener(this);
        buttonClose = new JButton(Messages.getString("ScenarioEditor.units.close"));
        buttonClose.addActionListener(this);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER));
        buttons.add(buttonSelect);
        buttons.add(buttonSelectClose);
        buttons.add(buttonClose);
        return buttons;
    }

    @Override
    protected void select(boolean close) {
        List<MekSummary> selected = getSelectedMekSummaries();
        if (!selected.isEmpty()) {
            onSelect.accept(selected);
        }
        if (close) {
            setVisible(false);
        }
    }
}
