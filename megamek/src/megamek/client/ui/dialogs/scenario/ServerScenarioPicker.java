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
package megamek.client.ui.dialogs.scenario;

import java.awt.GridLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import jakarta.annotation.Nullable;
import megamek.client.AbstractClient;
import megamek.client.ui.Messages;
import megamek.client.ui.util.UIUtil;
import megamek.common.net.ScenarioListPacket;
import megamek.logging.MMLogger;

/**
 * Lets a player in the lobby start one of the server's scenarios from the same chooser the start screen uses. It asks
 * the server for its scenarios, shows them, asks for the server password when the server needs it from this player,
 * and sends the {@code /loadScenario} command for the chosen one.
 */
public final class ServerScenarioPicker {
    private static final MMLogger LOGGER = MMLogger.create(ServerScenarioPicker.class);

    private ServerScenarioPicker() {
    }

    /**
     * Asks the server for its scenarios; the chooser opens when the answer arrives.
     *
     * @param frame  the frame the chooser belongs to
     * @param client the client connected to the server
     */
    public static void open(JFrame frame, AbstractClient client) {
        LOGGER.debug("[ScenarioList] asking the server for its scenarios");
        client.requestServerScenarios(contents -> SwingUtilities.invokeLater(() -> choose(frame, client, contents)));
    }

    private static void choose(JFrame frame, AbstractClient client, ScenarioListPacket.Contents contents) {
        String title = Messages.getString("ScenarioChooser.serverTitle");
        if (contents.scenarios().isEmpty()) {
            JOptionPane.showMessageDialog(frame, Messages.getString("ScenarioChooser.serverNone"), title,
                  JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        ScenarioChooserDialog chooser = ScenarioChooserDialog.forServer(frame, contents.scenarios());
        chooser.setVisible(true);
        String chosen = chooser.getSelectedScenarioFilename();
        if (chosen == null) {
            LOGGER.debug("[ScenarioList] no scenario chosen");
            return;
        }
        String password = "";
        if (contents.passwordNeeded()) {
            password = askPassword(frame, title);
            if (password == null) {
                LOGGER.debug("[ScenarioList] password prompt cancelled for {}", chosen);
                return;
            }
        }
        LOGGER.debug("[ScenarioList] starting {} on the server", chosen);
        client.sendChat(loadCommand(chosen, password));
    }

    /**
     * @return the typed server password (possibly empty), or {@code null} when the player cancelled
     */
    private static @Nullable String askPassword(JFrame frame, String title) {
        JPasswordField passwordField = new JPasswordField(30);
        passwordField.setToolTipText(Messages.getString("ScenarioChooser.serverPassword.tooltip"));
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, UIUtil.scaleForGUI(4)));
        panel.add(new JLabel(Messages.getString("ScenarioChooser.serverPassword")));
        panel.add(passwordField);
        int choice = JOptionPane.showConfirmDialog(frame, panel, title, JOptionPane.OK_CANCEL_OPTION,
              JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return null;
        }
        return new String(passwordField.getPassword()).trim();
    }

    /**
     * @param scenarioPath the scenario's path below the server's scenarios folder
     * @param password     the server password, or an empty text when none is needed
     *
     * @return the chat command that starts the scenario on the server
     */
    static String loadCommand(String scenarioPath, String password) {
        return "/loadScenario " + scenarioPath + (password.isEmpty() ? "" : " " + password);
    }
}
