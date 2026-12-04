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
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.stream.Stream;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;

import jakarta.annotation.Nullable;
import megamek.client.ui.util.UIUtil;
import megamek.common.Configuration;
import megamek.logging.MMLogger;

/**
 * Picks a board by looking at it: a list of every board file on the left, filtered as the player types, and the
 * selected board drawn on the right. Boards beside the scenario file are listed first, since the game looks there
 * first.
 */
final class BoardChooserDialog extends JDialog {

    private static final MMLogger LOGGER = MMLogger.create(BoardChooserDialog.class);
    private static final String BOARD_SUFFIX = ".board";

    /**
     * A board file the player can pick.
     *
     * @param path the path as the scenario file writes it, with forward slashes
     * @param file the file itself
     */
    private record BoardEntry(String path, File file) {
        @Override
        public String toString() {
            return path.substring(0, path.length() - BOARD_SUFFIX.length());
        }
    }

    private final List<BoardEntry> allBoards = new ArrayList<>();
    private final DefaultListModel<BoardEntry> listModel = new DefaultListModel<>();
    private final JList<BoardEntry> boardList = new JList<>(listModel);
    private final JTextField filterField = new JTextField();
    private final ScenarioMapPanel previewPanel = new ScenarioMapPanel();
    private final JLabel sizeLabel = new JLabel(" ");
    private final JButton chooseButton = new JButton(Messages.getString("ScenarioEditor.boards.choose"));
    @Nullable
    private final String initialPath;
    @Nullable
    private String chosenPath;
    @Nullable
    private SwingWorker<BoardPreview, Void> previewWorker;

    /**
     * @param owner             the editor window
     * @param scenarioDirectory the folder the scenario is saved in, or {@code null} when not saved yet
     * @param currentPath       the board the scenario uses now, selected when the list has loaded, or {@code null}
     */
    BoardChooserDialog(Window owner, @Nullable File scenarioDirectory, @Nullable String currentPath) {
        super(owner, Messages.getString("ScenarioEditor.boards.title"), ModalityType.APPLICATION_MODAL);
        initialPath = currentPath;

        filterField.setToolTipText(Messages.getString("ScenarioEditor.boards.filter.tooltip"));
        boardList.setToolTipText(Messages.getString("ScenarioEditor.boards.list.tooltip"));
        boardList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        boardList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                showPreview();
            }
        });
        boardList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if ((event.getClickCount() == 2) && (boardList.getSelectedValue() != null)) {
                    choose();
                }
            }
        });
        FormLayout.onTextChange(filterField, this::applyFilter);

        int gap = UIUtil.scaleForGUI(6);
        JLabel filterLabel = new JLabel(Messages.getString("ScenarioEditor.boards.filter"));
        filterLabel.setLabelFor(filterField);
        JPanel filterRow = new JPanel(new BorderLayout(gap, 0));
        filterRow.add(filterLabel, BorderLayout.WEST);
        filterRow.add(filterField, BorderLayout.CENTER);
        JPanel listPanel = new JPanel(new BorderLayout(0, gap));
        listPanel.add(filterRow, BorderLayout.NORTH);
        listPanel.add(new JScrollPane(boardList), BorderLayout.CENTER);

        previewPanel.setMessage(Messages.getString("ScenarioEditor.boards.loading"));
        JPanel previewHolder = new JPanel(new BorderLayout(0, gap));
        previewHolder.add(previewPanel, BorderLayout.CENTER);
        previewHolder.add(sizeLabel, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listPanel, previewHolder);
        split.setDividerLocation(UIUtil.scaleForGUI(340));
        split.setBorder(BorderFactory.createEmptyBorder(gap, gap, gap, gap));

        chooseButton.setEnabled(false);
        chooseButton.addActionListener(event -> choose());
        JButton cancelButton = new JButton(Messages.getString("ScenarioEditor.boards.cancel"));
        cancelButton.addActionListener(event -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        buttons.add(chooseButton);
        buttons.add(cancelButton);

        add(split, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(chooseButton);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(UIUtil.scaleForGUI(1000, 700));
        setLocationRelativeTo(owner);
        loadBoardList(scenarioDirectory);
    }

    /**
     * Shows the dialog and waits for the player.
     *
     * @return the chosen board as the scenario file writes it, or {@code null} when the player cancelled
     */
    @Nullable
    String chooseBoard() {
        setVisible(true);
        return chosenPath;
    }

    private void choose() {
        BoardEntry selected = boardList.getSelectedValue();
        if (selected != null) {
            chosenPath = selected.path();
            dispose();
        }
    }

    private void loadBoardList(@Nullable File scenarioDirectory) {
        new SwingWorker<List<BoardEntry>, Void>() {
            @Override
            protected List<BoardEntry> doInBackground() {
                List<BoardEntry> found = new ArrayList<>();
                if (scenarioDirectory != null) {
                    collectBoards(scenarioDirectory, 1, found);
                }
                collectBoards(Configuration.boardsDir(), Integer.MAX_VALUE, found);
                return found;
            }

            @Override
            protected void done() {
                try {
                    allBoards.addAll(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (ExecutionException exception) {
                    LOGGER.error(exception, "[ScenarioEditor] Could not list the board files");
                }
                LOGGER.debug("[ScenarioEditor] Board picker lists {} boards", allBoards.size());
                previewPanel.setMessage(Messages.getString("ScenarioEditor.boards.pick"));
                applyFilter();
                selectInitialBoard();
            }
        }.execute();
    }

    /** Adds the board files under a folder, each with its path relative to that folder. */
    private static void collectBoards(File directory, int depth, List<BoardEntry> found) {
        if (!directory.isDirectory()) {
            return;
        }
        Path root = directory.toPath();
        try (Stream<Path> files = Files.walk(root, depth)) {
            List<Path> boardFiles = files.filter(BoardChooserDialog::isBoardFile).sorted().toList();
            for (Path boardFile : boardFiles) {
                String relativePath = root.relativize(boardFile).toString().replace(File.separatorChar, '/');
                found.add(new BoardEntry(relativePath, boardFile.toFile()));
            }
        } catch (IOException exception) {
            LOGGER.warn("[ScenarioEditor] Could not read the board folder {}: {}", directory,
                  exception.getMessage());
        }
    }

    private static boolean isBoardFile(Path path) {
        return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(BOARD_SUFFIX)
              && Files.isRegularFile(path);
    }

    /** Keeps the boards whose path has every typed word, in any order. */
    private void applyFilter() {
        String[] words = filterField.getText().toLowerCase(Locale.ROOT).trim().split("\\s+");
        BoardEntry selected = boardList.getSelectedValue();
        List<BoardEntry> matches = new ArrayList<>();
        for (BoardEntry entry : allBoards) {
            if (hasAllWords(entry.path().toLowerCase(Locale.ROOT), words)) {
                matches.add(entry);
            }
        }
        listModel.clear();
        listModel.addAll(matches);
        if (selected != null) {
            boardList.setSelectedValue(selected, true);
        }
    }

    private static boolean hasAllWords(String text, String[] words) {
        for (String word : words) {
            if (!text.contains(word)) {
                return false;
            }
        }
        return true;
    }

    private void selectInitialBoard() {
        if (initialPath == null) {
            return;
        }
        for (int index = 0; index < listModel.size(); index++) {
            if (listModel.get(index).path().equalsIgnoreCase(initialPath)) {
                boardList.setSelectedIndex(index);
                boardList.ensureIndexIsVisible(index);
                return;
            }
        }
    }

    /** Draws the selected board. A newer selection cancels a drawing still under way. */
    private void showPreview() {
        if (previewWorker != null) {
            previewWorker.cancel(false);
        }
        BoardEntry selected = boardList.getSelectedValue();
        chooseButton.setEnabled(selected != null);
        if (selected == null) {
            return;
        }
        SwingWorker<BoardPreview, Void> worker = new SwingWorker<>() {
            @Override
            protected BoardPreview doInBackground() {
                return BoardPreview.ofFile(selected.file());
            }

            @Override
            protected void done() {
                if (isCancelled() || (previewWorker != this)) {
                    return;
                }
                try {
                    BoardPreview preview = get();
                    previewPanel.setBoard(preview);
                    sizeLabel.setText(Messages.getString("ScenarioEditor.boards.size", selected.toString(),
                          preview.board().getWidth(), preview.board().getHeight()));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException exception) {
                    LOGGER.debug("[ScenarioEditor] Could not draw the board {}: {}", selected.file(),
                          String.valueOf(exception.getCause()));
                    previewPanel.setBoard(null);
                    previewPanel.setMessage(Messages.getString("ScenarioEditor.boards.unreadable"));
                    sizeLabel.setText(" ");
                }
            }
        };
        previewWorker = worker;
        worker.execute();
    }
}
