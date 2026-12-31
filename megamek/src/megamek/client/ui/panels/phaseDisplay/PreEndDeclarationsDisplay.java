/*
 * Copyright (C) 2025-2026 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.panels.phaseDisplay;

import java.awt.Dialog;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import jakarta.annotation.Nullable;
import megamek.client.event.BoardViewEvent;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.ClientGUI;
import megamek.client.ui.clientGUI.boardview.IBoardView;
import megamek.client.ui.clientGUI.boardview.overlay.ToastLevel;
import megamek.client.ui.dialogs.ConfirmDialog;
import megamek.client.ui.dialogs.phaseDisplay.AbandonUnitDialog;
import megamek.client.ui.dialogs.phaseDisplay.DetonateChargesDialog;
import megamek.client.ui.dialogs.phaseDisplay.InfantryActionDeclarationDialog;
import megamek.client.ui.dialogs.phaseDisplay.MinesweeperActivationDialog;
import megamek.client.ui.dialogs.phaseDisplay.NovaNetworkDialog;
import megamek.client.ui.dialogs.phaseDisplay.TargetChoiceDialog;
import megamek.client.ui.dialogs.phaseDisplay.VariableRangeTargetingDialog;
import megamek.client.ui.enums.DialogResult;
import megamek.client.ui.widget.MegaMekButton;
import megamek.common.HexTarget;
import megamek.common.LosEffects;
import megamek.common.Player;
import megamek.common.actions.ManualStartupAction;
import megamek.common.actions.ScanAction;
import megamek.common.board.Coords;
import megamek.common.compute.InfantryActionStrengths;
import megamek.common.equipment.BridgeLayerLogic;
import megamek.common.equipment.BridgeLayerState;
import megamek.common.equipment.MiscMounted;
import megamek.common.equipment.ScanMission;
import megamek.common.event.entity.GameEntityChangeEvent;
import megamek.common.game.GameTurn;
import megamek.common.rolls.TargetRoll;
import megamek.common.rules.RulesScanning;
import megamek.common.units.AbstractBuildingEntity;
import megamek.common.units.Entity;
import megamek.common.units.Targetable;
import megamek.logging.MMLogger;

public class PreEndDeclarationsDisplay extends AttackPhaseDisplay {
    /** How long after the under-attack prompt opens it is raised again, once it is surely on screen. */
    private static final int PROMPT_RAISE_DELAY_MILLISECONDS = 500;


    /** General pre-end declarations phase diagnostics; tagged [PreEnd]. */
    private static final MMLogger LOGGER = MMLogger.create(PreEndDeclarationsDisplay.class);

    /** Bridge-Layer (AVLB) diagnostics; tagged [AVLB] (shared feature logger, see BridgeLayerState). */
    private static final MMLogger AVLB_LOGGER = MMLogger.create(BridgeLayerState.DIAGNOSTIC_LOGGER_NAME);

    public enum PreEndCommand implements PhaseCommand {
        PREEND_INFANTRY_ACTION("infantryAction"),
        PREEND_NOVA_NETWORK("novaNetwork"),
        PREEND_VAR_RANGE_TARGETING("varRangeTargeting"),
        PREEND_ABANDON("abandon"),
        PREEND_STARTUP("startup"),
        PREEND_DETONATE_CHARGES("detonateCharges"),
        PREEND_MINESWEEPER("minesweeper"),
        PREEND_DEPLOY_BRIDGE("deployBridge"),
        PREEND_SCAN("scan"),
        PREEND_NEXT("next");

        private final String cmd;
        private int priority;

        PreEndCommand(String c) {
            cmd = c;
        }

        @Override
        public String getCmd() {
            return cmd;
        }

        @Override
        public int getPriority() {
            return priority;
        }

        @Override
        public void setPriority(int p) {
            priority = p;
        }

        @Override
        public String toString() {
            return Messages.getString("PreEndDeclarationsDisplay." + getCmd());
        }

        public String getHotKeyDesc() {
            return "";
        }
    }

    protected Map<PreEndCommand, MegaMekButton> buttons;
    protected Targetable target;

    /** True while waiting for the player to click the front hex to confirm a Bridge-Layer (AVLB) deployment. */
    private boolean selectingDeployBridgeHex = false;

    /** Index into the current unit's deployable bridgelayers - the one the multi-mode Deploy Bridge button will lay. */
    private int selectedDeployBridgeIndex = 0;

    /**
     * {@code true} once the local player applied a player-wide declaration (Nova, Variable Targeting, abandon, charges,
     * minesweeper) this turn. These send their data directly rather than queuing an attack, so this flag drives the
     * end-turn button to read "Done" instead of "Skip Turn" - otherwise the player gets no sign the declaration took.
     */
    private boolean declarationMade;
    /** The player answered a prompt about an infantry action this turn, so ending the turn needs no warning. */
    private boolean promptAnswered;
    /** True while waiting for the player to click the hex or unit the selected unit should scan. */
    private boolean selectingScanTarget = false;
    /** The last state the Infantry Action button was set to, so the log records changes and not every refresh. */
    private boolean infantryActionOffered;

    /**
     * Sets the current target and updates button states
     */
    public void setTarget(Targetable newTarget) {
        this.target = newTarget;
        updateButtons();
    }

    public PreEndDeclarationsDisplay(ClientGUI clientgui) {
        super(clientgui);
        clientgui.getClient().getGame().addGameListener(this);

        // TODO: Keyboard shortcuts need parent class support for keybind registration
        // This would require updates to AbstractPhaseDisplay or similar parent classes

        setupStatusBar(Messages.getString("PreEndDeclarationsDisplay.waitingForPreEndDeclarationsPhase"));
        buttons = new HashMap<>();
        setButtons();
        setButtonsTooltips();
        setupButtonPanel();

        // Initialize buttons to disabled state
        setInfantryActionEnabled(false);
        updateDonePanel();
    }

    @Override
    public void removeAllListeners() {
        clientgui.getClient().getGame().removeGameListener(this);
    }

    @Override
    protected void setButtons() {
        for (PreEndCommand command : PreEndCommand.values()) {
            buttons.put(command, createButton(command.getCmd(), "PreEndDeclarationsDisplay."));
        }
        numButtonGroups = (int) Math.ceil((buttons.size() + 0.0) / buttonsPerGroup);
    }

    @Override
    protected void setButtonsTooltips() {
        // The end-phase declaration buttons carry rulebook references; the infantry-combat and next buttons do not.
        setTooltip(PreEndCommand.PREEND_NOVA_NETWORK);
        setTooltip(PreEndCommand.PREEND_VAR_RANGE_TARGETING);
        setTooltip(PreEndCommand.PREEND_ABANDON);
        setTooltip(PreEndCommand.PREEND_STARTUP);
        setTooltip(PreEndCommand.PREEND_DETONATE_CHARGES);
        setTooltip(PreEndCommand.PREEND_MINESWEEPER);
        setTooltip(PreEndCommand.PREEND_SCAN);
    }

    private void setTooltip(PreEndCommand command) {
        buttons.get(command)
              .setToolTipText(Messages.getString("PreEndDeclarationsDisplay." + command.getCmd() + ".tooltip"));
    }

    @Override
    protected List<MegaMekButton> getButtonList() {
        ArrayList<MegaMekButton> buttonList = new ArrayList<>();
        buttonList.add(buttons.get(PreEndCommand.PREEND_INFANTRY_ACTION));
        buttonList.add(buttons.get(PreEndCommand.PREEND_NOVA_NETWORK));
        buttonList.add(buttons.get(PreEndCommand.PREEND_VAR_RANGE_TARGETING));
        buttonList.add(buttons.get(PreEndCommand.PREEND_ABANDON));
        buttonList.add(buttons.get(PreEndCommand.PREEND_STARTUP));
        buttonList.add(buttons.get(PreEndCommand.PREEND_DETONATE_CHARGES));
        buttonList.add(buttons.get(PreEndCommand.PREEND_MINESWEEPER));
        buttonList.add(buttons.get(PreEndCommand.PREEND_DEPLOY_BRIDGE));
        buttonList.add(buttons.get(PreEndCommand.PREEND_SCAN));
        buttonList.add(buttons.get(PreEndCommand.PREEND_NEXT));
        return buttonList;
    }

    @Override
    public void actionPerformed(ActionEvent ev) {
        if (ev.getActionCommand().equals(PreEndCommand.PREEND_INFANTRY_ACTION.getCmd())) {
            showInfantryActionDialogs();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_NOVA_NETWORK.getCmd())) {
            showNovaNetworkDialog();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_VAR_RANGE_TARGETING.getCmd())) {
            showVariableRangeTargetingDialog();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_ABANDON.getCmd())) {
            showAbandonDialog();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_STARTUP.getCmd())) {
            startUp();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_DETONATE_CHARGES.getCmd())) {
            showDetonateChargesDialog();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_MINESWEEPER.getCmd())) {
            showMinesweeperDialog();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_DEPLOY_BRIDGE.getCmd())) {
            deployBridge();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_SCAN.getCmd())) {
            doScan();
        } else if (ev.getActionCommand().equals(PreEndCommand.PREEND_NEXT.getCmd())) {
            selectEntity(nextEligibleUnit());
        }
    }

    private void startUp() {
        Entity entity = currentEntity();
        GameTurn turn = clientgui.getClient().getMyTurn();
        if ((entity == null) || (turn == null) || !turn.isValidEntity(entity, game)
              || !entity.canStartUpInPreEndDeclarations()) {
            return;
        }
        String title = entity.isPendingAbandon()
              ? "MovementDisplay.StartupCancelAbandonDialog.title" : "MovementDisplay.StartupDialog.title";
        String message = entity.isPendingAbandon()
              ? "PreEndDeclarationsDisplay.startup.cancelAbandon.confirm" : "PreEndDeclarationsDisplay.startup.confirm";
        if (clientgui.doYesNoDialog(Messages.getString(title), Messages.getString(message))) {
            clientgui.getClient().sendAttackData(entity.getId(),
                  new Vector<>(List.of(new ManualStartupAction(entity.getId()))));
            endMyTurn();
        }
    }

    /**
     * Enters confirm mode for a Bridge-Layer (AVLB) deployment: the hex directly in front of the unit, along its
     * facing, is the only valid target (TM p.242 / TW), so it is highlighted and the player clicks it to confirm. The
     * bridge is laid there at the end of the next turn if the unit stays stationary.
     */
    private void deployBridge() {
        Entity entity = game.getEntity(currentEntity);
        if (entity == null) {
            AVLB_LOGGER.debug("[AVLB] deploy bridge button pressed with no current entity");
            return;
        }
        if (!BridgeLayerLogic.canDeclareBridgeDeploy(entity, game)) {
            AVLB_LOGGER.debug("[AVLB] {}: deploy bridge pressed but unit is not eligible (see prior [AVLB] gate line)",
                  entity.getShortName());
            return;
        }
        List<MiscMounted> deployable = BridgeLayerLogic.getDeployableBridgeLayers(entity);
        if (deployable.isEmpty()) {
            AVLB_LOGGER.debug("[AVLB] {}: deploy bridge pressed but no deployable bridgelayer", entity.getShortName());
            return;
        }
        // Multi-mode button: the first press enters confirm mode for the first bridge; pressing it again while still
        // confirming cycles to the next bridge (e.g. Right -> Left on the Prometheus). The player commits by clicking
        // the highlighted front hex.
        if (selectingDeployBridgeHex && (deployable.size() > 1)) {
            selectedDeployBridgeIndex = (selectedDeployBridgeIndex + 1) % deployable.size();
        } else {
            selectingDeployBridgeHex = true;
            selectedDeployBridgeIndex = 0;
        }
        MiscMounted selected = deployable.get(selectedDeployBridgeIndex);
        updateDeployBridgeButtonLabel(entity, deployable);
        Coords frontHex = BridgeLayerLogic.getBridgeLayerTargetCoords(entity);
        if (frontHex != null) {
            clientgui.getBoardView().highlight(frontHex);
        }
        if (deployable.size() > 1) {
            MiscMounted next = deployable.get((selectedDeployBridgeIndex + 1) % deployable.size());
            setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.SelectDeployBridgeHexMulti",
                  entity.getLocationName(selected.getLocation()), entity.getLocationName(next.getLocation())));
        } else {
            setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.SelectDeployBridgeHex"));
        }
        AVLB_LOGGER.debug("[AVLB] {}: deploy-confirm; selected bridge at loc {} ({} of {}); front hex {} (facing {})",
              entity.getShortName(), selected.getLocation(), selectedDeployBridgeIndex + 1, deployable.size(), frontHex,
              entity.getFacing());
    }

    /**
     * Sets the Deploy Bridge button label: a plain "Deploy Bridge" for a single bridge, or "Deploy &lt;side&gt; Bridge"
     * (the currently selected bridge's mounted-location name) when the unit carries more than one.
     *
     * @param entity     the current unit
     * @param deployable the unit's deployable bridgelayers, in equipment order
     */
    private void updateDeployBridgeButtonLabel(Entity entity, List<MiscMounted> deployable) {
        MegaMekButton button = buttons.get(PreEndCommand.PREEND_DEPLOY_BRIDGE);
        if (deployable.size() <= 1) {
            button.setText(Messages.getString("PreEndDeclarationsDisplay.deployBridge"));
        } else {
            MiscMounted selected = deployable.get(Math.min(selectedDeployBridgeIndex, deployable.size() - 1));
            button.setText(Messages.getString("PreEndDeclarationsDisplay.deployBridgeSide",
                  entity.getLocationName(selected.getLocation())));
        }
    }

    /**
     * Confirms a Bridge-Layer (AVLB) deployment when the player clicks the hex in front of the unit; a click on any
     * other hex keeps waiting for the correct hex. TM p.242 / TW.
     *
     * @param targetCoords the hex the player clicked
     */
    private void completeDeployBridge(Coords targetCoords) {
        selectingDeployBridgeHex = false;
        Entity entity = game.getEntity(currentEntity);
        if ((entity == null) || !BridgeLayerLogic.canDeclareBridgeDeploy(entity, game)) {
            AVLB_LOGGER.debug("[AVLB] deploy confirm aborted: unit gone or no longer eligible");
            return;
        }
        Coords frontHex = BridgeLayerLogic.getBridgeLayerTargetCoords(entity);
        if (!targetCoords.equals(frontHex)) {
            // The only valid target is the hex in front; keep waiting for it.
            AVLB_LOGGER.debug("[AVLB] {}: clicked {} but the only valid target is the front hex {}; still waiting",
                  entity.getShortName(), targetCoords, frontHex);
            selectingDeployBridgeHex = true;
            setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.SelectDeployBridgeHex"));
            return;
        }
        List<MiscMounted> deployable = BridgeLayerLogic.getDeployableBridgeLayers(entity);
        if (deployable.isEmpty()) {
            return;
        }
        MiscMounted selected = deployable.get(Math.min(selectedDeployBridgeIndex, deployable.size() - 1));
        AVLB_LOGGER.debug("[AVLB] {}: confirmed deploy of bridge at loc {} at front hex {}; sending declaration",
              entity.getShortName(), selected.getLocation(), frontHex);
        clientgui.getClient().sendDeployBridge(currentEntity, entity.getEquipmentNum(selected));
        ready();
    }

    // TODO: Add propertyChange handler for keyboard shortcuts once parent class infrastructure exists

    /**
     * One declaration per building the local player has a stake in: the attacker commits units or withdraws, the
     * defender commits units and crew (TO:AR pp. 169 to 172). Each confirmed dialog goes to the server at once.
     */
    private void showInfantryActionDialogs() {
        Player localPlayer = clientgui.getClient().getLocalPlayer();
        List<AbstractBuildingEntity> stakes = InfantryActionStrengths.stakes(game, localPlayer);
        LOGGER.debug("[InfantryAction] {} declares for {} building(s)", localPlayer.getName(), stakes.size());
        boolean declared = false;
        for (AbstractBuildingEntity building : stakes) {
            declared |= declareFor(localPlayer, building);
        }
        if (declared) {
            registerDeclaration("PreEndDeclarationsDisplay.declared.infantryAction");
        }
        buttons.get(PreEndCommand.PREEND_INFANTRY_ACTION).transferFocus();
    }

    /**
     * Opens the declaration dialog for one building and sends what the player confirmed.
     *
     * @return {@code true} when a declaration went to the server
     */
    private boolean declareFor(Player localPlayer, AbstractBuildingEntity building) {
        clientgui.centerOnUnit(building);
        var dialog = new InfantryActionDeclarationDialog(clientgui.getFrame(), game, localPlayer, building);
        boolean confirmed = dialog.showDialog() == DialogResult.CONFIRMED;
        LOGGER.info("[PreEnd] dialog for {}: {}", building.getShortName(),
              confirmed ? dialog.getDeclaration() : "cancelled");
        if (confirmed && dialog.declaresAnything()) {
            clientgui.getClient().sendInfantryActionDeclaration(dialog.getDeclaration());
            return true;
        }
        return false;
    }

    /**
     * When the turn begins with an infantry action to decide on, asks the player about it and opens the dialog if
     * they say yes: an attacker whose infantry stand inside an enemy building is asked whether to start the action,
     * or to reinforce one already under way; a defender whose building is under attack is asked whether to respond,
     * and told that a building nothing is committed to falls (TO:AR p. 172). Declining leaves the button and the
     * skip-turn check as they were.
     */
    private void offerDeclarations() {
        Player localPlayer = clientgui.getClient().getLocalPlayer();
        boolean declared = false;
        for (AbstractBuildingEntity building : InfantryActionStrengths.stakes(game, localPlayer)) {
            String promptKey = promptFor(localPlayer, building);
            if (promptKey == null) {
                continue;
            }
            LOGGER.info("[PreEnd] {}: asking {} ({})", building.getShortName(), localPlayer.getName(), promptKey);
            clientgui.centerOnUnit(building);
            String title = Messages.getString("PreEndDeclarationsDisplay." + promptKey + ".title");
            String body = Messages.getString("PreEndDeclarationsDisplay." + promptKey + ".message",
                  building.getDisplayName());
            boolean yes = askInFront(title, body);
            promptAnswered = true;
            if ("continueAttack".equals(promptKey) || "continueDefence".equals(promptKey)) {
                // Yes keeps fighting, which needs no declaration; No opens the dialog, where the force can withdraw
                if (!yes) {
                    declared |= declareFor(localPlayer, building);
                }
            } else if (yes) {
                declared |= declareFor(localPlayer, building);
            } else {
                LOGGER.info("[PreEnd] {} declined the {} prompt for {}", localPlayer.getName(), promptKey,
                      building.getShortName());
            }
        }
        if (declared) {
            registerDeclaration("PreEndDeclarationsDisplay.declared.infantryAction");
        }
    }

    /**
     * Asks a yes or no question in a window that comes to the front. The question opens at the start of the
     * player's turn, which can be while another of the game's windows has the focus - after a bot has declared, for
     * instance - and a playtest found it hidden behind until the player clicked the main window. The game window is
     * raised first, the dialog is raised again once it is showing, and both states are logged so a hidden prompt
     * can be told from one that never opened.
     */
    private boolean askInFront(String title, String body) {
        Window activeWindow = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        LOGGER.info("[PreEnd] prompt opening; game window active={}, active window={}",
              clientgui.getFrame().isActive(), describe(activeWindow));
        clientgui.getFrame().toFront();
        ConfirmDialog prompt = new ConfirmDialog(clientgui.getFrame(), title, body);
        Timer raiseOnceShowing = new Timer(PROMPT_RAISE_DELAY_MILLISECONDS, event -> {
            LOGGER.info("[PreEnd] prompt showing={}, active={}; raising it", prompt.isShowing(), prompt.isActive());
            prompt.toFront();
            prompt.requestFocus();
        });
        raiseOnceShowing.setRepeats(false);
        raiseOnceShowing.start();
        prompt.setVisible(true);
        raiseOnceShowing.stop();
        return prompt.getAnswer();
    }

    private static String describe(@Nullable Window window) {
        if (window == null) {
            return "none";
        }
        String kind = window.getClass().getSimpleName();
        return (window instanceof Dialog dialog) ? kind + " '" + dialog.getTitle() + "'" : kind;
    }

    /**
     * Which question, if any, the player is asked about a building at the start of their turn.
     *
     * @return the message key stem, or {@code null} when there is nothing to ask
     */
    private @Nullable String promptFor(Player localPlayer, AbstractBuildingEntity building) {
        boolean running = InfantryActionStrengths.hasActionRunning(game, building);
        if (InfantryActionStrengths.defends(localPlayer, building)) {
            if (!running) {
                return null;
            }
            boolean somethingToCommit = !InfantryActionStrengths.unengagedFriendlyInfantryInside(game, localPlayer,
                  building).isEmpty() || (InfantryActionStrengths.crewAvailableToCommit(building) > 0);
            if (somethingToCommit) {
                return "underAttack";
            }
            // Nothing left to commit: the only question is whether to hold, under the house rule that lets them go
            return InfantryActionStrengths.canWithdrawDefence(game, localPlayer, building) ? "continueDefence" : null;
        }
        boolean unengagedInside = !InfantryActionStrengths.unengagedFriendlyInfantryInside(game, localPlayer,
              building).isEmpty();
        if (!unengagedInside) {
            // Only engaged units: the fight goes on unless the player withdraws the force
            return running ? "continueAttack" : null;
        }
        return running ? "reinforce" : "startAttack";
    }

    /** Whether the local player has an infantry action to declare for anywhere on the board. */
    private boolean hasInfantryActionStake() {
        return !InfantryActionStrengths.stakes(game, clientgui.getClient().getLocalPlayer()).isEmpty();
    }

    @Override
    protected String getDoneButtonLabel() {
        return Messages.getString("PreEndDeclarationsDisplay.Done");
    }

    @Override
    protected String getSkipTurnButtonLabel() {
        return Messages.getString("PreEndDeclarationsDisplay.Skip");
    }

    /**
     * Checks for nag conditions before ending turn.
     *
     * @return {@code true} if the turn should be cancelled
     */
    private boolean checkNags() {
        Entity entity = currentEntity();
        if (entity == null) {
            return false;
        }
        // Only nag about un-declared infantry combat for a unit that could actually initiate it. Other units in this
        // phase (a unit making an end-phase declaration, or a bridgelayer that chose not to deploy) end silently.
        boolean undeclaredAction = attacks.isEmpty() && !declarationMade && !promptAnswered
              && hasInfantryActionStake();
        if (undeclaredAction) {
            LOGGER.debug("[PreEnd] {}: nag - an infantry action awaits a declaration; confirming skip",
                  entity.getShortName());
            String title = Messages.getString("PreEndDeclarationsDisplay.skipTurn.title");
            String body = Messages.getString("PreEndDeclarationsDisplay.skipTurn.message");
            return !clientgui.doYesNoDialog(title, body);  // User canceled
        }
        return false;
    }

    @Override
    public void ready() {
        if (checkNags()) {
            return;
        }

        // A player gets one declarations turn, held by one of their units, but Next lets them select any unit of
        // theirs to give it a scan order. Ending the turn has to name the unit that actually holds it. Naming any
        // other one left the turn open, so the selection bounced back to the turn holder and Done had to be
        // pressed a second time.
        int turnHolder = entityHoldingTheTurn();
        LOGGER.debug("[PreEnd] ready: selected entity {} advancing turn as holder {} with {} action(s)",
              currentEntity, turnHolder, attacks.size());
        // Always send attack data to advance turn, even if empty
        clientgui.getClient().sendAttackData(turnHolder, attacks.toVector());
        removeAllAttacks();

        endMyTurn();
    }

    @Override
    public void clear() {
        setTarget(null);
        removeAllAttacks();
    }

    //
    // BoardViewListener
    //
    @Override
    public void hexSelected(BoardViewEvent event) {
        if (isIgnoringEvents()) {
            return;
        }

        Coords coords = event.getCoords();
        if (isMyTurn() && (coords != null) && (currentEntity() != null)) {
            // Confirming a Bridge-Layer (AVLB) deploy target takes priority over normal target selection.
            if (selectingDeployBridgeHex) {
                completeDeployBridge(coords);
                return;
            }
            if (selectingScanTarget) {
                completeScan(coords, event.getBoardId());
                return;
            }
            Targetable chosenTarget = chooseTarget(coords, event.getBoardId());
            if (chosenTarget != null) {
                target(chosenTarget);
            }
        }
    }

    @Override
    public void hexMoused(BoardViewEvent event) {
        if (isIgnoringEvents() || !isMyTurn()) {
            return;
        }

        // Update cursor position for hex info display
        //if (event.getCoords() != null) {
        //    clientgui.getBoardView().cursor(event.getCoords());
        //}
        // This display has no torso twist, so the shift key never suppresses the selection.
        applyHexMouseAction(event, false);
    }

    @Override
    public void unitSelected(BoardViewEvent event) {
        if (isIgnoringEvents()) {
            return;
        }

        Entity clickedEntity = game.getEntity(event.getEntityId());
        if (clickedEntity != null && isMyTurn()) {
            // the player's pre-End turn is one turn for all their units, so any unit that could scan may be picked
            // to give its order, not only the unit the turn was collapsed onto
            boolean isOwnScanner = (clickedEntity.getOwner() != null)
                  && clickedEntity.getOwner().equals(clientgui.getClient().getLocalPlayer())
                  && ScanMission.canOrderScan(clickedEntity);
            if (isOwnScanner || clientgui.getClient().getMyTurn().isValidEntity(clickedEntity, game)) {
                selectEntity(clickedEntity.getId());
            }
        }
    }

    /**
     * Sets the current target and updates display
     */
    public void target(Targetable t) {
        setTarget(t);
        //clientgui.getBoardView().select(t.getPosition());
    }

    /**
     * Chooses a target from the given hex coordinates. If multiple entities exist at the hex, shows a dialog for
     * selection.
     */
    private Targetable chooseTarget(Coords coords, int boardId) {
        // The engine's own hex lookup, which every other display uses. The hand-written filter this replaces
        // asked isBoardable(), which means "can be boarded" and is false for everything but a building, so no unit
        // was ever offered and every click fell back to the hex.
        List<Targetable> targets = new ArrayList<>();
        for (Entity candidate : game.getEntitiesVector(coords, boardId, true)) {
            // Not the scanner itself: clicking your own hex means the hex, which is how infantry read the ground
            // they stand on.
            if (candidate.getId() != currentEntity) {
                targets.add(candidate);
            }
        }

        if (targets.isEmpty()) {
            return null;
        } else if (targets.size() == 1) {
            return targets.getFirst();
        } else {
            // Multiple targets - show choice dialog
            return TargetChoiceDialog.showSingleChoiceDialog(
                  clientgui.getFrame(),
                  "PreEndDeclarationsDisplay.ChooseTargetDialog.title",
                  Messages.getString("PreEndDeclarationsDisplay.ChooseTargetDialog.message"),
                  targets,
                  clientgui,
                  game.getEntity(currentEntity)
            );
        }
    }

    /**
     * Picks what a click on this hex means for a scan. Ordinary targeting offers the units in the hex and falls back
     * to the ground, but a hex holding an objective marker is itself worth scanning, so both are offered and the
     * player chooses. Without this, a marker sharing a hex with a unit could never be scanned: the unit always won,
     * and no choice was offered because there was only one candidate.
     *
     * @param coords  the hex that was clicked
     * @param boardId the board it is on
     *
     * @return what to scan, or {@code null} when the player closed the choice dialog without picking
     */
    private @Nullable Targetable chooseScanTarget(Coords coords, int boardId) {
        List<Targetable> candidates = new ArrayList<>();
        for (Entity candidate : game.getEntitiesVector(coords, boardId, true)) {
            // Not the scanner itself: clicking your own hex means the hex, which is how infantry read the ground
            // they stand on.
            if (candidate.getId() != currentEntity) {
                candidates.add(candidate);
            }
        }
        // The ground itself is always one of the answers. A player clicking a hex with a unit standing in it
        // may well mean the hex, which is the only way to read a building or a control point under someone's
        // feet, so the choice is theirs to make rather than one this code guesses at.
        candidates.add(new HexTarget(coords, boardId, Targetable.TYPE_HEX_CLEAR));
        if (candidates.size() == 1) {
            return candidates.getFirst();
        }
        return TargetChoiceDialog.showSingleChoiceDialog(clientgui.getFrame(),
              "PreEndDeclarationsDisplay.ChooseTargetDialog.title",
              Messages.getString("PreEndDeclarationsDisplay.ChooseTargetDialog.message"),
              candidates,
              clientgui,
              game.getEntity(currentEntity));
    }

    /**
     * Puts a scan order on this client's own copy of the unit and tells the board, so the sweep and the labels
     * follow the click instead of the packet. The server confirms or refuses a moment later and its answer
     * replaces this one, so nothing here decides the rules - it only stops the board lagging the player.
     *
     * @param scanner the unit whose order changed
     * @param order   the order it now carries, or {@code null} when it was withdrawn
     */
    private void showTheOrderImmediately(Entity scanner, @Nullable ScanAction order) {
        scanner.setPendingScan(order);
        game.processGameEvent(new GameEntityChangeEvent(this, scanner));
    }

    /**
     * Works out which of the player's units the declarations turn belongs to. The selected unit is usually the
     * right answer, but the player may have used Next to step onto a unit that has no turn of its own, and ending
     * the turn in that unit's name does nothing.
     *
     * @return the unit id to end the turn with
     */
    private int entityHoldingTheTurn() {
        GameTurn myTurn = clientgui.getClient().getMyTurn();
        Entity selected = game.getEntity(currentEntity);
        if ((myTurn != null) && (selected != null) && myTurn.isValidEntity(selected, game)) {
            return currentEntity;
        }
        int turnHolder = clientgui.getClient().getFirstEntityNum();
        return (turnHolder == Entity.NONE) ? currentEntity : turnHolder;
    }

    /**
     * Updates button states based on current game state
     */
    protected void updateButtons() {
        Entity entity = game.getEntity(currentEntity);

        // The end-phase declarations are player-wide: their dialogs act on every eligible unit (or charge) the local
        // player owns, so they are enabled on the player's turn regardless of which unit is currently selected.
        boolean nova = hasNovaUnits();
        boolean variableRange = hasVariableRangeUnits();
        boolean abandon = hasAbandonableUnits();
        boolean charges = hasDemolitionCharges();
        boolean minesweeper = hasMinesweeperUnits();
        setNovaNetworkEnabled(nova);
        setVariableRangeTargetingEnabled(variableRange);
        setAbandonEnabled(abandon);
        GameTurn turn = clientgui.getClient().getMyTurn();
        buttons.get(PreEndCommand.PREEND_STARTUP).setEnabled(isMyTurn() && (entity != null) && (turn != null)
              && turn.isValidEntity(entity, game) && entity.canStartUpInPreEndDeclarations());
        setDetonateChargesEnabled(charges);
        setMinesweeperEnabled(minesweeper);

        // Bridge-Layer (AVLB) deployment is entity-scoped: it depends on the selected unit (vehicle or quad Mek).
        boolean canDeployBridge = (entity != null) && BridgeLayerLogic.canDeclareBridgeDeploy(entity, game);
        setDeployBridgeEnabled(canDeployBridge);
        // lit whenever the selected unit could scan at all; where it scans is asked for after the press
        setScanEnabled(isMyTurn() && (entity != null) && ScanMission.canOrderScan(entity));
        // Without this the button is never switched on, so a player cannot move off whichever unit came first
        List<Entity> eligible = eligibleUnits();
        boolean canChangeUnit = isMyTurn() && (eligible.size() > 1);
        setNextUnitEnabled(canChangeUnit);
        if (!canChangeUnit) {
            LOGGER.debug("[PreEnd] Next Unit disabled: myTurn={}, {} of the player's unit(s) can act this phase [{}]",
                  isMyTurn(), eligible.size(),
                  eligible.stream().map(Entity::getShortName).collect(Collectors.joining(", ")));
        }
        updateScanButtonLabel();
        if (entity != null) {
            // Show the button on its first selectable bridge from the start (e.g. "Deploy Right Bridge" on a unit
            // with two bridges) rather than a generic label.
            updateDeployBridgeButtonLabel(entity, BridgeLayerLogic.getDeployableBridgeLayers(entity));
        }

        // Infantry actions are player-wide: one declaration per building the player has a stake in
        boolean canInitiate = isMyTurn() && hasInfantryActionStake() && !declarationMade;
        if (canInitiate != infantryActionOffered) {
            infantryActionOffered = canInitiate;
            LOGGER.info("[PreEnd] Infantry Action button {}: myTurn={}, stake={}, declarationMade={}",
                  canInitiate ? "enabled" : "disabled", isMyTurn(), hasInfantryActionStake(), declarationMade);
        }
        setInfantryActionEnabled(canInitiate);
        updateDonePanel();

        LOGGER.debug("[PreEnd] updateButtons: currentEntity={}, infantryCombat={}, deployBridge={}, nova={}, vrt={}, "
                    + "abandon={}, charges={}, minesweeper={}, declarationMade={}, butDoneEnabled={}, butSkipEnabled={}",
              currentEntity, canInitiate, canDeployBridge, nova, variableRange, abandon, charges, minesweeper,
              declarationMade, butDone.isEnabled(), butSkipTurn.isEnabled());
    }

    @Override
    protected void updateDonePanel() {
        // A player-wide declaration sends its data directly and never queues an attack, so also treat a made
        // declaration as "acted". Without this the button stays on "Skip Turn" and reads as if nothing happened.
        boolean acted = !attacks.isEmpty() || declarationMade;
        updateDonePanelButtons(getDoneButtonLabel(), getSkipTurnButtonLabel(), acted,
              acted ? attacks.getDescriptions() : null);
    }

    /**
     * Records that the local player applied a player-wide declaration this turn and shows a confirmation toast. Flips
     * the end-turn button to "Done" so the player can see the declaration registered.
     *
     * @param confirmationKey i18n key for the confirmation toast text
     */
    private void registerDeclaration(String confirmationKey) {
        clientgui.addToast(ToastLevel.SUCCESS, Messages.getString(confirmationKey));
        registerDeclaration();
    }

    /**
     * Records that the local player applied a player-wide declaration this turn, without its own toast (used where the
     * dialog already shows one, e.g. Detonate Charges). Flips the end-turn button to "Done".
     */
    private void registerDeclaration() {
        declarationMade = true;
        LOGGER.debug("[PreEnd] declaration registered for {}", currentEntity);
        updateButtons();
    }


    /**
     * The local player's units that can do something in this phase, in display order. The pre-End declarations are
     * player-wide rather than one turn per unit, so the player must be free to move between their own units.
     *
     * @return those units, which may be empty
     */
    private List<Entity> eligibleUnits() {
        List<Entity> eligible = new ArrayList<>();
        for (Entity entity : game.getEntitiesVector()) {
            boolean isMine = (entity.getOwner() != null)
                  && (entity.getOwnerId() == clientgui.getClient().getLocalPlayer().getId());
            if (isMine && entity.isEligibleForPreEndDeclarations()) {
                eligible.add(entity);
            }
        }
        eligible.sort(Comparator.comparingInt(Entity::getId));
        return eligible;
    }

    /**
     * @return the id of the next of the player's own units that can act this phase, wrapping around, or the current
     *       one when there is nothing else to move to
     */
    private int nextEligibleUnit() {
        List<Entity> eligible = eligibleUnits();
        if (eligible.isEmpty()) {
            return currentEntity;
        }
        int position = -1;
        for (int index = 0; index < eligible.size(); index++) {
            if (eligible.get(index).getId() == currentEntity) {
                position = index;
                break;
            }
        }
        Entity next = eligible.get((position + 1) % eligible.size());
        LOGGER.debug("[PreEnd] Next Unit: {} of {} eligible, moving to {}", position + 1, eligible.size(),
              next.getShortName());
        return next.getId();
    }

    /** Lights the Next Unit button when the player has more than one unit worth moving between. */
    protected void setNextUnitEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_NEXT).setEnabled(enabled);
    }

    /**
     * The Scan button is its own cancel: pressing it a second time backs out. Players went looking for a separate
     * Cancel button, so while a target is being picked the button says Cancel Scan instead.
     */
    private void updateScanButtonLabel() {
        Entity scanner = game.getEntity(currentEntity);
        boolean orderQueued = (scanner != null) && (scanner.getPendingScan() != null);
        boolean cancels = selectingScanTarget || orderQueued;
        MegaMekButton scanButton = buttons.get(PreEndCommand.PREEND_SCAN);
        scanButton.setText(Messages.getString(cancels
              ? "PreEndDeclarationsDisplay.scanCancel"
              : "PreEndDeclarationsDisplay.scan"));
        // Lit for as long as scanning is armed, so the player can see the mode is on and that pressing it undoes it
        scanButton.setActive(cancels);
        LOGGER.debug("[Scan] button label -> {} (unit={}, picking={}, orderQueued={}, enabled={})",
              cancels ? "Cancel Scan" : "Scan",
              (scanner == null) ? "none selected" : scanner.getShortName(),
              selectingScanTarget, orderQueued, scanButton.isEnabled());
    }

    protected void setScanEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_SCAN).setEnabled(enabled);
        clientgui.getMenuBar().setEnabled(PreEndCommand.PREEND_SCAN.getCmd(), enabled);
    }

    /**
     * @return why the selected unit cannot scan that hex or unit, or {@code null} when it can. The same three questions
     *       the server asks when it resolves the order - the ruleset, range, line of sight - so no order is sent that
     *       the server would refuse.
     */
    private @Nullable String scanRefusal(Entity scanner, Targetable scanTarget) {
        if ((scanTarget.getPosition() == null) || !ScanMission.canOrderScan(scanner)) {
            return Messages.getString("PreEndDeclarationsDisplay.scanRefused",
                  Messages.getString("ObjectiveScan.cannotScanNow"));
        }
        RulesScanning rules = ScanMission.scanningRules(game);
        TargetRoll targetRoll = rules.scanTargetRoll(scanner, scanTarget);
        if (targetRoll.getValue() == TargetRoll.IMPOSSIBLE) {
            return Messages.getString("PreEndDeclarationsDisplay.scanRefused", targetRoll.getDesc());
        }
        int distance = RulesScanning.scanDistance(scanner, scanTarget);
        int range = rules.scanningRange(scanner, scanTarget);
        if (distance > range) {
            return Messages.getString("PreEndDeclarationsDisplay.scanOutOfRange", distance, range);
        }
        if (!RulesScanning.occupiesTargetBuilding(scanner, scanTarget)
              && !LosEffects.calculateLOS(game, scanner, scanTarget).canSee()) {
            return Messages.getString("PreEndDeclarationsDisplay.scanNoLineOfSight");
        }
        return null;
    }

    /**
     * The Scan button: asks the player for the hex or unit to scan, and pressing it again withdraws the question.
     * The order itself is sent from {@link #completeScan(Coords, int)} when the hex is clicked.
     */
    private void doScan() {
        Entity scanner = game.getEntity(currentEntity);
        if (scanner == null) {
            return;
        }
        if (selectingScanTarget) {
            selectingScanTarget = false;
            setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.its_your_turn"));
            LOGGER.debug("[Scan] {} scan order withdrawn before a target was chosen", scanner.getShortName());
            updateScanButtonLabel();
            return;
        }
        if (scanner.getPendingScan() != null) {
            // The order is already with the server, so take it back rather than making the player pick another hex
            clientgui.getClient().sendScanWithdraw(scanner.getId());
            scanner.setPendingScan(null);
            showTheOrderImmediately(scanner, null);
            setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.its_your_turn"));
            clientgui.addToast(ToastLevel.INFO,
                  Messages.getString("PreEndDeclarationsDisplay.scanWithdrawn", scanner.getShortName()));
            LOGGER.info("[Scan] {} withdrew its scan order", scanner.getShortName());
            updateScanButtonLabel();
            return;
        }
        selectingScanTarget = true;
        setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.SelectScanTarget",
              scanner.getShortName(),
              scanningRangeText(ScanMission.scanningRules(game).scanningRange(scanner, null))));
        LOGGER.debug("[Scan] {} waiting for a hex or unit to scan", scanner.getShortName());
        updateScanButtonLabel();
    }

    /**
     * @param scanningRange the unit's scanning range
     *
     * @return the range as the player should read it: the number of hexes, or a word for a ruleset that sets no
     *       distance limit, so the status bar never shows a meaningless very large number
     */
    private static String scanningRangeText(int scanningRange) {
        return RulesScanning.isUnlimitedRange(scanningRange)
              ? Messages.getString("PreEndDeclarationsDisplay.scanRangeSensors")
              : String.valueOf(scanningRange);
    }

    /**
     * Sends the selected unit's order to scan the clicked hex, or the unit standing in it, in the End Phase. The
     * order goes to the server at once, like the other declarations of this phase, so the player can go on to give
     * other units theirs before pressing Done. One scan per unit per turn: a later order replaces an earlier one.
     *
     * @param coords  the clicked hex
     * @param boardId the board it is on
     */
    private void completeScan(Coords coords, int boardId) {
        selectingScanTarget = false;
        setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.its_your_turn"));
        Entity scanner = game.getEntity(currentEntity);
        if (scanner == null) {
            return;
        }
        Targetable scanTarget = chooseScanTarget(coords, boardId);
        if (scanTarget == null) {
            return;
        }
        String refusal = scanRefusal(scanner, scanTarget);
        if (refusal != null) {
            clientgui.addToast(ToastLevel.WARNING, refusal, scanner);
            LOGGER.debug("[Scan] {} cannot scan {}: {}", scanner.getShortName(), coords.getBoardNum(), refusal);
            return;
        }
        ScanAction order = (scanTarget instanceof Entity targetUnit)
              ? new ScanAction(currentEntity, targetUnit.getId())
              : new ScanAction(currentEntity, coords, boardId);
        clientgui.getClient().sendScanOrder(order);
        // Show the order at once rather than after the round trip. A scan order lives for part of one turn and a
        // player often re-points it two or three times before ending the turn, so waiting for the server to
        // confirm left the sweep lagging a click behind the choice. The server's own update follows and wins.
        showTheOrderImmediately(scanner, order);
        String targetName = (scanTarget instanceof Entity targetUnit)
              ? targetUnit.getShortName()
              : scanTarget.getPosition().getBoardNum();
        LOGGER.info("[Scan] {} ordered to scan {} in the End Phase", scanner.getShortName(), targetName);
        clientgui.addToast(ToastLevel.SUCCESS,
              Messages.getString("PreEndDeclarationsDisplay.scanQueued", scanner.getShortName(), targetName));
        updateScanButtonLabel();
        registerDeclaration();
    }

    /**
     * Enables or disables the initiate infantry combat button
     */
    protected void setInfantryActionEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_INFANTRY_ACTION).setEnabled(enabled);
        clientgui.getMenuBar().setEnabled(PreEndCommand.PREEND_INFANTRY_ACTION.getCmd(), enabled);
    }

    /**
     * Shows the Nova CEWS network management dialog (IO:AE p.60).
     */
    private void showNovaNetworkDialog() {
        NovaNetworkDialog dialog = new NovaNetworkDialog(clientgui.getFrame(), clientgui);
        dialog.setVisible(true);
        if (dialog.wasApplied()) {
            registerDeclaration("PreEndDeclarationsDisplay.declared.novaNetwork");
        }
    }

    /**
     * The local player's id, or {@link Player#PLAYER_NONE} when there is no local player (e.g. an observer or during
     * early initialization). PLAYER_NONE matches no owned unit, so the player-wide checks below return false.
     */
    private int localPlayerId() {
        Player localPlayer = clientgui.getClient().getLocalPlayer();
        return (localPlayer == null) ? Player.PLAYER_NONE : localPlayer.getId();
    }

    /**
     * Checks if the local player has any Nova CEWS units whose CEWS is currently functioning. A Nova the player has
     * switched to "Off" cannot be reconfigured (the button grays out), though it keeps its network membership and
     * rejoins when switched back on.
     */
    private boolean hasNovaUnits() {
        int localPlayerId = localPlayerId();
        boolean hasSwitchedOffNova = false;
        for (Entity entity : game.getEntitiesVector()) {
            if (entity.getOwnerId() != localPlayerId) {
                continue;
            }
            if (entity.hasActiveNovaCEWS()) {
                return true;
            }
            if (entity.hasNovaCEWS()) {
                hasSwitchedOffNova = true;
            }
        }
        if (hasSwitchedOffNova) {
            LOGGER.debug("[PreEnd] Nova network button disabled - all of the player's Nova CEWS are switched off");
        }
        return false;
    }

    private void setNovaNetworkEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_NOVA_NETWORK).setEnabled(enabled);
    }

    /**
     * Shows the Variable Range Targeting mode selection dialog (BMM pg. 86).
     */
    private void showVariableRangeTargetingDialog() {
        VariableRangeTargetingDialog dialog = new VariableRangeTargetingDialog(clientgui.getFrame(), clientgui);
        dialog.setVisible(true);
        if (dialog.wasApplied()) {
            registerDeclaration("PreEndDeclarationsDisplay.declared.varRangeTargeting");
        }
        buttons.get(PreEndCommand.PREEND_VAR_RANGE_TARGETING).transferFocus();
    }

    /**
     * Checks if the local player has any units with the Variable Range Targeting quirk.
     */
    private boolean hasVariableRangeUnits() {
        int localPlayerId = localPlayerId();
        return game.getEntitiesVector().stream()
              .filter(entity -> entity.getOwnerId() == localPlayerId)
              .anyMatch(Entity::hasVariableRangeTargeting);
    }

    private void setVariableRangeTargetingEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_VAR_RANGE_TARGETING).setEnabled(enabled);
    }

    /**
     * Shows the Unit Abandonment dialog (TO:AR p.165: announce abandonment in the End Phase).
     */
    private void showAbandonDialog() {
        AbandonUnitDialog dialog = new AbandonUnitDialog(clientgui.getFrame(), clientgui);
        dialog.setVisible(true);
        if (dialog.wasApplied()) {
            registerDeclaration("PreEndDeclarationsDisplay.declared.abandon");
        }
        buttons.get(PreEndCommand.PREEND_ABANDON).transferFocus();
    }

    /**
     * Checks if the local player has any units that can announce crew abandonment (Meks: prone+shutdown, vehicles: any,
     * escape pods: crew can exit).
     */
    private boolean hasAbandonableUnits() {
        int localPlayerId = localPlayerId();
        return game.getEntitiesVector().stream()
              .filter(entity -> entity.getOwnerId() == localPlayerId)
              .anyMatch(Entity::canAnnounceAbandon);
    }

    private void setAbandonEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_ABANDON).setEnabled(enabled);
    }

    /**
     * Shows the Detonate Charges dialog (TO:AUE p.152: detonation of finished demolition charges is announced in any
     * End Phase after the charges were set).
     */
    private void showDetonateChargesDialog() {
        DetonateChargesDialog dialog = new DetonateChargesDialog(clientgui.getFrame(), clientgui);
        dialog.setVisible(true);
        if (dialog.wasApplied()) {
            // The dialog already shows its own "charges announced" toast, so flip the button without a second toast.
            registerDeclaration();
        }
        buttons.get(PreEndCommand.PREEND_DETONATE_CHARGES).transferFocus();
    }

    /**
     * Checks if the local player has any demolition charges set on any building.
     */
    private boolean hasDemolitionCharges() {
        int localPlayerId = localPlayerId();
        return game.getBoards().values().stream()
              .flatMap(board -> board.getBuildingsVector().stream())
              .flatMap(building -> building.getDemolitionCharges().stream())
              .anyMatch(charge -> charge.playerId == localPlayerId);
    }

    private void setDetonateChargesEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_DETONATE_CHARGES).setEnabled(enabled);
    }

    /**
     * Shows the Minesweeper activation dialog (TO:AUE p.138: the sweeper is activated or deactivated in the End Phase,
     * taking effect next turn).
     */
    private void showMinesweeperDialog() {
        MinesweeperActivationDialog dialog = new MinesweeperActivationDialog(clientgui.getFrame(), clientgui);
        dialog.setVisible(true);
        if (dialog.wasApplied()) {
            registerDeclaration("PreEndDeclarationsDisplay.declared.minesweeper");
        }
        buttons.get(PreEndCommand.PREEND_MINESWEEPER).transferFocus();
    }

    /**
     * Checks if the local player has any units mounting a minesweeper.
     */
    private boolean hasMinesweeperUnits() {
        int localPlayerId = localPlayerId();
        return game.getEntitiesVector().stream()
              .filter(entity -> entity.getOwnerId() == localPlayerId)
              .anyMatch(Entity::hasMinesweeper);
    }

    private void setMinesweeperEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_MINESWEEPER).setEnabled(enabled);
    }

    /**
     * Enables or disables the Deploy Bridge button.
     */
    protected void setDeployBridgeEnabled(boolean enabled) {
        buttons.get(PreEndCommand.PREEND_DEPLOY_BRIDGE).setEnabled(enabled);
    }

    /**
     * Selects one of the local player's units for this turn. Public because the map menu's right-click Select
     * offers it, the same way it does in the Movement, Firing and Physical phases.
     *
     * @param entityId the unit to select
     */
    public void selectEntity(int entityId) {
        Entity selected = game.getEntity(entityId);
        if (selected == null) {
            return;
        }
        LOGGER.debug("[PreEnd] selected {} (canDeployBridge={}, canInitiateInfantryCombat={})",
              selected.getShortName(), BridgeLayerLogic.canDeclareBridgeDeploy(selected, game),
              selected.canInitiateInfantryVsInfantryCombat());

        currentEntity = entityId;
        // Reset the multi-mode Deploy Bridge selection for the newly selected unit; updateButtons() sets the label.
        selectingDeployBridgeHex = false;
        selectedDeployBridgeIndex = 0;
        selectingScanTarget = false;
        clientgui.setSelectedEntityNum(entityId);
        clientgui.getUnitDisplay().displayEntity(selected);
        clientgui.getBoardView().highlight(selected.getPosition());
        clientgui.getBoardView().centerOnHex(selected.getPosition());

        updateButtons();
    }

    /**
     * Called when the player's turn begins
     */
    private void beginMyTurn() {
        declarationMade = false;
        promptAnswered = false;
        Player localPlayer = clientgui.getClient().getLocalPlayer();
        LOGGER.info("[PreEnd] {}'s declaration turn begins; infantry action stakes: {}", localPlayer.getName(),
              InfantryActionStrengths.stakes(game, localPlayer).stream()
                    .map(building -> (InfantryActionStrengths.defends(localPlayer, building) ? "defends "
                          : "attacks ") + building.getShortName())
                    .toList());
        clientgui.maybeShowUnitDisplay();
        setTarget(null);
        selectingDeployBridgeHex = false;

        // Auto-select first entity
        if (GUIP.getAutoSelectNextUnit()) {
            selectEntity(clientgui.getClient().getFirstEntityNum());
        }

        // Let updateButtons() -> updateDonePanel() decide the Done/Skip state. Do NOT force butDone disabled here:
        // with "nag for no action" off the Done button doubles as Skip Turn, so disabling it would strand a player who
        // has nothing to declare (e.g. a unit eligible only for a player-wide declaration) with no way to end the turn.
        updateButtons();
        startTimer();
        LOGGER.debug("[PreEnd] beginMyTurn complete: currentEntity={}, butDoneEnabled={}, butSkipEnabled={}",
              currentEntity, butDone.isEnabled(), butSkipTurn.isEnabled());
        // After the turn's buttons are settled, so the player can still act from the button if they say no
        SwingUtilities.invokeLater(this::offerDeclarations);
    }

    /**
     * Called when the player's turn ends
     */
    private void endMyTurn() {
        declarationMade = false;
        currentEntity = Entity.NONE;
        stopTimer();
        disableButtons();
        setTarget(null);
        clientgui.onAllBoardViews(IBoardView::clearMarkedHexes);
    }

    /**
     * Disables all action buttons
     */
    private void disableButtons() {
        setInfantryActionEnabled(false);
        setNovaNetworkEnabled(false);
        setVariableRangeTargetingEnabled(false);
        setAbandonEnabled(false);
        buttons.get(PreEndCommand.PREEND_STARTUP).setEnabled(false);
        setDetonateChargesEnabled(false);
        setMinesweeperEnabled(false);
        setDeployBridgeEnabled(false);
        selectingDeployBridgeHex = false;
        selectedDeployBridgeIndex = 0;
        butDone.setEnabled(false);
    }

    //
    // GameListener
    //
    /**
     * The server owns whether a scan order stands, and it tells us by sending the unit back. Refreshing the buttons
     * here is what moves the Scan button to Cancel Scan once the order is accepted, and back again once it is
     * withdrawn, without the client guessing ahead of the server.
     */
    @Override
    public void gameEntityChange(GameEntityChangeEvent event) {
        super.gameEntityChange(event);
        boolean isTheSelectedUnit = (event.getEntity() != null) && (event.getEntity().getId() == currentEntity);
        if (isTheSelectedUnit && isMyTurn()) {
            updateButtons();
        }
    }

    @Override
    public void gameTurnChange(megamek.common.event.GameTurnChangeEvent e) {
        if (isIgnoringEvents()) {
            return;
        }

        if (!game.getPhase().isPreEndDeclarations()) {
            return;
        }

        boolean myTurn = clientgui.getClient().isMyTurn();
        boolean simultaneous = game.getPhase().isSimultaneous(game);

        if (!simultaneous) {
            if (myTurn) {
                beginMyTurn();
                String s = getRemainingPlayerWithTurns();
                setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.its_your_turn") + s);
                clientgui.bingMyTurn();
            } else {
                endMyTurn();
                String playerName;

                if (e.getPlayer() != null) {
                    playerName = e.getPlayer().getName();
                } else {
                    playerName = "Unknown";
                }

                setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.its_others_turn", playerName));
                clientgui.bingOthersTurn();
            }
        }
    }

    @Override
    public void gamePhaseChange(megamek.common.event.GamePhaseChangeEvent e) {
        // In case of a /reset command, ensure the state gets reset
        if (game.getPhase().isLounge()) {
            endMyTurn();
        }

        // Are we ignoring events?
        if (isIgnoringEvents()) {
            return;
        }

        if (isMyTurn() && !game.getPhase().isPreEndDeclarations()) {
            endMyTurn();
        }

        if (game.getPhase().isPreEndDeclarations()) {
            setStatusBarText(Messages.getString("PreEndDeclarationsDisplay.waitingForPreEndDeclarationsPhase"));
        }
    }
}
