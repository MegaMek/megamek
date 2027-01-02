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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderEvents.Type;
import megamek.common.game.Game;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;

/**
 * Turns what changes in the game into the commander's events: the player's units lost, crippled, wounded, overheating
 * or with ammunition at risk, their pilots knocked out, their orders done; enemies found, lost and destroyed. It keeps
 * a little of each unit's last state to see what changed. Only the side's own view of the game is read: an enemy the
 * side does not know of raises nothing.
 */
public final class EventClassifier {

    /** At this heat a Mek risks shutting down. */
    static final int SHUTDOWN_HEAT = 14;
    /** At this heat a Mek carrying ammunition risks an explosion. */
    static final int AMMO_HEAT = 19;

    /** What was last known of one of the player's units. */
    private record Snapshot(boolean lost, UnitHealth.Band health, boolean hot, boolean ammoRisk, boolean knockedOut,
          int waypoints, boolean hadOrders) {}

    private final Supplier<Game> game;
    private final CommanderSide side;
    private final Function<Entity, UnitOrders> orders;
    private final TrackStore tracks;
    private final CommanderEvents events;
    private final Map<Integer, Snapshot> units = new HashMap<>();
    private final Map<Integer, TrackStore.State> contacts = new HashMap<>();

    /**
     * @param game   the side's game
     * @param side   whose units are the player's
     * @param orders each unit's orders as last given
     * @param tracks what the side knows of the enemy
     * @param events where the events go
     */
    public EventClassifier(Supplier<Game> game, CommanderSide side, Function<Entity, UnitOrders> orders,
          TrackStore tracks, CommanderEvents events) {
        this.game = game;
        this.side = side;
        this.orders = orders;
        this.tracks = tracks;
        this.events = events;
    }

    /** Looks at the game again and raises an event for each change that matters. */
    public synchronized void update() {
        Game current = game.get();
        if (current == null) {
            return;
        }
        int round = current.getCurrentRound();
        var phase = current.getPhase();
        java.util.List<Entity> own = new java.util.ArrayList<>(current.getEntitiesVector());
        own.addAll(current.getOutOfGameEntitiesVector());
        for (Entity unit : own) {
            if (!side.isOwnUnit(unit)) {
                continue;
            }
            Snapshot now = snapshot(unit);
            Snapshot before = units.put(unit.getId(), now);
            if (before == null) {
                continue;
            }
            List<Integer> ids = List.of(unit.getId());
            String name = unit.getShortName();
            if (now.lost() && !before.lost()) {
                events.raise(Type.UNIT_DESTROYED, ids, text("destroyed", name), merged("destroyed"), round, phase);
                continue;
            }
            if (now.lost()) {
                continue;
            }
            if ((now.health() == UnitHealth.Band.CRITICAL) && (before.health() != UnitHealth.Band.CRITICAL)) {
                events.raise(Type.UNIT_CRIPPLED, ids, text("crippled", name), merged("crippled"), round, phase);
            } else if ((now.health() == UnitHealth.Band.WOUNDED) && (before.health() == UnitHealth.Band.HEALTHY)) {
                events.raise(Type.UNIT_WOUNDED, ids, text("wounded", name), merged("wounded"), round, phase);
            }
            if (now.ammoRisk() && !before.ammoRisk()) {
                events.raise(Type.AMMO_RISK, ids, text("ammoRisk", name), merged("ammoRisk"), round, phase);
            } else if (now.hot() && !before.hot()) {
                events.raise(Type.SHUTDOWN_RISK, ids, text("hot", name), merged("hot"), round, phase);
            }
            if (now.knockedOut() && !before.knockedOut()) {
                events.raise(Type.PILOT_UNCONSCIOUS, ids, text("knockedOut", name), merged("knockedOut"), round,
                      phase);
            }
            if (before.hadOrders() && !now.hadOrders() && (before.waypoints() > 0)) {
                events.raise(Type.ORDER_COMPLETE, ids, text("complete", name), merged("complete"), round, phase);
            } else if ((now.waypoints() > 0) && (now.waypoints() < before.waypoints())) {
                events.raise(Type.WAYPOINT_REACHED, ids, text("waypoint", name, now.waypoints()), null, round,
                      phase);
            }
        }
        for (TrackStore.Track track : tracks.allTracks()) {
            TrackStore.State before = contacts.put(track.unitId(), track.state());
            if (track.state() == before) {
                continue;
            }
            List<Integer> ids = track.isCurrent() ? List.of(track.unitId()) : List.of();
            if (track.isCurrent() && ((before == null) || (before == TrackStore.State.DROPPED))) {
                events.raise(Type.NEW_CONTACT, ids, text("contact", track.report()), merged("contact"), round, phase);
            } else if ((track.state() == TrackStore.State.LAST_KNOWN) && (before != null) && (before
                  != TrackStore.State.LAST_KNOWN)) {
                events.raise(Type.CONTACT_LOST, List.of(), text("contactLost", track.name(),
                      track.hex().getBoardNum()), merged("contactLost"), round, phase);
            } else if (track.state() == TrackStore.State.DROPPED) {
                Entity gone = current.getOutOfGameEntity(track.unitId());
                if ((gone != null) && (gone.isDestroyed() || gone.isDoomed())) {
                    events.raise(Type.ENEMY_DESTROYED, List.of(), text("enemyDestroyed", track.name()),
                          merged("enemyDestroyed"), round, phase);
                }
            }
        }
    }

    /**
     * A unit order the server refused.
     *
     * @param message the server's reply
     */
    public void refused(String message) {
        Game current = game.get();
        events.raise(Type.CANNOT_COMPLY, List.of(), text("refused", message.trim()), null,
              current.getCurrentRound(), current.getPhase());
    }

    private Snapshot snapshot(Entity unit) {
        boolean lost = unit.isDestroyed() || unit.isDoomed() || (game.get().getEntity(unit.getId()) == null);
        boolean hasAmmo = unit.getAmmo().stream().anyMatch(ammo -> ammo.getUsableShotsLeft() > 0);
        boolean isMek = unit.isMek();
        int heat = unit.getHeat();
        UnitOrders given = orders.apply(unit);
        boolean hadOrders = (given != null) && (given.hasRoute() || given.hasAttackOrder());
        int waypoints = ((given == null) || !given.hasRoute()) ? 0 : given.getRoute().size();
        boolean knockedOut = (unit.getCrew() != null) && unit.getCrew().isUnconscious();
        return new Snapshot(lost, UnitHealth.band(UnitHealth.fraction(unit)),
              (isMek && (heat >= SHUTDOWN_HEAT)) || unit.isShutDown(), isMek && hasAmmo && (heat >= AMMO_HEAT),
              knockedOut, waypoints, hadOrders);
    }

    private static String text(String key, Object... values) {
        return Messages.getString("Commander.event." + key, values);
    }

    /** The text for several units at once, with %d for how many. */
    private static String merged(String key) {
        return Messages.getString("Commander.event." + key + ".many");
    }
}
