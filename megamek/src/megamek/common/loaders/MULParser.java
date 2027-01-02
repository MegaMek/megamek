/*
 * Copyright (C) 2014-2026 The MegaMek Team. All Rights Reserved.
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

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.*;
import java.util.zip.GZIPInputStream;
import javax.xml.parsers.DocumentBuilder;

import jakarta.annotation.Nullable;
import megamek.SuiteConstants;
import megamek.Version;
import megamek.client.generator.RandomNameGenerator;
import megamek.codeUtilities.MathUtility;
import megamek.codeUtilities.StringUtility;
import megamek.common.CriticalSlot;
import megamek.common.OffBoardDirection;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.battlefieldSupport.OverlayStyle;
import megamek.common.battlefieldSupport.StripeDirection;
import megamek.common.bays.Bay;
import megamek.common.board.Board;
import megamek.common.compute.Compute;
import megamek.common.enums.Gender;
import megamek.common.enums.NeuralInterfaceMode;
import megamek.common.enums.ProstheticEnhancementType;
import megamek.common.equipment.*;
import megamek.common.equipment.enums.BombType.BombTypeEnum;
import megamek.common.exceptions.LocationFullException;
import megamek.common.interfaces.ILocationExposureStatus;
import megamek.common.options.GameOptions;
import megamek.common.options.OptionsConstants;
import megamek.common.units.*;
import megamek.common.weapons.infantry.InfantryWeapon;
import megamek.logging.MMLogger;
import megamek.utilities.xml.MMXMLUtility;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Class for reading in and parsing MUL XML files. The MUL xsl is defined in the docs' directory.
 *
 * @author arlith
 */
public class MULParser {
    private static final MMLogger LOGGER = MMLogger.create(MULParser.class);

    public static final String VERSION = "version";

    /**
     * The names of the various elements recognized by this parser.
     */
    public static final String ELE_RECORD = "record";
    public static final String ELE_SURVIVORS = "survivors";
    public static final String ELE_ALLIES = "allies";
    public static final String ELE_SALVAGE = "salvage";
    public static final String ELE_RETREATED = "retreated";
    public static final String ELE_DEVASTATED = "devastated";
    public static final String ELE_UNIT = "unit";
    public static final String ELE_ENTITY = "entity";
    public static final String ELE_PILOT = "pilot";
    public static final String ELE_CREW = "crew";
    public static final String ELE_CREWMEMBER = "crewMember";
    public static final String ELE_KILLS = "kills";
    public static final String ELE_KILL = "kill";
    public static final String ELE_LOCATION = "location";
    public static final String ELE_ARMOR = "armor";
    public static final String ELE_SLOT = "slot";
    public static final String ELE_MOTIVE = "motive";
    public static final String ELE_TURRET_LOCK = "turretlock";
    private static final String ELE_TURRET2LOCK = "turret2lock";
    public static final String ELE_SI = "structural";
    public static final String ELE_HEAT = "heat";
    public static final String ELE_FUEL = "fuel";
    public static final String ELE_KF = "KF";
    public static final String ELE_SAIL = "sail";
    public static final String ELE_AERO_CRIT = "acriticals";
    public static final String ELE_DROP_CRIT = "dcriticals";
    public static final String ELE_JUMPSHIP_CRIT = "jcriticals";
    public static final String ELE_TANK_CRIT = "tcriticals";
    public static final String ELE_STABILIZER = "stabilizer";
    public static final String ELE_BREACH = "breached";
    public static final String ELE_BLOWN_OFF = "blownOff";
    public static final String ELE_C3I = "c3iset";
    public static final String ELE_C3I_LINK = "c3i_link";
    public static final String ELE_NC3 = "NC3set";
    public static final String ELE_NC3LINK = "NC3_link";
    public static final String ELE_ESCAPE_CRAFT = "EscapeCraft";
    public static final String ELE_ESCAPE_CREW = "EscapedCrew";
    public static final String ELE_ESCAPE_PASSENGERS = "EscapedPassengers";
    public static final String ELE_ORIG_PODS = "ONumberOfPods";
    public static final String ELE_ORIG_MEN = "ONumberOfMen";
    public static final String ELE_CONVEYANCE = "Conveyance";
    public static final String ELE_TOWED_UNITS = "TowedUnits";
    public static final String ELE_TOWED_UNIT = "TowedUnit";
    public static final String ELE_GAME = "Game";
    public static final String ELE_FORCE = "Force";
    public static final String ELE_BAY = "transportBay";
    public static final String ELE_BAY_DOORS = "doors";
    public static final String ELE_BAY_DAMAGE = "damage";
    public static final String ELE_BOMBS = "bombs";
    public static final String ELE_BOMB = "bomb";
    public static final String ELE_BA_MEA = "modularEquipmentMount";
    public static final String ELE_BA_APM = "antiPersonnelMount";
    public static final String ELE_LOADED = "loaded";
    public static final String ELE_SHIP = "ship";
    public static final String ELE_CONSTRUCTION_DATA = "construction_data";

    /**
     * The names of attributes generally associated with Entity tags
     */
    public static final String ATTR_CHASSIS = "chassis";
    public static final String ATTR_MODEL = "model";
    public static final String ATTR_CAMO_CATEGORY = "camoCategory";
    public static final String ATTR_CAMO_FILENAME = "camoFileName";
    public static final String ATTR_CAMO_ROTATION = "camoRotation";
    public static final String ATTR_CAMO_SCALE = "camoScale";
    public static final String ATTR_CAMO_OVERLAY_STYLE = "camoOverlayStyle";
    public static final String ATTR_CAMO_OVERLAY_DIRECTION = "camoOverlayDirection";
    public static final String ATTR_CAMO_OVERLAY_COLOR = "camoOverlayColor";

    /**
     * The names of the attributes recognized by this parser. Not every attribute is valid for every element.
     */

    public static final String ATTR_NAME = "name";
    public static final String ATTR_SIZE = "size";
    private static final String ATTR_CURRENT_SIZE = "currentsize";
    public static final String ATTR_EXT_ID = "externalId";
    public static final String ATTR_PICKUP_ID = "pickUpId";
    public static final String ATTR_CLAN_PILOT = "clanperson";
    public static final String ATTR_ARMOR_KIT = "armorkit";
    public static final String ATTR_SIDEARM = "sidearm";
    public static final String ATTR_SMALL_ARMS = "smallarms";
    public static final String ATTR_NICK = "nick";
    public static final String ATTR_GENDER = "gender";
    public static final String ATTR_CAT_PORTRAIT = "portraitCat";
    public static final String ATTR_FILE_PORTRAIT = "portraitFile";
    public static final String ATTR_GUNNERY = "gunnery";
    public static final String ATTR_GUNNERY_L = "gunneryL";
    public static final String ATTR_GUNNERY_M = "gunneryM";
    public static final String ATTR_GUNNERY_B = "gunneryB";
    public static final String ATTR_PILOTING = "piloting";
    public static final String ATTR_ARTILLERY = "artillery";
    public static final String ATTR_NATURAL_APTITUDE_GUNNERY = "naturalAptitudeGunnery";
    public static final String ATTR_NATURAL_APTITUDE_ARTILLERY = "naturalAptitudeArtillery";
    public static final String ATTR_NATURAL_APTITUDE_PILOTING = "naturalAptitudePiloting";
    public static final String ATTR_NATURAL_APTITUDE_SMALL_ARMS = "naturalAptitudeSmallArms";
    // The retired Natural Aptitude SPAs, still found in the advantages of older unit lists
    private static final String LEGACY_NATURAL_APTITUDE_GUNNERY = "aptitude_gunnery";
    private static final String LEGACY_NATURAL_APTITUDE_PILOTING = "aptitude_piloting";
    public static final String ATTR_TOUGH = "toughness";
    public static final String ATTR_FATIGUE = "fatigue";
    public static final String ATTR_INIT_B = "initB";
    public static final String ATTR_COMMAND_B = "commandB";
    public static final String ATTR_HITS = "hits";
    public static final String ATTR_ADVANTAGES = "advantages";
    public static final String ATTR_EDGE = "edge";
    public static final String ATTR_IMPLANTS = "implants";
    public static final String ATTR_EI_IMPLANTS = "eiImplants";
    public static final String ATTR_EI_MODE = "eiMode";
    public static final String ATTR_PROSTHETIC_ENHANCEMENT_1 = "prostheticEnhancement1";
    public static final String ATTR_PROSTHETIC_ENHANCEMENT_1_COUNT = "prostheticEnhancement1Count";
    public static final String ATTR_PROSTHETIC_ENHANCEMENT_2 = "prostheticEnhancement2";
    public static final String ATTR_PROSTHETIC_ENHANCEMENT_2_COUNT = "prostheticEnhancement2Count";
    public static final String ATTR_QUIRKS = "quirks";
    public static final String ATTR_TROOPER_MISS = "trooperMiss";
    public static final String ATTR_DRIVER = "driver";
    public static final String ATTR_COMMANDER = "commander";
    public static final String ATTR_OFFBOARD = "offboard";
    public static final String ATTR_OFFBOARD_DISTANCE = "offboard_distance";
    public static final String ATTR_OFFBOARD_DIRECTION = "offboard_direction";
    public static final String ATTR_HIDDEN = "hidden";
    public static final String ATTR_DEPLOYMENT = "deployment";
    public static final String ATTR_DEPLOYMENT_ZONE = "deploymentZone";
    public static final String ATTR_DEPLOYMENT_ZONE_WIDTH = "deploymentZoneWidth";
    public static final String ATTR_DEPLOYMENT_ZONE_OFFSET = "deploymentZoneOffset";
    public static final String ATTR_DEPLOYMENT_ZONE_ANY_NWX = "deploymentZoneAnyNWx";
    public static final String ATTR_DEPLOYMENT_ZONE_ANY_NWY = "deploymentZoneAnyNWy";
    public static final String ATTR_DEPLOYMENT_ZONE_ANY_SEX = "deploymentZoneAnySEx";
    public static final String ATTR_DEPLOYMENT_ZONE_ANY_SEY = "deploymentZoneAnySEy";
    public static final String ATTR_NEVER_DEPLOYED = "neverDeployed";
    public static final String ATTR_REMOVED_BY_WIND = "removedByWind";
    public static final String ATTR_ORIGINAL_RIDE = "originalRideExternalId";
    public static final String ATTR_CREW_INSIDE = "crewInside";
    /**
     * The unit-file UUID. Written for every unit that has one and used as the primary lookup on load (the chassis and
     * model remain for backwards-compatibility and readability). It is essential for Battlefield Support Assets, which
     * share a name with their base unit.
     */
    public static final String ATTR_UNIT_FILE_UUID = "unitFileUUID";
    /** Distinguishes alternate entity forms that can share the same chassis/model name. */
    public static final String ATTR_ENTITY_FORM = "entityForm";
    /** The current (damage-lowered) Destroy Check of a Battlefield Support Asset. */
    public static final String ATTR_DESTROY_CHECK = "destroyCheck";
    public static final String ATTR_VELOCITY = "velocity";
    public static final String ATTR_ALTITUDE = "altitude";
    public static final String ATTR_ELEVATION = "elevation";
    public static final String ATTR_AUTO_EJECT = "autoeject";
    public static final String ATTR_COND_EJECT_AMMO = "condejectammo";
    public static final String ATTR_COND_EJECT_ENGINE = "condejectengine";
    public static final String ATTR_COND_EJECT_CT_DEST = "condejectctdest";
    public static final String ATTR_COND_EJECT_HEAD_SHOT = "condejectheadshot";
    public static final String ATTR_DIC_DISABLED = "dicdisabled";
    public static final String ATTR_EJECTED = "ejected";
    public static final String ATTR_INDEX = "index";
    public static final String ATTR_IS_DESTROYED = "isDestroyed";
    public static final String ATTR_IS_REPAIRABLE = "isRepairable";
    public static final String ATTR_ARMOR_HIT = "armorHit";
    public static final String ATTR_POINTS = "points";
    public static final String ATTR_TYPE = "type";
    public static final String ATTR_SHOTS = "shots";
    public static final String ATTR_CAPACITY = "capacity";
    public static final String ATTR_IS_HIT = "isHit";
    public static final String ATTR_MUNITION = "munition";
    public static final String ATTR_STANDARD = "standard";
    public static final String ATTR_INFERNO = "inferno";
    public static final String ATTR_DIRECTION = "direction";
    public static final String ATTR_INTEGRITY = "integrity";
    public static final String ATTR_SINK = "sinks";
    public static final String ATTR_LEFT = "left";
    public static final String ATTR_AVIONICS = "avionics";
    public static final String ATTR_SENSORS = "sensors";
    public static final String ATTR_ENGINE = "engine";
    public static final String ATTR_FCS = "fcs";
    public static final String ATTR_CIC = "cic";
    public static final String ATTR_LEFT_THRUST = "leftThrust";
    public static final String ATTR_RIGHT_THRUST = "rightThrust";
    public static final String ATTR_LIFE_SUPPORT = "lifeSupport";
    public static final String ATTR_GEAR = "gear";
    public static final String ATTR_DOCKING_COLLAR = "dockingcollar";
    public static final String ATTR_KF_BOOM = "kfboom";
    public static final String ATTR_KF_HELIUM_TANK = "kfHeliumTank";
    public static final String ATTR_KF_DRIVE_COIL = "kfDriveCoil";
    public static final String ATTR_KF_FIELD_INITIATOR = "kfFieldInitiator";
    public static final String ATTR_KF_CHARGING_SYSTEM = "kfChargingSystem";
    public static final String ATTR_KF_DRIVE_CONTROLLER = "kfDriveController";
    public static final String ATTR_LF_BATTERY = "lfBattery";
    public static final String ATTR_DAMAGED_GRAV_DECKS = "damagedGravDecks";
    public static final String ATTR_DAMAGED_DOCKING_COLLARS = "damagedDockingCollars";
    public static final String ATTR_WEAPONS_BAY_INDEX = "weaponsBayIndex";
    public static final String ATTR_DAMAGE = "damage";
    public static final String ATTR_PENALTY = "penalty";
    public static final String ATTR_C3_MASTER_IS = "c3MasterIs";
    public static final String ATTR_C3UUID = "c3UUID";
    public static final String ATTR_C3EM_ACTIVE = "c3emActive";
    public static final String ATTR_C3EM_TURNS = "c3emTurns";
    public static final String ATTR_LOAD = "load";
    public static final String ATTR_INTERNAL = "Internal";
    public static final String ATTR_BA_APM_MOUNT_NUM = "baAPMMountNum";
    public static final String ATTR_BA_APM_TYPE_NAME = "baAPMTypeName";
    public static final String ATTR_BA_MEA_MOUNT_LOC = "baMEAMountLoc";
    public static final String ATTR_BA_MEA_TYPE_NAME = "baMEATypeName";
    public static final String ATTR_KILLED = "killed";
    public static final String ATTR_KILLED_ID = "killedId";
    public static final String ATTR_KILLER = "killer";
    public static final String ATTR_DAMAGE_TAKEN = "damageTaken";
    private static final String EXTRA_DATA = "extraData";
    public static final String ATTR_ARMOR_NAME = "armorName";
    public static final String ATTR_ARMOR_DIVISOR = "armorDivisor";
    public static final String ATTR_ARMOR_ENC = "armorEncumbering";
    public static final String ATTR_INF_ARMOR_KIT = "infantryArmorKit";
    public static final String ATTR_DEST_ARMOR = "destArmor";
    public static final String ATTR_SPACESUIT = "spacesuit";
    public static final String ATTR_SNEAK_CAMO = "sneakCamo";
    public static final String ATTR_SNEAK_IR = "sneakIR";
    public static final String ATTR_SNEAK_ECM = "sneakECM";
    public static final String ATTR_SRM_MUNITION = "srmMunition";
    public static final String VALUE_SRM_MUNITION_STANDARD = "Standard";
    public static final String VALUE_SRM_MUNITION_INFERNO = "Inferno";
    public static final String ATTR_INF_SPEC = "infantrySpecializations";
    public static final String ATTR_DISPOSABLE_WEAPON = "disposableWeapon";
    public static final String ATTR_DISPOSABLE_WEAPON_FIRED = "disposableWeaponFired";
    public static final String ATTR_INF_SQUAD_NUM = "squadNum";
    public static final String ATTR_RFMG = "rfmg";
    public static final String ATTR_AUTOCANNON_HIT = "autocannonHit";
    public static final String ATTR_DIRECTIONAL_MOUNT_LOCKED = "directionalMountLocked";
    public static final String ATTR_LINK = "link";
    public static final String ATTR_ID = "id";
    public static final String ATTR_NUMBER = "number";
    public static final String ATTR_FORCE = "force";
    public static final String ATTR_SLOT = "slot";
    public static final String ATTR_IS_REAR = "isRear";
    public static final String ATTR_IS_TURRETED = "isTurreted";
    public static final String ATTR_IS_MISSING = "isMissing";
    public static final String ATTR_GUNNERY_AERO = "gunneryAero";
    public static final String ATTR_GUNNERY_AERO_L = "gunneryAeroL";
    public static final String ATTR_GUNNERY_AERO_M = "gunneryAeroM";
    public static final String ATTR_GUNNERY_AERO_B = "gunneryAeroB";
    public static final String ATTR_PILOTING_AERO = "pilotingAero";
    public static final String ATTR_NATURAL_APTITUDE_GUNNERY_AERO = "naturalAptitudeGunneryAero";
    public static final String ATTR_NATURAL_APTITUDE_PILOTING_AERO = "naturalAptitudePilotingAero";
    public static final String ATTR_CREW_TYPE = "crewType";
    public static final String ATTR_FILENAME = "filename";

    /**
     * Special values recognized by this parser.
     */
    public static final String VALUE_DEAD = "Dead";
    public static final String VALUE_NA = "N/A";
    public static final String VALUE_DESTROYED = "Destroyed";
    private static final String VALUE_FRONT = "Front";
    public static final String VALUE_REAR = "Rear";
    public static final String VALUE_INTERNAL = "Internal";
    public static final String VALUE_EMPTY = "Empty";
    public static final String VALUE_SYSTEM = "System";
    public static final String VALUE_NONE = "None";
    public static final String VALUE_HIT = "hit";
    public static final String VALUE_CONSOLE = "console";
    public static final String VALUE_SQUADRON = "Squadron";
    public static final String VALUE_BATTLEFIELD_SUPPORT_ASSET = "BattlefieldSupportAsset";
    public static final String VALUE_VEHICLE_ESCAPE_POD = "CombatVehicleEscapePod";

    /**
     * Stores all the Entity's read in. This is for general use saving and loading to the chat lounge
     */
    Vector<Entity> entities;

    /**
     * Stores all the surviving Entity's read in.
     */
    Vector<Entity> survivors;

    /**
     * Stores all the allied Entity's read in.
     */
    Vector<Entity> allies;

    /**
     * Stores all the enemy retreated entities read in.
     */
    Vector<Entity> retreated;

    /**
     * Stores all the salvage entities read in
     */
    Vector<Entity> salvage;

    /**
     * Stores all the devastated entities read in
     */
    Vector<Entity> devastated;

    /**
     * Keep a separate list of pilot/crews parsed because dismounted pilots may need to be read separately
     */
    private final Vector<Crew> pilots;

    private final List<KillCredit> kills;

    StringBuffer warning;

    /**
     * The MegaMek version this MUL was saved in, as read from the root element's {@link #VERSION} attribute. This is
     * {@code null} when the file did not specify a (parseable) version.
     */
    private Version fileVersion;

    /**
     * True when the MUL was saved in a MegaMek version newer (by major.minor.patch) than the one currently running. A
     * newer MUL can never be loaded in an older version, so no entities are parsed in this case.
     */
    private boolean newerVersion;

    /**
     * True when the MUL was saved in an older MegaMek version than the one currently running, or when it does not carry
     * a parseable version at all. Loading is still possible, but correct behavior is not guaranteed.
     */
    private boolean olderVersion;

    // region Constructors

    /**
     * This initializes all the variables utilised by the MUL parser.
     */
    private MULParser() {
        warning = new StringBuffer();
        entities = new Vector<>();
        survivors = new Vector<>();
        allies = new Vector<>();
        salvage = new Vector<>();
        retreated = new Vector<>();
        devastated = new Vector<>();
        kills = new ArrayList<>();
        pilots = new Vector<>();
    }

    /**
     * This is the standard MULParser constructor for a file. It initializes the values to parse with, then parses the
     * file using the provided options. The options may be null in cases when the crew is not to be loaded as part of
     * the MUL.
     *
     * @param file    the file to parse, or null if there isn't anything to parse
     * @param options the game options to parse the MUL with, which may be null (only to be used when the crew is not to
     *                be loaded, as no saved optional Crew-based values are loaded).
     *
     * @throws Exception if there is an issue with parsing the file
     */
    public MULParser(final @Nullable File file, final @Nullable GameOptions options) throws Exception {
        this();

        if (file == null) {
            return;
        }

        try (InputStream is = new FileInputStream(file)) {
            parse(is, options);
        }
    }

    /**
     * This is provided for unit testing only, and should not be part of general parsing.
     *
     * @param is      the input stream to parse from
     * @param options the game options to parse the MUL with, which may be null (only to be used when the crew is not to
     *                be loaded, as no saved optional Crew-based values are loaded).
     */
    public MULParser(final InputStream is, final @Nullable GameOptions options) throws Exception {
        this();
        parse(is, options);
    }

    /**
     * This is the standard MULParser constructor for a single element. It initializes the values to parse with, then
     * parses the element using the provided options. The options may be null in cases when the crew is not to be loaded
     * as part of the MUL.
     *
     * @param element the element to parse
     * @param options the game options to parse the MUL with, which may be null (only to be used when the crew is not to
     *                be loaded, as no saved optional Crew-based values are loaded).
     */
    public MULParser(final Element element, final @Nullable GameOptions options) {
        this();
        parse(element, options);
    }
    // endregion Constructors

    private void parse(final InputStream fin, final @Nullable GameOptions options) throws Exception {
        Document xmlDoc;

        try {
            final DocumentBuilder db = MMXMLUtility.newSafeDocumentBuilder();
            xmlDoc = db.parse(fin);
        } catch (Exception e) {
            warning.append("Error parsing MUL file!\n");
            throw e;
        }

        final Element element = xmlDoc.getDocumentElement();
        element.normalize();

        final String version = element.getAttribute(VERSION);
        determineVersionCompatibility(version);

        if (newerVersion) {
            // A MUL saved in a newer version can never be loaded in an older one. Refuse to parse any entities.
            warning.append("This MUL was created in a newer version of MegaMek (")
                  .append(version)
                  .append(") than the one currently running (")
                  .append(SuiteConstants.VERSION)
                  .append("). It cannot be loaded.\n");
            if (hasWarningMessage()) {
                LOGGER.warn(getWarningMessage());
            }
            return;
        }

        if (version.isBlank()) {
            warning.append("Warning: No version specified, correct parsing ")
                  .append("not guaranteed!\n");
        }
        parse(element, options);
    }

    /**
     * Reads the MUL's saved version (as taken from the root element's {@link #VERSION} attribute) and records how it
     * relates to the currently running version. A missing or unparseable version is treated as older, since it cannot
     * be confirmed to match the current format. Only the major.minor.patch components are compared; the
     * snapshot/nightly suffix is ignored.
     *
     * @param versionText the raw version attribute value, which may be blank
     */
    private void determineVersionCompatibility(final String versionText) {
        fileVersion = parseVersionSafely(versionText);

        if (fileVersion == null) {
            // Missing or unparseable version: assume it predates the current format.
            olderVersion = true;
            return;
        }

        final Version runningVersion = SuiteConstants.VERSION;
        if (fileVersion.isHigherThan(runningVersion)) {
            newerVersion = true;
        } else if (fileVersion.isLowerThan(runningVersion)) {
            olderVersion = true;
        }
        // Equal major.minor.patch: load silently.
    }

    /**
     * Parses a version string into a {@link Version} without triggering the fatal error dialog that
     * {@link Version#Version(String)} raises on malformed input. Returns {@code null} for blank or malformed values.
     *
     * @param versionText the raw version attribute value
     *
     * @return the parsed {@link Version}, or {@code null} if it is blank or cannot be parsed
     */
    private static @Nullable Version parseVersionSafely(final @Nullable String versionText) {
        if ((versionText == null) || versionText.isBlank()) {
            return null;
        }

        final String[] extraSplit = versionText.split("-", 2);
        final String[] versionSplit = extraSplit[0].split("\\.");
        if ((extraSplit.length > 2) || (versionSplit.length < 3)) {
            return null;
        }
        for (int i = 0; i < 3; i++) {
            if (!versionSplit[i].matches("\\d+")) {
                return null;
            }
        }
        return new Version(versionText);
    }

    private void parse(final Element element, final @Nullable GameOptions options) {
        // Then parse the element
        if (element.getNodeName().equalsIgnoreCase(ELE_RECORD)) {
            parseRecord(element, options);
        } else if (element.getNodeName().equalsIgnoreCase(ELE_UNIT)) {
            parseUnit(element, options, entities);
        } else if (element.getNodeName().equalsIgnoreCase(ELE_ENTITY)) {
            parseEntity(element, options, entities);
        } else {
            warning.append("Error: root element isn't a Record, Unit, or Entity tag! Nothing to parse!\n");
        }

        // Finally, output the warning if there is any
        if (hasWarningMessage()) {
            LOGGER.warn(getWarningMessage());
        }
    }

    /**
     * Parse a Unit tag. Unit tags will contain a list of Entity tags.
     *
     * @param unitNode the node containing the unit tag
     */
    private void parseRecord(final Element unitNode, final @Nullable GameOptions options) {
        NodeList nl = unitNode.getChildNodes();

        // Iterate through the children, looking for Entity tags
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);

            if (currNode.getParentNode() != unitNode) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_UNIT)) {
                    parseUnit((Element) currNode, options, entities);
                } else if (nodeName.equalsIgnoreCase(ELE_SURVIVORS)) {
                    parseUnit((Element) currNode, options, survivors);
                } else if (nodeName.equalsIgnoreCase(ELE_ALLIES)) {
                    parseUnit((Element) currNode, options, allies);
                } else if (nodeName.equalsIgnoreCase(ELE_SALVAGE)) {
                    parseUnit((Element) currNode, options, salvage);
                } else if (nodeName.equalsIgnoreCase(ELE_RETREATED)) {
                    parseUnit((Element) currNode, options, retreated);
                } else if (nodeName.equalsIgnoreCase(ELE_DEVASTATED)) {
                    parseUnit((Element) currNode, options, devastated);
                } else if (nodeName.equalsIgnoreCase(ELE_KILLS)) {
                    parseKills((Element) currNode);
                } else if (nodeName.equalsIgnoreCase(ELE_ENTITY)) {
                    parseUnit((Element) currNode, options, entities);
                } else if (nodeName.equalsIgnoreCase(ELE_PILOT)) {
                    parsePilot((Element) currNode, options);
                } else if (nodeName.equalsIgnoreCase(ELE_CREW)) {
                    parseCrew((Element) currNode, options);
                }
            }
        }
    }

    /**
     * Parse a Unit tag. Unit tags will contain a list of Entity tags.
     *
     * @param unitNode the node containing the unit tag
     * @param options  the game options to parse using
     * @param list     the list to add found entities to
     */
    private void parseUnit(final Element unitNode, final @Nullable GameOptions options,
          final Vector<Entity> list) {
        NodeList nl = unitNode.getChildNodes();

        // Iterate through the children, looking for Entity tags
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);

            if (currNode.getParentNode() != unitNode) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_ENTITY)) {
                    parseEntity((Element) currNode, options, list);
                } else if (nodeName.equalsIgnoreCase(ELE_PILOT)) {
                    parsePilot((Element) currNode, options);
                } else if (nodeName.equalsIgnoreCase(ELE_CREW)) {
                    parseCrew((Element) currNode, options);
                }
            }
        }
    }

    /**
     * Parse a kills tag.
     *
     */
    private void parseKills(Element killNode) {
        NodeList nl = killNode.getChildNodes();

        // Iterate through the children, looking for Entity tags
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);

            if (currNode.getParentNode() != killNode) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_KILL)) {
                    String killed = ((Element) currNode).getAttribute(ATTR_KILLED);
                    String killedId = ((Element) currNode).getAttribute(ATTR_KILLED_ID);
                    String killer = ((Element) currNode).getAttribute(ATTR_KILLER);
                    if (!killed.isBlank() && !killer.isBlank()) {
                        // Files saved before the ID was recorded only have the name
                        KillCredit kill = new KillCredit(MathUtility.parseInt(killedId, Entity.NONE), killed, killer);
                        kills.removeIf(kill::isSameVictimAs);
                        kills.add(kill);
                    }
                }
            }
        }
    }

    /**
     * Parse an Entity tag. Entity tags will have a number of attributes such as model, chassis, type, etc. They should
     * also have a child Pilot tag, and they may also contain some number of location tags.
     *
     * @param entityNode the node to parse the entity tag from
     * @param options    the game options to parse using
     * @param list       the list to add found entities to
     */
    private void parseEntity(final Element entityNode, final @Nullable GameOptions options,
          final Vector<Entity> list) {
        // We need to get a new Entity, use the chassis and model to create one
        String chassis = entityNode.getAttribute(ATTR_CHASSIS);
        String model = entityNode.getAttribute(ATTR_MODEL);
        String unitFileUUID = entityNode.getAttribute(ATTR_UNIT_FILE_UUID);
        boolean assetForm = VALUE_BATTLEFIELD_SUPPORT_ASSET.equals(entityNode.getAttribute(ATTR_ENTITY_FORM));

        Entity entity = null;

        // First check if this is a squadron - if so, just create a squadron instead of attempting to load one.
        if (entityNode.getAttribute(ATTR_TYPE).equals(VALUE_SQUADRON)) {
            entity = new FighterSquadron();
            entity.setChassis(chassis);
            entity.setModel(model);
        } else if (VALUE_VEHICLE_ESCAPE_POD.equals(entityNode.getAttribute(ATTR_ENTITY_FORM))) {
            // The pod's sprite chassis, "Life Boat", also names an unrelated small craft in the unit cache.
            entity = new CombatVehicleEscapePod();
            entity.setModel(model);
        }

        // Attempt to load the entity from the data embedded into the MUL file
        try {
            var constructionData = entityNode.getElementsByTagName(ELE_CONSTRUCTION_DATA);
            if (!(entity instanceof CombatVehicleEscapePod) && (constructionData.getLength() == 1)) {
                var cd = (Element) constructionData.item(0);
                LOGGER.info("Trying to load unit {} {} from embedded data instead of cache.", chassis, model);

                try (
                      var rawStream = new ByteArrayInputStream(Base64.getDecoder().decode(cd.getTextContent().trim()));
                      var gzs = new GZIPInputStream(rawStream)
                ) {
                    entity = new MekFileParser(gzs, cd.getAttribute(ATTR_FILENAME)).getEntity();
                }
            }
        } catch (Exception e) {
            LOGGER.error(e, "Failed to load unit from embedded data.");
        }

        // Look for the entity in the unit cache if it couldn't be loaded.
        if (assetForm && (entity != null) && !(entity instanceof BattlefieldSupportAsset)) {
            warning.append("Embedded unit is not the saved Battlefield Support Asset form.\n");
            entity = null;
        }

        if (entity == null) {
            entity = getEntity(chassis, model, unitFileUUID, assetForm);
        }

        // Make sure we've got an Entity
        if (entity == null) {
            warning.append("Failed to load entity!");
            return;
        }

        // Set the attributes for the entity
        parseEntityAttributes(entity, entityNode);

        // Deal with any child nodes
        NodeList nl = entityNode.getChildNodes();
        if (entity instanceof EjectedCrew crew) {
            parseOriginalCrewStrength(nl, crew);
        }
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);
            if (currNode.getParentNode() != entityNode) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                Element currEle = (Element) currNode;
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_PILOT)) {
                    parsePilot(currEle, options, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_CREW)) {
                    parseCrew(currEle, options, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_LOCATION)) {
                    parseLocation(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_MOTIVE)) {
                    parseMotive(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_TURRET_LOCK)) {
                    parseTurretLock(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_TURRET2LOCK)) {
                    parseTurret2Lock(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_SI)) {
                    parseSI(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_HEAT)) {
                    parseHeat(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_FUEL)) {
                    parseFuel(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_KF)) {
                    parseKF(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_SAIL)) {
                    parseSail(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_BAY)) {
                    parseTransportBay(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_AERO_CRIT)) {
                    parseAeroCrit(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_DROP_CRIT)) {
                    parseDropCrit(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_JUMPSHIP_CRIT)) {
                    parseJumpshipCrit(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_TANK_CRIT)) {
                    parseTankCrit(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_BOMBS)) {
                    parseBombs(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_C3I)) {
                    parseC3I(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_NC3)) {
                    parseNC3(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_BA_MEA)) {
                    parseBAMEA(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_BA_APM)) {
                    parseBAAPM(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_ESCAPE_CRAFT)) {
                    parseEscapeCraft(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_ESCAPE_PASSENGERS)) {
                    parseEscapedPassengers(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_ESCAPE_CREW)) {
                    parseEscapedCrew(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_ORIG_PODS)) {
                    parseOSI(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_CONVEYANCE)) {
                    parseConveyance(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_TOWED_UNITS)) {
                    parseTowedUnits(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_GAME)) {
                    parseId(currEle, entity);
                } else if (nodeName.equalsIgnoreCase(ELE_FORCE)) {
                    parseForce(currEle, entity);
                }
            }
        }

        // Now we should be done setting up the Entity, add it to the list
        list.add(entity);
    }

    /**
     * Loads a unit from the cache. When a unit-file UUID is given it is the primary lookup - it pins the exact saved
     * unit file - and the chassis/model name is the fallback. A MUL entity-form discriminator makes that fallback use
     * the separate Battlefield Support Asset name index, preventing a same-name base unit from being substituted.
     *
     * @param chassis      the unit chassis
     * @param model        the unit model, or {@code null}
     * @param unitFileUUID the unit-file UUID to resolve first, or {@code null}/blank to look up by name only
     * @param assetForm    whether the MUL explicitly identifies the entity as its Battlefield Support Asset form
     *
     * @return the loaded entity, or {@code null} if it could not be found or loaded
     */
    private Entity getEntity(String chassis, @Nullable String model, @Nullable String unitFileUUID,
          boolean assetForm) {
        // The unit-file UUID is the primary lookup: it pins the exact saved unit file (and is the only way to resolve a
        // Battlefield Support Asset, which shares its name with its base unit). Old UUID-less MULs, and any UUID not in
        // this cache, fall through to the chassis/model name lookup below.
        if (!StringUtility.isNullOrBlank(unitFileUUID)) {
            MekSummary ms = MekSummaryCache.getInstance().getByUnitFileUUID(unitFileUUID);
            if (ms != null) {
                MekSummary namedSummary = chassis.isBlank() ? null : findSummaryByName(chassis, model, assetForm);
                if (!summaryMatchesEntityForm(ms, assetForm)) {
                    warning.append("Unit UUID ").append(unitFileUUID)
                          .append(" does not identify a Battlefield Support Asset.\n");
                } else if (nameIdentifiesOtherUnit(ms, namedSummary)) {
                    // Older custom unit files (such as MekHQ refits) could share their UUID with the design they were
                    // made from. When the saved name identifies a different unit than the UUID does, trust the name.
                    LOGGER.info("Unit UUID {} identifies {}, but the entry is named {}; loading it by name.",
                          unitFileUUID, ms.getName(), namedSummary.getName());
                } else {
                    try {
                        return new MekFileParser(ms.getSourceFile(), ms.getEntryName()).getEntity();
                    } catch (Exception ex) {
                        LOGGER.error("", ex);
                        warning.append("Unable to load unit by UUID ").append(unitFileUUID).append(": ")
                              .append(ex.getMessage()).append("\n");
                    }
                }
            } else {
                // Not in this cache (for example a different data version); the name lookup below usually still finds
                // the right unit, so this is diagnostic rather than user-facing information.
                LOGGER.debug("No unit with UUID {} in the cache; falling back to chassis/model lookup.", unitFileUUID);
            }
        }

        Entity newEntity = null;

        // First check for ejected MekWarriors, vee crews, escape pods and spacecraft
        // crews
        switch (chassis) {
            case EjectedCrew.VEE_EJECT_NAME, EjectedCrew.SPACE_EJECT_NAME -> {
                return new EjectedCrew();
            }
            case EjectedCrew.PILOT_EJECT_NAME, EjectedCrew.MW_EJECT_NAME -> {
                return new MekWarrior();
            }
            case EscapePods.POD_EJECT_NAME -> {
                return new EscapePods();
            }
        }

        // Did we find required attributes?
        if (chassis.isBlank()) {
            warning.append("Could not find chassis for Entity.\n");
        } else {
            // Try to find the entity.
            MekSummary ms = findSummaryByName(chassis, model, assetForm);
            // We should have found the mek.
            if (ms == null) {
                warning.append("Could not find Entity with chassis: ").append(chassis);
                if (!StringUtility.isNullOrBlank(model)) {
                    warning.append(", and model: ").append(model);
                }
                warning.append(".\n");
            } else {
                // Try to load the new mek.
                try {
                    newEntity = new MekFileParser(ms.getSourceFile(), ms.getEntryName()).getEntity();
                } catch (Exception ex) {
                    LOGGER.error("", ex);
                    warning.append("Unable to load mek: ")
                          .append(ms.getSourceFile()).append(": ")
                          .append(ms.getEntryName()).append(": ")
                          .append(ex.getMessage());
                }
            }
        }
        return newEntity;
    }

    static boolean summaryMatchesEntityForm(MekSummary summary, boolean assetForm) {
        return !assetForm || summary.isBattlefieldSupportAsset();
    }

    /**
     * Looks a unit up in the cache by chassis and model, trying the chassis alone, then chassis and model, then model
     * and chassis swapped.
     *
     * @param chassis   the unit chassis
     * @param model     the unit model, or {@code null}
     * @param assetForm whether to look in the Battlefield Support Asset name index
     *
     * @return the matching summary, or {@code null} if none was found
     *
     * @author Illiani
     * @since 0.51.01
     */
    private static @Nullable MekSummary findSummaryByName(String chassis, @Nullable String model, boolean assetForm) {
        StringBuilder key = new StringBuilder(chassis);
        MekSummary ms = assetForm ? MekSummaryCache.getInstance().getAsset(key.toString())
              : MekSummaryCache.getInstance().getMek(key.toString());
        if (!StringUtility.isNullOrBlank(model)) {
            key.append(" ").append(model);
            ms = assetForm ? MekSummaryCache.getInstance().getAsset(key.toString())
                  : MekSummaryCache.getInstance().getMek(key.toString());
            // That didn't work. Try swapping model and chassis.
            if (ms == null) {
                key = new StringBuilder(model);
                key.append(" ").append(chassis);
                ms = assetForm ? MekSummaryCache.getInstance().getAsset(key.toString())
                      : MekSummaryCache.getInstance().getMek(key.toString());
            }
        }
        return ms;
    }

    /**
     * Whether a MUL entry's chassis and model identify a different unit file than its unit-file UUID does. The UUID
     * normally wins, so a unit renamed since the MUL was written still loads; but when the saved name matches some
     * other unit file, the UUID is a stale or shared one (for example a custom refit that kept its source design's
     * UUID) and the named unit is the one the MUL meant.
     *
     * @param uuidSummary  the summary found by unit-file UUID
     * @param namedSummary the summary found by chassis and model, or {@code null} if the name matches nothing
     *
     * @return {@code true} if the name lookup found a different unit file than the UUID lookup
     *
     * @author Illiani
     * @since 0.51.01
     */
    static boolean nameIdentifiesOtherUnit(MekSummary uuidSummary, @Nullable MekSummary namedSummary) {
        // An asset shares its name with its base unit, so for an asset the name never outranks the UUID
        if ((namedSummary == null) || uuidSummary.isBattlefieldSupportAsset()) {
            return false;
        }
        return !Objects.equals(uuidSummary.getSourceFile(), namedSummary.getSourceFile())
              || !Objects.equals(uuidSummary.getEntryName(), namedSummary.getEntryName());
    }

    /**
     * An Entity tag can define numerous attributes for the <code>Entity</code>, check and set all the relevant
     * attributes.
     *
     * @param entity    The newly created Entity that we are setting state for
     * @param entityTag The Entity tag that defines the attributes
     */
    private void parseEntityAttributes(Entity entity, Element entityTag) {
        // commander
        boolean commander = Boolean.parseBoolean(entityTag.getAttribute(ATTR_COMMANDER));
        entity.setCommander(commander);

        // Battlefield Support Asset persistent damage: restore the current (damage-lowered) Destroy Check. Absence of
        // the attribute means undamaged (current stays equal to the as-constructed value from the .bfs).
        if (entity instanceof BattlefieldSupportAsset asset) {
            String destroyCheck = entityTag.getAttribute(ATTR_DESTROY_CHECK);
            if (!StringUtility.isNullOrBlank(destroyCheck)) {
                try {
                    int parsedDestroyCheck = Integer.parseInt(destroyCheck);
                    if ((parsedDestroyCheck < 0) || (parsedDestroyCheck > asset.getODestroyCheck())) {
                        warning.append("Invalid destroyCheck value: ").append(destroyCheck)
                              .append(" (expected 0..").append(asset.getODestroyCheck()).append(")\n");
                    } else {
                        asset.setDestroyCheck(parsedDestroyCheck);
                    }
                } catch (NumberFormatException e) {
                    warning.append("Invalid destroyCheck value: ").append(destroyCheck).append("\n");
                }
            }
        }

        // hidden
        try {
            boolean isHidden = Boolean.parseBoolean(entityTag.getAttribute(ATTR_HIDDEN));
            entity.setHidden(isHidden);
        } catch (Exception e) {
            entity.setHidden(false);
        }

        // deploy offboard
        try {
            boolean offBoard = Boolean.parseBoolean(entityTag.getAttribute(ATTR_OFFBOARD));
            if (offBoard) {
                int distance = Integer.parseInt(entityTag
                      .getAttribute(ATTR_OFFBOARD_DISTANCE));
                OffBoardDirection dir = OffBoardDirection.getDirection(Integer
                      .parseInt(entityTag.getAttribute(ATTR_OFFBOARD_DIRECTION)));
                entity.setOffBoard(distance, dir);
            }
        } catch (Exception ignored) {
        }

        // deployment round
        try {
            int deployRound = Integer.parseInt(entityTag.getAttribute(ATTR_DEPLOYMENT));
            entity.setDeployRound(deployRound);
        } catch (Exception e) {
            entity.setDeployRound(0);
        }

        // deployment zone
        try {
            int deployZone = Integer.parseInt(entityTag.getAttribute(ATTR_DEPLOYMENT_ZONE));
            entity.setStartingPos(deployZone);
        } catch (Exception e) {
            entity.setStartingPos(Board.START_NONE);
        }

        // deployment zone width
        try {
            int deployZoneWidth = Integer.parseInt(entityTag.getAttribute(ATTR_DEPLOYMENT_ZONE_WIDTH));
            entity.setStartingWidth(deployZoneWidth);
        } catch (Exception e) {
            entity.setStartingWidth(3);
        }

        // deployment zone offset
        try {
            int deployZoneOffset = Integer.parseInt(entityTag.getAttribute(ATTR_DEPLOYMENT_ZONE_OFFSET));
            entity.setStartingOffset(deployZoneOffset);
        } catch (Exception e) {
            entity.setStartingOffset(0);
        }

        // deployment zone Any
        try {
            int deployZoneAnyNWx = Integer.parseInt(entityTag.getAttribute(ATTR_DEPLOYMENT_ZONE_ANY_NWX));
            entity.setStartingAnyNWx(deployZoneAnyNWx);
        } catch (Exception e) {
            entity.setStartingAnyNWx(Entity.STARTING_ANY_NONE);
        }

        try {
            int deployZoneAnyNWy = Integer.parseInt(entityTag.getAttribute(ATTR_DEPLOYMENT_ZONE_ANY_NWY));
            entity.setStartingAnyNWy(deployZoneAnyNWy);
        } catch (Exception e) {
            entity.setStartingAnyNWy(Entity.STARTING_ANY_NONE);
        }

        try {
            int deployZoneAnySEx = Integer.parseInt(entityTag.getAttribute(ATTR_DEPLOYMENT_ZONE_ANY_SEX));
            entity.setStartingAnySEx(deployZoneAnySEx);
        } catch (Exception e) {
            entity.setStartingAnySEx(Entity.STARTING_ANY_NONE);
        }

        try {
            int deployZoneAnySEy = Integer.parseInt(entityTag.getAttribute(ATTR_DEPLOYMENT_ZONE_ANY_SEY));
            entity.setStartingAnySEy(deployZoneAnySEy);
        } catch (Exception e) {
            entity.setStartingAnySEy(Entity.STARTING_ANY_NONE);
        }

        // Was never deployed
        try {
            String neverDeployed = entityTag.getAttribute(ATTR_NEVER_DEPLOYED);
            boolean wasNeverDeployed = Boolean.parseBoolean(entityTag.getAttribute(ATTR_NEVER_DEPLOYED));
            if (neverDeployed.isBlank()) {
                // this will default to false above, but we want it to default to true
                wasNeverDeployed = true;
            }
            entity.setNeverDeployed(wasNeverDeployed);
        } catch (Exception ignored) {
            entity.setNeverDeployed(true);
        }

        entity.setRemovedByWind(Boolean.parseBoolean(entityTag.getAttribute(ATTR_REMOVED_BY_WIND)));
        if ((entity instanceof EjectedCrew crew) && entityTag.hasAttribute(ATTR_ORIGINAL_RIDE)) {
            crew.setOriginalRideExternalId(entityTag.getAttribute(ATTR_ORIGINAL_RIDE));
        }
        if (entity instanceof CombatVehicleEscapePod pod) {
            if (entityTag.hasAttribute(ATTR_CREW_INSIDE)) {
                pod.setCrewInside(Boolean.parseBoolean(entityTag.getAttribute(ATTR_CREW_INSIDE)));
            }
            if (entityTag.hasAttribute(ATTR_DAMAGE_TAKEN)) {
                int damage = MathUtility.parseInt(entityTag.getAttribute(ATTR_DAMAGE_TAKEN), -1);
                if (damage < 0) {
                    warning.append("Invalid escape pod damage.\n");
                } else {
                    pod.applyDamage(damage);
                }
            }
        }

        if (entity.isAero()) {
            String velString = entityTag.getAttribute(ATTR_VELOCITY);
            String altString = entityTag.getAttribute(ATTR_ALTITUDE);

            IAero a = (IAero) entity;
            if (!velString.isBlank()) {
                int velocity = MathUtility.parseInt(velString);
                a.setCurrentVelocity(velocity);
                a.setNextVelocity(velocity);
            }

            if (!altString.isBlank()) {
                int altitude = MathUtility.parseInt(altString);

                if (altitude <= 0) {
                    a.land();
                } else {
                    a.liftOff(altitude);
                }
            }
        }

        if (entity instanceof VTOL v) {
            String elevString = entityTag.getAttribute(ATTR_ELEVATION);

            if (!elevString.isBlank()) {
                int elevation = MathUtility.parseInt(elevString);
                v.setElevation(elevation);
            }
        }

        // Camo
        entity.getCamouflage().setCategory(entityTag.getAttribute(ATTR_CAMO_CATEGORY));
        entity.getCamouflage().setFilename(entityTag.getAttribute(ATTR_CAMO_FILENAME));

        try {
            String rotationString = entityTag.getAttribute(ATTR_CAMO_ROTATION);
            entity.getCamouflage().setRotationAngle(Integer.parseInt(rotationString));
            String scaleString = entityTag.getAttribute(ATTR_CAMO_SCALE);
            entity.getCamouflage().setScale(Integer.parseInt(scaleString));
        } catch (NumberFormatException ex) {
            entity.getCamouflage().setRotationAngle(0);
            entity.getCamouflage().resetScale();
        }

        // Battlefield Support Asset marker overlay (only written when non-default)
        String overlayStyleString = entityTag.getAttribute(ATTR_CAMO_OVERLAY_STYLE);
        if (!overlayStyleString.isBlank()) {
            try {
                entity.getCamouflage().setOverlayStyle(OverlayStyle.valueOf(overlayStyleString));
            } catch (IllegalArgumentException ignored) {
                // keep default
            }
        }
        String overlayDirectionString = entityTag.getAttribute(ATTR_CAMO_OVERLAY_DIRECTION);
        if (!overlayDirectionString.isBlank()) {
            try {
                entity.getCamouflage().setOverlayDirection(StripeDirection.valueOf(overlayDirectionString));
            } catch (IllegalArgumentException ignored) {
                // keep default
            }
        }
        String overlayColorString = entityTag.getAttribute(ATTR_CAMO_OVERLAY_COLOR);
        if (!overlayColorString.isBlank()) {
            try {
                entity.getCamouflage().setOverlayColor(new Color(Integer.parseInt(overlayColorString, 16)));
            } catch (NumberFormatException ignored) {
                // keep default
            }
        }

        // external id
        String extId = entityTag.getAttribute(ATTR_EXT_ID);
        if (extId.isBlank()) {
            extId = "-1";
        }
        entity.setExternalIdAsString(extId);

        // external id
        if (entity instanceof MekWarrior) {
            String pickUpId = entityTag.getAttribute(ATTR_PICKUP_ID);
            if (pickUpId.isBlank()) {
                pickUpId = "-1";
            }
            ((MekWarrior) entity).setPickedUpByExternalId(pickUpId);
        }

        // quirks
        String quirks = entityTag.getAttribute(ATTR_QUIRKS);
        if (!quirks.isBlank()) {
            StringTokenizer st = new StringTokenizer(quirks, "::");
            while (st.hasMoreTokens()) {
                String quirk = st.nextToken();
                String quirkName = Crew.parseAdvantageName(quirk);
                Object value = Crew.parseAdvantageValue(quirk);

                try {
                    entity.getQuirks().getOption(quirkName).setValue(value);
                } catch (Exception ignored) {
                    warning.append("Error restoring quirk: ").append(quirk).append(".\n");
                }
            }
        }

        // Setup for C3 Relinking
        String c3MasterIS = entityTag.getAttribute(ATTR_C3_MASTER_IS);
        if (!c3MasterIS.isBlank()) {
            entity.setC3MasterIsUUIDAsString(c3MasterIS);
        }
        String c3uuid = entityTag.getAttribute(ATTR_C3UUID);
        if (!c3uuid.isBlank()) {
            entity.setC3UUIDAsString(c3uuid);
        }
        // C3 Emergency Master state (TO:AUE p.110) survives mid-scenario saves
        entity.setC3EmergencyMasterActive(Boolean.parseBoolean(entityTag.getAttribute(ATTR_C3EM_ACTIVE)));
        String c3emTurns = entityTag.getAttribute(ATTR_C3EM_TURNS);
        if (!c3emTurns.isBlank()) {
            entity.setC3EmergencyMasterOperatingTurns(MathUtility.parseInt(c3emTurns, 0));
        }

        // Load some values for conventional infantry
        if (entity instanceof ConvInfantry inf) {
            // The kit is restored first. Only its effects (encumbering, space suit, and so on) are saved as separate
            // attributes, so without the kit itself a platoon in a snow suit or heat suit comes back unprotected and
            // is doomed in extreme temperatures. Setting it here lets the explicit attributes below still apply.
            String infantryArmorKitName = entityTag.getAttribute(ATTR_INF_ARMOR_KIT);
            if (!infantryArmorKitName.isBlank()) {
                EquipmentType infantryArmorKit = EquipmentType.get(infantryArmorKitName);
                if (infantryArmorKit == null) {
                    LOGGER.warn("Unknown infantry armor kit '{}' for {}", infantryArmorKitName, entity.getShortName());
                } else {
                    inf.setArmorKit(infantryArmorKit);
                }
            }

            String armorName = entityTag.getAttribute(ATTR_ARMOR_NAME);
            inf.setCustomArmorName(armorName);

            String armorDiv = entityTag.getAttribute(ATTR_ARMOR_DIVISOR);
            if (!armorDiv.isBlank()) {
                inf.setCustomArmorDamageDivisor(Double.parseDouble(armorDiv));
            }

            if (!entityTag.getAttribute(ATTR_ARMOR_ENC).isBlank()) {
                inf.setArmorEncumbering(true);
            }

            if (!entityTag.getAttribute(ATTR_SPACESUIT).isBlank()) {
                inf.setSpaceSuit(true);
            }

            if (!entityTag.getAttribute(ATTR_DEST_ARMOR).isBlank()) {
                inf.setDEST(true);
            }

            if (!entityTag.getAttribute(ATTR_SNEAK_CAMO).isBlank()) {
                inf.setSneakCamo(true);
            }

            if (!entityTag.getAttribute(ATTR_SNEAK_IR).isBlank()) {
                inf.setSneakIR(true);
            }

            if (!entityTag.getAttribute(ATTR_SNEAK_ECM).isBlank()) {
                inf.setSneakECM(true);
            }

            String infSpec = entityTag.getAttribute(ATTR_INF_SPEC);
            if (!infSpec.isBlank()) {
                inf.setSpecializations(Integer.parseInt(infSpec));
            }

            // Without the attribute, the platoon keeps the default from its unit file: Inferno when the file names a
            // withdrawn Inferno SRM launcher, standard otherwise.
            String srmMunition = entityTag.getAttribute(ATTR_SRM_MUNITION);
            if (!srmMunition.isBlank()) {
                inf.setInfernoSrmsDeclared(srmMunition.equalsIgnoreCase(VALUE_SRM_MUNITION_INFERNO));
            }

            // Disposable Weapon (TO:AuE p.116, Corrected Sixth Printing): the design's weapons are re-derived from the
            // cache, but the disposable is not part of that, so restore it (and whether it was already fired) from the
            // saved attributes. A platoon carries at most one Disposable Weapon - equipDisposableWeapon() replaces any
            // existing disposable mount - so the single mount found below is the one just equipped.
            String disposableName = entityTag.getAttribute(ATTR_DISPOSABLE_WEAPON);
            if (!disposableName.isBlank() && (EquipmentType.get(disposableName) instanceof InfantryWeapon disposable)) {
                inf.equipDisposableWeapon(disposable);
                if (!entityTag.getAttribute(ATTR_DISPOSABLE_WEAPON_FIRED).isBlank()) {
                    inf.getWeaponList()
                          .stream()
                          .filter(WeaponMounted::isDisposableWeapon)
                          .findFirst()
                          .ifPresent(weaponMounted -> weaponMounted.setFired(true));
                }
            }

            String infSquadNum = entityTag.getAttribute(ATTR_INF_SQUAD_NUM);
            if (!infSquadNum.isBlank()) {
                inf.setSquadCount(Integer.parseInt(infSquadNum));
                inf.autoSetInternal();
            }
        }
    }

    /**
     * Convenience function that calls <code>parsePilot</code> with a null Entity.
     *
     * @param node    The Pilot tag to create a <code>Crew</code> from
     * @param options The options to parse the crew based on
     */
    private void parsePilot(final Element node, final @Nullable GameOptions options) {
        parsePilot(node, options, null);
    }

    /**
     * Given a pilot tag, read the attributes and create a new <code>Crew</code> instance. If a non-null
     * <code>Entity</code> is passed, the new crew will be set as the crew for the given
     * <code>Entity</code>.
     *
     * @param pilotNode The Pilot tag to create a <code>Crew</code> from
     * @param options   The options to parse the crew based on
     * @param entity    If non-null, the new <code>Crew</code> will be set as the crew of this <code>Entity</code>
     */
    private void parsePilot(final Element pilotNode, final @Nullable GameOptions options,
          final Entity entity) {
        Map<String, String> attributes = new HashMap<>();
        for (int i = 0; i < pilotNode.getAttributes().getLength(); i++) {
            final Node node = pilotNode.getAttributes().item(i);
            attributes.put(node.getNodeName(), node.getTextContent());
        }

        Crew crew;
        if (entity != null) {
            crew = new Crew(entity.getCrew().getCrewType());
        } else {
            crew = new Crew(CrewType.SINGLE);
        }
        // As in parseCrew, restore saved hits before setting the ejected flag, which prevents further hits.
        setPilotAttributes(options, crew, 0, attributes);
        setCrewAttributes(options, entity, crew, attributes);
        // LAMs have a second set of gunnery and piloting stats, so we create a dummy
        // crew
        // and parse a copy of the attributes with the aero stats altered to their
        // non-aero keys,
        // then copy the results into the aero skills of the LAMPilot.
        if (entity instanceof LandAirMek) {
            crew = LAMPilot.convertToLAMPilot((LandAirMek) entity, crew);
            Crew aeroCrew = new Crew(CrewType.SINGLE);
            Map<String, String> aeroAttributes = new HashMap<>(attributes);
            for (String key : attributes.keySet()) {
                if (key.contains("Aero")) {
                    aeroAttributes.put(key.replace("Aero", ""), attributes.get(key));
                }
            }
            setPilotAttributes(options, aeroCrew, 0, aeroAttributes);
            ((LAMPilot) crew).setGunneryAero(aeroCrew.getGunnery());
            ((LAMPilot) crew).setGunneryAeroM(aeroCrew.getGunneryM());
            ((LAMPilot) crew).setGunneryAeroB(aeroCrew.getGunneryB());
            ((LAMPilot) crew).setGunneryAeroL(aeroCrew.getGunneryL());
            ((LAMPilot) crew).setPilotingAero(aeroCrew.getPiloting());
            // convertToLAMPilot copies the Mek aptitudes to Aero, which is what we want for files written before the
            // Aero aptitudes were saved separately
            if (attributes.containsKey(ATTR_NATURAL_APTITUDE_GUNNERY_AERO)) {
                ((LAMPilot) crew).setHasNaturalAptitudeGunneryAero(
                      parseBooleanAttribute(attributes, ATTR_NATURAL_APTITUDE_GUNNERY_AERO));
            }
            if (attributes.containsKey(ATTR_NATURAL_APTITUDE_PILOTING_AERO)) {
                ((LAMPilot) crew).setHasNaturalAptitudePilotingAero(
                      parseBooleanAttribute(attributes, ATTR_NATURAL_APTITUDE_PILOTING_AERO));
            }
            entity.setCrew(crew);
        }
        pilots.add(crew);
    }

    /**
     * Convenience function that calls <code>parseCrew</code> with a null Entity.
     *
     * @param node    The crew tag to create a <code>Crew</code> from
     * @param options The game options to create the crew with
     */
    private void parseCrew(final Element node, final @Nullable GameOptions options) {
        parseCrew(node, options, null);
    }

    /**
     * Used for multi-crew cockpits. Given a tag, read the attributes and create a new <code>Crew</code> instance. If a
     * non-null
     * <code>Entity</code> is passed, the new crew will be set as the crew for the
     * given
     * <code>Entity</code>.
     *
     * @param options  The <code>GameOptions</code> set when loading this crew
     * @param crewNode The crew tag to create a <code>Crew</code> from
     * @param entity   If non-null, the new <code>Crew</code> will be set as the crew of this Entity
     */
    private void parseCrew(final Element crewNode, final @Nullable GameOptions options,
          final @Nullable Entity entity) {
        final Map<String, String> crewAttr = new HashMap<>();
        for (int i = 0; i < crewNode.getAttributes().getLength(); i++) {
            final Node node = crewNode.getAttributes().item(i);
            crewAttr.put(node.getNodeName(), node.getTextContent());
        }
        // Do not assign crew attributes until after individual crew members have been
        // processed because
        // we cannot assign hits to ejected crew.

        Crew crew;
        CrewType crewType = null;
        if (crewAttr.containsKey(ATTR_CREW_TYPE)) {
            for (CrewType ct : CrewType.values()) {
                if (ct.toString().equalsIgnoreCase(crewAttr.get(ATTR_CREW_TYPE))) {
                    crewType = ct;
                    break;
                }
            }
        }
        crew = new Crew(Objects.requireNonNullElse(crewType, CrewType.SINGLE));
        pilots.add(crew);
        for (int i = 0; i < crew.getSlotCount(); i++) {
            crew.setMissing(true, i);
        }

        for (int n = 0; n < crewNode.getChildNodes().getLength(); n++) {
            final Node pilotNode = crewNode.getChildNodes().item(n);
            if (pilotNode.getNodeName().equalsIgnoreCase(ELE_CREWMEMBER)) {
                final Map<String, String> pilotAttr = new HashMap<>(crewAttr);
                for (int i = 0; i < pilotNode.getAttributes().getLength(); i++) {
                    final Node node = pilotNode.getAttributes().item(i);
                    pilotAttr.put(node.getNodeName(), node.getTextContent());
                }
                int slot = -1;
                if (pilotAttr.containsKey(ATTR_SLOT) && !pilotAttr.get(ATTR_SLOT).isBlank()) {
                    try {
                        slot = Integer.parseInt(pilotAttr.get(ATTR_SLOT));
                    } catch (NumberFormatException ex) {
                        warning.append("Illegal crew slot index: ").append(pilotAttr.get(ATTR_SLOT));
                    }
                }
                if (slot < 0 && slot >= crew.getSlotCount()) {
                    warning.append("Illegal crew slot index for ").append(crewType)
                          .append(" cockpit: ").append(slot);
                } else {
                    crew.setMissing(false, slot);
                    setPilotAttributes(options, crew, slot, pilotAttr);
                }
            }
        }
        setCrewAttributes(options, entity, crew, crewAttr);
    }

    /**
     * @return {@code true} if the attribute is present and set to {@code true}
     *
     * @author Illiani
     * @since 0.51.01
     */
    private static boolean parseBooleanAttribute(final Map<String, String> attributes, final String key) {
        return attributes.containsKey(key) && Boolean.parseBoolean(attributes.get(key));
    }

    /**
     * Reads a crew member's Natural Aptitudes. Absent attributes are left alone rather than cleared, so a legacy SPA
     * converted by {@link #convertLegacyNaturalAptitudes(Crew, Map)} isn't undone regardless of which runs first.
     *
     * @author Illiani
     * @since 0.51.01
     */
    private static void setNaturalAptitudeAttributes(final Crew crew, final int slot,
          final Map<String, String> attributes) {
        if (attributes.containsKey(ATTR_NATURAL_APTITUDE_GUNNERY)) {
            crew.setHasNaturalAptitudeGunnery(parseBooleanAttribute(attributes, ATTR_NATURAL_APTITUDE_GUNNERY), slot);
        }
        if (attributes.containsKey(ATTR_NATURAL_APTITUDE_ARTILLERY)) {
            crew.setHasNaturalAptitudeArtillery(parseBooleanAttribute(attributes, ATTR_NATURAL_APTITUDE_ARTILLERY),
                  slot);
        }
        if (attributes.containsKey(ATTR_NATURAL_APTITUDE_PILOTING)) {
            crew.setHasNaturalAptitudePiloting(parseBooleanAttribute(attributes, ATTR_NATURAL_APTITUDE_PILOTING),
                  slot);
        }
        if (attributes.containsKey(ATTR_NATURAL_APTITUDE_SMALL_ARMS)) {
            crew.setHasNaturalAptitudeSmallArms(parseBooleanAttribute(attributes, ATTR_NATURAL_APTITUDE_SMALL_ARMS),
                  slot);
        }
    }

    /**
     * @return {@code true} if the advantage name is one of the retired Natural Aptitude SPAs
     *
     * @author Illiani
     * @since 0.51.01
     */
    private static boolean isLegacyNaturalAptitude(final String advantageName) {
        return LEGACY_NATURAL_APTITUDE_GUNNERY.equals(advantageName)
              || LEGACY_NATURAL_APTITUDE_PILOTING.equals(advantageName);
    }

    /**
     * Natural Aptitude used to be a pair of SPAs. Files written before it became a property of the crew's skills
     * store it in the advantages list instead; convert those into the new crew flags. The old Gunnery SPA applied to
     * every gunnery roll, including artillery, so it grants both the Gunnery and Artillery aptitudes. SPAs were held
     * by the crew as a whole, so every crew member receives the aptitude.
     *
     * <p>This is done regardless of whether pilot advantages are enabled, as Natural Aptitude is no longer an
     * SPA.</p>
     *
     * @author Illiani
     * @since 0.51.01
     */
    private static void convertLegacyNaturalAptitudes(final Crew crew, final Map<String, String> attributes) {
        if (!attributes.containsKey(ATTR_ADVANTAGES) || attributes.get(ATTR_ADVANTAGES).isBlank()) {
            return;
        }

        StringTokenizer st = new StringTokenizer(attributes.get(ATTR_ADVANTAGES), "::");
        while (st.hasMoreTokens()) {
            String advantageName = Crew.parseAdvantageName(st.nextToken());
            for (int slot = 0; slot < crew.getSlotCount(); slot++) {
                if (LEGACY_NATURAL_APTITUDE_GUNNERY.equals(advantageName)) {
                    crew.setHasNaturalAptitudeGunnery(true, slot);
                    crew.setHasNaturalAptitudeArtillery(true, slot);
                } else if (LEGACY_NATURAL_APTITUDE_PILOTING.equals(advantageName)) {
                    crew.setHasNaturalAptitudePiloting(true, slot);
                }
            }
        }
    }

    /**
     * Helper method that sets field values for the crew as a whole, either from a
     * <pilot> element
     * (single/collective crews) or a <crew> element (multi-crew cockpits). If an
     * <code>Entity</code>
     * is provided, the crew will be assigned to it.
     *
     * @param options    The <code>GameOptions</code> set when loading this crew
     * @param entity     The <code>Entity</code> for this crew (or null if the crew has abandoned the unit).
     * @param crew       The crew to set fields for.
     * @param attributes Attribute values of the <code>pilot</code> or
     *                   <code>crew</code>
     *                   element mapped to the attribute name.
     */
    private void setCrewAttributes(final @Nullable GameOptions options, final Entity entity,
          final Crew crew, final Map<String, String> attributes) {
        // init bonus
        int initBVal = 0;
        if ((attributes.containsKey(ATTR_INIT_B)) && !attributes.get(ATTR_INIT_B).isBlank()) {
            try {
                initBVal = Integer.parseInt(attributes.get(ATTR_INIT_B));
            } catch (NumberFormatException ignored) {

            }
        }
        int commandBVal = 0;
        if ((attributes.containsKey(ATTR_COMMAND_B)) && !attributes.get(ATTR_COMMAND_B).isBlank()) {
            try {
                commandBVal = Integer.parseInt(attributes.get(ATTR_COMMAND_B));
            } catch (NumberFormatException ignored) {

            }
        }

        if (attributes.containsKey(ATTR_SIZE)) {
            if (!attributes.get(ATTR_SIZE).isBlank()) {
                int crewSize = 1;
                try {
                    crewSize = Integer.parseInt(attributes.get(ATTR_SIZE));
                } catch (NumberFormatException ignored) {

                }
                crew.setSize(crewSize);
            } else if (entity != null) {
                crew.setSize(Compute.getFullCrewSize(entity));
                // Reset the currentSize equal to the max size
                crew.setCurrentSize(Compute.getFullCrewSize(entity));
            }
        }

        if (attributes.containsKey(ATTR_CURRENT_SIZE)) {
            if (!attributes.get(ATTR_CURRENT_SIZE).isBlank()) {
                int crewCurrentSize = 1;
                try {
                    crewCurrentSize = Integer.parseInt(attributes.get(ATTR_CURRENT_SIZE));
                } catch (NumberFormatException ignored) {

                }
                crew.setCurrentSize(crewCurrentSize);
            } else if (entity != null) {
                // Reset the currentSize equal to the max size
                crew.setCurrentSize(Compute.getFullCrewSize(entity));
            }
        }

        crew.setInitBonus(initBVal);
        crew.setCommandBonus(commandBVal);

        convertLegacyNaturalAptitudes(crew, attributes);

        if ((options != null) && options.booleanOption(OptionsConstants.RPG_PILOT_ADVANTAGES)
              && attributes.containsKey(ATTR_ADVANTAGES) && !attributes.get(ATTR_ADVANTAGES).isBlank()) {
            StringTokenizer st = new StringTokenizer(attributes.get(ATTR_ADVANTAGES), "::");
            while (st.hasMoreTokens()) {
                String adv = st.nextToken();
                String advName = Crew.parseAdvantageName(adv);
                Object value = Crew.parseAdvantageValue(adv);

                if (isLegacyNaturalAptitude(advName)) {
                    // Handled by convertLegacyNaturalAptitudes
                    continue;
                }

                try {
                    crew.getOptions().getOption(advName).setValue(value);
                } catch (Exception e) {
                    warning.append("Error restoring advantage: ").append(adv).append(".\n");
                }
            }

        }

        if ((options != null) && options.booleanOption(OptionsConstants.EDGE)
              && attributes.containsKey(ATTR_EDGE) && !attributes.get(ATTR_EDGE).isBlank()) {
            StringTokenizer st = new StringTokenizer(attributes.get(ATTR_EDGE), "::");
            while (st.hasMoreTokens()) {
                String edg = st.nextToken();
                String edgeName = Crew.parseAdvantageName(edg);
                Object value = Crew.parseAdvantageValue(edg);

                try {
                    crew.getOptions().getOption(edgeName).setValue(value);
                } catch (Exception e) {
                    warning.append("Error restoring edge: ").append(edg).append(".\n");
                }
            }
        }

        boolean implantsAllowed = NeuralInterfaceMode.from(options).allowsImplants();
        if (implantsAllowed && attributes.containsKey(ATTR_IMPLANTS) && !attributes.get(ATTR_IMPLANTS).isBlank()) {
            StringTokenizer st = new StringTokenizer(attributes.get(ATTR_IMPLANTS), "::");
            while (st.hasMoreTokens()) {
                String implant = st.nextToken();
                String implantName = Crew.parseAdvantageName(implant);
                Object value = Crew.parseAdvantageValue(implant);

                try {
                    crew.getOptions().getOption(implantName).setValue(value);
                } catch (Exception e) {
                    warning.append("Error restoring implants: ").append(implant).append(".\n");
                }
            }
        }

        // EI Implants are loaded unconditionally - they require EI Interface equipment which is
        // the primary gatekeeper, not a game option (EI is official Clan tech from IO p.69)
        if (attributes.containsKey(ATTR_EI_IMPLANTS) && !attributes.get(ATTR_EI_IMPLANTS).isBlank()) {
            StringTokenizer st = new StringTokenizer(attributes.get(ATTR_EI_IMPLANTS), "::");
            while (st.hasMoreTokens()) {
                String eiImplant = st.nextToken();
                String eiImplantName = Crew.parseAdvantageName(eiImplant);
                Object value = Crew.parseAdvantageValue(eiImplant);

                try {
                    crew.getOptions().getOption(eiImplantName).setValue(value);
                } catch (Exception e) {
                    warning.append("Error restoring EI implant: ").append(eiImplant).append(".\n");
                }
            }
        }

        if (attributes.containsKey(ATTR_EJECTED) && !attributes.get(ATTR_EJECTED).isBlank()) {
            crew.setEjected(Boolean.parseBoolean(attributes.get(ATTR_EJECTED)));
        }

        if (entity != null) {
            // Set the crew for this entity.
            entity.setCrew(crew);

            if (entity instanceof Mek mek) {
                if (attributes.containsKey(ATTR_AUTO_EJECT) && !attributes.get(ATTR_AUTO_EJECT).isBlank()) {
                    mek.setAutoEject(Boolean.parseBoolean(attributes.get(ATTR_AUTO_EJECT)));
                }

                if (attributes.containsKey(ATTR_COND_EJECT_AMMO) && !attributes.get(ATTR_COND_EJECT_AMMO).isBlank()) {
                    mek.setCondEjectAmmo(Boolean.parseBoolean(attributes.get(ATTR_COND_EJECT_AMMO)));
                }

                if (attributes.containsKey(ATTR_COND_EJECT_ENGINE) && !attributes.get(ATTR_COND_EJECT_ENGINE)
                      .isBlank()) {
                    mek.setCondEjectEngine(Boolean.parseBoolean(attributes.get(ATTR_COND_EJECT_ENGINE)));
                }

                if (attributes.containsKey(ATTR_COND_EJECT_CT_DEST) && !attributes.get(ATTR_COND_EJECT_CT_DEST)
                      .isBlank()) {
                    mek.setCondEjectCTDest(Boolean.parseBoolean(attributes.get(ATTR_COND_EJECT_CT_DEST)));
                }

                if (attributes.containsKey(ATTR_COND_EJECT_HEAD_SHOT) && !attributes.get(ATTR_COND_EJECT_HEAD_SHOT)
                      .isBlank()) {
                    mek.setCondEjectHeadshot(Boolean.parseBoolean(attributes.get(ATTR_COND_EJECT_HEAD_SHOT)));
                }

                if (attributes.containsKey(ATTR_DIC_DISABLED) && !attributes.get(ATTR_DIC_DISABLED).isBlank()) {
                    mek.setDICDisabled(Boolean.parseBoolean(attributes.get(ATTR_DIC_DISABLED)));
                }
            }

            // If pilot has EI Implant, ensure entity has EI Interface equipment (IO p.69)
            // This handles MUL files where the pilot was configured with EI Implant
            if (crew.getOptions().booleanOption(OptionsConstants.MD_EI_IMPLANT) && !entity.hasEiCockpit()) {
                // Only add EI Interface for Meks and BA with Clan or Mixed tech (per IO p.69)
                // ProtoMeks already have EI Interface added in BLKProtoMekFile
                boolean canHaveEI = (entity.isMek() || entity.isBattleArmor())
                      && (entity.isClan() || entity.isMixedTech());
                if (canHaveEI) {
                    try {
                        EquipmentType eiType = EquipmentType.get("EIInterface");
                        if (eiType != null) {
                            entity.addEquipment(eiType, Entity.LOC_NONE);
                        }
                    } catch (LocationFullException e) {
                        // Should not happen for 0-slot equipment
                        warning.append("Could not add EI Interface equipment.\n");
                    }
                }
            }

            // Restore EI Interface equipment mode (skip for ProtoMeks - they're always on per IO:AE p.69)
            if (!entity.isProtoMek() && attributes.containsKey(ATTR_EI_MODE)
                  && !attributes.get(ATTR_EI_MODE).isBlank()) {
                String eiModeName = attributes.get(ATTR_EI_MODE);
                for (Mounted<?> m : entity.getMisc()) {
                    if (m.getType().hasFlag(MiscType.F_EI_INTERFACE)) {
                        // Find the mode index that matches the saved mode name
                        for (int i = 0; i < m.getType().getModesCount(); i++) {
                            if (m.getType().getMode(i).getName().equals(eiModeName)) {
                                m.setMode(i);
                                break;
                            }
                        }
                        break;
                    }
                }
            }

            // Parse prosthetic enhancement data for infantry (IO p.84)
            if (entity instanceof ConvInfantry infantry) {
                if (attributes.containsKey(ATTR_PROSTHETIC_ENHANCEMENT_1)
                      && !attributes.get(ATTR_PROSTHETIC_ENHANCEMENT_1).isBlank()) {
                    ProstheticEnhancementType enhancement = ProstheticEnhancementType.parseFromString(
                          attributes.get(ATTR_PROSTHETIC_ENHANCEMENT_1));
                    if (enhancement != null) {
                        infantry.setProstheticEnhancement1(enhancement);
                        if (attributes.containsKey(ATTR_PROSTHETIC_ENHANCEMENT_1_COUNT)) {
                            infantry.setProstheticEnhancement1Count(
                                  MathUtility.parseInt(attributes.get(ATTR_PROSTHETIC_ENHANCEMENT_1_COUNT), 1));
                        }
                    }
                }
                if (attributes.containsKey(ATTR_PROSTHETIC_ENHANCEMENT_2)
                      && !attributes.get(ATTR_PROSTHETIC_ENHANCEMENT_2).isBlank()) {
                    ProstheticEnhancementType enhancement = ProstheticEnhancementType.parseFromString(
                          attributes.get(ATTR_PROSTHETIC_ENHANCEMENT_2));
                    if (enhancement != null) {
                        infantry.setProstheticEnhancement2(enhancement);
                        if (attributes.containsKey(ATTR_PROSTHETIC_ENHANCEMENT_2_COUNT)) {
                            infantry.setProstheticEnhancement2Count(
                                  MathUtility.parseInt(attributes.get(ATTR_PROSTHETIC_ENHANCEMENT_2_COUNT), 1));
                        }
                    }
                }
            }
        }
    }

    /**
     * Reads a crew member's Small Arms skill, if the file carries one. A missing or blank attribute leaves the
     * skill unset, so the crew member fires on foot with their gunnery; a value outside the skill range is reported
     * and ignored rather than trusted.
     *
     * @param crew       the crew being filled in
     * @param slot       the crew slot these attributes belong to
     * @param attributes the attributes read for that slot
     */
    private void setSmallArmsAttribute(final Crew crew, final int slot, final Map<String, String> attributes) {
        if (!attributes.containsKey(ATTR_SMALL_ARMS) || attributes.get(ATTR_SMALL_ARMS).isBlank()) {
            return;
        }
        int smallArmsValue;
        try {
            smallArmsValue = Integer.parseInt(attributes.get(ATTR_SMALL_ARMS));
        } catch (NumberFormatException ignored) {
            warning.append("Found invalid small arms value: ").append(attributes.get(ATTR_SMALL_ARMS)).append(".\n");
            return;
        }
        if ((smallArmsValue < 0) || (smallArmsValue > Crew.MAX_SKILL)) {
            warning.append("Found invalid small arms value: ").append(attributes.get(ATTR_SMALL_ARMS)).append(".\n");
            return;
        }
        crew.setSmallArms(smallArmsValue, slot);
    }

    /**
     * Parses a crew skill attribute. A skill outside 0 to {@link Crew#MAX_SKILL} is clamped into that range rather than
     * rejected, so that one out-of-range skill doesn't discard the rest of the crew's details (name, skills, etc.).
     *
     * @param rawValue      the attribute value as written in the file
     * @param attributeName the attribute name, used in the warning message
     *
     * @return the clamped skill value, or {@code null} if the value isn't a number
     *
     * @author Illiani
     * @since 0.51.01
     */
    private @Nullable Integer parseCrewSkill(final String rawValue, final String attributeName) {
        final int skillValue;
        try {
            skillValue = Integer.parseInt(rawValue);
        } catch (NumberFormatException ignored) {
            warning.append("Found invalid ").append(attributeName).append(" value: ").append(rawValue).append(".\n");
            return null;
        }

        if ((skillValue < 0) || (skillValue > Crew.MAX_SKILL)) {
            warning.append("Found out of range ").append(attributeName).append(" value: ").append(rawValue)
                  .append(", clamping it to the valid range.\n");
            return Math.clamp(skillValue, 0, Crew.MAX_SKILL);
        }

        return skillValue;
    }

    /**
     * Helper method that parses attributes common to both single/collective crews and individual slots of a unit with a
     * multi-crew cockpit.
     *
     * @param crew       The crew object for set values for
     * @param slot       The slot of the crew object that corresponds to these attributes.
     * @param attributes A map of attribute values keyed to the attribute names.
     */
    private void setPilotAttributes(final @Nullable GameOptions options, final Crew crew,
          final int slot, final Map<String, String> attributes) {
        final boolean hasGun = attributes.containsKey(ATTR_GUNNERY) && !attributes.get(ATTR_GUNNERY).isBlank();
        final boolean hasRpgGun = attributes.containsKey(ATTR_GUNNERY_L) && !attributes.get(ATTR_GUNNERY_L).isBlank()
              && attributes.containsKey(ATTR_GUNNERY_M) && !attributes.get(ATTR_GUNNERY_M).isBlank()
              && attributes.containsKey(ATTR_GUNNERY_B) && !attributes.get(ATTR_GUNNERY_B).isBlank();

        // Did we find required attributes?
        if (!hasGun && !hasRpgGun) {
            warning.append("Could not find gunnery for pilot.\n");
        } else if (!attributes.containsKey(ATTR_PILOTING) || attributes.get(ATTR_PILOTING).isBlank()) {
            warning.append("Could not find piloting for pilot.\n");
        } else {
            // Try to get a good gunnery value.
            int gunVal = -1;
            if (hasGun) {
                Integer parsedGunnery = parseCrewSkill(attributes.get(ATTR_GUNNERY), ATTR_GUNNERY);
                if (parsedGunnery == null) {
                    return;
                }
                gunVal = parsedGunnery;
            }

            // get RPG skills
            int gunneryLVal = -1;
            int gunneryMVal = -1;
            int gunneryBVal = -1;
            if (hasRpgGun) {
                Integer parsedGunneryL = parseCrewSkill(attributes.get(ATTR_GUNNERY_L), ATTR_GUNNERY_L);
                Integer parsedGunneryM = parseCrewSkill(attributes.get(ATTR_GUNNERY_M), ATTR_GUNNERY_M);
                Integer parsedGunneryB = parseCrewSkill(attributes.get(ATTR_GUNNERY_B), ATTR_GUNNERY_B);
                if ((parsedGunneryL == null) || (parsedGunneryM == null) || (parsedGunneryB == null)) {
                    return;
                }
                gunneryLVal = parsedGunneryL;
                gunneryMVal = parsedGunneryM;
                gunneryBVal = parsedGunneryB;
            }

            if (!hasGun) {
                gunVal = (int) Math.floor((gunneryLVal + gunneryMVal + gunneryBVal) / 3.0);
            } else if (!hasRpgGun) {
                gunneryLVal = gunVal;
                gunneryMVal = gunVal;
                gunneryBVal = gunVal;
            }

            // Try to get a good piloting value.
            Integer parsedPiloting = parseCrewSkill(attributes.get(ATTR_PILOTING), ATTR_PILOTING);
            if (parsedPiloting == null) {
                return;
            }
            int pilotVal = parsedPiloting;

            // toughness
            int toughVal = 0;
            if ((options != null) && options.booleanOption(OptionsConstants.RPG_TOUGHNESS)
                  && (attributes.containsKey(ATTR_TOUGH)) && !attributes.get(ATTR_TOUGH).isBlank()) {
                try {
                    toughVal = Integer.parseInt(attributes.get(ATTR_TOUGH));
                } catch (NumberFormatException ignored) {

                }
            }

            // fatigue
            int fatigueVal = 0;

            if ((options != null) && options.booleanOption(OptionsConstants.ADVANCED_TAC_OPS_FATIGUE)
                  && (attributes.containsKey(ATTR_FATIGUE)) && !attributes.get(ATTR_FATIGUE).isBlank()) {
                try {
                    fatigueVal = Integer.parseInt(attributes.get(ATTR_FATIGUE));
                } catch (NumberFormatException ignored) {
                }
            }

            int artVal = gunVal;
            if ((options != null) && options.booleanOption(OptionsConstants.RPG_ARTILLERY_SKILL)
                  && (attributes.containsKey(ATTR_ARTILLERY)) && !attributes.get(ATTR_ARTILLERY).isBlank()) {
                Integer parsedArtillery = parseCrewSkill(attributes.get(ATTR_ARTILLERY), ATTR_ARTILLERY);
                if (parsedArtillery != null) {
                    artVal = parsedArtillery;
                }
            }

            crew.setGunnery(gunVal, slot);
            crew.setGunneryL(gunneryLVal, slot);
            crew.setGunneryM(gunneryMVal, slot);
            crew.setGunneryB(gunneryBVal, slot);
            crew.setArtillery(artVal, slot);
            crew.setPiloting(pilotVal, slot);
            crew.setToughness(toughVal, slot);
            crew.setCrewFatigue(fatigueVal, slot);
            setNaturalAptitudeAttributes(crew, slot, attributes);

            if ((attributes.containsKey(ATTR_NAME)) && !attributes.get(ATTR_NAME).isBlank()) {
                crew.setName(attributes.get(ATTR_NAME), slot);
            } else {
                crew.setName(RandomNameGenerator.UNNAMED_FULL_NAME, slot);
            }

            if ((attributes.containsKey(ATTR_NICK)) && !attributes.get(ATTR_NICK).isBlank()) {
                crew.setNickname(attributes.get(ATTR_NICK), slot);
            }

            if ((attributes.containsKey(ATTR_GENDER)) && !attributes.get(ATTR_GENDER).isBlank()) {
                crew.setGender(Gender.parseFromString(attributes.get(ATTR_GENDER)), slot);
            }

            if ((attributes.containsKey(ATTR_CLAN_PILOT)) && !attributes.get(ATTR_CLAN_PILOT).isBlank()) {
                crew.setClanPilot(Boolean.parseBoolean(attributes.get(ATTR_CLAN_PILOT)), slot);
            }

            // This is the seam MekHQ hands personal equipment across on: a campaign issues a kit to a person,
            // writes its name here, and MegaMek reads it back when the battle starts. An older file simply has no
            // attribute and the crew member goes without.
            if ((attributes.containsKey(ATTR_ARMOR_KIT)) && !attributes.get(ATTR_ARMOR_KIT).isBlank()) {
                crew.setArmorKitName(attributes.get(ATTR_ARMOR_KIT), slot);
            }

            // The sidearm and the Small Arms skill cross on the same seam. A blank or absent attribute leaves the
            // crew member unarmed and firing with their gunnery on foot, which is what every older file means.
            if ((attributes.containsKey(ATTR_SIDEARM)) && !attributes.get(ATTR_SIDEARM).isBlank()) {
                crew.setSidearmName(attributes.get(ATTR_SIDEARM), slot);
            }
            setSmallArmsAttribute(crew, slot, attributes);

            if ((attributes.containsKey(ATTR_CAT_PORTRAIT)) && !attributes.get(ATTR_CAT_PORTRAIT).isBlank()) {
                crew.getPortrait(slot).setCategory(attributes.get(ATTR_CAT_PORTRAIT));
            }

            if ((attributes.containsKey(ATTR_FILE_PORTRAIT)) && !attributes.get(ATTR_FILE_PORTRAIT).isBlank()) {
                crew.getPortrait(slot).setFilename(attributes.get(ATTR_FILE_PORTRAIT));
            }

            // Was the crew wounded?
            if (attributes.containsKey(ATTR_HITS) && !attributes.get(ATTR_HITS).isBlank()) {
                // Try to get a good hits value.
                int hitVal = -1;
                try {
                    hitVal = Integer.parseInt(attributes.get(ATTR_HITS));
                } catch (NumberFormatException ignored) {

                }

                if (attributes.get(ATTR_HITS).equals(VALUE_DEAD)) {
                    crew.setDead(true, slot);
                    warning.append(crew.getNameAndRole(slot)).append(" is dead.\n");
                } else if ((hitVal < 0) || (hitVal > 5)) {
                    warning.append("Found invalid hits value: ")
                          .append(attributes.get(ATTR_HITS)).append(".\n");
                } else {
                    crew.setHits(hitVal, slot);
                }

            }

            if ((attributes.containsKey(ATTR_EXT_ID)) && !attributes.get(ATTR_EXT_ID).isBlank()) {
                crew.setExternalIdAsString(attributes.get(ATTR_EXT_ID), slot);
            }

            if (attributes.containsKey(EXTRA_DATA)) {
                try {
                    Map<String, String> extraData = new HashMap<>();
                    String[] valuePairs = attributes.get(EXTRA_DATA).split("\\|");
                    String[] values;
                    for (String valuePair : valuePairs) {
                        values = valuePair.split("=");
                        extraData.put(values[0], values[1]);
                    }
                    crew.setExtraDataForCrewMember(slot, extraData);
                } catch (Exception e) {
                    LOGGER.error("Error in loading MUL, issues with extraData elements!");
                }
            }
        }
    }

    /**
     * Parse a location tag and update the given <code>Entity</code> based on the contents.
     *
     */
    private void parseLocation(Element locationTag, Entity entity) {
        // Look for the element's attributes.
        String index = locationTag.getAttribute(ATTR_INDEX);
        String destroyed = locationTag.getAttribute(ATTR_IS_DESTROYED);

        int loc;
        // Some units, like tanks and ProtoMeks, keep track as Ammo slots as N/A
        // Since they don't have slot indices, they are accessed in order so
        // we keep track of the number of ammo slots processed for a loc
        int locAmmoCount = 0;
        // Did we find required attributes?
        if (index.isBlank()) {
            warning.append("Could not find index for location.\n");
            return;
        } else {
            // Try to get a good index value.
            loc = MathUtility.parseInt(index, -1);

            if (loc < 0) {
                warning.append(
                            "Found invalid index value for location: ")
                      .append(index).append(".\n");
                return;
            } else if (loc >= entity.locations()) {
                warning.append("The entity, ")
                      .append(entity.getShortName())
                      .append(" does not have a location at index: ")
                      .append(loc).append(".\n");
                return;
            } else {
                try {
                    if (Boolean.parseBoolean(destroyed)) {
                        destroyLocation(entity, loc);
                    }
                } catch (Exception ignored) {
                    warning.append("Found invalid isDestroyed value: ")
                          .append(destroyed).append(".\n");
                }
            } // End have-valid-index
        } // End have-required-fields

        // Handle children
        NodeList nl = locationTag.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);

            if (currNode.getParentNode() != locationTag) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                Element currEle = (Element) currNode;
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_ARMOR)) {
                    parseArmor(currEle, entity, loc);
                } else if (nodeName.equalsIgnoreCase(ELE_BREACH)) {
                    breachLocation(entity, loc);
                } else if (nodeName.equalsIgnoreCase(ELE_BLOWN_OFF)) {
                    blowOffLocation(entity, loc);
                } else if (nodeName.equalsIgnoreCase(ELE_SLOT)) {
                    locAmmoCount = parseSlot(currEle, entity, loc, locAmmoCount);
                } else if (nodeName.equalsIgnoreCase(ELE_STABILIZER)) {
                    String hit = currEle.getAttribute(ATTR_IS_HIT);
                    if (!hit.isBlank()) {
                        ((Tank) entity).setStabiliserHit(loc);
                    }
                }
            }
        }
    }

    /**
     * Parse an armor tag for the given Entity and location.
     *
     */
    private void parseArmor(Element armorTag, Entity entity, int loc) {
        // Look for the element's attributes.
        String points = armorTag.getAttribute(ATTR_POINTS);
        String type = armorTag.getAttribute(ATTR_TYPE);

        // Did we find required attributes?
        if (points.isBlank()) {
            warning.append("Could not find points for armor.\n");
        } else {

            // Try to get a good points value.
            int pointsVal = -1;
            try {
                pointsVal = Integer.parseInt(points);
            } catch (NumberFormatException ignored) {

            }

            if (points.equals(VALUE_NA)) {
                pointsVal = IArmorState.ARMOR_NA;
            } else if (points.equals(VALUE_DESTROYED)) {
                pointsVal = IArmorState.ARMOR_DESTROYED;
            } else if ((pointsVal < 0) || (pointsVal > 2000)) {
                warning.append("Found invalid points value: ")
                      .append(points).append(".\n");
                return;
            }

            // Assign the points to the correct location.
            // Sanity check the armor value before setting it.
            if (type.isBlank() || type.equals(VALUE_FRONT)) {
                if (entity.getOArmor(loc) < pointsVal) {
                    warning.append("The entity, ")
                          .append(entity.getShortName())
                          .append(" does not start with ")
                          .append(pointsVal)
                          .append(" points of armor for location: ")
                          .append(loc).append(".\n");
                } else {
                    entity.setArmor(pointsVal, loc);
                }
            } else if (type.equals(VALUE_INTERNAL)) {
                if (entity.getOInternal(loc) < pointsVal) {
                    warning.append("The entity, ").append(entity.getShortName()).append(" does not start with ")
                          .append(pointsVal).append(" points of internal structure for location: ")
                          .append(loc).append(".\n");
                } else {
                    entity.setInternal(pointsVal, loc);
                    if (entity instanceof ConvInfantry infantry) {
                        infantry.damageOrRestoreFieldWeapons();
                        entity.applyDamage();
                    }
                }
            } else if (type.equals(VALUE_REAR)) {
                if (!entity.hasRearArmor(loc)) {
                    warning.append("The entity, ")
                          .append(entity.getShortName())
                          .append(" has no rear armor for location: ")
                          .append(loc).append(".\n");
                } else if (entity.getOArmor(loc, true) < pointsVal) {
                    warning.append("The entity, ")
                          .append(entity.getShortName())
                          .append(" does not start with ")
                          .append(pointsVal)
                          .append(" points of rear armor for location: ")
                          .append(loc).append(".\n");
                } else {
                    entity.setArmor(pointsVal, loc, true);
                }
            }
        }
    }

    private void parseArmoredSlotState(CriticalSlot slot, String armorHit) {
        if (Boolean.parseBoolean(armorHit) && (slot.isOriginalArmored() || slot.isArmorable())) {
            slot.setArmored(true);
            slot.hitArmored();
        }
    }

    /**
     * Parse a slot tag for the given Entity and location.
     *
     */
    private int parseSlot(Element slotTag, Entity entity, int loc, int locAmmoCount) {
        // Look for the element's attributes.
        String index = slotTag.getAttribute(ATTR_INDEX);
        String type = slotTag.getAttribute(ATTR_TYPE);
        // String rear = slotTag.getAttribute( IS_REAR ); // is never read.
        String shots = slotTag.getAttribute(ATTR_SHOTS);
        String capacity = slotTag.getAttribute(ATTR_CAPACITY);
        String hit = slotTag.getAttribute(ATTR_IS_HIT);
        String destroyed = slotTag.getAttribute(ATTR_IS_DESTROYED);
        String armorHit = slotTag.getAttribute(ATTR_ARMOR_HIT);
        String damageTaken = slotTag.getAttribute(ATTR_DAMAGE_TAKEN);
        String repairable = (slotTag.getAttribute(ATTR_IS_REPAIRABLE).isBlank() ? "true"
              : slotTag.getAttribute(ATTR_IS_REPAIRABLE));
        String munition = slotTag.getAttribute(ATTR_MUNITION);
        String standard = slotTag.getAttribute(ATTR_STANDARD);
        String inferno = slotTag.getAttribute(ATTR_INFERNO);
        String quirks = slotTag.getAttribute(ATTR_QUIRKS);
        String trooperMiss = slotTag.getAttribute(ATTR_TROOPER_MISS);
        String rfmg = slotTag.getAttribute(ATTR_RFMG);
        String autocannonHit = slotTag.getAttribute(ATTR_AUTOCANNON_HIT);
        String directionalMountLocked = slotTag.getAttribute(ATTR_DIRECTIONAL_MOUNT_LOCKED);
        String bayIndex = slotTag.getAttribute(ATTR_WEAPONS_BAY_INDEX);

        // Did we find required attributes?
        if (index.isBlank()) {
            warning.append("Could not find index for slot.\n");
            return locAmmoCount;
        } else if (type.isBlank()) {
            warning.append("Could not find type for slot.\n");
            return locAmmoCount;
        } else {
            // Try to get a good index value.
            // Remember, slot index starts at 1.
            int indexVal = MathUtility.parseInt(index, -1);
            indexVal -= 1;

            if (index.equals(VALUE_NA)) {
                indexVal = IArmorState.ARMOR_NA;

                // ProtoMeks only have system slots,
                // so we have to handle the ammo specially.
                if (entity instanceof ProtoMek || entity instanceof GunEmplacement) {
                    // Get the saved ammo load.
                    EquipmentType newLoad = EquipmentType.get(type);
                    if (newLoad instanceof AmmoType) {
                        int counter = -1;
                        Iterator<AmmoMounted> ammo = entity.getAmmo().iterator();
                        while (ammo.hasNext() && (counter < locAmmoCount)) {

                            // Is this mounted in the current location?
                            AmmoMounted mounted = ammo.next();
                            if (mounted.getLocation() == loc) {

                                // Increment the loop counter.
                                counter++;

                                // Is this the one we want to handle?
                                if (counter == locAmmoCount) {

                                    // Increment the counter of ammo
                                    // handled for this location.
                                    locAmmoCount++;

                                    // Reset transient values.
                                    mounted.restore();

                                    // Try to get a good shots value.
                                    int shotsVal = MathUtility.parseInt(shots, -1);

                                    if (shots.equals(VALUE_NA)) {
                                        shotsVal = IArmorState.ARMOR_NA;
                                        warning.append("Expected to find number of shots for ")
                                              .append(type)
                                              .append(", but found ")
                                              .append(shots)
                                              .append(" instead.\n");
                                    } else if ((shotsVal < 0) || (shotsVal > 200)) {
                                        warning.append("Found invalid shots value for slot: ")
                                              .append(shots)
                                              .append(".\n");
                                    } else {
                                        // Change to the saved
                                        // ammo type and shots.
                                        mounted.changeAmmoType((AmmoType) newLoad);
                                        mounted.setShotsLeft(shotsVal);

                                    } // End have-good-shots-value

                                    // Stop looking for a match.
                                    break;

                                } // End found-match-for-slot

                            } // End ammo-in-this-loc

                        } // Check the next ammo.

                    } else {
                        // Bad XML equipment.
                        warning.append("XML file lists ")
                              .append(type)
                              .append(" equipment at location ")
                              .append(loc)
                              .append(".  XML parser expected ammo.\n");
                    } // End not-ammo-type

                } // End is-tank

                // TODO: handle slotless equipment.
                return locAmmoCount;
            } else if ((indexVal < 0)) {
                warning.append("Found invalid index value for slot: ")
                      .append(index).append(".\n");
                return locAmmoCount;
            }

            // Is this index valid for this entity?
            if (indexVal > entity.getNumberOfCriticalSlots(loc)) {
                warning.append("The entity, ")
                      .append(entity.getShortName())
                      .append(" does not have ").append(index)
                      .append(" slots in location ").append(loc)
                      .append(".\n");
                return locAmmoCount;
            }

            // Try to get a good isHit value.
            boolean hitFlag = Boolean.parseBoolean(hit);

            // Is the location destroyed?
            boolean destFlag = Boolean.parseBoolean(destroyed);

            // Is the location repairable?
            boolean repairFlag = Boolean.parseBoolean(repairable);

            // Try to get the critical slot.
            CriticalSlot slot = entity.getCritical(loc, indexVal);

            // If we couldn't find a critical slot,
            // it's possible that this is "extra" ammo in a weapons bay, so we may attempt
            // to shove it in there
            if (slot == null) {
                if ((entity.usesWeaponBays() || (entity instanceof Dropship)) && !bayIndex.isBlank()) {
                    addExtraAmmoToBay(entity, loc, type, bayIndex);
                    slot = entity.getCritical(loc, indexVal);
                }
            }

            if (slot == null) {
                if (!type.equals(VALUE_EMPTY)) {
                    warning.append("Could not find the ")
                          .append(type)
                          .append(" equipment that was expected at index ")
                          .append(indexVal).append(" of location ")
                          .append(loc).append(".\n");
                }
                return locAmmoCount;
            }
            parseArmoredSlotState(slot, armorHit);

            // Is the slot for a critical system?
            if (slot.getType() == CriticalSlot.TYPE_SYSTEM) {

                // Does the XML file have some other kind of equipment?
                if (!type.equals(VALUE_SYSTEM)) {
                    warning.append("XML file expects to find ")
                          .append(type)
                          .append(" equipment at index ")
                          .append(indexVal).append(" of location ")
                          .append(loc)
                          .append(", but Entity has a system.\n");
                }
            } else {
                // Nope, we've got equipment. Get this slot's mounted.
                Mounted<?> mounted = slot.getMount();

                // Reset transient values.
                mounted.restore();

                // quirks
                if (!quirks.isBlank()) {
                    StringTokenizer st = new StringTokenizer(quirks, "::");
                    while (st.hasMoreTokens()) {
                        String quirk = st.nextToken();
                        String quirkName = Crew.parseAdvantageName(quirk);
                        Object value = Crew.parseAdvantageValue(quirk);

                        try {
                            mounted.getQuirks().getOption(quirkName).setValue(value);
                        } catch (Exception e) {
                            warning.append("Error restoring quirk: ").append(quirk).append(".\n");
                        }
                    }
                }

                // trooper missing equipment
                if (!trooperMiss.isBlank()) {
                    StringTokenizer st = new StringTokenizer(trooperMiss, "::");
                    int i = BattleArmor.LOC_TROOPER_1;
                    while (st.hasMoreTokens() && i <= BattleArmor.LOC_TROOPER_6) {
                        String tokenMiss = st.nextToken();
                        mounted.setMissingForTrooper(i, Boolean.parseBoolean(tokenMiss));
                        i++;
                    }
                }

                // Hit and destroy the mounted, according to the flags.
                mounted.setDestroyed(hitFlag || destFlag);

                if ((mounted instanceof MiscMounted miscMounted) &&
                      mounted.getType().hasFlag(MiscType.F_MODULAR_ARMOR) &&
                      !damageTaken.isBlank()) {
                    int damageTakenVal = MathUtility.parseInt(damageTaken, -1);
                    if ((damageTakenVal < 0) || (damageTakenVal > miscMounted.getBaseDamageCapacity())) {
                        warning.append("Found invalid modular armor damageTaken value for slot: ")
                              .append(damageTaken)
                              .append(".\n");
                    } else {
                        miscMounted.setDamageTaken(damageTakenVal);
                        miscMounted.setHit(damageTakenVal >= miscMounted.getBaseDamageCapacity());
                    }
                }

                mounted.setRepairable(repairFlag);

                mounted.setRapidFire(Boolean.parseBoolean(rfmg));

                // Non-crit-slot combat damage flags (CORE first autocannon crit, locked Directional Torso Mount) that
                // the writer stored on the slot; blank when the attribute was absent, leaving the default false.
                if (!autocannonHit.isBlank()) {
                    mounted.setAutocannonHit(Boolean.parseBoolean(autocannonHit));
                }

                if (!directionalMountLocked.isBlank()) {
                    mounted.setDirectionalMountLocked(Boolean.parseBoolean(directionalMountLocked));
                }

                // Is the mounted a type of ammo?
                if (mounted instanceof AmmoMounted) {
                    // Get the saved ammo load.
                    EquipmentType newLoad = EquipmentType.get(type);
                    if (newLoad instanceof AmmoType) {
                        // Try to get a good shots value.
                        int shotsVal = MathUtility.parseInt(shots, -1);
                        if (shots.equals(VALUE_NA)) {
                            shotsVal = IArmorState.ARMOR_NA;
                            warning.append("Expected to find number of shots for ")
                                  .append(type)
                                  .append(", but found ")
                                  .append(shots)
                                  .append(" instead.\n");
                        } else if ((shotsVal < 0) || (shotsVal > 200)) {
                            warning.append("Found invalid shots value for slot: ")
                                  .append(shots).append(".\n");
                        } else {

                            // Change to the saved ammo type and shots.
                            ((AmmoMounted) mounted).changeAmmoType((AmmoType) newLoad);
                            mounted.setShotsLeft(shotsVal);

                        } // End have-good-shots-value

                        Double capVal = MathUtility.parseDouble(capacity, null);
                        if (capVal != null) {
                            ((AmmoMounted) mounted).setAmmoCapacity(capVal);
                        }


                        if (capacity.equals(VALUE_NA)) {
                            if (entity.hasETypeFlag(Entity.ETYPE_BATTLEARMOR)
                                  || entity.hasETypeFlag(Entity.ETYPE_PROTOMEK)) {
                                ((AmmoMounted) mounted).setAmmoCapacity(mounted.getOriginalShots()
                                      * ((AmmoType) mounted.getType()).getKgPerShot() * 1000);
                            } else {
                                ((AmmoMounted) mounted).setAmmoCapacity(mounted.getOriginalShots()
                                      * mounted.getTonnage()
                                      / ((AmmoType) mounted.getType()).getShots());
                            }
                        }

                    } else {
                        // Bad XML equipment.
                        warning.append("XML file expects ")
                              .append(type)
                              .append(" equipment at index ")
                              .append(indexVal)
                              .append(" of location ")
                              .append(loc)
                              .append(", but Entity has ")
                              .append(mounted.getType()
                                    .getInternalName())
                              .append("there .\n");
                    }

                } // End slot-for-ammo

                // Not an ammo slot... does file agree with template?
                else if (!mounted.getType().getInternalName()
                      .equals(type)) {
                    // Bad XML equipment.
                    warning.append("XML file expects ")
                          .append(type)
                          .append(" equipment at index ")
                          .append(indexVal)
                          .append(" of location ")
                          .append(loc)
                          .append(", but Entity has ")
                          .append(mounted.getType().getInternalName())
                          .append("there .\n");
                }

                // Check for munition attribute.
                if (!munition.isBlank()) {
                    // Retrieve munition by name.
                    EquipmentType munType = EquipmentType.get(munition);

                    // Make sure munition is a type of ammo.
                    if (munType instanceof AmmoType) {
                        // Change to the saved munition type.
                        ((AmmoMounted) mounted.getLinked()).changeAmmoType((AmmoType) munType);
                    } else {
                        // Bad XML equipment.
                        warning.append("XML file expects")
                              .append(" ammo for munition argument of")
                              .append(" slot tag.\n");
                    }
                }
                if (entity.isSupportVehicle() && (mounted.getType() instanceof InfantryWeapon)) {
                    for (Mounted<?> ammo = mounted.getLinked(); ammo != null; ammo = ammo.getLinked()) {
                        if (((AmmoType) ammo.getType()).getMunitionType().contains(AmmoType.Munitions.M_INFERNO)) {
                            if (!inferno.isBlank()) {
                                String[] fields = inferno.split(":");
                                ammo.setShotsLeft(Integer.parseInt(fields[0]));
                                ammo.setOriginalShots(Integer.parseInt(fields[1]));
                            }
                        } else {
                            if (!standard.isBlank()) {
                                String[] fields = standard.split(":");
                                ammo.setShotsLeft(Integer.parseInt(fields[0]));
                                ammo.setOriginalShots(Integer.parseInt(fields[1]));
                            }
                        }
                    }
                }

            } // End have-equipment

            // Hit and destroy the slot, according to the flags.
            slot.setHit(hitFlag);
            slot.setDestroyed(destFlag);
            slot.setRepairable(repairFlag);

        } // End have-required-fields
        return locAmmoCount;
    }

    /**
     * Parse a motive tag for the given <code>Entity</code>.
     *
     */
    private void parseMotive(Element motiveTag, Entity entity) {
        String value = motiveTag.getAttribute(ATTR_DAMAGE);
        try {
            int motiveDamage = Integer.parseInt(value);
            ((Tank) entity).setMotiveDamage(motiveDamage);
            if (motiveDamage >= entity.getOriginalWalkMP()) {
                ((Tank) entity).immobilize();
                entity.applyDamage();
            }
        } catch (Exception e) {
            warning.append("Invalid motive damage value in movement tag.\n");
        }
        value = motiveTag.getAttribute(ATTR_PENALTY);
        try {
            int motivePenalty = Integer.parseInt(value);
            ((Tank) entity).setMotivePenalty(motivePenalty);
        } catch (Exception e) {
            warning.append("Invalid motive penalty value in movement tag.\n");
        }
    }

    /**
     * Parse a turret lock tag for the given <code>Entity</code>.
     *
     */
    private void parseTurretLock(Element turretLockTag, Entity entity) {
        String value = turretLockTag.getAttribute(ATTR_DIRECTION);
        try {
            int turDir = Integer.parseInt(value);
            entity.setSecondaryFacing(turDir);
            ((Tank) entity).lockTurret(((Tank) entity).getLocTurret());
        } catch (Exception ex) {
            LOGGER.error("", ex);
            warning.append("Invalid turret lock direction value in movement tag.\n");
        }
    }

    /**
     * Parse a turret2lock tag for the given <code>Entity</code>.
     *
     */
    private void parseTurret2Lock(Element turret2LockTag, Entity entity) {
        String value = turret2LockTag.getAttribute(ATTR_DIRECTION);
        try {
            int turDir = Integer.parseInt(value);
            ((Tank) entity).setDualTurretOffset(turDir);
            ((Tank) entity).lockTurret(((Tank) entity).getLocTurret2());
        } catch (Exception ex) {
            LOGGER.error("", ex);
            warning.append("Invalid turret2 lock direction value in movement tag.\n");
        }
    }

    /**
     * Parse a si tag for the given <code>Entity</code>.
     *
     */
    private void parseSI(Element siTag, Entity entity) {
        String value = siTag.getAttribute(ATTR_INTEGRITY);
        try {
            int newSI = Integer.parseInt(value);
            ((Aero) entity).setSI(newSI);
        } catch (Exception ignored) {
            warning.append("Invalid SI value in structural integrity tag.\n");
        }
    }

    /**
     * Parse a heat tag for the given <code>Entity</code>.
     *
     */
    private void parseHeat(Element heatTag, Entity entity) {
        String value = heatTag.getAttribute(ATTR_SINK);
        try {
            int newSinks = Integer.parseInt(value);
            ((Aero) entity).setHeatSinks(newSinks);
        } catch (Exception ignored) {
            warning.append("Invalid heat sink value in heat sink tag.\n");
        }
    }

    /**
     * Parse a fuel tag for the given <code>Entity</code>.
     *
     */
    private void parseFuel(Element fuelTag, Entity entity) {
        String value = fuelTag.getAttribute(ATTR_LEFT);
        try {
            int newFuel = Integer.parseInt(value);
            ((IAero) entity).setFuel(newFuel);
        } catch (Exception ignored) {
            warning.append("Invalid fuel value in fuel tag.\n");
        }
    }

    /**
     * Parse a kf tag for the given <code>Entity</code>.
     *
     */
    private void parseKF(Element kfTag, Entity entity) {
        String value = kfTag.getAttribute(ATTR_INTEGRITY);
        try {
            int newIntegrity = Integer.parseInt(value);
            ((Jumpship) entity).setKFIntegrity(newIntegrity);
        } catch (Exception e) {
            warning.append("Invalid KF integrity value in KF integrity tag.\n");
        }
    }

    /**
     * Parse a sail tag for the given <code>Entity</code>.
     *
     */
    private void parseSail(Element sailTag, Entity entity) {
        String value = sailTag.getAttribute(ATTR_INTEGRITY);
        try {
            int newIntegrity = Integer.parseInt(value);
            ((Jumpship) entity).setSailIntegrity(newIntegrity);
        } catch (Exception e) {
            warning.append("Invalid sail integrity value in sail integrity tag.\n");
        }
    }

    /**
     * Parse an aeroCrit tag for the given <code>Entity</code>.
     *
     */
    private void parseAeroCrit(Element aeroCritTag, Entity entity) {
        String avionics = aeroCritTag.getAttribute(ATTR_AVIONICS);
        String sensors = aeroCritTag.getAttribute(ATTR_SENSORS);
        String engine = aeroCritTag.getAttribute(ATTR_ENGINE);
        String fcs = aeroCritTag.getAttribute(ATTR_FCS);
        String cic = aeroCritTag.getAttribute(ATTR_CIC);
        String leftThrust = aeroCritTag.getAttribute(ATTR_LEFT_THRUST);
        String rightThrust = aeroCritTag.getAttribute(ATTR_RIGHT_THRUST);
        String lifeSupport = aeroCritTag.getAttribute(ATTR_LIFE_SUPPORT);
        String gear = aeroCritTag.getAttribute(ATTR_GEAR);

        Aero a = (Aero) entity;

        if (!avionics.isBlank()) {
            a.setAvionicsHits(Integer.parseInt(avionics));
        }

        if (!sensors.isBlank()) {
            a.setSensorHits(Integer.parseInt(sensors));
        }

        if (!engine.isBlank()) {
            a.setEngineHits(Integer.parseInt(engine));
        }

        if (!fcs.isBlank()) {
            a.setFCSHits(Integer.parseInt(fcs));
        }

        if (!cic.isBlank()) {
            a.setCICHits(Integer.parseInt(cic));
        }

        if (!leftThrust.isBlank()) {
            a.setLeftThrustHits(Integer.parseInt(leftThrust));
        }

        if (!rightThrust.isBlank()) {
            a.setRightThrustHits(Integer.parseInt(rightThrust));
        }

        if (!lifeSupport.isBlank()) {
            a.setLifeSupport(false);
        }

        if (!gear.isBlank()) {
            a.setGearHit(true);
        }
    }

    /**
     * Parse a dropCrit tag for the given <code>Entity</code>.
     *
     */
    private void parseDropCrit(Element dropCritTag, Entity entity) {
        String dockingCollar = dropCritTag.getAttribute(ATTR_DOCKING_COLLAR);
        String kfBoom = dropCritTag.getAttribute(ATTR_KF_BOOM);

        Dropship d = (Dropship) entity;

        if (!dockingCollar.isBlank()) {
            d.setDamageDockCollar(true);
        }

        if (!kfBoom.isBlank()) {
            d.setDamageKFBoom(true);
        }
    }

    /**
     * Restores the damage a JumpShip, WarShip or space station carries beyond its integrity values: K-F drive
     * component and L-F battery hits, and damaged grav decks and docking collars.
     */
    private void parseJumpshipCrit(Element jumpshipCritTag, Entity entity) {
        if (!(entity instanceof Jumpship jumpship)) {
            warning.append("Found JumpShip damage for ").append(entity.getShortName())
                  .append(", which is not a JumpShip.\n");
            return;
        }
        if (isHitListed(jumpshipCritTag, ATTR_KF_HELIUM_TANK)) {
            jumpship.setKFHeliumTankHit(true);
        }
        if (isHitListed(jumpshipCritTag, ATTR_KF_DRIVE_COIL)) {
            jumpship.setKFDriveCoilHit(true);
        }
        if (isHitListed(jumpshipCritTag, ATTR_KF_FIELD_INITIATOR)) {
            jumpship.setKFFieldInitiatorHit(true);
        }
        if (isHitListed(jumpshipCritTag, ATTR_KF_CHARGING_SYSTEM)) {
            jumpship.setKFChargingSystemHit(true);
        }
        if (isHitListed(jumpshipCritTag, ATTR_KF_DRIVE_CONTROLLER)) {
            jumpship.setKFDriveControllerHit(true);
        }
        if (isHitListed(jumpshipCritTag, ATTR_LF_BATTERY)) {
            jumpship.setLFBatteryHit(true);
        }
        for (int deckIndex : parseNumberList(jumpshipCritTag.getAttribute(ATTR_DAMAGED_GRAV_DECKS))) {
            jumpship.setGravDeckDamageFlag(deckIndex, 1);
        }
        for (int collarNumber : parseNumberList(jumpshipCritTag.getAttribute(ATTR_DAMAGED_DOCKING_COLLARS))) {
            DockingCollar collar = jumpship.getCollarById(collarNumber);
            if (collar == null) {
                warning.append("No docking collar ").append(collarNumber).append(" on ")
                      .append(entity.getShortName()).append(".\n");
            } else {
                collar.setDamaged(true);
            }
        }
    }

    private static boolean isHitListed(Element critTag, String attribute) {
        return !critTag.getAttribute(attribute).isBlank();
    }

    /**
     * @return the numbers in a comma-separated list; any entry that is not a number is skipped with a warning
     */
    private List<Integer> parseNumberList(String numbers) {
        List<Integer> parsedNumbers = new ArrayList<>();
        if (numbers.isBlank()) {
            return parsedNumbers;
        }
        for (String number : numbers.split(",")) {
            try {
                parsedNumbers.add(Integer.parseInt(number.trim()));
            } catch (NumberFormatException exception) {
                warning.append("Skipped \"").append(number).append("\" in a list of numbers.\n");
            }
        }
        return parsedNumbers;
    }

    /**
     * Parse cargo bay and door the given <code>Entity</code>. Borrowed all this from the code that handles vehicle
     * stabilizer crits by location.
     *
     */
    private void parseTransportBay(Element bayTag, Entity entity) {
        // Look for the element's attributes.
        String index = bayTag.getAttribute(ATTR_INDEX);

        int bay;
        // Did we find the required index?
        if (index.isBlank()) {
            warning.append("Could not find index for bay.\n");
            return;
        } else {
            // Try to get a good index value.
            bay = UNSET_BAY;
            try {
                bay = Integer.parseInt(index);
            } catch (NumberFormatException ignored) {
                // Handled by the next if test
            }

            if (bay < 0) {
                warning.append("Found invalid index value for bay: ").append(index).append(".\n");
                return;
            } else if (entity.getBayById(bay) == null) {
                warning.append("The entity, ")
                      .append(entity.getShortName())
                      .append(" does not have a bay at index: ")
                      .append(bay).append(".\n");
                return;
            }
        }

        Bay currentbay = entity.getBayById(bay);

        // Handle children for each bay.
        NodeList nl = bayTag.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);

            if (currNode.getParentNode() != bayTag) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_BAY_DAMAGE)) {
                    currentbay.setBayDamage(Double.parseDouble(currNode.getTextContent()));
                } else if (nodeName.equalsIgnoreCase(ELE_BAY_DOORS)) {
                    currentbay.setCurrentDoors(Integer.parseInt(currNode.getTextContent()));
                } else if (nodeName.equalsIgnoreCase(ELE_LOADED)) {
                    currentbay.getTroops().add(Integer.parseInt(currNode.getTextContent()));
                }
            }
        }
    }

    /**
     * Parse a tankCrit tag for the given <code>Entity</code>.
     *
     */
    private void parseTankCrit(Element tankCrit, Entity entity) {
        String sensors = tankCrit.getAttribute(ATTR_SENSORS);
        String engine = tankCrit.getAttribute(ATTR_ENGINE);
        String driver = tankCrit.getAttribute(ATTR_DRIVER);
        String commander = tankCrit.getAttribute(ATTR_COMMANDER);

        Tank t = (Tank) entity;

        if (!sensors.isBlank()) {
            t.setSensorHits(Integer.parseInt(sensors));
        }

        if (engine.equalsIgnoreCase(VALUE_HIT)) {
            t.engineHit();
            t.applyDamage();
        }

        if (driver.equalsIgnoreCase(VALUE_HIT)) {
            t.setDriverHit(true);
        }

        if (commander.equalsIgnoreCase(VALUE_CONSOLE)) {
            t.setUsingConsoleCommander(true);
        } else if (commander.equalsIgnoreCase(VALUE_HIT)) {
            t.setCommanderHit(true);
        }
    }

    /**
     * Parse a bombs tag for the given <code>Entity</code>.
     *
     */
    private void parseBombs(Element bombsTag, Entity entity) {
        if (!(entity instanceof IBomber)) {
            warning.append("Found a bomb but Entity cannot carry bombs.\n");
            return;
        }

        // Deal with any child nodes
        NodeList nl = bombsTag.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);

            if (currNode.getParentNode() != bombsTag) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                Element currEle = (Element) currNode;
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_BOMB)) {
                    BombLoadout intBombChoices = ((IBomber) entity).getIntBombChoices();
                    BombLoadout extBombChoices = ((IBomber) entity).getExtBombChoices();
                    String type = currEle.getAttribute(ATTR_TYPE);
                    String load = currEle.getAttribute(ATTR_LOAD);
                    boolean internal = Boolean.parseBoolean(currEle.getAttribute(ATTR_INTERNAL));
                    if (!type.isBlank() && !load.isBlank()) {
                        BombTypeEnum bombType = BombTypeEnum.fromInternalName(type);
                        if (bombType.getIndex() < 0) {
                            continue;
                        }

                        try {
                            if (internal) {
                                intBombChoices.addBombs(bombType, Integer.parseInt(load));
                                ((IBomber) entity).setIntBombChoices(intBombChoices);
                            } else {
                                extBombChoices.addBombs(bombType, Integer.parseInt(load));
                                ((IBomber) entity).setExtBombChoices(extBombChoices);
                            }
                        } catch (NumberFormatException ignore) {
                            // If something wrote bad bomb data, don't even bother with it - user
                            // can fix it in configure menu
                        }
                    }
                }
            }
        }
    }

    /**
     * Parse a c3i tag for the given <code>Entity</code>.
     *
     */
    private void parseC3I(Element c3iTag, Entity entity) {
        // Deal with any child nodes
        NodeList nl = c3iTag.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);

            if (currNode.getParentNode() != c3iTag) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                Element currEle = (Element) currNode;
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_C3I_LINK)) {
                    String link = currEle.getAttribute(ATTR_LINK);
                    int pos = entity.getFreeC3iUUID();
                    if (!link.isBlank() && (pos != -1)) {
                        LOGGER.info("Loading C3i UUID {}: {}", pos, link);
                        entity.setC3iNextUUIDAsString(pos, link);
                    }
                }
            }
        }
    }

    /**
     * Parse an NC3 tag for the given <code>Entity</code>.
     *
     */
    private void parseNC3(Element nc3Tag, Entity entity) {
        // Deal with any child nodes
        NodeList nl = nc3Tag.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);

            if (currNode.getParentNode() != nc3Tag) {
                continue;
            }
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                Element currEle = (Element) currNode;
                String nodeName = currNode.getNodeName();
                if (nodeName.equalsIgnoreCase(ELE_NC3LINK)) {
                    String link = currEle.getAttribute(ATTR_LINK);
                    int pos = entity.getFreeNC3UUID();
                    if (!link.isBlank() && (pos != -1)) {
                        LOGGER.info("Loading NC3 UUID {}: {}", pos, link);
                        entity.setNC3NextUUIDAsString(pos, link);
                    }
                }
            }
        }
    }

    /**
     * Parse an EscapeCraft tag for the given <code>Entity</code>.
     *
     */
    private void parseEscapeCraft(Element escCraftTag, Entity entity) {
        if (!(entity instanceof SmallCraft || entity instanceof Jumpship)) {
            warning.append("Found an EscapeCraft tag but Entity is not a " +
                  "Crewed Spacecraft!\n");
            return;
        }

        try {
            String id = escCraftTag.getAttribute(ATTR_ID);
            ((Aero) entity).addEscapeCraft(id);
        } catch (Exception e) {
            warning.append("Invalid external entity id in EscapeCraft tag.\n");
        }
    }

    /**
     * Parse an EscapedPassengers tag for the given <code>Entity</code>.
     *
     */
    private void parseEscapedPassengers(Element escPassTag, Entity entity) {
        if (!(entity instanceof EjectedCrew || entity instanceof SmallCraft)) {
            warning.append("Found an EscapedPassengers tag but Entity is not a " +
                  "Spacecraft Crew or Small Craft!\n");
            return;
        }
        // Deal with any child nodes
        NodeList nl = escPassTag.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                Element currEle = (Element) currNode;
                String id = currEle.getAttribute(ATTR_ID);
                String number = currEle.getAttribute(ATTR_NUMBER);
                int value = Integer.parseInt(number);
                if (entity instanceof EjectedCrew) {
                    ((EjectedCrew) entity).addPassengers(id, value);
                } else {
                    ((SmallCraft) entity).addPassengers(id, value);
                }
            }
        }
    }

    /**
     * Parse an EscapedCrew tag for the given <code>Entity</code>.
     *
     */
    private void parseEscapedCrew(Element escCrewTag, Entity entity) {
        if (!(entity instanceof EjectedCrew || entity instanceof SmallCraft)) {
            warning.append("Found an EscapedCrew tag but Entity is not a " +
                  "Spacecraft Crew or Small Craft!\n");
            return;
        }
        // Deal with any child nodes
        NodeList nl = escCrewTag.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node currNode = nl.item(i);
            int nodeType = currNode.getNodeType();
            if (nodeType == Node.ELEMENT_NODE) {
                Element currEle = (Element) currNode;
                String id = currEle.getAttribute(ATTR_ID);
                String number = currEle.getAttribute(ATTR_NUMBER);
                int value = Integer.parseInt(number);
                if (entity instanceof EjectedCrew) {
                    ((EjectedCrew) entity).addNOtherCrew(id, value);
                } else {
                    ((SmallCraft) entity).addNOtherCrew(id, value);
                }
            }
        }
    }

    /**
     * Parse an original si tag for the given <code>Entity</code>. Used by Escape Pods
     *
     */
    private void parseOSI(Element OsiTag, Entity entity) {
        String value = OsiTag.getAttribute(ATTR_NUMBER);
        try {
            int newSI = Integer.parseInt(value);
            ((Aero) entity).setOSI(newSI);
        } catch (Exception ignored) {
            warning.append("Invalid SI value in original structural integrity tag.\n");
        }
    }

    /** Initializing strength resets remaining troopers, so do it before location damage even in older MULs. */
    private void parseOriginalCrewStrength(NodeList children, EjectedCrew crew) {
        for (int i = 0; i < children.getLength(); i++) {
            if (!(children.item(i) instanceof Element child) || !ELE_ORIG_MEN.equalsIgnoreCase(child.getTagName())) {
                continue;
            }
            try {
                int originalStrength = Integer.parseInt(child.getAttribute(ATTR_NUMBER));
                crew.initializeInternal(originalStrength, ConvInfantry.LOC_INFANTRY);
            } catch (NumberFormatException ignored) {
                warning.append("Invalid internal value in original number of men tag.\n");
            }
        }
    }

    /**
     * Parse a conveyance tag for the given <code>Entity</code>. Used to resolve crew damage to transported entities
     *
     */
    private void parseConveyance(Element conveyanceTag, Entity entity) {
        String value = conveyanceTag.getAttribute(ATTR_ID);
        try {
            int id = Integer.parseInt(value);
            entity.setTransportId(id);
        } catch (Exception e) {
            warning.append("Invalid transport id in conveyance tag.\n");
        }
    }

    /**
     * Parses the trailers a tractor tows, in order from front to back.
     * <p>
     * The ids read here are the ones the saving game used. They are stored as-is, exactly like the conveyance id above,
     * and translated to real ids once the units have been added to a game and their server-side ids are known. Only the
     * tractor records the train; each trailer's own tractor and hitch are rebuilt from this list.
     * </p>
     */
    private void parseTowedUnits(Element towedUnitsTag, Entity entity) {
        NodeList towedNodes = towedUnitsTag.getChildNodes();

        for (int nodeIndex = 0; nodeIndex < towedNodes.getLength(); nodeIndex++) {
            Node currNode = towedNodes.item(nodeIndex);

            if (currNode.getParentNode() != towedUnitsTag || (currNode.getNodeType() != Node.ELEMENT_NODE)) {
                continue;
            }

            Element currEle = (Element) currNode;
            if (!currEle.getNodeName().equalsIgnoreCase(ELE_TOWED_UNIT)) {
                continue;
            }

            try {
                entity.addTowedUnit(Integer.parseInt(currEle.getAttribute(ATTR_ID)));
            } catch (Exception ignored) {
                warning.append("Invalid id in TowedUnit tag.\n");
            }
        }
    }

    /**
     * Parse an id tag for the given <code>Entity</code>. Used to resolve crew damage to transported entities
     *
     */
    private void parseId(Element idTag, Entity entity) {
        String value = idTag.getAttribute(ATTR_ID);
        // Safety. We don't want to mess with auto-assigned game Ids
        if (entity.getGame() != null) {
            return;
        }
        try {
            int id = Integer.parseInt(value);
            entity.setId(id);
        } catch (Exception ignored) {
            warning.append("Invalid id in conveyance tag.\n");
        }
    }

    /**
     * Parse a force tag for the given <code>Entity</code>.
     */
    private void parseForce(Element forceTag, Entity entity) {
        entity.setForceString(forceTag.getAttribute(ATTR_FORCE));
    }

    /**
     * Paras a modularEquipmentMount tag for the supplied <code>Entity</code>.
     *
     */
    private void parseBAMEA(Element meaTag, Entity entity) {
        if (!(entity instanceof BattleArmor)) {
            warning.append("Found a BA MEA tag but Entity is not " +
                  "BattleArmor!\n");
            return;
        }

        String meaMountLocString = meaTag.getAttribute(ATTR_BA_MEA_MOUNT_LOC);
        String manipTypeName = meaTag.getAttribute(ATTR_BA_MEA_TYPE_NAME);

        // Make sure we got a mount number
        if (meaMountLocString.isBlank()) {
            warning.append("antiPersonnelMount tag does not specify a baMeaMountLoc!\n");
            return;
        }

        // We could have no mounted manipulator
        EquipmentType manipType = null;
        if (!manipTypeName.isBlank()) {
            manipType = EquipmentType.get(manipTypeName);
        }

        // Find the Mounted instance for the MEA
        Mounted<?> mountedManip = null;
        int meaMountLoc = Integer.parseInt(meaMountLocString);
        boolean foundMea = false;
        for (Mounted<?> m : entity.getEquipment()) {
            if ((m.getBaMountLoc() == meaMountLoc) && m.getType().hasFlag(MiscType.F_BA_MEA)) {
                foundMea = true;
                break;
            }
        }
        if (!foundMea) {
            warning.append("No modular equipment mount found in specified " + "location! Location: ")
                  .append(meaMountLoc).append("\n");
            return;
        }
        if (meaMountLoc == BattleArmor.MOUNT_LOC_LEFT_ARM) {
            mountedManip = ((BattleArmor) entity).getLeftManipulator();
        } else if (meaMountLoc == BattleArmor.MOUNT_LOC_RIGHT_ARM) {
            mountedManip = ((BattleArmor) entity).getRightManipulator();
        }

        if (mountedManip != null) {
            entity.getEquipment().remove(mountedManip);

            if (mountedManip instanceof MiscMounted miscMounted) {
                entity.getMisc().remove(miscMounted);
            }
        }

        // Was no manipulator selected?
        if (manipType == null) {
            return;
        }

        // Add the newly mounted manipulator
        if (mountedManip != null) {
            int baMountLoc = mountedManip.getBaMountLoc();
            try {
                mountedManip = entity.addEquipment(manipType, mountedManip.getLocation());
                mountedManip.setBaMountLoc(baMountLoc);
            } catch (LocationFullException exception) {
                LOGGER.warn("Location {} is full for Entity: {}", mountedManip.getLocation(), entity);
            }
        }
    }

    /**
     * Parse a antiPersonnelMount tag for the supplied <code>Entity</code>.
     *
     */
    private void parseBAAPM(Element apmTag, Entity entity) {
        if (!(entity instanceof BattleArmor)) {
            warning.append("Found a BA APM tag but Entity is not BattleArmor!\n");
            return;
        }

        String mountNumber = apmTag.getAttribute(ATTR_BA_APM_MOUNT_NUM);
        String apTypeName = apmTag.getAttribute(ATTR_BA_APM_TYPE_NAME);

        // Make sure we got a mount number
        if (mountNumber.isBlank()) {
            warning.append("antiPersonnelMount tag does not specify a baAPMountNum!\n");
            return;
        }

        Mounted<?> apMount = entity.getEquipment(Integer.parseInt(mountNumber));
        // We may mount no AP weapon
        EquipmentType apType = null;
        if (!apTypeName.isBlank()) {
            apType = EquipmentType.get(apTypeName);
        }

        // Remove any currently mounted AP weapon
        if ((apMount.getLinked() != null) && (apMount.getLinked().getType() != apType)) {
            Mounted<?> apWeapon = apMount.getLinked();
            entity.getEquipment().remove(apWeapon);

            if (apWeapon instanceof WeaponMounted weaponMounted) {
                entity.getWeaponList().remove(weaponMounted);
                entity.getTotalWeaponList().remove(weaponMounted);
            }

            // We need to make sure that the weapon has been removed
            // from the criticalSlots, otherwise it can cause issues
            for (int loc = 0; loc < entity.locations(); loc++) {
                for (int c = 0; c < entity.getNumberOfCriticalSlots(loc); c++) {
                    CriticalSlot crit = entity.getCritical(loc, c);
                    if ((crit != null) && (crit.getMount() != null) && crit.getMount().equals(apWeapon)) {
                        entity.setCritical(loc, c, null);
                    }
                }
            }
        }

        // Did the selection not change, or no weapon was selected
        if (((apMount.getLinked() != null) && (apMount.getLinked().getType() == apType))
              || (apType == null)) {
            return;
        }

        // Add the newly mounted weapon
        try {
            Mounted<?> newWeapon = entity.addEquipment(apType, apMount.getLocation());
            apMount.setLinked(newWeapon);
            newWeapon.setLinked(apMount);
            newWeapon.setAPMMounted(true);
        } catch (Exception ex) {
            LOGGER.error("", ex);
        }
    }

    /**
     * Worker function that takes an entity, a location, an ammo type string and the critical index of a weapons bay in
     * the given location and attempts to add the ammo type there.
     *
     * @param entity   The entity we're working on loading
     * @param loc      The location index on the entity
     * @param type     The ammo type string
     * @param bayIndex The crit index of the bay where we want to load the ammo on the location where the bay is
     */
    private void addExtraAmmoToBay(Entity entity, int loc, String type, String bayIndex) {
        // here, we need to do the following:
        // 1: get the bay to which this ammo belongs, and add it to said bay
        // 2: add the ammo to the entity as a "new" piece of equipment
        // 3: add the ammo to a crit slot on the bay's location

        int bayCritIndex = Integer.parseInt(bayIndex);
        WeaponMounted bay = (WeaponMounted) entity.getCritical(loc, bayCritIndex - 1).getMount();

        Mounted<?> ammo = Mounted.createMounted(entity, AmmoType.get(type));

        try {
            entity.addEquipment(ammo, loc, bay.isRearMounted());
        } catch (LocationFullException ignored) {
            // silently swallow it, since DropShip locations have about a hundred crit slots
        }

        bay.addAmmoToBay(entity.getEquipmentNum(ammo));
    }

    /**
     * Determine if unexpected XML entities were encountered during parsing.
     *
     * @return <code>true</code> if a non-fatal warning occurred.
     */
    public boolean hasWarningMessage() {
        return (!warning.isEmpty());
    }

    /**
     * Get the warning message from the last parse.
     *
     * @return The <code>String</code> warning message from the last parse. If there is no warning message, then an
     *       <code>null</code> value is returned.
     */
    public String getWarningMessage() {
        if (!warning.isEmpty()) {
            return warning.toString();
        }
        return null;
    }

    /**
     * @return the MegaMek version this MUL was saved in, or {@code null} if the file did not carry a parseable version
     */
    public @Nullable Version getFileVersion() {
        return fileVersion;
    }

    /**
     * @return true if the MUL was saved in a MegaMek version newer than the one currently running. Such a file is never
     *       loaded, so {@link #getEntities()} and the other result accessors will be empty.
     */
    public boolean isNewerVersion() {
        return newerVersion;
    }

    /**
     * @return true if the MUL was saved in an older MegaMek version than the one currently running, or does not carry a
     *       parseable version. The file is still parsed, but correct behavior is not guaranteed.
     */
    public boolean isOlderVersion() {
        return olderVersion;
    }

    /**
     * Returns a list of all the Entity's parsed from the input, should be called after <code>parse</code>. This is for
     * entities that we want to be loaded into the chat lounge, so functional
     *
     */
    public Vector<Entity> getEntities() {
        Vector<Entity> toReturn = entities;
        for (Entity e : survivors) {
            if (e instanceof EjectedCrew) {
                continue;
            }
            toReturn.add(e);
        }
        return toReturn;
    }

    /**
     * Returns a list of all the salvaged Entity's parsed from the input, should be called after <code>parse</code>.
     *
     */
    public Vector<Entity> getSurvivors() {
        return survivors;
    }

    /**
     * Returns a list of all the allied Entity's parsed from the input, should be called after <code>parse</code>.
     *
     */
    public Vector<Entity> getAllies() {
        return allies;
    }

    /**
     * Returns a list of all the salvaged Entity's parsed from the input, should be called after <code>parse</code>.
     *
     */
    public Vector<Entity> getSalvage() {
        return salvage;
    }

    /**
     * Returns a list of all the enemy retreated entities parsed from the input, should be called after
     * <code>parse</code>.
     *
     */
    public Vector<Entity> getRetreated() {
        return retreated;
    }

    /**
     * Returns a list of all the devastated Entity's parsed from the input, should be called after
     * <code>parse</code>.
     *
     */
    public Vector<Entity> getDevastated() {
        return devastated;
    }

    /**
     * Returns a list of all the Pilots parsed from the input, should be called after <code>parse</code>.
     *
     */
    public Vector<Crew> getPilots() {
        return pilots;
    }

    /**
     * @return one credit for each unit destroyed in the battle, in file order
     */
    public List<KillCredit> getKillCredits() {
        return kills;
    }

    /**
     * @return the external ID of the killer for each destroyed unit's name
     *
     * @deprecated Loses kills when destroyed units share a name. Use {@link #getKillCredits()} instead.
     */
    @Deprecated(since = "0.51.02", forRemoval = true)
    public Hashtable<String, String> getKills() {
        Hashtable<String, String> killersByName = new Hashtable<>();
        kills.forEach(kill -> killersByName.put(kill.victimName(), kill.killerId()));
        return killersByName;
    }

    /**
     * Marks all equipment in a location on an <code>Entity<code> as destroyed.
     *
     * @param en  - the <code>Entity</code> whose location is destroyed.
     * @param loc - the <code>int</code> index of the destroyed location.
     */
    private void destroyLocation(Entity en, int loc) {
        // mark armor, internal as destroyed
        en.setArmor(IArmorState.ARMOR_DESTROYED, loc, false);
        en.setInternal(IArmorState.ARMOR_DESTROYED, loc);
        if (en instanceof ConvInfantry infantry) {
            infantry.damageOrRestoreFieldWeapons();
            en.applyDamage();
        }
        if (en.hasRearArmor(loc)) {
            en.setArmor(IArmorState.ARMOR_DESTROYED, loc, true);
        }

        // equipment marked missing
        for (Mounted<?> mounted : en.getEquipment()) {
            if (mounted.getLocation() == loc) {
                mounted.setDestroyed(true);
            }
        }
        // all critical slots set as missing
        for (int i = 0; i < en.getNumberOfCriticalSlots(loc); i++) {
            final CriticalSlot cs = en.getCritical(loc, i);
            if (cs != null) {
                cs.setDestroyed(true);
            }
        }
    }

    private void breachLocation(Entity en, int loc) {
        // equipment marked breached
        for (Mounted<?> mounted : en.getEquipment()) {
            if (mounted.getLocation() == loc) {
                mounted.setBreached(true);
            }
        }
        // all critical slots set as breached
        for (int i = 0; i < en.getNumberOfCriticalSlots(loc); i++) {
            final CriticalSlot cs = en.getCritical(loc, i);
            if (cs != null) {
                cs.setBreached(true);
            }
        }
        en.setLocationStatus(loc, ILocationExposureStatus.BREACHED);
    }

    private void blowOffLocation(Entity en, int loc) {
        en.setLocationBlownOff(loc, true);
        for (Mounted<?> mounted : en.getEquipment()) {
            if (mounted.getLocation() == loc) {
                mounted.setMissing(true);
            }
        }
        for (int i = 0; i < en.getNumberOfCriticalSlots(loc); i++) {
            final CriticalSlot cs = en.getCritical(loc, i);
            if (cs != null) {
                cs.setMissing(true);
            }
        }
    }
}
