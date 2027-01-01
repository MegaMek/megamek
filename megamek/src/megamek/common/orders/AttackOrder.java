/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.common.orders;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;

import jakarta.annotation.Nullable;
import megamek.common.board.Coords;

/**
 * A player's order for one bot unit to attack one enemy: the unit closes to a good range for its weapons, follows the
 * enemy as it moves and prefers to shoot it. When the enemy is out of sight the unit goes to where its side last saw
 * it; when the enemy is destroyed, or is not found there, the order is done.
 *
 * <p>Where the enemy was last seen is only ever what the ordered unit's own side saw: the bot writes it from its own
 * view of the board, never from the server's, so the order cannot give away a hidden enemy.</p>
 *
 * <p>Given on the move, the order only says whom to shoot: the unit keeps to its route and fires at the enemy
 * whenever it is in range, never leaving the route to close on it or to look for it.</p>
 *
 * <p>Immutable, and a plain class rather than a record, as the save format uses XStream.</p>
 */
public final class AttackOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = -2215583187240946017L;

    private final int targetId;
    // where the ordered unit's side last saw the target, or null when it has not been noted yet
    private final Coords lastSeen;
    private final int lastSeenRound;
    // true when the unit keeps to its route and only prefers to shoot the target; false in a save made before
    private final boolean onTheMove;

    /**
     * @param targetId the enemy unit to attack
     */
    public AttackOrder(int targetId) {
        this(targetId, null, UnitOrders.NO_ROUND);
    }

    /**
     * @param targetId the enemy unit to shoot
     *
     * @return an order to shoot it on the move: the unit keeps to its route
     */
    public static AttackOrder onTheMove(int targetId) {
        return new AttackOrder(targetId, null, UnitOrders.NO_ROUND, true);
    }

    /**
     * @param targetId      the enemy unit to attack
     * @param lastSeen      where the ordered unit's side last saw it, or {@code null}
     * @param lastSeenRound the round it was last seen in, or {@link UnitOrders#NO_ROUND}
     */
    public AttackOrder(int targetId, @Nullable Coords lastSeen, int lastSeenRound) {
        this(targetId, lastSeen, lastSeenRound, false);
    }

    /**
     * @param targetId      the enemy unit to attack
     * @param lastSeen      where the ordered unit's side last saw it, or {@code null}
     * @param lastSeenRound the round it was last seen in, or {@link UnitOrders#NO_ROUND}
     * @param onTheMove     {@code true} to keep to the route and only prefer to shoot the target
     */
    public AttackOrder(int targetId, @Nullable Coords lastSeen, int lastSeenRound, boolean onTheMove) {
        this.targetId = targetId;
        this.lastSeen = lastSeen;
        this.lastSeenRound = lastSeenRound;
        this.onTheMove = onTheMove;
    }

    /**
     * @return {@code true} when the unit keeps to its route and fires at the target whenever it is in range, never
     *       moving to close on it
     */
    public boolean isOnTheMove() {
        return onTheMove;
    }

    /**
     * @return the ID of the enemy unit to attack
     */
    public int getTargetId() {
        return targetId;
    }

    /**
     * @return where the ordered unit's side last saw the target, or empty when not noted yet
     */
    public Optional<Coords> getLastSeen() {
        return Optional.ofNullable(lastSeen);
    }

    /**
     * @return the round the target was last seen in, or {@link UnitOrders#NO_ROUND}
     */
    public int getLastSeenRound() {
        return lastSeenRound;
    }

    /**
     * @param hex   where the target is seen now
     * @param round the current round
     *
     * @return this order with the sighting noted
     */
    public AttackOrder seenAt(Coords hex, int round) {
        return new AttackOrder(targetId, Objects.requireNonNull(hex), round, onTheMove);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return (other instanceof AttackOrder order) && (targetId == order.targetId)
              && Objects.equals(lastSeen, order.lastSeen) && (lastSeenRound == order.lastSeenRound)
              && (onTheMove == order.onTheMove);
    }

    @Override
    public int hashCode() {
        return Objects.hash(targetId, lastSeen, lastSeenRound, onTheMove);
    }

    @Override
    public String toString() {
        return "Attack[" + targetId + (onTheMove ? " on the move" : "") + ((lastSeen == null) ? ""
              : " seen " + lastSeen.getBoardNum() + " r" + lastSeenRound) + ']';
    }
}
