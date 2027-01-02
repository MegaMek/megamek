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
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;

/**
 * What the player's side knows of each enemy, as an operations display keeps tracks: seen now, a sensor return only,
 * last known (where and how long ago), or dropped. It is fed only from the side's own view of the game - the units the
 * server lets it see - so double blind is never broken: an enemy the side has not detected never gets a track, and a
 * track keeps only what was known when it was last seen.
 *
 * <p>Only the knowing lives here; the map and the event list draw it.</p>
 */
public final class TrackStore {

    /** What is known of an enemy now. */
    public enum State {
        /** Seen this phase, by eye. */
        SEEN,
        /** Only a sensor return: its kind and name are not known. */
        SENSOR,
        /** No longer seen: where it was, and how long ago. */
        LAST_KNOWN,
        /** Given up: too old, destroyed, found gone, or dropped by the player. Kept for the record only. */
        DROPPED
    }

    /** How the side came to know of an enemy. */
    public enum How {
        /** One of the player's own units saw it. */
        EYE,
        /** On sensors only. */
        SENSOR,
        /** A teammate's unit saw it and shared it. */
        REPORT,
        /** Without double blind every unit on the board is known. */
        OPEN;

        /** @return how, in the contact reports */
        public String displayName() {
            return Messages.getString("Commander.track.how." + name());
        }
    }

    /**
     * A track.
     *
     * @param unitId      the enemy's unit
     * @param contact     the track's number, as a sensor return is named ("Contact 3")
     * @param state       what is known now
     * @param hex         where it is, or was last known
     * @param facing      the way it faced then, or -1
     * @param name        its name, or a generic one while it is a sensor return
     * @param glyph       its kind in one letter, or "?" while it is a sensor return
     * @param round       the round it was last seen or detected
     * @param phase       the phase it was last seen or detected
     * @param firstRound  the round it was first known
     * @param spotter     the side's unit that saw or detected it, or {@code null}
     * @param spotterName that unit's name, or an empty text
     * @param how         how it was known
     * @param runMp       how far it can move in a round, for its reach ring once it is lost
     * @param unit        the enemy as last known, for its reach; never newer than that
     */
    public record Track(int unitId, int contact, State state, Coords hex, int facing, String name, String glyph,
          int round, GamePhase phase, int firstRound, @Nullable Integer spotter, String spotterName, How how,
          int runMp, Entity unit) {

        /**
         * @return how many rounds ago it was last seen, 0 while it is seen
         */
        public int age(int currentRound) {
            return Math.max(0, currentRound - round);
        }

        /** @return {@code true} while it is seen or detected now */
        public boolean isCurrent() {
            return (state == State.SEEN) || (state == State.SENSOR);
        }

        /**
         * @return the contact report: who saw it, where, when and how, such as "Archer ARC-2R seen by Hunchback at
         *       0812, round 4, by eye"
         */
        public String report() {
            String where = hex.getBoardNum();
            if (spotter == null) {
                return Messages.getString("Commander.track.reportNoSpotter", name, where, round, how.displayName());
            }
            return Messages.getString("Commander.track.report", name, spotterName, where, round, how.displayName());
        }

        /** @return the age badge of a lost track, such as "-2R" */
        public String ageBadge(int currentRound) {
            return Messages.getString("Commander.track.age", age(currentRound));
        }
    }

    /** Finds which of the side's units sees an enemy, for the contact report. */
    public interface Spotter {
        /**
         * @param enemy an enemy the side sees or detects
         *
         * @return the side's unit that sees it, nearest first, or nothing when none of them does (a teammate's view)
         */
        Optional<Entity> spotterOf(Entity enemy);
    }

    /** By default a lost track is dropped after this many rounds. */
    public static final int DEFAULT_DROP_ROUNDS = 3;

    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;
    private final CommanderSide side;
    private final Spotter spotter;
    private final Predicate<Coords> watchedByTheSide;
    private final IntSupplier dropAfterRounds;
    private final Map<Integer, Track> tracks = new LinkedHashMap<>();
    private final List<String> reports = new CopyOnWriteArrayList<>();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private int nextContact = 1;

    /**
     * @param game             the side's game, as the server lets it see
     * @param localPlayer      the window's player
     * @param side             who is the enemy
     * @param spotter          which of the side's units sees an enemy
     * @param watchedByTheSide whether a unit of the side can see a hex now, to find a lost enemy gone from it
     * @param dropAfterRounds  after how many rounds unseen a track is dropped
     */
    public TrackStore(Supplier<Game> game, Supplier<Player> localPlayer, CommanderSide side, Spotter spotter,
          Predicate<Coords> watchedByTheSide, IntSupplier dropAfterRounds) {
        this.game = game;
        this.localPlayer = localPlayer;
        this.side = side;
        this.spotter = spotter;
        this.watchedByTheSide = watchedByTheSide;
        this.dropAfterRounds = dropAfterRounds;
    }

    /**
     * Brings the tracks up to date with what the side sees now. Called when units change and when the phase changes.
     */
    public synchronized void refresh() {
        Game current = game.get();
        Player player = localPlayer.get();
        if ((current == null) || (player == null)) {
            return;
        }
        boolean changed = false;
        java.util.Set<Integer> known = new java.util.HashSet<>();
        for (Entity unit : current.getEntitiesVector()) {
            if ((unit.getPosition() == null) || !side.isEnemy(unit) || unit.isDestroyed() || unit.isDoomed()) {
                continue;
            }
            boolean sensorOnly = EntityVisibilityUtils.onlyDetectedBySensors(player, unit);
            if (!sensorOnly && !EntityVisibilityUtils.detectedOrHasVisual(player, current, unit)) {
                continue;
            }
            known.add(unit.getId());
            changed |= sighted(current, unit, sensorOnly);
        }
        int round = current.getCurrentRound();
        int dropAfter = dropAfterRounds.getAsInt();
        for (Track track : List.copyOf(tracks.values())) {
            if (known.contains(track.unitId()) || (track.state() == State.DROPPED)) {
                continue;
            }
            Entity gone = current.getOutOfGameEntity(track.unitId());
            if ((gone != null) && (gone.isDestroyed() || gone.isDoomed())) {
                changed |= drop(track, "Commander.track.destroyed");
            } else if (track.isCurrent()) {
                // lost from sight: kept where it was last known
                put(new Track(track.unitId(), track.contact(), State.LAST_KNOWN, track.hex(), track.facing(),
                      track.name(), track.glyph(), track.round(), track.phase(), track.firstRound(),
                      track.spotter(), track.spotterName(), track.how(), track.runMp(), track.unit()));
                reports.add(Messages.getString("Commander.track.lost", track.name(), track.hex().getBoardNum(),
                      track.round()));
                changed = true;
            } else if (track.age(round) > dropAfter) {
                changed |= drop(track, "Commander.track.tooOld");
            } else if (((track.round() != round) || (track.phase() != current.getPhase()))
                  && watchedByTheSide.test(track.hex()) && current.getEntitiesVector(track.hex()).stream()
                  .noneMatch(unit -> unit.getId() == track.unitId())) {
                // a unit of the side looks at the hex and it is empty: the enemy has gone from there (not in the
                // phase it was lost, when the hex is empty only because the enemy has just left it)
                changed |= drop(track, "Commander.track.notThere");
            }
        }
        if (changed) {
            listeners.forEach(Runnable::run);
        }
    }

    /** An enemy seen or detected now: a new track, or the old one brought up to date. */
    private boolean sighted(Game current, Entity unit, boolean sensorOnly) {
        Track before = tracks.get(unit.getId());
        State state = sensorOnly ? State.SENSOR : State.SEEN;
        boolean doubleBlind = current.getOptions().booleanOption(
              megamek.common.options.OptionsConstants.ADVANCED_DOUBLE_BLIND);
        if ((before != null) && (before.state() == state) && before.hex().equals(unit.getPosition())
              && (before.facing() == unit.getFacing()) && (before.round() == current.getCurrentRound())
              && (before.phase() == current.getPhase())) {
            return false;
        }
        int contact = (before == null) ? nextContact++ : before.contact();
        Integer spotterId = null;
        String spotterName = "";
        How how = doubleBlind ? (sensorOnly ? How.SENSOR : How.REPORT) : How.OPEN;
        boolean moved = (before == null) || !before.hex().equals(unit.getPosition()) || (before.state() != state);
        if (doubleBlind && !moved && (before.spotter() != null)) {
            // still in the same hex: the same unit still has it
            spotterId = before.spotter();
            spotterName = before.spotterName();
            how = before.how();
        } else if (doubleBlind) {
            Optional<Entity> seer = spotter.spotterOf(unit);
            if (seer.isPresent()) {
                spotterId = seer.get().getId();
                spotterName = seer.get().getShortName();
                // the commanded side's own units see by eye; a teammate's report is shared
                how = sensorOnly ? How.SENSOR : ((side.isOwnUnit(seer.get())
                      || (seer.get().getOwnerId() == localPlayer.get().getId())) ? How.EYE : How.REPORT);
            }
        }
        String name = sensorOnly ? Messages.getString("Commander.track.contact", contact) : unit.getShortName();
        String glyph = sensorOnly ? "?" : CommanderSymbols.glyphOf(unit);
        Track track = new Track(unit.getId(), contact, state, unit.getPosition(), sensorOnly ? -1 : unit.getFacing(),
              name, glyph, current.getCurrentRound(), current.getPhase(), (before == null) ? current.getCurrentRound()
              : before.firstRound(), spotterId, spotterName, how, Math.max(0, unit.getRunMP()), unit);
        put(track);
        if ((before == null) || !before.isCurrent() || (before.state() != state)) {
            // a new contact, one found again, or one now seen by eye: a contact report
            reports.add(track.report());
        }
        return true;
    }

    private boolean drop(Track track, String reasonKey) {
        put(new Track(track.unitId(), track.contact(), State.DROPPED, track.hex(), track.facing(), track.name(),
              track.glyph(), track.round(), track.phase(), track.firstRound(), track.spotter(), track.spotterName(),
              track.how(), track.runMp(), track.unit()));
        reports.add(Messages.getString(reasonKey, track.name(), track.hex().getBoardNum()));
        return true;
    }

    private void put(Track track) {
        tracks.put(track.unitId(), track);
    }

    /**
     * The player drops a lost track by hand.
     *
     * @param unitId the track's unit
     */
    public synchronized void dropByHand(int unitId) {
        Track track = tracks.get(unitId);
        if ((track != null) && (track.state() == State.LAST_KNOWN)) {
            drop(track, "Commander.track.droppedByHand");
            listeners.forEach(Runnable::run);
        }
    }

    /** @return the tracks still on the map: seen, sensor returns and last known */
    public synchronized List<Track> tracks() {
        return tracks.values().stream().filter(track -> track.state() != State.DROPPED).toList();
    }

    /**
     * @param state a state
     *
     * @return the tracks in that state
     */
    public synchronized List<Track> tracks(State state) {
        return tracks.values().stream().filter(track -> track.state() == state).toList();
    }

    /** @return every track, dropped ones too, for the enemy roster and the record */
    public synchronized Collection<Track> allTracks() {
        return List.copyOf(tracks.values());
    }

    /**
     * @return the unit's track, if the side has ever known it
     */
    public synchronized Optional<Track> track(int unitId) {
        return Optional.ofNullable(tracks.get(unitId));
    }

    /** @return the contact reports, oldest first */
    public List<String> reports() {
        return new ArrayList<>(reports);
    }

    /**
     * @param listener called after the tracks change
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }
}
