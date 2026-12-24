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

package megamek.server.totalWarfare;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import megamek.client.ui.Messages;
import megamek.common.Report;
import megamek.common.enums.GamePhase;
import megamek.common.game.Game;
import megamek.common.interfaces.IEntityRemovalConditions;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.units.Entity;
import megamek.common.units.MekWarrior;
import megamek.logging.MMLogger;
import megamek.server.ServerLobbyHelper;

/** Handles lethal conditions at deployment and during play. */
final class PlanetaryConditionsHandler extends AbstractTWRuleHandler {
    private static final MMLogger LOGGER = MMLogger.create(PlanetaryConditionsHandler.class);

    PlanetaryConditionsHandler(TWGameManager gameManager) {
        super(gameManager);
    }

    /** Scenario placements bypass the deployment phase, but still have to survive their starting hex. */
    void checkScenarioDeployments() {
        Game game = getGame();
        for (Entity entity : game.getEntitiesVector()) {
            if (isExposedToConditions(entity) && (entity.getTractor() == Entity.NONE)
                  && game.hasBoardLocation(entity.getPosition(), entity.getBoardId())
                  && (game.getPlanetaryConditions().whyDeploymentDoomed(entity, game, game.getBoard(entity),
                        entity.getPosition(), entity.getElevation(), entity.isAssaultDropInProgress()) != null)) {
                excludeFromDeployment(entity);
            }
        }
    }

    /** Remove impossible automatic entries before counting observers and allocating turns. */
    void excludeImpossibleDeployments(GamePhase phase) {
        Game game = getGame();
        for (Entity entity : game.getEntitiesVector()) {
            if ((!entity.wasNeverDeployed() && !entity.isAero()) || !entity.shouldDeploy(game.getRoundCount())
                  || entity.isTransported() || !game.hasEntity(entity.getId())) {
                continue;
            }
            boolean automatic = phase.isDeployment() ? (entity.getOwner().isBot() || !entity.wasNeverDeployed())
                  : Game.rulesManager.getRulesGame().canWalkOnThisRound(entity);
            if (automatic && !DeploymentServerHelper.canSurviveDeployment(game, entity)) {
                excludeFromDeployment(entity);
            }
        }
    }

    /**
     * Automatic placements have no Remove button. Leaving a unit that can never enter in the live list would
     * prevent a battlefield-control victory and offer the enemy an intact unit in scenario salvage. Passengers
     * and trailers have no independent deployment turns, so remove them with their carrier, not as casualties.
     */
    void excludeFromDeployment(Entity entity) {
        Game game = getGame();
        LOGGER.info("[Deploy] Excluding {} due to lethal conditions", entity.getShortName());
        gameManager.sendServerChat(entity.getOwnerId(), Messages.getString("DeploymentDisplay.lethalConditionsExcluded",
              entity.getShortName()));
        // An aircraft that already flew off the map is not exposed, but its earlier sortie must still count.
        if (!entity.isDeployed() && !entity.wasNeverDeployed() && entity.isAero()) {
            removeShelteredPassengers(entity);
            gameManager.send(gameManager.createRemoveEntityPacket(entity.getId(),
                  IEntityRemovalConditions.REMOVE_IN_RETREAT));
            game.removeEntity(entity.getId(), IEntityRemovalConditions.REMOVE_IN_RETREAT);
            return;
        }
        removeDeploymentGroup(entity);
    }

    private void removeDeploymentGroup(Entity entity) {
        Game game = getGame();
        Set<Entity> excluded = new LinkedHashSet<>();
        collectDeploymentGroup(entity, excluded);
        List<Integer> ids = excluded.stream().map(Entity::getId).toList();
        Set<Entity> disconnected = ServerLobbyHelper.performC3Disconnect(game, excluded);
        disconnected.removeAll(excluded);
        disconnected.forEach(unit -> gameManager.entityUpdate(unit.getId()));
        gameManager.send(gameManager.createRemoveEntityPacket(ids, game.getForces().removeEntityFromForces(excluded),
              IEntityRemovalConditions.REMOVE_NEVER_JOINED));
        game.removeEntities(ids, IEntityRemovalConditions.REMOVE_NEVER_JOINED);
    }

    private void collectDeploymentGroup(Entity entity, Set<Entity> excluded) {
        Game game = getGame();
        if ((entity == null) || !excluded.add(entity)) {
            return;
        }
        for (Entity passenger : entity.getLoadedUnits()) {
            collectDeploymentGroup(passenger, excluded);
        }
        for (int trailerId : entity.getAllTowedUnits()) {
            collectDeploymentGroup(game.getEntity(trailerId), excluded);
        }
    }

    // Don't turn a prior combat loss into a total loss, or kill reserves awaiting their deployment round.
    private boolean isExposedToConditions(Entity entity) {
        return entity.isDeployed() && !entity.isDoomed() && !entity.isDestroyed()
              && !((entity instanceof MekWarrior pilot) && (pilot.getPickedUpById() != Entity.NONE))
              && !entity.isTransported() && (entity.getPosition() != null);
    }

    private boolean cannotSurviveAtmosphere(Entity entity) {
        Game game = getGame();
        return !entity.isOffBoard() && game.isOnAtmosphericMap(entity)
              && entity.doomedInAtmosphere() && (entity.getAltitude() == 0);
    }

    private boolean cannotSurviveSpace(Entity entity) {
        return !entity.isOffBoard() && entity.isSpaceborne() && entity.doomedInSpace();
    }

    void checkForConditionDeath() {
        Game game = getGame();
        PlanetaryConditions conditions = game.getPlanetaryConditions();
        for (Entity entity : game.inGameTWEntities()) {
            if (!isExposedToConditions(entity)) {
                continue;
            }
            String reason = conditions.whyDoomedApartFromWind(entity, game);
            if (reason != null) {
                addReport(new Report(6015).subject(entity.getId()).addDesc(entity).add(reason));
                addReport(gameManager.destroyEntity(entity, reason, true, false));
                continue;
            }
            String wind = conditions.whyProhibitedByWind(entity);
            if ((wind != null) && !cannotSurviveAtmosphere(entity) && !cannotSurviveSpace(entity)) {
                // TO:AR p.55: remove it from play, but leave survival to the campaign GM.
                entity.setRemovedByWind(true);
                addReport(gameManager.destroyEntity(entity, wind, true, false));
            }
        }
    }

    /**
     * Check to see if anyone dies due to being in atmosphere.
     */
    void checkForAtmosphereDeath() {
        Game game = getGame();
        for (Entity entity : game.inGameTWEntities()) {
            if (isExposedToConditions(entity) && cannotSurviveAtmosphere(entity)) {
                addReport(new Report(6016).subject(entity.getId()).addDesc(entity));
                addReport(gameManager.destroyEntity(entity, "being in atmosphere where it can't survive", true, false));
            }
        }
    }

    void checkForSpaceDeath() {
        Game game = getGame();
        for (Entity entity : game.inGameTWEntities()) {
            if (isExposedToConditions(entity) && cannotSurviveSpace(entity)) {
                addReport(new Report(6017).subject(entity.getId()).addDesc(entity));
                addReport(gameManager.destroyEntity(entity, "being in space where it can't survive", true, false));
            }
        }
    }

    /** Protected occupants leave with the carrier, without a crash roll or an independent wind loss. */
    void removeShelteredPassengers(Entity carrier) {
        Game game = getGame();
        List<Entity> passengers = new ArrayList<>(carrier.getLoadedUnits());
        for (int id : carrier.getPickedUpMekWarriors()) {
            Entity pilot = game.getEntity(id);
            if (pilot != null) {
                passengers.add(pilot);
            }
        }
        for (Entity passenger : passengers) {
            if (!game.hasEntity(passenger.getId()) || passenger.isDoomed() || passenger.isDestroyed()) {
                continue;
            }
            int condition = passenger.isCaptured() ? IEntityRemovalConditions.REMOVE_CAPTURED
                  : IEntityRemovalConditions.REMOVE_IN_RETREAT;
            game.removeEntity(passenger.getId(), condition);
            gameManager.send(gameManager.createRemoveEntityPacket(passenger.getId(), condition));
            removeShelteredPassengers(passenger);
        }
    }
}
