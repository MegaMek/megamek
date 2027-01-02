/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import megamek.client.ui.Messages;
import megamek.client.ui.util.UIUtil;
import org.apache.commons.text.StringEscapeUtils;

/**
 * The Codes window: every code and abbreviation the Commander map writes, and its keys, with what each means.
 */
public final class CommanderCodesDialog extends JDialog {

    /**
     * @param owner the Commander window
     */
    public CommanderCodesDialog(Window owner) {
        super(owner, Messages.getString("Commander.codes.title"), ModalityType.MODELESS);
        setName("commanderCodes");
        JEditorPane text = new JEditorPane("text/html", html());
        text.setName("commanderCodesText");
        text.setEditable(false);
        text.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(text);
        scroll.setPreferredSize(new Dimension(UIUtil.scaleForGUI(620), UIUtil.scaleForGUI(640)));
        JButton close = new JButton(Messages.getString("Commander.alerts.close"));
        close.addActionListener(event -> setVisible(false));
        JPanel buttons = new JPanel();
        buttons.add(close);
        getContentPane().add(scroll, BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }

    /** @return the code book as a page */
    static String html() {
        StringBuilder page = new StringBuilder("<html><body style='font-family:sans-serif'>");
        for (CodeBook.Section section : CodeBook.sections()) {
            page.append("<h3>").append(StringEscapeUtils.escapeHtml4(section.title())).append("</h3><table>");
            for (CodeBook.Entry entry : section.entries()) {
                page.append("<tr><td style='padding-right:12px'><b><tt>")
                      .append(StringEscapeUtils.escapeHtml4(entry.code())).append("</tt></b></td><td>")
                      .append(StringEscapeUtils.escapeHtml4(entry.meaning())).append("</td></tr>");
            }
            page.append("</table>");
        }
        return page.append("</body></html>").toString();
    }
}
