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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.board.Coords;
import megamek.common.units.Entity;

/**
 * The commander's control measures, drawn on the map as an operations overlay: named phase lines, objectives, battle
 * positions and areas of interest. They are targets for orders ("advance to PL ALPHA", "hold at BP 1"), which the
 * window turns into ordinary moves; an area of interest can hold a prepared order that is sent when an enemy enters it
 * - a decision point. Crossing a phase line, an enemy entering an area and an objective lost are reported.
 */
public final class ControlMeasures {

    /** The kinds of control measure. */
    public enum Kind {
        PHASE_LINE, OBJECTIVE, BATTLE_POSITION, AREA;

        /** @return the kind's name in the menus */
        public String displayName() {
            return Messages.getString("Commander.measure." + name());
        }

        /** @return {@code true} for a kind drawn with one click, not a line or an area of several hexes */
        public boolean isSingleHex() {
            return (this == OBJECTIVE) || (this == BATTLE_POSITION);
        }
    }

    /**
     * A prepared order: when an enemy enters the area, these units go to the target.
     *
     * @param unitIds  the units sent
     * @param targetId the measure they are sent to
     * @param fired    {@code true} once it has been sent
     */
    public record Trigger(List<Integer> unitIds, int targetId, boolean fired) {}

    /**
     * A control measure.
     *
     * @param id      its number
     * @param kind    its kind
     * @param name    its name, such as "PL ALPHA"
     * @param hexes   its hexes: the line's, in order; the area's; the objective's or position's one
     * @param trigger for an area, its prepared order, or {@code null}
     */
    public record Measure(int id, Kind kind, String name, List<Coords> hexes, @Nullable Trigger trigger) {

        /** @return the hex an order to it goes to: the one hex, or the middle of a line or area */
        public Coords center() {
            if (hexes.size() == 1) {
                return hexes.get(0);
            }
            double x = hexes.stream().mapToInt(Coords::getX).average().orElse(0);
            double y = hexes.stream().mapToInt(Coords::getY).average().orElse(0);
            Coords middle = new Coords((int) Math.round(x), (int) Math.round(y));
            return hexes.stream().min(java.util.Comparator.comparingInt(hex -> hex.distance(middle))).orElse(middle);
        }

        /** @return the measure's hex nearest a point, for spreading units along a line */
        public Coords nearestTo(Coords from) {
            return hexes.stream().min(java.util.Comparator.comparingInt(hex -> hex.distance(from)))
                  .orElse(center());
        }
    }

    /**
     * Something that happened at a control measure.
     *
     * @param measure the measure
     * @param text    what happened
     * @param unitIds the units it is about
     * @param fired   the trigger sent, if this is a decision point reached
     */
    public record Happening(Measure measure, String text, List<Integer> unitIds, @Nullable Trigger fired) {}

    private static final String[] PHASE_NAMES = { "ALPHA", "BRAVO", "CHARLIE", "DELTA", "ECHO", "FOXTROT", "GOLF",
                                                  "HOTEL" };

    private final List<Measure> measures = new CopyOnWriteArrayList<>();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final Map<Kind, Integer> counts = new HashMap<>();
    private final Set<String> crossed = new HashSet<>();
    // where each of the player's units stood at the last look, so a crossing is a move across a line
    private final Map<Integer, Coords> lastPositions = new HashMap<>();
    private final Map<Integer, Boolean> objectiveHeld = new HashMap<>();
    private int nextId = 1;

    /**
     * Draws a new measure.
     *
     * @param kind  its kind
     * @param hexes its hexes
     *
     * @return the measure, with its name given in turn ("PL ALPHA", "OBJ 1"...)
     */
    public synchronized Measure add(Kind kind, List<Coords> hexes) {
        if (hexes.isEmpty()) {
            throw new IllegalArgumentException("a control measure has at least one hex");
        }
        int count = counts.merge(kind, 1, Integer::sum);
        String name = switch (kind) {
            case PHASE_LINE -> Messages.getString("Commander.measure.name.PHASE_LINE",
                  (count <= PHASE_NAMES.length) ? PHASE_NAMES[count - 1] : String.valueOf(count));
            default -> Messages.getString("Commander.measure.name." + kind.name(), count);
        };
        List<Coords> kept = kind.isSingleHex() ? List.of(hexes.get(0)) : List.copyOf(new LinkedHashMap<>(
              hexes.stream().collect(java.util.stream.Collectors.toMap(hex -> hex, hex -> hex, (a, b) -> a,
                    LinkedHashMap::new))).keySet());
        Measure measure = new Measure(nextId++, kind, name, kept, null);
        measures.add(measure);
        changed();
        return measure;
    }

    /**
     * Gives an area a prepared order: when an enemy enters it, the units go to the target.
     *
     * @param areaId   the area
     * @param unitIds  the units to send
     * @param targetId the measure to send them to
     */
    public synchronized void setTrigger(int areaId, Collection<Integer> unitIds, int targetId) {
        for (int index = 0; index < measures.size(); index++) {
            Measure measure = measures.get(index);
            if ((measure.id() == areaId) && (measure.kind() == Kind.AREA)) {
                measures.set(index, new Measure(measure.id(), measure.kind(), measure.name(), measure.hexes(),
                      new Trigger(List.copyOf(unitIds), targetId, false)));
                changed();
                return;
            }
        }
    }

    /** @param id the measure to take off the map */
    public synchronized void remove(int id) {
        measures.removeIf(measure -> measure.id() == id);
        changed();
    }

    /** @return every measure, in the order drawn */
    public List<Measure> measures() {
        return List.copyOf(measures);
    }

    /** @return the measure with this id */
    public Optional<Measure> measure(int id) {
        return measures.stream().filter(measure -> measure.id() == id).findFirst();
    }

    /**
     * Where an order to a measure sends each unit: along a line, each to its nearest hex; to an area, objective or
     * position, all to its middle (the order spreads them).
     *
     * @param measure the measure
     * @param units   the units
     *
     * @return each unit's hex, by ID
     */
    public static Map<Integer, Coords> destinations(Measure measure, List<Entity> units) {
        Map<Integer, Coords> places = new LinkedHashMap<>();
        Set<Coords> taken = new HashSet<>();
        for (Entity unit : units) {
            if (unit.getPosition() == null) {
                continue;
            }
            Coords place;
            if (measure.kind() == Kind.PHASE_LINE) {
                place = measure.hexes().stream().filter(hex -> !taken.contains(hex))
                      .min(java.util.Comparator.comparingInt(hex -> hex.distance(unit.getPosition())))
                      .orElse(measure.nearestTo(unit.getPosition()));
            } else {
                place = measure.center();
            }
            taken.add(place);
            places.put(unit.getId(), place);
        }
        return places;
    }

    /**
     * Looks at the battle: units crossing phase lines, enemies entering areas (sending their prepared orders),
     * objectives lost.
     *
     * @param own     the player's units on the board
     * @param enemies the hexes of the enemies the side sees now, by unit ID
     *
     * @return what happened, each once
     */
    public synchronized List<Happening> check(List<Entity> own, Map<Integer, Coords> enemies) {
        List<Happening> happenings = checkMeasures(own, enemies);
        for (Entity unit : own) {
            if (unit.getPosition() != null) {
                lastPositions.put(unit.getId(), unit.getPosition());
            }
        }
        return happenings;
    }

    /**
     * @param from  where the unit stood at the last look, or {@code null} at the first
     * @param to    where it stands now
     * @param line  the line's hexes
     *
     * @return {@code true} if the move since the last look reached or went over the line: a line hex on the way, or
     *       where it stopped. A unit already standing on the line at the first look has crossed nothing
     */
    static boolean movedAcross(@Nullable Coords from, Coords to, Set<Coords> line) {
        if ((from == null) || from.equals(to)) {
            return false;
        }
        if (line.contains(to)) {
            return true;
        }
        for (Coords passed : Coords.intervening(from, to)) {
            if (!passed.equals(from) && line.contains(passed)) {
                return true;
            }
        }
        return false;
    }

    private List<Happening> checkMeasures(List<Entity> own, Map<Integer, Coords> enemies) {
        List<Happening> happenings = new ArrayList<>();
        for (int index = 0; index < measures.size(); index++) {
            Measure measure = measures.get(index);
            Set<Coords> hexes = new HashSet<>(measure.hexes());
            switch (measure.kind()) {
                case PHASE_LINE -> {
                    for (Entity unit : own) {
                        if ((unit.getPosition() != null) && movedAcross(lastPositions.get(unit.getId()),
                              unit.getPosition(), hexes) && crossed.add(measure.id() + ":" + unit.getId())) {
                            happenings.add(new Happening(measure, Messages.getString("Commander.measure.crossed",
                                  unit.getShortName(), measure.name()), List.of(unit.getId()), null));
                        }
                    }
                }
                case AREA -> {
                    List<Integer> inside = enemies.entrySet().stream().filter(enemy -> hexes.contains(enemy
                          .getValue())).map(Map.Entry::getKey).toList();
                    Trigger trigger = measure.trigger();
                    if (!inside.isEmpty() && (trigger != null) && !trigger.fired()) {
                        Trigger fired = new Trigger(trigger.unitIds(), trigger.targetId(), true);
                        measures.set(index, new Measure(measure.id(), measure.kind(), measure.name(), measure.hexes(),
                              fired));
                        happenings.add(new Happening(measure, Messages.getString("Commander.measure.triggered",
                              measure.name(), measure(trigger.targetId()).map(Measure::name).orElse("?")), inside,
                              fired));
                    } else if (!inside.isEmpty() && crossed.add("area:" + measure.id() + ":" + inside.get(0))) {
                        happenings.add(new Happening(measure, Messages.getString("Commander.measure.entered",
                              measure.name()), inside, null));
                    }
                }
                case OBJECTIVE -> {
                    Coords hex = measure.hexes().get(0);
                    boolean enemyThere = enemies.values().stream().anyMatch(enemy -> enemy.distance(hex) <= 1);
                    boolean ownThere = own.stream().anyMatch(unit -> (unit.getPosition() != null)
                          && (unit.getPosition().distance(hex) <= 1));
                    boolean held = !enemyThere || ownThere;
                    Boolean before = objectiveHeld.put(measure.id(), held);
                    if (!held && ((before == null) || before)) {
                        happenings.add(new Happening(measure, Messages.getString("Commander.measure.lost",
                              measure.name()), List.of(), null));
                    }
                }
                default -> {
                }
            }
        }
        if (!happenings.isEmpty()) {
            changed();
        }
        return happenings;
    }

    /** @param listener called after the measures change */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }
}
