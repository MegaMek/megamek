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

import java.awt.event.ActionEvent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

import jakarta.annotation.Nullable;
import megamek.client.ui.enums.DialogResult;
import megamek.client.ui.hud.Hud;
import megamek.client.ui.hud.HudButton;
import megamek.common.icons.AbstractIcon;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;

/**
 * PortraitChooserDialog is an implementation of AbstractIconChooserDialog that is used to select a Portrait from the
 * Portrait Directory.
 *
 * @see AbstractIconChooserDialog
 */
public class PortraitChooserDialog extends AbstractIconChooserDialog {
    /** The portrait made in the builder, or {@code null} if one is picked from the list. */
    private @Nullable Portrait builtPortrait;
    private @Nullable Integer personAge;

    //region Constructors
    public PortraitChooserDialog(final JFrame frame, final @Nullable AbstractIcon icon) {
        super(frame, "PortraitChooserDialog", "PortraitChoiceDialog.select_portrait",
              new PortraitChooserPanel(frame, icon), true);
        setMinimumSize(Hud.sizeWithinScreen(this, 860, 480));
    }
    //endregion Constructors

    /**
     * Makes portraits from the builder show the person's real age.
     *
     * @param personAge the age in years, or {@code null} to let the player choose one, which is how it starts
     */
    public void setPersonAge(final @Nullable Integer personAge) {
        this.personAge = personAge;
    }

    //region Getters
    @Override
    protected PortraitChooserPanel getChooser() {
        return (PortraitChooserPanel) super.getChooser();
    }

    @Override
    public @Nullable Portrait getSelectedItem() {
        return (builtPortrait == null) ? getChooser().getSelectedItem() : builtPortrait;
    }
    //endregion Getters

    //region Initialization
    @Override
    protected JPanel createButtonPanel() {
        final HudButton buildButton = new HudButton("btnBuildPortrait",
              resources.getString("PortraitChoiceDialog.build.text"),
              resources.getString("PortraitChoiceDialog.build.toolTipText"), false, this::buildPortrait);
        if (!BuiltPortraits.isAvailable()) {
            buildButton.setEnabled(false);
            buildButton.setToolTipText(resources.getString("PortraitChoiceDialog.build.unavailable"));
        }
        final JLabel selection = new JLabel();
        getChooser().getImageList().addListSelectionListener(event -> showSelection(selection));
        showSelection(selection);
        return Hud.footer(selection,
              new HudButton("btnRefresh", resources.getString("RefreshDirectory.text"),
                    resources.getString("RefreshDirectory.toolTipText"), false,
                    event -> getChooser().refreshDirectory()),
              buildButton,
              new HudButton("btnCancel", resources.getString("Cancel.text"),
                    resources.getString("Cancel.toolTipText"), false, this::cancelActionPerformed),
              new HudButton("btnOk", resources.getString("PortraitChoiceDialog.use.text"),
                    resources.getString("PortraitChoiceDialog.use.toolTipText"), true,
                    this::okButtonActionPerformed));
    }

    /** Says in the footer which portrait the person gets. */
    private void showSelection(final JLabel label) {
        final Portrait portrait = getChooser().getSelectedItem();
        if (portrait == null) {
            label.setText(resources.getString("PortraitChoiceDialog.selection.none"));
        } else if (BuiltPortraits.getRecipe(portrait.getCategory(), portrait.getFilename()) != null) {
            label.setText(resources.getString("PortraitChoiceDialog.selection.built"));
        } else {
            label.setText(PortraitChooserPanel.nameOf(portrait));
        }
    }
    //endregion Initialization

    //region Button Actions
    private void buildPortrait(final ActionEvent event) {
        final PortraitBuilderDialog builder = new PortraitBuilderDialog(this, getFrame(),
              getChooser().getSelectedItem(), personAge);
        if (builder.showDialog().isConfirmed()) {
            builtPortrait = builder.getPortrait();
            setResult(DialogResult.CONFIRMED);
            setVisible(false);
        }
    }
    //endregion Button Actions
}
