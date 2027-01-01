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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import megamek.client.ui.Messages;
import megamek.common.board.Coords;
import megamek.common.equipment.EquipmentType;
import megamek.common.options.OptionsConstants;
import megamek.common.units.BipedMek;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The window shown with the mouse on a unit: its name, model, ID, tonnage, owner and damage - and under double blind
 * nothing the side has not seen.
 */
class UnitHoverTextTest {

    private CommanderTestGame world;
    private UnitHoverText hover;
    private BipedMek ownUnit;
    private BipedMek enemy;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        world = new CommanderTestGame();
        ownUnit = mek(1, world.blue, "Wolverine", "WVR-6R", 55, "0303");
        enemy = mek(2, world.red, "Commando", "COM-2D", 25, "0310");
        hover = new UnitHoverText(() -> world.game, () -> world.commander);
    }

    private BipedMek mek(int id, megamek.common.Player owner, String chassis, String model, double tons, String hex) {
        BipedMek mek = new BipedMek();
        mek.setId(id);
        mek.setOwner(owner);
        mek.setChassis(chassis);
        mek.setModel(model);
        mek.setWeight(tons);
        world.game.addEntity(mek);
        mek.setPosition(Coords.parseHexNumber(hex));
        return mek;
    }

    private void doubleBlind() {
        world.game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
    }

    @Test
    void itNamesTheUnitWithItsIdTonnageOwnerAndDamage() {
        String text = hover.textFor(ownUnit.getId());

        assertNotNull(text);
        assertTrue(text.contains("Wolverine WVR-6R"), text);
        assertTrue(text.contains("(ID 1)"), text);
        assertTrue(text.contains("55 tons, Blue"), text);
        assertTrue(text.contains(Messages.getString("BoardView1.Tooltip.ArmorInternals",
              ownUnit.getTotalArmor() + " / " + ownUnit.getTotalOArmor(),
              ownUnit.getTotalInternal() + " / " + ownUnit.getTotalOInternal())), text);
        assertTrue(text.contains(Messages.getString("Commander.hover.crew", 0)), text);
    }

    @Test
    void aSeenEnemyShowsTheSame() {
        doubleBlind();
        enemy.addBeenSeenBy(world.commander);

        String text = hover.textFor(enemy.getId());

        assertNotNull(text);
        assertTrue(text.contains("Commando COM-2D"), text);
        assertTrue(text.contains("25 tons, Red"), text);
    }

    @Test
    void underDoubleBlindAnEnemyTheSideHasNotSeenHasNoWindow() {
        doubleBlind();

        assertNull(hover.textFor(enemy.getId()));
    }

    @Test
    void anEnemyOnlyOnSensorsIsASensorReturnAndNothingMore() {
        doubleBlind();
        world.game.getOptions().getOption(OptionsConstants.ADVANCED_TAC_OPS_SENSORS).setValue(true);
        enemy.addBeenDetectedBy(world.commander);

        String text = hover.textFor(enemy.getId());

        assertEquals("<html>" + Messages.getString("Minimap.tooltip.sensorReturn") + "</html>", text);
        assertFalse(text.contains("Commando"));
    }

    @Test
    void aUnitThatIsGoneHasNoWindow() {
        world.game.removeEntity(enemy.getId(), 0);
        Entity gone = world.game.getEntity(enemy.getId());

        assertNull(gone);
        assertNull(hover.textFor(enemy.getId()));
    }
}
