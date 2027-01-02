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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.common.HexTarget;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;
import megamek.common.units.Targetable;
import megamek.common.units.UnitLocation;
import megamek.logging.MMLogger;

/**
 * Lets the Commander map show units walking their moves hex by hex instead of jumping to where they stop. The server
 * sends each move's steps; this keeps, for each moving unit, where on its way it is to be drawn now.
 *
 * <p>Under double blind an enemy is shown only from the first step of its move the player's side could see - by line
 * of sight and visual range from one of the side's units - so the walk never shows ground it crossed unseen. Its own
 * side's units always walk the whole way.</p>
 *
 * <p>A move takes {@link #STEP_MILLIS} a hex, a turn in place less, and never more than {@link #MAX_MOVE_MILLIS} in
 * all, so the picture is never far behind the game. When the movement phase ends every walk finishes at once.</p>
 */
public final class MoveAnimator {

    private static final MMLogger LOGGER = MMLogger.create(MoveAnimator.class);

    /** How long a step into the next hex takes to show, in milliseconds. */
    static final long STEP_MILLIS = 110;
    /** How long a turn in place takes to show, in milliseconds. */
    static final long TURN_MILLIS = 50;
    /** No move takes longer than this to show, in milliseconds; a long one goes faster. */
    public static final long MAX_MOVE_MILLIS = 1500;

    /** Whether the player's side could see a hex: by line of sight and visual range from one of its units. */
    public interface Sight {
        boolean canSee(Coords hex, int boardId);
    }

    /**
     * Where a walking unit is drawn: between two hexes, a share of the way along, facing a way.
     *
     * @param from     the hex it is leaving
     * @param to       the hex it is entering (the same hex while it turns in place)
     * @param progress how far from {@code from} to {@code to}, 0 to 1
     * @param facing   the way it faces
     */
    public record Pose(Coords from, Coords to, double progress, int facing) {}

    private record Frame(Coords hex, int facing, long at) {}

    private record Walk(List<Frame> frames) {
        long end() {
            return frames.get(frames.size() - 1).at();
        }
    }

    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;
    private final LongSupplier clock;
    private final Sight sight;
    private final Map<Integer, Walk> walks = new ConcurrentHashMap<>();

    /**
     * @param game        the game
     * @param localPlayer the Commander window's own player, whose side's view the walks keep to
     * @param clock       the time in milliseconds
     */
    public MoveAnimator(Supplier<Game> game, Supplier<Player> localPlayer, LongSupplier clock) {
        this(game, localPlayer, clock, null);
    }

    MoveAnimator(Supplier<Game> game, Supplier<Player> localPlayer, LongSupplier clock, @Nullable Sight sight) {
        this.game = game;
        this.localPlayer = localPlayer;
        this.clock = clock;
        this.sight = (sight != null) ? sight : this::sideCanSee;
    }

    /**
     * A unit has moved: starts showing its walk.
     *
     * @param unit   the unit as it is now, where it stopped
     * @param before the unit as it was before the move, or {@code null} if this player did not have it
     * @param steps  the move's steps, as the server sent them
     *
     * @return the hexes of the walk that is shown, from its first to where the unit stopped; empty when none is shown,
     *       as for an enemy the side saw none of the way
     */
    public List<UnitLocation> unitMoved(Entity unit, @Nullable Entity before, List<UnitLocation> steps) {
        List<UnitLocation> shown;
        try {
            shown = shownSteps(unit, before, steps);
        } catch (RuntimeException failure) {
            // this runs as the server's update comes in: a walk not shown must never stop the update
            LOGGER.warn("Could not work out the walk of {}: {}", unit.getDisplayName(), failure.toString());
            shown = List.of();
        }
        if (shown.size() < 2) {
            walks.remove(unit.getId());
            return List.of();
        }
        long moveMillis = 0;
        for (int index = 1; index < shown.size(); index++) {
            moveMillis += stepMillis(shown.get(index - 1), shown.get(index));
        }
        double speedUp = Math.max(1.0, (double) moveMillis / MAX_MOVE_MILLIS);
        long now = clock.getAsLong();
        List<Frame> frames = new ArrayList<>();
        double at = now;
        frames.add(new Frame(shown.get(0).coords(), shown.get(0).facing(), now));
        for (int index = 1; index < shown.size(); index++) {
            at += stepMillis(shown.get(index - 1), shown.get(index)) / speedUp;
            frames.add(new Frame(shown.get(index).coords(), shown.get(index).facing(), Math.round(at)));
        }
        walks.put(unit.getId(), new Walk(frames));
        return shown;
    }

    /**
     * @param unitId a unit
     *
     * @return where it is drawn now if it is walking, else empty (drawn where it stands)
     */
    public Optional<Pose> poseOf(int unitId) {
        Walk walk = walks.get(unitId);
        if (walk == null) {
            return Optional.empty();
        }
        long now = clock.getAsLong();
        if (now >= walk.end()) {
            walks.remove(unitId, walk);
            return Optional.empty();
        }
        List<Frame> frames = walk.frames();
        int next = 1;
        while ((next < frames.size() - 1) && (frames.get(next).at() <= now)) {
            next++;
        }
        Frame from = frames.get(next - 1);
        Frame to = frames.get(next);
        long span = Math.max(1, to.at() - from.at());
        double progress = Math.max(0, Math.min(1, (double) (now - from.at()) / span));
        // a unit turns to face the next hex as it sets off, and takes the new facing halfway through a turn in place
        int facing = from.hex().equals(to.hex()) ? ((progress < 0.5) ? from.facing() : to.facing()) : to.facing();
        return Optional.of(new Pose(from.hex(), to.hex(), progress, facing));
    }

    /**
     * @return {@code true} while any unit is walking, so the map keeps repainting
     */
    public boolean isAnimating() {
        long now = clock.getAsLong();
        walks.values().removeIf(walk -> now >= walk.end());
        return !walks.isEmpty();
    }

    /**
     * Ends every walk: each unit is drawn where it stopped, as when the movement phase is over.
     */
    public void finishAll() {
        walks.clear();
    }

    /**
     * The part of a move the player's side may see, with the hex it started from first when the side saw it there.
     */
    List<UnitLocation> shownSteps(Entity unit, @Nullable Entity before, List<UnitLocation> steps) {
        if (steps.isEmpty()) {
            return List.of();
        }
        Game currentGame = game.get();
        Player player = localPlayer.get();
        boolean hadStart = (before != null) && (before.getPosition() != null);
        List<UnitLocation> all = new ArrayList<>();
        if (hadStart) {
            all.add(new UnitLocation(unit.getId(), before.getPosition(), before.getFacing(), before.getElevation(),
                  before.getBoardId()));
        }
        all.addAll(steps);
        boolean doubleBlind = currentGame.getOptions().booleanOption(OptionsConstants.ADVANCED_DOUBLE_BLIND);
        boolean isEnemy = (player != null) && unit.getOwner().isEnemyOf(player);
        if (!doubleBlind || !isEnemy) {
            return all;
        }
        // an enemy the side already saw where it stood walks the whole way; one only now in sight (this player did
        // not have it before) is shown from the first step the side could see
        boolean seenAtStart = hadStart && EntityVisibilityUtils.detectedOrHasVisual(player, currentGame, before)
              && ((before.getGame() == null) || !EntityVisibilityUtils.onlyDetectedBySensors(player, before));
        if (seenAtStart) {
            return all;
        }
        for (int index = hadStart ? 1 : 0; index < all.size(); index++) {
            UnitLocation step = all.get(index);
            if (sight.canSee(step.coords(), step.boardId())) {
                return all.subList(index, all.size());
            }
        }
        return List.of();
    }

    private static long stepMillis(UnitLocation from, UnitLocation to) {
        return from.coords().equals(to.coords()) ? TURN_MILLIS : STEP_MILLIS;
    }

    /** Whether one of the side's units could see the hex, by eye: sensors give a return, not a picture. */
    private boolean sideCanSee(Coords hex, int boardId) {
        Game currentGame = game.get();
        Player player = localPlayer.get();
        if (player == null) {
            return false;
        }
        HexTarget target = new HexTarget(hex, boardId, Targetable.TYPE_HEX_CLEAR);
        for (Entity watcher : currentGame.getEntitiesVector()) {
            if ((watcher.getPosition() == null) || watcher.isDestroyed() || watcher.isDoomed()
                  || (watcher.getCrew() == null) || watcher.getOwner().isEnemyOf(player)
                  || (watcher.getBoardId() != boardId)) {
                continue;
            }
            try {
                if (Compute.canSee(currentGame, watcher, target, false, null, null)) {
                    return true;
                }
            } catch (RuntimeException failure) {
                // a sight line the rules cannot work out from this client's view counts as not seen
            }
        }
        return false;
    }
}
