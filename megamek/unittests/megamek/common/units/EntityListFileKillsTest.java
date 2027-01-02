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

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import megamek.client.Client;
import megamek.common.Player;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.interfaces.IEntityRemovalConditions;
import megamek.common.loaders.MULParser;
import megamek.common.loaders.MekFileParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests the kills section of the end-of-game MUL. Two destroyed units can share a display name (MekHQ issue #2412).
 */
class EntityListFileKillsTest {
    private static final String ENEMY_UNIT = "Archer ARC-2R";
    private static final String ENEMY_NAME = ENEMY_UNIT + " (Pirates)";
    private static final String ALPHA = "11111111-1111-1111-1111-111111111111";
    private static final String BRAVO = "22222222-2222-2222-2222-222222222222";

    @TempDir
    Path tempDir;

    private final Game game = new Game();
    private final Player localPlayer = new Player(0, "Commander");
    private final Player enemy = new Player(1, "Pirates");

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void enemiesWithTheSameNameKeepTheirOwnKillers() throws Exception {
        localPlayer.setTeam(1);
        enemy.setTeam(2);
        game.addPlayer(localPlayer.getId(), localPlayer);
        game.addPlayer(enemy.getId(), enemy);
        Entity alpha = addUnit("Atlas AS7-CM", localPlayer, ALPHA);
        Entity bravo = addUnit("Atlas AS7-CM", localPlayer, BRAVO);
        Entity wreck = destroy(addUnit(ENEMY_UNIT, enemy, "-1"), alpha, IEntityRemovalConditions.REMOVE_SALVAGEABLE);
        Entity abandoned = destroy(addUnit(ENEMY_UNIT, enemy, "-1"), bravo, IEntityRemovalConditions.REMOVE_EJECTED);
        Entity devastated = destroy(addUnit(ENEMY_UNIT, enemy, "-1"), null, IEntityRemovalConditions.REMOVE_DEVASTATED);

        Client client = mock(Client.class);
        when(client.getGame()).thenReturn(game);
        when(client.playerExists(anyInt())).thenReturn(true);
        File file = tempDir.resolve("results.mul").toFile();
        EntityListFile.saveTo(file, client, localPlayer);

        try (InputStream saved = new FileInputStream(file)) {
            assertEquals(Set.of(new KillCredit(wreck.getId(), ENEMY_NAME, ALPHA),
                        new KillCredit(abandoned.getId(), ENEMY_NAME, BRAVO),
                        new KillCredit(devastated.getId(), ENEMY_NAME, MULParser.VALUE_NONE)),
                  Set.copyOf(new MULParser(saved, null).getKillCredits()));
        }
    }

    @Test
    void killsSavedWithoutIdsLoadByName() throws Exception {
        String mul = """
              <record>
                <kills>
                  <kill killed="Archer ARC-2R" killer="None"/>
                  <kill killed="Archer ARC-2R #2" killer="%s"/>
                  <kill killed="Archer ARC-2R" killer="%s"/>
                </kills>
              </record>
              """.formatted(BRAVO, ALPHA);

        MULParser parser = new MULParser(new ByteArrayInputStream(mul.getBytes(UTF_8)), null);

        assertEquals(List.of(new KillCredit(Entity.NONE, "Archer ARC-2R #2", BRAVO),
              new KillCredit(Entity.NONE, "Archer ARC-2R", ALPHA)), parser.getKillCredits());
    }

    private Entity addUnit(String unitName, Player owner, String externalId) throws Exception {
        Entity entity = new MekFileParser(new File("testresources/data/mekfiles/" + unitName + ".mtf")).getEntity();
        entity.setOwner(owner);
        entity.setExternalIdAsString(externalId);
        entity.setId(game.getNextEntityId());
        game.addEntity(entity);
        return entity;
    }

    private Entity destroy(Entity victim, Entity killer, int condition) {
        if (killer != null) {
            killer.addKill(victim);
        }
        victim.setDestroyed(true);
        game.removeEntity(victim.getId(), condition);
        return victim;
    }
}
