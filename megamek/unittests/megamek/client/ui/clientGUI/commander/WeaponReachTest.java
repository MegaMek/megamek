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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import megamek.common.Hex;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.units.BipedMek;
import megamek.common.units.Mek;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The range bands round a selected or hovered unit: which hexes its weapons reach, in which bracket, each weapon in
 * its own arc.
 */
class WeaponReachTest {

    private static final int NORTH = 0;
    private static final int SOUTH = 3;
    private static final Coords CENTRE = new Coords(20, 20);

    private Game game;
    private Board board;
    private BipedMek mek;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        game = new Game();
        Hex[] hexes = new Hex[40 * 40];
        for (int index = 0; index < hexes.length; index++) {
            hexes[index] = new Hex();
        }
        board = new Board(40, 40, hexes);
        game.setBoard(0, board);
        Player blue = new Player(1, "Blue");
        game.addPlayer(1, blue);
        mek = new BipedMek();
        mek.setId(1);
        mek.setOwner(blue);
        game.addEntity(mek);
        mek.setPosition(CENTRE);
        mek.setFacing(NORTH);
        mek.setSecondaryFacing(NORTH);
    }

    private WeaponMounted mount(String weapon, int location, boolean rear) throws Exception {
        return (WeaponMounted) mek.addEquipment(EquipmentType.get(weapon), location, rear);
    }

    @Test
    void aMediumLaserReachesThreeHexesShortSixMediumNineLongAhead() throws Exception {
        mount("ISMediumLaser", Mek.LOC_CENTER_TORSO, false);

        Map<Coords, WeaponReach.Band> bands = WeaponReach.workOut(mek, board);

        assertEquals(WeaponReach.Band.SHORT, bands.get(CENTRE.translated(NORTH, 3)));
        assertEquals(WeaponReach.Band.MEDIUM, bands.get(CENTRE.translated(NORTH, 4)));
        assertEquals(WeaponReach.Band.MEDIUM, bands.get(CENTRE.translated(NORTH, 6)));
        assertEquals(WeaponReach.Band.LONG, bands.get(CENTRE.translated(NORTH, 9)));
        assertNull(bands.get(CENTRE.translated(NORTH, 10)), "out of range");
        assertNull(bands.get(CENTRE.translated(SOUTH, 2)), "behind it, out of the front arc");
        assertFalse(bands.containsKey(CENTRE), "not its own hex");
    }

    @Test
    void aRearMountedWeaponCoversTheRear() throws Exception {
        mount("ISMediumLaser", Mek.LOC_CENTER_TORSO, true);

        Map<Coords, WeaponReach.Band> bands = WeaponReach.workOut(mek, board);

        assertEquals(WeaponReach.Band.SHORT, bands.get(CENTRE.translated(SOUTH, 2)));
        assertNull(bands.get(CENTRE.translated(NORTH, 2)));
    }

    @Test
    void aTwistedTorsoTurnsTheArc() throws Exception {
        mount("ISMediumLaser", Mek.LOC_CENTER_TORSO, false);
        mek.setSecondaryFacing(1);

        Map<Coords, WeaponReach.Band> bands = WeaponReach.workOut(mek, board);

        assertEquals(WeaponReach.Band.SHORT, bands.get(CENTRE.translated(2, 3)), "south-east is now in the arc");
    }

    @Test
    void insideMinimumRangeIsShownOnlyWhereNoOtherWeaponDoesBetter() throws Exception {
        mount("ISLRM10", Mek.LOC_CENTER_TORSO, false);

        Map<Coords, WeaponReach.Band> lrmOnly = WeaponReach.workOut(mek, board);
        mount("ISMediumLaser", Mek.LOC_CENTER_TORSO, false);
        Map<Coords, WeaponReach.Band> withLaser = WeaponReach.workOut(mek, board);

        assertEquals(WeaponReach.Band.MINIMUM, lrmOnly.get(CENTRE.translated(NORTH, 2)), "inside the LRM's 6");
        assertEquals(WeaponReach.Band.SHORT, lrmOnly.get(CENTRE.translated(NORTH, 7)));
        assertEquals(WeaponReach.Band.LONG, lrmOnly.get(CENTRE.translated(NORTH, 15)), "beyond 14, in the long bracket");
        assertEquals(WeaponReach.Band.SHORT, withLaser.get(CENTRE.translated(NORTH, 2)), "the laser does better");
    }

    @Test
    void theBestBracketOfAnyWeaponCounts() {
        assertEquals(WeaponReach.Band.SHORT, WeaponReach.bandAt(3, new int[] { 0, 3, 6, 9, 12 }));
        assertEquals(WeaponReach.Band.MINIMUM, WeaponReach.bandAt(3, new int[] { 3, 6, 12, 18, 24 }));
        assertEquals(WeaponReach.Band.SHORT, WeaponReach.bandAt(4, new int[] { 3, 6, 12, 18, 24 }));
    }

    @Test
    void theReachIsKeptUntilTheUnitMovesTurnsOrLosesAWeapon() throws Exception {
        WeaponMounted laser = mount("ISMediumLaser", Mek.LOC_CENTER_TORSO, false);
        mount("ISSmallLaser", Mek.LOC_CENTER_TORSO, false);
        WeaponReach reach = new WeaponReach();

        Map<Coords, WeaponReach.Band> first = reach.bandsOf(mek, board);
        assertSame(first, reach.bandsOf(mek, board), "kept");
        mek.setFacing(SOUTH);
        mek.setSecondaryFacing(SOUTH);
        Map<Coords, WeaponReach.Band> turned = reach.bandsOf(mek, board);
        assertNotSame(first, turned);
        assertTrue(turned.containsKey(CENTRE.translated(SOUTH, 5)));
        laser.setDestroyed(true);
        Map<Coords, WeaponReach.Band> damaged = reach.bandsOf(mek, board);
        assertNull(damaged.get(CENTRE.translated(SOUTH, 5)), "the small laser alone reaches 3");
        assertEquals(WeaponReach.Band.SHORT, damaged.get(CENTRE.translated(SOUTH, 1)));
    }

    @Test
    void withTheTacticalOperationsRangeRuleTheExtremeBracketIsShown() throws Exception {
        mount("ISMediumLaser", Mek.LOC_CENTER_TORSO, false);
        Map<Coords, WeaponReach.Band> standard = WeaponReach.workOut(mek, board);
        game.getOptions().getOption(megamek.common.options.OptionsConstants.ADVANCED_COMBAT_TAC_OPS_RANGE)
              .setValue(true);

        Map<Coords, WeaponReach.Band> tacOps = WeaponReach.workOut(mek, board);

        assertNull(standard.get(CENTRE.translated(NORTH, 11)), "no extreme bracket by the standard rules");
        assertEquals(WeaponReach.Band.EXTREME, tacOps.get(CENTRE.translated(NORTH, 11)), "a medium laser to 12");
        assertEquals(WeaponReach.Band.LONG, tacOps.get(CENTRE.translated(NORTH, 9)));
    }

    @Test
    void ownReachAndEnemyThreatDifferAndEachBracketIsLighterThanTheLast() {
        java.awt.Color ownShort = (java.awt.Color) RangePalette.fill(WeaponReach.Band.SHORT, false);
        java.awt.Color enemyShort = (java.awt.Color) RangePalette.fill(WeaponReach.Band.SHORT, true);
        int lastAlpha = 256;
        for (WeaponReach.Band band : java.util.List.of(WeaponReach.Band.SHORT, WeaponReach.Band.MEDIUM,
              WeaponReach.Band.LONG, WeaponReach.Band.EXTREME)) {
            int alpha = ((java.awt.Color) RangePalette.fill(band, false)).getAlpha();
            assertTrue(alpha < lastAlpha, band + " lighter than the bracket before");
            lastAlpha = alpha;
        }

        assertFalse(ownShort.getRGB() == enemyShort.getRGB(), "own green, enemy orange");
        assertTrue(RangePalette.fill(WeaponReach.Band.MINIMUM, false) instanceof java.awt.TexturePaint,
              "minimum range hatched, not told by colour alone");
        assertEquals("min", WeaponReach.Band.MINIMUM.label());
        assertEquals("S", WeaponReach.Band.SHORT.label());
    }
}
