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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.options.OptionsConstants;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What the enemy can hit: the union of the seen enemies' reach, graded by the best bracket on each hex, with how many
 * reach it, and never built from an enemy the side cannot see.
 */
class EnemyThreatTest {

    private CommanderTestGame test;
    private EnemyThreat threat;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        test = new CommanderTestGame();
        threat = new EnemyThreat(() -> test.game, () -> test.commander, test.side, new WeaponReach());
    }

    private Entity armedEnemy(int id, String hex, int facing) {
        Entity enemy = test.mek(id, test.red, hex);
        enemy.setFacing(facing);
        enemy.setSecondaryFacing(facing);
        try {
            ((BipedMek) enemy).addEquipment(EquipmentType.get("ISMediumLaser"), Mek.LOC_CENTER_TORSO);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
        return enemy;
    }

    @Test
    void eachHexTakesTheBestBracketAnyEnemyHasOnItAndHowManyReachIt() {
        // two enemies facing south down the same column, two hexes apart; a medium laser is 3/6/9
        armedEnemy(11, "0802", 3);
        armedEnemy(12, "0804", 3);

        Map<Coords, EnemyThreat.Threat> union = threat.union();

        EnemyThreat.Threat both = union.get(Coords.parseHexNumber("0806"));
        assertEquals(2, both.count(), "four and two hexes away, both reach it");
        assertEquals(WeaponReach.Band.SHORT, both.best(), "two hexes from the nearer one: short");
        EnemyThreat.Threat farOne = union.get(Coords.parseHexNumber("0812"));
        assertEquals(1, farOne.count(), "ten hexes from the first is out of its reach, eight from the second");
        assertEquals(WeaponReach.Band.LONG, farOne.best());
        assertFalse(union.containsKey(Coords.parseHexNumber("0801")), "behind both, out of their front arcs");
    }

    @Test
    void theHexUnderTheMouseListsEachEnemyThatReachesItBestFirst() {
        armedEnemy(11, "0802", 3);
        armedEnemy(12, "0804", 3);

        List<EnemyThreat.Reaching> reaching = threat.reachingAt(Coords.parseHexNumber("0806"));

        assertEquals(2, reaching.size());
        assertEquals(12, reaching.get(0).enemy().getId(), "the nearer enemy, at short range, first");
        assertEquals(WeaponReach.Band.MEDIUM, reaching.get(1).band(), "four hexes from the other: medium");
        assertTrue(threat.reachingAt(null).isEmpty());
    }

    @Test
    void theUnionIsKeptUntilAnEnemyMovesOrTurns() {
        Entity enemy = armedEnemy(11, "0802", 3);
        Map<Coords, EnemyThreat.Threat> first = threat.union();

        assertSame(first, threat.union(), "nothing changed: the same union, not built again");
        enemy.setFacing(0);
        enemy.setSecondaryFacing(0);
        assertFalse(threat.union().containsKey(Coords.parseHexNumber("0806")), "turned north, it no longer reaches");
    }

    @Test
    void ownSideUnitsAddNoThreat() {
        Entity friend = test.mek(5, test.blue, "0802");
        friend.setFacing(3);
        friend.setSecondaryFacing(3);

        assertTrue(threat.union().isEmpty());
    }

    @Test
    void underDoubleBlindOnlyEnemiesTheSideSeesCount() {
        test.game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        Entity hidden = armedEnemy(11, "0802", 3);
        Entity seen = armedEnemy(12, "0810", 3);
        seen.addBeenSeenBy(test.commander);
        seen.setVisibleToEnemy(true);

        Map<Coords, EnemyThreat.Threat> union = threat.union();

        assertFalse(union.containsKey(Coords.parseHexNumber("0806")), "only the unseen enemy reaches there");
        assertEquals(1, union.get(Coords.parseHexNumber("0812")).count());
        assertTrue(threat.reachingAt(Coords.parseHexNumber("0804")).stream()
              .noneMatch(one -> one.enemy() == hidden), "the hex readout never names a hidden enemy either");
    }
}
