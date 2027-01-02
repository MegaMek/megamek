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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.util.List;

import megamek.common.OffBoardDirection;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.units.BipedMek;
import megamek.common.util.SerializationHelper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the attack orders on {@link UnitOrders}: given, queued, noted when seen, done, called off, and kept through a
 * savegame and the network.
 */
class AttackOrdersTest {

    private static final Coords FIRST_HEX = Coords.parseHexNumber("1508");
    private static final Coords SECOND_HEX = Coords.parseHexNumber("1504");
    private static final int ROUND = 4;
    private static final int TARGET = 21;
    private static final int OTHER_TARGET = 22;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    private static UnitOrders apply(UnitOrderAction action, UnitOrders current, List<Coords> hexes,
          Integer targetId) {
        return action.apply(current, hexes, List.of(), OffBoardDirection.NONE, UnitOrders.FACING_AUTO,
              UnitOrders.FACING_AUTO, null, ROUND, null, targetId);
    }

    @Test
    void anAttackReplacesTheRouteAndOtherAttacks() {
        UnitOrders routed = apply(UnitOrderAction.ROUTE, UnitOrders.NONE, List.of(FIRST_HEX), null);
        UnitOrders queued = apply(UnitOrderAction.ATTACK_ADD, routed, List.of(), OTHER_TARGET);

        UnitOrders attacking = apply(UnitOrderAction.ATTACK, queued, List.of(), TARGET);

        assertTrue(attacking.getRoute().isEmpty());
        assertEquals(List.of(new AttackOrder(TARGET)), attacking.getAttackOrders());
        assertEquals(TARGET, attacking.getAttackOrder().orElseThrow().getTargetId());
    }

    @Test
    void anAttackEndsAPause() {
        UnitOrders paused = apply(UnitOrderAction.PAUSE, UnitOrders.NONE, List.of(), null);

        assertFalse(apply(UnitOrderAction.ATTACK, paused, List.of(), TARGET).isPaused());
    }

    @Test
    void aQueuedAttackGoesAfterTheOthersAndKeepsTheRoute() {
        UnitOrders routed = apply(UnitOrderAction.ROUTE, UnitOrders.NONE, List.of(FIRST_HEX), null);
        UnitOrders first = apply(UnitOrderAction.ATTACK_ADD, routed, List.of(), TARGET);
        UnitOrders both = apply(UnitOrderAction.ATTACK_ADD, first, List.of(), OTHER_TARGET);
        UnitOrders again = apply(UnitOrderAction.ATTACK_ADD, both, List.of(), TARGET);

        assertEquals(List.of(FIRST_HEX), both.getRoute());
        assertEquals(List.of(TARGET, OTHER_TARGET),
              both.getAttackOrders().stream().map(AttackOrder::getTargetId).toList());
        assertEquals(both, again, "an enemy already queued is not queued twice");
    }

    @Test
    void aSightingIsNotedOnTheCurrentAttackOnly() {
        UnitOrders both = apply(UnitOrderAction.ATTACK_ADD, apply(UnitOrderAction.ATTACK, UnitOrders.NONE, List.of(),
              TARGET), List.of(), OTHER_TARGET);

        UnitOrders seen = apply(UnitOrderAction.ATTACK_SEEN, both, List.of(SECOND_HEX), null);

        assertEquals(SECOND_HEX, seen.getAttackOrder().orElseThrow().getLastSeen().orElseThrow());
        assertEquals(ROUND, seen.getAttackOrder().orElseThrow().getLastSeenRound());
        assertTrue(seen.getAttackOrders().get(1).getLastSeen().isEmpty());
    }

    @Test
    void whenAnAttackIsDoneTheNextOneThenTheRouteTakesOver() {
        UnitOrders routed = apply(UnitOrderAction.ROUTE, UnitOrders.NONE, List.of(FIRST_HEX), null);
        UnitOrders both = apply(UnitOrderAction.ATTACK_ADD, apply(UnitOrderAction.ATTACK_ADD, routed, List.of(),
              TARGET), List.of(), OTHER_TARGET);

        UnitOrders firstDone = apply(UnitOrderAction.ATTACK_DONE, both, List.of(), null);
        UnitOrders allDone = apply(UnitOrderAction.ATTACK_DONE, firstDone, List.of(), null);

        assertEquals(OTHER_TARGET, firstDone.getAttackOrder().orElseThrow().getTargetId());
        assertFalse(allDone.hasAttackOrder());
        assertEquals(List.of(FIRST_HEX), allDone.getRoute());
        assertEquals(allDone, apply(UnitOrderAction.ATTACK_DONE, allDone, List.of(), null));
    }

    @Test
    void thePlayersMoveCallsOffAttacksButTheBotsReRouteKeepsThem() {
        UnitOrders attacking = apply(UnitOrderAction.ATTACK, UnitOrders.NONE, List.of(), TARGET);

        UnitOrders moved = apply(UnitOrderAction.MOVE, attacking, List.of(FIRST_HEX), null);
        UnitOrders reRouted = apply(UnitOrderAction.ROUTE, attacking, List.of(FIRST_HEX), null);
        UnitOrders withWaypoint = apply(UnitOrderAction.ADD, attacking, List.of(FIRST_HEX), null);

        assertFalse(moved.hasAttackOrder());
        assertEquals(List.of(FIRST_HEX), moved.getRoute());
        assertTrue(reRouted.hasAttackOrder(), "the bot puts planned turning points on with ROUTE");
        assertTrue(withWaypoint.hasAttackOrder());
    }

    @Test
    void attackOffClearAndStopEndAttacks() {
        UnitOrders routed = apply(UnitOrderAction.ROUTE, UnitOrders.NONE, List.of(FIRST_HEX), null);
        UnitOrders attacking = apply(UnitOrderAction.ATTACK_ADD, routed, List.of(), TARGET);

        UnitOrders off = apply(UnitOrderAction.ATTACK_OFF, attacking, List.of(), null);

        assertFalse(off.hasAttackOrder());
        assertEquals(List.of(FIRST_HEX), off.getRoute());
        assertFalse(apply(UnitOrderAction.CLEAR, attacking, List.of(), null).hasAttackOrder());
        assertFalse(apply(UnitOrderAction.STOP, attacking, List.of(), null).hasAttackOrder());
    }

    @Test
    void anAttackNeedsATarget() {
        assertThrows(IllegalArgumentException.class,
              () -> apply(UnitOrderAction.ATTACK, UnitOrders.NONE, List.of(), null));
        assertThrows(IllegalArgumentException.class,
              () -> apply(UnitOrderAction.ATTACK_ADD, UnitOrders.NONE, List.of(), null));
        assertThrows(IllegalArgumentException.class,
              () -> apply(UnitOrderAction.MOVE, UnitOrders.NONE, List.of(), null));
    }

    @Test
    void ordersWithAnAttackAreNotEqualToTheSameOrdersWithout() {
        UnitOrders routed = apply(UnitOrderAction.ROUTE, UnitOrders.NONE, List.of(FIRST_HEX), null);
        UnitOrders attacking = apply(UnitOrderAction.ATTACK_ADD, routed, List.of(), TARGET);

        assertFalse(routed.equals(attacking));
        assertEquals(attacking, apply(UnitOrderAction.ATTACK_ADD, routed, List.of(), TARGET));
        assertEquals(attacking.hashCode(), apply(UnitOrderAction.ATTACK_ADD, routed, List.of(), TARGET).hashCode());
        assertTrue(attacking.toString().contains("attack="));
    }

    @Test
    void attackOrdersSurviveASavegame() {
        BipedMek mek = new BipedMek();
        UnitOrders orders = apply(UnitOrderAction.ATTACK_SEEN, apply(UnitOrderAction.ATTACK_ADD,
              apply(UnitOrderAction.ATTACK, UnitOrders.NONE, List.of(), TARGET), List.of(), OTHER_TARGET),
              List.of(SECOND_HEX), null);
        mek.setUnitOrders(orders);

        String xml = SerializationHelper.getSaveGameXStream().toXML(mek);
        BipedMek loaded = (BipedMek) SerializationHelper.getLoadSaveGameXStream().fromXML(xml);

        assertEquals(orders, loaded.getUnitOrders());
    }

    @Test
    void attackOrdersSurviveTheNetwork() throws Exception {
        UnitOrders orders = apply(UnitOrderAction.ATTACK_SEEN, apply(UnitOrderAction.ATTACK, UnitOrders.NONE,
              List.of(), TARGET), List.of(SECOND_HEX), null);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(orders);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(orders, in.readObject());
        }
    }

    @Test
    void aSaveFromBeforeAttackOrdersReadsAsNoAttack() throws Exception {
        UnitOrders routed = apply(UnitOrderAction.ROUTE, UnitOrders.NONE, List.of(FIRST_HEX), null);
        // an old save has no attack list at all
        Field attacks = UnitOrders.class.getDeclaredField("attackOrders");
        attacks.setAccessible(true);
        attacks.set(routed, null);

        assertFalse(routed.hasAttackOrder());
        assertTrue(routed.getAttackOrders().isEmpty());
        assertEquals(List.of(FIRST_HEX), routed.withRoute(List.of(FIRST_HEX)).getRoute());
        assertEquals(OTHER_TARGET, routed.withAttackQueued(OTHER_TARGET).getAttackOrder().orElseThrow()
              .getTargetId());
    }
}
