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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import megamek.client.Client;
import megamek.common.Hex;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.units.BipedMek;
import megamek.common.units.Terrains;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The window shown with Alt held on the Commander map: the hex itself, as the main map shows it.
 */
class HexHoverTextTest {

    private HexHoverText hover;
    private Game game;
    private Client client;
    private final Coords pond = new Coords(3, 4);
    private final Coords forest = new Coords(5, 5);

    @BeforeEach
    void setUp() {
        game = new Game();
        Hex[] hexes = new Hex[10 * 10];
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 10; x++) {
                Coords at = new Coords(x, y);
                String terrain = at.equals(pond) ? "water:2" : (at.equals(forest) ? "woods:2" : "");
                hexes[(y * 10) + x] = new Hex(at.equals(forest) ? 1 : 0, terrain, "", at);
            }
        }
        game.setBoard(0, new Board(10, 10, hexes));
        client = mock(Client.class);
        when(client.getGame()).thenReturn(game);
        hover = new HexHoverText(client);
    }

    @Test
    void itTellsTheHexNumberAndItsWaterDepth() {
        String text = hover.textFor(pond);

        assertNotNull(text);
        assertTrue(text.contains(pond.getBoardNum()), text);
        assertTrue(text.contains(Terrains.getDisplayName(Terrains.WATER, 2)), text);
    }

    @Test
    void itTellsWhatGrowsThere() {
        String text = hover.textFor(forest);

        assertNotNull(text);
        assertTrue(text.contains(Terrains.getDisplayName(Terrains.WOODS, 2)), text);
        assertFalse(text.contains(Terrains.getDisplayName(Terrains.WATER, 2)), text);
    }

    @Test
    void itTellsWhoIsThereAsTheSideSeesIt() {
        Player blue = new Player(1, "Blue");
        blue.setTeam(1);
        Player red = new Player(2, "Red");
        red.setTeam(2);
        game.addPlayer(1, blue);
        game.addPlayer(2, red);
        when(client.getLocalPlayer()).thenReturn(blue);
        BipedMek own = new BipedMek();
        own.setId(7);
        own.setOwner(blue);
        own.setChassis("Wolverine");
        own.setModel("WVR-6R");
        game.addEntity(own);
        own.setPosition(forest);
        BipedMek hidden = new BipedMek();
        hidden.setId(8);
        hidden.setOwner(red);
        hidden.setChassis("Commando");
        hidden.setModel("COM-2D");
        game.addEntity(hidden);
        hidden.setPosition(forest);
        game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);

        String text = hover.textFor(forest);

        assertTrue(text.contains("Wolverine WVR-6R"), text);
        assertFalse(text.contains("Commando"), "an enemy the side has not seen: " + text);
    }

    @Test
    void offTheBoardThereIsNothing() {
        assertNull(hover.textFor(new Coords(40, 40)));
        assertNull(hover.textFor(null));
    }
}
