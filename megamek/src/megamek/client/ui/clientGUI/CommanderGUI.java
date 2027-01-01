/*
 * Copyright (C) 2025-2027 The MegaMek Team. All Rights Reserved.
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
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.*;

import megamek.client.AbstractClient;
import megamek.client.Client;
import megamek.client.HeadlessClient;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.audio.AudioService;
import megamek.client.ui.clientGUI.audio.SoundManager;
import megamek.client.ui.clientGUI.audio.SoundType;
import megamek.client.ui.clientGUI.commander.BattleRecord;
import megamek.client.ui.clientGUI.commander.CardCommand;
import megamek.client.ui.clientGUI.commander.CommanderColumnLayout;
import megamek.client.ui.clientGUI.commander.CommanderInterface;
import megamek.client.ui.clientGUI.commander.CommanderLog;
import megamek.client.ui.clientGUI.commander.CommanderMenuBar;
import megamek.client.ui.clientGUI.commander.CommanderStatusStrip;
import megamek.client.ui.dialogs.BotCommands.BotCommandsPanel;
import megamek.client.ui.dialogs.miniReport.MiniReportDisplayPanel;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;
import megamek.client.ui.util.MegaMekController;
import megamek.client.ui.util.UIUtil;
import megamek.client.ui.widget.RawImagePanel;
import megamek.common.Configuration;
import megamek.common.enums.GamePhase;
import megamek.common.event.GameListenerAdapter;
import megamek.common.event.GamePhaseChangeEvent;
import megamek.common.event.GameVictoryEvent;
import megamek.common.event.player.GamePlayerChatEvent;
import megamek.logging.MMLogger;

/**
 * @author Luana Coppio
 */
public class CommanderGUI implements IClientGUI, ILocalBots {
    private static final MMLogger logger = MMLogger.create(CommanderGUI.class);
    private final Client client;
    private final MegaMekController controller;
    private final Map<String, AbstractClient> localBots;
    private final BattleRecord battleRecord = new BattleRecord(() -> getClient().getGame());
    private final JFrame frame;
    private BoardViewLessMinimapPanel minimap;
    private CommanderInterface commander;
    private volatile String commandedBotName;
    private boolean isLoading;
    private JProgressBar progressBar;
    private final AudioService audioService;
    private BotCommandsPanel buttonPanel;
    private CommanderStatusStrip statusStrip;
    /** The command column's width at 100% scale; it grows with the GUI scale, at the map's expense. */
    private static final int COLUMN_WIDTH = 440;
    /** The share of the command column's height the log and reports take. */
    private static final double EVENTS_SHARE = 0.2;
    /** The narrowest the command column gets. */
    private static final int COLUMN_MINIMUM_WIDTH = 360;
    private JPanel centerPanel;
    private String serverPassword = "";
    private volatile boolean readyRequested = false;

    private final TreeMap<Integer, String> splashImages = new TreeMap<>();

    {
        splashImages.put(0, Configuration.miscImagesDir() + "/acar_splash_hd.png");
    }

    public CommanderGUI(Client client, MegaMekController controller) {
        this.client = client;
        if (client instanceof HeadlessClient headlessClient) {
            headlessClient.setSendDoneOnVictoryAutomatically(false);
        }
        this.controller = controller;
        this.localBots = new HashMap<>();
        this.isLoading = true;
        this.audioService = new SoundManager();
        this.audioService.loadSoundFiles();
        frame = new JFrame(Messages.getString("ClientGUI.mini.title"));
    }

    /**
     * Sets the server password so the "Request Victory" button can authenticate its {@code /victory} command. MekHQ's
     * Host dialog pre-fills the last password, and {@code VictoryCommand} rejects a passwordless request on a
     * passworded server. See issue #8891.
     *
     * @param serverPassword the server password, or empty/{@code null} when the server has none
     */
    public void setServerPassword(String serverPassword) {
        this.serverPassword = (serverPassword == null) ? "" : serverPassword;
        if (buttonPanel != null) {
            buttonPanel.setServerPassword(this.serverPassword);
        }
    }

    @Override
    public void initialize() {
        // The whole window is built and shown on the EDT. This is invoked from the MekHQ game thread, so hop over with
        // invokeAndWait; building Swing off the EDT is what made the window unreliable. See issue #8891.
        if (SwingUtilities.isEventDispatchThread()) {
            buildAndShow();
        } else {
            try {
                SwingUtilities.invokeAndWait(this::buildAndShow);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.error("Interrupted while building the Commander window", e);
            } catch (InvocationTargetException e) {
                logger.error("Failed to build the Commander window", e);
            }
        }
    }

    private void buildAndShow() {
        frame.setMinimumSize(UIUtil.scaleForGUI(800, 800));
        JPanel mainPanel = new JPanel(new BorderLayout());

        // Center: Splash image with progress bar
        centerPanel = new JPanel(new BorderLayout());
        RawImagePanel splashImage = UIUtil.createSplashComponent(splashImages, getFrame());
        MiniReportDisplayPanel miniReportDisplayPanel = new MiniReportDisplayPanel(this);

        progressBar = new JProgressBar(0, 100);
        progressBar.setIndeterminate(true);
        progressBar.setStringPainted(true);
        progressBar.setVisible(true);
        minimap = new BoardViewLessMinimapPanel(client);
        // select units on the map and order them with the mouse, as in a real-time strategy game
        commander = new CommanderInterface(client, minimap,
              () -> megamek.client.ui.clientGUI.commander.CommanderKeyBinds.isKeyFor(frame));
        commander.setCommandedBot(commandedBotName);
        commander.registerKeys(controller);
        // the server and bots' messages: the newest eight at the bottom of the map, the rest in the Radio tab
        CommanderLog radio = new CommanderLog();
        JTextArea radioArea = new JTextArea();
        radioArea.setEditable(false);
        radioArea.setLineWrap(true);
        radioArea.setWrapStyleWord(true);
        // the newest eight also at the bottom of the map
        commander.showMessages(radio::getLines);
        radio.addListener(minimap::repaint);
        radio.addListener(() -> SwingUtilities.invokeLater(() -> {
            List<String> lines = radio.getStampedLines();
            radioArea.setText(String.join("\n", lines.subList(Math.max(0, lines.size() - 100), lines.size())));
            radioArea.setCaretPosition(radioArea.getDocument().getLength());
        }));
        commander.setBots(this::getLocalBots);
        centerPanel.add(splashImage, BorderLayout.CENTER);
        // the map's display switches, above the map
        centerPanel.add(commander.getMapBar(), BorderLayout.NORTH);
        // the synchronisation strip under the map: each unit against this round and the next ones
        centerPanel.add(commander.getSyncStrip(), BorderLayout.SOUTH);

        // Right: one command column of bounded width, in the order the eye needs it - where the game is, what is
        // selected, the commands, the roster, and the events (the RTS layout research, reports/RTS interface design)
        // every part keeps its place, whatever is selected or logged: the fixed parts at their own height, the order
        // log and reports a fixed fifth of the column, and what is left shared by the selection and the roster
        JPanel column = new JPanel(new CommanderColumnLayout(EVENTS_SHARE));
        column.setName("commanderColumn");
        column.setPreferredSize(new Dimension(UIUtil.scaleForGUI(COLUMN_WIDTH), 0));
        column.setMinimumSize(new Dimension(UIUtil.scaleForGUI(COLUMN_MINIMUM_WIDTH), 0));

        statusStrip = new CommanderStatusStrip(client::getGame, progressBar);
        statusStrip.setPalette(commander.getPalette());
        // an alert whose kind is set to pause the game pauses it
        commander.setPauser(() -> {
            if ((buttonPanel != null) && !buttonPanel.isPaused()) {
                buttonPanel.togglePause();
            }
        });
        buttonPanel = new BotCommandsPanel(this.client, audioService, controller);
        buttonPanel.useSpaceForPauseUnpause();
        // the bot's behaviour is set by the intent row and the behaviour drawer here
        buttonPanel.hideBehaviorButtons();
        buttonPanel.setServerPassword(serverPassword);
        buttonPanel.setHexPickingMap(minimap);
        // the pause shows in the strip and on the map, not only on its button
        buttonPanel.addPropertyChangeListener(BotCommandsPanel.PAUSED_PROPERTY, event -> {
            boolean paused = Boolean.TRUE.equals(event.getNewValue());
            statusStrip.setPaused(paused);
            commander.getOverlay().setPaused(paused);
        });

        JTabbedPane roster = new JTabbedPane();
        roster.setName("commanderRoster");
        roster.addTab(Messages.getString("Commander.roster.own"), new JScrollPane(commander.getUnitList()));
        roster.setToolTipTextAt(0, Messages.getString("Commander.list.header"));
        roster.addTab(Messages.getString("Commander.roster.enemy"), new JScrollPane(commander.getEnemyList()));
        roster.setToolTipTextAt(1, Messages.getString("Commander.roster.enemy.tooltip"));
        // the order log and the round reports share the bottom, one tab each; the log, filling as orders go out, first
        miniReportDisplayPanel.setMinimumSize(UIUtil.scaleForGUI(200, 80));
        JTabbedPane logAndReports = new JTabbedPane();
        logAndReports.setName("commanderEvents");
        logAndReports.addTab(Messages.getString("Commander.tab.log"), commander.getLogPanel());
        logAndReports.addTab(Messages.getString("Commander.tab.reports"), miniReportDisplayPanel);
        logAndReports.addTab(Messages.getString("Commander.tab.radio"), new JScrollPane(radioArea));

        // top to bottom: where the game is, what is selected, the command card and the bot's own order menus, the
        // roster, and the events
        column.add(statusStrip, CommanderColumnLayout.Part.FIXED);
        column.add(new JSeparator(), CommanderColumnLayout.Part.FIXED);
        column.add(commander.getSelectionPanel().inScrollPane(), CommanderColumnLayout.Part.SELECTION);
        column.add(new JSeparator(), CommanderColumnLayout.Part.FIXED);
        column.add(commander.getCommandCard(), CommanderColumnLayout.Part.FIXED);
        // the commander's intent and rules of engagement, and staging with Go
        column.add(commander.getIntentRow(), CommanderColumnLayout.Part.FIXED);
        // the bot panel's own size hints are for a strip; the column gives it its preferred height at full width
        column.add(buttonPanel, CommanderColumnLayout.Part.FIXED);
        column.add(roster, CommanderColumnLayout.Part.ROSTER);
        column.add(logAndReports, CommanderColumnLayout.Part.EVENTS);

        mainPanel.add(centerPanel, BorderLayout.CENTER);
        mainPanel.add(column, BorderLayout.EAST);

        frame.getContentPane().add(mainPanel);
        // every command and switch in a menu, so each can be found without knowing its key
        frame.setJMenuBar(new CommanderMenuBar(new MenuActions(), commander.getOverlay(), commander.getTeamOptions(),
              commander.getFormationMenu(), commander.getPalette()));
        frame.pack();
        // the whole window in the palette's colours, and again whenever the preset changes
        megamek.client.ui.clientGUI.commander.WindowTheme.apply(frame.getContentPane(), commander.getPalette());
        commander.getPalette().addListener(() -> javax.swing.SwingUtilities.invokeLater(() -> {
            megamek.client.ui.clientGUI.commander.WindowTheme.apply(frame.getContentPane(), commander.getPalette());
            frame.getContentPane().repaint();
        }));

        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (getClient().getGame().getPhase() == GamePhase.VICTORY) {
                    // The game is already over, so no confirmation is needed, but we must still close the client
                    // connection.
                    getClient().die();
                    die();
                } else {
                    int closePrompt = JOptionPane.showConfirmDialog(null,
                          "Would you like to exit the game?",
                          Messages.getString("ClientGUI.gameSaveFirst"),
                          JOptionPane.YES_NO_CANCEL_OPTION,
                          JOptionPane.WARNING_MESSAGE);
                    if (closePrompt == JOptionPane.YES_OPTION) {
                        getClient().die();
                        die();
                    }
                }
            }
        });

        // Update entity list on phase change
        client.getGame().addGameListener(new GameListenerAdapter() {
            @Override
            public void gamePlayerChat(GamePlayerChatEvent e) {
                radio.add(((e.getPlayer() == null) ? ">> " : e.getPlayer().getName() + "> ") + e.getMessage());
            }

            @Override
            public void gamePhaseChange(GamePhaseChangeEvent e) {
                super.gamePhaseChange(e);
                // a picture of the board after each movement and firing phase, for the GIF of the battle
                battleRecord.phaseEnded(e.getOldPhase());
                var game = getClient().getGame();
                var round = game.getCurrentRound();
                if (e.getOldPhase() == GamePhase.LOUNGE) {
                    buttonPanel.setMiscButtonAsRequestVictory();
                    progressBar.setIndeterminate(true);
                }
                if (e.getNewPhase() == GamePhase.VICTORY) {
                    audioService.playSound(SoundType.BING_MY_TURN);
                    buttonPanel.setMiscButton("Scenario Completed", "Click here to finish it", evt -> {
                        deliverVictoryToListeners();
                        // Clear any lingering pause first: while the server is paused it parks DONE in its
                        // pausedWaitingList (CLOSE_CONNECTION and UNPAUSE are the ones handled immediately), so a DONE
                        // sent here could sit unprocessed after the window closes and re-strand the hand-off. UNPAUSE
                        // is idempotent when not paused. See issues #8888/#8891.
                        client.sendUnpause();
                        client.sendDone(true);
                        die();
                    });
                    progressBar.setString("Game Over");
                    progressBar.setIndeterminate(false);
                    progressBar.setValue(100);
                } else {
                    if (round < 1) {
                        progressBar.setString("Preparing...");
                    } else {
                        setupMinimap();
                        progressBar.setString("Round #" + game.getCurrentRound() + ": " + e.getNewPhase()
                              .localizedName());
                    }
                }
                // the unit list draws a missing owner in the default colour; owners are removed at resetGame(), so
                // a late repaint can see a null owner. See issue #8891.
                SwingUtilities.invokeLater(() -> commander.getUnitList().refresh());
            }
        });
        frame.setVisible(true);

        // The launcher may have called enableReady() before the panel existed; apply it now that it does.
        applyReadyIfRequested();
    }

    /** What the menu bar's entries do. */
    private final class MenuActions implements CommanderMenuBar.Actions {
        private megamek.client.ui.clientGUI.commander.CommanderAlertSettings alertSettings;

        @Override
        public void command(CardCommand command) {
            commander.command(command);
        }

        private megamek.client.ui.clientGUI.commander.CommanderLayersDialog layersDialog;

        private megamek.client.ui.clientGUI.commander.CommanderCodesDialog codesDialog;

        @Override
        public void drawMeasure(megamek.client.ui.clientGUI.commander.ControlMeasures.Kind kind) {
            commander.drawMeasure(kind);
        }

        @Override
        public java.util.List<megamek.client.ui.clientGUI.commander.ControlMeasures.Measure> measures() {
            return commander.getMeasures().measures();
        }

        @Override
        public void toMeasure(megamek.client.ui.clientGUI.commander.ControlMeasures.Measure measure) {
            commander.sendSelectedTo(measure);
        }

        @Override
        public void prepareTrigger() {
            megamek.client.ui.clientGUI.commander.CommanderTriggerDialog.ask(frame, commander.getMeasures(),
                  commander.getSelection().getIds());
        }

        @Override
        public void clearMeasures() {
            commander.getMeasures().measures().forEach(measure -> commander.getMeasures().remove(measure.id()));
        }

        @Override
        public void go() {
            commander.getOrders().go();
        }

        @Override
        public void why() {
            commander.explainSelected();
        }

        @Override
        public void codes() {
            if (codesDialog == null) {
                codesDialog = new megamek.client.ui.clientGUI.commander.CommanderCodesDialog(frame);
            }
            codesDialog.setVisible(true);
        }

        @Override
        public void layers() {
            if (layersDialog == null) {
                layersDialog = new megamek.client.ui.clientGUI.commander.CommanderLayersDialog(frame,
                      commander.getFilter());
            }
            layersDialog.setVisible(true);
        }

        @Override
        public void alertSettings() {
            if (alertSettings == null) {
                alertSettings = new megamek.client.ui.clientGUI.commander.CommanderAlertSettings(frame,
                      commander.getEvents(), commander.getOverlay());
            }
            alertSettings.setVisible(true);
        }

        @Override
        public void afterAction() {
            var board = client.getGame().getBoard();
            if ((board == null) || (board.getWidth() == 0)) {
                return;
            }
            new megamek.client.ui.clientGUI.commander.CommanderAfterAction(frame,
                  commander.getDeviations().history(),
                  megamek.client.ui.dialogs.minimap.MinimapPanel.getMinimapImageMaxZoom(board), minimap::hexCenter,
                  commander.getPalette()).setVisible(true);
        }

        @Override
        public void pauseOrContinue() {
            buttonPanel.togglePause();
        }

        @Override
        public void selectAll() {
            commander.selectAllOwn();
        }

        @Override
        public void clearSelection() {
            commander.getSelection().clear();
        }

        @Override
        public boolean isGameOver() {
            return client.getGame().getPhase() == GamePhase.VICTORY;
        }

        @Override
        public boolean isPaused() {
            return (buttonPanel != null) && buttonPanel.isPaused();
        }

        @Override
        public void exportGif() {
            if (battleRecord.frameCount() == 0) {
                JOptionPane.showMessageDialog(frame, Messages.getString("Commander.menu.exportGif.none"));
                return;
            }
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle(Messages.getString("Commander.menu.exportGif"));
            chooser.setSelectedFile(new File("battle.gif"));
            if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            File chosen = chooser.getSelectedFile();
            File target = chosen.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".gif") ? chosen
                  : new File(chosen.getParentFile(), chosen.getName() + ".gif");
            var done = battleRecord.exportGif(target);
            // written on the record's own thread; the order log says when it is saved
            new Thread(() -> {
                String message;
                try {
                    message = Messages.getString("Commander.menu.exportGif.saved", done.get(), target.getPath());
                } catch (Exception failure) {
                    logger.error(failure, "Could not save the battle GIF");
                    message = Messages.getString("Commander.menu.exportGif.failed", failure.getMessage());
                }
                commander.getLog().add(message);
            }, "Commander GIF export").start();
        }

        @Override
        public void printFinalReport() {
            javax.swing.JEditorPane report = new javax.swing.JEditorPane("text/html",
                  BattleRecord.finalReportHtml(client));
            try {
                report.print();
            } catch (java.awt.print.PrinterException failure) {
                logger.error(failure, "Could not print the final report");
                JOptionPane.showMessageDialog(frame, Messages.getString("Commander.menu.printReport.failed",
                      failure.getMessage()));
            }
        }
    }

    private void setupMinimap() {
        if (isLoading) {
            isLoading = false;
            centerPanel.remove(0);
            centerPanel.add(minimap, BorderLayout.CENTER, 0);
            centerPanel.revalidate();
            // the board starts in the middle of the map, not at its top left corner
            commander.centerMapWhenShown();
            audioService.playSound(SoundType.BING_MY_TURN);
            // the status strip tells the round and phase from now on; the loading bar has done its job
            SwingUtilities.invokeLater(() -> {
                progressBar.setIndeterminate(false);
                progressBar.setVisible(false);
            });
        }
    }

    @Override
    public JFrame getFrame() {
        return frame;
    }

    @Override
    public boolean shouldIgnoreHotKeys() {
        // The key dispatcher is registered application-wide, but this window is embedded in MekHQ alongside other
        // windows. Only honor hotkeys (notably the space-bar pause) while this Commander window is the active window
        // and no modal dialog is showing, so pressing space in a MekHQ window does not pause the running scenario.
        // See issue #8888.
        // (a key typed in this window: the focus owner it goes to is in it)
        return !megamek.client.ui.clientGUI.commander.CommanderKeyBinds.isKeyFor(frame)
              || UIUtil.isModalDialogDisplayed();
    }

    /**
     * Delivers the game result to the game's listeners (notably MekHQ) directly from the snapshot captured when the
     * VICTORY phase began, rather than relying on the {@code GAME_VICTORY_EVENT} packet. That packet is only sent once
     * the VICTORY phase ends, which can stall indefinitely on bot disconnects, leaving MekHQ uninformed. MekHQ's
     * {@code gameVictory} guards against double-processing, so the packet is harmlessly ignored if it later arrives.
     * See issue #8889.
     */
    private void deliverVictoryToListeners() {
        if (client instanceof HeadlessClient headlessClient) {
            GameVictoryEvent snapshot = headlessClient.getVictorySnapshot();
            if (snapshot != null) {
                client.getGame().processGameEvent(snapshot);
            }
        }
    }

    /**
     * Names the bot whose units the player selects and orders in this window: the bot that plays the player's side.
     * Enemy and allied bots' units are never selectable. Until a bot is named, every CASPAR bot on the player's team
     * counts.
     *
     * @param botName the bot's player name
     */
    public void setCommandedBot(String botName) {
        this.commandedBotName = botName;
        if (commander != null) {
            commander.setCommandedBot(botName);
        }
    }

    /**
     * @return the real-time strategy controls of this window, or {@code null} before it is built
     */
    public CommanderInterface getCommander() {
        return commander;
    }

    @Override
    public void die() {
        if (commander != null) {
            commander.dispose();
        }
        battleRecord.dispose();
        frame.dispose();
    }

    @Override
    public Client getClient() {
        return client;
    }

    @Override
    public JComponent turnTimerComponent() {
        return null;
    }

    @Override
    public void setChatBoxActive(boolean active) {

    }

    @Override
    public void clearChatBox() {

    }

    @Override
    public Map<String, AbstractClient> getLocalBots() {
        return localBots;
    }

    /**
     * Requests that the Ready button be wired up. This may be called by the MekHQ launcher before {@link #initialize()}
     * has finished building the panel; if so the request is remembered and applied at the end of {@code initialize()}
     * rather than silently dropped (which left the Ready button dead and preparation stalled). See issue #8891.
     */
    public void enableReady() {
        readyRequested = true;
        applyReadyIfRequested();
    }

    private void applyReadyIfRequested() {
        if (!readyRequested || (buttonPanel == null)) {
            // Not yet buildable; buildAndShow() calls this again once the panel exists.
            return;
        }
        Runnable apply = () -> {
            logger.info("Commander GUI: wiring the Ready button");
            buttonPanel.setMiscButton(
                  Messages.getString("BotCommandPanel.Ready.title"),
                  Messages.getString("BotCommandPanel.Ready.tooltip"),
                  e -> {
                      getLocalBots().values().forEach(bot -> bot.sendDone(true));
                      client.sendDone(true);
                  });
            setupMinimap();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            apply.run();
        } else {
            SwingUtilities.invokeLater(apply);
        }
    }
}
