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
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongSupplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.enums.GamePhase;

/**
 * The events that need the commander's eye, as an operations centre classes them: three priorities, told by shape and
 * number as well as colour (P1 a filled square "1", P2 a triangle "2", P3 a circle). P1 events stay pinned until the
 * commander acknowledges them. Events of one kind in the same phase are merged ("3 units overheating"), and each round
 * raises only a few toasts: the rest are merged into one. Each kind of event can be set to be only logged, to raise a
 * toast, or to pause the game.
 *
 * <p>Only the events live here; the alert list, the markers and the toasts draw them.</p>
 */
public final class CommanderEvents {

    /** How urgent an event is. */
    public enum Priority {
        /** Must be seen now: a unit lost or about to be, the bot overriding an order, a question. */
        P1,
        /** A warning: a new contact, a risk, an order that cannot be done. */
        P2,
        /** News: an order complete, a waypoint reached, a contact lost. */
        P3;

        /** @return 1, 2 or 3 */
        public int number() {
            return ordinal() + 1;
        }
    }

    /** What an event can offer the commander to do about it, besides looking and acknowledging. */
    public enum Remedy {
        /** Give the unit a new route. */
        REROUTE,
        /** Give the unit a new target. */
        RETARGET,
        /** Cancel the unit's orders. */
        CANCEL,
        /** Let the bot go ahead, as it asks. */
        CONFIRM,
        /** Hold the unit where it is. */
        HOLD;

        /** @return the button's text */
        public String displayName() {
            return Messages.getString("Commander.event.remedy." + name());
        }
    }

    /** The kinds of event, each with its priority and what can be done about it. */
    public enum Type {
        UNIT_DESTROYED(Priority.P1, null),
        UNIT_CRIPPLED(Priority.P1, Remedy.HOLD),
        AMMO_RISK(Priority.P1, Remedy.HOLD),
        PILOT_UNCONSCIOUS(Priority.P1, null),
        BOT_OVERRIDE(Priority.P1, Remedy.CANCEL),
        CONSENT_REQUEST(Priority.P1, Remedy.CONFIRM),
        LOSS_THRESHOLD(Priority.P1, Remedy.CONFIRM),
        NEW_CONTACT(Priority.P2, Remedy.RETARGET),
        SHUTDOWN_RISK(Priority.P2, Remedy.HOLD),
        CANNOT_COMPLY(Priority.P2, Remedy.REROUTE),
        AREA_ENTERED(Priority.P2, null),
        OBJECTIVE_LOST(Priority.P2, null),
        UNIT_WOUNDED(Priority.P3, null),
        ENEMY_DESTROYED(Priority.P3, null),
        CONTACT_LOST(Priority.P3, null),
        ORDER_COMPLETE(Priority.P3, null),
        WAYPOINT_REACHED(Priority.P3, null),
        PLAN_CHANGED(Priority.P3, null);

        private final Priority priority;
        private final @Nullable Remedy remedy;

        Type(Priority priority, @Nullable Remedy remedy) {
            this.priority = priority;
            this.remedy = remedy;
        }

        /** @return how urgent this kind of event is */
        public Priority priority() {
            return priority;
        }

        /** @return what can be done about it, if anything */
        public Optional<Remedy> remedy() {
            return Optional.ofNullable(remedy);
        }

        /** @return the kind's name in the settings */
        public String displayName() {
            return Messages.getString("Commander.event.type." + name());
        }

        /** @return how this kind is handled unless the commander chooses otherwise: toasts for P1, the log else */
        public Policy defaultPolicy() {
            return (priority == Priority.P1) ? Policy.TOAST : Policy.LOG;
        }
    }

    /** What happens when an event of a kind comes. */
    public enum Policy {
        /** Only in the alert list. */
        LOG,
        /** In the list, and a toast near where the commander looks. */
        TOAST,
        /** A toast, and the game pauses. */
        AUTO_PAUSE;

        /** @return the setting's name */
        public String displayName() {
            return Messages.getString("Commander.event.policy." + name());
        }
    }

    /**
     * An event.
     *
     * @param id           its number, in the order they came
     * @param type         its kind
     * @param unitIds      the units it is about, the first the one to jump to
     * @param text         what happened, as the list says it
     * @param round        the round it came in
     * @param phase        the phase it came in
     * @param time         when it came, in milliseconds
     * @param acknowledged {@code true} once the commander has seen it
     * @param toasted      {@code true} if it raised a toast
     * @param acknowledgedAt when it was acknowledged, in milliseconds, or -1
     * @param dismissed    {@code true} once it has left the list: dismissed, or gone by itself
     */
    public record Event(int id, Type type, List<Integer> unitIds, String text, int round, GamePhase phase, long time,
          boolean acknowledged, boolean toasted, long acknowledgedAt, boolean dismissed) {

        Event(int id, Type type, List<Integer> unitIds, String text, int round, GamePhase phase, long time,
              boolean acknowledged, boolean toasted) {
            this(id, type, unitIds, text, round, phase, time, acknowledged, toasted, -1, false);
        }

        private Event acknowledgedAt(long when) {
            return new Event(id, type, unitIds, text, round, phase, time, true, toasted, when, dismissed);
        }

        private Event dismiss() {
            return new Event(id, type, unitIds, text, round, phase, time, acknowledged, toasted,
                  acknowledged ? acknowledgedAt : -1, true);
        }

        /** @return its priority */
        public Priority priority() {
            return type.priority();
        }

        /** @return the unit to jump to, if any */
        public Optional<Integer> unitId() {
            return unitIds.isEmpty() ? Optional.empty() : Optional.of(unitIds.get(0));
        }

        /** @return {@code true} while it is pinned in the list: a P1 not yet acknowledged */
        public boolean isPinned() {
            return (type.priority() == Priority.P1) && !acknowledged;
        }

        /** @return the stamp before its text, such as "R04 MOVE" */
        public String stamp() {
            return Messages.getString("Commander.event.stamp", String.format("%02d", round),
                  phase.localizedName().toUpperCase());
        }
    }

    /** An acknowledged alert leaves the list by itself after this long, in milliseconds. */
    public static final long ACKNOWLEDGED_MILLIS = 8000;
    /** News (P3) leaves the list by itself after this long. */
    public static final long NEWS_MILLIS = 20000;
    /** A warning (P2) not acknowledged leaves the list by itself after this long. */
    public static final long WARNING_MILLIS = 60000;

    /** At most this many toasts a round for warnings and urgent events; more are merged into one. */
    public static final int TOASTS_PER_ROUND = 3;
    /** The list keeps this many events. */
    static final int KEPT = 200;

    private final LongSupplier clock;
    private final List<Event> events = new ArrayList<>();
    private final Map<Type, Policy> policies = new EnumMap<>(Type.class);
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final List<java.util.function.Consumer<Event>> toastListeners = new CopyOnWriteArrayList<>();
    private final List<java.util.function.Consumer<Event>> pauseListeners = new CopyOnWriteArrayList<>();
    private volatile boolean toastsWarnings;
    private int nextId = 1;
    private int budgetRound = -1;
    private int toastsThisRound;
    private @Nullable Event overflow;

    /**
     * @param clock the time in milliseconds
     */
    public CommanderEvents(LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * An event comes. One of the same kind in the same round and phase that is not yet acknowledged takes it in, as
     * "3 units overheating".
     *
     * @param type    its kind
     * @param unitIds the units it is about
     * @param text    what happened, for one unit
     * @param merged  what happened, for several: given the count; or {@code null} to keep the newest text
     * @param round   the round
     * @param phase   the phase
     *
     * @return the event as listed: new, or the one it was merged into
     */
    public synchronized Event raise(Type type, List<Integer> unitIds, String text, @Nullable String merged,
          int round, GamePhase phase) {
        for (int index = events.size() - 1; index >= 0; index--) {
            Event other = events.get(index);
            if ((other.type() == type) && (other.round() == round) && (other.phase() == phase)
                  && !other.acknowledged() && !other.dismissed()) {
                List<Integer> units = new ArrayList<>(other.unitIds());
                unitIds.stream().filter(unit -> !units.contains(unit)).forEach(units::add);
                String joined = ((merged != null) && (units.size() > 1)) ? String.format(merged, units.size()) : text;
                Event merging = new Event(other.id(), type, List.copyOf(units), joined, round, phase, clock.getAsLong(),
                      false, other.toasted());
                events.set(index, merging);
                changed();
                return merging;
            }
        }
        Event event = new Event(nextId++, type, List.copyOf(unitIds), text, round, phase, clock.getAsLong(), false,
              false);
        Policy policy = policyOf(type);
        boolean toasts = (policy != Policy.LOG) || ((type.priority() == Priority.P2) && toastsWarnings);
        if (toasts) {
            if (round != budgetRound) {
                budgetRound = round;
                toastsThisRound = 0;
                overflow = null;
            }
            if (toastsThisRound < TOASTS_PER_ROUND) {
                toastsThisRound++;
                event = new Event(event.id(), type, event.unitIds(), text, round, phase, event.time(), false, true);
                events.add(event);
                trim();
                Event toast = event;
                toastListeners.forEach(listener -> listener.accept(toast));
            } else {
                // over the round's budget: listed, and counted in one merged toast
                events.add(event);
                trim();
                long more = events.stream().filter(other -> (other.round() == round) && !other.toasted()
                      && !other.acknowledged() && (other.priority() != Priority.P3)).count();
                overflow = new Event(0, type, List.of(), Messages.getString("Commander.event.more", more), round,
                      phase, clock.getAsLong(), false, true);
                Event summary = overflow;
                toastListeners.forEach(listener -> listener.accept(summary));
            }
        } else {
            events.add(event);
            trim();
        }
        if (policy == Policy.AUTO_PAUSE) {
            Event paused = event;
            pauseListeners.forEach(listener -> listener.accept(paused));
        }
        changed();
        return event;
    }

    private void trim() {
        while (events.size() > KEPT) {
            // the oldest that is not pinned goes first
            Optional<Event> oldest = events.stream().filter(event -> !event.isPinned()).findFirst();
            if (oldest.isEmpty()) {
                break;
            }
            events.remove(oldest.get());
        }
    }

    /**
     * The commander has seen an event: it stops flashing and, a P1, is no longer pinned.
     *
     * @param id the event
     */
    public synchronized void acknowledge(int id) {
        for (int index = 0; index < events.size(); index++) {
            Event event = events.get(index);
            if ((event.id() == id) && !event.acknowledged()) {
                events.set(index, event.acknowledgedAt(clock.getAsLong()));
                changed();
                return;
            }
        }
    }

    /** Acknowledges every event. */
    public synchronized void acknowledgeAll() {
        boolean any = false;
        for (int index = 0; index < events.size(); index++) {
            Event event = events.get(index);
            if (!event.acknowledged()) {
                events.set(index, event.acknowledgedAt(clock.getAsLong()));
                any = true;
            }
        }
        if (any) {
            changed();
        }
    }

    /**
     * The commander dismisses an alert: it leaves the list. An urgent one must be acknowledged first.
     *
     * @param id the event
     */
    public synchronized void dismiss(int id) {
        for (int index = 0; index < events.size(); index++) {
            Event event = events.get(index);
            if ((event.id() == id) && !event.dismissed() && !event.isPinned()) {
                events.set(index, event.dismiss());
                changed();
                return;
            }
        }
    }

    /**
     * @return {@code true} if the alert still shows in the list now: not dismissed, and not gone by itself - an
     *       acknowledged one a few seconds after, news after a while, a warning after a minute; an urgent one stays
     *       until acknowledged
     */
    public boolean isShown(Event event, long now) {
        if (event.dismissed()) {
            return false;
        }
        if (event.acknowledged()) {
            return (now - event.acknowledgedAt()) < ACKNOWLEDGED_MILLIS;
        }
        return switch (event.priority()) {
            case P1 -> true;
            case P2 -> (now - event.time()) < WARNING_MILLIS;
            case P3 -> (now - event.time()) < NEWS_MILLIS;
        };
    }

    /** @return every event kept, shown or not, oldest first: the record */
    public synchronized List<Event> history() {
        return List.copyOf(events);
    }

    /** @return the events as the list shows them: most urgent first, newest first within a priority */
    public synchronized List<Event> listed() {
        long now = clock.getAsLong();
        List<Event> sorted = new ArrayList<>(events.stream().filter(event -> isShown(event, now)).toList());
        sorted.sort(Comparator.comparing(Event::priority).thenComparing(Comparator.comparingInt(Event::id)
              .reversed()));
        return sorted;
    }

    /** @return the events not yet acknowledged, most urgent first */
    public synchronized List<Event> open() {
        return listed().stream().filter(event -> !event.acknowledged()).toList();
    }

    /**
     * @return the event with this id, if it is still kept
     */
    public synchronized Optional<Event> event(int id) {
        return events.stream().filter(event -> event.id() == id).findFirst();
    }

    /**
     * @return the unacknowledged events about a unit, most urgent first, for its marker on the map
     */
    public synchronized List<Event> openFor(int unitId) {
        return open().stream().filter(event -> event.unitIds().contains(unitId)).toList();
    }

    /**
     * @return how events of a kind are handled
     */
    public synchronized Policy policyOf(Type type) {
        return policies.getOrDefault(type, type.defaultPolicy());
    }

    /**
     * @param type   a kind of event
     * @param policy how it is handled from now on
     */
    public synchronized void setPolicy(Type type, Policy policy) {
        policies.put(type, policy);
        changed();
    }

    /** @return {@code true} if warnings (P2) raise toasts as well as the urgent events */
    public boolean toastsWarnings() {
        return toastsWarnings;
    }

    /**
     * @param toasts {@code true} for warnings (P2) to raise toasts too
     */
    public void setToastsWarnings(boolean toasts) {
        toastsWarnings = toasts;
        changed();
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }

    /**
     * @param listener called after the events change
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /**
     * @param listener called with each event that raises a toast, and with the merged "more" toast when a round is
     *                 over its budget (its id is 0)
     */
    public void addToastListener(java.util.function.Consumer<Event> listener) {
        toastListeners.add(listener);
    }

    /**
     * @param listener called with each event whose kind is set to pause the game
     */
    public void addPauseListener(java.util.function.Consumer<Event> listener) {
        pauseListeners.add(listener);
    }
}
