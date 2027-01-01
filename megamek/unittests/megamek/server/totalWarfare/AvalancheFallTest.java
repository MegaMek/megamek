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
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Vector;

import megamek.common.Hex;
import megamek.common.HitData;
import megamek.common.PhysicalResult;
import megamek.common.Player;
import megamek.common.ToHitData;
import megamek.common.actions.DfaAttackAction;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.game.Game;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rolls.PilotingRollData;
import megamek.common.rolls.Roll;
import megamek.common.rolls.TargetRoll;
import megamek.common.rules.RulesManager;
import megamek.common.rules.core.CoreRulesManager;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Mek;
import megamek.common.units.Targetable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Covers avalanches through the server's actual fall resolution. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AvalancheFallTest {
    private RulesManager originalRules;
    private TWGameManager manager;
    private Game game;
    private Board board;
    private Mek mek;
    private Crew crew;
    private final Coords start = new Coords(3, 5);
    private final Coords first = start.translated(0);
    private final Coords second = first.translated(0);
    private final Coords third = second.translated(0);

    /** Initializes one manager to avoid repeatedly scanning all available boards. */
    @BeforeAll
    void initialize() {
        originalRules = Game.rulesManager;
        EquipmentType.initializeTypes();
        manager = spy(new TWGameManager());
        doReturn(new Vector<>()).when(manager).damageEntity(any(Entity.class), any(HitData.class), anyInt());
        doReturn(new Vector<>()).when(manager).damageCrew(any(Entity.class), anyInt());
        doNothing().when(manager).send(any());
        doNothing().when(manager).entityUpdate(anyInt());
    }

    /** Restores the process-wide rules manager. */
    @AfterAll
    void restoreRules() {
        Game.rulesManager = originalRules;
    }

    /** Creates a fresh game with a downhill snowy path. */
    @BeforeEach
    void prepareGame() {
        game = new Game();
        game.setPhase(GamePhase.MOVEMENT);
        board = Board.createEmptyBoard(7, 7);
        board.setHex(start, new Hex(6, "snow:1", null));
        board.setHex(first, new Hex(4, "snow:1;woods:2", null));
        board.setHex(second, new Hex(1, "snow:1", null));
        board.setHex(third, new Hex(0, "", null));
        game.setBoard(board);
        Player player = new Player(0, "Test");
        game.addPlayer(0, player);
        mek = spy(new BipedMek());
        mek.setOwner(player);
        mek.setWeight(50);
        mek.setId(1);
        mek.setPosition(start);
        mek.setDeployed(true);
        crew = spy(mek.getCrew());
        mek.setCrew(crew);
        game.addEntity(mek);
        manager.setGame(game);
        Game.rulesManager = new CoreRulesManager();
        clearInvocations(manager);
    }

    /**
     * Creates a deterministic die roll.
     *
     * @param value the total to return
     * @return the roll
     */
    private Roll dice(int value) {
        Roll roll = mock(Roll.class);
        when(roll.getIntValue()).thenReturn(value);
        return roll;
    }

    /** The original failed PSR is reused, and all damage is dealt only at the final landing hex. */
    @Test
    void fallSlidesUntilSuccessfulCheckThenAppliesOneFall() {
        doReturn(dice(6), dice(8)).when(crew).rollPilotingSkill();
        doReturn(dice(12)).when(crew).rollPilotingSkill(anyInt());
        PilotingRollData initial = new PilotingRollData(mek.getId(), 7, "initial check");

        manager.doEntityFall(mek, start, 2, 0, initial, false, false);

        assertEquals(second, mek.getPosition());
        assertTrue(mek.isProne());
        assertEquals(9, mek.getLevelsFallen(), "two initial levels, five downhill, one woods, plus one");
        verify(crew, times(2)).rollPilotingSkill();
        verify(manager, times(9)).damageEntity(any(Entity.class), any(HitData.class), anyInt());
    }

    /** Total Warfare still resolves the fall where it happened without an avalanche. */
    @Test
    void totalWarfareFallDoesNotSlide() {
        Game.rulesManager = new TWRulesManager();
        doReturn(dice(12)).when(crew).rollPilotingSkill(anyInt());

        manager.doEntityFall(mek, start, 0, 0, new PilotingRollData(mek.getId(), 7, "initial check"), false, false);

        assertEquals(start, mek.getPosition());
        assertEquals(1, mek.getLevelsFallen());
    }

    /** A failed wind landing check causes one extra fall level. */
    @Test
    void windJumpLandingFailureAddsOneFallLevel() {
        board.setHex(start, new Hex());
        game.getPlanetaryConditions().setWind(Wind.MOD_GALE);
        doReturn(dice(2)).when(crew).rollPilotingSkill();
        doReturn(dice(12)).when(crew).rollPilotingSkill(anyInt());

        assertFalse(manager.doSkillCheckInPlace(mek, mek.checkLandingInWind(EntityMovementType.MOVE_JUMP)));
        assertTrue(mek.isProne());
        assertEquals(2, mek.getLevelsFallen());
    }

    /** A successful wind landing check does not cause a fall. */
    @Test
    void successfulWindJumpLandingDoesNotFall() {
        board.setHex(start, new Hex());
        game.getPlanetaryConditions().setWind(Wind.MOD_GALE);
        doReturn(dice(12)).when(crew).rollPilotingSkill();

        assertTrue(manager.doSkillCheckInPlace(mek, mek.checkLandingInWind(EntityMovementType.MOVE_JUMP)));
        assertFalse(mek.isProne());
        assertEquals(0, mek.getLevelsFallen());
    }

    /** The extra level survives reconstruction of deferred DFA piloting rolls. */
    @Test
    void deferredDfaCheckPreservesWindFallLevel() {
        board.setHex(start, new Hex());
        game.getPlanetaryConditions().setWind(Wind.MOD_GALE);
        game.setPhase(GamePhase.PHYSICAL);
        doReturn(dice(2)).when(crew).rollPilotingSkill();
        doReturn(dice(12)).when(crew).rollPilotingSkill(anyInt());
        PilotingRollData dfa = new PilotingRollData(mek.getId(), 0, "executed death from above");
        dfa.setAdditionalFallLevels(1);
        game.addPSR(dfa);

        manager.resolvePilotingRolls(mek);

        assertTrue(mek.isProne());
        assertEquals(2, mek.getLevelsFallen());
    }

    /**
     * A DFA whose target moved falls through the ordinary displacement path with the extra wind level.
     *
     * @throws ReflectiveOperationException if the DFA resolver cannot be invoked
     */
    @Test
    void dfaAgainstMovedTargetAddsWindFallLevel() throws ReflectiveOperationException {
        board.setHex(start, new Hex());
        board.setHex(first, new Hex());
        board.setHex(second, new Hex());
        game.setPhase(GamePhase.PHYSICAL);
        game.getPlanetaryConditions().setWind(Wind.MOD_GALE);
        mek.setElevation(1);
        Mek target = new BipedMek();
        target.setId(2);
        target.setOwner(game.getPlayer(0));
        target.setPosition(second);
        target.setDeployed(true);
        game.addEntity(target);
        DfaAttackAction action = new DfaAttackAction(mek.getId(), Targetable.TYPE_ENTITY, target.getId(), first);
        mek.setDisplacementAttack(action);
        PhysicalResult result = new PhysicalResult();
        result.aaa = action;
        result.toHit = new ToHitData(7, "test");
        result.roll = dice(7);
        doReturn(dice(12)).when(crew).rollPilotingSkill(anyInt());

        Method resolver = TWGameManager.class.getDeclaredMethod("resolveDfaAttack", PhysicalResult.class, int.class);
        resolver.setAccessible(true);
        resolver.invoke(manager, result, -1);

        assertTrue(mek.isProne());
        assertEquals(3, mek.getLevelsFallen());
    }

    /** An automatic fall uses innate piloting modifiers, not the automatic-failure marker. */
    @Test
    void automaticFallUsesBasePilotingRoll() {
        doReturn(new PilotingRollData(mek.getId(), 9, "innate modifiers")).when(mek).getBasePilotingRoll();
        doReturn(dice(8), dice(10)).when(crew).rollPilotingSkill();
        PilotingRollData automatic = new PilotingRollData(mek.getId(), TargetRoll.AUTOMATIC_FAIL, "automatic fall");

        TWGameManager.AvalancheFall result = manager.resolveAvalanche(mek, start, automatic, new Vector<>());

        assertEquals(second, result.position());
        assertEquals(6, result.additionalLevels());
        verify(crew, times(2)).rollPilotingSkill();
    }

    /** Failing the checks carries the Mek straight ahead and stops immediately in a clear hex. */
    @Test
    void failingChecksStopsOnNonSnowAndCountsHeavyWoods() {
        doReturn(dice(2), dice(2)).when(crew).rollPilotingSkill();
        TWGameManager.AvalancheFall result = manager.resolveAvalanche(mek, start,
              new PilotingRollData(mek.getId(), 7, "check"), new Vector<>());

        assertEquals(third, result.position());
        assertEquals(7, result.additionalLevels());
        verify(crew, times(2)).rollPilotingSkill();
    }

    /** A final water hex adds its depth to the one fall and uses the normal water damage rules. */
    @Test
    void avalancheIntoWaterIncludesDepthInFinalFall() {
        for (int direction = 0; direction < 6; direction++) {
            board.setHex(start.translated(direction), new Hex(6, "", null));
        }
        board.setHex(first, new Hex(4, "water:2", null));
        doReturn(dice(12)).when(crew).rollPilotingSkill(anyInt());

        manager.doEntityFall(mek, start, 1, 0,
              new PilotingRollData(mek.getId(), 7, "initial check"), false, false);

        assertEquals(first, mek.getPosition());
        assertEquals(-2, mek.getElevation());
        assertEquals(6, mek.getLevelsFallen());
        verify(manager, times(3)).damageEntity(any(Entity.class), any(HitData.class), anyInt());
    }

    /** A fall in a snow hex with no lower neighbor remains an ordinary fall. */
    @Test
    void noLowerNeighborDoesNotStartAvalanche() {
        board.setHex(start, new Hex(-1, "snow:1", null));
        assertNull(manager.resolveAvalanche(mek, start, new PilotingRollData(mek.getId(), 7, "check"),
              new Vector<>()));
        assertEquals(start, mek.getPosition());
    }

    /** A Mek in the avalanche path must make a domino check and is displaced before the slide continues. */
    @Test
    void avalancheDisplacesAndFallsOnFailedDominoCheck() {
        board.setHex(first, new Hex(4, "snow:1", null));
        board.setHex(second, new Hex(3, "", null));
        Player player = game.getPlayer(0);
        Mek target = new BipedMek();
        target.setOwner(player);
        target.setId(2);
        target.setWeight(50);
        target.setPosition(first);
        target.setDeployed(true);
        Crew targetCrew = spy(target.getCrew());
        doReturn(dice(2)).when(targetCrew).rollPilotingSkill();
        doReturn(dice(12)).when(targetCrew).rollPilotingSkill(anyInt());
        target.setCrew(targetCrew);
        game.addEntity(target);
        doReturn(dice(12)).when(crew).rollPilotingSkill();

        TWGameManager.AvalancheFall result = manager.resolveAvalanche(mek, start,
              new PilotingRollData(mek.getId(), 7, "check"), new Vector<>());

        assertEquals(first, result.position());
        assertEquals(second, target.getPosition());
        assertTrue(target.isProne());
        verify(targetCrew).rollPilotingSkill();
    }

    /** A successful domino check does not let a prone target dodge, but does not cause another fall. */
    @Test
    void successfulDominoCheckStillDisplacesProneMek() {
        board.setHex(first, new Hex(4, "snow:1", null));
        board.setHex(second, new Hex(3, "", null));
        Mek target = new BipedMek();
        target.setOwner(game.getPlayer(0));
        target.setId(2);
        target.setWeight(50);
        target.setPosition(first);
        target.setDeployed(true);
        target.setProne(true);
        Crew targetCrew = spy(target.getCrew());
        doReturn(dice(12)).when(targetCrew).rollPilotingSkill();
        target.setCrew(targetCrew);
        game.addEntity(target);
        doReturn(dice(12)).when(crew).rollPilotingSkill();

        manager.resolveAvalanche(mek, start, new PilotingRollData(mek.getId(), 7, "check"), new Vector<>());

        assertEquals(second, target.getPosition());
        assertTrue(target.isProne());
        verify(targetCrew).rollPilotingSkill();
    }

    /** Avalanche selection and the final fall use the falling Mek's board rather than the default board. */
    @Test
    void avalancheUsesEntityBoard() {
        game.setBoard(1, board);
        mek.setBoardId(1);
        doReturn(dice(12)).when(crew).rollPilotingSkill();
        doReturn(dice(12)).when(crew).rollPilotingSkill(anyInt());

        manager.doEntityFall(mek, start, 0, 0,
              new PilotingRollData(mek.getId(), 7, "initial check"), false, false);

        assertEquals(first, mek.getPosition());
        assertEquals(1, mek.getBoardId());
        assertEquals(4, mek.getLevelsFallen());
    }
}
