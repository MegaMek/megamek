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

package megamek.common.autoResolve.acar.phase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import megamek.common.alphaStrike.ASRange;
import megamek.common.autoResolve.acar.SimulationManager;
import megamek.common.autoResolve.acar.action.Action;
import megamek.common.autoResolve.acar.action.MoveAction;
import megamek.common.autoResolve.acar.action.MoveToCoverAction;
import megamek.common.autoResolve.acar.handler.MoveActionHandler;
import megamek.common.autoResolve.acar.handler.MoveToCoverActionHandler;
import megamek.common.autoResolve.acar.role.Role;
import megamek.common.autoResolve.component.Formation;
import megamek.common.autoResolve.component.FormationTurn;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.enums.GamePhase;
import megamek.common.units.Entity;

public class MovementPhase extends PhaseHandler {

    public MovementPhase(SimulationManager gameManager) {
        super(gameManager, GamePhase.MOVEMENT);
    }

    @Override
    protected void executePhase() {

        while (getSimulationManager().getGame().hasMoreTurns()) {

            var optTurn = getSimulationManager().getGame().changeToNextTurn();
            if (optTurn.isEmpty()) {
                break;
            }
            var turn = optTurn.get();

            if (turn instanceof FormationTurn formationTurn) {
                var player = getSimulationManager().getGame().getPlayer(formationTurn.playerId());
                getSimulationManager().getGame().getActiveFormations(player)
                      .stream()
                      .filter(f -> f.isEligibleForPhase(getSimulationManager().getGame()
                            .getPhase())) // only eligible formations
                      .findAny()
                      .ifPresent(this::engage);
            }
        }
    }

    private void engage(Formation activeFormation) {
        activeFormation.setDone(true);
        var noMP = activeFormation.getCurrentMovement() <= 0;
        if (noMP) {
            return;
        }

        moveUnit(activeFormation);
    }

    private void moveUnit(Formation activeFormation) {
        var totalMP = activeFormation.getCurrentMovement();
        var action = makeMoveAction(activeFormation, totalMP);
        if (action instanceof MoveAction moveAction) {
            new MoveActionHandler(moveAction, getSimulationManager()).handle();
        } else if (action instanceof MoveToCoverAction moveToCoverAction) {
            new MoveToCoverActionHandler(moveToCoverAction, getSimulationManager()).handle();
        }
    }

    private Action makeMoveAction(Formation activeFormation, int totalMP) {
        if (activeFormation.isWithdrawing()) {
            return withdrawingMovement(activeFormation, totalMP);
        } else {
            return normalMovement(activeFormation, totalMP);
        }
    }

    private MoveAction withdrawingMovement(Formation activeFormation, int totalMP) {
        var direction = -1;
        if (activeFormation.getPosition().coords().getX() > getContext().getBoardSize() / 2) {
            direction = 1;
        }

        var destination = new Coords(activeFormation.getPosition().coords().getX() + (totalMP * direction), 0);
        return new MoveAction(
              activeFormation.getId(),
              -1,
              destination);
    }

    private Action normalMovement(Formation activeFormation, int totalMP) {

        var target = this.selectTarget(activeFormation);

        if (target.isEmpty()) {
            // Could choose to move left or right based on position, or just return a "no movement"
            int boardMid = getContext().getBoardSize() / 2;
            int direction = (activeFormation.getPosition().coords().getX() > boardMid) ? -1 : 1;
            var destination = new Coords(
                  activeFormation.getPosition().coords().getX() + (totalMP * direction),
                  0
            );
            return new MoveAction(activeFormation.getId(), Entity.NONE, destination);
        }

        var role = activeFormation.getRole();
        // 3. We have a target
        Formation targetFormation = target.get();
        int targetId = targetFormation.getId();

        // 4. Compute distance to target
        int distToTarget = activeFormation.getPosition().coords()
              .distance(targetFormation.getPosition().coords());
        var pastRound = getContext().getCurrentRound() - 1;

        var lastTurnItTookDamage = activeFormation.getMemory().getInt("wasDamagedAtRound").orElse(-1);
        var lastTurnItTookDamageTarget = activeFormation.getMemory().getInt("lastAttackerId").orElse(-1);
        // 5. If the formation is damaged and the role wants to disengage, consider running away
        if (lastTurnItTookDamage == pastRound
              && role.disengageIfDamaged()
              && lastTurnItTookDamageTarget == targetFormation.getId()) {
            // Move away from target
            int direction = (targetFormation.getPosition().coords().getX()
                  < activeFormation.getPosition().coords().getX()) ? 1 : -1;

            var destination = new Coords(
                  activeFormation.getPosition().coords().getX() + (totalMP * direction),
                  0
            );
            return new MoveAction(activeFormation.getId(), targetId, destination);
        }

        // 6. Check if formation is damaged and role wants to drop to cover
        // "wasDamagedAtRound" holds the round number, so it is compared with the past round, as above
        if ((lastTurnItTookDamage == pastRound) && role.dropToCoverIfDamaged()) {
            // Attempt to find a tile that provides cover within movement range

            var coverCoords = findCoverTile(activeFormation, totalMP);
            if (coverCoords != null) {
                return new MoveToCoverAction(activeFormation.getId(), targetId, coverCoords);
            }
        }

        // 7. Use the role’s preferred range to position ourselves relative to target
        ASRange preferredRange = role.preferredRange();
        ASRange currentRange = ASRange.fromDistance(distToTarget);

        // If we are too far, move closer; if too close, move away, etc.
        int directionToTarget = (targetFormation.getPosition().coords().getX()
              - activeFormation.getPosition().coords().getX()) > 0 ? 1 : -1;

        // Basic example logic: try to "fix" distance to stay in the preferred bracket
        int moveDistance = 0;
        if (currentRange != preferredRange) {
            // Decide to move closer or further to match the bracket
            boolean shouldCloseIn = currentRange.ordinal() > preferredRange.ordinal();
            // The difference in range brackets can be used to guess how many tiles to move
            // For a finer approach, you might measure exact distances for each bracket
            int bracketDiff = Math.abs(currentRange.ordinal() - preferredRange.ordinal()) * 6;

            // Bound our movement by totalMP, and also by the actual distance
            moveDistance = Math.min(totalMP, bracketDiff);

            // If we’re closing in, we move in the direction of the target; otherwise away
            if (!shouldCloseIn) {
                directionToTarget = -directionToTarget;
            }
        }

        // 8. Check if we should move through cover or avoid it
        // If the role does not like to move through cover at the current range, pick an alternate path
        if (!role.moveThroughCover(currentRange)) {
            // Pseudo-logic: attempt to find a path that does not cross cover
            var safePathCoords = calculatePathAvoidingCover(
                  activeFormation.getPosition().coords(),
                  directionToTarget,
                  moveDistance,
                  totalMP
            );
            if (safePathCoords != null) {
                return new MoveToCoverAction(activeFormation.getId(), targetId, safePathCoords);
            }
        }

        int finalX = activeFormation.getPosition().coords().getX() + (moveDistance * directionToTarget);
        var destination = new Coords(finalX, 0);

        return new MoveAction(activeFormation.getId(), targetId, destination);
    }

    private Coords calculatePathAvoidingCover(Coords coords, int directionToTarget, int moveDistance, int totalMP) {
        if (totalMP == 0) {
            return null;
        }
        var newDistance = Math.min(totalMP / 2, moveDistance);
        return new Coords(coords.getX() + (newDistance * directionToTarget), 0);
    }

    private Coords findCoverTile(Formation activeFormation, int totalMP) {
        // the formation's own place on the board: a formation of several units has no single entity, and an entity
        // has no position of its own in the simulation
        var coord = activeFormation.getPosition().coords();
        var direction = Compute.randomInt(2) == 0 ? -1 : 1;
        if (totalMP > 0) {
            return new Coords(coord.getX() + ((int) (totalMP / 3.0 * 2.0)) * direction, 0);
        }
        return null;
    }

    private Optional<Formation> selectTarget(Formation actingFormation) {
        var game = getSimulationManager().getGame();
        var player = game.getPlayer(actingFormation.getOwnerId());
        var role = actingFormation.getRole(); // The new Role interface

        // Gather possible targets
        var canBeTargets = getSimulationManager().getGame().getActiveDeployedFormations().stream()
              .filter(f -> (actingFormation.getTargetFormationId() == Entity.NONE)
                    || (role.tailTargets() && f.getId() == actingFormation.getTargetFormationId())
                    || !role.tailTargets())
              .filter(f -> game.getPlayer(f.getOwnerId()).isEnemyOf(player))
              .collect(Collectors.toList());

        if (canBeTargets.isEmpty()) {
            return Optional.empty();
        }

        Optional<Formation> lastAttacker = getLastAttacker(actingFormation, role, canBeTargets);
        if (lastAttacker.isPresent()) {
            return lastAttacker;
        }

        // 2. Sort the candidates by distance (closest first, or some logic you already have)
        canBeTargets.sort((f1, f2) -> {
            var d1 = actingFormation.getPosition().coords().distance(f1.getPosition().coords());
            var d2 = actingFormation.getPosition().coords().distance(f2.getPosition().coords());
            return Double.compare(d1, d2);
        });

        // Possibly reduce to a smaller set
        canBeTargets = canBeTargets.subList(0, Math.min(3, canBeTargets.size()));

        // 3. Insert logic for preferring certain enemy roles
        //    For example, if your formations have a getUnitRole() or something similar:
        List<Formation> preferred = new ArrayList<>();
        List<Formation> normal = new ArrayList<>();
        for (var f : canBeTargets) {
            // Suppose each Formation can reveal its role via f.getRole()
            // If the acting formation’s role says this type is a preferred target, add it to 'preferred'
            if (role.preferredTarget(f.getRole().getRole())) {
                preferred.add(f);
            } else {
                normal.add(f);
            }
        }

        // 4. Shuffle or re-sort the sub-lists to add unpredictability if needed
        Collections.shuffle(preferred);
        Collections.shuffle(normal);

        // 5. Possibly factor in "previous target" from your existing logic
        var previousTargetId = actingFormation.getTargetFormationId();
        Optional<Formation> previousTarget = preferred.stream()
              .filter(f -> f.getId() == previousTargetId)
              .findFirst();
        if (previousTarget.isEmpty()) {
            // If not found among 'preferred', maybe look in 'normal'
            previousTarget = normal.stream()
                  .filter(f -> f.getId() == previousTargetId)
                  .findFirst();
        }

        // 6. Return in an order that prioritizes:
        //    1) previous target if it’s in the list
        //    2) any in 'preferred'
        //    3) fallback to 'normal'
        if (previousTarget.isPresent()) {
            return previousTarget;
        } else if (!preferred.isEmpty()) {
            return Optional.of(preferred.getFirst());
        } else if (!normal.isEmpty()) {
            return Optional.of(normal.getFirst());
        }

        return Optional.empty();
    }

    private static Optional<Formation> getLastAttacker(Formation actingFormation, Role role,
          List<Formation> canBeTargets) {
        if (role.targetsLastAttacker()
              && actingFormation.getMemory().getInt("lastAttackerId").orElse(Entity.NONE) != Entity.NONE) {
            var lastAttackerId = actingFormation.getMemory().getInt("lastAttackerId").orElse(Entity.NONE);
            var lastAttacker = canBeTargets.stream()
                  .filter(f -> f.getId() == lastAttackerId)
                  .findFirst();

            if (lastAttacker.isPresent()) {
                var distance = actingFormation.getPosition()
                      .coords()
                      .distance(lastAttacker.get().getPosition().coords());
                var myMove = actingFormation.getCurrentMovement();
                var targetMove = lastAttacker.get().getCurrentMovement();
                var maxDistance = distance - myMove + targetMove;
                var minDistance = distance - myMove - targetMove;
                var range = ASRange.fromDistance(distance);
                var canDamageTargetAtCurrent = actingFormation.hasDamageAtRange(range);
                var canDamageTargetAtMin = actingFormation.hasDamageAtRange(ASRange.fromDistance(minDistance));
                var canDamageTargetAtMax = actingFormation.hasDamageAtRange(ASRange.fromDistance(maxDistance));
                if (canDamageTargetAtMax || canDamageTargetAtMin || canDamageTargetAtCurrent) {
                    // also set the unit as target
                    actingFormation.setTargetFormationId(lastAttackerId);
                    return lastAttacker;
                }
            }
        }
        return Optional.empty();
    }
}
