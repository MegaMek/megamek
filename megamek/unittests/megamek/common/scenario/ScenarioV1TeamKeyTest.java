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
package megamek.common.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import megamek.common.Configuration;
import megamek.common.Player;
import megamek.common.game.IGame;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Shipped V1 scenarios write a faction's team as {@code Team_Faction}, with a capital letter like every other faction
 * key. The loader only read {@code team_Faction}, so it ignored those lines and put each faction on a team of its own.
 *
 * <p>The tests use a board that ships with the test resources and a unit found both in mm-data and in
 * {@code testresources/data/mekfiles}, because some test fixtures leave the shared unit cache pointed at the small
 * test set.</p>
 */
class ScenarioV1TeamKeyTest {

    private static final String TEST_BOARDS_DIRECTORY = "testresources/data/scenarios/test_setups";
    private static final String TEST_BOARD = "testiceonwater";

    private static File originalBoardsDirectory;

    @TempDir
    Path tempDir;

    @BeforeAll
    static void useTestBoards() {
        originalBoardsDirectory = Configuration.boardsDir();
        Configuration.setBoardsDir(new File(TEST_BOARDS_DIRECTORY));
    }

    @AfterAll
    static void restoreBoardsDirectory() {
        Configuration.setBoardsDir(originalBoardsDirectory);
    }

    @Test
    void capitalizedTeamKeyPutsFactionsOnTheSameTeam() throws Exception {
        List<Integer> teams = loadTeams("""
              Team_A=1
              Team_B=2
              Team_C=2
              """);

        assertEquals(List.of(1, 2, 2), teams);
    }

    @Test
    void lowerCaseTeamKeyStillWorks() throws Exception {
        List<Integer> teams = loadTeams("""
              team_A=1
              team_B=2
              team_C=2
              """);

        assertEquals(List.of(1, 2, 2), teams);
    }

    @Test
    void lowerCaseTeamKeyWinsWhenBothAreGiven() throws Exception {
        List<Integer> teams = loadTeams("""
              team_A=3
              Team_A=1
              team_B=4
              team_C=4
              """);

        assertEquals(List.of(3, 4, 4), teams);
    }

    @Test
    void factionsWithoutATeamKeyStillGetTeamsOfTheirOwn() throws Exception {
        assertEquals(List.of(1, 2, 3), loadTeams(""));
    }

    private List<Integer> loadTeams(String teamLines) throws Exception {
        String content = """
              MMSVersion=1
              Name=Team key test
              Factions=A,B,C
              BoardWidth=1
              BoardHeight=1
              Maps=%s
              Unit_A_1=Locust LCT-1V,Pilot A,3,4,N,2,2
              Unit_B_1=Locust LCT-1V,Pilot B,3,4,N,3,3
              Unit_C_1=Locust LCT-1V,Pilot C,3,4,N,4,4
              """.formatted(TEST_BOARD) + teamLines;
        File scenarioFile = tempDir.resolve("TeamKeyTest.mms").toFile();
        Files.writeString(scenarioFile.toPath(), content, StandardCharsets.UTF_8);
        IGame game = new ScenarioLoader(scenarioFile).load().createGame();
        List<Integer> teams = new ArrayList<>();
        for (Player player : game.getPlayersList()) {
            teams.add(player.getTeam());
        }
        return teams;
    }
}
