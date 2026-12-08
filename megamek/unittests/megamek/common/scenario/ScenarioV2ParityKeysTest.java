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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import megamek.common.Configuration;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.IGame;
import megamek.common.jacksonAdapters.BoardDeserializer;
import megamek.common.units.Entity;
import megamek.common.units.IBuilding;
import megamek.server.totalWarfare.TWGameManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * V1 scenarios could ask for a random board, set the strength of bridges, hand out minefields and swap ammo types. V2
 * scenarios can now do the same with {@code random:}, {@code bridgecf:}, {@code minefields:} and an ammo {@code type:}.
 *
 * <p>The tests use the boards that ship with the test resources and a unit found both in mm-data and in
 * {@code testresources/data/mekfiles}, because some test fixtures leave the shared unit cache pointed at the small
 * test set.</p>
 */
class ScenarioV2ParityKeysTest {

    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());
    private static final File TEST_SCENARIOS_DIRECTORY = new File("testresources/data/scenarios");
    private static final File TEST_BOARDS_DIRECTORY = new File(TEST_SCENARIOS_DIRECTORY, "test_setups");
    private static final String BRIDGE_BOARD = "testiceonwater.board";
    /** Hex 0602 of the bridge board holds a bridge with CF 40. */
    private static final Coords BRIDGE_HEX = new Coords(5, 1);

    private static File originalBoardsDirectory;

    @TempDir
    Path tempDir;

    @BeforeAll
    static void useTestBoards() {
        originalBoardsDirectory = Configuration.boardsDir();
        Configuration.setBoardsDir(TEST_SCENARIOS_DIRECTORY);
    }

    @AfterAll
    static void restoreBoardsDirectory() {
        Configuration.setBoardsDir(originalBoardsDirectory);
    }

    @Test
    void bridgeStrengthIsSetOnABoardFile() throws Exception {
        Board unchanged = parseBoard("file: " + BRIDGE_BOARD + "\n");
        Board strengthened = parseBoard("file: " + BRIDGE_BOARD + "\nbridgecf: 90\n");

        assertEquals(40, bridgeStrength(unchanged));
        assertEquals(90, bridgeStrength(strengthened));
    }

    @Test
    void randomBoardComesFromTheGivenDirectory() throws Exception {
        Board board = parseBoard("random: [ test_setups ]\n");

        assertTrue((board.getWidth() > 0) && (board.getHeight() > 0));
    }

    @Test
    void randomBoardTakesBridgeStrengthToo() throws Exception {
        File onlyBridgeBoard = tempDir.resolve("only").toFile();
        assertTrue(onlyBridgeBoard.mkdirs());
        Files.copy(new File(TEST_BOARDS_DIRECTORY, BRIDGE_BOARD).toPath(),
              onlyBridgeBoard.toPath().resolve(BRIDGE_BOARD));
        File previousBoardsDirectory = Configuration.boardsDir();
        Configuration.setBoardsDir(tempDir.toFile());
        try {
            Board board = parseBoard("random: only\nbridgecf: 15\n");

            assertEquals(15, bridgeStrength(board));
        } finally {
            Configuration.setBoardsDir(previousBoardsDirectory);
        }
    }

    @Test
    void randomBoardFromADirectoryWithoutBoardsStopsTheLoad() {
        Exception exception = assertThrows(IllegalArgumentException.class,
              () -> parseBoard("random: [ no_such_directory ]\n"));

        assertTrue(exception.getMessage().contains("No board files found"), exception.getMessage());
    }

    @Test
    void randomCannotBeCombinedWithAFile() {
        assertThrows(IllegalArgumentException.class,
              () -> parseBoard("random: [ test_setups ]\nfile: " + BRIDGE_BOARD + "\n"));
    }

    @Test
    void minefieldsAreGivenToTheFaction() throws Exception {
        IGame game = loadScenario("""
                  minefields:
                    conventional: 3
                    vibra: 2
                    inferno: 1
              """);

        Player player = game.getPlayersList().getFirst();
        assertEquals(3, player.getNbrMFConventional());
        assertEquals(0, player.getNbrMFCommand());
        assertEquals(2, player.getNbrMFVibra());
        assertEquals(1, player.getNbrMFInferno());
    }

    @Test
    void minefieldsAreAlsoReadAsAList() throws Exception {
        IGame game = loadScenario("""
                  minefields:
                    - conventional: 2
                    - command: 1
              """);

        Player player = game.getPlayersList().getFirst();
        assertEquals(2, player.getNbrMFConventional());
        assertEquals(1, player.getNbrMFCommand());
    }

    @Test
    void unknownMinefieldKindStopsTheLoad() {
        Exception exception = assertThrows(Exception.class, () -> loadScenario("""
                  minefields:
                    conventionel: 2
              """));

        assertTrue(rootMessage(exception).contains("Unknown minefield kind conventionel"), rootMessage(exception));
    }

    @Test
    void damagePointsAreDealtWhenTheGameManagerIsReady() throws Exception {
        Scenario scenario = scenarioWithUnitLines("        damagepoints: 20\n");
        IGame game = scenario.createGame();
        Entity atlas = (Entity) game.getInGameObjects().getFirst();
        int healthBefore = atlas.getTotalArmor() + atlas.getTotalInternal();
        TWGameManager gameManager = new TWGameManager();
        gameManager.setGame(game);

        scenario.applyDamage(gameManager);

        assertEquals(healthBefore - 20, atlas.getTotalArmor() + atlas.getTotalInternal());
    }

    @Test
    void unitsWithoutDamagePointsAreLeftAlone() throws Exception {
        Scenario scenario = scenarioWithUnitLines("");
        IGame game = scenario.createGame();
        Entity atlas = (Entity) game.getInGameObjects().getFirst();
        int healthBefore = atlas.getTotalArmor() + atlas.getTotalInternal();
        TWGameManager gameManager = new TWGameManager();
        gameManager.setGame(game);

        scenario.applyDamage(gameManager);

        assertEquals(healthBefore, atlas.getTotalArmor() + atlas.getTotalInternal());
    }

    @Test
    void damagePointsThatAreNotANumberStopTheLoad() {
        Exception exception = assertThrows(Exception.class,
              () -> scenarioWithUnitLines("        damagepoints: lots\n").createGame());

        assertTrue(rootMessage(exception).contains("damagepoints takes a number above 0"), rootMessage(exception));
    }

    @Test
    void ammoTypeIsSwappedAndRefilled() throws Exception {
        Entity plain = readUnit("fullname: Atlas AS7-D\n");
        AmmoMounted originalBin = firstMainAmmoBin(plain);
        AmmoType otherType = alternativeFor(plain, originalBin);
        String slotEntry = slotEntry(plain, originalBin);

        Entity swapped = readUnit("fullname: Atlas AS7-D\nammo:\n" + slotEntry + "      type: \""
              + otherType.getInternalName() + "\"\n");

        AmmoMounted swappedBin = firstMainAmmoBin(swapped);
        assertEquals(otherType, swappedBin.getType());
        assertEquals(otherType.getShots(), swappedBin.getBaseShotsLeft());
    }

    @Test
    void shotsAreAppliedAfterTheSwap() throws Exception {
        Entity plain = readUnit("fullname: Atlas AS7-D\n");
        AmmoMounted originalBin = firstMainAmmoBin(plain);
        AmmoType otherType = alternativeFor(plain, originalBin);

        Entity swapped = readUnit("fullname: Atlas AS7-D\nammo:\n" + slotEntry(plain, originalBin)
              + "      type: \"" + otherType.getInternalName() + "\"\n      shots: 1\n");

        assertEquals(1, firstMainAmmoBin(swapped).getBaseShotsLeft());
    }

    @Test
    void ammoTypeThatDoesNotFitTheBinStopsTheLoad() throws Exception {
        Entity plain = readUnit("fullname: Atlas AS7-D\n");
        AmmoMounted originalBin = firstMainAmmoBin(plain);
        AmmoType wrongFamily = ammoOfAnotherFamily(originalBin);

        Exception exception = assertThrows(Exception.class, () -> readUnit("fullname: Atlas AS7-D\nammo:\n"
              + slotEntry(plain, originalBin) + "      type: \"" + wrongFamily.getInternalName() + "\"\n"));

        assertTrue(rootMessage(exception).contains("does not fit"), rootMessage(exception));
    }

    @Test
    void unknownAmmoTypeStopsTheLoad() throws Exception {
        Entity plain = readUnit("fullname: Atlas AS7-D\n");

        Exception exception = assertThrows(Exception.class, () -> readUnit("fullname: Atlas AS7-D\nammo:\n"
              + slotEntry(plain, firstMainAmmoBin(plain)) + "      type: No Such Ammo\n"));

        assertTrue(rootMessage(exception).contains("Unknown ammo type No Such Ammo"), rootMessage(exception));
    }

    private Board parseBoard(String yaml) throws Exception {
        JsonNode mapNode = YAML_MAPPER.readTree(yaml);
        List<Board> boards = BoardDeserializer.parse(mapNode, TEST_BOARDS_DIRECTORY);
        return boards.getFirst();
    }

    private int bridgeStrength(Board board) {
        IBuilding bridge = board.getBuildingAt(BRIDGE_HEX);
        assertNotNull(bridge, "the test board should have a bridge at 0602");
        return bridge.getCurrentCF(BRIDGE_HEX);
    }

    /** Loads a one-faction scenario whose faction carries the given extra lines (indented by six spaces). */
    private IGame loadScenario(String factionLines) throws Exception {
        return scenarioWithLines(factionLines, "").createGame();
    }

    /** Reads a one-unit scenario whose unit carries the given extra lines (indented by eight spaces). */
    private Scenario scenarioWithUnitLines(String unitLines) throws Exception {
        return scenarioWithLines("", unitLines);
    }

    private Scenario scenarioWithLines(String factionLines, String unitLines) throws Exception {
        Files.copy(new File(TEST_BOARDS_DIRECTORY, BRIDGE_BOARD).toPath(), tempDir.resolve(BRIDGE_BOARD));
        String scenario = """
              MMSVersion: 2
              name: Parity Keys
              description: test
              map: %s
              factions:
                - name: Miners
              %s
                  units:
                    - fullname: Atlas AS7-D
                      at: [ 3, 3 ]
              %s
              """.formatted(BRIDGE_BOARD, factionLines.stripTrailing(), unitLines.stripTrailing());
        File scenarioFile = tempDir.resolve("parity.mms").toFile();
        Files.writeString(scenarioFile.toPath(), scenario, StandardCharsets.UTF_8);
        return new ScenarioLoader(scenarioFile).load();
    }

    private Entity readUnit(String yaml) throws Exception {
        return YAML_MAPPER.readValue(yaml, Entity.class);
    }

    private AmmoMounted firstMainAmmoBin(Entity entity) {
        for (AmmoMounted ammo : entity.getAmmo()) {
            if (ammo.getLocation() != Entity.LOC_NONE) {
                return ammo;
            }
        }
        throw new IllegalStateException(entity + " has no ammo bin");
    }

    /** Writes the {@code ammo:} location and slot lines for a bin, ready for a {@code type:} or {@code shots:} line. */
    private String slotEntry(Entity entity, AmmoMounted bin) {
        int location = bin.getLocation();
        for (int slot = 0; slot < entity.getNumberOfCriticalSlots(location); slot++) {
            if ((entity.getCritical(location, slot) != null)
                  && (entity.getCritical(location, slot).getMount() == bin)) {
                return "  " + entity.getLocationAbbr(location) + ":\n    - slot: " + (slot + 1) + "\n";
            }
        }
        throw new IllegalStateException("No slot found for " + bin.getName());
    }

    /** Finds another munition for the same weapon: same family, rack size and weight, different type. */
    private AmmoType alternativeFor(Entity entity, AmmoMounted bin) {
        AmmoType current = bin.getType();
        for (Enumeration<EquipmentType> types = EquipmentType.getAllTypes(); types.hasMoreElements(); ) {
            if ((types.nextElement() instanceof AmmoType candidate)
                  && (candidate != current)
                  && (candidate.getAmmoType() == current.getAmmoType())
                  && (candidate.getRackSize() == current.getRackSize())
                  && (candidate.getTonnage(entity) == current.getTonnage(entity))
                  && (candidate.getShots() == current.getShots())
                  && !candidate.getMunitionType().equals(current.getMunitionType())) {
                return candidate;
            }
        }
        throw new IllegalStateException("No alternative munition for " + current.getName());
    }

    private AmmoType ammoOfAnotherFamily(AmmoMounted bin) {
        for (Enumeration<EquipmentType> types = EquipmentType.getAllTypes(); types.hasMoreElements(); ) {
            if ((types.nextElement() instanceof AmmoType candidate)
                  && (candidate.getAmmoType() != bin.getType().getAmmoType())) {
                assertNotEquals(bin.getType(), candidate);
                return candidate;
            }
        }
        throw new IllegalStateException("No ammo of another family found");
    }

    private String rootMessage(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return String.valueOf(cause.getMessage());
    }
}
