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

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JCheckBox;

import megamek.client.ui.util.UIUtil;

/**
 * A tick box in the heads-up-display look: a thin cyan box that fills with the accent color when ticked.
 */
public class HudCheckBox extends JCheckBox {
    /**
     * @param text    the label
     * @param toolTip the tooltip
     */
    public HudCheckBox(String text, String toolTip) {
        super(text);
        setToolTipText(toolTip);
        setOpaque(false);
        setFocusPainted(false);
        setFont(HudStyle.hudFont(Font.PLAIN, 0.88f, 0.0f));
        setBorder(BorderFactory.createEmptyBorder());
        setIconTextGap(UIUtil.scaleForGUI(6));
        setIcon(new BoxIcon());
        refreshForeground();
        addItemListener(event -> refreshForeground());
    }

    private void refreshForeground() {
        setForeground(isSelected() ? HudStyle.TEXT : HudStyle.TEXT_MUTED);
    }

    private static final class BoxIcon implements Icon {
        private final int size = UIUtil.scaleForGUI(13);

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D box = (Graphics2D) graphics.create(x, y, size, size);
            box.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean isTicked = (component instanceof AbstractButton button) && button.isSelected();
            box.setColor(isTicked ? HudStyle.ACCENT : HudStyle.SURFACE_DEEP);
            box.fillRect(0, 0, size, size);
            box.setColor(component.isFocusOwner() ? HudStyle.ACCENT_BRIGHT : HudStyle.BORDER_CYAN);
            box.drawRect(0, 0, size - 1, size - 1);
            if (isTicked) {
                box.setColor(HudStyle.GROUND);
                box.setStroke(new BasicStroke(UIUtil.scaleForGUI(2)));
                int inset = size / 4;
                int middle = size / 2;
                box.drawLine(inset, middle, middle - 1, size - inset - 1);
                box.drawLine(middle - 1, size - inset - 1, size - inset, inset);
            }
            box.dispose();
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
