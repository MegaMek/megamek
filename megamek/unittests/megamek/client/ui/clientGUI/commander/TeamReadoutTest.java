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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import megamek.client.bot.AIType;
import megamek.client.bot.princess.BehaviorSettings;
import megamek.client.bot.princess.Princess;
import megamek.client.bot.princess.UnitBehavior;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The team readout: the bot's plan read from the bot (a debug view only), each unit's standing orders with the
 * selected units first, and the bot's behaviour settings.
 */
class TeamReadoutTest {

    /** A tracker whose decisions a test can make, as the bot's own rules do. */
    private static final class Tracker extends UnitBehavior {
        void decide(Entity unit, String rule, String detail) {
            logDecision(unit, rule, detail);
        }
    }

    private CommanderTestGame test;
    private Princess bot;
    private final Tracker tracker = new Tracker();
    private Entity first;
    private Entity second;

    @BeforeEach
    void setUp() {
        test = new CommanderTestGame();
        first = test.mek(1, test.blue, "0505");
        second = test.mek(2, test.blue, "0606");
        bot = mock(Princess.class);
        when(bot.getName()).thenReturn("Blue");
        when(bot.getAIType()).thenReturn(AIType.CASPAR);
        when(bot.getBehaviorSettings()).thenReturn(new BehaviorSettings());
        when(bot.getUnitBehaviorTracker()).thenReturn(tracker);
        when(bot.getGame()).thenReturn(test.game);
    }

    private TeamReadout readout(Princess thinker, List<String> said) {
        return new TeamReadout(() -> test.game, () -> thinker, unit -> UnitOrders.NONE, () -> List.of(1, 2),
              () -> said);
    }

    @Test
    void thePlanTellsWhichRuleDecidedEachUnitsMoveAndWhatTheBotSaid() {
        tracker.decide(second, "PLAYER_ROUTE", "head 0812 (NORMAL)");
        TeamReadoutOptions options = new TeamReadoutOptions(true);
        options.setShowsPlan(true);

        List<TeamReadout.Section> sections = readout(bot, List.of("posture DEFEND: the enemy is closing"))
              .sections(options, List.of(2));

        assertEquals(1, sections.size());
        assertTrue(sections.get(0).topLeft(), "the plan is shown at the top left");
        List<String> lines = sections.get(0).lines();
        assertTrue(lines.get(0).contains("Blue") && lines.get(0).contains("CASPAR"), lines.toString());
        assertTrue(lines.get(1).contains("the enemy is closing"), lines.toString());
        assertTrue(lines.get(2).startsWith(second.getShortName()), "the selected unit first: " + lines);
        assertTrue(lines.get(3).contains("PLAYER_ROUTE - head 0812 (NORMAL)"), lines.toString());
        assertTrue(lines.stream().anyMatch(line -> line.contains("no rule has decided")),
              "the other unit has no decision yet: " + lines);
    }

    @Test
    void thePlanIsADebugViewOnly() {
        TeamReadoutOptions options = new TeamReadoutOptions(false);
        options.setShowsPlan(true);

        assertFalse(options.showsPlan());
        assertTrue(readout(bot, List.of()).sections(options, List.of()).isEmpty());
    }

    @Test
    void standingOrdersListTheSelectedUnitsFirst() {
        TeamReadoutOptions options = new TeamReadoutOptions(false);
        options.setShowsStandingOrders(true);

        TeamReadout.Section orders = readout(bot, List.of()).sections(options, List.of(2)).get(0);
        List<String> lines = orders.lines();

        assertFalse(orders.topLeft(), "standing orders stay at the top right, under the hex readout");
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).startsWith(second.getShortName()) && lines.get(0).contains("own judgement"),
              lines.toString());
        assertTrue(lines.get(1).startsWith(first.getShortName()), lines.toString());
    }

    @Test
    void behaviorsShowTheBotsSettings() {
        TeamReadoutOptions options = new TeamReadoutOptions(false);
        options.setShowsBehaviors(true);

        List<String> lines = readout(bot, List.of()).sections(options, List.of()).get(0).lines();

        assertTrue(lines.stream().anyMatch(line -> line.startsWith("AGGRESSION")), lines.toString());
        assertTrue(lines.stream().anyMatch(line -> line.contains("FORCED WITHDRAWAL")), lines.toString());
    }

    @Test
    void withoutABotInThisProgramThePlanSaysSo() {
        TeamReadoutOptions options = new TeamReadoutOptions(true);
        options.setShowsPlan(true);

        List<String> lines = readout(null, List.of()).sections(options, List.of()).get(0).lines();

        assertEquals(List.of("no bot of this side runs in this program"), lines);
    }
}
