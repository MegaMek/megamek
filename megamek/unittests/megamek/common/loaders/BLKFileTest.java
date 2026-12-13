/*
 * Copyright (C) 2018-2026 The MegaMek Team. All Rights Reserved.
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

import static megamek.common.bays.Bay.UNSET_BAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;

import megamek.common.TechConstants;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.bays.BattleArmorBay;
import megamek.common.bays.Bay;
import megamek.common.bays.InfantryBay;
import megamek.common.bays.MekBay;
import megamek.common.enums.Faction;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.Engine;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.GunEmplacement;
import megamek.common.equipment.MiscType;
import megamek.common.equipment.Mounted;
import megamek.common.equipment.WeaponMounted;
import megamek.common.loaders.BLKFile.ParsedBayInfo;
import megamek.common.options.OptionsConstants;
import megamek.common.units.ConstructionUtil;
import megamek.common.units.DropShuttleBay;
import megamek.common.units.Dropship;
import megamek.common.units.Entity;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.ForceGeneratorAvailability;
import megamek.common.units.Jumpship;
import megamek.common.units.NavalRepairFacility;
import megamek.common.units.PlatoonType;
import megamek.common.units.SuperHeavyTank;
import megamek.common.units.Tank;
import megamek.common.util.BuildingBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BLKFileTest {

    @BeforeAll
    static void beforeAll() {
        EquipmentType.initializeTypes();
    }

    /**
     * Strips the bay type identifier from the bay string.
     *
     * @param bay The Bay being parsed
     *
     * @return The part of the bay string containing the parameters (size, doors, num, etc.)
     */
    private String getBayNumbers(Bay bay) {
        String bayString = bay.toString();
        return bayString.substring(bayString.indexOf(Bay.FIELD_SEPARATOR) + 1);
    }

    @Test
    void unitFileUUIDIsFirstBlock() throws EntitySavingException {
        Tank tank = createMinimalTank();
        String[] blockData = BLKFile.getBlock(tank).getAllDataAsString();
        String serialized = String.join("\n", blockData);

        int uuidIndex = serialized.indexOf("<" + BLKFile.UNIT_FILE_UUID + ">");
        assertTrue(uuidIndex >= 0);
        assertTrue(uuidIndex < serialized.indexOf("<UnitType>"));
        assertTrue(serialized.indexOf(tank.getUnitFileUUID()) > uuidIndex);
    }

    @Test
    void masterUnitListIdsRoundTripIndependently() throws Exception {
        Tank tank = createMinimalTank();
        tank.setMul2Id("002JQKJ7MB");
        BuildingBlock blk = BLKFile.getBlock(tank);
        assertFalse(blk.exists(MtfFile.MUL_ID));
        assertTrue(blk.exists("mul2_id"));
        assertEquals("002JQKJ7MB", new BLKTankFile(blk).getEntity().getMul2Id());

        tank.setMulId(123);
        Entity loaded = new BLKTankFile(BLKFile.getBlock(tank)).getEntity();
        assertEquals("002JQKJ7MB", loaded.getMul2Id());
        assertEquals(123, loaded.getMulId());

        loaded.setMul2Id(null);
        assertFalse(BLKFile.getBlock(loaded).exists(BLKFile.MUL2_ID));
        assertEquals(123, new BLKTankFile(BLKFile.getBlock(loaded)).getEntity().getMulId());
    }

    @Test
    void refitSourceRoundTripsAndCanBeRemoved() throws Exception {
        Tank tank = createMinimalTank();
        String sourceUUID = "019f6767-0dcb-7bb8-992f-000000000001";
        assertFalse(BLKFile.getBlock(tank).exists(BLKFile.REFIT_FROM_UUID));
        assertEquals(null, new BLKTankFile(BLKFile.getBlock(tank)).getEntity().getRefitFromUUID());

        tank.setRefitFromUUID(sourceUUID);
        Entity loaded = new BLKTankFile(BLKFile.getBlock(tank)).getEntity();
        assertEquals(sourceUUID, loaded.getRefitFromUUID());
        assertEquals(sourceUUID, new BLKTankFile(BLKFile.getBlock(loaded)).getEntity().getRefitFromUUID());

        loaded.setRefitFromUUID(null);
        assertFalse(BLKFile.getBlock(loaded).exists(BLKFile.REFIT_FROM_UUID));
        assertEquals(null, new BLKTankFile(BLKFile.getBlock(loaded)).getEntity().getRefitFromUUID());
    }

    @Test
    void missingUnitFileUUIDKeepsGeneratedVersion7UUID() throws Exception {
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData("Name", "Legacy Unit");
        blk.writeBlockData("year", 3025);
        blk.writeBlockData("type", "IS");
        BLKFile loader = new BLKFile();
        loader.dataFile = blk;
        Tank tank = new Tank();
        String generatedBeforeLoad = tank.getUnitFileUUID();

        loader.setBasicEntityData(tank);

        java.util.UUID generatedUUID = java.util.UUID.fromString(tank.getUnitFileUUID());
        assertEquals(generatedBeforeLoad, tank.getUnitFileUUID());
        assertEquals(7, generatedUUID.version());
        assertEquals(2, generatedUUID.variant());
    }

    @Test
    void emptyUnitFileUUIDKeepsGeneratedUUID() throws Exception {
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData(BLKFile.UNIT_FILE_UUID, "");
        blk.writeBlockData("Name", "Legacy Unit");
        blk.writeBlockData("year", 3025);
        blk.writeBlockData("type", "IS");
        BLKFile loader = new BLKFile();
        loader.dataFile = blk;
        Tank tank = new Tank();
        String generatedBeforeLoad = tank.getUnitFileUUID();

        loader.setBasicEntityData(tank);

        assertEquals(generatedBeforeLoad, tank.getUnitFileUUID());
    }

    @Test
    void allTechbaseArmorUsesStrictUnitTechbase() {
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData("armor_tech_level", TechConstants.T_IS_ADVANCED);
        BLKFile loader = new BLKFile();
        loader.dataFile = blk;
        Tank tank = new Tank();
        tank.setTechLevel(TechConstants.T_CLAN_ADVANCED);
        tank.setArmorType(EquipmentType.T_ARMOR_STANDARD);

        loader.setArmorTechLevelFromDataFile(tank);

        assertEquals(TechConstants.T_CLAN_ADVANCED, tank.getArmorTechLevel(tank.firstArmorIndex()));
    }

    @Test
    void allTechbaseArmorPreservesCompatibleStrictTechLevel() {
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData("armor_tech_level", TechConstants.T_IS_TW_ALL);
        BLKFile loader = new BLKFile();
        loader.dataFile = blk;
        Tank tank = new Tank();
        tank.setTechLevel(TechConstants.T_IS_TW_NON_BOX);
        tank.setArmorType(EquipmentType.T_ARMOR_STANDARD);

        loader.setArmorTechLevelFromDataFile(tank);

        assertEquals(TechConstants.T_IS_TW_ALL, tank.getArmorTechLevel(tank.firstArmorIndex()));
    }

    @Test
    void allTechbaseArmorPreservesExplicitTechbaseForMixedUnit() {
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData("armor_tech_level", TechConstants.T_IS_ADVANCED);
        BLKFile loader = new BLKFile();
        loader.dataFile = blk;
        Tank tank = new Tank();
        tank.setTechLevel(TechConstants.T_CLAN_ADVANCED);
        tank.setMixedTech(true);
        tank.setArmorType(EquipmentType.T_ARMOR_STANDARD);

        loader.setArmorTechLevelFromDataFile(tank);

        assertEquals(TechConstants.T_IS_ADVANCED, tank.getArmorTechLevel(tank.firstArmorIndex()));
    }

    @Test
    void unitFileUUIDIsCanonicalizedOnLoad() throws Exception {
        Tank tank = new Tank();
        String unitFileUUID = tank.getUnitFileUUID();
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData(BLKFile.UNIT_FILE_UUID, "  " + unitFileUUID.toUpperCase() + "  ");
        blk.writeBlockData("Name", "Unit With Noncanonical UUID");
        blk.writeBlockData("year", 3025);
        blk.writeBlockData("type", "IS");
        BLKFile loader = new BLKFile();
        loader.dataFile = blk;

        loader.setBasicEntityData(tank);

        assertEquals(unitFileUUID, tank.getUnitFileUUID());
    }

    @Test
    void invalidUnitFileUUIDIsRegenerated() throws Exception {
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData(BLKFile.UNIT_FILE_UUID, "invalid");
        blk.writeBlockData("Name", "Invalid UUID Unit");
        blk.writeBlockData("year", 3025);
        blk.writeBlockData("type", "IS");
        BLKFile loader = new BLKFile();
        loader.dataFile = blk;
        Tank tank = new Tank();
        String generatedBeforeLoad = tank.getUnitFileUUID();

        loader.setBasicEntityData(tank);

        java.util.UUID regeneratedUUID = java.util.UUID.fromString(tank.getUnitFileUUID());
        assertFalse(generatedBeforeLoad.equals(tank.getUnitFileUUID()));
        assertEquals(7, regeneratedUUID.version());
        assertEquals(2, regeneratedUUID.variant());
    }

    @Test
    void parseBayDataAssignsMissingBayNumber() throws BLKDecodingException {
        final double SIZE = 2.0;
        final int DOORS = 1;
        String bayString = SIZE + ":" + DOORS;
        HashSet<Integer> bayNums = new HashSet<>();
        bayNums.add(0);
        bayNums.add(1);

        ParsedBayInfo pbi = new ParsedBayInfo(bayString, bayNums);
        assertEquals(SIZE, pbi.getSize(), 0.01);
        assertEquals(DOORS, pbi.getDoors());
        assertEquals(2, pbi.getBayNumber());
    }

    @Test
    void parseBayDataFixesDuplicateBayNumber() throws BLKDecodingException {
        final double SIZE = 2.0;
        final int DOORS = 1;
        Bay bay = new MekBay(SIZE, DOORS, 1);
        HashSet<Integer> bayNums = new HashSet<>();
        bayNums.add(0);
        bayNums.add(1);

        ParsedBayInfo pbi = new ParsedBayInfo(getBayNumbers(bay), bayNums);

        assertEquals(SIZE, pbi.getSize(), 0.01);
        assertEquals(DOORS, pbi.getDoors());
        assertEquals(2, pbi.getBayNumber());
    }

    @Test
    void parseBayTypeIndicatorWithBayNumber() {
        Bay bay = new BattleArmorBay(2.0, 1, 1, false, true);

        try {
            ParsedBayInfo pbi = new ParsedBayInfo(getBayNumbers(bay), new HashSet<>());

            assertTrue(pbi.isComstarBay());
            assertEquals(1, pbi.getBayNumber());
        } catch (BLKDecodingException e) {
            fail("Unexpected exception!");
        }
    }

    @Test
    void parseBayTypeIndicatorWithoutBayNumber() {
        Bay bay = new BattleArmorBay(2.0, 1, 4, false, true);
        String numbers = getBayNumbers(bay).replace(":4", String.format(":%s", UNSET_BAY));
        HashSet<Integer> bayNums = new HashSet<>();
        bayNums.add(0);
        bayNums.add(1);

        try {
            ParsedBayInfo pbi = new ParsedBayInfo(numbers, bayNums);

            assertTrue(pbi.isComstarBay());
            assertEquals(2, pbi.getBayNumber());
        } catch (BLKDecodingException e) {
            fail("Unexpected exception!");
        }
    }

    @Test
    void parseFootInfantryBay() {
        Bay bay = new InfantryBay(2.0, 1, 0, PlatoonType.FOOT);

        try {
            ParsedBayInfo pbi = new ParsedBayInfo(getBayNumbers(bay), new HashSet<>());

            assertEquals(PlatoonType.FOOT, pbi.getPlatoonType());
        } catch (BLKDecodingException e) {
            fail("Unexpected exception!");
        }
    }

    @Test
    void parseJumpInfantryBay() {
        Bay bay = new InfantryBay(2.0, 1, 0, PlatoonType.JUMP);

        try {
            ParsedBayInfo pbi = new ParsedBayInfo(getBayNumbers(bay), new HashSet<>());

            assertEquals(PlatoonType.JUMP, pbi.getPlatoonType());
        } catch (BLKDecodingException e) {
            fail("Unexpected exception!");
        }
    }

    @Test
    void parseMotorizedInfantryBay() {
        Bay bay = new InfantryBay(2.0, 1, 0, PlatoonType.MOTORIZED);

        try {
            ParsedBayInfo pbi = new ParsedBayInfo(getBayNumbers(bay), new HashSet<>());

            assertEquals(PlatoonType.MOTORIZED, pbi.getPlatoonType());
        } catch (BLKDecodingException e) {
            fail("Unexpected exception!");
        }
    }

    @Test
    void parseMechanizedInfantryBay() {
        Bay bay = new InfantryBay(2.0, 1, 0, PlatoonType.MECHANIZED);

        try {
            ParsedBayInfo pbi = new ParsedBayInfo(getBayNumbers(bay), new HashSet<>());

            assertEquals(PlatoonType.MECHANIZED, pbi.getPlatoonType());
        } catch (BLKDecodingException e) {
            fail("Unexpected exception!");
        }
    }

    @Test
    void parseDropShuttleBay() throws BLKDecodingException {
        Bay bay = new DropShuttleBay(1, UNSET_BAY, Jumpship.LOC_AFT);

        ParsedBayInfo pbi = new ParsedBayInfo(getBayNumbers(bay), new HashSet<>());

        assertEquals(1, pbi.getDoors());
        assertEquals(1, pbi.getBayNumber());
        assertEquals(Jumpship.LOC_AFT, pbi.getFacing());
    }

    @Test
    void parseNavalRepairFacility() throws BLKDecodingException {
        final double SIZE = 5000.0;
        final int DOORS = 2;
        Bay bay = new NavalRepairFacility(SIZE, DOORS, UNSET_BAY, Jumpship.LOC_AFT, true);

        ParsedBayInfo pbi = new ParsedBayInfo(getBayNumbers(bay), new HashSet<>());

        assertEquals(SIZE, pbi.getSize(), 0.01);
        assertEquals(DOORS, pbi.getDoors());
        assertEquals(1, pbi.getBayNumber());
        assertEquals(Jumpship.LOC_AFT, pbi.getFacing());
    }

    @Test
    void decodeValidPlatoonTypes() throws BLKDecodingException {
        final String[] types = { "foot", "jump", "mechanized", "motorized", "" };
        final PlatoonType[] platoonTypes = {
              PlatoonType.FOOT,
              PlatoonType.JUMP,
              PlatoonType.MECHANIZED,
              PlatoonType.MOTORIZED,
              PlatoonType.FOOT
        };

        for (int i = 0; i < types.length; i++) {
            assertEquals(platoonTypes[i], ParsedBayInfo.decodePlatoonType(types[i]));
        }
    }

    @Test
    void decodeInvalidPlatoonTypeThrows() {
        assertThrows(
              BLKDecodingException.class,
              () -> ParsedBayInfo.decodePlatoonType("FEeeTS"));
    }

    @Test
    void normalizeInvalidNumbersThrows() {
        String invalidNumbers = "10.0:0:1:c*:extra:fields:throw";
        assertThrows(
              BLKDecodingException.class,
              () -> ParsedBayInfo.normalizeTransporterNumbers(invalidNumbers));
    }

    private boolean confirmTransporterNumbers(String numbers, String[] expNumArray) {
        // Verifies matches between array generated from numbers list and expected array
        try {
            String[] genNumArray = ParsedBayInfo.normalizeTransporterNumbers(numbers);
            assertEquals(expNumArray.length, genNumArray.length);
            for (int i = 0; i < genNumArray.length; i++) {
                assertEquals(expNumArray[i], genNumArray[i],
                      String.format("Checking index %s of '%s' failed", i, numbers));
            }
        } catch (Exception e) {
            return false;
        }
        return true;
    }

    @Test
    void normalizeNewNumbersFormatReturnsSameValues() {
        String numbers = "1000.0:1:2::-1:2"; // 1000.0 ton Clan BA bay with one door
        String[] expNumArray = numbers.split(Bay.FIELD_SEPARATOR);

        assertTrue(confirmTransporterNumbers(numbers, expNumArray));

    }

    @Test
    void normalizeOldTransporterFormats() {
        // expected format of "numbers" string:
        // 0:1:2:3:4:5
        // Field 0 is the size of the bay, in tons or # of units and is required
        // Field 1 is the number of doors in the bay, and is required
        // Field 2 is the bay number and is required; default value of "-1" is "unset"
        // Field 3 is used to record infantry platoon type; default is an empty string
        // Field 4 is an int recording facing; default is string representation of
        // entity.LOC_NONE
        // Field 5 is a bitmap recording status like tech type, ComStar bay; default is
        // "0"
        // numbersArray is in old format; expNumbersArray is an array of String[] in new
        // format
        String[] numbersArray = {
              "1.0:0", // Size: 1.0; Doors: 0
              "2.0:1", // Size: 2.0; Doors: 1
              "3.0:1:-1", // Size: 3.0; Doors: 1; Bay#: -1 (unset)
              "4.0:2:0", // Size: 4.0; Doors: 2; Bay#: 0
              "5.0:1:1", // Size: 5.0; Doors: 1; Bay#: 1
              "6.0:0:c*", // Size: 6.0; Doors: 0; ComStar type = set
              "7.0:1:Foot", // Size: 7.0; Doors: 1; infantry bay type FOOT
              "8.0:0:1:Jump", // Size: 8.0; Doors: 0; Bay#: 1; infantry bay type JUMP
              "9.0:1:2:f1", // Size: 9.0; Doors: 1; Bay#: 2; Facing: 1
        };
        String[][] expNumbersArray = {
              { "1.0", "0", "-1", "", "-1", "0" },
              { "2.0", "1", "-1", "", "-1", "0" },
              { "3.0", "1", "-1", "", "-1", "0" },
              { "4.0", "2", "0", "", "-1", "0" },
              { "5.0", "1", "1", "", "-1", "0" },
              { "6.0", "0", "-1", "", "-1", "1" },
              { "7.0", "1", "-1", "Foot", "-1", "0" },
              { "8.0", "0", "1", "Jump", "-1", "0" },
              { "9.0", "1", "2", "", "1", "0" }
        };
        boolean matched;
        for (int i = 0; i < numbersArray.length; i++) {
            matched = confirmTransporterNumbers(numbersArray[i], expNumbersArray[i]);
            assertTrue(matched);

        }

    }

    @Test
    void weaponEnhancementsFollowTheirWeapon() throws Exception {
        Tank tank = createMinimalTank();
        for (String name : List.of("Medium Laser", "ISLaserInsulator", "ISLaserInsulator", "Medium Laser",
              "ISLaserInsulator", "ISRISCLaserPulseModule", "Medium Laser")) {
            tank.addEquipment(EquipmentType.get(name), Tank.LOC_FRONT);
        }
        String blk = String.join("\n", BLKFile.getBlock(tank).getAllDataAsString());

        Entity loaded = new MekFileParser(blk).getEntity();

        List<Mounted<?>> front = loaded.getEquipment().stream()
              .filter(mount -> mount.getLocation() == Tank.LOC_FRONT).toList();
        assertEquals(List.of(front.get(1), front.get(2)), front.get(0).getEnhancements());
        assertEquals(List.of(front.get(4), front.get(5)), front.get(3).getEnhancements());
        assertTrue(front.get(6).getEnhancements().isEmpty());
    }

    @Test
    void enhancementsAddedAfterTheirWeaponsAreWrittenWithThem() throws Exception {
        Tank tank = createMinimalTank();
        Mounted<?> first = tank.addEquipment(EquipmentType.get("Medium Laser"), Tank.LOC_FRONT);
        Mounted<?> second = tank.addEquipment(EquipmentType.get("Medium Laser"), Tank.LOC_FRONT);
        tank.addEquipment(EquipmentType.get("ISLaserInsulator"), Tank.LOC_FRONT).setLinked(first);
        tank.addEquipment(EquipmentType.get("ISLaserInsulator"), Tank.LOC_FRONT).setLinked(second);
        String blk = String.join("\n", BLKFile.getBlock(tank).getAllDataAsString());

        Entity loaded = new MekFileParser(blk).getEntity();

        assertEquals(1, loaded.getWeaponList().get(0).getEnhancements().size());
        assertEquals(1, loaded.getWeaponList().get(1).getEnhancements().size());
    }

    @Test
    void weaponQuirksStayOnTheirWeaponWhenEnhancementsMove() throws Exception {
        Tank tank = createMinimalTank();
        Mounted<?> ppc = tank.addEquipment(EquipmentType.get("ISERPPC"), Tank.LOC_FRONT);
        Mounted<?> laser = tank.addEquipment(EquipmentType.get("Medium Laser"), Tank.LOC_FRONT);
        tank.addEquipment(EquipmentType.get("ISPPCCapacitor"), Tank.LOC_FRONT).setLinked(ppc);
        laser.getQuirks().getOption(OptionsConstants.QUIRK_WEAPON_POS_ACCURATE).setValue(true);
        String blk = String.join("\n", BLKFile.getBlock(tank).getAllDataAsString());

        // The capacitor is written between the PPC and the laser, so the laser's quirk names the laser's new slot
        Entity loaded = new MekFileParser(blk).getEntity();

        Mounted<?> loadedLaser = loaded.getWeaponList().stream()
              .filter(weapon -> weapon.getType().getInternalName().equals(laser.getType().getInternalName()))
              .findFirst().orElseThrow();
        assertTrue(loadedLaser.getQuirks().booleanOption(OptionsConstants.QUIRK_WEAPON_POS_ACCURATE));
    }

    @Test
    void weaponQuirksStayOnTheirWeaponAfterEquipmentBeforeItWasRemoved() throws Exception {
        Tank tank = createMinimalTank();
        Mounted<?> machineGun = tank.addEquipment(EquipmentType.get("ISMG"), Tank.LOC_FRONT);
        Mounted<?> ppc = tank.addEquipment(EquipmentType.get("ISERPPC"), Tank.LOC_FRONT);
        Mounted<?> laser = tank.addEquipment(EquipmentType.get("Medium Laser"), Tank.LOC_FRONT);
        tank.addEquipment(EquipmentType.get("ISPPCCapacitor"), Tank.LOC_FRONT).setLinked(ppc);
        laser.getQuirks().getOption(OptionsConstants.QUIRK_WEAPON_POS_ACCURATE).setValue(true);
        // The removed machine gun leaves an empty slot, which the file does not keep
        ConstructionUtil.removeMounted(tank, machineGun);
        String blk = String.join("\n", BLKFile.getBlock(tank).getAllDataAsString());

        Entity loaded = new MekFileParser(blk).getEntity();

        Mounted<?> loadedLaser = loaded.getWeaponList().stream()
              .filter(weapon -> weapon.getType().getInternalName().equals(laser.getType().getInternalName()))
              .findFirst().orElseThrow();
        assertTrue(loadedLaser.getQuirks().booleanOption(OptionsConstants.QUIRK_WEAPON_POS_ACCURATE));
    }

    @Test
    void weaponQuirksStayOnTheirWeaponWhenEachMountHoldsTwoSlots() throws Exception {
        // A gun emplacement gives each mount two critical slots, so the second medium laser reloads at slot 4
        String turret = String.join("\n", "<UnitType>", "GunEmplacement", "</UnitType>", "<Name>", "Turret",
              "</Name>", "<Model>", "Test", "</Model>", "<year>", "2300", "</year>", "<type>", "IS Level 2",
              "</type>", "<GUNS Equipment>", "Large Laser", "Medium Laser", "Medium Laser", "</GUNS Equipment>");
        GunEmplacement emplacement = (GunEmplacement) new MekFileParser(turret).getEntity();
        Mounted<?> second = emplacement.getWeaponList().get(2);
        second.getQuirks().getOption(OptionsConstants.QUIRK_WEAPON_POS_ACCURATE).setValue(true);
        String blk = String.join("\n", BLKFile.getBlock(emplacement).getAllDataAsString());

        List<WeaponMounted> weapons = new MekFileParser(blk).getEntity().getWeaponList();

        assertFalse(weapons.get(1).getQuirks().booleanOption(OptionsConstants.QUIRK_WEAPON_POS_ACCURATE), blk);
        assertTrue(weapons.get(2).getQuirks().booleanOption(OptionsConstants.QUIRK_WEAPON_POS_ACCURATE), blk);
    }

    @Test
    void anEnhancementOfARemovedWeaponIsStillWritten() throws Exception {
        Tank tank = createMinimalTank();
        Mounted<?> laser = tank.addEquipment(EquipmentType.get("Medium Laser"), Tank.LOC_FRONT);
        Mounted<?> insulator = tank.addEquipment(EquipmentType.get("ISLaserInsulator"), Tank.LOC_FRONT);
        insulator.setLinked(laser);
        ConstructionUtil.removeMounted(tank, laser);

        String blk = String.join("\n", BLKFile.getBlock(tank).getAllDataAsString());

        assertNull(insulator.getLinked());
        assertTrue(blk.contains("ISLaserInsulator"), blk);
    }

    @Test
    void bayEnhancementsAreWrittenWithTheirWeapon() throws Exception {
        File file = new File("testresources/megamek/common/units/Lion (3005) (WD).blk");
        String blk = Files.readString(file.toPath()).replaceAll("(?s)<Nose Equipment>.*?</Nose Equipment>",
              "<Nose Equipment>\n(B) ISLightPPC\nISPPCCapacitor\nISHeavyPPC\n</Nose Equipment>");
        Entity loaded = new MekFileParser(blk).getEntity();
        assertEquals("Light PPC", capacitorTarget(loaded));

        String resaved = String.join("\n", BLKFile.getBlock(loaded).getAllDataAsString());

        assertEquals("Light PPC", capacitorTarget(new MekFileParser(resaved).getEntity()));
    }

    private static String capacitorTarget(Entity entity) {
        return entity.getMisc().stream()
              .filter(mount -> mount.getType().hasFlag(MiscType.F_PPC_CAPACITOR))
              .map(capacitor -> capacitor.getLinked().getType().getInternalName())
              .findFirst().orElseThrow();
    }

    /**
     * Creates a minimal Tank entity for roundtrip testing.
     */
    private Tank createMinimalTank() {
        Tank tank = new Tank();
        tank.setChassis("Test");
        tank.setModel("Tank");
        tank.setWeight(20.0);
        tank.setYear(3025);
        tank.setTechLevel(TechConstants.T_INTRO_BOX_SET);
        tank.setMovementMode(EntityMovementMode.TRACKED);
        tank.setEngine(new Engine(100, Engine.NORMAL_ENGINE, Engine.TANK_ENGINE));
        tank.setOriginalWalkMP(5);
        tank.setArmorType(EquipmentType.T_ARMOR_STANDARD);
        tank.setArmorTechLevel(TechConstants.T_INTRO_BOX_SET);
        tank.autoSetInternal();
        tank.initializeArmor(10, Tank.LOC_FRONT);
        tank.initializeArmor(10, Tank.LOC_RIGHT);
        tank.initializeArmor(10, Tank.LOC_LEFT);
        tank.initializeArmor(10, Tank.LOC_REAR);
        return tank;
    }

    @Test
    void techFactionRoundtripsThroughBLK() throws Exception {
        Tank tank = createMinimalTank();
        tank.setTechFaction(Faction.DC);

        // Save to BuildingBlock and reload
        BuildingBlock blk = BLKFile.getBlock(tank);
        BLKTankFile loader = new BLKTankFile(blk);
        Tank loaded = (Tank) loader.getEntity();

        assertEquals(Faction.DC, loaded.getTechFaction(),
              "Tech faction should survive BLK roundtrip");
    }

    @Test
    void superheavyTankLoadsEachRearSideFromItsOwnEquipmentBlock() throws Exception {
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData("Name", "Asymmetric Superheavy");
        blk.writeBlockData("year", 3075);
        blk.writeBlockData("type", "IS Level 2");
        blk.writeBlockData("tonnage", 150);
        blk.writeBlockData("motion_type", "Tracked");
        blk.writeBlockData("cruiseMP", 2);
        blk.writeBlockData("armor", new int[] { 10, 10, 10, 10, 10, 10 });
        blk.writeBlockData("Rear Left Equipment", "ISSmallLaser");
        blk.writeBlockData("Rear Right Equipment", "ISMediumLaser");

        SuperHeavyTank loaded = assertInstanceOf(SuperHeavyTank.class, new BLKTankFile(blk).getEntity());

        assertEquals(2, loaded.getWeaponList().size());
        assertTrue(loaded.getWeaponList().stream().anyMatch(mount ->
              mount.getLocation() == SuperHeavyTank.LOC_REAR_LEFT
                    && mount.getType() == EquipmentType.get("ISSmallLaser")));
        assertTrue(loaded.getWeaponList().stream().anyMatch(mount ->
              mount.getLocation() == SuperHeavyTank.LOC_REAR_RIGHT
                    && mount.getType() == EquipmentType.get("ISMediumLaser")));
    }

    @Test
    void forceGeneratorAvailabilityRoundtripsThroughBLK() throws Exception {
        Tank tank = createMinimalTank();
        tank.setForceGeneratorAvailability(List.of(
              ForceGeneratorAvailability.parse("FS:5,LA:3"),
              ForceGeneratorAvailability.parse("3067-3085 FS:7")));
        tank.setMissionRoles("fire_support,urban");

        BuildingBlock blk = BLKFile.getBlock(tank);
        Tank loaded = (Tank) new BLKTankFile(blk).getEntity();

        assertEquals(2, loaded.getForceGeneratorAvailability().size(),
              "Both availability lines should survive a BLK roundtrip");
        assertEquals("FS:5,LA:3", loaded.getForceGeneratorAvailability().get(0).availabilityCodes());
        assertEquals(3067, loaded.getForceGeneratorAvailability().get(1).startYear());
        assertEquals(3085, loaded.getForceGeneratorAvailability().get(1).endYear());
        assertEquals("fire_support,urban", loaded.getMissionRoles());
    }

    @Test
    void noAvailabilityIsNotWrittenToBLK() throws Exception {
        Tank tank = createMinimalTank();

        BuildingBlock blk = BLKFile.getBlock(tank);
        assertFalse(blk.exists("availability"));
        assertFalse(blk.exists("missionroles"));

        Tank loaded = (Tank) new BLKTankFile(blk).getEntity();

        assertTrue(loaded.getForceGeneratorAvailability().isEmpty());
        assertTrue(loaded.getMissionRoles().isBlank());
    }

    @Test
    void noneFactionIsNotWrittenToBLK() throws Exception {
        Tank tank = createMinimalTank();
        // Faction.NONE is the default; make sure it is not written
        assertEquals(Faction.NONE, tank.getTechFaction());

        BuildingBlock blk = BLKFile.getBlock(tank);
        BLKTankFile loader = new BLKTankFile(blk);
        Tank loaded = (Tank) loader.getEntity();

        assertEquals(Faction.NONE, loaded.getTechFaction(),
              "NONE faction should remain NONE after roundtrip");
    }

    @Test
    void multipleSourcesRoundtripThroughBLK() throws Exception {
        Tank tank = createMinimalTank();
        tank.setSource("TR:3039, RG29,, Custom Source");
        tank.setPublished("RS:3050u, Custom Sheet,,");

        BuildingBlock blk = BLKFile.getBlock(tank);
        BLKTankFile loader = new BLKTankFile(blk);
        Tank loaded = (Tank) loader.getEntity();

        assertEquals("TR:3039,RG29,Custom Source", loaded.getSource(),
              "Multiple sources should survive BLK roundtrip");
        assertEquals("RS:3050u,Custom Sheet", loaded.getPublished(),
              "Published record sheet sources should survive BLK roundtrip");
    }

    @Test
    void multipleSourceBlockLinesLoadThroughBLK() throws Exception {
        BuildingBlock blk = new BuildingBlock();
        blk.writeBlockData("Name", "Test");
        blk.writeBlockData("year", 3025);
        blk.writeBlockData("type", "IS");
        blk.writeBlockData("source", new String[] { "TR:3039", "RG29", "Custom Source" });
        blk.writeBlockData("published", new String[] { "RS:3050u", "Custom Sheet" });
        BLKFile loader = new BLKFile();
        loader.dataFile = blk;
        Tank tank = new Tank();

        loader.setBasicEntityData(tank);

        assertEquals("TR:3039,RG29,Custom Source", tank.getSource(),
              "Multiple source lines should load as a source list");
        assertEquals("RS:3050u,Custom Sheet", tank.getPublished(),
              "Multiple published lines should load as a source list");
    }

    /**
     * Loads a BattleArmor entity from the test resources directory.
     */
    private BattleArmor loadBattleArmor(String filename) throws EntityLoadingException {
        File file = new File("testresources/megamek/common/units/" + filename);
        MekFileParser parser = new MekFileParser(file);
        Entity entity = parser.getEntity();
        assertNotNull(entity, "Failed to load entity from " + filename);
        assertInstanceOf(BattleArmor.class, entity, "Entity should be BattleArmor");
        return (BattleArmor) entity;
    }

    @Test
    void mixedTechBlkPreservesCanonicalInnerSphereWeaponNames() throws Exception {
        File file = new File("testresources/megamek/common/units/Lion (3005) (WD).blk");
        Dropship loaded = assertInstanceOf(Dropship.class, new MekFileParser(file).getEntity());

          assertTrue(loaded.getEquipment().stream()
              .anyMatch(mounted -> mounted.getType().getInternalName().equals("LRM 20")));
          assertFalse(loaded.getEquipment().stream()
              .anyMatch(mounted -> mounted.getType().getInternalName().equals("CLLRM20")));

        String resaved = String.join("\n", BLKFile.getBlock(loaded).getAllDataAsString());
        assertTrue(resaved.contains("LRM 20"));
        assertFalse(resaved.contains("CLLRM20"));
    }

    @Test
    void battleArmorRoundTripPreservesCompatibleArmorTechLevel() throws Exception {
        BattleArmor original = loadBattleArmor("Afreet Med BA (HH) (Sqd4).blk");
        String[] blockData = BLKFile.getBlock(original).getAllDataAsString();
        for (int index = 0; index < blockData.length - 1; index++) {
            if (blockData[index].equalsIgnoreCase("<type>")) {
                blockData[index + 1] = "IS Level 2";
            } else if (blockData[index].equalsIgnoreCase("<armor_tech>")) {
                blockData[index + 1] = Integer.toString(TechConstants.T_IS_TW_ALL);
            }
        }

        BattleArmor loaded = (BattleArmor) new BLKBattleArmorFile(new BuildingBlock(blockData)).getEntity();
        BuildingBlock resaved = BLKFile.getBlock(loaded);

        assertEquals(TechConstants.T_IS_TW_ALL, loaded.getArmorTechLevel(BattleArmor.LOC_SQUAD));
        assertEquals(TechConstants.T_IS_TW_ALL, resaved.getDataAsInt("armor_tech")[0]);
    }

    /**
     * Verifies that a BattleArmor unit with a one-shot weapon (which creates LOC_NONE ammo) can be saved and reloaded
     * without the ammo appearing in the failed equipment list. Regression test for the :Shots# suffix not being
     * stripped in loadSlotlessEquipment().
     */
    @Test
    void battleArmorOneShotAmmoRoundTrip() throws Exception {
        // Load BA with one-shot SRM3 - this creates auto-linked ammo at LOC_NONE
        BattleArmor original = loadBattleArmor("Afreet Med BA (HH) (Sqd4).blk");
        assertFalse(original.getFailedEquipment().hasNext(),
              "Original entity should have no failed equipment");

        // Verify the one-shot ammo exists at LOC_NONE
        boolean hasOneShotAmmo = false;
        for (Mounted<?> mounted : original.getAmmo()) {
            if (mounted.getLocation() == Entity.LOC_NONE
                  && mounted.getType() instanceof AmmoType
                  && mounted.getLinkedBy() != null) {
                hasOneShotAmmo = true;
                break;
            }
        }
        assertTrue(hasOneShotAmmo, "BA should have one-shot ammo at LOC_NONE");

        // Save to BLK and reload
        BuildingBlock blk = BLKFile.getBlock(original);
        BLKBattleArmorFile loader = new BLKBattleArmorFile(blk);
        BattleArmor reloaded = (BattleArmor) loader.getEntity();

        assertNotNull(reloaded, "Reloaded entity should not be null");
        assertFalse(reloaded.getFailedEquipment().hasNext(),
              "Reloaded entity should have no failed equipment");
    }

    /**
     * Verifies backward compatibility: a BA slotless_equipment block containing the old :Shots# suffix format loads
     * correctly without failed equipment.
     */
    @Test
    void battleArmorSlotlessAmmoWithShotsSuffixLoads() throws Exception {
        // Build a BLK that mimics the old save format with :Shots# in slotless_equipment
        BattleArmor original = loadBattleArmor("Afreet Med BA (HH) (Sqd4).blk");
        BuildingBlock blk = BLKFile.getBlock(original);

        // Inject a slotless_equipment entry with the old :Shots# format
        // to simulate files saved before the fix
        blk.writeBlockData("slotless_equipment",
              new String[] { "BAJumpJet", "BA-SRM3 Ammo:Shots1#" });

        BLKBattleArmorFile loader = new BLKBattleArmorFile(blk);
        BattleArmor reloaded = (BattleArmor) loader.getEntity();

        assertNotNull(reloaded, "Reloaded entity should not be null");
        assertFalse(reloaded.getFailedEquipment().hasNext(),
              "Reloaded entity should have no failed equipment even with old :Shots# format");
    }

    /**
     * Verifies a Clan exoskeleton without HarJel BattleArmor unit can be saved and reloaded
     */
    @Test
    void battleArmorClanExoWithoutHarJel() throws Exception {
        // Load ultra light Clan BA
        BattleArmor original = loadBattleArmor("Aerie PA(L) (Sqd4).blk");

        // Verify BLK has exoskeleton and clan_exo_without_harjel blocks
        original.setIsExoskeleton(true);
        original.setClanExoWithoutHarJel(true);
        BuildingBlock blk = BLKFile.getBlock(original);
        assertTrue(blk.exists("exoskeleton") &&
              blk.getDataAsString("exoskeleton")[0].equalsIgnoreCase(
              "true"), "BLK should have exoskeleton block");
        assertTrue(blk.exists("clan_exo_without_harjel") &&
              blk.getDataAsString("clan_exo_without_harjel")[0].equalsIgnoreCase("true"),
              "BLK should have clan_exo_without_harjel block");

        // Verify reloaded BA is exoskeleton and clan exo without harjel
        BLKBattleArmorFile loader = new BLKBattleArmorFile(blk);
        BattleArmor reloaded = (BattleArmor) loader.getEntity();
        assertTrue(reloaded.isExoskeleton(), "Reloaded entity should be exoskeleton");
        assertTrue(reloaded.isClanExoWithoutHarJel(), "Reloaded entity should be clan exo without HarJel");
    }

}
