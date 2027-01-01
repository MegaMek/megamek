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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import megamek.common.Hex;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.options.OptionsConstants;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The command-and-control display: the scale bar's marks, the spacing of the edge labels, and the readout of the hex
 * under the mouse.
 */
class TacticalDisplayTest {

    private CommanderTestGame test;
    private HexReadout readout;
    private final Coords pond = new Coords(5, 3);

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        test = new CommanderTestGame();
        Hex[] hexes = new Hex[16 * 17];
        for (int y = 0; y < 17; y++) {
            for (int x = 0; x < 16; x++) {
                Coords at = new Coords(x, y);
                hexes[(y * 16) + x] = new Hex(at.equals(pond) ? 0 : 1, at.equals(pond) ? "water:2" : "", "", at);
            }
        }
        test.game.setBoard(0, new Board(16, 17, hexes));
        readout = new HexReadout(() -> test.game, () -> test.commander, test.side, new WeaponReach());
    }

    @Test
    void theScaleAcrossCountsHexesCornerToCornerAndTheScaleUpFlatToFlat() {
        int across = CommanderTacticalDisplay.HORIZONTAL_METRES_PER_HEX;
        int up = HexReadout.METRES_PER_HEX;

        assertEquals("36m", CommanderTacticalDisplay.scaleLabel(1, across), "the first mark, one hex");
        assertEquals("180m", CommanderTacticalDisplay.scaleLabel(5, across), "the middle");
        assertEquals("360m", CommanderTacticalDisplay.scaleLabel(10, across), "the end");
        assertEquals("30m", CommanderTacticalDisplay.scaleLabel(1, up));
        assertEquals("150m", CommanderTacticalDisplay.scaleLabel(5, up));
        assertEquals("300m", CommanderTacticalDisplay.scaleLabel(10, up));
        assertNull(CommanderTacticalDisplay.scaleLabel(3, up));
        assertNull(CommanderTacticalDisplay.scaleLabel(0, up), "the start is a mark without a label");
    }

    @Test
    void edgeLabelsNeverCrowd() {
        assertEquals(1, CommanderTacticalDisplay.labelStep(40));
        assertEquals(2, CommanderTacticalDisplay.labelStep(20));
        assertEquals(5, CommanderTacticalDisplay.labelStep(8));
        assertEquals(10, CommanderTacticalDisplay.labelStep(3));
    }

    @Test
    void bearingsRunClockwiseFromNorth() {
        Coords centre = new Coords(6, 6);
        assertEquals(0, HexReadout.bearing(centre, centre.translated(0, 3)));
        assertEquals(180, HexReadout.bearing(centre, centre.translated(3, 3)));
        assertEquals(60, HexReadout.bearing(centre, centre.translated(1, 2)), 1);
    }

    @Test
    void theReadoutTellsTheHexItsTerrainAndHowFarFromTheSelection() throws Exception {
        Entity mek = test.mek(1, test.blue, "0606");
        ((BipedMek) mek).addEquipment(EquipmentType.get("ISMediumLaser"), Mek.LOC_CENTER_TORSO);

        List<String> lines = readout.lines(pond, List.of(1));

        assertTrue(lines.get(0).contains("HEX 0604") && lines.get(0).contains("X 6") && lines.get(0).contains("Y 4"),
              lines.toString());
        assertTrue(lines.get(1).contains("LVL 0") && lines.get(1).contains("Water"), lines.toString());
        assertTrue(lines.stream().anyMatch(line -> line.contains("2 HEX") && line.contains("60 M")),
              "two hexes, 60 metres: " + lines);
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("THREAT 0")), lines.toString());
    }

    @Test
    void underDoubleBlindAnEnemyTheSideHasNotSeenIsNotInTheReadout() {
        test.game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        Entity enemy = test.mek(9, test.red, "0604");
        enemy.setChassis("Commando");

        List<String> lines = readout.lines(pond, List.of());

        assertTrue(lines.stream().noneMatch(line -> line.contains("Commando")), lines.toString());
        assertTrue(lines.stream().anyMatch(line -> line.contains("none seen")), lines.toString());
    }

    @Test
    void theUnitReadoutTellsFacingTwistTonnageHealthCrewAndOrders() {
        BipedMek mek = (BipedMek) test.mek(1, test.blue, "0606");
        mek.setWeight(55);
        mek.setFacing(1);
        mek.setSecondaryFacing(2);
        mek.getCrew().setName("Natasha Kerensky", 0);
        mek.getCrew().setGunnery(3, 0);
        mek.getCrew().setPiloting(4, 0);
        UnitReadout unitReadout = new UnitReadout(() -> test.game, () -> test.commander, Entity::getUnitOrders);

        List<String> lines = unitReadout.lines(List.of(1));
        String all = String.join(" | ", lines);

        assertTrue(lines.get(0).contains("ID 1"), all);
        assertTrue(all.contains("55 T"), all);
        assertTrue(all.contains("FACING NE 060") && all.contains("TORSO RIGHT 60 TO SE 120"), all);
        assertTrue(all.contains("CREW Natasha Kerensky  G3/P4  HITS 0"), all);
        assertTrue(all.contains("ORDERS OWN JUDGEMENT"), all);
        assertTrue(all.contains("ARMOR") && all.contains("MP WALK"), all);
    }

    @Test
    void aTorsoFacingAheadIsNotCalledATwist() {
        BipedMek mek = (BipedMek) test.mek(1, test.blue, "0606");
        mek.setFacing(4);
        mek.setSecondaryFacing(4);

        assertEquals("FACING SW 240", UnitReadout.facingLine(mek));
        mek.setSecondaryFacing(3);
        assertEquals("FACING SW 240   TORSO LEFT 60 TO S 180", UnitReadout.facingLine(mek));
    }

    @Test
    void theReadoutFollowsTheMouseThenTheClickedEnemyThenTheSelection() {
        test.mek(1, test.blue, "0606");
        Entity enemy = test.mek(9, test.red, "0610");
        ReadoutFocus focus = new ReadoutFocus(() -> test.game, () -> test.commander);

        assertEquals(1, focus.subject(null, null, List.of(1)).unitId(), "the selection");
        assertEquals(9, focus.subject(enemy.getPosition(), 9, List.of(1)).unitId(), "the enemy under the mouse");
        focus.inspect(9);
        assertEquals(9, focus.subject(null, null, List.of(1)).unitId(), "the enemy clicked, after the mouse left");
        focus.inspect(null);
        assertEquals(1, focus.subject(null, null, List.of(1)).unitId(), "back to the selection");
    }

    @Test
    void tabStepsThroughTheUnitsSeenInOneHex() {
        test.mek(1, test.blue, "0606");
        test.mek(2, test.blue, "0606");
        test.mek(3, test.blue, "0606");
        ReadoutFocus focus = new ReadoutFocus(() -> test.game, () -> test.commander);
        Coords hex = Coords.parseHexNumber("0606");

        ReadoutFocus.Subject first = focus.subject(hex, 2, List.of());
        focus.next();
        ReadoutFocus.Subject second = focus.subject(hex, 2, List.of());
        focus.next();
        focus.next();
        ReadoutFocus.Subject around = focus.subject(hex, 2, List.of());

        assertEquals(2, first.unitId(), "starts with the unit under the mouse");
        assertEquals(3, first.count());
        assertEquals(3, second.unitId());
        assertEquals(2, around.unitId(), "and round again");
    }

    @Test
    void underDoubleBlindAHiddenEnemyIsNeverReadOut() {
        test.game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        test.mek(1, test.blue, "0606");
        test.mek(9, test.red, "0606");
        ReadoutFocus focus = new ReadoutFocus(() -> test.game, () -> test.commander);

        ReadoutFocus.Subject subject = focus.subject(Coords.parseHexNumber("0606"), 9, List.of());
        focus.inspect(9);

        assertEquals(1, subject.unitId(), "only the own unit in that hex");
        assertEquals(1, subject.count(), "the hidden enemy is not counted");
        assertEquals(null, focus.subject(null, null, List.of()), "a clicked hidden enemy is not read out");
    }

    @Test
    void anEnemysReadoutLeavesOutItsOrders() {
        test.mek(9, test.red, "0610");
        UnitReadout unitReadout = new UnitReadout(() -> test.game, () -> test.commander, Entity::getUnitOrders);

        List<String> lines = unitReadout.lines(new ReadoutFocus.Subject(9, 1, 1));

        assertTrue(lines.stream().noneMatch(line -> line.startsWith("ORDERS")), lines.toString());
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("FACING")), lines.toString());
    }
}
