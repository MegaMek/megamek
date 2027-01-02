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


package megamek.common.autoResolve.acar.handler;

import static megamek.common.autoResolve.acar.AcarTestSupport.element;
import static megamek.common.autoResolve.acar.AcarTestSupport.formation;
import static megamek.common.autoResolve.acar.AcarTestSupport.managerOf;
import static megamek.common.autoResolve.acar.AcarTestSupport.rollOf;
import static megamek.common.autoResolve.acar.AcarTestSupport.simulationWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import megamek.common.alphaStrike.ASRange;
import megamek.common.alphaStrike.AlphaStrikeElement;
import megamek.common.autoResolve.acar.action.StandardUnitAttack;
import megamek.common.autoResolve.component.Formation;
import megamek.common.compute.Compute;
import megamek.common.rolls.Roll;
import megamek.common.strategicBattleSystems.SBFUnit;
import megamek.common.units.Entity;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * What a hit does to the unit it lands on, for a formation made of a single entity, which is what MekHQ sends to the
 * auto resolve.
 */
class StandardUnitAttackHandlerTest {

    private static final int ATTACKER = 1;
    private static final int TARGET = 2;
    /** Big enough that the hits in these tests never bring the unit under half armor, which would roll a critical. */
    private static final int TARGET_UNIT_ARMOR = 40;

    /**
     * The attacker hits the target once, at short range, with an element that does the given damage.
     *
     * @return the unit that was hit
     */
    private static SBFUnit hit(AlphaStrikeElement targetElement, int damage, int weaponCritsOnAttacker) {
        Formation attacker = formation(ATTACKER, 10, element(5, 3, damage));
        attacker.setEntity(mock(Entity.class));
        for (int i = 0; i < weaponCritsOnAttacker; i++) {
            attacker.getUnits().getFirst().addDamageCrit();
        }
        Formation target = formation(TARGET, TARGET_UNIT_ARMOR, targetElement);
        var game = simulationWith(2, attacker, target);
        Roll hits = rollOf(12);
        try (MockedStatic<Compute> dice = mockStatic(Compute.class)) {
            dice.when(() -> Compute.rollD6(2)).thenReturn(hits);
            new StandardUnitAttackHandler(new StandardUnitAttack(ATTACKER, 0, TARGET, ASRange.SHORT),
                  managerOf(game)).handle();
        }
        return target.getUnits().getFirst();
    }

    @Test
    void damagePastTheArmorCarriesThroughToTheStructure() {
        AlphaStrikeElement targetElement = element(2, 3, 1);

        SBFUnit targetUnit = hit(targetElement, 4, 0);

        assertEquals(0, targetElement.getCurrentArmor());
        assertEquals(1, targetElement.getCurrentStructure(), "2 of the 4 points went past the armor");
        assertEquals(TARGET_UNIT_ARMOR - 4, targetUnit.getCurrentArmor(), "the unit takes the whole hit");
    }

    @Test
    void aHitTheArmorCanTakeLeavesTheStructureAlone() {
        AlphaStrikeElement targetElement = element(6, 3, 1);

        hit(targetElement, 4, 0);

        assertEquals(2, targetElement.getCurrentArmor());
        assertEquals(3, targetElement.getCurrentStructure());
    }

    @Test
    void aHitOnAnElementWithoutArmorGoesToItsStructureAndNoFurther() {
        AlphaStrikeElement targetElement = element(0, 3, 1);

        SBFUnit targetUnit = hit(targetElement, 4, 0);

        assertEquals(0, targetElement.getCurrentStructure());
        assertEquals(TARGET_UNIT_ARMOR - 3, targetUnit.getCurrentArmor(), "only what the element could lose");
    }

    @Test
    void eachWeaponCriticalHitOnTheAttackerTakesOnePointOffItsDamage() {
        AlphaStrikeElement targetElement = element(6, 3, 1);

        hit(targetElement, 4, 2);

        assertEquals(4, targetElement.getCurrentArmor(), "4 damage less 2 weapon critical hits");
    }

    @Test
    void weaponCriticalHitsNeverTurnDamageNegative() {
        AlphaStrikeElement targetElement = element(6, 3, 1);

        SBFUnit targetUnit = hit(targetElement, 2, 5);

        assertEquals(6, targetElement.getCurrentArmor());
        assertEquals(TARGET_UNIT_ARMOR, targetUnit.getCurrentArmor());
    }
}
