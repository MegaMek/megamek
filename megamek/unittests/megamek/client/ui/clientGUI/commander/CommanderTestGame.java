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

import megamek.client.bot.AIType;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;

/**
 * A small game for the Commander tests: the Commander's own player and the CASPAR bot Blue on team 1, the Princess
 * bot Green allied on team 1, and the bot Red on team 2, on a 16 by 17 board.
 */
final class CommanderTestGame {

    static final int COMMANDER_ID = 1;
    static final int BLUE_ID = 2;
    static final int GREEN_ID = 3;
    static final int RED_ID = 4;

    final Game game;
    final Player commander = new Player(COMMANDER_ID, "Commander");
    final Player blue = new Player(BLUE_ID, "Blue");
    final Player green = new Player(GREEN_ID, "Green");
    final Player red = new Player(RED_ID, "Red");
    final CommanderSide side;

    CommanderTestGame() {
        this(new Game());
    }

    /**
     * @param game the game to fill in, such as a client's own, so a window built on that client shows this one
     */
    CommanderTestGame(Game game) {
        this.game = game;
        game.setBoard(0, new Board(16, 17));
        commander.setTeam(1);
        blue.setTeam(1);
        blue.setBot(true);
        green.setTeam(1);
        green.setBot(true);
        red.setTeam(2);
        red.setBot(true);
        game.addPlayer(COMMANDER_ID, commander);
        game.addPlayer(BLUE_ID, blue);
        game.addPlayer(GREEN_ID, green);
        game.addPlayer(RED_ID, red);
        game.recordBotType("Blue", AIType.CASPAR);
        game.recordBotType("Green", AIType.PRINCESS);
        game.recordBotType("Red", AIType.PRINCESS);
        side = new CommanderSide(() -> game, () -> commander);
        side.setCommandedBotName("Blue");
    }

    Entity mek(int id, Player owner, String hex) {
        BipedMek mek = new BipedMek();
        mek.setId(id);
        mek.setOwner(owner);
        mek.setChassis("Test Mek " + id);
        game.addEntity(mek);
        mek.setPosition(Coords.parseHexNumber(hex));
        return mek;
    }
}
