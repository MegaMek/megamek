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
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.OffBoardDirection;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.orders.ContactRule;
import megamek.common.orders.FormationOrder;
import megamek.common.orders.FormationPace;
import megamek.common.orders.FormationShape;
import megamek.common.orders.UnitOrderAction;
import megamek.common.orders.UnitOrders;
import megamek.common.orders.WaypointOrder;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;
import megamek.logging.MMLogger;
import megamek.server.commands.UnitOrderCommand;

/**
 * Turns the Commander window's mouse orders into {@code /unitOrder} commands, the one way unit orders reach the server,
 * and logs one line per order. A move spreads the units over their own hexes round the click, or, for units in a
 * formation, moves the formation there and keeps it, as Homeworld does; an attack goes to every selected unit. A
 * formation is given with {@link #applyFormation}, which forms the selected units up at once, and lasts until
 * {@link #breakFormation}.
 *
 * <p>The server's copy of the orders comes back a moment later with the unit. Until it does, the orders this sender
 * expects are kept as pending, worked out by the same {@link UnitOrderAction#apply} the server uses, so the map shows a
 * new route the instant it is given, paused or not.</p>
 */
public final class CommanderOrderSender {

    private static final MMLogger LOGGER = MMLogger.create(CommanderOrderSender.class);

    /** How long expected orders are shown if the server's copy never matches them, such as for a refused order. */
    static final long PENDING_TIMEOUT_MILLIS = 3000;
    /**
     * The end of a route given from the map: held, so the unit stands on the hex it was sent to; at the end of a route
     * a hold lasts until the next order. Written {@code /1} after the hex.
     */
    public static final WaypointOrder ROUTE_END = new WaypointOrder(UnitOrders.FACING_AUTO, 1);

    /** How long a click marker is shown. */
    public static final long MARKER_MILLIS = 900;

    /**
     * A mark where the player clicked an order, shown briefly.
     *
     * @param hex      the hex clicked
     * @param isAttack {@code true} for an attack order
     * @param shownAt  when it was clicked, in the sender's clock
     */
    public record ClickMarker(Coords hex, boolean isAttack, long shownAt) {}

    private record Pending(UnitOrders orders, long sentAt) {}

    private final Consumer<String> chatSender;
    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;
    private final CommanderSide side;
    private final CommanderLog log;
    private final DestinationSpreader.Reachability reachability;
    private final LongSupplier clock;
    private final Map<Integer, Pending> pending = new HashMap<>();
    // the Custom formations held, each a group of units and its shape
    private final List<CustomShape> customShapes = new java.util.concurrent.CopyOnWriteArrayList<>();
    private volatile ContactRule contactRule = ContactRule.TURN_AND_FIRE;

    /**
     * Where a move would send each unit, worked out without sending it: for the ghost slots while a move is aimed.
     *
     * @param leaderId    the unit that goes to the hex, or -1
     * @param heading     the way they would face there
     * @param places      each unit's place, by unit ID
     * @param unreachable the units that cannot get there
     */
    public record Placement(int leaderId, int heading, Map<Integer, Coords> places, List<Integer> unreachable) {}

    /**
     * @param rule from now on, what formations given from the window do on contact: weapons free (break and fight),
     *             tight (turn and fire) or hold
     */
    public void setContactRule(ContactRule rule) {
        contactRule = rule;
    }

    /** @return what formations given from the window do on contact */
    public ContactRule getContactRule() {
        return contactRule;
    }

    /**
     * Holds the selected units' places as they stand as a Custom formation: from now on, moved together, they arrive
     * in the same shape, turned to the way they are sent.
     *
     * @param unitIds the selected units
     *
     * @return {@code true} if the shape was held
     */
    public boolean holdCustomShape(Collection<Integer> unitIds) {
        List<Entity> units = orderableUnits(unitIds).stream().filter(unit -> unit.getPosition() != null).toList();
        if (units.size() < 2) {
            log.add(Messages.getString("Commander.log.formationNeedsTwo"));
            return false;
        }
        CustomShape shape = CustomShape.of(units);
        customShapes.removeIf(old -> old.unitIds().stream().anyMatch(shape.unitIds()::contains));
        customShapes.add(shape);
        for (Entity unit : units) {
            if (effectiveOrders(unit).getFormation().isPresent()) {
                send(unit, UnitOrderAction.FORMATION_OFF, List.of(), List.of(), null, null);
            }
        }
        log.add(Messages.getString("Commander.log.customHeld", units.size()));
        return true;
    }

    /**
     * @return {@code true} if the unit can get to the hex, as the move orders judge it
     */
    public boolean canReach(Entity unit, Coords hex) {
        Board board = game.get().getBoard(unit);
        return (board != null) && board.contains(hex) && reachability.canReach(unit, hex);
    }

    /**
     * @return the Custom formation of exactly these units, if one is held
     */
    public Optional<CustomShape> customShapeOf(Collection<Integer> unitIds) {
        return customShapes.stream().filter(shape -> shape.isOf(unitIds)).findFirst();
    }

    /**
     * @param unitIds the units
     * @param hex     where they would be sent
     * @param heading the way they would face there, or {@code null} for the way they come from
     *
     * @return where each would go, without sending anything
     */
    public Placement preview(Collection<Integer> unitIds, Coords hex, @Nullable Integer heading) {
        return preview(unitIds, hex, heading, null);
    }

    /**
     * @param unitIds    the units
     * @param hex        where they would be sent
     * @param heading    the way they would face there, or {@code null} for the way they come from
     * @param separation hexes between them, as dragged, or {@code null} for their formation's
     *
     * @return where each would go, without sending anything
     */
    public Placement preview(Collection<Integer> unitIds, Coords hex, @Nullable Integer heading,
          @Nullable Integer separation) {
        List<Entity> units = orderableUnits(unitIds).stream().filter(unit -> unit.getPosition() != null).toList();
        if (units.isEmpty()) {
            return new Placement(-1, 0, Map.of(), List.of());
        }
        Optional<CustomShape> custom = customShapeOf(unitIds);
        if (custom.isPresent()) {
            Entity leader = game.get().getEntity(custom.get().leaderId());
            int facing = (heading != null) ? heading : (((leader == null) || leader.getPosition().equals(hex))
                  ? 0 : leader.getPosition().direction(hex));
            return new Placement(custom.get().leaderId(), facing, custom.get().placesAt(hex, facing), List.of());
        }
        Optional<FormationOrder> kept = formationOf(units);
        if ((units.size() >= 2) && (kept.isPresent() || (heading != null))) {
            FormationShape shape = kept.map(FormationOrder::getShape).orElse(FormationShape.LINE);
            int spacing = (separation != null) ? separation
                  : kept.map(FormationOrder::getSpacing).orElse(formation.getSeparation());
            FormationMove.Layout layout = FormationMove.layOut(units, hex, shape, spacing, reachability, heading);
            return new Placement(layout.leaderId(), layout.heading(), layout.places(),
                  layout.unreachable().stream().map(Entity::getId).toList());
        }
        Board board = game.get().getBoard(units.get(0));
        DestinationSpreader.Spread spread = DestinationSpreader.spread(units, hex, board, visibleEnemyHexes(),
              reachability);
        Entity first = units.get(0);
        int facing = (heading != null) ? heading : (first.getPosition().equals(hex) ? first.getFacing()
              : first.getPosition().direction(hex));
        return new Placement(first.getId(), facing, spread.destinations(), spread.unreachable().stream()
              .map(Entity::getId).toList());
    }

    /**
     * A move dragged with the right button: to the hex pressed, facing the way the mouse was dragged, the units spread
     * across the frontage dragged: in their formation's shape (a line if they have none), or a Custom one's.
     *
     * @param unitIds    the selected units
     * @param hex        the hex pressed
     * @param heading    the way they are to face there, 0-5
     * @param separation hexes between neighbouring units, from the frontage dragged
     *
     * @return the hex each unit was sent to, by unit ID
     */
    public Map<Integer, Coords> moveFacing(Collection<Integer> unitIds, Coords hex, int heading, int separation) {
        List<Entity> units = orderableUnits(unitIds);
        if (units.isEmpty()) {
            return Map.of();
        }
        Optional<CustomShape> custom = customShapeOf(unitIds);
        if (custom.isPresent()) {
            return moveCustom(units, custom.get(), hex, heading);
        }
        int spacing = Math.max(FormationChoice.MINIMUM_SEPARATION, Math.min(FormationChoice.MAXIMUM_SEPARATION,
              separation));
        if (units.size() >= 2) {
            FormationShape shape = formationOf(units).map(FormationOrder::getShape).orElse(FormationShape.LINE);
            reformLeftBehind(units);
            Map<Integer, Coords> placed = moveInFormation(units, hex, false, shape, spacing, heading);
            if (placed != null) {
                log.add(Messages.getString("Commander.log.dragMove", placed.size(), hex.getBoardNum(),
                      FormationChoice.displayName(shape), spacing));
                return placed;
            }
        }
        // no formation to keep: as a plain move, each unit leaves its formation and takes its own hex, all facing
        // the way dragged
        reformLeftBehind(units);
        for (Entity unit : units) {
            if (effectiveOrders(unit).getFormation().isPresent()) {
                send(unit, UnitOrderAction.FORMATION_OFF, List.of(), List.of(), null, null);
            }
        }
        DestinationSpreader.Spread spread = DestinationSpreader.spread(units, hex, game.get().getBoard(units.get(0)),
              visibleEnemyHexes(), reachability);
        WaypointOrder facing = new WaypointOrder(heading, 1);
        for (Entity unit : units) {
            Coords destination = spread.destinations().get(unit.getId());
            if (destination == null) {
                continue;
            }
            send(unit, UnitOrderAction.MOVE, List.of(destination), List.of(facing), null, null,
                  UnitOrderCommand.hexesArgument(List.of(destination), List.of(facing)));
            keepContactRule(unit);
        }
        int sent = spread.destinations().size();
        String line = (sent == 0)
              ? Messages.getString("Commander.log.moveRefused", hex.getBoardNum(), names(spread.unreachable()))
              : Messages.getString("Commander.log.move", sent, hex.getBoardNum());
        if ((sent > 0) && !spread.unreachable().isEmpty()) {
            line += Messages.getString("Commander.log.cannotGetThere", names(spread.unreachable()));
        }
        log.add(line);
        return spread.destinations();
    }

    /** A Custom formation sent on: each unit an ordinary move to its own place, turned to the heading. */
    private Map<Integer, Coords> moveCustom(List<Entity> units, CustomShape shape, Coords hex, int heading) {
        Map<Integer, Coords> places = shape.placesAt(hex, heading);
        Map<Integer, Coords> sent = new LinkedHashMap<>();
        WaypointOrder facing = new WaypointOrder(heading, 1);
        for (Entity unit : units) {
            Coords place = places.get(unit.getId());
            Board board = game.get().getBoard(unit);
            if ((place == null) || (board == null) || !board.contains(place)) {
                continue;
            }
            send(unit, UnitOrderAction.MOVE, List.of(place), List.of(facing), null, null,
                  UnitOrderCommand.hexesArgument(List.of(place), List.of(facing)));
            // a Custom shape has no formation order on the server: each unit keeps the force's contact rule itself
            keepContactRule(unit);
            sent.put(unit.getId(), place);
        }
        log.add(Messages.getString("Commander.log.customMove", sent.size(), hex.getBoardNum()));
        return sent;
    }
    private final FormationChoice formation = new FormationChoice();
    // read by the map while it paints, and by timing checks from other threads
    private final List<ClickMarker> markers = new CopyOnWriteArrayList<>();

    /**
     * @param chatSender   sends a chat line to the server, the order commands included
     * @param game         the game
     * @param localPlayer  the window's own player, whose view decides which enemies can be seen
     * @param side         who may be ordered
     * @param log          where each order's line goes
     * @param reachability whether a unit can get to a hex
     * @param clock        the time in milliseconds
     */
    public CommanderOrderSender(Consumer<String> chatSender, Supplier<Game> game, Supplier<Player> localPlayer,
          CommanderSide side, CommanderLog log, DestinationSpreader.Reachability reachability, LongSupplier clock) {
        this.chatSender = chatSender;
        this.game = game;
        this.localPlayer = localPlayer;
        this.side = side;
        this.log = log;
        this.reachability = reachability;
        this.clock = clock;
    }

    /**
     * Marks the hex the player just clicked an order on. The mouse marks it, and the map paints it, before the order
     * itself is worked out, so the mark shows at once however long spreading the units takes.
     *
     * @param hex      the hex clicked
     * @param isAttack {@code true} for an attack order
     */
    public void mark(Coords hex, boolean isAttack) {
        markers.add(new ClickMarker(hex, isAttack, clock.getAsLong()));
    }

    /**
     * Sends the selected units to a hex: a plain move replaces each unit's route and calls off its attacks; with
     * {@code addWaypoint} the hex goes on the end of each route instead. Each unit gets its own hex near the click.
     *
     * @param unitIds     the selected units
     * @param clicked     the hex clicked
     * @param addWaypoint {@code true} to add a waypoint rather than replace the route
     *
     * @return the hex each unit was sent to, by unit ID
     */
    public Map<Integer, Coords> move(Collection<Integer> unitIds, Coords clicked, boolean addWaypoint) {
        List<Entity> units = orderableUnits(unitIds);
        if (units.isEmpty()) {
            return Map.of();
        }
        // a Custom formation arrives in its own shape, turned the way it goes
        Optional<CustomShape> custom = customShapeOf(unitIds);
        if (custom.isPresent() && !addWaypoint) {
            Entity leader = game.get().getEntity(custom.get().leaderId());
            int heading = ((leader == null) || leader.getPosition().equals(clicked)) ? 0
                  : leader.getPosition().direction(clicked);
            return moveCustom(units, custom.get(), clicked, heading);
        }
        // units in a formation keep it: the whole selection moves in that formation's shape and separation
        Optional<FormationOrder> kept = formationOf(units);
        if (kept.isPresent() && (units.size() >= 2)) {
            reformLeftBehind(units);
            Map<Integer, Coords> placed = moveInFormation(units, clicked, addWaypoint, kept.get().getShape(),
                  kept.get().getSpacing(), null);
            if (placed != null) {
                return placed;
            }
        }
        // spread out, each on its own hex: a unit ordered on its own leaves its formation, as in Homeworld
        reformLeftBehind(units);
        for (Entity unit : units) {
            if (effectiveOrders(unit).getFormation().isPresent()) {
                send(unit, UnitOrderAction.FORMATION_OFF, List.of(), List.of(), null, null);
            }
        }
        Board board = game.get().getBoard(units.get(0));
        DestinationSpreader.Spread spread = DestinationSpreader.spread(units, clicked, board, visibleEnemyHexes(),
              reachability);
        for (Entity unit : units) {
            Coords destination = spread.destinations().get(unit.getId());
            if (destination == null) {
                continue;
            }
            if (addWaypoint) {
                // the new hex becomes the held end of the route; the old end is now passed on the way
                UnitOrders current = effectiveOrders(unit);
                List<Coords> route = new ArrayList<>(current.getRoute());
                List<WaypointOrder> waypointOrders = new ArrayList<>(current.getWaypointOrders());
                if (!waypointOrders.isEmpty() && isRouteEnd(waypointOrders.get(waypointOrders.size() - 1))) {
                    waypointOrders.set(waypointOrders.size() - 1, WaypointOrder.PASS_THROUGH);
                }
                route.add(destination);
                waypointOrders.add(ROUTE_END);
                send(unit, UnitOrderAction.EDIT_ROUTE, route, waypointOrders, null, null,
                      UnitOrderCommand.hexesArgument(route, waypointOrders));
            } else {
                send(unit, UnitOrderAction.MOVE, List.of(destination), List.of(ROUTE_END), null, null,
                      UnitOrderCommand.hexesArgument(List.of(destination), List.of(ROUTE_END)));
            }
            // on its own now: it keeps the force's contact rule
            keepContactRule(unit);
        }
        String hex = clicked.getBoardNum();
        int sent = spread.destinations().size();
        String line;
        if (sent == 0) {
            line = Messages.getString("Commander.log.moveRefused", hex, names(spread.unreachable()));
        } else {
            line = Messages.getString(addWaypoint ? "Commander.log.waypoint" : "Commander.log.move", sent, hex);
            if (!spread.unreachable().isEmpty()) {
                line += Messages.getString("Commander.log.cannotGetThere", names(spread.unreachable()));
            }
        }
        log.add(line);
        LOGGER.info("[Commander] {} -> {}", line, spread.destinations());
        return spread.destinations();
    }

    /**
     * @return the separation a new formation takes, as the player last set it
     */
    public FormationChoice getFormation() {
        return formation;
    }

    /**
     * Puts the selected units in a formation at once, formed up round a leader where they stand, or round its route
     * if it is moving; every later move of these units keeps it, until it is broken. The leader is the one that leads
     * them now, else the unit nearest the middle of the group; the formation faces the way the leader faces.
     *
     * @param unitIds the selected units
     * @param shape   the formation's shape
     *
     * @return {@code true} if the formation was given; it takes two units or more
     */
    public boolean applyFormation(Collection<Integer> unitIds, FormationShape shape) {
        List<Entity> units = orderableUnits(unitIds);
        if (units.size() < 2) {
            if (!units.isEmpty()) {
                log.add(Messages.getString("Commander.log.formationNeedsTwo"));
            }
            return false;
        }
        reformLeftBehind(units);
        formUp(units, shape, formation.getSeparation(), formation.getSpeed());
        log.add(Messages.getString("Commander.log.formationSet", units.size(), FormationChoice.displayName(shape),
              formation.getSeparation()));
        return true;
    }

    /**
     * Sets the separation of the selected units' formation, and of formations given from now on.
     *
     * @param unitIds    the selected units
     * @param separation hexes between neighbouring units, {@link FormationChoice#MINIMUM_SEPARATION} to
     *                   {@link FormationChoice#MAXIMUM_SEPARATION}
     */
    public void setSeparation(Collection<Integer> unitIds, int separation) {
        formation.setSeparation(separation);
        List<Entity> units = orderableUnits(unitIds);
        List<Entity> inFormation = units.stream().filter(unit -> effectiveOrders(unit).getFormation().isPresent())
              .toList();
        if (inFormation.isEmpty()) {
            log.add(Messages.getString("Commander.log.separationSet", separation));
            return;
        }
        for (Entity unit : inFormation) {
            FormationOrder current = effectiveOrders(unit).getFormation().orElseThrow();
            sendFormation(unit, new FormationOrder(current.getShape(), current.getLeaderId(), separation,
                  current.getSlot(), current.getPace(), current.getContactRule(), current.isKeepTogether()));
        }
        log.add(Messages.getString("Commander.log.formationSeparation", inFormation.size(), separation));
    }

    /**
     * Sets how fast formations move: for new formations, and for the selected units already in one.
     *
     * @param unitIds the selected units
     * @param speed   stay together at the slowest unit's speed, or each at full speed
     */
    public void setSpeed(Collection<Integer> unitIds, FormationChoice.Speed speed) {
        formation.setSpeed(speed);
        List<Entity> inFormation = orderableUnits(unitIds).stream()
              .filter(unit -> effectiveOrders(unit).getFormation().isPresent()).toList();
        if (inFormation.isEmpty()) {
            log.add(Messages.getString("Commander.log.speedSet", speed.displayName()));
            return;
        }
        for (Entity unit : inFormation) {
            FormationOrder current = effectiveOrders(unit).getFormation().orElseThrow();
            sendFormation(unit, new FormationOrder(current.getShape(), current.getLeaderId(), current.getSpacing(),
                  current.getSlot(), speed.pace(), current.getContactRule(), speed.keepsTogether()));
        }
        log.add(Messages.getString("Commander.log.formationSpeed", inFormation.size(), speed.displayName()));
    }

    /**
     * The force's contact rule: from now on for every formation given, and at once for the units already in one. CASPAR
     * honours it for units in formation; a unit on its own uses its own judgement.
     *
     * @param unitIds the units it is set for: the player's whole force
     * @param rule    weapons free (break and fight), tight (turn and fire) or hold
     *
     * @return how many units in formation took it
     */
    public int applyContactRule(Collection<Integer> unitIds, ContactRule rule) {
        contactRule = rule;
        int changed = 0;
        for (Entity unit : orderableUnits(unitIds)) {
            Optional<FormationOrder> current = effectiveOrders(unit).getFormation();
            if (current.isPresent() && (current.get().getContactRule() != rule)) {
                FormationOrder order = current.get();
                sendFormation(unit, new FormationOrder(order.getShape(), order.getLeaderId(), order.getSpacing(),
                      order.getSlot(), order.getPace(), rule, order.isKeepTogether()));
                changed++;
            } else if (current.isEmpty()) {
                changed += keepContactRule(unit) ? 1 : 0;
            }
            if ((rule == ContactRule.TURN_AND_FIRE) && current.isPresent() && isAlone(unit, current.get())) {
                // the default needs no formation of one
                send(unit, UnitOrderAction.FORMATION_OFF, List.of(), List.of(), null, null);
            }
        }
        log.add(Messages.getString("Commander.log.contactRule", Messages.getString("Commander.roe." + rule.name()),
              changed));
        return changed;
    }

    /**
     * A unit on its own takes the force's contact rule as a formation of one, which CASPAR honours as it does any
     * formation's: under fire it breaks to fight, turns to fire, or pushes on. The default, turn and fire, needs none.
     *
     * @return {@code true} if the unit was given the rule
     */
    private boolean keepContactRule(Entity unit) {
        if ((contactRule == ContactRule.TURN_AND_FIRE) || effectiveOrders(unit).getFormation().isPresent()) {
            return false;
        }
        sendFormation(unit, new FormationOrder(FormationShape.LINE, unit.getId(), FormationOrder.DEFAULT_SPACING, 0,
              FormationPace.RUN, contactRule, false));
        return true;
    }

    /**
     * @param unitIds the selected units
     *
     * @return the speed of the first of them in a formation, or the speed new formations take
     */
    public FormationChoice.Speed speedOf(Collection<Integer> unitIds) {
        for (Entity unit : orderableUnits(unitIds)) {
            Optional<FormationOrder> current = effectiveOrders(unit).getFormation();
            if (current.isPresent()) {
                return FormationChoice.Speed.of(current.get());
            }
        }
        return formation.getSpeed();
    }

    /**
     * The selected units stop and hold where they stand, keeping their formation, until given a move or resumed.
     *
     * @param unitIds the selected units
     */
    public void hold(Collection<Integer> unitIds) {
        sendToEach(unitIds, UnitOrderAction.HOLD_POSITION, "Commander.log.hold");
    }

    /**
     * The selected units drop every order and use their own judgement from next round.
     *
     * @param unitIds the selected units
     */
    public void stop(Collection<Integer> unitIds) {
        sendToEach(unitIds, UnitOrderAction.STOP, "Commander.log.stop");
    }

    /**
     * Held units carry on with their routes.
     *
     * @param unitIds the selected units
     */
    public void resume(Collection<Integer> unitIds) {
        sendToEach(unitIds, UnitOrderAction.RESUME, "Commander.log.resume");
    }

    /**
     * Logs that an armed Attack was clicked where there is no enemy to attack.
     */
    public void noAttackTarget() {
        log.add(Messages.getString("Commander.log.attackNeedsEnemy"));
    }

    /**
     * Logs that an armed order was cancelled.
     */
    public void cancelArmed() {
        log.add(Messages.getString("Commander.card.armed.cancelled"));
    }

    /** Tells the player the next left click on an enemy gives fire on the move. */
    public void armedFireOnTheMove() {
        log.add(Messages.getString("Commander.card.armed.fireOnMove"));
    }

    /**
     * Logs what the armed order waits for.
     *
     * @param isAttack {@code true} for an armed Attack, {@code false} for a Move
     */
    public void armed(boolean isAttack) {
        log.add(Messages.getString(isAttack ? "Commander.card.armed.attack" : "Commander.card.armed.move"));
    }

    private void sendToEach(Collection<Integer> unitIds, UnitOrderAction action, String logKey) {
        List<Entity> units = orderableUnits(unitIds);
        if (units.isEmpty()) {
            return;
        }
        for (Entity unit : units) {
            send(unit, action, List.of(), List.of(), null, null);
        }
        log.add(Messages.getString(logKey, units.size()));
    }

    /**
     * Takes the selected units out of their formations: each goes its own way from now on.
     *
     * @param unitIds the selected units
     */
    public void breakFormation(Collection<Integer> unitIds) {
        List<Entity> units = orderableUnits(unitIds);
        List<Entity> inFormation = units.stream().filter(unit -> effectiveOrders(unit).getFormation().isPresent())
              .toList();
        if (inFormation.isEmpty()) {
            log.add(Messages.getString("Commander.log.noFormation"));
            return;
        }
        reformLeftBehind(inFormation);
        for (Entity unit : inFormation) {
            send(unit, UnitOrderAction.FORMATION_OFF, List.of(), List.of(), null, null);
        }
        log.add(Messages.getString("Commander.log.formationBroken", inFormation.size()));
    }

    /**
     * @param unitIds units
     *
     * @return the formation they share - the shape of the first of them in one - or empty if none is in one
     */
    public Optional<FormationShape> sharedShape(Collection<Integer> unitIds) {
        List<Entity> units = new ArrayList<>();
        for (int unitId : unitIds) {
            Entity unit = game.get().getEntity(unitId);
            if (unit != null) {
                units.add(unit);
            }
        }
        return formationOf(units).map(FormationOrder::getShape);
    }

    private Optional<FormationOrder> formationOf(List<Entity> units) {
        for (Entity unit : units) {
            Optional<FormationOrder> current = effectiveOrders(unit).getFormation();
            if (current.isPresent() && !isAlone(unit, current.get())) {
                return current;
            }
        }
        return Optional.empty();
    }

    /**
     * @return {@code true} for a formation of one: a unit on its own carrying the force's contact rule, not a
     *       formation the player gave
     */
    boolean isAlone(Entity unit, FormationOrder order) {
        if (order.getLeaderId() != unit.getId()) {
            return false;
        }
        for (Entity other : game.get().getEntitiesVector()) {
            if ((other.getId() != unit.getId()) && effectiveOrders(other).getFormation()
                  .filter(theirs -> theirs.getLeaderId() == unit.getId()).isPresent()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Forms units up in a shape where they are: the current leader among them leads, else the one nearest their
     * middle; the others take their places round it, on its route if it has one, else round the hex it stands in.
     */
    private void formUp(List<Entity> units, FormationShape shape, int separation, FormationChoice.Speed speed) {
        Entity leader = currentLeader(units);
        if (leader == null) {
            double middleX = units.stream().mapToInt(unit -> unit.getPosition().getX()).average().orElse(0);
            double middleY = units.stream().mapToInt(unit -> unit.getPosition().getY()).average().orElse(0);
            Coords middle = new Coords((int) Math.round(middleX), (int) Math.round(middleY));
            leader = units.stream().filter(unit -> unit.getPosition() != null)
                  .min(java.util.Comparator.comparingInt((Entity unit) -> unit.getPosition().distance(middle))
                        .thenComparingInt(Entity::getId)).orElseThrow();
        }
        UnitOrders leaderOrders = effectiveOrders(leader);
        Coords anchor = leaderOrders.hasRoute() ? leaderOrders.getRoute().get(leaderOrders.getRoute().size() - 1)
              : leader.getPosition();
        int heading = leader.getFacing();
        List<Entity> others = new ArrayList<>(units);
        others.remove(leader);
        Map<Integer, Integer> slots = new java.util.LinkedHashMap<>();
        slots.put(leader.getId(), 0);
        for (int slot = 1; !others.isEmpty(); slot++) {
            Coords place = megamek.client.bot.princess.FormationPlanner.idealSlot(anchor, heading, shape, separation,
                  slot);
            Entity nearest = others.stream().filter(unit -> unit.getPosition() != null)
                  .min(java.util.Comparator.comparingInt((Entity unit) -> unit.getPosition().distance(place))
                        .thenComparingInt(Entity::getId)).orElse(others.get(0));
            others.remove(nearest);
            slots.put(nearest.getId(), slot);
        }
        for (Entity unit : units) {
            sendFormation(unit, new FormationOrder(shape, leader.getId(), separation, slots.get(unit.getId()),
                  speed.pace(), contactRule, speed.keepsTogether()));
        }
        // everyone on the leader's route, or holding round the leader where it stands, facing its way
        List<Coords> route = leaderOrders.hasRoute() ? leaderOrders.getRoute() : List.of(leader.getPosition());
        List<WaypointOrder> waypointOrders = leaderOrders.hasRoute() ? leaderOrders.getWaypointOrders()
              : List.of(new WaypointOrder(heading, 1));
        for (Entity unit : units) {
            send(unit, UnitOrderAction.ROUTE, route, waypointOrders, null, null,
                  UnitOrderCommand.hexesArgument(route, waypointOrders));
        }
    }

    /**
     * @return the unit among these that the others already form on, or {@code null}
     */
    private @Nullable Entity currentLeader(List<Entity> units) {
        for (Entity unit : units) {
            Optional<FormationOrder> current = effectiveOrders(unit).getFormation();
            if (current.isPresent()) {
                for (Entity candidate : units) {
                    if (candidate.getId() == current.get().getLeaderId()) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    /**
     * The members of these units' formations that were not ordered with them stay a formation of their own, formed
     * up where they are; one left on its own leaves the formation.
     */
    private void reformLeftBehind(List<Entity> ordered) {
        Set<Integer> orderedIds = new HashSet<>();
        Map<Integer, FormationOrder> leaders = new java.util.LinkedHashMap<>();
        for (Entity unit : ordered) {
            orderedIds.add(unit.getId());
            effectiveOrders(unit).getFormation().ifPresent(order -> leaders.putIfAbsent(order.getLeaderId(), order));
        }
        for (FormationOrder order : leaders.values()) {
            List<Entity> leftBehind = new ArrayList<>();
            for (Entity unit : game.get().getEntitiesVector()) {
                Optional<FormationOrder> theirs = effectiveOrders(unit).getFormation();
                if (!orderedIds.contains(unit.getId()) && theirs.isPresent()
                      && (theirs.get().getLeaderId() == order.getLeaderId()) && side.isOrderable(unit)) {
                    leftBehind.add(unit);
                }
            }
            if (leftBehind.size() >= 2) {
                formUp(leftBehind, order.getShape(), order.getSpacing(), FormationChoice.Speed.of(order));
            } else {
                for (Entity unit : leftBehind) {
                    send(unit, UnitOrderAction.FORMATION_OFF, List.of(), List.of(), null, null);
                }
            }
        }
    }

    private void sendFormation(Entity unit, FormationOrder order) {
        send(unit, UnitOrderAction.FORMATION, List.of(), List.of(), null, order,
              UnitOrderCommand.SHAPE + '=' + order.getShape().name(),
              UnitOrderCommand.LEADER + '=' + order.getLeaderId(),
              UnitOrderCommand.SPACING + '=' + order.getSpacing(),
              UnitOrderCommand.SLOT + '=' + order.getSlot(),
              UnitOrderCommand.PACE + '=' + order.getPace().name(),
              UnitOrderCommand.CONTACT + '=' + order.getContactRule().name(),
              UnitOrderCommand.TOGETHER + '=' + order.isKeepTogether());
    }

    /**
     * Moves units in formation: the unit nearest the click leads and goes to it, the others take their places round
     * it in the shape, facing the way the leader moved. With {@code addWaypoint} the hex goes on the end of the route,
     * and units already in that formation keep their places.
     *
     * @return each unit's place by unit ID, or {@code null} when fewer than two units can get there, for a plain move
     */
    private @Nullable Map<Integer, Coords> moveInFormation(List<Entity> units, Coords clicked, boolean addWaypoint,
          FormationShape shape, int separation, @Nullable Integer heading) {
        FormationMove.Layout layout = FormationMove.layOut(units, clicked, shape, separation, reachability, heading);
        if (layout.slots().size() < 2) {
            return null;
        }
        Integer keptLeader = addWaypoint ? sharedLeader(units, shape, separation) : null;
        int leaderId = (keptLeader != null) ? keptLeader : layout.leaderId();
        List<Entity> members = new ArrayList<>();
        for (Entity unit : units) {
            if (layout.slots().containsKey(unit.getId())) {
                members.add(unit);
            }
        }
        if (keptLeader == null) {
            for (Entity unit : members) {
                sendFormation(unit, new FormationOrder(shape, leaderId, separation,
                      layout.slots().get(unit.getId()), formation.getSpeed().pace(), contactRule,
                  formation.getSpeed().keepsTogether()));
            }
        }
        // every member gets the leader's route; the bot puts each in its place round the leader's waypoints
        Entity leader = game.get().getEntity(leaderId);
        List<Coords> route = new ArrayList<>();
        List<WaypointOrder> waypointOrders = new ArrayList<>();
        if (addWaypoint && (leader != null)) {
            UnitOrders leaderOrders = effectiveOrders(leader);
            route.addAll(leaderOrders.getRoute());
            waypointOrders.addAll(leaderOrders.getWaypointOrders());
            if (!waypointOrders.isEmpty() && isRouteEnd(waypointOrders.get(waypointOrders.size() - 1))) {
                waypointOrders.set(waypointOrders.size() - 1, WaypointOrder.PASS_THROUGH);
            }
            Coords from = route.isEmpty() ? leader.getPosition() : route.get(route.size() - 1);
            route.add(clicked);
            waypointOrders.add(new WaypointOrder(from.equals(clicked) ? UnitOrders.FACING_AUTO
                  : from.direction(clicked), 1));
        } else {
            route.add(clicked);
            waypointOrders.add(new WaypointOrder(layout.heading(), 1));
        }
        UnitOrderAction action = addWaypoint ? UnitOrderAction.EDIT_ROUTE : UnitOrderAction.MOVE;
        for (Entity unit : members) {
            send(unit, action, route, waypointOrders, null, null, UnitOrderCommand.hexesArgument(route, waypointOrders));
        }
        String line = Messages.getString(addWaypoint ? "Commander.log.formationWaypoint" : "Commander.log.formationMove",
              members.size(), clicked.getBoardNum(), FormationChoice.displayName(shape), separation);
        if (!layout.unreachable().isEmpty()) {
            line += Messages.getString("Commander.log.cannotGetThere", names(layout.unreachable()));
        }
        log.add(line);
        LOGGER.info("[Commander] {} -> leader {}, places {}", line, leaderId, layout.places());
        return layout.places();
    }

    /**
     * @return the leader of the formation all these units are in, with this shape and separation, or {@code null}
     */
    private @Nullable Integer sharedLeader(List<Entity> units, FormationShape shape, int separation) {
        Integer leaderId = null;
        for (Entity unit : units) {
            Optional<FormationOrder> current = effectiveOrders(unit).getFormation();
            if (current.isEmpty() || (current.get().getShape() != shape) || (current.get().getSpacing() != separation)
                  || ((leaderId != null) && (current.get().getLeaderId() != leaderId))) {
                return null;
            }
            leaderId = current.get().getLeaderId();
        }
        return leaderId;
    }

    /**
     * @return {@code true} for the held end the map puts on a route, with or without a facing
     */
    private static boolean isRouteEnd(WaypointOrder order) {
        return order.equals(ROUTE_END) || (order.isHold() && (order.getHoldTurns() == 1)
              && (order.getFormation() == null) && (order.getArrivalFormation() == null));
    }

    /**
     * Orders the selected units to attack an enemy: they close to a good range, follow it and prefer to shoot it.
     * A plain attack replaces their route and attacks; with {@code queue} it goes after the attacks already ordered.
     *
     * @param unitIds the selected units
     * @param target  the enemy clicked, which the player can see
     * @param queue   {@code true} to queue the attack
     *
     * @return the units the order went to
     */
    public List<Integer> attack(Collection<Integer> unitIds, Entity target, boolean queue) {
        String targetName = target.getDisplayName();
        if (!side.isEnemy(target) || !canSee(target)) {
            log.add(Messages.getString("Commander.log.attackRefusedNotEnemy", targetName));
            return List.of();
        }
        if (target.isDestroyed() || target.isDoomed()) {
            log.add(Messages.getString("Commander.log.attackRefusedDestroyed", targetName));
            return List.of();
        }
        List<Entity> units = orderableUnits(unitIds);
        if (units.isEmpty()) {
            return List.of();
        }
        UnitOrderAction action = queue ? UnitOrderAction.ATTACK_ADD : UnitOrderAction.ATTACK;
        List<Integer> ordered = new ArrayList<>();
        for (Entity unit : units) {
            send(unit, action, List.of(), List.of(), target.getId(), null,
                  UnitOrderCommand.targetArgument(target.getId()));
            ordered.add(unit.getId());
        }
        String line = Messages.getString(queue ? "Commander.log.attackQueued" : "Commander.log.attack",
              ordered.size(), targetName);
        log.add(line);
        LOGGER.info("[Commander] {} -> units {}", line, ordered);
        return ordered;
    }

    /**
     * Orders the selected units to fire at an enemy on the move: the target is added to whatever order each follows -
     * route, formation, hold, edge - and its fire goes to the enemy whenever it is in range; it never leaves its way
     * for it. An earlier attack order is replaced.
     *
     * @param unitIds the selected units
     * @param target  the enemy clicked, which the player can see
     *
     * @return the units the order went to
     */
    public List<Integer> fireOnTheMove(Collection<Integer> unitIds, Entity target) {
        String targetName = target.getDisplayName();
        if (!side.isEnemy(target) || !canSee(target)) {
            log.add(Messages.getString("Commander.log.attackRefusedNotEnemy", targetName));
            return List.of();
        }
        if (target.isDestroyed() || target.isDoomed()) {
            log.add(Messages.getString("Commander.log.attackRefusedDestroyed", targetName));
            return List.of();
        }
        List<Entity> units = orderableUnits(unitIds);
        if (units.isEmpty()) {
            return List.of();
        }
        List<Integer> ordered = new ArrayList<>();
        for (Entity unit : units) {
            send(unit, UnitOrderAction.ATTACK_ON_MOVE, List.of(), List.of(), target.getId(), null,
                  UnitOrderCommand.targetArgument(target.getId()));
            ordered.add(unit.getId());
        }
        String line = Messages.getString("Commander.log.fireOnMove", ordered.size(), targetName);
        log.add(line);
        LOGGER.info("[Commander] {} -> units {}", line, ordered);
        return ordered;
    }

    /**
     * @param unit a unit
     *
     * @return the orders to show for it: those just sent if the server has not confirmed them yet, else its own
     */
    public UnitOrders effectiveOrders(Entity unit) {
        UnitOrders held = stagedOrders.get(unit.getId());
        if (held != null) {
            return held;
        }
        Pending expected = pending.get(unit.getId());
        if (expected == null) {
            return unit.getUnitOrders();
        }
        if (expected.orders().equals(unit.getUnitOrders())
              || ((clock.getAsLong() - expected.sentAt()) > PENDING_TIMEOUT_MILLIS)) {
            pending.remove(unit.getId());
            return unit.getUnitOrders();
        }
        return expected.orders();
    }

    /**
     * @param unit a unit
     *
     * @return {@code true} while orders sent for it wait for the server's echo
     */
    public boolean isPending(Entity unit) {
        effectiveOrders(unit);
        return pending.containsKey(unit.getId());
    }

    /**
     * @return the click marks still showing, dropping those shown long enough
     */
    public List<ClickMarker> currentMarkers() {
        long now = clock.getAsLong();
        markers.removeIf(marker -> (now - marker.shownAt()) > MARKER_MILLIS);
        return List.copyOf(markers);
    }

    /**
     * @return {@code true} while orders are waiting on the server or a marker is showing, so the map keeps repainting
     */
    public boolean isAnimating() {
        return !markers.isEmpty() || !pending.isEmpty();
    }

    private void send(Entity unit, UnitOrderAction action, List<Coords> hexes, List<WaypointOrder> waypointOrders,
          @Nullable Integer targetId, @Nullable FormationOrder formationOrder, String... arguments) {
        String[] withQuiet = java.util.Arrays.copyOf(arguments, arguments.length + 1);
        withQuiet[arguments.length] = UnitOrderCommand.quietArgument();
        String command = UnitOrderCommand.commandText(unit.getId(), action, withQuiet);
        UnitOrders expected = null;
        try {
            expected = action.apply(effectiveOrders(unit), hexes, waypointOrders, OffBoardDirection.NONE,
                  UnitOrders.FACING_AUTO, UnitOrders.FACING_AUTO, null, game.get().getCurrentRound(), formationOrder,
                  targetId);
        } catch (IllegalArgumentException incomplete) {
            LOGGER.warn("[Commander] could not foresee {} for {}: {}", action, unit.getDisplayName(),
                  incomplete.getMessage());
        }
        if (staging) {
            // held until Go: drawn dashed, as an order not yet given
            staged.add(new Staged(unit.getId(), command, expected));
            if (expected != null) {
                stagedOrders.put(unit.getId(), expected);
            }
            stagingListeners.forEach(Runnable::run);
            return;
        }
        chatSender.accept(command);
        if (expected != null) {
            pending.put(unit.getId(), new Pending(expected, clock.getAsLong()));
        }
    }

    /** An order held until Go: its command, and the orders it is expected to give. */
    private record Staged(int unitId, String command, @Nullable UnitOrders expected) {}

    private volatile boolean staging;
    private final List<Staged> staged = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final Map<Integer, UnitOrders> stagedOrders = new java.util.concurrent.ConcurrentHashMap<>();
    private final List<Runnable> stagingListeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * @param staging {@code true} to hold the orders given from now on until Go, {@code false} to send them at once
     *                (orders already held stay held until Go)
     */
    public void setStaging(boolean staging) {
        this.staging = staging;
        stagingListeners.forEach(Runnable::run);
    }

    /** @return {@code true} while orders are held until Go */
    public boolean isStaging() {
        return staging;
    }

    /** @return how many orders are held */
    public int stagedCount() {
        return staged.size();
    }

    /**
     * @return {@code true} if the unit has orders held until Go
     */
    public boolean isStaged(Entity unit) {
        return stagedOrders.containsKey(unit.getId());
    }

    /** @return the units with orders held until Go */
    public java.util.Set<Integer> stagedUnits() {
        return java.util.Set.copyOf(stagedOrders.keySet());
    }

    /**
     * Go: sends every held order, in the order given, through {@code /unitOrder}.
     *
     * @return how many were sent
     */
    public int go() {
        List<Staged> sending = List.copyOf(staged);
        staged.clear();
        Map<Integer, UnitOrders> expected = new HashMap<>(stagedOrders);
        stagedOrders.clear();
        for (Staged order : sending) {
            chatSender.accept(order.command());
        }
        expected.forEach((unitId, orders) -> pending.put(unitId, new Pending(orders, clock.getAsLong())));
        if (!sending.isEmpty()) {
            log.add(Messages.getString("Commander.log.go", sending.size(), expected.size()));
        }
        stagingListeners.forEach(Runnable::run);
        return sending.size();
    }

    /**
     * @param listener called when staging is switched, an order is held, or Go sends them
     */
    public void addStagingListener(Runnable listener) {
        stagingListeners.add(listener);
    }

    /**
     * Sends each unit to its own hex: an ordinary move each, for an order to a control measure.
     *
     * @param places each unit's hex, by unit ID
     * @param name   what the units are sent to, for the log
     */
    public void moveEach(Map<Integer, Coords> places, String name) {
        List<Entity> units = orderableUnits(places.keySet());
        for (Entity unit : units) {
            if (effectiveOrders(unit).getFormation().isPresent()) {
                send(unit, UnitOrderAction.FORMATION_OFF, List.of(), List.of(), null, null);
            }
            Coords place = places.get(unit.getId());
            send(unit, UnitOrderAction.MOVE, List.of(place), List.of(ROUTE_END), null, null,
                  UnitOrderCommand.hexesArgument(List.of(place), List.of(ROUTE_END)));
            keepContactRule(unit);
        }
        log.add(Messages.getString("Commander.log.toMeasure", units.size(), name));
    }

    /**
     * Withdraws the units by an edge: each an exit-by-edge order.
     *
     * @param unitIds the units
     * @param edge    the edge they leave by: the side's home edge
     */
    public void withdraw(Collection<Integer> unitIds, megamek.common.OffBoardDirection edge) {
        List<Entity> units = orderableUnits(unitIds);
        for (Entity unit : units) {
            send(unit, UnitOrderAction.EXIT_BY_EDGE, List.of(), List.of(), null, null,
                  UnitOrderCommand.EDGE + '=' + edge.name());
        }
        log.add(Messages.getString("Commander.log.withdraw", units.size()));
    }

    /**
     * @return the units of these IDs that can be ordered; a line goes to the log for each one that cannot, and for an
     *       order with nobody selected
     */
    private List<Entity> orderableUnits(Collection<Integer> unitIds) {
        if (unitIds.isEmpty()) {
            log.add(Messages.getString("Commander.log.noneSelected"));
            return List.of();
        }
        List<Entity> units = new ArrayList<>();
        List<String> refusals = new ArrayList<>();
        for (int unitId : unitIds) {
            Entity unit = game.get().getEntity(unitId);
            String refusal = side.refusalReason(unit);
            if (refusal == null) {
                units.add(unit);
            } else {
                refusals.add(refusal);
            }
        }
        if (!refusals.isEmpty()) {
            log.add(Messages.getString("Commander.log.refused", String.join("; ", refusals)));
        }
        return units;
    }

    private boolean canSee(Entity target) {
        return EntityVisibilityUtils.detectedOrHasVisual(localPlayer.get(), game.get(), target)
              && !EntityVisibilityUtils.onlyDetectedBySensors(localPlayer.get(), target);
    }

    private Set<Coords> visibleEnemyHexes() {
        Set<Coords> hexes = new HashSet<>();
        for (Entity entity : game.get().getEntitiesVector()) {
            if ((entity.getPosition() != null) && side.isEnemy(entity) && canSee(entity)) {
                hexes.add(entity.getPosition());
            }
        }
        return hexes;
    }

    private static String names(List<Entity> units) {
        List<String> names = new ArrayList<>();
        for (Entity unit : units) {
            names.add(unit.getDisplayName());
        }
        return String.join(", ", names);
    }
}
