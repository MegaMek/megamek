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
package megamek.common.weapons.handlers.srm;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.util.Vector;

import megamek.common.Hex;
import megamek.common.HexTarget;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.ToHitData;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.rolls.Roll;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.Mek;
import megamek.common.units.Targetable;
import megamek.common.units.Terrains;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CoreInfernoIgnitionTest {
    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void successfulMissileHitsAccumulateAcrossAttacks() throws Exception {
        RulesManager previous = Game.rulesManager;
        try {
            TWGameManager manager = spy(new TWGameManager());
            doNothing().when(manager).sendChangedHex(any(Coords.class), anyInt());
            Game game = manager.getGame();
            Board board = Board.createEmptyBoard(2, 1);
            Coords coords = new Coords(1, 0);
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
            WeaponMounted launcher = (WeaponMounted) attacker.addEquipment(EquipmentType.get("ISSRM6"),
                  Mek.LOC_LEFT_ARM);
            AmmoType ammo = AmmoType.getMunitionsFor(AmmoType.AmmoTypeEnum.SRM).stream()
                  .filter(type -> type.getRackSize() == 6)
                  .filter(type -> type.getMunitionType().contains(AmmoType.Munitions.M_INFERNO))
                  .findFirst().orElseThrow();
            launcher.setLinked(attacker.addEquipment(ammo, Mek.LOC_LEFT_TORSO));
            HexTarget target = new HexTarget(coords, board, Targetable.TYPE_HEX_IGNITE);

            fire(game, manager, attacker, launcher, target);
            assertFalse(board.getHex(coords).containsTerrain(Terrains.FIRE));
            fire(game, manager, attacker, launcher, target);
            manager.resolveFireIgnitionAttacks(new Vector<>());
            assertTrue(board.getHex(coords).containsTerrain(Terrains.FIRE));
        } finally {
            Game.rulesManager = previous;
        }
    }

    private static void fire(Game game, TWGameManager manager, Mek attacker, WeaponMounted weapon, HexTarget target)
          throws Exception {
        WeaponAttackAction action = new WeaponAttackAction(attacker.getId(), target.getTargetType(), target.getId(),
              weapon.getEquipmentNum());
        SRMInfernoHandler handler = new SRMInfernoHandler(new ToHitData(2, "test"), action, game, manager) {
            @Override
            protected int calcHits(Vector<Report> reports) {
                return 2;
            }
        };
        Roll roll = mock(Roll.class);
        when(roll.getIntValue()).thenReturn(2);
        when(roll.getReport()).thenReturn("2");
        handler.roll = roll;
        handler.handle(GamePhase.FIRING, new Vector<>());
    }
}
