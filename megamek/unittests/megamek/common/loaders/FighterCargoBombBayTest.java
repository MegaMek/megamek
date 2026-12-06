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
package megamek.common.loaders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;

import megamek.common.bays.Bay;
import megamek.common.bays.CargoBay;
import megamek.common.equipment.EquipmentType;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Aero;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.ConvFighter;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Fighters whose cargo is a "Cargo" equipment line (as MegaMekLab can write it) must get one internal bomb slot per
 * full ton of that cargo when they have the Internal Bomb Bay quirk (CamOps p.228), and saving them must not turn that
 * cargo into a second, real cargo bay (issue #9913).
 */
class FighterCargoBombBayTest {

    private static final String UNIT_FOLDER = "testresources/megamek/common/units/";
    private static final String AEROSPACE_FIGHTER = "IBB Cargo Aerospace Fighter.blk";
    private static final String CONVENTIONAL_FIGHTER = "IBB Cargo Conventional Fighter.blk";
    /** Both test units carry a single 2-ton "Cargo" equipment line and the Internal Bomb Bay quirk. */
    private static final int CARGO_TONS = 2;

    @TempDir
    Path tempFolder;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    private static Entity load(File file) throws EntityLoadingException {
        return new MekFileParser(file).getEntity();
    }

    private static double totalCargoBayTons(Entity entity) {
        double tons = 0;
        for (Bay bay : entity.getTransportBays()) {
            if (bay instanceof CargoBay) {
                tons += bay.getCapacity();
            }
        }
        return tons;
    }

    @ParameterizedTest
    @ValueSource(strings = { AEROSPACE_FIGHTER, CONVENTIONAL_FIGHTER })
    void cargoEquipmentGivesInternalBombSlots(String fileName) throws EntityLoadingException {
        Entity entity = load(new File(UNIT_FOLDER + fileName));

        assertTrue((entity instanceof AeroSpaceFighter) || (entity instanceof ConvFighter), "unexpected unit type");
        assertTrue(entity.hasQuirk(OptionsConstants.QUIRK_POS_INTERNAL_BOMB), "test unit lost its quirk");
        assertEquals(CARGO_TONS, ((Aero) entity).getMaxIntBombPoints());
    }

    @ParameterizedTest
    @ValueSource(strings = { AEROSPACE_FIGHTER, CONVENTIONAL_FIGHTER })
    void noInternalBombSlotsWithoutTheQuirk(String fileName) throws EntityLoadingException {
        Entity entity = load(new File(UNIT_FOLDER + fileName));
        entity.getQuirks().getOption(OptionsConstants.QUIRK_POS_INTERNAL_BOMB).setValue(false);

        assertEquals(0, ((Aero) entity).getMaxIntBombPoints());
    }

    @ParameterizedTest
    @ValueSource(strings = { AEROSPACE_FIGHTER, CONVENTIONAL_FIGHTER })
    void savingDoesNotDoubleTheCargo(String fileName) throws Exception {
        Entity entity = load(new File(UNIT_FOLDER + fileName));
        File saved = tempFolder.resolve(fileName).toFile();
        BLKFile.encode(saved, entity);

        Entity reloaded = load(saved);

        assertEquals(CARGO_TONS, totalCargoBayTons(reloaded), 0.001);
        assertEquals(CARGO_TONS, ((Aero) reloaded).getMaxIntBombPoints());
    }

    @ParameterizedTest
    @ValueSource(strings = { AEROSPACE_FIGHTER, CONVENTIONAL_FIGHTER })
    void realCargoBaysAreStillSaved(String fileName) throws Exception {
        Entity entity = load(new File(UNIT_FOLDER + fileName));
        int extraBayTons = 3;
        entity.addTransporter(new CargoBay(extraBayTons, 1, entity.getTransportBays().size()));
        File saved = tempFolder.resolve(fileName).toFile();
        BLKFile.encode(saved, entity);

        Entity reloaded = load(saved);

        assertEquals(CARGO_TONS + extraBayTons, totalCargoBayTons(reloaded), 0.001);
        assertEquals(CARGO_TONS + extraBayTons, ((Aero) reloaded).getMaxIntBombPoints());
    }
}
