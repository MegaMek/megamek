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
package megamek.client.bot;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStreamReader;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.ScrollPaneConstants;

import jakarta.annotation.Nullable;
import megamek.client.AbstractClient;
import megamek.client.Client;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.client.bot.princess.CardinalEdge;
import megamek.client.bot.princess.MinefieldDeploymentPlanner;
import megamek.client.ui.clientGUI.ClientGUI;
import megamek.common.ECMInfo;
import megamek.common.Hex;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.ToHitData;
import megamek.common.actions.EntityAction;
import megamek.common.actions.GhostTargetAction;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.board.Board;
import megamek.common.board.BoardLocation;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.compute.ComputeECM;
import megamek.common.enums.GamePhase;
import megamek.common.enums.MoveStepType;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.AmmoType.AmmoTypeEnum;
import megamek.common.equipment.AmmoType.Munitions;
import megamek.common.equipment.Minefield;
import megamek.common.equipment.MiscMounted;
import megamek.common.equipment.Mounted;
import megamek.common.equipment.WeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.event.GameCFREvent;
import megamek.common.event.GameListenerAdapter;
import megamek.common.event.GamePhaseChangeEvent;
import megamek.common.event.GameReportEvent;
import megamek.common.event.GameTurnChangeEvent;
import megamek.common.event.entity.GameEntityChangeEvent;
import megamek.common.event.entity.GameEntityNewEvent;
import megamek.common.event.player.GamePlayerChatEvent;
import megamek.common.game.Game;
import megamek.common.game.InitiativeRoll;
import megamek.common.moves.MovePath;
import megamek.common.moves.MoveStep;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.InvalidPacketDataException;
import megamek.common.net.packets.Packet;
import megamek.common.pathfinder.BoardClusterTracker;
import megamek.common.preference.PreferenceManager;
import megamek.common.rolls.TargetRoll;
import megamek.common.turns.SpecificEntityTurn;
import megamek.common.units.*;
import megamek.common.util.BoardUtilities;
import megamek.common.util.StringUtil;
import megamek.logging.MMLogger;

public abstract class BotClient extends Client {
    private final static MMLogger LOGGER = MMLogger.create(BotClient.class);
    /**
     * Traces each step a bot takes before it clicks Done on the end-of-round and initiative reports. Named outside
     * {@code megamek.client.bot} so the lines reach megamek.log under both the MegaMek and the MekHQ logging setup;
     * MekHQ only lets errors through from the bot package.
     */
    private static final MMLogger DONE_LEDGER_LOGGER = MMLogger.create("megamek.feature.BotDoneLedger");

    public static final int BOT_TURN_RETRY_COUNT = 3;

    /**
     * Which AI implementation this bot is. Reported to the server alongside the bot's settings so a savegame
     * remembers what kind of bot held each seat, and shown by the bot config dialog so it tells the truth
     * about a running bot instead of assuming Princess. Subclasses that are their own AI type override this.
     *
     * @return this bot's {@link AIType}
     */
    public AIType getAIType() {
        return AIType.PRINCESS;
    }

    /**
     * Builds the chat line this bot says when it joins the lobby. It names the bot's AI type, so a player who
     * switches a bot between Princess and CASPAR can see which one actually started.
     *
     * @return the localised lobby greeting, for example "Hi, I'm a CASPAR bot client!"
     */
    String getLoungeGreeting() {
        String aiTypeName = Messages.getString("BotClient.aiType." + getAIType().name());
        return Messages.getString("BotClient.Hi", aiTypeName);
    }

    private List<Entity> currentTurnEnemyEntities;
    private List<Entity> currentTurnFriendlyEntities;

    // a frame, to show stuff in
    public JFrame frame;

    /**
     * Keeps track of whether this client has started to calculate a turn this phase.
     */
    /**
     * The turn index this bot last spawned a calculation for in the current phase, or -1. Replaces
     * the old once-per-phase flag: the point is to suppress duplicate spawns for the SAME pending
     * turn (in simultaneous phases every player's turn-end fires a turn-change event at everyone),
     * never to suppress a genuinely new turn of ours.
     */
    int lastCalculatedTurnIndex = -1;
    int calculatedTurnsThisPhase = 0;

    /**
     * The unit this bot last sent a move or attack for, and the turn index it was sent on, so a refusal can be traced.
     * Written on the calc thread and read on the turn-change listener thread.
     */
    private volatile int lastActedEntityId = Entity.NONE;
    private volatile int lastActedTurnIndex = -1;

    /**
     * Units whose move or attack the server refused this phase. The bot leaves them out when it picks a unit, so a
     * restarted turn cannot pick the same refused unit again, and each unit can restart a turn at most once. Changed on the turn-change listener thread and read on the calc thread.
     */
    private final Set<Integer> refusedEntityIds = ConcurrentHashMap.newKeySet();

    /** Test seam for the spawn decision: would a turn-change event at this turn index spawn a calc? */
    boolean shouldSpawnForTest(int turnIndex) {
        return turnIndex != lastCalculatedTurnIndex;
    }

    /**
     * Whether a turn-change event is the server handing back a turn it refused. The server resends the same turn
     * index, naming this bot as the previous player, when it rejects the bot's move or attack. Only a move or attack
     * this bot sent on that same turn index counts, and only once per unit, so a unit that keeps being refused cannot
     * loop.
     *
     * @param turnIndex         the turn index of the event
     * @param previousPlayerId  the previous player id the event carries
     * @param simultaneousPhase whether the current phase is simultaneous, where duplicate events are normal
     *
     * @return {@code true} when the bot should start this turn over
     */
    boolean isRefusedTurnRestart(int turnIndex, int previousPlayerId, boolean simultaneousPhase) {
        return (turnIndex == lastCalculatedTurnIndex)
              && !simultaneousPhase
              && (previousPlayerId == localPlayerNumber)
              && (lastActedTurnIndex == turnIndex)
              && (lastActedEntityId != Entity.NONE)
              && !refusedEntityIds.contains(lastActedEntityId);
    }

    /**
     * Records the refused unit and clears the turn dedupe, so the next spawn check calculates this turn again.
     */
    void startRefusedTurnOver() {
        refusedEntityIds.add(lastActedEntityId);
        LOGGER.warn("[TurnRestart] {}: the server refused the move or attack for entity ID {} on turn {}; "
                    + "starting the turn over without it",
              getName(), lastActedEntityId, lastActedTurnIndex);
        lastCalculatedTurnIndex = -1;
    }

    /**
     * @param entity the unit to check
     *
     * @return {@code true} if the server refused a move or attack for this unit earlier in this phase
     */
    public boolean isRefusedThisPhase(@Nullable Entity entity) {
        return (entity != null) && refusedEntityIds.contains(entity.getId());
    }

    @Override
    public void moveEntity(int id, MovePath md) {
        int turnIndex = game.getTurnIndex();
        lastActedEntityId = id;
        lastActedTurnIndex = turnIndex;
        recordWalkOnDeployment(id, md);
        super.moveEntity(id, md, response -> {
            if (response.command() == PacketCommand.PACKET_FAILURE) {
                LOGGER.warn("[TurnRestart] {}: server rejected movement for entity ID {} on turn {}: {}",
                      getName(), id, turnIndex, response.getObject(1));
            }
        });
    }

    /**
     * Records the attack like a move, so an attack the server refuses starts the turn over instead of leaving the bot
     * waiting on a turn it thinks it has already taken (issue #9811).
     */
    @Override
    public void sendAttackData(int entityId, Vector<EntityAction> attacks) {
        lastActedEntityId = entityId;
        lastActedTurnIndex = game.getTurnIndex();
        super.sendAttackData(entityId, attacks);
    }

    /**
     * Records a move that deploys its unit, the same as a deployment sent in the deployment phase, so a walk-on the
     * server refuses is tried again on another hex. A move without a {@code DEPLOY} step is not recorded.
     *
     * @param entityId the ID of the unit being moved
     * @param movePath the path about to be sent; may be {@code null}
     */
    private void recordWalkOnDeployment(int entityId, @Nullable MovePath movePath) {
        if (movePath == null) {
            return;
        }
        for (MoveStep step : movePath.getStepVector()) {
            if ((step.getType() == MoveStepType.DEPLOY) && (step.getPosition() != null)) {
                refusedDeploymentTracker.recordSentDeployment(entityId, step.getPosition(), step.getBoardId(),
                      game.getTurnIndex());
                return;
            }
        }
    }

    /** The deployment this bot last sent and the hexes the server has refused this phase. */
    private final RefusedDeploymentTracker refusedDeploymentTracker = new RefusedDeploymentTracker();

    @Override
    public void deploy(int id, Coords coords, int boardId, int nFacing, int elevation, List<Entity> loadedUnits,
          boolean assaultDrop) {
        refusedDeploymentTracker.recordSentDeployment(id, coords, boardId, game.getTurnIndex());
        super.deploy(id, coords, boardId, nFacing, elevation, loadedUnits, assaultDrop);
    }

    /**
     * Whether a turn-change event is the server handing back a turn because it refused this bot's deployment. The
     * server resends the same turn index, naming this bot as the previous player. A unit the server did deploy is
     * never a refusal, whatever the event looks like.
     *
     * @param turnIndex         the turn index of the event
     * @param previousPlayerId  the previous player id the event carries
     * @param simultaneousPhase whether the current phase is simultaneous, where duplicate events are normal
     *
     * @return {@code true} when the bot should deploy the refused unit again on another hex
     */
    boolean isRefusedDeploymentRestart(int turnIndex, int previousPlayerId, boolean simultaneousPhase) {
        boolean isSameTurnHandedBack = (turnIndex == lastCalculatedTurnIndex)
              && !simultaneousPhase
              && (previousPlayerId == localPlayerNumber);
        if (!isSameTurnHandedBack || !refusedDeploymentTracker.isRetryableRefusal(turnIndex)) {
            return false;
        }
        Entity sentUnit = game.getEntity(refusedDeploymentTracker.getLastSentEntityId());
        return (sentUnit != null) && !sentUnit.isDeployed();
    }

    /**
     * Rules out the refused hex and clears the turn dedupe, so the next spawn check calculates this turn again.
     */
    void startRefusedDeploymentOver() {
        refusedDeploymentTracker.markLastDeploymentRefused(getName());
        lastCalculatedTurnIndex = -1;
    }

    // Let bots remember whether they've rerolled an initiative roll this round
    protected boolean rerolledInitiative = false;

    /**
     * Tractors this bot has already asked the server to build a train for. Lobby updates arrive one unit at a time,
     * so without this a batch of units would send the same build request several times over before the first reply
     * came back. Cleared when the lobby is left.
     */
    /** The trailer list last requested for each tractor, so an unchanged plan is not asked for twice. */
    private final Map<Integer, List<Integer>> requestedTrains = new HashMap<>();

    /**
     * Switches this bot's heat-generating equipment on and off to suit each unit's heat. Held on
     * {@link BotClient} so every bot implementation gets it, Princess and CASPAR alike.
     */
    private final BotHeatEquipmentManager heatEquipmentManager = new BotHeatEquipmentManager(this);

    /**
     * The bot's personality/configuration state. Held on {@link BotClient} because it is generic bot-personality state
     * (sliders, targeting, retreat edges) shared by every bot implementation, not specific to any one AI. Initialized
     * to a default so it is never {@code null}: subclasses normally replace it via
     * {@link #setBehaviorSettings(BehaviorSettings)} during construction, but the default preserves the non-null
     * contract that {@link #getBehaviorSettings()} callers rely on even if a subclass does not.
     */
    protected BehaviorSettings behaviorSettings = new BehaviorSettings();

    /**
     * Store a reference to the ClientGUI for the client who created this bot. This is used to ensure keep the ClientGUI
     * synchronized with changes to this BotClient (particularly the bot's name).
     */
    private ClientGUI clientGUI = null;

    public class CalculateBotTurn implements Runnable {
        @Override
        public void run() {
            // Lifecycle bracket plus a Throwable net: a calc thread that dies uncaught leaves the
            // server waiting on a move forever, with nothing in any log. Both freeze investigations
            // needed exactly these lines.
            LOGGER.info("{}: calc thread started for phase {}, turnIndex {}",
                  getName(), getGame().getPhase(), game.getTurnIndex());
            try {
                calculateMyTurn();
                flushConn();
                LOGGER.info("{}: calc thread finished for phase {}, turnIndex {}",
                      getName(), getGame().getPhase(), game.getTurnIndex());
            } catch (Throwable t) {
                LOGGER.error(t, getName() + ": calc thread DIED for phase " + getGame().getPhase()
                      + ", turnIndex " + game.getTurnIndex()
                      + " - the server is now waiting on a move this bot will never send");
            }
        }
    }

    public BotClient(String playerName, String host, int port) {
        super(playerName, host, port);

        boardClusterTracker = new BoardClusterTracker();

        game.addGameListener(new GameListenerAdapter() {

            @Override
            public void gamePlayerChat(GamePlayerChatEvent e) {
                processChat(e);
                flushConn();
            }

            @Override
            public void gameTurnChange(GameTurnChangeEvent e) {
                // In simultaneous phases every player's turn-end fires a turn-change event at every
                // client, so the same pending turn can arrive several times. Suppress duplicates by
                // turn INDEX, never by a once-per-phase flag: the old ignoreSimTurn guard skipped any
                // turn that arrived after another player's event once this bot had calculated once,
                // which silently dropped every second-and-later turn of a multi-unit bot - caught
                // verbatim by this very log line ("myTurn true ... -> skipping") after ~50 corrupted
                // benchmark games. A turn the server says is ours is ours.
                boolean myTurn = isMyTurn();
                // The one exception: the server refused our move and handed the same turn back. A walk-on is both a
                // move and a deployment; it is tried on other hexes first and only left out once those run out
                boolean isSimultaneous = getGame().getPhase().isSimultaneous(getGame());
                if (myTurn && isRefusedDeploymentRestart(game.getTurnIndex(), e.getPreviousPlayerId(),
                      isSimultaneous)) {
                    startRefusedDeploymentOver();
                } else if (myTurn && isRefusedTurnRestart(game.getTurnIndex(), e.getPreviousPlayerId(),
                      isSimultaneous)) {
                    startRefusedTurnOver();
                }
                boolean alreadySpawnedForThisTurn = (game.getTurnIndex() == lastCalculatedTurnIndex);
                LOGGER.info("{}: turn change - phase {}, turnIndex {}, prevPlayer {}, me {}, "
                            + "myTurn {}, alreadySpawnedForThisTurn {} -> {}",
                      getName(), getGame().getPhase(), game.getTurnIndex(), e.getPreviousPlayerId(),
                      localPlayerNumber, myTurn, alreadySpawnedForThisTurn,
                      myTurn && !alreadySpawnedForThisTurn ? "SPAWNING calc thread" : "skipping");

                if (myTurn && !alreadySpawnedForThisTurn) {
                    lastCalculatedTurnIndex = game.getTurnIndex();
                    // Run bot's turn processing in a separate thread.
                    // So calling thread is free to process the other actions.
                    Thread worker = new Thread(new CalculateBotTurn(),
                          getName() + " Turn " + game.getTurnIndex() + " Calc Thread");
                    worker.start();
                    calculatedTurnsThisPhase++;
                }

                // unloading "stranded" units happens as part of a game turn change, so that's
                // where we do it.
                if (canUnloadStranded()) {
                    sendUnloadStranded(getStrandedEntities());
                }
            }

            @Override
            public void gameEntityNew(GameEntityNewEvent e) {
                connectOwnTrains();
            }

            @Override
            public void gameEntityChange(GameEntityChangeEvent e) {
                connectOwnTrains();
            }

            @Override
            public void gamePhaseChange(GamePhaseChangeEvent e) {
                LOGGER.info("{}: phase change {} -> {}, resetting lastCalculatedTurnIndex (was {})",
                      getName(), e.getOldPhase(), e.getNewPhase(), lastCalculatedTurnIndex);
                lastCalculatedTurnIndex = -1;
                refusedEntityIds.clear();
                lastActedEntityId = Entity.NONE;
                lastActedTurnIndex = -1;
                refusedDeploymentTracker.reset();
                rerolledInitiative = false;
                if (!getGame().getPhase().isLounge()) {
                    requestedTrains.clear();
                }
                if (e.getOldPhase().isSimultaneous(getGame())) {
                    LOGGER.info("{}: Calculated {} / {} turns for phase {}",
                          getName(),
                          calculatedTurnsThisPhase,
                          getGame().getEntitiesOwnedBy(getLocalPlayer()),
                          e.getOldPhase());
                }
                calculatedTurnsThisPhase = 0;
            }

            @Override
            public void gameReport(GameReportEvent e) {
                if (game.getPhase().isInitiativeReport()) {
                    // Opponent has used tactical genius, must press
                    // "Done" again to advance past initiative report.
                    sendDone(true);
                    flushConn();
                }
            }

            @Override
            public void gameClientFeedbackRequest(GameCFREvent evt) {
                WeaponAttackAction waa;

                switch (evt.getCFRType()) {
                    case CFR_DOMINO_EFFECT:
                        // This will always send a "no action" response.
                        // In effect, it works the way it did before. However..
                        // TODO: Bots should figure out how to step out of a domino effect
                        sendDominoCFRResponse(null);
                        break;
                    case CFR_AMS_ASSIGN:
                        // Picks the WAA with the highest expected damage,
                        // essentially same as if the auto_ams option was on
                        waa = Compute.getHighestExpectedDamage(game, evt.getWAAs(), true);

                        // If AMS can make multiple attacks
                        WeaponAttackAction secondWaa = null;
                        if (Game.rulesManager.getRulesEquipment().getAMSMultiShot()) {
                            secondWaa = Compute.getSecondHighestExpectedDamage(game, evt.getWAAs(), true);
                        }

                        // Adjusting for new response.
                        int numInts = 1;
                        if (secondWaa != null) {
                            numInts = 2;
                        }
                        int[] indexes = new int[numInts];
                        indexes[0] = evt.getWAAs().indexOf(waa);
                        if (numInts == 2) {
                            indexes[1] = evt.getWAAs().indexOf(secondWaa);
                        }

                        sendAMSAssignCFRResponse(indexes);
                        break;
                    case CFR_APDS_ASSIGN:
                        // Picks the WAA with the highest expected damage,
                        // essentially same as if the auto_ams option was on
                        waa = Compute.getHighestExpectedDamage(game, evt.getWAAs(), true);
                        sendAPDSAssignCFRResponse(evt.getWAAs().indexOf(waa));
                        break;
                    case CFR_HIDDEN_PBS:
                        try {
                            Vector<EntityAction> pointBlankShots = calculatePointBlankShot(evt.getEntityId(),
                                  evt.getTargetId());

                            if (pointBlankShots.isEmpty()) {
                                sendHiddenPBSCFRResponse(null);
                            } else {
                                // we send two packets because the server will ignore the first one
                                sendHiddenPBSCFRResponse(new Vector<>());
                                sendHiddenPBSCFRResponse(pointBlankShots);
                            }
                        } catch (Exception ex) {
                            // if we screw up, don't keep everyone else waiting
                            sendHiddenPBSCFRResponse(null);
                            throw ex;
                        }
                        break;
                    case CFR_TAG_TARGET:
                        sendTAGTargetCFRResponse(pickTagTarget(evt));
                        break;
                    default:
                        break;
                }
            }
        });
    }

    @Override
    public boolean isBot() {
        return true;
    }

    BotConfiguration config = new BotConfiguration();

    protected BoardClusterTracker boardClusterTracker;

    public abstract void initialize();

    protected abstract void processChat(GamePlayerChatEvent ge);

    protected abstract void initMovement();

    protected abstract void initFiring();

    /**
     * Determines which entity should be moved next and then calls to {@link #continueMovementFor(Entity)} with that
     * entity.
     *
     * @return The calculated move path.
     *
     * @throws NullPointerException if no entity can be found to move.
     */
    protected abstract MovePath calculateMoveTurn();

    protected abstract void calculateFiringTurn();

    protected abstract void calculateDeployment() throws Exception;

    /**
     * @return this bot's current behavior settings (personality/configuration state)
     */
    public BehaviorSettings getBehaviorSettings() {
        return behaviorSettings;
    }

    /**
     * Applies the given behavior settings to this bot. Implementations decide how the settings take effect (for
     * example, re-initializing scorers or notifying the server) and are responsible for storing them in
     * {@link #behaviorSettings}.
     *
     * @param behaviorSettings the new behavior settings to apply
     */
    public abstract void setBehaviorSettings(BehaviorSettings behaviorSettings);

    protected void initTargeting() {
    }

    /**
     * Calculates the targeting/off board turn This includes firing TAG and non-direct-fire artillery Does nothing in
     * this implementation.
     */
    protected void calculateTargetingOffBoardTurn() {
        sendAttackData(game.getFirstEntityNum(getMyTurn()), new Vector<>(0));
        sendDone(true);
    }

    /**
     * Calculates the pre phase turn. In Standard ghost target mode during PRE_FIRING, assigns ghost targets for any
     * qualifying equipment. Otherwise just ends the turn.
     */
    protected void calculatePrePhaseTurn() {
        int entityId = game.getFirstEntityNum(getMyTurn());
        Entity entity = game.getEntity(entityId);

        // Assign ghost targets in Standard mode during PRE_FIRING
        if ((entity != null) && game.getPhase().isPreFiring()
              && game.usesStandardGhostTargetMode()) {
            assignBotGhostTargets(entity);
        }

        sendPrePhaseData(entityId);
        sendDone(true);
    }

    /**
     * Simple bot heuristic for ghost target assignment in Standard mode. For each ghost-target-capable equipment: jam
     * the nearest enemy within range, or protect self if no enemies are in range.
     */
    private void assignBotGhostTargets(Entity source) {
        if (source.getPosition() == null) {
            return;
        }

        for (MiscMounted m : source.getMisc()) {
            if (!source.isGhostTargetCapable(m)) {
                continue;
            }

            int equipId = source.getEquipmentNum(m);
            assignBotGhostTargetForEquipment(source, equipId);
        }

        // Mek Cockpit Command Console (cockpit type, not misc equipment)
        if ((source instanceof Mek mek)
              && (mek.getCockpitType() == Mek.COCKPIT_COMMAND_CONSOLE
              || mek.getCockpitType() == Mek.COCKPIT_SUPERHEAVY_COMMAND_CONSOLE
              || mek.getCockpitType() == Mek.COCKPIT_SMALL_COMMAND_CONSOLE)) {
            assignBotGhostTargetForEquipment(source, GhostTargetAction.CCC_EQUIPMENT_ID);
        }
    }

    /**
     * Assigns a single ghost target for the given equipment on the source entity. Jams the nearest enemy within 6
     * hexes, or protects self if none in range.
     */
    private void assignBotGhostTargetForEquipment(Entity source, int equipId) {
        Entity bestTarget = null;
        int bestDistance = Integer.MAX_VALUE;

        for (Entity enemy : game.inGameTWEntities()) {
            if (!enemy.isEnemyOf(source) || !enemy.isDeployed() || enemy.isDestroyed()
                  || (enemy.getPosition() == null) || enemy.isConventionalInfantry()) {
                continue;
            }
            int dist = source.getPosition().distance(enemy.getPosition());
            if ((dist <= 6) && (dist < bestDistance)) {
                bestDistance = dist;
                bestTarget = enemy;
            }
        }

        sendGhostTargetAction(source.getId(), equipId, Objects.requireNonNullElse(bestTarget, source).getId());
    }

    @Nullable
    protected abstract PhysicalOption calculatePhysicalTurn();

    /**
     * Calculate what to do during the PRE_END_DECLARATIONS phase: the bot's infantry vs. infantry declarations, one
     * per building it has a stake in.
     */
    protected abstract void calculatePreEndDeclarationsTurn();

    protected Vector<EntityAction> calculatePointBlankShot(int firingEntityID, int targetID) {
        return new Vector<>();
    }

    protected int pickTagTarget(GameCFREvent evt) {
        return 0;
    }

    /**
     * Calculates the full {@link MovePath} for the given {@link Entity}.
     *
     * @param entity The entity who is to move.
     *
     * @return The calculated move path.
     *
     * @throws NullPointerException if entity is NULL.
     */
    protected abstract MovePath continueMovementFor(Entity entity);

    /**
     * Called once a move has been chosen for this turn, whichever way it was chosen (the bot's own pick of which unit
     * to move, a turn that names the unit, forced individual movement, or a bot's own take-off or landing path), and
     * before it is sent. Does nothing here; a bot that remembers its moves overrides it.
     *
     * @param path the chosen move, or {@code null} when none was found
     */
    protected void onMovePathChosen(@Nullable MovePath path) {}

    protected abstract Vector<BoardLocation> calculateArtyAutoHitHexes();

    protected abstract void checkMorale();

    @Override
    protected boolean keepGameLog() {
        return false;
    }

    /**
     * Helper function that determines which of this bot's entities are stranded inside immobilized transports.
     *
     * @return Array of entity IDs.
     */
    public int[] getStrandedEntities() {
        List<Integer> entitiesToUnload = new ArrayList<>();

        // Basically, we loop through all entities owned by the current player
        // And if the entity happens to be in a disabled transport, then we unload it
        // unless doing so would kill it or be illegal due to stacking violation
        for (Entity currentEntity : getGame().getPlayerEntities(getLocalPlayer(), true)) {
            Entity transport = currentEntity.getTransportId() != Entity.NONE ?
                  getGame().getEntity(currentEntity.getTransportId()) :
                  null;

            if (transport != null && transport.isPermanentlyImmobilized(true)) {
                boolean stackingViolation = Compute.stackingViolation(game,
                            currentEntity.getId(),
                            transport.getPosition(),
                                                                      currentEntity.climbMode()) != null;
                boolean unloadFatal = currentEntity.isBoardProhibited(getGame().getBoard(transport)) ||
                      currentEntity.isLocationProhibited(transport.getPosition()) ||
                      currentEntity.isLocationDeadly(transport.getPosition());

                if (!stackingViolation && !unloadFatal) {
                    entitiesToUnload.add(currentEntity.getId());
                }
            }
        }

        int[] entityIDs = new int[entitiesToUnload.size()];
        for (int x = 0; x < entitiesToUnload.size(); x++) {
            entityIDs[x] = entitiesToUnload.get(x);
        }

        return entityIDs;
    }

    public List<Entity> getEntitiesOwned() {
        ArrayList<Entity> result = new ArrayList<>();
        for (Entity entity : game.getEntitiesVector()) {
            if (entity.getOwner().equals(getLocalPlayer()) && (entity.getPosition() != null) && !entity.isOffBoard()) {
                result.add(entity);
            }
        }
        return result;
    }

    protected Entity getArbitraryEntity() {
        for (Entity entity : game.getEntitiesVector()) {
            if (entity.getOwner().equals(getLocalPlayer())) {
                return entity;
            }
        }

        return null;
    }

    /**
     * Lazy-loaded list of enemy entities that we should consider firing at. Only good for the current entity turn
     * calculation, as this list can change between individual entity turns.
     */
    public List<Entity> getEnemyEntities() {
        if (currentTurnEnemyEntities == null) {
            currentTurnEnemyEntities = new ArrayList<>();
            for (Entity entity : game.getEntitiesVector()) {
                if (entity.getOwner().isEnemyOf(getLocalPlayer()) &&
                      (entity.getPosition() != null) &&
                      !entity.isOffBoard() &&
                      (entity.getCrew() != null) &&
                      !entity.getCrew().isDead() &&
                      !entity.isAbandoned() &&
                      !entity.isHidden()) {
                    currentTurnEnemyEntities.add(entity);
                }
            }
        }

        return currentTurnEnemyEntities;
    }

    /**
     * Lazy-loaded list of friendly entities. Only good for the current entity turn calculation, as this list can change
     * between individual entity turns.
     */
    public List<Entity> getFriendEntities() {
        if (currentTurnFriendlyEntities == null) {
            currentTurnFriendlyEntities = new ArrayList<>();
            for (Entity entity : game.getEntitiesVector()) {
                if (!entity.getOwner().isEnemyOf(getLocalPlayer()) &&
                      (entity.getPosition() != null) &&
                      !entity.isOffBoard()) {
                    currentTurnFriendlyEntities.add(entity);
                }
            }
        }

        return currentTurnFriendlyEntities;
    }

    /**
     * Hitches up any trailers this bot owns that are not part of a train yet.
     * <p>
     * A bot cannot use the lobby's "Connect as Train" action, so a trailer handed to one would otherwise sit there
     * with no engine and no tractor, unable to move for the whole game. Runs whenever the lobby tells us a unit was
     * added or changed, so it does not matter how the units arrived: assigned one at a time, assigned as a force, or
     * loaded from a file straight onto this bot.
     * </p>
     * <p>
     * The request sent is the same one a human client sends, so the server validates it exactly as it would a
     * player's, and a train that cannot legally be built is refused rather than half-applied.
     * </p>
     */
    /**
     * Decides whether a planned train still needs to be requested, and records it when it does.
     * <p>
     * The server's reply to a build request arrives as another lobby update, which asks for the plans again, so
     * repeating an identical request would loop. The guard is the trailer list rather than the tractor id: a tractor
     * handed more trailers after its first request produces a different list, so it is asked again with the longer
     * plan instead of being suppressed for the rest of the lobby.
     * </p>
     *
     * @param requestedTrains  the trailer list last requested for each tractor, updated in place
     * @param tractorId        the tractor heading the planned train
     * @param plannedTrailers  the trailers to hitch behind it, in order
     *
     * @return {@code true} when this plan has not been requested yet and the caller should send it
     */
    static boolean recordTrainRequest(Map<Integer, List<Integer>> requestedTrains, int tractorId,
          List<Integer> plannedTrailers) {
        if (plannedTrailers.equals(requestedTrains.get(tractorId))) {
            return false;
        }
        requestedTrains.put(tractorId, List.copyOf(plannedTrailers));
        return true;
    }

    protected void connectOwnTrains() {
        if (!getGame().getPhase().isLounge()) {
            return;
        }

        Map<Integer, List<Integer>> plannedTrains = BotTrainPlanner.planTrains(getGame(), localPlayerNumber);

        for (Map.Entry<Integer, List<Integer>> plannedTrain : plannedTrains.entrySet()) {
            if (!recordTrainRequest(requestedTrains, plannedTrain.getKey(), plannedTrain.getValue())) {
                continue;
            }

            Entity tractor = getGame().getEntity(plannedTrain.getKey());
            LOGGER.info("[Train] {} connecting {} + {} trailer(s)",
                  getName(),
                  (tractor == null) ? plannedTrain.getKey() : tractor.getDisplayName(),
                  plannedTrain.getValue().size());
            sendBuildTrain(plannedTrain.getKey(), plannedTrain.getValue());
        }
    }

    // TODO: move initMovement to be called on phase end
    @Override
    public void changePhase(GamePhase phase) {
        super.changePhase(phase);

        try {
            switch (phase) {
                case LOUNGE:
                    sendChat(getLoungeGreeting());
                    break;
                case DEPLOYMENT:
                    initialize();
                    break;
                case MOVEMENT:
                    // A bot never dismisses itself from a running game. There used to be two exit
                    // rules here and both caused real harm: leaving when the bot had no units broke
                    // salvage for every bot but the last, and leaving when the bot owned everything
                    // visible ("no enemies left") hung the game whenever the last enemy was merely
                    // off the board - an aerospace fighter that flies off returns some rounds later,
                    // but the count could not see it, so the bot quit mid-game and the server waited
                    // forever on its units. The victory check ends finished games; the VICTORY phase
                    // below is where a bot says goodbye.
                    if (Compute.randomInt(4) == 1) {
                        String message = getRandomBotMessage();
                        if (message != null) {
                            sendChat(message);
                        }
                    }
                    initMovement();
                    break;
                case FIRING:
                    postMovementProcessing();
                    initFiring();
                    break;
                case TARGETING:
                    initTargeting();
                    break;
                case END_REPORT:
                    // Switch heat-generating equipment on or off to suit each unit's heat: stealth armor,
                    // the other three concealment systems, Nova CEWS and the radical heat sink. The end
                    // phase is the right moment because the turn's heat has been resolved by then, so
                    // each unit is being judged on the heat it actually finished the turn carrying.
                    DONE_LEDGER_LOGGER.info("[DoneLedger] {}: {} heat equipment - start", getName(), phase);
                    heatEquipmentManager.manageOwnedUnits();
                    DONE_LEDGER_LOGGER.info("[DoneLedger] {}: {} heat equipment - finished", getName(), phase);
                    DONE_LEDGER_LOGGER.info("[DoneLedger] {}: {} end of turn processing - start", getName(), phase);
                    endOfTurnProcessing();
                    DONE_LEDGER_LOGGER.info("[DoneLedger] {}: {} end of turn processing - finished", getName(),
                          phase);
                    // intentional fallthrough: all reports must click "done", otherwise the game
                    // never moves on.
                case INITIATIVE_REPORT:
                    // Let bots use Tactical Genius. END_REPORT falls through to here, but the server only accepts a
                    // reroll in the Initiative Report phase, so only decide then.
                    DONE_LEDGER_LOGGER.info("[DoneLedger] {}: {} initiative reroll decision - start", getName(),
                          phase);
                    boolean rerollInitiative = phase.isInitiativeReport() && decideToRerollInitiative();
                    DONE_LEDGER_LOGGER.info("[DoneLedger] {}: {} initiative reroll decision - finished, reroll={}",
                          getName(), phase, rerollInitiative);
                    if (rerollInitiative) {
                        rerolledInitiative = true;
                        sendRerollInitiativeRequest();
                    }
                    DONE_LEDGER_LOGGER.info("[DoneLedger] {}: sending done for {}", getName(), phase);
                    sendDone(true);
                    DONE_LEDGER_LOGGER.info("[DoneLedger] {}: done sent for {}", getName(), phase);
                    break;
                case TARGETING_REPORT:
                case MOVEMENT_REPORT:
                case OFFBOARD_REPORT:
                case FIRING_REPORT:
                case PHYSICAL_REPORT:
                    // Sender half of the done ledger (server logs the receive): if a hang shows the
                    // server waiting on this bot and this line IS present, the ack was lost in
                    // flight; if the line is absent, changePhase never ran for the phase.
                    LOGGER.info("[DoneLedger] {}: sending done for {}", getName(), phase);
                    sendDone(true);
                    break;
                case VICTORY:
                    runEndGame();
                    // Signal done before disconnecting so the server's readiness check never has to wait on this
                    // bot's socket closing, and skip the farewell chat so the disconnect does not race a chat
                    // rebroadcast on other connection threads - the lock-contention/deadlock class from issue #8889
                    // (see also mekhq#8240). Both Princess and CASPAR inherit this.
                    sendDone(true);
                    die();
                    break;
                default:
                    break;
            }
        } catch (Throwable t) {
            LOGGER.error(t, "changePhase");
            DONE_LEDGER_LOGGER.error("[DoneLedger] {}: changePhase for {} threw: {}", getName(),
                  phase, t.toString());
        }
    }

    protected abstract void postMovementProcessing();

    private void runEndGame() {
        // Make a list of the player's living units.
        ArrayList<Entity> living = game.getPlayerEntities(getLocalPlayer(), false);

        // Be sure to include all units that have retreated.
        for (Enumeration<Entity> iter = game.getRetreatedEntities(); iter.hasMoreElements(); ) {
            Entity ent = iter.nextElement();
            if (ent.getOwnerId() == getLocalPlayer().getId()) {
                living.add(ent);
            }
        }

        if (living.isEmpty()) {
            return;
        }

        String sLogDir = PreferenceManager.getClientPreferences().getLogDirectory();
        File logDir = new File(sLogDir);
        if (!logDir.exists()) {
            // noinspection ResultOfMethodCallIgnored
            logDir.mkdir();
        }
        String fileName = "Bot_" + getLocalPlayer().getName() + ".mul";
        if (PreferenceManager.getClientPreferences().stampFilenames()) {
            fileName = StringUtil.addDateTimeStamp(fileName);
        }
        File unitFile = new File(sLogDir + File.separator + fileName);
        try {
            // Save the entities to the file.
            EntityListFile.saveTo(unitFile, living);
        } catch (Exception ex) {
            LOGGER.error(ex, "runEndGame");
            doAlertDialog(Messages.getString("ClientGUI.errorSavingFile"), ex.getMessage());
        }
    }

    private Entity getRandomUnmovedEntity() {
        List<Entity> owned = getEntitiesOwned();
        List<Entity> unMoved = new ArrayList<>();
        for (Entity e : owned) {
            if (e.isSelectableThisTurn()) {
                unMoved.add(e);
            }
        }
        return unMoved.get(Compute.randomInt(unMoved.size()));
    }

    /**
     * Calculate what to do on my turn. Has a retry mechanism for when the turn calculation fails due to concurrency
     * issues
     */
    private synchronized void calculateMyTurn() {
        int retryCount = 0;
        boolean success = false;

        while ((retryCount < BOT_TURN_RETRY_COUNT) && !success) {
            success = calculateMyTurnWorker(retryCount == (BOT_TURN_RETRY_COUNT - 1));

            if (!success) {
                // if we fail, take a nap for 500-1500 milliseconds, then try again
                // as it may be due to some kind of thread-related issue
                // limit number of retries, so we're not endlessly spinning
                // if we can't recover from the error
                retryCount++;
                try {
                    Thread.sleep(Compute.randomInt(1000) + 500);
                } catch (InterruptedException e) {
                    LOGGER.error(e, "calculateMyTurn");
                }
            }
        }
    }

    /**
     * Worker function for a single attempt to calculate the bot's turn.
     */
    private synchronized boolean calculateMyTurnWorker() {
        return calculateMyTurnWorker(false);
    }

    /**
     * @param lastAttempt whether this is the final retry, after which the bot would otherwise fall silent
     */
    private synchronized boolean calculateMyTurnWorker(boolean lastAttempt) {
        // clear out transient data
        currentTurnEnemyEntities = null;
        currentTurnFriendlyEntities = null;

        try {
            if (game.getPhase().isMovement()) {
                MovePath mp;
                int moverId = -1;
                if (game.getTurn() instanceof SpecificEntityTurn turn) {
                    moverId = turn.getEntityNum();
                    Entity mustMove = game.getEntity(moverId);
                    mp = continueMovementFor(mustMove);
                } else {
                    if (config.isForcedIndividual()) {
                        Entity mustMove = getRandomUnmovedEntity();
                        moverId = (mustMove != null) ? mustMove.getId() : -1;
                        mp = continueMovementFor(mustMove);
                    } else {
                        mp = calculateMoveTurn();
                    }
                }
                onMovePathChosen(mp);
                if ((mp == null) && lastAttempt && (moverId == -1) && isMyTurn()) {
                    // The bot found no unit to move, but the server is waiting on one; spend the turn on that one
                    moverId = game.getFirstEntityNum(getMyTurn());
                }
                // MP can be null due to various factors in pathing.  Avoid derailing the bot if so.
                if (mp != null) {
                    moveEntity(mp.getEntity().getId(), mp);
                } else if (lastAttempt && (moverId != -1) && (game.getEntity(moverId) != null)) {
                    // Out of retries with a specific unit to move and still no path. The retries recompute
                    // deterministically, so a unit whose candidate set is empty - a cornered fighter whose
                    // every path leaves the board is the observed live case - returns null every time, and
                    // a bot that then submits nothing hangs the game: the server waits forever on a turn
                    // that is never answered. Submit an empty move instead. The server applies the mandatory
                    // movement rules itself (an aero flies its committed velocity straight ahead, off the
                    // edge under return flyovers if it must), which is the least-bad honest outcome and,
                    // unlike silence, always ends the turn.
                    LOGGER.warn("No path found for entity ID {} after {} attempts; submitting an empty move "
                          + "so the turn is not lost", moverId, BOT_TURN_RETRY_COUNT);
                    moveEntity(moverId, new MovePath(game, game.getEntity(moverId)));
                } else {
                    // This attempt to calculate the turn failed, but we don't want to log
                    // an exception here.
                    LOGGER.warn("Null move path; entity was {}", ((moverId != -1) ? "ID " + moverId : "Unknown"));
                    return false;
                }
            } else if (game.getPhase().isFiring()) {
                calculateFiringTurn();
            } else if (game.getPhase().isPhysical()) {
                PhysicalOption po = calculatePhysicalTurn();
                // Bug #1072137: don't crash if the bot can't find a physical.
                if (po != null) {
                    sendAttackData(po.attacker.getId(), po.getVector());
                } else {
                    // Send a "no attack" to clear the game turn, if any.
                    sendAttackData(game.getFirstEntityNum(getMyTurn()), new Vector<>(0));
                }
            } else if (game.getPhase().isDeployment()) {
                calculateDeployment();
            } else if (game.getPhase().isVictorySetup()) {
                performVictorySetupTurn();
            } else if (game.getPhase().isDeployMinefields()) {
                deployMinefields();
            } else if (game.getPhase().isSetArtilleryAutoHitHexes()) {
                // For now, declare no auto hit hexes.
                Vector<BoardLocation> autoHitHexes = calculateArtyAutoHitHexes();
                sendArtyAutoHitHexes(autoHitHexes);
            } else if (game.getPhase().isTargeting() || game.getPhase().isOffboard()) {
                // Princess implements arty targeting
                // TODO: TAG should be handled separately.
                calculateTargetingOffBoardTurn();
            } else if (game.getPhase().isPremovement() || game.getPhase().isPreFiring()) {
                calculatePrePhaseTurn();
            } else if (game.getPhase().isPreEndDeclarations()) {
                calculatePreEndDeclarationsTurn();
            }

            return true;
        } catch (Exception ex) {
            LOGGER.error(ex, "calculateMyTurnWorker");
            return false;
        }
    }

    /**
     * @return The total weight of all units in or on the building or bridge (but not fuel tank) at the given map
     *       location. If the given position doesn't exist, returns 0. Only units weighing on the building count, not
     *       those flying above it.
     */
    public double getMassOfAllInBuilding(final Game game, final Coords coords, int boardId) {
        return getMassOfAllInBuilding(game, coords, boardId, null);
    }

    /**
     * @param countedUnit a unit the caller has already weighed, such as the unit moving, so its weight is not added a
     *                    second time; {@code null} counts everyone
     *
     * @return The total weight of all units other than {@code countedUnit} in or on the building or bridge (but not
     *       fuel tank) at the given map location. If the given position doesn't exist, returns 0. Only units weighing
     *       on the building count, not those flying above it.
     */
    public double getMassOfAllInBuilding(final Game game, final Coords coords, int boardId,
          @Nullable Entity countedUnit) {
        double mass = 0;

        // Add the mass of anyone else standing in/on this building.
        Hex hex = game.getHex(coords, boardId);
        if (hex != null) {
            int buildingElevation = hex.terrainLevel(Terrains.BLDG_ELEV);
            int bridgeElevation = hex.terrainLevel(Terrains.BRIDGE_ELEV);
            for (Entity unit : game.getEntitiesVector(coords, boardId)) {
                if ((countedUnit != null) && (unit.getId() == countedUnit.getId())) {
                    continue;
                }
                //FIXME: This looks like a unit standing under a bridge would be inlcuded in the weight
                if (buildingElevation >= unit.getElevation() || bridgeElevation >= unit.getElevation()) {
                    mass += unit.getWeight();
                }
            }
        }

        return mass;
    }

    /**
     * Gets valid and empty starting coords around the specified point. This method iterates through the list of Coords
     * and returns the first Coords that does not have a stacking violation.
     */
    protected @Nullable Coords getFirstValidCoords(Entity deployedUnit, List<Coords> possibleDeployCoords) {
        // Check all of the hexes in order.
        for (Coords dest : possibleDeployCoords) {
            // Ignore coords that could cause a stacking violation
            if (isBlockedByKnownUnit(deployedUnit, dest)) {
                continue;
            }

            // Ignore coords the server already refused this phase, such as a hex holding an enemy we cannot see
            if (refusedDeploymentTracker.isRefusedLocation(dest, deployedUnit.getBoardId())) {
                continue;
            }

            // Make sure we don't overload any buildings in this hex.
            IBuilding building = game.getBoard(deployedUnit).getBuildingAt(dest);
            if (building != null) {
                double mass = getMassOfAllInBuilding(game, dest, deployedUnit.getBoardId()) + deployedUnit.getWeight();
                if (mass > building.getCurrentCF(dest)) {
                    continue;
                }
            }

            return dest;
        }

        // If NONE of them are acceptable, then just return null.
        return null;
    }

    /**
     * Whether a unit this bot knows about stops the given unit deploying to a hex. The bot's own hidden units and
     * those of its allies count, as the server refuses to stack on them. A hidden enemy does not: the bot has not
     * found it, so it must not steer around it.
     *
     * @param deployedUnit the unit being deployed
     * @param dest         the hex to check
     *
     * @return {@code true} if deploying there would break stacking with a unit the bot is allowed to know about
     */
    boolean isBlockedByKnownUnit(Entity deployedUnit, Coords dest) {
        Entity blocker = findDeploymentStackingViolation(deployedUnit, dest, false);
        if (blocker == null) {
            return false;
        }
        boolean isUndiscoveredEnemy = blocker.isHidden() && blocker.isEnemyOf(deployedUnit);
        if (isUndiscoveredEnemy) {
            return findDeploymentStackingViolation(deployedUnit, dest, true) != null;
        }
        return true;
    }

    private @Nullable Entity findDeploymentStackingViolation(Entity deployedUnit, Coords dest, boolean ignoreHidden) {
        return Compute.stackingViolation(game,
              deployedUnit,
              dest,
              deployedUnit.getElevation(),
              dest,
              null,
              deployedUnit.climbMode(),
              ignoreHidden);
    }

    /**
     * A tractor's whole train has to land in its deployment zone, so a hex only counts when at least one facing lets
     * every trailer fit. A unit that tows nothing always fits.
     *
     * @param entity  the unit being deployed
     * @param coords  the candidate hex for it
     * @param boardId the board being deployed to
     *
     * @return {@code true} if the unit and any train it tows fit with it in this hex
     */
    private boolean trainFitsAt(Entity entity, Coords coords, int boardId) {
        return entity.getAllTowedUnits().isEmpty()
              || TrainLayout.hasLegalDeploymentFacing(game, entity, coords, boardId);
    }

    protected List<Coords> getStartingCoordsArray(Entity deployed_ent) {
        int highest_elev, lowest_elev, weapon_count;
        double av_range, ideal_elev;
        double adjusted_damage, max_damage, total_damage;
        Board board = game.getBoard(deployed_ent);
        Coords highestHex;
        List<RankedCoords> validCoords = new LinkedList<>();
        Vector<Entity> valid_attackers;
        WeaponAttackAction test_attack;
        List<ECMInfo> allECMInfo = ComputeECM.computeAllEntitiesECMInfo(game.getEntitiesVector());

        // Create array of hexes in the deployment zone that can be deployed to
        // Check for prohibited terrain, stacking limits
        for (int x = 0; x <= board.getWidth(); x++) {
            for (int y = 0; y <= board.getHeight(); y++) {
                Coords c = new Coords(x, y);
                if (board.isLegalDeployment(c, deployed_ent) &&
                      !deployed_ent.isLocationProhibited(c,
                            ((deployed_ent.isAirborne() || deployed_ent.getMovementMode().isHoverVTOLOrWiGE()) ?
                                  deployed_ent.getElevation() :
                                  0)) &&
                      !deployed_ent.isLocationDeadly(c) &&
                      trainFitsAt(deployed_ent, c, board.getBoardId())) {
                    validCoords.add(new RankedCoords(c, 0));
                }
            }
        }

        LOGGER.info("{}: {} valid deployment hexes for {}.",
                    getName(),
                    validCoords.size(),
              deployed_ent.getDisplayName());

        // Randomize hexes to prevent clumping at the upper-left corner on
        // very flat maps
        Collections.shuffle(validCoords);

        // Now get minimum and maximum elevation levels for these hexes
        highest_elev = Integer.MIN_VALUE;

        lowest_elev = Integer.MAX_VALUE;
        for (RankedCoords c : validCoords) {
            int elev = board.getHex(c.getX(), c.getY()).getLevel();
            if (elev > highest_elev) {
                highest_elev = board.getHex(c.getX(), c.getY()).getLevel();
            }
            if (elev < lowest_elev) {
                lowest_elev = board.getHex(c.getX(), c.getY()).getLevel();
            }
        }

        // Calculate average range of all weapons
        // Do not include ATMs, but DO include each bin of ATM ammo
        // Increase average range if the unit has an active c3 link
        av_range = 0.0;
        weapon_count = 0;
        for (Mounted<?> mounted : deployed_ent.getWeaponList()) {
            WeaponType weaponType = (WeaponType) mounted.getType();
            if ((!weaponType.getName().equals("ATM 3")) &&
                  (!weaponType.getName().equals("ATM 6")) &&
                  (!weaponType.getName().equals("ATM 9")) &&
                  (!weaponType.getName().equals("ATM 12"))) {
                if (deployed_ent.getC3Master() != null) {
                    av_range += weaponType.getLongRange() * 1.25;
                } else {
                    av_range += weaponType.getLongRange();
                }
                weapon_count++;
            }
        }
        for (Mounted<?> mounted : deployed_ent.getAmmo()) {
            AmmoType ammoType = (AmmoType) mounted.getType();
            if (ammoType.getAmmoType() == AmmoTypeEnum.ATM) {
                weapon_count++;
                av_range += 15.0;
                if (ammoType.getMunitionType().contains(Munitions.M_HIGH_EXPLOSIVE)) {
                    av_range -= 6;
                }
                if (ammoType.getMunitionType().contains(Munitions.M_EXTENDED_RANGE)) {
                    av_range += 12.0;
                }
            } else if (ammoType.getAmmoType() == AmmoTypeEnum.MML) {
                weapon_count++;
                if (ammoType.hasFlag(AmmoType.F_MML_LRM)) {
                    av_range = 9.0;
                } else {
                    av_range = 21.0;
                }
            }
        }
        av_range = av_range / weapon_count;

        // Calculate ideal elevation as a factor of average range of 18 being
        // highest elevation. Fast, non-jumping units should deploy towards
        // the middle elevations to avoid getting stuck up a cliff.
        if ((deployed_ent.getAnyTypeMaxJumpMP() == 0) && (deployed_ent.getWalkMP() > 5)) {
            ideal_elev = lowest_elev + ((highest_elev - lowest_elev) / 3.0);
        } else {
            ideal_elev = lowest_elev + ((av_range / 18) * (highest_elev - lowest_elev));
        }
        if (ideal_elev > highest_elev) {
            ideal_elev = highest_elev;
        }

        double highestFitness = -5000;

        for (RankedCoords coord : validCoords) {

            // Calculate the fitness factor for each hex and save it to the array
            // -> Absolute difference between hex elevation and ideal elevation decreases
            // fitness
            coord.setFitness(-1 * (Math.abs(ideal_elev - board.getHex(coord.getX(), coord.getY()).getLevel())));

            total_damage = 0.0;
            deployed_ent.setPosition(coord.getCoords());

            // Create a list of potential attackers/targets for this location
            List<Entity> potentialAttackers = game.getValidTargets(deployed_ent);
            valid_attackers = new Vector<>(potentialAttackers.size());
            for (Entity e : potentialAttackers) {

                // Unit must be deployed and not off board, with valid position
                if ((e.isDeployed()) && !e.isOffBoard() && e.getPosition() != null) {
                    int dist = deployed_ent.getPosition().distance(e.getPosition());
                    // Approximation of effective range, we could use av_range,
                    // however that could bad if deploy_ent is short ranged
                    // and a potential target is long range
                    if (dist < 18) {
                        valid_attackers.add(e);
                    }
                }
            }

            // -> Approximate total damage taken in the current position; this
            // keeps units from deploying into x-fires
            for (Entity test_ent : valid_attackers) {
                for (Mounted<?> mounted : test_ent.getWeaponList()) {
                    test_attack = new WeaponAttackAction(test_ent.getId(),
                          deployed_ent.getId(),
                          test_ent.getEquipmentNum(mounted));
                    adjusted_damage = BotClient.getDeployDamage(game, test_attack, allECMInfo);
                    total_damage += adjusted_damage;
                }
            }
            coord.fitness -= (total_damage / 10);

            // -> Find the best target for each weapon and approximate the
            // damage; maybe we can kill stuff without moving!
            // -> Conventional infantry ALWAYS come out on the short end of the
            // stick in damage given/taken... solutions?
            total_damage = 0.0;
            for (Mounted<?> mounted : deployed_ent.getWeaponList()) {
                max_damage = 0.0;
                for (Entity test_ent : valid_attackers) {
                    test_attack = new WeaponAttackAction(deployed_ent.getId(),
                          test_ent.getId(),
                          deployed_ent.getEquipmentNum(mounted));
                    adjusted_damage = BotClient.getDeployDamage(game, test_attack, allECMInfo);
                    if (adjusted_damage > max_damage) {
                        max_damage = adjusted_damage;
                    }
                }
                total_damage += max_damage;
            }
            coord.fitness += (total_damage / 10);

            // Mek
            if (deployed_ent.hasETypeFlag(Entity.ETYPE_MEK)) {
                // -> Trees are good, when they're tall enough
                // -> Water isn't that great below depth 1 -> this saves actual
                // ground space for infantry/vehicles (minor)
                int x = coord.getX();
                int y = coord.getY();
                if (board.getHex(x, y).containsTerrain(Terrains.WOODS) &&
                      board.getHex(x, y).terrainLevel(Terrains.FOLIAGE_ELEV) > 1) {
                    coord.fitness += 1;
                }
                if (board.getHex(x, y).containsTerrain(Terrains.WATER)) {
                    if (board.getHex(x, y).depth() > 1) {
                        coord.fitness -= board.getHex(x, y).depth();
                    }
                }
                // If building, make sure not too heavy to safely move out of
                coord.fitness -= potentialBuildingDamage(coord.getX(), coord.getY(), deployed_ent);
            }

            // Infantry

            if (deployed_ent.hasETypeFlag(Entity.ETYPE_INFANTRY)) {
                // -> Trees and buildings make good cover, esp for conventional
                // infantry
                // rough is nice, too
                // -> Massed infantry is more effective, so try to cluster them
                if (board.getHex(coord.getX(), coord.getY()).containsTerrain(Terrains.ROUGH)) {
                    coord.fitness += 1.5;
                }
                if (board.getHex(coord.getX(), coord.getY()).containsTerrain(Terrains.WOODS)) {
                    coord.fitness += 2;
                }
                if (board.getHex(coord.getX(), coord.getY()).containsTerrain(Terrains.BUILDING)) {
                    coord.fitness += 4;
                }
                highestHex = coord.getCoords();
                for (Entity test_ent : game.getEntitiesVector(highestHex, deployed_ent.getBoardId())) {
                    if ((deployed_ent.getOwner().equals(test_ent.getOwner())) && !deployed_ent.equals(test_ent)) {
                        if (test_ent instanceof Infantry) {
                            coord.fitness += 2;
                            break;
                        }
                    }
                }
                boolean foundAdj = false;
                Player owner = deployed_ent.getOwner();
                for (int x = 0; x < 6 && !foundAdj; x++) {
                    highestHex = coord.getCoords().translated(x);
                    for (Entity test_ent : game.getEntitiesVector(highestHex, deployed_ent.getBoardId())) {
                        if ((owner.equals(test_ent.getOwner())) &&
                              !deployed_ent.equals(test_ent) &&
                              (test_ent instanceof Infantry)) {

                            coord.fitness += 1;
                            foundAdj = true;

                        }
                    }
                }

                // Not sure why bot tries to deploy infantry in water, it SHOULD
                // be caught by the isHexProhibited method when
                // selecting hexes, but sometimes it has a mind of its own so...
                if (board.getHex(coord.getX(), coord.getY()).containsTerrain(Terrains.WATER)) {
                    coord.fitness -= 10;
                }
            }

            // some criteria for deploying non-vtol tanks
            if (deployed_ent.hasETypeFlag(Entity.ETYPE_TANK) && !deployed_ent.hasETypeFlag(Entity.ETYPE_VTOL)) {
                // Tracked vehicle
                // -> Trees increase fitness
                if (deployed_ent.getMovementMode() == EntityMovementMode.TRACKED) {
                    if (board.getHex(coord.getX(), coord.getY()).containsTerrain(Terrains.WOODS)) {
                        coord.fitness += 2;
                    }
                }

                // Wheeled vehicle
                // -> Not sure what any benefits wheeled vehicles can get; for
                // now, just elevation and damage taken/given
                // Hover vehicle
                // -> Water in hex increases fitness, hover vehicles have an
                // advantage in water areas
                if (deployed_ent.getMovementMode() == EntityMovementMode.HOVER) {
                    if (board.getHex(coord.getX(), coord.getY()).containsTerrain(Terrains.WATER)) {
                        coord.fitness += 2;
                    }
                }
                // If building, make sure not too heavy to safely move out of.
                coord.fitness -= potentialBuildingDamage(coord.getX(), coord.getY(), deployed_ent);
            }

            // ProtoMek
            // ->
            // -> Trees increase fitness by +2 (minor)
            if (deployed_ent instanceof ProtoMek) {
                if (board.getHex(coord.getX(), coord.getY()).containsTerrain(Terrains.WOODS)) {
                    coord.fitness += 2;
                }
            }

            // Make sure I'm not stuck in a dead-end.
            coord.fitness += calculateEdgeAccessFitness(deployed_ent, board);

            if (coord.fitness > highestFitness) {
                highestFitness = coord.fitness;
            }
        }

        // now, we double check: did we get a bunch of coordinates with a value way
        // below 0?
        // This indicates that we do not have a way of getting to the opposite board
        // edge,
        // even when considering terrain destruction
        // attempt to deploy in the biggest area this unit can access instead
        // (a unit that cannot move accesses no area, so the size of one says nothing about the hex)
        if ((highestFitness < -10) && !cannotMove(deployed_ent)) {
            for (RankedCoords rc : validCoords) {
                rc.fitness += getClusterTracker().getBoardClusterSize(deployed_ent, rc.coords, false);
            }
        }

        // Now sort the valid array.
        Collections.sort(validCoords);

        List<Coords> result = new ArrayList<>(validCoords.size());
        for (RankedCoords rc : validCoords) {
            result.add(rc.getCoords());
        }

        return result;
    }

    /**
     * Whether a unit can neither walk nor jump, such as a building or an emplacement. Deployment scores built on where a
     * unit can go from a hex, such as edge access or open paths around it, mean nothing for such a unit.
     *
     * @param entity the unit being deployed
     *
     * @return {@code true} if the unit has no walking or jumping movement
     */
    protected static boolean cannotMove(Entity entity) {
        return (entity.getWalkMP() == 0) && (entity.getAnyTypeMaxJumpMP() == 0);
    }

    /**
     * Determines if the given entity has reasonable access to the "opposite" edge of the board from its current
     * position. Returns 0 if this can be accomplished without destroying any terrain, -50 if this can be accomplished
     * but terrain must be destroyed, -100 if this cannot be accomplished at all
     */
    private int calculateEdgeAccessFitness(Entity entity, Board board) {
        // Flying units can always get anywhere
        if (entity.isAirborne() || entity instanceof VTOL) {
            return 0;
        }
        // A unit that cannot move is never going anywhere, from any hex
        if (cannotMove(entity)) {
            return 0;
        }

        CardinalEdge destinationEdge = BoardUtilities.determineOppositeEdge(entity);

        int noReductionZoneSize = getClusterTracker().getDestinationCoords(entity, destinationEdge, false).size();
        int reductionZoneSize = getClusterTracker().getDestinationCoords(entity, destinationEdge, true).size();

        if (noReductionZoneSize > 0) {
            return 0;
        } else if (reductionZoneSize > 0) {
            return -50;
        } else {
            return -100;
        }
    }

    private double potentialBuildingDamage(int x, int y, Entity entity) {
        Coords coords = new Coords(x, y);
        IBuilding building = game.getBoard(entity).getBuildingAt(coords);
        if (building == null) {
            return 0;
        }
        int potentialDmg = (int) Math.ceil((double) building.getCurrentCF(coords) / 10);
        boolean hasNaturalAptitudePiloting = entity.isUseNaturalAptitudePiloting();
        double oddsTakeDmg = 1 - (Compute.oddsAbove(entity.getCrew().getPiloting(), hasNaturalAptitudePiloting) / 100);
        return potentialDmg * oddsTakeDmg;
    }

    // Missile hits table
    // Some of these are interpolated for odd weapons sizes found in Protos and
    // new BAs
    private static final float[] expectedHitsByRackSize = { 0.0f, 1.0f, 1.58f, 2.0f, 2.63f, 3.17f, 4.0f, 4.49f, 4.98f,
                                                            5.47f,
                                                            6.31f, 7.23f, 8.14f, 8.59f, 9.04f, 9.5f, 0.0f, 0.0f, 0.0f,
                                                            0.0f,
                                                            12.7f };

    /**
     * Determines the expected damage of a weapon attack, based on to-hit, salvo sizes, etc. This has been copied almost
     * wholesale from Compute.getExpectedDamage; the log file print commands were removed due to excessive data
     * generated
     */
    private static float getDeployDamage(Game game, WeaponAttackAction weaponAttackAction, List<ECMInfo> allECMInfo) {
        Entity weaponEntity = game.getEntity(weaponAttackAction.getEntityId());
        if (weaponEntity == null) {
            return 0.0f;
        }

        Entity attacker = weaponEntity.getAttackingEntity();
        if (attacker == null) {
            return 0.0f;
        }

        Mounted<?> weapon = attacker.getEquipment(weaponAttackAction.getWeaponId());
        ToHitData hitData = weaponAttackAction.toHit(game, allECMInfo);
        if (hitData.getValue() > 12) {
            return 0.0f;
        }

        float fChance;
        if (hitData.getValue() == TargetRoll.AUTOMATIC_SUCCESS) {
            fChance = 1.0f;
        } else {
            boolean isUseNaturalAptitude = attacker.isUseNaturalAptitudeGunnery(game, weaponAttackAction);
            fChance = (float) Compute.oddsAbove(hitData.getValue(), isUseNaturalAptitude) / 100.0f;
        }

        // TODO : update for BattleArmor.

        float fDamage;
        WeaponType wt = (WeaponType) weapon.getType();
        if (wt.getDamage() == WeaponType.DAMAGE_BY_CLUSTER_TABLE) {
            if (weapon.getLinked() == null) {
                return 0.0f;
            }
            AmmoType at = (AmmoType) weapon.getLinked().getType();

            float fHits;
            if ((wt.getAmmoType() == AmmoTypeEnum.SRM_STREAK) || (wt.getAmmoType() == AmmoTypeEnum.LRM_STREAK)) {
                fHits = wt.getRackSize();
            } else if ((wt.getRackSize() == 40) || (wt.getRackSize() == 30)) {
                fHits = 2.0f * expectedHitsByRackSize[wt.getRackSize() / 2];
            } else {
                fHits = expectedHitsByRackSize[wt.getRackSize()];
            }
            // adjust for previous AMS
            List<WeaponMounted> vCounters = weaponAttackAction.getCounterEquipment();
            if (wt.hasFlag(WeaponType.F_MISSILE) && vCounters != null) {
                for (WeaponMounted vCounter : vCounters) {
                    WeaponType type = vCounter.getType();
                    if (type.hasFlag(WeaponType.F_AMS)) {
                        float fAMS = 3.5f * type.getDamage();
                        fHits = Math.max(0.0f, fHits - fAMS);
                    }
                }
            }
            // damage is expected missiles * damage per missile
            fDamage = fHits * at.getDamagePerShot();
        } else {
            fDamage = wt.getDamage();
        }

        fDamage *= fChance;
        return fDamage;
    }

    private @Nullable String getRandomBotMessage() {
        String message = null;

        try (FileInputStream fis = new FileInputStream("./mmconf/botmessages.txt"); // TODO : Remove inline file path
              InputStreamReader isr = new InputStreamReader(fis); BufferedReader br = new BufferedReader(isr)) {
            while (br.ready()) {
                message = br.readLine();
                if (Compute.randomInt(10) == 1) {
                    break;
                }
            }
        } catch (FileNotFoundException ignored) {
            // Don't do anything, just return a null and allow the bot to remain silent
            return null;
        } catch (Exception ex) {
            LOGGER.error(ex, "Error while reading ./mmconf/botmessages.txt");
            return null;
        }

        return message;
    }

    /**
     * Pops up a dialog box showing an alert
     */
    public void doAlertDialog(String title, String message) {
        JTextPane textArea = new JTextPane();
        Report.setupStylesheet(textArea);

        textArea.setEditable(false);
        JScrollPane scrollPane = new JScrollPane(textArea,
              ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
              ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        textArea.setText("<pre>" + message + "</pre>");
        JOptionPane.showMessageDialog(frame, scrollPane, title, JOptionPane.ERROR_MESSAGE);
    }

    @Override
    protected void correctName(Packet inP) {
        // If we have a clientGUI, it keeps track of a Name -> Client map, and
        // we need to update that map with this name change.
        if (getClientGUI() != null) {
            Map<String, AbstractClient> bots = getClientGUI().getLocalBots();
            String oldName = getName();
            String newName = (String) (inP.getObject(0));
            if (!this.equals(bots.get(oldName))) {
                LOGGER.error("Name correction arrived at incorrect BotClient!");
                return;
            }
            bots.remove(oldName);
            bots.put(newName, this);
        }
        setName((String) (inP.getObject(0)));
    }

    private ClientGUI getClientGUI() {
        return clientGUI;
    }

    public void setClientGUI(ClientGUI clientGUI) {
        this.clientGUI = clientGUI;
    }

    public void endOfTurnProcessing() {
        // Do nothing;
    }

    /**
     * Deploy minefields for the bot
     */
    /**
     * Takes this bot's turn in the Victory Setup phase. The default sends the game's ground objects back
     * unchanged, which ends the turn without placing anything: control points assigned to this bot before
     * the game began (by MekHQ, a scenario file, or in the lobby) are already on the board when this phase
     * runs, so a bot has nothing it must do here. Bot implementations that want to choose or adjust their
     * own control points (Princess, CASPAR) override this, edit the ground objects, and send the result -
     * the send is the turn action that ends the bot's turn, so every override MUST end with
     * {@link #sendDeployGroundObjects}.
     */
    protected void performVictorySetupTurn() {
        sendDeployGroundObjects(game.getGroundObjects());
    }

    protected void deployMinefields() {
    	MinefieldDeploymentPlanner mdp = new MinefieldDeploymentPlanner(getLocalPlayer(), getGame());
    	Vector<Minefield> deployedMinefields = new Vector<>();

    	// cycle through all possible mine field types
    	for (int minefieldType = 0; minefieldType < Minefield.TYPE_SIZE; minefieldType++) {
    		int minesToPlace = getLocalPlayer().getMinefieldCount(minefieldType);

    		// avoid unnecessary loops and evaluations
    		if (minesToPlace <= 0) {
    			continue;
    		}

            Map<Double, List<Coords>> potentialCoords =
                  mdp.getBucketedCandidateCoords(minefieldType, getBoard());

    		// complicated loop:
    		// while we have mines to place (minesToPlace > 0)
            // AND we have buckets left with coordinates in them, place mines.
    		bucketloop:
    		for (double bucket : potentialCoords.keySet()) {
    			for (Coords coords : potentialCoords.get(bucket)) {
    				// it's always more advantageous to put in higher density minefields
	    			// but hardly fair when players may be bound by scenario restrictions
	    			// while the bot is not
	    			int density = Compute.randomIntInclusive(30) + 5;

                    Minefield minefield;

                    // vibrabombs require a "setting"
	    			if (minefieldType != Minefield.TYPE_VIBRABOMB) {
	    				minefield = Minefield.createMinefield(coords,
	    					getLocalPlayer().getId(),
	    					minefieldType,
	    					density);
	    			} else {
	    				minefield = Minefield.createMinefield(coords,
	    						getLocalPlayer().getId(),
	    						minefieldType,
	    						density,
	    						mdp.getVibrabombSetting(),
	    						false,
                              0);
	    			}

                    deployedMinefields.add(minefield);
	    			mdp.markMinePlacement(coords);

                    minesToPlace--;

                    // if we run out of mines to place, break out of both loops
	    			if (minesToPlace == 0) {
	    				break bucketloop;
	    			}
    			}
    		}
    	}

        performMinefieldDeployment(deployedMinefields);
    }

    /**
     * Deploy the specified number of minefields
     *
     * @param deployedMinefields the vector to add the deployed minefields to
     */
    private void performMinefieldDeployment(Vector<Minefield> deployedMinefields) {
        sendDeployMinefields(deployedMinefields);
        resetMinefieldCounters();
    }

    /**
     * Reset the minefield counters for the bot and push the updated player info to the server
     */
    private void resetMinefieldCounters() {
    	for (int minefieldIndex = 0; minefieldIndex < Minefield.TYPE_SIZE; minefieldIndex++) {
    		getLocalPlayer().setMinefieldCount(minefieldIndex, 0);
    	}
        sendPlayerInfo();
    }

    /**
     * The bot client doesn't really need a text report Let's save ourselves a little processing time and not deal with
     * any of it
     */
    @Override
    public String receiveReport(List<Report> reports) {
        return "";
    }

    /**
     * In addition to handling the entity update normally, the bot needs to decide
     * if it should activate its hidden units
     */
    @Override
    protected void receiveEntityUpdate(Packet packet) throws InvalidPacketDataException {
    	super.receiveEntityUpdate(packet);

        if (this.getGame().getPhase() == GamePhase.MOVEMENT) {
    		int entityIndex = packet.getIntValue(0);
    		revealEntities(entityIndex);
    	}
    }

    /**
     * Given an entity that just moved, decide if I should reveal any entities in response
     */
    protected void revealEntities(int movedEntityID) {
    	// default does nothing
    }

    /**
     * Let the bot decide whether to reroll initiative based on report info
     *
     * @return true if Tactical Genius A) is available, B) hasn't been used already, and C) would improve our initiative
     *       vs enemy players; otherwise return false.
     */
    protected boolean decideToRerollInitiative() {
        Player me = getLocalPlayer();
        if (game.hasTacticalGenius(me)) {
            if (!rerolledInitiative) {
                InitiativeRoll myRoll = me.getInitiative();
                InitiativeRoll otherRoll;
                List<Player> others = game.getPlayersList()
                      .stream()
                      .filter(p -> p != me && p.isEnemyOf(me))
                      .toList();
                for (Player other : others) {
                    otherRoll = other.getInitiative();
                    if (otherRoll.size() > 0 &&
                          myRoll.getRoll(myRoll.size() - 1) < otherRoll.getRoll(otherRoll.size() - 1)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * The bot client has no need of image tag caching Let's save ourselves some CPU and memory and not deal with it
     */
    @Override
    protected void cacheImgTag(Entity entity) {

    }

    public BoardClusterTracker getClusterTracker() {
        return boardClusterTracker;
    }

    private static class RankedCoords implements Comparable<RankedCoords> {
        private Coords coords;
        private double fitness;

        RankedCoords(Coords coords, double fitness) {
            if (coords == null) {
                throw new IllegalArgumentException("Coords cannot be null.");
            }
            this.coords = coords;
            this.fitness = fitness;
        }

        public Coords getCoords() {
            return coords;
        }

        @SuppressWarnings("unused")
        public void setCoords(Coords coords) {
            if (coords == null) {
                throw new IllegalArgumentException("Coords cannot be null.");
            }
            this.coords = coords;
        }

        public double getFitness() {
            return fitness;
        }

        public void setFitness(double fitness) {
            this.fitness = fitness;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof RankedCoords coords1)) {
                return false;
            }

            if (Double.compare(coords1.fitness, fitness) != 0) {
                return false;
            }
            // noinspection RedundantIfStatement
            if (!coords.equals(coords1.coords)) {
                return false;
            }

            return true;
        }

        @Override
        public int hashCode() {
            return 31 * coords.hashCode() + Double.hashCode(fitness);
        }

        @Override
        public String toString() {
            return String.format("RankedCoords { coords=%s, fitness=%f }", coords, fitness);
        }

        int getX() {
            return coords.getX();
        }

        int getY() {
            return coords.getY();
        }

        @Override
        public int compareTo(RankedCoords o) {
            return -Double.compare(getFitness(), o.getFitness());
        }
    }
}
