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

package megamek.client.ui.clientGUI;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.util.List;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;

import jakarta.annotation.Nullable;
import megamek.client.Client;
import megamek.client.ui.Messages;
import megamek.client.ui.dialogs.ClientCommandDialog;
import megamek.client.ui.dialogs.GameMasterPlayerSetupDialog;
import megamek.client.ui.util.UIUtil;
import megamek.common.Player;
import megamek.common.options.OptionsConstants;
import megamek.common.preference.PreferenceManager;
import megamek.logging.MMLogger;
import megamek.server.commands.GameMasterPingCommand;
import megamek.server.commands.KickCommand;
import megamek.server.commands.PingCommand;

/**
 * Builds the popup menu of the Commands button in the game commands strip: the game-level commands (declaring
 * victory, conceding, skipping a stuck turn, resetting the server to the lobby, kicking a player, pinging a player,
 * checking remaining battle value) and, below them, the Game Master role and its tools.
 *
 * <p>Every entry is a server chat command, the same one a player could type into the chat box, so the server keeps
 * deciding what is allowed. The menu is rebuilt on every click, because who holds the Game Master role can change from
 * turn to turn.</p>
 */
public class GameCommandsMenu {
    private static final MMLogger LOGGER = MMLogger.create(GameCommandsMenu.class);

    private static final String COMMAND_VICTORY = "/victory";
    private static final String COMMAND_DEFEAT = "/defeat";
    private static final String COMMAND_SKIP = "/skip";
    private static final String COMMAND_RESET = "/reset";
    private static final String COMMAND_CHECK_BV = "/checkbv";
    private static final String COMMAND_CHECK_BV_TEAM = "/checkbvTeam";
    private static final String COMMAND_GAME_MASTER = "/gm";
    private static final String COMMAND_ALLOW_GAME_MASTER = "/allowGM";
    private static final String COMMAND_DENY_GAME_MASTER = "/denyGM";
    private static final String COMMAND_CANCEL_GAME_MASTER = "/cancelGM";

    /** Width of the password box in the Request Victory and Reset Game confirmations, in characters */
    private static final int PASSWORD_FIELD_COLUMNS = 16;
    /** Unscaled gap between the parts of those confirmations; scaled through {@link UIUtil#scaleForGUI(int)} */
    private static final int PANEL_GAP = 8;

    private final ClientGUI clientGUI;

    /**
     * Creates the builder for the game commands popup menu.
     *
     * @param clientGUI The client GUI the commands are sent from and the confirmations are shown on
     */
    public GameCommandsMenu(ClientGUI clientGUI) {
        this.clientGUI = clientGUI;
    }

    /**
     * Builds the game commands popup menu for the current state of the game.
     *
     * @return The popup menu to show under the Commands button
     */
    public JPopupMenu createPopup() {
        JPopupMenu popup = new JPopupMenu();
        Player localPlayer = getClient().getLocalPlayer();
        Player gameMaster = findGameMaster(getClient().getGame().getPlayersList());
        addGameCommands(popup, localPlayer, gameMaster);
        addGameMasterCommands(popup, localPlayer, gameMaster);
        return popup;
    }

    /**
     * Adds the game-level commands. Declaring victory, conceding and the battle value checks are offered to every
     * player. The disruptive commands - skipping a turn, resetting the game and kicking a player - follow the Game
     * Master: while a player holds the role, only that player is offered them, so an ordinary player cannot undermine
     * the Game Master's control of the game. When nobody holds the role, every player is offered them, because in a
     * game without a Game Master (a solo game against bots, a casual game) any player may need to unstick a turn,
     * reset an abandoned game or drop a hung connection.
     *
     * @param popup       The popup menu to add the commands to
     * @param localPlayer The player this client belongs to
     * @param gameMaster  The player holding the Game Master role, or {@code null} when nobody holds it
     */
    private void addGameCommands(JPopupMenu popup, Player localPlayer, @Nullable Player gameMaster) {
        popup.add(createPasswordedCommandItem("RequestVictory", COMMAND_VICTORY));
        popup.add(createConfirmedCommandItem("AdmitDefeat", COMMAND_DEFEAT));
        if (showsDisruptiveCommands(localPlayer, gameMaster)) {
            popup.add(createConfirmedCommandItem("SkipTurn", COMMAND_SKIP));
            popup.add(createPasswordedCommandItem("ResetGame", COMMAND_RESET));
            popup.add(createKickItem());
        } else {
            LOGGER.debug("[GameCommands] {}: skip, reset and kick hidden - {} holds the Game Master role",
                  localPlayer.getName(), gameMaster.getName());
        }
        popup.addSeparator();
        popup.add(createPingMenu(localPlayer));
        popup.addSeparator();
        popup.add(createCommandItem("CheckBvPlayers", COMMAND_CHECK_BV));
        popup.add(createCommandItem("CheckBvTeams", COMMAND_CHECK_BV_TEAM));
        popup.addSeparator();
        popup.add(createReportBugItem());
    }

    /**
     * Creates the Report a Bug item. Unlike its neighbours this sends no chat command; it opens the bug report helper,
     * which can package the running game and its logs into a single archive. It is offered here because the Commands
     * button sits above the board throughout play, so a player who has just seen something go wrong can reach the
     * reporting tools without leaving the game to hunt through the menu bar.
     *
     * @return The Report a Bug menu item
     */
    private JMenuItem createReportBugItem() {
        JMenuItem reportBugItem = new JMenuItem(Messages.getString("GameCommands.ReportBug.title"));
        reportBugItem.setToolTipText(Messages.getString("GameCommands.ReportBug.tooltip"));
        reportBugItem.addActionListener(event -> BugReportDialog.showWithGameTools(clientGUI.getFrame(),
              this::getClient));
        return reportBugItem;
    }

    /**
     * Adds the Game Master section. The section only exists while the host allows a Game Master at all (the Allow
     * Game Master game option). What it offers depends on who holds the role: the player holding it - who may be an
     * observer refereeing a game they take no side in - gets the tools and can give the role up; a player who does
     * not hold it is told who does, and when nobody holds it the role can be requested. Players who may not hold the
     * role at all (bots) get no section.
     *
     * @param popup       The popup menu to add the section to
     * @param localPlayer The player this client belongs to
     * @param gameMaster  The player holding the Game Master role, or {@code null} when nobody holds it
     */
    private void addGameMasterCommands(JPopupMenu popup, Player localPlayer, @Nullable Player gameMaster) {
        if (!getClient().getGame().getOptions().booleanOption(OptionsConstants.GAME_MASTER_ALLOW)) {
            LOGGER.debug("[GameCommands] no Game Master section - the Allow Game Master game option is off");
            return;
        }
        boolean localPlayerIsGameMaster = localPlayer.equals(gameMaster);

        if (!localPlayerIsGameMaster && !localPlayer.isGameMasterPermitted()) {
            LOGGER.debug("[GameCommands] {}: no Game Master section - this player may not hold the role",
                  localPlayer.getName());
            return;
        }
        popup.addSeparator();

        if (localPlayerIsGameMaster) {
            popup.add(createCommandItem("GiveUpGameMaster", COMMAND_GAME_MASTER));
            popup.add(createPingGameMasterOnlyItem(localPlayer));
            // in the order a gamemaster uses them: somebody has to be set up before there is any point giving them
            // units, because units handed to a player who cannot deploy are stranded
            popup.add(createPlayerSetupItem());
            popup.addSeparator();
            popup.add(createClientActionItem("CommonMenuBar.fileUnitsReinforce",
                  ClientGUI.FILE_UNITS_REINFORCE));
            popup.add(createClientActionItem("CommonMenuBar.fileUnitsReinforceRAT",
                  ClientGUI.FILE_UNITS_REINFORCE_RAT));
            popup.addSeparator();
            popup.add(GameMasterCommandMenu.createSpecialCommandsMenu(clientGUI, null));
        } else if (gameMaster != null) {
            LOGGER.debug("[GameCommands] {}: Game Master tools hidden - {} holds the role",
                  localPlayer.getName(), gameMaster.getName());
            JMenuItem heldByItem = new JMenuItem(Messages.getString("GameCommands.GameMasterHeldBy.title",
                  gameMaster.getName()));
            heldByItem.setToolTipText(Messages.getString("GameCommands.GameMasterHeldBy.tooltip"));
            heldByItem.setEnabled(false);
            popup.add(heldByItem);
        } else {
            // Nobody holds the role: it can be requested, and a pending request can be voted on or taken back.
            // Whether a vote is actually running is only known to the server, so all the vote commands are offered
            // and the server answers in chat when one is used at the wrong time.
            popup.add(createCommandItem("RequestGameMaster", COMMAND_GAME_MASTER));
            popup.add(createCommandItem("AllowGameMaster", COMMAND_ALLOW_GAME_MASTER));
            popup.add(createCommandItem("DenyGameMaster", COMMAND_DENY_GAME_MASTER));
            popup.add(createCommandItem("CancelGameMasterRequest", COMMAND_CANCEL_GAME_MASTER));
        }
    }

    /**
     * Creates the Ping submenu: "Everyone" first, then one entry for each other connected player. Each entry sends
     * {@code /ping}, so the server applies the cooldown and the Game Master's limit. While a Game Master has limited
     * pings to themselves, the submenu is greyed out for everyone else and its tooltip says why.
     *
     * @param localPlayer The player this client belongs to
     *
     * @return The Ping submenu
     */
    private JMenu createPingMenu(Player localPlayer) {
        JMenu pingMenu = new JMenu(Messages.getString("GameCommands.Ping.title"));
        pingMenu.setToolTipText(Messages.getString("GameCommands.Ping.tooltip"));
        Player restrictingGameMaster = PingCommand.findRestrictingGameMaster(getClient().getGame().getPlayersList());
        if ((restrictingGameMaster != null) && !restrictingGameMaster.equals(localPlayer)) {
            LOGGER.debug("[PlayerPing] {}: Ping menu greyed out - {} has limited pings to the Game Master",
                  localPlayer.getName(), restrictingGameMaster.getName());
            pingMenu.setToolTipText(Messages.getString("PingCommand.gameMasterOnly",
                  restrictingGameMaster.getName()));
            pingMenu.setEnabled(false);
            return pingMenu;
        }
        pingMenu.add(createPingItem(Messages.getString("PlayerPing.menu.pingEveryone"), null));
        pingMenu.addSeparator();
        for (Player player : getClient().getGame().getPlayersList()) {
            if (!player.equals(localPlayer) && !player.isGhost()) {
                pingMenu.add(createPingItem(player.getName(), player));
            }
        }
        return pingMenu;
    }

    private JMenuItem createPingItem(String title, @Nullable Player target) {
        JMenuItem item = new JMenuItem(title);
        item.addActionListener(event -> sendChatCommand("Ping", PingCommand.commandText(target)));
        return item;
    }

    /**
     * Creates the Game Master's switch that stops everyone else using Ping. It shows the current setting, which every
     * client knows from the Game Master's player update.
     *
     * @param gameMaster The local player, who holds the Game Master role
     *
     * @return The checkbox item
     */
    private JMenuItem createPingGameMasterOnlyItem(Player gameMaster) {
        boolean isLimited = gameMaster.isPingGameMasterOnly();
        JCheckBoxMenuItem item = new JCheckBoxMenuItem(Messages.getString("GameCommands.PingGameMasterOnly.title"),
              isLimited);
        item.setToolTipText(Messages.getString("GameCommands.PingGameMasterOnly.tooltip"));
        item.addActionListener(event -> sendChatCommand("PingGameMasterOnly",
              GameMasterPingCommand.commandText(!isLimited)));
        return item;
    }

    /**
     * Creates the Kick Player item. Instead of sending a fixed chat command, it opens the {@link ClientCommandDialog}
     * input form built from {@link KickCommand}'s own argument definitions: the player to kick and, on a passworded
     * server, the server password. The command is built without a server or game manager, because only its name, help
     * text and argument definitions are read here; the kick itself is run by the server after the dialog sends it as
     * a chat command.
     *
     * @return The created menu item
     */
    private JMenuItem createKickItem() {
        JMenuItem kickItem = new JMenuItem(Messages.getString("GameCommands.KickPlayer.title"));
        kickItem.setToolTipText(Messages.getString("GameCommands.KickPlayer.tooltip"));
        kickItem.addActionListener(event ->
              new ClientCommandDialog(clientGUI.getFrame(), clientGUI, new KickCommand(null, null), null)
                    .setVisible(true));
        return kickItem;
    }

    /**
     * Whether the player is offered the disruptive commands: skipping a turn, resetting the game and kicking a
     * player. While a player holds the Game Master role, they are the only one offered them - this includes a Game
     * Master who is an observer, the referee running a game they take no side in. Without a Game Master - nobody
     * holds the role, or the holder has disconnected and become a ghost - every player is offered them, because
     * there is no authority left to undermine and any player may need to unstick the game.
     *
     * @param localPlayer The player this client belongs to
     * @param gameMaster  The player holding the Game Master role, or {@code null} when nobody holds it
     *
     * @return True when the disruptive commands are offered to this player
     */
    static boolean showsDisruptiveCommands(Player localPlayer, @Nullable Player gameMaster) {
        if ((gameMaster == null) || gameMaster.isGhost()) {
            return true;
        }
        return localPlayer.equals(gameMaster);
    }

    /**
     * Finds the player currently holding the Game Master role.
     *
     * @param players The players in the game
     *
     * @return The Game Master, or {@code null} if no player currently holds the role
     */
    public static @Nullable Player findGameMaster(List<Player> players) {
        for (Player player : players) {
            if (player.isGameMaster()) {
                return player;
            }
        }
        return null;
    }

    /**
     * Opens the dialog that puts a player on a team and gives them a deployment zone.
     *
     * <p>Offered here rather than on a hex, because it is about a player rather than a place. It is what brings
     * somebody who joined a running game into it: without a team they are left out of the turn order, and without a
     * zone their units may arrive anywhere on the map.</p>
     *
     * @return The created menu item
     */
    private JMenuItem createPlayerSetupItem() {
        JMenuItem item = new JMenuItem(Messages.getString("GameMasterPlayerSetupDialog.title"));
        item.addActionListener(event ->
              new GameMasterPlayerSetupDialog(clientGUI.getFrame(), clientGUI, null).setVisible(true));
        return item;
    }

    /**
     * Creates a menu item that runs one of the client's own actions, rather than sending a chat command.
     *
     * <p>The reinforcement dialogs are client actions that already exist; this is what lets them be offered from
     * the Game Master menu without a second copy of them.</p>
     *
     * @param titleKey     The message key for the item's title
     * @param clientAction The client action to run
     *
     * @return the menu item
     */
    private JMenuItem createClientActionItem(String titleKey, String clientAction) {
        JMenuItem item = new JMenuItem(Messages.getString(titleKey));
        item.addActionListener(event -> clientGUI.actionPerformed(
              new ActionEvent(item, ActionEvent.ACTION_PERFORMED, clientAction)));
        return item;
    }

    /**
     * Creates a menu item that sends its chat command straight away.
     *
     * @param messageKey  The resource key prefix for the item's title and tooltip
     * @param chatCommand The chat command to send when the item is chosen
     *
     * @return The created menu item
     */
    private JMenuItem createCommandItem(String messageKey, String chatCommand) {
        JMenuItem commandItem = new JMenuItem(Messages.getString("GameCommands." + messageKey + ".title"));
        commandItem.setToolTipText(Messages.getString("GameCommands." + messageKey + ".tooltip"));
        commandItem.addActionListener(event -> sendChatCommand(messageKey, chatCommand));
        return commandItem;
    }

    /**
     * Creates a menu item that asks for confirmation before sending its chat command. Used for the commands that end
     * the game for everyone, where a misclick cannot be taken back.
     *
     * @param messageKey  The resource key prefix for the item's title, tooltip and confirmation text
     * @param chatCommand The chat command to send once the player confirms
     *
     * @return The created menu item
     */
    private JMenuItem createConfirmedCommandItem(String messageKey, String chatCommand) {
        JMenuItem commandItem = new JMenuItem(Messages.getString("GameCommands." + messageKey + ".title"));
        commandItem.setToolTipText(Messages.getString("GameCommands." + messageKey + ".tooltip"));
        commandItem.addActionListener(event -> {
            boolean confirmed = clientGUI.doYesNoDialog(
                  Messages.getString("GameCommands." + messageKey + ".confirm.title"),
                  Messages.getString("GameCommands." + messageKey + ".confirm.message"));
            if (!confirmed) {
                LOGGER.debug("[GameCommands] {} canceled at the confirmation dialog", chatCommand);
                return;
            }
            sendChatCommand(messageKey, chatCommand);
        });
        return commandItem;
    }

    /**
     * Creates a menu item for a command the server only accepts with the server password when the server has one
     * ({@code /victory} and {@code /reset}). The confirmation carries a password box, because the client cannot tell
     * whether the server is passworded. The box is filled with the password last used to host a game, so a player
     * hosting their own game does not have to remember it. A server without a password ignores whatever is typed.
     *
     * @param messageKey  The resource key prefix for the item's title, tooltip and confirmation text
     * @param chatCommand The chat command to send once the player confirms, without the password
     *
     * @return The created menu item
     */
    private JMenuItem createPasswordedCommandItem(String messageKey, String chatCommand) {
        JMenuItem commandItem = new JMenuItem(Messages.getString("GameCommands." + messageKey + ".title"));
        commandItem.setToolTipText(Messages.getString("GameCommands." + messageKey + ".tooltip"));
        commandItem.addActionListener(event -> {
            JPasswordField passwordField = new JPasswordField(
                  PreferenceManager.getClientPreferences().getLastServerPass(), PASSWORD_FIELD_COLUMNS);
            passwordField.setToolTipText(Messages.getString("GameCommands.password.tooltip"));
            JPanel confirmPanel = new JPanel(new BorderLayout(0, UIUtil.scaleForGUI(PANEL_GAP)));
            confirmPanel.add(new JLabel(toHtmlLines(
                  Messages.getString("GameCommands." + messageKey + ".confirm.message"))), BorderLayout.NORTH);
            JPanel passwordRow = new JPanel(new BorderLayout(UIUtil.scaleForGUI(PANEL_GAP), 0));
            passwordRow.add(new JLabel(Messages.getString("GameCommands.password.label")), BorderLayout.WEST);
            passwordRow.add(passwordField, BorderLayout.CENTER);
            confirmPanel.add(passwordRow, BorderLayout.CENTER);
            confirmPanel.add(new JLabel(toHtmlLines(Messages.getString("GameCommands.password.note"))),
                  BorderLayout.SOUTH);

            int answer = JOptionPane.showConfirmDialog(clientGUI.getFrame(), confirmPanel,
                  Messages.getString("GameCommands." + messageKey + ".confirm.title"),
                  JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) {
                LOGGER.debug("[GameCommands] {} canceled at the confirmation dialog", chatCommand);
                return;
            }
            String password = new String(passwordField.getPassword());
            LOGGER.debug("[GameCommands] {}: sending {} {}", messageKey, chatCommand,
                  password.isBlank() ? "without a password" : "with a password");
            getClient().sendChat(buildPasswordedCommand(chatCommand, password));
        });
        return commandItem;
    }

    /**
     * @return the text as label HTML, with each line break of the resource text kept as a line break
     */
    private static String toHtmlLines(String text) {
        return "<html>" + text.replace("\n", "<br>") + "</html>";
    }

    /**
     * Adds the server password to a chat command. The server reads the password as the command's first argument and
     * ignores it when the server has no password.
     *
     * @param chatCommand The chat command, such as {@code /victory}
     * @param password    The password typed by the player, possibly blank or {@code null}
     *
     * @return The command alone when the password is blank, otherwise the command followed by the trimmed password
     */
    static String buildPasswordedCommand(String chatCommand, @Nullable String password) {
        if ((password == null) || password.isBlank()) {
            return chatCommand;
        }
        return chatCommand + " " + password.trim();
    }

    /**
     * Sends the given chat command to the server. The server answers in the chat window, both when it carries the
     * command out and when it refuses it.
     *
     * @param messageKey  The resource key prefix of the command, for the log line
     * @param chatCommand The chat command to send
     */
    private void sendChatCommand(String messageKey, String chatCommand) {
        LOGGER.debug("[GameCommands] {}: sending {}", messageKey, chatCommand);
        getClient().sendChat(chatCommand);
    }

    private Client getClient() {
        return clientGUI.getClient();
    }
}
