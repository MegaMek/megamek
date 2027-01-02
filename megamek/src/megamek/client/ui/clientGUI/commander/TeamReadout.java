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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.client.bot.princess.Princess;
import megamek.client.bot.princess.UnitBehavior;
import megamek.client.ui.Messages;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;

/**
 * The readout of the player's own team on the Commander map: what the bot playing the side is thinking (a debug view,
 * at the top left under the mission clock), and each unit's standing orders and the bot's behaviour settings (at the
 * top right, under the hex readout). The View menu turns each part on and off.
 *
 * <p>The bot runs in the same program as the window, and its plan is read straight from it: the rule that last
 * decided each unit's move and why, the behaviour it is in, its next waypoint, and the force's settings. It only
 * reads; it never changes what the bot does. The bot works on its own thread, so a read that catches it halfway
 * through a change is skipped and tried again on the next refresh.</p>
 */
public final class TeamReadout {

    private static final MMLogger LOGGER = MMLogger.create(TeamReadout.class);

    /** At most this many units are listed in a part; the selected units come first. */
    static final int MAXIMUM_UNITS = 8;
    /** At most this many of the bot's own messages are shown in its plan. */
    static final int BOT_MESSAGES = 2;

    /**
     * One part of the readout.
     *
     * @param title   its heading
     * @param lines   what it says, line by line
     * @param topLeft {@code true} for the part shown at the top left of the map, under the mission clock - the bot's
     *                plan; the others go at the top right, under the hex readout
     */
    public record Section(String title, List<String> lines, boolean topLeft) {}

    private final Supplier<Game> game;
    private final Supplier<Princess> bot;
    private final Function<Entity, UnitOrders> ordersOf;
    private final Supplier<Collection<Integer>> ownUnits;
    private final Supplier<List<String>> botMessages;
    private final SelectionSummary summary;

    /**
     * @param game        the window's game
     * @param bot         the bot playing the player's side, or {@code null} while there is none in this program
     * @param ordersOf    each unit's orders as last given
     * @param ownUnits    the units of the player's side, in roster order
     * @param botMessages what the bot has said on the radio, oldest first
     */
    public TeamReadout(Supplier<Game> game, Supplier<Princess> bot, Function<Entity, UnitOrders> ordersOf,
          Supplier<Collection<Integer>> ownUnits, Supplier<List<String>> botMessages) {
        this.game = game;
        this.bot = bot;
        this.ordersOf = ordersOf;
        this.ownUnits = ownUnits;
        this.botMessages = botMessages;
        this.summary = new SelectionSummary(unitId -> game.get().getEntity(unitId), ordersOf);
    }

    /**
     * @param options  which parts are on
     * @param selected the selected units, listed first
     *
     * @return the parts that are on, in order: plan, standing orders, behaviours
     */
    public List<Section> sections(TeamReadoutOptions options, Collection<Integer> selected) {
        List<Section> sections = new ArrayList<>();
        List<Integer> units = unitsToList(selected);
        if (options.showsPlan()) {
            sections.add(new Section(Messages.getString("Commander.team.plan.title"), planLines(units), true));
        }
        if (options.showsStandingOrders()) {
            sections.add(new Section(Messages.getString("Commander.team.orders.title"), orderLines(units), false));
        }
        if (options.showsBehaviors()) {
            sections.add(new Section(Messages.getString("Commander.team.behaviors.title"), behaviorLines(), false));
        }
        return sections;
    }

    /** The selected units of the side first, then the rest, up to {@link #MAXIMUM_UNITS}. */
    List<Integer> unitsToList(Collection<Integer> selected) {
        Set<Integer> own = new LinkedHashSet<>(ownUnits.get());
        Set<Integer> listed = new LinkedHashSet<>();
        for (int unitId : selected) {
            if (own.contains(unitId)) {
                listed.add(unitId);
            }
        }
        listed.addAll(own);
        return listed.stream().limit(MAXIMUM_UNITS).toList();
    }

    /**
     * What the bot is thinking: the force's stance, what it last said, and for each unit the rule that decided its
     * move, the behaviour it is in and its next waypoint.
     */
    List<String> planLines(List<Integer> units) {
        Princess thinker = bot.get();
        if (thinker == null) {
            return List.of(Messages.getString("Commander.team.plan.noBot"));
        }
        List<String> lines = new ArrayList<>();
        try {
            BehaviorSettings settings = thinker.getBehaviorSettings();
            lines.add(Messages.getString("Commander.team.plan.force", thinker.getName(),
                  thinker.getAIType().name(), settings.getCombatPosture(), stance(thinker)));
            List<String> said = botMessages.get();
            for (String message : said.subList(Math.max(0, said.size() - BOT_MESSAGES), said.size())) {
                lines.add(Messages.getString("Commander.team.plan.said", message));
            }
            UnitBehavior tracker = thinker.getUnitBehaviorTracker();
            Game botGame = thinker.getGame();
            for (int unitId : units) {
                Entity unit = game.get().getEntity(unitId);
                if (unit == null) {
                    continue;
                }
                Entity botsUnit = (botGame == null) ? null : botGame.getEntity(unitId);
                UnitBehavior.BehaviorType behavior = (botsUnit == null) ? null
                      : tracker.getCachedBehaviorType(botsUnit);
                Optional<Coords> waypoint = (botsUnit == null) ? Optional.empty()
                      : tracker.getWaypointForEntity(botsUnit);
                Optional<UnitBehavior.Decision> decision = tracker.lastDecision(unitId);
                lines.add(Messages.getString("Commander.team.plan.unit", unit.getShortName(),
                      (behavior == null) ? "-" : behaviorName(behavior),
                      waypoint.map(Coords::getBoardNum).orElse("-")));
                lines.add(decision.map(chosen -> Messages.getString("Commander.team.plan.decision", chosen.rule(),
                      chosen.detail(), chosen.round())).orElse(Messages.getString("Commander.team.plan.noDecision")));
            }
        } catch (RuntimeException failure) {
            // the bot changed its plan while it was read; the next refresh reads it again
            LOGGER.debug("Could not read the bot's plan: {}", failure.toString());
            lines.add(Messages.getString("Commander.team.plan.busy"));
        }
        return lines;
    }

    /** Each unit's standing orders, as the bot was last told them. */
    List<String> orderLines(List<Integer> units) {
        List<String> lines = new ArrayList<>();
        for (int unitId : units) {
            Entity unit = game.get().getEntity(unitId);
            if (unit == null) {
                continue;
            }
            UnitOrders orders = ordersOf.apply(unit);
            lines.add(Messages.getString("Commander.team.orders.unit", unit.getShortName(), summary.orderText(orders),
                  orders.getPriority().name()));
        }
        if (lines.isEmpty()) {
            lines.add(Messages.getString("Commander.team.none"));
        }
        return lines;
    }

    /** The bot's behaviour settings: what it weighs when no order says otherwise. */
    List<String> behaviorLines() {
        Princess thinker = bot.get();
        if (thinker == null) {
            return List.of(Messages.getString("Commander.team.plan.noBot"));
        }
        try {
            BehaviorSettings settings = thinker.getBehaviorSettings();
            List<String> lines = new ArrayList<>();
            lines.add(Messages.getString("Commander.team.behaviors.name", settings.getDescription(),
                  settings.getCombatPosture()));
            lines.add(Messages.getString("Commander.team.behaviors.weights", settings.getHyperAggressionIndex(),
                  settings.getBraveryIndex(), settings.getSelfPreservationIndex(), settings.getMutualSupportIndex(),
                  settings.getFallShameIndex()));
            lines.add(Messages.getString("Commander.team.behaviors.edges", edgeName(settings.getDestinationEdge()),
                  edgeName(settings.getRetreatEdge()), yesNo(settings.isForcedWithdrawal())));
            return lines;
        } catch (RuntimeException failure) {
            LOGGER.debug("Could not read the bot's behaviour: {}", failure.toString());
            return List.of(Messages.getString("Commander.team.plan.busy"));
        }
    }

    private static String stance(Princess thinker) {
        if (thinker.getFallBack()) {
            return Messages.getString("Commander.team.plan.fallingBack");
        }
        return thinker.getHoldPosition() ? Messages.getString("Commander.team.plan.holding")
              : Messages.getString("Commander.team.plan.free");
    }

    static String behaviorName(UnitBehavior.BehaviorType behavior) {
        return Messages.getString("Commander.team.behavior." + behavior.name());
    }

    private static String edgeName(@Nullable Object edge) {
        return (edge == null) ? "-" : edge.toString();
    }

    private static String yesNo(boolean value) {
        return Messages.getString(value ? "Commander.team.yes" : "Commander.team.no");
    }
}
