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
package megamek.common.units;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;

import java.util.ArrayList;
import java.util.List;

import megamek.common.Player;
import megamek.common.bays.ASFBay;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.net.packets.Packet;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Regression tests for #9666: loading, unloading or launching a fighter squadron must not break its fighters' link
 * to the squadron. The squadron carries the carrier's id; its fighters always carry the squadron's id.
 */
class FighterSquadronTransportTest {

    private Game game;
    private Player player;
    private TWGameManager gameManager;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setPhase(GamePhase.LOUNGE);
        player = new Player(1, "Player");
        game.addPlayer(1, player);
        // No server runs in a unit test; drop the update packets loadUnit sends
        gameManager = spy(new TWGameManager());
        doNothing().when(gameManager).send(any(Packet.class));
        gameManager.setGame(game);
    }

    @Test
    @DisplayName("A squadron loaded onto a carrier is carried, and its fighters stay in the squadron")
    void loadOntoCarrierKeepsFightersInSquadron() {
        FighterSquadron squadron = createSquadron("Alpha", 2);
        Dropship carrier = createCarrier();

        gameManager.loadUnit(carrier, squadron, -1);

        assertEquals(carrier.getId(), squadron.getTransportId());
        assertTrue(squadron.isTransported());
        assertFightersInSquadron(squadron);
    }

    @Test
    @DisplayName("Unloading or launching a squadron leaves its fighters in the squadron")
    void launchKeepsFightersInSquadron() {
        FighterSquadron squadron = createSquadron("Alpha", 2);
        Dropship carrier = createCarrier();
        gameManager.loadUnit(carrier, squadron, -1);

        // What TWGameManager.unloadUnit and launchUnit do to the launched unit
        carrier.unload(squadron);
        squadron.setTransportId(Entity.NONE);

        assertFalse(squadron.isTransported());
        assertFightersInSquadron(squadron);
    }

    @Test
    @DisplayName("When squadron A joins squadron B, A's fighters move to B")
    void joiningSquadronMovesFightersToNewSquadron() {
        FighterSquadron joining = createSquadron("Alpha", 2);
        FighterSquadron receiving = createSquadron("Bravo", 2);

        receiving.load(joining, false);

        assertEquals(4, receiving.getSubEntities().size());
        assertFightersInSquadron(receiving);
    }

    private void assertFightersInSquadron(FighterSquadron squadron) {
        for (Entity fighter : squadron.getSubEntities()) {
            assertEquals(squadron.getId(), fighter.getTransportId(), fighter.getDisplayName());
            assertTrue(fighter.isPartOfFighterSquadron(), fighter.getDisplayName());
        }
    }

    private FighterSquadron createSquadron(String name, int fighterCount) {
        FighterSquadron squadron = new FighterSquadron(name);
        squadron.setOwner(player);
        game.addEntity(squadron);
        List<AeroSpaceFighter> fighters = new ArrayList<>();
        for (int i = 0; i < fighterCount; i++) {
            AeroSpaceFighter fighter = new AeroSpaceFighter();
            fighter.setChassis(name + " Fighter");
            fighter.setModel(String.valueOf(i + 1));
            fighter.setOwner(player);
            game.addEntity(fighter);
            fighters.add(fighter);
        }
        for (AeroSpaceFighter fighter : fighters) {
            squadron.load(fighter, false);
        }
        return squadron;
    }

    private Dropship createCarrier() {
        Dropship carrier = new Dropship();
        carrier.setChassis("Carrier");
        carrier.setOwner(player);
        carrier.addTransporter(new ASFBay(12, 2, 1));
        game.addEntity(carrier);
        return carrier;
    }
}
