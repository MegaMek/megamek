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
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.Light;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Under double blind, which units a player without units of their own is sent. The Commander window's player hands
 * every unit to a bot on their team; with team vision on, they see what their team sees - their own side's units and
 * the enemies it has spotted - rather than only what the enemy has spotted.
 */
class ObserverTeamVisionTest {

    private TWGameManager gameManager;
    private Game game;
    private Player commander;
    private Player bot;
    private Player enemy;
    private Entity botUnit;
    private Entity hiddenEnemy;

    @BeforeAll
    static void beforeAll() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        gameManager = new TWGameManager();
        game = gameManager.getGame();
        megamek.common.Hex[] hexes = new megamek.common.Hex[40 * 40];
        for (int index = 0; index < hexes.length; index++) {
            hexes[index] = new megamek.common.Hex();
        }
        game.setBoard(0, new Board(40, 40, hexes));
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        game.getOptions().getOption(OptionsConstants.ADVANCED_TEAM_VISION).setValue(true);
        game.getPlanetaryConditions().setLight(Light.PITCH_BLACK);
        commander = player(1, "Commander", 1);
        bot = player(2, "Blue", 1);
        bot.setBot(true);
        enemy = player(3, "Red", 2);
        botUnit = mek(10, bot, new Coords(2, 2));
        hiddenEnemy = mek(20, enemy, new Coords(35, 35));
        commander.setObserver(true);
    }

    private Player player(int id, String name, int team) {
        Player player = new Player(id, name);
        player.setTeam(team);
        game.addPlayer(id, player);
        return player;
    }

    private Entity mek(int id, Player owner, Coords position) {
        BipedMek mek = new BipedMek();
        mek.setId(id);
        mek.setOwner(owner);
        game.addEntity(mek);
        mek.setPosition(position);
        mek.setDeployed(true);
        return mek;
    }

    @SuppressWarnings("unchecked")
    private List<Entity> sentTo(Player viewer) throws Exception {
        Method filter = TWGameManager.class.getDeclaredMethod("filterEntities", Player.class, List.class, Map.class);
        filter.setAccessible(true);
        return (List<Entity>) filter.invoke(gameManager, viewer, game.getEntitiesVector(), null);
    }

    @Test
    void theCommandersPlayerSeesTheirSidesUnitsButNotAHiddenEnemy() throws Exception {
        List<Entity> seen = sentTo(commander);

        assertTrue(seen.contains(botUnit), "the side's own unit");
        assertFalse(seen.contains(hiddenEnemy), "an enemy nobody on the side has spotted");
    }

    @Test
    void theyNeverSeeMoreThanTheirTeammate() throws Exception {
        assertEquals(sentTo(bot), sentTo(commander));
    }

    @Test
    void withoutTeamVisionAnObserverIsAsBefore() throws Exception {
        game.getOptions().getOption(OptionsConstants.ADVANCED_TEAM_VISION).setValue(false);

        // an observer sees what any enemy has spotted; at pitch black nobody spots anybody
        assertTrue(sentTo(commander).isEmpty());
    }

    @Test
    void anObserverWithNoTeammateLeftIsAsBefore() throws Exception {
        game.removeEntity(botUnit.getId(), 0);

        assertFalse(sentTo(commander).contains(hiddenEnemy));
    }

    @Test
    void anObserverWhoseTeammatesUnitsAreAllDestroyedIsAsBefore() throws Exception {
        botUnit.setDestroyed(true);

        assertEquals(asPlainObserver(), withTeamVision(), "no teammate left fighting: an observer as before");
    }

    @Test
    void playersNotYetOnATeamAreNoTeammates() throws Exception {
        commander.setTeam(Player.TEAM_UNASSIGNED);
        bot.setTeam(Player.TEAM_UNASSIGNED);

        assertEquals(asPlainObserver(), withTeamVision(), "an unassigned player's units give no team vision");
    }

    // what the commander's player is sent with team vision on, as the game is set up
    private List<Entity> withTeamVision() throws Exception {
        return sentTo(commander);
    }

    // what an observer is sent without team vision: as before the Commander window; team vision is put back after
    private List<Entity> asPlainObserver() throws Exception {
        game.getOptions().getOption(OptionsConstants.ADVANCED_TEAM_VISION).setValue(false);
        try {
            return sentTo(commander);
        } finally {
            game.getOptions().getOption(OptionsConstants.ADVANCED_TEAM_VISION).setValue(true);
        }
    }
}
