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


package megamek.common.autoResolve.acar;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Optional;

import megamek.common.alphaStrike.ASDamageVector;
import megamek.common.alphaStrike.ASUnitType;
import megamek.common.alphaStrike.AlphaStrikeElement;
import megamek.common.autoResolve.component.Formation;
import megamek.common.rolls.Roll;
import megamek.common.rolls.TargetRoll;
import megamek.common.strategicBattleSystems.SBFUnit;

/**
 * Builders shared by the ACAR tests: a simulation that keeps no log, formations of one unit with one element, and dice
 * that show a chosen number.
 */
public final class AcarTestSupport {

    private AcarTestSupport() {}

    /** @return a simulation manager for the given simulation, with its battle log turned off */
    public static SimulationManager managerOf(SimulationContext game) {
        SimulationManager manager = mock(SimulationManager.class);
        lenient().when(manager.getGame()).thenReturn(game);
        lenient().when(manager.isLogSuppressed()).thenReturn(true);
        return manager;
    }

    /** @return a simulation in the given round that knows the given formations and has no attacks declared */
    public static SimulationContext simulationWith(int round, Formation... formations) {
        SimulationContext game = mock(SimulationContext.class);
        lenient().when(game.getCurrentRound()).thenReturn(round);
        lenient().when(game.getActionsVector()).thenReturn(List.of());
        for (Formation formation : formations) {
            lenient().when(game.getFormation(formation.getId())).thenReturn(Optional.of(formation));
        }
        return game;
    }

    /** @return a BattleMek element with the given armor and structure, that does the given damage at every range */
    public static AlphaStrikeElement element(int armor, int structure, int damage) {
        AlphaStrikeElement element = new AlphaStrikeElement();
        element.setType(ASUnitType.BM);
        element.setFullArmor(armor);
        element.setCurrentArmor(armor);
        element.setFullStructure(structure);
        element.setCurrentStructure(structure);
        element.setStandardDamage(ASDamageVector.createNormRndDmg(damage, damage, damage));
        return element;
    }

    /** @return a formation of one Regular (skill 4) unit, of the given armor, made of the given element */
    public static Formation formation(int id, int unitArmor, AlphaStrikeElement element) {
        SBFUnit unit = new SBFUnit();
        unit.setSkill(4);
        unit.setArmor(unitArmor);
        unit.setCurrentArmor(unitArmor);
        unit.setDamage(element.getStandardDamage());
        unit.setElements(List.of(element));
        Formation formation = new Formation();
        formation.setId(id);
        formation.setOwnerId(id);
        formation.addUnit(unit);
        return formation;
    }

    /** @return 2D6 that came up as the given total */
    public static Roll rollOf(int total) {
        Roll roll = mock(Roll.class);
        lenient().when(roll.getIntValue()).thenReturn(total);
        lenient().when(roll.isTargetRollSuccess(any(TargetRoll.class))).thenCallRealMethod();
        lenient().when(roll.getReport()).thenReturn(String.valueOf(total));
        return roll;
    }
}
