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
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;

import megamek.common.Player;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.net.enums.PacketCommand;
import megamek.common.net.packets.Packet;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.ConvFighter;
import megamek.common.units.Entity;
import megamek.common.units.FighterSquadron;
import megamek.server.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests for #9671: the server checks a Form Squadron packet itself, instead of trusting the lobby.
 */
class SquadronFormPacketTest {

    private static final int CONNECTION_ID = 0;
    private static final int SQUADRON_ID = 1000;

    private Game game;
    private Player player;
    private TWGameManager gameManager;
    private Server server;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() throws Exception {
        game = new Game();
        game.setPhase(GamePhase.LOUNGE);
        player = new Player(CONNECTION_ID, "Player");
        game.addPlayer(CONNECTION_ID, player);
        gameManager = new TWGameManager();
        gameManager.setGame(game);
        // Port 0 binds an ephemeral port; the server is only needed so that packet sends have a target
        server = new Server(null, 0, gameManager);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.die();
        }
    }

    @Test
    @DisplayName("Six aerospace fighters form a squadron")
    void sixFightersFormSquadron() {
        List<Integer> fighterIds = addFighters(6);

        sendFormSquadron(fighterIds);

        FighterSquadron squadron = (FighterSquadron) game.getEntity(SQUADRON_ID);
        assertEquals(6, squadron.getSubEntities().size());
        for (int fighterId : fighterIds) {
            assertEquals(SQUADRON_ID, game.getEntity(fighterId).getTransportId());
        }
    }

    @Test
    @DisplayName("Seven fighters are refused, and nothing changes")
    void sevenFightersRefused() {
        List<Integer> fighterIds = addFighters(7);

        sendFormSquadron(fighterIds);

        assertNull(game.getEntity(SQUADRON_ID));
        for (int fighterId : fighterIds) {
            assertEquals(Entity.NONE, game.getEntity(fighterId).getTransportId());
        }
    }

    @Test
    @DisplayName("Conventional and aerospace fighters together are refused")
    void mixedKindsRefused() {
        List<Integer> fighterIds = addFighters(2);
        ConvFighter conventional = new ConvFighter();
        conventional.setChassis("Boeing Jump Bomber");
        conventional.setOwner(player);
        game.addEntity(conventional);
        fighterIds.add(conventional.getId());

        sendFormSquadron(fighterIds);

        assertNull(game.getEntity(SQUADRON_ID));
        assertEquals(Entity.NONE, conventional.getTransportId());
    }

    private void sendFormSquadron(List<Integer> fighterIds) {
        FighterSquadron squadron = new FighterSquadron("Alpha");
        squadron.setOwner(player);
        squadron.setId(SQUADRON_ID);
        gameManager.handlePacket(CONNECTION_ID, new Packet(PacketCommand.SQUADRON_ADD, squadron, fighterIds));
    }

    private List<Integer> addFighters(int count) {
        List<Integer> fighterIds = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            AeroSpaceFighter fighter = new AeroSpaceFighter();
            fighter.setChassis("Shade");
            fighter.setOwner(player);
            game.addEntity(fighter);
            fighterIds.add(fighter.getId());
        }
        return fighterIds;
    }
}
