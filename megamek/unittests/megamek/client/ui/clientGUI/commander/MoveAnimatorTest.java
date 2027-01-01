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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.options.OptionsConstants;
import megamek.common.units.BipedMek;
import megamek.common.units.UnitLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Units walking their moves hex by hex on the Commander map: how fast, which way they face, that long moves still end
 * soon, and that under double blind an enemy is shown only from where the side could see it.
 */
class MoveAnimatorTest {

    private CommanderTestGame world;
    private final AtomicLong clock = new AtomicLong(100_000);
    private Set<Coords> seenHexes = Set.of();
    private MoveAnimator walks;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        world = new CommanderTestGame();
        walks = new MoveAnimator(() -> world.game, () -> world.commander, clock::get,
              (hex, boardId) -> seenHexes.contains(hex));
    }

    private BipedMek mek(int id, Player owner, String hex, int facing) {
        BipedMek mek = new BipedMek();
        mek.setId(id);
        mek.setOwner(owner);
        mek.setPosition(Coords.parseHexNumber(hex));
        mek.setFacing(facing);
        mek.setGame(world.game);
        return mek;
    }

    private static List<UnitLocation> steps(int unitId, String... hexes) {
        List<UnitLocation> steps = new ArrayList<>();
        for (String hex : hexes) {
            steps.add(new UnitLocation(unitId, Coords.parseHexNumber(hex), 3, 0, 0));
        }
        return steps;
    }

    private static Coords hex(String number) {
        return Coords.parseHexNumber(number);
    }

    private void doubleBlind() {
        world.game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
    }

    @Test
    void anOwnUnitWalksFromWhereItStoodHexByHex() {
        BipedMek before = mek(1, world.blue, "0303", 3);
        BipedMek after = mek(1, world.blue, "0305", 3);

        List<UnitLocation> shown = walks.unitMoved(after, before, steps(1, "0304", "0305"));
        MoveAnimator.Pose atStart = walks.poseOf(1).orElseThrow();
        clock.addAndGet(MoveAnimator.STEP_MILLIS / 2);
        MoveAnimator.Pose halfway = walks.poseOf(1).orElseThrow();
        clock.addAndGet(MoveAnimator.STEP_MILLIS);
        MoveAnimator.Pose secondStep = walks.poseOf(1).orElseThrow();
        clock.addAndGet(MoveAnimator.STEP_MILLIS);

        assertEquals(3, shown.size());
        assertEquals(hex("0303"), atStart.from());
        assertEquals(hex("0304"), atStart.to());
        assertEquals(0.5, halfway.progress(), 0.01);
        assertEquals(hex("0304"), secondStep.from());
        assertEquals(hex("0305"), secondStep.to());
        assertTrue(walks.poseOf(1).isEmpty(), "at the end it stands where it stopped");
        assertFalse(walks.isAnimating());
    }

    @Test
    void aTurnInPlaceTakesTheNewFacingHalfwayThrough() {
        BipedMek before = mek(1, world.blue, "0303", 0);
        BipedMek after = mek(1, world.blue, "0303", 1);
        List<UnitLocation> turn = List.of(new UnitLocation(1, hex("0303"), 1, 0, 0));

        walks.unitMoved(after, before, turn);
        int facingFirst = walks.poseOf(1).orElseThrow().facing();
        clock.addAndGet((MoveAnimator.TURN_MILLIS * 3) / 4);
        int facingLater = walks.poseOf(1).orElseThrow().facing();

        assertEquals(0, facingFirst);
        assertEquals(1, facingLater);
    }

    @Test
    void aLongMoveStillEndsSoon() {
        BipedMek before = mek(1, world.blue, "0101", 3);
        BipedMek after = mek(1, world.blue, "0130", 3);
        String[] hexes = new String[29];
        for (int row = 2; row <= 30; row++) {
            hexes[row - 2] = String.format("01%02d", row);
        }

        walks.unitMoved(after, before, steps(1, hexes));
        clock.addAndGet(MoveAnimator.MAX_MOVE_MILLIS - 50);
        boolean stillWalking = walks.poseOf(1).isPresent();
        clock.addAndGet(60);

        assertTrue(stillWalking);
        assertTrue(walks.poseOf(1).isEmpty(), "done within " + MoveAnimator.MAX_MOVE_MILLIS + " ms");
    }

    @Test
    void withoutDoubleBlindAnEnemyWalksTheWholeWay() {
        BipedMek before = mek(9, world.red, "0310", 0);
        BipedMek after = mek(9, world.red, "0307", 0);

        assertEquals(4, walks.unitMoved(after, before, steps(9, "0309", "0308", "0307")).size());
    }

    @Test
    void underDoubleBlindAnEnemyComingIntoSightIsShownFromTheFirstHexTheSideSees() {
        doubleBlind();
        seenHexes = Set.of(hex("0308"), hex("0307"));
        BipedMek after = mek(9, world.red, "0307", 0);

        // this player did not have it before: it was out of sight
        List<UnitLocation> shown = walks.unitMoved(after, null, steps(9, "0310", "0309", "0308", "0307"));

        assertEquals(List.of(hex("0308"), hex("0307")), shown.stream().map(UnitLocation::coords).toList());
        assertEquals(hex("0308"), walks.poseOf(9).orElseThrow().from(), "never drawn on hexes the side did not see");
    }

    @Test
    void underDoubleBlindAnEnemySeenNoneOfTheWayIsNotWalked() {
        doubleBlind();
        BipedMek before = mek(9, world.red, "0310", 0);
        BipedMek after = mek(9, world.red, "0308", 0);

        assertTrue(walks.unitMoved(after, before, steps(9, "0309", "0308")).isEmpty());
        assertTrue(walks.poseOf(9).isEmpty());
    }

    @Test
    void underDoubleBlindAnEnemyTheSideSawWhereItStoodWalksTheWholeWay() {
        doubleBlind();
        BipedMek before = mek(9, world.red, "0310", 0);
        before.addBeenSeenBy(world.commander);
        BipedMek after = mek(9, world.red, "0308", 0);

        assertEquals(3, walks.unitMoved(after, before, steps(9, "0309", "0308")).size());
    }

    @Test
    void whenTheMovesAreOverEveryUnitStandsWhereItStopped() {
        walks.unitMoved(mek(1, world.blue, "0305", 3), mek(1, world.blue, "0303", 3), steps(1, "0304", "0305"));

        walks.finishAll();

        assertTrue(walks.poseOf(1).isEmpty());
        assertFalse(walks.isAnimating());
    }
}
