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

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionListener;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;

import megamek.client.ui.util.UIUtil;

/**
 * A button in the heads-up-display look: a glowing cyan one for a window's main action, or a flat one for the others.
 */
public class HudButton extends JButton {
    private final boolean isPrimary;

    /**
     * @param name      the component name
     * @param text      the label, shown in capitals
     * @param toolTip   the tooltip
     * @param isPrimary {@code true} for the window's main action
     * @param listener  what the button does
     */
    public HudButton(String name, String text, String toolTip, boolean isPrimary, ActionListener listener) {
        super(text.toUpperCase(Locale.ROOT));
        this.isPrimary = isPrimary;
        setName(name);
        setToolTipText(toolTip);
        setFont(HudStyle.hudFont(Font.BOLD, 0.82f, 0.12f));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setContentAreaFilled(false);
        setFocusPainted(false);
        setOpaque(false);
        int vertical = UIUtil.scaleForGUI(8);
        int horizontal = UIUtil.scaleForGUI(18);
        setBorder(BorderFactory.createEmptyBorder(vertical, horizontal, vertical, horizontal));
        refreshForeground();
        getModel().addChangeListener(event -> refreshForeground());
        addActionListener(listener);
    }

    private void refreshForeground() {
        boolean isLit = getModel().isRollover();
        if (isPrimary) {
            setForeground(isLit ? Color.WHITE : HudStyle.ACCENT_BRIGHT);
        } else {
            setForeground(isLit ? HudStyle.TEXT : HudStyle.TEXT_MUTED);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D background = (Graphics2D) graphics.create();
        boolean isLit = getModel().isRollover();
        if (!isEnabled()) {
            background.setColor(HudStyle.SURFACE_DEEP);
        } else if (isPrimary) {
            background.setPaint(new GradientPaint(0, 0, HudStyle.translucent(HudStyle.ACCENT, isLit ? 66 : 40),
                  0, getHeight(), HudStyle.translucent(HudStyle.ACCENT, isLit ? 26 : 13)));
        } else {
            background.setColor(isLit ? HudStyle.SURFACE_HIGHLIGHT : HudStyle.SURFACE);
        }
        background.fillRect(0, 0, getWidth(), getHeight());
        Color outline = isPrimary ? HudStyle.BORDER_CYAN : HudStyle.BORDER;
        background.setColor(isFocusOwner() ? HudStyle.ACCENT : outline);
        background.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
        background.dispose();
        super.paintComponent(graphics);
    }
}
