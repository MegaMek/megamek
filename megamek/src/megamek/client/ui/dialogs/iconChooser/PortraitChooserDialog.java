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

import javax.swing.JFrame;
import javax.swing.JPanel;

import jakarta.annotation.Nullable;
import megamek.client.ui.hud.Hud;
import megamek.client.ui.hud.HudButton;
import megamek.common.icons.AbstractIcon;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.PortraitSubject;

/**
 * PortraitChooserDialog lets the player give someone a portrait. It opens on the portrait builder with a face already
 * there; the portrait folders with finished pictures are on the left.
 *
 * @see AbstractIconChooserDialog
 */
public class PortraitChooserDialog extends AbstractIconChooserDialog {
    //region Constructors
    public PortraitChooserDialog(final JFrame frame, final @Nullable AbstractIcon icon) {
        this(frame, icon, null, false, false);
    }

    /**
     * @param frame      the frame this dialog belongs to
     * @param icon       the person's portrait now, or {@code null} if they have none
     * @param subject    what is known about the person, which a rolled face suits, or {@code null} for anyone
     * @param isAgeFixed {@code true} if a built portrait always shows the subject's age, {@code false} if the player can
     *                   choose another one
     * @param hasOnlyOwnImplants {@code true} if a built portrait can only show the kinds of implants the subject has,
     *                           {@code false} if the player can choose any
     */
    public PortraitChooserDialog(final JFrame frame, final @Nullable AbstractIcon icon,
          final @Nullable PortraitSubject subject, final boolean isAgeFixed, final boolean hasOnlyOwnImplants) {
        super(frame, "PortraitChooserDialog", "PortraitChoiceDialog.select_portrait",
              new PortraitChooserPanel(frame, icon, subject, isAgeFixed, hasOnlyOwnImplants), true);
        setMinimumSize(Hud.sizeWithinScreen(this, 1080, 580));
    }
    //endregion Constructors

    //region Getters
    @Override
    protected PortraitChooserPanel getChooser() {
        return (PortraitChooserPanel) super.getChooser();
    }

    @Override
    public @Nullable Portrait getSelectedItem() {
        return getChooser().getSelectedItem();
    }
    //endregion Getters

    //region Initialization
    @Override
    protected JPanel createButtonPanel() {
        return Hud.footer(getChooser().getSummary(),
              new HudButton("btnCancel", resources.getString("Cancel.text"),
                    resources.getString("Cancel.toolTipText"), false, this::cancelActionPerformed),
              new HudButton("btnOk", resources.getString("PortraitChoiceDialog.use.text"),
                    resources.getString("PortraitChoiceDialog.use.toolTipText"), true,
                    this::okButtonActionPerformed));
    }
    //endregion Initialization

    @Override
    public void setVisible(final boolean isVisible) {
        super.setVisible(isVisible);
        // showing a modal dialog only returns once it is closed
        getChooser().stopDrawing();
    }
}
