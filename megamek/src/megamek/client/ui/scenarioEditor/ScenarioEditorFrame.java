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
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Toolkit;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

import jakarta.annotation.Nullable;
import megamek.client.ui.scenarioEditor.ForcesPanel.ColorSwatch;
import megamek.client.ui.util.UIUtil;
import megamek.common.Configuration;
import megamek.common.board.Board;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.scenario.editor.ScenarioChecker;
import megamek.common.scenario.editor.ScenarioDocument;
import megamek.common.scenario.editor.ScenarioEditorException;
import megamek.common.scenario.editor.ScenarioFaction;
import megamek.common.scenario.editor.ScenarioPack;
import megamek.common.scenario.editor.ScenarioProblem;
import megamek.logging.MMLogger;

/**
 * The Scenario Editor window. It is laid out the way a scenario is written: a numbered rail of steps on the left
 * (story, battlefield, forces, deployment, victory, events, rules), the open step in the middle, and a Problems
 * list below that jumps to the step a problem belongs to. Save, Check, Test Play and each side's BV stay in view in
 * every step. Saving writes V2 YAML; keys the editor does not show yet are kept as they are.
 *
 * <p>Test Play saves, closes the editor and hands the file to the main menu, which starts the game. The editor
 * cannot stay open behind the game: closing it later would return to the main menu and end the game.</p>
 */
public final class ScenarioEditorFrame extends JFrame {

    private static final MMLogger LOGGER = MMLogger.create(ScenarioEditorFrame.class);
    private static final String SCENARIO_EXTENSION = "mms";
    private static final int PROBLEM_ROWS = 4;
    private static final int SWATCH_SIZE = 12;

    private final Consumer<File> testPlayAction;
    private final EditorSession session = new EditorSession(this::documentChanged);
    private final Map<EditorStep, StepPanel> stepPanels = new EnumMap<>(EditorStep.class);
    private final Map<EditorStep, Integer> problemCounts = new EnumMap<>(EditorStep.class);

    private final JList<EditorStep> stepRail = new JList<>(EditorStep.values());
    private final CardLayout stepCards = new CardLayout();
    private final JPanel stepHolder = new JPanel(stepCards);
    private final JPanel balancePanel = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIUtil.scaleForGUI(10), 0));
    private final JButton checkButton = new JButton(Messages.getString("ScenarioEditor.check"));
    private final DefaultListModel<ScenarioProblem> problemsModel = new DefaultListModel<>();
    private final JList<ScenarioProblem> problemsList = new JList<>(problemsModel);
    private final NumberFormat numberFormat = NumberFormat.getIntegerInstance();

    private boolean isDirty = false;
    private boolean isCommentLossAccepted = false;
    @Nullable
    private ScenarioProblem lastLoadCheck;
    @Nullable
    private String shownBoardSignature;
    @Nullable
    private SwingWorker<BoardPreview, Void> boardWorker;

    /**
     * @param testPlayAction starts a game from a saved scenario file; called after the editor has closed
     */
    public ScenarioEditorFrame(Consumer<File> testPlayAction) {
        super(Messages.getString("ScenarioEditor.title"));
        this.testPlayAction = testPlayAction;

        addStep(EditorStep.STORY, new StoryPanel(session), true);
        addStep(EditorStep.BATTLEFIELD, new BattlefieldPanel(session), false);
        addStep(EditorStep.FORCES, new ForcesPanel(session), false);
        addStep(EditorStep.DEPLOYMENT, new DeploymentPanel(session), false);
        addStep(EditorStep.VICTORY, new VictoryPanel(session), false);
        addStep(EditorStep.EVENTS, new KeptAsWrittenPanel(session, EditorStep.EVENTS, List.of("messages", "end")),
              true);
        addStep(EditorStep.RULES, new KeptAsWrittenPanel(session, EditorStep.RULES,
              List.of("options", "planetaryconditions")), true);

        setJMenuBar(createMenuBar());
        add(createToolBar(), BorderLayout.NORTH);
        add(createStepRail(), BorderLayout.WEST);
        add(stepHolder, BorderLayout.CENTER);
        add(createProblemsStrip(), BorderLayout.SOUTH);

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                closeEditor();
            }
        });
        setSize(UIUtil.scaleForGUI(1280, 840));
        setLocationRelativeTo(null);

        showDocument(ScenarioDocument.createNew(), null);
        loadUnitList();
    }

    // region Layout

    private <T extends JComponent & StepPanel> void addStep(EditorStep step, T panel, boolean isScrolled) {
        stepPanels.put(step, panel);
        stepHolder.add(isScrolled ? new JScrollPane(panel) : panel, step.name());
    }

    private JMenuBar createMenuBar() {
        JMenu fileMenu = new JMenu(Messages.getString("ScenarioEditor.menu.file"));
        fileMenu.setMnemonic(KeyEvent.VK_F);
        fileMenu.add(menuItem("ScenarioEditor.new", KeyEvent.VK_N, event -> newScenario()));
        fileMenu.add(menuItem("ScenarioEditor.open", KeyEvent.VK_O, event -> openScenario()));
        fileMenu.add(menuItem("ScenarioEditor.save", KeyEvent.VK_S, event -> save()));
        fileMenu.add(menuItem("ScenarioEditor.saveAs", 0, event -> saveAs()));
        fileMenu.addSeparator();
        fileMenu.add(menuItem("ScenarioEditor.openPack", 0, event -> openPack()));
        fileMenu.add(menuItem("ScenarioEditor.exportPack", 0, event -> exportPack()));
        fileMenu.addSeparator();
        fileMenu.add(menuItem("ScenarioEditor.close", 0, event -> closeEditor()));
        JMenuBar menuBar = new JMenuBar();
        menuBar.add(fileMenu);
        return menuBar;
    }

    private static JMenuItem menuItem(String key, int acceleratorKey, ActionListener action) {
        JMenuItem item = new JMenuItem(Messages.getString(key));
        if (acceleratorKey != 0) {
            item.setAccelerator(KeyStroke.getKeyStroke(acceleratorKey,
                  Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        }
        item.addActionListener(action);
        return item;
    }

    private JToolBar createToolBar() {
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);
        toolBar.add(toolButton("ScenarioEditor.new", event -> newScenario()));
        toolBar.add(toolButton("ScenarioEditor.open", event -> openScenario()));
        toolBar.add(toolButton("ScenarioEditor.save", event -> save()));
        toolBar.add(Box.createHorizontalGlue());
        balancePanel.setOpaque(false);
        balancePanel.setToolTipText(Messages.getString("ScenarioEditor.balance.tooltip"));
        toolBar.add(balancePanel);
        toolBar.addSeparator();
        checkButton.setToolTipText(Messages.getString("ScenarioEditor.check.tooltip"));
        checkButton.addActionListener(event -> checkScenario());
        toolBar.add(checkButton);
        JButton testPlayButton = toolButton("ScenarioEditor.testPlay", event -> testPlay());
        testPlayButton.setToolTipText(Messages.getString("ScenarioEditor.testPlay.tooltip"));
        toolBar.add(testPlayButton);
        return toolBar;
    }

    private static JButton toolButton(String key, ActionListener action) {
        JButton button = new JButton(Messages.getString(key));
        button.addActionListener(action);
        return button;
    }

    private Component createStepRail() {
        stepRail.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        stepRail.setCellRenderer(new StepRenderer());
        stepRail.setFixedCellHeight(UIUtil.scaleForGUI(38));
        stepRail.setToolTipText(Messages.getString("ScenarioEditor.rail.tooltip"));
        stepRail.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                showSelectedStep();
            }
        });
        JScrollPane railScroll = new JScrollPane(stepRail);
        railScroll.setPreferredSize(new Dimension(UIUtil.scaleForGUI(190), 0));
        return railScroll;
    }

    private Component createProblemsStrip() {
        problemsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        problemsList.setCellRenderer(new ProblemRenderer());
        problemsList.setVisibleRowCount(PROBLEM_ROWS);
        problemsList.setToolTipText(Messages.getString("ScenarioEditor.problems.tooltip"));
        problemsList.addListSelectionListener(event -> {
            ScenarioProblem problem = problemsList.getSelectedValue();
            if (!event.getValueIsAdjusting() && (problem != null)) {
                stepRail.setSelectedValue(EditorStep.of(problem.kind()), true);
            }
        });
        JScrollPane problemsScroll = new JScrollPane(problemsList);
        problemsScroll.setBorder(BorderFactory.createTitledBorder(Messages.getString("ScenarioEditor.problems")));
        return problemsScroll;
    }

    // endregion

    // region Document and steps

    private void showDocument(ScenarioDocument newDocument, @Nullable File newFile) {
        session.setDocument(newDocument, newFile);
        isDirty = false;
        isCommentLossAccepted = false;
        lastLoadCheck = null;
        shownBoardSignature = null;
        session.setBoard(null, Messages.getString("ScenarioEditor.map.none"));
        refreshAround();
        if (stepRail.getSelectedValue() == EditorStep.STORY) {
            showSelectedStep();
        } else {
            stepRail.setSelectedValue(EditorStep.STORY, true);
        }
    }

    /** Called through the session after every change a step makes. */
    private void documentChanged() {
        isDirty = true;
        lastLoadCheck = null;
        refreshAround();
    }

    /** Updates everything around the open step: the title, the balance bar, the Problems list, the rail, the board. */
    private void refreshAround() {
        refreshProblems();
        refreshBalance();
        refreshTitle();
        stepRail.repaint();
        reloadBoardIfChanged();
    }

    private void showSelectedStep() {
        EditorStep step = stepRail.getSelectedValue();
        if (step == null) {
            return;
        }
        stepPanels.get(step).refresh();
        stepCards.show(stepHolder, step.name());
    }

    private void refreshOpenStep() {
        EditorStep step = stepRail.getSelectedValue();
        if (step != null) {
            stepPanels.get(step).refresh();
        }
    }

    private void refreshBalance() {
        balancePanel.removeAll();
        List<ScenarioFaction> sides = session.document().getFactions();
        List<Color> colors = new ArrayList<>();
        List<Integer> values = new ArrayList<>();
        for (ScenarioFaction side : sides) {
            int battleValue = session.battleValueOf(side);
            JLabel label = new JLabel(Messages.getString("ScenarioEditor.balance.side", side.getName(),
                  numberFormat.format(battleValue)));
            label.setIcon(new ColorSwatch(session.colorOf(side), UIUtil.scaleForGUI(SWATCH_SIZE)));
            label.setToolTipText(Messages.getString("ScenarioEditor.balance.tooltip"));
            balancePanel.add(label);
            colors.add(session.colorOf(side));
            values.add(battleValue);
        }
        if (sides.size() > 1) {
            BalanceBar bar = new BalanceBar(colors, values);
            bar.setToolTipText(Messages.getString("ScenarioEditor.balance.tooltip"));
            balancePanel.add(bar);
        }
        balancePanel.revalidate();
        balancePanel.repaint();
    }

    /** Draws the main board again when the scenario's map or folder changed. */
    private void reloadBoardIfChanged() {
        ScenarioDocument document = session.document();
        File directory = session.scenarioDirectory();
        String signature = document.mapSignature() + "|" + directory;
        if (signature.equals(shownBoardSignature)) {
            return;
        }
        shownBoardSignature = signature;
        if (boardWorker != null) {
            boardWorker.cancel(false);
        }
        ScenarioDocument snapshot;
        try {
            snapshot = ScenarioDocument.fromYaml(document.toYaml());
        } catch (ScenarioEditorException exception) {
            LOGGER.error(exception, "[ScenarioEditor] The editor wrote text it cannot read back");
            return;
        }
        SwingWorker<BoardPreview, Void> worker = new SwingWorker<>() {
            @Override
            protected BoardPreview doInBackground() throws ScenarioEditorException {
                List<Board> boards = snapshot.loadBoards(directory);
                return boards.isEmpty() ? null : BoardPreview.of(boards.getFirst());
            }

            @Override
            protected void done() {
                if (isCancelled() || (boardWorker != this)) {
                    return;
                }
                try {
                    BoardPreview preview = get();
                    session.setBoard(preview, Messages.getString("ScenarioEditor.map.none"));
                    LOGGER.debug("[ScenarioEditor] Board drawn: {}", (preview == null) ? "none"
                          : (preview.board().getWidth() + "x" + preview.board().getHeight()));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (ExecutionException exception) {
                    String reason = String.valueOf(exception.getCause().getMessage());
                    LOGGER.info("[ScenarioEditor] Board not drawn: {}", reason);
                    session.setBoard(null, Messages.getString("ScenarioEditor.map.failed", reason));
                }
                refreshOpenStep();
            }
        };
        boardWorker = worker;
        worker.execute();
    }

    // endregion

    // region Problems

    private void refreshProblems() {
        Predicate<String> isKnownUnit = fullName -> !session.isUnknownUnit(fullName);
        List<ScenarioProblem> problems = new ArrayList<>(ScenarioChecker.quickCheck(session.document(),
              isKnownUnit));
        if (lastLoadCheck != null) {
            problems.add(lastLoadCheck);
        }
        problemsModel.clear();
        problemsModel.addAll(problems);
        problemCounts.clear();
        for (ScenarioProblem problem : problems) {
            if (problem.severity() != ScenarioProblem.Severity.INFO) {
                problemCounts.merge(EditorStep.of(problem.kind()), 1, Integer::sum);
            }
        }
    }

    private boolean hasErrors() {
        for (int index = 0; index < problemsModel.size(); index++) {
            if (problemsModel.get(index).severity() == ScenarioProblem.Severity.ERROR) {
                return true;
            }
        }
        return false;
    }

    private void checkScenario() {
        ScenarioDocument snapshot;
        try {
            snapshot = ScenarioDocument.fromYaml(session.document().toYaml());
        } catch (ScenarioEditorException exception) {
            LOGGER.error(exception, "[ScenarioEditor] The editor wrote text it cannot read back");
            return;
        }
        File directory = session.scenarioDirectory();
        checkButton.setEnabled(false);
        checkButton.setText(Messages.getString("ScenarioEditor.checking"));
        new SwingWorker<ScenarioProblem, Void>() {
            @Override
            protected ScenarioProblem doInBackground() {
                return ScenarioChecker.loadCheck(snapshot, directory);
            }

            @Override
            protected void done() {
                checkButton.setEnabled(true);
                checkButton.setText(Messages.getString("ScenarioEditor.check"));
                try {
                    lastLoadCheck = get();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (ExecutionException exception) {
                    lastLoadCheck = ScenarioProblem.of(ScenarioProblem.Kind.LOAD_FAILED,
                          String.valueOf(exception.getCause()));
                }
                refreshProblems();
                stepRail.repaint();
            }
        }.execute();
    }

    /**
     * What the background reading of the unit list gives back.
     *
     * @param names        every unit's full name, sorted
     * @param battleValues each unit's base BV by full name
     */
    private record UnitList(List<String> names, Map<String, Integer> battleValues) {}

    /** Reads the unit list in the background; it can still be loading when the editor opens. */
    private void loadUnitList() {
        new SwingWorker<UnitList, Void>() {
            @Override
            protected UnitList doInBackground() {
                TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                Map<String, Integer> battleValues = new HashMap<>();
                MekSummary[] allUnits = MekSummaryCache.getInstance().getAllMeks();
                if (allUnits != null) {
                    for (MekSummary summary : allUnits) {
                        names.add(summary.getName());
                        battleValues.put(summary.getName(), summary.getBV());
                    }
                }
                return new UnitList(new ArrayList<>(names), battleValues);
            }

            @Override
            protected void done() {
                try {
                    UnitList unitList = get();
                    session.setUnits(unitList.names(), unitList.battleValues());
                    LOGGER.debug("[ScenarioEditor] Unit list read: {} units", unitList.names().size());
                    refreshAround();
                    refreshOpenStep();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException exception) {
                    LOGGER.error(exception, "[ScenarioEditor] Could not read the unit list");
                }
            }
        }.execute();
    }

    // endregion

    // region Files

    private void newScenario() {
        if (confirmUnsavedChanges()) {
            showDocument(ScenarioDocument.createNew(), null);
        }
    }

    private void openScenario() {
        if (!confirmUnsavedChanges()) {
            return;
        }
        JFileChooser chooser = scenarioChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File chosen = chooser.getSelectedFile();
        try {
            showDocument(ScenarioDocument.load(chosen), chosen);
            LOGGER.info("[ScenarioEditor] Opened {} ({} comment lines)", chosen,
                  session.document().getCommentLineCount());
        } catch (IOException | ScenarioEditorException exception) {
            LOGGER.info("[ScenarioEditor] Could not open {}: {}", chosen, exception.getMessage());
            JOptionPane.showMessageDialog(this,
                  Messages.getString("ScenarioEditor.openFailed", chosen.getName(), exception.getMessage()),
                  Messages.getString("ScenarioEditor.openFailed.title"), JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Unpacks a scenario pack into a folder of its own in the scenarios folder and opens the scenario. */
    private void openPack() {
        if (!confirmUnsavedChanges()) {
            return;
        }
        JFileChooser chooser = packChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File pack = chooser.getSelectedFile();
        String folderName = pack.getName().replaceFirst("(?i)\\.zip$", "");
        File folder = new File(Configuration.scenariosDir(), folderName);
        if (folder.exists()) {
            LOGGER.info("[ScenarioEditor] Pack {} not opened: the folder {} exists", pack, folder);
            JOptionPane.showMessageDialog(this, Messages.getString("ScenarioEditor.pack.folderExists", folderName),
                  Messages.getString("ScenarioEditor.pack.exported.title"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            File scenario = ScenarioPack.unpack(pack, folder);
            showDocument(ScenarioDocument.load(scenario), scenario);
            LOGGER.info("[ScenarioEditor] Opened pack {} as {}", pack, scenario);
        } catch (IOException | ScenarioEditorException exception) {
            LOGGER.info("[ScenarioEditor] Could not open pack {}: {}", pack, exception.getMessage());
            JOptionPane.showMessageDialog(this,
                  Messages.getString("ScenarioEditor.pack.failed", String.valueOf(exception.getMessage())),
                  Messages.getString("ScenarioEditor.pack.exported.title"), JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Writes the saved scenario and the files it needs from its folder into one zip file. */
    private void exportPack() {
        File file = session.file();
        if (isDirty || (file == null)) {
            JOptionPane.showMessageDialog(this, Messages.getString("ScenarioEditor.pack.saveFirst"),
                  Messages.getString("ScenarioEditor.pack.exported.title"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = packChooser();
        chooser.setSelectedFile(new File(file.getName().replaceFirst("(?i)\\.mms$", "") + ".zip"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File pack = chooser.getSelectedFile();
        try {
            List<String> packed = ScenarioPack.pack(file, pack);
            JOptionPane.showMessageDialog(this, Messages.getString("ScenarioEditor.pack.exported", packed.size(),
                        pack.getName(), String.join("\n", packed)),
                  Messages.getString("ScenarioEditor.pack.exported.title"), JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | ScenarioEditorException exception) {
            LOGGER.info("[ScenarioEditor] Could not write pack {}: {}", pack, exception.getMessage());
            JOptionPane.showMessageDialog(this,
                  Messages.getString("ScenarioEditor.pack.failed", String.valueOf(exception.getMessage())),
                  Messages.getString("ScenarioEditor.pack.exported.title"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private JFileChooser packChooser() {
        JFileChooser chooser = new JFileChooser(Configuration.scenariosDir());
        chooser.setFileFilter(new FileNameExtensionFilter(Messages.getString("ScenarioEditor.pack.fileFilter"),
              "zip"));
        return chooser;
    }

    /** @return {@code true} when the scenario was saved */
    private boolean save() {
        File file = session.file();
        if (file == null) {
            return saveAs();
        }
        if (!acceptCommentLoss()) {
            return false;
        }
        return writeTo(file);
    }

    /** @return {@code true} when the scenario was saved */
    private boolean saveAs() {
        JFileChooser chooser = scenarioChooser();
        File file = session.file();
        if (file != null) {
            chooser.setSelectedFile(file);
        }
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return false;
        }
        File chosen = chooser.getSelectedFile();
        if (!chosen.getName().toLowerCase().endsWith("." + SCENARIO_EXTENSION)) {
            chosen = new File(chosen.getParentFile(), chosen.getName() + "." + SCENARIO_EXTENSION);
        }
        if (chosen.equals(file) && !acceptCommentLoss()) {
            return false;
        }
        if (writeTo(chosen)) {
            session.setFile(chosen);
            refreshAround();
            return true;
        }
        return false;
    }

    private boolean writeTo(File target) {
        try {
            session.document().save(target);
            isDirty = false;
            refreshTitle();
            LOGGER.info("[ScenarioEditor] Saved {}", target);
            return true;
        } catch (IOException exception) {
            LOGGER.error(exception, "[ScenarioEditor] Could not save {}", target);
            JOptionPane.showMessageDialog(this,
                  Messages.getString("ScenarioEditor.saveFailed", target.getName(), exception.getMessage()),
                  Messages.getString("ScenarioEditor.saveFailed.title"), JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /** Asks once per opened file before the first save that would drop its comments. */
    private boolean acceptCommentLoss() {
        int commentLines = session.document().getCommentLineCount();
        if ((commentLines == 0) || isCommentLossAccepted) {
            return true;
        }
        int answer = JOptionPane.showConfirmDialog(this, Messages.getString("ScenarioEditor.comments", commentLines),
              Messages.getString("ScenarioEditor.comments.title"), JOptionPane.OK_CANCEL_OPTION,
              JOptionPane.WARNING_MESSAGE);
        isCommentLossAccepted = (answer == JOptionPane.OK_OPTION);
        return isCommentLossAccepted;
    }

    /** @return {@code true} when it is fine to drop the current scenario (saved, discarded or unchanged) */
    private boolean confirmUnsavedChanges() {
        if (!isDirty) {
            return true;
        }
        File file = session.file();
        String name = (file == null) ? session.document().getName() : file.getName();
        int answer = JOptionPane.showConfirmDialog(this, Messages.getString("ScenarioEditor.unsaved", name),
              Messages.getString("ScenarioEditor.unsaved.title"), JOptionPane.YES_NO_CANCEL_OPTION,
              JOptionPane.WARNING_MESSAGE);
        return switch (answer) {
            case JOptionPane.YES_OPTION -> save();
            case JOptionPane.NO_OPTION -> true;
            default -> false;
        };
    }

    private JFileChooser scenarioChooser() {
        File directory = session.scenarioDirectory();
        JFileChooser chooser = new JFileChooser((directory != null) ? directory : Configuration.scenariosDir());
        chooser.setFileFilter(new FileNameExtensionFilter(Messages.getString("ScenarioEditor.fileFilter"),
              SCENARIO_EXTENSION));
        return chooser;
    }

    private void refreshTitle() {
        File file = session.file();
        String title = (file == null)
              ? Messages.getString("ScenarioEditor.title.newFile")
              : Messages.getString("ScenarioEditor.title.file", file.getName());
        setTitle(isDirty ? Messages.getString("ScenarioEditor.title.unsaved", title) : title);
    }

    // endregion

    // region Leaving the editor

    private void testPlay() {
        if (hasErrors()) {
            JOptionPane.showMessageDialog(this, Messages.getString("ScenarioEditor.testPlay.errors"),
                  Messages.getString("ScenarioEditor.testPlay.errors.title"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        if ((isDirty || (session.file() == null)) && !save()) {
            return;
        }
        File toPlay = session.file();
        LOGGER.info("[ScenarioEditor] Test play of {}", toPlay);
        dispose();
        SwingUtilities.invokeLater(() -> testPlayAction.accept(toPlay));
    }

    private void closeEditor() {
        if (confirmUnsavedChanges()) {
            dispose();
        }
    }

    // endregion

    /** Shows a step's number and name, in bold with a count when it has problems to fix. */
    private final class StepRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
              boolean hasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, hasFocus);
            if (value instanceof EditorStep step) {
                int problems = problemCounts.getOrDefault(step, 0);
                setText((problems == 0) ? step.title()
                      : Messages.getString("ScenarioEditor.rail.withProblems", step.title(), problems));
                setFont(getFont().deriveFont((problems == 0) ? Font.PLAIN : Font.BOLD));
                int padding = UIUtil.scaleForGUI(10);
                setBorder(BorderFactory.createEmptyBorder(0, padding, 0, padding));
            }
            return this;
        }
    }

    /** Shows each problem as "Forces - Error: ..." with the sentence filled in. */
    private static final class ProblemRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
              boolean hasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, hasFocus);
            if (value instanceof ScenarioProblem problem) {
                String step = Messages.getString("ScenarioEditor.step." + EditorStep.of(problem.kind()).name());
                String severity = Messages.getString("ScenarioEditor.severity." + problem.severity().name());
                String sentence = Messages.getString("ScenarioEditor.problem." + problem.kind().name(),
                      problem.arguments().toArray());
                setText(Messages.getString("ScenarioEditor.problem.line", step, severity, sentence));
            }
            return this;
        }
    }

    /** A thin bar split in each side's colour by its share of the BV. */
    private static final class BalanceBar extends JComponent {
        private static final int WIDTH = 140;
        private static final int HEIGHT = 10;
        private final List<Color> colors;
        private final List<Integer> values;

        BalanceBar(List<Color> colors, List<Integer> values) {
            this.colors = colors;
            this.values = values;
            setPreferredSize(UIUtil.scaleForGUI(WIDTH, HEIGHT));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            int total = 0;
            for (int value : values) {
                total += value;
            }
            graphics.setColor(Color.GRAY);
            graphics.fillRect(0, 0, getWidth(), getHeight());
            if (total <= 0) {
                return;
            }
            int left = 0;
            for (int index = 0; index < values.size(); index++) {
                boolean isLast = index == (values.size() - 1);
                int width = isLast ? (getWidth() - left)
                      : (int) Math.round((double) getWidth() * values.get(index) / total);
                graphics.setColor(colors.get(index));
                graphics.fillRect(left, 0, width, getHeight());
                left += width;
            }
        }
    }
}
