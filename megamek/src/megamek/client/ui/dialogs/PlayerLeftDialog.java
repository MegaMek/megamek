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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.WindowConstants;

import megamek.client.Client;
import megamek.client.bot.AIType;
import megamek.client.ui.Messages;
import megamek.client.ui.comboBoxes.SearchableComboBox;
import megamek.client.ui.util.UIUtil;
import megamek.common.Player;
import megamek.common.net.enums.PlayerLeftChoice;

/**
 * Asks the Game Master, or the server admin, what happens to the force of a player who left mid-game: a bot in their
 * place, a teammate taking it at the end of the round, every unit destroyed where it stands, or waiting for them.
 * Closing the window waits. The server closes the dialog when the question is settled elsewhere, for example when
 * the player comes back.
 */
public class PlayerLeftDialog extends JDialog {
    private static final String DEFAULT_BEHAVIOR = "DEFAULT";

    private final Client client;
    private final int playerId;
    private final String playerName;

    private final JRadioButton replaceOption = new JRadioButton(Messages.getString("PlayerLeftDialog.replace"));
    private final JRadioButton giveOption = new JRadioButton(Messages.getString("PlayerLeftDialog.give"));
    private final JRadioButton killOption = new JRadioButton(Messages.getString("PlayerLeftDialog.kill"));
    private final JRadioButton waitOption = new JRadioButton(Messages.getString("PlayerLeftDialog.wait"));
    private final JComboBox<AIType> botTypeChoice = new JComboBox<>(AIType.values());
    private final SearchableComboBox<String> behaviorChoice;
    private final JComboBox<Player> teammateChoice = new JComboBox<>();
    private final JButton applyButton = new JButton(Messages.getString("PlayerLeftDialog.apply"));

    /** Set once an answer is sent or the server settled the question, so closing the window sends nothing more. */
    private boolean isSettled;

    /**
     * @param owner         the frame to centre on
     * @param client        the client that answers the server
     * @param playerId      the player who left
     * @param teammateIds   the connected human teammates who could take the force
     * @param behaviorNames the bot behaviors the server knows
     */
    public PlayerLeftDialog(JFrame owner, Client client, int playerId, int[] teammateIds, String[] behaviorNames) {
        super(owner, Messages.getString("PlayerLeftDialog.title"), false);
        this.client = client;
        this.playerId = playerId;
        Player player = client.getGame().getPlayer(playerId);
        playerName = (player == null) ? String.valueOf(playerId) : player.getName();
        int unitCount = (player == null) ? 0 : client.getGame().getEntitiesOwnedBy(player);

        List<String> behaviors = new ArrayList<>(Arrays.asList(behaviorNames));
        if (!behaviors.contains(DEFAULT_BEHAVIOR)) {
            behaviors.addFirst(DEFAULT_BEHAVIOR);
        }
        behaviorChoice = new SearchableComboBox<>("choPlayerLeftBehavior", behaviors, Function.identity());
        behaviorChoice.setSelectedItem(DEFAULT_BEHAVIOR);
        for (int teammateId : teammateIds) {
            Player teammate = client.getGame().getPlayer(teammateId);
            if (teammate != null) {
                teammateChoice.addItem(teammate);
            }
        }

        JPanel content = new JPanel(new GridBagLayout());
        int border = UIUtil.scaleForGUI(10);
        content.setBorder(BorderFactory.createEmptyBorder(border, border, border, border));
        GridBagConstraints constraints = new GridBagConstraints();
        int gap = UIUtil.scaleForGUI(3);
        constraints.insets = new Insets(gap, gap, gap, gap);
        constraints.anchor = GridBagConstraints.LINE_START;

        content.add(new JLabel(Messages.getString("PlayerLeftDialog.explanation", playerName, unitCount)),
              wide(constraints, 0));
        content.add(replaceOption, wide(constraints, 1));
        addRow(content, constraints, 2, "PlayerLeftDialog.botType", botTypeChoice);
        addRow(content, constraints, 3, "PlayerLeftDialog.behavior", behaviorChoice);
        content.add(giveOption, wide(constraints, 4));
        addRow(content, constraints, 5, "PlayerLeftDialog.teammate", teammateChoice);
        content.add(killOption, wide(constraints, 6));
        content.add(waitOption, wide(constraints, 7));
        JPanel buttonRow = new JPanel();
        buttonRow.add(applyButton);
        content.add(buttonRow, wide(constraints, 8));

        ButtonGroup options = new ButtonGroup();
        options.add(replaceOption);
        options.add(giveOption);
        options.add(killOption);
        options.add(waitOption);
        waitOption.setSelected(true);

        botTypeChoice.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                  boolean isSelected, boolean cellHasFocus) {
                String text = (value instanceof AIType aiType)
                      ? Messages.getString("PlayerLeft.bot." + aiType.name())
                      : "";
                return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
            }
        });
        teammateChoice.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                  boolean isSelected, boolean cellHasFocus) {
                String text = (value instanceof Player teammate) ? teammate.getName() : "";
                return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
            }
        });

        addToolTips(teammateChoice.getItemCount() > 0);
        giveOption.setEnabled(teammateChoice.getItemCount() > 0);
        replaceOption.addActionListener(event -> refreshFields());
        giveOption.addActionListener(event -> refreshFields());
        killOption.addActionListener(event -> refreshFields());
        waitOption.addActionListener(event -> refreshFields());
        applyButton.addActionListener(event -> apply());
        refreshFields();

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                answer(PlayerLeftChoice.WAIT);
            }
        });
        setContentPane(content);
        pack();
        setMinimumSize(UIUtil.scaleForGUI(420, 0));
        setLocationRelativeTo(owner);
    }

    /**
     * @return the player this dialog asks about
     */
    public int getPlayerId() {
        return playerId;
    }

    /**
     * The server settled the question (a choice was made, or the player came back): closes without answering.
     */
    public void settledElsewhere() {
        isSettled = true;
        dispose();
    }

    private void addToolTips(boolean hasTeammates) {
        replaceOption.setToolTipText(Messages.getString("PlayerLeftDialog.replace.tooltip"));
        botTypeChoice.setToolTipText(Messages.getString("PlayerLeftDialog.botType.tooltip"));
        String behaviorTip = Messages.getString("PlayerLeftDialog.behavior.tooltip");
        behaviorChoice.setToolTipText(behaviorTip);
        if (behaviorChoice.getEditor().getEditorComponent() instanceof JComponent editor) {
            editor.setToolTipText(behaviorTip);
        }
        String giveTip = Messages.getString(hasTeammates
              ? "PlayerLeftDialog.give.tooltip"
              : "PlayerLeftDialog.give.noTeammates");
        giveOption.setToolTipText(giveTip);
        teammateChoice.setToolTipText(giveTip);
        killOption.setToolTipText(Messages.getString("PlayerLeftDialog.kill.tooltip"));
        waitOption.setToolTipText(Messages.getString("PlayerLeftDialog.wait.tooltip"));
        applyButton.setToolTipText(Messages.getString("PlayerLeftDialog.apply.tooltip"));
    }

    private void refreshFields() {
        botTypeChoice.setEnabled(replaceOption.isSelected());
        behaviorChoice.setEnabled(replaceOption.isSelected());
        teammateChoice.setEnabled(giveOption.isSelected());
    }

    private void apply() {
        if (replaceOption.isSelected()) {
            answer(PlayerLeftChoice.REPLACE_WITH_BOT);
        } else if (giveOption.isSelected()) {
            answer(PlayerLeftChoice.GIVE_TO_TEAMMATE);
        } else if (killOption.isSelected()) {
            int confirmation = JOptionPane.showConfirmDialog(this,
                  Messages.getString("PlayerLeftDialog.kill.confirm", playerName), getTitle(),
                  JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (confirmation == JOptionPane.OK_OPTION) {
                answer(PlayerLeftChoice.KILL_IN_PLACE);
            }
        } else {
            answer(PlayerLeftChoice.WAIT);
        }
    }

    private void answer(PlayerLeftChoice choice) {
        if (!isSettled) {
            isSettled = true;
            int teammateId = (choice == PlayerLeftChoice.GIVE_TO_TEAMMATE)
                  && (teammateChoice.getSelectedItem() instanceof Player teammate)
                  ? teammate.getId()
                  : Player.PLAYER_NONE;
            boolean isBot = choice == PlayerLeftChoice.REPLACE_WITH_BOT;
            String botType = (isBot && (botTypeChoice.getSelectedItem() instanceof AIType aiType))
                  ? aiType.name()
                  : "";
            String behavior = (isBot && (behaviorChoice.getSelectedItem() instanceof String name)) ? name : "";
            client.sendPlayerLeftDecision(playerId, choice, teammateId, botType, behavior);
        }
        dispose();
    }

    private static void addRow(JPanel panel, GridBagConstraints template, int row, String labelKey,
          JComponent field) {
        JLabel label = new JLabel(Messages.getString(labelKey));
        label.setLabelFor(field);
        GridBagConstraints labelConstraints = at(template, 0, row);
        labelConstraints.insets = new Insets(template.insets.top, UIUtil.scaleForGUI(24), template.insets.bottom,
              template.insets.right);
        panel.add(label, labelConstraints);
        GridBagConstraints fieldConstraints = at(template, 1, row);
        fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
        fieldConstraints.weightx = 1;
        panel.add(field, fieldConstraints);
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
