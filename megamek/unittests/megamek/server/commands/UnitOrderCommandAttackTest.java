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
package megamek.server.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import megamek.client.bot.AIType;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.orders.AttackOrder;
import megamek.common.units.BipedMek;
import megamek.server.Server;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Tests the attack orders and the quiet option of the unit order command, typed the way the Commander window sends
 * them.
 */
class UnitOrderCommandAttackTest {

    private static final int COMMANDER_CONNECTION = 2;
    private static final int ENEMY_CONNECTION = 3;
    private static final int BOT_CONNECTION = 4;
    private static final int BOT_UNIT_ID = 10;
    private static final int FRIENDLY_UNIT_ID = 11;
    private static final int ENEMY_UNIT_ID = 20;
    private static final String BOT_NAME = "Blue";

    private Game game;
    private UnitOrderCommand command;
    private Server server;
    private BipedMek botUnit;
    private BipedMek enemyUnit;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        Player commander = new Player(COMMANDER_CONNECTION, "Commander");
        commander.setTeam(1);
        game.addPlayer(COMMANDER_CONNECTION, commander);
        Player enemy = new Player(ENEMY_CONNECTION, "Red");
        enemy.setTeam(2);
        enemy.setBot(true);
        game.addPlayer(ENEMY_CONNECTION, enemy);
        Player bot = new Player(BOT_CONNECTION, BOT_NAME);
        bot.setBot(true);
        bot.setTeam(1);
        game.addPlayer(BOT_CONNECTION, bot);
        game.recordBotType(BOT_NAME, AIType.CASPAR);

        botUnit = mek(BOT_UNIT_ID, bot, "0505");
        mek(FRIENDLY_UNIT_ID, bot, "0506");
        enemyUnit = mek(ENEMY_UNIT_ID, enemy, "1010");

        TWGameManager gameManager = Mockito.mock(TWGameManager.class);
        Mockito.when(gameManager.getGame()).thenReturn(game);
        server = Mockito.mock(Server.class);
        Mockito.when(server.getGameManager()).thenReturn(gameManager);
        Mockito.when(server.getPlayer(Mockito.anyInt())).thenAnswer(
              invocation -> game.getPlayer(invocation.getArgument(0)));
        command = new UnitOrderCommand(server, gameManager);
    }

    private BipedMek mek(int id, Player owner, String hex) {
        BipedMek mek = new BipedMek();
        mek.setId(id);
        mek.setOwner(owner);
        game.addEntity(mek);
        mek.setPosition(Coords.parseHexNumber(hex));
        return mek;
    }

    private void runAs(int connection, int unitId, String... actionAndOptions) {
        String[] args = new String[actionAndOptions.length + 2];
        args[0] = UnitOrderCommand.COMMAND_NAME;
        args[1] = String.valueOf(unitId);
        System.arraycopy(actionAndOptions, 0, args, 2, actionAndOptions.length);
        command.run(connection, args);
    }

    @Test
    void anAttackOrderNamesTheTarget() {
        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "ATTACK", UnitOrderCommand.targetArgument(ENEMY_UNIT_ID));

        assertEquals(List.of(new AttackOrder(ENEMY_UNIT_ID)), botUnit.getUnitOrders().getAttackOrders());
    }

    @Test
    void aFriendlyUnitCannotBeAttacked() {
        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "ATTACK", UnitOrderCommand.targetArgument(FRIENDLY_UNIT_ID));

        assertFalse(botUnit.getUnitOrders().hasAttackOrder());
        Mockito.verify(server).sendServerChat(Mockito.eq(COMMANDER_CONNECTION),
              Mockito.contains("not an enemy"));
    }

    @Test
    void anAttackWithoutATargetIsRefused() {
        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "ATTACK");

        assertFalse(botUnit.getUnitOrders().hasAttackOrder());
    }

    @Test
    void anEnemyThatIsNotThereCannotBeAttacked() {
        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "ATTACK", UnitOrderCommand.targetArgument(99));

        assertFalse(botUnit.getUnitOrders().hasAttackOrder());
    }

    @Test
    void underDoubleBlindAHiddenEnemyCannotBeAttackedSoItsPlaceDoesNotLeak() {
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        // nobody on Blue's side has seen the enemy

        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "ATTACK", UnitOrderCommand.targetArgument(ENEMY_UNIT_ID));

        assertFalse(botUnit.getUnitOrders().hasAttackOrder());
        Mockito.verify(server).sendServerChat(Mockito.eq(COMMANDER_CONNECTION), Mockito.contains("cannot see"));

        // once Blue has seen it, the order stands
        enemyUnit.addBeenSeenBy(game.getPlayer(BOT_CONNECTION));
        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "ATTACK", UnitOrderCommand.targetArgument(ENEMY_UNIT_ID));
        assertTrue(botUnit.getUnitOrders().hasAttackOrder());
    }

    @Test
    void underDoubleBlindASensorReturnCannotBeAttackedSoWhichUnitItIsDoesNotLeak() {
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        game.getOptions().getOption(OptionsConstants.ADVANCED_TAC_OPS_SENSORS).setValue(true);
        // Blue's side knows of the enemy by sensors alone: a return, not a unit it can name
        enemyUnit.addBeenDetectedBy(game.getPlayer(BOT_CONNECTION));

        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "ATTACK", UnitOrderCommand.targetArgument(ENEMY_UNIT_ID));

        assertFalse(botUnit.getUnitOrders().hasAttackOrder());
        Mockito.verify(server).sendServerChat(Mockito.eq(COMMANDER_CONNECTION), Mockito.contains("cannot see"));
    }

    @Test
    void theQuietOptionSkipsTheConfirmationButNotTheOrder() {
        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "MOVE", "hexes=0808", UnitOrderCommand.quietArgument());

        assertEquals(List.of(Coords.parseHexNumber("0808")), botUnit.getUnitOrders().getRoute());
        Mockito.verify(server, Mockito.never()).sendServerChat(Mockito.anyInt(), Mockito.anyString());

        runAs(COMMANDER_CONNECTION, BOT_UNIT_ID, "MOVE", "hexes=0909");
        Mockito.verify(server).sendServerChat(Mockito.eq(COMMANDER_CONNECTION), Mockito.contains("updated"));
    }

    @Test
    void theEnemyCannotOrderTheBotsUnits() {
        runAs(ENEMY_CONNECTION, BOT_UNIT_ID, "ATTACK", UnitOrderCommand.targetArgument(FRIENDLY_UNIT_ID));

        assertFalse(botUnit.getUnitOrders().hasAttackOrder());
    }
}
