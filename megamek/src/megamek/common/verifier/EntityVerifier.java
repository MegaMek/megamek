/*
 * Copyright (C) 2000-2005 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2013 Edward Cullen (eddy@obsessedcomputers.co.uk)
 * Copyright (C) 2005-2025 The MegaMek Team. All Rights Reserved.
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

package megamek.common.verifier;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.Unmarshaller;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import megamek.common.Configuration;
import megamek.common.loaders.MekFileParser;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.units.Entity;
import megamek.common.units.UnitType;
import megamek.logging.MMLogger;
import megamek.utilities.xml.MMXMLUtility;

/**
 * Performs verification of the validity of different types of
 * <code>Entity</code> subclasses. Most of the actual validation is performed
 * by <code>TestEntity</code> and its subclasses.
 *
 * @author Reinhard Vicinus
 */
@XmlRootElement(name = "entityverifier")
@XmlAccessorType(value = XmlAccessType.NONE)
public class EntityVerifier implements MekSummaryCache.Listener {

    public static final String CONFIG_FILENAME = "UnitVerifierOptions.xml";

    private static EntityVerifier instance = null;

    private static MekSummaryCache mekSummaryCache = null;

    private static final MMLogger logger = MMLogger.create(EntityVerifier.class);

    @XmlElement(name = "mek")
    public TestXMLOption mekOption = new TestXMLOption();

    @XmlElement(name = "protomek")
    public TestXMLOption protomekOption = new TestXMLOption();

    @XmlElement(name = "tank")
    public TestXMLOption tankOption = new TestXMLOption();

    @XmlElement(name = "aero")
    public TestXMLOption aeroOption = new TestXMLOption();

    @XmlElement(name = "ba")
    public TestXMLOption baOption = new TestXMLOption();

    @XmlElement(name = "infantry")
    public TestXMLOption infOption = new TestXMLOption();

    private boolean loadingVerbosity = false;
    private boolean failsOnly = false;

    /**
     * JAXB Constructor.
     */
    private EntityVerifier() {
    }

    /**
     * Creates and return a new instance of EntityVerifier.
     *
     * @param config a File that contains an XML representation of the configuration settings
     *
     * @return an EntityVerifier with the configuration loaded from XML
     */
    public static EntityVerifier getInstance(final File config) {
        if (instance != null) {
            return instance;
        }

        instance = new EntityVerifier();

        try (InputStream is = new FileInputStream(config)) {
            instance = load(is);
        } catch (Exception e) {
            String message = String.format("Error loading XML for entity verifier: %s", e.getMessage());
            logger.error(e, message);
        }

        return instance;
    }

    /**
     * Reads an EntityVerifier configuration from XML. Any weight ceiling value that cannot be read (for example a
     * misspelled or empty value in a hand-edited file) is replaced with its default and a warning is logged, rather
     * than being left {@code null} and causing a crash later during unit weight calculations.
     *
     * @param is the XML configuration to read
     *
     * @return the EntityVerifier with the configuration loaded from XML
     *
     * @throws Exception if the XML cannot be parsed at all
     */
    static EntityVerifier load(InputStream is) throws Exception {
        JAXBContext jc = JAXBContext.newInstance(EntityVerifier.class);
        Unmarshaller um = jc.createUnmarshaller();
        EntityVerifier verifier = (EntityVerifier) um.unmarshal(MMXMLUtility.createSafeXmlSource(is));
        verifier.restoreInvalidWeightCeilings();
        return verifier;
    }

    private void restoreInvalidWeightCeilings() {
        restoreInvalidWeightCeilings("mek", mekOption);
        restoreInvalidWeightCeilings("protomek", protomekOption);
        restoreInvalidWeightCeilings("tank", tankOption);
        restoreInvalidWeightCeilings("aero", aeroOption);
        restoreInvalidWeightCeilings("ba", baOption);
        restoreInvalidWeightCeilings("infantry", infOption);
    }

    private static void restoreInvalidWeightCeilings(String section, TestXMLOption option) {
        if (option == null) {
            return;
        }
        List<String> restored = option.restoreInvalidWeightCeilings();
        if (!restored.isEmpty()) {
            logger.warn("{}: invalid or empty <ceilWeight> value(s) in section <{}>: {}. Using default value(s) "
                  + "instead. Valid values are: {}", CONFIG_FILENAME, section, String.join(", ", restored),
                  Arrays.toString(Ceil.values()));
        }
    }

    public boolean checkEntity(Entity entity, String fileString, boolean verbose) {
        return checkEntity(entity, fileString, verbose, entity.getTechLevel());
    }

    public boolean checkEntity(Entity entity, String fileString, boolean verbose, int ammoTechLvl) {
        return checkEntity(entity, fileString, verbose, ammoTechLvl, false);
    }

    public boolean checkEntity(Entity entity, String fileString, boolean verbose, int ammoTechLvl, boolean failsOnly) {
        final NumberFormat numberFormat = NumberFormat.getNumberInstance();
        boolean retVal = false;
        TestEntity testEntity = TestEntity.getEntityVerifier(entity);
        String message;

        if (testEntity == null) {
            logger.error("Unknown Type: {}\nFound in: {}", entity.getDisplayName(), fileString);
            return false;
        }

        StringBuffer buff = new StringBuffer();
        if (verbose) {
            boolean valid = testEntity.correctEntity(buff, ammoTechLvl);

            if (!valid || !failsOnly) {
                if (valid) {
                    logger.info("---Entity is valid---");
                } else {
                    logger.info("---Entity INVALID---");
                }
                message = String.format("%s%nBV: %s    Cost: %s", testEntity.printEntity(),
                      entity.calculateBattleValue(), numberFormat.format(entity.getCost(false)));
                logger.info(message);
            }
        } else {
            if (testEntity.correctEntity(buff, ammoTechLvl)) {
                retVal = true;
            } else {
                logger.info("""
                            {}
                            Found in: {}
                            Intro year: {}
                            BV: {}    Cost: {}
                            {}
                            """,
                      testEntity.getName(),
                      testEntity.fileString,
                      entity.getYear(),
                      entity.calculateBattleValue(),
                      numberFormat.format(entity.getCost(false)),
                      buff);
            }
        }

        return retVal;
    }

    public Entity loadEntity(File f, String entityName) {
        Entity entity = null;

        try {
            entity = new MekFileParser(f, entityName).getEntity();
        } catch (Exception ex) {
            logger.error(ex, "Unable to load entity.");
        }

        return entity;
    }

    // This is the listener method that MekSummaryCache calls when it finishes
    // loading all the meks. This should only happen if no specific files were
    // passed to main() as arguments (which implies all units that are loaded when
    // MegaMek normally runs should be checked).
    @Override
    public void doneLoading() {
        String message;
        MekSummary[] ms = mekSummaryCache.getAllMeks();

        logger.info("""

                    Mek Options: {}
                    Protomek Options: {}
                    Tank Options: {}
                    Aero Options: {}
                    BattleArmor Options: {}
                    Infantry Options: {}
                    """,
              mekOption.printOptions(),
              protomekOption.printOptions(),
              tankOption.printOptions(),
              aeroOption.printOptions(),
              baOption.printOptions(),
              infOption.printOptions());

        int failures = 0;
        Map<Integer, Integer> failedByType = new HashMap<>();

        for (MekSummary m : ms) {
            int unitType = UnitType.determineUnitTypeCode(m.getUnitType());
            if (unitType != UnitType.GUN_EMPLACEMENT) {
                Entity entity = loadEntity(m.getSourceFile(), m.getEntryName());
                if (entity == null) {
                    continue;
                }

                if (!checkEntity(entity, m.getSourceFile().toString(), loadingVerbosity, entity.getTechLevel(),
                      failsOnly)) {
                    failures++;
                    failedByType.merge(unitType, 1, Integer::sum);
                }
            }
        }

        message = String.format("""
                    Total Failures: %d
                        Failed Meks: %d
                        Failed ProtoMeks: %d
                        Failed Tanks: %d
                        Failed VTOLs: %d
                        Failed Naval: %d
                        Failed ASFs: %d
                        Failed AeroSpaces: %d
                        Failed CFs: %d
                        Failed Small Craft: %d
                        Failed DropShips: %d
                        Failed JumpShips: %d
                        Failed WarShips: %d
                        Failed Space Stations: %d
                        Failed BA: %d
                        Failed Infantry: %d
                    """,
              failures,
              failedByType.getOrDefault(UnitType.MEK, 0),
              failedByType.getOrDefault(UnitType.PROTOMEK, 0),
              failedByType.getOrDefault(UnitType.TANK, 0),
              failedByType.getOrDefault(UnitType.VTOL, 0),
              failedByType.getOrDefault(UnitType.NAVAL, 0),
              failedByType.getOrDefault(UnitType.AEROSPACE_FIGHTER, 0),
              failedByType.getOrDefault(UnitType.AERO, 0),
              failedByType.getOrDefault(UnitType.CONV_FIGHTER, 0),
              failedByType.getOrDefault(UnitType.SMALL_CRAFT, 0),
              failedByType.getOrDefault(UnitType.DROPSHIP, 0),
              failedByType.getOrDefault(UnitType.JUMPSHIP, 0),
              failedByType.getOrDefault(UnitType.WARSHIP, 0),
              failedByType.getOrDefault(UnitType.SPACE_STATION, 0),
              failedByType.getOrDefault(UnitType.BATTLE_ARMOR, 0),
              failedByType.getOrDefault(UnitType.INFANTRY, 0));
        logger.info(message);
    }

    public static void main(String[] args) {
        File config = new File(Configuration.unitsDir(), CONFIG_FILENAME);
        File f = null;
        String entityName = null;
        boolean verbose = false;
        boolean ignoreUnofficial = true;
        boolean failsOnly = true;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-file" -> {
                    i++;
                    if (i >= args.length) {
                        logger.error("Missing argument filename!");
                        return;
                    }

                    f = new File(args[i]);

                    if (!f.exists()) {
                        String message = String.format("Can't find %s!", args[i]);
                        logger.info(message);
                        return;
                    }

                    if (args[i].endsWith(".zip")) {
                        i++;
                        if (i >= args.length) {
                            logger.info("Missing Entity Name!");
                            return;
                        }
                        entityName = args[i];
                    }
                }
                case "-v", "-verbose" -> verbose = true;
                case "-valid" -> failsOnly = false;
                case "-unofficial" -> ignoreUnofficial = false;
                default -> {
                    logger.error("""
                          Error: Invalid argument.
                          Usage:

                          EntityVerifier [flags]

                          Valid Flags:
                              -file <FILENAME> Specify a file to validate,
                                              else the data directory is checked
                              -v              Verbose -- print detailed report
                              -unofficial      Consider unofficial units in data dir
                              -valid          Print verbose reports for valid units
                          """);
                    return;
                }
            }
        }

        if (f != null) {
            Entity entity;

            try {
                entity = new MekFileParser(f, entityName).getEntity();
            } catch (Exception ex) {
                logger.error("", ex);
                return;
            }

            EntityVerifier.getInstance(config).checkEntity(entity, f.toString(), true);
        } else {
            // No specific file passed, so have MegaMek load all the meks it normally
            // would, then verify all of them.
            EntityVerifier ev = EntityVerifier.getInstance(config);
            ev.loadingVerbosity = verbose;
            ev.failsOnly = failsOnly;
            mekSummaryCache = MekSummaryCache.getInstance(ignoreUnofficial);
            mekSummaryCache.addListener(ev);
        }
    }
}
