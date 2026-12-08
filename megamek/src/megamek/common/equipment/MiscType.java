/*
 * Copyright (C) 2000-2005 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2002-2026 The MegaMek Team. All Rights Reserved.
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

package megamek.common.equipment;

import java.text.NumberFormat;
import java.util.Map;

import megamek.common.Messages;
import megamek.common.SimpleTechLevel;
import megamek.common.SourceBookCode;
import megamek.common.TechConstants;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.enums.AvailabilityValue;
import megamek.common.enums.Faction;
import megamek.common.enums.TechBase;
import megamek.common.enums.TechRating;
import megamek.common.equipment.enums.MiscTypeFlag;
import megamek.common.miscGear.AntiMekGear;
import megamek.common.units.*;
import megamek.common.util.RoundWeight;
import megamek.common.weapons.ppc.clan.CLERPPC;
import megamek.common.weapons.ppc.innerSphere.ISERPPC;
import megamek.common.weapons.ppc.innerSphere.ISHeavyPPC;
import megamek.common.weapons.ppc.innerSphere.ISLightPPC;
import megamek.common.weapons.ppc.innerSphere.ISPPC;
import megamek.common.weapons.ppc.innerSphere.ISSnubNosePPC;
import megamek.logging.MMLogger;


/**
 * @author Ben
 * @since April 2, 2002, 12:15 PM
 */
public class MiscType extends EquipmentType {

    private static final MMLogger LOGGER = MMLogger.create(MiscType.class);

    /**
     * Internal (non-localized) name of the standard operating mode of ECM suites. ECM suites that can be deactivated
     * pair this with {@link Mounted#MODE_OFF}; game options may add further modes (ECCM, Ghost Targets).
     */
    public static final String MODE_ECM = "ECM";

    /**
     * Internal (non-localized) name of the running mode of an Enhanced Imaging Interface, paired with
     * {@link Mounted#MODE_OFF}. Per IO p.69 EI runs unless the pilot deliberately shuts it down, so this is the
     * interface's default mode.
     */
    public static final String MODE_EI_ON = "Initiate enhanced imaging";

    // equipment flags (okay, like every type of equipment has its own flag)
    public static final MiscTypeFlag F_HEAT_SINK = MiscTypeFlag.F_HEAT_SINK;
    public static final MiscTypeFlag F_DOUBLE_HEAT_SINK = MiscTypeFlag.F_DOUBLE_HEAT_SINK;
    public static final MiscTypeFlag F_JUMP_JET = MiscTypeFlag.F_JUMP_JET;
    public static final MiscTypeFlag F_CASE = MiscTypeFlag.F_CASE;
    public static final MiscTypeFlag F_MASC = MiscTypeFlag.F_MASC;
    public static final MiscTypeFlag F_TSM = MiscTypeFlag.F_TSM;
    public static final MiscTypeFlag F_LASER_HEAT_SINK = MiscTypeFlag.F_LASER_HEAT_SINK;
    public static final MiscTypeFlag F_C3S = MiscTypeFlag.F_C3S;
    public static final MiscTypeFlag F_C3I = MiscTypeFlag.F_C3I;
    public static final MiscTypeFlag F_ARTEMIS = MiscTypeFlag.F_ARTEMIS;
    public static final MiscTypeFlag F_TARGETING_COMPUTER = MiscTypeFlag.F_TARGETING_COMPUTER;
    public static final MiscTypeFlag F_ANGEL_ECM = MiscTypeFlag.F_ANGEL_ECM;
    public static final MiscTypeFlag F_BOARDING_CLAW = MiscTypeFlag.F_BOARDING_CLAW;
    public static final MiscTypeFlag F_VACUUM_PROTECTION = MiscTypeFlag.F_VACUUM_PROTECTION;
    public static final MiscTypeFlag F_MAGNET_CLAW = MiscTypeFlag.F_MAGNET_CLAW;
    public static final MiscTypeFlag F_FIRE_RESISTANT = MiscTypeFlag.F_FIRE_RESISTANT;
    public static final MiscTypeFlag F_STEALTH = MiscTypeFlag.F_STEALTH;
    public static final MiscTypeFlag F_MINE = MiscTypeFlag.F_MINE;
    public static final MiscTypeFlag F_TOOLS = MiscTypeFlag.F_TOOLS;
    public static final MiscTypeFlag F_MAGNETIC_CLAMP = MiscTypeFlag.F_MAGNETIC_CLAMP;
    public static final MiscTypeFlag F_PARAFOIL = MiscTypeFlag.F_PARAFOIL;
    public static final MiscTypeFlag F_FERRO_FIBROUS = MiscTypeFlag.F_FERRO_FIBROUS;
    public static final MiscTypeFlag F_ENDO_STEEL = MiscTypeFlag.F_ENDO_STEEL;
    public static final MiscTypeFlag F_AP_POD = MiscTypeFlag.F_AP_POD;
    public static final MiscTypeFlag F_SEARCHLIGHT = MiscTypeFlag.F_SEARCHLIGHT;
    public static final MiscTypeFlag F_CLUB = MiscTypeFlag.F_CLUB;
    public static final MiscTypeFlag F_SHIELD = MiscTypeFlag.F_SHIELD;
    public static final MiscTypeFlag F_HAND_WEAPON = MiscTypeFlag.F_HAND_WEAPON;
    public static final MiscTypeFlag F_COWL = MiscTypeFlag.F_COWL;
    public static final MiscTypeFlag F_JUMP_BOOSTER = MiscTypeFlag.F_JUMP_BOOSTER;
    public static final MiscTypeFlag F_HARJEL = MiscTypeFlag.F_HARJEL;
    public static final MiscTypeFlag F_UMU = MiscTypeFlag.F_UMU;
    public static final MiscTypeFlag F_BA_VTOL = MiscTypeFlag.F_BA_VTOL;
    public static final MiscTypeFlag F_SPIKES = MiscTypeFlag.F_SPIKES;
    public static final MiscTypeFlag F_COMMUNICATIONS = MiscTypeFlag.F_COMMUNICATIONS;
    public static final MiscTypeFlag F_PHYSICAL_WEAPON = MiscTypeFlag.F_PHYSICAL_WEAPON;
    public static final MiscTypeFlag F_PPC_CAPACITOR = MiscTypeFlag.F_PPC_CAPACITOR;
    public static final MiscTypeFlag F_REFLECTIVE = MiscTypeFlag.F_REFLECTIVE;
    public static final MiscTypeFlag F_REACTIVE = MiscTypeFlag.F_REACTIVE;
    public static final MiscTypeFlag F_CASEII = MiscTypeFlag.F_CASE_II;
    public static final MiscTypeFlag F_LIFT_HOIST = MiscTypeFlag.F_LIFT_HOIST;
    public static final MiscTypeFlag F_ENVIRONMENTAL_SEALING = MiscTypeFlag.F_ENVIRONMENTAL_SEALING;
    public static final MiscTypeFlag F_ARMORED_CHASSIS = MiscTypeFlag.F_ARMORED_CHASSIS;
    public static final MiscTypeFlag F_TRACTOR_MODIFICATION = MiscTypeFlag.F_TRACTOR_MODIFICATION;
    public static final MiscTypeFlag F_ACTUATOR_ENHANCEMENT_SYSTEM = MiscTypeFlag.F_ACTUATOR_ENHANCEMENT_SYSTEM;
    public static final MiscTypeFlag F_ECM = MiscTypeFlag.F_ECM;
    public static final MiscTypeFlag F_BAP = MiscTypeFlag.F_BAP;
    public static final MiscTypeFlag F_EI_INTERFACE = MiscTypeFlag.F_EI_INTERFACE;
    public static final MiscTypeFlag F_MODULAR_ARMOR = MiscTypeFlag.F_MODULAR_ARMOR;
    public static final MiscTypeFlag F_TALON = MiscTypeFlag.F_TALON;
    public static final MiscTypeFlag F_VISUAL_CAMO = MiscTypeFlag.F_VISUAL_CAMO;
    public static final MiscTypeFlag F_APOLLO = MiscTypeFlag.F_APOLLO;
    public static final MiscTypeFlag F_INDUSTRIAL_TSM = MiscTypeFlag.F_INDUSTRIAL_TSM;
    public static final MiscTypeFlag F_NULL_SIG = MiscTypeFlag.F_NULL_SIG;
    public static final MiscTypeFlag F_VOID_SIG = MiscTypeFlag.F_VOID_SIG;
    public static final MiscTypeFlag F_CHAMELEON_SHIELD = MiscTypeFlag.F_CHAMELEON_SHIELD;
    public static final MiscTypeFlag F_VIBROCLAW = MiscTypeFlag.F_VIBROCLAW;
    public static final MiscTypeFlag F_SINGLE_HEX_ECM = MiscTypeFlag.F_SINGLE_HEX_ECM;
    public static final MiscTypeFlag F_EJECTION_SEAT = MiscTypeFlag.F_EJECTION_SEAT;
    public static final MiscTypeFlag F_SALVAGE_ARM = MiscTypeFlag.F_SALVAGE_ARM;
    public static final MiscTypeFlag F_PARTIAL_WING = MiscTypeFlag.F_PARTIAL_WING;
    public static final MiscTypeFlag F_FERRO_LAMELLOR = MiscTypeFlag.F_FERRO_LAMELLOR;
    public static final MiscTypeFlag F_ARTEMIS_V = MiscTypeFlag.F_ARTEMIS_V;
    // TODO: Implement me, so far only construction data
    public static final MiscTypeFlag F_TRACKS = MiscTypeFlag.F_TRACKS;
    // TODO: Implement me, so far only construction data
    public static final MiscTypeFlag F_MASS = MiscTypeFlag.F_MASS;
    // TODO: Implement me, so far only construction data
    public static final MiscTypeFlag F_CARGO = MiscTypeFlag.F_CARGO;
    // TODO: Implement me, so far only construction data
    public static final MiscTypeFlag F_DUMPER = MiscTypeFlag.F_DUMPER;
    // TODO: Implement me, so far only construction data
    public static final MiscTypeFlag F_MASH = MiscTypeFlag.F_MASH;
    public static final MiscTypeFlag F_BA_EQUIPMENT = MiscTypeFlag.F_BA_EQUIPMENT;
    public static final MiscTypeFlag F_MEK_EQUIPMENT = MiscTypeFlag.F_MEK_EQUIPMENT;
    public static final MiscTypeFlag F_TANK_EQUIPMENT = MiscTypeFlag.F_TANK_EQUIPMENT;
    public static final MiscTypeFlag F_FIGHTER_EQUIPMENT = MiscTypeFlag.F_FIGHTER_EQUIPMENT;
    public static final MiscTypeFlag F_SUPPORT_TANK_EQUIPMENT = MiscTypeFlag.F_SUPPORT_TANK_EQUIPMENT;
    public static final MiscTypeFlag F_PROTOMEK_EQUIPMENT = MiscTypeFlag.F_PROTOMEK_EQUIPMENT;

    // Moved the unit types to the top of the list.
    public static final MiscTypeFlag F_ARMORED_GLOVE = MiscTypeFlag.F_ARMORED_GLOVE;
    public static final MiscTypeFlag F_BASIC_MANIPULATOR = MiscTypeFlag.F_BASIC_MANIPULATOR;
    public static final MiscTypeFlag F_BATTLE_CLAW = MiscTypeFlag.F_BATTLE_CLAW;
    public static final MiscTypeFlag F_AP_MOUNT = MiscTypeFlag.F_AP_MOUNT;
    public static final MiscTypeFlag F_MODULAR_WEAPON_MOUNT = MiscTypeFlag.F_MODULAR_WEAPON_MOUNT;
    public static final MiscTypeFlag F_MAST_MOUNT = MiscTypeFlag.F_MAST_MOUNT;
    public static final MiscTypeFlag F_FUEL = MiscTypeFlag.F_FUEL;
    public static final MiscTypeFlag F_BLUE_SHIELD = MiscTypeFlag.F_BLUE_SHIELD;
    public static final MiscTypeFlag F_BASIC_FIRE_CONTROL = MiscTypeFlag.F_BASIC_FIRE_CONTROL;
    public static final MiscTypeFlag F_ADVANCED_FIRE_CONTROL = MiscTypeFlag.F_ADVANCED_FIRE_CONTROL;
    public static final MiscTypeFlag F_ENDO_COMPOSITE = MiscTypeFlag.F_ENDO_COMPOSITE;
    public static final MiscTypeFlag F_LASER_INSULATOR = MiscTypeFlag.F_LASER_INSULATOR;
    public static final MiscTypeFlag F_LIQUID_CARGO = MiscTypeFlag.F_LIQUID_CARGO;
    public static final MiscTypeFlag F_WATCHDOG = MiscTypeFlag.F_WATCHDOG;
    public static final MiscTypeFlag F_EW_EQUIPMENT = MiscTypeFlag.F_EW_EQUIPMENT;
    public static final MiscTypeFlag F_CCM = MiscTypeFlag.F_CCM;
    public static final MiscTypeFlag F_HITCH = MiscTypeFlag.F_HITCH;
    public static final MiscTypeFlag F_FLOTATION_HULL = MiscTypeFlag.F_FLOTATION_HULL;
    public static final MiscTypeFlag F_LIMITED_AMPHIBIOUS = MiscTypeFlag.F_LIMITED_AMPHIBIOUS;
    public static final MiscTypeFlag F_FULLY_AMPHIBIOUS = MiscTypeFlag.F_FULLY_AMPHIBIOUS;
    public static final MiscTypeFlag F_DUNE_BUGGY = MiscTypeFlag.F_DUNE_BUGGY;
    public static final MiscTypeFlag F_SHOULDER_TURRET = MiscTypeFlag.F_SHOULDER_TURRET;
    public static final MiscTypeFlag F_HEAD_TURRET = MiscTypeFlag.F_HEAD_TURRET;
    public static final MiscTypeFlag F_QUAD_TURRET = MiscTypeFlag.F_QUAD_TURRET;

    /** Encompasses Quad, Head, Shoulder, Pintle and Sponson turrets. */
    public static final MiscTypeFlag F_TURRET = MiscTypeFlag.F_TURRET;

    public static final MiscTypeFlag F_SPACE_ADAPTATION = MiscTypeFlag.F_SPACE_ADAPTATION;
    public static final MiscTypeFlag F_CUTTING_TORCH = MiscTypeFlag.F_CUTTING_TORCH;
    public static final MiscTypeFlag F_OFF_ROAD = MiscTypeFlag.F_OFF_ROAD;
    public static final MiscTypeFlag F_C3SBS = MiscTypeFlag.F_C3SBS;
    public static final MiscTypeFlag F_VTOL_EQUIPMENT = MiscTypeFlag.F_VTOL_EQUIPMENT;
    public static final MiscTypeFlag F_NAVAL_C3 = MiscTypeFlag.F_NAVAL_C3;
    public static final MiscTypeFlag F_MINESWEEPER = MiscTypeFlag.F_MINESWEEPER;
    public static final MiscTypeFlag F_MOBILE_HPG = MiscTypeFlag.F_MOBILE_HPG;
    public static final MiscTypeFlag F_FIELD_KITCHEN = MiscTypeFlag.F_FIELD_KITCHEN;
    public static final MiscTypeFlag F_MOBILE_FIELD_BASE = MiscTypeFlag.F_MOBILE_FIELD_BASE;
    // TODO: add game rules for the following imagers/radars, construction data
    // only
    public static final MiscTypeFlag F_HIRES_IMAGER = MiscTypeFlag.F_HIRES_IMAGER;
    public static final MiscTypeFlag F_HYPERSPECTRAL_IMAGER = MiscTypeFlag.F_HYPERSPECTRAL_IMAGER;
    public static final MiscTypeFlag F_INFRARED_IMAGER = MiscTypeFlag.F_INFRARED_IMAGER;
    public static final MiscTypeFlag F_LOOKDOWN_RADAR = MiscTypeFlag.F_LOOKDOWN_RADAR;

    public static final MiscTypeFlag F_COMMAND_CONSOLE = MiscTypeFlag.F_COMMAND_CONSOLE;
    public static final MiscTypeFlag F_VSTOL_CHASSIS = MiscTypeFlag.F_VSTOL_CHASSIS;
    public static final MiscTypeFlag F_STOL_CHASSIS = MiscTypeFlag.F_STOL_CHASSIS;
    public static final MiscTypeFlag F_SPONSON_TURRET = MiscTypeFlag.F_SPONSON_TURRET;
    public static final MiscTypeFlag F_ARMORED_MOTIVE_SYSTEM = MiscTypeFlag.F_ARMORED_MOTIVE_SYSTEM;
    public static final MiscTypeFlag F_CHASSIS_MODIFICATION = MiscTypeFlag.F_CHASSIS_MODIFICATION;
    public static final MiscTypeFlag F_CHAFF_POD = MiscTypeFlag.F_CHAFF_POD;
    public static final MiscTypeFlag F_DRONE_CARRIER_CONTROL = MiscTypeFlag.F_DRONE_CARRIER_CONTROL;
    public static final MiscTypeFlag F_VARIABLE_SIZE = MiscTypeFlag.F_VARIABLE_SIZE;
    public static final MiscTypeFlag F_BA_MISSION_EQUIPMENT = MiscTypeFlag.F_BA_MISSION_EQUIPMENT;
    public static final MiscTypeFlag F_JET_BOOSTER = MiscTypeFlag.F_JET_BOOSTER;
    public static final MiscTypeFlag F_SENSOR_DISPENSER = MiscTypeFlag.F_SENSOR_DISPENSER;
    public static final MiscTypeFlag F_DRONE_OPERATING_SYSTEM = MiscTypeFlag.F_DRONE_OPERATING_SYSTEM;
    public static final MiscTypeFlag F_RECON_CAMERA = MiscTypeFlag.F_RECON_CAMERA;
    public static final MiscTypeFlag F_COMBAT_VEHICLE_ESCAPE_POD = MiscTypeFlag.F_COMBAT_VEHICLE_ESCAPE_POD;
    public static final MiscTypeFlag F_DETACHABLE_WEAPON_PACK = MiscTypeFlag.F_DETACHABLE_WEAPON_PACK;
    public static final MiscTypeFlag F_HEAT_SENSOR = MiscTypeFlag.F_HEAT_SENSOR;
    public static final MiscTypeFlag F_EXTENDED_LIFE_SUPPORT = MiscTypeFlag.F_EXTENDED_LIFE_SUPPORT;
    public static final MiscTypeFlag F_SPRAYER = MiscTypeFlag.F_SPRAYER;
    public static final MiscTypeFlag F_ELECTRIC_DISCHARGE_ARMOR = MiscTypeFlag.F_ELECTRIC_DISCHARGE_ARMOR;
    public static final MiscTypeFlag F_MECHANICAL_JUMP_BOOSTER = MiscTypeFlag.F_MECHANICAL_JUMP_BOOSTER;
    public static final MiscTypeFlag F_TRAILER_MODIFICATION = MiscTypeFlag.F_TRAILER_MODIFICATION;
    public static final MiscTypeFlag F_LARGE_COMM_SCANNER_SUITE = MiscTypeFlag.F_LARGE_COMM_SCANNER_SUITE;
    public static final MiscTypeFlag F_SMALL_COMM_SCANNER_SUITE = MiscTypeFlag.F_SMALL_COMM_SCANNER_SUITE;
    public static final MiscTypeFlag F_LIGHT_BRIDGE_LAYER = MiscTypeFlag.F_LIGHT_BRIDGE_LAYER;
    public static final MiscTypeFlag F_MEDIUM_BRIDGE_LAYER = MiscTypeFlag.F_MEDIUM_BRIDGE_LAYER;
    public static final MiscTypeFlag F_HEAVY_BRIDGE_LAYER = MiscTypeFlag.F_HEAVY_BRIDGE_LAYER;
    public static final MiscTypeFlag F_BA_SEARCHLIGHT = MiscTypeFlag.F_BA_SEARCHLIGHT;
    public static final MiscTypeFlag F_BOOBY_TRAP = MiscTypeFlag.F_BOOBY_TRAP;
    public static final MiscTypeFlag F_SPLITABLE = MiscTypeFlag.F_CAN_BE_SPlIT_ACROSS_CRITICAL_SLOTS;
    public static final MiscTypeFlag F_REFUELING_DROGUE = MiscTypeFlag.F_REFUELING_DROGUE;
    public static final MiscTypeFlag F_BULLDOZER = MiscTypeFlag.F_BULLDOZER;
    public static final MiscTypeFlag F_EXTERNAL_STORES_HARDPOINT = MiscTypeFlag.F_EXTERNAL_STORES_HARDPOINT;
    public static final MiscTypeFlag F_COMPACT_HEAT_SINK = MiscTypeFlag.F_COMPACT_HEAT_SINK;
    public static final MiscTypeFlag F_MANIPULATOR = MiscTypeFlag.F_MANIPULATOR;
    public static final MiscTypeFlag F_CARGO_LIFTER = MiscTypeFlag.F_CARGO_LIFTER;
    public static final MiscTypeFlag F_PINTLE_TURRET = MiscTypeFlag.F_PINTLE_TURRET;
    public static final MiscTypeFlag F_IS_DOUBLE_HEAT_SINK_PROTOTYPE = MiscTypeFlag.F_IS_DOUBLE_HEAT_SINK_PROTOTYPE;
    public static final MiscTypeFlag F_NAVAL_TUG_ADAPTOR = MiscTypeFlag.F_NAVAL_TUG_ADAPTOR;
    public static final MiscTypeFlag F_AMPHIBIOUS = MiscTypeFlag.F_AMPHIBIOUS;
    public static final MiscTypeFlag F_PROP = MiscTypeFlag.F_PROP;
    public static final MiscTypeFlag F_ULTRA_LIGHT = MiscTypeFlag.F_ULTRA_LIGHT;
    public static final MiscTypeFlag F_SPACE_MINE_DISPENSER = MiscTypeFlag.F_SPACE_MINE_DISPENSER;
    public static final MiscTypeFlag F_VEHICLE_MINE_DISPENSER = MiscTypeFlag.F_VEHICLE_MINE_DISPENSER;
    public static final MiscTypeFlag F_LIGHT_FERRO = MiscTypeFlag.F_LIGHT_FERRO;
    public static final MiscTypeFlag F_HEAVY_FERRO = MiscTypeFlag.F_HEAVY_FERRO;
    public static final MiscTypeFlag F_FERRO_FIBROUS_PROTO = MiscTypeFlag.F_FERRO_FIBROUS_PROTO;
    public static final MiscTypeFlag F_REINFORCED = MiscTypeFlag.F_REINFORCED;
    public static final MiscTypeFlag F_COMPOSITE = MiscTypeFlag.F_COMPOSITE;
    public static final MiscTypeFlag F_INDUSTRIAL_STRUCTURE = MiscTypeFlag.F_INDUSTRIAL_STRUCTURE;
    public static final MiscTypeFlag F_ENDO_STEEL_PROTO = MiscTypeFlag.F_ENDO_STEEL_PROTO;
    public static final MiscTypeFlag F_INDUSTRIAL_ARMOR = MiscTypeFlag.F_INDUSTRIAL_ARMOR;
    public static final MiscTypeFlag F_HEAVY_INDUSTRIAL_ARMOR = MiscTypeFlag.F_HEAVY_INDUSTRIAL_ARMOR;
    public static final MiscTypeFlag F_PRIMITIVE_ARMOR = MiscTypeFlag.F_PRIMITIVE_ARMOR;
    public static final MiscTypeFlag F_HARDENED_ARMOR = MiscTypeFlag.F_HARDENED_ARMOR;
    public static final MiscTypeFlag F_COMMERCIAL_ARMOR = MiscTypeFlag.F_COMMERCIAL_ARMOR;
    public static final MiscTypeFlag F_C3EM = MiscTypeFlag.F_C3EM;
    public static final MiscTypeFlag F_ANTI_PENETRATIVE_ABLATIVE = MiscTypeFlag.F_ANTI_PENETRATIVE_ABLATIVE;
    public static final MiscTypeFlag F_HEAT_DISSIPATING = MiscTypeFlag.F_HEAT_DISSIPATING;
    public static final MiscTypeFlag F_IMPACT_RESISTANT = MiscTypeFlag.F_IMPACT_RESISTANT;
    public static final MiscTypeFlag F_BALLISTIC_REINFORCED = MiscTypeFlag.F_BALLISTIC_REINFORCED;
    public static final MiscTypeFlag F_HARJEL_II = MiscTypeFlag.F_HARJEL_II;
    public static final MiscTypeFlag F_HARJEL_III = MiscTypeFlag.F_HARJEL_III;
    public static final MiscTypeFlag F_RADICAL_HEATSINK = MiscTypeFlag.F_RADICAL_HEATSINK;
    public static final MiscTypeFlag F_BA_MANIPULATOR = MiscTypeFlag.F_BA_MANIPULATOR;
    public static final MiscTypeFlag F_NOVA = MiscTypeFlag.F_NOVA;
    public static final MiscTypeFlag F_BOMB_BAY = MiscTypeFlag.F_BOMB_BAY;
    public static final MiscTypeFlag F_LIGHT_FLUID_SUCTION_SYSTEM = MiscTypeFlag.F_LIGHT_FLUID_SUCTION_SYSTEM;
    public static final MiscTypeFlag F_MONOCYCLE = MiscTypeFlag.F_MONOCYCLE;
    public static final MiscTypeFlag F_BICYCLE = MiscTypeFlag.F_BICYCLE;
    public static final MiscTypeFlag F_CONVERTIBLE = MiscTypeFlag.F_CONVERTIBLE;
    public static final MiscTypeFlag F_BATTLEMEK_NIU = MiscTypeFlag.F_BATTLEMEK_NIU;
    public static final MiscTypeFlag F_DNI_COCKPIT_MOD = MiscTypeFlag.F_DNI_COCKPIT_MOD;
    public static final MiscTypeFlag F_DAMAGE_INTERRUPT_CIRCUIT = MiscTypeFlag.F_DAMAGE_INTERRUPT_CIRCUIT;
    public static final MiscTypeFlag F_SNOWMOBILE = MiscTypeFlag.F_SNOWMOBILE;
    public static final MiscTypeFlag F_LADDER = MiscTypeFlag.F_LADDER;
    public static final MiscTypeFlag F_LIFEBOAT = MiscTypeFlag.F_LIFEBOAT;
    public static final MiscTypeFlag F_FLUID_SUCTION_SYSTEM = MiscTypeFlag.F_FLUID_SUCTION_SYSTEM;
    public static final MiscTypeFlag F_HYDROFOIL = MiscTypeFlag.F_HYDROFOIL;
    public static final MiscTypeFlag F_SUBMERSIBLE = MiscTypeFlag.F_SUBMERSIBLE;

    // Flag for BattleArmor Modular Equipment Adaptor
    public static final MiscTypeFlag F_BA_MEA = MiscTypeFlag.F_BA_MEA;

    // Flag for Infantry Equipment
    public static final MiscTypeFlag F_INF_EQUIPMENT = MiscTypeFlag.F_INF_EQUIPMENT;
    public static final MiscTypeFlag F_ANTI_MEK_GEAR = MiscTypeFlag.F_ANTI_MEK_GEAR;
    public static final MiscTypeFlag F_SCM = MiscTypeFlag.F_SCM;
    public static final MiscTypeFlag F_VIRAL_JAMMER_HOMING = MiscTypeFlag.F_VIRAL_JAMMER_HOMING;
    public static final MiscTypeFlag F_VIRAL_JAMMER_DECOY = MiscTypeFlag.F_VIRAL_JAMMER_DECOY;
    public static final MiscTypeFlag F_DRONE_CONTROL_CONSOLE = MiscTypeFlag.F_DRONE_CONTROL_CONSOLE;
    public static final MiscTypeFlag F_RISC_LASER_PULSE_MODULE = MiscTypeFlag.F_RISC_LASER_PULSE_MODULE;
    public static final MiscTypeFlag F_REMOTE_DRONE_COMMAND_CONSOLE = MiscTypeFlag.F_REMOTE_DRONE_COMMAND_CONSOLE;
    public static final MiscTypeFlag F_EMERGENCY_COOLANT_SYSTEM = MiscTypeFlag.F_EMERGENCY_COOLANT_SYSTEM;
    public static final MiscTypeFlag F_BADC = MiscTypeFlag.F_BADC;
    public static final MiscTypeFlag F_REUSABLE = MiscTypeFlag.F_REUSABLE;

    public static final MiscTypeFlag F_BLOODHOUND = MiscTypeFlag.F_BLOODHOUND;
    public static final MiscTypeFlag F_ARMOR_KIT = MiscTypeFlag.F_ARMOR_KIT;

    // Flags for Large Craft Systems
    public static final MiscTypeFlag F_STORAGE_BATTERY = MiscTypeFlag.F_STORAGE_BATTERY;
    public static final MiscTypeFlag F_LIGHT_SAIL = MiscTypeFlag.F_LIGHT_SAIL;

    // Prototype Stuff
    public static final MiscTypeFlag F_ARTEMIS_PROTO = MiscTypeFlag.F_ARTEMIS_PROTO;
    public static final MiscTypeFlag F_CASEP = MiscTypeFlag.F_CASE_P;

    public static final MiscTypeFlag F_VEEDC = MiscTypeFlag.F_VEE_DC;
    public static final MiscTypeFlag F_SC_EQUIPMENT = MiscTypeFlag.F_SC_EQUIPMENT;
    public static final MiscTypeFlag F_DS_EQUIPMENT = MiscTypeFlag.F_DS_EQUIPMENT;
    public static final MiscTypeFlag F_JS_EQUIPMENT = MiscTypeFlag.F_JS_EQUIPMENT;
    public static final MiscTypeFlag F_WS_EQUIPMENT = MiscTypeFlag.F_WS_EQUIPMENT;
    public static final MiscTypeFlag F_SS_EQUIPMENT = MiscTypeFlag.F_SS_EQUIPMENT;
    public static final MiscTypeFlag F_CAPITAL_ARMOR = MiscTypeFlag.F_CAPITAL_ARMOR;
    public static final MiscTypeFlag F_FERRO_CARBIDE = MiscTypeFlag.F_FERRO_CARBIDE;
    public static final MiscTypeFlag F_IMP_FERRO = MiscTypeFlag.F_IMP_FERRO;
    // Not usable by small support vehicles
    public static final MiscTypeFlag F_HEAVY_EQUIPMENT = MiscTypeFlag.F_HEAVY_EQUIPMENT;
    // Drone Equipment for Large Craft
    public static final MiscTypeFlag F_SRCS = MiscTypeFlag.F_SRCS;
    public static final MiscTypeFlag F_SASRCS = MiscTypeFlag.F_SASRCS;
    public static final MiscTypeFlag F_CASPAR = MiscTypeFlag.F_CASPAR;
    public static final MiscTypeFlag F_CASPAR_II = MiscTypeFlag.F_CASPAR_II;
    public static final MiscTypeFlag F_ATAC = MiscTypeFlag.F_ATAC;
    public static final MiscTypeFlag F_DTAC = MiscTypeFlag.F_DTAC;
    public static final MiscTypeFlag F_SDS_DESTRUCT = MiscTypeFlag.F_SDS_DESTRUCT;
    public static final MiscTypeFlag F_SDS_JAMMER = MiscTypeFlag.F_SDS_JAMMER;
    public static final MiscTypeFlag F_LF_STORAGE_BATTERY = MiscTypeFlag.F_LF_STORAGE_BATTERY;
    public static final MiscTypeFlag F_PROTOMEK_MELEE = MiscTypeFlag.F_PROTOMEK_MELEE;
    public static final MiscTypeFlag F_EXTERNAL_POWER_PICKUP = MiscTypeFlag.F_EXTERNAL_POWER_PICKUP;
    public static final MiscTypeFlag F_RAM_PLATE = MiscTypeFlag.F_RAM_PLATE;
    public static final MiscTypeFlag F_PROTOTYPE = MiscTypeFlag.F_PROTOTYPE;
    // Fortify Equipment
    public static final MiscTypeFlag F_TRENCH_CAPABLE = MiscTypeFlag.F_TRENCH_CAPABLE;
    public static final MiscTypeFlag F_SUPPORT_VEE_BAR_ARMOR = MiscTypeFlag.F_SUPPORT_VEE_BAR_ARMOR;

    public static final MiscTypeFlag F_CHAIN_DRAPE = MiscTypeFlag.F_CHAIN_DRAPE;
    public static final MiscTypeFlag F_CHAIN_DRAPE_CAPE = MiscTypeFlag.F_CHAIN_DRAPE_CAPE;
    public static final MiscTypeFlag F_CHAIN_DRAPE_APRON = MiscTypeFlag.F_CHAIN_DRAPE_APRON;
    public static final MiscTypeFlag F_CHAIN_DRAPE_PONCHO = MiscTypeFlag.F_CHAIN_DRAPE_PONCHO;

    public static final MiscTypeFlag F_WEAPON_ENHANCEMENT = MiscTypeFlag.F_WEAPON_ENHANCEMENT;
    public static final MiscTypeFlag F_LAM_FUEL_TANK = MiscTypeFlag.F_LAM_FUEL_TANK;

    public static final String S_ACTIVE_SHIELD = "Active";
    public static final String S_PASSIVE_SHIELD = "Passive";
    public static final String S_NO_SHIELD = "None";

    public static final String S_HARJEL_II_2F0R = "2F/0R";
    public static final String S_HARJEL_II_1F1R = "1F/1R";
    public static final String S_HARJEL_II_0F2R = "0F/2R";

    public static final String S_HARJEL_III_4F0R = "4F/0R";
    public static final String S_HARJEL_III_3F1R = "3F/1R";
    public static final String S_HARJEL_III_2F2R = "2F/2R";
    public static final String S_HARJEL_III_1F3R = "1F/3R";
    public static final String S_HARJEL_III_0F4R = "0F/4R";

    // New stuff for shields
    private int baseDamageAbsorptionRate = 0;
    private int baseDamageCapacity = 0;

    protected boolean industrial = false;

    // New stuff for infantry kits
    private double damageDivisor = 1.0;

    /** Creates new MiscType */
    public MiscType() {
    }

    @Override
    public boolean hasFlag(EquipmentFlag flag) {
        if (flag instanceof MiscTypeFlag) {
            return super.hasFlag(flag);
        } else {
            LOGGER.warn("Incorrect flag check: tested {} instead of MiscTypeFlag",
                  flag.getClass().getSimpleName(),
                  new Throwable("Incorrect flag tested " +
                        flag.getClass().getSimpleName() +
                        " instead of " +
                        "MiscTypeFlag"));
            return false;
        }
    }

    public int getBaseDamageAbsorptionRate() {
        return baseDamageAbsorptionRate;
    }

    public int getBaseDamageCapacity() {
        return baseDamageCapacity;
    }

    public boolean isBoobyTrap() {
        return hasFlag(F_BOOBY_TRAP);
    }

    /**
     * @return The equipment whose turret the given equipment is in: a weapon enhancement is in its weapon's turret,
     *       however the unit file marks it, as TO:AUE p.148 requires of a PPC capacitor; it then counts toward the
     *       turret's weight (TO:AUE p.158)
     */
    private static Mounted<?> turretMount(Mounted<?> mounted) {
        Mounted<?> weapon = mounted.getLinked();
        return (isWeaponEnhancement(mounted.getType()) && (weapon != null)) ? weapon : mounted;
    }

    /**
     * @return True for the equipment that is attached to a single weapon: Artemis and Apollo fire control systems,
     *       PPC capacitors, laser insulators and RISC laser pulse modules
     */
    public static boolean isWeaponEnhancement(EquipmentType type) {
        return (type instanceof MiscType) && type.hasFlag(F_WEAPON_ENHANCEMENT);
    }

    public boolean isVibroblade() {
        return hasFlag(F_CLUB)
              && hasAnyFlag(
              MiscTypeFlag.S_VIBRO_LARGE,
              MiscTypeFlag.S_VIBRO_MEDIUM,
              MiscTypeFlag.S_VIBRO_SMALL);
    }

    public boolean isIndustrial() {
        return industrial;
    }

    public double getDamageDivisor() {
        return damageDivisor;
    }

    private String sizeSuffix(double size, boolean shortName) {
        if (hasFlag(F_VARIABLE_SIZE)) {
            if (is(EquipmentTypeLookup.MECHANICAL_JUMP_BOOSTER)) {
                return " (%d MP)".formatted((int) size);
            } else if (hasFlag(MiscType.F_DRONE_CARRIER_CONTROL) ||
                  hasFlag(MiscType.F_ATAC) ||
                  hasFlag(MiscType.F_DTAC)) {
                return String.format(" (%d %s)",
                      (int) size,
                      size > 1 ? Messages.getString("MiscType.drones") : Messages.getString("MiscType.drone"));
            } else if (hasFlag(MiscType.F_MASH)) {
                return String.format(" (%d %s)",
                      (int) size,
                      size > 1 ? Messages.getString("MiscType.theaters") : Messages.getString("MiscType.theater"));
            } else if (hasFlag(MiscType.F_LADDER)) {
                return String.format(" (%d m)", (int) size);
            } else if (hasFlag(MiscType.F_BA_MISSION_EQUIPMENT)) {
                return String.format(" (%d kg)", (int) size);
            } else if (shortName) {
                // Don't show decimal when not required
                return String.format(": %st", NumberFormat.getInstance().format(size));
            } else {
                return String.format(" (%s %s)",
                      NumberFormat.getInstance().format(size),
                      size == 1 ? Messages.getString("MiscType.ton") : Messages.getString("MiscType.tons"));
            }
        }
        return "";
    }

    @Override
    public boolean isVariableSize() {
        return hasFlag(F_VARIABLE_SIZE);
    }

    @Override
    public Double variableStepSize() {
        if (hasFlag(F_CARGO) || hasFlag(F_LIQUID_CARGO) || hasFlag(F_CARGO_LIFTER)) {
            return 0.5;
        } else if (hasFlag(F_LADDER)) {
            return 20.0;
        }
        return super.variableStepSize();
    }

    @Override
    public String getName(double size) {
        return getName() + sizeSuffix(size, false);
    }

    @Override
    public String getShortName(double size) {
        return getShortName() + sizeSuffix(size, true);
    }

    @Override
    public String getDesc(double size) {
        return getDesc() + sizeSuffix(size, false);
    }

    @Override
    public double getTonnage(Entity entity, int location, double size) {
        return getTonnage(entity, location, size, RoundWeight.STANDARD);
    }

    @Override
    public double getTonnage(Entity entity, int location, double size, RoundWeight defaultRounding) {
        if ((tonnage != TONNAGE_VARIABLE) || (entity == null)) {
            return tonnage;
        }
        // check for known formulas
        if (hasFlag(F_JUMP_JET) || hasFlag(F_UMU)) {
            return getJumpJetTonnage(entity, location);
        } else if (hasFlag(F_PARTIAL_WING) && hasFlag(F_MEK_EQUIPMENT)) {
            if (isClan()) {
                return defaultRounding.round(entity.getWeight() * 0.05, entity);
            } else {
                return defaultRounding.round(entity.getWeight() * 0.07, entity);
            }
        } else if (hasFlag(F_PARTIAL_WING) && hasFlag(F_PROTOMEK_EQUIPMENT)) {
            return RoundWeight.nearestKg(entity.getWeight() / 5.0);
        } else if (hasFlag(F_CHAIN_DRAPE)) {
            return RoundWeight.nextHalfTon(entity.getWeight() / 10.0);
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_HATCHET)) {
            return RoundWeight.nextTon(entity.getWeight() / 15.0);
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_LANCE)) {
            return RoundWeight.nextTon(entity.getWeight() / 20.0);
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_SWORD)) {
            return defaultRounding.round(entity.getWeight() / 20.0, entity);
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_MACE)) {
            return RoundWeight.nextTon(entity.getWeight() / 10.0);
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_RETRACTABLE_BLADE)) {
            return 0.5 + defaultRounding.round(entity.getWeight() / 20.0, entity);
        } else if (hasFlag(F_JET_BOOSTER)) {
            // CAW: Moved to before F_MASC to ensure this weight calc is used
            // for VTOL Jet Boosters (which have both flags set)
            // pg 350, TO
            // 10% of engine weight rounded to the nearest half ton
            Engine e = entity.getEngine();
            if (e == null) {
                return 0;
            }
            return defaultRounding.round(e.getWeightEngine(entity, defaultRounding) / 10.0, entity);
        } else if (hasFlag(F_MASC)) {
            if (entity instanceof ProtoMek) {
                return RoundWeight.nearestKg(entity.getWeight() * 0.025);
            } else {
                if (hasFlag(MiscTypeFlag.S_SUPERCHARGER)) {
                    Engine e = entity.getEngine();
                    if (e == null) {
                        return 0;
                    }
                    // pg 344, TO
                    // 10% of engine weight
                    return defaultRounding.round(e.getWeightEngine(entity, defaultRounding) / 10.0, entity);
                }

                return Math.max(RoundWeight.nearestTon(entity.getWeight() * (isClan() ? 0.04 : 0.05)), 1);
            }
        } else if (hasFlag(F_QUAD_TURRET) || hasFlag(F_SHOULDER_TURRET) || hasFlag(F_HEAD_TURRET)) {
            // Turrets weight 10% of the weight of equipment in them, not counting Heat
            // Sinks, Ammo and Armor
            int locationToCheck = location;
            if (hasFlag(F_HEAD_TURRET)) {
                locationToCheck = Mek.LOC_HEAD;
            }
            double equipmentWeight = 0;
            for (Mounted<?> m : entity.getEquipment()) {
                if ((m.getLocation() == locationToCheck) &&
                      turretMount(m).isMekTurretMounted() &&
                      !(m.getType() instanceof AmmoType) &&
                      !((m.getType() instanceof MiscType) && m.getType().hasFlag(MiscType.F_HEAT_SINK)) &&
                      (EquipmentType.getArmorType(m.getType()) == EquipmentType.T_ARMOR_UNKNOWN)) {
                    equipmentWeight += m.getTonnage();
                }
            }
            // round to half ton
            return defaultRounding.round(equipmentWeight / 10.0, entity);
        } else if (hasFlag(F_SPONSON_TURRET)) {
            // For omni vehicles, this should be set as part of the base chassis.
            if ((entity.isOmni() &&
                  (entity instanceof Tank) &&
                  ((Tank) entity).getBaseChassisSponsonPintleWeight() >= 0)) {
                // Split between the two mounts
                return ((Tank) entity).getBaseChassisSponsonPintleWeight() /
                      entity.countWorkingMisc(MiscType.F_SPONSON_TURRET);
            }
            /*
             * The sponson turret mechanism is equal to 10% of the weight of mounted
             * equipment, rounded
             * up to the half ton. Since the turrets come in pairs, splitting the weight
             * between them
             * may result in a quarter-ton result for a single turret, but the overall unit
             * weight will
             * be correct.
             */
            double equipmentWeight = 0;
            for (Mounted<?> m : entity.getEquipment()) {
                if (turretMount(m).isSponsonTurretMounted() &&
                      !(m.getType() instanceof AmmoType) &&
                      !((m.getType() instanceof MiscType) && m.getType().hasFlag(MiscType.F_HEAT_SINK)) &&
                      (EquipmentType.getArmorType(m.getType()) == EquipmentType.T_ARMOR_UNKNOWN)) {
                    equipmentWeight += m.getTonnage();
                }
            }
            return defaultRounding.round(equipmentWeight / 10.0, entity) /
                  entity.countWorkingMisc(MiscType.F_SPONSON_TURRET);
        } else if (hasFlag(F_PINTLE_TURRET)) {
            // Pintle turret weight may be set as a fixed weight. Split the weight evenly among the mounts to assure the total weight is
            // correct. According to BT 35024, Handbook House Davion, p.198 and
            // https://bg.battletech.com/forums/index.php/topic,77622.0.html,
            // pintle turrets can be designed as empty with a fixed weight even on SV that are not Omni.
            if ((entity instanceof Tank tank) && (tank.getBaseChassisSponsonPintleWeight() >= 0)) {
                return tank.getBaseChassisSponsonPintleWeight() / entity.countMisc(EquipmentTypeLookup.PINTLE_TURRET);
            }
            double weaponWeight = 0;
            // 5% of linked weapons' weight
            for (Mounted<?> m : entity.getWeaponList()) {
                if (m.isPintleTurretMounted() && (m.getLocation() == location)) {
                    weaponWeight += m.getTonnage();
                }
            }
            return defaultRounding.round(weaponWeight / 20.0, entity);
        } else if (hasFlag(F_ARMORED_MOTIVE_SYSTEM)) {
            if (isClan()) {
                return defaultRounding.round(entity.getWeight() * 0.1, entity);
            } else {
                return defaultRounding.round(entity.getWeight() * 0.15, entity);
            }
        } else if (hasFlag(F_TARGETING_COMPUTER)) {
            double relevantEquipmentWeight = targetingComputerRelevantEquipmentWeight(entity);
            return RoundWeight.nextTon(relevantEquipmentWeight / (isClan() ? 5.0 : 4.0));

        } else if (hasFlag(MiscType.F_FERRO_FIBROUS) || hasFlag(MiscType.F_FERRO_FIBROUS_PROTO)) {
            double tons = 0.0;
            if (!entity.hasPatchworkArmor()) {
                if (entity.isClanArmor(1)) {
                    tons = entity.getTotalOArmor() / (16 * 1.2f);
                } else {
                    tons = entity.getTotalOArmor() / (16 * 1.12f);
                }
                tons = defaultRounding.round(tons, entity);
            }
            return tons;
        } else if (hasFlag(MiscType.F_LIGHT_FERRO)) {
            double tons = 0;
            if (!entity.hasPatchworkArmor()) {
                tons = entity.getTotalOArmor() / (16 * 1.06f);
                tons = defaultRounding.round(tons, entity);
            }
            return tons;
        } else if (hasFlag(MiscType.F_HEAVY_FERRO)) {
            double tons = 0;
            if (!entity.hasPatchworkArmor()) {
                tons = entity.getTotalOArmor() / (16 * 1.24f);
                tons = defaultRounding.round(tons, entity);
            }
            return tons;
        } else if (hasFlag(MiscType.F_FERRO_LAMELLOR)) {
            double tons = 0;
            if (!entity.hasPatchworkArmor()) {
                tons = entity.getTotalOArmor() / (16 * 0.875f);
                tons = defaultRounding.round(tons, entity);
            }
            return tons;
        } else if (hasFlag(MiscType.F_INDUSTRIAL_STRUCTURE)) {
            return defaultRounding.round(entity.getWeight() * 0.2, entity);
        } else if (hasFlag(F_ENDO_STEEL) || hasFlag(F_ENDO_STEEL_PROTO) || hasFlag(MiscType.F_COMPOSITE)) {
            return defaultRounding.round(entity.getWeight() * 0.05, entity);
        } else if (hasFlag(MiscType.F_REINFORCED)) {
            return defaultRounding.round(entity.getWeight() * 0.2, entity);
        } else if (hasFlag(F_ENDO_COMPOSITE)) {
            return defaultRounding.round(entity.getWeight() * 0.075, entity);
        } else if (hasFlag(F_DUNE_BUGGY)) {
            return entity.getWeight() / 10.0f;
        } else if (hasFlag(F_ENVIRONMENTAL_SEALING)) {
            if (entity.isSupportVehicle()) {
                // SV Chassis mods are accounted for in the structure weight
                return 0;
            } else {
                return RoundWeight.standard(entity.getWeight() / 10.0, entity);
            }

            // Per TO Pg 413 BA Mechanical Jump Boosters weight is 2 times jump
            // movement.
            // but Mechanical Boosters only add 1 Jump MP. So the weight
            // calculations
            // below are calculated according to that 1 Jump MP they give.
        } else if (hasFlag(F_MECHANICAL_JUMP_BOOSTER)) {
            if ((entity.getWeightClass() == EntityWeightClass.WEIGHT_ULTRA_LIGHT) ||
                  (entity.getWeightClass() == EntityWeightClass.WEIGHT_LIGHT)) {
                return 2.0 * .025;
            } else if (entity.getWeightClass() == EntityWeightClass.WEIGHT_MEDIUM) {
                return 2.0 * .05;
            } else if (entity.getWeightClass() == EntityWeightClass.WEIGHT_HEAVY) {
                return 2.0 * .125;
            } else if (entity.getWeightClass() == EntityWeightClass.WEIGHT_ASSAULT) {
                return 2.0 * .250;
            }
        } else if (hasFlag(F_JUMP_BOOSTER)) {
            // This is the 'Mek mechanical jump booster. The BA jump booster has the same flag but
            // has a fixed weight so doesn't get to this point.
            return defaultRounding.round((entity.getWeight() * size) * 0.05, entity);
        } else if ((hasFlag(F_HAND_WEAPON) && hasFlag(MiscTypeFlag.S_CLAW)) || hasFlag(F_TALON)) {
            return RoundWeight.nextTon(entity.getWeight() / 15.0);
        } else if (hasFlag(F_ACTUATOR_ENHANCEMENT_SYSTEM)) {
            if (entity.entityIsQuad()) {
                return defaultRounding.round(entity.getWeight() / 50.0, entity);
            } else {
                return defaultRounding.round(entity.getWeight() / 35.0, entity);
            }
        } else if (hasFlag(F_TRACKS)) {
            if (hasFlag(MiscTypeFlag.S_QUADVEE_WHEELS)) {
                return defaultRounding.round(entity.getWeight() * 0.15, entity);
            } else {
                return defaultRounding.round(entity.getWeight() * 0.1, entity);
            }
        } else if (hasFlag(F_LIMITED_AMPHIBIOUS)) {
            return defaultRounding.round(entity.getWeight() / 25.0, entity);
        } else if (hasFlag(F_FULLY_AMPHIBIOUS)) {
            return defaultRounding.round(entity.getWeight() / 10.0, entity);
        } else if (hasFlag(F_BASIC_FIRE_CONTROL) || hasFlag(F_ADVANCED_FIRE_CONTROL)) {
            // Omni support vees have a fixed weight for the chassis, which may be
            // higher than what is required for the current configuration
            if (entity.getBaseChassisFireConWeight() > 0) {
                return entity.getBaseChassisFireConWeight();
            }
            // 5% of weapon weight
            double weaponWeight = 0;
            // Don't count weight of AMS or light (e.g. non-support infantry) weapons
            for (Mounted<?> mount : entity.getWeaponList()) {
                if (!mount.getType().hasFlag(WeaponType.F_AMS) &&
                      (!mount.getType().hasFlag(WeaponType.F_INFANTRY) ||
                            mount.getType().hasFlag(WeaponType.F_INF_SUPPORT))) {
                    weaponWeight += mount.getTonnage();
                }
            }
            double weight = weaponWeight / (hasFlag(F_BASIC_FIRE_CONTROL) ? 20.0 : 10.0);
            return defaultRounding.round(weight, entity);
        } else if (hasFlag(F_BOOBY_TRAP)) {
            return defaultRounding.round(entity.getWeight() / 10.0, entity);
        } else if (hasFlag(F_DRONE_CARRIER_CONTROL)) {
            return 2 + size * 0.5;
        } else if (hasFlag(MiscType.F_DRONE_OPERATING_SYSTEM)) {
            // 10% of the weight, plus 0.5 tons for the extra sensors
            return (entity.getWeight() / 10) + 0.5;
        } else if (hasFlag(MiscType.F_NAVAL_TUG_ADAPTOR)) {
            return (100 + ((entity.getWeight() * 0.1)));
        } else if (hasFlag(MiscType.F_LIGHT_FLUID_SUCTION_SYSTEM)) {
            if (entity instanceof Tank) {
                return 0.015;
            } else if (entity instanceof Mek) {
                return 0.5;
            }
        } else if (hasFlag(MiscType.F_LIGHT_SAIL)) {
            return (entity.getWeight() / 10);
        } else if (hasFlag(MiscType.F_LF_STORAGE_BATTERY)) {
            return (entity.getWeight() / 100);
        } else if (hasFlag(MiscType.F_NAVAL_C3)) {
            return (entity.getWeight() * .01);
        } else if (hasFlag(MiscType.F_SRCS) || hasFlag(F_SASRCS)) {
            if (entity.getWeight() >= 10) {
                double pct = 0.05;
                if (entity.hasETypeFlag(Entity.ETYPE_DROPSHIP) || entity.hasETypeFlag(Entity.ETYPE_SPACE_STATION)) {
                    pct = 0.07;
                } else if (entity.hasETypeFlag(Entity.ETYPE_JUMPSHIP)) {
                    pct = 0.1;
                }
                if (hasFlag(MiscTypeFlag.S_IMPROVED)) {
                    pct += hasFlag(F_SASRCS) ? 0.01 : 0.02;
                } else if (hasFlag(MiscTypeFlag.S_ELITE)) { // only shielded
                    pct += 0.03;
                }
                // JumpShip is based on non-drive weight and rounded to ton
                if (entity.hasETypeFlag(Entity.ETYPE_JUMPSHIP)) {
                    return RoundWeight.nextTon((entity.getWeight() - ((Jumpship) entity).getJumpDriveWeight()) * pct);
                }
                return defaultRounding.round(entity.getWeight() * pct, entity);
            } else if (hasFlag(MiscTypeFlag.S_IMPROVED)) {
                return 1.0; // no weight for the base system for units < 10 tons, +1 for improved, elite not
                // allowed
            } else {
                return 0;
            }
        } else if (hasFlag(MiscType.F_CASPAR)) {
            double pct = 0.05; // Value for small craft
            if (entity.hasETypeFlag(Entity.ETYPE_DROPSHIP)) {
                pct = 0.04;
            } else if (entity.hasETypeFlag(Entity.ETYPE_SPACE_STATION)) {
                pct = 0.08;
            } else if (entity.hasETypeFlag(Entity.ETYPE_WARSHIP)) {
                pct = 0.06;
            }
            if (hasFlag(MiscTypeFlag.S_IMPROVED)) {
                // Add 2% for small craft, 4% for others
                if (pct == 0.05) {
                    pct = 0.07;
                } else {
                    pct += 0.04;
                }
            }
            if (entity.hasETypeFlag(Entity.ETYPE_JUMPSHIP)) {
                return RoundWeight.nextTon(entity.getWeight() * pct);
            } else {
                return defaultRounding.round(entity.getWeight() * pct, entity);
            }
        } else if (hasFlag(MiscType.F_CASPAR_II)) {
            double pct = 0.06; // Value for small craft
            if (entity.hasETypeFlag(Entity.ETYPE_DROPSHIP)) {
                pct = 0.08;
            } else if (entity.hasETypeFlag(Entity.ETYPE_SPACE_STATION)) {
                pct = 0.1;
            } else if (entity.hasETypeFlag(Entity.ETYPE_WARSHIP)) {
                pct = 0.12;
            }
            if (hasFlag(MiscTypeFlag.S_IMPROVED)) {
                // Add 2% for small craft, 4% for others
                if (pct == 0.06) {
                    pct = 0.08;
                } else {
                    pct += 0.04;
                }
            }
            if (entity.hasETypeFlag(Entity.ETYPE_JUMPSHIP)) {
                return RoundWeight.nextTon(entity.getWeight() * pct);
            } else {
                return defaultRounding.round(entity.getWeight() * pct, entity);
            }
        } else if (hasFlag(MiscType.F_ATAC)) {
            double tWeight = defaultRounding.round(entity.getWeight() * 0.02, entity);
            return Math.min(tWeight, 50000) + size * 150.0;
        } else if (hasFlag(MiscType.F_DTAC)) {
            return defaultRounding.round(entity.getWeight() * 0.03, entity) + size * 150.0;
        } else if (hasFlag(MiscType.F_SDS_DESTRUCT)) {
            return Math.min(RoundWeight.nextTon(entity.getWeight() * 0.1), 10000);
        } else if (hasFlag(MiscType.F_MASH)) {
            // Each additional theater weighs 1.0 ton. The core component weighs 3.5,
            // including
            // a theater.
            return 2.5 + size;
        } else if (hasFlag(MiscType.F_MAGNETIC_CLAMP) && hasFlag(MiscType.F_PROTOMEK_EQUIPMENT)) {
            if (entity.getWeight() < 6) {
                return 0.25;
            } else if (entity.getWeight() < 10) {
                return 0.5;
            } else {
                return 1.0;
            }
        } else if (hasFlag(MiscType.F_FUEL)) {
            if (entity.hasEngine()) {
                return defaultRounding.round(entity.getEngine().getWeightEngine(entity) * 0.1, entity);
            } else {
                return 0.0;
            }
        } else if (hasFlag(F_CARGO) || hasFlag(F_LIQUID_CARGO) || hasFlag(F_COMMUNICATIONS)) {
            return defaultRounding.round(size, entity);
        } else if (hasFlag(F_LADDER)) {
            // 0.1 tons per 20 meters
            return RoundWeight.nearestKg(size / 200.0);
        } else if (is(EquipmentTypeLookup.BA_MANIPULATOR_CARGO_LIFTER)) {
            return 0.030 * Math.ceil(size * 2);
        } else if (hasFlag(F_BA_MISSION_EQUIPMENT)) {
            // Size is weight in kg
            return RoundWeight.nearestKg(size / 1000.0);
        } else if (hasFlag(F_RAM_PLATE)) {
            return RoundWeight.nextTon(entity.getWeight() / 10.0);
        }
        // okay, I'm out of ideas
        return 1.0f;
    }

    private double getJumpJetTonnage(Entity entity, int location) {
        double unitTonnage = entity.getWeight();
        if ((entity instanceof Mek mek) && mek.isFrankenMek() && (location >= 0) && (location < mek.locations())) {
            // The tonnage of jump jets on a FrankenMek is derived from the tonnage of the structure in the location they are mounted in,
            // up to the tonnage of the center torso (can't mount JJ with tonnage higher than CT, rule on CO:213)
            int centerTorsoTonnage = mek.getFrankenMekStructureTonnage(Mek.LOC_CENTER_TORSO);
            unitTonnage = Math.min(mek.getFrankenMekStructureTonnage(location), centerTorsoTonnage);
        }
        return getJumpJetTonnage(unitTonnage);
    }

    private double getJumpJetTonnage(double unitTonnage) {
        double multiplier = 1.0;
        if (hasFlag(MiscTypeFlag.S_IMPROVED)) {
            multiplier = 2.0;
        }
        if (hasFlag(MiscTypeFlag.S_PROTOTYPE) && hasFlag(MiscTypeFlag.S_IMPROVED)) {
            multiplier = 1.0;
        }
        if (hasFlag(F_PROTOMEK_EQUIPMENT)) {
            if (unitTonnage < 6) {
                return 0.05 * multiplier;
            } else if (unitTonnage < 10) {
                return 0.1 * multiplier;
            } else {
                return 0.15 * multiplier;
            }
        }
        if (unitTonnage <= 55.0) {
            return 0.5 * multiplier;
        } else if (unitTonnage <= 85.0) {
            return multiplier;
        } else {
            return 2.0 * multiplier;
        }
    }

    /**
     * Determines whether the cost of this equipment is variable.
     *
     * <p>A cost is considered variable if it is equal to {@link EquipmentType#COST_VARIABLE}.
     * Variable costs are used to represent equipment pieces whose pricing may change dynamically based on specific
     * factors or context, rather than having a fixed cost value.</p>
     *
     * @return {@code true} if the cost is variable; otherwise, {@code false}.
     */
    public boolean isCostVariable() {
        return cost == EquipmentType.COST_VARIABLE;
    }

    @Override
    public double getCost(Entity entity, boolean isArmored, int loc, double size) {
        double costValue = cost;
        if (costValue == EquipmentType.COST_VARIABLE) {
            if (hasFlag(F_DRONE_CARRIER_CONTROL) || hasFlag(F_MASH)) {
                costValue = getTonnage(entity, loc, size) * 10000;
            } else if (hasFlag(F_ENVIRONMENTAL_SEALING) && (entity instanceof Mek)) {
                costValue = 225 * entity.getWeight();
            } else if (hasFlag(F_FLOTATION_HULL) || hasFlag(F_ENVIRONMENTAL_SEALING) || hasFlag(F_OFF_ROAD)) {
                costValue = 0;
            } else if (hasFlag(F_LIMITED_AMPHIBIOUS) || hasFlag((F_FULLY_AMPHIBIOUS))) {
                costValue = getTonnage(entity, loc, size) * 10000;
            } else if (hasFlag(F_DUNE_BUGGY)) {
                double totalTons = getTonnage(entity, loc, size);
                costValue = 10 * totalTons * totalTons;
            } else if (hasFlag(F_HEAD_TURRET) || hasFlag(F_SHOULDER_TURRET) || hasFlag(F_QUAD_TURRET)) {
                costValue = getTonnage(entity, loc, size) * 10000;
            } else if (hasFlag(F_SPONSON_TURRET)) {
                costValue = getTonnage(entity, loc, size) * 4000;
            } else if (hasFlag(F_PINTLE_TURRET)) {
                costValue = getTonnage(entity, loc, size) * 1000;
            } else if (hasFlag(F_ARMORED_MOTIVE_SYSTEM)) {
                costValue = getTonnage(entity, loc, size) * 100000;
            } else if (is(EquipmentTypeLookup.BA_MANIPULATOR_CARGO_LIFTER)) {
                return 250 * Math.ceil(size * 2);
            } else if (hasFlag(F_DRONE_OPERATING_SYSTEM)) {
                costValue = (getTonnage(entity, loc, size) * 10000) + 5000;
            } else if (hasFlag(MiscType.F_MASC)) {
                if (entity instanceof ProtoMek) {
                    costValue = Math.round((entity.hasEngine() ? entity.getEngine().getRating() : 0) *
                          1000 *
                          entity.getWeight() *
                          0.025f);
                } else if (entity instanceof BattleArmor) {
                    costValue =
                          (double) (entity.getWeightClass() >= EntityWeightClass.WEIGHT_HEAVY ? 75000 : 150000) / 3;
                } else if (hasFlag(MiscTypeFlag.S_SUPERCHARGER) || hasFlag(MiscTypeFlag.S_JET_BOOSTER)) {
                    Engine e = entity.getEngine();
                    if (e == null) {
                        costValue = 0;
                    } else if (entity.isSupportVehicle()) {
                        costValue = e.getWeightEngine(entity) * 10000;
                    } else {
                        costValue = e.getRating() * 10000;
                    }
                } else {
                    int mascTonnage = 0;
                    if (getInternalName().equals(EquipmentTypeLookup.IS_MASC)) {
                        mascTonnage = (int) Math.round(entity.getWeight() / 20.0f);
                    } else if (getInternalName().equals(EquipmentTypeLookup.CLAN_MASC)) {
                        mascTonnage = (int) Math.round(entity.getWeight() / 25.0f);
                    }
                    costValue = (entity.hasEngine() ? entity.getEngine().getRating(entity) : 0) * mascTonnage * 1000;
                }
            } else if (hasFlag(MiscType.F_TARGETING_COMPUTER)) {
                double relevantEquipmentWeight = targetingComputerRelevantEquipmentWeight(entity);
                // FIXME: hooray, there's 3 different versions of determining if the TC is Clan here in MiscType
                double divider = is("ISTargeting Computer") ? 4 : 5;
                costValue = 10_000 * (int) Math.ceil(relevantEquipmentWeight / divider);

            } else if (hasFlag(MiscType.F_BADC)) {
                int tDCCost = switch (getInternalName()) {
                    case "CLBADropChuteStd", "ISBADropChuteStd" -> 1000;
                    case "CLBADropChuteStealth", "ISBADropChuteStealth" -> 5000;
                    case "CLBADropChuteCamo", "ISBADropChuteCamo" -> 3000;
                    default -> 0;
                };
                if (hasFlag(MiscType.F_REUSABLE)) {
                    tDCCost = tDCCost * 2;
                    costValue = tDCCost;
                }
            } else if (hasFlag(MiscType.F_CLUB) && hasFlag(MiscTypeFlag.S_HATCHET)) {
                int hatchetTons = (int) Math.ceil(entity.getWeight() / 15.0);
                costValue = hatchetTons * 5000;
            } else if (hasFlag(MiscType.F_CLUB) && hasFlag(MiscTypeFlag.S_SWORD)) {
                double swordTons = Math.ceil((entity.getWeight() / 20.0) * 2.0) / 2.0;
                costValue = swordTons * 10000;
            } else if (hasFlag(MiscType.F_CLUB) && hasFlag(MiscTypeFlag.S_RETRACTABLE_BLADE)) {
                // 10k per ton for the actual blade, plus 10k for the mechanism
                int bladeTons = (int) Math.ceil(entity.getWeight() / 20.0);
                costValue = (1 + bladeTons) * 10000;
            } else if (hasFlag(MiscType.F_TRACKS)) {
                costValue = (int) Math.ceil(((hasFlag(MiscTypeFlag.S_QUADVEE_WHEELS) ? 750 : 500) *
                      (entity.hasEngine() ? entity.getEngine().getRating() : 0) *
                      entity.getWeight()) / 75);
            } else if (hasFlag(MiscType.F_TALON)) {
                costValue = (int) Math.ceil(getTonnage(entity, loc, size) * 300);
            } else if (hasFlag(MiscType.F_SPIKES)) {
                costValue = (int) Math.ceil(entity.getWeight() * 50);
            } else if (hasFlag(MiscType.F_PARTIAL_WING)) {
                costValue = (int) Math.ceil(getTonnage(entity, loc, size) * 50000);
            } else if (hasFlag(MiscType.F_ACTUATOR_ENHANCEMENT_SYSTEM)) {
                int multiplier = entity.locationIsLeg(loc) ? 700 : 500;
                costValue = (int) Math.ceil(entity.getWeight() * multiplier);
            } else if (hasFlag(MiscType.F_HAND_WEAPON) && (hasFlag(MiscTypeFlag.S_CLAW))) {
                costValue = (int) Math.ceil(entity.getWeight() * 200);
            } else if (hasFlag(F_LIGHT_SAIL)) {
                costValue = getTonnage(entity, loc, size) * 10000;
            } else if (hasFlag(F_NAVAL_C3)) {
                costValue = getTonnage(entity, loc, size) * 100000;

                // TODO NEO- Not sure how to add in the base control weights see IO pg 187
            } else if (hasFlag(MiscType.F_SRCS)) {
                costValue = (getTonnage(entity, loc, size) * 10000) + 5000;
            } else if (hasFlag(MiscType.F_SASRCS)) {
                costValue = (getTonnage(entity, loc, size) * 12500) + 6250;
            } else if (hasFlag(MiscType.F_CASPAR)) {
                costValue = (getTonnage(entity, loc, size) * 50000) + 500000;
            } else if (hasFlag(MiscType.F_CASPAR_II)) {
                costValue = (getTonnage(entity, loc, size) * 20000) + 50000;
            } else if (hasFlag(MiscType.F_ATAC)) {
                costValue = (getTonnage(entity, loc, size) * 100000);
            } else if (hasFlag(MiscType.F_DTAC)) {
                costValue = (getTonnage(entity, loc, size) * 50000);

            } else if (hasFlag(MiscType.F_CLUB) && (hasFlag(MiscTypeFlag.S_LANCE))) {
                costValue = (int) Math.ceil(entity.getWeight() * 150);
            } else if (hasFlag(F_MECHANICAL_JUMP_BOOSTER)) {
                costValue = switch (entity.getWeightClass()) {
                    case EntityWeightClass.WEIGHT_ASSAULT -> 300000;
                    case EntityWeightClass.WEIGHT_HEAVY -> 150000;
                    case EntityWeightClass.WEIGHT_MEDIUM -> 75000;
                    default -> 50000;
                };
            } else if (hasFlag(F_BASIC_FIRE_CONTROL)) {
                // 5% of weapon cost
                double weaponCost = 0;
                for (Mounted<?> mount : entity.getWeaponList()) {
                    weaponCost += mount.getCost();
                }
                costValue = weaponCost * 0.05;
            } else if (hasFlag(F_ADVANCED_FIRE_CONTROL)) {
                // 10% of weapon cost
                double weaponCost = 0;
                for (Mounted<?> mount : entity.getWeaponList()) {
                    weaponCost += mount.getCost();
                }
                costValue = weaponCost * 0.1;
            } else if (hasFlag(F_LADDER)) {
                costValue = size * 5;
            } else if (hasFlag(F_COMMUNICATIONS)) {
                costValue = size * 10000;
            } else if (hasFlag(F_RAM_PLATE)) {
                costValue = getTonnage(entity, loc, size) * 10000;
            } else if (hasFlag(F_DAMAGE_INTERRUPT_CIRCUIT)) {
                // DIC costs 150 C-bills per pilot seat (IO p.39)
                if (entity.getCrew() != null) {
                    costValue = 150 * entity.getCrew().getCrewType().getCrewSlots();
                } else {
                    costValue = 150; // Default to 1 seat if no crew assigned
                }
            }

            if (isArmored) {
                double armoredCost = costValue;

                armoredCost += 150000 * getNumCriticalSlots(entity, size);

                return armoredCost;
            }
        }
        return costValue;
    }

    @Override
    public int getNumCriticalSlots(Entity entity, double size) {
        if ((criticalSlots != CRITICAL_SLOTS_VARIABLE) || (entity == null)) {
            return criticalSlots;
        }
        // check for known formulas
        if (hasFlag(F_CLUB) && (hasAnyFlag(MiscTypeFlag.S_HATCHET, MiscTypeFlag.S_SWORD))) {
            return (int) Math.ceil(entity.getWeight() / 15.0);
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_LANCE)) {
            return (int) Math.ceil(entity.getWeight() / 20.0);
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_MACE)) {
            return (int) Math.ceil(entity.getWeight() / 10.0);
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_RETRACTABLE_BLADE)) {
            return 1 + (int) Math.ceil(entity.getWeight() / 20.0);
        } else if (hasFlag(F_MASC)) {
            if (TechConstants.isClan(getTechLevel(entity.getTechLevelYear()))) {
                return Math.max((int) Math.round(entity.getWeight() / 25.0), 1);
            }
            return Math.max((int) Math.round(entity.getWeight() / 20.0), 1);

        } else if ((entity instanceof Aero) &&
              (hasFlag(F_REACTIVE) ||
                    hasFlag(F_REFLECTIVE) ||
                    hasFlag(F_ANTI_PENETRATIVE_ABLATIVE) ||
                    hasFlag(F_BALLISTIC_REINFORCED) ||
                    hasFlag(F_FERRO_LAMELLOR))) {
            // Aero armor doesn't take up criticalSlots
            return 0;
        } else if (hasFlag(F_TARGETING_COMPUTER)) {
            // based on tonnage of direct fire weaponry
            double relevantEquipmentWeight = targetingComputerRelevantEquipmentWeight(entity);
            double divider = TechConstants.isClan(getTechLevel(entity.getTechLevelYear())) ? 5 : 4;
            return (int) Math.ceil(relevantEquipmentWeight / divider);

        } else if (hasFlag(MiscType.F_FERRO_FIBROUS) || hasFlag(MiscType.F_REACTIVE)) {
            if (entity.isClanArmor(1) && !entity.hasPatchworkArmor()) {
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return 4;
                } else {
                    return 7;
                }
            } else if (entity.hasPatchworkArmor()) {
                int slots = 0;
                for (int i = 0; i < entity.locations(); i++) {
                    if ((entity.getArmorType(i) == EquipmentType.T_ARMOR_FERRO_FIBROUS) ||
                          (entity.getArmorType(i) == EquipmentType.T_ARMOR_REACTIVE)) {
                        if (TechConstants.isClan(entity.getArmorTechLevel(i))) {
                            slots++;
                        } else {
                            slots += 2;
                        }
                    }
                }
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return (int) Math.ceil(slots / 2.0);
                } else {
                    return slots;
                }
            } else {
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return 7;
                } else {
                    return 14;
                }
            }
        } else if (hasFlag(MiscType.F_REFLECTIVE)) {
            if (entity.isClanArmor(1) && !entity.hasPatchworkArmor()) {
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return 3;
                } else {
                    return 5;
                }
            } else if (entity.hasPatchworkArmor()) {
                int slots = 0;
                for (int i = 0; i < entity.locations(); i++) {
                    if (entity.getArmorType(i) == EquipmentType.T_ARMOR_REFLECTIVE) {
                        if (TechConstants.isClan(entity.getArmorTechLevel(i))) {
                            slots++;
                        } else {
                            slots += 2;
                        }
                    }
                }
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return (int) Math.ceil(slots / 2.0);
                } else {
                    return slots;
                }
            }
            if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                return 5;
            } else {
                return 10;
            }
        } else if (hasFlag(MiscType.F_LIGHT_FERRO)) {
            if (!entity.hasPatchworkArmor()) {
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return 4;
                } else {
                    return 7;
                }
            } else {
                int slots = 0;
                for (int i = 0; i < entity.locations(); i++) {
                    if (entity.getArmorType(i) == EquipmentType.T_ARMOR_LIGHT_FERRO) {
                        slots++;
                    }
                }
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return (int) Math.ceil(slots / 2.0);
                } else {
                    return slots;
                }
            }
        } else if (hasFlag(MiscType.F_HEAVY_FERRO)) {
            if (!entity.hasPatchworkArmor()) {
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return 11;
                } else {
                    return 21;
                }
            } else {
                int slots = 0;
                for (int i = 0; i < entity.locations(); i++) {
                    if (entity.getArmorType(i) == EquipmentType.T_ARMOR_HEAVY_FERRO) {
                        slots += 3;
                    }
                }
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return (int) Math.ceil(slots / 2.0);
                } else {
                    return slots;
                }
            }
        } else if (hasFlag(MiscType.F_FERRO_LAMELLOR)) {
            if (!entity.hasPatchworkArmor()) {
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return 6;
                } else {
                    return 12;
                }
            } else {
                int slots = 0;
                for (int i = 0; i < entity.locations(); i++) {
                    if (entity.getArmorType(i) == EquipmentType.T_ARMOR_FERRO_LAMELLOR) {
                        slots += 2;
                    }
                }
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return (int) Math.ceil(slots / 2.0);
                } else {
                    return slots;
                }
            }
        } else if (hasFlag(MiscType.F_FERRO_FIBROUS_PROTO)) {
            if (!entity.hasPatchworkArmor()) {
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return 8;
                } else {
                    return 16;
                }
            } else {
                int slots = 0;
                for (int i = 0; i < entity.locations(); i++) {
                    if (entity.getArmorType(i) == EquipmentType.T_ARMOR_FERRO_FIBROUS_PROTO) {
                        slots += 2;
                    }
                }
                if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                    return (int) Math.ceil(slots / 2.0);
                } else {
                    return slots;
                }
            }
        } else if (hasFlag(MiscType.F_ANTI_PENETRATIVE_ABLATIVE) || hasFlag(MiscType.F_HEAT_DISSIPATING)) {
            if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                return 3;
            } else {
                return 6;
            }
        } else if (hasFlag(MiscType.F_BALLISTIC_REINFORCED) || hasFlag(MiscType.F_IMPACT_RESISTANT)) {
            if ((entity instanceof Mek) && entity.isSuperHeavy()) {
                return 5;
            } else {
                return 10;
            }
        } else if (hasFlag(F_JUMP_BOOSTER) || hasFlag(F_TALON)) {
            // 2 slots in every leg (TO:AUE p. 100 Talons, p. 104 boosters); a superheavy leg holds them in 1 (IO:AE p. 157)
            int legs = (entity instanceof QuadMek) ? 4 : (entity instanceof TripodMek) ? 3 : 2;
            return legs * (((entity instanceof Mek) && entity.isSuperHeavy()) ? 1 : 2);
        } else if (hasFlag(F_HAND_WEAPON) && hasFlag(MiscTypeFlag.S_CLAW)) {
            return (int) Math.ceil(entity.getWeight() / 15);
        } else if (hasFlag(F_ACTUATOR_ENHANCEMENT_SYSTEM)) {
            return switch (entity.getWeightClass()) {
                case EntityWeightClass.WEIGHT_LIGHT -> 1;
                case EntityWeightClass.WEIGHT_MEDIUM -> 2;
                case EntityWeightClass.WEIGHT_HEAVY -> 3;
                case EntityWeightClass.WEIGHT_ASSAULT -> 4;
                default -> entity.getWeightClass();
            };
        } else if (hasFlag(F_TRACKS)) {
            if (entity instanceof QuadMek) {
                return 4;
            }
            if (entity instanceof BipedMek) {
                return 2;
            }
        } else if (hasFlag(F_BLUE_SHIELD)) {
            if (entity instanceof Aero) {
                return 4;
            } else {
                // Meks: one per location except head
                // Support vehicles: one per location except body
                // Combat vehicles: Handled by getTankSlots
                return entity.locations() - 1;
            }
        } else if (hasFlag(F_ENDO_STEEL)) {
            if (entity.isSuperHeavy()) {
                return isClan() ? 4 : 7;
            } else {
                return isClan() ? 7 : 14;
            }
        } else if (hasFlag(F_ENDO_STEEL_PROTO)) {
            return entity.isSuperHeavy() ? 8 : 16;
        } else if (hasFlag(F_ENDO_COMPOSITE)) {
            if (entity.isSuperHeavy()) {
                return isClan() ? 2 : 4;
            } else {
                return isClan() ? 4 : 7;
            }
        } else if (hasFlag(F_FUEL)) {
            return (int) Math.ceil(getTonnage(entity));
        } else if (hasFlag(F_CARGO)) {
            if (entity.isAero()) {
                return 0;
            }
            return (int) Math.ceil(size);
        } else if (hasFlag(F_LIQUID_CARGO) || hasFlag(F_COMMUNICATIONS)) {
            return (int) Math.ceil(size);
        }
        // right, well I'll just guess then
        LOGGER.error("Failed to calculate crit slots for equipment {}", this.getName());
        return 1;
    }

    @Override
    public int getTankSlots(Entity entity) {
        if ((entity != null) && hasFlag(MiscType.F_BLUE_SHIELD)) {
            return entity.locations() - 1;
        }
        return super.getTankSlots(entity);
    }

    public double getBV(Entity entity, Mounted<?> linkedTo) {
        if (hasFlag(F_PPC_CAPACITOR) && (linkedTo != null) && (linkedTo.getLinkedBy() != null)) {

            if (linkedTo.getType() instanceof ISLightPPC) {
                return 44;
            }

            if (linkedTo.getType() instanceof ISPPC) {
                return 88;
            }

            if (linkedTo.getType() instanceof ISHeavyPPC) {
                return 53;
            }

            if (linkedTo.getType() instanceof ISSnubNosePPC) {
                return 87;
            }

            if (linkedTo.getType() instanceof ISERPPC) {
                return 114;
            }

            if (linkedTo.getType() instanceof CLERPPC) {
                return 136;
            }
        }

        if (linkedTo != null) {
            return getBV(entity, linkedTo.getLocation());
        } else {
            return getBV(entity);
        }
    }

    @Override
    public double getBV(Entity entity) {
        return getBV(entity, Entity.LOC_NONE);
    }

    public double getBV(Entity entity, int location) {
        // Assuming PM melee weapons add BV according to the damage they add to a frenzy attack rather than the total
        if (is(EquipmentTypeLookup.PROTOMEK_MELEE)) {
            // TO:AUE p. 149, p.197
            return 1.25 * Math.ceil(0.2 * entity.getWeight());
        } else if (is(EquipmentTypeLookup.PROTOMEK_QUAD_MELEE)) {
            // IO:AE p.61, p.190
            return 2.5 * Math.ceil(0.2 * entity.getWeight());
        }
        double returnBV = 0.0;
        if ((bv != BV_VARIABLE) || (entity == null)) {
            returnBV = bv;
            // Mast Mounts give extra BV to equipment mounted in the mast
            if ((entity instanceof VTOL) &&
                  entity.hasWorkingMisc(MiscType.F_MAST_MOUNT, null, VTOL.LOC_ROTOR) &&
                  (location == VTOL.LOC_ROTOR) &&
                  (hasFlag(MiscType.F_ECM) ||
                        hasFlag(MiscType.F_BAP) ||
                        hasFlag(MiscType.F_C3S) ||
                        hasFlag(MiscType.F_C3SBS) ||
                        hasFlag(MiscType.F_C3I))) {
                returnBV += 10;
            }
            return returnBV;
        }
        // check for known formulas
        double tsmMod = entity.hasWorkingMisc(F_TSM) ? 2 : 1;
        if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_HATCHET)) {
            returnBV = Math.ceil(entity.getWeight() / 5.0) * 1.5 * tsmMod;
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_SWORD)) {
            returnBV = Math.ceil((entity.getWeight() / 10.0) + 1) * 1.725 * tsmMod;
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_LANCE)) {
            returnBV = Math.ceil(entity.getWeight() / 5.0) * tsmMod;
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_MACE)) {
            returnBV = Math.ceil(entity.getWeight() / 4.0) * tsmMod;
        } else if (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_RETRACTABLE_BLADE)) {
            returnBV = Math.ceil(entity.getWeight() / 10.0) * 1.725 * tsmMod;
        } else if (hasFlag(F_HAND_WEAPON) && hasFlag(MiscTypeFlag.S_CLAW)) {
            returnBV = (Math.ceil(entity.getWeight() / 7.0)) * 1.275 * tsmMod;
        } else if (hasFlag(F_TALON)) {
            // according to an email from TPTB, Talon BV is the extra damage they
            // do for kicks, so 50% of normal kick damage
            returnBV = Math.round(Math.floor(entity.getWeight() / 5.0) * 0.5) * tsmMod;
        } else if (hasFlag(MiscType.F_RAM_PLATE)) {
            // half the maximum charge damage (rounded down) * 1.1
            int damage = ((int) (entity.getWeight() * entity.getRunMP() * 0.1)) / 2;
            if (entity instanceof Mek) {
                // Spikes located in a torso location increase the charge damage by 2 points
                for (int loc = 0; loc < entity.locations(); loc++) {
                    if (((Mek) entity).locationIsTorso(loc) && entity.hasWorkingMisc(F_SPIKES, null, loc)) {
                        damage++;
                    }
                }
                returnBV = damage * 1.1;
            }
        }
        // Deal with floating point precision errors
        return Math.round(returnBV * 1000.0) / 1000.0;
    }

    @Override
    public int getHeat() {
        if (hasFlag(F_NULL_SIG) || hasFlag(F_VOID_SIG)) {
            return 10;
        } else if (hasFlag(F_MOBILE_HPG) && hasFlag(F_MEK_EQUIPMENT)) {
            // Ground mobile HPG
            return 20;
        } else if (hasFlag(F_MOBILE_HPG)) {
            // Large craft HPG
            return 40;
        } else if (hasFlag(F_CHAMELEON_SHIELD)) {
            return 6;
        } else if (hasFlag(F_VIRAL_JAMMER_DECOY) || hasFlag(F_VIRAL_JAMMER_HOMING)) {
            return 12;
        } else if (hasFlag(F_RISC_LASER_PULSE_MODULE) ||
              hasFlag(F_NOVA) ||
              (hasFlag(F_CLUB) && hasFlag(MiscTypeFlag.S_SPOT_WELDER))) {
            return 2;
        } else if (hasFlag(F_CLUB)) {
            if (hasFlag(MiscTypeFlag.S_VIBRO_SMALL)) {
                return 3;
            } else if (hasFlag(MiscTypeFlag.S_VIBRO_MEDIUM)) {
                return 5;
            } else if (hasFlag(MiscTypeFlag.S_VIBRO_LARGE)) {
                return 7;
            }
        }
        return 0;
    }

    /**
     * Add all the types of misc eq we can create to the list
     */
    public static void initializeTypes() {
        // all tech level 1 stuff
        EquipmentType.addType(MiscType.createHeatSink());
        EquipmentType.addType(MiscType.createJumpJet());
        EquipmentType.addType(MiscType.createTreeClub());
        EquipmentType.addType(MiscType.createGirderClub());
        EquipmentType.addType(MiscType.createLimbClub());
        EquipmentType.addType(MiscType.createHatchet());
        EquipmentType.addType(MiscType.createStandardStructure());

        // Start of Level2 stuff
        EquipmentType.addType(MiscType.createISDoubleHeatSink());
        EquipmentType.addType(MiscType.createISDoubleHeatSinkPrototype());
        EquipmentType.addType(MiscType.createISFreezerPrototype());
        EquipmentType.addType(MiscType.createCLDoubleHeatSink());
        EquipmentType.addType(MiscType.createISCASE());
        EquipmentType.addType(MiscType.createCLCASE());
        EquipmentType.addType(MiscType.createISMASC());
        EquipmentType.addType(MiscType.createCLMASC());
        EquipmentType.addType(MiscType.createTSM());
        EquipmentType.addType(MiscType.createPrototypeTSM());
        EquipmentType.addType(MiscType.createC3S());
        EquipmentType.addType(MiscType.createC3SBS());
        EquipmentType.addType(MiscType.createC3I());
        EquipmentType.addType(MiscType.createNC3());
        EquipmentType.addType(MiscType.createISArtemis());
        EquipmentType.addType(MiscType.createCLArtemis());
        EquipmentType.addType(MiscType.createGECM());
        EquipmentType.addType(MiscType.createGECMPrototype());
        EquipmentType.addType(MiscType.createCLECM());
        EquipmentType.addType(MiscType.createISTargComp());
        EquipmentType.addType(MiscType.createCLTargComp());
        EquipmentType.addType(MiscType.createISEndoSteel());
        EquipmentType.addType(MiscType.createCLEndoSteel());
        EquipmentType.addType(MiscType.createBeagleActiveProbe());
        EquipmentType.addType(MiscType.createBeagleActiveProbePrototype());
        EquipmentType.addType(MiscType.createBloodhoundActiveProbe());
        EquipmentType.addType(MiscType.createTHBBloodhoundActiveProbe());
        EquipmentType.addType(MiscType.createCLActiveProbe());
        EquipmentType.addType(MiscType.createCLLightActiveProbe());
        EquipmentType.addType(MiscType.createISAPPod());
        EquipmentType.addType(MiscType.createSword());
        EquipmentType.addType(MiscType.createISPPCCapacitor());
        EquipmentType.addType(MiscType.createRetractableBlade());
        EquipmentType.addType(MiscType.createChainWhip());
        EquipmentType.addType(MiscType.createRamPlate());
        EquipmentType.addType(MiscType.createISApolloFCS());
        EquipmentType.addType(MiscType.createIMEjectionSeat());
        EquipmentType.addType(MiscType.createSVEjectionSeat());
        EquipmentType.addType(MiscType.createIndustrialTSM());
        EquipmentType.addType(MiscType.createSalvageArm());
        EquipmentType.addType(MiscType.createSpotWelder());
        EquipmentType.addType(MiscType.createLiftHoist());
        EquipmentType.addType(MiscType.createTracks());
        EquipmentType.addType(MiscType.createQVWheels());
        EquipmentType.addType(MiscType.createISMASS());
        EquipmentType.addType(MiscType.createLightBridgeLayer());
        EquipmentType.addType(MiscType.createMediumBridgeLayer());
        EquipmentType.addType(MiscType.createHeavyBridgeLayer());

        // For industrials and tanks
        EquipmentType.addType(MiscType.createCVEnvironmentalSealedChassis());
        EquipmentType.addType(MiscType.createIndustrialMekEnvironmentalSealing());
        EquipmentType.addType(MiscType.createFieldKitchen());

        EquipmentType.addType(MiscType.createImprovedJumpJet());
        EquipmentType.addType(MiscType.createVehicularJumpJet());
        EquipmentType.addType(MiscType.createJumpBooster());
        EquipmentType.addType(MiscType.createISEndoSteelPrototype());
        EquipmentType.addType(MiscType.createReinforcedStructure());
        EquipmentType.addType(MiscType.createISCompositeStructure());
        EquipmentType.addType(MiscType.createIndustrialStructure());
        EquipmentType.addType(MiscType.createIS1CompactHeatSink());
        EquipmentType.addType(MiscType.createIS2CompactHeatSinks());
        EquipmentType.addType(MiscType.createCLLaserHeatSink());
        EquipmentType.addType(MiscType.createArtemisV());
        EquipmentType.addType(MiscType.createISAngelECM());
        EquipmentType.addType(MiscType.createISTHBAngelECM());
        EquipmentType.addType(MiscType.createWatchdogECM());
        EquipmentType.addType(MiscType.createMace());
        EquipmentType.addType(MiscType.createDualSaw());
        EquipmentType.addType(MiscType.createChainsaw());
        EquipmentType.addType(MiscType.createRockCutter());
        EquipmentType.addType(MiscType.createCombine());
        EquipmentType.addType(MiscType.createBackhoe());
        EquipmentType.addType(MiscType.createPileDriver());
        EquipmentType.addType(MiscType.createNullSignatureSystem());
        EquipmentType.addType(MiscType.createVoidSignatureSystem());
        EquipmentType.addType(MiscType.createChameleonLightPolarizationShield());
        EquipmentType.addType(MiscType.createLightMinesweeper());
        EquipmentType.addType(MiscType.createBridgeKit());
        EquipmentType.addType(MiscType.createVibroShovel());
        EquipmentType.addType(MiscType.createDemolitionCharge());
        EquipmentType.addType(MiscType.createISSuperCharger());
        EquipmentType.addType(MiscType.createISMediumShield());
        EquipmentType.addType(MiscType.createISSmallShield());
        EquipmentType.addType(MiscType.createISLargeShield());
        EquipmentType.addType(MiscType.createISClaw());
        EquipmentType.addType(MiscType.createISHarJel());
        EquipmentType.addType(MiscType.createISUMU());
        EquipmentType.addType(MiscType.createISLance());
        EquipmentType.addType(MiscType.createISWreckingBall());
        EquipmentType.addType(MiscType.createISFlail());
        EquipmentType.addType(MiscType.createISMediumVibroblade());
        EquipmentType.addType(MiscType.createISSmallVibroblade());
        EquipmentType.addType(MiscType.createISLargeVibroblade());
        EquipmentType.addType(MiscType.createISBuzzsaw());
        EquipmentType.addType(MiscType.createHeavyArmor());
        EquipmentType.addType(MiscType.createSpikes());
        EquipmentType.addType(MiscType.createTalons());
        EquipmentType.addType(MiscType.createISCASEII());
        EquipmentType.addType(MiscType.createCLCASEII());
        EquipmentType.addType(MiscType.createISAES());
        EquipmentType.addType(MiscType.createModularArmor());
        EquipmentType.addType(MiscType.createCommsGear());
        EquipmentType.addType(MiscType.createISGroundMobileHPG());
        EquipmentType.addType(MiscType.createISMobileHPG());
        EquipmentType.addType(MiscType.createISPartialWing());
        EquipmentType.addType(MiscType.createCLPartialWing());
        EquipmentType.addType(MiscType.createCargo());
        EquipmentType.addType(MiscType.createLiquidCargo());
        EquipmentType.addType(MiscType.createCargoContainer());
        // Specialized repair kits (ATOW)
        EquipmentType.addType(MiscType.createAerospaceRepairKit());
        EquipmentType.addType(MiscType.createBionicMaintenanceKit());
        EquipmentType.addType(MiscType.createCuttingJoiningKit());
        EquipmentType.addType(MiscType.createElectronicsRepairKit());
        EquipmentType.addType(MiscType.createFissionFusionRepairKit());
        EquipmentType.addType(MiscType.createMyomerActuatorRepairKit());
        EquipmentType.addType(MiscType.createVehicleRepairKit());
        EquipmentType.addType(MiscType.createWeaponRepairKit());
        // Support gear (ATOW): diagnostic scanners, toolkits, lock-pick/security-bypass sets, espionage gear
        EquipmentType.addType(MiscType.createDescartesMkXXI());
        EquipmentType.addType(MiscType.createDescartesMkXXV());
        EquipmentType.addType(MiscType.createScanalyzer());
        EquipmentType.addType(MiscType.createBasicLockPickSet());
        EquipmentType.addType(MiscType.createVibroLockPickSet());
        EquipmentType.addType(MiscType.createElectronicSecurityBypassKit());
        EquipmentType.addType(MiscType.createAdvancedElectronicCodebreaker());
        EquipmentType.addType(MiscType.createDisguiseMakeUpKit());
        EquipmentType.addType(MiscType.createForgeryKit());
        EquipmentType.addType(MiscType.createAdvancedForensicsAnalysisKit());
        EquipmentType.addType(MiscType.createBasicForensicsAnalysisKit());
        EquipmentType.addType(MiscType.createBasicCounterForgeryKit());
        EquipmentType.addType(MiscType.createElectronicCounterForgeryKit());
        EquipmentType.addType(MiscType.createLieDetectorPolygraph());
        EquipmentType.addType(MiscType.createNeuralInterrogationComputer());
        EquipmentType.addType(MiscType.createBasicToolkit());
        EquipmentType.addType(MiscType.createDeluxeToolkit());
        EquipmentType.addType(MiscType.createAdvancedFieldKit());
        EquipmentType.addType(MiscType.createBasicFieldKit());
        EquipmentType.addType(MiscType.createCompass());
        EquipmentType.addType(MiscType.createElectronicCompass());
        EquipmentType.addType(MiscType.createAdvancedMedicalKit());
        EquipmentType.addType(MiscType.createFieldSurgicalKit());
        EquipmentType.addType(MiscType.createMedicalKit());
        EquipmentType.addType(MiscType.createCompad());
        EquipmentType.addType(MiscType.createNoteputer());
        EquipmentType.addType(MiscType.createPersonalComputer());
        EquipmentType.addType(MiscType.createPocketTranscriber());
        EquipmentType.addType(MiscType.createTelescan());
        EquipmentType.addType(MiscType.createMekSprayer());
        EquipmentType.addType(MiscType.createTankSprayer());
        EquipmentType.addType(MiscType.createFrontDumper());
        EquipmentType.addType(MiscType.createRearDumper());
        EquipmentType.addType(MiscType.createLeftDumper());
        EquipmentType.addType(MiscType.createRightDumper());
        EquipmentType.addType(MiscType.createMASH());
        EquipmentType.addType(MiscType.createParamedicEquipment());
        EquipmentType.addType(MiscType.createISMastMount());
        EquipmentType.addType(MiscType.createExtendedFuelTank());
        EquipmentType.addType(MiscType.createBlueShield());
        EquipmentType.addType(MiscType.createISEndoComposite());
        EquipmentType.addType(MiscType.createClanEndoComposite());
        EquipmentType.addType(MiscType.createISLaserInsulator());
        EquipmentType.addType(MiscType.createISEWEquipment());
        EquipmentType.addType(MiscType.createISCollapsibleCommandModule());
        EquipmentType.addType(MiscType.createHitch());
        EquipmentType.addType(MiscType.createISFlotationHull());
        EquipmentType.addType(MiscType.createISLimitedAmphibiousChassis());
        EquipmentType.addType(MiscType.createISFullyAmphibiousChassis());
        EquipmentType.addType(MiscType.createISShoulderTurret());
        EquipmentType.addType(MiscType.createISHeadTurret());
        EquipmentType.addType(MiscType.createISQuadTurret());
        EquipmentType.addType(MiscType.createISTankCommandConsole());
        EquipmentType.addType(MiscType.createISSponsonTurret());
        EquipmentType.addType(MiscType.createPintleTurret());
        EquipmentType.addType(MiscType.createISArmoredMotiveSystem());
        EquipmentType.addType(MiscType.createCLArmoredMotiveSystem());
        EquipmentType.addType(MiscType.createISChaffPod());
        EquipmentType.addType(MiscType.createBC3());
        EquipmentType.addType(MiscType.createBC3i());
        EquipmentType.addType(MiscType.createISHIResImager());
        EquipmentType.addType(MiscType.createISHyperspectralImager());
        EquipmentType.addType(MiscType.createISInfraredImager());
        EquipmentType.addType(MiscType.createISLookDownRadar());
        EquipmentType.addType(MiscType.createISVTOLJetBooster());
        EquipmentType.addType(MiscType.createRemoteSensorDispenser());
        EquipmentType.addType(MiscType.createPrototypeRemoteSensorDispenser());
        EquipmentType.addType(MiscType.createISVehicularMineDispenser());
        EquipmentType.addType(MiscType.createMiningDrill());
        EquipmentType.addType(MiscType.createISReconCamera());
        EquipmentType.addType(MiscType.createBombReconCamera());
        EquipmentType.addType(MiscType.createISCombatVehicleEscapePod());
        EquipmentType.addType(MiscType.createISSmallNavalCommScannerSuite());
        EquipmentType.addType(MiscType.createISLargeNavalCommScannerSuite());
        EquipmentType.addType(MiscType.createISNavalTugAdaptor());
        EquipmentType.addType(MiscType.createISSpaceMineDispenser());
        EquipmentType.addType(MiscType.createEmergencyC3M());
        EquipmentType.addType(MiscType.createNovaCEWS());
        EquipmentType.addType(MiscType.createEIInterface());

        // ProtoMek Stuff
        EquipmentType.addType(MiscType.createCLProtoMyomerBooster());
        EquipmentType.addType(MiscType.createProtoPartialWing());
        EquipmentType.addType(MiscType.createProtomekJumpJet());
        EquipmentType.addType(MiscType.createExtendedJumpJet());
        EquipmentType.addType(MiscType.createProtomekUMU());

        // Start BattleArmor equipment
        EquipmentType.addType(MiscType.createMine());
        EquipmentType.addType(MiscType.createBABasicManipulator());
        EquipmentType.addType(MiscType.createBABasicManipulatorMineClearance());
        EquipmentType.addType(MiscType.createBABattleClaw());
        EquipmentType.addType(MiscType.createBABattleClawMagnets());
        EquipmentType.addType(MiscType.createBABattleClawVibro());
        EquipmentType.addType(MiscType.createBACargoLifter());
        EquipmentType.addType(MiscType.createBAHeavyBattleClaw());
        EquipmentType.addType(MiscType.createBAHeavyBattleClawMagnet());
        EquipmentType.addType(MiscType.createBAHeavyBattleClawVibro());
        EquipmentType.addType(MiscType.createBAIndustrialDrill());
        EquipmentType.addType(MiscType.createBASalvageArm());
        EquipmentType.addType(MiscType.createBAModularEquipmentAdaptor());
        EquipmentType.addType(MiscType.createBAArmoredGlove());
        EquipmentType.addType(MiscType.createBAMagneticClamp());
        EquipmentType.addType(MiscType.createBAAPMount());
        EquipmentType.addType(MiscType.createBAModularWeaponMount());
        EquipmentType.addType(MiscType.createCLBAMyomerBooster());
        EquipmentType.addType(MiscType.createISSingleHexECM());
        EquipmentType.addType(MiscType.createCLSingleHexECM());
        EquipmentType.addType(MiscType.createBattleMekNeuralInterfaceUnit());
        EquipmentType.addType(MiscType.createDNICockpitModification());
        EquipmentType.addType(MiscType.createDamageInterruptCircuit());
        EquipmentType.addType(MiscType.createBAISAngelECM());
        EquipmentType.addType(MiscType.createBACLAngelECM());
        EquipmentType.addType(MiscType.createSimpleCamo());
        EquipmentType.addType(MiscType.createParafoil());
        EquipmentType.addType(MiscType.createSearchlight());
        EquipmentType.addType(MiscType.createBASearchlight());
        EquipmentType.addType(MiscType.createHandheldSearchlight());
        EquipmentType.addType(MiscType.createISImprovedSensors());
        EquipmentType.addType(MiscType.createCLImprovedSensors());
        EquipmentType.addType(MiscType.createISBALightActiveProbe());
        EquipmentType.addType(MiscType.createCLBALightActiveProbe());
        EquipmentType.addType(MiscType.createISBARemoteSensorDispenser());
        EquipmentType.addType(MiscType.createBACuttingTorch());
        EquipmentType.addType(MiscType.createISBASpaceOperationsAdaptation());
        EquipmentType.addType(MiscType.createISDetachableWeaponPack());
        EquipmentType.addType(MiscType.createISBAHeatSensor());
        EquipmentType.addType(MiscType.createISBAExtendedLifeSupport());
        EquipmentType.addType(MiscType.createBAPartialWing());
        EquipmentType.addType(MiscType.createBAJumpJet());
        EquipmentType.addType(MiscType.createBAVTOLEquipment());
        EquipmentType.addType(MiscType.createBAUMU());
        EquipmentType.addType(MiscType.createISBAJumpBooster());
        EquipmentType.addType(MiscType.createISBAMechanicalJumpBooster());
        EquipmentType.addType(MiscType.createISBAFuelTank());
        EquipmentType.addType(MiscType.createBALaserMicrophone());
        EquipmentType.addType(MiscType.createBAPowerPack());
        EquipmentType.addType(MiscType.createBAShotgunMicrophone());
        EquipmentType.addType(MiscType.createISBAMineDispenser());
        EquipmentType.addType(MiscType.createBAMissionEquipStorage());
        EquipmentType.addType(MiscType.createISBADropChuteCamo());
        EquipmentType.addType(MiscType.createISBADropChuteStd());
        EquipmentType.addType(MiscType.createISBADropChuteStealth());
        EquipmentType.addType(MiscType.createVeeDropChuteCamo());
        EquipmentType.addType(MiscType.createVeeDropChuteReuse());
        EquipmentType.addType(MiscType.createVeeDropChuteStd());
        EquipmentType.addType(MiscType.createVeeDropChuteStealth());

        /*
         * Included for completeness.
         * EquipmentType.addType(MiscType.createCLBAHarjel());
         * EquipmentType.addType(MiscType.createBACLUMU());
         */

        // Support Vee Chassis stuff
        EquipmentType.addType(MiscType.createAmphibiousChassis());
        EquipmentType.addType(MiscType.createArmoredChassis());
        EquipmentType.addType(MiscType.createBicycleModification());
        EquipmentType.addType(MiscType.createConvertibleModification());
        EquipmentType.addType(MiscType.createISCVDuneBuggyChassis());
        EquipmentType.addType(MiscType.createEnvironmentalSealingChassisMod());
        EquipmentType.addType(MiscType.createExternalPowerPickup());
        EquipmentType.addType(MiscType.createHydroFoilChassisModification());
        EquipmentType.addType(MiscType.createMonocycleModification());
        EquipmentType.addType(MiscType.createISOffRoadChassis());
        EquipmentType.addType(MiscType.createOmniChassisMod());
        EquipmentType.addType(MiscType.createPropChassisModification());
        EquipmentType.addType(MiscType.createSnowmobileChassis());
        EquipmentType.addType(MiscType.createSTOLChassisMod());
        EquipmentType.addType(MiscType.createSubmersibleChassisMod());
        EquipmentType.addType(MiscType.createTractorModification());
        EquipmentType.addType(MiscType.createTrailerModification());
        EquipmentType.addType(MiscType.createUltraLightChassisModification());
        EquipmentType.addType(MiscType.createVSTOLChassisMod());
        EquipmentType.addType(MiscType.createISSVDuneBuggyChassis());

        // Support Vee Equipment stuff
        EquipmentType.addType(MiscType.createBasicFireControl());
        EquipmentType.addType(MiscType.createAdvancedFireControl());
        EquipmentType.addType(MiscType.createISMineSweeper());
        EquipmentType.addType(MiscType.createISMobileFieldBase());
        EquipmentType.addType(MiscType.createISPrototypeJumpJet());
        EquipmentType.addType(MiscType.createISPrototypeImprovedJumpJet());
        EquipmentType.addType(MiscType.createBoobyTrap());
        EquipmentType.addType(MiscType.createRefuelingDrogue());
        EquipmentType.addType(MiscType.createBulldozer());
        EquipmentType.addType(MiscType.createExternalStoresHardpoint());
        EquipmentType.addType(MiscType.createManipulator());
        EquipmentType.addType(MiscType.createLadder());
        EquipmentType.addType(MiscType.createMaritimeLifeboat());
        EquipmentType.addType(MiscType.createMaritimeEscapePod());
        EquipmentType.addType(MiscType.createAtmosphericLifeboat());

        // 3145 Stuff
        EquipmentType.addType(MiscType.createHarJelII());
        EquipmentType.addType(MiscType.createHarJelIII());
        EquipmentType.addType(MiscType.createRadicalHeatSinkSystem());
        EquipmentType.addType(MiscType.createLAMBombBay());
        EquipmentType.addType(MiscType.createLAMAdditionalFuel());
        EquipmentType.addType(MiscType.createLightFluidSuctionSystemMek());
        EquipmentType.addType(MiscType.createLightFluidSuctionSystem());
        EquipmentType.addType(MiscType.createFluidSuctionSystem());
        EquipmentType.addType(MiscType.createRISCSuperCooledMyomer());
        EquipmentType.addType(MiscType.createRISCViralJammerDecoy());
        EquipmentType.addType(MiscType.createRISCViralJammerHoming());
        EquipmentType.addType(MiscType.createRISCLaserPulseModule());
        EquipmentType.addType(MiscType.createRISCEmergencyCoolantSystem());

        // Prototype Stuff
        EquipmentType.addType(MiscType.createISProtoArtemis());
        EquipmentType.addType(MiscType.createCASEPrototype());
        EquipmentType.addType(MiscType.createProtoMagneticClamp());
        EquipmentType.addType(MiscType.createProtomekMeleeWeapon());
        EquipmentType.addType(MiscType.createProtoQuadMeleeSystem());

        // Drone and Robotic Systems
        EquipmentType.addType(MiscType.createISRemoteDroneCommandConsole());
        EquipmentType.addType(MiscType.createSmartRoboticControlSystem());
        EquipmentType.addType(MiscType.createImprovedSmartRoboticControlSystem());
        EquipmentType.addType(MiscType.createISDroneCarrierControlSystem());
        EquipmentType.addType(MiscType.createISDroneOperatingSystem());
        EquipmentType.addType(MiscType.createShieldedAeroSRCS());
        EquipmentType.addType(MiscType.createImprovedShieldedAeroSRCS());
        EquipmentType.addType(MiscType.createEliteShieldedAeroSRCS());
        EquipmentType.addType(MiscType.createCasparDroneControlSystem());
        EquipmentType.addType(MiscType.createImprovedCasparDroneControlSystem());
        EquipmentType.addType(MiscType.createCasparIIDroneControlSystem());
        EquipmentType.addType(MiscType.createImprovedCasparIIDroneControlSystem());
        EquipmentType.addType(MiscType.createAutoTacticalAnalysisComputer());
        EquipmentType.addType(MiscType.createDirectTacticalAnalysisSystem());
        EquipmentType.addType(MiscType.createSDSSelfDestructSystem());
        EquipmentType.addType(MiscType.createSDSJammerSystem());

        // Large Craft Systems
        EquipmentType.addType(MiscType.createPCMT());
        EquipmentType.addType(MiscType.createLithiumFusionBattery());
        EquipmentType.addType(MiscType.createLightSail());
        EquipmentType.addType(MiscType.createEnergyStorageBattery());

        // Infantry Equipment Packs
        EquipmentType.addType(new AntiMekGear());
        EquipmentType.addType(MiscType.createISAblativeStandardInfArmor());
        EquipmentType.addType(MiscType.createISAblativeConcealedInfArmor());
        EquipmentType.addType(MiscType.createISAblativeFlakStandardArmorInfArmor());
        EquipmentType.addType(MiscType.createISAblativeFlakConcealedArmorInfArmor());
        EquipmentType.addType(MiscType.createISBallisticPlateStandardInfArmor());
        EquipmentType.addType(MiscType.createBallisticPlateConcealedInfArmor());
        EquipmentType.addType(MiscType.createClothingFatiguesInfArmor());
        EquipmentType.addType(MiscType.createClothingLeatherHideInfArmor());
        EquipmentType.addType(MiscType.createClothingLightInfArmor());
        EquipmentType.addType(MiscType.createISEngineeringSuitInfArmor());
        EquipmentType.addType(MiscType.createISEnvironmentSuitLightInfArmor());
        EquipmentType.addType(MiscType.createISEnvironmentSuitHostileInfArmor());
        EquipmentType.addType(MiscType.createISEnvironmentSuitMarineInfArmor());
        EquipmentType.addType(MiscType.createISFlakStandardInfArmor());
        EquipmentType.addType(MiscType.createISFlakConcealedInfArmor());
        EquipmentType.addType(MiscType.createISHeatSuitInfArmor());
        EquipmentType.addType(MiscType.createISMekWarriorCombatSuitInfArmor());
        EquipmentType.addType(MiscType.createMekWarriorKitBasicInfArmor());
        EquipmentType.addType(MiscType.createMekWarriorKitAdvancedInfArmor());
        EquipmentType.addType(MiscType.createMekWarriorKitClanInfArmor());
        EquipmentType.addType(MiscType.createAerospacePilotKitInfArmor());
        EquipmentType.addType(MiscType.createTankersSmockInfArmor());
        EquipmentType.addType(MiscType.createISMekWarriorCoolingSuitInfArmor());
        EquipmentType.addType(MiscType.createMekWarriorCoolingVestInfArmor());
        EquipmentType.addType(MiscType.createMyomerSuitInfArmor());
        EquipmentType.addType(MiscType.createMyomerVestInfArmor());
        EquipmentType.addType(MiscType.createParkaInfArmor());
        EquipmentType.addType(MiscType.createNeoChainMailInfArmor());
        EquipmentType.addType(MiscType.createSnowSuitInfArmor());
        EquipmentType.addType(MiscType.createSpaceSuitInfArmor());
        EquipmentType.addType(MiscType.createSpacesuitCombatInfArmor());
        EquipmentType.addType(MiscType.createCapellanConfederationInfArmor());
        EquipmentType.addType(MiscType.createClanInfArmor());
        EquipmentType.addType(MiscType.createComstarInfArmor());
        EquipmentType.addType(MiscType.createDraconisCombineInfArmor());
        EquipmentType.addType(MiscType.createFedSunsInfArmor());
        EquipmentType.addType(MiscType.createFedComInfArmor());
        EquipmentType.addType(MiscType.createFedSunsLateInfArmor());
        EquipmentType.addType(MiscType.createFRRInfArmor());
        EquipmentType.addType(MiscType.createFWLEarlyInfArmor());
        EquipmentType.addType(MiscType.createFWLLateInfArmor());
        EquipmentType.addType(MiscType.createLyranInfArmor());
        EquipmentType.addType(MiscType.createLyranLateInfArmor());
        EquipmentType.addType(MiscType.createCanopusInfArmor());
        EquipmentType.addType(MiscType.createMarianInfArmor());
        EquipmentType.addType(MiscType.createTaurianInfArmor());
        EquipmentType.addType(MiscType.createWoBInfArmor());
        EquipmentType.addType(MiscType.createGenericInfArmor());
        EquipmentType.addType(MiscType.createISSLDFInfArmor());
        EquipmentType.addType(MiscType.createDESTInfArmor());
        EquipmentType.addType(MiscType.createISSneakCamoSystemInfArmor());
        EquipmentType.addType(MiscType.createISSneakIRSystemInfArmor());
        EquipmentType.addType(MiscType.createISSneakECMSystemInfArmor());
        EquipmentType.addType(MiscType.createISSneakCamoIRInfArmor());
        EquipmentType.addType(MiscType.createISSneakCamoECMInfArmor());
        EquipmentType.addType(MiscType.createISSneakIRECMInfArmor());
        EquipmentType.addType(MiscType.createISSneakThreeSystemInfArmor());

        EquipmentType.addType(MiscType.createChainDrape("Cape", F_CHAIN_DRAPE_CAPE));
        EquipmentType.addType(MiscType.createChainDrape("Apron", F_CHAIN_DRAPE_APRON));
        EquipmentType.addType(MiscType.createChainDrape("Poncho", F_CHAIN_DRAPE_PONCHO));
    }

    // Advanced Mek/ProtoMek/Vehicular Motive Systems
    public static MiscType createJumpJet() {
        MiscType misc = new MiscType();
        misc.name = "Jump Jet";
        misc.setInternalName(EquipmentTypeLookup.JUMP_JET);
        misc.addLookupName("JumpJet");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_JUMP_JET, F_MEK_EQUIPMENT, MiscTypeFlag.S_STANDARD);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
            rulesRef(SourceBookCode.TM, 225),
            rulesRef(SourceBookCode.TW, 53),
            rulesRef(SourceBookCode.BMM, 18),
            rulesRef(SourceBookCode.CORE, 98)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setISAdvancement(2464, 2471, 2500, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2464, 2471, 2500, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setStaticTechLevel(SimpleTechLevel.INTRO);
        return misc;
    }

    public static MiscType createImprovedJumpJet() {
        MiscType misc = new MiscType();
        misc.name = "Improved Jump Jet";
        misc.setInternalName(EquipmentTypeLookup.IMPROVED_JUMP_JET);
        misc.addLookupName("IS Improved Jump Jet");
        misc.addLookupName("ISImprovedJump Jet");
        misc.addLookupName("ImprovedJump Jet");
        misc.addLookupName("Clan Improved Jump Jet");
        misc.addLookupName("CLImprovedJump Jet");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 2;
        misc.flags = misc.flags.or(F_JUMP_JET, F_MEK_EQUIPMENT, MiscTypeFlag.S_IMPROVED);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 225),
              rulesRef(SourceBookCode.TW, 53),
              rulesRef(SourceBookCode.BMM, 18),
              rulesRef(SourceBookCode.CORE, 98)
        );
        // Jan 22 - Errata issued by CGL (Greekfire) for IJJs
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setISAdvancement(3067, 3068, 3069, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(3060, 3068, 3069, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CWX)
              .setProductionFactions(Faction.CWX, Faction.CWF, Faction.LC)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D);
        return misc;
    }

    public static MiscType createISPrototypeImprovedJumpJet() {
        MiscType misc = new MiscType();
        misc.name = "Prototype Improved Jump Jet";
        misc.setInternalName(EquipmentTypeLookup.PROTOTYPE_IMPROVED_JJ);
        misc.shortName = "Proto. Imp. Jump Jet";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.explosive = true;
        misc.flags = misc.flags.or(F_JUMP_JET, F_MEK_EQUIPMENT, MiscTypeFlag.S_IMPROVED,
              MiscTypeFlag.S_PROTOTYPE);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 97);
        // Not included in IO Progression data based on original source.
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setISAdvancement(3020, DATE_NONE, DATE_NONE, 3069)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.X)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createISPrototypeJumpJet() {
        MiscType misc = new MiscType();
        misc.name = "Primitive Prototype Jump Jet";
        misc.setInternalName(EquipmentTypeLookup.PROTOTYPE_JUMP_JET);
        misc.shortName = "Primitive Proto. Jump Jet";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_JUMP_JET, F_MEK_EQUIPMENT, MiscTypeFlag.S_PROTOTYPE);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 114);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setISAdvancement(2464, DATE_NONE, DATE_NONE, 2471, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setClanAdvancement(2464, DATE_NONE, DATE_NONE, 2471, DATE_NONE)
              .setClanApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createVehicularJumpJet() {
        MiscType misc = new MiscType();
        misc.name = "Jump Jet";
        misc.setInternalName(EquipmentTypeLookup.VEHICLE_JUMP_JET);
        misc.addLookupName("VJJ");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.tankSlots = 1;
        misc.flags = misc.flags.or(F_JUMP_JET, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, MiscTypeFlag.S_STANDARD);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(2650, 3083, DATE_NONE, 2840, 3083)
              .setApproximate(false, true, false, false, true)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.CHH)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // TODO Protomek Jump Jets See IO, pg 35
    public static MiscType createProtomekJumpJet() {
        MiscType misc = new MiscType();
        misc.name = "Jump Jet";
        misc.setInternalName(EquipmentTypeLookup.PROTOMEK_JUMP_JET);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_JUMP_JET, F_PROTOMEK_EQUIPMENT, MiscTypeFlag.S_STANDARD);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
            rulesRef(SourceBookCode.TM, 225),
            rulesRef(SourceBookCode.TW, 53),
            rulesRef(SourceBookCode.BMM, 18),
            rulesRef(SourceBookCode.CORE, 98)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setClanAdvancement(3055, 3060, 3060)
              .setClanApproximate(true, false, false)
              .setPrototypeFactions(Faction.CSJ)
              .setProductionFactions(Faction.CSJ)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.C, AvailabilityValue.C)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createExtendedJumpJet() {
        MiscType misc = new MiscType();
        // TODO Game Rules.
        misc.name = "Extended Jump Jet System";
        misc.setInternalName(EquipmentTypeLookup.EXTENDED_JUMP_JET_SYSTEM);
        misc.addLookupName("XJJ");
        misc.shortName = "Extended Jump Jet";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_JUMP_JET, F_PROTOMEK_EQUIPMENT, MiscTypeFlag.S_IMPROVED);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 59);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setClanAdvancement(3071, DATE_NONE, 3079, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CSR)
              .setProductionFactions(Faction.CSR)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createProtomekUMU() {
        MiscType misc = new MiscType();
        // TODO Game Rules.
        misc.name = "UMU";
        misc.setInternalName(EquipmentTypeLookup.PROTOMEK_UMU);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_UMU, F_PROTOMEK_EQUIPMENT, MiscTypeFlag.S_STANDARD);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
            rulesRef(SourceBookCode.IO_AE, 95),
            rulesRef(SourceBookCode.TW, 56),
            rulesRef(SourceBookCode.BMM, 117)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setClanAdvancement(3065, 3075, 3084)
              .setClanApproximate(true, true, false)
              .setPrototypeFactions(Faction.CBS)
              .setProductionFactions(Faction.CBS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createCLProtoMyomerBooster() {
        MiscType misc = new MiscType();

        misc.name = "Protomek Myomer Booster";
        misc.setInternalName(EquipmentTypeLookup.PROTOMEK_MYOMER_BOOSTER);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.bv = 0;
        misc.flags = misc.flags.or(F_MASC, F_PROTOMEK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 232);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setClanAdvancement(3066, 3068, 3075, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CBS, Faction.CIH)
              .setProductionFactions(Faction.CBS, Faction.CIH)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    // TODO Jump Pack / Mek Drop Pack see IO pg 35

    public static MiscType createISMASC() {
        MiscType misc = new MiscType();

        misc.name = "MASC";
        misc.setInternalName(EquipmentTypeLookup.IS_MASC);
        misc.addLookupName("IS MASC");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_MASC, F_MEK_EQUIPMENT, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        String[] saModes = { "Armed", "Off" };
        misc.setModes(saModes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 225),
              rulesRef(SourceBookCode.BMM, 116),
              rulesRef(SourceBookCode.CORE, 204),
              rulesRef(SourceBookCode.TW, 137)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setISAdvancement(2730, 2740, 3040, 2795, 3035)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.CC)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D);
        return misc;
    }

    public static MiscType createCLMASC() {
        MiscType misc = new MiscType();

        misc.name = "MASC";
        misc.setInternalName(EquipmentTypeLookup.CLAN_MASC);
        misc.addLookupName("Clan MASC");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.bv = 0;
        misc.flags = misc.flags.or(F_MASC, F_MEK_EQUIPMENT).andNot(F_FIGHTER_EQUIPMENT);
        misc.omniFixedOnly = true;
        String[] saModes = { "Armed", "Off" };
        misc.setModes(saModes);

        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 225),
              rulesRef(SourceBookCode.BMM, 116),
              rulesRef(SourceBookCode.CORE, 204),
              rulesRef(SourceBookCode.TW, 137)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setClanAdvancement(2820, 2827, 2835, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CIH)
              .setProductionFactions(Faction.CIH)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D);
        return misc;
    }

    public static MiscType createJumpBooster() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 2 LINES
        misc.name = "Mech Mechanical Jump Boosters";
        misc.shortName = "Jump Booster (Mech)";

        misc.setInternalName(EquipmentTypeLookup.MECHANICAL_JUMP_BOOSTER);
        misc.addLookupName("Jump Booster");
        misc.addLookupName(misc.name);
        misc.shortName = "Jump Booster";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.bv = 0;
        misc.flags = misc.flags.or(F_JUMP_BOOSTER, F_MEK_EQUIPMENT, F_VARIABLE_SIZE);
        misc.spreadable = true;
        misc.rulesRefs = rulesRefs(
            rulesRef(SourceBookCode.TO_AUE, 105),
            rulesRef(SourceBookCode.BMM, 116)
            );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setISAdvancement(DATE_NONE, 3060, 3083, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS, Faction.LC)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createChainDrape(String configurationName, MiscTypeFlag configurationFlag) {
        MiscType misc = new MiscType();

        misc.name = "Chain Drape (%s)".formatted(configurationName);
        misc.setInternalName("ChainDrape%s".formatted(configurationName));
        misc.addLookupName("ChainDrape %s".formatted(configurationName));
        misc.addLookupName("Chain Drape %s".formatted(configurationName));
        misc.shortName = "Chain Drape %s".formatted(configurationName);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 6;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_CHAIN_DRAPE, configurationFlag, F_MEK_EQUIPMENT);
        // Arcade Ops: UrbanFest
        misc.rulesRefs = rulesRefs(SourceBookCode.PS_AO_URBANFEST, 16);
        // No information about this is provided so we fill in essentially "blank" data
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(DATE_ES)
              .setISApproximate(true);

        return misc;
    }

    public static MiscType createISPartialWing() {
        MiscType misc = new MiscType();

        misc.name = "Partial Wing";
        misc.setInternalName("ISPartialWing");
        misc.addLookupName("IS Partial Wing");
        misc.addLookupName("PartialWing");
        misc.shortName = "Partial Wing";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 8;
        misc.spreadable = true;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PARTIAL_WING, F_MEK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 105),
              rulesRef(SourceBookCode.BMM, 116),
              rulesRef(SourceBookCode.CORE, 204)
        );
        misc.omniFixedOnly = true;
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3067, 3085, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.MERC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);

        return misc;
    }

    public static MiscType createCLPartialWing() {
        MiscType misc = new MiscType();

        misc.name = "Partial Wing";
        misc.setInternalName("CLPartialWing");
        misc.addLookupName("Clan Partial Wing");
        misc.addLookupName("Partial Wing (Clan)");
        misc.shortName = "Partial Wing";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 6;
        misc.spreadable = true;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PARTIAL_WING, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 105),
              rulesRef(SourceBookCode.BMM, 116),
              rulesRef(SourceBookCode.CORE, 204)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setClanAdvancement(3067, 3085, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.CJF)
              .setProductionFactions(Faction.CJF)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);

        return misc;
    }

    public static MiscType createProtoPartialWing() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 2 LINES
        misc.name = "ProtoMech Partial Wing";
        misc.setInternalName("ProtoMechPartialWing");

        misc.shortName = "Partial Wing";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PROTOMEK_EQUIPMENT, F_PARTIAL_WING);

        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 105);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setClanAdvancement(3067, 3085, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.CBS)
              .setProductionFactions(Faction.CSR)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);

        return misc;
    }

    public static MiscType createISUMU() {
        MiscType misc = new MiscType();
        misc.name = "UMU";
        misc.setInternalName(EquipmentTypeLookup.MEK_UMU);
        misc.addLookupName("ISUMU");
        misc.addLookupName("CLUMU");
        misc.addLookupName("IS Underwater Maneuvering Unit");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_UMU, F_MEK_EQUIPMENT);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 107),
              rulesRef(SourceBookCode.BMM, 19),
              rulesRef(SourceBookCode.BMM, 117)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setISAdvancement(DATE_NONE, 3066, 3084, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, true, false, false)
              .setClanAdvancement(DATE_NONE, 3061, 3084, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CGS)
              .setProductionFactions(Faction.LC, Faction.CWX)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);

        return misc;
    }

    public static MiscType createISVTOLJetBooster() {
        MiscType misc = new MiscType();
        misc.name = "VTOL Jet Booster";
        misc.setInternalName("ISVTOLJetBooster");
        misc.addLookupName("CLVTOLJetBooster");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags =
              misc.flags.or(F_JET_BOOSTER, F_SUPPORT_TANK_EQUIPMENT, F_VTOL_EQUIPMENT, F_MASC,
                    MiscTypeFlag.S_JET_BOOSTER);
        misc.criticalSlots = 1;
        misc.omniFixedOnly = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 162);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setISAdvancement(DATE_NONE, DATE_ES, 3078, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setClanAdvancement(DATE_NONE, DATE_ES, 3078, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CHH, Faction.FS)
              .setProductionFactions(Faction.FS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createISSuperCharger() {
        MiscType misc = new MiscType();

        misc.name = "Supercharger";
        misc.setInternalName(misc.name);
        misc.addLookupName("IS Super Charger");
        misc.addLookupName("ISSuperCharger");
        misc.addLookupName("CLSuperCharger");
        misc.addLookupName("CL SuperCharger");
        misc.addLookupName("CL Super Charger");
        misc.addLookupName("Supercharger (Clan)");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = COST_VARIABLE;
        misc.flags =
              misc.flags.or(MiscTypeFlag.F_MASC,
                    MiscTypeFlag.F_MEK_EQUIPMENT,
                    MiscTypeFlag.F_TANK_EQUIPMENT,
                    MiscTypeFlag.F_SUPPORT_TANK_EQUIPMENT,
                    MiscTypeFlag.S_SUPERCHARGER);
        misc.bv = 0;
        String[] saModes = { "Armed", "Off" };
        misc.setModes(saModes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 157),
              rulesRef(SourceBookCode.BMM, 116),
              rulesRef(SourceBookCode.CORE, 204),
              rulesRef(SourceBookCode.CORE, 205)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, DATE_ES, 3078, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setClanAdvancement(DATE_NONE, DATE_ES, 3078, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);

        return misc;
    }

    public static MiscType createTracks() {
        MiscType misc = new MiscType();

        misc.name = "Tracks";
        misc.setInternalName(EquipmentTypeLookup.MEK_TRACKS);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.spreadable = true;
        misc.bv = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_TRACKS, F_MEK_EQUIPMENT);

        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 249),
              rulesRef(SourceBookCode.TW, 143)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2430, 2440, 2500, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2430, 2440, 2500, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC);

        return misc;
    }

    public static MiscType createQVWheels() {
        MiscType misc = new MiscType();

        misc.name = "QuadVee Wheels";
        misc.setInternalName(EquipmentTypeLookup.QUADVEE_WHEELS);
        misc.addLookupName("Wheels");
        misc.shortName = "Wheels";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.spreadable = true;
        misc.bv = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_TRACKS, F_MEK_EQUIPMENT, MiscTypeFlag.S_QUADVEE_WHEELS);
        misc.omniFixedOnly = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 127);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setClanAdvancement(3130, 3135, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true)
              .setPrototypeFactions(Faction.CHH)
              .setProductionFactions(Faction.CHH);
        return misc;
    }

    // Armor (Mek/Vehicle/Fighter)

    // TODO - At some point the "Standard" below needs to be broken out as they
    // all have Separate Tech Advancement information.

    public static StructureType createStandardStructure() {
        StructureType misc = new StructureType(T_STRUCTURE_STANDARD);

        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_STANDARD);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_STANDARD));
        misc.addLookupName(misc.internalName + " Structure");
        misc.addLookupName("IS Standard Structure");
        misc.addLookupName("Clan Standard Structure");
        misc.addLookupName("Regular Structure");
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_VTOL_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT);
        misc.criticalSlots = 0;

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setStaticTechLevel(SimpleTechLevel.INTRO);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A);
        return misc;
    }

    public static MiscType createModularArmor() {
        MiscType misc = new MiscType();

        misc.name = "Modular Armor";
        misc.setInternalName("ISModularArmor");
        misc.addLookupName("IS Modular Armor");
        misc.addLookupName("CLModularArmor");
        misc.addLookupName("Clan Modular Armor");
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.cost = 10000;
        misc.flags = misc.flags.or(F_MODULAR_ARMOR,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_VTOL_EQUIPMENT);
        misc.bv = BV_VARIABLE;
        misc.baseDamageAbsorptionRate = 10;
        misc.baseDamageCapacity = 10;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 93);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3072, 3096, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(3074, 3096, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.CS, Faction.CWX)
              .setProductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // Armor (Conventional Infantry)

    public static MiscType createISAblativeStandardInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Ablative, Standard";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISAblativeStandard");
        misc.damageDivisor = 1.0;
        misc.cost = 1000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_ENCUMBERING);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_ES, 2300, 2305, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, 2300, 2305, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createISAblativeConcealedInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Ablative, Concealed";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISAblativeConcealed");
        misc.damageDivisor = 1.0;
        misc.cost = 1500;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2390, 2400, 2410, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2390, 2400, 2410, 2820, DATE_NONE)
              .setClanApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);

        return misc;
    }

    public static MiscType createISAblativeFlakStandardArmorInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Ablative/Flak, Standard";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISAblativeFlakStandard");
        misc.addLookupName("CLAblativeFlakStandard");
        misc.damageDivisor = 1.0;
        misc.cost = 800;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);

        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.B, AvailabilityValue.A)
              .setISAdvancement(2300, 2305, 2310, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2300, 2305, 2310, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TA)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createISAblativeFlakConcealedArmorInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Ablative/Flak, Concealed";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISAblativeFlakConcealed");
        misc.addLookupName("CLAblativeFlakConcealed");
        misc.damageDivisor = 1.0;
        misc.cost = 1400;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.B)
              .setISAdvancement(2390, 2300, 2305, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2390, 2300, 2305, 2825, DATE_NONE)
              .setClanApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISBallisticPlateStandardInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Ballistic Plate, Standard";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISBallisticPlateStandard");
        misc.addLookupName("CLBallisticPlateStandard");
        misc.damageDivisor = 2.0;
        misc.cost = 1600;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_ENCUMBERING);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(2305, 2310, 2315, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2305, 2310, 2315, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TA)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createBallisticPlateConcealedInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Ballistic Plate, Concealed";
        misc.setInternalName(misc.name);
        misc.addLookupName("BallisticPlateConcealed");
        misc.damageDivisor = 1.0;
        misc.cost = 2880;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);

        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(2810, 2820, 2822, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC);
        return misc;
    }

    public static MiscType createClothingFatiguesInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Clothing, Fatigues/Civilian/Non-Armored";
        misc.setInternalName(misc.name);
        misc.addLookupName("Fatigues");
        misc.damageDivisor = 1.0;
        misc.cost = 25;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createClothingLeatherHideInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Clothing, Leather/Synthetic Hide";
        misc.setInternalName(misc.name);
        misc.addLookupName("ClothingLeather");
        misc.damageDivisor = 1.0;
        misc.cost = 100;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createClothingLightInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Clothing, Light (e.g. Summer Wear/None)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ClothingLightNone");
        misc.damageDivisor = 0.5;
        misc.cost = 15;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISEngineeringSuitInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Engineering Suit";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISEngineeringSuit");
        misc.addLookupName("CLEngineeringSuit");
        misc.damageDivisor = 1.0;
        misc.cost = 7500;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_ENCUMBERING,
              MiscTypeFlag.S_SPACE_SUIT,
              MiscTypeFlag.S_HAZARDOUS_LIQ);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(2340, 2350, 2351, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2340, 2350, 2351, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC);

        return misc;
    }

    public static MiscType createISEnvironmentSuitLightInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Environment Suit, Light";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISEnvironmentSuitLight");
        misc.addLookupName("CLEnvironmentSuitLight");
        misc.damageDivisor = 1.0;
        misc.cost = 200;
        // A Light Environment Suit qualifies XCT Troops for a tainted atmosphere but not for a toxic one,
        // TO:AUE p.162.
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_ENCUMBERING,
              MiscTypeFlag.S_SPACE_SUIT,
              MiscTypeFlag.S_HAZARDOUS_LIQ,
              MiscTypeFlag.S_TAINTED_ATMOSPHERE);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_ES, DATE_ES, 2100, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, 2100, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISEnvironmentSuitHostileInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Environment Suit, Hostile";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISEnvironmentSuitHostile");
        misc.addLookupName("CLEnvironmentSuitHostile");
        misc.damageDivisor = 2.0;
        misc.cost = 10000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_ENCUMBERING,
              MiscTypeFlag.S_SPACE_SUIT,
              MiscTypeFlag.S_XCT_VACUUM,
              MiscTypeFlag.S_COLD_WEATHER,
              MiscTypeFlag.S_HOT_WEATHER,
              MiscTypeFlag.S_HAZARDOUS_LIQ,
              MiscTypeFlag.S_TAINTED_ATMOSPHERE,
              MiscTypeFlag.S_TOXIC_ATMOSPHERE);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_ES, 2300, 2302, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, 2300, 2302, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC);
        return misc;
    }

    public static MiscType createISEnvironmentSuitMarineInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Environment Suit, Marine";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISEnvironmentSuitMarine");
        misc.addLookupName("CLEnvironmentSuitMarine");
        misc.damageDivisor = 2.0;
        misc.cost = 15000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_SPACE_SUIT,
              MiscTypeFlag.S_XCT_VACUUM,
              MiscTypeFlag.S_COLD_WEATHER,
              MiscTypeFlag.S_HOT_WEATHER,
              MiscTypeFlag.S_HAZARDOUS_LIQ,
              MiscTypeFlag.S_TAINTED_ATMOSPHERE,
              MiscTypeFlag.S_TOXIC_ATMOSPHERE);

        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(2315, 2325, 2330, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2315, 2325, 2330, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TC)
              .setProductionFactions(Faction.TC);
        return misc;
    }

    public static MiscType createISFlakStandardInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Flak, Standard";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISFlakStandard");
        misc.damageDivisor = 1.0;
        misc.cost = 150;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_ES, DATE_ES, 2200, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, 2200, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISFlakConcealedInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Flak, Concealed";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISFlakConcealed");
        misc.damageDivisor = 1.0;
        misc.cost = 225;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_ES, DATE_ES, 2230, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, 2230, 2825, DATE_NONE)
              .setClanApproximate(false, false, false, true, false);
        return misc;
    }

    public static MiscType createISHeatSuitInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Heat Suit";
        misc.setInternalName(misc.name);
        misc.addLookupName("HeatSuit");
        misc.damageDivisor = 1.0;
        misc.cost = 100;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_HOT_WEATHER);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.B)
              .setISAdvancement(2350, 2355, 2358, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2350, 2355, 2358, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);

        return misc;
    }

    public static MiscType createISMekWarriorCombatSuitInfArmor() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 3 LINES
        misc.name = "MechWarrior Combat Suit";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISMechWarriorCombatSuit");

        misc.damageDivisor = 1.0;
        misc.cost = 20000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_COMBAT_SUIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2690, 2790, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2690, 2790, 2820, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.DC);
        return misc;
    }

    /**
     * The everyday Inner Sphere MekWarrior kit: a cooling vest, a standard neurohelmet, shorts and plasteel boots
     * (A Time of War p.294).
     * <p>
     * Converted by the rules for carrying personal armor to the Total Warfare scale: only torso coverage counts
     * toward the damage divisor, so the vest's BAR of 1/2/0/1 sums to 4, divides to 0.4 and rounds to nothing, which
     * the rule then floors at 0.5. The neurohelmet is described as encumbering, and that carries to the kit. The
     * ratings are the most restrictive of the four pieces and the cost is their sum.
     */
    public static MiscType createMekWarriorKitBasicInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "MekWarrior Kit (Basic)";
        misc.setInternalName(misc.name);
        misc.addLookupName("MekWarriorKitBasic");
        misc.damageDivisor = 0.5;
        misc.cost = 1281;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_ENCUMBERING);

        misc.rulesRefs = rulesRefs(SourceBookCode.ATOW, 294);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.B)
              .setISAdvancement(2440, 2460, 2461, DATE_NONE, DATE_NONE)
              .setClanAdvancement(2440, 2460, 2461, DATE_NONE, DATE_NONE);
        return misc;
    }

    /**
     * The Inner Sphere elite and ComStar MekWarrior kit: a combat suit, a combat neurohelmet and plasteel boots
     * (A Time of War p.294).
     * <p>
     * The suit's torso BAR of 2/5/1/3 sums to 11 and divides to a damage divisor of 1, and the helmet's encumbrance
     * carries to the kit. The helmet "may be sealed in hostile environments" with an hour of its own air, which is
     * why the kit answers air a crew would otherwise have to breathe. It has no gloves, which the aerospace kit
     * lists as required to seal, so the ensemble never becomes pressure-tight and does not answer vacuum. What that
     * protection amounts to is decided by the optional rule in {@code CrewArmorKitRules}.
     */
    public static MiscType createMekWarriorKitAdvancedInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "MekWarrior Kit (Advanced)";
        misc.setInternalName(misc.name);
        misc.addLookupName("MekWarriorKitAdvanced");
        misc.damageDivisor = 1.0;
        misc.cost = 21575;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_ENCUMBERING,
              MiscTypeFlag.S_COMBAT_SUIT);

        misc.rulesRefs = rulesRefs(SourceBookCode.ATOW, 294);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2690, 2790, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2690, 2790, 2820, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.DC);
        return misc;
    }

    /**
     * The Clan MekWarrior kit: a cooling suit, a Clan neurohelmet and boots (A Time of War p.294).
     * <p>
     * The cooling suit's torso BAR of 2/2/1/1 sums to 6 and divides to a damage divisor of 1. Nothing in the kit is
     * described as encumbering. It is cooling gear, so it answers heat, and its dates follow the Clan cooling suit
     * MegaMek already carries.
     */
    public static MiscType createMekWarriorKitClanInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "MekWarrior Kit (Clan)";
        misc.setInternalName(misc.name);
        misc.addLookupName("MekWarriorKitClan");
        misc.damageDivisor = 1.0;
        misc.cost = 10100;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_HOT_WEATHER);

        misc.rulesRefs = rulesRefs(SourceBookCode.ATOW, 294);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.B)
              .setClanAdvancement(2480, 2500, 3065, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false);
        return misc;
    }

    /**
     * The aerospace fighter pilot's kit: a combat flight suit, a pilot's neurohelmet, flight gloves and boots
     * (A Time of War p.294).
     * <p>
     * The flight suit's torso BAR of 2/3/2/2 sums to 9 and divides to a damage divisor of 1. Unlike the MekWarrior
     * kits this one closes completely, the table listing the gloves and boots as required to seal it, and it carries
     * forty-eight hours of life support. By the conversion rule for sealed armor its wearer can therefore operate in
     * vacuum, which puts it alongside the combat spacesuit rather than alongside the combat suit.
     */
    public static MiscType createAerospacePilotKitInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Aerospace Fighter Pilot Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("AerospacePilotKit");
        misc.damageDivisor = 1.0;
        misc.cost = 4275;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_SPACE_SUIT,
              MiscTypeFlag.S_XCT_VACUUM,
              MiscTypeFlag.S_TAINTED_ATMOSPHERE,
              MiscTypeFlag.S_TOXIC_ATMOSPHERE);

        misc.rulesRefs = rulesRefs(SourceBookCode.ATOW, 294);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2190, 2200, 2200, DATE_NONE, DATE_NONE)
              .setClanAdvancement(2190, 2200, 2200, DATE_NONE, DATE_NONE);
        return misc;
    }

    /**
     * A tanker's smock, which replaces the torso armor of standard infantry attire and carries cooling systems
     * (A Time of War p.295).
     * <p>
     * Its torso BAR of 3/5/5/3 sums to 16 and divides to 1.6, which rounds to a damage divisor of 2. Being a single
     * torso garment it is not encumbering, and its cooling answers heat.
     */
    public static MiscType createTankersSmockInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Tanker's Smock";
        misc.setInternalName(misc.name);
        misc.addLookupName("TankersSmock");
        misc.damageDivisor = 2.0;
        misc.cost = 275;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_HOT_WEATHER);

        misc.rulesRefs = rulesRefs(SourceBookCode.ATOW, 295);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.B, AvailabilityValue.C)
              .setISAdvancement(2440, 2460, 2461, DATE_NONE, DATE_NONE)
              .setClanAdvancement(2440, 2460, 2461, DATE_NONE, DATE_NONE);
        return misc;
    }

    public static MiscType createISMekWarriorCoolingSuitInfArmor() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 3 LINES
        misc.name = "MechWarrior Cooling Suit";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISMechWarriorCoolingSuit");

        misc.damageDivisor = 1.0;
        misc.cost = 500;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_HOT_WEATHER);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2480, 2500, 3065, 2850, 3050)
              .setISApproximate(true, false, false, true, false)
              .setClanAdvancement(2480, 2500, 3065, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.CS);
        return misc;
    }

    public static MiscType createMekWarriorCoolingVestInfArmor() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 3 LINES
        misc.name = "MechWarrior Cooling Vest (Only)";
        misc.setInternalName(misc.name);
        misc.addLookupName("MechWarriorCoolingVest");

        misc.damageDivisor = 0.5;
        misc.cost = 200;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(2440, 2460, 2461, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setClanAdvancement(2440, 2460, 2461, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createMyomerSuitInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Myomer, Suit";
        misc.setInternalName(misc.name);
        misc.addLookupName("MyomerSuit");
        misc.damageDivisor = 2.0;
        misc.cost = 5800;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_ENCUMBERING);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3045, 3047, 3052, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC);
        return misc;
    }

    public static MiscType createMyomerVestInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Myomer, Vest";
        misc.setInternalName(misc.name);
        misc.addLookupName("MyomerVest");
        misc.damageDivisor = 2.0;
        misc.cost = 1800;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3044, 3045, 3051, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC);
        return misc;
    }

    public static MiscType createNeoChainMailInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Neo-Chainmail";
        misc.setInternalName(misc.name);
        misc.addLookupName("NeoChainmail");
        misc.damageDivisor = 1.0;
        misc.cost = 920;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(3062, 3065, 3066, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS);
        return misc;
    }

    public static MiscType createParkaInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Parka";
        misc.setInternalName(misc.name);
        misc.damageDivisor = 1.0;
        misc.cost = 50;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_COLD_WEATHER);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createSnowSuitInfArmor() {
        MiscType misc = new MiscType();
        misc.name = "Snowsuit";
        misc.setInternalName(misc.name);
        misc.addLookupName("SnowSuit");
        misc.damageDivisor = 1.0;
        misc.cost = 70;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_COLD_WEATHER,
              MiscTypeFlag.S_ENCUMBERING);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_PS, DATE_PS)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createSpaceSuitInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Spacesuit";
        misc.setInternalName(misc.name);
        misc.damageDivisor = 1.0;
        misc.cost = 5000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_ENCUMBERING,
              MiscTypeFlag.S_SPACE_SUIT,
              MiscTypeFlag.S_XCT_VACUUM,
              MiscTypeFlag.S_COLD_WEATHER,
              MiscTypeFlag.S_HAZARDOUS_LIQ,
              MiscTypeFlag.S_TAINTED_ATMOSPHERE,
              MiscTypeFlag.S_TOXIC_ATMOSPHERE);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_ES, DATE_ES)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_ES, DATE_ES)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createSpacesuitCombatInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Spacesuit, Combat";
        misc.setInternalName(misc.name);
        misc.addLookupName("SpacesuitCombat");
        misc.damageDivisor = 1.0;
        misc.cost = 7000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT,
              F_ARMOR_KIT,
              MiscTypeFlag.S_ENCUMBERING,
              MiscTypeFlag.S_SPACE_SUIT,
              MiscTypeFlag.S_XCT_VACUUM,
              MiscTypeFlag.S_COLD_WEATHER,
              MiscTypeFlag.S_HAZARDOUS_LIQ,
              MiscTypeFlag.S_TAINTED_ATMOSPHERE,
              MiscTypeFlag.S_TOXIC_ATMOSPHERE);

        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, 2200, DATE_ES)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, 2200, DATE_ES)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createCapellanConfederationInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Capellan Confederation Armor Kit (3050)";
        misc.setInternalName(misc.name);
        misc.addLookupName("LiaoKit");
        misc.damageDivisor = 1.0;
        misc.cost = 450;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.C, AvailabilityValue.B)
              .setISAdvancement(3045, 3050, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CC)
              .setProductionFactions(Faction.CC);
        return misc;
    }

    public static MiscType createClanInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Clan Armor Kit (All)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ClanKit");
        misc.damageDivisor = 2.0;
        misc.cost = 5560;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.C)
              .setClanAdvancement(2850, 2900, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CHH)
              .setProductionFactions(Faction.CLAN)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createComstarInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "ComStar Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("CSInfKit");
        misc.addLookupName("ComstarKit");
        misc.damageDivisor = 2.0;
        misc.cost = 4280;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.E)
              .setISAdvancement(2825, 2830, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CS)
              .setProductionFactions(Faction.CS);
        return misc;
    }

    public static MiscType createDraconisCombineInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Draconis Combine Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("KuritaKit");
        misc.damageDivisor = 1.0;
        misc.cost = 360;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2620, 2625, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC);
        return misc;
    }

    public static MiscType createFedSunsInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Federated Suns Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("DavionKit");
        misc.damageDivisor = 1.0;
        misc.cost = 750;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.F)
              .setISAdvancement(2325, 2330, DATE_NONE, 3035, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS);
        return misc;
    }

    public static MiscType createFedComInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Fed Suns/Fed Commonwealth Infantry Kit (3030-3066)";
        misc.addLookupName("Fed Suns/Fed Commonweath Infantry Kit (3030-3066)");
        misc.setInternalName(misc.name);
        misc.addLookupName("DavionKit3030");
        misc.addLookupName("EarlyFedComKit");
        misc.damageDivisor = 2;
        misc.cost = 1040;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.B, AvailabilityValue.E)
              .setISAdvancement(3025, 3030, DATE_NONE, 3070, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FS, Faction.LC)
              .setProductionFactions(Faction.FS, Faction.LC);
        return misc;
    }

    public static MiscType createFedSunsLateInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Fed Suns Infantry Kit (3067+)";
        misc.setInternalName(misc.name);
        misc.addLookupName("DavionKit3067");
        misc.addLookupName("LateDavionKit");
        misc.damageDivisor = 2.0;
        misc.cost = 2080;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_ENCUMBERING);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(3065, 3067, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS);
        return misc;
    }

    public static MiscType createFRRInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Free Rasalhague Republic Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("FRRKit");
        misc.damageDivisor = 1.0;
        misc.cost = 360;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(3035, 3040, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FR)
              .setProductionFactions(Faction.FR);
        return misc;
    }

    public static MiscType createFWLEarlyInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Free Worlds League Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("MarikKit");
        misc.damageDivisor = 1.0;
        misc.cost = 950;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.D)
              .setISAdvancement(2280, 2290, DATE_NONE, 3050, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FW)
              .setProductionFactions(Faction.FW);
        return misc;
    }

    public static MiscType createFWLLateInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Free Worlds League Infantry Kit (3035+)";
        misc.setInternalName(misc.name);
        misc.addLookupName("MarikKit3035");
        misc.addLookupName("LateMarikKit");
        misc.damageDivisor = 2.0;
        misc.cost = 1830;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_ENCUMBERING);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(3030, 3035, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FW)
              .setProductionFactions(Faction.FW);
        return misc;
    }

    public static MiscType createLyranInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Lyran Commonwealth Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("SteinerKit");
        misc.damageDivisor = 1.0;
        misc.cost = 650;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.E)
              .setISAdvancement(2420, 2425, DATE_NONE, 3067, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC);
        return misc;
    }

    public static MiscType createLyranLateInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Lyran Alliance/Lyran Commonwealth (3060+) Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("SteinerKit3060");
        misc.damageDivisor = 2.0;
        misc.cost = 730;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.B, AvailabilityValue.E)
              .setISAdvancement(3058, 3060, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC);
        return misc;
    }

    public static MiscType createCanopusInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Magistracy of Canopus Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("CanopianKit");
        misc.damageDivisor = 1.0;
        misc.cost = 400;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2600, 2610, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.MC)
              .setProductionFactions(Faction.MC);
        return misc;
    }

    public static MiscType createMarianInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Marian Hegemony Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("MarianKit");
        misc.damageDivisor = 2.0;
        misc.cost = 1580;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(3045, 3049, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CC)
              .setProductionFactions(Faction.MH);
        return misc;
    }

    public static MiscType createISSLDFInfArmor() {
        MiscType misc = new MiscType();

        // Stats converted from AToW
        misc.name = "SLDF Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("SLDFKit");
        misc.damageDivisor = 2.0;
        misc.cost = 5000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.ATOW_COMPANION, 195);
        // Kit never really goes extinct but should be very rare.
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(2570, 2575, 2580, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2570, 2575, 2580, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createTaurianInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Taurian Concordat/Calderon Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("TaurianKit");
        misc.damageDivisor = 1.0;
        misc.cost = 370;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(3045, 3047, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TC)
              .setProductionFactions(Faction.TC, Faction.CP);
        return misc;
    }

    public static MiscType createWoBInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Word of Blake Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("WoBKit");
        misc.damageDivisor = 2.0;
        misc.cost = 4300;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.F)
              .setISAdvancement(3053, 3055, DATE_NONE, 3081, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.WB)
              .setProductionFactions(Faction.WB);
        return misc;
    }

    public static MiscType createGenericInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Generic Infantry Kit";
        misc.setInternalName(misc.name);
        misc.addLookupName("GenericKit");
        misc.damageDivisor = 1.0;
        misc.cost = 330;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public static MiscType createVintageBulletProofVest() {
        MiscType misc = new MiscType();

        misc.name = "Vintage Bulletproof Vest";
        misc.setInternalName(misc.name);
        misc.addLookupName("BulletproofVest");
        misc.damageDivisor = 1.0;
        misc.cost = 500;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT);
        misc.rulesRefs = rulesRefs(SourceBookCode.ATOW_COMPANION, 195);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.E)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public static MiscType createVintageBombSuit() {
        MiscType misc = new MiscType();

        misc.name = "Vintage Bomb Suit";
        misc.setInternalName(misc.name);
        misc.addLookupName("BombSuit");
        misc.damageDivisor = 1.0;
        misc.cost = 750;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_ENCUMBERING);
        misc.rulesRefs = rulesRefs(SourceBookCode.ATOW_COMPANION, 195);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Sneak Suits
    public static MiscType createDESTInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "DEST Infiltration Suit";
        misc.setInternalName(misc.name);
        misc.addLookupName("DESTSuit");
        misc.damageDivisor = 1.0;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_DEST);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(2785, 2800, DATE_NONE, 2845, 3045)
              .setISApproximate(true, true, false, true, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC);

        return misc;
    }

    public static MiscType createISSneakCamoSystemInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Sneak Suit (Camo)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISSneakSuitCamo");
        misc.damageDivisor = 1.0;
        misc.cost = 7000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_SNEAK_CAMO);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(2430, 2450, 2500, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2430, 2450, 2500, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISSneakIRSystemInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Sneak Suit (IR)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISSneakSuitIR");
        misc.damageDivisor = 1.0;
        misc.cost = 7000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_SNEAK_IR);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(2430, 2450, 2500, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2430, 2450, 2500, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISSneakECMSystemInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Sneak Suit (ECM)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISSneakSuitECM");
        misc.damageDivisor = 1.0;
        misc.cost = 7000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_SNEAK_ECM);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(2430, 2450, 2500, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2430, 2450, 2500, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    // Two System Sneak Suits

    public static MiscType createISSneakCamoIRInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Sneak Suit (Camo/IR)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISSneakSuitCamoIR");
        misc.damageDivisor = 1.0;
        misc.cost = 21000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_SNEAK_CAMO, MiscTypeFlag.S_SNEAK_IR);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(2445, 2460, 2505, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2445, 2460, 2505, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISSneakCamoECMInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Sneak Suit (Camo/ECM)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISSneakSuitCamoECM");
        misc.damageDivisor = 1.0;
        misc.cost = 21000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_SNEAK_CAMO, MiscTypeFlag.S_SNEAK_ECM);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(2445, 2460, 2505, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2445, 2460, 2505, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISSneakIRECMInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Sneak Suit (IR/ECM)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISSneakSuitIRECM");
        misc.damageDivisor = 1.0;
        misc.cost = 21000;
        misc.flags = misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_SNEAK_IR, MiscTypeFlag.S_SNEAK_ECM);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(2445, 2460, 2505, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2445, 2460, 2505, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    // Three System Sneak Suits

    public static MiscType createISSneakThreeSystemInfArmor() {
        MiscType misc = new MiscType();

        misc.name = "Sneak Suit (Camo/IR/ECM)";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISSneakSuitCamoIRECM");
        misc.damageDivisor = 1.0;
        misc.cost = 28000;
        misc.flags =
              misc.flags.or(F_INF_EQUIPMENT, F_ARMOR_KIT, MiscTypeFlag.S_SNEAK_CAMO, MiscTypeFlag.S_SNEAK_IR,
                    MiscTypeFlag.S_SNEAK_ECM);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 130);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(2465, 2475, 2510, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2465, 2475, 2510, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISArmoredMotiveSystem() {
        MiscType misc = new MiscType();
        misc.name = "Armored Motive System";
        misc.setInternalName("ISArmoredMotiveSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.omniFixedOnly = true;
        misc.flags = misc.flags.or(F_ARMORED_MOTIVE_SYSTEM, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 95);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3071, 3083, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.FW)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createCLArmoredMotiveSystem() {
        MiscType misc = new MiscType();
        misc.name = "Armored Motive System";
        misc.setInternalName("CLArmoredMotiveSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.omniFixedOnly = true;
        misc.flags = misc.flags.or(F_ARMORED_MOTIVE_SYSTEM, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 95);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(3057, 3083, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.CHH)
              .setProductionFactions(Faction.CHH)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // BattleMek Melee Weapons
    public static MiscType createChainWhip() {
        MiscType misc = new MiscType();

        misc.name = "Chain Whip";
        misc.setInternalName(misc.name);
        misc.tonnage = 3;
        misc.criticalSlots = 2;
        misc.cost = 120000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_CHAIN_WHIP).andNot(F_FIGHTER_EQUIPMENT);
        misc.toHitModifier = -2;
        misc.bv = 5.175;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 100);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3071, 3084, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.WB)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISClaw() {
        MiscType misc = new MiscType();

        misc.name = "Claw";
        misc.setInternalName("ISClaw");
        misc.addLookupName("ClClaw");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_HAND_WEAPON, F_MEK_EQUIPMENT, MiscTypeFlag.S_CLAW);
        misc.bv = BV_VARIABLE;
        misc.toHitModifier = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 101),
              rulesRef(SourceBookCode.CORE, 194)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, 3050, 3110, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(DATE_NONE, 3090, 3110, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC, Faction.CJF)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createISFlail() {
        MiscType misc = new MiscType();
        misc.name = "Flail";
        misc.setInternalName("IS Flail");
        misc.addLookupName("Flail");
        misc.tonnage = 5;
        misc.criticalSlots = 4;
        misc.cost = 110000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_FLAIL);
        misc.bv = 11;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 101),
              rulesRef(SourceBookCode.BMM, 109)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3057, DATE_NONE, 3079, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createHatchet() {
        MiscType misc = new MiscType();

        misc.name = "Hatchet";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_HATCHET);
        misc.toHitModifier = -1;
        misc.bv = BV_VARIABLE;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 220),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 194),
              rulesRef(SourceBookCode.TW, 146)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(3015, 3022, 3025, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.LC, Faction.FS)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.INTRO);
        return misc;
    }

    public static MiscType createISLance() {
        MiscType misc = new MiscType();
        misc.name = "Lance";
        misc.setInternalName("IS Lance");
        misc.addLookupName("ISLance");
        misc.addLookupName("Lance");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_LANCE);
        misc.toHitModifier = 1;
        misc.bv = BV_VARIABLE;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 102),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 194)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3064, 3083, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createMace() {
        MiscType misc = new MiscType();

        misc.name = "Mace";
        misc.setInternalName(misc.name);
        misc.addLookupName("THB Mace");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = 130000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_MACE).andNot(F_FIGHTER_EQUIPMENT);
        misc.toHitModifier = 1;
        misc.bv = BV_VARIABLE;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 102),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 194)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, 3061, 3079, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createRetractableBlade() {
        MiscType misc = new MiscType();

        misc.name = "Retractable Blade";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags =
              misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_RETRACTABLE_BLADE).andNot(F_FIGHTER_EQUIPMENT);
        misc.toHitModifier = -2;
        misc.bv = BV_VARIABLE;
        misc.setInstantModeSwitch(true);
        String[] modes = { "retracted", "extended" };
        misc.setModes(modes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 236),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 194),
              rulesRef(SourceBookCode.TW, 139)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setAdvancement(2400, 2420, 3075, DATE_NONE, DATE_NONE)
              .setApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createISSmallShield() {
        MiscType misc = new MiscType();

        misc.name = "Shield (Small)";
        misc.setInternalName("ISSmallShield");
        misc.addLookupName("Small Shield");
        misc.sortingName = "Shield B";
        misc.tonnage = 2;
        misc.criticalSlots = 3;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_SHIELD, F_MEK_EQUIPMENT, MiscTypeFlag.S_SHIELD_SMALL);
        misc.bv = 50;
        misc.setInstantModeSwitch(true);
        String[] modes = { S_NO_SHIELD, S_ACTIVE_SHIELD, S_PASSIVE_SHIELD };
        misc.setModes(modes);
        misc.baseDamageAbsorptionRate = 3;
        misc.baseDamageCapacity = 11;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 103),
              rulesRef(SourceBookCode.CORE, 195)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3067, 3079, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISMediumShield() {
        MiscType misc = new MiscType();

        misc.name = "Shield (Medium)";
        misc.setInternalName("ISMediumShield");
        misc.addLookupName("Medium Shield");
        misc.sortingName = "Shield C";
        misc.tonnage = 4;
        misc.criticalSlots = 5;
        misc.cost = 100000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_SHIELD, F_MEK_EQUIPMENT, MiscTypeFlag.S_SHIELD_MEDIUM);
        misc.bv = 135;
        misc.setInstantModeSwitch(true);
        String[] modes = { S_NO_SHIELD, S_ACTIVE_SHIELD, S_PASSIVE_SHIELD };
        misc.setModes(modes);
        misc.baseDamageAbsorptionRate = 5;
        misc.baseDamageCapacity = 18;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 103),
              rulesRef(SourceBookCode.CORE, 195)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3067, 3079, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISLargeShield() {
        MiscType misc = new MiscType();

        misc.name = "Shield (Large)";
        misc.setInternalName("ISLargeShield");
        misc.addLookupName("Large Shield");
        misc.sortingName = "Shield D";
        misc.tonnage = 6;
        misc.criticalSlots = 7;
        misc.cost = 300000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_SHIELD, F_MEK_EQUIPMENT, MiscTypeFlag.S_SHIELD_LARGE);
        misc.bv = 263;
        misc.setInstantModeSwitch(true);
        String[] modes = { S_NO_SHIELD, S_ACTIVE_SHIELD, S_PASSIVE_SHIELD };
        misc.setModes(modes);
        misc.baseDamageAbsorptionRate = 7;
        misc.baseDamageCapacity = 25;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 103),
              rulesRef(SourceBookCode.CORE, 195)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3067, 3079, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createSpikes() {
        MiscType misc = new MiscType();

        misc.name = "Spikes";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_SPIKES, F_MEK_EQUIPMENT);
        misc.bv = 4;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 103),
              rulesRef(SourceBookCode.CORE, 196)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3051, 3082, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createSword() {
        MiscType misc = new MiscType();
        misc.name = "Sword";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_SWORD).andNot(F_FIGHTER_EQUIPMENT);
        misc.toHitModifier = -2;
        misc.bv = BV_VARIABLE;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 237),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 196),
              rulesRef(SourceBookCode.TW, 146)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(3050, 3058, 3060)
              .setISApproximate(true, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createTalons() {
        MiscType misc = new MiscType();

        misc.name = "Talons";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.spreadable = true;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_TALON, F_MEK_EQUIPMENT);
        misc.bv = BV_VARIABLE;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 103),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 196)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(3072, 3087, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.CJF)
              .setProductionFactions(Faction.CJF)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISSmallVibroblade() {
        MiscType misc = new MiscType();
        misc.name = "Vibroblade (Small)";
        misc.setInternalName("ISSmallVibroblade");
        misc.addLookupName("Small Vibroblade");
        misc.sortingName = "Vibro B";
        misc.tonnage = 3;
        misc.criticalSlots = 1;
        misc.cost = 150000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_VIBRO_SMALL);
        misc.toHitModifier = -2;
        misc.bv = 12;
        misc.setInstantModeSwitch(true);
        String[] modes = { "Inactive", "Active" };
        misc.setModes(modes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 104),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 196)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3065, 3091, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISMediumVibroblade() {
        MiscType misc = new MiscType();
        misc.name = "Vibroblade (Medium)";
        misc.setInternalName("ISMediumVibroblade");
        misc.addLookupName("Medium Vibroblade");
        misc.sortingName = "Vibro C";
        misc.tonnage = 5;
        misc.criticalSlots = 2;
        misc.cost = 400000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_VIBRO_MEDIUM);
        misc.toHitModifier = -2;
        misc.bv = 17;
        misc.setInstantModeSwitch(true);
        String[] modes = { "Inactive", "Active" };
        misc.setModes(modes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 104),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 196)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3065, 3091, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISLargeVibroblade() {
        MiscType misc = new MiscType();

        misc.name = "Vibroblade (Large)";
        misc.setInternalName("ISLargeVibroblade");
        misc.addLookupName("Large Vibroblade");
        misc.sortingName = "Vibro D";
        misc.tonnage = 7;
        misc.criticalSlots = 4;
        misc.cost = 750000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_VIBRO_LARGE);
        misc.toHitModifier = -2;
        misc.bv = 24;
        misc.setInstantModeSwitch(true);
        String[] modes = { "Inactive", "Active" };
        misc.setModes(modes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 104),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 196)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3065, 3091, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // ADDING THE CLUBS FOUND LYING AROUND TO THIS SECTION.
    public static MiscType createTreeClub() {
        MiscType misc = new MiscType();

        misc.name = "Tree Club";
        misc.setInternalName(EquipmentTypeLookup.TREE_CLUB);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_TREE_CLUB, MiscTypeFlag.S_CLUB);
        misc.bv = 0;

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createGirderClub() {
        MiscType misc = new MiscType();

        misc.name = "Girder Club";
        misc.setInternalName(EquipmentTypeLookup.GIRDER_CLUB);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_CLUB);
        misc.bv = 0;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createLimbClub() {
        MiscType misc = new MiscType();

        misc.name = "Limb Club";
        misc.setInternalName(EquipmentTypeLookup.LIMB_CLUB);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, MiscTypeFlag.S_CLUB);
        misc.bv = 0;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.X);
        return misc;
    }

    // C3 Systems. - Master Units under Weapons.

    public static MiscType createC3S() {
        MiscType misc = new MiscType();

        misc.name = "C3 Computer (Slave)";
        misc.setInternalName("ISC3SlaveUnit");
        misc.addLookupName("IS C3 Slave");
        misc.addLookupName("C3 Computer [Slave]");
        misc.shortName = "C3 Slave";
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.cost = 250000;
        misc.flags = misc.flags.or(F_C3S, MiscTypeFlag.ANY_C3, F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_HEAVY_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 209),
              rulesRef(SourceBookCode.BMM, 110),
              rulesRef(SourceBookCode.CORE, 198),
              rulesRef(SourceBookCode.TW, 131)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3039, 3050, 3065, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createC3I() {
        MiscType misc = new MiscType();

        misc.name = "Improved C3 Computer (C3I)";
        misc.setInternalName("ISC3iUnit");
        misc.addLookupName("ISImprovedC3CPU");
        misc.addLookupName("IS C3i Computer");
        misc.shortName = "C3i";
        misc.tonnage = 2.5f;
        misc.criticalSlots = 2;
        misc.svSlots = 1;
        misc.cost = 750000;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TW, 133),
              rulesRef(SourceBookCode.BMM, 112),
              rulesRef(SourceBookCode.CORE, 199)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        // December 2021 - Errata request to change common date
        misc.flags = misc.flags.or(F_C3I, MiscTypeFlag.ANY_C3, F_MEK_EQUIPMENT, F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT, F_HEAVY_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.X)
              .setISAdvancement(3052, DATE_NONE, 3058, 3085, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CS)
              .setProductionFactions(Faction.CS)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createC3SBS() {
        MiscType misc = new MiscType();
        misc.name = "C3 Boosted System (Slave)";
        misc.setInternalName("ISC3BoostedSystemSlaveUnit");
        misc.addLookupName("IS C3 Boosted System Slave");
        misc.addLookupName("C3 Boosted System (C3BS) [Slave]");
        misc.shortName = "C3 Boosted Slave";
        misc.tonnage = 3;
        misc.criticalSlots = 2;
        misc.cost = 500000;
        misc.flags = misc.flags.or(F_C3SBS,
                    MiscTypeFlag.ANY_C3,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 110),
              rulesRef(SourceBookCode.BMM, 112),
              rulesRef(SourceBookCode.CORE, 199)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3073, 3100, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createEmergencyC3M() {
        MiscType misc = new MiscType();

        misc.name = "C3 Emergency Master";
        misc.shortName = "C3 Emergency Master";
        misc.setInternalName("ISC3EmergencyMaster");
        misc.addLookupName("Emergency C3 Master");
        misc.addLookupName("C3 Emergency Master (C3EM)");
        misc.tonnage = 2;
        misc.criticalSlots = 2;
        misc.tankSlots = 1;
        misc.cost = 2800000;
        // TODO: implement game rules
        misc.flags = misc.flags.or(F_C3EM,
                    MiscTypeFlag.ANY_C3,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_HEAVY_EQUIPMENT,
                    F_C3S)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 110);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3071, 3099, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // TODO C3 Remote Sensor Launcher - See IO pg 38 (will likely need to be
    // added as weapon)

    public static MiscType createBC3() {
        MiscType misc = new MiscType();

        misc.name = "Battle Armor C3";
        misc.setInternalName("BattleArmorC3");
        misc.addLookupName("IS BattleArmor C3");
        misc.addLookupName("Battle Armor C3 (BC3)");
        misc.shortName = "BC3";
        misc.tonnage = .250;
        misc.criticalSlots = 1;
        misc.cost = 62500;
        misc.flags = misc.flags.or(F_C3S,
                    MiscTypeFlag.ANY_C3,
                    F_BA_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 109);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3073, 3095, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createBC3i() {
        MiscType misc = new MiscType();

        misc.name = "Battle Armor Improved C3";
        misc.setInternalName("ISBC3i");
        misc.addLookupName("IS BC3i");
        misc.addLookupName("IS BattleArmor C3i");
        misc.addLookupName("Battle Armor Improved C3 (BC3I)");
        misc.shortName = "BC3i";
        misc.tonnage = .350;
        misc.criticalSlots = 1;
        misc.cost = 125000;
        misc.flags = misc.flags.or(F_C3I,
                    MiscTypeFlag.ANY_C3,
                    F_BA_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 109);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3063, 3095, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.WB)
              .setProductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // CELLULAR AMMUNITION STORAGE EQUIPMENT (CASE)

    public static MiscType createISCASE() {
        MiscType misc = new MiscType();

        misc.name = "CASE";
        misc.setInternalName(EquipmentTypeLookup.IS_CASE);
        misc.addLookupName("IS CASE");
        misc.tonnage = 0.5f;
        misc.criticalSlots = 1;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_CASE,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.cost = 50000;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 210),
              rulesRef(SourceBookCode.BMM, 118),
              rulesRef(SourceBookCode.CORE, 96),
              rulesRef(SourceBookCode.CORE, 207),
              rulesRef(SourceBookCode.TW, 133)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(2452, 2476, 3045, 2840, 3036)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.DC);
        return misc;
    }

    public static MiscType createCASEPrototype() {
        MiscType misc = new MiscType();
        // TODO Game rules - See IO pg 71 (specifically the explosion part)

        misc.name = "CASE-P (Prototype)";
        misc.setInternalName(EquipmentTypeLookup.IS_CASE_P);
        misc.addLookupName("Prototype CASE");
        misc.tonnage = 0.5f;
        misc.criticalSlots = 1;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_CASEP,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_HEAVY_EQUIPMENT,
              F_PROTOTYPE);
        misc.cost = 150000;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 65);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2452, DATE_NONE, DATE_NONE, 2476, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createCLCASE() {
        MiscType misc = new MiscType();

        misc.name = "CASE";
        misc.setInternalName(EquipmentTypeLookup.CLAN_CASE);
        misc.addLookupName("Clan CASE");
        misc.tonnage = 0.0f;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_CASE,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.cost = 50000;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 210),
              rulesRef(SourceBookCode.BMM, 118),
              rulesRef(SourceBookCode.CORE, 96),
              rulesRef(SourceBookCode.CORE, 207),
              rulesRef(SourceBookCode.TW, 133)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setClanAdvancement(2824, 2825, 2828, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CCY)
              .setProductionFactions(Faction.CCY);
        return misc;
    }

    public static MiscType createISCASEII() {
        MiscType misc = new MiscType();

        misc.name = "CASE II";
        misc.setInternalName("ISCASEII");
        misc.addLookupName("IS CASE II");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 1;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_CASEII, F_MEK_EQUIPMENT, F_FIGHTER_EQUIPMENT);
        misc.cost = 175000;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 111),
              rulesRef(SourceBookCode.BMM, 119),
              rulesRef(SourceBookCode.CORE, 96),
              rulesRef(SourceBookCode.CORE, 207)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, 3064, 3082, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.FW)
              .setProductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createCLCASEII() {
        MiscType misc = new MiscType();

        misc.name = "CASE II";
        misc.setInternalName("CLCASEII");
        misc.addLookupName("Clan CASE II");
        misc.tonnage = 0.5f;
        misc.criticalSlots = 1;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_CASEII, F_MEK_EQUIPMENT, F_FIGHTER_EQUIPMENT);
        misc.cost = 175000;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 111),
              rulesRef(SourceBookCode.BMM, 119),
              rulesRef(SourceBookCode.CORE, 96),
              rulesRef(SourceBookCode.CORE, 207)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D)
              .setClanAdvancement(DATE_NONE, 3062, 3082, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CCY)
              .setProductionFactions(Faction.CWF)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    // Defensive Pods (B-pods and M-Pods are in common.weapons.defensivepods)

    public static MiscType createISAPPod() {
        MiscType misc = new MiscType();

        misc.name = "Anti-Personnel Pods (A-Pods)";
        misc.setInternalName("ISAntiPersonnelPod");
        misc.addLookupName("ISAPod");
        misc.addLookupName("IS A-Pod");
        misc.addLookupName("IS AP Pod");
        misc.addLookupName("CLAntiPersonnelPod");
        misc.addLookupName("Clan A-Pod");
        misc.addLookupName("CL AP Pod");
        misc.shortName = "A-Pod";
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.cost = 1500;
        misc.flags = misc.flags.or(F_AP_POD,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 1;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 204),
              rulesRef(SourceBookCode.CORE, 189),
              rulesRef(SourceBookCode.TW, 130)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3055, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2845, 2850, 3055, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, true, false, false, false)
              .setPrototypeFactions(Faction.CGB)
              .setProductionFactions(Faction.CGB);
        return misc;
    }

    // Cockpit Systems - Most Cockpit Systems are in the Techconstants.java.

    public static MiscType createISTankCommandConsole() {
        MiscType misc = new MiscType();
        misc.name = "Cockpit Command Console";
        misc.setInternalName("ISTankCockpitCommandConsole");
        misc.addLookupName("CLTankCockpitCommandConsole");
        misc.tonnage = 3;
        misc.cost = 500000;
        misc.flags = misc.flags.or(F_COMMAND_CONSOLE,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
            rulesRef(SourceBookCode.TO_AUE, 113),
            rulesRef(SourceBookCode.CORE, 203)
            );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2625, 2631, DATE_NONE, 2850, 3030)
              .setISApproximate(true, false, false, true, true)
              .setClanAdvancement(2625, 2631, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.FS)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISMASS() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "MechWarrior Aquatic Survival System (MASS)";

        misc.setInternalName("ISMASS");
        misc.addLookupName("IS Mass");
        misc.addLookupName("Clan Mass");
        misc.addLookupName("CLMass");
        misc.shortName = "MASS";
        misc.tonnage = 1.5;
        misc.criticalSlots = 1;
        misc.bv = 9;
        misc.cost = 4000;
        misc.flags = misc.flags.or(F_MASS, F_MEK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 137);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(3048, 3083, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(3062, 3083, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.FS, Faction.CGS)
              .setProductionFactions(Faction.FS)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // CHECKSTYLE IGNORE ForbiddenWords FOR 5 LINES

    /**
     * BattleMech Neural Interface Unit (NIU) for PA(L) suits. IO p.110: The BattleMech NIU can only be mounted in the
     * interface suit, which must be constructed as a PA(L)-type battlesuit (as larger battlesuits cannot fit in the
     * interface cockpit). The BattleMech NIU weighs 100 kilograms and occupies 2 slots in the suit's torso.
     */
    public static MiscType createBattleMekNeuralInterfaceUnit() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 2 LINES
        misc.name = "BattleMech Neural Interface Unit";
        misc.setInternalName("BABattleMechNIU");

        misc.tonnage = 0.1; // 100kg
        misc.criticalSlots = 2; // 2 slots in torso
        misc.cost = 250000;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BATTLEMEK_NIU, F_BA_EQUIPMENT);

        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 110);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.F)
              .setISAdvancement(3052, 3055, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.WB);
        return misc;
    }

    /**
     * Direct Neural Interface (DNI) Cockpit Modification (IO p.83). Required to enable a unit to be piloted by a
     * warrior with DNI implant. Available for BattleMeks, IndustrialMeks, BattleArmor, Combat Vehicles, Support
     * Vehicles, Aerospace Fighters, and Conventional Fighters. Adds no weight or critical space, but costs 250,000
     * C-bills.
     */
    public static MiscType createDNICockpitModification() {
        MiscType misc = new MiscType();
        misc.name = "Direct Neural Interface Cockpit Modification";
        misc.setInternalName(EquipmentTypeLookup.DNI_COCKPIT_MOD);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 250000;
        misc.hittable = false;
        // Available for BM, IM, BA, CV, SV, AF, CF per IO:AE p.62
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT, F_DNI_COCKPIT_MOD, F_BA_EQUIPMENT,
              F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_FIGHTER_EQUIPMENT);

        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 62);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.F)
              .setISAdvancement(3052, 3055, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.WB)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    /**
     * Creates the Damage Interrupt Circuit cockpit modification (IO:AE p.62). When working, reduces internal explosion
     * pilot damage from 2 to 1. Disabled by Life Support critical hit or any hit rolling "2" on the hit location table.
     * When disabled, adds +1 to all PSR until repaired.
     */
    public static MiscType createDamageInterruptCircuit() {
        MiscType misc = new MiscType();
        misc.name = "Damage Interrupt Circuit";
        misc.setInternalName("DamageInterruptCircuit");

        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = EquipmentType.COST_VARIABLE; // 150 C-bills per pilot seat (IO:AE p.62)
        misc.hittable = false;
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT, F_DAMAGE_INTERRUPT_CIRCUIT);

        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 62);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(3055, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    // Maybe the helmets should be quirks?
    // TODO - SLDF Advanced Neurohelmet (MekWarrior) - IO pg 40
    // TODO - SLDF Advanced Neurohelmet (Fighter Pilot) - IO pg 40
    // TODO - Virtual Reality Piloting Pod - IO pg 70

    // Drone and Robotic Systems

    public static MiscType createISDroneCarrierControlSystem() {
        // TODO: add game rules for this

        MiscType misc = new MiscType();
        misc.name = "Drone (Remote) Carrier Control System";
        misc.setInternalName("ISDroneCarrierControlSystem");
        misc.addLookupName("CLDroneCarrierControlSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.criticalSlots = 1;
        misc.tankSlots = 1;
        misc.flags = misc.flags.or(F_DRONE_CARRIER_CONTROL,
              F_VARIABLE_SIZE,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_TANK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 117);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISDroneOperatingSystem() {
        // TODO: add game rules for this

        MiscType misc = new MiscType();
        misc.name = "Drone (Remote) Operating System";
        misc.setInternalName("ISDroneOperatingSystem");
        misc.addLookupName("CLDroneOperatingSystem");
        misc.addLookupName("ISDroneControlConsole");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.criticalSlots = 1;
        misc.tankSlots = 1;
        misc.omniFixedOnly = true;
        misc.flags = misc.flags.or(F_DRONE_OPERATING_SYSTEM,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 118);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISRemoteDroneCommandConsole() {

        MiscType misc = new MiscType();
        misc.name = "Remote Drone Command Console";
        misc.setInternalName("ISRemoteDroneCommandConsole");
        misc.tonnage = 2;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_REMOTE_DRONE_COMMAND_CONSOLE);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 84);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setISAdvancement(3125, 3140, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createSmartRoboticControlSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Smart Robotic Control System (SRCS)";
        misc.setInternalName("SmartRoboticControlSystem");
        misc.shortName = "SRCS";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 134);
        misc.flags = misc.flags.or(F_SRCS,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              MiscTypeFlag.S_STANDARD);
        misc.omniFixedOnly = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);

        return misc;
    }

    public static MiscType createImprovedSmartRoboticControlSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Smart Robotic Control System (SRCS) (Improved)";
        misc.setInternalName("ImprovedSmartRoboticControlSystem");
        misc.addLookupName("ImprovedSRCS");
        misc.shortName = "Improved SRCS";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 134);
        misc.flags = misc.flags.or(F_SRCS,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SC_EQUIPMENT,
              MiscTypeFlag.S_IMPROVED);
        misc.omniFixedOnly = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);

        return misc;
    }

    public static MiscType createShieldedAeroSRCS() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Shielded Aerospace Smart Robotic Control System";
        misc.setInternalName("ShieldedAeroSRCS");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_SASRCS,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              MiscTypeFlag.S_STANDARD);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 135);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(2755, DATE_ES, DATE_NONE, 2780, 3077)
              .setClanAdvancement(2755, DATE_ES)
              .setReintroductionFactions(Faction.WB)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);

        return misc;
    }

    public static MiscType createImprovedShieldedAeroSRCS() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Shielded Aerospace Smart Robotic Control System (Improved)";
        misc.setInternalName("ImprovedShieldedAeroSRCS");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_SASRCS,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              MiscTypeFlag.S_IMPROVED);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 135);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(2755, DATE_ES, DATE_NONE, 2780, 3077)
              .setClanAdvancement(2755, DATE_ES)
              .setReintroductionFactions(Faction.WB)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);

        return misc;
    }

    public static MiscType createEliteShieldedAeroSRCS() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Shielded Aerospace Smart Robotic Control System (Elite)";
        misc.setInternalName("EliteShieldedAeroSRCS");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_SASRCS,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              MiscTypeFlag.S_ELITE);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 135);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(2755, DATE_ES, DATE_NONE, 2780, 3077)
              .setClanAdvancement(2755, DATE_ES)
              .setReintroductionFactions(Faction.WB)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);

        return misc;
    }

    public static MiscType createCasparDroneControlSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "SDS (Caspar) Drone Control System";
        misc.setInternalName("CasparDroneControlSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_CASPAR,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              MiscTypeFlag.S_STANDARD);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 136);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2695, DATE_NONE, DATE_NONE, 2780)
              .setClanAdvancement(2695)
              .setPrototypeFactions(Faction.TH)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);

        return misc;
    }

    public static MiscType createImprovedCasparDroneControlSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "SDS (Caspar) Drone Control System (Improved)";
        misc.setInternalName("ImprovedCasparDroneControlSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_CASPAR,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              MiscTypeFlag.S_IMPROVED);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 136);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2695, DATE_NONE, DATE_NONE, 2780)
              .setClanAdvancement(2695)
              .setPrototypeFactions(Faction.TH)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);

        return misc;
    }

    public static MiscType createCasparIIDroneControlSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Caspar II Advanced Smart Robotic Control System";
        misc.setInternalName("CasparIIDroneControlSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_CASPAR_II,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              MiscTypeFlag.S_STANDARD);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 137);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.X)
              .setISAdvancement(3064, DATE_NONE, DATE_NONE, 3078, 3082)
              .setPrototypeFactions(Faction.WB)
              .setReintroductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);

        return misc;
    }

    public static MiscType createImprovedCasparIIDroneControlSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Caspar II Advanced Smart Robotic Control System (Improved)";
        misc.setInternalName("ImprovedCasparIIDroneControlSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_CASPAR_II,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              MiscTypeFlag.S_IMPROVED);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 137);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.X)
              .setISAdvancement(3064, DATE_NONE, DATE_NONE, 3078, 3082)
              .setPrototypeFactions(Faction.WB)
              .setReintroductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);

        return misc;
    }

    public static MiscType createAutoTacticalAnalysisComputer() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Autonomous Tactical Analysis Computer (ATAC)";
        misc.shortName = "ATAC";
        misc.setInternalName("AutoTacticalAnalysisComputer");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_ATAC, F_VARIABLE_SIZE, F_DS_EQUIPMENT, F_WS_EQUIPMENT, F_SS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 139);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(2700, DATE_NONE, DATE_NONE, 2780, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2705, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH);

        return misc;
    }

    public static MiscType createDirectTacticalAnalysisSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "Direct Tactical Analysis Control (DTAC) System";
        misc.shortName = "DTAC";
        misc.setInternalName("DirectTacticalAnalysisSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_DTAC, F_VARIABLE_SIZE, F_DS_EQUIPMENT, F_WS_EQUIPMENT, F_SS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 140);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(3072, DATE_NONE, DATE_NONE, 3078, 3082)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.WB)
              .setReintroductionFactions(Faction.RS);

        return misc;
    }

    public static MiscType createSDSSelfDestructSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "SDS Self-Destruct System";
        misc.setInternalName("SDSSelfDestructSystem");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = 1000000;
        misc.flags = misc.flags.or(F_SDS_DESTRUCT, F_SC_EQUIPMENT, F_DS_EQUIPMENT, F_WS_EQUIPMENT, F_SS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 141);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2695, DATE_NONE, DATE_NONE, 2780, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2695, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH);

        return misc;
    }

    public static MiscType createSDSJammerSystem() {
        // TODO Game Rules.
        MiscType misc = new MiscType();
        misc.name = "SLDF SDS Jammer System";
        misc.setInternalName("SDSJammerSystem");
        misc.tonnage = 30000;
        misc.criticalSlots = 0;
        misc.cost = 800000000;
        misc.flags = misc.flags.or(F_SDS_JAMMER, F_WS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 142);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2776, DATE_NONE, DATE_NONE, 2780, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2776, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH);

        return misc;
    }

    // Ejection and Escape Systems

    public static MiscType createISCombatVehicleEscapePod() {
        MiscType misc = new MiscType();
        misc.name = "Combat Vehicle Escape Pod";
        misc.setInternalName("ISCombatVehicleEscapePod");
        misc.tonnage = 4;
        misc.criticalSlots = 0;
        misc.tankSlots = 1; // Treated as weapon item in rear, hittable by criticals (TO:AUE p.121)
        misc.cost = 10000;
        misc.flags = misc.flags.or(F_TANK_EQUIPMENT, F_VTOL_EQUIPMENT, F_COMBAT_VEHICLE_ESCAPE_POD);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 121);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3038, 3079)
              .setPrototypeFactions(Faction.FS, Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // TODO BattleMek Full-Head Ejection System - IO pg 40 - This was at one
    // point a quirk

    public static MiscType createIMEjectionSeat() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "Ejection Seat (IndustrialMech)";
        misc.setInternalName(EquipmentTypeLookup.IM_EJECTION_SEAT);
        misc.shortName = "Ejection Seat";
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.cost = 25000;
        misc.flags = misc.flags.or(F_EJECTION_SEAT, F_MEK_EQUIPMENT);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 213);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(2430, 2445, 2490, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2430, 2445, 2490, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createSVEjectionSeat() {
        MiscType misc = new MiscType();

        misc.name = "Ejection Seat (Support Vehicle)";
        misc.setInternalName(misc.name);
        misc.shortName = "Ejection Seat";
        misc.tonnage = 0.1; // M/L SVs round all kg-scale equipment up to the half ton at the end of the
        // calculation.
        misc.tankSlots = 1;
        misc.cost = 25000;
        misc.flags = misc.flags.or(F_EJECTION_SEAT, F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 213);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Escape Pod Aerospace - this is currently built as a Small Craft.

    // Down the road it might be better to make this into a separate Small
    // Support Vee,
    // But for now leaving it as equipment.
    public static MiscType createMaritimeEscapePod() {
        MiscType misc = new MiscType();

        misc.name = "Escape Pod (Maritime)";
        misc.setInternalName(misc.name);
        misc.tonnage = 7.0;
        misc.tankSlots = 0;
        misc.cost = 5000;
        misc.flags = misc.flags.or(F_SUPPORT_TANK_EQUIPMENT, F_LIFEBOAT, MiscTypeFlag.S_MARITIME_ESCAPE_POD);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 216);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createMaritimeLifeboat() {
        MiscType misc = new MiscType();
        misc.name = "Lifeboat (Maritime)";
        misc.setInternalName(misc.name);
        misc.tankSlots = 0;
        misc.tonnage = 1;
        misc.cost = 5000;
        misc.bv = 0;
        misc.industrial = true;
        misc.flags = misc.flags.or(F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_LIFEBOAT,
              MiscTypeFlag.S_MARITIME_LIFEBOAT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 227);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Down the road it might be better to make this into a separate Small
    // Support Vee,
    // But for now leaving it as equipment.
    public static MiscType createAtmosphericLifeboat() {
        MiscType misc = new MiscType();
        misc.name = "Lifeboat (Atmospheric)";
        misc.setInternalName(misc.name);
        misc.tankSlots = 0;
        misc.tonnage = 1;
        misc.cost = 6000;
        misc.bv = 0;
        misc.industrial = true;
        misc.flags = misc.flags.or(F_SUPPORT_TANK_EQUIPMENT, F_LIFEBOAT, MiscTypeFlag.S_ATMOSPHERIC_LIFEBOAT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 227);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Electronic Warfare Systems
    public static MiscType createBeagleActiveProbe() {
        MiscType misc = new MiscType();

        misc.name = "Active Probe (Beagle)";
        misc.setInternalName(Sensor.BAP);
        misc.addLookupName("Beagle Active Probe");
        misc.addLookupName("ISBeagleActiveProbe");
        misc.addLookupName("IS Beagle Active Probe");
        misc.tonnage = 1.5;
        misc.criticalSlots = 2;
        misc.cost = 200000;
        misc.flags = misc.flags.or(F_BAP,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 10;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 204),
              rulesRef(SourceBookCode.BMM, 110),
              rulesRef(SourceBookCode.CORE, 197),
              rulesRef(SourceBookCode.TW, 129)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(2560, 2576, 3048, 2835, 3045)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.CC);
        return misc;
    }

    public static MiscType createBeagleActiveProbePrototype() {
        MiscType misc = new MiscType();

        misc.name = "Active Probe (Beagle) Prototype";
        misc.setInternalName(Sensor.BAPP);
        misc.addLookupName("Beagle Active Probe Prototype");
        misc.shortName = "Active Probe (Beagle)(P)";
        misc.tonnage = 2.0;
        misc.criticalSlots = 3;
        misc.cost = 600000;
        misc.flags = misc.flags.or(F_BAP,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT,
                    F_PROTOTYPE)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 10;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 65);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(2560, DATE_NONE, DATE_NONE, 2576, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.CC);
        return misc;
    }

    public static MiscType createBloodhoundActiveProbe() {
        MiscType misc = new MiscType();

        misc.name = "Bloodhound Active Probe";
        misc.setInternalName(Sensor.BLOODHOUND);
        misc.addLookupName("Bloodhound Active Probe");
        misc.addLookupName("ISBloodhoundActiveProbe");
        misc.addLookupName("IS Bloodhound Active Probe");
        misc.tonnage = 2;
        misc.criticalSlots = 3;
        misc.cost = 500000;
        misc.flags = misc.flags.or(F_BAP,
                    F_BLOODHOUND,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 25;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 90),
              rulesRef(SourceBookCode.BMM, 110),
              rulesRef(SourceBookCode.CORE, 197)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3058, 3082, 3094, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CS)
              .setProductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createTHBBloodhoundActiveProbe() {
        MiscType misc = new MiscType();

        misc.name = "Bloodhound Active Probe (THB)";
        misc.setInternalName("THBBloodhoundActiveProbe");
        misc.addLookupName("THB Bloodhound Active Probe");
        misc.addLookupName("ISTHBBloodhoundActiveProbe");
        misc.addLookupName("IS THB Bloodhound Active Probe");
        misc.tonnage = 5;
        misc.criticalSlots = 2;
        misc.cost = 750000;
        misc.flags = misc.flags.or(F_BAP,
                    F_BLOODHOUND,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 25;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        // Since its Tactical Handbook Using TO Values
        misc.rulesRefs = rulesRefs(SourceBookCode.UNOFFICIAL);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setStaticTechLevel(SimpleTechLevel.UNOFFICIAL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(DATE_NONE, 3058, 3082, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.CS)
              .setProductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.UNOFFICIAL);
        return misc;
    }

    public static MiscType createCLActiveProbe() {
        MiscType misc = new MiscType();

        misc.name = "Active Probe";
        misc.setInternalName(Sensor.CLAN_AP);
        misc.addLookupName("Active Probe");
        misc.addLookupName("Clan Active Probe");
        misc.addLookupName("ClActiveProbe");
        misc.addLookupName("Active Probe [Clan]");
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.cost = 200000;
        misc.flags = misc.flags.or(F_BAP,
              F_MEK_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.bv = 12;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 204),
              rulesRef(SourceBookCode.BMM, 109),
              rulesRef(SourceBookCode.CORE, 197),
              rulesRef(SourceBookCode.TW, 129)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.C)
              .setClanAdvancement(2830, 2832, 2835, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CGS)
              .setProductionFactions(Faction.CGS);

        return misc;
    }

    // According to IO pg 40 - The IS has a Light Active probe, but I can find no
    // reference to it.
    // May 2017 - looking into it, but at this appoint it appears IO is in error.

    public static MiscType createCLLightActiveProbe() {
        MiscType misc = new MiscType();

        misc.name = "Light Active Probe";
        misc.setInternalName(Sensor.LIGHT_AP);
        misc.addLookupName("CL Light Active Probe");
        misc.addLookupName("Light Active Probe");
        misc.addLookupName("Clan Light Active Probe");
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_BAP,
              F_MEK_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.bv = 7;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 204),
              rulesRef(SourceBookCode.BMM, 110),
              rulesRef(SourceBookCode.CORE, 197),
              rulesRef(SourceBookCode.TW, 129)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setClanAdvancement(2890, 2900, 2905, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CSJ)
              .setProductionFactions(Faction.CSJ);
        return misc;
    }

    public static MiscType createGECM() {
        MiscType misc = new MiscType();

        misc.name = "ECM Suite (Guardian)";
        misc.setInternalName("ISGuardianECMSuite");
        misc.addLookupName("IS Guardian ECM");
        misc.addLookupName("ISGuardianECM");
        misc.addLookupName("IS Guardian ECM Suite");
        misc.tonnage = 1.5f;
        misc.criticalSlots = 2;
        misc.cost = 200000;
        misc.flags = misc.flags.or(F_ECM,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 61;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 213),
              rulesRef(SourceBookCode.BMM, 112),
              rulesRef(SourceBookCode.CORE, 200),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(2595, 2597, 3050, 2845, 3045)
              .setISApproximate(false, false, false, false, true)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.CC);
        return misc;
    }

    public static MiscType createGECMPrototype() {
        MiscType misc = new MiscType();

        misc.name = "ECM Suite (Guardian) Prototype";
        misc.setInternalName("ISGuardianECMSuitePrototype");
        misc.addLookupName("IS Prototype Guardian ECM");
        misc.shortName = "ECM Suite (Guardian) (P)";
        misc.tonnage = 2.0f;
        misc.criticalSlots = 3;
        misc.cost = 1000000;
        misc.flags = misc.flags.or(F_ECM,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT,
                    F_PROTOTYPE)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 61;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 66);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2595, DATE_NONE, DATE_NONE, 2597, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.TH);
        return misc;
    }

    public static MiscType createCLECM() {
        MiscType misc = new MiscType();

        misc.name = "ECM Suite";
        misc.setInternalName("CLECMSuite");
        misc.addLookupName("Clan ECM Suite");
        misc.addLookupName("ECM Suite [Clan]");
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.cost = 200000;
        misc.flags = misc.flags.or(F_ECM,
                    F_MEK_EQUIPMENT,
                    F_PROTOMEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 61;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 213),
              rulesRef(SourceBookCode.BMM, 112),
              rulesRef(SourceBookCode.CORE, 200),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.C)
              .setClanAdvancement(2830, 2832, 2835, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CSJ)
              .setProductionFactions(Faction.CSJ);
        return misc;
    }

    public static MiscType createISAngelECM() {
        MiscType misc = new MiscType();

        // Don't forget, this will eventually count double for ECCM.
        misc.name = "Angel ECM Suite";
        misc.setInternalName("ISAngelECMSuite");
        misc.addLookupName("IS Angel ECM Suite");
        misc.addLookupName("ISAngelECM");
        misc.addLookupName("CLAngelECMSuite");
        misc.addLookupName("Clan Angel ECM Suite");
        misc.addLookupName("CLAngelECM");
        misc.addLookupName("Clan Angel ECM Suite");
        misc.tonnage = 2;
        misc.criticalSlots = 2;
        misc.cost = 750000;
        misc.flags = misc.flags.or(F_ECM,
                    F_ANGEL_ECM,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_PROTOMEK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 100;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 91),
              rulesRef(SourceBookCode.BMM, 112),
              rulesRef(SourceBookCode.BMM, 113),
              rulesRef(SourceBookCode.CORE, 200)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3057, 3080, 3085, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(3058, 3080, 3085, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.DC, Faction.CNC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createISTHBAngelECM() {
        MiscType misc = new MiscType();

        // Don't forget, this will eventually count double for ECCM.
        misc.name = "THB Angel ECM Suite";
        misc.setInternalName("ISTHBAngelECMSuite");
        misc.addLookupName("IS THB Angel ECM Suite");
        misc.addLookupName("ISTHBAngelECM");
        misc.tonnage = 1.5f;
        misc.criticalSlots = 2;
        misc.cost = 1000000;
        misc.flags = misc.flags.or(F_ECM,
                    F_ANGEL_ECM,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 100;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.UNOFFICIAL);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3057, 3080, 3085, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(3058, 3080, 3085, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.DC, Faction.CNC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.UNOFFICIAL);
        return misc;
    }

    public static MiscType createISEWEquipment() {
        MiscType misc = new MiscType();
        misc.name = "Electronic Warfare (EW) Equipment";
        misc.setInternalName(Sensor.EW_EQUIPMENT);
        misc.shortName = "EW Equipment";
        misc.tonnage = 7.5;
        misc.criticalSlots = 4;
        misc.cost = 500000;
        misc.flags = misc.flags.or(F_EW_EQUIPMENT,
                    F_BAP,
                    F_ECM,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 39;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 123);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.F)
              .setISAdvancement(3020, 3025, DATE_NONE, 3046, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CC)
              .setProductionFactions(Faction.CC)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createWatchdogECM() {
        MiscType misc = new MiscType();

        misc.name = "Watchdog Composite Electronic Warfare System (CEWS)";
        misc.setInternalName(Sensor.WATCHDOG);
        misc.addLookupName("Watchdog ECM Suite");
        misc.addLookupName("WatchdogECM");
        misc.addLookupName("CLWatchdogECM");
        misc.shortName = "Watchdog CEWS";
        misc.tonnage = 1.5f;
        misc.criticalSlots = 2;
        misc.cost = 500000;
        misc.flags = misc.flags.or(F_WATCHDOG,
                    F_ECM,
                    F_BAP,
                    F_MEK_EQUIPMENT,
                    F_PROTOMEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 68;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 90),
              rulesRef(SourceBookCode.BMM, 114),
              rulesRef(SourceBookCode.CORE, 201)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(3059, DATE_NONE, 3080, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.CSJ)
              .setProductionFactions(Faction.CSF)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createNovaCEWS() {
        MiscType misc = new MiscType();

        misc.name = "Nova Combined Electronic Warfare System (CEWS)";
        misc.setInternalName(Sensor.NOVA);
        misc.addLookupName("Nova CEWS");
        misc.addLookupName("NovaCEWS");
        misc.addLookupName("CLNCEWS");
        misc.shortName = "Nova CEWS";
        misc.tonnage = 1.5f;
        misc.criticalSlots = 1;
        misc.cost = 1100000; // we assume that WOR had a typo there.
        misc.flags = misc.flags.or(F_NOVA,
                    MiscTypeFlag.ANY_C3,
                    F_ECM,
                    F_BAP,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_FIGHTER_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_HEAVY_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.bv = 68;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 60);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.X)
              .setClanAdvancement(3065, DATE_NONE, DATE_NONE, 3085, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CCY)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    /**
     * Creates the Enhanced Imaging (EI) Interface equipment. This is the unit-side equipment that allows a pilot with
     * an EI Implant to use Enhanced Imaging capabilities. ProtoMeks have this built-in. See IO:AE p.69 for rules.
     *
     * @return the EI Interface equipment
     */
    public static MiscType createEIInterface() {
        MiscType misc = new MiscType();

        misc.name = "Enhanced Imaging (EI) Interface";
        misc.setInternalName(EquipmentTypeLookup.EI_INTERFACE);
        misc.addLookupName("EI Interface");
        misc.addLookupName("Enhanced Imaging Interface");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 1500000;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_EI_INTERFACE,
              F_MEK_EQUIPMENT,
              F_BA_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 69);
        // EI modes: On enables all EI benefits including aimed shots, Off disables EI completely. The running mode is
        // listed first so that it is the default: a newly mounted interface takes mode index 0, and per IO p.69 EI is
        // running unless the pilot deliberately shuts it down during the End Phase.
        String[] modes = { MODE_EI_ON, Mounted.MODE_OFF };
        misc.setModes(modes);
        misc.setInstantModeSwitch(false);
        // EI Interface introduced 3040 by Clan Smoke Jaguar, per IO p.69
        // Can be installed in any Clan-tech BattleMek or BA (no weight/space cost, but has C-Bill cost)
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.D)
              .setClanAdvancement(3040, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.CSJ)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    /**
     * The Recon Camera (TO:AUE p.150). Its rules live in {@link ReconCameraRules}; it spots by
     * default and can be switched to reveal hidden units, which only an airborne aerospace unit can do.
     */
    public static MiscType createISReconCamera() {
        MiscType misc = new MiscType();
        misc.name = "Recon Camera";
        misc.setInternalName("ISReconCamera");
        misc.addLookupName("CLReconCamera");
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.cost = 10000;
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_VTOL_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_RECON_CAMERA);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 150);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        addReconCameraModes(misc);
        return misc;
    }

    /**
     * The camera a Recon Camera bomb pod gives the fighter carrying it (TO:AUE p.150: "Recon Cameras can be mounted on
     * external hardpoints as a bomb type"). It is added only by the bomb loadout, so it carries no unit equipment
     * flags and never appears in construction.
     */
    public static MiscType createBombReconCamera() {
        MiscType misc = new MiscType();
        misc.name = "Recon Camera Pod";
        misc.setInternalName("BombReconCamera");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_RECON_CAMERA);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 150);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        addReconCameraModes(misc);
        return misc;
    }

    private static void addReconCameraModes(MiscType camera) {
        camera.setModes(ReconCameraRules.MODE_SPOT, ReconCameraRules.MODE_REVEAL);
        camera.setInstantModeSwitch(true);
    }

    public static MiscType createRemoteSensorDispenser() {
        MiscType misc = new MiscType();

        misc.name = "Remote Sensors/Dispenser";
        misc.setInternalName("RemoteSensorDispenser");
        misc.addLookupName("Remote Sensor Dispenser");
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.hittable = true;
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_VTOL_EQUIPMENT,
              F_SENSOR_DISPENSER);
        misc.bv = 0;
        misc.cost = 51000;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 187);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(2586, 2590, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2586, 2590, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createPrototypeRemoteSensorDispenser() {
        MiscType misc = new MiscType();
        // TODO GAME Rules see IO pg 73
        misc.name = "Prototype Remote Sensors/Dispenser";
        misc.setInternalName("ProtoTypeRemoteSensorDispenser");
        misc.addLookupName("Prototype Remote Sensor Dispenser");
        misc.shortName = "Remote Sensors/Dispenser (P)";
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.hittable = true;
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_VTOL_EQUIPMENT,
              F_SENSOR_DISPENSER,
              F_PROTOTYPE);
        misc.bv = 0;
        misc.cost = 60000;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 67);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2586, DATE_NONE, DATE_NONE, 2590, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISLookDownRadar() {
        MiscType misc = new MiscType();
        misc.name = "Satellite Imager (Look-Down Radar)";
        misc.setInternalName("ISLookDownRadar");
        misc.shortName = "Look-Down Radar";
        misc.addLookupName("CLLookDownRadar");
        misc.addLookupName("Satellite Imager [Look-Down Radar]");
        misc.tonnage = 5;
        misc.cost = 400000;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_LOOKDOWN_RADAR,
              F_VTOL_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 152);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISInfraredImager() {
        MiscType misc = new MiscType();
        misc.name = "Satellite Imager (Infrared Imager)";
        misc.shortName = "Infrared Imager";
        misc.setInternalName("ISInfraredImager");
        misc.addLookupName("CLInfraredImager");
        misc.addLookupName("Satellite Imager [Infrared Imager]");
        misc.tonnage = 5;
        misc.cost = 250000;
        misc.flags = misc.flags.or(F_INFRARED_IMAGER,
              F_VTOL_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 0;
        misc.criticalSlots = 1;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 151);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISHyperspectralImager() {
        MiscType misc = new MiscType();
        misc.name = "Satellite Imager (Hyperspectral Imager)";
        misc.shortName = "Hyperspectral Image";
        misc.setInternalName("ISHypersprectralImager");
        misc.addLookupName("ISHyperspectralImager");
        misc.addLookupName("Satellite Imager [Hyperspectral Imager]");
        misc.tonnage = 7.5;
        misc.cost = 550000;
        misc.criticalSlots = 1;
        misc.svSlots = 2;
        misc.flags = misc.flags.or(F_HYPERSPECTRAL_IMAGER,
              F_VTOL_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 151);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3045, 3055, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, true, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS);
        return misc;
    }

    public static MiscType createISHIResImager() {
        MiscType misc = new MiscType();
        misc.name = "Satellite Imager (High-Resolution Imager)";
        misc.setInternalName("ISHighResImager");
        misc.shortName = "Hi-Res Imager";
        misc.addLookupName("CLHighResImager");
        misc.addLookupName("Satellite Imager [High-Resolution (Hi-Res) Imager]");
        misc.tonnage = 2.5;
        misc.cost = 150000;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_HIRES_IMAGER,
              F_VTOL_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 151);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Fire Control and Targeting Systems
    // General Fire Control Systems
    public static MiscType createBasicFireControl() {
        MiscType misc = new MiscType();
        misc.name = "Basic Fire Control";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = EquipmentType.COST_VARIABLE;
        misc.flags = misc.flags.or(MiscType.F_BASIC_FIRE_CONTROL, MiscType.F_SUPPORT_TANK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 217);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createAdvancedFireControl() {
        MiscType misc = new MiscType();
        misc.name = "Advanced Fire Control";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = EquipmentType.COST_VARIABLE;
        misc.flags = misc.flags.or(MiscType.F_ADVANCED_FIRE_CONTROL, MiscType.F_SUPPORT_TANK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 217);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(DATE_ES, 2300, 2300, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(DATE_ES, 2300, 2300, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false);
        return misc;
    }

    // Missile-Enhancing Fire Control Systems

    public static MiscType createISArtemis() {
        MiscType misc = new MiscType();
        misc.name = "Artemis IV FCS";
        misc.setInternalName("ISArtemisIV");
        misc.addLookupName("IS Artemis IV FCS");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.cost = 100000;
        misc.flags = misc.flags.or(F_ARTEMIS,
              F_WEAPON_ENHANCEMENT,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        // Missile fire control may be switched on or off (BMM p.12, Electronics). Switching it off gives up the
        // guidance bonus, which matters most for the Apollo: its -1 on the cluster roll is paid for with a +1 to
        // hit that MRMs carry. The switch is declared now and takes effect in the End Phase, as it does for every
        // other electronics system; that is what setInstantModeSwitch(false) does.
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 206),
              rulesRef(SourceBookCode.BMM, 110),
              rulesRef(SourceBookCode.CORE, 197),
              rulesRef(SourceBookCode.TW, 130)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(2592, 2598, 3045, 2855, 3035)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.FW);
        return misc;
    }

    public static MiscType createISProtoArtemis() {
        MiscType misc = new MiscType();
        misc.name = "Prototype Artemis IV FCS";
        misc.setInternalName("ISArtemisIVProto");
        misc.addLookupName("IS Proto type Artemis IV FCS");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.cost = 100000;
        misc.flags = misc.flags.or(F_ARTEMIS_PROTO,
              F_WEAPON_ENHANCEMENT,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_HEAVY_EQUIPMENT,
              F_PROTOTYPE);
        // Missile fire control may be switched on or off (BMM p.12, Electronics). Switching it off gives up the
        // guidance bonus, which matters most for the Apollo: its -1 on the cluster roll is paid for with a +1 to
        // hit that MRMs carry. The switch is declared now and takes effect in the End Phase, as it does for every
        // other electronics system; that is what setInstantModeSwitch(false) does.
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 64);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2592, DATE_NONE, DATE_NONE, 2612, 3035)
              .setISApproximate(true, false, false, true, true)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.FW)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createCLArtemis() {
        MiscType misc = new MiscType();
        misc.name = "Artemis IV FCS";
        misc.setInternalName("CLArtemisIV");
        misc.addLookupName("Clan Artemis IV FCS");
        misc.tonnage = 1.0f;
        misc.cost = 100000;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_ARTEMIS,
              F_WEAPON_ENHANCEMENT,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        // Missile fire control may be switched on or off (BMM p.12, Electronics). Switching it off gives up the
        // guidance bonus, which matters most for the Apollo: its -1 on the cluster roll is paid for with a +1 to
        // hit that MRMs carry. The switch is declared now and takes effect in the End Phase, as it does for every
        // other electronics system; that is what setInstantModeSwitch(false) does.
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 206),
              rulesRef(SourceBookCode.BMM, 110),
              rulesRef(SourceBookCode.CORE, 197),
              rulesRef(SourceBookCode.TW, 130)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.C)
              .setClanAdvancement(2816, 2818, 2830, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CSA)
              .setProductionFactions(Faction.CSA);
        return misc;
    }

    public static MiscType createArtemisV() {
        MiscType misc = new MiscType();

        misc.name = "Artemis V FCS";
        misc.setInternalName("CLArtemisV");
        misc.addLookupName("Clan Artemis V");
        misc.addLookupName("Artemis V");
        misc.tonnage = 1.5f;
        misc.cost = 250000;
        misc.criticalSlots = 2;
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_ARTEMIS_V,
              F_WEAPON_ENHANCEMENT,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        // Missile fire control may be switched on or off (BMM p.12, Electronics). Switching it off gives up the
        // guidance bonus, which matters most for the Apollo: its -1 on the cluster roll is paid for with a +1 to
        // hit that MRMs carry. The switch is declared now and takes effect in the End Phase, as it does for every
        // other electronics system; that is what setInstantModeSwitch(false) does.
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 95),
              rulesRef(SourceBookCode.BMM, 110),
              rulesRef(SourceBookCode.CORE, 197)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(DATE_NONE, 3061, 3085, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CGS)
              .setProductionFactions(Faction.CSF, Faction.RD)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createISApolloFCS() {
        MiscType misc = new MiscType();

        misc.name = "Apollo MRM FCS";
        misc.setInternalName("ISApollo");
        misc.addLookupName("IS MRM Apollo Fire Control System");
        misc.addLookupName("IS MRM Apollo FCS");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 1;
        misc.cost = 125000;
        misc.flags = misc.flags.or(F_APOLLO,
              F_WEAPON_ENHANCEMENT,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        // Missile fire control may be switched on or off (BMM p.12, Electronics). Switching it off gives up the
        // guidance bonus, which matters most for the Apollo: its -1 on the cluster roll is paid for with a +1 to
        // hit that MRMs carry. The switch is declared now and takes effect in the End Phase, as it does for every
        // other electronics system; that is what setInstantModeSwitch(false) does.
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 143),
              rulesRef(SourceBookCode.BMM, 113),
              rulesRef(SourceBookCode.CORE, 197)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3065, 3071, 3097, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC);
        return misc;
    }

    // Targeting Computers

    /**
     * Targeting comps should NOT be spreadable. However, I've set them such as a temp measure to overcome the following
     * bug: TC space allocation is calculated based on tonnage of direct-fire weaponry. However, since meks are loaded
     * location-by-location, when the TC is loaded it's very unlikely that all the weaponry will be attached, resulting
     * in undersized comps. Any remaining TC crits after the last expected one are being handled as a 2nd TC, causing
     * LocationFullExceptions.
     */
    public static MiscType createISTargComp() {
        MiscType misc = new MiscType();

        misc.name = "Targeting Computer";
        misc.setInternalName("ISTargeting Computer");
        misc.addLookupName("IS Targeting Computer");
        misc.addLookupName("Targeting Computer [IS]");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.bv = 0; // TarComps modify weapon BVs, they have none of their own.
        misc.flags = misc.flags.or(F_TARGETING_COMPUTER,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        // see note above
        String[] modes = { "Normal", "Aimed shot" };
        misc.setModes(modes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 238),
              rulesRef(SourceBookCode.BMM, 114),
              rulesRef(SourceBookCode.CORE, 200),
              rulesRef(SourceBookCode.TW, 143)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3052, 3061, 3067, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, true, false, false)
              .setPrototypeFactions(Faction.FS, Faction.LC)
              .setProductionFactions(Faction.FS)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createCLTargComp() {
        MiscType misc = new MiscType();

        misc.name = "Targeting Computer";
        misc.setInternalName("CLTargeting Computer");
        misc.addLookupName("Clan Targeting Computer");
        misc.addLookupName("Targeting Computer [Clan]");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.bv = 0; // TarComps modify weapon BVs, they have none of their own.
        misc.flags = misc.flags.or(F_TARGETING_COMPUTER,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        // see note above
        String[] modes = { "Normal", "Aimed shot" };
        misc.setModes(modes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 238),
              rulesRef(SourceBookCode.BMM, 114),
              rulesRef(SourceBookCode.CORE, 200),
              rulesRef(SourceBookCode.TW, 143)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setClanAdvancement(2850, 2860, 2863, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CMN)
              .setProductionFactions(Faction.CMN)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    // TAG - In with the Weapons.

    // Fluid Guns and Sprayer.
    // Fluid Guns - in with Weapons.

    public static MiscType createMekSprayer() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 3 LINES
        misc.name = "Sprayer (Mech)";
        misc.setInternalName(EquipmentTypeLookup.SPRAYER_MEK);
        misc.addLookupName("Sprayer [Mech]");

        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.cost = 1000;
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT, F_SPRAYER);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 248);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2305, 2315, 2320, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2305, 2315, 2320, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TA)
              .setProductionFactions(Faction.FS);
        return misc;
    }

    public static MiscType createTankSprayer() {
        MiscType misc = new MiscType();

        misc.name = "Sprayer (Vehicular)";
        misc.setInternalName(EquipmentTypeLookup.SPRAYER_VEE);
        misc.addLookupName("Sprayer [Vehicular]");
        misc.shortName = "Sprayer";
        misc.tonnage = 0.015;
        misc.criticalSlots = 1;
        misc.cost = 1000;
        misc.flags = misc.flags.or(F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_SPRAYER);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 248);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Heat Sinks
    public static MiscType createHeatSink() {
        MiscType misc = new MiscType();

        misc.name = "Heat Sink";
        misc.setInternalName(EquipmentTypeLookup.SINGLE_HS);
        misc.tonnage = 1.0f;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_HEAT_SINK);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 221),
              rulesRef(SourceBookCode.BMM, 51),
              rulesRef(SourceBookCode.CORE, 98),
              rulesRef(SourceBookCode.TW, 158)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setStaticTechLevel(SimpleTechLevel.INTRO);
        return misc;
    }

    // It is possible to have 1 or 2 compact heat sinks
    // in a single critical slot - this is addressed by
    // creating 1 slot single and 1 slot double heat sinks
    // with the weight of 1 or 2 compact heat sinks
    public static MiscType createIS1CompactHeatSink() {
        MiscType misc = new MiscType();

        misc.name = "1 Compact Heat Sink";
        misc.setInternalName(EquipmentTypeLookup.COMPACT_HS_1);
        misc.addLookupName("IS1 Compact Heat Sink");
        misc.tonnage = 1.5f;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_HEAT_SINK, F_COMPACT_HEAT_SINK);
        misc.bv = 0;
        misc.cost = 3000;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 128);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setISAdvancement(3058, 3079)
              .setISApproximate(false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createIS2CompactHeatSinks() {
        MiscType misc = new MiscType();

        misc.name = "2 Compact Heat Sinks";
        misc.setInternalName(EquipmentTypeLookup.COMPACT_HS_2);
        misc.addLookupName("IS2 Compact Heat Sinks");
        misc.tonnage = 3.0f;
        misc.criticalSlots = 1;
        misc.cost = 6000;
        misc.flags = misc.flags.or(F_DOUBLE_HEAT_SINK, F_COMPACT_HEAT_SINK);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 128);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setISAdvancement(3058, 3079)
              .setISApproximate(false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISDoubleHeatSinkPrototype() {
        MiscType misc = new MiscType();

        misc.name = "Double Heat Sink Prototype";
        misc.setInternalName(EquipmentTypeLookup.IS_DOUBLE_HS_PROTOTYPE);
        misc.addLookupName("IS Double Heat Sink Prototype");
        misc.addLookupName("ISDouble Heat Sink Prototype");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 3;
        misc.cost = 18000; // Using Cost
        misc.flags = misc.flags.or(F_IS_DOUBLE_HEAT_SINK_PROTOTYPE);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 65);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setISAdvancement(2559, DATE_NONE, DATE_NONE, 2567, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.TH)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createISFreezerPrototype() {
        MiscType misc = new MiscType();

        misc.name = "Double Heat Sink (Freezers)";
        misc.setInternalName(EquipmentTypeLookup.IS_DOUBLE_HS_FREEZER);
        misc.addLookupName("Freezers");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 3;
        misc.cost = 30000; // Using Cost
        misc.flags = misc.flags.or(F_IS_DOUBLE_HEAT_SINK_PROTOTYPE);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 96);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setISAdvancement(3022, DATE_NONE, DATE_NONE, 3040, DATE_NONE)
              .setISApproximate(true, false, false, true, false)
              .setPrototypeFactions(Faction.FS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createISDoubleHeatSink() {
        MiscType misc = new MiscType();

        misc.name = "Double Heat Sink";
        misc.setInternalName(EquipmentTypeLookup.IS_DOUBLE_HS);
        misc.addLookupName("IS Double Heat Sink");
        misc.addLookupName("ISDouble Heat Sink");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 3;
        misc.flags = misc.flags.or(F_DOUBLE_HEAT_SINK);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 221),
              rulesRef(SourceBookCode.BMM, 51),
              rulesRef(SourceBookCode.CORE, 98),
              rulesRef(SourceBookCode.TW, 158)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(2559, 2567, 3045, 2865, 3040)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createCLDoubleHeatSink() {
        MiscType misc = new MiscType();

        misc.name = "Double Heat Sink";
        misc.setInternalName(EquipmentTypeLookup.CLAN_DOUBLE_HS);
        misc.addLookupName("Clan Double Heat Sink");
        misc.addLookupName("CLDouble Heat Sink");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 2;
        misc.flags = misc.flags.or(F_DOUBLE_HEAT_SINK);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 221),
              rulesRef(SourceBookCode.BMM, 51),
              rulesRef(SourceBookCode.CORE, 98),
              rulesRef(SourceBookCode.TW, 158)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setClanAdvancement(2825, 2827, 2829, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, true, false, false, false)
              .setPrototypeFactions(Faction.CCY)
              .setProductionFactions(Faction.CCY)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.C)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createCLLaserHeatSink() {
        MiscType misc = new MiscType();

        misc.name = "Laser Heat Sink";
        misc.setInternalName(EquipmentTypeLookup.LASER_HS);
        misc.addLookupName("CLLaser Heat Sink");
        misc.tonnage = 1.0f;
        misc.criticalSlots = 2;
        misc.flags = misc.flags.or(F_DOUBLE_HEAT_SINK, F_LASER_HEAT_SINK, F_MEK_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 129);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setClanAdvancement(3040, 3051, 3060, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CJF)
              .setProductionFactions(Faction.CJF)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D);
        return misc;
    }

    // TODO Protomek Heatsinks see IO pg 42

    public static MiscType createRadicalHeatSinkSystem() {
        MiscType misc = new MiscType();
        misc.name = "Radical Heat Sink System";
        misc.setInternalName(misc.name);
        misc.tonnage = 4;
        misc.criticalSlots = 3;
        misc.cost = 250000;
        misc.flags = misc.flags.or(F_RADICAL_HEATSINK, F_MEK_EQUIPMENT, F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        String[] saModes = { "Off", "On" };
        misc.setModes(saModes);
        misc.setInstantModeSwitch(true);
        misc.rulesRefs = rulesRefs(rulesRef(SourceBookCode.IO_AE, 83), rulesRef(SourceBookCode.CORE, 208));
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setISAdvancement(3095, 3122, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // Industrial Equipment

    public static MiscType createBackhoe() {
        MiscType misc = new MiscType();

        misc.name = "Backhoe";
        misc.setInternalName(EquipmentTypeLookup.BACKHOE);
        misc.tonnage = 5;
        misc.criticalSlots = 6;
        misc.svSlots = 1;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_TRENCH_CAPABLE,
                    MiscTypeFlag.S_BACKHOE)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 8;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 241),
              rulesRef(SourceBookCode.TW, 130)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createLightBridgeLayer() {
        MiscType misc = new MiscType();
        misc.tonnage = 1;
        misc.cost = 40000;
        misc.criticalSlots = 2;
        misc.svSlots = 1;
        misc.bv = 5;
        misc.name = "Bridge Layer (Light)";
        misc.setInternalName(EquipmentTypeLookup.LIGHT_BRIDGE_LAYER);
        misc.sortingName = "Bridge B";
        misc.flags = misc.flags.or(F_LIGHT_BRIDGE_LAYER, F_MEK_EQUIPMENT, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 242),
              rulesRef(SourceBookCode.TW, 130)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createMediumBridgeLayer() {
        MiscType misc = new MiscType();
        misc.tonnage = 2;
        misc.cost = 75000;
        misc.criticalSlots = 4;
        misc.svSlots = 1;
        misc.bv = 10;
        misc.name = "Bridge Layer (Medium)";
        misc.setInternalName(EquipmentTypeLookup.MEDIUM_BRIDGE_LAYER);
        misc.sortingName = "Bridge C";
        misc.flags = misc.flags.or(F_MEDIUM_BRIDGE_LAYER, F_MEK_EQUIPMENT, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 242),
              rulesRef(SourceBookCode.TW, 130)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createHeavyBridgeLayer() {
        MiscType misc = new MiscType();
        misc.tonnage = 6;
        misc.cost = 100000;
        misc.criticalSlots = 12;
        misc.svSlots = 1;
        misc.bv = 20;
        misc.name = "Bridge Layer (Heavy)";
        misc.setInternalName(EquipmentTypeLookup.HEAVY_BRIDGE_LAYER);
        misc.sortingName = "Bridge D";
        misc.flags = misc.flags.or(F_HEAVY_BRIDGE_LAYER, F_MEK_EQUIPMENT, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 242),
              rulesRef(SourceBookCode.TW, 130)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createBulldozer() {
        MiscType misc = new MiscType();
        misc.tonnage = 2;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.name = "Bulldozer";
        misc.setInternalName(EquipmentTypeLookup.BULLDOZER);
        misc.bv = 10;
        misc.flags = misc.flags.or(F_BULLDOZER, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_TRENCH_CAPABLE);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 241),
              rulesRef(SourceBookCode.TW, 131)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createChainsaw() {
        MiscType misc = new MiscType();

        misc.name = "Chainsaw";
        misc.setInternalName(EquipmentTypeLookup.CHAINSAW);
        misc.tonnage = 5;
        misc.criticalSlots = 5;
        misc.svSlots = 1;
        misc.cost = 100000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    MiscTypeFlag.S_CHAINSAW)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 7;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 241),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createCombine() {
        MiscType misc = new MiscType();

        misc.name = "Combine";
        misc.setInternalName(EquipmentTypeLookup.COMBINE);
        misc.tonnage = 2.5f;
        misc.criticalSlots = 4;
        misc.svSlots = 1;
        misc.cost = 75000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    MiscTypeFlag.S_COMBINE)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 5;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 243),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createDualSaw() {
        MiscType misc = new MiscType();

        misc.name = "Dual Saw";
        misc.setInternalName(EquipmentTypeLookup.DUAL_SAW);
        misc.tonnage = 7;
        misc.criticalSlots = 7;
        misc.svSlots = 1;
        misc.cost = 100000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    MiscTypeFlag.S_DUAL_SAW)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 9;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 243),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISBuzzsaw() {
        MiscType misc = new MiscType();

        misc.name = "Buzzsaw";
        misc.setInternalName(misc.name);
        misc.addLookupName("IS Buzzsaw");
        misc.addLookupName("Clan Buzzsaw");
        misc.addLookupName("CLBuzzsaw");
        misc.tonnage = 4;
        misc.criticalSlots = 2;
        misc.cost = 100000;// From the Ask the Writer Forum
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB, F_MEK_EQUIPMENT, MiscTypeFlag.S_BUZZSAW);
        misc.bv = 67;// From the Ask the Writer Forum
        // Assuming this is a variant of the Dual Saw
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 243);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createFrontDumper() {
        MiscType misc = new MiscType();

        misc.name = "Dumper (Front)";
        misc.setInternalName(EquipmentTypeLookup.DUMPER_FRONT);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = 5000;
        misc.flags = misc.flags.or(F_DUMPER, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_MEK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 243),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createRearDumper() {
        MiscType misc = new MiscType();

        misc.name = "Dumper (Rear)";
        misc.setInternalName(EquipmentTypeLookup.DUMPER_REAR);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = 5000;
        misc.flags = misc.flags.or(F_DUMPER, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_MEK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 243),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createRightDumper() {
        MiscType misc = new MiscType();

        misc.name = "Dumper (Right)";
        misc.setInternalName(EquipmentTypeLookup.DUMPER_RIGHT);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = 5000;
        misc.flags = misc.flags.or(F_DUMPER, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_MEK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 243),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createLeftDumper() {
        MiscType misc = new MiscType();

        misc.name = "Dumper (Left)";
        misc.setInternalName(EquipmentTypeLookup.DUMPER_LEFT);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = 5000;
        misc.flags = misc.flags.or(F_DUMPER, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_MEK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 243),
              rulesRef(SourceBookCode.TW, 134)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createLightFluidSuctionSystemMek() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 3 LINES
        misc.name = "Fluid Suction System (Light - Mech)";
        misc.setInternalName(EquipmentTypeLookup.FLUID_SUCTION_LIGHT_MEK);
        misc.addLookupName("Light Fluid Suction System (Mech)");

        misc.criticalSlots = 1;
        misc.tonnage = .5;
        misc.cost = 1000;
        misc.flags = misc.flags.or(F_LIGHT_FLUID_SUCTION_SYSTEM, F_MEK_EQUIPMENT)
              .andNot(F_SC_EQUIPMENT)
              .andNot(F_DS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 248);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createLightFluidSuctionSystem() {
        MiscType misc = new MiscType();
        misc.name = "Fluid Suction System (Light - Vehicle)";
        misc.setInternalName(EquipmentTypeLookup.FLUID_SUCTION_LIGHT_VEE);
        misc.addLookupName("Light Fluid Suction System (Vehicle)");
        misc.criticalSlots = 1;
        misc.tankSlots = 1;
        misc.tonnage = 0.015;
        misc.cost = 1000;
        misc.flags = misc.flags.or(F_LIGHT_FLUID_SUCTION_SYSTEM, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT)
              .andNot(F_SC_EQUIPMENT)
              .andNot(F_DS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 248),
              rulesRef(SourceBookCode.TW, 303),
              rulesRef(SourceBookCode.TW, 304)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createFluidSuctionSystem() {
        MiscType misc = new MiscType();
        misc.name = "Fluid Suction System (Standard)";
        misc.setInternalName(EquipmentTypeLookup.FLUID_SUCTION);
        misc.addLookupName("Fluid Suction System");
        misc.addLookupName("Fluid Suction System[Standard]");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.tankSlots = 1;
        misc.tonnage = 1;
        misc.cost = 25000;
        misc.flags = misc.flags.or(F_FLUID_SUCTION_SYSTEM, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT)
              .andNot(F_SC_EQUIPMENT)
              .andNot(F_DS_EQUIPMENT)
              .andNot(F_JS_EQUIPMENT)
              .andNot(F_WS_EQUIPMENT)
              .andNot(F_SS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 248);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createPileDriver() {
        MiscType misc = new MiscType();

        misc.name = "Heavy-Duty Pile Driver";
        misc.setInternalName(EquipmentTypeLookup.PILE_DRIVER);
        misc.addLookupName("PileDriver");
        misc.addLookupName("Pile Driver");
        misc.tonnage = 10;
        misc.criticalSlots = 8;
        misc.svSlots = 1;
        misc.cost = 100000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    MiscTypeFlag.S_PILE_DRIVER)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 5;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 244),
              rulesRef(SourceBookCode.TW, 136)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createLadder() {
        MiscType misc = new MiscType();
        misc.name = "Ladder";
        misc.setInternalName(EquipmentTypeLookup.LADDER);
        misc.addLookupName("Ladder (20m)");
        misc.addLookupName("Ladder (40m)");
        misc.addLookupName("Ladder (60m)");
        misc.addLookupName("Ladder (80m)");
        misc.addLookupName("Ladder (100m)");
        misc.tankSlots = 1;
        misc.criticalSlots = 1;
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_LADDER,
                    F_VARIABLE_SIZE,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 244);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createLiftHoist() {
        MiscType misc = new MiscType();

        misc.name = "Lift Hoist/Arresting Hoist";
        misc.setInternalName(EquipmentTypeLookup.LIFT_HOIST);
        misc.addLookupName("Lift Hoist");
        misc.tonnage = 3;
        misc.criticalSlots = 3;
        misc.svSlots = 1;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_LIFT_HOIST, F_MEK_EQUIPMENT, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 245),
              rulesRef(SourceBookCode.TW, 136)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createManipulator() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 5 LINES
        misc.name = "Manipulator (Non-Mech/Non-BattleArmor)";
        misc.setInternalName(EquipmentTypeLookup.MANIPULATOR_INDUSTRIAL);
        misc.addLookupName("Manipulator [Non-Mech/Non-Battle Armor]");
        misc.addLookupName("Manipulator [Non-Mech/Non-BattleArmor]");
        misc.addLookupName("Manipulator");
        misc.shortName = "Manipulator";
        misc.flags = misc.flags.or(F_MANIPULATOR, F_SUPPORT_TANK_EQUIPMENT, F_TANK_EQUIPMENT, F_VTOL_EQUIPMENT);
        misc.industrial = true;
        misc.tonnage = 0.01;
        misc.cost = 7500;
        misc.criticalSlots = 1;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 245);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createMiningDrill() {
        MiscType misc = new MiscType();

        misc.name = "Mining Drill";
        misc.setInternalName(EquipmentTypeLookup.MINING_DRILL);
        misc.cost = 10000;
        misc.tonnage = 3.0;
        misc.criticalSlots = 4;
        misc.svSlots = 1;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              MiscTypeFlag.S_MINING_DRILL);
        misc.bv = 6;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 246),
              rulesRef(SourceBookCode.TW, 138)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TA)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    // Nail and Rivet Guns in Weapons

    public static MiscType createRefuelingDrogue() {
        MiscType misc = new MiscType();
        misc.tonnage = 1;
        misc.cost = 25000;
        misc.name = "Refueling Drogue";
        misc.setInternalName(EquipmentTypeLookup.REFUELING_DROGUE);
        misc.flags = misc.flags.or(F_REFUELING_DROGUE,
              F_FIGHTER_EQUIPMENT,
              F_VTOL_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_SC_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 247);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              // IO:AE, page 36, 3rd printing
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createRockCutter() {
        MiscType misc = new MiscType();

        misc.name = "Rock Cutter";
        misc.setInternalName(EquipmentTypeLookup.ROCK_CUTTER);
        misc.tonnage = 5;
        misc.criticalSlots = 5;
        misc.svSlots = 1;
        misc.cost = 100000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    MiscTypeFlag.S_ROCK_CUTTER)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 6;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 247),
              rulesRef(SourceBookCode.TW, 140)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createSalvageArm() {
        MiscType misc = new MiscType();

        misc.name = "Salvage Arm";
        misc.setInternalName(EquipmentTypeLookup.SALVAGE_ARM);
        misc.addLookupName("SalvageArm");
        misc.tonnage = 3;
        misc.criticalSlots = 2;
        misc.bv = 0;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_SALVAGE_ARM, F_MEK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 248),
              rulesRef(SourceBookCode.TW, 142)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(2400, 2415, 2420, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2400, 2415, 2420, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false);
        return misc;
    }

    public static MiscType createSpotWelder() {
        MiscType misc = new MiscType();

        misc.name = "Spot Welder";
        misc.setInternalName(EquipmentTypeLookup.SPOT_WELDER);
        misc.tonnage = 2;
        misc.criticalSlots = 1;
        misc.cost = 75000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
                    F_MEK_EQUIPMENT,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    MiscTypeFlag.S_SPOT_WELDER)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 5;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 248),
              rulesRef(SourceBookCode.TW, 142)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(2312, 2320, 2323, DATE_NONE, DATE_NONE)
              .setISApproximate(true, true, false, false, false)
              .setClanAdvancement(2312, 2320, 2323, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, true, false, false, false);
        return misc;
    }

    public static MiscType createISWreckingBall() {
        MiscType misc = new MiscType();

        misc.name = "Wrecking Ball";
        misc.setInternalName(EquipmentTypeLookup.WRECKING_BALL);
        misc.addLookupName("WreckingBall");
        misc.addLookupName("Clan Wrecking Ball");
        misc.addLookupName("CLWrecking Ball");
        misc.tonnage = 4;
        misc.criticalSlots = 5;
        misc.svSlots = 1;
        misc.cost = 110000;
        misc.flags = misc.flags.or(F_PHYSICAL_WEAPON, F_CLUB,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              MiscTypeFlag.S_WRECKING_BALL);
        misc.bv = 8;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 249),
              rulesRef(SourceBookCode.TW, 143)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Large Craft System (IO pg 42)
    /*
     * Docking Hardpoint Dropship KF Boom Space Station K-F Adaptor Jump Sails Word
     * of Blacke Super-Jump Control System Components, KF Drive Components, Drive
     * Components, The above items are equipment but not sure if they should be done
     * in MiscType or calculated elsewhere as structure.
     */

    public static MiscType createEnergyStorageBattery() {
        MiscType misc = new MiscType();

        misc.name = "Energy Storage Battery";
        misc.setInternalName("StorageBattery");
        misc.tonnage = 100000;
        misc.criticalSlots = 0;
        misc.cost = 1000000;
        misc.flags = misc.flags.or(F_STORAGE_BATTERY, F_SS_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 118);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_ES, 2131, 2135, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, 2131, 2135, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createLightSail() {
        MiscType misc = new MiscType();

        misc.name = "Light Sail";
        misc.setInternalName("LightSail");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_LIGHT_SAIL, F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 135);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_ES, 2131, 2135, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, 2131, 2135, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISSmallNavalCommScannerSuite() {
        MiscType misc = new MiscType();
        misc.tonnage = 100;
        misc.svSlots = 1;
        misc.cost = 50000000;
        misc.name = "Naval Comm-Scanner Suite (Small)";
        misc.setInternalName("ISSmallNavalCommScannerSuite");
        misc.addLookupName("CLSmallNavalCommScannerSuite");
        misc.flags = misc.flags.or(F_SMALL_COMM_SCANNER_SUITE,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 145);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(DATE_ES, 2200, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(DATE_ES, 2200, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setProductionFactions(Faction.TA);

        return misc;
    }

    public static MiscType createISLargeNavalCommScannerSuite() {
        MiscType misc = new MiscType();
        misc.tonnage = 500;
        misc.svSlots = 1;
        misc.cost = 250000000;
        misc.name = "Naval Comm-Scanner Suite (Large)";
        misc.setInternalName("ISLargeNavalCommScannerSuite");
        misc.addLookupName("CLLargeNavalCommScannerSuite");
        misc.flags = misc.flags.or(F_LARGE_COMM_SCANNER_SUITE,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 145);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(DATE_ES, 2200, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(DATE_ES, 2200, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createNC3() {
        MiscType misc = new MiscType();

        misc.name = "Naval C3";
        misc.setInternalName("ISNC3");
        misc.addLookupName("NC3");
        misc.addLookupName("NC3Unit");
        misc.addLookupName("ISNC3Unit");
        misc.addLookupName("IS Naval C3");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_NAVAL_C3,
              MiscTypeFlag.ANY_C3,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 144);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3065)
              .setPrototypeFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createISNavalTugAdaptor() {
        MiscType misc = new MiscType();
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = 100000;
        misc.name = "Naval Tug Adaptor";
        misc.setInternalName("ISNavalTugAdaptor");
        misc.addLookupName("CLNavalTugAdaptor");
        misc.flags = misc.flags.or(F_NAVAL_TUG_ADAPTOR, F_SC_EQUIPMENT, F_DS_EQUIPMENT, F_WS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 147);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setApproximate(false, false, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);

        return misc;
    }

    public static MiscType createPCMT() {
        MiscType misc = new MiscType();
        // TODO Not direct game rules, but weight should be variable not just 10 tons.
        misc.tonnage = 10;
        misc.cost = 2000000;
        misc.name = "Power Collector and Microwave Transmitter (10 Tons)";
        misc.setInternalName("PCMT");
        misc.flags = misc.flags.and(F_SS_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 149);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_ES, 2200, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(DATE_ES, 2200, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createLithiumFusionBattery() {
        MiscType misc = new MiscType();
        // TODO - Games rules and Costs (Cost of all K-F Drive components togetherx3)
        misc.name = "Lithium-Fusion Battery";
        misc.setInternalName("LithiumFusion");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;

        misc.cost = 0;
        misc.flags = misc.flags.or(F_LF_STORAGE_BATTERY, F_JS_EQUIPMENT, F_WS_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 135);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(2520, 2529, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2520, 2529, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false);
        return misc;
    }

    // Lasers - Almost all under the weapons.
    public static MiscType createISLaserInsulator() {
        MiscType misc = new MiscType();
        misc.name = "Laser Insulator";
        misc.setInternalName("ISLaserInsulator");
        misc.addLookupName("CLLaserInsulator");
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.svSlots = 0;
        misc.cost = 3000;
        // TO:AUE p. 134: available to BM, IM, CV, SV, AF, CF and SC, on units of 200 tons or less
        misc.flags = misc.flags.or(MiscType.F_LASER_INSULATOR,
              F_WEAPON_ENHANCEMENT,
              MiscType.F_SUPPORT_TANK_EQUIPMENT,
              MiscType.F_MEK_EQUIPMENT,
              MiscType.F_FIGHTER_EQUIPMENT,
              MiscType.F_SC_EQUIPMENT,
              MiscType.F_TANK_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 134);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F)
              // Book doesn't give a reintro date, but there are several units starting 3073 with an
              // inexplicable insulator.
              // Best we can tell this is an oversight.
              .setAdvancement(2575, DATE_NONE, DATE_NONE, 2820, 3073)
              .setApproximate(false, false, false, false, true)
              .setPrototypeFactions(Faction.TH)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    // Engine Tech Progression is in Engine.java

    // Mine Dispensing/Clearing Systems

    public static MiscType createMine() {
        MiscType misc = new MiscType();

        misc.name = "Mine";
        misc.setInternalName("Mine");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_MINE, F_BA_EQUIPMENT);
        misc.bv = 4;

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_PS, DATE_PS, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.C);
        misc.techAdvancement.setAvailability(AvailabilityValue.E,
              AvailabilityValue.E,
              AvailabilityValue.D,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createISVehicularMineDispenser() {
        MiscType misc = new MiscType();

        misc.name = "Vehicular Mine Dispenser";
        misc.setInternalName("ISVehicularMineDispenser");
        misc.addLookupName("CLVehicularMineDispenser");
        misc.cost = 20000;
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_VEHICLE_MINE_DISPENSER,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT);
        misc.bv = 8; // because it includes 2 mines
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 137);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISSpaceMineDispenser() {
        MiscType misc = new MiscType();

        misc.name = "Space Mine Dispenser";
        misc.setInternalName("ISSpaceMineDispenser");
        misc.addLookupName("CLSpaceMineDispenser");
        misc.cost = 15000;
        misc.tonnage = 10;
        // TODO : implement game rules for this, analog to the mine for BAs
        misc.flags = misc.flags.or(F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_SPACE_MINE_DISPENSER);
        misc.bv = 200; // because it includes 2 mines. 100 for each mine,
        // because it deals max potential damage to 100
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 138);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISMineSweeper() {
        MiscType misc = new MiscType();
        misc.name = "Mine Sweeper";
        misc.setInternalName("ISMineSweeper");
        misc.addLookupName("ClanMineSweeper");
        misc.tonnage = 3;
        misc.criticalSlots = 1;
        misc.cost = 40000;
        misc.flags = misc.flags.or(F_MINESWEEPER, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 30;
        // A Minesweeper is activated or deactivated in the End Phase; only an activated sweeper clears
        // mines (TO:AUE p.138). Default "On" preserves the prior always-sweep behavior. instantModeSwitch
        // = false defers the switch to the next turn, matching the rule's End-Phase timing.
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.instantModeSwitch = false;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 138);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Miscellaneous Systems

    public static MiscType createBlueShield() {
        MiscType misc = new MiscType();
        misc.name = "Blue Shield Particle Field Damper";
        misc.shortName = "Blue Shield";
        misc.setInternalName(misc.name);
        misc.setModes("Off", "On");
        misc.instantModeSwitch = false;
        misc.explosive = true;
        misc.tonnage = 3;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.spreadable = true;
        misc.cost = 1000000;
        misc.omniFixedOnly = true;
        misc.flags = misc.flags.or(F_BLUE_SHIELD,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT);
        misc.rulesRefs = rulesRefs(
                rulesRef(SourceBookCode.TO_AUE, 108),
                rulesRef(SourceBookCode.CORE, 207));
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(3053, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS, Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createBoobyTrap() {
        MiscType misc = new MiscType();

        misc.name = "Booby Trap";
        misc.setInternalName("ISBoobyTrap");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = 100000;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BOOBY_TRAP,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_VTOL_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT);
        String[] saModes = { "Off", "Armed" };
        misc.setModes(saModes);
        misc.instantModeSwitch = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 109);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_PS, 3080, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setProductionFactions(Faction.WB)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    // region Specialized Repair Kits
    // Personal/support repair kits from ATOW. These are not unit-mounted equipment (no F_*_EQUIPMENT flags), so they
    // do not appear in unit construction; they are registered so campaign/logistics code can reference them by name.

    public static MiscType createAerospaceRepairKit() {
        MiscType misc = new MiscType();

        misc.name = "Aerospace Repair Kit";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.31;
        misc.criticalSlots = 0;
        misc.cost = 2500;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.C, AvailabilityValue.B, AvailabilityValue.B)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createBionicMaintenanceKit() {
        MiscType misc = new MiscType();

        misc.name = "Bionic Maintenance Kit";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.045;
        misc.criticalSlots = 0;
        misc.cost = 5000;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createCuttingJoiningKit() {
        MiscType misc = new MiscType();

        misc.name = "Cutting/Joining Kit";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.175;
        misc.criticalSlots = 0;
        misc.cost = 1250;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A, AvailabilityValue.A)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createElectronicsRepairKit() {
        MiscType misc = new MiscType();

        misc.name = "Electronics Repair Kit";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.04;
        misc.criticalSlots = 0;
        misc.cost = 2000;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A, AvailabilityValue.A)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createFissionFusionRepairKit() {
        MiscType misc = new MiscType();

        misc.name = "Fission/Fusion Repair Kit";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.345;
        misc.criticalSlots = 0;
        misc.cost = 15000;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.C)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createMyomerActuatorRepairKit() {
        MiscType misc = new MiscType();

        misc.name = "Myomer/Actuator Repair Kit";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.26;
        misc.criticalSlots = 0;
        misc.cost = 3000;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.D, AvailabilityValue.B, AvailabilityValue.B)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createVehicleRepairKit() {
        MiscType misc = new MiscType();

        misc.name = "Vehicle Repair Kit";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.225;
        misc.criticalSlots = 0;
        misc.cost = 1000;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A, AvailabilityValue.A)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createWeaponRepairKit() {
        MiscType misc = new MiscType();

        misc.name = "Weapon Repair Kit";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.2;
        misc.criticalSlots = 0;
        misc.cost = 1500;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A, AvailabilityValue.A)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }
    // endregion Specialized Repair Kits

    // region Support Gear
    // Personal/support gear from ATOW (diagnostic scanners, toolkits, lock-pick/security-bypass sets, and espionage
    // gear). Like the repair kits above, these are inert (no F_*_EQUIPMENT flags) so they never appear in unit
    // construction.

    private static MiscType supportGear(String name, double tonnage, double cost, TechRating techRating,
          AvailabilityValue sl, AvailabilityValue sw, AvailabilityValue ci) {
        MiscType misc = new MiscType();
        misc.name = name;
        misc.setInternalName(name);
        misc.tonnage = tonnage;
        misc.criticalSlots = 0;
        misc.cost = cost;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(techRating)
              .setAvailability(sl, sw, ci, ci)
              .setAdvancement(DATE_ES, DATE_ES)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createDescartesMkXXI() {
        return supportGear("Descartes MK XXI", 0.007, 1000, TechRating.D,
              AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.C);
    }

    public static MiscType createDescartesMkXXV() {
        return supportGear("Descartes MK XXV", 0.005, 2500, TechRating.E,
              AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.D);
    }

    public static MiscType createScanalyzer() {
        return supportGear("Scanalyzer", 0.003, 5000, TechRating.D,
              AvailabilityValue.B, AvailabilityValue.D, AvailabilityValue.C);
    }

    public static MiscType createBasicLockPickSet() {
        return supportGear("Basic Lock Pick Set", 0.000365, 100, TechRating.B,
              AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
    }

    public static MiscType createVibroLockPickSet() {
        return supportGear("Vibro Lock Pick Set", 0.00052, 2000, TechRating.D,
              AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.D);
    }

    public static MiscType createElectronicSecurityBypassKit() {
        return supportGear("Electronic Security Bypass Kit", 0.002, 1200, TechRating.C,
              AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.D);
    }

    public static MiscType createAdvancedElectronicCodebreaker() {
        return supportGear("Electronic Codebreaker, Advanced", 0.003, 20000, TechRating.E,
              AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E);
    }

    public static MiscType createDisguiseMakeUpKit() {
        return supportGear("Disguise/Make-Up Kit", 0.0065, 1000, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.B);
    }

    public static MiscType createForgeryKit() {
        return supportGear("Forgery Kit", 0.005, 1225, TechRating.D,
              AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.C);
    }

    public static MiscType createAdvancedForensicsAnalysisKit() {
        return supportGear("Forensics Analysis Kit, Advanced", 0.008, 4500, TechRating.D,
              AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.B);
    }

    public static MiscType createBasicForensicsAnalysisKit() {
        return supportGear("Forensics Analysis Kit, Basic", 0.005, 300, TechRating.C,
              AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.A);
    }

    public static MiscType createBasicCounterForgeryKit() {
        return supportGear("Counter-Forgery Kit, Basic", 0.004, 700, TechRating.D,
              AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.A);
    }

    public static MiscType createElectronicCounterForgeryKit() {
        return supportGear("Counter-Forgery Kit, Electronic", 0.004, 900, TechRating.D,
              AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.B);
    }

    public static MiscType createLieDetectorPolygraph() {
        return supportGear("Lie Detector/Polygraph", 0.0095, 380, TechRating.B,
              AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.E);
    }

    public static MiscType createNeuralInterrogationComputer() {
        return supportGear("Neural Interrogation Computer", 0.2, 45000, TechRating.D,
              AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E);
    }

    public static MiscType createBasicToolkit() {
        return supportGear("Basic Toolkit", 0.01, 250, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A);
    }

    public static MiscType createDeluxeToolkit() {
        return supportGear("Deluxe Toolkit", 0.05, 750, TechRating.D,
              AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A);
    }

    public static MiscType createAdvancedFieldKit() {
        return supportGear("Advanced Field Kit", 0.015, 100, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
    }

    public static MiscType createBasicFieldKit() {
        return supportGear("Basic Field Kit", 0.005, 10, TechRating.B,
              AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
    }

    public static MiscType createCompass() {
        return supportGear("Compass", 0.0001, 10, TechRating.B,
              AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
    }

    public static MiscType createElectronicCompass() {
        return supportGear("Electronic Compass", 0.0001, 30, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
    }

    public static MiscType createAdvancedMedicalKit() {
        return supportGear("Advanced Medical Kit", 0.002, 250, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.C, AvailabilityValue.B);
    }

    public static MiscType createFieldSurgicalKit() {
        return supportGear("Field Surgical Kit", 0.0115, 800, TechRating.D,
              AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A);
    }

    public static MiscType createMedicalKit() {
        return supportGear("Medical Kit", 0.00025, 10, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
    }

    public static MiscType createCompad() {
        return supportGear("Compad", 0.0002, 150, TechRating.D,
              AvailabilityValue.A, AvailabilityValue.C, AvailabilityValue.B);
    }

    public static MiscType createNoteputer() {
        return supportGear("Noteputer", 0.0005, 500, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A);
    }

    public static MiscType createPersonalComputer() {
        return supportGear("Personal Computer", 0.003, 250, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.A);
    }

    public static MiscType createPocketTranscriber() {
        return supportGear("Pocket Transcriber", 0.0005, 200, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.B, AvailabilityValue.B);
    }

    public static MiscType createTelescan() {
        return supportGear("Telescan", 0.00075, 100, TechRating.C,
              AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
    }
    // endregion Support Gear

    public static MiscType createCargo() {
        MiscType misc = new MiscType();

        misc.name = "Cargo";
        misc.setInternalName(EquipmentTypeLookup.CARGO);
        misc.addLookupName("Cargo (1 ton)");
        misc.addLookupName("Cargo (0.5 tons)");
        misc.addLookupName("Cargo (1.5 tons)");
        misc.addLookupName("Cargo (2 tons)");
        misc.addLookupName("Cargo (2.5 tons)");
        misc.addLookupName("Cargo (3 tons)");
        misc.addLookupName("Cargo (3.5 tons)");
        misc.addLookupName("Cargo (4 tons)");
        misc.addLookupName("Cargo (4.5 tons)");
        misc.addLookupName("Cargo (5 tons)");
        misc.addLookupName("Cargo (5.5 tons)");
        misc.addLookupName("Cargo (6 tons)");
        misc.addLookupName("Cargo (6.5 tons)");
        misc.addLookupName("Cargo (7 tons)");
        misc.addLookupName("Cargo (7.5 tons)");
        misc.addLookupName("Cargo (8 ton)");
        misc.addLookupName("Cargo (8.5 tons)");
        misc.addLookupName("Cargo (9 tons)");
        misc.addLookupName("Cargo (9.5 tons)");
        misc.addLookupName("Cargo (10 tons)");
        misc.addLookupName("Cargo (10.5 tons)");
        misc.addLookupName("Cargo (11 tons)");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_CARGO,
              F_VARIABLE_SIZE,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT);
        misc.industrial = true;
        misc.tankSlots = 1;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 239);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(DATE_PS, DATE_PS, DATE_PS)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
        return misc;
    }

    public static MiscType createLiquidCargo() {
        MiscType misc = new MiscType();

        misc.name = "Liquid Storage";
        misc.setInternalName(misc.name);
        misc.addLookupName("Liquid Storage (1 ton)");
        misc.addLookupName("Liquid Storage (0.5 tons)");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_LIQUID_CARGO,
              F_VARIABLE_SIZE,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT);
        misc.industrial = true;
        misc.tankSlots = 1;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 239);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(DATE_PS, DATE_PS, DATE_PS)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A);
        return misc;
    }

    public static MiscType createCargoContainer() {
        MiscType misc = new MiscType();

        misc.name = "Cargo Container (10 tons)";
        misc.setInternalName(misc.name);
        misc.tonnage = 10;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_CARGO,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT);
        misc.industrial = true;
        misc.tankSlots = 1;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 239);
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_PS, DATE_PS, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A);
        return misc;
    }

    // Centurion Weapon System in Weapons Package.

    public static MiscType createISChaffPod() {
        // TODO: add game rules for this
        MiscType misc = new MiscType();
        misc.name = "Chaff Pod";
        misc.setInternalName("ISChaffPod");
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.cost = 2000;
        misc.flags = misc.flags.or(F_CHAFF_POD,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_MEK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT);
        misc.bv = 19;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 111);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3069, 3079, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createChameleonLightPolarizationShield() {
        MiscType misc = new MiscType();

        misc.name = "Chameleon Light Polarization Shield";
        misc.shortName = "Chameleon LPS";
        misc.setInternalName("Chameleon Light Polarization Shield");
        misc.addLookupName("Chameleon Light Polarization Field");
        misc.addLookupName("ChameleonLightPolarizationShield");
        misc.addLookupName("ChameleonLightPolarizationField");
        misc.tonnage = 0;
        misc.criticalSlots = 6;
        misc.spreadable = true;
        misc.omniFixedOnly = true;
        String[] saModes = { "Off", "On" };
        misc.setModes(saModes);
        misc.setInstantModeSwitch(false);
        misc.flags = misc.flags.or(F_CHAMELEON_SHIELD, F_MEK_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 600000;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 112),
              rulesRef(SourceBookCode.CORE, 209)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setISAdvancement(2630, DATE_NONE, DATE_NONE, 2790, 3099)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setReintroductionFactions(Faction.FS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    // CommsGear
    public static MiscType createCommsGear() {
        MiscType misc = new MiscType();

        misc.name = "Communications Equipment";
        misc.setInternalName(misc.name);
        misc.addLookupName("CommsGear");
        misc.addLookupName("Communications Equipment (1 ton)");
        misc.addLookupName("Communications Equipment (2 ton)");
        misc.addLookupName("Communications Equipment (3 ton)");
        misc.addLookupName("Communications Equipment (4 ton)");
        misc.addLookupName("Communications Equipment (5 ton)");
        misc.addLookupName("Communications Equipment (6 ton)");
        misc.addLookupName("Communications Equipment (7 ton)");
        misc.addLookupName("Communications Equipment (8 ton)");
        misc.addLookupName("Communications Equipment (9 ton)");
        misc.addLookupName("Communications Equipment (10 ton)");
        misc.addLookupName("Communications Equipment (11 ton)");
        misc.addLookupName("Communications Equipment (12 ton)");
        misc.addLookupName("Communications Equipment (13 ton)");
        misc.addLookupName("Communications Equipment (14 ton)");
        misc.addLookupName("Communications Equipment (15 ton)");
        misc.addLookupName("CommsGear:1");
        misc.addLookupName("CommsGear:2");
        misc.addLookupName("CommsGear:3");
        misc.addLookupName("CommsGear:4");
        misc.addLookupName("CommsGear:5");
        misc.addLookupName("CommsGear:6");
        misc.addLookupName("CommsGear:7");
        misc.addLookupName("CommsGear:8");
        misc.addLookupName("CommsGear:9");
        misc.addLookupName("CommsGear:10");
        misc.addLookupName("CommsGear:11");
        misc.addLookupName("CommsGear:12");
        misc.addLookupName("CommsGear:13");
        misc.addLookupName("CommsGear:14");
        misc.addLookupName("CommsGear:15");
        misc.shortName = "CommsGear";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.svSlots = 1;
        misc.tankSlots = 1;
        misc.cost = COST_VARIABLE;
        misc.bv = 0;
        misc.flags = misc.flags.or(F_COMMUNICATIONS,
              F_VARIABLE_SIZE,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT);
        // Modes are set dynamically in Entity.setGameOptions() based on total comms tonnage
        // Ghost Targets requires 7+ tons per TO:AR p.100; ECCM requires game option
        String[] modes = { "Default" };
        misc.setModes(modes);
        misc.setInstantModeSwitch(false);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 212);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISCollapsibleCommandModule() {
        MiscType misc = new MiscType();
        misc.name = "Collapsible Command Module";
        misc.setInternalName("ISCollapsibleCommandModule");
        misc.addLookupName("ISCCM");
        misc.addLookupName("CollapsibleCommandModule");
        misc.tonnage = 16;
        misc.criticalSlots = 12;
        misc.cost = 500000;
        misc.flags = misc.flags.or(F_CCM, F_MEK_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 113);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.F)
              .setISAdvancement(2700, 2710, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2700, 2710, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    // TODO Docking Hardpoint (Non-Spacecraft) - IO pg 45 - Need to decide how
    // this would be coded.

    // TODO Docking Thrusters - IO pg 45 - Need to decide how this would be
    // coded.

    public static MiscType createFieldKitchen() {
        MiscType misc = new MiscType();
        misc.name = "Field Kitchen";
        misc.setInternalName("FieldKitchen");
        misc.tonnage = 3;
        misc.cost = 25000;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_FIELD_KITCHEN,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 217);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(DATE_PS, DATE_PS, DATE_PS)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createExtendedFuelTank() {
        MiscType misc = new MiscType();

        misc.name = "Extended Fuel Tank";
        misc.setInternalName(EquipmentTypeLookup.EXTENDED_FUEL_TANK);
        misc.addLookupName("Extended Fuel Tank (1 ton)");
        misc.addLookupName("Extended Fuel Tank (0.5 tons)");
        misc.addLookupName("Extended Fuel Tank (1.5 tons)");
        misc.addLookupName("Extended Fuel Tank (2 tons)");
        misc.addLookupName("Extended Fuel Tank (2.5 tons)");
        misc.addLookupName("Extended Fuel Tank (3 tons)");
        misc.addLookupName("Extended Fuel Tank (3.5 tons)");
        misc.addLookupName("Extended Fuel Tank (4 tons)");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = 2000;
        misc.flags = misc.flags.or(F_FUEL, F_MEK_EQUIPMENT, F_TANK_EQUIPMENT);
        misc.explosive = true;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 244),
              rulesRef(SourceBookCode.TW, 135)
        );
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.C)
              .setAdvancement(DATE_NONE, 2300, 2300)
              .setISApproximate(false, true, false)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createExternalStoresHardpoint() {
        MiscType misc = new MiscType();
        misc.tonnage = 0.2;
        misc.cost = 5000;
        misc.name = EquipmentTypeLookup.SV_EXTERNAL_HARDPOINT;
        misc.setInternalName(misc.name);
        misc.flags = misc.flags.or(F_EXTERNAL_STORES_HARDPOINT, F_SUPPORT_TANK_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 216);
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.B);
        misc.techAdvancement.setAvailability(AvailabilityValue.D,
              AvailabilityValue.E,
              AvailabilityValue.D,
              AvailabilityValue.X);
        return misc;
    }

    // Handheld Weapon - May 2017 - Under development in a separate branch

    public static MiscType createISHarJel() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "BattleMech/Vehicle HarJel System";

        misc.setInternalName("IS HarJel");
        misc.addLookupName("IS HarJel");
        misc.addLookupName("Clan HarJel");
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.cost = 120000;
        misc.flags = misc.flags.or(F_HARJEL, F_MEK_EQUIPMENT, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.omniFixedOnly = false;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 100),
              rulesRef(SourceBookCode.CORE, 208)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3067, 3115, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, false, false, false)
              .setClanAdvancement(3059, 3115, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.CSF, Faction.LC)
              .setProductionFactions(Faction.CSF)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createHarJelII() {
        MiscType misc = new MiscType();
        misc.name = "HarJel Repair Systems (HarJel II)";
        misc.setInternalName(misc.name);
        misc.addLookupName("HarJel II Self-Repair System");
        misc.shortName = "HarJel II";
        misc.tonnage = 2;
        misc.criticalSlots = 1;
        misc.cost = 240000;
        misc.flags = misc.flags.or(F_HARJEL_II, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = -1;
        misc.setInstantModeSwitch(true);
        String[] modes = { S_HARJEL_II_1F1R, S_HARJEL_II_2F0R, S_HARJEL_II_0F2R };
        misc.setModes(modes);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 82);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.IO_AE, 82),
              rulesRef(SourceBookCode.CORE, 208)
        );

        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setClanAdvancement(3120, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CSF)
              .setProductionFactions(Faction.CSF)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createHarJelIII() {
        MiscType misc = new MiscType();
        misc.name = "HarJel Repair Systems (HarJel III)";
        misc.setInternalName(misc.name);
        misc.addLookupName("HarJel III Self-Repair System");
        misc.shortName = "HarJel III";
        misc.tonnage = 3;
        misc.criticalSlots = 2;
        misc.cost = 360000;
        misc.flags = misc.flags.or(F_HARJEL_III, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = -2;
        misc.setInstantModeSwitch(true);
        String[] modes = { S_HARJEL_III_2F2R, S_HARJEL_III_4F0R, S_HARJEL_III_3F1R, S_HARJEL_III_1F3R,
                           S_HARJEL_III_0F4R };
        misc.setModes(modes);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.IO_AE, 82),
              rulesRef(SourceBookCode.CORE, 208)
        );

        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setClanAdvancement(3137, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CSF)
              .setProductionFactions(Faction.CSF)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISMobileFieldBase() {
        MiscType misc = new MiscType();
        misc.name = "Mobile Field Base";
        misc.setInternalName("ISMobileFieldBase");
        misc.addLookupName("CLMobileFieldBase");
        misc.tonnage = 20;
        misc.cost = 150000;
        misc.flags = misc.flags.or(F_MOBILE_FIELD_BASE,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 142);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2540, 3059, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2540, 3059, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.FS, Faction.LC);
        return misc;
    }

    public static MiscType createMASH() {
        MiscType misc = new MiscType();

        misc.name = "MASH Equipment";
        misc.shortName = "MASH";
        misc.setInternalName(misc.name);
        misc.addLookupName("MASH Core Component");
        misc.addLookupName("MASH Operation Theater");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_VARIABLE_SIZE,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_JS_EQUIPMENT,
                    F_WS_EQUIPMENT,
                    F_SS_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_MASH)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 228);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.C)
              .setAdvancement(DATE_PS, DATE_PS)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createNullSignatureSystem() {
        MiscType misc = new MiscType();

        misc.name = "Null Signature System";
        misc.setInternalName("Mek Null Signature System");
        misc.addLookupName("Null Signature System");
        misc.addLookupName("NullSignatureSystem");
        misc.tonnage = 0;
        misc.criticalSlots = 7;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_NULL_SIG, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        String[] saModes = { "Off", "On" };
        misc.setModes(saModes);
        misc.setInstantModeSwitch(false);
        misc.bv = 0;
        misc.cost = 1400000;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 148),
              rulesRef(SourceBookCode.CORE, 209)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setISAdvancement(2615, 2630, DATE_NONE, 2790, 3110)
              .setISApproximate(true, false, false, false, true)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.CS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createParamedicEquipment() {
        MiscType misc = new MiscType();

        misc.name = "Paramedic Equipment";
        misc.setInternalName(misc.name);
        misc.tonnage = 0.25;
        misc.criticalSlots = 1;
        misc.tankSlots = 1;
        misc.cost = 7500;
        misc.flags = misc.flags.or(F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_MEK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 233);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Power Amplifiers are captured as part of the construction process and are
    // abstracted.

    public static MiscType createHandheldSearchlight() {
        MiscType misc = new MiscType();

        misc.name = "Searchlight (Handheld)";
        misc.setInternalName("HHSearchlight");
        misc.shortName = "Searchlight";
        misc.tonnage = 0.005;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_SEARCHLIGHT,
              F_MEK_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_BA_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 500;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 237);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createSearchlight() {
        MiscType misc = new MiscType();

        misc.name = "Searchlight (Mounted)";
        misc.setInternalName("Searchlight");
        misc.shortName = "Searchlight";
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.tankSlots = 1;
        misc.flags = misc.flags.or(F_SEARCHLIGHT,
              F_MEK_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_BA_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 2000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 237);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);

        return misc;
    }

    public static MiscType createVeeDropChuteStd() {
        MiscType misc = new MiscType();
        // TODO: game rules
        misc.name = "Vehicular DropChute (Standard)";
        misc.setInternalName("VeeDropChuteStd");
        misc.tonnage = 2;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_VEEDC, F_REUSABLE)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_BA_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 1000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2348, 2351, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2348, 2351, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createVeeDropChuteCamo() {
        MiscType misc = new MiscType();
        // TODO: game rules
        misc.name = "Vehicular DropChute (Camouflage)";
        misc.setInternalName("VeeDropChuteCamo");
        misc.tonnage = 2;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_VEEDC, F_REUSABLE)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_BA_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 3000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(2348, 2353, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2348, 2353, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createVeeDropChuteStealth() {
        MiscType misc = new MiscType();
        // TODO: game rules
        misc.name = "Vehicular DropChute (Stealth)";
        misc.setInternalName("VeeDropChuteStealth");
        misc.tonnage = 2.2;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_VEEDC, F_REUSABLE)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_BA_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 5000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.E, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(2348, 2355, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2348, 2355, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createVeeDropChuteReuse() {
        MiscType misc = new MiscType();
        // TODO: game rules
        misc.name = "Vehicular DropChute (Reusable)";
        misc.setInternalName("VeeDropChuteReuse");
        misc.tonnage = 2.5;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT, F_VEEDC, F_REUSABLE)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_BA_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(2348, 2353, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2348, 2353, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createVoidSignatureSystem() {
        MiscType misc = new MiscType();

        misc.name = "Void Signature System";
        misc.setInternalName("Mek Void Signature System");
        misc.addLookupName("Void Signature System");
        misc.addLookupName("VoidSignatureSystem");
        misc.tonnage = 0;
        misc.criticalSlots = 7;
        misc.spreadable = true;
        misc.omniFixedOnly = true;
        String[] saModes = { "Off", "On" };
        misc.setModes(saModes);
        misc.setInstantModeSwitch(false);
        misc.flags = misc.flags.or(F_VOID_SIG, F_MEK_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 2000000;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 161),
              rulesRef(SourceBookCode.CORE, 209)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.F)
              .setISAdvancement(3070, 3085)
              .setPrototypeFactions(Faction.WB)
              .setProductionFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISMastMount() {
        MiscType misc = new MiscType();

        misc.name = "Mast Mount";
        misc.setInternalName(EquipmentTypeLookup.MAST_MOUNT);
        misc.addLookupName("CLMastMount");
        misc.tonnage = 0.5;
        misc.tankSlots = 0;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_MAST_MOUNT, F_VTOL_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = BV_VARIABLE;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 162);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Additional Protomek Equipment
    public static MiscType createProtoMagneticClamp() {
        MiscType misc = new MiscType();
        // TODO Game Rules
        misc.name = "Magnetic Clamps System";
        misc.setInternalName("ProtoMagneticClamp");
        misc.addLookupName("Proto Magnetic Clamp");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = 25000;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_MAGNETIC_CLAMP, F_PROTOMEK_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        String[] saModes = { "On", "Off" };
        misc.setModes(saModes);
        misc.setInstantModeSwitch(true);
        misc.bv = 1;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 60);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(3070, 3080, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.CFM)
              .setProductionFactions(Faction.CSF)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createProtomekMeleeWeapon() {
        MiscType misc = new MiscType();
        // TODO Game Rules
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "ProtoMech Melee Weapon";

        misc.setInternalName(EquipmentTypeLookup.PROTOMEK_MELEE);
        misc.shortName = "Melee Weapon";
        misc.tonnage = 0.5;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_PROTOMEK_MELEE, F_PROTOMEK_EQUIPMENT, MiscTypeFlag.S_PROTOMEK_WEAPON);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 149);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setClanAdvancement(3067, DATE_NONE, 3077, DATE_NONE, DATE_NONE)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createProtoQuadMeleeSystem() {
        MiscType misc = new MiscType();
        // TODO Game Rules
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "ProtoMech Quad Melee System";

        misc.setInternalName(EquipmentTypeLookup.PROTOMEK_QUAD_MELEE);
        misc.shortName = "Quad Melee System";
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.cost = 70000;
        misc.hittable = true;
        misc.flags = misc.flags.or(F_PROTOMEK_MELEE, MiscTypeFlag.S_PROTO_QMS, F_PROTOMEK_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 61);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(3066, 3072, 3085, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CCC)
              .setProductionFactions(Faction.CHH)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    // Mobile Hyperpulse Generators
    public static MiscType createISMobileHPG() {
        MiscType misc = new MiscType();
        // TODO Game Rules
        misc.name = "Mobile Hyperpulse Generators (Mobile HPG)";
        misc.setInternalName("ISMobileHPG");
        misc.addLookupName("ClanMobileHPG");
        misc.shortName = "Mobile HPG";
        misc.tonnage = 50;
        misc.criticalSlots = 50;
        misc.cost = 1000000000;
        misc.omniFixedOnly = true;
        misc.flags = misc.flags.or(F_MOBILE_HPG,
              F_SUPPORT_TANK_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 143);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(2645, 2655, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2645, 2655, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISGroundMobileHPG() {
        MiscType misc = new MiscType();
        misc.name = "Mobile Hyperpulse Generators (Ground-Mobile HPG)";
        misc.setInternalName("ISGroundMobileHPG");
        misc.addLookupName("ClanGroundMobileHPG");
        misc.shortName = "Ground-Mobile HPG";
        misc.tonnage = 12;
        misc.criticalSlots = 12;
        misc.cost = 4000000000.0;
        misc.flags = misc.flags.or(F_MOBILE_HPG,
                    F_TANK_EQUIPMENT,
                    F_SUPPORT_TANK_EQUIPMENT,
                    F_MEK_EQUIPMENT,
                    F_SC_EQUIPMENT,
                    F_DS_EQUIPMENT,
                    F_JS_EQUIPMENT,
                    F_WS_EQUIPMENT,
                    F_SS_EQUIPMENT,
                    F_HEAVY_EQUIPMENT,
                    F_SPLITABLE)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 143);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(2740, 2751, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2740, 2751, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    // RISC Equipment

    // RISC Advanced Point Defense System (Standard) - In Weapons
    // RISC Advanced Point Defense System (Battle Armor) - In Weapons

    public static MiscType createRISCEmergencyCoolantSystem() {
        MiscType misc = new MiscType();
        // TODO Game Rules
        misc.name = "RISC Emergency Coolant System";
        misc.setInternalName("ISRISCEmergencyCoolantSystem");
        misc.shortName = "RISC Coolant System";
        misc.tonnage = 2;
        misc.criticalSlots = 1;
        misc.cost = 460000;
        misc.flags = misc.flags.or(F_EMERGENCY_COOLANT_SYSTEM, F_MEK_EQUIPMENT);
        misc.explosive = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 86);
        misc.omniFixedOnly = true;
        //Oct 2024 - CGL request RISC equipment shouldn't go extinct but be unique
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setISAdvancement(3136, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);

        return misc;
    }

    // RISC Heat Sink Override Kit - IO pg 45. Might need to be a Quirk.

    public static MiscType createRISCLaserPulseModule() {
        MiscType misc = new MiscType();
        misc.name = "RISC Laser Pulse Module";
        misc.setInternalName("ISRISCLaserPulseModule");
        misc.shortName = "RISC Laser Module";
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.cost = 200000; // IO:AE Alternate Eras equipment cost table
        misc.flags = misc.flags.or(F_RISC_LASER_PULSE_MODULE,
              F_WEAPON_ENHANCEMENT,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_VTOL_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.explosive = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 87);
        //Oct 2024 - CGL request RISC equipment shouldn't go extinct but be unique
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setISAdvancement(3137, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    // Repeating TSEMP - See Weapons.

    public static MiscType createRISCSuperCooledMyomer() {
        MiscType misc = new MiscType();

        misc.name = "RISC Super-Cooled Myomer";
        misc.setInternalName(EquipmentTypeLookup.SCM);
        misc.shortName = "Super-Cooled Myomer";
        misc.tonnage = 0;
        misc.criticalSlots = 6;
        misc.hittable = true;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_SCM, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        // TODO: add game rules, BV rules are implemented
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.IO_AE, 88),
              rulesRef(SourceBookCode.CORE, 205)
        );
        //Oct 2024 - CGL request RISC equipment shouldn't go extinct but be unique
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setISAdvancement(3133, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setPrototypeFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createRISCViralJammerDecoy() {

        // TODO Game Rules
        MiscType misc = new MiscType();
        misc.name = "RISC Viral Jammer (Decoy)";
        misc.setInternalName(misc.name);
        misc.tonnage = 2.5;
        misc.criticalSlots = 1;
        misc.cost = 990000;
        misc.bv = 284;
        misc.flags = misc.flags.or(F_VIRAL_JAMMER_DECOY,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT);
        // TODO: game rules
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 88);
        //Oct 2024 - CGL request RISC equipment shouldn't go extinct but be unique
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setISAdvancement(3136, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setPrototypeFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createRISCViralJammerHoming() {

        // TODO Game Rules
        MiscType misc = new MiscType();
        misc.name = "RISC Viral Jammer (Homing)";
        misc.setInternalName(misc.name);
        misc.tonnage = 2.5;
        misc.criticalSlots = 1;
        misc.cost = 990000;
        misc.bv = 284;
        misc.flags = misc.flags.or(F_VIRAL_JAMMER_HOMING,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_PROTOMEK_EQUIPMENT);
        // TODO: game rules
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 88);
        //Oct 2024 - CGL request RISC equipment shouldn't go extinct but be unique
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setISAdvancement(3137, DATE_NONE, DATE_NONE, DATE_NONE, DATE_NONE)
              .setPrototypeFactions(Faction.RS)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    // PPC Stuff - All in weapons PPC except Capacitor.

    public static MiscType createISPPCCapacitor() {
        MiscType misc = new MiscType();

        misc.name = "PPC Capacitor";
        misc.setInternalName(misc.name);
        misc.addLookupName("ISPPCCapacitor");
        misc.addLookupName("LPPC Capacitor");
        misc.addLookupName("ISLightPPCCapacitor");
        misc.addLookupName("SNPPC Capacitor");
        misc.addLookupName("ISSNPPCCapacitor");
        misc.addLookupName("ERPPC Capacitor");
        misc.addLookupName("ISERPPCCapacitor");
        misc.addLookupName("HPPC Capacitor");
        misc.addLookupName("ISHeavyPPCCapacitor");
        misc.addLookupName("CLPPCCapacitor");
        misc.tonnage = 1.0;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.cost = 150000;
        misc.setModes("Off", "Charge");
        misc.flags = misc.flags.or(F_PPC_CAPACITOR,
              F_WEAPON_ENHANCEMENT,
              F_MEK_EQUIPMENT,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_VTOL_EQUIPMENT,
              F_FIGHTER_EQUIPMENT,
              F_SC_EQUIPMENT,
              F_DS_EQUIPMENT,
              F_JS_EQUIPMENT,
              F_WS_EQUIPMENT,
              F_SS_EQUIPMENT,
              F_HEAVY_EQUIPMENT);
        misc.setInstantModeSwitch(false);
        misc.explosive = true;
        // misc.bv = 88;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 149),
              rulesRef(SourceBookCode.BMM, 105),
              rulesRef(SourceBookCode.CORE, 188)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, 3060, 3081, DATE_NONE, DATE_NONE)
              .setClanAdvancement(DATE_NONE, DATE_NONE, 3101, DATE_NONE, DATE_NONE)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    // Structural Components (Mek)
    // Standard - See note above the Armor Standard (search for createStandard)

    public static StructureType createISEndoSteel() {
        StructureType misc = new StructureType(T_STRUCTURE_ENDO_STEEL);

        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_STEEL);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_STEEL, false));
        misc.addLookupName("IS EndoSteel");
        misc.addLookupName("IS Endo-Steel");
        misc.addLookupName("IS Endo Steel Structure");
        misc.addLookupName("IS EndoSteel Structure");
        misc.addLookupName(misc.internalName + " Structure");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.hittable = false;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_ENDO_STEEL);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 224),
              rulesRef(SourceBookCode.BMM, 117),
              rulesRef(SourceBookCode.TW, 134),
              rulesRef(SourceBookCode.CORE, 205)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2480, 2487, 3040, 2850, 3035)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.DC);
        return misc;
    }

    public static StructureType createISEndoSteelPrototype() {
        StructureType misc = new StructureType(T_STRUCTURE_ENDO_PROTOTYPE);

        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_PROTOTYPE);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_PROTOTYPE, false));
        misc.addLookupName("IS Endo Steel Prototype");
        misc.addLookupName("IS Endo-Steel Prototype");
        misc.addLookupName("IS Endo Steel Prototype Structure");
        misc.addLookupName(misc.internalName + " Structure");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.hittable = false;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_ENDO_STEEL_PROTO);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 65);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(2471, DATE_NONE, DATE_NONE, 2487, 3035)
              .setISApproximate(true, false, false, true, true)
              .setPrototypeFactions(Faction.TH)
              .setReintroductionFactions(Faction.DC);
        return misc;
    }

    public static StructureType createCLEndoSteel() {
        StructureType misc = new StructureType(T_STRUCTURE_ENDO_STEEL);
        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_STEEL);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_STEEL, true));
        misc.addLookupName("Clan Endo-Steel");
        misc.addLookupName("Clan EndoSteel");
        misc.addLookupName("Clan EndoSteel Structure");
        misc.addLookupName("Clan Endo Steel Structure");
        misc.addLookupName(misc.internalName + " Structure");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.hittable = false;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_ENDO_STEEL);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 224),
              rulesRef(SourceBookCode.BMM, 117),
              rulesRef(SourceBookCode.TW, 134),
              rulesRef(SourceBookCode.CORE, 205)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D)
              .setClanAdvancement(2825, 2827, 2830, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CIH)
              .setProductionFactions(Faction.CIH);
        return misc;
    }

    public static StructureType createISCompositeStructure() {
        StructureType misc = new StructureType(T_STRUCTURE_COMPOSITE);

        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_COMPOSITE);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_COMPOSITE, false));
        misc.addLookupName("Composite");
        misc.addLookupName("IS Composite Structure");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.bv = 0;
        misc.flags = misc.flags.or(F_COMPOSITE);
        misc.omniFixedOnly = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 154),
              rulesRef(SourceBookCode.BMM, 117),
              rulesRef(SourceBookCode.CORE, 205)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, 3061, 3082, DATE_NONE, DATE_NONE)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static StructureType createISEndoComposite() {
        StructureType misc = new StructureType(T_STRUCTURE_ENDO_COMPOSITE);

        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_COMPOSITE);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_COMPOSITE, false));
        misc.addLookupName("IS Endo-Composite");
        misc.addLookupName("IS Endo-Composite Structure");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.hittable = false;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_ENDO_COMPOSITE);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 154),
              rulesRef(SourceBookCode.BMM, 117),
              rulesRef(SourceBookCode.CORE, 205)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(DATE_NONE, 3067, 3085, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static StructureType createClanEndoComposite() {
        StructureType misc = new StructureType(T_STRUCTURE_ENDO_COMPOSITE);

        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_COMPOSITE);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_ENDO_COMPOSITE, true));
        misc.addLookupName("Clan Endo-Composite");
        misc.addLookupName("Clan Endo-Composite Structure");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.hittable = false;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_ENDO_COMPOSITE);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 154),
              rulesRef(SourceBookCode.BMM, 117),
              rulesRef(SourceBookCode.CORE, 205)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(DATE_NONE, 3073, 3085, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CWX)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static StructureType createReinforcedStructure() {
        StructureType misc = new StructureType(T_STRUCTURE_REINFORCED);

        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_REINFORCED);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_REINFORCED));
        misc.addLookupName("IS Reinforced");
        misc.addLookupName("Clan Reinforced");
        misc.addLookupName("IS Reinforced Structure");
        misc.addLookupName("Clan Reinforced Structure");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.bv = 0;
        misc.flags = misc.flags.or(F_REINFORCED);
        misc.omniFixedOnly = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 155),
              rulesRef(SourceBookCode.BMM, 117),
              rulesRef(SourceBookCode.CORE, 205)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, 3057, 3084, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setClanAdvancement(DATE_NONE, 3065, 3084, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CS, Faction.CGB)
              .setProductionFactions(Faction.CGB)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static StructureType createIndustrialStructure() {
        StructureType misc = new StructureType(T_STRUCTURE_INDUSTRIAL);

        misc.name = EquipmentType.getStructureTypeName(T_STRUCTURE_INDUSTRIAL);
        misc.setInternalName(EquipmentType.getStructureTypeName(T_STRUCTURE_INDUSTRIAL));
        misc.addLookupName(EquipmentType.getStructureTypeName(T_STRUCTURE_INDUSTRIAL, false));
        misc.addLookupName(EquipmentType.getStructureTypeName(T_STRUCTURE_INDUSTRIAL, true));
        misc.addLookupName("IS Industrial Structure");
        misc.addLookupName("Clan Industrial Structure");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.bv = 0;
        misc.industrial = true;
        misc.flags = misc.flags.or(F_INDUSTRIAL_STRUCTURE);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 224);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C)
              .setAdvancement(2300, 2350, 2490, DATE_NONE, DATE_NONE)
              .setPrototypeFactions(Faction.TA)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    /*
     * TODO - IndustrialMek Structure w/ Environmental Sealing Per IO pg 48 Looks
     * like we the Enviro-sealing separate from the armor. Their is a TP difference
     * between the two.
     */

    /*
     * A lot of the Structures on IO Pg 48 have been captured in Mek.java which
     * used Construction progression from IO pg 50. There are date differences
     * between the structures and construction dates. To be fully canon components
     * would need to be captured as part of the tech progression.
     */

    // Actuators and Actuator Systems IO pg 48

    public static MiscType createISAES() {
        MiscType misc = new MiscType();
        misc.name = "Actuator Enhancement System (AES)";
        misc.setInternalName("ISAES");
        misc.addLookupName("IS Actuator Enhancement System");
        misc.addLookupName("ISActuatorEnhancementSystem");
        misc.addLookupName("CLAES");
        misc.addLookupName("CL Actuator Enhancement System");
        misc.addLookupName("CLActuatorEnhancementSystem");
        misc.shortName = "AES";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = CRITICAL_SLOTS_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_ACTUATOR_ENHANCEMENT_SYSTEM, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = BV_VARIABLE;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 91),
              rulesRef(SourceBookCode.BMM, 118),
              rulesRef(SourceBookCode.CORE, 206)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3070, 3108, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(3070, 3109, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.MERC)
              .setProductionFactions(Faction.RD)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    // Musculature
    public static MiscType createTSM() {
        MiscType misc = new MiscType();

        misc.name = "Triple Strength Myomer";
        misc.setInternalName(EquipmentTypeLookup.TSM);
        misc.addLookupName("IS TSM");
        misc.addLookupName("TSM");
        misc.addLookupName("Triple Strength Myomer");
        misc.tonnage = 0;
        misc.criticalSlots = 6;
        misc.hittable = false;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_TSM, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 240),
              rulesRef(SourceBookCode.BMM, 117),
              rulesRef(SourceBookCode.CORE, 205),
              rulesRef(SourceBookCode.TW, 143)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(3028, 3050, 3055, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FS, Faction.CC)
              .setProductionFactions(Faction.CC);

        return misc;
    }

    // TODO Prototype TSM, see IO pg 104, Coding Proto TSM means Anti TSM missiles
    // need to coded to counter them

    public static MiscType createIndustrialTSM() {
        MiscType misc = new MiscType();

        misc.name = "Industrial Triple Strength Myomer";
        misc.setInternalName(EquipmentTypeLookup.ITSM);
        misc.addLookupName("IS Industrial TSM");
        misc.addLookupName("Industrial TSM");
        misc.tonnage = 0;
        misc.criticalSlots = 12;
        misc.hittable = false;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_INDUSTRIAL_TSM, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 240),
              rulesRef(SourceBookCode.TW, 143)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3035, 3045, 3055, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.FS)
              .setProductionFactions(Faction.FS);
        return misc;
    }

    public static MiscType createPrototypeTSM() {
        MiscType misc = new MiscType();

        misc.name = "Prototype Triple Strength Myomer";
        misc.setInternalName(EquipmentTypeLookup.P_TSM);
        misc.shortName = "Prototype TSM";
        misc.tonnage = 0;
        misc.criticalSlots = 6;
        misc.hittable = false;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_TSM, F_PROTOTYPE, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 98);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X)
              .setISAdvancement(3028, DATE_NONE, DATE_NONE, 3050)
              .setISApproximate(true, false, false, false)
              .setPrototypeFactions(Faction.CC)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    public static MiscType createIndustrialMekEnvironmentalSealing() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "Environmental Sealing (Mech)";
        misc.shortName = "Environmental Sealing";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 8;
        misc.tankSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_ENVIRONMENTAL_SEALING, F_MEK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 216);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(2300, 2350, 2495)
              .setApproximate(true, false, false)
              .setPrototypeFactions(Faction.TA)
              .setProductionFactions(Faction.TH)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C);
        return misc;
    }

    // Gyros - IO pg 48 - Located in Techconstants.java

    /*
     * Structural Components (Non-Mek) - IO pg 48 TODO - Almost all of these need
     * to be reviewed when it comes time to properly implement
     * Dropships,Jumpships,Warships
     */

    public static MiscType createISFlotationHull() {
        MiscType misc = new MiscType();
        misc.name = "Combat Vehicle Chassis Mod [Flotation Hull]";
        misc.shortName = "Flotation Hull";
        misc.setInternalName("ISFlotationHull");
        misc.addLookupName("ClanFlotationHull");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = EquipmentType.COST_VARIABLE;
        misc.flags = misc.flags.or(F_FLOTATION_HULL, F_TANK_EQUIPMENT, F_VTOL_EQUIPMENT, F_CHASSIS_MODIFICATION)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 114);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2470, 2472, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2470, 2472, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISLimitedAmphibiousChassis() {
        MiscType misc = new MiscType();
        misc.name = "Combat Vehicle Chassis Mod [Limited Amphibious]";
        misc.shortName = "Limited Amphibious";
        misc.setInternalName("ISLimitedAmphibiousChassis");
        misc.addLookupName("ISLimitedAmphibious");
        misc.addLookupName("ClanLimitedAmphibiousChassis");
        misc.addLookupName("ClanLimitedAmphibious");
        misc.tonnage = EquipmentType.TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_LIMITED_AMPHIBIOUS, F_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 114);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2470, 2472, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2470, 2472, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISFullyAmphibiousChassis() {
        MiscType misc = new MiscType();
        misc.name = "Combat Vehicle Chassis Mod [Fully Amphibious]";
        misc.shortName = "Fully Amphibious";
        misc.setInternalName("ISFullyAmphibiousChassis");
        misc.addLookupName("ISFullyAmphibious");
        misc.addLookupName("ClanFullyAmphibiousChassis");
        misc.addLookupName("ClanFullyAmphibious");
        misc.tonnage = EquipmentType.TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_FULLY_AMPHIBIOUS, F_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 115);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2470, 2474, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2470, 2474, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISCVDuneBuggyChassis() {
        MiscType misc = new MiscType();
        misc.name = "Combat Vehicle Chassis Mod [Dune Buggy]";
        misc.shortName = "Dune Buggy";
        misc.setInternalName("ISCVDuneBuggyChassis");
        misc.addLookupName("ISCVDuneBuggy");
        misc.addLookupName("ClanCVDuneBuggyChassis");
        misc.addLookupName("ClanCVDuneBuggy");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_DUNE_BUGGY, F_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 115);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2470, 2471, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2470, 2471, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createCVEnvironmentalSealedChassis() {
        MiscType misc = new MiscType();
        misc.name = "Combat Vehicle Chassis Mod [Environmental Sealing]";
        misc.shortName = "Environmental Sealing";
        misc.setInternalName("Environmental Sealed Chassis");
        misc.addLookupName("EnvironmentalSealingChassisMod");
        misc.addLookupName("Vacuum Protection");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.cost = COST_VARIABLE; // Cost accounted as part of unit cost
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_ENVIRONMENTAL_SEALING, F_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 115);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.B)
              .setISAdvancement(DATE_NONE, 2475, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_NONE, 2475, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    // Support Vee Chassis Mods - IO pg 49, TM pg 280
    public static MiscType createAmphibiousChassis() {
        MiscType misc = new MiscType();
        misc.name = "SV Chassis Mod [Amphibious]";
        misc.shortName = "Amphibious";
        misc.setInternalName("AmphibiousChassis");
        misc.addLookupName("AmphibiousChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_AMPHIBIOUS, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.C);
        misc.techAdvancement.setAvailability(AvailabilityValue.C,
              AvailabilityValue.D,
              AvailabilityValue.C,
              AvailabilityValue.C);
        return misc;
    }

    public static MiscType createArmoredChassis() {
        MiscType misc = new MiscType();

        misc.name = "SV Chassis Mod [Armored Chassis]";
        misc.shortName = "Armored Chassis";
        misc.setInternalName("Armored Chassis");
        misc.addLookupName("ArmoredChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_ARMORED_CHASSIS, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.C,
              AvailabilityValue.E,
              AvailabilityValue.D,
              AvailabilityValue.D);
        return misc;
    }

    public static MiscType createBicycleModification() {
        MiscType misc = new MiscType();

        misc.name = "SV Chassis Mod [Bicycle]";
        misc.shortName = "Bicycle";
        misc.setInternalName("BicycleChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_BICYCLE, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.tankSlots = 0;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A);
        return misc;
    }

    public static MiscType createConvertibleModification() {
        MiscType misc = new MiscType();

        misc.name = "SV Chassis Mod [Convertible]";
        misc.shortName = "Convertible";
        misc.setInternalName("ConvertibleChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_CONVERTIBLE, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.tankSlots = 0;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A);
        return misc;
    }

    public static MiscType createISSVDuneBuggyChassis() {
        MiscType misc = new MiscType();
        misc.name = "SV Chassis Mod [Dune Buggy]";
        misc.shortName = "Dune Buggy";
        misc.setInternalName("ISSVDuneBuggyChassis");
        misc.addLookupName("ISSVDuneBuggy");
        misc.addLookupName("ClanSVDuneBuggyChassis");
        misc.addLookupName("ClanSVDuneBuggy");
        misc.addLookupName("DuneBuggyChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_DUNE_BUGGY, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 115);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(2470, 2471, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2470, 2471, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createEnvironmentalSealingChassisMod() {
        MiscType misc = new MiscType();
        misc.name = "Environmental Sealing";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 8;
        misc.tankSlots = 0;
        misc.svSlots = 0;
        misc.cost = COST_VARIABLE;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_ENVIRONMENTAL_SEALING, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.C);
        misc.techAdvancement.setAvailability(AvailabilityValue.B,
              AvailabilityValue.D,
              AvailabilityValue.C,
              AvailabilityValue.C);
        return misc;
    }

    public static MiscType createExternalPowerPickup() {
        MiscType misc = new MiscType();
        misc.name = "External Power Pickup";
        misc.setInternalName("ExternalPowerPickupChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION, F_EXTERNAL_POWER_PICKUP);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 59);
        misc.tankSlots = 0;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(DATE_NONE, DATE_NONE, DATE_PS)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.C);
        return misc;
    }

    public static MiscType createHydroFoilChassisModification() {
        MiscType misc = new MiscType();

        misc.name = "SV Chassis Mod [HydroFoil]";
        misc.shortName = "Hydrofoil";
        misc.setInternalName("HydroFoilChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_HYDROFOIL, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.tankSlots = 0;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.B);
        misc.techAdvancement.setAvailability(AvailabilityValue.C,
              AvailabilityValue.D,
              AvailabilityValue.C,
              AvailabilityValue.C);
        return misc;
    }

    public static MiscType createMonocycleModification() {
        MiscType misc = new MiscType();

        misc.name = "SV Chassis Mod [Monocycle]";
        misc.shortName = "Monocycle";
        misc.setInternalName("MonocycleChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_MONOCYCLE, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.tankSlots = 0;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.B);
        misc.techAdvancement.setAvailability(AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.D);
        return misc;
    }

    public static MiscType createISOffRoadChassis() {
        MiscType misc = new MiscType();
        misc.name = "SV Chassis Mod [Off-Road]";
        misc.shortName = "Off-Road";
        misc.setInternalName("ISOffRoadChassis");
        misc.addLookupName("ISOffRoad");
        misc.addLookupName("ClanOffRoadChassis");
        misc.addLookupName("CLOffRoad");
        misc.addLookupName("OffroadChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = COST_VARIABLE; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_OFF_ROAD, F_CHASSIS_MODIFICATION, F_SUPPORT_TANK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.B);
        misc.techAdvancement.setAvailability(AvailabilityValue.B,
              AvailabilityValue.C,
              AvailabilityValue.B,
              AvailabilityValue.B);
        return misc;
    }

    public static MiscType createOmniChassisMod() {
        MiscType misc = new MiscType();
        misc.name = "SV Chassis Mod [Omni]";
        misc.shortName = "Omni";
        misc.setInternalName("OmniChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_CHASSIS_MODIFICATION, F_SUPPORT_TANK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);

        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3052)
              .setClanAdvancement(2854, 2856, 2864)
              .setClanApproximate(true)
              .setPrototypeFactions(Faction.CCY, Faction.CSF)
              .setProductionFactions(Faction.CCY, Faction.DC)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.D)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createPropChassisModification() {
        MiscType misc = new MiscType();
        misc.name = "SV Chassis Mod [Propeller-Driven]";
        misc.shortName = "Propeller-Driven";
        misc.setInternalName("PropChassisMod");
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.tankSlots = 0;
        misc.flags = misc.flags.andNot(F_FIGHTER_EQUIPMENT).or(F_CHASSIS_MODIFICATION, F_PROP,
              F_SUPPORT_TANK_EQUIPMENT);
        misc.omniFixedOnly = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        // Setting this Pre-Spaceflight
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.B);
        misc.techAdvancement.setAvailability(AvailabilityValue.B,
              AvailabilityValue.C,
              AvailabilityValue.B,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createSnowmobileChassis() {
        MiscType misc = new MiscType();
        misc.name = "SV Chassis Mod [Snowmobile]";
        misc.shortName = "Snowmobile";
        misc.setInternalName("SnowmobileChassis");
        misc.addLookupName("SnowmobileChassisMod");
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_SNOWMOBILE, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        // TODO: implement game rules

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.B);
        misc.techAdvancement.setAvailability(AvailabilityValue.D,
              AvailabilityValue.E,
              AvailabilityValue.D,
              AvailabilityValue.D);
        return misc;
    }

    public static MiscType createSTOLChassisMod() {
        MiscType misc = new MiscType();
        misc.name = "SV Chassis Mod [STOL]";
        misc.shortName = "STOL";
        misc.setInternalName("STOLChassisMod");
        misc.tonnage = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_STOL_CHASSIS, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.tankSlots = 0;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.C);
        misc.techAdvancement.setAvailability(AvailabilityValue.B,
              AvailabilityValue.C,
              AvailabilityValue.B,
              AvailabilityValue.B);
        return misc;
    }

    public static MiscType createSubmersibleChassisMod() {
        MiscType misc = new MiscType();

        misc.name = "SV Chassis Mod [Submersible]";
        misc.shortName = "Submersible";
        misc.setInternalName("SubmersibleChassisMod");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_SUBMERSIBLE, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.tankSlots = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.B);
        misc.techAdvancement.setAvailability(AvailabilityValue.C,
              AvailabilityValue.D,
              AvailabilityValue.C,
              AvailabilityValue.C);
        return misc;
    }

    public static MiscType createTractorModification() {
        MiscType misc = new MiscType();

        misc.name = "SV Chassis Mod [Tractor]";
        misc.shortName = "Tractor";
        misc.setInternalName(misc.name);
        misc.addLookupName("Tractor");
        misc.addLookupName("TractorChassisMod");
        misc.tonnage = 0; // accounted as part of the unit Construction
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_TRACTOR_MODIFICATION, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.tankSlots = 0;
        misc.industrial = true;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A);
        return misc;
    }

    public static MiscType createHitch() {
        MiscType misc = new MiscType();
        misc.name = "Trailer Hitch";
        misc.setInternalName(EquipmentTypeLookup.HITCH);
        misc.tonnage = 0;
        misc.cost = 0;
        misc.criticalSlots = 0; // being errata'd to no slots.
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_HITCH, F_TANK_EQUIPMENT, F_SUPPORT_TANK_EQUIPMENT);
        misc.bv = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 101);

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_PS, DATE_PS, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A);
        return misc;
    }

    public static MiscType createTrailerModification() {
        MiscType misc = new MiscType();

        misc.name = "SV Chassis Mod [Trailer]";
        misc.shortName = "Trailer";
        misc.setInternalName(misc.name);
        misc.addLookupName("Trailer");
        misc.addLookupName("TrailerChassisMod");
        misc.tonnage = 0; // accounted as part of the unit Construction
        misc.criticalSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_TRAILER_MODIFICATION, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.tankSlots = 0;
        misc.industrial = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);

        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A);
        return misc;
    }

    public static MiscType createUltraLightChassisModification() {
        MiscType misc = new MiscType();
        misc.shortName = "Ultra-Light";
        misc.name = "SV Chassis Mod [Ultra-Light]";
        misc.setInternalName("UltraLightChassisMod");
        misc.tankSlots = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION, F_ULTRA_LIGHT);
        misc.omniFixedOnly = true;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        // Setting this Pre-Spaceflight
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.D);
        misc.techAdvancement.setAvailability(AvailabilityValue.C,
              AvailabilityValue.E,
              AvailabilityValue.D,
              AvailabilityValue.D);
        return misc;
    }

    public static MiscType createVSTOLChassisMod() {
        MiscType misc = new MiscType();
        misc.name = "SV Chassis Mod [VSTOL]";
        misc.shortName = "VSTOL";
        misc.setInternalName("VSTOLChassisMod");
        misc.tonnage = 0;
        misc.cost = 0; // Cost accounted as part of unit cost
        misc.flags = misc.flags.or(F_VSTOL_CHASSIS, F_SUPPORT_TANK_EQUIPMENT, F_CHASSIS_MODIFICATION);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 122);
        misc.tankSlots = 0;
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, DATE_NONE, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.C);
        misc.techAdvancement.setAvailability(AvailabilityValue.C,
              AvailabilityValue.D,
              AvailabilityValue.C,
              AvailabilityValue.C);
        return misc;
    }

    // Transport Launching/Recovery Systems - IO pg 49.
    // Will all need to be added once DS/JS/WS editor is created.

    // Transport Bays, Quarters, and Seating
    // Currently captured as part of a transporter but should be expanded into
    // equipment

    // Turrets - IO pg 50
    // TODO Turret Mount for Buildings

    public static MiscType createISShoulderTurret() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "BattleMech Turret (Shoulder)";

        misc.setInternalName("ISShoulderTurret");
        misc.addLookupName("CLShoulderTurret");
        misc.shortName = "Shoulder Turret";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_SHOULDER_TURRET, F_MEK_EQUIPMENT, F_TURRET);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 159);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setAdvancement(2450, 3082, DATE_NONE, DATE_NONE, DATE_NONE)
              .setApproximate(false, true, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    public static MiscType createISHeadTurret() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "BattleMech Turret (Head)";

        misc.setInternalName("ISHeadTurret");
        misc.addLookupName("CLHeadTurret");
        misc.shortName = "Head Turret";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_HEAD_TURRET, F_MEK_EQUIPMENT, F_TURRET);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 159);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setAdvancement(2450, 3082, DATE_NONE, DATE_NONE, DATE_NONE)
              .setApproximate(false, true, false, false, false)
              .setPrototypeFactions(Faction.FS, Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);

        return misc;
    }

    public static MiscType createISQuadTurret() {
        MiscType misc = new MiscType();
        // CHECKSTYLE IGNORE ForbiddenWords FOR 1 LINES
        misc.name = "BattleMech Turret (Quad)";

        misc.setInternalName("ISQuadTurret");
        misc.addLookupName("CLQuadTurret");
        misc.shortName = "Quad Turret";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_QUAD_TURRET, F_MEK_EQUIPMENT, F_TURRET);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TO_AUE, 159),
              rulesRef(SourceBookCode.CORE, 205)
        );
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.E)
              .setAdvancement(2320, 3079, DATE_NONE, DATE_NONE, DATE_NONE)
              .setApproximate(false, true, false, false, false)
              .setStaticTechLevel(SimpleTechLevel.ADVANCED);
        return misc;
    }

    /*
     * //Vehicular Dual Turret - IO pg 50 and TO pg 347/411 We support them but
     * there is no construction data for them.
     */
    public static MiscType createISSponsonTurret() {
        MiscType misc = new MiscType();
        misc.name = "Vehicular Sponson Turret";
        misc.setInternalName(EquipmentTypeLookup.SPONSON_TURRET);
        misc.addLookupName("ISSponsonTurret");
        misc.addLookupName("CLSponsonTurret");
        misc.shortName = "Sponson Turret";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.hittable = false;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_SPONSON_TURRET,
              F_TANK_EQUIPMENT,
              F_SUPPORT_TANK_EQUIPMENT,
              F_HEAVY_EQUIPMENT,
              F_TURRET);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 160);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.D)
              .setAdvancement(DATE_PS, DATE_NONE, 3079, DATE_NONE, DATE_NONE)
              .setApproximate(false, false, true, false, false)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createPintleTurret() {
        MiscType misc = new MiscType();
        misc.name = "Pintle Mount";
        misc.setInternalName(EquipmentTypeLookup.PINTLE_TURRET);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 0;
        misc.tankSlots = 0;
        misc.hittable = false;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_PINTLE_TURRET, F_SUPPORT_TANK_EQUIPMENT, F_TURRET);
        misc.omniFixedOnly = true;
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 234);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    // Start BattleArmor equipment

    public static MiscType createISBALightActiveProbe() {
        MiscType misc = new MiscType();

        misc.name = "Active Probe (Light)";
        misc.setInternalName(Sensor.IS_BA_LIGHT_AP);
        misc.addLookupName("ISBAActiveProbe");
        misc.addLookupName("IS BA Light Active Probe");
        misc.tonnage = 0.25;
        misc.criticalSlots = 2;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_BAP, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 252),
              rulesRef(SourceBookCode.TW, 228)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3050, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createCLBALightActiveProbe() {
        MiscType misc = new MiscType();

        misc.name = "Active Probe (Light)";
        misc.setInternalName(Sensor.CL_BA_LIGHT_AP);
        misc.addLookupName("CLBAActiveProbe");
        misc.addLookupName("Clan BA Light Active Probe");
        misc.tonnage = 0.15;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_BAP)
              .or(F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(Mounted.MODE_ON, Mounted.MODE_OFF);
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 348),
              rulesRef(SourceBookCode.TW, 228)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setClanAdvancement(2898, 2900, 3050, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CSJ)
              .setProductionFactions(Faction.CSJ);
        return misc;
    }

    public static MiscType createBAISAngelECM() {
        MiscType misc = new MiscType();

        // Don't forget, this will eventually count double for ECCM.
        misc.name = "Angel ECM Suite";
        misc.setInternalName("BAISAngelECMSuite");
        misc.addLookupName("BA IS Angel ECM Suite");
        misc.addLookupName("BAISAngelECM");
        misc.addLookupName("ISBAAngelECM");
        misc.tonnage = .25;
        misc.criticalSlots = 3;
        misc.cost = 750000;
        misc.flags = misc.flags.or(F_ECM, F_ANGEL_ECM, F_BA_EQUIPMENT);
        misc.bv = 100;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 91);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3063, DATE_NONE, 3089, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);

        return misc;
    }

    public static MiscType createBACLAngelECM() {
        MiscType misc = new MiscType();

        // Don't forget, this will eventually count double for ECCM.
        misc.name = "Angel ECM Suite";
        misc.setInternalName("BACLAngelECMSuite");
        misc.addLookupName("BA CL Angel ECM Suite");
        misc.addLookupName("BACLAngelECM");
        misc.addLookupName("CLBAAngelECM");
        misc.tonnage = .15;
        misc.criticalSlots = 3;
        misc.cost = 750000;
        misc.flags = misc.flags.or(F_ECM, F_ANGEL_ECM, F_BA_EQUIPMENT);
        misc.bv = 100;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 91);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(3059, DATE_NONE, 3089, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CNC)
              .setProductionFactions(Faction.CNC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createSimpleCamo() {
        MiscType misc = new MiscType();

        misc.name = BattleArmor.CAMO_SYSTEM;
        misc.setInternalName(BattleArmor.CAMO_SYSTEM);
        misc.addLookupName("Simple Camo");
        misc.tonnage = .2;
        misc.criticalSlots = 2;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_STEALTH, F_VISUAL_CAMO, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 253),
              rulesRef(SourceBookCode.TW, 228)
        );
        misc.bv = 0;
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(2790, 2800, 3058, DATE_NONE, DATE_NONE)
              .setISApproximate(true, true, false, false, false)
              .setPrototypeFactions(Faction.CS)
              .setProductionFactions(Faction.CS);
        return misc;
    }

    public static MiscType createBACuttingTorch() {
        MiscType misc = new MiscType();

        misc.name = "Cutting Torch";
        misc.setInternalName("BACuttingTorch");
        misc.tonnage = 0.005;
        misc.criticalSlots = 1;
        misc.cost = 1000;
        misc.flags = misc.flags.or(F_CUTTING_TORCH, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 254);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISSingleHexECM() {
        MiscType misc = new MiscType();

        misc.name = BattleArmor.SINGLE_HEX_ECM;
        misc.setInternalName("IS BA ECM");
        misc.addLookupName("ECM Suite (Light)");
        misc.addLookupName("ISBAECM");
        misc.addLookupName("IS" + BattleArmor.SINGLE_HEX_ECM);
        misc.tonnage = .1;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_ECM, F_SINGLE_HEX_ECM, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 254),
              rulesRef(SourceBookCode.TW, 228)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(2718, 2720, 3060, 2766, 3057)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setReintroductionFactions(Faction.FW, Faction.WB);
        return misc;
    }

    public static MiscType createCLSingleHexECM() {
        MiscType misc = new MiscType();

        misc.name = BattleArmor.SINGLE_HEX_ECM;
        misc.setInternalName("CL BA ECM");
        misc.addLookupName("CLBAECM");
        misc.addLookupName("CL" + BattleArmor.SINGLE_HEX_ECM);
        misc.tonnage = .075;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_ECM, F_SINGLE_HEX_ECM, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.setModes(MODE_ECM, Mounted.MODE_OFF);
        // Every mode switch here is declared now and takes effect in the End Phase, deactivation
        // included; that is what setInstantModeSwitch(false) does.
        misc.setInstantModeSwitch(false);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 254),
              rulesRef(SourceBookCode.TW, 228)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(2718, 2720, 3060, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISBAExtendedLifeSupport() {
        // TODO: add game rules for this
        MiscType misc = new MiscType();

        misc.name = "Extended Life Support";
        misc.setInternalName("BAExtendedLifeSupport");
        misc.addLookupName("CLBAExtendedLifeSupport");
        misc.addLookupName("ISBAExtendedLifeSupport");
        misc.cost = 10000;
        misc.tonnage = 0.025;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_EXTENDED_LIFE_SUPPORT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 254);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2712, 2715, 2720, DATE_NONE, DATE_NONE)
              .setISApproximate(true, true, false, false, false)
              .setClanAdvancement(2712, 2715, 2720, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, true, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createISBAFuelTank() {
        MiscType misc = new MiscType();

        misc.name = "Fuel Tank";
        misc.setInternalName("ISBAFuelTank");
        misc.addLookupName("CLBAFuelTank");
        misc.tonnage = 0.05;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 500;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 255);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(2740, 2744, 3053, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2740, 2744, 3053, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    // Harjel - IO pg 51 - The Tech Progression captured as part of
    // BattleArmor.java

    public static MiscType createISBAHeatSensor() {
        MiscType misc = new MiscType();
        misc.name = "Heat Sensor";
        misc.setInternalName("ISBAHeatSensor");
        misc.addLookupName("CLBAHeatSensor");
        misc.cost = 15000;
        misc.tonnage = 0.020;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_HEAT_SENSOR)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 256);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3050, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2879, 2880, 3050, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.CBS)
              .setProductionFactions(Faction.CBS);
        return misc;
    }

    public static MiscType createISImprovedSensors() {
        MiscType misc = new MiscType();

        misc.name = "Improved Sensors";
        misc.setInternalName(Sensor.IS_IMPROVED);
        misc.addLookupName("IS BA Improved Sensors");
        misc.addLookupName("ISBAImprovedSensors");
        misc.tonnage = 0.065;
        misc.criticalSlots = 1;
        misc.cost = 35000;
        misc.flags = misc.flags.or(F_BAP, F_BA_EQUIPMENT).andNot(F_MEK_EQUIPMENT).andNot(F_TANK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 257),
              rulesRef(SourceBookCode.TW, 228)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3051, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createCLImprovedSensors() {
        MiscType misc = new MiscType();

        misc.name = "Improved Sensors";
        misc.setInternalName(Sensor.CL_IMPROVED);
        misc.addLookupName("Clan BA Improved Sensors");
        misc.addLookupName("CLBAImprovedSensors");
        misc.tonnage = 0.045;
        misc.criticalSlots = 1;
        misc.cost = 200000;
        misc.flags = misc.flags.or(F_BAP, F_BA_EQUIPMENT).andNot(F_MEK_EQUIPMENT).andNot(F_TANK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 257),
              rulesRef(SourceBookCode.TW, 228)
        );
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
              .setClanAdvancement(2887, 2890, 3051, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, true, false, false, false)
              .setPrototypeFactions(Faction.CBS)
              .setProductionFactions(Faction.CBS);
        return misc;
    }

    public static MiscType createBALaserMicrophone() {
        MiscType misc = new MiscType();

        misc.name = "Laser Microphone";
        misc.setInternalName("BALaserMicrophone");
        misc.tonnage = 0.005;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 750;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 258);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.F, AvailabilityValue.F)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createParafoil() {
        MiscType misc = new MiscType();

        misc.name = "Parafoil";
        misc.setInternalName(EquipmentTypeLookup.BA_PARAFOIL);
        misc.tonnage = .035;
        misc.criticalSlots = 1;
        misc.hittable = false;
        misc.cost = 3000;
        misc.flags = misc.flags.or(F_PARAFOIL, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 266);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createBAPowerPack() {
        MiscType misc = new MiscType();

        misc.name = "Power Pack";
        misc.setInternalName("BAPowerpack");
        misc.tonnage = .025;
        misc.criticalSlots = 1;
        misc.cost = 1000;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 268);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.C, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_PS, DATE_PS, DATE_PS, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createISBARemoteSensorDispenser() {
        MiscType misc = new MiscType();

        misc.name = "Remote Sensors/Dispenser";
        misc.setInternalName("ISBARemoteSensorDispenser");
        misc.addLookupName("IS BA Remote Sensor Dispenser");
        misc.addLookupName("CLBARemoteSensorDispenser");
        misc.addLookupName("Clan BA Remote Sensor Dispenser");
        misc.tonnage = 0.04;
        misc.criticalSlots = 1;
        misc.cost = 7500;
        misc.hittable = true;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_SENSOR_DISPENSER)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 268);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(2700, 3050, DATE_NONE, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2700, 3050, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.FS);
        return misc;
    }

    public static MiscType createBASearchlight() {
        MiscType misc = new MiscType();

        misc.name = "Searchlight [BA]";
        misc.setInternalName("BASearchlight");
        misc.shortName = "Searchlight";
        misc.tonnage = 0.005;
        misc.criticalSlots = 1;
        misc.tankSlots = 0;
        misc.flags = misc.flags.or(F_BA_SEARCHLIGHT, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 500;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 269);
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_PS, DATE_PS, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.A);
        misc.techAdvancement.setAvailability(AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A,
              AvailabilityValue.A);
        return misc;
    }

    public static MiscType createBAShotgunMicrophone() {
        MiscType misc = new MiscType();

        misc.name = "Shotgun Microphone";
        misc.setInternalName("BAShotgunMicrophone");
        misc.tonnage = 0.005;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 750;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 258);
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_PS, DATE_PS, DATE_PS);
        misc.techAdvancement.setTechRating(TechRating.C);
        misc.techAdvancement.setAvailability(AvailabilityValue.E,
              AvailabilityValue.E,
              AvailabilityValue.F,
              AvailabilityValue.F);
        return misc;
    }

    public static MiscType createISBASpaceOperationsAdaptation() {
        MiscType misc = new MiscType();

        misc.name = "Space Operations Adaptation";
        misc.setInternalName("ISBASpaceOperationsAdaptation");
        misc.addLookupName("CLBASpaceOperationsAdaptation");
        misc.tonnage = 0.1;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_SPACE_ADAPTATION, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 269);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, 3011, 3015, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2890, 2895, 3015, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CSR)
              .setProductionFactions(Faction.CSR, Faction.TC);
        return misc;
    }

    // BA Manipulators

    public static MiscType createBAArmoredGlove() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulators [Armored Gloves]";
        misc.setInternalName("BAArmoredGlove"); // This value MUST match the
        // name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Armored Glove";
        misc.tonnage = 0.0;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_ARMORED_GLOVE, F_AP_MOUNT, F_BA_MANIPULATOR);
        misc.bv = 0;
        misc.cost = 2500;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 259);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false);
        return misc;
    }

    public static MiscType createBABasicManipulator() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulators [Manipulator (Basic)]";
        misc.setInternalName("BABasicManipulator"); // This value MUST match the
        // name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Basic Manipulator";
        misc.tonnage = 0.0;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BA_MANIPULATOR, F_BASIC_MANIPULATOR);
        misc.bv = 0;
        misc.cost = 5000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 259);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.D, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_ES, 2110, 2120, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, true, false, false)
              .setClanAdvancement(DATE_ES, 2110, 2120, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, true, false, false)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createBABattleClaw() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulators [Battle Claw]";
        misc.setInternalName("BABattleClaw"); // This value MUST match the name
        // in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Battle Claw";
        misc.tonnage = 0.015;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BATTLE_CLAW, F_BA_MANIPULATOR);
        misc.bv = 0;
        misc.cost = 10000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 259);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3050, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2865, 2868, 3050, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CWF)
              .setProductionFactions(Faction.CWF);
        return misc;
    }

    public static MiscType createBAHeavyBattleClaw() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulators [Heavy Battle Claw]";
        misc.setInternalName("BAHeavyBattleClaw"); // This value MUST match the
        // name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Heavy Battle Claw";
        misc.tonnage = 0.020;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BATTLE_CLAW, F_BA_MANIPULATOR);
        misc.bv = 0;
        misc.cost = 25000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 259);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3050, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2865, 2868, 3050, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CWF)
              .setProductionFactions(Faction.CWF);
        return misc;
    }

    public static MiscType createBACargoLifter() {
        MiscType misc = new MiscType();
        misc.name = "BA Manipulators [Cargo Lifter]";
        misc.setInternalName(EquipmentTypeLookup.BA_MANIPULATOR_CARGO_LIFTER); // This value MUST match the name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Cargo Lifter";
        // Note: The size value for BA Cargo Lifters is the tonnage they can lift; the
        // smallest relevant size is 0.5
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_CARGO_LIFTER, F_BA_MANIPULATOR, F_VARIABLE_SIZE);
        misc.bv = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 259);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(DATE_ES, 2110, 2120, DATE_NONE, DATE_NONE)
              .setISApproximate(false, true, true, false, false)
              .setClanAdvancement(DATE_ES, 2110, 2120, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, true, true, false, false)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createBAIndustrialDrill() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulators [Industrial Drill]";
        misc.setInternalName("BAIndustrialDrill");
        misc.shortName = "Industrial Drill";
        misc.tonnage = 0.030;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BA_MANIPULATOR);
        misc.bv = 0;
        misc.cost = 2500;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 259);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.C)
              .setISAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, DATE_ES, DATE_ES, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setProductionFactions(Faction.TA);
        return misc;
    }

    public static MiscType createBASalvageArm() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulators [Salvage Arm]";
        misc.setInternalName("BASalvageArm");
        misc.shortName = "Salvage Arm";
        misc.tonnage = 0.030;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BA_MANIPULATOR);
        misc.bv = 0;
        misc.cost = 50000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 259);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(2410, 2415, 2420, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(2410, 2415, 2420, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH);
        return misc;
    }

    public static MiscType createBABattleClawMagnets() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulator Adaptation [Magnetic Battle Claw]";
        misc.shortName = "Magnetic Claws";
        misc.setInternalName("BABattleClawMagnets"); // This value MUST match
        // the name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Magnetic Battle Claw";
        misc.tonnage = 0.035;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_MAGNET_CLAW, F_BA_EQUIPMENT, F_BATTLE_CLAW, F_BA_MANIPULATOR);
        misc.bv = 1.5;
        misc.cost = 12500;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 260);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3053, 3055, 3058, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(DATE_NONE, DATE_NONE, 3058, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS, Faction.LC)
              .setProductionFactions(Faction.FS, Faction.LC);
        return misc;
    }

    public static MiscType createBAHeavyBattleClawMagnet() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulator Adaptation [Heavy Magnetic Battle Claw]";
        misc.setInternalName("BAHeavyBattleClawMagnets"); // This value MUST
        // match the name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Heavy Magnetic Battle Claw";
        misc.addLookupName("Heavy Battle Claw (w/ Magnets)");
        misc.tonnage = 0.040;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_MAGNET_CLAW, F_BA_EQUIPMENT, F_BATTLE_CLAW, F_BA_MANIPULATOR);
        misc.bv = 1.5;
        misc.cost = 31250;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 260);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3053, 3055, 3058, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(DATE_NONE, DATE_NONE, 3058, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS, Faction.LC)
              .setProductionFactions(Faction.FS, Faction.LC);
        return misc;
    }

    public static MiscType createBABasicManipulatorMineClearance() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulator Adaptation [Mine Clearance Equipment]";
        misc.setInternalName("BABasicManipulatorMineClearance"); // This value
        // MUST match
        // the name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Mine Clearance Equipment";
        misc.tonnage = 0.015;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT,
              F_TOOLS,
              F_BASIC_MANIPULATOR,
              F_BA_MANIPULATOR,
              MiscTypeFlag.S_MINESWEEPER);
        misc.bv = 0;
        misc.cost = 7500;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 260);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E)
              .setISAdvancement(3055, 3057, 3060, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(DATE_NONE, DATE_NONE, 3063, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.CC)
              .setProductionFactions(Faction.CC);
        return misc;
    }

    public static MiscType createBABattleClawVibro() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulator Adaptation [Vibro-Claw]";
        misc.setInternalName("BABattleClawVibro"); // This value MUST match the
        // name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.shortName = "Vibro-Claw";
        misc.tonnage = 0.050;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_VIBROCLAW, F_BA_EQUIPMENT, F_BATTLE_CLAW, F_BA_MANIPULATOR);
        misc.bv = 1;
        misc.cost = 15000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 260);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3053, 3054, 3058, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(DATE_NONE, DATE_NONE, 3062, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC);
        return misc;
    }

    public static MiscType createBAHeavyBattleClawVibro() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulator Adaptation [Heavy Vibro-Claw]";
        misc.setInternalName("BAHeavyBattleClawVibro"); // This value MUST match
        // the name in
        // BattleArmor.MANIPULATOR_TYPE_STRINGS
        misc.addLookupName("Heavy Battle Claw (w/ Vibro-Claws)");
        misc.shortName = "Heavy Vibro-Claw";
        misc.tonnage = 0.060;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_VIBROCLAW, F_BA_EQUIPMENT, F_BATTLE_CLAW, F_BA_MANIPULATOR);
        misc.bv = 1;
        misc.cost = 30000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 260);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3053, 3054, 3058, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(DATE_NONE, DATE_NONE, 3062, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC);
        return misc;
    }

    public static MiscType createBAModularEquipmentAdaptor() {
        MiscType misc = new MiscType();

        misc.name = "BA Manipulator Adaptation [Modular Equipment Adaptor]";
        misc.setInternalName(EquipmentTypeLookup.BA_MODULAR_EQUIPMENT_ADAPTOR);
        misc.shortName = "Modular Equipment Adaptor";
        misc.tonnage = 0.01;
        misc.criticalSlots = 2;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BA_MEA);
        misc.bv = 0;
        misc.cost = 10000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 260);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3052, 3058, 3060, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setClanAdvancement(DATE_NONE, DATE_NONE, 3061, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC);
        return misc;
    }

    public static MiscType createBAJumpJet() {
        MiscType misc = new MiscType();

        misc.name = "Jump Jet [BA]";
        misc.setInternalName(EquipmentTypeLookup.BA_JUMP_JET);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_JUMP_JET, F_BA_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 257);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.C)
              .setAdvancement(DATE_ES, DATE_ES, DATE_ES);
        return misc;
    }

    public static MiscType createBAVTOLEquipment() {
        MiscType misc = new MiscType();

        misc.name = "VTOL [BA]";
        misc.setInternalName(EquipmentTypeLookup.BA_VTOL);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BA_VTOL);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 271);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(3052, 3060, 3066)
              .setClanApproximate(true, false, false)
              .setPrototypeFactions(Faction.CCC)
              .setProductionFactions(Faction.CCC);
        return misc;
    }

    public static MiscType createBAUMU() {
        MiscType misc = new MiscType();

        misc.name = "UMU [BA]";
        misc.setInternalName(EquipmentTypeLookup.BA_UMU);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 0;
        misc.flags = misc.flags.or(F_UMU, F_BA_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 270);
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setClanAdvancement(2840, 3059, 3065)
              .setClanApproximate(true, false, false)
              .setPrototypeFactions(Faction.CGS)
              .setProductionFactions(Faction.CGS)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createISBAJumpBooster() {
        MiscType misc = new MiscType();

        misc.name = "Jump Booster [BA]";
        misc.setInternalName(EquipmentTypeLookup.BA_JUMP_BOOSTER);
        misc.addLookupName("ISBAJumpBooster");
        misc.addLookupName("CLBAJumpBooster");
        misc.shortName = "Jump Booster";
        misc.tonnage = 0.125;
        misc.criticalSlots = 2;
        misc.cost = 75000;
        misc.flags = misc.flags.or(F_JUMP_BOOSTER, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 257);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3050, 3051, 3061, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, true, false, false)
              .setClanAdvancement(DATE_NONE, DATE_NONE, 3062, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.FS, Faction.LC)
              .setProductionFactions(Faction.MERC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createBAMagneticClamp() {
        MiscType misc = new MiscType();

        misc.name = "Magnetic Clamps [BA]";
        misc.setInternalName(EquipmentTypeLookup.BA_MAGNETIC_CLAMP);
        misc.addLookupName("Magnetic Clamp");
        misc.shortName = "Magnetic Clamps";
        misc.tonnage = .030;
        misc.criticalSlots = 2;
        misc.cost = 2500;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_MAGNETIC_CLAMP, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        String[] saModes = { "On", "Off" };
        misc.setModes(saModes);
        misc.setInstantModeSwitch(true);
        misc.bv = 1;
        misc.rulesRefs = rulesRefs(
              rulesRef(SourceBookCode.TM, 259),
              rulesRef(SourceBookCode.TW, 228)
        );
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
              .setISAdvancement(3057, 3062, 3067, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CC)
              .setProductionFactions(Faction.CC);
        return misc;
    }

    public static MiscType createISBAMechanicalJumpBooster() {
        MiscType misc = new MiscType();
        misc.name = "Mechanical Jump Booster [BA]";
        misc.setInternalName(EquipmentTypeLookup.BA_MECHANICAL_JUMP_BOOSTER);
        misc.addLookupName("ISMechanicalJumpBooster");
        misc.addLookupName("CLMechanicalJumpBooster");
        misc.shortName = "Mechanical Jump Booster";
        misc.tonnage = TONNAGE_VARIABLE;
        misc.cost = COST_VARIABLE;
        misc.flags = misc.flags.or(F_MECHANICAL_JUMP_BOOSTER, F_BA_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 99);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(DATE_NONE, 3070, 3084, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setClanAdvancement(DATE_NONE, 3070, 3084, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.LC)
              .setProductionFactions(Faction.LC)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createCLBAMyomerBooster() {
        MiscType misc = new MiscType();

        misc.name = "BA Myomer Booster";
        misc.setInternalName(EquipmentTypeLookup.BA_MYOMER_BOOSTER);
        misc.addLookupName("CLBAMB");
        misc.addLookupName("BAMyomerBooster");
        misc.tonnage = 0.250 / 3;
        misc.criticalSlots = 3;
        misc.spreadable = true;
        misc.cost = COST_VARIABLE;
        misc.bv = 0;
        misc.flags = misc.flags.or(F_MASC, F_BA_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 99);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.CLAN)
              .setTechRating(TechRating.F)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setClanAdvancement(DATE_NONE, 3072, 3085, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setPrototypeFactions(Faction.CIH)
              .setProductionFactions(Faction.CIH)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);

        return misc;
    }

    public static MiscType createBAPartialWing() {
        MiscType misc = new MiscType();

        misc.name = "Partial Wing [BA]";
        misc.setInternalName(EquipmentTypeLookup.BA_PARTIAL_WING);
        misc.tonnage = 0.2;
        misc.criticalSlots = 1;
        misc.cost = 50000;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_PARTIAL_WING);
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 266);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3051, 3053, 3059, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.DC)
              .setProductionFactions(Faction.DC);
        return misc;
    }

    public static MiscType createISBADropChuteStd() {
        MiscType misc = new MiscType();
        // TODO: game rules
        misc.name = "BattleArmor DropChute (Standard)";
        misc.setInternalName("ISBADropChuteStd");
        misc.tonnage = 0.2;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BADC)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 1000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3051, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2874, 2875, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CHH)
              .setProductionFactions(Faction.CHH);
        return misc;
    }

    public static MiscType createISBADropChuteCamo() {
        MiscType misc = new MiscType();
        // TODO: game rules
        misc.name = "BattleArmor DropChute(Camouflage)";
        misc.setInternalName("ISBADropChuteCamo");
        misc.tonnage = 0.2;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BADC)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 3000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.C, AvailabilityValue.C)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3051, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2874, 2875, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CHH)
              .setProductionFactions(Faction.CHH);
        return misc;
    }

    public static MiscType createISBADropChuteStealth() {
        MiscType misc = new MiscType();
        // TODO: game rules
        misc.name = "BattleArmor DropChute(Stealth)";
        misc.setInternalName("ISBADropChuteStealth");
        misc.tonnage = 0.2;
        misc.criticalSlots = 0;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BADC)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 1000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3054, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2878, 2880, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CHH)
              .setProductionFactions(Faction.CHH);
        return misc;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public static MiscType createISBADropChuteReuse() {
        MiscType misc = new MiscType();
        // TODO: game rules
        misc.name = "BattleArmor DropChute(Reusable)";
        misc.setInternalName("ISBADropChuteReuse");
        misc.tonnage = 0.225;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_BADC, F_REUSABLE)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = COST_VARIABLE;
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 161);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.B, AvailabilityValue.B)
              .setISAdvancement(DATE_NONE, DATE_NONE, 3053, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(2874, 2876, DATE_NONE, DATE_NONE, DATE_NONE)
              .setClanApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CHH)
              .setProductionFactions(Faction.CHH);
        return misc;
    }

    // TODO - IO pg 52 - VTOL Equipment and UMU for BA should be equipment

    // Battle Armor Weapons - Most are in their own package but a couple are
    // equipment based.

    public static MiscType createBAAPMount() {
        MiscType misc = new MiscType();

        misc.name = "Anti-Personnel Weapon Mount";
        misc.setInternalName(EquipmentTypeLookup.BA_APM);
        misc.tonnage = 0.005;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_AP_MOUNT);
        misc.bv = 0;
        misc.cost = 500;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 271);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setStaticTechLevel(SimpleTechLevel.STANDARD)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_ES, DATE_ES, 3050, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, 2868, 2870, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setProductionFactions(Faction.CWF);

        return misc;
    }

    public static MiscType createBAModularWeaponMount() {
        MiscType misc = new MiscType();

        misc.name = "Standard Modular Weapon Mount";
        misc.shortName = "Modular Weapon Mount";
        misc.setInternalName("BAModularWeaponMount");
        misc.addLookupName("BAMWMount");
        misc.tonnage = 0.01;
        misc.criticalSlots = 1;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_MODULAR_WEAPON_MOUNT);
        misc.bv = 0;
        misc.cost = 1000;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 271);
        // I couldn't find this information anywhere so I just copied it from the AP weapon mount
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setStaticTechLevel(SimpleTechLevel.STANDARD)
              .setTechRating(TechRating.A)
              .setAvailability(AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setISAdvancement(DATE_ES, DATE_ES, 3050, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, false, false, false)
              .setClanAdvancement(DATE_ES, 2868, 2870, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, false, false, false)
              .setProductionFactions(Faction.CWF);

        return misc;
    }

    // TODO - IO pg 52 - Battle Armor Detachable Missile Pack should really be a piece of equipment.

    public static MiscType createISDetachableWeaponPack() {
        MiscType misc = new MiscType();

        misc.name = "Detachable Weapon Pack";
        misc.setInternalName(EquipmentTypeLookup.BA_DWP);
        misc.addLookupName("CLDetachableWeaponPack");
        misc.shortName = "DWP";
        misc.criticalSlots = 1;
        misc.cost = 18000;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_DETACHABLE_WEAPON_PACK);
        misc.rulesRefs = rulesRefs(SourceBookCode.TO_AUE, 99);
        // Tech Progression tweaked to combine IntOps with TRO Prototypes/3145 NTNU RS
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.D)
              .setISAdvancement(DATE_NONE, 3073, 3080, DATE_NONE, DATE_NONE)
              .setISApproximate(false, false, true, false, false)
              .setClanAdvancement(DATE_NONE, 3072, 3080, DATE_NONE, DATE_NONE)
              .setClanApproximate(false, false, true, false, false)
              .setPrototypeFactions(Faction.CHH)
              .setProductionFactions(Faction.CHH)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    // TODO - IO pg 52 - Squad Support Weapon Mod (SSW) should be a piece of equipment

    public static MiscType createISBAMineDispenser() {
        MiscType misc = new MiscType();

        misc.name = "Mine Dispenser";
        misc.setInternalName("ISBAMineDispenser");
        misc.cost = 20000;
        misc.tonnage = 0.05;
        misc.criticalSlots = 2;
        misc.flags = misc.flags.or(F_BA_EQUIPMENT, F_VEHICLE_MINE_DISPENSER)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 8; // because it includes 2 mines
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 260);
        misc.techAdvancement.setTechBase(TechBase.IS)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E)
              .setISAdvancement(3057, 3062, 3068, DATE_NONE, DATE_NONE)
              .setISApproximate(true, false, false, false, false)
              .setPrototypeFactions(Faction.CC)
              .setProductionFactions(Faction.CC);
        return misc;
    }

    public static MiscType createBAMissionEquipStorage() {
        MiscType misc = new MiscType();
        // Not Covered in IO so using the old stats from TO.
        misc.name = "Mission Equipment Storage";
        misc.setInternalName(EquipmentTypeLookup.BA_MISSION_EQUIPMENT);
        misc.addLookupName("Mission Equipment Storage (20 kg)");
        misc.addLookupName("Mission Equipment Storage (5kg)");
        misc.addLookupName("Mission Equipment Storage (200 kg)");
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_VARIABLE_SIZE, F_BA_EQUIPMENT, F_BA_MISSION_EQUIPMENT)
              .andNot(F_MEK_EQUIPMENT)
              .andNot(F_TANK_EQUIPMENT)
              .andNot(F_FIGHTER_EQUIPMENT);
        misc.bv = 0;
        misc.cost = 0;
        misc.rulesRefs = rulesRefs(SourceBookCode.TM, 262);
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(DATE_NONE, DATE_NONE, 2720)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C, AvailabilityValue.C);
        return misc;
    }

    /*
     * // TODO Warrior Augmentations - IO pg 58. A lot of these are already in game
     * as SPA's. Should be reviewed and determine if they need a piece of equipment.
     * In infantry weapons are Prosthetic limbs with weapons as equipment.
     */

    // TODO Stuff below is largely Infantry Equipment that should be reviewed at
    // some point.

    public static MiscType createDemolitionCharge() {
        MiscType misc = new MiscType();

        misc.name = "Demolition Charge";
        misc.setInternalName(EquipmentTypeLookup.DEMOLITION_CHARGE);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_TOOLS, F_BA_EQUIPMENT, MiscTypeFlag.S_DEMOLITION_CHARGE);
        misc.toHitModifier = 1;
        misc.bv = 0;
        misc.industrial = true;
        // Assuming this is a BA Carried Charge, So dates set for Nighthawk use.

        misc.techAdvancement.setTechBase(TechBase.IS);
        misc.techAdvancement.setISAdvancement(DATE_NONE, 2720, DATE_NONE);
        misc.techAdvancement.setTechRating(TechRating.D);
        misc.techAdvancement.setAvailability(AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createVibroShovel() {
        MiscType misc = new MiscType();

        misc.name = "Vibro-Shovel";
        misc.setInternalName(EquipmentTypeLookup.VIBRO_SHOVEL);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_TOOLS, F_BA_EQUIPMENT, F_TRENCH_CAPABLE, MiscTypeFlag.S_VIBRO_SHOVEL);
        misc.toHitModifier = 1;
        misc.bv = 0;
        misc.industrial = true;
        // Since this is BA Equipment I'm setting the date for Nighthawk use.

        misc.techAdvancement.setTechBase(TechBase.IS);
        misc.techAdvancement.setISAdvancement(DATE_NONE, 2720, DATE_NONE);
        misc.techAdvancement.setTechRating(TechRating.D);
        misc.techAdvancement.setAvailability(AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createBridgeKit() {
        MiscType misc = new MiscType();
        // TODO this is the equipment that bridging engineers use.
        // Likely needs to be split into a BA version and and Infantry version.
        misc.name = "Infantry Bridge Kit";
        misc.setInternalName(EquipmentTypeLookup.INFANTRY_BRIDGE_KIT);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_TOOLS, F_BA_EQUIPMENT, MiscTypeFlag.S_BRIDGE_KIT);
        misc.toHitModifier = 1;
        misc.bv = 0;
        misc.industrial = true;
        // Going to assume this is something with building Bridges
        // Also the equipment used by infantry bridge builders.
        misc.techAdvancement.setTechBase(TechBase.ALL);
        misc.techAdvancement.setAdvancement(DATE_NONE, 2720, DATE_NONE);
        misc.techAdvancement.setTechRating(TechRating.D);
        misc.techAdvancement.setAvailability(AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createHeavyArmor() {
        MiscType misc = new MiscType();

        misc.name = "Heavy Armor";
        misc.setInternalName(misc.name);
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.cost = 100000;
        misc.flags = misc.flags.or(F_TOOLS, MiscTypeFlag.S_HEAVY_ARMOR);
        misc.bv = 15;
        // Left over from older Infantry rules.

        misc.techAdvancement.setTechBase(TechBase.IS);
        misc.techAdvancement.setStaticTechLevel(SimpleTechLevel.UNOFFICIAL);
        misc.techAdvancement.setISAdvancement(DATE_NONE, 2100, DATE_NONE);
        misc.techAdvancement.setTechRating(TechRating.D);
        misc.techAdvancement.setAvailability(AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createLightMinesweeper() {
        MiscType misc = new MiscType();

        misc.name = "Light Minesweeper";
        // TODO this is the equipment that bridging engineers use.
        // Likely needs to be split into a BA version and and Infantry version.
        misc.setInternalName("Light Minesweeper");
        misc.tonnage = 0;
        misc.criticalSlots = 0;
        misc.hittable = false;
        misc.flags = misc.flags.or(F_TOOLS, F_BA_EQUIPMENT, MiscTypeFlag.S_MINESWEEPER);
        misc.toHitModifier = 1;
        misc.bv = 0;
        // Since this is BA Equipment I'm setting the date for Nighthawk use.

        misc.techAdvancement.setTechBase(TechBase.IS);
        misc.techAdvancement.setStaticTechLevel(SimpleTechLevel.UNOFFICIAL);
        misc.techAdvancement.setISAdvancement(DATE_NONE, 2720, DATE_NONE);
        misc.techAdvancement.setTechRating(TechRating.D);
        misc.techAdvancement.setAvailability(AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.D,
              AvailabilityValue.X);
        return misc;
    }

    public static MiscType createLAMBombBay() {
        MiscType misc = new MiscType();
        misc.name = "Bomb Bay";
        misc.setInternalName(EquipmentTypeLookup.LAM_BOMB_BAY);
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.flags = misc.flags.or(F_BOMB_BAY, F_MEK_EQUIPMENT);
        misc.explosive = true;
        misc.cost = 5000;
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 104);
        // IO, p.220/221 (LAMs can be constructed in all later eras so Bomb Bays must
        // not go extinct)
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setISAdvancement(2680, 2684)
              .setClanAdvancement(DATE_NONE, 2684)
              .setPrototypeFactions(Faction.TH)
              .setProductionFactions(Faction.TH)
              .setTechRating(TechRating.D)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.E, AvailabilityValue.E, AvailabilityValue.E)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    public static MiscType createLAMAdditionalFuel() {
        MiscType misc = new MiscType();
        misc.name = "Fuel Tank";
        misc.setInternalName(EquipmentTypeLookup.LAM_FUEL_TANK);
        misc.tonnage = 1;
        misc.criticalSlots = 1;
        misc.cost = 200;
        misc.flags = misc.flags.or(F_MEK_EQUIPMENT, F_LAM_FUEL_TANK);
        misc.explosive = true; // Assumed. Game effects not implemented. Might follow rules for Bomb Bay Fuel,
        // IO p.111
        misc.rulesRefs = rulesRefs(SourceBookCode.IO_AE, 108);
        // IO, p.220/221
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(DATE_ES, DATE_ES)
              .setTechRating(TechRating.B)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.A, AvailabilityValue.A, AvailabilityValue.A)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
        return misc;
    }

    private static MiscType createRamPlate() {
        MiscType misc = new MiscType();
        misc.name = "Ram Plate";
        misc.setInternalName(misc.name);
        misc.tonnage = TONNAGE_VARIABLE;
        misc.criticalSlots = 3;
        misc.cost = COST_VARIABLE;
        misc.bv = BV_VARIABLE;
        misc.spreadable = true;
        misc.flags = misc.flags.or(F_RAM_PLATE, F_MEK_EQUIPMENT);
        misc.rulesRefs = rulesRefs(SourceBookCode.OTP_HC, 30);

        // Not yet published
        misc.techAdvancement.setTechBase(TechBase.ALL)
              .setAdvancement(2600, DATE_NONE, DATE_NONE, 2781, 3130)
              .setTechRating(TechRating.E)
              .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.X, AvailabilityValue.F)
              .setStaticTechLevel(SimpleTechLevel.EXPERIMENTAL);
        return misc;
    }

    /*
     * //TODO The following Primitive or Prototype equipment needs to be added at
     * some point Primitive Prototype K-F Boom DropShip Docking Collar (pre-Boom)
     * DropShip Docking Collar (post-Boom) DropShuttle Bays Space Station K-F
     * Adapter
     */

    @Override
    public String toString() {
        return "[Misc] " + internalName;
    }

    @Override
    public boolean isC3Equipment() {
        return hasFlag(MiscTypeFlag.ANY_C3);
    }

    @Override
    protected String getYamlTypeName() {
        return "misc";
    }

    @Override
    protected void addFlags(Map<String, Object> data) {
        String[] flagStrings = getFlags().getSetFlagNamesAsArray(MiscTypeFlag.class);
        if (flagStrings.length > 0) {
            data.put("flags", flagStrings);
        }
    }

    @Override
    public Map<String, Object> getYamlData() {
        Map<String, Object> data = super.getYamlData();
        Map<String, Object> miscDetails = new java.util.LinkedHashMap<>();

        if (damageDivisor != 1.0) {
            miscDetails.put("damageDivisor", damageDivisor);
        }
        if (baseDamageAbsorptionRate != 0) {
            miscDetails.put("baseDamageAbsorptionRate", baseDamageAbsorptionRate);
        }
        if (baseDamageCapacity != 0) {
            miscDetails.put("baseDamageCapacity", baseDamageCapacity);
        }
        if (industrial) {
            miscDetails.put("industrial", true);
        }

        if (!miscDetails.isEmpty()) {
            data.put("misc", miscDetails);
        }
        return data;
    }

    @Override
    public boolean relevantToTargetingComputer() {
        return hasFlag(F_RISC_LASER_PULSE_MODULE);
    }

    /**
     * @return The total weight of all equipment that is counted into the weight of a targeting computer, TM p.238.
     */
    private double targetingComputerRelevantEquipmentWeight(Entity entity) {
        return entity.getEquipment().stream()
              .filter(Mounted::relevantToTargetingComputer)
              .mapToDouble(Mounted::getTonnage)
              .sum();
    }
}
