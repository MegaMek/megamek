/*
 * Copyright (C) 2000-2005 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2002-2026 The MegaMek Team. All Rights Reserved.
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

import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.util.*;
import javax.swing.JOptionPane;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import jakarta.annotation.Nullable;
import megamek.client.event.BoardViewEvent;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.ClientGUI;
import megamek.client.ui.clientGUI.boardview.BoardView;
import megamek.client.ui.clientGUI.boardview.IBoardView;
import megamek.client.ui.clientGUI.boardview.overlay.ToastLevel;
import megamek.client.ui.dialogs.phaseDisplay.BombPayloadDialog;
import megamek.client.ui.dialogs.phaseDisplay.SuicideImplantsDialog;
import megamek.client.ui.dialogs.phaseDisplay.TargetChoiceDialog;
import megamek.client.ui.dialogs.phaseDisplay.TriggerAPPodDialog;
import megamek.client.ui.dialogs.phaseDisplay.TriggerBPodDialog;
import megamek.client.ui.dialogs.phaseDisplay.VibrabombSettingDialog;
import megamek.client.ui.util.KeyBindReceiver;
import megamek.client.ui.util.KeyCommandBind;
import megamek.client.ui.util.MegaMekController;
import megamek.client.ui.widget.MegaMekButton;
import megamek.client.ui.widget.MekPanelTabStrip;
import megamek.common.CalledShot;
import megamek.common.Hex;
import megamek.common.HexTarget;
import megamek.common.IdealHex;
import megamek.common.LosEffects;
import megamek.common.Player;
import megamek.common.ToHitData;
import megamek.common.actions.*;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.compute.ComputeArc;
import megamek.common.enums.AimingMode;
import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.BombLoadout;
import megamek.common.equipment.INarcPod;
import megamek.common.equipment.MiscMounted;
import megamek.common.equipment.MiscType;
import megamek.common.equipment.Mounted;
import megamek.common.equipment.WeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.equipment.enums.BombType.BombTypeEnum;
import megamek.common.event.GamePhaseChangeEvent;
import megamek.common.event.GameTurnChangeEvent;
import megamek.common.event.entity.GameEntityChangeEvent;
import megamek.common.game.GameTurn;
import megamek.common.options.OptionsConstants;
import megamek.common.rolls.TargetRoll;
import megamek.common.turns.TriggerAPPodTurn;
import megamek.common.turns.TriggerBPodTurn;
import megamek.common.units.*;
import megamek.common.weapons.Weapon;
import megamek.common.weapons.capitalWeapons.CapitalMissileWeapon;
import megamek.common.weapons.mortars.VehicularGrenadeLauncherWeapon;
import megamek.logging.MMLogger;

public class FiringDisplay extends AttackPhaseDisplay implements ListSelectionListener {
    private final static MMLogger logger = MMLogger.create(FiringDisplay.class);

    /**
     * Dedicated diagnostic logger for called shots, silent unless enabled in log4j2.xml. Shared with the pointblank
     * shot display, which inherits the called shot handling.
     */
    protected final static MMLogger CALLED_SHOT_LOGGER = MMLogger.create("megamek.feature.CalledShot");

    @Serial
    private static final long serialVersionUID = -5586388490027013723L;

    /**
     * This enumeration lists all the possible ActionCommands that can be carried out during the firing phase. Each
     * command has a string for the command plus a flag that determines what unit type it is appropriate for.
     *
     * @author arlith
     */
    public enum FiringCommand implements PhaseCommand {
        FIRE_NEXT("fireNext"),
        FIRE_TWIST("fireTwist"),
        FIRE_FIRE("fireFire"),
        FIRE_SKIP("fireSkip"),
        FIRE_NEXT_TARG("fireNextTarg"),
        FIRE_MODE("fireMode"),
        FIRE_SPOT("fireSpot"),
        FIRE_FLIP_ARMS("fireFlipArms"),
        FIRE_FLIP_MOUNT("fireFlipMount"),
        FIRE_ROTATE_TURRET("fireRotateTurret"),
        FIRE_ROTATE_TURRET_2("fireRotateTurret2"),
        FIRE_FIND_CLUB("fireFindClub"),
        FIRE_STRAFE("fireStrafe"),
        FIRE_SEARCHLIGHT("fireSearchlight"),
        FIRE_CLEAR_TURRET("fireClearTurret"),
        FIRE_CLEAR_WEAPON("fireClearWeaponJam"),
        FIRE_EXTINGUISH("fireExtinguish"),
        FIRE_CALLED("fireCalled"),
        FIRE_CANCEL("fireCancel"),
        FIRE_ACTIVATE_SPA("fireActivateSPA"),
        FIRE_RHS("fireRHS"),
        FIRE_SUICIDE_IMPLANTS("fireSuicideImplants"),
        FIRE_MORE("fireMore"),
        FIRE_CHARGE("fireCharge");

        final String cmd;

        /**
         * Priority that determines this buttons order
         */
        public int priority;

        FiringCommand(String c) {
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
            return Messages.getString("FiringDisplay." + getCmd());
        }

        public String getHotKeyDesc() {
            String result = "";

            String msg_left = Messages.getString("Left");
            String msg_right = Messages.getString("Right");
            String msg_next = Messages.getString("Next");
            String msg_previous = Messages.getString("Previous");
            String msg_valid = Messages.getString("FiringDisplay.FireNextTarget.tooltip.Valid");
            String msgNoAllies = Messages.getString("FiringDisplay.FireNextTarget.tooltip.NoAllies");

            switch (this) {
                case FIRE_NEXT:
                    result = "<BR>";
                    result += "&nbsp;&nbsp;" + msg_next + ": " + KeyCommandBind.getDesc(KeyCommandBind.NEXT_UNIT);
                    result += "&nbsp;&nbsp;" + msg_previous + ": " + KeyCommandBind.getDesc(KeyCommandBind.PREV_UNIT);
                    break;
                case FIRE_TWIST:
                    result = "<BR>";
                    result += "&nbsp;&nbsp;" + msg_left + ": " + KeyCommandBind.getDesc(KeyCommandBind.TWIST_LEFT);
                    result += "&nbsp;&nbsp;" + msg_right + ": " + KeyCommandBind.getDesc(KeyCommandBind.TWIST_RIGHT);
                    break;
                case FIRE_FIRE:
                    result = "<BR>";
                    result += "&nbsp;&nbsp;" + KeyCommandBind.getDesc(KeyCommandBind.FIRE);
                    break;
                case FIRE_NEXT_TARG:
                    result = "<BR>";
                    result += "&nbsp;&nbsp;" + msg_next + ": " + KeyCommandBind.getDesc(KeyCommandBind.NEXT_TARGET);
                    result += "&nbsp;&nbsp;" + msg_previous + ": " + KeyCommandBind.getDesc(KeyCommandBind.PREV_TARGET);
                    result += "<BR>";
                    result += "&nbsp;&nbsp;" + msg_valid + " " + msg_next + ": "
                          + KeyCommandBind.getDesc(KeyCommandBind.NEXT_TARGET_VALID);
                    result += "&nbsp;&nbsp;" + msg_previous + ": "
                          + KeyCommandBind.getDesc(KeyCommandBind.PREV_TARGET_VALID);
                    result += "<BR>";
                    result += "&nbsp;&nbsp;" + msgNoAllies + " " + msg_next + ": "
                          + KeyCommandBind.getDesc(KeyCommandBind.NEXT_TARGET_NO_ALLIES);
                    result += "&nbsp;&nbsp;" + msg_previous + ": "
                          + KeyCommandBind.getDesc(KeyCommandBind.PREV_TARGET_NO_ALLIES);
                    result += "<BR>";
                    result += "&nbsp;&nbsp;" + msg_valid + " (" + msgNoAllies + ") " + msg_next + ": "
                          + KeyCommandBind.getDesc(KeyCommandBind.NEXT_TARGET_VALID_NO_ALLIES);
                    result += "&nbsp;&nbsp;" + msg_previous + ": "
                          + KeyCommandBind.getDesc(KeyCommandBind.PREV_TARGET_VALID_NO_ALLIES);
                    break;
                case FIRE_SKIP:
                    result = "<BR>";
                    result += "&nbsp;&nbsp;" + msg_next + ": " + KeyCommandBind.getDesc(KeyCommandBind.NEXT_WEAPON);
                    result += "&nbsp;&nbsp;" + msg_previous + ": " + KeyCommandBind.getDesc(KeyCommandBind.PREV_WEAPON);
                    break;
                case FIRE_MODE:
                    result = "<BR>";
                    result += "&nbsp;&nbsp;" + msg_next + ": " + KeyCommandBind.getDesc(KeyCommandBind.NEXT_MODE);
                    result += "&nbsp;&nbsp;" + msg_previous + ": " + KeyCommandBind.getDesc(KeyCommandBind.PREV_MODE);
                    break;
                case FIRE_CALLED:
                    result = calledShotHotKeyDesc();
                    break;
                case FIRE_CANCEL:
                    result = "<BR>";
                    result += "&nbsp;&nbsp;" + KeyCommandBind.getDesc(KeyCommandBind.CANCEL);
                    break;
                default:
                    break;
            }

            return result;
        }
    }

    /**
     * Returns the tooltip fragment listing the four called shot direction binds. Shared with the pointblank shot
     * display, which has its own copy of the firing commands.
     */
    static String calledShotHotKeyDesc() {
        String result = "<BR>";
        result += "&nbsp;&nbsp;" + Messages.getString("FiringDisplay.calledShotHigh") + ": "
              + KeyCommandBind.getDesc(KeyCommandBind.CALLED_SHOT_HIGH);
        result += "&nbsp;&nbsp;" + Messages.getString("FiringDisplay.calledShotLow") + ": "
              + KeyCommandBind.getDesc(KeyCommandBind.CALLED_SHOT_LOW);
        result += "<BR>";
        result += "&nbsp;&nbsp;" + Messages.getString("FiringDisplay.calledShotLeft") + ": "
              + KeyCommandBind.getDesc(KeyCommandBind.CALLED_SHOT_LEFT);
        result += "&nbsp;&nbsp;" + Messages.getString("FiringDisplay.calledShotRight") + ": "
              + KeyCommandBind.getDesc(KeyCommandBind.CALLED_SHOT_RIGHT);
        return result;
    }

    // buttons
    private Map<FiringCommand, MegaMekButton> buttons;

    Targetable target; // target

    // HACK : track when we want to show the target choice dialog.
    protected boolean showTargetChoice = true;

    protected boolean twisting;

    protected Entity[] visibleTargets = null;

    protected int lastTargetID = -1;

    protected AimedShotHandler ash;

    /**
     * Set while the right-click menu picks the target, so {@link #showAimWindow()} leaves the aim window closed. The
     * window would take focus and close the menu on some window managers (#9472).
     */
    private boolean isAimWindowSuppressed = false;

    protected boolean isStrafing = false;

    protected int phaseInternalBombs = 0;

    /**
     * Targets the player has already agreed to attack despite the honor warning, this turn, for the current unit. The
     * warning is asked at the first shot at a target; later weapons fired at it, and the final check on Done, do not ask
     * again.
     */
    private final Set<Integer> honorAcceptedTargetIds = new HashSet<>();

    /**
     * Keeps track of the Coords that are in a strafing run.
     */
    private final List<Coords> strafingCoords = new ArrayList<>(5);

    /** The last hex the player selected, used by the firing-phase Extinguish button. */
    private Coords selectedCoords = null;
    private int selectedBoardId = 0;

    /**
     * Creates and lays out a new firing phase display for the specified clientGUI.getClient().
     */
    public FiringDisplay(final ClientGUI clientgui) {
        super(clientgui);
        game.addGameListener(this);
        setupStatusBar(Messages.getString("FiringDisplay.waitingForFiringPhase"));
        setButtons();
        setButtonsTooltips();
        setupButtonPanel();
        clientgui.getUnitDisplay().wPan.weaponList.addListSelectionListener(this);
        ash = new AimedShotHandler(this);
        registerKeyCommands();
    }

    @Override
    protected String getDoneButtonLabel() {
        return Messages.getString("FiringDisplay.DoneTurn");
    }

    @Override
    protected String getSkipTurnButtonLabel() {
        return Messages.getString("FiringDisplay.SkipTurn");
    }

    @Override
    protected void setButtons() {
        buttons = new HashMap<>((int) (FiringCommand.values().length * 1.25 + 0.5));
        for (FiringCommand cmd : FiringCommand.values()) {
            buttons.put(cmd, createButton(cmd.getCmd(), "FiringDisplay."));
        }
        numButtonGroups = (int) Math.ceil((buttons.size() + 0.0) / buttonsPerGroup);
    }

    @Override
    protected void setButtonsTooltips() {
        for (FiringCommand cmd : FiringCommand.values()) {
            String tt = createToolTip(cmd.getCmd(), "FiringDisplay.", cmd.getHotKeyDesc());
            buttons.get(cmd).setToolTipText(tt);
        }
    }

    private boolean shouldPerformFireKeyCommand() {
        return shouldReceiveKeyCommands() && isFireAllowed();
    }

    /**
     * The called shot binds must respect the same gate as the Called button, otherwise a keypress would change called
     * shots in games where the TacOps called shots option is switched off.
     */
    protected boolean shouldPerformCalledShotKeyCommand() {
        boolean receiving = shouldReceiveKeyCommands();
        boolean calledEnabled = buttons.get(FiringCommand.FIRE_CALLED).isEnabled();
        CALLED_SHOT_LOGGER.debug("[CalledShot] {} gate: receivingKeyCommands={} calledButtonEnabled={}",
              getClass().getSimpleName(), receiving, calledEnabled);
        return receiving && calledEnabled;
    }

    protected void twistLeft() {
        updateFlipArms(false);
        torsoTwist(0);
    }

    protected void twistRight() {
        updateFlipArms(false);
        torsoTwist(1);
    }

    private void viewActingUnit() {
        if (!Objects.equals(currentEntity(), clientgui.getUnitDisplay().getCurrentEntity())
              && clientgui.getUnitDisplay().isVisible()) {
            Entity en_Target = clientgui.getUnitDisplay().getCurrentEntity();
            // Avoided using selectEntity(), to avoid centering on active unit
            clientgui.getUnitDisplay().displayEntity(currentEntity());
            if (GUIP.getFireDisplayTabDuringFiringPhases()) {
                clientgui.getUnitDisplay().showPanel(MekPanelTabStrip.WEAPONS);
            }
            clientgui.getUnitDisplay().wPan.selectFirstWeapon();
            target(en_Target);
        }
    }

    protected boolean shouldPerformClearKeyCommand() {
        return !clientgui.isChatBoxActive() && !isIgnoringEvents() && isVisible();
    }

    /**
     * Register all of the <code>CommandAction</code>s for this panel display.
     */
    protected void registerKeyCommands() {
        MegaMekController controller = clientgui.controller;
        controller.registerCommandAction(KeyCommandBind.UNDO_LAST_STEP, this, this::removeLastFiring);
        controller.registerCommandAction(KeyCommandBind.TWIST_LEFT, this, this::twistLeft);
        controller.registerCommandAction(KeyCommandBind.TWIST_RIGHT, this, this::twistRight);
        controller.registerCommandAction(KeyCommandBind.FIRE, this::shouldPerformFireKeyCommand, this::fire);
        controller.registerCommandAction(KeyCommandBind.NEXT_WEAPON, this, this::nextWeapon);
        controller.registerCommandAction(KeyCommandBind.PREV_WEAPON, this, this::prevWeapon);

        controller.registerCommandAction(KeyCommandBind.NEXT_UNIT, this,
              () -> selectEntity(clientgui.getClient().getNextEntityNum(currentEntity)));
        controller.registerCommandAction(KeyCommandBind.PREV_UNIT, this,
              () -> selectEntity(clientgui.getClient().getPrevEntityNum(currentEntity)));

        controller.registerCommandAction(KeyCommandBind.NEXT_TARGET, this,
              () -> jumpToTarget(true, false, false));
        controller.registerCommandAction(KeyCommandBind.PREV_TARGET, this,
              () -> jumpToTarget(false, false, false));

        controller.registerCommandAction(KeyCommandBind.NEXT_TARGET_VALID, this,
              () -> jumpToTarget(true, true, false));
        controller.registerCommandAction(KeyCommandBind.PREV_TARGET_VALID, this,
              () -> jumpToTarget(false, true, false));

        controller.registerCommandAction(KeyCommandBind.NEXT_TARGET_NO_ALLIES, this,
              () -> jumpToTarget(true, false, true));
        controller.registerCommandAction(KeyCommandBind.PREV_TARGET_NO_ALLIES, this,
              () -> jumpToTarget(false, false, true));

        controller.registerCommandAction(KeyCommandBind.NEXT_TARGET_VALID_NO_ALLIES, this,
              () -> jumpToTarget(true, true, true));
        controller.registerCommandAction(KeyCommandBind.PREV_TARGET_VALID_NO_ALLIES, this,
              () -> jumpToTarget(false, true, true));

        controller.registerCommandAction(KeyCommandBind.VIEW_ACTING_UNIT, this, this::viewActingUnit);
        controller.registerCommandAction(KeyCommandBind.NEXT_MODE, this, () -> changeMode(true));
        controller.registerCommandAction(KeyCommandBind.PREV_MODE, this, () -> changeMode(false));

        registerCalledShotKeyCommands(controller, this::shouldPerformCalledShotKeyCommand);

        controller.registerCommandAction(KeyCommandBind.CANCEL, this::shouldPerformClearKeyCommand, this::clear);
    }

    /**
     * Registers the four called shot direction binds. Shared with the pointblank shot display, which gates them on its
     * own turn check.
     */
    protected void registerCalledShotKeyCommands(MegaMekController controller, KeyBindReceiver shouldPerform) {
        controller.registerCommandAction(KeyCommandBind.CALLED_SHOT_HIGH, shouldPerform,
              () -> setCalledShot(CalledShot.CALLED_HIGH));
        controller.registerCommandAction(KeyCommandBind.CALLED_SHOT_LOW, shouldPerform,
              () -> setCalledShot(CalledShot.CALLED_LOW));
        controller.registerCommandAction(KeyCommandBind.CALLED_SHOT_LEFT, shouldPerform,
              () -> setCalledShot(CalledShot.CALLED_LEFT));
        controller.registerCommandAction(KeyCommandBind.CALLED_SHOT_RIGHT, shouldPerform,
              () -> setCalledShot(CalledShot.CALLED_RIGHT));
    }

    @Override
    protected ArrayList<MegaMekButton> getButtonList() {
        ArrayList<MegaMekButton> buttonList = new ArrayList<>();
        int i = 0;
        FiringCommand[] commands = FiringCommand.values();
        CommandComparator comparator = new CommandComparator();
        // The two turret-rotate buttons belong side by side: pin the rear button's priority to the front one's, so
        // the stable sort keeps them adjacent regardless of any saved button-order preferences.
        FiringCommand.FIRE_ROTATE_TURRET_2.setPriority(FiringCommand.FIRE_ROTATE_TURRET.getPriority());
        Arrays.sort(commands, comparator);
        for (FiringCommand cmd : commands) {
            if (cmd == FiringCommand.FIRE_NEXT
                  || cmd == FiringCommand.FIRE_MORE
                  || cmd == FiringCommand.FIRE_CANCEL) {
                continue;
            }
            // The Directional Torso Mount (BMM p.83) is a Mek-only quirk, so other unit types never show its button.
            if ((cmd == FiringCommand.FIRE_FLIP_MOUNT) && (currentEntity() != null)
                  && !(currentEntity() instanceof Mek)) {
                continue;
            }
            // The rear-turret rotate button exists only for dual-turret vehicles (the first rotate button then
            // covers the front turret).
            if ((cmd == FiringCommand.FIRE_ROTATE_TURRET_2)
                  && !((currentEntity() instanceof Tank tank) && !tank.hasNoDualTurret())) {
                continue;
            }
            if (i % buttonsPerGroup == 0) {
                buttonList.add(buttons.get(FiringCommand.FIRE_NEXT));
                i++;
            }

            buttonList.add(buttons.get(cmd));
            i++;

            if ((i + 1) % buttonsPerGroup == 0) {
                buttonList.add(buttons.get(FiringCommand.FIRE_MORE));
                i++;
            }
        }
        if (!buttonList.get(i - 1).getActionCommand()
              .equals(FiringCommand.FIRE_MORE.getCmd())) {
            while ((i + 1) % buttonsPerGroup != 0) {
                buttonList.add(null);
                i++;
            }
            buttonList.add(buttons.get(FiringCommand.FIRE_MORE));
        }
        return buttonList;
    }

    /**
     * Selects an entity, by number, for firing.
     */
    public void selectEntity(int en) {
        // clear any previously considered attacks
        if (en != currentEntity) {
            target(null);
            clearAttacks();
            refreshAll();
        }

        if ((currentEntity() != null) && currentEntity().isWeaponOrderChanged()) {
            clientgui.getClient().sendEntityWeaponOrderUpdate(currentEntity());
        }

        if (game.getEntity(en) != null) {
            currentEntity = en;
            clientgui.setSelectedEntityNum(en);
            clientgui.getUnitDisplay().displayEntity(currentEntity());

            // If the selected entity is not on the board, use the next one.
            // ASSUMPTION: there will always be *at least one* entity on map.
            if (currentEntity().getPosition() == null) {

                // Walk through the list of entities for this player.
                for (int nextId = clientgui.getClient().getNextEntityNum(en); nextId != en; nextId = clientgui
                      .getClient().getNextEntityNum(nextId)) {
                    Entity nextEntity = game.getEntity(nextId);

                    if (nextEntity != null && nextEntity.getPosition() != null) {
                        currentEntity = nextId;
                        break;
                    }
                } // Check the player's next entity.

                // We were *supposed* to have found an on-board entity.
                if (currentEntity().getPosition() == null) {
                    logger.error("Could not find an on-board entity {}", en);
                    return;
                }
            }

            if (currentEntity().isMakingVTOLGroundAttack()) {
                updateVTOLGroundTarget();
            } else {
                // Need to clear attacks again in case previous en was making VTOL ground attack
                clearAttacks();
                int lastTarget = currentEntity().getLastTarget();
                if (currentEntity() instanceof Mek) {
                    int grapple = currentEntity().getGrappled();
                    if (grapple != Entity.NONE) {
                        lastTarget = grapple;
                    }
                }
                Entity t = game.getEntity(lastTarget);
                target(t);
            }

            clientgui.boardViews().forEach(IBoardView::clearMarkedHexes);
            if (clientgui.getBoardView(currentEntity()) != null) {
                clientgui.getBoardView(currentEntity()).highlight(currentEntity().getPosition());
            }

            refreshAll();
            cacheVisibleTargets();

            if (!currentEntity().isOffBoard()) {
                clientgui.centerOnUnit(currentEntity());
            }

            // only twist if crew conscious
            setTwistEnabled(!currentEntity().getAlreadyTwisted()
                  && currentEntity().canChangeSecondaryFacing()
                  && currentEntity().getCrew().isActive());

            setFindClubEnabled(FindClubAction.canMekFindClub(game, en));
            setFlipArmsEnabled(!currentEntity().getAlreadyTwisted() && currentEntity().canFlipArms());
            // Rebuild the button ribbon for the newly selected unit: the Flip Mount button is Mek-only, so the
            // ribbon differs by unit type (see getButtonList()).
            setupButtonPanel();
            updateFlipMount();
            updateRotateTurret();
            updateSearchlight();
            updateRHS();
            updateClearTurret();
            updateClearWeaponJam();
            updateStrafe();
            selectedCoords = null;
            updateExtinguish();

            // Hidden units can only spot
            if ((currentEntity() != null) && currentEntity().isHidden()) {
                setFireEnabled(false);
                setTwistEnabled(false);
                setFindClubEnabled(false);
                setFlipArmsEnabled(false);
                setFlipMountEnabled(false);
                setRotateTurretEnabled(false);
                setRotateRearTurretEnabled(false);
                setStrafeEnabled(false);
                clientgui.getUnitDisplay().wPan.setToHit(Messages.getString("FiringDisplay.HiddenUnitMaySpot"));
            }
        } else {
            logger.error("Tried to select non-existent entity {}", en);
        }

        clientgui.showFiringSolutions(currentEntity());
    }

    /**
     * Does turn start stuff
     */
    protected void beginMyTurn() {
        target = null;

        if (!clientgui.isCurrentBoardViewShowingAnimation()) {
            clientgui.maybeShowUnitDisplay();
        }
        clientgui.clearFieldOfFire();
        clientgui.clearTemporarySprites();

        if (GUIP.getAutoSelectNextUnit()) {
            selectEntity(clientgui.getClient().getFirstEntityNum());
        }
        logger.info("[FiringTurn] Turn begun; {}", describeTurnState());

        GameTurn turn = clientgui.getClient().getMyTurn();
        // There's special processing for triggering AP Pods.
        if ((turn instanceof TriggerAPPodTurn) && (currentEntity() != null)) {
            disableButtons();
            TriggerAPPodDialog dialog = new TriggerAPPodDialog(clientgui.getFrame(), currentEntity());
            dialog.setVisible(true);
            removeAllAttacks();
            Enumeration<TriggerAPPodAction> actions = dialog.getActions();
            while (actions.hasMoreElements()) {
                addAttack(actions.nextElement());
            }
            ready();
        } else if ((turn instanceof TriggerBPodTurn) && (currentEntity() != null)) {
            disableButtons();
            TriggerBPodDialog dialog = new TriggerBPodDialog(clientgui, currentEntity(),
                  ((TriggerBPodTurn) turn).getAttackType());
            dialog.setVisible(true);
            removeAllAttacks();
            Enumeration<TriggerBPodAction> actions = dialog.getActions();
            while (actions.hasMoreElements()) {
                addAttack(actions.nextElement());
            }
            ready();
        } else {
            setNextEnabled(true);
            if (numButtonGroups > 1) {
                buttons.get(FiringCommand.FIRE_MORE).setEnabled(true);
            }
            setFireCalledEnabled(game.getOptions()
                  .booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_CALLED_SHOTS));
            clientgui.boardViews().forEach(bv -> bv.select(null));
            initDonePanelForNewTurn();
        }

        startTimer();
    }

    /**
     * Does end turn stuff.
     */
    protected void endMyTurn() {
        stopTimer();

        // end my turn, then.
        Entity next = game.getNextEntity(game.getTurnIndex());
        if (game.getPhase().isFiring() && (next != null) && (currentEntity() != null)
              && (next.getOwnerId() != currentEntity().getOwnerId())) {
            clientgui.maybeShowUnitDisplay();

        }
        currentEntity = Entity.NONE;
        target(null);
        clearMarkedHexes();
        clearMovementSprites();
        clientgui.onAllBoardViews(BoardView::clearStrafingCoords);
        clientgui.clearFieldOfFire();
        clientgui.clearTemporarySprites();
        clientgui.setSelectedEntityNum(Entity.NONE);
        disableButtons();

        clearVisibleTargets();
    }

    /**
     * Disables all buttons in the interface
     */
    protected void disableButtons() {
        setFireEnabled(false);
        setSkipEnabled(false);
        setTwistEnabled(false);
        setSpotEnabled(false);
        setFindClubEnabled(false);
        buttons.get(FiringCommand.FIRE_MORE).setEnabled(false);
        setNextEnabled(false);
        butDone.setEnabled(false);
        butSkipTurn.setEnabled(false);
        setNextTargetEnabled(false);
        setFlipArmsEnabled(false);
        setFlipMountEnabled(false);
        setRotateTurretEnabled(false);
        setRotateRearTurretEnabled(false);
        setFireModeEnabled(false);
        setFireCalledEnabled(false);
        setFireClearTurretEnabled(false);
        setFireClearWeaponJamEnabled(false);
        setFireExtinguishEnabled(false);
        setStrafeEnabled(false);
        setFireChargeLevelEnabled(false);
    }

    /**
     * Fire Mode - Adds a Fire Mode Change to the current Attack Action
     */
    protected void changeMode(boolean forward) {
        WeaponMounted weaponMounted = clientgui.getUnitDisplay().wPan.getSelectedWeapon();

        // Do nothing we have no unit selected or no weapon selected or if the weapon doesn't have modes
        if (currentEntity() == null || weaponMounted == null || !weaponMounted.hasModes()) {
            return;
        }

        // Aeros cannot switch modes under standard rules
        /*
         * if (currentEntity() instanceof Aero) { return; }
         */

        // send change to the server
        int nMode = weaponMounted.switchMode(forward);
        // BattleArmor can fire popup-mine launchers individually. The mode determines
        // how many will be fired, but we don't want to set the mode higher than the
        // number of troopers in the squad.
        if ((currentEntity() instanceof BattleArmor)
              && (weaponMounted.getType() instanceof WeaponType)
              && weaponMounted.getType().hasFlag(WeaponType.F_BA_INDIVIDUAL)
              && (weaponMounted.curMode().getName().contains("-shot"))
              && (Integer.parseInt(weaponMounted.curMode().getName().replace("-shot", ""))
              > currentEntity().getTotalInternal())) {
            weaponMounted.setMode(0);
        }
        clientgui.getClient().sendModeChange(weaponMounted.getEntity().getId(), weaponMounted.getEquipmentNum(), nMode);

        // notify the player
        if (weaponMounted.canInstantSwitch(nMode)) {
            clientgui.systemMessage(Messages.getString("FiringDisplay.switched", weaponMounted.getName(),
                  weaponMounted.curMode().getDisplayableName(true)));
        } else {
            clientgui.systemMessage(Messages.getString("FiringDisplay.willSwitch", weaponMounted.getName(),
                  weaponMounted.pendingMode().getDisplayableName(true)));
        }

        updateTarget();
        clientgui.getUnitDisplay().wPan.displayMek(currentEntity());
        clientgui.getUnitDisplay().wPan.selectWeapon(weaponMounted);
    }

    /**
     * Charge Mode - Adds a Charge Mode Change to the current Attack Action
     */
    protected void changeChargeLevel() {
        WeaponMounted weaponMounted = clientgui.getUnitDisplay().wPan.getSelectedWeapon();

        // Do nothing we have no unit selected or no weapon selected or if the weapon is not a bombast laser
        if (currentEntity() == null || weaponMounted == null || !weaponMounted.getType().hasFlag(WeaponType.F_BOMBAST_LASER)) {
            return;
        }

        // send change to the server
        int nChargeLevel = weaponMounted.switchChargeLevel();

        clientgui.getClient().sendChargeLevelChange(weaponMounted.getEntity().getId(), weaponMounted.getEquipmentNum(),
              nChargeLevel);

        // notify the player
        clientgui.systemMessage(Messages.getString("FiringDisplay.switched", weaponMounted.getName(),
                  weaponMounted.getChargeState().getDescription()));

        updateTarget();
        clientgui.getUnitDisplay().wPan.displayMek(currentEntity());
        clientgui.getUnitDisplay().wPan.selectWeapon(weaponMounted);
    }

    /**
     * Called Shots - changes the current called shots selection
     */
    protected void changeCalled() {
        int weaponNum = clientgui.getUnitDisplay().wPan.getSelectedWeaponNum();
        Mounted<?> mounted = selectedEquipment(weaponNum);
        if (mounted == null) {
            return;
        }

        applyCalledShot(weaponNum, mounted.getCalledShot().switchCalledShot());
    }

    /**
     * Called Shots - sets the called shot of the selected weapon to the given location instead of cycling to it.
     * Pressing the keybind for the location that is already selected clears the called shot, so all five states are
     * reachable from the four direction binds.
     *
     * @param calledShot one of the {@link CalledShot} CALLED_ constants, e.g. {@link CalledShot#CALLED_HIGH}
     */
    protected void setCalledShot(int calledShot) {
        int weaponNum = clientgui.getUnitDisplay().wPan.getSelectedWeaponNum();
        Mounted<?> mounted = selectedEquipment(weaponNum);
        if (mounted == null) {
            CALLED_SHOT_LOGGER.debug("[CalledShot] no weapon to change: currentEntity={} selectedWeaponNum={}",
                  (currentEntity() == null) ? "none" : currentEntity().getShortName(), weaponNum);
            return;
        }

        CalledShot currentCall = mounted.getCalledShot();
        int previousCall = currentCall.getCall();
        int newCall = (previousCall == calledShot) ? CalledShot.CALLED_NONE : calledShot;
        currentCall.setCall(newCall);
        CALLED_SHOT_LOGGER.debug("[CalledShot] {} weapon {} ({}): requested={} previous={} new={}",
              currentEntity().getShortName(), weaponNum, mounted.getName(), calledShot,
              previousCall, newCall);

        applyCalledShot(weaponNum, newCall);
    }

    /**
     * Returns the equipment with the given number on the current unit.
     *
     * @param weaponNum the equipment number selected in the unit display weapon list
     *
     * @return the equipment, or {@code null} when there is no current unit or it has no such equipment
     */
    private @Nullable Mounted<?> selectedEquipment(int weaponNum) {
        return (currentEntity() == null) ? null : currentEntity().getEquipment(weaponNum);
    }

    /**
     * Sends the already-applied called shot to the server and refreshes the weapon display so the new call and its
     * to-hit are shown.
     */
    private void applyCalledShot(int weaponNum, int newCall) {
        clientgui.getClient().sendCalledShotChange(currentEntity, weaponNum, newCall);

        updateTarget();
        clientgui.getUnitDisplay().wPan.displayMek(currentEntity());
        clientgui.getUnitDisplay().wPan.selectWeapon(weaponNum);
    }

    /**
     * Cache the list of visible targets. This is used for the 'next target' button.
     * <p>
     * We'll sort it by range to us.
     */
    private void cacheVisibleTargets() {
        clearVisibleTargets();

        List<Entity> vec = game.getValidTargets(currentEntity());
        TreeSet<Entity> tree = getEntityTreeSet();
        visibleTargets = new Entity[vec.size()];

        tree.addAll(vec);

        // not go through the sorted Set to cache the targets.
        Iterator<Entity> it = tree.iterator();
        int count = 0;
        while (it.hasNext()) {
            visibleTargets[count++] = it.next();
        }

        setNextTargetEnabled(visibleTargets.length > 0);
    }

    private TreeSet<Entity> getEntityTreeSet() {
        Comparator<Entity> sortComp = (entX, entY) -> {
            if (entX.getId() == entY.getId()) {
                return 0;
            }

            int rangeToX = currentEntity().getPosition().distance(entX.getPosition());
            int rangeToY = currentEntity().getPosition().distance(entY.getPosition());

            if (rangeToX == rangeToY) {
                return ((entX.getId() < entY.getId()) ? -1 : 1);
            }

            return ((rangeToX < rangeToY) ? -1 : 1);
        };

        // put the vector in the TreeSet first to sort it.
        return new TreeSet<>(sortComp);
    }

    private void clearVisibleTargets() {
        visibleTargets = null;
        lastTargetID = -1;
        setNextTargetEnabled(false);
    }

    /**
     * Get the next target. Return null if we don't have any targets.
     */
    private Entity getNextTarget(boolean nextOrPrev, boolean onlyValid, boolean ignoreAllies) {
        if ((visibleTargets == null) || (visibleTargets.length == 0)) {
            return null;
        }
        Entity attacker = currentEntity();
        if (attacker == null) {
            return null;
        }

        Entity result = null;
        boolean done = false;
        int count = 0;
        // Loop until we hit an exit criteria
        // Default is one iteration, but may need to skip invalid or allies
        while (!done) {
            // Increment or decrement target index
            lastTargetID += nextOrPrev ? 1 : -1;
            // Check bounds
            if (lastTargetID < 0) {
                lastTargetID = visibleTargets.length - 1;
            } else if (lastTargetID >= visibleTargets.length) {
                lastTargetID = 0;
            }
            // If we've cycled through all visible targets without finding a valid one, stop looping
            count++;
            if (count > visibleTargets.length) {
                return null;
            }
            // Store target
            result = visibleTargets[lastTargetID];
            done = true;
            int weaponId = clientgui.getUnitDisplay().wPan.getSelectedWeaponNum();
            if (onlyValid && (weaponId != -1)) {
                ToHitData toHit = WeaponAttackAction.toHit(game, attacker.getId(), result, weaponId, isStrafing);
                done = (toHit.getValue() != TargetRoll.AUTOMATIC_FAIL)
                      && (toHit.getValue() != TargetRoll.IMPOSSIBLE)
                      && (toHit.getValue() <= 12);
            }
            if (ignoreAllies) {
                done &= result.isEnemyOf(attacker);
            }
        }
        return result;
    }

    /**
     * Jump to our next target. If there isn't one, well, don't do anything.
     */
    private void jumpToTarget(boolean nextTarg, boolean onlyValid, boolean ignoreAllies) {
        Entity targ = getNextTarget(nextTarg, onlyValid, ignoreAllies);
        if (targ == null) {
            return;
        }

        // HACK : don't show the choice dialog.
        showTargetChoice = false;

        clientgui.centerOnUnit(targ);
        if (clientgui.getBoardView(targ) != null) {
            clientgui.getBoardView(targ).select(targ.getPosition());
        }
        // HACK : show the choice dialog again.
        showTargetChoice = true;
        target(targ);
    }

    private boolean checkNags() {
        if (needNagForNoAction()) {
            if (attacks.isEmpty()) {
                // confirm this action
                String title = Messages.getString("FiringDisplay.DontFireDialog.title");
                String body = Messages.getString("FiringDisplay.DontFireDialog.message");
                if (checkNagForNoAction(title, body)) {
                    return true;
                }
            }
        }

        if (needNagForOverheat()) {
            // We need to nag for overheat on capital fighters
            if ((currentEntity() != null)
                  && currentEntity().isCapitalFighter()) {
                int totalheat = 0;
                for (EntityAction action : attacks) {
                    if (action instanceof WeaponAttackAction) {
                        Mounted<?> weapon = currentEntity().getEquipment(((WeaponAttackAction) action).getWeaponId());
                        totalheat += weapon.getCurrentHeat();
                    }
                }

                if (totalheat > currentEntity().getHeatCapacity()) {
                    // confirm this action
                    String title = Messages.getString("FiringDisplay.OverheatNag.title");
                    String body = Messages.getString("FiringDisplay.OverheatNag.message");
                    if (checkNagForOverheat(title, body)) {
                        return true;
                    }
                }
            }
        }

        if (needNagForDishonor()) {
            // Targets already accepted at the first shot are not asked about again.
            String dishonorWarning = HonorNagHelper.warningFor(game, attacksAgainstUnacceptedTargets());
            if ((dishonorWarning != null) && checkNagForDishonor(Messages.getString("HonorNag.title"), dishonorWarning)) {
                // No means these attacks are not made, so take them all back instead of leaving them queued.
                logger.debug("[HonorNag] Player declined the honor warning on Done; clearing the declared attacks");
                clear();
                return true;
            }
            // Remember it so the rest of this turn isn't re-warned before the bot's report arrives.
            HonorNagHelper.recordDishonor(game, attacks);
        }

        return currentEntity() == null;
    }

    /**
     * @return the declared attacks, leaving out those at targets the player already accepted at the first shot
     */
    private List<EntityAction> attacksAgainstUnacceptedTargets() {
        List<EntityAction> unacceptedAttacks = new ArrayList<>();
        for (EntityAction action : attacks) {
            if ((action instanceof AbstractAttackAction attackAction) && isAtAcceptedTarget(attackAction)) {
                continue;
            }
            unacceptedAttacks.add(action);
        }
        return unacceptedAttacks;
    }

    /**
     * @return {@code true} if the attack is aimed at a unit the player already accepted at the first shot
     */
    private boolean isAtAcceptedTarget(AbstractAttackAction attackAction) {
        boolean isAtUnit = attackAction.getTargetType() == Targetable.TYPE_ENTITY;
        return isAtUnit && honorAcceptedTargetIds.contains(attackAction.getTargetId());
    }

    /**
     * Shows the honor warning at the first shot at a target, when that shot would make a bot following Forced
     * Withdrawal consider the player dishonored. Asking here, rather than only on Done, means a No leaves nothing
     * queued, and the player learns about a withdrawing target before committing a whole volley to it.
     *
     * <p>Strafing is left to the check on Done, since a strafing run picks up every unit in its hexes.</p>
     *
     * @param attacker the unit carrying the weapon being fired
     *
     * @return {@code true} to go ahead with the shot, {@code false} if the player declined
     */
    private boolean confirmHonorBeforeFiring(Entity attacker) {
        if (isStrafing || !needNagForDishonor()) {
            return true;
        }
        if (!(target instanceof Entity targetEntity)) {
            return true;
        }
        if (honorAcceptedTargetIds.contains(targetEntity.getId())) {
            return true;
        }
        String dishonorWarning = HonorNagHelper.warningFor(game, attacker, targetEntity);
        if (dishonorWarning == null) {
            return true;
        }
        if (checkNagForDishonor(Messages.getString("HonorNag.title"), dishonorWarning)) {
            logger.debug("[HonorNag] Player declined to fire {} at {}", attacker.getShortName(),
                  targetEntity.getShortName());
            return false;
        }
        logger.debug("[HonorNag] Player accepted firing {} at {}", attacker.getShortName(),
              targetEntity.getShortName());
        honorAcceptedTargetIds.add(targetEntity.getId());
        return true;
    }

    @Override
    public void ready() {
        if (checkNags()) {
            return;
        }
        logger.info("[FiringTurn] Sending {} declared action(s) and ending the turn; {}",
              attacks.size(), describeTurnState());

        // stop further input (hopefully)
        disableButtons();

        // Handle some entity bookkeeping
        if (currentEntity() != null) {
            // Add internal bombs used this phase to all internal bombs used this round
            if (currentEntity().isBomber()) {
                if (phaseInternalBombs > 0) {
                    ((IBomber) currentEntity()).increaseUsedInternalBombs(phaseInternalBombs);
                }

            }
        }

        // remove temporary attacks from game & board
        removeTempAttacks();

        // For bug 1002223
        // Re-compute the to-hit numbers by adding in correct order.
        Vector<EntityAction> newAttacks = new Vector<>();
        for (EntityAction o : attacks) {
            if (o instanceof ArtilleryAttackAction) {
                newAttacks.addElement(o);
            } else if (o instanceof WeaponAttackAction weaponAttackAction) {
                Entity weaponEntity = weaponAttackAction.getEntity(game);
                Entity attacker = weaponEntity.getAttackingEntity();
                Targetable target1 = weaponAttackAction.getTarget(game);
                boolean curInFrontArc = ComputeArc.isInArc(attacker.getPosition(),
                      attacker.getSecondaryFacing(), target1,
                      attacker.getForwardArc());
                if (curInFrontArc) {
                    WeaponAttackAction waa2 = new WeaponAttackAction(
                          weaponAttackAction.getEntityId(), weaponAttackAction.getTargetType(),
                          weaponAttackAction.getTargetId(), weaponAttackAction.getWeaponId());
                    waa2.setAimedLocation(weaponAttackAction.getAimedLocation());
                    waa2.setAimingMode(weaponAttackAction.getAimingMode());
                    waa2.setOtherAttackInfo(weaponAttackAction.getOtherAttackInfo());
                    waa2.setAmmoId(weaponAttackAction.getAmmoId());
                    waa2.setAmmoMunitionType(weaponAttackAction.getAmmoMunitionType());
                    waa2.setAmmoCarrier(weaponAttackAction.getAmmoCarrier());
                    waa2.setBombPayloads(weaponAttackAction.getBombPayloads());
                    waa2.setStrafing(weaponAttackAction.isStrafing());
                    waa2.setStrafingFirstShot(weaponAttackAction.isStrafingFirstShot());
                    newAttacks.addElement(waa2);
                }
            } else {
                newAttacks.addElement(o);
            }
        }
        // now add the attacks in rear/arm arcs
        for (EntityAction o : attacks) {
            if (!(o instanceof ArtilleryAttackAction) && (o instanceof WeaponAttackAction weaponAttackAction)) {
                Entity weaponEntity = weaponAttackAction.getEntity(game);
                Entity attacker = weaponEntity.getAttackingEntity();
                Targetable target1 = weaponAttackAction.getTarget(game);
                boolean curInFrontArc = ComputeArc.isInArc(attacker.getPosition(),
                      attacker.getSecondaryFacing(), target1,
                      attacker.getForwardArc());

                if (!curInFrontArc) {
                    WeaponAttackAction waa2 = new WeaponAttackAction(
                          weaponAttackAction.getEntityId(), weaponAttackAction.getTargetType(),
                          weaponAttackAction.getTargetId(), weaponAttackAction.getWeaponId());
                    waa2.setAimedLocation(weaponAttackAction.getAimedLocation());
                    waa2.setAimingMode(weaponAttackAction.getAimingMode());
                    waa2.setOtherAttackInfo(weaponAttackAction.getOtherAttackInfo());
                    waa2.setAmmoId(weaponAttackAction.getAmmoId());
                    waa2.setAmmoMunitionType(weaponAttackAction.getAmmoMunitionType());
                    waa2.setAmmoCarrier(weaponAttackAction.getAmmoCarrier());
                    waa2.setBombPayloads(weaponAttackAction.getBombPayloads());
                    waa2.setStrafing(weaponAttackAction.isStrafing());
                    waa2.setStrafingFirstShot(weaponAttackAction.isStrafingFirstShot());
                    newAttacks.addElement(waa2);
                }
            }
        }

        // If the user picked a hex along the flight path, server needs to know
        if ((target instanceof Entity) && Compute.isGroundToAir(currentEntity(), target)) {
            Coords targetPos = ((Entity) target).getPlayerPickedPassThrough(currentEntity);
            if (targetPos != null) {
                clientgui.getClient().sendPlayerPickedPassThrough(
                      target.getId(), currentEntity, targetPos);
            }
        }

        // send out attacks
        clientgui.getClient().sendAttackData(currentEntity, newAttacks);

        // clear queue
        removeAllAttacks();
        honorAcceptedTargetIds.clear();

        // close aimed shot display, if any
        ash.closeDialog();

        if ((currentEntity() != null) && currentEntity().isWeaponOrderChanged()) {
            clientgui.getClient().sendEntityWeaponOrderUpdate(currentEntity());
        }
        endMyTurn();
    }

    /**
     * clear turret
     */
    private void doClearTurret() {
        String title = Messages.getString("FiringDisplay.ClearTurret.title");
        String body = Messages.getString("FiringDisplay.ClearTurret.message");
        if (!clientgui.doYesNoDialog(title, body)) {
            return;
        }

        if ((attacks.isEmpty() && (currentEntity() instanceof Tank)
              && (((Tank) currentEntity()).isTurretJammed(((Tank) currentEntity()).getLocTurret())))
              || ((Tank) currentEntity()).isTurretJammed(((Tank) currentEntity()).getLocTurret2())) {
            UnjamTurretAction uta = new UnjamTurretAction(currentEntity().getId());
            addAttack(uta);
            ready();
        }
    }

    /**
     * clear weapon jam
     */
    private void doClearWeaponJam() {
        Entity currentEntity = currentEntity();

        if (currentEntity == null) {
            return;
        }

        List<Mounted<?>> weapons = jammedWeaponsOf(currentEntity);
        String[] names = new String[weapons.size()];
        for (int loop = 0; loop < names.length; loop++) {
            names[loop] = weapons.get(loop).getDesc();
        }
        String input = (String) JOptionPane.showInputDialog(clientgui.getFrame(),
              Messages.getString("FiringDisplay.ClearWeaponJam.question"),
              Messages.getString("FiringDisplay.ClearWeaponJam.title"),
              JOptionPane.QUESTION_MESSAGE, null, names, null);

        if (input != null) {
            for (int loop = 0; loop < names.length; loop++) {
                if (input.equals(names[loop])) {
                    RepairWeaponMalfunctionAction rwma = new RepairWeaponMalfunctionAction(
                          currentEntity.getId(), currentEntity.getEquipmentNum(weapons.get(loop)));
                    addAttack(rwma);
                    ready();
                }
            }
        }
    }

    /**
     * This pops up a menu allowing the user to choose one of several SPAs, and then performs the appropriate steps.
     */
    private void doActivateSpecialAbility() {
        Map<String, String> skillNames = new HashMap<>();

        if (canActivateBloodStalker() && (target != null)) {
            skillNames.put("Blood Stalker", OptionsConstants.GUNNERY_BLOOD_STALKER);
        }

        String targetString = (target != null) ? String.format("\nTarget: %s", target.getDisplayName()) : "";

        String input = (String) JOptionPane.showInputDialog(clientgui.getFrame(),
              String.format("Pick a Special Pilot Ability to activate.%s", targetString),
              "Activate Special Pilot Ability",
              JOptionPane.QUESTION_MESSAGE, null, skillNames.keySet().toArray(), null);

        // unsafe, but since we're generating it right here, it should be fine.
        if (skillNames.get(input)
              .equals(OptionsConstants.GUNNERY_BLOOD_STALKER)) {// figure out when to clear Blood Stalker (when unit destroyed or flees or fly
            // off no return)
            ActivateBloodStalkerAction bloodStalkerAction = new ActivateBloodStalkerAction(currentEntity().getId(),
                  target.getId());
            addAttack(0, bloodStalkerAction);
            currentEntity().setBloodStalkerTarget(target.getId());
        }

        updateActivateSPA();
    }

    /**
     * Worker function that determines if we can activate the "blood stalker" ability
     */
    private boolean canActivateBloodStalker() {
        // can be activated if the entity can do it and haven't done it already
        // and the target is something that can be blood-stalked
        return (currentEntity() != null) && currentEntity().canActivateBloodStalker() &&
              (target != null) && (target.getTargetType() == Targetable.TYPE_ENTITY) &&
              attacks.stream().noneMatch(item -> item instanceof ActivateBloodStalkerAction);
    }

    /**
     * fire searchlight
     */
    protected void doSearchlight() {
        // validate
        if ((currentEntity() == null) || (target == null)) {
            throw new IllegalArgumentException("current searchlight parameters are invalid");
        }

        if (!SearchlightAttackAction.isPossible(game, currentEntity, target, null)) {
            return;
        }

        // create and queue a searchlight action
        SearchlightAttackAction saa = new SearchlightAttackAction(currentEntity,
              target.getTargetType(), target.getId());
        addAttack(saa);

        // and add it into the game, temporarily
        game.addAction(saa);
        clientgui.getBoardView(target).addAttack(saa);

        // refresh weapon panel, as bth will have changed
        updateTarget();
    }

    private void startStrafe() {
        target(null);
        clearAttacks();
        isStrafing = true;
        setStatusBarText(Messages.getString("FiringDisplay.Strafing.StatusLabel"));
        Entity strafingUnit = currentEntity();
        if (strafingUnit != null) {
            clientgui.showBoardView(strafingUnit.getPassedThroughBoardId());
        }
        refreshAll();
    }

    private void updateStrafingTargets() {
        Entity strafingUnit = currentEntity();
        if (strafingUnit == null) {
            return;
        }
        final int weaponId = clientgui.getUnitDisplay().wPan.getSelectedWeaponNum();
        final Mounted<?> m = strafingUnit.getEquipment(weaponId);
        StringBuilder toHitSummary = new StringBuilder();
        setFireEnabled(true);
        int strafedBoardId = strafingUnit.getPassedThroughBoardId();
        Board strafedBoard = game.getBoard(strafedBoardId);
        for (Coords c : strafingCoords) {
            for (Entity t : game.getEntitiesVector(c, strafedBoardId)) {
                if (t.isAirborne() || ((t instanceof Infantry) && t.isInBuilding())) {
                    // Airborne units cannot be strafed, neither infantry in a building
                    continue;
                }
                ToHitData toHit = WeaponAttackAction.toHit(game, currentEntity, t, weaponId,
                      Entity.LOC_NONE, AimingMode.NONE, true);
                toHitSummary.append("%s: %s<BR>".formatted(t.getShortName(), toHit.getDesc()));
                if (m.getType().hasFlag(WeaponType.F_AUTO_TARGET) || (toHit.getValue() == TargetRoll.IMPOSSIBLE)) {
                    setFireEnabled(false);
                }
            }

            IBuilding bldg = strafedBoard.getBuildingAt(c);
            if (bldg != null) {
                Targetable t = new BuildingTarget(c, strafedBoard, false);
                ToHitData toHit = WeaponAttackAction.toHit(game, currentEntity, t, weaponId,
                      Entity.LOC_NONE, AimingMode.NONE, true);
                toHitSummary.append("%s: %s<BR>".formatted(t.getDisplayName(), toHit.getDesc()));
            }

            Targetable hexTarget = new HexTarget(c, strafedBoardId, HexTarget.TYPE_HEX_CLEAR);
            ToHitData toHit = WeaponAttackAction.toHit(game, currentEntity, hexTarget, weaponId,
                  Entity.LOC_NONE, AimingMode.NONE, true);
            if (m.getType().hasFlag(WeaponType.F_AUTO_TARGET) || (toHit.getValue() == TargetRoll.IMPOSSIBLE)) {
                setFireEnabled(false);
                if (toHitSummary.isEmpty()) {
                    toHitSummary.append(toHit.getDesc());
                }
            }
        }
        clientgui.getUnitDisplay().wPan.setToHit(toHitSummary.toString());
    }

    private HashMap<String, BombLoadout> getBombPayloads(boolean isSpace, int limit) {
        HashMap<String, BombLoadout> payloads = new HashMap<>();
        HashMap<String, BombLoadout> loadouts = new HashMap<>();
        String[] titles = new String[] { "internal", "external" };

        // Initialize empty payloads
        for (String title : titles) {
            payloads.put(title, new BombLoadout());
        }

        // Have to return after map is filled in, not before
        if (!currentEntity().isBomber()) {
            return payloads;
        }

        loadouts.put("internal", currentEntity().getInternalBombLoadout());
        loadouts.put("external", currentEntity().getExternalBombLoadout());

        for (String title : titles) {
            BombLoadout loadout = new BombLoadout(loadouts.get(title));

            // this part is ugly, but we need to find any other bombing attacks by this
            // entity in the attack list and subtract those payloads from the relevant
            // loadout
            for (EntityAction o : attacks) {
                if (o instanceof WeaponAttackAction weaponAttackAction) {
                    if (weaponAttackAction.getEntityId() == currentEntity().getId()) {
                        BombLoadout priorLoad = weaponAttackAction.getBombPayloads().get(title);
                        for (Map.Entry<BombTypeEnum, Integer> entry : priorLoad.entrySet()) {
                            BombTypeEnum bombType = entry.getKey();
                            int priorCount = entry.getValue();
                            int currentCount = loadout.getCount(bombType);
                            loadout.put(bombType, Math.max(0, currentCount - priorCount));
                        }
                    }
                }
            }

            // Don't bother preparing a dialog for bombs that don't exist.
            if (loadout.getTotalBombs() <= 0) {
                continue;
            }

            // Internal bay bombing is limited to 6 items per turn, but other limits may
            // also apply
            if ("internal".equals(title)) {
                int usedBombs = ((IBomber) currentEntity()).getUsedInternalBombs();
                limit = (limit <= -1) ? 6 - usedBombs : Math.min(6 - usedBombs, limit);
            }

            int numFighters = currentEntity().getActiveSubEntities().size();
            BombPayloadDialog bombsDialog = new BombPayloadDialog(
                  clientgui.getFrame(),
                  Messages.getString("FiringDisplay.BombNumberDialog" + ".title") + ", " + title,
                  loadout, isSpace, false, limit, numFighters);
            bombsDialog.setVisible(true);
            if (bombsDialog.getAnswer()) {
                BombLoadout choices = bombsDialog.getChoices();
                for (Map.Entry<BombTypeEnum, Integer> entry : choices.entrySet()) {
                    BombTypeEnum bombType = entry.getKey();
                    int count = entry.getValue();
                    payloads.get(title).addBombs(bombType, count);
                }
            }
        }
        return payloads;
    }

    /**
     * Adds a weapon attack with the currently selected weapon to the attack queue.
     */
    public void fire() {
        // get the selected weaponnum
        final int weaponNum = clientgui.getUnitDisplay().wPan.getSelectedWeaponNum();
        WeaponMounted mounted = clientgui.getUnitDisplay().wPan.getSelectedWeapon();

        // validate
        if ((currentEntity() == null)
              || (target == null && (!isStrafing || strafingCoords.isEmpty()))
              || (mounted == null)) {
            logger.error("current fire parameters are invalid");
            return;
        }

        // check if we now shoot at a target in the front arc and previously
        // shot a target in side/rear arc that then was primary target
        // if so, ask and tell the user that to-hits will change
        // Skip this check during strafing since strafing attacks multiple hexes, not a single target
        // Also skip for LAMs in aero mode since they use aero arc rules, not Mek arc rules
        if (!isStrafing
              && !game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_NO_FORCED_PRIMARY_TARGETS)
              && ((currentEntity() instanceof Mek mek && !mek.isAero()) || (currentEntity() instanceof Tank)
              || (currentEntity() instanceof ProtoMek))) {
            EntityAction lastAction = null;
            try {
                lastAction = attacks.lastElement();
            } catch (NoSuchElementException ex) {
                // ignore
            }

            if (lastAction instanceof WeaponAttackAction oldWaa) {
                Targetable oldTarget = oldWaa.getTarget(game);
                if (!oldTarget.equals(target)) {
                    boolean oldInFront = ComputeArc.isInArc(currentEntity().getPosition(),
                          currentEntity().getSecondaryFacing(), oldTarget, currentEntity().getForwardArc());
                    boolean curInFront = ComputeArc.isInArc(currentEntity().getPosition(),
                          currentEntity().getSecondaryFacing(), target, currentEntity().getForwardArc());
                    if (!oldInFront && curInFront) {
                        String title = Messages.getString("FiringDisplay.SecondaryTargetToHitChange.title");
                        String body = Messages.getString("FiringDisplay.SecondaryTargetToHitChange.message");
                        if (!clientgui.doYesNoDialog(title, body)) {
                            return;
                        }
                    }
                }
            }
        }

        if (!confirmHonorBeforeFiring(mounted.getEntity())) {
            return;
        }

        // declare searchlight, if possible
        if (GUIP.getAutoDeclareSearchlight() && currentEntity().isUsingSearchlight()) {
            doSearchlight();
        }

        ArrayList<Targetable> targets = new ArrayList<>();
        if (isStrafing) {
            int boardId = currentEntity().getPassedThroughBoardId();
            for (Coords c : strafingCoords) {
                targets.add(new HexTarget(c, boardId, Targetable.TYPE_HEX_CLEAR));
                if (game.hasBuildingAt(c, boardId)) {
                    targets.add(new BuildingTarget(c, game.getBoard(boardId), false));
                }
                // Target all ground units (non-airborne, VTOLs still count)
                for (Entity t : game.getEntitiesVector(c, boardId)) {
                    boolean infInBuilding = Compute.isInBuilding(game, t) && (t instanceof Infantry);
                    if (!t.isAirborne() && !infInBuilding) {
                        targets.add(t);
                    }
                }
            }
        } else {
            targets.add(target);
        }

        boolean firstShot = true;
        for (Targetable t : targets) {

            WeaponAttackAction waa;
            Entity weaponEntity = mounted.getEntity();
            if (!(mounted.getType().hasFlag(WeaponType.F_ARTILLERY)
                  || (mounted.getType() instanceof CapitalMissileWeapon
                  && Compute.isGroundToGround(currentEntity(), t)))) {
                waa = new WeaponAttackAction(weaponEntity.getId(), t.getTargetType(),
                      t.getId(), weaponNum);
            } else {
                waa = new ArtilleryAttackAction(weaponEntity.getId(), t.getTargetType(),
                      t.getId(), weaponNum, game);
            }

            // check for a bomb payload dialog
            if (mounted.getType().hasFlag(WeaponType.F_SPACE_BOMB)) {
                waa.setBombPayloads(getBombPayloads(true, -1));
            } else if (mounted.getType().hasFlag(WeaponType.F_DIVE_BOMB)) {
                waa.setBombPayloads(getBombPayloads(false, -1));
            } else if (mounted.getType().hasFlag(WeaponType.F_ALT_BOMB)) {
                waa.setBombPayloads(getBombPayloads(false, 2));
            }

            if ((mounted.getLinked() != null)
                  && (mounted.getType().getAmmoType() != AmmoType.AmmoTypeEnum.NA)
                  && (mounted.getLinked().getType() instanceof AmmoType)) {
                AmmoMounted ammoMount = mounted.getLinkedAmmo();
                AmmoType ammoType = ammoMount.getType();
                waa.setAmmoId(ammoMount.getEquipmentNum());
                EnumSet<AmmoType.Munitions> ammoMunitionType = ammoType.getMunitionType();
                waa.setAmmoMunitionType(ammoMunitionType);
                waa.setAmmoCarrier(ammoMount.getEntity().getId());
                if (((ammoMunitionType.contains(AmmoType.Munitions.M_THUNDER_VIBRABOMB)) &&
                      ((ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.LRM)
                            || (ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.LRM_IMP)
                            || (ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.MML)))
                      || (ammoType.getMunitionType().contains(AmmoType.Munitions.M_VIBRABOMB_IV))) {
                    VibrabombSettingDialog vsd = new VibrabombSettingDialog(
                          clientgui.getFrame());
                    vsd.setVisible(true);
                    waa.setOtherAttackInfo(vsd.getSetting());
                }
            }

            if (ash.allowAimedShotWith(mounted) && !ash.getAimingMode().isNone() && ash.isAimingAtLocationFor(mounted)) {
                waa.setAimedLocation(ash.getAimingAt());
                waa.setAimingMode(ash.getAimingMode());
            } else {
                waa.setAimedLocation(Entity.LOC_NONE);
                waa.setAimingMode(AimingMode.NONE);
            }
            waa.setStrafing(isStrafing);
            waa.setStrafingFirstShot(firstShot);
            firstShot = false;

            // Handle incrementing internal-bay weapons that are not used in bomb bay
            // attacks
            incrementInternalBombs(waa);

            // Temporarily add attack into the game. On turn done
            // this will be recomputed from the local
            // @attacks EntityAttackLog, but Game actions
            // must be populated to calculate ToHit mods etc.
            game.addAction(waa);

            // add the attack to our temporary queue
            addAttack(waa);
        }
        // set the weapon as used
        mounted.setUsedThisRound(true);

        // find the next available weapon. A solo-attack weapon (e.g. the fire extinguisher) is the unit's
        // only attack this turn, so don't advance to other weapons - doing so would show a confusing
        // "already firing a weapon that can only be fired by itself" message for a weapon the player never
        // tried to fire.
        WeaponMounted nextWeapon = mounted.getType().hasFlag(WeaponType.F_SOLO_ATTACK)
              ? null
              : clientgui.getUnitDisplay().wPan.getNextWeapon();

        // we fired a weapon, can't clear turret jams or weapon jams anymore
        updateClearTurret();
        updateClearWeaponJam();
        // an attack was declared, so firefighting is no longer available this phase
        updateExtinguish();

        // check; if there are no ready weapons, you're done.
        if ((nextWeapon == null)) {
            if (GUIP.getAutoEndFiring()) {
                ready();
                return;
            } else {
                // Update the display even if we're out of weapons
                clientgui.getUnitDisplay().wPan.displayMek(currentEntity());
            }
        } else {
            Entity weaponEntity = nextWeapon.getEntity();

            // otherwise, display firing info for the next weapon
            clientgui.getUnitDisplay().wPan.displayMek(currentEntity());
            Mounted<?> nextMounted = weaponEntity.getEquipment(nextWeapon.equipmentIndex());
            if (!mounted.getType().hasFlag(WeaponType.F_VGL)
                  && (nextMounted != null)
                  && nextMounted.getType() instanceof WeaponType
                  && nextMounted.getType().hasFlag(WeaponType.F_VGL)) {
                clientgui.getUnitDisplay().wPan.setPrevTarget(target);
            }
            clientgui.getUnitDisplay().wPan.selectWeapon(nextWeapon);
        }
        updateTarget();
    }

    /**
     * Skips to the next weapon
     */
    public void nextWeapon() {
        if (currentEntity() == null) {
            return;
        }
        clientgui.getUnitDisplay().wPan.selectNextWeapon();

        if (currentEntity().getId() != clientgui.getUnitDisplay().wPan.getSelectedEntityId()) {
            clientgui.getUnitDisplay().wPan.displayMek(currentEntity());
        }

        updateTarget();
    }

    /**
     * Skips to the previous weapon
     */
    void prevWeapon() {
        if (currentEntity() == null) {
            return;
        }

        clientgui.getUnitDisplay().wPan.selectPrevWeapon();

        if (currentEntity().getId() != clientgui.getUnitDisplay().wPan.getSelectedEntityId()) {
            clientgui.getUnitDisplay().wPan.displayMek(currentEntity());
        }

        updateTarget();
    }

    /**
     * The entity spends the rest of its turn finding a club
     */
    private void findClub() {
        if (currentEntity() == null) {
            return;
        }

        // confirm this action
        String title = Messages.getString("FiringDisplay.FindClubDialog.title");
        String body = Messages.getString("FiringDisplay.FindClubDialog.message");
        if (!clientgui.doYesNoDialog(title, body)) {
            return;
        }

        removeAllAttacks();
        addAttack(new FindClubAction(currentEntity));

        ready();
    }

    /**
     * The entity spends the rest of its turn spotting
     */
    protected void doSpot() {
        if ((currentEntity() == null) || (target == null)) {
            return;
        }

        if (currentEntity().isINarcedWith(INarcPod.HAYWIRE)) {
            clientgui.addToast(ToastLevel.WARNING,
                  Messages.getString("FiringDisplay.CantSpotDialog.message"), currentEntity());
            return;
        }
        // confirm this action
        String title = Messages.getString("FiringDisplay.SpotForInderectDialog.title");
        String body = Messages.getString("FiringDisplay.SpotForInderectDialog.message");
        if (!clientgui.doYesNoDialog(title, body)) {
            return;
        }
        addAttack(new SpotAction(currentEntity, target));
    }

    /**
     * Removes all current fire
     */
    @Override
    protected void clearAttacks() {
        honorAcceptedTargetIds.clear();
        isStrafing = false;
        strafingCoords.clear();
        clientgui.onAllBoardViews(BoardView::clearStrafingCoords);

        // We may not have an entity selected
        if (currentEntity() == null) {
            return;
        }

        // remove attacks, set weapons available again
        for (EntityAction action : attacks) {
            if (action instanceof WeaponAttackAction weaponAttackAction) {
                markWeaponUnfired(weaponAttackAction);
                removeCarriedWeaponAttack(weaponAttackAction);
            }
        }
        removeAllAttacks();

        // remove temporary attacks from game & board
        removeTempAttacks();

        // restore any other movement to default
        currentEntity().setSecondaryFacing(currentEntity().getFacing());
        currentEntity().setArmsFlipped(false);

        // restore count of internal bombs dropped this phase.
        if (currentEntity().isBomber()) {
            phaseInternalBombs = ((IBomber) currentEntity()).getUsedInternalBombs();
        }

        clientgui.getUnitDisplay().wPan.updateForEntity(currentEntity());
    }

    /**
     * Removes temp attacks from the game and board
     */
    protected void removeTempAttacks() {
        // remove temporary attacks from game & board
        game.removeActionsFor(currentEntity);
        clientgui.onAllBoardViews(bv -> bv.removeAttacksFor(currentEntity()));
    }

    /**
     * removes the last action
     */
    protected void removeLastFiring() {
        if (!attacks.isEmpty()) {
            EntityAction lastAction = attacks.lastElement();
            if (lastAction instanceof WeaponAttackAction weaponAttackAction) {
                markWeaponUnfired(weaponAttackAction);
                decrementInternalBombs(weaponAttackAction);
                removeAttack(lastAction);
                clientgui.getUnitDisplay().wPan.displayMek(currentEntity());
                game.removeAction(lastAction);
                clientgui.onAllBoardViews(BoardView::refreshAttacks);
            }
        }
    }

    /**
     * Refreshes all displays.
     */
    protected void refreshAll() {
        if (currentEntity() == null) {
            return;
        }
        clientgui.onAllBoardViews(bv -> bv.redrawEntity(currentEntity()));
        clientgui.getUnitDisplay().displayEntity(currentEntity());
        if (GUIP.getFireDisplayTabDuringFiringPhases()) {
            clientgui.getUnitDisplay().showPanel(MekPanelTabStrip.WEAPONS);
        }
        clientgui.getUnitDisplay().wPan.selectFirstWeapon();
        if (currentEntity().isMakingVTOLGroundAttack()) {
            updateVTOLGroundTarget();
        }
        updateTarget();
        updateDonePanel();
        clientgui.updateFiringArc(currentEntity());
    }

    /**
     * Make any necessary updates in the GUI after a new action has been added.
     */
    protected void updateForNewAction() {
        if (currentEntity() == null) {
            return;
        }
        clientgui.onAllBoardViews(bv -> bv.redrawEntity(currentEntity()));
        if (currentEntity().isMakingVTOLGroundAttack()) {
            updateVTOLGroundTarget();
        }
        updateTarget();
        updateDonePanel();
        refreshAll();
    }

    /**
     * Targets something
     */
    public void target(Targetable t) {
        if (currentEntity() == null) {
            return;
        }

        // TODO: Allow targeting off-board ASF once multi-map-level play is implemented
        // TODO: allow targeting off-board hexes once Counter-Battery Fire reworked to target hexes
        // Only allow re-targeting of off-board units observed for Counter-battery fire
        if (t != null) {
            Entity entity = (t instanceof Entity) ? (Entity) t : null;
            if (t.isOffBoard()) {
                if (entity != null) {
                    if (!entity.isOffBoardObserved(currentEntity().getOwner().getTeam())) {
                        // Observed off-board artillery can be targeted, but not other units.
                        return;
                    }
                } else {
                    // Currently off-board hexes cannot be targeted.
                    return;
                }
            }
            if (entity != null && !entity.isDeployed() && (entity.getPosition() == null)) {
                // Can't retarget completely undeployed units.
                return;
            }
        } else {
            // Can't re-target a null target
            return;
        }

        final int weaponId = clientgui.getUnitDisplay().wPan.getSelectedWeaponNum();
        Mounted<?> weapon = currentEntity().getEquipment(weaponId);
        // Some weapons pick an automatic target
        if ((weapon != null) && weapon.getType() instanceof WeaponType && weapon.getType().hasFlag(WeaponType.F_VGL)) {
            Targetable hexTarget = VehicularGrenadeLauncherWeapon.getTargetHex(weapon, weaponId);
            // Ignore events that will be generated by the select/cursor calls
            setIgnoringEvents(true);
            if (clientgui.getBoardView(hexTarget) != null) {
                clientgui.getBoardView(hexTarget).select(hexTarget.getPosition());
            }
            setIgnoringEvents(false);
            target = hexTarget;
        } else {
            target = t;
            if (visibleTargets != null) {
                // Set last target ID, so next/prev target behaves correctly
                for (int i = 0; i < visibleTargets.length; i++) {
                    if (visibleTargets[i].getId() == target.getId()) {
                        lastTargetID = i;
                        break;
                    }
                }
            }
        }
        if ((target instanceof Entity) && Compute.isGroundToAir(currentEntity(), target)) {
            Coords targetPos = Compute.getClosestFlightPath(currentEntity,
                  currentEntity().getPosition(),
                  (Entity) target);
            if (clientgui.getBoardView(currentEntity()) != null) {
                clientgui.getBoardView(currentEntity()).cursor(targetPos);
            }
        }
        ash.setAimingMode();
        updateTarget();
        showAimWindow();
    }

    /**
     * Targets something without opening the aim window. Used by the right-click menu, which picks the only enemy in
     * the clicked hex while it is being built: the aim window would take focus and close the menu on some window
     * managers. Choosing the menu's Target item still opens the window, after the menu has closed. An aim window left
     * open for a different, earlier target is closed, so its chosen location cannot carry over to the new target.
     *
     * @param targetable the target to pick
     */
    public void targetWithoutAimWindow(Targetable targetable) {
        Targetable previousTarget = target;
        isAimWindowSuppressed = true;
        try {
            target(targetable);
        } finally {
            isAimWindowSuppressed = false;
        }
        boolean isNewTarget = isDifferentTarget(previousTarget, target);
        if (isNewTarget) {
            ash.closeDialog();
        }
        logger.info("[AimWindow] Right-click menu targeted {}; aim window not opened; earlier aim window closed: {}",
              (target == null) ? "nothing" : target.getDisplayName(), isNewTarget);
    }

    private static boolean isDifferentTarget(Targetable previousTarget, Targetable currentTarget) {
        if ((previousTarget == null) || (currentTarget == null)) {
            return previousTarget != currentTarget;
        }
        return (previousTarget.getTargetType() != currentTarget.getTargetType())
              || (previousTarget.getId() != currentTarget.getId());
    }

    /**
     * Opens the aim window for the current target, unless the right-click menu is picking the target (see
     * {@link #targetWithoutAimWindow(Targetable)}).
     */
    protected void showAimWindow() {
        if (isAimWindowSuppressed) {
            return;
        }
        logger.info("[AimWindow] Aim window requested for {} (aiming mode {})",
              (target == null) ? "nothing" : target.getDisplayName(), ash.getAimingMode());
        ash.showDialog();
    }

    /**
     * Targets something
     */
    public void updateTarget() {
        setFireEnabled(false);
        Entity attacker = currentEntity();
        // allow spotting
        if ((attacker != null) && !attacker.isSpotting() && attacker.canSpot() && (target != null)
              && game.getOptions().booleanOption(OptionsConstants.BASE_INDIRECT_FIRE)) {
            // Spotting LOS: pass spotting=true so a VTOL Mast Mount's +1 sensor elevation is
            // applied (TacOps). This matches the server-side spot resolution and lets a mast-mount
            // VTOL hovering behind cover enable the Spot button. Non-mast units are unaffected.
            boolean hasLos = LosEffects.calculateLOS(game, attacker, target, true).canSee();
            // In double-blind, we need to "spot" the target as well as LoS
            if (hasLos
                  && game.getOptions().booleanOption(OptionsConstants.ADVANCED_DOUBLE_BLIND)
                  && !Compute.inVisualRange(game, attacker, target)
                  && !Compute.inSensorRange(game, attacker, target, null)) {
                hasLos = false;
            }
            setSpotEnabled(hasLos);
        } else {
            setSpotEnabled(false);
        }

        // update target panel

        final int weaponId = clientgui.getUnitDisplay().wPan.getSelectedWeaponNum();
        if (isStrafing && weaponId != -1) {
            clientgui.getUnitDisplay().wPan.setTarget(target, Messages
                  .getString("FiringDisplay.Strafing.TargetLabel"));

            updateStrafingTargets();
        } else if ((attacker != null) && attacker.equals(clientgui.getUnitDisplay().getCurrentEntity())
              && (target != null) && (target.getPosition() != null)
              && (weaponId != -1)) {
            ToHitData toHit;

            WeaponMounted weapon = clientgui.getUnitDisplay().wPan.getSelectedWeapon();
            int attackingId = weapon.getEntity().getId();

            if (!ash.getAimingMode().isNone()) {
                //WeaponMounted weapon = (WeaponMounted) attacker.getEquipment(weaponId);
                boolean aiming = ash.isAimingAtLocationFor(weapon) && ash.allowAimedShotWith(weapon);
                ash.setEnableFor(weapon);
                if (aiming) {
                    toHit = WeaponAttackAction.toHit(game, attackingId, target,
                          weaponId, ash.getAimingAt(), ash.getAimingMode(),
                          false);
                    clientgui.getUnitDisplay().wPan.setTarget(target,
                          Messages.getFormattedString("MekDisplay.AimingAt", ash.getAimingLocation()));
                } else {
                    toHit = WeaponAttackAction.toHit(game, attackingId, target, weaponId, Entity.LOC_NONE,
                          AimingMode.NONE, false);
                    clientgui.getUnitDisplay().wPan.setTarget(target, null);

                }
                ash.setPartialCover(toHit.getCover());
            } else {
                toHit = WeaponAttackAction.toHit(game, attackingId, target, weaponId,
                      Entity.LOC_NONE, AimingMode.NONE, false);
                clientgui.getUnitDisplay().wPan.setTarget(target, null);
            }
            int effectiveDistance = Compute.effectiveDistance(game, attacker, target);
            clientgui.getUnitDisplay().wPan.wRangeR.setText("" + effectiveDistance);

            WeaponMounted wm = clientgui.getUnitDisplay().wPan.getSelectedWeapon();
            if (wm != null) {
                // If we have a Centurion Weapon System selected, we may need to
                // update ranges.
                if (wm.getType().hasFlag(WeaponType.F_CWS)) {
                    clientgui.getUnitDisplay().wPan.selectWeapon(weaponId);
                }
                if (wm.isUsedThisRound()) {
                    clientgui.getUnitDisplay().wPan.setToHit(Messages.getString("FiringDisplay.alreadyFired"));
                    setFireEnabled(false);
                } else if ((wm.getType().hasFlag(WeaponType.F_AUTO_TARGET)
                      && !wm.curMode().equals(Weapon.MODE_AMS_MANUAL))
                      || (wm.hasModes() && wm.curMode().equals("Point Defense"))) {
                    clientgui.getUnitDisplay().wPan.setToHit(Messages.getString("FiringDisplay.autoFiringWeapon"));
                    setFireEnabled(false);
                } else if (wm.isInBearingsOnlyMode()) {
                    clientgui.getUnitDisplay().wPan.setToHit(Messages.getString("FiringDisplay.bearingsOnlyWrongPhase"));
                    setFireEnabled(false);
                } else if (wm.isInternalBomb() && phaseInternalBombs >= 6) {
                    clientgui.getUnitDisplay().wPan
                          .setToHit(Messages.getString("WeaponAttackAction.AlreadyUsedMaxInternalBombs"));
                    setFireEnabled(false);
                } else if (toHit.getValue() == TargetRoll.IMPOSSIBLE) {
                    clientgui.getUnitDisplay().wPan.setToHit(toHit);
                    setFireEnabled(false);
                } else if (toHit.getValue() == TargetRoll.AUTOMATIC_FAIL) {
                    clientgui.getUnitDisplay().wPan.setToHit(toHit);
                    setFireEnabled(true);
                } else {
                    boolean natAptGunnery = attacker.isUseNaturalAptitudeGunnery(attacker.getGame(), wm);
                    clientgui.getUnitDisplay().wPan.setToHit(toHit, natAptGunnery);

                    setFireEnabled(true);
                }
            }
            setSkipEnabled(true);
        } else {
            clientgui.getUnitDisplay().wPan.setTarget(null, null);
            clientgui.getUnitDisplay().wPan.wRangeR.setText("---");
            clientgui.getUnitDisplay().wPan.clearToHit();
        }

        if ((clientgui.getDisplayedUnit() != null) && (clientgui.getDisplayedUnit().equals(attacker))
              && !isStrafing && (weaponId != -1)) {
            adaptFireModeEnabled(clientgui.getUnitDisplay().wPan.getSelectedWeapon());
        } else {
            setFireModeEnabled(false);
        }

        WeaponMounted wm = clientgui.getUnitDisplay().wPan.getSelectedWeapon();
        if ((clientgui.getDisplayedUnit() !=null) && (wm != null) && clientgui.getDisplayedUnit().equals(attacker) &&
            wm.getType().hasFlag(WeaponType.F_BOMBAST_LASER)) {
            setFireChargeLevelEnabled(true);
        } else {
            setFireChargeLevelEnabled(false);
        }

        updateSearchlight();
        updateRHS();
        updateActivateSPA();
        updateSuicideImplants();
        updateClearWeaponJam();
        updateClearTurret();
        updateFlipMount();
        updateRotateTurret();

        // Hidden units can only spot
        if ((attacker != null) && attacker.isHidden()) {
            setFireEnabled(false);
            setTwistEnabled(false);
            setFindClubEnabled(false);
            setFlipArmsEnabled(false);
            setStrafeEnabled(false);
            clientgui.getUnitDisplay().wPan.setToHit(Messages.getString("FiringDisplay.HiddenUnitMaySpot"));
        }
    }

    /**
     * A VTOL or LAM in airmek mode making a bombing or strafing attack already has the target set during the movement
     * phase.
     */
    void updateVTOLGroundTarget() {
        clientgui.onAllBoardViews(BoardView::clearStrafingCoords);
        target(null);
        isStrafing = false;
        strafingCoords.clear();
        Entity attacker = currentEntity();
        if ((attacker instanceof IBomber bomber) && attacker.isBomber() && bomber.isVTOLBombing()) {
            // IBomber and isBomber are not equivalent; instanceof helps with pattern variable and null check
            target(bomber.getVTOLBombTarget());
            clientgui.getBoardView(currentEntity()).addStrafingCoords(target.getPosition());
        } else if ((attacker instanceof VTOL vtol) && !vtol.getStrafingCoords().isEmpty()) {
            strafingCoords.addAll(vtol.getStrafingCoords());
            strafingCoords.forEach(c -> clientgui.getBoardView(vtol).addStrafingCoords(c));
            isStrafing = true;
        }
    }

    /**
     * Torso twist in the proper direction.
     */
    public void torsoTwist(Coords twistTarget) {
        if ((currentEntity() == null) || currentEntity().getAlreadyTwisted()) {
            return;
        }
        int direction = currentEntity().getFacing();
        if (twistTarget != null) {
            direction = currentEntity().clipSecondaryFacing(currentEntity().getPosition().direction(twistTarget));
        }
        addTorsoTwistAction(direction);
    }

    /**
     * Adds a torso twist (a.k.a. secondary facing change) to the pending actions. This first clears out any existing
     * attacks!
     *
     * @param twistDir 0 for twisting to the left, 1 to the right
     */
    public void torsoTwist(int twistDir) {
        if ((currentEntity() == null) || currentEntity().getAlreadyTwisted() || ((twistDir != 0) && (twistDir != 1))) {
            return;
        }
        int twistModifier = (twistDir == 0) ? 5 : 7;
        int direction = currentEntity().clipSecondaryFacing((currentEntity().getSecondaryFacing() + twistModifier) % 6);
        addTorsoTwistAction(direction);
    }

    private void addTorsoTwistAction(int direction) {
        if (direction != currentEntity().getSecondaryFacing()) {
            // Keep the player's selected weapon selected across the twist; updateForNewAction() -> refreshAll()
            // would otherwise jump the weapon list back to the first weapon.
            WeaponMounted selectedWeapon = clientgui.getUnitDisplay().wPan.getSelectedWeapon();
            // A Directional Torso Mount arc (BMM p.83) is declared independently of the twist, so preserve it:
            // clearAttacks() would otherwise drop the mount facing action while rebuilding the attacks.
            List<DirectionalMountFacingAction> mountFacings = pendingDirectionalMountFacings(NO_EXCLUDED_LOCATION);
            clearAttacks();
            addAttack(new TorsoTwistAction(currentEntity, direction));
            currentEntity().setSecondaryFacing(direction);
            for (DirectionalMountFacingAction mountFacing : mountFacings) {
                addAttack(mountFacing);
            }
            updateForNewAction();
            if (selectedWeapon != null) {
                clientgui.getUnitDisplay().wPan.selectWeapon(selectedWeapon);
            }
        }
    }

    //
    // BoardViewListener
    //
    @Override
    public void hexMoused(BoardViewEvent event) {
        if (isIgnoringEvents() || !isMyTurn() || (event.getButton() != MouseEvent.BUTTON1) ||
              event.isCtrlHeld() || event.isAltHeld()) {
            // CTRL/ALT pressed means a line of sight check.
            return;
        }

        if (event.getType() == BoardViewEvent.BOARD_HEX_DRAGGED) {
            if ((currentEntity() != null) && !currentEntity().getAlreadyTwisted() && (event.isShiftHeld()
                  || twisting)) {
                updateFlipArms(false);
                torsoTwist(event.getCoords());
            }
        } else if (event.getType() == BoardViewEvent.BOARD_HEX_CLICKED) {
            twisting = false;
        }
        applyHexMouseAction(event, event.isShiftHeld());
    }

    @Override
    public void hexSelected(BoardViewEvent event) {
        if (isIgnoringEvents()) {
            logIgnoredBoardClick("Hex click");
            return;
        }

        Coords coords = event.getCoords();
        if (isMyTurn() && (coords != null) && (currentEntity() != null)) {
            // Remember the clicked hex so the Extinguish button can act on it, even when the hex holds no
            // normal target (a bare burning hex) or is the unit's own hex. Done for any click so the button
            // never acts on a stale, previously-selected hex.
            selectedCoords = coords;
            selectedBoardId = event.getBoardId();
            updateExtinguish();
            if (isStrafing) {
                if (currentEntity().getPassedThroughBoardId() == event.getBoardId()) {
                    if (isValidStrafingHex(coords)) {
                        strafingCoords.add(coords);
                        // Re-sync the board view from the authoritative list; setStrafingCoords repaints the
                        // strafing overlay, whereas addStrafingCoords would only append without a repaint.
                        event.getBoardView().setStrafingCoords(strafingCoords);
                        updateStrafingTargets();
                    }
                }
            } else if (!coords.equals(currentEntity().getPosition())) {
                // HACK : sometimes we don't show the target choice window
                Targetable target = null;
                if (showTargetChoice) {
                    target = chooseTarget(coords, event.getBoardId());
                }
                if (event.isShiftHeld()) {
                    updateFlipArms(false);
                    torsoTwist(event.getCoords());
                } else if (target != null && !currentEntity().isMakingVTOLGroundAttack()) {
                    if ((target instanceof Entity entTarg) && Compute.isGroundToAir(currentEntity(), target)) {
                        boolean alreadyShotAt = false;
                        List<EntityAction> actions = game.getActionsVector();
                        for (EntityAction action : actions) {
                            if (action instanceof AttackAction aa) {
                                if ((action.getEntityId() == currentEntity) && (aa.getTargetId() == entTarg.getId())) {
                                    alreadyShotAt = true;
                                }
                            }
                        }
                        if (!alreadyShotAt) {
                            entTarg.setPlayerPickedPassThrough(currentEntity, coords);
                        }
                    }
                    target(target);
                }
            }
        } else {
            logIgnoredBoardClick("Hex click");
        }
    }

    /**
     * Logs a board click that this display drops although the firing phase is running: either the display is
     * muted, or it is this player's turn and no unit is selected. Both leave the player clicking with nothing
     * happening and no reason shown (issue #9650), so the log has to say which it was.
     *
     * @param clickDescription what was clicked, for the log
     */
    private void logIgnoredBoardClick(String clickDescription) {
        if (!game.getPhase().isFiring()) {
            return;
        }
        if (isIgnoringEvents()) {
            logger.info("[FiringTurn] {} ignored - the display is muted; {}", clickDescription, describeTurnState());
        } else if (isMyTurn() && (currentEntity() == null)) {
            logger.info("[FiringTurn] {} ignored - it is this player's turn but no unit is selected; {}",
                  clickDescription, describeTurnState());
        }
    }

    /**
     * Logs a click on one of this player's own units that cannot take the current turn, so that a unit the
     * player expects to act with and cannot select leaves a reason in the log.
     *
     * @param entity the clicked unit
     */
    private void logUnselectableOwnUnit(Entity entity) {
        if (entity.getOwnerId() != clientgui.getClient().getLocalPlayerNumber()) {
            return;
        }
        logger.info("[FiringTurn] Click on {} ignored - it cannot take the current turn (done: {}, selectable: {}); {}",
              entity.getDisplayName(), entity.isDone(), entity.isSelectableThisTurn(), describeTurnState());
    }

    /**
     * @return the turn as this client sees it, for the log: whose turn it is, whether the client counts it as its
     *       own, which unit is selected and whether the display is muted
     */
    private String describeTurnState() {
        GameTurn turn = game.getTurn();
        Entity selectedEntity = currentEntity();
        return String.format("turn index %d, turn player %s, local player %d, my turn %b, selected unit %s, muted %b",
              game.getTurnIndex(),
              (turn == null) ? "none" : String.valueOf(turn.playerId()),
              clientgui.getClient().getLocalPlayerNumber(),
              isMyTurn(),
              (selectedEntity == null) ? "none" : selectedEntity.getDisplayName(),
              isIgnoringEvents());
    }

    //
    // GameListener
    //
    /**
     * Keeps the shown to-hit in step with the units it is between. A gamemaster edit in the weapon phase - a
     * target modifier, a breach, a jam - changes the number without any action of this player's, and the display
     * would otherwise keep showing the one it computed when the target was picked.
     */
    @Override
    public void gameEntityChange(GameEntityChangeEvent event) {
        if (isIgnoringEvents() || (target == null) || (event.getEntity() == null)) {
            return;
        }
        int changedId = event.getEntity().getId();
        boolean isTarget = target.getId() == changedId;
        boolean isAttacker = currentEntity == changedId;
        if (isTarget || isAttacker) {
            updateTarget();
        }
    }

    @Override
    public void gameTurnChange(GameTurnChangeEvent e) {
        if (isIgnoringEvents() || !game.getPhase().isFiring()) {
            if (game.getPhase().isFiring()) {
                logger.info("[FiringTurn] Turn change not handled - the display is muted; {}", describeTurnState());
            }
            return;
        }

        String s = getRemainingPlayerWithTurns();

        if (!game.getPhase().isSimultaneous(game)) {
            if (isMyTurn()) {
                setStatusBarText(Messages.getString("FiringDisplay.its_your_turn") + s);
            } else {
                String playerName;

                if (e.getPlayer() != null) {
                    playerName = e.getPlayer().getName();
                } else {
                    playerName = "Unknown";
                }

                setStatusBarText(Messages.getString("FiringDisplay.its_others_turn", playerName) + s);
            }
        } else {
            setStatusBarText(s);
        }

        // On simultaneous phases, each player ending their turn will generate a turn change
        // We want to ignore turns from other players and only listen to events we generated
        // Except on the first turn
        if (game.getPhase().isSimultaneous(game)
              && (e.getPreviousPlayerId() != clientgui.getClient().getLocalPlayerNumber())
              && (game.getTurnIndex() != 0)) {
            return;
        }

        if (isMyTurn()) {
            if (needsUnitSelectedForTurn()) {
                beginMyTurn();
                clientgui.bingMyTurn();
            } else {
                logger.info("[FiringTurn] Turn change kept the current selection - turn-start setup not run; {}",
                      describeTurnState());
            }
        } else {
            if (currentEntity != Entity.NONE) {
                logger.info("[FiringTurn] Turn change ends this player's turn with a unit still selected; {}",
                      describeTurnState());
            }
            endMyTurn();
            clientgui.bingOthersTurn();
        }
    }

    @Override
    public void gamePhaseChange(GamePhaseChangeEvent e) {
        // In case of a /reset command, ensure the state gets reset
        if (game.getPhase().isLounge()) {
            endMyTurn();
        }

        // Are we ignoring events?
        if (isIgnoringEvents()) {
            return;
        }

        if (isMyTurn() && !game.getPhase().isFiring()) {
            endMyTurn();
        }
        // if we're ending the firing phase, unregister stuff.
        if (game.getPhase().isFiring()) {
            setStatusBarText(Messages.getString("FiringDisplay.waitingForFiringPhase"));
        }
    }

    //
    // ActionListener
    //
    @Override
    public void actionPerformed(ActionEvent ev) {
        // Are we ignoring events?
        if (isIgnoringEvents()) {
            return;
        } else if (!isMyTurn()) {
            return;
        }

        if (ev.getActionCommand().equals(FiringCommand.FIRE_FIRE.getCmd())) {
            fire();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_SKIP.getCmd())) {
            nextWeapon();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_TWIST.getCmd())) {
            twisting = true;
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_NEXT.getCmd())) {
            selectEntity(clientgui.getClient().getNextEntityNum(currentEntity));
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_MORE.getCmd())) {
            currentButtonGroup++;
            currentButtonGroup %= numButtonGroups;
            setupButtonPanel();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_FIND_CLUB.getCmd())) {
            findClub();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_SPOT.getCmd())) {
            doSpot();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_NEXT_TARG.getCmd())) {
            boolean onlyValidTargets = (ev.getModifiers() & ActionEvent.SHIFT_MASK) > 0;
            boolean ignoreAllies = (ev.getModifiers() & ActionEvent.CTRL_MASK) > 0;
            jumpToTarget(true, onlyValidTargets, ignoreAllies);
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_FLIP_ARMS.getCmd())) {
            updateFlipArms(!currentEntity().getArmsFlipped());
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_FLIP_MOUNT.getCmd())) {
            flipDirectionalMount();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_ROTATE_TURRET.getCmd())) {
            rotateSelectedMount();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_ROTATE_TURRET_2.getCmd())) {
            rotateRearTurret();
            // Fire Mode - More Fire Mode button handling - Rasia
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_MODE.getCmd())) {
            changeMode(true);
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_CHARGE.getCmd())) {
            changeChargeLevel();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_CALLED.getCmd())) {
            changeCalled();
        } else if (("changeSinks".equalsIgnoreCase(ev.getActionCommand()))
              || (ev.getActionCommand().equals(FiringCommand.FIRE_CANCEL.getCmd()))) {
            clear();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_SEARCHLIGHT.getCmd())) {
            doSearchlight();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_CLEAR_TURRET.getCmd())) {
            doClearTurret();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_CLEAR_WEAPON.getCmd())) {
            doClearWeaponJam();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_EXTINGUISH.getCmd())) {
            extinguish();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_STRAFE.getCmd())) {
            startStrafe();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_ACTIVATE_SPA.getCmd())) {
            doActivateSpecialAbility();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_RHS.getCmd())) {
            doToggleRHS();
        } else if (ev.getActionCommand().equals(FiringCommand.FIRE_SUICIDE_IMPLANTS.getCmd())) {
            doSuicideImplants();
        }
    }

    /**
     * update for change of arms-flipping status
     */
    public void updateFlipArms(boolean armsFlipped) {
        if (currentEntity() == null) {
            return;
        } else if (armsFlipped == currentEntity().getArmsFlipped()) {
            return;
        } else if (currentEntity().getAlreadyTwisted()) {
            return;
        }

        twisting = false;

        torsoTwist(null);

        clearAttacks();
        currentEntity().setArmsFlipped(armsFlipped);
        addAttack(new FlipArmsAction(currentEntity, armsFlipped));
        updateTarget();
        refreshAll();
    }

    /**
     * Refreshes the firing-phase target panel after a Directional Torso Mount arc change. See
     * {@link AttackPhaseDisplay#flipDirectionalMount()}, which drives the shared flip logic.
     */
    @Override
    protected void refreshTargetAfterMountChange() {
        updateTarget();
    }

    /**
     * Declares a torso/turret twist to the given facing through the firing-phase twist path, used by the Rotate Turret
     * dialog for vehicle main turrets. See {@link AttackPhaseDisplay#rotateSelectedMount()}.
     */
    @Override
    protected void declareSecondaryFacing(int facing) {
        if ((currentEntity() == null) || currentEntity().getAlreadyTwisted()) {
            return;
        }
        addTorsoTwistAction(currentEntity().clipSecondaryFacing(facing));
    }

    protected void updateSearchlight() {
        setSearchlightEnabled(
              (currentEntity() != null)
                    && (target != null)
                    && (game.getBoard(currentEntity()).contains(target.getPosition()))
                    && !currentEntity().isHidden()
                    && currentEntity().getCrew().isActive()
                    && currentEntity().isUsingSearchlight()
                    && SearchlightAttackAction.isPossible(game, currentEntity, target,
                    null)
                    && !((currentEntity() instanceof Tank) && (((Tank) currentEntity()).getStunnedTurns() > 0)));
    }

    private void updateClearTurret() {
        setFireClearTurretEnabled((currentEntity() instanceof Tank) && ((Tank) currentEntity()).canClearTurret()
              && attacks.isEmpty());
    }

    private void updateClearWeaponJam() {
        setFireClearWeaponJamEnabled(canClearWeaponJam(currentEntity()) && attacks.isEmpty());
    }

    /** A vehicle crew (TW p. 195) or the gunners of an Advanced Building (TO:AR p. 119) may clear a jammed weapon. */
    private static boolean canClearWeaponJam(@Nullable Entity entity) {
        return switch (entity) {
            case Tank tank -> tank.canUnjamWeapon();
            case AbstractBuildingEntity building -> building.canUnjamWeapon();
            case null, default -> false;
        };
    }

    private static List<Mounted<?>> jammedWeaponsOf(Entity entity) {
        return switch (entity) {
            case Tank tank -> new ArrayList<>(tank.getJammedWeapons());
            case AbstractBuildingEntity building -> building.getJammedWeapons();
            default -> new ArrayList<>();
        };
    }

    private void updateExtinguish() {
        setFireExtinguishEnabled(canExtinguishSelectedHex());
    }

    /**
     * @return {@code true} if the current unit can extinguish the hex the player has selected: the unit is a
     *       firefighting engineer or carries a ready fire extinguisher, it has not already declared an attack this
     *       phase, and the selected hex is burning (and adjacent, for firefighting engineers).
     */
    private boolean canExtinguishSelectedHex() {
        Entity firingUnit = currentEntity();
        if ((firingUnit == null) || !attacks.isEmpty() || (selectedCoords == null)) {
            return false;
        }
        boolean firefighter = firingUnit.isFirefighter();
        if (!firefighter && !hasReadyFireExtinguisher(firingUnit)) {
            return false;
        }
        // The hex must be on the unit's own board; a hex on a different board is never reachable.
        if (firingUnit.getBoardId() != selectedBoardId) {
            return false;
        }
        Hex hex = game.getBoard(selectedBoardId).getHex(selectedCoords);
        if ((hex == null) || !hex.containsTerrain(Terrains.FIRE)) {
            return false;
        }
        if (firingUnit.getPosition() == null) {
            return false;
        }
        int distanceToHex = firingUnit.getPosition().distance(selectedCoords);
        // Firefighting engineers fight an adjacent hex, not the one they stand in (TO:AuE p.153). Other units use a
        // range-1 Fire Extinguisher weapon, which reaches only their own hex or an adjacent one.
        return firefighter ? (distanceToHex == 1) : (distanceToHex <= 1);
    }

    private boolean hasReadyFireExtinguisher(Entity entity) {
        return entity.getWeaponList().stream()
              .anyMatch(weapon -> weapon.getType().hasFlag(WeaponType.F_EXTINGUISHER) && !weapon.isUsedThisRound());
    }

    /**
     * Declares an attack to extinguish the fire in the player-selected hex, using a carried fire extinguisher weapon if
     * present, otherwise the firefighting engineers' own gear. This consumes the unit's attack (TO:AuE p.153 -
     * firefighting is done in place of a weapon attack).
     */
    private void extinguish() {
        if (!canExtinguishSelectedHex()) {
            return;
        }
        // Prefer a real fire extinguisher weapon (coolant trucks, etc.); firefighting engineers use their
        // currently selected weapon, which their FIRE_ENGINEERS specialization routes to the extinguisher path.
        for (WeaponMounted weapon : currentEntity().getWeaponList()) {
            if (weapon.getType().hasFlag(WeaponType.F_EXTINGUISHER) && !weapon.isUsedThisRound()) {
                clientgui.getUnitDisplay().wPan.selectWeapon(weapon);
                break;
            }
        }
        target(new HexTarget(selectedCoords, selectedBoardId, Targetable.TYPE_HEX_EXTINGUISH));
        fire();
    }

    private void updateStrafe() {
        Entity entity = currentEntity();
        setStrafeEnabled((entity != null)
              && entity.isAero()
              && !entity.getPassedThrough().isEmpty()
              && game.hasBoard(entity.getPassedThroughBoardId())
              && game.getBoard(entity.getPassedThroughBoardId()).isGround()
              && !entity.isSpheroid()
              && (entity.getAltitude() <= 3)
              && (entity.getAltitude() > 0)
              && equippedForStrafing(entity));
    }

    /**
     * A fighter squadron carries its weapons as weapon groups, which are not in the individual weapon list, so the
     * groups are checked as well. Without them no squadron could ever strafe.
     */
    private boolean equippedForStrafing(Entity entity) {
        return hasStrafingWeapon(entity.getIndividualWeaponList())
              || hasStrafingWeapon(entity.getWeaponGroupList());
    }

    private boolean hasStrafingWeapon(List<WeaponMounted> weapons) {
        for (WeaponMounted weapon : weapons) {
            WeaponType weaponType = weapon.getType();
            if (weaponType.hasFlag(WeaponType.F_ENERGY) && (weaponType.getAmmoType() == AmmoType.AmmoTypeEnum.NA)) {
                return true;
            }
        }
        return false;
    }

    private void updateActivateSPA() {
        setActivateSPAEnabled(canActivateBloodStalker());
    }

    /**
     * Updates the suicide implants button state based on whether the current entity has the suicide implants ability
     * and can activate it.
     */
    private void updateSuicideImplants() {
        Entity entity = currentEntity();
        if (entity == null) {
            setSuicideImplantsEnabled(false);
            return;
        }

        boolean hasImplants = entity.hasAbility(OptionsConstants.MD_SUICIDE_IMPLANTS);
        boolean isActiveUnit = entity.isActive();
        boolean hasLiveCrew = (entity.getCrew() != null)
              && !entity.getCrew().isDead()
              && !entity.getCrew().isUnconscious();
        boolean isNotTransported = entity.getTransportId() == Entity.NONE;
        boolean isNotLargeCraft = !entity.isLargeCraft();

        boolean canDetonate = hasImplants && isActiveUnit && hasLiveCrew && isNotTransported && isNotLargeCraft;
        setSuicideImplantsEnabled(canDetonate);
    }

    /**
     * Handles the suicide implants button action. Shows a dialog to configure the detonation, then adds the attack
     * action.
     */
    private void doSuicideImplants() {
        Entity entity = currentEntity();
        if (entity == null) {
            return;
        }

        SuicideImplantsDialog dialog = new SuicideImplantsDialog(clientgui.getFrame(), entity);
        if (dialog.showDialog()) {
            int trooperCount = dialog.getTrooperCount();
            attacks.add(new SuicideImplantsAttackAction(entity.getId(), trooperCount));
            ready();
        }
    }

    /**
     * Updates the RHS button state and label based on current entity's RHS status.
     */
    private void updateRHS() {
        Entity entity = currentEntity();
        boolean hasRHS = (entity != null) && entity.hasWorkingRadicalHS() && !entity.hasDamagedRHS();
        setRHSEnabled(hasRHS);

        if (hasRHS) {
            MegaMekButton rhsButton = buttons.get(FiringCommand.FIRE_RHS);
            if (entity.hasActivatedRadicalHS()) {
                rhsButton.setText(Messages.getString("FiringDisplay.fireRHSOn"));
            } else {
                rhsButton.setText(Messages.getString("FiringDisplay.fireRHS"));
            }
        }
    }

    /**
     * Toggles the Radical Heat Sink on or off for the current entity.
     */
    private void doToggleRHS() {
        Entity entity = currentEntity();
        if (entity == null) {
            return;
        }

        // Find the RHS equipment
        for (MiscMounted mounted : entity.getMisc()) {
            if (mounted.getType().hasFlag(MiscType.F_RADICAL_HEATSINK)) {
                String newModeStr = entity.hasActivatedRadicalHS() ? Weapon.MODE_AMS_OFF : Weapon.MODE_AMS_ON;
                int newMode = mounted.setMode(newModeStr);
                clientgui.getClient().sendModeChange(entity.getId(), mounted.getEquipmentNum(), newMode);
                break;
            }
        }

        updateRHS();
    }

    /**
     * Enables or disables one firing button and its menu item.
     *
     * <p>The button may be absent. {@link PointblankShotDisplay} declares its own command set and its own button
     * map, so this map is never filled in for it; it overrides the setters for the buttons it has and inherits the
     * rest, which have no button to enable. Reaching straight into the map threw instead: firing a point-blank shot
     * crashed on the Fire button, because disabling the buttons ran through a command that display does not carry.</p>
     *
     * @param command the button to change
     * @param enabled whether it should be usable
     */
    private void enableFiringButton(FiringCommand command, boolean enabled) {
        if (buttons != null) {
            MegaMekButton button = buttons.get(command);
            if (button != null) {
                button.setEnabled(enabled);
            }
        }
        clientgui.getMenuBar().setEnabled(command.getCmd(), enabled);
    }

    protected void setFireEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_FIRE, enabled);
    }

    /**
     * Returns whether an attack may currently be declared with the selected weapon against the current target. This is
     * the gate the Fire button itself uses; {@link #updateTarget()} recomputes it whenever the target, the selected
     * weapon or the attacker's state changes, and the reason for a refusal is shown as the to-hit text in the unit
     * display.
     * <p>
     * Every other way of firing - the hotkey and the board's right-click menu - must respect this gate. Bypassing it
     * declares attacks the rules forbid, such as a conventional infantry platoon adding a Swarm or Leg Attack after it
     * has already fired its primary weapons, which makes the server reject both attacks.
     *
     * @return {@code true} if firing the selected weapon is currently allowed
     */
    public boolean isFireAllowed() {
        if (buttons == null) {
            return false;
        }
        MegaMekButton fireButton = buttons.get(FiringCommand.FIRE_FIRE);
        return (fireButton != null) && fireButton.isEnabled();
    }

    protected void setTwistEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_TWIST, enabled);
    }

    protected void setSkipEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_SKIP, enabled);
    }

    protected void setFindClubEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_FIND_CLUB, enabled);
    }

    protected void setNextTargetEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_NEXT_TARG, enabled);
    }

    protected void setFlipArmsEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_FLIP_ARMS, enabled);
    }

    @Override
    protected void setFlipMountEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_FLIP_MOUNT, enabled);
    }

    @Override
    protected void setRotateTurretEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_ROTATE_TURRET, enabled);
    }

    @Override
    protected void setRotateRearTurretEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_ROTATE_TURRET_2, enabled);
    }

    @Override
    protected void setRotateTurretLabel(boolean dualTurretTank) {
        buttons.get(FiringCommand.FIRE_ROTATE_TURRET).setText(Messages.getString(
              dualTurretTank ? "FiringDisplay.fireRotateTurretFront" : "FiringDisplay.fireRotateTurret"));
    }

    protected void setSpotEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_SPOT, enabled);
    }

    protected void setSearchlightEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_SEARCHLIGHT, enabled);
    }

    protected void setFireModeEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_MODE, enabled);
    }

    protected void setFireChargeLevelEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_CHARGE, enabled);
    }

    /**
     * Enables the mode button when mode switching is allowed (always true except for LAMs with certain weapons) and the
     * weapon has modes. Disables otherwise.
     *
     * @param m The active weapon
     */
    protected void adaptFireModeEnabled(Mounted<?> m) {
        setFireModeEnabled(m.isModeSwitchable() && m.hasModes());
        updateFireModeTooltip(m);
    }

    /**
     * Refreshes the Mode button tooltip for the selected weapon. Most weapons keep the generic tooltip, but the Fire
     * Extinguisher carried by firefighting engineers gets extra helper text explaining its Firefight/Support modes
     * (TO:AuE p.153), since the choice of which platoon rolls is not otherwise obvious from the button.
     *
     * @param weapon the currently selected weapon
     */
    private void updateFireModeTooltip(Mounted<?> weapon) {
        MegaMekButton modeButton = buttons.get(FiringCommand.FIRE_MODE);
        String tooltip = createToolTip(FiringCommand.FIRE_MODE.getCmd(), "FiringDisplay.",
              FiringCommand.FIRE_MODE.getHotKeyDesc());
        if (weapon.getType().hasFlag(WeaponType.F_EXTINGUISHER)) {
            String helper = Messages.getString("FiringDisplay.fireMode.extinguisher.tooltip");
            if (tooltip.contains("</BODY>")) {
                tooltip = tooltip.replace("</BODY>", "<BR>" + helper + "</BODY>");
            } else {
                tooltip = "<HTML><BODY>" + helper + "</BODY></HTML>";
            }
        }
        modeButton.setToolTipText(tooltip);
    }

    protected void setFireCalledEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_CALLED, enabled);
    }

    protected void setFireClearTurretEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_CLEAR_TURRET, enabled);
    }

    protected void setFireClearWeaponJamEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_CLEAR_WEAPON, enabled);
    }

    protected void setFireExtinguishEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_EXTINGUISH, enabled);
    }

    protected void setStrafeEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_STRAFE, enabled);
    }

    protected void setNextEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_NEXT, enabled);
    }

    protected void setActivateSPAEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_ACTIVATE_SPA, enabled);
    }

    protected void setRHSEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_RHS, enabled);
    }

    protected void setSuicideImplantsEnabled(boolean enabled) {
        enableFiringButton(FiringCommand.FIRE_SUICIDE_IMPLANTS, enabled);
    }

    @Override
    public void clear() {
        if ((target instanceof Entity) && Compute.isGroundToAir(currentEntity(), target)) {
            ((Entity) target).setPlayerPickedPassThrough(currentEntity, null);
        }
        if ((currentEntity() != null) && !currentEntity().isMakingVTOLGroundAttack()) {
            target(null);
        }
        // if we're clearing a "blood stalker" activation from the queue,
        // clear the local entity's blood stalker
        if ((currentEntity() != null) && attacks.stream()
              .anyMatch(item -> item instanceof ActivateBloodStalkerAction)) {
            currentEntity().setBloodStalkerTarget(Entity.NONE);
        }
        clearAttacks();
        clearMarkedHexes();
        if (currentEntity() != null) {
            clientgui.showBoardView(currentEntity().getBoardId());
        }
        refreshAll();
    }

    // board view listener
    @Override
    public void finishedMovingUnits(BoardViewEvent b) {
        // Are we ignoring events?
        if (isIgnoringEvents()) {
            return;
        }

        if (isMyTurn() && (currentEntity() != null)) {
            clientgui.maybeShowUnitDisplay();
            clientgui.centerOnUnit(currentEntity());
        }
    }

    @Override
    public void unitSelected(BoardViewEvent event) {
        if (isIgnoringEvents()) {
            logIgnoredBoardClick("Unit click");
            return;
        }

        Entity entity = game.getEntity(event.getEntityId());
        if (entity != null) {
            if (isMyTurn()) {
                if (clientgui.getClient().getMyTurn().isValidEntity(entity, game)) {
                    selectEntity(entity.getId());
                } else {
                    logUnselectableOwnUnit(entity);
                }
            } else {
                clientgui.maybeShowUnitDisplay();
                clientgui.getUnitDisplay().displayEntity(entity);
                if (entity.isDeployed()) {
                    clientgui.centerOnHex(entity.getBoardLocation());
                }
            }
        }
    }

    @Override
    public void valueChanged(ListSelectionEvent event) {
        if (event.getValueIsAdjusting()) {
            return;
        }
        if ((event.getSource() == clientgui.getUnitDisplay().wPan.weaponList) && game.getPhase().isFiring()) {
            // If we aren't in the firing phase, there's no guarantee that cen is set properly, hence we can't update
            //  target data in weapon display
            updateTarget();
        }
    }

    @Override
    public void removeAllListeners() {
        super.removeAllListeners();
        clientgui.getUnitDisplay().wPan.weaponList.removeListSelectionListener(this);
    }

    /**
     * Have the player select a target from the entities at the given coords.
     *
     * @param pos - the <code>Coords</code> containing targets.
     */
    private @Nullable Targetable chooseTarget(Coords pos, int boardId) {
        boolean friendlyFire = game.getOptions().booleanOption(OptionsConstants.BASE_FRIENDLY_FIRE);
        // Assume that we have *no* choice.
        Targetable choice = null;

        int wn = clientgui.getUnitDisplay().wPan.getSelectedWeaponNum();
        Mounted<?> weapon = currentEntity().getEquipment(wn);

        // Check for weapon/ammo types that should automatically target hexes
        if ((weapon != null) && (weapon.getLinked() != null)
              && (weapon.getLinked().getType() instanceof AmmoType ammoType)) {
            EnumSet<AmmoType.Munitions> munitionType = ammoType.getMunitionType();
            // Mek mortar flares should default to deliver flare
            if ((ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.MEK_MORTAR)
                  && (munitionType.contains(AmmoType.Munitions.M_FLARE))) {
                return new HexTarget(pos, boardId, Targetable.TYPE_FLARE_DELIVER);
                // Certain mek mortar types and LRMs should target hexes
            } else if (((ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.MEK_MORTAR)
                  || (ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.LRM)
                  || (ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.LRM_IMP))
                  && ((munitionType.contains(AmmoType.Munitions.M_AIRBURST))
                  || (munitionType.contains(AmmoType.Munitions.M_SMOKE_WARHEAD)))) {
                return new HexTarget(pos, boardId, Targetable.TYPE_HEX_CLEAR);
            } else if (munitionType.contains(AmmoType.Munitions.M_MINE_CLEARANCE)) {
                return new HexTarget(pos, boardId, Targetable.TYPE_HEX_CLEAR);
            }
        }
        // Get the available choices, depending on friendly fire
        List<Entity> choices = new ArrayList<>(friendlyFire ?
              game.getEntitiesVector(pos, boardId) :
              game.getEnemyEntities(pos, boardId, currentEntity()));
        // Safety first
        choices.removeIf(Objects::isNull);
        // Convert the choices into a List of targets.
        List<Targetable> targets = new ArrayList<>();
        final Player localPlayer = clientgui.getClient().getLocalPlayer();
        for (Entity possibleTarget : choices) {
            boolean isSensorReturn = possibleTarget.isSensorReturn(localPlayer);
            boolean isVisible = possibleTarget.hasSeenEntity(localPlayer);
            boolean isHidden = possibleTarget.isHidden();

            if (!currentEntity().equals(possibleTarget) && !isSensorReturn && isVisible && !isHidden) {
                targets.add(possibleTarget);
            }
        }

        // If there aren't other targets, check for targets flying over pos
        if (targets.isEmpty()) {
            List<Entity> flyovers = ((BoardView) clientgui.boardViews.get(boardId)).getEntitiesFlyingOver(pos);
            for (Entity e : flyovers) {
                if (!targets.contains(e)) {
                    targets.add(e);
                }
            }
        }

        // Is there a building in the hex?
        Board board = game.getBoard(boardId);
        IBuilding bldg = board.getBuildingAt(pos);
        if (bldg != null) {
            targets.add(new BuildingTarget(pos, board, false));
        }

        // If we clicked on a wooded hex with no other targets, clear woods
        if (targets.isEmpty()) {
            Hex hex = board.getHex(pos);
            if (hex.hasVegetation()) {
                targets.add(new HexTarget(pos, boardId, Targetable.TYPE_HEX_CLEAR));
            }
        }

        // Do we have a single choice?
        if (targets.size() == 1) {
            // Return that choice.
            choice = targets.getFirst();
        } else if (targets.size() > 1) {
            // If we have multiple choices, display a selection dialog.
            choice = TargetChoiceDialog.showSingleChoiceDialog(clientgui.getFrame(),
                  "FiringDisplay.ChooseTargetDialog.title",
                  Messages.getString("FiringDisplay.ChooseTargetDialog.message", pos.getBoardNum()),
                  targets, clientgui, currentEntity());
        }

        // Return the chosen unit.
        return choice;
    }

    public Targetable getTarget() {
        return target;
    }

    /**
     * Determines whether the given hex may be added to the current strafing selection. Per the strafing rules
     * (Total Warfare / Tactical Operations), a strafing run covers one to five consecutive hexes that were flown
     * over and that lie in a single straight line. Hexes are selected one at a time, so the player may stop at any
     * count from one to five. The reason for any rejection is logged so playtests can diagnose it from the log.
     *
     * @param newCoords The hex the player clicked to add to the strafing run
     *
     * @return {@code true} if the hex extends a legal 1-to-5 hex straight strafing line, otherwise {@code false}
     */
    private boolean isValidStrafingHex(Coords newCoords) {
        Entity strafingAero = currentEntity();

        if ((strafingAero == null) || !strafingAero.isAero()) {
            logger.debug("[Strafe] Rejecting hex {}: current unit is not an aero", newCoords);
            return false;
        }

        // Can't update strafe hexes after weapons are fired, otherwise we'd
        // have to have a way to update the attacks vector
        if (!attacks.isEmpty()) {
            logger.debug("[Strafe] Rejecting hex {}: weapons already fired this strafing run", newCoords);
            return false;
        }

        // Can only strafe hexes that were flown over
        if (!strafingAero.passedThrough(newCoords)) {
            logger.debug("[Strafe] Rejecting hex {}: not on the flight path", newCoords);
            return false;
        }

        // No further limitations for the first hex of the run
        if (strafingCoords.isEmpty()) {
            return true;
        }

        // A strafing run covers at most five hexes
        if (strafingCoords.size() >= 5) {
            logger.debug("[Strafe] Rejecting hex {}: already at the five-hex maximum", newCoords);
            return false;
        }

        // The same hex cannot be strafed twice in one run
        if (strafingCoords.contains(newCoords)) {
            logger.debug("[Strafe] Rejecting hex {}: hex already selected", newCoords);
            return false;
        }

        // The new hex must be adjacent to an already-selected hex (consecutive)
        boolean isConsecutive = false;
        for (Coords selected : strafingCoords) {
            isConsecutive |= (selected.distance(newCoords) == 1);
        }
        if (!isConsecutive) {
            logger.debug("[Strafe] Rejecting hex {}: not adjacent to the current selection", newCoords);
            return false;
        }

        // All selected hexes plus the new one must lie in a single straight line
        if (!isInStraightLine(newCoords)) {
            logger.debug("[Strafe] Rejecting hex {}: would break the straight line", newCoords);
            return false;
        }

        return true;
    }

    /**
     * Checks that every already-selected strafing hex lies on the straight line formed by the first selected hex
     * and the candidate hex. With fewer than two hexes already selected any single addition is trivially linear.
     *
     * @param newCoords The candidate hex being added to the strafing run
     *
     * @return {@code true} if the resulting set of hexes stays in one straight line, otherwise {@code false}
     */
    private boolean isInStraightLine(Coords newCoords) {
        if (strafingCoords.size() < 2) {
            return true;
        }
        IdealHex newHex = IdealHex.get(newCoords);
        IdealHex start = IdealHex.get(strafingCoords.getFirst());
        for (int index = 1; index < strafingCoords.size(); index++) {
            IdealHex selectedHex = IdealHex.get(strafingCoords.get(index));
            if (!selectedHex.isIntersectedBy(start.cx, start.cy, newHex.cx, newHex.cy)) {
                return false;
            }
        }
        return true;
    }

    private void incrementInternalBombs(WeaponAttackAction waa) {
        updateInternalBombs(waa, 1);
    }

    private void decrementInternalBombs(WeaponAttackAction waa) {
        updateInternalBombs(waa, -1);
    }

    private void updateInternalBombs(WeaponAttackAction waa, int amt) {
        if (currentEntity().isBomber()) {
            if (currentEntity().getEquipment(waa.getWeaponId()).isInternalBomb()) {
                int usedInternalBombs = ((IBomber) currentEntity()).getUsedInternalBombs();
                phaseInternalBombs += amt;
                if (phaseInternalBombs < usedInternalBombs) {
                    phaseInternalBombs = usedInternalBombs;
                }
            }
        }
    }
}
