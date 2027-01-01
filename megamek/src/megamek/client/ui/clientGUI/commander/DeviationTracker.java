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
package megamek.client.ui.clientGUI.commander;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import megamek.common.board.Coords;

/**
 * Planned against actual: at the start of each movement phase the window keeps each unit's projected move; once the
 * unit has moved, its path is laid against the projection, and where it left it by more than a hex, a deviation is
 * marked where they parted and classed from the rule the bot followed: initiative, forced or override.
 */
public final class DeviationTracker {

    /** A unit may stray this many hexes from its projected path before it counts as a deviation. */
    static final int TOLERANCE = 1;

    /**
     * A deviation.
     *
     * @param unitId  the unit
     * @param round   the round
     * @param at      where its path left the projection
     * @param end     where it ended
     * @param kind    how it stands to the player's order
     * @param reason  the bot's reason, in plain words
     */
    public record Deviation(int unitId, int round, Coords at, Coords end, BotReasons.Deviation kind, String reason) {}

    /**
     * One round as it was planned and as it went, for the after-action view and the synchronisation strip.
     *
     * @param round      the round
     * @param starts     where each unit stood when it was projected
     * @param projected  each unit's projected move
     * @param executed   the path each unit took
     * @param deviations where units left their projections
     */
    public record RoundRecord(int round, Map<Integer, Coords> starts, Map<Integer, MoveProjection> projected,
          Map<Integer, List<Coords>> executed, Map<Integer, Deviation> deviations) {}

    private final Map<Integer, RoundRecord> history = new java.util.TreeMap<>();
    private final Map<Integer, MoveProjection> projected = new HashMap<>();
    private final Map<Integer, Coords> starts = new HashMap<>();
    private final Map<Integer, Deviation> deviations = new HashMap<>();
    private final Map<Integer, List<Coords>> executed = new HashMap<>();
    private int round = -1;

    /**
     * Keeps a unit's projection for this round, the first one known before it moves.
     *
     * @param unitId     the unit
     * @param start      where it stands
     * @param projection its projected move
     * @param now        the round
     */
    public synchronized void project(int unitId, Coords start, MoveProjection projection, int now) {
        if (now != round) {
            keepRound();
            round = now;
            projected.clear();
            starts.clear();
            executed.clear();
        }
        projected.putIfAbsent(unitId, projection);
        starts.putIfAbsent(unitId, start);
    }

    /**
     * A unit has moved.
     *
     * @param unitId   the unit
     * @param path     the hexes it went through, the last where it stopped
     * @param decision the rule the bot followed for it this round, if known
     *
     * @return the deviation, if it left its projection
     */
    public synchronized Optional<Deviation> moved(int unitId, List<Coords> path, Optional<BotView.Decision> decision) {
        MoveProjection projection = projected.get(unitId);
        Coords start = starts.get(unitId);
        if ((projection == null) || (start == null) || path.isEmpty()) {
            return Optional.empty();
        }
        executed.put(unitId, List.copyOf(path));
        Coords parted = start;
        Coords first = null;
        for (Coords step : path) {
            if (projection.distanceFrom(step, start) > TOLERANCE) {
                first = step;
                break;
            }
            parted = step;
        }
        if (first == null) {
            deviations.remove(unitId);
            return Optional.empty();
        }
        String rule = decision.map(BotView.Decision::rule).orElse("");
        String detail = decision.map(BotView.Decision::detail).orElse("");
        BotReasons.Deviation kind = BotReasons.deviationOf(rule, detail);
        if (kind == BotReasons.Deviation.NONE) {
            // it followed the order by its own way: its own choice
            kind = BotReasons.Deviation.INITIATIVE;
        }
        Deviation deviation = new Deviation(unitId, round, parted, path.get(path.size() - 1), kind,
              rule.isEmpty() ? "" : BotReasons.sentence(rule, detail));
        deviations.put(unitId, deviation);
        return Optional.of(deviation);
    }

    /** Keeps the round now ending in the history. */
    private void keepRound() {
        if ((round >= 0) && (!projected.isEmpty() || !executed.isEmpty())) {
            Map<Integer, Deviation> ofRound = new HashMap<>();
            deviations.forEach((unitId, deviation) -> {
                if (deviation.round() == round) {
                    ofRound.put(unitId, deviation);
                }
            });
            history.put(round, new RoundRecord(round, Map.copyOf(starts), Map.copyOf(projected),
                  Map.copyOf(executed), Map.copyOf(ofRound)));
        }
    }

    /**
     * @return every round played, as planned and as it went, the round under way last
     */
    public synchronized List<RoundRecord> history() {
        List<RoundRecord> rounds = new ArrayList<>(history.values());
        if ((round >= 0) && !history.containsKey(round)) {
            Map<Integer, Deviation> ofRound = new HashMap<>();
            deviations.forEach((unitId, deviation) -> {
                if (deviation.round() == round) {
                    ofRound.put(unitId, deviation);
                }
            });
            rounds.add(new RoundRecord(round, Map.copyOf(starts), Map.copyOf(projected), Map.copyOf(executed),
                  ofRound));
        }
        return rounds;
    }

    /** @return the deviations of the last round they were marked in */
    public synchronized List<Deviation> deviations() {
        return new ArrayList<>(deviations.values());
    }

    /** @return the unit's last deviation, if it has one */
    public synchronized Optional<Deviation> deviationOf(int unitId) {
        return Optional.ofNullable(deviations.get(unitId));
    }

    /** @return the unit's projection this round */
    public synchronized Optional<MoveProjection> projectionOf(int unitId) {
        return Optional.ofNullable(projected.get(unitId));
    }

}
