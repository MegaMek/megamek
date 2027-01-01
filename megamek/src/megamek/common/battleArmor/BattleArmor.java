/*
  Copyright (C) 2002-2004 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2003-2026 The MegaMek Team. All Rights Reserved.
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

package megamek.common.battleArmor;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Vector;

import megamek.client.ui.clientGUI.calculationReport.CalculationReport;
import megamek.client.ui.clientGUI.calculationReport.DummyCalculationReport;
import megamek.common.*;
import megamek.common.TechAdvancement.AdvancementPhase;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.cost.BattleArmorCostCalculator;
import megamek.common.enums.AimingMode;
import megamek.common.enums.AvailabilityValue;
import megamek.common.enums.Faction;
import megamek.common.enums.TechBase;
import megamek.common.enums.TechRating;
import megamek.common.equipment.*;
import megamek.common.exceptions.LocationFullException;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.planetaryConditions.Atmosphere;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.planetaryConditions.Wind;
import megamek.common.rolls.TargetRoll;
import megamek.common.units.*;
import megamek.common.weapons.attacks.InfantryAttack;
import megamek.common.weapons.infantry.InfantryWeapon;
import megamek.logging.MMLogger;

/**
 * This class represents a squad or point of battle armor equipped infantry, sometimes referred to as "Elementals".
 */
public class BattleArmor extends Infantry {

    private static final MMLogger logger = MMLogger.create(BattleArmor.class);

    /*
     * Infantry have no critical slot limitations. IS squads usually have 4 men,
     * Clan points usually have 5. Have a location that represents the entire
     * squad.
     */
    private static final int[] IS_NUM_OF_SLOTS = { 20, 2, 2, 2, 2, 2, 2 };
    private static final String[] IS_LOCATION_ABBREVIATIONS = { "Squad", "Trooper 1",
                                                                "Trooper 2", "Trooper 3", "Trooper 4", "Trooper 5",
                                                                "Trooper 6" };
    private static final String[] IS_LOCATION_NAMES = { "Squad", "Trooper 1",
                                                        "Trooper 2", "Trooper 3", "Trooper 4", "Trooper 5",
                                                        "Trooper 6" };
    private static final int[] CLAN_NUM_OF_SLOTS = { 20, 2, 2, 2, 2, 2, 2 };
    private static final String[] CLAN_LOCATION_ABBREVIATIONS = { "Point", "Trooper 1",
                                                                  "Trooper 2", "Trooper 3", "Trooper 4", "Trooper 5",
                                                                  "Trooper 6" };
    private static final String[] CLAN_LOCATION_NAMES = { "Point", "Trooper 1",
                                                          "Trooper 2", "Trooper 3", "Trooper 4", "Trooper 5",
                                                          "Trooper 6" };

    public static final int MANIPULATOR_NONE = 0;
    public static final int MANIPULATOR_ARMORED_GLOVE = 1;
    public static final int MANIPULATOR_BASIC = 2;
    public static final int MANIPULATOR_BASIC_MINE_CLEARANCE = 3;
    public static final int MANIPULATOR_BATTLE = 4;
    public static final int MANIPULATOR_BATTLE_MAGNET = 5;
    public static final int MANIPULATOR_BATTLE_VIBRO = 6;
    public static final int MANIPULATOR_HEAVY_BATTLE = 7;
    public static final int MANIPULATOR_HEAVY_BATTLE_MAGNET = 8;
    public static final int MANIPULATOR_HEAVY_BATTLE_VIBRO = 9;
    public static final int MANIPULATOR_SALVAGE_ARM = 10;
    public static final int MANIPULATOR_CARGO_LIFTER = 11;
    public static final int MANIPULATOR_INDUSTRIAL_DRILL = 12;

    /**
     * A list of the internal names for the different manipulator types. The indices in this collection correspond to
     * the MANIPULATOR defines in <code>BattleArmor</code>. These names should match the internal name for the
     * manipulator's MiscType entry.
     */
    public static final String[] MANIPULATOR_TYPE_STRINGS = { "None",
                                                              "BAArmoredGlove", "BABasicManipulator",
                                                              "BABasicManipulatorMineClearance", "BABattleClaw",
                                                              "BABattleClawMagnets", "BABattleClawVibro",
                                                              "BAHeavyBattleClaw", "BAHeavyBattleClawMagnets",
                                                              "BAHeavyBattleClawVibro",
                                                              "BASalvageArm",
                                                              EquipmentTypeLookup.BA_MANIPULATOR_CARGO_LIFTER,
                                                              "BAIndustrialDrill" };

    /**
     * A list of the display names for the different manipulator types. The indices in this collection correspond to the
     * MANIPULATOR defines in <code>BattleArmor</code>. These names should match the name for the manipulator's MiscType
     * entry.
     */
    public static final String[] MANIPULATOR_NAME_STRINGS = { "None",
                                                              "BA Manipulators [Armored Gloves]",
                                                              "BA Manipulators [Manipulator (Basic)]",
                                                              "BA Manipulator Adaptation [Mine Clearance Equipment]",
                                                              "BA Manipulators [Battle Claw]",
                                                              "BA Manipulator Adaptation [Magnetic Battle Claw]",
                                                              "BA Manipulator Adaptation [Vibro-Claw]",
                                                              "BA Manipulators [Heavy Battle Claw]",
                                                              "BA Manipulator Adaptation [Heavy Magnetic Battle Claw]",
                                                              "BA Manipulator Adaptation [Heavy Vibro-Claw]",
                                                              "BA Manipulators [Salvage Arm]",
                                                              "BA Manipulators [Cargo Lifter]",
                                                              "BA Manipulators [Industrial Drill]" };

    public static final int CHASSIS_TYPE_BIPED = 0;
    public static final int CHASSIS_TYPE_QUAD = 1;

    /**
     * The number of men alive in this unit at the beginning of the phase, before it begins to take damage.
     */
    private int troopersShooting = 0;

    /**
     * Number of troopers temporarily knocked out by Improved Magnetic Pulse (iATM IMP) missiles (IO IMP rules), and the
     * number of rounds the effect lasts. Disabled troopers cannot shoot and each costs the unit 1 Ground/Jump MP, but
     * are not destroyed; they recover when the effect ends.
     */
    private int improvedMagneticPulseDisabledTroopers = 0;
    private int improvedMagneticPulseDisabledRounds = 0;

    /**
     * The cost of this unit. This value should be set when the unit's file is read.
     */
    protected int myCost = -1;
    /**
     * This unit's weight class
     */
    private int weightClass = -1;
    /**
     * this unit's chassis type, should be BattleArmor.CHASSIS_TYPE_BIPED or BattleArmor.CHASSIS_TYPE_QUAD
     */
    private int chassisType = -1;

    /**
     * Flag that is <code>true</code> when this object's constructor has completed.
     */
    private boolean isInitialized = false;

    /**
     * Flag that is <code>true</code> when this unit is equipped with stealth.
     */
    private boolean isStealthy = false;

    /**
     * Flag that is <code>true</code> when this unit is equipped with mimetic armor.
     */
    private boolean isMimetic = false;

    /**
     * Flag that is <code>true</code> when this unit is equipped with a camo system.
     */
    private boolean hasCamoSystem = false;

    /**
     * Modifiers to <code>ToHitData</code> for stealth.
     */
    private int shortStealthMod = 0;
    private int mediumStealthMod = 0;
    private int longStealthMod = 0;
    private String stealthName = null;
    private String camoName = null;

    // Public and Protected constants, constructors, and methods.

    /**
     * Internal name of the Inner disposable SRM2 ammo pack.
     */
    public static final String DISPOSABLE_SRM2_AMMO = "BA-SRM2 (one shot) Ammo";

    /**
     * Internal name of the disposable NARC ammo pack.
     */
    public static final String DISPOSABLE_NARC_AMMO = "BA-Compact Narc Ammo";

    /**
     * The internal name for the Mine Launcher weapon.
     */
    public static final String MINE_LAUNCHER = "BAMineLauncher";

    /**
     * The internal name for advanced.
     */
    public static final String ADVANCED_ARMOR = EquipmentType.getArmorTypeName(EquipmentType.T_ARMOR_BA_STANDARD_ADVANCED);

    /**
     * The internal name for standard Prototype.
     */
    public static final String STANDARD_PROTOTYPE = EquipmentType.getArmorTypeName(EquipmentType.T_ARMOR_BA_STANDARD_PROTOTYPE);

    /**
     * The internal name for stealth Prototype.
     */
    public static final String STEALTH_PROTOTYPE = EquipmentType.getArmorTypeName(EquipmentType.T_ARMOR_BA_STEALTH_PROTOTYPE);

    /**
     * The internal name for basic Stealth armor.
     */
    public static final String BASIC_STEALTH_ARMOR = EquipmentType.getArmorTypeName(EquipmentType.T_ARMOR_BA_STEALTH_BASIC);

    /**
     * The internal name for standard Stealth armor.
     */
    public static final String STANDARD_STEALTH_ARMOR = EquipmentType.getArmorTypeName(EquipmentType.T_ARMOR_BA_STEALTH);

    /**
     * The internal name for improved Stealth armor.
     */
    public static final String IMPROVED_STEALTH_ARMOR = EquipmentType.getArmorTypeName(EquipmentType.T_ARMOR_BA_STEALTH_IMP);

    /**
     * The internal name for Mimetic armor.
     */
    public static final String MIMETIC_ARMOR = EquipmentType.getArmorTypeName(EquipmentType.T_ARMOR_BA_MIMETIC);

    /**
     * The internal name for fire-resistant armor.
     */
    public static final String FIRE_RESISTANT = EquipmentType.getArmorTypeName(EquipmentType.T_ARMOR_BA_FIRE_RESIST);

    /**
     * The internal name for Simple Camo equipment.
     */
    public static final String CAMO_SYSTEM = "Camo System";

    /**
     * The internal name for Single-Hex ECM equipment.
     */
    public static final String SINGLE_HEX_ECM = "Single-Hex ECM";

    /**
     * /** The maximum number of men in a battle armor squad.
     */
    public static final int BA_MAX_MEN = 6;

    /**
     * The location for infantry equipment.
     */
    public static final int LOC_SQUAD = 0;

    public static final int LOC_TROOPER_1 = 1;
    public static final int LOC_TROOPER_2 = 2;
    public static final int LOC_TROOPER_3 = 3;
    public static final int LOC_TROOPER_4 = 4;
    public static final int LOC_TROOPER_5 = 5;
    public static final int LOC_TROOPER_6 = 6;

    /**
     * The location for mounted equipment on BA
     */
    public static final int MOUNT_LOC_NONE = -1;
    public static final int MOUNT_LOC_BODY = 0;
    public static final int MOUNT_LOC_RIGHT_ARM = 1;
    public static final int MOUNT_LOC_LEFT_ARM = 2;
    public static final int MOUNT_LOC_TURRET = 3;

    public static final String[] MOUNT_LOC_NAMES = { "Body", "Right Arm",
                                                     "Left Arm", "Turret" };
    private static final String[] MOUNT_LOC_ABBREVIATIONS = { "Body", "Arms", "Arms", "Turret" };

    /**
     * How many mount locations are possible?
     */
    public static final int MOUNT_NUM_LOCS = 4;

    // Quad BA can add critical space by adding a turret mount.
    private int turretSize = 0;
    private boolean modularTurret = false;

    private boolean exoskeleton = false;

    /**
     * Clan industrial exoskeletons can opt to not use HarJel, to allow them to use IS chassis weight; this flag
     * indicates whether this is the case.
     */
    private boolean clanExoWithoutHarJel = false;

    @Override
    public String[] getLocationAbbreviations() {
        if (!isInitialized || isClan()) {
            return CLAN_LOCATION_ABBREVIATIONS;
        }
        return IS_LOCATION_ABBREVIATIONS;
    }

    public static String getBaMountLocName(int loc) {
        if (loc == MOUNT_LOC_NONE) {
            return "None";
        }
        return MOUNT_LOC_NAMES[loc];
    }

    public static String getBaMountLocAbbr(int loc) {
        if (loc == MOUNT_LOC_NONE) {
            return "-";
        }
        return MOUNT_LOC_ABBREVIATIONS[loc];
    }

    @Override
    public String[] getLocationNames() {
        if (!isInitialized || isClan()) {
            return CLAN_LOCATION_NAMES;
        }
        return IS_LOCATION_NAMES;
    }

    /**
     * Returns the number of Troopers in the BattleArmor squad, since locations for BattleArmor correspond to the
     * different suits instead of the actual mount locations for equipment.
     */
    @Override
    public int locations() {
        int retVal = getSquadSize();
        if (retVal == 0) {
            // Return one more than the maximum number of men in the unit.
            if (!isInitialized) {
                retVal = 6 + 1;
            } else if (isClan()) {
                retVal = 5 + 1;
            } else {
                retVal = 4 + 1;
            }
        } else {
            retVal++;
        }
        return retVal;
    }

    /**
     * Generate a new, blank, battle armor unit. Hopefully, we'll be loaded from somewhere.
     */
    public BattleArmor() {
        setArmorType(EquipmentType.T_ARMOR_BA_STANDARD);
        // All Battle Armor squads are Clan until specified otherwise.
        setTechLevel(TechConstants.T_CLAN_TW);
        isInitialized = true;
    }

    @Override
    public int getUnitType() {
        return UnitType.BATTLE_ARMOR;
    }

    protected static final TechAdvancement[] TA_BATTLEARMOR = {
          new TechAdvancement(TechBase.ALL).setISAdvancement(2710, DATE_NONE, 3058, 2766, 2905)
                .setClanAdvancement(2710, DATE_NONE, 3058).setPrototypeFactions(Faction.TH)
                .setReintroductionFactions(Faction.CS).setTechRating(TechRating.D)
                .setAvailability(AvailabilityValue.F, AvailabilityValue.X, AvailabilityValue.E, AvailabilityValue.D)
                .setStaticTechLevel(SimpleTechLevel.STANDARD), // PA(L)
          new TechAdvancement(TechBase.ALL).setISAdvancement(DATE_NONE, 3050, 3050)
                .setClanAdvancement(2865, 2870, 2900).setPrototypeFactions(Faction.CWF)
                .setProductionFactions(Faction.CIH, Faction.FS, Faction.LC).setClanApproximate(true, false, false)
                .setTechRating(TechRating.E)
                .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
                .setStaticTechLevel(SimpleTechLevel.STANDARD), // light
          new TechAdvancement(TechBase.ALL).setISAdvancement(2864, 3052, 3052)
                .setClanAdvancement(2840, 2868, 2875)
                .setClanApproximate(true, false, false).setPrototypeFactions(Faction.CGS)
                .setProductionFactions(Faction.CWF, Faction.FS, Faction.LC, Faction.CS).setTechRating(TechRating.E)
                .setAvailability(AvailabilityValue.X, AvailabilityValue.D, AvailabilityValue.D, AvailabilityValue.D)
                .setStaticTechLevel(SimpleTechLevel.STANDARD), // medium
          new TechAdvancement(TechBase.ALL).setISAdvancement(DATE_NONE, 3050, 3058)
                .setClanAdvancement(2867, 2875, 3058)
                .setClanApproximate(true, false, false).setPrototypeFactions(Faction.CWF)
                .setProductionFactions(Faction.CHH, Faction.FS, Faction.LC).setTechRating(TechRating.E)
                .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
                .setStaticTechLevel(SimpleTechLevel.STANDARD), // heavy
          new TechAdvancement(TechBase.ALL).setISAdvancement(DATE_NONE, 3058, 3060)
                .setClanAdvancement(2870, 2877, 3060)
                .setClanApproximate(true, false, false).setPrototypeFactions(Faction.CNC)
                .setProductionFactions(Faction.CGB, Faction.DC).setTechRating(TechRating.E)
                .setAvailability(AvailabilityValue.X, AvailabilityValue.F, AvailabilityValue.E, AvailabilityValue.D)
                .setStaticTechLevel(SimpleTechLevel.STANDARD) // assault
    };

    public static TechAdvancement exoskeletonTechAdvancement() {
        return new TechAdvancement(TechBase.ALL)
              .setAdvancement(2100, DATE_NONE, 2200)
              .setApproximate(AdvancementPhase.PROTOTYPE, AdvancementPhase.COMMON)
              .setTechRating(TechRating.C)
              .setAvailability(AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B, AvailabilityValue.B)
              .setStaticTechLevel(SimpleTechLevel.STANDARD);
    }

    public static TechAdvancement getConstructionTechAdvancement(int weightClass) {
        return new TechAdvancement(TA_BATTLEARMOR[weightClass]);
    }

    @Override
    public TechAdvancement getConstructionTechAdvancement() {
        if (isExoskeleton()) {
            return exoskeletonTechAdvancement();
        }
        int index = getWeightClass();
        if (index < 0 || index >= TA_BATTLEARMOR.length) {
            index = EntityWeightClass.WEIGHT_MEDIUM;
        }
        return TA_BATTLEARMOR[index];
    }

    /**
     * Returns this entity's original jumping mp.
     */
    @Override
    public int getOriginalJumpMP() {
        return jumpMP;
    }

    @Override
    public int getWalkMP(MPCalculationSetting mpCalculationSetting) {
        int mp = getOriginalWalkMP();

        if (hasMyomerBooster()) {
            if (!mpCalculationSetting.ignoreMyomerBooster()) {
                mp += (getWeightClass() >= EntityWeightClass.WEIGHT_HEAVY) ? 1 : 2;
            }
        } else if (hasWorkingMisc(MiscType.F_MECHANICAL_JUMP_BOOSTER)) {
            mp++;
        }

        if (hasDWP() && !mpCalculationSetting.ignoreDWP()) {
            if (getWeightClass() == EntityWeightClass.WEIGHT_MEDIUM) {
                mp -= 3;
            } else if (getWeightClass() >= EntityWeightClass.WEIGHT_HEAVY) {
                mp -= 2;
            }
            if (mp == 0) {
                mp++;
            }
        }

        if ((!mpCalculationSetting.ignoreWeather()) && (game != null)) {
            PlanetaryConditions conditions = game.getPlanetaryConditions();
            int weatherMod = conditions.getMovementMods(this);
            mp = Math.max(mp + weatherMod, 0);

            if (conditions.getWeather().isGustingRain()
                  && Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(conditions.getWeather())
                  && getCrew().getOptions().stringOption(OptionsConstants.MISC_ENV_SPECIALIST)
                  .equals(Crew.ENVIRONMENT_SPECIALIST_RAIN)) {
                mp += 1;
            }

            if (getCrew().getOptions()
                  .stringOption(OptionsConstants.MISC_ENV_SPECIALIST)
                  .equals(Crew.ENVIRONMENT_SPECIALIST_WIND)
                  && conditions.getWeather().isClear()
                  && conditions.getWind().isStrongGaleOrStorm()) {
                mp += 1;
            }
        }

        if (!mpCalculationSetting.ignoreGravity()) {
            mp = applyGravityEffectsOnMP(mp);
        }

        // Troopers disabled by Improved Magnetic Pulse missiles each cost 1 Ground MP (IO IMP rules).
        mp = Math.max(0, mp - improvedMagneticPulseDisabledTroopers);

        return mp;
    }

    @Override
    public int getRunMP(MPCalculationSetting mpCalculationSetting) {
        boolean fastMove = !mpCalculationSetting.ignoreOptionalRules() && (game != null) &&
              game.getOptions().booleanOption(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_FAST_INFANTRY_MOVE);
        return getWalkMP(mpCalculationSetting) + (fastMove ? 1 : 0);
    }

    /**
     * does this ba mount a myomer booster?
     *
     */
    public boolean hasMyomerBooster() {
        for (Mounted<?> mEquip : getMisc()) {
            MiscType miscType = (MiscType) mEquip.getType();
            if (miscType.hasFlag(MiscType.F_MASC) && !mEquip.isInoperable()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getJumpMP(MPCalculationSetting mpCalculationSetting) {
        if (isBurdened() && !mpCalculationSetting.ignoreBurden()) {
            return 0;
        }

        if (hasDWP() && !mpCalculationSetting.ignoreDWP()) {
            return 0;
        }

        if (game != null) {
            PlanetaryConditions conditions = game.getPlanetaryConditions();
            if (!mpCalculationSetting.ignoreWeather()
                  && conditions.getWind().isStrongerThan(Wind.STRONG_GALE)) {
                return 0;
            }
        }

        int mp = 0;
        if (!getMovementMode().isUMUInfantry()) {
            mp = getOriginalJumpMP();
        }
        // if we have no normal jump jets, we get 1 jump MP from mechanical jump
        // boosters, if we have them.
        if ((mp == 0) && hasWorkingMisc(MiscType.F_MECHANICAL_JUMP_BOOSTER)) {
            mp++;
        }

        // MM is concerned with in-game conditions that impact Partial Wing mp
        if ((game != null)) {
            PlanetaryConditions conditions = game.getPlanetaryConditions();
            boolean ignoreGameLessThanThin = mpCalculationSetting.ignoreWeather()
                  || !conditions.getAtmosphere().isLighterThan(Atmosphere.THIN);
            if ((mp > 0)
                  && hasWorkingMisc(MiscType.F_PARTIAL_WING)
                  && ignoreGameLessThanThin) {
                mp++;
            }
        } else {
            // MML just cares that the Partial Wing exists and is installed
            if ((mp > 0) && hasWorkingMisc(MiscType.F_PARTIAL_WING)) {
                mp++;
            }
        }

        if ((mp > 0)
              && hasWorkingMisc(MiscType.F_JUMP_BOOSTER)) {
            mp++;
        }

        if (!mpCalculationSetting.ignoreGravity()) {
            mp = applyGravityEffectsOnMP(mp);
        }

        // Troopers disabled by Improved Magnetic Pulse missiles each cost 1 Jump MP (IO IMP rules).
        mp = Math.max(0, mp - improvedMagneticPulseDisabledTroopers);

        return mp;
    }

    /**
     * Returns the name of the type of movement used. This is Infantry-specific.
     */
    @Override
    public String getMovementString(EntityMovementType movementType) {
        return switch (movementType) {
            case MOVE_NONE -> "None";
            case MOVE_WALK, MOVE_RUN -> "Walked";
            case MOVE_VTOL_WALK, MOVE_VTOL_RUN -> "Flew";
            case MOVE_JUMP -> "Jumped";
            default -> "Unknown!";
        };
    }

    /**
     * Returns the abbreviation of the type of movement used. This is Infantry-specific.
     */
    @Override
    public String getMovementAbbr(EntityMovementType movementType) {
        return switch (movementType) {
            case MOVE_NONE -> "N";
            case MOVE_WALK -> "W";
            case MOVE_RUN -> "R";
            case MOVE_JUMP -> "J";
            case MOVE_VTOL_WALK, MOVE_VTOL_RUN -> "F";
            default -> "?";
        };
    }

    /**
     * Battle Armor units can only get hit in undestroyed troopers.
     */
    @Override
    public HitData rollHitLocation(int table, int side, int aimedLocation, AimingMode aimingMode,
          int cover) {
        return rollHitLocation(side, aimedLocation, aimingMode, false);
    }

    /**
     * Battle Armor units can only get hit in undestroyed troopers.
     *
     * @param isAttackingConvInfantry Set to true when attacked by CI, as these cannot score TacOps crits
     */
    public HitData rollHitLocation(int side, int aimedLocation, AimingMode aimingMode,
          boolean isAttackingConvInfantry) {
        // If this squad was killed, target trooper 1 (just because).
        if (isDoomed() || getNumberActiveTroopers() <= 0) {
            return new HitData(1);
        }

        if ((aimedLocation != LOC_NONE) && !aimingMode.isNone()) {
            if (Game.rulesManager.getRulesTarget().checkAimedLocation()) {
                return new HitData(aimedLocation, side == ToHitData.SIDE_REAR, true);
            }
        }

        // Pick a random number between 1 and 6.
        int loc = Compute.d6();

        // Pick a new random number if that trooper is dead or never existed.
        // Remember that there's one more location than the number of troopers.
        // In http://forums.classicbattletech.com/index.php/topic,43203.0.html,
        // "previously destroyed includes the current phase" for rolling hits on
        // a squad, modifying previous ruling in the AskThePM FAQ.
        while ((loc >= locations())
              || (IArmorState.ARMOR_NA == this.getInternal(loc))
              || (IArmorState.ARMOR_DESTROYED == this.getInternal(loc))
              || ((IArmorState.ARMOR_DOOMED == this.getInternal(loc)) && !isDoomed())) {
            loc = Compute.d6();
        }

        // TO:AR p.108: Trooper takes a crit if a second roll is the same location as
        // the first.
        if (game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_BA_CRITICAL_SLOTS)
              && (loc == Compute.d6()) && !isAttackingConvInfantry) {
            return new HitData(loc, false, HitData.EFFECT_CRITICAL);
        }
        // Hit that trooper.
        return new HitData(loc);
    }

    @Override
    public HitData rollHitLocation(int table, int side) {
        return rollHitLocation(table, side, LOC_NONE, AimingMode.NONE, LosEffects.COVER_NONE);
    }

    /**
     * For level 3 rules, each trooper occupies a specific location precondition: hit is a location covered by BA
     */
    @Override
    public HitData getTrooperAtLocation(HitData hit, Entity transport) {
        if (transport instanceof Mek) {
            int loc = 99;
            switch (hit.getLocation()) {
                case Mek.LOC_RIGHT_TORSO:
                    if (hit.isRear()) {
                        loc = 3;
                    } else {
                        loc = 1;
                    }
                    break;
                case Mek.LOC_LEFT_TORSO:
                    if (hit.isRear()) {
                        loc = 4;
                    } else {
                        loc = 2;
                    }
                    break;
                case Mek.LOC_CENTER_TORSO:
                    if (hit.isRear()) {
                        loc = 5;
                    } else {
                        loc = 6;
                    }
                    break;
            }
            if (loc < locations()) {
                return new HitData(loc);
            }
        } else if (transport instanceof Tank) {
            int loc = 99;
            switch (hit.getLocation()) {
                case Tank.LOC_RIGHT:
                    // There are 2 troopers on each location, so pick
                    // one randomly if both are alive.
                    if ((getInternal(1) > 0) && (getInternal(2) > 0)) {
                        loc = Compute.randomInt(2) + 1;
                    } else if (getInternal(1) > 0) {
                        loc = 1;
                    } else {
                        loc = 2;
                    }
                    break;
                case Tank.LOC_LEFT:
                    if ((getInternal(3) > 0) && (getInternal(4) > 0)) {
                        loc = Compute.randomInt(2) + 3;
                    } else if (getInternal(3) > 0) {
                        loc = 3;
                    } else {
                        loc = 4;
                    }
                    break;
                case Tank.LOC_REAR:
                    // Troopers 5 and 6 only exist when you have Clan and CS/WoB units, so we need
                    // to ensure the array is large enough before checking their status.
                    if (locations() >= 7 && ((getInternal(5) > 0) && (getInternal(6) > 0))) {
                        // If we have a live trooper 5 and 6, randomize who gets hit
                        loc = Compute.randomInt(2) + 5;
                    } else if ((locations() >= 7) && (getInternal(5) <= 0)) {
                        // If trooper 5 is dead, hit trooper 6
                        loc = 6;
                    } else {
                        loc = 5;
                    }
                    break;
            }
            // If we get here with an invalid loc for this squad, this next test should fail
            if (loc < locations()) {
                return new HitData(loc);
            }
        }
        // otherwise roll a random location
        return rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_FRONT);
    }

    /**
     * Battle Armor units don't transfer damage.
     */
    @Override
    public HitData getTransferLocation(HitData hit) {

        // If any trooper lives, the unit isn't destroyed.
        for (int loop = 1; loop < locations(); loop++) {
            if (0 < this.getInternal(loop)) {
                return new HitData(Entity.LOC_NONE);
            }
        }

        // No surviving troopers, so we're toast.
        return new HitData(Entity.LOC_DESTROYED);
    }

    /**
     * Battle Armor units have no armor on their squad location.
     *
     * @see Infantry#getArmor(int, boolean)
     */
    @Override
    public int getArmor(int loc, boolean rear) {
        if (BattleArmor.LOC_SQUAD != loc) {
            return super.getArmor(loc, rear);
        }
        return IArmorState.ARMOR_NA;
    }

    /**
     * Battle Armor units have no armor on their squad location.
     *
     * @see Infantry#getOArmor(int, boolean)
     */
    @Override
    public int getOArmor(int loc, boolean rear) {
        if (BattleArmor.LOC_SQUAD != loc) {
            return super.getOArmor(loc, rear);
        }
        return IArmorState.ARMOR_NA;
    }

    /**
     * Battle Armor units have no internals on their squad location.
     *
     * @see Infantry#getInternal(int)
     */
    @Override
    public int getInternal(int loc) {
        if (BattleArmor.LOC_SQUAD != loc) {
            return super.getInternal(loc);
        }
        return IArmorState.ARMOR_NA;
    }

    /**
     * Battle Armor units have no internals on their squad location.
     *
     * @see Infantry#getOInternal(int)
     */
    @Override
    public int getOInternal(int loc) {
        return BattleArmor.LOC_SQUAD == loc ? IArmorState.ARMOR_NA : super.getOInternal(loc);
    }

    @Override
    public int getOriginalTrooperCount() {
        return squadSize;
    }

    @Override
    public void autoSetInternal() {
        // No troopers in the squad location.
        initializeInternal(IArmorState.ARMOR_NA, LOC_SQUAD);

        // Initialize the troopers.
        for (int loop = 1; loop < locations(); loop++) {
            initializeInternal(1, loop);
        }

        // Set the initial number of troopers that can shoot
        // to one less than the number of locations in the unit.
        troopersShooting = locations() - 1;
    }

    /**
     * Set the troopers in the unit to the given values.
     */
    public void setInternal(int value) {
        // Initialize the troopers.
        for (int loop = 1; loop < locations(); loop++) {
            initializeInternal(value, loop);
        }
    }

    /**
     * Mounts the specified equipment in the specified location.
     */
    @Override
    public void addEquipment(Mounted<?> mounted, int loc, boolean rearMounted)
          throws LocationFullException {
        // Implement parent's behavior.
        super.addEquipment(mounted, loc, rearMounted);
        addCritical(loc, new CriticalSlot(mounted));

        // Is the item a camo system equipment?
        String name = mounted.getType().getInternalName();
        if (BattleArmor.CAMO_SYSTEM.equals(name)) {
            hasCamoSystem = true;
            camoName = name;
        }
    }

    /**
     * Battle Armor units have as many critical slots as they need to hold their equipment.
     */
    @Override
    protected int[] getNoOfSlots() {
        if (!isInitialized) {
            return CLAN_NUM_OF_SLOTS;
        }
        return Arrays.copyOf(isClan() ? CLAN_NUM_OF_SLOTS : IS_NUM_OF_SLOTS, squadSize + 1);
    }

    @Override
    public void clearGameState() {
        super.clearGameState();
        // Troopers knocked out by Improved Magnetic Pulse missiles in the last game are back in action
        improvedMagneticPulseDisabledTroopers = 0;
        improvedMagneticPulseDisabledRounds = 0;
    }

    /**
     * Prepare the entity for a new round of action.
     */
    @Override
    public void newRound(int roundNumber) {
        // Perform all base-class behavior.
        super.newRound(roundNumber);

        // Recover troopers knocked out by Improved Magnetic Pulse missiles once the effect expires.
        if (improvedMagneticPulseDisabledRounds > 0) {
            improvedMagneticPulseDisabledRounds--;
            if (improvedMagneticPulseDisabledRounds == 0) {
                improvedMagneticPulseDisabledTroopers = 0;
            }
        }

        // If we're equipped with a Magnetic Mine
        // launcher, turn it to single shot mode.
        for (Mounted<?> m : getMisc()) {
            EquipmentType equip = m.getType();
            if (BattleArmor.MINE_LAUNCHER.equals(equip.getInternalName())) {
                m.setMode("Single");
            }
        }
    }

    /**
     * Update the unit to reflect damages taken in this phase.
     */
    @Override
    public void applyDamage() {
        super.applyDamage();
        int troopersAlive = 0;
        for (int i = 0; i < locations(); i++) {
            if (getInternal(i) > 0) {
                troopersAlive++;
            }
        }
        troopersShooting = troopersAlive;
    }

    @Override
    public int getShootingStrength() {
        // Troopers disabled by Improved Magnetic Pulse missiles cannot contribute to weapons fire,
        // so the cluster-hits column drops to the active trooper count (IO IMP rules).
        return Math.max(0, troopersShooting - improvedMagneticPulseDisabledTroopers);
    }

    /**
     * Records Improved Magnetic Pulse (iATM IMP) missile hits on this battle armor unit (IO IMP rules). Each warhead
     * that hits disables one trooper through the End Phase of the following turn, capped at the number of troopers
     * still alive. Additional hits have no effect beyond the missiles' normal damage, so a later hit never lowers the
     * disabled count (it takes the higher of the existing and new count).
     *
     * @param missiles number of IMP warheads that hit this unit
     *
     * @return the number of troopers disabled
     */
    public int applyImprovedMagneticPulseTrooperDisable(int missiles) {
        if (missiles <= 0) {
            return 0;
        }
        // Take the higher count so a smaller follow-up salvo cannot let disabled troopers recover early.
        improvedMagneticPulseDisabledTroopers = Math.max(improvedMagneticPulseDisabledTroopers,
              Math.min(missiles, troopersShooting));
        // 2 rounds so the effect lasts through the End Phase of the turn after the attack.
        improvedMagneticPulseDisabledRounds = 2;
        return improvedMagneticPulseDisabledTroopers;
    }

    public int getImprovedMagneticPulseDisabledTroopers() {
        return improvedMagneticPulseDisabledTroopers;
    }

    public void setCost(int inC) {
        myCost = inC;
    }

    /**
     * Determines if the battle armor unit is burdened with un-jettisoned equipment. This can prevent the unit from
     * jumping or using their special Anti-Mek attacks.
     *
     * @return <code>true</code> if the unit hasn't jettisoned its equipment
     *       yet, <code>false</code> if it has.
     */
    public boolean isBurdened() {

        // Clan Elemental points are never burdened by equipment.
        if (!isClan()) {

            // if we have ammo left for a body mounted missile launcher,
            // we are burdened
            for (Mounted<?> mounted : getAmmo()) {
                if (mounted.getUsableShotsLeft() == 0) {
                    // no shots left, we don't count
                    continue;
                }
                // first get the weapon we are linked by
                // (so we basically only check the currently loaded
                // ammo, but if the weapon has no currently loaded ammo, we're
                // fine
                Mounted<?> weapon = mounted.getLinkedBy();
                if ((weapon != null) && weapon.isBodyMounted()
                      && weapon.getType().hasFlag(WeaponType.F_MISSILE)) {
                    return true;
                }
            } // Check the next piece of equipment

        } // End is-inner-sphere-squad

        // Unit isn't burdened.
        return false;
    }

    @Override
    public boolean canMakeAntiMekAttacks() {
        return !isBurdened() && canDoMechanizedBA()
              && (getWeightClass() < EntityWeightClass.WEIGHT_HEAVY)
              && (getMovementMode() != EntityMovementMode.INF_UMU);
    }

    /**
     * does this BA have an unjettisoned DWP?
     *
     */
    public boolean hasDWP() {
        for (Mounted<?> mounted : getWeaponList()) {
            if (mounted.isDWPMounted()) {
                if (!mounted.isMissing()) {
                    if ((mounted.getLinked() != null) && (mounted.getLinked().getUsableShotsLeft() > 0)) {
                        return true;
                    } else if ((mounted.getLinked() == null)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Returns true if this <code>BattleArmor</code> can use a detachable weapon pack. A <code>BattleArmor</code> must
     * have 2 or more walking MP and be Medium or heavier to mount DWP.
     * <p>
     * Used in MML!
     *
     * @return True if this BA can use a detachable weapon pack
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public boolean canMountDWP() {
        return (getOriginalWalkMP() >= 2)
              && (getWeightClass() >= EntityWeightClass.WEIGHT_MEDIUM);
    }

    /**
     * Returns the name of the stealth Armor used by the BA. Mostly for MegaMekLab Usage.
     *
     * @return name of the stealth armor.
     */
    public String getStealthName() {
        return stealthName;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public String getCamoName() {
        return camoName;
    }

    /**
     * Public interface to the BattleArmors short range stealth modifier
     *
     * @return shortStealthMod
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public int getShortStealthMod() {
        return shortStealthMod;
    }

    /**
     * Public interface to the BattleArmors medium range stealth modifier
     *
     * @return mediumStealthMod
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public int getMediumStealthMod() {
        return mediumStealthMod;
    }

    /**
     * Public interface to the BattleArmors long range stealth modifier
     *
     * @return longStealthMod
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public int getLongStealthMod() {
        return longStealthMod;
    }

    /**
     * Determine if this unit has an active stealth system.
     * <p>
     * Subclasses are encouraged to override this method.
     *
     * @return <code>true</code> if this unit has a stealth system that is
     *       currently active, <code>false</code> if there is no stealth system or if it is inactive.
     */
    @Override
    public boolean isStealthActive() {
        return (isStealthy || isMimetic || hasCamoSystem);
    }

    public boolean isMimetic() {
        return isMimetic;
    }

    public boolean hasCamoSystem() {
        return hasCamoSystem;
    }

    @Override
    public boolean isStealthy() {
        return isStealthy;
    }

    /**
     * Determine the stealth modifier for firing at this unit from the given range. If the value supplied for
     * <code>range</code> is not one of the
     * <code>Entity</code> class range constants, an
     * <code>IllegalArgumentException</code> will be thrown.
     * <p>
     * Subclasses are encouraged to override this method.
     *
     * @param range - an <code>int</code> value that must match one of the
     *              <code>Compute</code> class range constants.
     * @param ae    - the entity making the attack.
     *
     * @return a <code>TargetRoll</code> value that contains the stealth modifier for the given range.
     */
    @Override
    public TargetRoll getStealthModifier(int range, Entity ae) {
        TargetRoll result = null;

        // Note: infantry are immune to stealth, but not camouflage or mimetic armor

        // Mimetic armor modifier is based upon the number of hexes moved, and adds to existing movement modifier
        // (Total Warfare p228):
        // 0 hexes moved +3 movement modifier
        // 1 hex moved +2 movement modifier
        // 2 hexes moved +1 movement modifier
        // 3+ hexes moved +0 movement modifier
        if (isMimetic && !hasMyomerBooster()) {
            int movementMod = 3 - delta_distance;
            movementMod = Math.max(0, movementMod);
            result = new TargetRoll(movementMod, "mimetic armor");
        }

        // Stealthy units already have their to-hit mods defined.
        if (isStealthy && !ae.isConventionalInfantry() && !hasMyomerBooster()) {
            switch (range) {
                case RangeType.RANGE_MINIMUM:
                case RangeType.RANGE_SHORT:
                    result = new TargetRoll(shortStealthMod, stealthName);
                    break;
                case RangeType.RANGE_MEDIUM:
                    result = new TargetRoll(mediumStealthMod, stealthName);
                    break;
                case RangeType.RANGE_LONG:
                case RangeType.RANGE_EXTREME:
                case RangeType.RANGE_LOS:
                    result = new TargetRoll(longStealthMod, stealthName);
                    break;
                case RangeType.RANGE_OUT:
                    break;
                default:
                    throw new IllegalArgumentException("Unknown range constant: " + range);
            }
        }

        // Simple camo modifier is on top of the movement modifier
        // 0 hexes moved +2 movement modifier
        // 1 hex moved +1 movement modifier
        // 2+ hexes moved no modifier
        // This can also be in addition to any armor except Mimetic!
        if (hasCamoSystem && (delta_distance < 2)) {
            int mod = Math.max(2 - delta_distance, 0);
            if (result == null) {
                result = new TargetRoll(mod, "camouflage");
            } else {
                result.append(new TargetRoll(mod, "camouflage"));
            }
        }

        if (result == null) {
            result = new TargetRoll(0, "stealth not active");
        }

        // Return the result.
        return result;
    } // End public TargetRoll getStealthModifier( char )

    @Override
    public double getCost(CalculationReport calcReport, boolean ignoreAmmo) {
        return BattleArmorCostCalculator.calculateCost(this, calcReport, ignoreAmmo, true);
    }

    @Override
    public double getAlternateCost() {
        return BattleArmorCostCalculator.calculateCost(this, new DummyCalculationReport(), false,
              false);
    }

    public void setWeightClass(int inWC) {
        switch (inWC) {
            case 0:
                weightClass = EntityWeightClass.WEIGHT_ULTRA_LIGHT;
                break;
            case 1:
                weightClass = EntityWeightClass.WEIGHT_LIGHT;
                break;
            case 2:
                weightClass = EntityWeightClass.WEIGHT_MEDIUM;
                break;
            case 3:
                weightClass = EntityWeightClass.WEIGHT_HEAVY;
                break;
            case 4:
                weightClass = EntityWeightClass.WEIGHT_ASSAULT;
                break;
        }
    }

    public double getTrooperWeight() {
        return EntityWeightClass.getClassLimit(getWeightClass(), this);
    }

    @Override
    public int getWeightClass() {
        return weightClass;
    }

    public void setChassisType(int inCT) {
        chassisType = inCT;
    }

    public int getChassisType() {
        return chassisType;
    }

    @Override
    public boolean canAssaultDrop() {
        return true;
    }

    public boolean isTrooperActive(int trooperNum) {
        return (getInternal(trooperNum) > 0);
    }

    public int getNumberActiveTroopers() {
        int count = 0;
        // Initialize the troopers.
        for (int loop = 1; loop < locations(); loop++) {
            if (isTrooperActive(loop)) {
                count++;
            }
        }
        return count;
    }

    public int getRandomTrooper() {
        Vector<Integer> activeTroops = new Vector<>();
        for (int loop = 1; loop < locations(); loop++) {
            if (isTrooperActive(loop)) {
                activeTroops.add(loop);
            }
        }
        if (!activeTroops.isEmpty()) {
            return activeTroops.elementAt(Compute.randomInt(activeTroops.size()));
        } else {
            return -1;
        }
    }

    @Override
    public boolean loadWeapon(WeaponMounted mounted, AmmoMounted mountedAmmo) {
        // BA must carry the ammo in same location as the weapon. except for mine launcher mines. This allows for
        // squad weapons and individual trooper weapons such as NARC and the support weapons in TW/TO
        AmmoType at = mountedAmmo.getType();
        if (!(at.getAmmoType() == AmmoType.AmmoTypeEnum.MINE)
              && (mounted.getLocation() != mountedAmmo.getLocation())) {
            return false;
        }
        return super.loadWeapon(mounted, mountedAmmo);
    }

    @Override
    public boolean loadWeaponWithSameAmmo(WeaponMounted mounted, AmmoMounted mountedAmmo) {
        // BA must carry the ammo in same location as the weapon. except for mine launcher mines. This allows for
        // squad weapons and individual trooper weapons such as NARC and the support weapons in TW/TO
        AmmoType at = mountedAmmo.getType();
        if (!(at.getAmmoType() == AmmoType.AmmoTypeEnum.MINE)
              && (mounted.getLocation() != mountedAmmo.getLocation())) {
            return false;
        }
        return super.loadWeaponWithSameAmmo(mounted, mountedAmmo);
    }

    @Override
    public int getVibroClaws() {
        int claws = 0;
        for (MiscMounted mounted : getMisc()) {
            if (mounted.getType().hasFlag(MiscType.F_VIBROCLAW)) {
                claws++;
            }
        }
        return claws;
    }

    /**
     * return if this BA has fire-resistant armor
     */
    public boolean isFireResistant() {
        return getArmorType(LOC_TROOPER_1) == EquipmentType.T_ARMOR_BA_FIRE_RESIST;
    }

    /**
     * return if this BA has laser reflective armor
     */
    public boolean isReflective() {
        return getArmorType(LOC_TROOPER_1) == EquipmentType.T_ARMOR_BA_REFLECTIVE;
    }

    /**
     * return if this BA has reactive armor
     */
    public boolean isReactive() {
        return getArmorType(LOC_TROOPER_1) == EquipmentType.T_ARMOR_BA_REACTIVE;
    }

    /**
     * return if this BA has improved sensors
     *
     */
    public boolean hasImprovedSensors() {
        for (Mounted<?> equip : getMisc()) {
            if (equip.getType().hasFlag(MiscType.F_BAP)) {
                if (equip.getType().getInternalName().equals(Sensor.IS_IMPROVED)
                      || equip.getType().getInternalName()
                      .equals(Sensor.CL_IMPROVED)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * return if the BA has any kind of active probe
     *
     */
    public boolean hasActiveProbe() {
        for (MiscMounted equip : getMisc()) {
            MiscType miscType = equip.getType();
            if ((miscType == null) || !miscType.hasFlag(MiscType.F_BAP)) {
                continue;
            }
            String internalName = miscType.getInternalName();
            boolean isImprovedSensors = internalName.equals(Sensor.IS_IMPROVED)
                  || internalName.equals(Sensor.CL_IMPROVED);
            // A probe switched to "Off" is not an active probe (activation/deactivation rules)
            if (!isImprovedSensors && !equip.isModeTurnedOff()) {
                return true;
            }
        }
        return false;
    }

    /*
     * (non-Javadoc)
     *
     * @see megamek.common.units.Entity#canTransferCriticals(int)
     */
    @Override
    public boolean canTransferCriticalSlots(int loc) {
        // BAs can never transfer crits
        return false;
    }

    /**
     * can this BattleArmor ride as Mechanized BA?
     *
     */
    public boolean canDoMechanizedBA() {
        if (getChassisType() != CHASSIS_TYPE_QUAD) {
            if (hasWorkingMisc(MiscType.F_MAGNETIC_CLAMP)) {
                return true;
            }
            int tBasicManipulatorCount = countWorkingMisc(MiscType.F_BASIC_MANIPULATOR);
            int tArmoredGloveCount = countWorkingMisc(MiscType.F_ARMORED_GLOVE);
            int tBattleClawCount = countWorkingMisc(MiscType.F_BATTLE_CLAW);
            switch (getWeightClass()) {
                case EntityWeightClass.WEIGHT_ULTRA_LIGHT:
                case EntityWeightClass.WEIGHT_LIGHT:
                    if ((tArmoredGloveCount > 1)
                          || (tBasicManipulatorCount > 0)
                          || (tBattleClawCount > 0)) {
                        return true;
                    }
                    break;
                case EntityWeightClass.WEIGHT_MEDIUM:
                case EntityWeightClass.WEIGHT_HEAVY:
                    if ((tBasicManipulatorCount > 0) || (tBattleClawCount > 0)) {
                        return true;
                    }
                    break;
                case EntityWeightClass.WEIGHT_ASSAULT:
                default:
                    return false;
            }
        }
        return false;
    }

    @Override
    public double getWeight() {
        // If following Total Warfare rules each BA trooper will weigh a ton for transport purposes. Following
        // Tactical Operations gives us a more realistic weight per trooper
        if ((game != null) && game.getOptions().booleanOption(OptionsConstants.ADVANCED_TAC_OPS_BA_WEIGHT)) {
            return getTrooperTon();
        } else {
            return squadSize;
        }
    }

    public double getAlternateWeight() {
        return getTrooperTon();
    }

    private double getTrooperTon() {
        return switch (getWeightClass()) {
            case EntityWeightClass.WEIGHT_ULTRA_LIGHT -> squadSize * 0.25;
            case EntityWeightClass.WEIGHT_LIGHT -> squadSize * 0.5;
            case EntityWeightClass.WEIGHT_MEDIUM -> squadSize * 1.0;
            case EntityWeightClass.WEIGHT_HEAVY -> squadSize * 1.5;
            case EntityWeightClass.WEIGHT_ASSAULT -> squadSize * 2.0;
            default -> squadSize;
        };
    }

    @Override
    public int getWeaponArc(int weaponNumber) {
        return Compute.ARC_360;
    }

    @Override
    public boolean isHardenedArmorDamaged(HitData hit) {
        return false;
    }

    public void setIsExoskeleton(boolean exoskeleton) {
        this.exoskeleton = exoskeleton;
    }

    public boolean isExoskeleton() {
        return exoskeleton;
    }

    @Override
    public boolean isCrippled() {
        double activeTroopPercent = (double) getNumberActiveTroopers() / getSquadSize();
        if (activeTroopPercent < 0.5) {
            logger.debug("{} CRIPPLED: Only {} troops remaining.",
                  getDisplayName(),
                  NumberFormat.getPercentInstance().format(activeTroopPercent));
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean isDmgHeavy() {
        return (((double) getNumberActiveTroopers() / getSquadSize()) < 0.67);
    }

    @Override
    public boolean isDmgModerate() {
        return (((double) getNumberActiveTroopers() / getSquadSize()) < 0.75);
    }

    @Override
    public boolean isDmgLight() {
        return (((double) getNumberActiveTroopers() / getSquadSize()) < 0.9);
    }

    public int calculateSwarmDamage() {
        int damage = 0;
        for (Mounted<?> m : getWeaponList()) {
            WeaponType weaponType;
            if (m.getType() instanceof WeaponType) {
                weaponType = (WeaponType) m.getType();
                if (weaponType.hasFlag(WeaponType.F_MISSILE)) {
                    continue;
                }
                if (m.isBodyMounted()) {
                    continue;
                }
                if (weaponType instanceof InfantryWeapon) {
                    continue;
                }
                if (weaponType instanceof InfantryAttack) {
                    continue;
                }
                int addToDamage = weaponType.getDamage(0);
                if (addToDamage < 0) {
                    continue;
                }
                // if it's a squad mounted weapon, each trooper hits
                if (m.getLocation() == BattleArmor.LOC_SQUAD) {
                    addToDamage *= getShootingStrength();
                }
                damage += addToDamage;
            }
        }
        if (hasMyomerBooster()) {
            damage += getSquadSize() * 2;
        }

        // we only track vibro claws at the squad level, so we have either 0, 1 or 2.
        // See TW page 223.
        damage += getVibroClaws();

        return damage;
    }

    @Override
    public long getEntityType() {
        return Entity.ETYPE_INFANTRY | Entity.ETYPE_BATTLEARMOR;
    }

    public int getMaximumJumpMP() {
        return getMaximumJumpMP(false);
    }

    /**
     * Returns the maximum jump MP that this BA can have.
     *
     * @param ignoreEquipment If true, bonuses from equipment like partial wing and jump booster are ignored. This is
     *                        important for construction purposes, where we shouldn't allow the JSpinner to select these
     *                        values.
     *
     */
    public int getMaximumJumpMP(boolean ignoreEquipment) {
        if (chassisType == CHASSIS_TYPE_QUAD) {
            return 0;
        }
        int max = 2;
        if (getMovementMode() == EntityMovementMode.INF_UMU) {
            if (getWeightClass() <= EntityWeightClass.WEIGHT_LIGHT) {
                max = 5;
            } else if (getWeightClass() == EntityWeightClass.WEIGHT_MEDIUM) {
                max = 4;
            } else if (getWeightClass() == EntityWeightClass.WEIGHT_HEAVY) {
                max = 3;
            }
        } else if (getMovementMode() == EntityMovementMode.VTOL) {
            if (getWeightClass() == EntityWeightClass.WEIGHT_ULTRA_LIGHT) {
                max = 7;
            } else if (getWeightClass() == EntityWeightClass.WEIGHT_LIGHT) {
                max = 6;
            } else if (getWeightClass() == EntityWeightClass.WEIGHT_MEDIUM) {
                max = 5;
            } else {
                max = 0;
            }
        } else {
            if (getWeightClass() < EntityWeightClass.WEIGHT_HEAVY) {
                max = 3;
            }
        }

        // Partial wings and jump boosters add 1 jump MP and can increase it
        // over the max, and they cannot be used together
        if (!ignoreEquipment
              && (hasWorkingMisc(MiscType.F_JUMP_BOOSTER)
              || hasWorkingMisc(MiscType.F_PARTIAL_WING))) {
            max++;
        }

        return max;
    }

    public int getMaximumWalkMP() {
        int max = 2;
        if (getWeightClass() < EntityWeightClass.WEIGHT_HEAVY) {
            max = 3;
        }

        if (chassisType == CHASSIS_TYPE_QUAD) {
            max += 2;
        }

        // Mechanical jump boosters add 1 MP and can increase it over the max
        if (hasWorkingMisc(MiscType.F_MECHANICAL_JUMP_BOOSTER)) {
            max++;
        }

        if (hasMyomerBooster()) {
            switch (getWeightClass()) {
                case EntityWeightClass.WEIGHT_ULTRA_LIGHT:
                case EntityWeightClass.WEIGHT_LIGHT:
                case EntityWeightClass.WEIGHT_MEDIUM:
                    max += 2;
                    break;
                case EntityWeightClass.WEIGHT_HEAVY:
                case EntityWeightClass.WEIGHT_ASSAULT:
                    max++;
                    break;
            }
        }

        return max;
    }

    public int getMaximumArmorPoints() {
        return switch (getWeightClass()) {
            case EntityWeightClass.WEIGHT_ULTRA_LIGHT -> 2;
            case EntityWeightClass.WEIGHT_LIGHT -> 6;
            case EntityWeightClass.WEIGHT_MEDIUM -> 10;
            case EntityWeightClass.WEIGHT_HEAVY -> 14;
            case EntityWeightClass.WEIGHT_ASSAULT -> 18;
            default -> 0;
        };
    }

    @Override
    public void setArmorType(int armType) {
        for (int i = 0; i < 7; i++) {
            armorType[i] = armType;
        }

        // Set some special state for certain armor types
        if (armType == EquipmentType.T_ARMOR_BA_STEALTH_BASIC) {
            isStealthy = true;
            shortStealthMod = 0;
            mediumStealthMod = 1;
            longStealthMod = 2;
            stealthName = BattleArmor.BASIC_STEALTH_ARMOR;
        } else if (armType == EquipmentType.T_ARMOR_BA_STEALTH_PROTOTYPE) {
            isStealthy = true;
            shortStealthMod = 0;
            mediumStealthMod = 1;
            longStealthMod = 2;
            stealthName = BattleArmor.STEALTH_PROTOTYPE;
        } else if (armType == EquipmentType.T_ARMOR_BA_STEALTH) {
            isStealthy = true;
            shortStealthMod = 1;
            mediumStealthMod = 1;
            longStealthMod = 2;
            stealthName = BattleArmor.STANDARD_STEALTH_ARMOR;
        } else if (armType == EquipmentType.T_ARMOR_BA_STEALTH_IMP) {
            isStealthy = true;
            shortStealthMod = 1;
            mediumStealthMod = 2;
            longStealthMod = 3;
            stealthName = BattleArmor.IMPROVED_STEALTH_ARMOR;
        } else if (armType == EquipmentType.T_ARMOR_BA_MIMETIC) {
            isMimetic = true;
            stealthName = BattleArmor.MIMETIC_ARMOR;
        }
    }

    public int getArmCrits() {
        if (getChassisType() == CHASSIS_TYPE_QUAD) {
            return 0;
        }

        return switch (getWeightClass()) {
            case EntityWeightClass.WEIGHT_ULTRA_LIGHT, EntityWeightClass.WEIGHT_LIGHT -> 2;
            case EntityWeightClass.WEIGHT_MEDIUM, EntityWeightClass.WEIGHT_HEAVY -> 3;
            default -> 4;
        };
    }

    public int getBodyCrits() {
        if (getChassisType() == CHASSIS_TYPE_QUAD) {
            int turret = 0;
            if (getTurretCapacity() > 0) {
                turret = 1;
                if (hasModularTurretMount()) {
                    turret++;
                }
            }

            return switch (getWeightClass()) {
                case EntityWeightClass.WEIGHT_ULTRA_LIGHT -> 0;
                case EntityWeightClass.WEIGHT_LIGHT -> 5 - turret;
                case EntityWeightClass.WEIGHT_MEDIUM -> 7 - turret;
                case EntityWeightClass.WEIGHT_HEAVY -> 9 - turret;
                default -> 11 - turret;
            };
        } else {
            return switch (getWeightClass()) {
                case EntityWeightClass.WEIGHT_ULTRA_LIGHT -> 2;
                case EntityWeightClass.WEIGHT_LIGHT, EntityWeightClass.WEIGHT_MEDIUM -> 4;
                default -> 6;
            };
        }
    }

    public int getTurretCapacity() {
        return turretSize;
    }

    public void setTurretSize(int capacity) {
        turretSize = capacity;
    }

    public boolean hasModularTurretMount() {
        return modularTurret;
    }

    public void setModularTurret(boolean modular) {
        modularTurret = modular;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public int getTotalCrits() {
        return (getArmCrits() * 2) + getBodyCrits() + getTurretCapacity();
    }

    public int getNumCrits(int loc) {
        if (loc == MOUNT_LOC_BODY) {
            return getBodyCrits();
        } else if ((loc == MOUNT_LOC_LEFT_ARM) || (loc == MOUNT_LOC_RIGHT_ARM)) {
            return getArmCrits();
        } else if (loc == MOUNT_LOC_TURRET) {
            return getTurretCapacity();
        } else {
            return 0;
        }
    }

    /**
     * Returns the number of allowed anti-mek weapons the supplied location can mount. The body can mount a set number
     * of anti-mek weapons and a set number of anti-personnel, however for the arms can mount 2 AP or 1 AP and 1 AM.
     *
     */
    public int getNumAllowedAntiMekWeapons(int loc) {
        if ((loc == MOUNT_LOC_LEFT_ARM) || (loc == MOUNT_LOC_RIGHT_ARM)) {
            return 1;
        } else if ((loc == MOUNT_LOC_BODY) || (loc == MOUNT_LOC_TURRET)) {
            if (getChassisType() == CHASSIS_TYPE_QUAD) {
                return 4;
            } else {
                return 2;
            }
        } else {
            return 0;
        }
    }

    /**
     * Returns the number of allowed anti-personnel weapons the location can mount. The body can mount a set number of
     * anti-mek weapons and a set number of anti-personnel, however the arms can mount 2 AP or 1 AP and 1 AM.
     *
     */
    public int getNumAllowedAntiPersonnelWeapons(int loc, int trooper) {
        if ((loc == MOUNT_LOC_LEFT_ARM) || (loc == MOUNT_LOC_RIGHT_ARM)) {
            boolean hasAntiMek = false;
            for (Mounted<?> m : getWeaponList()) {
                if (!m.getType().hasFlag(WeaponType.F_INFANTRY)
                      && (m.getBaMountLoc() == loc)
                      && ((m.getLocation() == LOC_SQUAD) || (m.getLocation() == trooper))) {
                    hasAntiMek = true;
                }
            }
            if (hasAntiMek) {
                return 1;
            } else {
                return 2;
            }
        } else if (loc == MOUNT_LOC_BODY) {
            if (getChassisType() == CHASSIS_TYPE_QUAD) {
                return 4;
            } else {
                return 2;
            }
        } else {
            return 0;
        }
    }

    /**
     * Determines whether this Battle Armor squad is permitted to carry Disposable Weapons (TO:AuE p.116, Corrected
     * Sixth Printing). A suit may only carry Disposable Weapons if it is also equipped with an anti-personnel weapon
     * mount or two armored gloves. Note that armored gloves themselves carry the {@link MiscType#F_AP_MOUNT} flag, so
     * a dedicated AP mount is identified as an {@code F_AP_MOUNT} item that is not an armored glove.
     *
     * @return {@code true} if this squad may carry Disposable Weapons
     */
    public boolean canCarryDisposableWeapons() {
        boolean hasAntiPersonnelMount = getMisc().stream()
              .map(Mounted::getType)
              .anyMatch(type -> type.hasFlag(MiscType.F_AP_MOUNT) && !type.hasFlag(MiscType.F_ARMORED_GLOVE));
        boolean hasTwoArmoredGloves = countWorkingMisc(MiscType.F_ARMORED_GLOVE) >= 2;
        return hasAntiPersonnelMount || hasTwoArmoredGloves;
    }

    /**
     * Convenience method for determining if the BA has magnetic clamps.
     *
     * @return true if the unit has at least one magnetic clamp, else false
     */
    public boolean hasMagneticClamps() {
        return countWorkingMisc(MiscType.F_MAGNETIC_CLAMP) > 0;
    }

    /**
     * Returns the <code>EquipmentType</code> internal name for the manipulator mounted in the left arm of this
     * <code>BattleArmor</code> squad.
     *
     */
    public String getLeftManipulatorName() {
        Mounted<?> m = getLeftManipulator();
        if (m == null) {
            return MANIPULATOR_TYPE_STRINGS[MANIPULATOR_NONE];
        } else {
            return m.getType().getInternalName();
        }
    }

    /**
     * Returns the <code>EquipmentType</code> internal name for the manipulator mounted in the right arm of this
     * <code>BattleArmor</code> squad.
     *
     */
    public String getRightManipulatorName() {
        Mounted<?> m = getRightManipulator();
        if (m == null) {
            return MANIPULATOR_TYPE_STRINGS[MANIPULATOR_NONE];
        } else {
            return m.getType().getInternalName();
        }
    }

    /**
     * Returns the Mounted for the manipulator in the given location of this BattleArmor squad or null if there is none.
     * Note that the location should be MOUNT_LOC_LEFT_ARM or MOUNT_LOC_RIGHT_ARM.
     *
     * @throws IllegalArgumentException for locations that are not one of the arms
     */
    public MiscMounted getManipulator(int mountLocation) {
        if (mountLocation != MOUNT_LOC_RIGHT_ARM && mountLocation != MOUNT_LOC_LEFT_ARM) {
            throw new IllegalArgumentException("Invalid mount location");
        }
        return getMisc().stream()
              .filter(m -> m.getType().hasFlag(MiscType.F_BA_MANIPULATOR))
              .filter(m -> m.getBaMountLoc() == mountLocation)
              .findFirst().orElse(null);
    }

    /**
     * Returns the <code>Mounted</code> for the manipulator mounted in the left arm of this <code>BattleArmor</code>
     * squad.
     */
    public Mounted<?> getLeftManipulator() {
        return getManipulator(MOUNT_LOC_LEFT_ARM);
    }

    /**
     * Returns the <code>Mounted</code> for the manipulator mounted in the right arm of this <code>BattleArmor</code>
     * squad.
     */
    public Mounted<?> getRightManipulator() {
        return getManipulator(MOUNT_LOC_RIGHT_ARM);
    }

    public boolean isClanExoWithoutHarJel() {
        return clanExoWithoutHarJel;
    }

    public void setClanExoWithoutHarJel(boolean clanExoWithoutHarJel) {
        this.clanExoWithoutHarJel = clanExoWithoutHarJel;
    }

    /**
     * Whether this squad's suits seal themselves with HarJel because of how they were built, rather than because a
     * HarJel system was mounted in a location.
     * <p>
     * Clan power armor and battle armor of 401 kilograms or more incorporate HarJel automatically, as do Clan
     * exoskeletons built on a Clan chassis (TechManual 8th printing, p.256). Only an exoskeleton may decline it, and
     * it does so to buy the lighter Inner Sphere chassis instead, which is what {@link #isClanExoWithoutHarJel()}
     * records.
     *
     * @return {@code true} if every suit in this squad is HarJel-sealed by construction
     */
    public boolean hasHarJelByConstruction() {
        if (!isClan()) {
            return false;
        }
        boolean isExoskeletonOnInnerSphereChassis = isExoskeleton() && isClanExoWithoutHarJel();
        return !isExoskeletonOnInnerSphereChassis;
    }

    /**
     * Whether the suit in the given location is sealed by HarJel, whether it mounts a HarJel system or is one of the
     * Clan designs that incorporate HarJel by construction.
     *
     * @param location the trooper location to check
     *
     * @return {@code true} if that suit reseals itself
     */
    public boolean hasHarJelProtection(int location) {
        return hasHarJelIn(location) || hasHarJelByConstruction();
    }

    @Override
    public String getLocationDamage(int loc) {
        StringBuilder toReturn = new StringBuilder();
        if (getInternal(loc) < 0) {
            return toReturn.toString();
        }
        boolean first = true;
        for (Mounted<?> m : getEquipment()) {
            if (m.isMissingForTrooper(loc)) {
                if (!first) {
                    toReturn.append(", ");
                }
                toReturn.append(m.getName());
                first = false;
            }
        }
        return toReturn.toString();
    }

    @Override
    public int getSpriteDrawPriority() {
        return 2;
    }

    @Override
    public boolean isBattleArmor() {
        return true;
    }

    // BA index 0 appears to be a dump slot
    @Override
    public int firstArmorIndex() {
        return 1;
    }

    @Override
    public int getGenericBattleValue() {
        return (int) Math.round(Math.exp(3.157 + 1.514 * Math.log(getWeight())));
    }

    @Override
    public boolean isCarryableObject() {
        return (game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_PICKING_UP_AND_THROWING_UNITS));
    }

    @Override
    public CarriedObjectDamageAllocation getCarriedObjectDamageAllocation() {
        return CarriedObjectDamageAllocation.ARM_HIT;
    }

    @Override
    public int targetForArmHitToHitCarriedObject() {
        return 5;
    }

    /**
     * Returns true when the entity has a MiscType equipment of the given internalName, regardless of its state, in the
     * given mount location (arm/body...). When available, use EquipmentTypeLookup internal names (or add one when it is
     * not yet used for a MiscType). Note that any internal name, even of weapons, can be given but this method only
     * searches misc equipment and will not find weapons.
     *
     * @param internalName The internal name of the misc, e.g. EquipmentTypeLookup.BA_MYOMER_BOOSTER
     * @param location     The location, e.g. BattleArmor.MOUNT_LOC_LEFT_ARM
     *
     * @return True when the entity has a MiscType equipment of the given internalName in the given location
     *
     * @see MiscType
     * @see EquipmentTypeLookup
     */
    public boolean hasMiscInMountLocation(String internalName, int location) {
        return miscList.stream()
              .filter(misc -> misc.getBaMountLoc() == location)
              .anyMatch(misc -> misc.is(internalName));
    }


    @Override
    public boolean canChangeSecondaryFacing() {
        return !getAlreadyTwisted();
    }

    @Override
    public boolean isSecondaryArcWeapon(int wn) {
        return false;
    }

    @Override
    public boolean isLocationProhibited(Coords c, int testBoardId, int currElevation) {
        if (!game.hasBoardLocation(c, testBoardId)) {
            return true;
        }

        Hex hex = game.getHex(c, testBoardId);
        // Taharqa: waiting to hear back from Welshie, but I am going to assume that
        // units pulling artillery
        // should be treated as wheeled rather than motorized because otherwise
        // mechanized units face fewer
        // terrain restrictions when pulling field artillery

        if (hex.containsAnyTerrainOf(Terrains.IMPASSABLE, Terrains.MAGMA)) {
            return true;
        }
        if (hex.containsTerrain(Terrains.SPACE) && doomedInSpace()) {
            return true;
        }

        if (isHidden()) {
            if ((hex.containsTerrain(Terrains.PAVEMENT) || hex.containsTerrain(Terrains.ROAD)) &&
                  (!hex.containsTerrain(Terrains.BUILDING) && !hex.containsTerrain(Terrains.RUBBLE))) {
                return true;
            }
            if ((hex.terrainLevel(Terrains.BRIDGE_ELEV) == currElevation) && hex.containsTerrain(Terrains.BRIDGE)) {
                return true;
            }
            if (hex.containsTerrain(Terrains.WATER) && (currElevation == 0)) {
                return true;
            }
        }

        if (getMovementMode().isHover()) {
            if (hex.containsTerrain(Terrains.WOODS) ||
                  hex.containsTerrain(Terrains.JUNGLE) ||
                  (hex.terrainLevel(Terrains.ROUGH) > 1) ||
                  (hex.terrainLevel(Terrains.RUBBLE) > 5)) {
                return true;
            }
        }

        if ((hex.terrainLevel(Terrains.WATER) <= 0) &&
              getMovementMode().isSubmarine() ) {
            return true;
        }

        // Below the surface means under water, unless the hex has a basement that deep (TW p. 179)
        if ((currElevation < 0) && !hex.isBasementLevel(currElevation)) {
            if (!getMovementMode().isUMUInfantry() && !getMovementMode().isSubmarine()) {
                return true;
            }
        }

        if (hex.hasDepth1WaterOrDeeper() && !hex.containsTerrain(Terrains.ICE)) {
            return !getMovementMode().isHover() &&
                  !getMovementMode().isUMUInfantry() &&
                  !getMovementMode().isSubmarine() &&
                  !getMovementMode().isVTOL();
        }
        return false;
    }
}
