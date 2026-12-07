/*
 * Copyright (C) 2021-2026 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.dialogs.buttonDialogs;

import java.awt.*;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Vector;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

import megamek.client.AbstractClient;
import megamek.client.bot.AIType;
import megamek.client.bot.BotClient;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.client.bot.princess.Princess;
import megamek.client.bot.princess.PrincessException;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.ClientGUI;
import megamek.client.ui.enums.DialogResult;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.preference.PreferenceManager;
import megamek.logging.MMLogger;

public class EditBotsDialog extends AbstractButtonDialog {
    private final static MMLogger logger = MMLogger.create(EditBotsDialog.class);

    // replace ghost combo box choices
    private static final int REPLACE_WITH_PRINCESS_INDEX = 1;

    /**
     * Index of the CASPAR replacement choice, present only when the CASPAR bot is enabled.
     *
     * <p>{@code UseCASPAR} defaults to on and is in no settings UI, so the choice is added to the combo box
     * unless it is switched off. When it is off the box is exactly as it was.</p>
     */
    private static final int REPLACE_WITH_CASPAR_INDEX = 2;

    // edit existing local bot combo box choices
    private static final int KICK_INDEX = 1;
    private static final int EDIT_CONFIG_INDEX = 2;

    /** Whether the CASPAR bot is offered as a replacement, from the {@code UseCASPAR} client setting. */
    private final boolean casparAvailable = PreferenceManager.getClientPreferences().getUseCASPAR();

    /** A ClientGUI given to the dialog. */
    private final ClientGUI clientGui;

    /** Convenience field for clientGui.getClient().getGame(). */
    private final Game game;

    /** The id ordered list of displayed ghosts and bots players */
    private List<Player> ghostAndBotPlayers;

    /** Maps a ghost player to the combobox that sets its replacement */
    private final Map<Player, JComboBox<String>> ghostChoosers = new HashMap<>();

    /** Maps a bot player to the combobox that allows it to be edited or kicked */
    private final Map<Player, JComboBox<String>> localBotChoosers = new HashMap<>();
    /** Maps a bot player to the combobox that allows it to be kicked */
    private final Map<Player, JComboBox<String>> remoteBotChoosers = new HashMap<>();

    /** Maps a ghost player to the config button for the bot settings */
    private final Map<Player, JButton> configButtons = new HashMap<>();

    /** Maps a ghost player to bot settings chosen for it */
    private final Map<Player, BehaviorSettings> botConfigs = new HashMap<>();
    private final static String LOCAL = Messages.getString("EditBotsDialog.local");
    private final static String REMOTE = Messages.getString("EditBotsDialog.remote");
    private final static String PRINCESS_NAME = Messages.getString("EditBotsDialog.princess");
    private final static String CASPAR_NAME = Messages.getString("EditBotsDialog.caspar");

    public EditBotsDialog(JFrame frame, ClientGUI clientGUI) {
        super(frame, "EditBotsDialog", "EditBotsDialog.title");
        this.clientGui = clientGUI;
        game = clientGui.getClient().getGame();
        refreshPlayers();
        initialize();
    }

    @Override
    protected void initialize() {
        super.initialize();
        try {
            finalizeInitialization();
        } catch (Exception ex) {
            logger.error(ex,
                  "Error finalizing the EditBotsDialog. Returning the created dialog, but this is likely to cause some oddities.");
        }
    }

    protected void refreshPlayers() {
        ghostAndBotPlayers = game.getPlayersList().stream()
              .filter(client -> client.isGhost() || client.isBot())
              .sorted(Comparator.comparingInt(Player::getId)).collect(Collectors.toList());
        ghostAndBotPlayers.forEach(player -> botConfigs.put(player, new BehaviorSettings()));
    }

    @Override
    protected Container createCenterPane() {
        Vector<String> ghostOptions = new Vector<>();
        ghostOptions.add(Messages.getString("EditBotsDialog.optionDoNotReplace"));
        ghostOptions.add(Messages.getString("EditBotsDialog.optionReplace"));
        if (casparAvailable) {
            ghostOptions.add(Messages.getString("EditBotsDialog.optionReplaceCaspar"));
        }

        Vector<String> localBotOptions = new Vector<>();
        localBotOptions.add(Messages.getString("EditBotsDialog.optionNone"));
        localBotOptions.add(Messages.getString("EditBotsDialog.optionKick"));
        localBotOptions.add(Messages.getString("EditBotsDialog.optionEdit"));

        Vector<String> remoteBotOptions = new Vector<>();
        remoteBotOptions.add(Messages.getString("EditBotsDialog.optionNone"));
        remoteBotOptions.add(Messages.getString("EditBotsDialog.optionKick"));

        var gridPanel = new JPanel();
        gridPanel.setLayout(new GridLayout(0, 5, 2, 2));
        // column labels
        gridPanel.add(new JLabel(Messages.getString("EditBotsDialog.playerNameHeader")));
        gridPanel.add(new JLabel(Messages.getString("EditBotsDialog.playerTypeHeader")));
        gridPanel.add(new JLabel(Messages.getString("EditBotsDialog.chooseActionHeader")));
        gridPanel.add(new JLabel());
        gridPanel.add(new JLabel(Messages.getString("EditBotsDialog.configAvailableHeader")));
        // spacer row
        gridPanel.add(new JSeparator());
        gridPanel.add(new JSeparator());
        gridPanel.add(new JSeparator());
        gridPanel.add(new JSeparator());
        gridPanel.add(new JSeparator());

        // The rows for the ghost players
        Map<String, BehaviorSettings> savedSettings = game.getBotSettings();
        for (Player player : ghostAndBotPlayers) {
            // Name
            gridPanel.add(new JLabel(player.toString()));
            boolean savedSettingsExist = (savedSettings != null) && savedSettings.containsKey(player.getName());

            if (player.isGhost()) {
                gridPanel.add(new JLabel("Ghost"));

                var ghostChooser = new JComboBox<>(ghostOptions);
                ghostChoosers.put(player, ghostChooser);
                if (savedSettingsExist) {
                    // A ghost with saved bot settings was a bot before the save, so default to replacing it
                    // with the same kind of bot the save remembers holding this seat. Saves from before the
                    // type was recorded fall back on the player's preference: CASPAR when it is switched on,
                    // Princess otherwise. A remembered CASPAR with the option switched off falls back to
                    // Princess, since the choice is not in the box.
                    AIType savedType = game.getBotTypes().get(player.getName());
                    boolean casparLeads = (savedType == null)
                          ? casparAvailable
                          : (casparAvailable && (AIType.CASPAR == savedType));
                    ghostChooser.setSelectedIndex(casparLeads
                          ? REPLACE_WITH_CASPAR_INDEX
                          : REPLACE_WITH_PRINCESS_INDEX);
                    botConfigs.put(player, savedSettings.get(player.getName()));
                    try {
                        // Copy to protect the saved settings
                        botConfigs.put(player, savedSettings.get(player.getName()).getCopy());
                    } catch (PrincessException ex) {
                        logger.error(ex, "");
                        // fallback to default
                    }
                }
                ghostChooser.addActionListener(evt -> updateButtonStates());

                var cPanel = new JPanel();
                cPanel.add(ghostChooser);
                gridPanel.add(cPanel);

                gridPanel.add(configButton(player));
                gridPanel.add(restoreButton(player, savedSettingsExist));
            } else if (clientGui.getClient().isLocalBot(player)) {
                AbstractClient bot = clientGui.getClient().getBotClient(player);
                if (bot instanceof Princess princess) {
                    // CASPAR extends Princess, so name the bot by its AI type rather than by the class matched here
                    String botTypeName = switch (princess.getAIType()) {
                        case CASPAR -> CASPAR_NAME;
                        case PRINCESS -> PRINCESS_NAME;
                    };
                    gridPanel.add(new JLabel(LOCAL + ' ' + botTypeName));
                    try {
                        // Copy to protect the current settings
                        botConfigs.put(player, princess.getBehaviorSettings().getCopy());
                    } catch (PrincessException e) {
                        logger.error(e, "");
                        // fallback to default
                    }

                    var botChooser = new JComboBox<>(localBotOptions);
                    localBotChoosers.put(player, botChooser);
                    botChooser.setSelectedIndex(0);
                    botChooser.addActionListener(e -> updateButtonStates());

                    var cPanel = new JPanel();
                    cPanel.add(botChooser);
                    gridPanel.add(cPanel);

                    gridPanel.add(configButton(player));
                    gridPanel.add(restoreButton(player, savedSettingsExist));
                } else if (bot == null) {
                    gridPanel.add(new JLabel(LOCAL + " Null Bot"));
                    gridPanel.add(new JLabel());
                    gridPanel.add(new JLabel());
                    gridPanel.add(new JLabel());
                } else {
                    // Not a Ghost or Princess, something else
                    gridPanel.add(new JLabel(LOCAL + ' ' + bot.getClass()));
                    gridPanel.add(new JLabel());
                    gridPanel.add(new JLabel());
                    gridPanel.add(new JLabel());
                }
            } else if (player.isBot()) {
                gridPanel.add(new JLabel(REMOTE + " Bot"));
                var botChooser = new JComboBox<>(remoteBotOptions);
                remoteBotChoosers.put(player, botChooser);
                botChooser.setSelectedIndex(0);
                var cPanel = new JPanel();
                cPanel.add(botChooser);
                gridPanel.add(cPanel);
                gridPanel.add(new JLabel());
                gridPanel.add(new JLabel());
            } else {
                gridPanel.add(new JLabel(
                      (clientGui.getClient().getLocalPlayer().equals(player) ? LOCAL : REMOTE) + ' '
                            + (player.isGameMaster() ? "GM" : player.isObserver() ? "Observer" : "Player")));
                gridPanel.add(new JLabel());
                gridPanel.add(new JLabel());
                gridPanel.add(new JLabel());
            }
        }

        updateButtonStates();

        var result = new JPanel(new FlowLayout(FlowLayout.LEFT));
        result.setBorder(new EmptyBorder(10, 20, 40, 20));
        result.add(gridPanel);

        return new JScrollPane(result);
    }

    private JComponent configButton(Player player) {
        var princessConfigButton = new JButton(Messages.getString("EditBotsDialog.config"));
        configButtons.put(player, princessConfigButton);
        princessConfigButton.addActionListener(e -> callConfig(player));

        var panel = new JPanel();
        panel.add(princessConfigButton);
        return panel;
    }

    private JComponent restoreButton(Player player, boolean savedSettingsExist) {
        if (savedSettingsExist) {
            JButton restoreButton = new JButton(Messages.getString("EditBotsDialog.configAvailable"));
            restoreButton.addActionListener(e -> callRestoreConfig(player));

            var rPanel = new JPanel();
            rPanel.add(restoreButton);
            return rPanel;
        } else {
            return new JLabel();
        }
    }

    /**
     * Called from the config buttons. Opens a BotConfig Dialog and saves the result, if any. The dialog's
     * own AI chooser is shown locked to the type this row will actually produce - the row's dropdown (for a
     * ghost) or the running bot's real type - because the type decision belongs to this dialog, not that one.
     */
    private void callConfig(Player botOrGhost) {
        var bcd = new BotConfigDialog(getFrame(), botOrGhost.getName(), botConfigs.get(botOrGhost), clientGui,
              configuredTypeOf(botOrGhost));
        bcd.setVisible(true);
        if (bcd.getResult() == DialogResult.CONFIRMED) {
            botConfigs.put(botOrGhost, bcd.getBehaviorSettings());
            if (localBotChoosers.containsKey(botOrGhost)) {
                localBotChoosers.get(botOrGhost).setSelectedIndex(EDIT_CONFIG_INDEX);
            }
        }
    }

    /**
     * The AI type this dialog is set to produce for the given row: a ghost's replacement choice from its
     * dropdown, or the actual type of an already-running local bot.
     */
    private AIType configuredTypeOf(Player botOrGhost) {
        if (ghostChoosers.containsKey(botOrGhost)) {
            return (ghostChoosers.get(botOrGhost).getSelectedIndex() == REPLACE_WITH_CASPAR_INDEX)
                  ? AIType.CASPAR
                  : AIType.PRINCESS;
        }
        if (clientGui.getLocalBots().get(botOrGhost.getName()) instanceof BotClient botClient) {
            return botClient.getAIType();
        }
        return AIType.PRINCESS;
    }

    private void callRestoreConfig(Player botOrGhost) {
        Map<String, BehaviorSettings> savedSettings = game.getBotSettings();
        if ((savedSettings != null) && savedSettings.containsKey(botOrGhost.getName())) {
            try {
                // Don't change the existing saved settings
                botConfigs.put(botOrGhost, savedSettings.get(botOrGhost.getName()).getCopy());
            } catch (PrincessException e) {
                logger.error(e, "");
                // fallback to default
            }
        }
    }

    /**
     * Updates the config button enabled states (only enabled when a bot replacement is selected). CASPAR extends
     * Princess and consumes the same {@link BehaviorSettings}, so the config button applies to both choices.
     */
    private void updateButtonStates() {
        for (Player ghost : ghostChoosers.keySet()) {
            JButton button = configButtons.get(ghost);
            int selected = ghostChoosers.get(ghost).getSelectedIndex();
            boolean botReplacementSelected = (selected == REPLACE_WITH_PRINCESS_INDEX)
                  || (selected == REPLACE_WITH_CASPAR_INDEX);
            button.setEnabled(botReplacementSelected);
        }

        for (Player bot : localBotChoosers.keySet()) {
            JButton button = configButtons.get(bot);
            button.setEnabled(localBotChoosers.get(bot).getSelectedIndex() != KICK_INDEX);
        }
    }

    /**
     * @return the result of the dialog with respect to ghost players to be replaced by bots (Princess or CASPAR). The
     *       returned map links zero, one or more BehaviorSettings (a bot configuration) to the ghost player name they
     *       were chosen for. The returned map only includes entries for those ghost players that had a bot replacement
     *       selected; {@link #getNewBotTypes()} reports which AI was chosen for each. The result may be empty, but not
     *       null.
     */
    public Map<String, BehaviorSettings> getNewBots() {
        var result = new HashMap<String, BehaviorSettings>();
        for (Player ghost : ghostChoosers.keySet()) {
            JComboBox<String> chooser = ghostChoosers.get(ghost);
            int selected = chooser.getSelectedIndex();
            if ((selected == REPLACE_WITH_PRINCESS_INDEX) || (selected == REPLACE_WITH_CASPAR_INDEX)) {
                result.put(ghost.getName(), botConfigs.get(ghost));
            }
        }
        return result;
    }

    /**
     * Which AI each replaced ghost was assigned, for the same players {@link #getNewBots()} returns.
     *
     * @return a map of ghost player name to the chosen {@link AIType}; never null, possibly empty
     */
    public Map<String, AIType> getNewBotTypes() {
        var result = new HashMap<String, AIType>();
        for (Player ghost : ghostChoosers.keySet()) {
            int selected = ghostChoosers.get(ghost).getSelectedIndex();
            if (selected == REPLACE_WITH_PRINCESS_INDEX) {
                result.put(ghost.getName(), AIType.PRINCESS);
            } else if (selected == REPLACE_WITH_CASPAR_INDEX) {
                result.put(ghost.getName(), AIType.CASPAR);
            }
        }
        return result;
    }

    /**
     * @return the result of the dialog with respect to Princess bots whose configuration is to be changed The returned
     *       map links zero, one or more BehaviorSettings (a Princess configuration) to the Princess player name they
     *       were chosen for. The returned map only includes entries for those Princess players that had the Edit option
     *       selected. The result may be empty, but not null.
     */
    public Map<String, BehaviorSettings> getChangedBots() {
        // All local bots with edited configs option selected
        var result = new HashMap<String, BehaviorSettings>();
        for (Player bot : localBotChoosers.keySet()) {
            JComboBox<String> chooser = localBotChoosers.get(bot);
            if (chooser.getSelectedIndex() == EDIT_CONFIG_INDEX) {
                result.put(bot.getName(), botConfigs.get(bot));
            }
        }
        return result;
    }

    /**
     * Returns the result of the dialog with respect to selected princess bots to be kicked The result may be empty, but
     * not null.
     *
     * @return a Set of bot player names to be kicked. May be empty but not null
     */
    public Set<String> getKickBots() {
        var result = new HashSet<String>();
        for (Player bot : localBotChoosers.keySet()) {
            JComboBox<String> chooser = localBotChoosers.get(bot);
            if (chooser.getSelectedIndex() == KICK_INDEX) {
                result.add(bot.getName());
            }
        }
        for (Player bot : remoteBotChoosers.keySet()) {
            JComboBox<String> chooser = remoteBotChoosers.get(bot);
            if (chooser.getSelectedIndex() == KICK_INDEX) {
                result.add(bot.getName());
            }
        }
        return result;
    }
}
