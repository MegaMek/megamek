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
package megamek.client.ui.hud;

import java.awt.Adjustable;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.plaf.basic.BasicScrollBarUI;

import megamek.client.ui.util.UIUtil;

/**
 * A slim scroll bar in the heads-up-display look, without arrow buttons.
 */
class HudScrollBarUI extends BasicScrollBarUI {
    @Override
    protected void configureScrollBarColors() {
        trackColor = HudStyle.SURFACE_DEEP;
        thumbColor = HudStyle.SCROLLBAR_THUMB;
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return createHiddenButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return createHiddenButton();
    }

    private static JButton createHiddenButton() {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(0, 0));
        return button;
    }

    @Override
    protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
        graphics.setColor(trackColor);
        graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
        if (bounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }
        Graphics2D thumbGraphics = (Graphics2D) graphics.create();
        thumbGraphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        thumbGraphics.setColor(isThumbRollover() ? HudStyle.ACCENT_BRIGHT : thumbColor);
        int inset = UIUtil.scaleForGUI(2);
        int arc = UIUtil.scaleForGUI(3);
        thumbGraphics.fillRoundRect(bounds.x + inset, bounds.y + inset, bounds.width - (inset * 2),
              bounds.height - (inset * 2), arc, arc);
        thumbGraphics.dispose();
    }

    @Override
    protected Dimension getMinimumThumbSize() {
        boolean isVertical = scrollbar.getOrientation() == Adjustable.VERTICAL;
        return isVertical ? UIUtil.scaleForGUI(10, 28) : UIUtil.scaleForGUI(28, 10);
    }
}
