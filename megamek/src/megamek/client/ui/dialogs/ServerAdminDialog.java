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
package megamek.client.ui.dialogs;

import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import megamek.client.Client;
import megamek.client.ui.Messages;
import megamek.client.ui.util.UIUtil;
import megamek.common.Player;
import megamek.common.event.GameListener;
import megamek.common.event.GameListenerAdapter;
import megamek.common.event.player.GamePlayerChangeEvent;
import megamek.common.net.AdminLoginProof;

/**
 * File > Server Admin: logs in as the server admin, changes the admin password (which starts as the public default,
 * {@link AdminLoginProof#DEFAULT_PASSWORD}), sets, changes or removes the server password, and resets the game.
 * Neither admin password is sent: the client answers the server's one-time challenge with it (see
 * {@link Client#requestAdminLogin(char[])} and {@link Client#requestAdminPasswordChange(char[], char[])}).
 */
public class ServerAdminDialog extends JDialog {
    private final Client client;
    private final Runnable statusListener = () -> SwingUtilities.invokeLater(this::refreshState);

    private final JLabel defaultWarning = new JLabel(Messages.getString("ServerAdminDialog.defaultWarning",
          AdminLoginProof.DEFAULT_PASSWORD));
    private final JLabel statusLabel = new JLabel();

    private final JPasswordField masterPasswordField = new JPasswordField(20);
    /** The look-and-feel's character for hidden text, put back when Show is turned off. */
    private final char hiddenCharacter = masterPasswordField.getEchoChar();
    private final JCheckBox showMasterPassword = new JCheckBox(Messages.getString("ServerAdminDialog.show"));
    private final JButton logInButton = new JButton(Messages.getString("ServerAdminDialog.logIn"));

    private final JPasswordField currentAdminPasswordField = new JPasswordField(20);
    private final JPasswordField newAdminPasswordField = new JPasswordField(20);
    private final JPasswordField confirmAdminPasswordField = new JPasswordField(20);
    private final JCheckBox showAdminChange = new JCheckBox(Messages.getString("ServerAdminDialog.show"));
    private final JButton changeAdminPasswordButton = new JButton(
          Messages.getString("ServerAdminDialog.changeAdminPassword"));

    private final JPasswordField newPasswordField = new JPasswordField(20);
    private final JPasswordField confirmPasswordField = new JPasswordField(20);
    private final JCheckBox showServerPassword = new JCheckBox(Messages.getString("ServerAdminDialog.show"));
    private final JButton applyPasswordButton = new JButton(Messages.getString("ServerAdminDialog.applyPassword"));
    private final JButton resetGameButton = new JButton(Messages.getString("ServerAdminDialog.resetGame"));

    private final JComboBox<Player> leftPlayerChoice = new JComboBox<>();
    private final JButton decideButton = new JButton(Messages.getString("ServerAdminDialog.decide"));
    private final GameListener playerListener = new GameListenerAdapter() {
        @Override
        public void gamePlayerChange(GamePlayerChangeEvent event) {
            SwingUtilities.invokeLater(ServerAdminDialog.this::refreshState);
        }
    };

    public ServerAdminDialog(JFrame owner, Client client) {
        super(owner, Messages.getString("ServerAdminDialog.title"), false);
        this.client = client;

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.PAGE_AXIS));
        int border = UIUtil.scaleForGUI(10);
        content.setBorder(BorderFactory.createEmptyBorder(border, border, border, border));
        content.add(createLoginSection());
        content.add(createAdminPasswordSection());
        content.add(createServerPasswordSection());
        content.add(createGameSection());
        content.add(createPlayersLeftSection());

        JButton closeButton = new JButton(Messages.getString("ServerAdminDialog.close"));
        closeButton.addActionListener(event -> dispose());
        JPanel closeRow = new JPanel();
        closeRow.add(closeButton);
        content.add(closeRow);

        setContentPane(content);
        addToolTips();
        wireActions();
        client.addAdminStatusListener(statusListener);
        client.getGame().addGameListener(playerListener);
        refreshState();
        pack();
        setMinimumSize(UIUtil.scaleForGUI(420, 0));
        setLocationRelativeTo(owner);
    }

    @Override
    public void dispose() {
        client.removeAdminStatusListener(statusListener);
        client.getGame().removeGameListener(playerListener);
        clear(masterPasswordField);
        clear(currentAdminPasswordField);
        clear(newAdminPasswordField);
        clear(confirmAdminPasswordField);
        clear(newPasswordField);
        clear(confirmPasswordField);
        super.dispose();
    }

    private JPanel createLoginSection() {
        JPanel section = titledSection("ServerAdminDialog.loginSection");
        GridBagConstraints constraints = rowConstraints();
        defaultWarning.setFont(defaultWarning.getFont().deriveFont(Font.BOLD));
        defaultWarning.setForeground(UIUtil.uiLightRed());
        section.add(defaultWarning, wide(constraints, 0));
        section.add(statusLabel, wide(constraints, 1));
        addRow(section, constraints, 2, "ServerAdminDialog.masterPassword", masterPasswordField);
        section.add(showMasterPassword, at(constraints, 1, 3));
        section.add(logInButton, at(constraints, 1, 4));
        return section;
    }

    private JPanel createAdminPasswordSection() {
        JPanel section = titledSection("ServerAdminDialog.adminPasswordSection");
        GridBagConstraints constraints = rowConstraints();
        section.add(new JLabel(Messages.getString("ServerAdminDialog.adminPasswordHelp")), wide(constraints, 0));
        addRow(section, constraints, 1, "ServerAdminDialog.currentAdminPassword", currentAdminPasswordField);
        addRow(section, constraints, 2, "ServerAdminDialog.newAdminPassword", newAdminPasswordField);
        addRow(section, constraints, 3, "ServerAdminDialog.confirmPassword", confirmAdminPasswordField);
        section.add(showAdminChange, at(constraints, 1, 4));
        section.add(changeAdminPasswordButton, at(constraints, 1, 5));
        return section;
    }

    private JPanel createServerPasswordSection() {
        JPanel section = titledSection("ServerAdminDialog.passwordSection");
        GridBagConstraints constraints = rowConstraints();
        addRow(section, constraints, 0, "ServerAdminDialog.newPassword", newPasswordField);
        addRow(section, constraints, 1, "ServerAdminDialog.confirmPassword", confirmPasswordField);
        section.add(showServerPassword, at(constraints, 1, 2));
        JLabel blankNote = new JLabel(Messages.getString("ServerAdminDialog.blankMeansNone"));
        blankNote.setForeground(UIManager.getColor("Label.disabledForeground"));
        section.add(blankNote, wide(constraints, 3));
        section.add(applyPasswordButton, at(constraints, 1, 4));
        return section;
    }

    private JPanel createGameSection() {
        JPanel section = titledSection("ServerAdminDialog.gameSection");
        section.add(resetGameButton, at(rowConstraints(), 0, 0));
        return section;
    }

    private JPanel createPlayersLeftSection() {
        JPanel section = titledSection("ServerAdminDialog.playersLeftSection");
        GridBagConstraints constraints = rowConstraints();
        addRow(section, constraints, 0, "ServerAdminDialog.playerLeft", leftPlayerChoice);
        section.add(decideButton, at(constraints, 1, 1));
        leftPlayerChoice.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                  boolean isSelected, boolean cellHasFocus) {
                String text = (value instanceof Player player) ? player.getName() : "";
                return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
            }
        });
        return section;
    }

    private void addToolTips() {
        masterPasswordField.setToolTipText(Messages.getString("ServerAdminDialog.masterPassword.tooltip",
              AdminLoginProof.DEFAULT_PASSWORD));
        showMasterPassword.setToolTipText(Messages.getString("ServerAdminDialog.show.tooltip"));
        logInButton.setToolTipText(Messages.getString("ServerAdminDialog.logIn.tooltip"));
        currentAdminPasswordField.setToolTipText(Messages.getString("ServerAdminDialog.currentAdminPassword.tooltip",
              AdminLoginProof.DEFAULT_PASSWORD));
        newAdminPasswordField.setToolTipText(Messages.getString("ServerAdminDialog.newAdminPassword.tooltip",
              AdminLoginProof.MINIMUM_PASSWORD_LENGTH, AdminLoginProof.DEFAULT_PASSWORD));
        confirmAdminPasswordField.setToolTipText(Messages.getString("ServerAdminDialog.confirmAdminPassword.tooltip"));
        showAdminChange.setToolTipText(Messages.getString("ServerAdminDialog.show.tooltip"));
        changeAdminPasswordButton.setToolTipText(Messages.getString("ServerAdminDialog.changeAdminPassword.tooltip"));
        newPasswordField.setToolTipText(Messages.getString("ServerAdminDialog.newPassword.tooltip"));
        confirmPasswordField.setToolTipText(Messages.getString("ServerAdminDialog.confirmPassword.tooltip"));
        showServerPassword.setToolTipText(Messages.getString("ServerAdminDialog.show.tooltip"));
        applyPasswordButton.setToolTipText(Messages.getString("ServerAdminDialog.applyPassword.tooltip"));
        resetGameButton.setToolTipText(Messages.getString("ServerAdminDialog.resetGame.tooltip"));
    }

    private void wireActions() {
        showMasterPassword.addActionListener(event -> showText(showMasterPassword.isSelected(), masterPasswordField));
        showAdminChange.addActionListener(event -> showText(showAdminChange.isSelected(), currentAdminPasswordField,
              newAdminPasswordField, confirmAdminPasswordField));
        showServerPassword.addActionListener(event -> showText(showServerPassword.isSelected(), newPasswordField,
              confirmPasswordField));
        logInButton.addActionListener(event -> logIn());
        masterPasswordField.addActionListener(event -> logIn());
        changeAdminPasswordButton.addActionListener(event -> changeAdminPassword());
        applyPasswordButton.addActionListener(event -> applyServerPassword());
        resetGameButton.addActionListener(event -> resetGame());
        decideButton.addActionListener(event -> {
            if (leftPlayerChoice.getSelectedItem() instanceof Player player) {
                client.requestPlayerLeftPrompt(player.getId());
            }
        });
    }

    private void logIn() {
        char[] password = masterPasswordField.getPassword();
        try {
            if (password.length == 0) {
                JOptionPane.showMessageDialog(this, Messages.getString("ServerAdminDialog.masterPasswordEmpty"),
                      getTitle(), JOptionPane.WARNING_MESSAGE);
                return;
            }
            statusLabel.setText(Messages.getString("ServerAdminDialog.status.loggingIn"));
            client.requestAdminLogin(password);
            clear(masterPasswordField);
        } finally {
            Arrays.fill(password, ' ');
        }
    }

    private void changeAdminPassword() {
        char[] currentPassword = currentAdminPasswordField.getPassword();
        char[] newPassword = newAdminPasswordField.getPassword();
        char[] confirmation = confirmAdminPasswordField.getPassword();
        try {
            String warning = null;
            if (currentPassword.length == 0) {
                warning = Messages.getString("ServerAdminDialog.currentAdminPasswordEmpty");
            } else if (!Arrays.equals(newPassword, confirmation)) {
                warning = Messages.getString("ServerAdminDialog.mismatch");
            } else if (newPassword.length < AdminLoginProof.MINIMUM_PASSWORD_LENGTH) {
                warning = Messages.getString("ServerAdminDialog.adminPasswordTooShort",
                      AdminLoginProof.MINIMUM_PASSWORD_LENGTH);
            } else if (AdminLoginProof.isDefaultPassword(newPassword)) {
                warning = Messages.getString("ServerAdminDialog.adminPasswordIsDefault",
                      AdminLoginProof.DEFAULT_PASSWORD);
            }
            if (warning != null) {
                JOptionPane.showMessageDialog(this, warning, getTitle(), JOptionPane.WARNING_MESSAGE);
                return;
            }
            statusLabel.setText(Messages.getString("ServerAdminDialog.status.changing"));
            client.requestAdminPasswordChange(currentPassword, newPassword);
            clear(currentAdminPasswordField);
            clear(newAdminPasswordField);
            clear(confirmAdminPasswordField);
        } finally {
            Arrays.fill(currentPassword, ' ');
            Arrays.fill(newPassword, ' ');
            Arrays.fill(confirmation, ' ');
        }
    }

    private void applyServerPassword() {
        char[] newPassword = newPasswordField.getPassword();
        char[] confirmation = confirmPasswordField.getPassword();
        try {
            if (!Arrays.equals(newPassword, confirmation)) {
                JOptionPane.showMessageDialog(this, Messages.getString("ServerAdminDialog.mismatch"), getTitle(),
                      JOptionPane.WARNING_MESSAGE);
                return;
            }
            String password = new String(newPassword).trim();
            if (password.contains(" ")) {
                JOptionPane.showMessageDialog(this, Messages.getString("ServerAdminDialog.noSpaces"), getTitle(),
                      JOptionPane.WARNING_MESSAGE);
                return;
            }
            String confirmKey = password.isEmpty()
                  ? "ServerAdminDialog.confirmRemove"
                  : "ServerAdminDialog.confirmSet";
            int choice = JOptionPane.showConfirmDialog(this, Messages.getString(confirmKey), getTitle(),
                  JOptionPane.OK_CANCEL_OPTION);
            if (choice != JOptionPane.OK_OPTION) {
                return;
            }
            client.sendChat(password.isEmpty() ? "/serverPassword remove" : "/serverPassword set " + password);
            clear(newPasswordField);
            clear(confirmPasswordField);
        } finally {
            Arrays.fill(newPassword, ' ');
            Arrays.fill(confirmation, ' ');
        }
    }

    private void resetGame() {
        int choice = JOptionPane.showConfirmDialog(this, Messages.getString("ServerAdminDialog.confirmReset"),
              getTitle(), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.OK_OPTION) {
            client.sendChat("/reset");
        }
    }

    /** Enables what the admin may use, and says where the login stands. */
    private void refreshState() {
        boolean isAdmin = client.isAdmin();
        boolean hasAdminLogin = client.serverHasAdminLogin();
        String statusKey;
        if (isAdmin) {
            statusKey = "ServerAdminDialog.status.admin";
        } else if (hasAdminLogin) {
            statusKey = "ServerAdminDialog.status.notAdmin";
        } else {
            statusKey = "ServerAdminDialog.status.noAdminLogin";
        }
        statusLabel.setText(Messages.getString(statusKey));
        defaultWarning.setVisible(hasAdminLogin && client.serverUsesDefaultAdminPassword());
        boolean canLogIn = hasAdminLogin && !isAdmin;
        masterPasswordField.setEnabled(canLogIn);
        showMasterPassword.setEnabled(canLogIn);
        logInButton.setEnabled(canLogIn);
        currentAdminPasswordField.setEnabled(isAdmin);
        newAdminPasswordField.setEnabled(isAdmin);
        confirmAdminPasswordField.setEnabled(isAdmin);
        showAdminChange.setEnabled(isAdmin);
        changeAdminPasswordButton.setEnabled(isAdmin);
        newPasswordField.setEnabled(isAdmin);
        confirmPasswordField.setEnabled(isAdmin);
        showServerPassword.setEnabled(isAdmin);
        applyPasswordButton.setEnabled(isAdmin);
        resetGameButton.setEnabled(isAdmin);
        refreshPlayersLeft(isAdmin);
        if (isDisplayable()) {
            pack();
        }
    }

    /**
     * Lists the players who left with units still in play; the Game Master or the admin can reopen the question.
     */
    private void refreshPlayersLeft(boolean isAdmin) {
        Object selected = leftPlayerChoice.getSelectedItem();
        leftPlayerChoice.removeAllItems();
        for (Player player : client.getGame().getPlayersList()) {
            if (player.isGhost() && (client.getGame().getEntitiesOwnedBy(player) > 0)) {
                leftPlayerChoice.addItem(player);
            }
        }
        if (selected != null) {
            leftPlayerChoice.setSelectedItem(selected);
        }
        Player localPlayer = client.getLocalPlayer();
        boolean canDecide = isAdmin || ((localPlayer != null) && localPlayer.isGameMaster());
        boolean hasPlayersLeft = leftPlayerChoice.getItemCount() > 0;
        String tipKey;
        if (!canDecide) {
            tipKey = "ServerAdminDialog.playerLeft.notAllowed";
        } else if (!hasPlayersLeft) {
            tipKey = "ServerAdminDialog.playerLeft.none";
        } else {
            tipKey = "ServerAdminDialog.playerLeft.tooltip";
        }
        leftPlayerChoice.setToolTipText(Messages.getString(tipKey));
        decideButton.setToolTipText(Messages.getString(tipKey));
        leftPlayerChoice.setEnabled(canDecide && hasPlayersLeft);
        decideButton.setEnabled(canDecide && hasPlayersLeft);
    }

    private void showText(boolean show, JPasswordField... fields) {
        for (JPasswordField field : fields) {
            field.setEchoChar(show ? (char) 0 : hiddenCharacter);
        }
    }

    private static void clear(JPasswordField field) {
        field.setText("");
    }

    private static JPanel titledSection(String titleKey) {
        JPanel section = new JPanel(new GridBagLayout());
        section.setBorder(BorderFactory.createTitledBorder(Messages.getString(titleKey)));
        return section;
    }

    private static GridBagConstraints rowConstraints() {
        GridBagConstraints constraints = new GridBagConstraints();
        int gap = UIUtil.scaleForGUI(3);
        constraints.insets = new Insets(gap, gap, gap, gap);
        constraints.anchor = GridBagConstraints.LINE_START;
        return constraints;
    }

    private static void addRow(JPanel section, GridBagConstraints constraints, int row, String labelKey,
          JComponent field) {
        JLabel label = new JLabel(Messages.getString(labelKey));
        label.setLabelFor(field);
        section.add(label, at(constraints, 0, row));
        GridBagConstraints fieldConstraints = at(constraints, 1, row);
        fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
        fieldConstraints.weightx = 1;
        section.add(field, fieldConstraints);
    }

    private static GridBagConstraints at(GridBagConstraints template, int column, int row) {
        GridBagConstraints constraints = (GridBagConstraints) template.clone();
        constraints.gridx = column;
        constraints.gridy = row;
        return constraints;
    }

    private static GridBagConstraints wide(GridBagConstraints template, int row) {
        GridBagConstraints constraints = at(template, 0, row);
        constraints.gridwidth = 2;
        return constraints;
    }
}
