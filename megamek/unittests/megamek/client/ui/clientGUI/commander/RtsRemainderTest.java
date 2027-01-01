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

import megamek.client.bot.princess.ChatCommands;
import megamek.common.ToHitData;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.units.Entity;
import megamek.common.units.Mek;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The rest of the RTS list: the arc view, the behaviour drawer, Hide HUD and the overview inset. */
class RtsRemainderTest {

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @Test
    void aHexIsInTheFrontArcAheadAndInTheRearArcBehind() {
        Coords unit = new Coords(8, 8);
        assertEquals(ArcView.Arc.FRONT, ArcView.arcOf(unit, 0, new Coords(8, 4)));
        assertEquals(ArcView.Arc.REAR, ArcView.arcOf(unit, 0, new Coords(8, 12)));
        assertEquals(ArcView.Arc.FRONT, ArcView.arcOf(unit, 3, new Coords(8, 12)), "turned round");
        ArcView.Arc side = ArcView.arcOf(unit, 0, new Coords(12, 8));
        assertTrue((side == ArcView.Arc.RIGHT) || (side == ArcView.Arc.FRONT) || (side == ArcView.Arc.REAR));
    }

    @Test
    void eachHitSideIsItsHexsidesOfTheTarget() {
        assertEquals(List.of(0), ArcView.hexsidesOf(ToHitData.SIDE_FRONT));
        assertEquals(List.of(3), ArcView.hexsidesOf(ToHitData.SIDE_REAR));
        assertEquals(List.of(4, 5), ArcView.hexsidesOf(ToHitData.SIDE_LEFT));
        assertEquals(List.of(1, 2), ArcView.hexsidesOf(ToHitData.SIDE_RIGHT));
    }

    @Test
    void theArcViewSaysWhichWeaponsReachTheHexAndInWhatBand() throws Exception {
        CommanderTestGame test = new CommanderTestGame();
        Entity mek = test.mek(1, test.blue, "0808");
        mek.setFacing(0);
        mek.setSecondaryFacing(0);
        mek.addEquipment(EquipmentType.get("ISMediumLaser"), Mek.LOC_CENTER_TORSO, false);
        List<String> ahead = ArcView.weaponsReaching(mek, new Coords(7, 3));
        assertEquals(1, ahead.size());
        assertTrue(ahead.get(0).startsWith("WPN") && ahead.get(0).endsWith(" M"), ahead.get(0));
        assertTrue(ArcView.weaponsReaching(mek, new Coords(7, 11)).isEmpty(), "behind: out of its arc");
        assertTrue(ArcView.weaponsReaching(mek, new Coords(7, 5)).get(0).endsWith(" S"));
    }

    @Test
    void theBehaviourDrawerSendsTheBotsOwnCommandsAndOffersOnlyItsFiveDials() {
        assertEquals("Blue: ag : 7", CommanderBehaviorDrawer.commandLine("Blue", ChatCommands.AGGRESSION, "7"));
        assertEquals(List.of(ChatCommands.CAUTION, ChatCommands.AVOID, ChatCommands.AGGRESSION,
              ChatCommands.MUTUAL_SUPPORT, ChatCommands.BRAVERY), List.copyOf(CommanderBehaviorDrawer.DIALS.keySet()));
        List<String> sent = new ArrayList<>();
        CommanderBehaviorDrawer drawer = new CommanderBehaviorDrawer(() -> null, sent::add);
        assertFalse(drawer.slider(ChatCommands.AGGRESSION).isEnabled(), "no bot here: nothing to set");
        drawer.slider(ChatCommands.AGGRESSION).setValue(9);
        assertTrue(sent.isEmpty());
    }

    @Test
    void hideHudAndTheOverviewAreSwitches() {
        OverlayOptions overlay = new OverlayOptions();
        assertFalse(overlay.hidesHud());
        assertTrue(overlay.showsOverview());
        overlay.setHidesHud(true);
        assertTrue(overlay.hidesHud());
        overlay.setShowsArcView(true);
        assertTrue(overlay.showsArcView());
    }
}
