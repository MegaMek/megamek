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
package megamek.client.ui.scenarioEditor;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;

import megamek.client.AbstractClient;
import megamek.client.bot.BotClient;
import megamek.client.ui.util.UIUtil;
import megamek.common.Configuration;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.loaders.MapSettings;
import megamek.common.scenario.editor.ScenarioFromGame;
import megamek.common.scenario.editor.ScenarioFromGame.BotSetup;
import megamek.common.scenario.editor.ScenarioFromGame.Note;
import megamek.common.scenario.editor.ScenarioFromGame.Result;
import megamek.common.scenario.editor.ScenarioFromGame.Settings;
import megamek.logging.MMLogger;

/**
 * The lobby's "Save as Scenario": asks for a name, a briefing and whose side the player takes, then saves the lobby
 * as a V2 scenario file and says what the file could not hold.
 */
public final class SaveAsScenarioDialog extends JDialog {

    private static final MMLogger LOGGER = MMLogger.create(SaveAsScenarioDialog.class);
    private static final String SCENARIO_EXTENSION = "mms";
    private static final int BRIEFING_ROWS = 6;
    private static final int MAX_NOTES_SHOWN = 12;

    private final JTextField nameField = new JTextField(30);
    private final JTextArea briefingArea = new JTextArea(BRIEFING_ROWS, 30);
    private final JCheckBox singlePlayerBox = new JCheckBox(Messages.getString("ScenarioEditor.story.singlePlayer"));
    private final JComboBox<Player> firstSideCombo = new JComboBox<>();
    private boolean isConfirmed = false;

    private SaveAsScenarioDialog(JFrame owner, List<Player> sides, int localPlayerId) {
        super(owner, Messages.getString("ScenarioEditor.saveLobby.title"), true);
        briefingArea.setLineWrap(true);
        briefingArea.setWrapStyleWord(true);
        singlePlayerBox.setSelected(true);
        singlePlayerBox.setToolTipText(Messages.getString("ScenarioEditor.story.singlePlayer.tooltip"));
        firstSideCombo.setModel(new DefaultComboBoxModel<>(sides.toArray(new Player[0])));
        for (Player side : sides) {
            if (side.getId() == localPlayerId) {
                firstSideCombo.setSelectedItem(side);
            }
        }

        JPanel formPanel = new JPanel();
        FormLayout form = new FormLayout(formPanel);
        form.addNote(Messages.getString("ScenarioEditor.saveLobby.intro"));
        form.addRow(Messages.getString("ScenarioEditor.story.name"), nameField,
              Messages.getString("ScenarioEditor.story.name.tooltip"));
        form.addRow(Messages.getString("ScenarioEditor.story.briefing"), new JScrollPane(briefingArea),
              Messages.getString("ScenarioEditor.story.briefing.tooltip"));
        form.addWide(singlePlayerBox);
        form.addRow(Messages.getString("ScenarioEditor.saveLobby.firstSide"), firstSideCombo,
              Messages.getString("ScenarioEditor.saveLobby.firstSide.tooltip"));
        form.finish();

        JButton saveButton = new JButton(Messages.getString("ScenarioEditor.saveLobby.save"));
        saveButton.addActionListener(event -> confirm());
        JButton cancelButton = new JButton(Messages.getString("ScenarioEditor.boards.cancel"));
        cancelButton.addActionListener(event -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        buttons.add(saveButton);
        buttons.add(cancelButton);

        add(formPanel, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(saveButton);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setMinimumSize(UIUtil.scaleForGUI(420, 380));
        setLocationRelativeTo(owner);
    }

    private void confirm() {
        if (nameField.getText().isBlank()) {
            JOptionPane.showMessageDialog(this, Messages.getString("ScenarioEditor.saveLobby.noName"),
                  Messages.getString("ScenarioEditor.saveLobby.title"), JOptionPane.WARNING_MESSAGE);
            nameField.requestFocusInWindow();
            return;
        }
        isConfirmed = true;
        dispose();
    }

    /**
     * Asks the player how to save the lobby, saves it and reports the result.
     *
     * @param owner         the game window
     * @param game          the game as the lobby shows it
     * @param mapSettings   the lobby's map settings
     * @param localPlayerId the player at this computer, offered as the side written first
     * @param localBots     the bots running on this computer, whose settings are saved with their sides
     * @param isInProgress  {@code true} when the game is being played, so units are saved where they stand
     */
    public static void saveLobby(JFrame owner, Game game, MapSettings mapSettings, int localPlayerId,
          Collection<AbstractClient> localBots, boolean isInProgress) {
        List<Player> sides = new ArrayList<>();
        for (Player player : game.getPlayersList()) {
            if (!player.isObserver() && !game.getPlayerEntities(player, false).isEmpty()) {
                sides.add(player);
            }
        }
        if (sides.isEmpty()) {
            LOGGER.info("[SaveAsScenario] Refused: no player in the lobby has units");
            JOptionPane.showMessageDialog(owner, Messages.getString("ScenarioEditor.saveLobby.noUnits"),
                  Messages.getString("ScenarioEditor.saveLobby.title"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        SaveAsScenarioDialog dialog = new SaveAsScenarioDialog(owner, sides, localPlayerId);
        dialog.setVisible(true);
        if (!dialog.isConfirmed) {
            return;
        }
        JFileChooser chooser = new JFileChooser(Configuration.scenariosDir());
        chooser.setDialogTitle(Messages.getString("ScenarioEditor.saveLobby.title"));
        chooser.setFileFilter(new FileNameExtensionFilter(Messages.getString("ScenarioEditor.fileFilter"),
              SCENARIO_EXTENSION));
        chooser.setSelectedFile(new File(dialog.nameField.getText().trim() + "." + SCENARIO_EXTENSION));
        if (chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Player firstSide = (Player) dialog.firstSideCombo.getSelectedItem();
        Settings settings = new Settings(dialog.nameField.getText(), dialog.briefingArea.getText(),
              dialog.singlePlayerBox.isSelected(), (firstSide == null) ? localPlayerId : firstSide.getId(),
              botSetups(localBots), isInProgress);
        File target = inItsOwnFolder(chooser.getSelectedFile());
        try {
            Result result = ScenarioFromGame.write(game, mapSettings, settings, target);
            JOptionPane.showMessageDialog(owner, resultText(result, isInProgress),
                  Messages.getString("ScenarioEditor.saveLobby.title"), JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | RuntimeException exception) {
            LOGGER.error(exception, "[SaveAsScenario] Could not save the lobby as {}", chooser.getSelectedFile());
            JOptionPane.showMessageDialog(owner,
                  Messages.getString("ScenarioEditor.saveFailed", chooser.getSelectedFile().getName(),
                        String.valueOf(exception.getMessage())),
                  Messages.getString("ScenarioEditor.saveFailed.title"), JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * A scenario with its board, options and unit files is kept in a folder of its own, named after it. A file the
     * player already put into a folder of that name stays where it is.
     */
    private static File inItsOwnFolder(File chosen) {
        String name = chosen.getName();
        String baseName = name.toLowerCase().endsWith("." + SCENARIO_EXTENSION)
              ? name.substring(0, name.length() - SCENARIO_EXTENSION.length() - 1) : name;
        File parent = chosen.getAbsoluteFile().getParentFile();
        if (parent.getName().equals(baseName)) {
            return chosen;
        }
        File folder = new File(parent, baseName);
        if (!folder.isDirectory() && !folder.mkdirs()) {
            LOGGER.warn("[SaveAsScenario] Could not make the folder {}; saving beside it instead", folder);
            return chosen;
        }
        return new File(folder, name);
    }

    private static Map<Integer, BotSetup> botSetups(Collection<AbstractClient> localBots) {
        Map<Integer, BotSetup> setups = new HashMap<>();
        for (AbstractClient localBot : localBots) {
            if (localBot instanceof BotClient bot) {
                setups.put(bot.getLocalPlayerNumber(), new BotSetup(bot.getAIType(), bot.getBehaviorSettings()));
            }
        }
        return setups;
    }

    /** Says where the scenario went, what to do next, and what the file could not hold. */
    private static String resultText(Result result, boolean isInProgress) {
        StringBuilder text = new StringBuilder(Messages.getString("ScenarioEditor.saveLobby.saved",
              result.scenarioFile().getName(), result.scenarioFile().getParentFile().getName()));
        text.append("\n\n").append(Messages.getString(isInProgress ? "ScenarioEditor.saveLobby.nextInProgress"
              : "ScenarioEditor.saveLobby.next"));
        List<Note> losses = ScenarioFromGame.losses(result);
        text.append("\n\n").append(Messages.getString(losses.isEmpty() ? "ScenarioEditor.saveLobby.nothingLost"
              : "ScenarioEditor.saveLobby.lost"));
        int shown = 0;
        for (Note note : losses) {
            if (shown == MAX_NOTES_SHOWN) {
                text.append('\n').append(Messages.getString("ScenarioEditor.saveLobby.more",
                      losses.size() - MAX_NOTES_SHOWN));
                break;
            }
            text.append("\n- ").append(Messages.getString("ScenarioEditor.saveLobby.note." + note.kind().name(),
                  note.argument()));
            shown++;
        }
        text.append("\n\n").append(Messages.getString("ScenarioEditor.saveLobby.always"));
        return text.toString();
    }
}
