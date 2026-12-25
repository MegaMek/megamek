/*
 * Copyright (C) 2024-2026 The MegaMek Team. All Rights Reserved.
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

package megamek.server.totalWarfare;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Vector;
import java.util.stream.Collectors;

import megamek.MegaMek;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.enums.GamePhase;
import megamek.common.game.GameTurn;
import megamek.common.loaders.MapSettings;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Aero;
import megamek.common.units.Entity;
import megamek.common.units.EntitySelector;
import megamek.common.units.FighterSquadron;
import megamek.common.units.IAero;
import megamek.common.util.EmailService;
import megamek.logging.MMLogger;
import megamek.server.DynamicTerrainProcessor;
import megamek.server.Server;
import megamek.server.ServerBoardHelper;

public record TWPhasePreparationManager(TWGameManager gameManager) {
    private static final MMLogger LOGGER = MMLogger.create(TWPhasePreparationManager.class);

    void managePhase() {
        GamePhase phase = gameManager.getGame().getPhase();
        switch (phase) {
            case LOUNGE:
                gameManager.clearReports();
                MapSettings mapSettings = gameManager.getGame().getMapSettings();
                mapSettings.setBoardsAvailableVector(ServerBoardHelper.scanForBoards(mapSettings));
                mapSettings.setNullBoards(TWGameManager.DEFAULT_BOARD);
                gameManager.send(gameManager.createMapSettingsPacket());
                gameManager.send(gameManager.createMapSizesPacket());
                endPauseForLobby();
                gameManager.checkForObservers();
                clearPlayersDoneForLobby();
                gameManager.transmitAllPlayerUpdates();
                clearTurnsForLobby();
                break;
            case INITIATIVE:
                // remove the last traces of last round
                gameManager.getGame().handleInitiativeCompensation();
                gameManager.getGame().clearActions();
                gameManager.getGame().resetTagInfo();
                gameManager.sendTagInfoReset();
                gameManager.clearReports();
                gameManager.resetEntityRound();
                // Set clearingWoods flag on entities that declared clearing last round
                // (for firing penalty this round). Must be set before firing phase.
                gameManager.applyClearingWoodsFlags();
                gameManager.resetEntityPhase(phase);
                gameManager.checkForObservers();
                gameManager.transmitAllPlayerUpdates();

                // roll 'em
                gameManager.resetActivePlayersDone();
                gameManager.rollInitiative();
                // Cockpit command consoles that switched crew on the previous round are
                // ineligible for force
                // commander initiative bonus. Now that initiative is rolled, clear the flag.
                gameManager.getGame().getEntitiesVector().forEach(e -> e.getCrew().resetActedFlag());

                gameManager.incrementAndSendGameRound();
                gameManager.getAutoSaveService().performRollingAutosave();

                // setIneligible(phase);
                gameManager.determineTurnOrder(phase);
                gameManager.writeInitiativeReport(false);

                // checks for environmental survival
                gameManager.checkForConditionDeath();

                gameManager.checkForBlueShieldDamage();
                gameManager.checkForAtmosphereDeath();
                gameManager.checkForSpaceDeath();

                gameManager.bvReports(true);

                LOGGER.info("Round {} memory usage: {}",
                      gameManager.getGame().getRoundCount(),
                      MegaMek.getMemoryUsed());
                break;
            case VICTORY_SETUP:
                gameManager.checkForObservers();
                gameManager.transmitAllPlayerUpdates();
                gameManager.resetActivePlayersDone();
                gameManager.setIneligible(phase);

                if (gameManager.getGame().getBoard().isGround()) {
                    List<GameTurn> victorySetupTurns = new ArrayList<>();
                    for (Player player : gameManager.getGame().getPlayersList()) {
                        // a game master with no units of their own is an observer, but still authors the mission
                        boolean canPlaceObjectives = (!player.isObserver() || player.isGameMaster())
                              && !player.isGhost();
                        if (canPlaceObjectives) {
                            victorySetupTurns.add(new GameTurn(player.getId()));
                        }
                    }
                    gameManager.getGame().setTurnVector(victorySetupTurns);
                }

                gameManager.getGame().resetTurnIndex();
                gameManager.sendCurrentTurns();
                break;
            case DEPLOY_MINEFIELDS:
                gameManager.checkForObservers();
                gameManager.transmitAllPlayerUpdates();
                gameManager.resetActivePlayersDone();
                gameManager.setIneligible(phase);

                if (gameManager.getGame().getBoard().isGround()) {
                    gameManager.getGame().setTurnVector(gameManager.getGame().getPlayersList().stream()
                          .filter(Player::hasMinefields)
                          .map(p -> new GameTurn(p.getId()))
                          .collect(Collectors.toList()));
                }

                gameManager.getGame().resetTurnIndex();
                gameManager.sendCurrentTurns();
                break;
            case SET_ARTILLERY_AUTO_HIT_HEXES:
                gameManager.deployOffBoardEntities();
                gameManager.checkForObservers();
                gameManager.transmitAllPlayerUpdates();
                gameManager.resetActivePlayersDone();
                gameManager.setIneligible(phase);

                Vector<GameTurn> artyTurns = new Vector<>();
                for (Player player : gameManager.getGame().getPlayersList()) {
                    // Does the player have any artillery-equipped units?
                    EntitySelector playerArtySelector = entity -> player.equals(entity.getOwner())
                          && entity.isEligibleForArtyAutoHitHexes();

                    if (gameManager.getGame().getSelectedEntities(playerArtySelector).hasNext()) {
                        artyTurns.addElement(new GameTurn(player.getId()));
                    }
                }
                gameManager.getGame().setTurnVector(artyTurns);
                gameManager.getGame().resetTurnIndex();
                gameManager.sendCurrentTurns();
                break;
            case PREMOVEMENT:
            case MOVEMENT:
            case DEPLOYMENT:
            case PRE_FIRING:
            case FIRING:
            case PHYSICAL:
            case TARGETING:
            case OFFBOARD:
            case PREEND_DECLARATIONS:
            case INFANTRY_VS_INFANTRY_COMBAT:
                gameManager.deployOffBoardEntities();
                if (phase.isDeployment() || phase.isMovement()) {
                    gameManager.excludeImpossibleDeployments(phase);
                }

                // Check for activating hidden units
                if (gameManager.getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_HIDDEN_UNITS)) {
                    for (Entity ent : gameManager.getGame().getEntitiesVector()) {
                        if (ent.getHiddenActivationPhase() == phase) {
                            ent.setHidden(false);
                        }
                    }
                }
                // Update visibility indications if using double-blind.
                if (gameManager.doBlind()) {
                    gameManager.updateVisibilityIndicator(null);
                }
                gameManager.resetEntityPhase(phase);
                gameManager.checkForObservers();
                gameManager.transmitAllPlayerUpdates();
                gameManager.resetActivePlayersDone();
                gameManager.setIneligible(phase);
                // A player makes their player-wide declarations (Nova, Variable Targeting, abandonment, minesweeper,
                // demolition charge detonation) once for all their units, so collapse those to one turn per player
                // before building the turn order.
                if (phase.isPreEndDeclarations()) {
                    collapsePreEndPlayerWideTurns();
                }
                gameManager.determineTurnOrder(phase);
                InfantryActionTurnOrder.logUnitsHeldInPlace(gameManager.getGame(), phase);
                if (phase.isPreEndDeclarations()) {
                    // The book asks the attacker first and the defender answers; initiative alone may not. The
                    // clients already hold the initiative order from determineTurnOrder, so a change is sent again
                    // or they would wait on the wrong player.
                    boolean reordered = InfantryActionTurnOrder.putAttackersFirst(gameManager.getGame());
                    if (reordered) {
                        gameManager.sendTurnList();
                    }
                }
                if (phase.isDeployment()) {
                    // "my units never got a deployment turn" has several causes that look identical on the map, and
                    // none of them say anything; this is what tells them apart
                    DeploymentDiagnostics.logWhoCanDeploy(gameManager.getGame());
                }
                // Guard the eligibility scan behind the level check so it only runs when [PreEnd] tracing is enabled.
                if (phase.isPreEndDeclarations() && LOGGER.isDebugEnabled()) {
                    LOGGER.debug("[PreEnd] turn order built: {} turn(s); eligible units: [{}]",
                          gameManager.getGame().getTurnsList().size(),
                          gameManager.getGame().getEntitiesVector().stream()
                                .filter(Entity::isEligibleForPreEndDeclarations)
                                .map(entity -> entity.getShortName() + " (p" + entity.getOwnerId() + ")")
                                .collect(Collectors.joining(", ")));
                }
                gameManager.entityAllUpdate();
                gameManager.clearReports();
                gameManager.doTryUnstuck();
                if (phase.isMovement()) {
                    // remind teams with a homing round landing next round to put a TAG on the target
                    gameManager.remindHomingArtilleryInbound();
                }
                break;
            case END:
                gameManager.resetEntityPhase(phase);
                gameManager.clearReports();
                gameManager.heatResolver.resolveHeat();
                gameManager.resolveWeather();
                gameManager.addReport(gameManager.handleFlyOffs());
                gameManager.addReport(gameManager.resolveControlRolls());
                gameManager.addReport(gameManager.checkForTraitors());
                // write End Phase header
                gameManager.addReport(new Report(5005, Report.PUBLIC));
                gameManager.reportGhostTargetModeChanges();
                gameManager.addReport(gameManager.resolveInternalBombHits());
                gameManager.checkLayExplosives();
                gameManager.checkBuildBridges();
                gameManager.checkClearRubble();
                gameManager.checkCraneOperations();
                gameManager.checkDeployBridges();
                gameManager.resolveInfantryActions();
                gameManager.resolveHarJelRepairs();
                gameManager.resolveEmergencyCoolantSystem();
                gameManager.checkForSuffocation();
                gameManager.checkTaintedAtmosphereEffects();
                gameManager.getGame().getPlanetaryConditions().determineWind();
                gameManager.send(gameManager.getPacketHelper().createPlanetaryConditionsPacket());

                gameManager.applyBuildingDamage();
                gameManager.addReport(gameManager.getGame().ageFlares());
                gameManager.send(gameManager.createFlarePacket());
                gameManager.resolveAmmoDumps();
                gameManager.resolveCrewWakeUp();
                gameManager.resolveConsoleCrewSwaps();
                gameManager.resolveSelfDestruct();
                gameManager.resolveShutdownCrashes();
                gameManager.checkForIndustrialEndOfTurn();
                gameManager.processUnitAbandonments();
                gameManager.resolveMekWarriorPickUp();
                new EjectedCrewCaptureHandler(gameManager).captureOtherCrewsInsideEnemyBuildings();
                gameManager.resolveVeeINarcPodRemoval();
                gameManager.resolveFortify();

                gameManager.entityStatusReport();

                // Moved this to the very end because it makes it difficult to see
                // more important updates when you have 300+ messages of smoke filling
                // whatever hex. Please don't move it above the other things again.
                // Thanks! Ralgith - 2018/03/15
                gameManager.clearHexUpdateSet();
                for (DynamicTerrainProcessor tp : gameManager.getTerrainProcessors()) {
                    tp.doEndPhaseChanges(gameManager.getMainPhaseReport());
                }
                gameManager.sendChangedHexes();

                gameManager.checkForObservers();
                gameManager.transmitAllPlayerUpdates();
                gameManager.entityAllUpdate();
                break;
            case INITIATIVE_REPORT:
                gameManager.autoSave();
                // We need to send out player updates so everyone knows what their initiative is!
                gameManager.transmitAllPlayerUpdates();
                // Player updates carry only the order within each team; the team rolls decide who won.
                gameManager.sendTeamInitiative();
            case TARGETING_REPORT:
            case MOVEMENT_REPORT:
            case OFFBOARD_REPORT:
            case FIRING_REPORT:
            case PHYSICAL_REPORT:
            case END_REPORT:
                gameManager.resetActivePlayersDone();
                gameManager.sendReport();
                gameManager.entityAllUpdate();
                if (gameManager.getGame().getOptions().booleanOption(OptionsConstants.BASE_PARANOID_AUTOSAVE)) {
                    gameManager.autoSave();
                }
                break;
            case VICTORY:
                gameManager.resetPlayersDone();
                //finalize all ammo dumps now so they don't carry back into MHQ and get acted out in the next scenario
                gameManager.resolveAmmoDumps();
                gameManager.clearReports();
                gameManager.send(gameManager.createAllReportsPacket());
                gameManager.prepareVictoryReport();
                gameManager.getGame().addReports(gameManager.getMainPhaseReport());
                // Before we send the full entities packet we need to loop
                // through the fighters in squadrons and damage them.
                for (Entity entity : gameManager.getGame().getEntitiesVector()) {
                    if ((entity.isFighter()) && !(entity instanceof FighterSquadron)) {
                        if (entity.isPartOfFighterSquadron() || entity.isCapitalFighter()) {
                            ((IAero) entity).doDisbandDamage();
                        }
                    }
                    // fix the armor and SI of aerospace if using aero sanity rules for
                    // the MUL
                    if (gameManager.getGame()
                          .getOptions()
                          .booleanOption(OptionsConstants.ADVANCED_AERO_RULES_AERO_SANITY)
                          && (entity instanceof Aero a)) {
                        // need to rescale SI and armor
                        int scale = 1;
                        if (entity.isCapitalScale()) {
                            scale = 10;
                        }
                        int currentSI = a.getSI() / (2 * scale);
                        a.setOSI(a.getOSI() / (2 * scale));
                        if (currentSI > 0) {
                            a.setSI(currentSI);
                        }
                        // Fix for #587. MHQ tracks fighters at standard scale and doesn't (currently)
                        // track squadrons. Squadrons don't save to MUL either, so... only convert armor
                        // for JS/WS/SS?
                        // Do we ever need to save capital fighter armor to the final MUL or
                        // entityStatus?
                        if (!entity.hasETypeFlag(Entity.ETYPE_JUMPSHIP)) {
                            scale = 1;
                        }
                        if (scale > 1) {
                            for (int loc = 0; loc < entity.locations(); loc++) {
                                int currentArmor = entity.getArmor(loc) / scale;
                                if (entity.getOArmor(loc) > 0) {
                                    entity.initializeArmor(entity.getOArmor(loc) / scale, loc);
                                }
                                if (entity.getArmor(loc) > 0) {
                                    entity.setArmor(currentArmor, loc);
                                }
                            }
                        }
                    }
                }
                EmailService mailer = Server.getServerInstance().getEmailService();
                if (mailer != null) {
                    for (var player : mailer.getEmailablePlayers(gameManager.getGame())) {
                        try {
                            var message = mailer.newReportMessage(
                                  gameManager.getGame(), gameManager.getMainPhaseReport(), player);
                            mailer.send(message);
                        } catch (Exception ex) {
                            LOGGER.error("Error sending email{}", String.valueOf(ex));
                        }
                    }
                }
                gameManager.send(gameManager.createFullEntitiesPacket());
                gameManager.send(gameManager.createReportPacket(null));
                gameManager.send(gameManager.createEndOfGamePacket());
                break;
            default:
                break;
        }
    }

    /**
     * Ends any pause as the game returns to the lobby, so the lobby acts on Done presses and unit changes again. See
     * {@link Server#endPauseForLobby()}.
     */
    private void endPauseForLobby() {
        Server server = Server.getServerInstance();
        if (server == null) {
            LOGGER.debug("[LobbyReset] entering the lobby: no server instance, so no pause to end");
            return;
        }
        server.endPauseForLobby();
    }

    /**
     * Marks every player not done as the game returns to the lobby. The usual reset of the Done flags is skipped in
     * report phases, which are exactly where a game is usually reset from, so without this every player arrived in the
     * lobby already marked done. The flags reach the clients with the player updates sent next.
     */
    private void clearPlayersDoneForLobby() {
        int playersMarkedDone = 0;
        for (Player player : gameManager.getGame().getPlayersList()) {
            if (player.isDone()) {
                playersMarkedDone++;
            }
            player.setDone(false);
        }
        LOGGER.debug("[LobbyReset] entering the lobby: cleared the Done flag of {} player(s)", playersMarkedDone);
    }

    /**
     * Empties the turn list and sends the empty list to every client as the game returns to the lobby. Report phases
     * send no turn list, so after a reset from one of them each client still held the last turn of the old game, often
     * another player's. The lobby's Done button only acts when no turn is pending or the pending turn is the player's
     * own, so it silently did nothing until that client reconnected.
     */
    private void clearTurnsForLobby() {
        int leftoverTurns = gameManager.getGame().getTurnsList().size();
        gameManager.getGame().setTurnVector(new ArrayList<>());
        gameManager.getGame().resetTurnIndex();
        gameManager.sendCurrentTurns();
        LOGGER.debug("[LobbyReset] entering the lobby: cleared {} leftover turn(s) and sent the empty turn list",
              leftoverTurns);
    }

    /**
     * Collapses redundant pre-end declaration turns. A player makes their player-wide declarations (Nova networks,
     * Variable Range Targeting, crew abandonment, minesweeper activation, demolition charge detonation) once for all
     * their units through a single dialog, so they only need one turn for them - not one per qualifying unit.
     * Infantry-vs-infantry combat is declared per unit and keeps its own turns. This keeps one selectable
     * player-wide-only unit per player as the declarations representative and marks the rest done, so
     * {@link TWGameManager#determineTurnOrder} generates a single declarations turn per player. Must run after
     * {@link TWGameManager#setIneligible} and before {@link TWGameManager#determineTurnOrder}.
     */
    private void collapsePreEndPlayerWideTurns() {
        Set<Integer> representativeChosen = new HashSet<>();
        for (Entity entity : gameManager.getGame().getEntitiesVector()) {
            if (!entity.isSelectableThisTurn() || entity.hasEntityScopedPreEndDeclaration()) {
                continue;
            }
            // Selectable only for player-wide declarations: keep the first per player, collapse the rest to one turn.
            if (!representativeChosen.add(entity.getOwnerId())) {
                entity.setDone(true);
            }
        }
    }
}
