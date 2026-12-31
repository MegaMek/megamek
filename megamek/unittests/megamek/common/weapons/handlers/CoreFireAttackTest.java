/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version,
 * as published by the Free Software Foundation.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 */
package megamek.common.weapons.handlers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Vector;

import megamek.common.Hex;
import megamek.common.HexTarget;
import megamek.common.Player;
import megamek.common.ToHitData;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.rolls.Roll;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.IBuilding;
import megamek.common.units.Mek;
import megamek.common.units.Targetable;
import megamek.common.units.Terrains;
import megamek.common.weapons.Weapon;
import megamek.server.totalWarfare.TWGameManager;
import megamek.utils.BoardLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CoreFireAttackTest {
    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void successfulFlamersAccumulateButMissesDoNot() throws Exception {
        RulesManager previous = Game.rulesManager;
        try {
            TWGameManager manager = spy(new TWGameManager());
            doNothing().when(manager).sendChangedHex(any(Coords.class), anyInt());
            Game game = manager.getGame();
            Board board = Board.createEmptyBoard(2, 1);
            Coords targetCoords = new Coords(1, 0);
            board.setHex(1, 0, new Hex(0, "woods:1", null));
            game.setBoard(board);
            Game.rulesManager = new CoreRulesManager();
            Player player = new Player(0, "Attacker");
            game.addPlayer(0, player);
            Mek attacker = new BipedMek();
            attacker.setOwner(player);
            attacker.setPosition(new Coords(0, 0));
            attacker.setWeight(50);
            attacker.autoSetInternal();
            game.addEntity(attacker);
            WeaponMounted flamer = (WeaponMounted) attacker.addEquipment(EquipmentType.get("ISFlamer"),
                  Mek.LOC_LEFT_ARM);
            HexTarget target = new HexTarget(targetCoords, board, Targetable.TYPE_HEX_IGNITE);

            fire(game, manager, attacker, flamer, target, 2, 2);
            fire(game, manager, attacker, flamer, target, 3, 2);
            manager.resolveFireIgnitionAttacks(new Vector<>());
            assertFalse(board.getHex(targetCoords).containsTerrain(Terrains.FIRE));

            fire(game, manager, attacker, flamer, target, 2, 2);
            fire(game, manager, attacker, flamer, target, 2, 2);
            assertFalse(board.getHex(targetCoords).containsTerrain(Terrains.FIRE));
            manager.resolveFireIgnitionAttacks(new Vector<>());
            assertTrue(board.getHex(targetCoords).containsTerrain(Terrains.FIRE));
        } finally {
            Game.rulesManager = previous;
        }
    }

    @Test
    void ignitionAttackAlsoDamagesTheBuilding() throws Exception {
        RulesManager previous = Game.rulesManager;
        try {
            TWGameManager manager = spy(new TWGameManager());
            Game game = manager.getGame();
            Board board = BoardLoader.initializeBoard("""
                  size 2 1
                  hex 0101 0 "" ""
                  hex 0201 0 "building:2;bldg_elev:3;bldg_cf:40" ""
                  end""");
            game.setBoard(board);
            Game.rulesManager = new CoreRulesManager();
            Coords targetCoords = new Coords(1, 0);
            IBuilding building = board.getBuildingAt(targetCoords);
            doReturn(new Vector<>()).when(manager).damageBuilding(eq(building), anyInt(), eq(targetCoords));
            doReturn(new Vector<>()).when(manager).damageInfantryIn(eq(building), anyInt(), eq(targetCoords), anyInt());
            Player player = new Player(0, "Attacker");
            game.addPlayer(0, player);
            Mek attacker = new BipedMek();
            attacker.setOwner(player);
            attacker.setPosition(new Coords(0, 0));
            attacker.setWeight(50);
            attacker.autoSetInternal();
            game.addEntity(attacker);
            WeaponMounted flamer = (WeaponMounted) attacker.addEquipment(EquipmentType.get("ISFlamer"),
                  Mek.LOC_LEFT_ARM);
            HexTarget target = new HexTarget(targetCoords, board, Targetable.TYPE_HEX_IGNITE);

            fire(game, manager, attacker, flamer, target, 2, 2);

            verify(manager).damageBuilding(building, 2, targetCoords);
        } finally {
            Game.rulesManager = previous;
        }
    }

    @Test
    void plasmaHeatIsRolledForEachHitAndAccumulatesWithFlamerHeat() throws Exception {
        RulesManager previous = Game.rulesManager;
        try {
            TWGameManager manager = spy(new TWGameManager());
            doNothing().when(manager).sendChangedHex(any(Coords.class), anyInt());
            Game game = manager.getGame();
            Board board = Board.createEmptyBoard(2, 1);
            Coords targetCoords = new Coords(1, 0);
            board.setHex(1, 0, new Hex(0, "woods:1", null));
            game.setBoard(board);
            Game.rulesManager = new CoreRulesManager();
            Player player = new Player(0, "Attacker");
            game.addPlayer(0, player);
            Mek attacker = new BipedMek();
            attacker.setOwner(player);
            attacker.setPosition(new Coords(0, 0));
            attacker.setWeight(50);
            attacker.autoSetInternal();
            game.addEntity(attacker);
            WeaponMounted rifle = (WeaponMounted) attacker.addEquipment(EquipmentType.get("ISPlasmaRifle"),
                  Mek.LOC_LEFT_ARM);
            rifle.setLinked(attacker.addEquipment(EquipmentType.get("ISPlasmaRifleAmmo"), Mek.LOC_LEFT_TORSO));
            WeaponMounted flamer = (WeaponMounted) attacker.addEquipment(EquipmentType.get("ISFlamer"),
                  Mek.LOC_RIGHT_ARM);
            HexTarget target = new HexTarget(targetCoords, board, Targetable.TYPE_HEX_IGNITE);

            try (var dice = mockStatic(Compute.class, CALLS_REAL_METHODS)) {
                dice.when(Compute::d6).thenReturn(1);
                dice.clearInvocations();
                fire(game, manager, attacker, rifle, target, 2, 2);
                fire(game, manager, attacker, rifle, target, 3, 2);
                fire(game, manager, attacker, flamer, target, 2, 2);
                manager.resolveFireIgnitionAttacks(new Vector<>());
                assertFalse(board.getHex(targetCoords).containsTerrain(Terrains.FIRE));

                fire(game, manager, attacker, rifle, target, 2, 2);
                fire(game, manager, attacker, rifle, target, 2, 2);
                fire(game, manager, attacker, flamer, target, 2, 2);
                assertFalse(board.getHex(targetCoords).containsTerrain(Terrains.FIRE));
                manager.resolveFireIgnitionAttacks(new Vector<>());
                assertTrue(board.getHex(targetCoords).containsTerrain(Terrains.FIRE));
                verify(manager, times(3)).addFireIgnitionAttack(targetCoords, 0, 1, 0);
                dice.verify(Compute::d6, times(3));
            }
        } finally {
            Game.rulesManager = previous;
        }
    }

    private static void fire(Game game, TWGameManager manager, Mek attacker, WeaponMounted weapon, HexTarget target,
          int targetNumber, int rollValue) {
        WeaponAttackAction action = new WeaponAttackAction(attacker.getId(), target.getTargetType(), target.getId(),
              weapon.getEquipmentNum());
        WeaponHandler handler = (WeaponHandler) ((Weapon) weapon.getType()).getCorrectHandler(
              new ToHitData(targetNumber, "test"), action, game, manager);
        Roll roll = mock(Roll.class);
        when(roll.getIntValue()).thenReturn(rollValue);
        when(roll.getReport()).thenReturn(Integer.toString(rollValue));
        handler.roll = roll;
        handler.handle(GamePhase.FIRING, new Vector<>());
    }
}
