/*
 * Copyright (C) 2000-2011 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2011-2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.bot.princess;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.*;

import jakarta.annotation.Nullable;
import megamek.client.bot.princess.coverage.Builder;
import megamek.common.Hex;
import megamek.common.HexTarget;
import megamek.common.LosEffects;
import megamek.common.Messages;
import megamek.common.PartialCover;
import megamek.common.Player;
import megamek.common.RangeType;
import megamek.common.TargetRollModifier;
import megamek.common.ToHitData;
import megamek.common.actions.ClubAttackAction;
import megamek.common.actions.EntityAction;
import megamek.common.actions.FindClubAction;
import megamek.common.actions.RepairWeaponMalfunctionAction;
import megamek.common.actions.SearchlightAttackAction;
import megamek.common.actions.SpotAction;
import megamek.common.actions.UnjamTurretAction;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.actions.compute.ComputeEnvironmentalToHitMods;
import megamek.common.annotations.StaticWrapper;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.compute.ComputeArc;
import megamek.common.enums.GamePhase;
import megamek.common.enums.VariableRangeTargetingMode;
import megamek.common.equipment.*;
import megamek.common.equipment.enums.BombType;
import megamek.common.equipment.enums.BombType.BombTypeEnum;
import megamek.common.game.Game;
import megamek.common.moves.MovePath;
import megamek.common.moves.MoveStep;
import megamek.common.options.OptionsConstants;
import megamek.common.pathfinder.AeroGroundPathFinder;
import megamek.common.planetaryConditions.IlluminationLevel;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.rolls.TargetRoll;
import megamek.common.rules.totalwarfare.TWRulesManager;
import megamek.common.units.*;
import megamek.common.weapons.Weapon;
import megamek.common.weapons.attacks.StopSwarmAttack;
import megamek.common.weapons.capitalWeapons.CapitalMissileWeapon;
import megamek.common.weapons.infantry.InfantryWeapon;
import megamek.common.weapons.missiles.MMLWeapon;
import megamek.logging.MMLogger;
import org.apache.logging.log4j.Level;

/**
 * FireControl selects which weapons a unit wants to fire and at whom Pay attention to the difference between "guess"
 * and "get". Guess will be much faster, but inaccurate
 */
public class FireControl {
    private final static MMLogger LOGGER = MMLogger.create(FireControl.class);

    // A unit whose best firing plan does less than this much expected damage will spot for indirect fire instead of
    // taking the near-worthless shot (when it has a target in line of sight). Package-visible so Princess applies the
    // same threshold when choosing spotting over firing. Tunable; full payoff-based selection is tracked as P009.
    static final double MIN_USEFUL_FIRING_DAMAGE = 1.0;

    protected static final double DAMAGE_UTILITY = 1.0;
    protected static final double CRITICAL_UTILITY = 10.0;
    protected static final double KILL_UTILITY = 50.0;
    protected static final double OVERHEAT_DISUTILITY = 5.0;
    protected static final double OVERHEAT_DISUTILITY_AERO = 50.0; // Aero's *really* don't want to overheat.

    // Heat level at which standard Triple-Strength Myomer activates (+2 walk MP, double physical damage).
    protected static final int TSM_DESIRED_HEAT = 9;
    // Highest end-of-turn heat a heat-activated TSM Mek is allowed to fire toward without the overheat
    // penalty. Chosen to keep TSM active (heat >= TSM_DESIRED_HEAT) while staying below the 14-heat
    // shutdown roll, so the Mek can reach and hold the activation band without being pulled back. Tunable.
    protected static final int TSM_HEAT_CEILING = 13;
    // Utility a TSM Mek gains for a firing plan that switches TSM on. Tunable; sized to outweigh a few
    // points of overheat disutility so the Mek will run up to TSM_DESIRED_HEAT to activate it.
    protected static final double TSM_ACTIVATION_UTILITY = 20.0;
    protected static final double EJECTED_PILOT_DISUTILITY = 1000.0;
    protected static final double CIVILIAN_TARGET_DISUTILITY = 250.0;
    protected static final double TARGET_HP_FRACTION_DEALT_UTILITY = -30.0;

    private static final double TARGET_POTENTIAL_DAMAGE_UTILITY = 1.0;
    static final double COMMANDER_UTILITY = 0.5;
    static final double SUB_COMMANDER_UTILITY = 0.25;
    static final double STRATEGIC_TARGET_UTILITY = 0.5;
    /** The fire bonus for a priority target at the default target priority, 3. */
    static final double PRIORITY_TARGET_UTILITY = 0.25;
    /** How much each step of target priority away from 3 adds or takes off the bonus: 2 is +35%, 5 is +5%. */
    static final double PRIORITY_TARGET_UTILITY_STEP = 0.10;
    /**
     * How far priority 1 sits above the enemy-commander bonus. A player marking a unit "shoot this first" outranks the
     * bot's own preference for the enemy commander, C3 master or initiative leader (user decision, #9174).
     */
    static final double PRIORITY_ONE_MARGIN_OVER_COMMANDER = 0.05;
    /** What {@link #calcDamageAllocationUtility} returns for a target already expected to be destroyed. */
    private static final double ALREADY_DESTROYED_OVERKILL = 100;

    static final String TH_WOODS = "woods";
    static final String TH_SMOKE = "smoke";
    static final String TH_PHY_BASE = "base";
    static final String TH_GUNNERY = "gunnery skill";
    static final String TH_SENSORS = "attacker sensors damaged";
    static final String TH_MINIMUM_RANGE = "Minimum Range";
    static final String TH_HEAT = "heat";
    static final String TH_WEAPON_MOD = "weapon to-hit";
    static final String TH_AMMO_MOD = "ammunition to-hit modifier";
    static final String TH_TAR_EVADING = "target evading";
    static final TargetRollModifier TH_ATT_PRONE = new TargetRollModifier(2, "attacker prone");
    static final TargetRollModifier TH_TAR_IMMOBILE = new TargetRollModifier(-4, "target immobile");
    static final TargetRollModifier TH_TAR_SKID = new TargetRollModifier(2, "target skidded");
    static final TargetRollModifier TH_TAR_NO_MOVE = new TargetRollModifier(1, "target didn't move");
    static final TargetRollModifier TH_TAR_SPRINT = new TargetRollModifier(-1, "target sprinted");
    static final TargetRollModifier TH_TAR_AERO_NOE_ADJ = new TargetRollModifier(1, "NOE aero adjacent flight path");
    static final TargetRollModifier TH_TAR_AERO_NOE = new TargetRollModifier(3, "NOE aero non-adjacent flight path");
    static final TargetRollModifier TH_TAR_PRONE_RANGE = new TargetRollModifier(1, "target prone and at range");
    static final TargetRollModifier TH_TAR_PRONE_ADJ = new TargetRollModifier(-2, "target prone and adjacent");
    static final TargetRollModifier TH_TAR_BA = new TargetRollModifier(1, "battle armor target");
    static final TargetRollModifier TH_TAR_MW = new TargetRollModifier(2, "ejected MekWarrior target");
    static final TargetRollModifier TH_TAR_INF = new TargetRollModifier(1, "infantry target");
    static final TargetRollModifier TH_ANTI_AIR = new TargetRollModifier(-2, "anti-aircraft quirk");
    static final TargetRollModifier TH_INDUSTRIAL = new TargetRollModifier(1,
          "industrial cockpit without advanced fire control");
    static final TargetRollModifier TH_PRIMITIVE_INDUSTRIAL = new TargetRollModifier(2,
          "primitive industrial cockpit without advanced fire control");
    static final TargetRollModifier TH_TAR_SUPER = new TargetRollModifier(-1, "superheavy target");
    static final TargetRollModifier TH_TAR_GROUND_DS = new TargetRollModifier(-4, "grounded DropShip target");
    static final TargetRollModifier TH_TAR_LOW_PROFILE = new TargetRollModifier(1, "narrow/low profile target");
    static final TargetRollModifier TH_PHY_NOT_MEK = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "non-Meks don't make physical attacks");
    static final TargetRollModifier TH_PHY_TOO_FAR = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "target not adjacent");
    static final TargetRollModifier TH_NULL_POSITION = new TargetRollModifier(TargetRoll.AUTOMATIC_FAIL,
          "null position");
    static final TargetRollModifier TH_RNG_TOO_FAR = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "target beyond max range");
    static final TargetRollModifier TH_PHY_NOT_IN_ARC = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "target not in arc");
    static final TargetRollModifier TH_PHY_TOO_MUCH_ELEVATION = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "target elevation not in range");
    static final TargetRollModifier TH_PHY_P_TAR_PRONE = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "can't punch while prone");
    static final TargetRollModifier TH_PHY_NO_CLUB = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "no physical weapon given");
    static final TargetRollModifier TH_PHY_P_TAR_INF = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "can't punch infantry");
    static final TargetRollModifier TH_PHY_P_NO_ARM = new TargetRollModifier(TargetRoll.IMPOSSIBLE, "Your arm's off!");
    static final TargetRollModifier TH_PHY_P_NO_SHOULDER = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "shoulder destroyed");
    static final TargetRollModifier TH_PHY_P_UPPER_ARM = new TargetRollModifier(2, "upper arm actuator destroyed");
    static final TargetRollModifier TH_PHY_P_LOWER_ARM = new TargetRollModifier(2,
          "lower arm actuator missing or destroyed");
    static final TargetRollModifier TH_PHY_P_HAND = new TargetRollModifier(1, "hand actuator missing or destroyed");
    static final TargetRollModifier TH_PHY_K_PRONE = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "can't kick while prone");
    static final TargetRollModifier TH_PHY_K_INF = new TargetRollModifier(3, "kicking infantry");
    static final TargetRollModifier TH_PHY_K_INF_RNG = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "Infantry too far away");
    static final TargetRollModifier TH_PHY_K_HIP = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "can't kick with broken hip");
    static final TargetRollModifier TH_PHY_K_UPPER_LEG = new TargetRollModifier(2, "upper leg actuator destroyed");
    static final TargetRollModifier TH_PHY_K_LOWER_LEG = new TargetRollModifier(2, "lower leg actuator destroyed");
    static final TargetRollModifier TH_PHY_K_FOOT = new TargetRollModifier(1, "foot actuator destroyed");
    static final TargetRollModifier TH_PHY_LIGHT = new TargetRollModifier(-2, "weight class attack modifier");
    static final TargetRollModifier TH_PHY_MEDIUM = new TargetRollModifier(-1, "weight class attack modifier");
    static final TargetRollModifier TH_PHY_SUPER = new TargetRollModifier(1, "superheavy attacker");
    static final TargetRollModifier TH_PHY_EASY_PILOT = new TargetRollModifier(-1, "easy to pilot quirk");
    static final TargetRollModifier TH_PHY_P_NO_ARMS_QUIRK = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "no/minimal arms quirk");
    static final TargetRollModifier TH_WEAPON_CANNOT_FIRE = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "weapon cannot fire");
    static final TargetRollModifier TH_WEAPON_NO_AMMO = new TargetRollModifier(TargetRoll.IMPOSSIBLE, "ammo is gone");
    static final TargetRollModifier TH_WEAPON_PRONE_ARMLESS = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "prone and missing an arm");
    static final TargetRollModifier TH_WEAPON_ARM_PROP = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "using arm as prop");
    static final TargetRollModifier TH_WEAPON_PRONE_LEG = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "prone leg weapon");
    static final TargetRollModifier TH_WEAPON_ADA = new TargetRollModifier(-2,
          "Air-Defense Arrow IV vs airborne target");
    static final TargetRollModifier TH_WEAPON_FLAK = new TargetRollModifier(-2, "Flak vs airborne target");
    static final TargetRollModifier TH_WEAPON_FLAK_HAG = new TargetRollModifier(-3,
          "HAG Flak vs airborne target");
    static final TargetRollModifier TH_APOLLO = new TargetRollModifier(-1, "Apollo FCS");
    static final TargetRollModifier TH_WEAPON_NO_ARC = new TargetRollModifier(TargetRoll.IMPOSSIBLE, "not in arc");
    static final TargetRollModifier TH_INF_ZERO_RNG = new TargetRollModifier(TargetRoll.AUTOMATIC_FAIL,
          "non-infantry shooting with zero range");
    static final TargetRollModifier TH_STOP_SWARM_INVALID = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "not swarming a Mek");
    static final TargetRollModifier TH_HOMING_TARGET_TAGGED = new TargetRollModifier(TargetRoll.AUTOMATIC_SUCCESS,
          "Homing Round on TAGged target");
    static final TargetRollModifier TH_HOMING_TARGET_UNTAGGED = new TargetRollModifier(TargetRoll.AUTOMATIC_FAIL,
          "Homing Round without TAG support");
    static final TargetRollModifier TH_SWARM_STOPPED = new TargetRollModifier(TargetRoll.AUTOMATIC_SUCCESS,
          "stops swarming");
    static final TargetRollModifier TH_OUT_OF_RANGE = new TargetRollModifier(TargetRoll.IMPOSSIBLE, "out of range");
    static final TargetRollModifier TH_OUT_OF_VISUAL = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "out of visual targeting range");
    static final TargetRollModifier TH_SHORT_RANGE = new TargetRollModifier(0, "Short Range");
    static final TargetRollModifier TH_MEDIUM_RANGE = new TargetRollModifier(2, "Medium Range");
    static final TargetRollModifier TH_LONG_RANGE = new TargetRollModifier(4, "Long Range");
    static final TargetRollModifier TH_EXTREME_RANGE = new TargetRollModifier(6, "Extreme Range");
    static final TargetRollModifier TH_TARGETING_COMP = new TargetRollModifier(-1, "targeting computer");
    static final TargetRollModifier TH_IMP_TARGETING_SHORT = new TargetRollModifier(-1,
          "improved targeting (short) quirk");
    static final TargetRollModifier TH_IMP_TARGETING_MEDIUM = new TargetRollModifier(-1,
          "improved targeting (medium) quirk");
    static final TargetRollModifier TH_IMP_TARGETING_LONG = new TargetRollModifier(-1,
          "improved targeting (long) quirk");
    static final TargetRollModifier TH_VAR_RNG_TARGETING_BONUS = new TargetRollModifier(-1,
          "variable range targeting quirk (bonus)");
    static final TargetRollModifier TH_VAR_RNG_TARGETING_PENALTY = new TargetRollModifier(1,
          "variable range targeting quirk (penalty)");
    static final TargetRollModifier TH_POOR_TARGETING_SHORT = new TargetRollModifier(1, "poor targeting (short) quirk");
    static final TargetRollModifier TH_POOR_TARGETING_MEDIUM = new TargetRollModifier(1,
          "poor targeting (medium) quirk");
    static final TargetRollModifier TH_POOR_TARGETING_LONG = new TargetRollModifier(1, "poor targeting (long) quirk");
    static final TargetRollModifier TH_ACCURATE_WEAPON = new TargetRollModifier(-1, "accurate weapon quirk");
    static final TargetRollModifier TH_INACCURATE_WEAPON = new TargetRollModifier(1, "inaccurate weapon quirk");
    static final TargetRollModifier TH_RNG_LARGE = new TargetRollModifier(-1, "target large vehicle or superheavy Mek");
    static final TargetRollModifier TH_AIR_STRIKE_PATH = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "target not under flight path");
    static final TargetRollModifier TH_AIR_STRIKE = new TargetRollModifier(2, "strike attack");
    static final TargetRollModifier TH_AAA_AT_GROUND_TARGET = new TargetRollModifier(+4,
          "AAA/LAA vs non-flying ground target");
    static final TargetRollModifier TH_AAA_TOO_LOW = new TargetRollModifier(+4, "AAA/LAA from below 4 Altitude");
    private static final TargetRollModifier TH_STABLE_WEAPON = new TargetRollModifier(1, "stabilized weapon quirk");
    private static final TargetRollModifier TH_PHY_LARGE = new TargetRollModifier(-2, "target large vehicle");
    static final TargetRollModifier TH_NO_TARGETS_IN_BLAST = new TargetRollModifier(TargetRoll.IMPOSSIBLE,
          "no targets in blast zone!");

    /**
     * The possible fire control types. If you're adding a new one, add it here then make sure to add it to
     * Princess.InitializeFireControls
     */
    public enum FireControlType {
        Basic,
        Infantry,
        MultiTarget,
        /**
         * Airborne aerospace units firing in an atmosphere, where the dead zone can make a shot illegal on
         * geometry alone.
         *
         * <p>Princess registers its ordinary {@link FireControl} here, so this slot changes nothing for it;
         * the slot exists so that CASPAR can replace atmospheric aerospace gunnery on its own.</p>
         */
        Aerospace
    }

    protected final Princess owner;

    // The most dangerous enemy's threat multiplier, worked out once per round and phase
    private int threatCacheRound = -1;
    private GamePhase threatCachePhase;
    private double highestThreatCache = 1.0;

    /**
     * Constructor
     *
     * @param owningPrincess The {@link Princess} bot that utilizes this class for computing firing solutions.
     */
    public FireControl(final Princess owningPrincess) {
        owner = owningPrincess;
    }

    /**
     * Returns the movement modifier calculated by
     * {@link Compute#getAttackerMovementModifier(Game, int, EntityMovementType)}.
     *
     * @param game            The current {@link Game}
     * @param shooterId       The ID of the unit doing the shooting.
     * @param shooterMoveType The {@link EntityMovementType} of the unit doing the shooting.
     *
     * @return The attacker movement modifier as a {@link ToHitData} object.
     */
    @StaticWrapper()
    protected ToHitData getAttackerMovementModifier(final Game game,
          final int shooterId,
          final EntityMovementType shooterMoveType) {
        return Compute.getAttackerMovementModifier(game, shooterId, shooterMoveType);
    }

    /**
     * Returns the {@link Coords} computed by {@link Compute#getClosestFlightPath(int, Coords, Entity)}.
     *
     * @param shooterPosition The shooter's position.
     * @param targetAero      The aero unit being attacked.
     *
     * @return The {@link Coords} from the target's flight path closest to the shooter.
     */
    @StaticWrapper
    Coords getNearestPointInFlightPath(final Coords shooterPosition, final IAero targetAero) {
        return Compute.getClosestFlightPath(-1, shooterPosition, (Entity) targetAero);
    }

    /**
     * Returns the movement modifier calculated by
     * {@link Compute#getTargetMovementModifier(int, boolean, boolean, Game)}
     *
     * @param hexesMoved           The number of hexes the target unit moved.
     * @param jumping              Set TRUE if the target jumped.
     * @param airborneNonAerospace Set TRUE if the target is a {@link VTOL} or other airborne, non-aerospace unit.
     * @param game                 The current {@link Game}
     *
     * @return The target movement modifier as a {@link ToHitData} object.
     */
    @StaticWrapper()
    protected ToHitData getTargetMovementModifier(final int hexesMoved,
          final boolean jumping,
          final boolean airborneNonAerospace,
          final Game game) {
        return Compute.getTargetMovementModifier(hexesMoved, jumping, airborneNonAerospace, game);
    }

    /**
     * Gets the toHit modifier common to both weapon and physical attacks
     *
     * @param shooter      The unit doing the shooting.
     * @param shooterState The state of the unit doing the shooting.
     * @param target       Who is being shot at.
     * @param targetState  The state of the target.
     * @param distance     Distance between shooter and target.
     * @param game         The current {@link Game}
     *
     * @return The estimated to hit modifiers.
     */
    ToHitData guessToHitModifierHelperForAnyAttack(final Entity shooter,
          @Nullable EntityState shooterState,
          final Targetable target,
          @Nullable EntityState targetState,
          final int distance,
          final Game game) {

        if (shooterState == null) {
            shooterState = new EntityState(shooter);
        }
        if (targetState == null) {
            targetState = new EntityState(target);
        }

        // Can't shoot if one of us has not got a position (n.b.: off-board units have positions, but not hexes).
        if ((shooterState.getPosition() == null) || (targetState.getPosition() == null)) {
            return new ToHitData(TH_NULL_POSITION);
        }

        // For now, can't shoot if not on the same board
        if (shooter.getBoardId() != target.getBoardId()) {
            return new ToHitData(TH_RNG_TOO_FAR);
        }

        // Is the target in range at all?
        final int maxRange = owner.getMaxWeaponRange(shooter, target.isAirborne());
        if (distance > maxRange) {
            return new ToHitData(TH_RNG_TOO_FAR);
        }

        final int maxVisRange = game.getPlanetaryConditions().getVisualRange(shooter, shooter.isUsingSearchlight());
        if (distance > maxVisRange) {
            return new ToHitData(TH_OUT_OF_VISUAL);
        }

        final ToHitData toHitData = new ToHitData();

        // If people are moving or lying down, there are consequences
        toHitData.append(getAttackerMovementModifier(game, shooter.getId(), shooterState.getMovementType()));

        // Ground units attacking airborne aero's.
        if (!shooterState.isAero() && targetState.isAirborneAero()) {
            final IAero targetAero = (IAero) target;
            if (((Entity) targetAero).isNOE()) {
                final Coords closestInFlightPath = getNearestPointInFlightPath(shooterState.getPosition(), targetAero);
                final int aeroDistance = closestInFlightPath.distance(shooterState.getPosition());
                if (1 >= aeroDistance) {
                    toHitData.addModifier(TH_TAR_AERO_NOE_ADJ);
                } else {
                    toHitData.addModifier(TH_TAR_AERO_NOE);
                }
            }
        } else {
            // Now more inclusive VTOL/WiGE check, should cover VTOL CI/BA as well.
            toHitData.append(getTargetMovementModifier(targetState.getHexesMoved(), targetState.isJumping(),
                  target.isAirborneVTOLorWIGE(), game));
        }
        if (shooterState.isProne()) {
            toHitData.addModifier(TH_ATT_PRONE);
        }
        if (targetState.isImmobile() && !(target.isHexBeingBombed() || target.getTargetType() == Targetable.TYPE_SATURATION)) {
            toHitData.addModifier(TH_TAR_IMMOBILE);
        }
        if (game.getOptions().booleanOption(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_STANDING_STILL)
              && (EntityMovementType.MOVE_NONE == targetState.getMovementType())
              && !targetState.isImmobile()
              && !((target instanceof Infantry) || (target instanceof VTOL) ||
              (target.isBuildingEntityOrGunEmplacement()))) {
            toHitData.addModifier(TH_TAR_NO_MOVE);
        }

        // did the target sprint?
        if (EntityMovementType.MOVE_SPRINT == targetState.getMovementType()
              || EntityMovementType.MOVE_VTOL_SPRINT == targetState.getMovementType()) {
            toHitData.addModifier(TH_TAR_SPRINT);
        }

        // terrain modifiers, since "compute" won't let me do these remotely
        LosEffects los = LosEffects.calculateLOS(game, shooter, target);

        // We want to check the target hex _and_ the intervening hexes for woods, smoke, etc.
        final Hex targetHex = game.getBoard(target.getBoardId()).getHex(targetState.getPosition());
        int woodsLevel = targetHex.terrainLevel(Terrains.WOODS) +
              ((los.thruWoods()) ? los.getLightWoods() + los.getHeavyWoods() + los.getUltraWoods() : 0);
        if (targetHex.terrainLevel(Terrains.JUNGLE) > woodsLevel) {
            woodsLevel = targetHex.terrainLevel(Terrains.JUNGLE);
        }
        if (1 <= woodsLevel) {
            toHitData.addModifier(woodsLevel, TH_WOODS);
        }

        // final int smokeLevel = targetHex.terrainLevel(Terrains.SMOKE);
        final int smokeLevel = targetHex.terrainLevel(Terrains.SMOKE) +
              los.getLightSmoke() + los.getHeavySmoke();
        if (1 <= smokeLevel) {
            // Smoke level doesn't necessarily correspond to the to-hit modifier
            // even levels are light smoke, odd are heavy smoke
            toHitData.addModifier((smokeLevel % 2) + 1, TH_SMOKE);
        }

        if (targetState.isProne() && (1 < distance)) {
            toHitData.addModifier(TH_TAR_PRONE_RANGE);
        } else if (targetState.isProne() && (1 == distance)) {
            toHitData.addModifier(TH_TAR_PRONE_ADJ);
        }

        if (EntityMovementType.MOVE_SKID == targetState.getMovementType()) {
            toHitData.addModifier(TH_TAR_SKID);
        }

        final boolean isShooterInfantry = (shooter instanceof Infantry);
        if (!isShooterInfantry) {
            switch (target) {
                case BattleArmor ignored -> toHitData.addModifier(TH_TAR_BA);
                case EjectedCrew ignored -> toHitData.addModifier(TH_TAR_MW);
                case Infantry ignored -> toHitData.addModifier(TH_TAR_INF);
                default -> {
                }
            }
        }

        if (shooter.hasQuirk(OptionsConstants.QUIRK_POS_ANTI_AIR) &&
              (target.isAirborne() || target.isAirborneVTOLorWIGE())) {
            toHitData.addModifier(TH_ANTI_AIR);
        }

        if (shooter instanceof Mek shooterMek) {
            if (Mek.COCKPIT_PRIMITIVE_INDUSTRIAL == shooterMek.getCockpitType()) {
                toHitData.addModifier(TH_PRIMITIVE_INDUSTRIAL);
            } else if (!shooterMek.hasAdvancedFireControl()) {
                toHitData.addModifier(TH_INDUSTRIAL);
            }
        }

        if (target instanceof Mek targetMek) {
            if (Mek.COCKPIT_SUPERHEAVY == targetMek.getCockpitType() ||
                  Mek.COCKPIT_SUPERHEAVY_TRIPOD == targetMek.getCockpitType()) {
                toHitData.addModifier(TH_TAR_SUPER);
            }
        }

        if ((target instanceof Dropship) && !target.isAirborne()) {
            toHitData.addModifier(TH_TAR_GROUND_DS);
        }

        // Evading targets are harder to hit (TW p.111). Evasion is a property of the target, so it
        // is independent of where the shooter moves.
        if ((target instanceof Entity targetEntity) && targetEntity.isEvading()) {
            toHitData.addModifier(targetEntity.getEvasionBonus(), TH_TAR_EVADING);
        }

        return toHitData;
    }

    /**
     * Makes a rather poor guess as to what the to hit modifier will be with a physical attack.
     *
     * @param shooter      The unit doing the attacking.
     * @param shooterState The state of the unit doing the attacking.
     * @param target       Who is being attacked.
     * @param targetState  The state of the target.
     * @param attackType   The type of physical attack being made.
     * @param game         The current {@link Game}
     *
     * @return The estimated to hit modifiers.
     */
    ToHitData guessToHitModifierPhysical(final Entity shooter,
          @Nullable EntityState shooterState,
          final Targetable target,
          @Nullable EntityState targetState,
          final PhysicalAttackType attackType,
          final Game game) {
        return guessToHitModifierPhysical(shooter, shooterState, target, targetState, attackType, null, game);
    }

    /**
     * Makes a rather poor guess as to what the to hit modifier will be with a physical attack. This overload
     * also covers physical-weapon (club/hatchet/sword) attacks, for which the mounted weapon must be given.
     *
     * @param shooter      The unit doing the attacking.
     * @param shooterState The state of the unit doing the attacking.
     * @param target       Who is being attacked.
     * @param targetState  The state of the target.
     * @param attackType   The type of physical attack being made.
     * @param club         The physical weapon being swung; required for {@link PhysicalAttackType#WEAPON},
     *                     ignored otherwise.
     * @param game         The current {@link Game}
     *
     * @return The estimated to hit modifiers.
     */
    ToHitData guessToHitModifierPhysical(final Entity shooter,
          @Nullable EntityState shooterState,
          final Targetable target,
          @Nullable EntityState targetState,
          final PhysicalAttackType attackType,
          @Nullable final MiscMounted club,
          final Game game) {

        // todo frenzy (pg 144) & vehicle charges.
        // todo heat mods to piloting?

        if (!(shooter instanceof Mek shooterMek)) {
            return new ToHitData(TH_PHY_NOT_MEK);
        }

        if (shooterState == null) {
            shooterState = new EntityState(shooter);
        }
        if (targetState == null) {
            targetState = new EntityState(target);
        }

        // We can hit someone who isn't standing right next to us.
        final int distance = shooterState.getPosition().distance(targetState.getPosition());
        if (1 < distance) {
            return new ToHitData(TH_PHY_TOO_FAR);
        }

        // Get the general to hit modifiers.
        final ToHitData toHitData = new ToHitData();
        toHitData.append(guessToHitModifierHelperForAnyAttack(shooter, shooterState, target, targetState, distance,
              game));
        if (TargetRoll.IMPOSSIBLE == toHitData.getValue() || TargetRoll.AUTOMATIC_FAIL == toHitData.getValue()) {
            return toHitData;
        }

        // Check if target is within arc
        final int arc;
        if (PhysicalAttackType.LEFT_PUNCH == attackType) {
            arc = Compute.ARC_LEFT_ARM;
        } else if (PhysicalAttackType.RIGHT_PUNCH == attackType) {
            arc = Compute.ARC_RIGHT_ARM;
        } else {
            arc = Compute.ARC_FORWARD; // assume kick
        }
        if (!isInArc(shooterState.getPosition(), shooterState.getSecondaryFacing(), targetState.getPosition(), arc)) {
            return new ToHitData(TH_PHY_NOT_IN_ARC);
        }

        // Check elevation difference. Use the (possibly hypothetical) state elevations and stances, not the
        // entities' current ones: a path can end on a different level, or in a different stance, than the
        // unit is in now.
        final Hex attackerHex = game.getBoard(target).getHex(shooterState.getPosition());
        final Hex targetHex = game.getBoard(target).getHex(targetState.getPosition());
        final int attackerElevation = shooterState.getElevation() + attackerHex.getLevel();
        final int attackerHeight = attackerElevation
              + PhysicalHitTable.projectedHeight(shooterMek, shooterState.isProne());
        final int targetElevation = targetState.getElevation() + targetHex.getLevel();
        final int targetHeight = targetElevation + ((target instanceof Entity targetEntity)
              ? PhysicalHitTable.projectedHeight(targetEntity, targetState.isProne())
              : target.getHeight());
        if (attackType.isPunch()) {
            if (shooter.hasQuirk(OptionsConstants.QUIRK_NEG_NO_ARMS)) {
                return new ToHitData(TH_PHY_P_NO_ARMS_QUIRK);
            }

            if ((attackerHeight < targetElevation) || (attackerHeight > targetHeight)) {
                return new ToHitData(TH_PHY_TOO_MUCH_ELEVATION);
            }

            if (shooterState.isProne()) {
                return new ToHitData(TH_PHY_P_TAR_PRONE);
            }
            if (target instanceof Infantry) {
                return new ToHitData(TH_PHY_P_TAR_INF);
            }
            final int armLocation = PhysicalAttackType.RIGHT_PUNCH == attackType ? Mek.LOC_RIGHT_ARM : Mek.LOC_LEFT_ARM;
            if (shooter.isLocationBad(armLocation)) {
                return new ToHitData(TH_PHY_P_NO_ARM);
            }
            if (!shooter.hasWorkingSystem(Mek.ACTUATOR_SHOULDER, armLocation)) {
                return new ToHitData(TH_PHY_P_NO_SHOULDER);
            }

            // Base to hit chance.
            toHitData.addModifier(shooter.getCrew().getPiloting(), TH_PHY_BASE);
            if (!shooter.hasWorkingSystem(Mek.ACTUATOR_UPPER_ARM, armLocation)) {
                toHitData.addModifier(TH_PHY_P_UPPER_ARM);
            }
            if (!shooter.hasWorkingSystem(Mek.ACTUATOR_LOWER_ARM, armLocation)) {
                toHitData.addModifier(TH_PHY_P_LOWER_ARM);
            }
            if (!shooter.hasWorkingSystem(Mek.ACTUATOR_HAND, armLocation)) {
                toHitData.addModifier(TH_PHY_P_HAND);
            }
        } else if (PhysicalAttackType.WEAPON == attackType) {
            if (club == null) {
                return new ToHitData(TH_PHY_NO_CLUB);
            }
            // Reach approximated like a punch: the weapon is swung by the arms.
            if ((attackerHeight < targetElevation) || (attackerHeight > targetHeight)) {
                return new ToHitData(TH_PHY_TOO_MUCH_ELEVATION);
            }
            if (shooterState.isProne()) {
                return new ToHitData(TH_PHY_P_TAR_PRONE);
            }

            toHitData.addModifier(shooter.getCrew().getPiloting(), TH_PHY_BASE);
            toHitData.addModifier(ClubAttackAction.getHitModFor(club.getType()), club.getName());
            // Damaged arm actuators penalize the swing when the weapon is arm-mounted.
            int clubLocation = club.getLocation();
            if ((Mek.LOC_LEFT_ARM == clubLocation) || (Mek.LOC_RIGHT_ARM == clubLocation)) {
                if (!shooter.hasWorkingSystem(Mek.ACTUATOR_UPPER_ARM, clubLocation)) {
                    toHitData.addModifier(TH_PHY_P_UPPER_ARM);
                }
                if (!shooter.hasWorkingSystem(Mek.ACTUATOR_LOWER_ARM, clubLocation)) {
                    toHitData.addModifier(TH_PHY_P_LOWER_ARM);
                }
            }
        } else { // assuming kick

            if (shooterState.isProne()) {
                return new ToHitData(TH_PHY_K_PRONE);
            }
            if ((attackerElevation < targetElevation) || (attackerElevation > targetHeight)) {
                return new ToHitData(TH_PHY_TOO_MUCH_ELEVATION);
            }
            if ((shooter).hasHipCrit()) {
                return new ToHitData(TH_PHY_K_HIP);
            }
            final int legLocation = PhysicalAttackType.RIGHT_KICK == attackType ? Mek.LOC_RIGHT_LEG : Mek.LOC_LEFT_LEG;

            // Base to hit chance.
            toHitData.addModifier(shooter.getCrew().getPiloting() - 2, TH_PHY_BASE);
            if (!shooter.hasWorkingSystem(Mek.ACTUATOR_UPPER_LEG, legLocation)) {
                toHitData.addModifier(TH_PHY_K_UPPER_LEG);
            }
            if (!shooter.hasWorkingSystem(Mek.ACTUATOR_LOWER_LEG, legLocation)) {
                toHitData.addModifier(TH_PHY_K_LOWER_LEG);
            }
            if (!shooter.hasWorkingSystem(Mek.ACTUATOR_FOOT, legLocation)) {
                toHitData.addModifier(TH_PHY_K_FOOT);
            }
            if (target instanceof Infantry) {
                if (0 == distance) {
                    toHitData.addModifier(TH_PHY_K_INF);
                } else {
                    return new ToHitData(TH_PHY_K_INF_RNG);
                }
            }
        }

        if (game.getOptions().booleanOption(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_PHYSICAL_ATTACK_PSR)) {
            if (EntityWeightClass.WEIGHT_LIGHT == shooter.getWeightClass()) {
                toHitData.addModifier(TH_PHY_LIGHT);
            } else if (EntityWeightClass.WEIGHT_MEDIUM == shooter.getWeightClass()) {
                toHitData.addModifier(TH_PHY_MEDIUM);
            }
        }

        if ((target instanceof LargeSupportTank) || (target instanceof FixedWingSupport) ||
              (target instanceof Dropship && target.isAirborne())) {
            toHitData.addModifier(TH_PHY_LARGE);
        }

        if (Mek.COCKPIT_SUPERHEAVY == shooterMek.getCockpitType() ||
              Mek.COCKPIT_SUPERHEAVY_TRIPOD == shooterMek.getCockpitType()) {
            toHitData.addModifier(TH_PHY_SUPER);
        }

        if (shooter.hasQuirk(OptionsConstants.QUIRK_POS_EASY_PILOT) && (3 < shooter.getCrew().getPiloting())) {
            toHitData.addModifier(TH_PHY_EASY_PILOT);
        }

        return toHitData;
    }

    /**
     * Returns the value of {@link ComputeArc#isInArc(Coords, int, Targetable, int)}.
     *
     * @param shooterPosition The current {@link Coords} of the shooter.
     * @param shooterFacing   The shooter's current facing.
     * @param targetPosition  The current {@link Coords} of the target.
     * @param weaponArc       The arc of the weapon being fired.
     *
     * @return TRUE if the target falls within the weapon's firing arc.
     */
    @StaticWrapper
    protected boolean isInArc(final Coords shooterPosition,
          final int shooterFacing,
          final Coords targetPosition,
          final int weaponArc) {
        return ComputeArc.isInArc(shooterPosition, shooterFacing, targetPosition, weaponArc);
    }

    /**
     * Returns the value of {@link LosEffects#calculateLOS(Game, Entity, Targetable, Coords, Coords, boolean)}.
     *
     * @param game            The current {@link Game}
     * @param shooter         The shooting unit.
     * @param target          The unit being shot at as a {@link Targetable} object.
     * @param shooterPosition The current {@link Coords} of the shooter.
     * @param targetPosition  The current {@link Coords} of the target.
     * @param spotting        Set TRUE if the shooter is simply spotting for indirect fire.
     *
     * @return The resulting {@link LosEffects}.
     */
    @StaticWrapper
    LosEffects getLosEffects(final Game game, final @Nullable Entity shooter,
          final @Nullable Targetable target,
          final @Nullable Coords shooterPosition,
          final @Nullable Coords targetPosition, final boolean spotting) {
        return LosEffects.calculateLOS(game, shooter, target, shooterPosition, targetPosition, spotting);
    }

    /**
     * Returns the value of {@link Compute#getSwarmMekBaseToHit(Entity, Entity, Game)}.
     *
     * @param attacker The attacking {@link Entity}.
     * @param defender The target of the attack.
     * @param game     The current {@link Game}
     *
     * @return The to hit modifiers as a {@link ToHitData} object.
     */
    @StaticWrapper
    private ToHitData getSwarmMekBaseToHit(final Entity attacker,
          final Entity defender,
          final Game game) {
        return Compute.getSwarmMekBaseToHit(attacker, defender, game);
    }

    /**
     * Returns the value of {@link Compute#getLegAttackBaseToHit(Entity, Entity, Game)}.
     *
     * @param attacker The attacking {@link Entity}.
     * @param defender The target of the attack.
     * @param game     The current {@link Game}
     *
     * @return The to hit modifiers as a {@link ToHitData} object.
     */
    @StaticWrapper
    private ToHitData getLegAttackBaseToHit(final Entity attacker,
          final Entity defender,
          final Game game) {
        return Compute.getLegAttackBaseToHit(attacker, defender, game);
    }

    /**
     * Returns the value of
     * {@link Compute#getInfantryRangeMods(int, InfantryWeapon, InfantryWeapon, InfantryWeapon, boolean)}.
     *
     * @param distance   The distance to the target.
     * @param weapon     The {@link InfantryWeapon} being fired.
     * @param secondary  The platoon's secondary {@link InfantryWeapon}, or null.
     * @param disposable The platoon's Disposable Weapon (TO:AuE p.116, Corrected Sixth Printing), or null.
     * @param underwater Whether the attack is made underwater.
     *
     * @return The to hit modifiers as a {@link ToHitData} object.
     */
    @StaticWrapper
    private ToHitData getInfantryRangeMods(final int distance,
          final InfantryWeapon weapon,
          final InfantryWeapon secondary,
          final InfantryWeapon disposable,
          final boolean underwater) {
        return Compute.getInfantryRangeMods(distance, weapon, secondary, disposable, underwater);
    }

    /**
     * Returns the value of {@link Compute#getDamageWeaponMods(Entity, Mounted)}.
     *
     * @param attacker The attacking {@link Entity}.
     * @param weapon   The {@link Mounted} weapon being fired.
     *
     * @return The to hit modifiers as a {@link ToHitData} object.
     */
    @StaticWrapper
    private ToHitData getDamageWeaponMods(final Entity attacker,
          final Mounted<?> weapon) {
        return Compute.getDamageWeaponMods(attacker, weapon);
    }

    private boolean isLargeTarget(final Targetable target) {
        if ((target instanceof LargeSupportTank) || (target instanceof FixedWingSupport) ||
              (target instanceof Dropship && target.isAirborne())) {
            return true;
        }
        if (!(target instanceof Mek targetMek)) {
            return false;
        }

        return (Mek.COCKPIT_SUPERHEAVY == targetMek.getCockpitType()) ||
              (Mek.COCKPIT_SUPERHEAVY_TRIPOD == targetMek.getCockpitType());
    }

    /**
     * Makes an educated guess as to the to hit modifier with a weapon attack. Does not actually place unit into desired
     * position, because that is exceptionally slow. Most of this is copied from WeaponAttack.
     *
     * @param shooter      The {@link Entity} doing the shooting.
     * @param shooterState The {@link EntityState} of the unit doing the shooting.
     * @param target       The {@link Targetable} being shot at.
     * @param targetState  The {@link EntityState} of the unit being shot at.
     * @param weapon       The weapon being fired as a {@link Mounted} object.
     * @param game         The current {@link Game}
     *
     * @return The to hit modifiers for the given weapon firing at the given target as a {@link ToHitData} object.
     */
    /**
     * The range this guessed shot is resolved at, from a hypothetical shooter pose.
     *
     * <p>Its own method so that CASPAR's aerospace gunnery can replace it without reproducing the rest of
     * the to-hit guess. The stock behaviour is unchanged.</p>
     *
     * @param shooter      the unit doing the shooting
     * @param shooterState the pose the shooter would be firing from
     * @param target       the unit being fired on
     * @param targetState  the pose the target would be in
     * @param game         the current game
     *
     * @return the range to look up on the weapon's range brackets
     */
    protected int guessDistance(final Entity shooter, final EntityState shooterState, final Targetable target,
          final EntityState targetState, final Game game) {
        int distance = shooterState.getPosition().distance(targetState.getPosition());
        if (shooterState.isAirborne() && targetState.isAirborne() && game.getBoard(target).isGround()) {
            // Aerospace firing at each on the ground map have immense range.
            distance /= 16;
        }

        // Ground units attacking airborne aero considerations.
        if (targetState.isAirborneAero() && !shooterState.isAero()) {

            // If the aero is attacking me, there is no range.
            if (target.getId() == shooter.getId()) {
                distance = 0;
            } else {
                // Take into account altitude.
                distance += 2 * target.getAltitude();
            }
        }
        return distance;
    }

    ToHitData guessToHitModifierForWeapon(final Entity shooter,
          @Nullable EntityState shooterState,
          final Targetable target,
          @Nullable EntityState targetState,
          final WeaponMounted weapon,
          @Nullable final AmmoMounted ammo,
          final Game game) {

        if (shooterState == null) {
            shooterState = new EntityState(shooter);
        }
        if (targetState == null) {
            targetState = new EntityState(target);
        }

        // First check if the shot is impossible
        if (!weapon.canFire()) {
            return new ToHitData(TH_WEAPON_CANNOT_FIRE);
        }

        // Make sure we have ammo.
        final WeaponType weaponType = weapon.getType();
        final Mounted<?> firingAmmo;
        if (AmmoType.AmmoTypeEnum.NA != weaponType.getAmmoType()) {
            // Use ammo arg if provided, else use linked ammo.
            firingAmmo = (ammo == null) ? weapon.getLinkedAmmo() : ammo;
            if (firingAmmo == null) {
                return new ToHitData(TH_WEAPON_NO_AMMO);
            }
            if (0 == firingAmmo.getUsableShotsLeft()) {
                return new ToHitData(TH_WEAPON_NO_AMMO);
            }
        } else {
            firingAmmo = null;
        }

        if (shooterState.isProne()) {
            // Cannot fire if we cannot at least prop ourselves up.
            if (shooter.isLocationBad(Mek.LOC_LEFT_ARM) && shooter.isLocationBad(Mek.LOC_RIGHT_ARM)) {
                return new ToHitData(TH_WEAPON_PRONE_ARMLESS);
            }
            // Cannot fire weapons mounted in the propping arm.
            if ((Mek.LOC_LEFT_ARM == weapon.getLocation() || Mek.LOC_RIGHT_ARM == weapon.getLocation())
                  && shooter.isLocationBad(weapon.getLocation())) {
                return new ToHitData(TH_WEAPON_ARM_PROP);
            }
            // Cannot fire leg-mounted weapons while prone.)
            if ((Mek.LOC_LEFT_LEG == weapon.getLocation()) || (Mek.LOC_RIGHT_LEG == weapon.getLocation())) {
                return new ToHitData(TH_WEAPON_PRONE_LEG);
            }
        }

        final boolean bayWeapon = (!(weapon.getBayWeapons() == null || weapon.getBayWeapons().isEmpty()));
        // Check if torso twists affect weapon
        int shooterFacing = shooterState.getFacing();
        if (shooter.isSecondaryArcWeapon(shooter.getEquipmentNum(weapon))) {
            shooterFacing = shooterState.getSecondaryFacing();
        }
        // Bays compute arc differently
        final boolean inArc = (bayWeapon)
              ? ComputeArc.isInArc(game, shooter.getId(), weapon.getBayWeapons().getFirst().getEquipmentNum(), target)
              : isInArc(shooterState.getPosition(), shooterFacing, targetState.getPosition(),
              shooter.getWeaponArc(shooter.getEquipmentNum(weapon)));
        if (!inArc) {
            return new ToHitData(TH_WEAPON_NO_ARC);
        }

        // Check range.
        int distance = guessDistance(shooter, shooterState, target, targetState, game);
        // Water restricts fire in both directions, and a weapon that can fire underwater does so with a
        // shortened range table (TW p.107-109). The server enforces this from the shooter's real location
        // status; the estimate has to predict it from the hypothetical position, or every submerged hex
        // looks like a full-strength firing position.
        final Hex shooterHex = game.getBoard(shooter).getHex(shooterState.getPosition());
        final Hex targetHex = game.getBoard(target).getHex(targetState.getPosition());
        final UnderwaterFire waterFire = UnderwaterFire.check(shooter, shooterState, shooterHex,
              target, targetState, targetHex, weapon, firingAmmo);
        if (waterFire.blocked() != null) {
            return new ToHitData(waterFire.blocked());
        }
        // A firing-phase artillery shot has rules of its own: no range brackets, no target modifiers, and no need
        // for line of sight.
        if (DirectArtilleryToHitGuess.appliesTo(weaponType, firingAmmo, shooter, target, game)) {
            return DirectArtilleryToHitGuess.guess(game, shooter, target, weapon, (AmmoMounted) firingAmmo, distance,
                  getAttackerMovementModifier(game, shooter.getId(), shooterState.getMovementType()),
                  getDamageWeaponMods(shooter, weapon),
                  getLosEffects(game, shooter, target, shooterState.getPosition(), targetState.getPosition(), false));
        }
        final int[] weaponRanges = (waterFire.underwaterRanges() != null)
              ? waterFire.underwaterRanges()
              : weaponType.getRanges(weapon, ammo);

        // BayWeapons do range differently
        int range = RangeType.rangeBracket(distance, weaponRanges,
              game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_RANGE),
              game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_LOS_RANGE));
        if (RangeType.RANGE_OUT == range) {
            return new ToHitData(TH_OUT_OF_RANGE);
        } else if ((RangeType.RANGE_MINIMUM == range) && targetState.isAirborneAero()) {
            range = RangeType.RANGE_SHORT;
        }

        // Cannot shoot at 0 range infantry unless shooter is also infantry.
        final boolean isShooterInfantry = (shooter instanceof Infantry);
        if ((0 == distance) && (!isShooterInfantry) && !(weaponType instanceof StopSwarmAttack) &&
              !targetState.isAirborneAero()) {
            return new ToHitData(TH_INF_ZERO_RNG);
        }

        // Handle stopping a swarm attack.
        if (weaponType instanceof StopSwarmAttack) {
            if (Entity.NONE == shooter.getSwarmTargetId()) {
                return new ToHitData(TH_STOP_SWARM_INVALID);
            } else {
                return new ToHitData(TH_SWARM_STOPPED);
            }
        }

        // Get the mods that apply to all attacks.
        final ToHitData baseMods = guessToHitModifierHelperForAnyAttack(shooter,
              shooterState,
              target,
              targetState,
              distance,
              game);
        if (TargetRoll.IMPOSSIBLE == baseMods.getValue() || TargetRoll.AUTOMATIC_FAIL == baseMods.getValue()) {
            return baseMods;
        }

        // Base to hit is gunnery skill
        final ToHitData toHit = new ToHitData(shooter.getCrew().getGunnery(), TH_GUNNERY);
        toHit.append(baseMods);

        // There is kindly already a class that will calculate line of sight for me
        // todo take into account spotting for indirect fire.
        final LosEffects losEffects = getLosEffects(game, shooter, target, shooterState.getPosition(),
              targetState.getPosition(), false);

        // Water is a separate los effect. Use the same predicate the server does, so the shot Princess rates is the
        // shot she gets. The elevation comes from the state being evaluated, so a target guessed onto a bridge is
        // scored there; the height comes from the entity, matching what the predicate itself measures against.
        Entity targetEntity = null;
        if (target instanceof Entity) {
            targetEntity = (Entity) target;
        }
        if (targetEntity != null) {
            int targetRelativeHeight = targetState.getElevation() + targetEntity.height();
            if (PartialCover.isInPartialWater(targetEntity, targetHex, targetRelativeHeight)) {
                losEffects.setTargetCover(losEffects.getTargetCover() | LosEffects.COVER_HORIZONTAL);
            }
        }

        // Can we still hit after taking into account LoS?
        toHit.append(losEffects.losModifiers(game));
        if ((TargetRoll.IMPOSSIBLE == toHit.getValue()) || (TargetRoll.AUTOMATIC_FAIL == toHit.getValue())) {
            return toHit; // you can't hit what you can't see
        }

        // Handle sensor damage. Mek sensor damage is handled under general damage mods.
        if (shooter instanceof Tank) {
            final int sensors = ((Tank) shooter).getSensorHits();
            if (0 < sensors) {
                toHit.addModifier(sensors, TH_SENSORS);
            }
        }

        // Handle Meks being swarmed.
        if (targetEntity instanceof Mek) {
            if (Infantry.SWARM_MEK.equals(weaponType.getInternalName())) {
                toHit.append(getSwarmMekBaseToHit(shooter, targetEntity, game));
            }
            if (Infantry.LEG_ATTACK.equals(weapon.getType().getInternalName())) {
                toHit.append(getLegAttackBaseToHit(shooter, targetEntity, game));
            }
        }
        if ((TargetRoll.IMPOSSIBLE == toHit.getValue()) || (TargetRoll.AUTOMATIC_FAIL == toHit.getValue())) {
            return toHit;
        }

        // Now deal with range effects
        if (!weaponType.hasFlag(WeaponType.F_INFANTRY)) {
            if (RangeType.RANGE_SHORT == range) {
                toHit.addModifier(TH_SHORT_RANGE);
            } else if (RangeType.RANGE_MEDIUM == range) {
                toHit.addModifier(TH_MEDIUM_RANGE);
            } else if (RangeType.RANGE_LONG == range) {
                toHit.addModifier(TH_LONG_RANGE);
            } else if (RangeType.RANGE_EXTREME == range) {
                toHit.addModifier(TH_EXTREME_RANGE);
            } else if (RangeType.RANGE_MINIMUM == range) {
                toHit.addModifier((weaponType.getMinimumRange() - distance) + 1, TH_MINIMUM_RANGE);
            }
        } else {
            toHit.append(getInfantryRangeMods(distance, (InfantryWeapon) weapon.getType(),
                  shooter instanceof ConvInfantry infantry ? infantry.getSecondaryWeapon() : null,
                  shooter instanceof ConvInfantry infantry ? infantry.getDisposableWeapon() : null,
                  UnderwaterFire.isWeaponUnderwater(shooter, shooterState, shooterHex, weapon)));
        }

        // let us not forget about heat
        if (0 != shooter.getHeatFiringModifier()) {
            toHit.addModifier(shooter.getHeatFiringModifier(), TH_HEAT);
        }

        // and damage
        toHit.append(getDamageWeaponMods(shooter, weapon));

        // weapon mods
        if (0 != weaponType.getToHitModifier(weapon)) {
            toHit.addModifier(weaponType.getToHitModifier(weapon), TH_WEAPON_MOD);
        }

        // Target size.
        if (isLargeTarget(target)) {
            toHit.addModifier(TH_RNG_LARGE);
        }

        // ammo mods
        if (AmmoType.AmmoTypeEnum.NA != weaponType.getAmmoType()
            && (firingAmmo != null)
              && (firingAmmo.getType() instanceof AmmoType ammoType)) {
            // Set of munitions we'll consider for Flak targeting
            EnumSet<AmmoType.Munitions> aaMunitions = EnumSet.of(
                  AmmoType.Munitions.M_CLUSTER,
                  AmmoType.Munitions.M_FLAK);
            EnumSet<AmmoType.Munitions> ArtyOnlyMunitions = EnumSet.of(
                  AmmoType.Munitions.M_FLECHETTE,
                  AmmoType.Munitions.M_FAE);
            EnumSet<AmmoType.Munitions> homingMunitions = EnumSet.of(
                  AmmoType.Munitions.M_HOMING);
            // getMunitionType() returns a fresh EnumSet copy on every call; cache it once and reuse
            // it for the membership checks below to avoid repeated allocations on this hot path.
            EnumSet<AmmoType.Munitions> munitionTypes = ammoType.getMunitionType();
            if (0 != ammoType.getToHitModifier()) {
                toHit.addModifier(ammoType.getToHitModifier(), TH_AMMO_MOD);
            }
            // Apollo FCS gives MRMs -1 to-hit (TO:AR). Apollo is not negated by ECM.
            Mounted<?> ammoLinker = weapon.getLinkedBy();
            boolean isApolloFcsOperational = EquipmentActivation.isGuidanceActive(ammoLinker, MiscType.F_APOLLO);
            boolean isMrmAmmo = (ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.MRM);
            if (isApolloFcsOperational && isMrmAmmo) {
                toHit.addModifier(TH_APOLLO);
            }
            // Armor-piercing autocannon ammo is a flat +1 to-hit (removed under PLAYTEST 3 rules).
            boolean isAutocannonAmmo = switch (ammoType.getAmmoType()) {
                case AC, LAC, AC_IMP, PAC -> true;
                case null, default -> false;
            };
            boolean isArmorPiercingMunition =
                  munitionTypes.contains(AmmoType.Munitions.M_ARMOR_PIERCING);
            boolean isArmorPiercingPenaltyInEffect = (Game.rulesManager instanceof TWRulesManager);
            if (isAutocannonAmmo && isArmorPiercingMunition && isArmorPiercingPenaltyInEffect) {
                TargetRollModifier thAPAmmo = new TargetRollModifier(Game.rulesManager.getRulesAmmo().armorPiercingAttackMod(),"armor-piercing ammo");
                toHit.addModifier(thAPAmmo);
            }
            // Air-defense Arrow IV handling; can only fire at airborne targets
            if (munitionTypes.contains(AmmoType.Munitions.M_ADA)) {
                if (target.isAirborne() || target.isAirborneVTOLorWIGE()) {
                    toHit.addModifier(TH_WEAPON_ADA);
                } else {
                    toHit.addModifier(TH_WEAPON_CANNOT_FIRE);
                }
            }
            // Handle cluster, flak, AAA vs Airborne, Arty-only vs Airborne
            boolean isAirborneTarget = target.isAirborne() || target.isAirborneVTOLorWIGE();
            // TW p.114: flak also counts against a VTOL or WiGE that flew this turn and then landed
            boolean isFlakTarget = isAirborneTarget
                  || ((targetEntity != null) && Compute.isFlakToHitTarget(shooter, targetEntity));
            boolean isFlakMunition = !Collections.disjoint(munitionTypes, aaMunitions) || ammoType.countsAsFlak();
            boolean isArtilleryOnlyMunition = !Collections.disjoint(munitionTypes, ArtyOnlyMunitions);
            // An Artillery Cannon may fire fuel-air at an airborne unit as a normal ballistic weapon (TO:AUE 6th
            // printing, p.97); artillery weapons may fire only "F" damage type ordnance at it (TO:AR 6th printing,
            // p.153), and fuel-air has none. Forum ruling of 14 June 2024:
            // https://www.battletech.com/forums/index.php/topic,84169.msg1993664.html
            if (isArtilleryOnlyMunition
                  && munitionTypes.contains(AmmoType.Munitions.M_FAE)
                  && !munitionTypes.contains(AmmoType.Munitions.M_FLECHETTE)
                  && !weaponType.hasFlag(WeaponType.F_ARTILLERY)) {
                isArtilleryOnlyMunition = false;
            }
            if (isFlakTarget && isFlakMunition) {
                if (ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.HAG) {
                    toHit.addModifier(TH_WEAPON_FLAK_HAG);
                } else {
                    toHit.addModifier(TH_WEAPON_FLAK);
                }
            } else if (isAirborneTarget && isArtilleryOnlyMunition) {
                toHit.addModifier(TH_WEAPON_CANNOT_FIRE);
            }
            // Handle homing munitions
            if (munitionTypes.stream().anyMatch(homingMunitions::contains)) {
                if (game.getPhase().isOffboard()) {
                    final StringBuilder msg = new StringBuilder("Estimating to-hit for Homing artillery fire by ")
                          .append(shooter.getDisplayName());

                    // Check all friends with TAG for proximity to enemies.
                    Entity friendlySpotter = Compute.findTAGSpotter(game, shooter, target, true);

                    if (friendlySpotter != null) {
                        // If we've got one friendly TAGger in range, roll them bones!
                        msg.append("\nSurvey says we've got friendly TAG unit ")
                              .append(friendlySpotter.getDisplayName())
                              .append(" nearby; fingers crossed!");
                        toHit.addModifier(TH_HOMING_TARGET_TAGGED);
                    } else {
                        // Can't hit without TAG support on-site!
                        msg.append("\nUnfortunately we have no friends near the target...");
                        toHit.addModifier(TH_HOMING_TARGET_UNTAGGED);
                    }

                    LOGGER.debug(msg.toString());
                }
            }

            // Guesstimate Heat-Seeking Ammo mods
            if (munitionTypes.contains(AmmoType.Munitions.M_HEAT_SEEKING)) {
                if (targetState.getHeat() > 0) {
                    // Hot target good
                    toHit.addModifier(-targetState.getHeat() / 5, TH_AMMO_MOD);
                } else {
                    // Cold target bad
                    toHit.addModifier(1, TH_AMMO_MOD);
                }
            }

            // Guesstimate Air-to-Air missile mods; targetState values are less accurate but workable
            if ((ammoType.getAmmoType() == AmmoType.AmmoTypeEnum.AAA_MISSILE) || (ammoType.getAmmoType()
                  == AmmoType.AmmoTypeEnum.LAA_MISSILE)) {
                if (!targetState.isAirborneAero()) {
                    // Mod for firing at non-flying ground
                    if (!targetState.isAirborne()) {
                        toHit.addModifier(TH_AAA_AT_GROUND_TARGET);
                    }
                    if (shooter.getAltitude() < 4) {
                        toHit.addModifier(TH_AAA_TOO_LOW);
                    }
                }
            }

        }

        // targeting computer
        if (shooter.hasTargComp() && weaponType.hasFlag(WeaponType.F_DIRECT_FIRE)) {
            toHit.addModifier(TH_TARGETING_COMP);
        }

        // shooter quirks
        if (RangeType.RANGE_SHORT == range) {
            if (shooter.hasQuirk(OptionsConstants.QUIRK_POS_IMP_TARG_S)) {
                toHit.addModifier(TH_IMP_TARGETING_SHORT);
            }
            // Variable Range Targeting: mode-based modifier (BMM pg. 86)
            if (shooter.hasVariableRangeTargeting()) {
                VariableRangeTargetingMode mode = shooter.getVariableRangeTargetingMode();
                if (mode.isShort()) {
                    toHit.addModifier(TH_VAR_RNG_TARGETING_BONUS);
                } else {
                    toHit.addModifier(TH_VAR_RNG_TARGETING_PENALTY);
                }
            }
            if (shooter.hasQuirk(OptionsConstants.QUIRK_NEG_POOR_TARG_S)) {
                toHit.addModifier(TH_POOR_TARGETING_SHORT);
            }
        }
        if (RangeType.RANGE_MEDIUM == range) {
            if (shooter.hasQuirk(OptionsConstants.QUIRK_POS_IMP_TARG_M)) {
                toHit.addModifier(TH_IMP_TARGETING_MEDIUM);
            }
            if (shooter.hasQuirk(OptionsConstants.QUIRK_NEG_POOR_TARG_M)) {
                toHit.addModifier(TH_POOR_TARGETING_MEDIUM);
            }
            // Variable Range Targeting: medium range unaffected (BMM pg. 86)
        }
        if (RangeType.RANGE_LONG == range) {
            if (shooter.hasQuirk(OptionsConstants.QUIRK_POS_IMP_TARG_L)) {
                toHit.addModifier(TH_IMP_TARGETING_LONG);
            }
            // Variable Range Targeting: mode-based modifier (BMM pg. 86)
            if (shooter.hasVariableRangeTargeting()) {
                VariableRangeTargetingMode mode = shooter.getVariableRangeTargetingMode();
                if (mode.isLong()) {
                    toHit.addModifier(TH_VAR_RNG_TARGETING_BONUS);
                } else {
                    toHit.addModifier(TH_VAR_RNG_TARGETING_PENALTY);
                }
            }
            if (shooter.hasQuirk(OptionsConstants.QUIRK_NEG_POOR_TARG_L)) {
                toHit.addModifier(TH_POOR_TARGETING_LONG);
            }
        }

        // weapon quirks
        if (weapon.hasQuirk(OptionsConstants.QUIRK_WEAPON_POS_ACCURATE)) {
            toHit.addModifier(TH_ACCURATE_WEAPON);
        }
        if (weapon.hasQuirk(OptionsConstants.QUIRK_WEAPON_NEG_INACCURATE)) {
            toHit.addModifier(TH_INACCURATE_WEAPON);
        }
        if (weapon.hasQuirk(OptionsConstants.QUIRK_WEAPON_POS_STABLE_WEAPON)
              && (EntityMovementType.MOVE_RUN == shooter.moved)) {
            toHit.addModifier(TH_STABLE_WEAPON);
        }

        // Board-global environmental effects: weather, wind, gravity, fog, blowing sand, and
        // night/illumination. These apply equally at every candidate position, but folding them in
        // keeps the guessed to-hit honest so Princess does not over-value shots taken in poor
        // conditions. The committed firing plan already accounts for these via the real engine
        // calculation; this brings the movement-ranking estimate in line with it.
        final AmmoType environmentalAmmoType =
              (firingAmmo != null && firingAmmo.getType() instanceof AmmoType firedAmmoType) ? firedAmmoType : null;
        // Indirect artillery (Targeting/Offboard phases) intentionally skips the night modifiers in
        // the real engine calculation, so mirror the engine's own isArtilleryIndirect determination
        // here rather than hardcoding false; otherwise the guessed to-hit for planned indirect
        // artillery fire would diverge from the real to-hit under night/illumination rules.
        boolean isGroundToGroundCapitalMissile =
              (weaponType instanceof CapitalMissileWeapon) && Compute.isGroundToGround(shooter, target);
        boolean isArtilleryWeapon = weaponType.hasFlag(WeaponType.F_ARTILLERY) || isGroundToGroundCapitalMissile;
        boolean isArtilleryIndirect = isArtilleryWeapon
              && (game.getPhase().isTargeting() || game.getPhase().isOffboard());
        // Pass the running toHit as the accumulator so the environmental mods are appended in place,
        // avoiding a throwaway ToHitData allocation on this movement-ranking hot path. The method
        // mutates and returns the same instance when the accumulator is non-null.
        ComputeEnvironmentalToHitMods.compileEnvironmentalToHitMods(
              game, shooter, target, weaponType, environmentalAmmoType, toHit, isArtilleryIndirect);

        return toHit;
    }

    /**
     * Makes an educated guess as to the to hit modifier by an aerospace unit flying on a ground map doing a strike
     * attack on a unit
     *
     * @param shooter               The {@link Entity} doing the shooting.
     * @param shooterState          The {@link EntityState} of the unit doing the shooting.
     * @param target                The {@link Targetable} being shot at.
     * @param targetState           The {@link megamek.client.bot.princess.EntityState} of the unit being shot at.
     * @param flightPath            The path the shooter is taking.
     * @param weapon                The weapon being fired as a {@link Mounted} object.
     * @param ammo                  Ammo to use (usually null because Aerospace aren't allowed as many alt munitions)
     * @param game                  The current {@link Game}
     * @param assumeUnderFlightPlan Set TRUE to assume that the target falls under the given flight path.
     *
     * @return The to hit modifiers for the given weapon firing at the given target as a {@link ToHitData} object.
     */
    ToHitData guessAirToGroundStrikeToHitModifier(final Entity shooter,
          @Nullable EntityState shooterState,
          final Targetable target,
          @Nullable EntityState targetState,
          final MovePath flightPath,
          final WeaponMounted weapon,
          @Nullable final AmmoMounted ammo,
          final Game game,
          final boolean assumeUnderFlightPlan) {

        if (targetState == null) {
            targetState = new EntityState(target);
        }
        if (shooterState == null) {
            shooterState = new EntityState(shooter);
        }

        // first check if the shot is impossible
        if (!weapon.canFire()) {
            return new ToHitData(TH_WEAPON_CANNOT_FIRE);
        }

        // Is the weapon loaded?
        AmmoMounted firingAmmo = (ammo == null) ? weapon.getLinkedAmmo() : ammo;
        if (AmmoType.AmmoTypeEnum.NA != (weapon.getType()).getAmmoType()) {
            if (firingAmmo == null) {
                return new ToHitData(TH_WEAPON_NO_AMMO);
            }
            if (0 == firingAmmo.getUsableShotsLeft()) {
                return new ToHitData(TH_WEAPON_NO_AMMO);
            }

            // If bombing with actual bombs, make sure the target isn't flying too high to catch in the blast!
            if (weapon.isGroundBomb()
                  && !(weapon.getType().hasFlag(WeaponType.F_TAG) || weapon.getType().hasFlag(WeaponType.F_MISSILE))
            ) {
                Hex hex = game.getHexOf(target);
                // If somehow we get an off-board hex, it's impossible to hit.
                if (hex == null) {
                    return new ToHitData(TH_NULL_POSITION);
                }
                if (Compute.allEnemiesOutsideBlast(target, shooter, firingAmmo.getType(), false, false, false, game)) {
                    return new ToHitData(TH_NO_TARGETS_IN_BLAST);
                }
            }
        }

        // check if target is even under our path
        if (!assumeUnderFlightPlan && !isTargetUnderFlightPath(flightPath, targetState)) {
            return new ToHitData(TH_AIR_STRIKE_PATH);
        }

        // Base to hit is gunnery skill
        final ToHitData toHit = new ToHitData(shooter.getCrew().getGunnery(), TH_GUNNERY);

        // Get general modifiers.
        toHit.append(guessToHitModifierHelperForAnyAttack(shooter, shooterState, target, targetState, 0, game));

        // Additional penalty due to strike attack
        toHit.addModifier(TH_AIR_STRIKE);

        return toHit;
    }

    /**
     * Checks if a target lies under a move path, to see if an aero unit can attack it.
     *
     * @param flightPath  move path to check
     * @param targetState used for targets position
     *
     * @return TRUE if the target is under the path.
     */
    boolean isTargetUnderFlightPath(final MovePath flightPath,
          final EntityState targetState) {

        final Coords targetCoords = targetState.getPosition();
        for (final ListIterator<MoveStep> step = flightPath.getSteps(); step.hasNext(); ) {
            final Coords stepCoords = step.next().getPosition();
            if (targetCoords.equals(stepCoords)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mostly for debugging, this returns a non-null string that describes how the guess has failed to be perfectly
     * accurate. or null if perfectly accurate
     *
     * @param shooter The unit doing the shooting.
     * @param target  The unit being shot at.
     * @param weapon  The weapon being fired.
     * @param game    The current {@link Game}
     *
     * @return A description of the differences or NULL if there are none.
     */
    private String checkGuess(final Entity shooter,
          final Targetable target,
          final WeaponMounted weapon,
          final AmmoMounted ammo,
          final Game game) {

        // Debugging only: cross-checks the guess with a real to-hit calculation, which is expensive
        // (especially with C3 networks). Gated behind TRACE so ordinary DEBUG bot logging does not
        // trigger it in regular play.
        if (LOGGER.isLevelMoreSpecificThan(Level.DEBUG)) {
            return null;
        }

        // Don't bother checking these as the guesses are minimal (or non-existent).
        if (shooter.isAero() || (shooter.getPosition() == null) || (target.getPosition() == null)) {
            return null;
        }

        String ret = "";
        final WeaponFireInfo guessInfo = new WeaponFireInfo(shooter, new EntityState(shooter),
              target, null, weapon, ammo, game, true, owner);
        final WeaponFireInfo accurateInfo = new WeaponFireInfo(shooter, target, weapon, ammo, game, false, owner);

        if (guessInfo.getToHit().getValue() != accurateInfo.getToHit().getValue()) {
            ret += "Incorrect To Hit prediction, weapon " + weapon.getName() + " (" + shooter.getChassis() + " vs " +
                  target.getDisplayName() + ")" + ":\n";
            ret += " Guess: " + guessInfo.getToHit().getValue() + " " +
                  guessInfo.getToHit().getDesc() + "\n";
            ret += " Real:  " + accurateInfo.getToHit().getValue() + " " +
                  accurateInfo.getToHit().getDesc() + "\n";
        }
        return ret;
    }

    /**
     * Mostly for debugging, this returns a non-null string that describes how the guess on a physical attack failed to
     * be perfectly accurate, or null if accurate
     *
     * @param shooter    The unit doing the shooting.
     * @param target     The unit being shot at.
     * @param attackType The attack being made.
     * @param game       The current {@link Game}
     *
     * @return A description of the differences or NULL if there are none.
     */
    private @Nullable String checkGuessPhysical(final Entity shooter, final Targetable target,
          final PhysicalAttackType attackType, final Game game) {
        // Debugging only: cross-checks the guess with a real to-hit calculation. Gated behind TRACE
        // so ordinary DEBUG bot logging does not trigger it in regular play.
        if (LOGGER.isLevelMoreSpecificThan(Level.DEBUG)) {
            return null;
        }

        // only Meks can do physicals
        if (!(shooter instanceof Mek)) {
            return null;
        }

        String ret = "";
        if (shooter.getPosition() == null) {
            return "Shooter has NULL coordinates!";
        } else if (target.getPosition() == null) {
            return "Target has NULL coordinates!";
        }

        final PhysicalInfo guessInfo = new PhysicalInfo(shooter, null, target, null, attackType, game, owner, true);
        final PhysicalInfo accurateInfo = new PhysicalInfo(shooter, target, attackType, game, owner, false);
        if (guessInfo.getHitData().getValue() != accurateInfo.getHitData().getValue()) {
            ret += "Incorrect To Hit prediction, physical attack " + attackType.name() + ":\n";
            ret += " Guess: " + guessInfo.getHitData().getValue() + " " + guessInfo.getHitData().getDesc() + "\n";
            ret += " Real:  " + accurateInfo.getHitData().getValue() + " " +
                  accurateInfo.getHitData().getDesc() + "\n";
        }
        return ret;
    }

    /**
     * Mostly for debugging, this returns a non-null string that describes how any possible guess has failed to be
     * perfectly accurate. or null if perfect
     *
     * @param shooter The unit doing the shooting.
     * @param game    The current {@link Game}
     *
     * @return A description of the differences or NULL if there are none.
     */
    @Nullable
    String checkAllGuesses(final Entity shooter, final Game game) {
        // Debugging only: this sweep computes a real to-hit for every enemy x weapon x ammo combination,
        // which is extremely expensive (especially with C3 networks, where each real to-hit triggers
        // spotter searches and ECM scans). The shipped log configuration runs the bot loggers at DEBUG,
        // so gate this behind TRACE to keep it out of regular play. See issue #8442.
        if (LOGGER.isLevelMoreSpecificThan(Level.DEBUG)) {
            return null;
        }

        final StringBuilder ret = new StringBuilder();
        final List<Targetable> enemies = getTargetableEnemyEntities(shooter, game, owner.getFireControlState());
        for (final Targetable enemy : enemies) {
            for (final WeaponMounted weapon : shooter.getWeaponList()) {
                final WeaponType weaponType = weapon.getType();
                String shootingCheck;

                // Energy / ammo-independent weapons
                if (effectivelyAmmoless(weaponType)) {
                    shootingCheck = checkGuess(shooter, enemy, weapon, null, game);
                    if (shootingCheck != null) {
                        ret.append(shootingCheck);
                    }
                } else {
                    // For certain weapon types, look over all their loaded ammunition
                    List<AmmoMounted> ammos;
                    if (List.of(AmmoType.AmmoTypeEnum.ATM, AmmoType.AmmoTypeEnum.IATM, AmmoType.AmmoTypeEnum.MML)
                          .contains(weaponType.getAmmoType())) {
                        ammos = shooter.getAmmo(weapon);
                    } else {
                        // Otherwise assume the current loaded ammo is suitable representative
                        ammos = new ArrayList<>();
                        ammos.add(weapon.getLinkedAmmo());
                    }

                    for (AmmoMounted ammo : ammos) {
                        shootingCheck = checkGuess(shooter, enemy, weapon, ammo, game);
                        if (shootingCheck != null) {
                            ret.append(shootingCheck);
                        }
                    }
                }
            }
            String physicalCheck;
            physicalCheck = checkGuessPhysical(shooter, enemy, PhysicalAttackType.RIGHT_KICK, game);
            if (physicalCheck != null) {
                ret.append(physicalCheck);
            }
            physicalCheck = checkGuessPhysical(shooter, enemy, PhysicalAttackType.LEFT_KICK, game);
            if (physicalCheck != null) {
                ret.append(physicalCheck);
            }
            physicalCheck = checkGuessPhysical(shooter, enemy, PhysicalAttackType.RIGHT_PUNCH, game);
            if (physicalCheck != null) {
                ret.append(physicalCheck);
            }
            physicalCheck = checkGuessPhysical(shooter, enemy, PhysicalAttackType.LEFT_PUNCH, game);
            if (physicalCheck != null) {
                ret.append(physicalCheck);
            }

        }
        return ret.toString();
    }

    /**
     * calculates the 'utility' of a firing plan. override this function if you have a better idea about what firing
     * plans are good
     *
     * @param firingPlan        The {@link FiringPlan} to be calculated.
     * @param overheatTolerance How much overheat we're willing to forgive.
     * @param shooterIsAero     Set TRUE if the shooter is an Aero unit. Overheating Aero's take stiffer penalties.
     */
    void calculateUtility(final FiringPlan firingPlan,
          final int overheatTolerance,
          final boolean shooterIsAero) {
        int overheat = 0;
        if (firingPlan.getHeat() > overheatTolerance) {
            overheat = firingPlan.getHeat() - overheatTolerance;
        }

        double modifier = 1;
        modifier += calcCommandUtility(firingPlan.getTarget());
        modifier += calcStrategicBuildingTargetUtility(firingPlan.getTarget(), firingPlan.getExpectedBuildingDamage());
        modifier += calcPriorityUnitTargetUtility(firingPlan.getTarget());
        modifier += calcAttackOrderUtility(firingPlan);

        double expectedDamage = firingPlan.getExpectedDamage();
        double utility = 0;
        utility += DAMAGE_UTILITY * expectedDamage;
        utility += CRITICAL_UTILITY * firingPlan.getExpectedCriticals();
        utility += KILL_UTILITY * firingPlan.getKillProbability();
        // Multiply the combined damage/crit/kill utility for a target by a log-scaled
        // factor based on the target's damage potential.
        utility *= calcThreatMultiplier(firingPlan.getTarget());
        utility += TARGET_HP_FRACTION_DEALT_UTILITY * calcOverkillFraction(firingPlan.getTarget(), expectedDamage);
        utility -= firingPlan.getExpectedFriendlyDamage();
        utility -= calcCivilianTargetDisutility(firingPlan.getTarget());
        utility *= modifier;
        utility -= (shooterIsAero ? OVERHEAT_DISUTILITY_AERO : OVERHEAT_DISUTILITY) * overheat;
        utility -= (firingPlan.getTarget() instanceof EjectedCrew) ? EJECTED_PILOT_DISUTILITY : 0;
        firingPlan.setUtility(utility);
    }

    protected double calcStrategicBuildingTargetUtility(final Targetable target, final double expectedDamage) {
        if (!(target instanceof BuildingTarget)) {
            return 0;
        }

        final DecimalFormat coordsFormat = new DecimalFormat("00");
        final Coords targetCoords = target.getPosition();
        final String coords = coordsFormat.format(targetCoords.getX() + 1)
              + coordsFormat.format(targetCoords.getY() + 1);
        if (owner.getBehaviorSettings().getStrategicBuildingTargets().contains(coords)) {
            return STRATEGIC_TARGET_UTILITY + expectedDamage;
        }
        return 0;
    }

    /**
     * @return the bonus for shooting the target the player ordered this shooter to attack; 0 for any other target, or
     *       for a bot that does not follow unit orders
     */
    protected double calcAttackOrderUtility(final FiringPlan firingPlan) {
        if (firingPlan.isEmpty() || !owner.followsUnitOrders()) {
            return 0;
        }
        return owner.getUnitOrdersFollower().attackOrderFireBonus(firingPlan.getFirst().getShooter(),
              firingPlan.getTarget());
    }

    protected double calcPriorityUnitTargetUtility(final Targetable target) {
        if (!(target instanceof Entity)) {
            return 0;
        }

        final int id = target.getId();
        if (owner.getPriorityUnitTargets().contains(id)) {
            return priorityTargetUtility(owner.getTargetPriority(id));
        }
        return 0;
    }

    /**
     * The threat factor an attack's score is multiplied by. A unit that can deal more damage is a bigger threat and a
     * better target. A priority target counts as at least as big a threat as the most dangerous enemy on the board,
     * so an unarmed truck in a convoy is not passed over for the armed escort beside it.
     *
     * @param target The target of the attack
     *
     * @return The multiplier, 1 for a target that deals no damage
     */
    double calcThreatMultiplier(final Targetable target) {
    	// see if we have a cached value here, this function makes some expensive calls.
    	if (owner.getFireControlState().getThreatMultiplier(target) != null) {
    		return owner.getFireControlState().getThreatMultiplier(target);
    	}

        double ownThreat = calcTargetPotentialDamageMultiplier(target);
        if (!isPriorityUnitTarget(target)) {
        	owner.getFireControlState().setThreatMultiplier(target, ownThreat);
            return ownThreat;
        }

        double threat = Math.max(ownThreat, highestEnemyThreatMultiplier());
        owner.getFireControlState().setThreatMultiplier(target, threat);
        return threat;
    }

    /**
     * The share of the target's total HP the attack is expected to deal, which costs the attack score points when it
     * is half or more (overkill), and 100 when the target is already expected to be destroyed. A priority target is
     * meant to be destroyed, so it pays no overkill cost until damage already assigned to it is enough to destroy it.
     *
     * @param target         The target of the attack
     * @param expectedDamage The damage the attack is expected to deal
     *
     * @return The overkill fraction used as a penalty
     */
    double calcOverkillFraction(final Targetable target, final double expectedDamage) {
        double overkillFraction = calcDamageAllocationUtility(target, expectedDamage);
        if (isPriorityUnitTarget(target) && (overkillFraction < ALREADY_DESTROYED_OVERKILL)) {
            return 0;
        }
        return overkillFraction;
    }

    private boolean isPriorityUnitTarget(final Targetable target) {
        return (target instanceof Entity) && owner.getPriorityUnitTargets().contains(target.getId());
    }

    /**
     * @return The threat multiplier of the most dangerous enemy on the board, worked out once per round and phase
     */
    private double highestEnemyThreatMultiplier() {
        Game game = owner.getGame();
        if ((game.getRoundCount() == threatCacheRound) && (game.getPhase() == threatCachePhase)) {
            return highestThreatCache;
        }
        double highestThreat = 1.0;
        for (Entity enemy : owner.getEnemyEntities()) {
            highestThreat = Math.max(highestThreat, calcTargetPotentialDamageMultiplier(enemy));
        }
        threatCacheRound = game.getRoundCount();
        threatCachePhase = game.getPhase();
        highestThreatCache = highestThreat;
        return highestThreat;
    }

    /**
     * @param targetPriority how keenly the bot goes for the target, 1 (shoot first) to 5
     *
     * @return the fire bonus for that target priority: 0.55, 0.35, 0.25, 0.15 or 0.05
     */
    static double priorityTargetUtility(int targetPriority) {
        if (targetPriority <= BehaviorSettings.HIGHEST_TARGET_PRIORITY) {
            return COMMANDER_UTILITY + PRIORITY_ONE_MARGIN_OVER_COMMANDER;
        }
        int stepsKeenerThanDefault = BehaviorSettings.DEFAULT_TARGET_PRIORITY - targetPriority;
        return PRIORITY_TARGET_UTILITY + (stepsKeenerThanDefault * PRIORITY_TARGET_UTILITY_STEP);
    }

    protected double calcCivilianTargetDisutility(final Targetable target) {
        if (!(target instanceof Entity entity)) {
            return 0;
        }
        if (entity.isMilitary()) {
            return 0;
        }
        if (owner.getPriorityUnitTargets().contains(entity.getId())) {
            return 0;
        }
        if (owner.getHonorUtil().isEnemyDishonored(entity.getOwnerId())) {
            return 0;
        }
        return CIVILIAN_TARGET_DISUTILITY;
    }

    protected double calcCommandUtility(final Targetable target) {
        if (!(target instanceof Entity entity)) {
            return 0;
        }

        if (isCommander(entity)) {
            return COMMANDER_UTILITY;
        } else if (isSubCommander(entity)) {
            return SUB_COMMANDER_UTILITY;
        }
        return 0;
    }

    protected boolean isCommander(final Entity entity) {
        if (owner.getFireControlState().commanderCached(entity)) {
            return owner.getFireControlState().isCommander(entity);
        }

        owner.getFireControlState().setCommander(entity,
              entity.isCommander() || entity.hasC3M() || entity.hasC3i() || entity.hasC3MM() ||
                    (owner.getHighestEnemyInitiativeId() == entity.getId()));

        return owner.getFireControlState().isCommander(entity);
    }

    protected boolean isSubCommander(final Entity entity) {
        if (owner.getFireControlState().subCommanderCached(entity)) {
            return owner.getFireControlState().isSubCommander(entity);
        }

        final int initBonus = entity.getHQIniBonus() + entity.getQuirkIniBonus();
        owner.getFireControlState().setSubCommander(entity,
              entity.hasC3() || entity.hasTAG() || entity.hasBoostedC3() || entity.hasNovaCEWS() ||
                    entity.isUsingSearchlight() || entity.hasBAP() || entity.hasActiveECM()
                    || entity.hasActiveECCM() ||
                    entity.hasQuirk(OptionsConstants.QUIRK_POS_IMPROVED_SENSORS) || entity.hasEiCockpit() ||
                    (0 < initBonus));

        return owner.getFireControlState().isSubCommander(entity);
    }

    /**
     * Calculates the utility value for doing the given amount of damage to the given target, taking into account damage
     * already applied to this unit by other units belonging to this player(not including allied players!) This utility
     * term is intended to function as a penalty for over killing targets with fire from multiple units. As such, below
     * certain(high) thresholds, the term does nothing. Only when doing >50% of a target's HP this round is a weight
     * against this FiringPlan applied. In theory, since this term scales linearly independently of the numeric damage
     * dealt to a target, this term will have a larger effect on low-damage units and a smaller effect on high-damage
     * units, which is probably okay for now(since really high damage units tend to overkill as a matter of course more
     * often). In practice, this utility term results in Princess concentrating her fire enough to reliably kill/cripple
     * targets without falling into serious overkill.
     */
    double calcDamageAllocationUtility(final Targetable target,
          final double expectedDamage) {

        final double existingDamage = owner.getDamageAlreadyAssigned(target);
        final int targetHP = Compute.getTargetTotalHP(owner.getGame(), target);
        final double damageFraction = (existingDamage + expectedDamage) / ((double) targetHP);
        final double previousDamageFraction = existingDamage / ((double) targetHP);

        // Do not shoot at units we already expect to deal more than their total HP of
        // damage to!
        if (1.0 <= previousDamageFraction) {
            return ALREADY_DESTROYED_OVERKILL;

            // In cases that are not generally overkill (less than 50% of the target's total
            // HP in damage), target as normal (don't want to spread damage in these cases).
            // Also want to disregard damage allocation weighting if the target is a
            // building, or infantry/BA that won't be killed off in one shot.
        }
        if ((damageFraction < 0.5)
              || (target.getTargetType() == Targetable.TYPE_BUILDING)
              || (target.getTargetType() == Targetable.TYPE_HEX_CLEAR)
        ) {
            return 0;
        }
        if ((owner.getGame().getEntity(target.getId()) instanceof Infantry)) {
            // Don't disincentivize possible overkill attacks against Infantry too much.
            return Math.min(4.0, damageFraction);
        }

        // In the remaining case, namely 0.5 <= damage, return the fraction of target HP
        // dealt as the penalty scaling factor (multiplied by the weight value to produce a
        // penalty).
        return damageFraction;
    }

    /**
     * Calculates the potential damage that the target could theoretically deliver as a measure of its potential
     * "threat" to any allied unit on the board, thus prioritizing highly damaging enemies over less damaging ones. For
     * now, this works by simply getting the max damage of the target at range = 1 while ignoring to-hit, heat, etc.
     * Direct-fire artillery cannot fire at 1 hex, so its damage is added separately: a gun is still a threat to
     * everything 7 to 17 hexes away.
     */
    double calcTargetPotentialDamage(final Targetable target) {
        if (!(target instanceof Entity entity)) {
            return 0;
        }
        return getMaxDamageAtRange(entity, 1, false, false) + ArtilleryReach.directFireArtilleryDamage(entity);
    }

    /**
     * Calculates the logarithmic scaling factor for target damage potential in the utility equation, using the target's
     * potential damage, the weight value TARGET_POTENTIAL_DAMAGE_UTILITY, and Princess's self-preservation value. This
     * is mostly here to not clutter up the utility calculation method with all this extra math.
     */
    protected double calcTargetPotentialDamageMultiplier(final Targetable target) {
        final double target_damage = calcTargetPotentialDamage(target);
        if (0.0 == target_damage) { // Do not calculate for zero damage units.
            return 1.0;
        }
        final double self_preservation = owner.getBehaviorSettings().getSelfPreservationValue();
        final double max_self_preservation = owner.getBehaviorSettings()
              .getSelfPreservationValue(10); // the preservation value of the highest index, i.e. the max value.
        final double preservation_scaling_factor = max_self_preservation / self_preservation; // Because the variance in
        // log value for large numbers is smaller, we need to make a big self-preservation value become a small
        // multiplicative factor, and vice versa.
        return Math.log10(TARGET_POTENTIAL_DAMAGE_UTILITY * preservation_scaling_factor * target_damage + 10); // Add 10
        // to make the multiplier scale from 1 upwards (1 being a target that does 0 damage).
    }

    /**
     * Creates a new {@link WeaponFireInfo} object containing data about firing the given weapon at the given target.
     *
     * @param shooter      The unit doing the shooting.
     * @param shooterState The current state of the shooter.
     * @param target       The target being fired on.
     * @param targetState  The current state of the target.
     * @param weapon       The weapon being fired.
     * @param game         The current {@link Game}
     * @param guessToHit   Set TRUE to estimate the odds to hit rather than doing the full calculation.
     *
     * @return The resulting {@link WeaponFireInfo}.
     */
    WeaponFireInfo buildWeaponFireInfo(final Entity shooter,
          final EntityState shooterState,
          final Targetable target,
          final EntityState targetState,
          final WeaponMounted weapon,
          final AmmoMounted ammo,
          final Game game,
          final boolean guessToHit) {
        return new WeaponFireInfo(shooter, shooterState, target, targetState,
              weapon, ammo, game, guessToHit, owner);
    }

    /**
     * Creates a new {@link WeaponFireInfo} object containing data about firing the given weapon at the given target.
     *
     * @param shooter               The unit doing the shooting.
     * @param flightPath            The path the unit flies over this turn.
     * @param target                The target being fired on.
     * @param targetState           The current state of the target.
     * @param weapon                The weapon being fired.
     * @param game                  The current {@link Game}
     * @param assumeUnderFlightPath Set TRUE to assume the target is under the flight path and avoid doing the full
     *                              calculation.
     * @param guessToHit            Set TRUE to estimate the odds to hit rather than doing the full calculation.
     *
     * @return The resulting {@link WeaponFireInfo}.
     */
    WeaponFireInfo buildWeaponFireInfo(final Entity shooter,
          final MovePath flightPath,
          final Targetable target,
          final EntityState targetState,
          final WeaponMounted weapon,
          final AmmoMounted ammo,
          final Game game,
          final boolean assumeUnderFlightPath,
          final boolean guessToHit) {
        return new WeaponFireInfo(shooter, flightPath, target, targetState,
              weapon, ammo, game, assumeUnderFlightPath, guessToHit, owner, null);
    }

    /**
     * Creates a new {@link WeaponFireInfo} object containing data about firing the given weapon at the given target.
     *
     * @param shooter               The unit doing the shooting.
     * @param flightPath            The path the unit flies over this turn.
     * @param target                The target being fired on.
     * @param targetState           The current state of the target.
     * @param weapon                The weapon being fired.
     * @param game                  The current {@link Game}
     * @param assumeUnderFlightPath Set TRUE to assume the target is under the flight path and avoid doing the full
     *                              calculation.
     * @param guessToHit            Set TRUE to estimate the odds to hit rather than doing the full calculation.
     * @param bombPayloads          The bomb payload, as described in WeaponAttackAction.setBombPayload
     *
     * @return The resulting {@link WeaponFireInfo}.
     */
    private WeaponFireInfo buildWeaponFireInfo(final Entity shooter,
          final MovePath flightPath,
          final Targetable target,
          @SuppressWarnings("SameParameterValue") final EntityState targetState,
          final WeaponMounted weapon,
          final AmmoMounted ammo,
          final Game game,
          final boolean assumeUnderFlightPath,
          final boolean guessToHit,
          final HashMap<String, BombLoadout> bombPayloads) {
        return new WeaponFireInfo(shooter, flightPath, target, targetState,
              weapon, ammo, game, assumeUnderFlightPath, guessToHit, owner, bombPayloads);
    }

    /**
     * Creates a new {@link WeaponFireInfo} object containing data about firing the given weapon at the given target.
     *
     * @param shooter    The unit doing the shooting.
     * @param target     The target being fired on.
     * @param weapon     The weapon being fired.
     * @param game       The current {@link Game}
     * @param guessToHit Set TRUE to estimate the odds to hit rather than doing the full calculation.
     *
     * @return The resulting {@link WeaponFireInfo}.
     */
    WeaponFireInfo buildWeaponFireInfo(final Entity shooter,
          final Targetable target,
          final WeaponMounted weapon,
          final AmmoMounted ammo,
          final Game game,
          final boolean guessToHit) {
        return new WeaponFireInfo(shooter, target, weapon, ammo, game, guessToHit, owner);
    }

    /**
     * Creates a firing plan that fires all weapons with nonzero to hit value at a target ignoring heat, and using best
     * guess from different states. Does not change facing.
     *
     * @param shooter      The unit doing the shooting.
     * @param shooterState The current state of the shooter.
     * @param target       The unit being fired on.
     * @param targetState  The current state of the target.
     * @param game         The current {@link Game}
     *
     * @return The {@link FiringPlan} containing all weapons to be fired.
     */
    FiringPlan guessFullFiringPlan(final Entity shooter,
          @Nullable EntityState shooterState,
          final Targetable target,
          @Nullable EntityState targetState,
          final Game game) {
        if (shooterState == null) {
            shooterState = new EntityState(shooter);
        }
        if (targetState == null) {
            targetState = new EntityState(target);
        }

        final FiringPlan myPlan = new FiringPlan(target);

        // Shooting isn't possible if one of us isn't on the board.
        if ((shooter.getPosition() == null) || shooter.isOffBoard() ||
              !game.getBoard(shooter).contains(shooter.getPosition())) {
            LOGGER.error("Shooter's position is NULL/Off Board!");
            return myPlan;
        }
        if ((target.getPosition() == null) || target.isOffBoard() || !game.getBoard(target)
              .contains(target.getPosition())) {
            LOGGER.error("Target's position is NULL/Off Board!");
            return myPlan;
        }

        // For now, no shooting at targets on other boards
        if (shooter.getBoardId() != target.getBoardId()) {
            return myPlan;
        }

        if (shooter.isAirborne()
              && shooter.isLargeCraft()
              && shooter.isSpheroid()
              && game.getBoard(shooter).isGround()
              && !target.isAirborne()) {
            // This process takes a long time for no reason; the likelihood of being able to
            // strike or hit an enemy (other than Aero) is next to nil.
            LOGGER.debug("Skip guessing firing plan for airborne dropship {}", shooter.getShortName());
            return myPlan;
        }

        // cycle through my weapons
        for (final WeaponMounted weapon : shooter.getWeaponList()) {
            // respect restriction on manual AMS firing.
            if (weapon.getType().hasFlag(WeaponType.F_AMS) &&
                  (!game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_MANUAL_AMS) ||
                        !weapon.curMode().equals(Weapon.MODE_AMS_MANUAL))) {
                continue;
            }

            final WeaponType weaponType = weapon.getType();

            WeaponFireInfo bestShoot = null;

            // Energy / ammo-independent weapons
            if (effectivelyAmmoless(weaponType)) {
                bestShoot = buildWeaponFireInfo(shooter, target, weapon, null, game, true);
            } else {
                // For certain weapon types, look over all their loaded ammunition
                List<AmmoMounted> ammos;
                if (List.of(AmmoType.AmmoTypeEnum.ATM, AmmoType.AmmoTypeEnum.IATM, AmmoType.AmmoTypeEnum.MML)
                      .contains(weaponType.getAmmoType())) {
                    ammos = shooter.getAmmo(weapon);
                } else {
                    // Otherwise assume the current loaded ammo is suitable representative
                    ammos = new ArrayList<>();
                    ammos.add(weapon.getLinkedAmmo());
                }

                WeaponFireInfo shoot;
                for (AmmoMounted ammo : ammos) {
                    shoot = buildWeaponFireInfo(shooter,
                          shooterState,
                          target,
                          targetState,
                          weapon,
                          ammo,
                          game,
                          true);

                    // Choose first option, then best expected damage shot if possible, then the best to-hit
                    if (bestShoot == null
                        || shoot.getExpectedDamage() > bestShoot.getExpectedDamage()
                          || (shoot.getExpectedDamage() == bestShoot.getExpectedDamage()
                          && shoot.getProbabilityToHit() > bestShoot.getProbabilityToHit())) {
                        int switchedReason;
                        if (bestShoot == null) {
                            switchedReason = 1506;
                        } else if (shoot.getExpectedDamage() > bestShoot.getExpectedDamage()) {
                            switchedReason = 1503;
                        } else {
                            switchedReason = 1502;
                        }

                        bestShoot = shoot;

                        if (shoot.getAmmo() != null) {
                            bestShoot.getAmmo().setSwitchedReason(
                                  (bestShoot.getAmmo() == weapon.getLinkedAmmo()) ? 0 : switchedReason);
                        }
                    }
                }
            }

            if (bestShoot != null && 0 < bestShoot.getProbabilityToHit()) {
                myPlan.add(bestShoot);
            }
        }

        // Rank how useful this plan is.
        calculateUtility(myPlan, calcHeatTolerance(shooter, null), shooterState.isAero());

        // if we're in a position to drop bombs because we're an aircraft on a ground
        // map, then
        // the "alpha strike" may be a bombing plan.
        if (shooter.isAirborneAeroOnGroundMap()) {
            final FiringPlan bombingPlan = this.getDiveBombPlan(shooter, null, target, game, shooter.passedOver(target),
                  true);
            calculateUtility(bombingPlan, Entity.DOES_NOT_TRACK_HEAT, true); // bomb drops never cause heat

            if (bombingPlan.getUtility() > myPlan.getUtility()) {
                return bombingPlan;
            }
        }

        return myPlan;
    }

    /**
     * Creates a firing plan that fires all weapons with nonzero to hit value in a air to ground strike
     *
     * @param shooter               The unit doing the shooting.
     * @param target                The unit being fired on.
     * @param targetState           The current state of the target.
     * @param flightPath            The path the shooter is flying over.
     * @param game                  The current {@link Game}
     * @param assumeUnderFlightPath Set TRUE to automatically assume the target will be under the flight path rather
     *                              than going through the full calculation.
     *
     * @return The {@link FiringPlan} containing all weapons to be fired.
     */
    FiringPlan guessFullAirToGroundPlan(final Entity shooter,
          final Targetable target,
          @Nullable EntityState targetState,
          final MovePath flightPath,
          final Game game,
          final boolean assumeUnderFlightPath) {
        if (targetState == null) {
            targetState = new EntityState(target);
        }

        // Must fly over the target to hit it.
        if (!assumeUnderFlightPath && !isTargetUnderFlightPath(flightPath, targetState)) {
            return new FiringPlan(target);
        }

        final FiringPlan myPlan = new FiringPlan(target);

        // Shooting isn't possible if one of us isn't on the board.
        if ((shooter.getPosition() == null) || shooter.isOffBoard() ||
              !game.getBoard(shooter).contains(shooter.getPosition())) {
            LOGGER.error("Shooter's position is NULL/Off Board!");
            return myPlan;
        }

        if ((target.getPosition() == null) || target.isOffBoard() || !game.getBoard(target)
              .contains(target.getPosition())) {
            LOGGER.error("Target's position is NULL/Off Board!");
            return myPlan;
        }

        // if we have no bombs on board, we can't attack from down here
        if (AeroGroundPathFinder.NAP_OF_THE_EARTH >= flightPath.getFinalAltitude()
              && shooter.getBombs(BombType.F_GROUND_BOMB).isEmpty()) {
            LOGGER.error("Shooter will crash if striking at altitude 1!");
            return myPlan;
        }

        if (AeroGroundPathFinder.OPTIMAL_STRIKE_ALTITUDE < flightPath.getFinalAltitude()) {
            LOGGER.error("Shooter's altitude is too high!");
            return myPlan;
        }

        if (shooter.isAirborne() && shooter.isLargeCraft() && shooter.isSpheroid() && game.getBoard(shooter)
              .isGround()) {
            // This process takes a long time for no reason; the likelihood of being able to
            // strike or hit an enemy Aero is next to nil.
            LOGGER.debug("Skip guessing A2G firing plan for airborne dropship {}", shooter.getShortName());
            return myPlan;
        }

        // cycle through my weapons
        for (final WeaponMounted weapon : shooter.getWeaponList()) {
            // bombing attacks have to be carried out separately from other weapon attacks,
            // so we handle them in a special case
            if (weapon.isGroundBomb()) {
                continue;
            }

            final WeaponType weaponType = weapon.getType();

            WeaponFireInfo bestShoot = null;

            // Energy / ammo-independent weapons
            if (effectivelyAmmoless(weaponType)) {
                bestShoot = buildWeaponFireInfo(shooter, target, weapon, null, game, false);
            } else {
                // For certain weapon types, look over all their loaded ammunition
                List<AmmoMounted> ammos;
                if (List.of(AmmoType.AmmoTypeEnum.ATM, AmmoType.AmmoTypeEnum.IATM, AmmoType.AmmoTypeEnum.MML)
                      .contains(weaponType.getAmmoType())) {
                    ammos = shooter.getAmmo(weapon);
                } else {
                    // Otherwise assume the current loaded ammo is suitable representative
                    ammos = new ArrayList<>();
                    ammos.add(weapon.getLinkedAmmo());
                }

                WeaponFireInfo shoot;
                for (AmmoMounted ammo : ammos) {

                    shoot = buildWeaponFireInfo(shooter,
                          flightPath,
                          target,
                          targetState,
                          weapon,
                          ammo,
                          game,
                          true,
                          true);

                    // Choose best expected damage shot, not best to-hit
                    if (bestShoot == null ||
                        (shoot.getExpectedDamage() > bestShoot.getExpectedDamage())) {
                        bestShoot = shoot;
                    }
                }
            }

            // for now, just fire weapons that will do damage until we get to heat capacity
            if (bestShoot != null && 0 < bestShoot.getProbabilityToHit() &&
                  myPlan.getHeat() + bestShoot.getHeat() + shooter.getHeat() <= shooter.getHeatCapacity() &&
                  0 < bestShoot.getExpectedDamage()) {
                myPlan.add(bestShoot);
            }
        }

        // if we are here, we have already confirmed the target is under the flight path
        // and are guessing
        final FiringPlan bombPlan = getDiveBombPlan(shooter, flightPath, target, game, true, true);
        calculateUtility(bombPlan, Entity.DOES_NOT_TRACK_HEAT, shooter.isAero()); // bombs don't generate heat so don't
        // bother with this calculation

        // Rank how useful this plan is.
        calculateUtility(myPlan, calcHeatTolerance(shooter, null), shooter.isAero());

        if (myPlan.getUtility() >= bombPlan.getUtility()) {
            return myPlan;
        } else {
            return bombPlan;
        }
    }

    /**
     * Creates a firing plan that fires dive bombs, dropping all bombs on the given target
     *
     * @param shooter          The unit doing the shooting.
     * @param target           The unit being fired on.
     * @param game             The current {@link Game}
     * @param passedOverTarget Set TRUE to automatically assume the target will be under the flight path rather than
     *                         going through the full calculation.
     * @param guess            Whether we're just thinking about this firing plan or about to
     *
     * @return The {@link FiringPlan} containing all bombs on target, if the shooter is capable of dropping bombs.
     */
    protected FiringPlan getDiveBombPlan(final Entity shooter,
          final MovePath flightPath,
          final Targetable target,
          final Game game,
          final boolean passedOverTarget,
          final boolean guess) {
        final FiringPlan diveBombPlan = new FiringPlan(target);
        final HexTarget hexToBomb = new HexTarget(target.getPosition(),
              shooter.isAero() ? Targetable.TYPE_HEX_AERO_BOMB : Targetable.TYPE_HEX_BOMB);
        // Need this for to-hit calcs
        BombMounted exampleBomb;

        // things that cause us to avoid calculating a bomb plan:
        // 1. Target is flying Aerospace unit
        // 2. Target is VTOL not above blast-causing terrain
        // 3. Target is Submarine too far below surface level
        // 4. Target is hidden
        if (target.getTargetType() == Targetable.TYPE_ENTITY) {
            Entity entity = (Entity) target;
            Hex hex = game.getHexOf(entity);
            hexToBomb.setTargetLevel((hex != null) ? hex.getLevel() : 0);

            if (entity.isAirborne() || entity.isHidden()) {
                return diveBombPlan;
            }
            if (entity.isAirborneVTOLorWIGE()) {
                // If VTOL / WiGE movement and flying, can only be hit if over water
                // or buildings, and only if within a specific level range
                if (hex == null || !hex.containsAnyTerrainOf(Terrains.BLDG_ELEV, Terrains.WATER)) {
                    return diveBombPlan;
                }
                hexToBomb.setTargetLevel(hex.getLevel() + entity.getElevation());
            }
            // Submarine units can be bombed, but bombs impact the water surface and transfers 1 to 2
            // levels of depth downward.
            if (entity.getMovementMode().isSubmarine()) {
                if (hex == null || !hex.containsAnyTerrainOf(Terrains.WATER)) {
                    return diveBombPlan;
                }
                if (entity.getElevation() < -2) {
                    return diveBombPlan;
                }
                hexToBomb.setTargetLevel(hex.getLevel() + entity.getElevation());
            }
        }

        // not having any bombs (in the first place)
        final Iterator<WeaponMounted> weaponIter = shooter.getWeapons();
        if (weaponIter == null) {
            return diveBombPlan;
        }

        // not having any bombs (due to expenditure/damage)
        List<BombMounted> groundBombs = shooter.getBombs(BombType.F_GROUND_BOMB);
        if (groundBombs.isEmpty()) {
            return diveBombPlan;
        } else {
            exampleBomb = groundBombs.getFirst();
        }

        while (weaponIter.hasNext()) {
            final WeaponMounted weapon = weaponIter.next();
            if (weapon.getType().hasFlag(WeaponType.F_DIVE_BOMB)) {
                final HashMap<String, BombLoadout> bombPayloads = new HashMap<>();
                bombPayloads.put("internal", new BombLoadout());
                bombPayloads.put("external", new BombLoadout());

                // load up all droppable bombs, yeah baby! Mix thunder bombs and infernos 'cause
                // why the hell not.
                // seriously, though, TODO: more intelligent bomb drops
                for (final BombMounted bomb : shooter.getBombs(BombType.F_GROUND_BOMB)) {
                    BombTypeEnum bType = bomb.getType().getBombType();
                    if (bomb.isInternalBomb()) {
                        // Can only drop 6 internal bombs in one turn.
                        if (bombPayloads.get("internal").getCount(bType) < 6) {
                            bombPayloads.get("internal").addBombs(bType, 1);
                        }
                    } else {
                        bombPayloads.get("external").addBombs(bType, 1);
                    }
                }

                final WeaponFireInfo diveBomb = buildWeaponFireInfo(shooter,
                      flightPath,
                      hexToBomb,
                      null,
                      weapon,
                      exampleBomb,
                      game,
                      passedOverTarget,
                      guess,
                      bombPayloads);
                diveBombPlan.add(diveBomb);
                // To prevent adding more than one dive bomb action to the plan
                break;
            }
        }
        return diveBombPlan;
    }

    /**
     * Creates a firing plan that fires all weapons with nonzero to hit value at a target ignoring heat, and using
     * actual game rules from different states
     *
     * @param shooter The unit doing the shooting.
     * @param target  The unit being fired on.
     * @param game    The current {@link Game}
     *
     * @return The {@link FiringPlan} containing all weapons to be fired.
     */
    FiringPlan getFullFiringPlan(final Entity shooter,
          final Targetable target,
          final Map<WeaponMounted, Double> ammoConservation,
          final Game game) {
        final NumberFormat decimalFormatter = new DecimalFormat("0.000");
        final FiringPlan myPlan = new FiringPlan(target);

        // Shooting isn't possible if one of us isn't on the board.
        if ((shooter.getPosition() == null) || shooter.isOffBoard() ||
              !game.getBoard(shooter).contains(shooter.getPosition())) {
            LOGGER.error("Shooter's position is NULL/Off Board!");
            return myPlan;
        }
        if ((target.getPosition() == null) || target.isOffBoard() || !game.getBoard(target)
              .contains(target.getPosition())) {
            LOGGER.error("Target's position is NULL/Off Board!");
            return myPlan;
        }

        // cycle through my weapons; should probably filter out already-fired / IDF arty
        for (final WeaponMounted weapon : shooter.getWeaponList()) {
            if (!weapon.canFire()) {
                continue;
            }

            // respect restriction on manual AMS firing.
            if (weapon.getType().hasFlag(WeaponType.F_AMS) &&
                  (!game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_MANUAL_AMS) ||
                        !weapon.curMode().equals(Weapon.MODE_AMS_MANUAL))) {
                continue;
            }

            final double toHitThreshold = ammoConservation.get(weapon);
            final WeaponType weaponType = weapon.getType();

            WeaponFireInfo bestShoot = null;

            // Energy / ammo-independent weapons
            if (effectivelyAmmoless(weaponType)) {
                bestShoot = buildWeaponFireInfo(shooter, target, weapon, null, game, false);
            } else {
                // Check _all_ ammunition for _all_ weapons here.
                List<AmmoMounted> ammos;
                ammos = shooter.getAmmo(weapon);

                for (AmmoMounted ammo : ammos) {
                    WeaponFireInfo shoot = buildWeaponFireInfo(shooter, target, weapon, ammo, game, false);

                    // if we're below the threshold, try switching missile modes
                    if (shoot.getProbabilityToHit() <= toHitThreshold) {

                        int updatedMissileMode = switchMissileMode(weapon);

                        if (updatedMissileMode > -1) {
                            shoot = buildWeaponFireInfo(shooter, target, weapon, ammo, game, false);
                            shoot.setUpdatedFiringMode(updatedMissileMode);
                        }
                    }
                    // Choose best expected damage shot, not best to-hit
                    if (bestShoot == null ||
                        (shoot.getExpectedDamage() > bestShoot.getExpectedDamage())) {
                        bestShoot = shoot;
                    }
                }
            }

            // Choose the best shot
            if (bestShoot != null) {
                if ((bestShoot.getAmmo() != null) && bestShoot.getAmmo().getType().getMunitionType()
                      .contains(AmmoType.Munitions.M_DEAD_FIRE)) {
                    // Avoid weird interaction where Dead-Fire gets chosen despite out-of-range mod.
                    if (bestShoot.getToHit().getValue() == TargetRoll.AUTOMATIC_FAIL) {
                        LOGGER.debug("\nDead-fire selected despite impossible to-hit chance!  Skipping...");
                        continue;
                    }
                }
                // Attack should have a chance to hit, and expect to do non-zero damage; otherwise skip it
                if (bestShoot.getProbabilityToHit() > toHitThreshold && bestShoot.getExpectedDamage() > 0.0) {
                    myPlan.add(bestShoot);
                    continue;
                }
                LOGGER
                      .debug("\nTo Hit Chance ({}) for {} is less than threshold ({})",
                            decimalFormatter.format(bestShoot.getProbabilityToHit()),
                            weapon.getName(),
                            decimalFormatter.format(toHitThreshold));
            }
        }

        // Rank how useful this plan is.
        calculateUtility(myPlan, calcHeatTolerance(shooter, null), shooter.isAero());

        if (shooter.isAero()) {
            final FiringPlan bombingPlan = this.getDiveBombPlan(shooter, null, target, game, shooter.passedOver(target),
                  false);
            calculateUtility(bombingPlan, Entity.DOES_NOT_TRACK_HEAT, true); // bomb drops never cause heat

            // if the bombing plan actually involves doing something
            if (!bombingPlan.isEmpty() &&
                  (bombingPlan.getUtility() > myPlan.getUtility())) {
                return bombingPlan;
            }
        }

        return myPlan;
    }

    protected int calcHeatTolerance(final Entity entity,
          @Nullable Boolean isAero) {
        return calcHeatTolerance(entity, isAero, 0);
    }

    /**
     * Calculates how much weapon heat this unit is willing to generate before overheating becomes a
     * disutility. The tolerance is lowered by every source of heat the engine will add this turn on top
     * of the unit's current, already-resolved heat: heat already committed this turn (movement heat sits
     * in {@link Entity#heatBuildup} once the unit has moved), the projected heat of a move still being
     * evaluated ({@code predictedMovementHeat}), predicted environmental heat from planetary temperature
     * (see {@link #predictEnvironmentalHeat(Entity)}), active stealth armor heat, and engine critical heat
     * (see {@link #predictUnavoidableHeat(Entity)}). Extreme cold raises the tolerance, modelling the free
     * cooling the engine grants below -30 C.
     *
     * @param entity                the unit that would be firing
     * @param isAero                {@code true} if the shooter is an Aero (stiffer overheat penalty), or
     *                              {@code null} to derive it from {@code entity}
     * @param predictedMovementHeat heat the unit would gain from a move currently being evaluated but not
     *                              yet committed (0 during the firing phase, where committed movement heat
     *                              is already in {@link Entity#heatBuildup})
     *
     * @return the overheat tolerance, or {@link Entity#DOES_NOT_TRACK_HEAT} for units that ignore heat
     */
    protected int calcHeatTolerance(final Entity entity,
          @Nullable Boolean isAero,
          final int predictedMovementHeat) {

        // If the unit doesn't track heat, we won't worry about it.
        if (Entity.DOES_NOT_TRACK_HEAT == entity.getHeatCapacity()) {
            return Entity.DOES_NOT_TRACK_HEAT;
        }

        // Heat the unit carries into the heat phase whatever it fires, plus the projected heat of a move
        // still being evaluated.
        int projectedHeat = predictUnavoidableHeat(entity) + predictedMovementHeat;

        int baseTolerance = entity.getHeatCapacity() - projectedHeat;

        // if we've got a combat computer, we get an automatic
        if (entity.hasQuirk(OptionsConstants.QUIRK_POS_COMBAT_COMPUTER)) {
            baseTolerance += 4;
        }

        if (isAero == null) {
            isAero = entity.isAero();
        }

        // Aero's *really* don't want to overheat, so they don't get the extra slack non-Aeros do.
        int tolerance = isAero ? baseTolerance : baseTolerance + 5; // todo add Heat Tolerance to Behavior Settings.

        // A heat-activated standard TSM Mek wants to run up to its activation band, so the overheat penalty
        // must not fight the climb. Raise its tolerance to permit end-of-turn heat up to TSM_HEAT_CEILING
        // (kept below the shutdown roll): a plan whose weapon heat lands the Mek at or under that ceiling is
        // not treated as overheating. This lets it both reach and hold the threshold, while heat that would
        // push past the ceiling is still penalised. Applies whether or not TSM is active yet.
        if ((entity instanceof Mek mek) && mek.hasTSM(false)) {
            int tsmTolerance = (entity.getHeatCapacity() - projectedHeat) + TSM_HEAT_CEILING;
            tolerance = Math.max(tolerance, tsmTolerance);
        }

        // Log only the low-frequency firing-phase calls (predictedMovementHeat == 0). The path-ranker
        // calls this once per candidate path (a loop), so logging those would flood the log. MMLogger
        // checks the DEBUG level itself, so no explicit level guard is needed here.
        if (predictedMovementHeat == 0) {
            LOGGER.debug("[HeatEnv] {}: tolerance={} (capacity={}, heat={}, committedMove={}, "
                        + "environmental={}, stealth={}, engineCrits={})",
                  entity.getShortName(), tolerance, entity.getHeatCapacity(), entity.getHeat(),
                  entity.heatBuildup, predictEnvironmentalHeat(entity), stealthHeat(entity),
                  entity.getEngineCritHeat());
        }

        return tolerance;
    }

    /**
     * Predicts the heat the engine will add to (or remove from) this unit during the upcoming heat phase
     * because of planetary temperature. Mirrors {@code HeatResolver.adjustHeatExtremeTemp}: above 50 C
     * heat is added (halved for Meks with intact heat-dissipating armor); below -30 C the same number of
     * points is removed, which is a bonus the bot should exploit by firing more. Spaceborne units are
     * exempt, and temperatures in the -30 C to 50 C band produce no change.
     *
     * @param shooter the unit whose environmental heat is being predicted
     *
     * @return the signed heat change: positive when hot, negative (free cooling) when cold, {@code 0}
     *       otherwise
     */
    int predictEnvironmentalHeat(final Entity shooter) {
        if (shooter.isSpaceborne() || (shooter.getGame() == null)) {
            return 0;
        }

        PlanetaryConditions conditions = shooter.getGame().getPlanetaryConditions();
        int temperatureDifference = conditions.getTemperatureDifference(50, -30);
        if (temperatureDifference == 0) {
            return 0;
        }

        if (conditions.getTemperature() > 50) {
            return Game.rulesManager.getRulesArmor().reduceExtremeHeat(shooter, temperatureDifference);
        }

        // Extreme cold: the engine removes heat, so treat it as extra tolerance.
        return -temperatureDifference;
    }

    /**
     * Estimates the heat this unit will carry after the upcoming heat phase if it executes a firing plan
     * of the given weapon heat: its current heat plus everything the engine will add this turn (committed
     * movement heat, predicted environmental heat, active-stealth-armor heat, engine critical heat, and the
     * plan's weapon heat; see {@link #predictUnavoidableHeat(Entity)}) minus its heat-sink dissipation ({@link Entity#getHeatCapacity()}), floored at zero. Unlike a raw
     * sum of heat sources this accounts for heat sinks shedding heat every turn, so a well-cooled unit may
     * never reach a target heat level no matter what it fires.
     *
     * @param shooter    the unit whose end-of-turn heat is being estimated
     * @param weaponHeat the weapon heat of the firing plan under consideration
     *
     * @return the estimated post-heat-phase heat, never negative
     */
    int projectedEndOfTurnHeat(final Entity shooter, final int weaponHeat) {
        if (Entity.DOES_NOT_TRACK_HEAT == shooter.getHeatCapacity()) {
            return 0;
        }

        int gains = predictUnavoidableHeat(shooter) + weaponHeat;
        return Math.max(0, gains - shooter.getHeatCapacity());
    }

    /**
     * Sums the heat this unit carries into the upcoming heat phase regardless of the firing plan chosen: its
     * current heat, movement heat already committed this turn ({@link Entity#heatBuildup}), predicted
     * environmental heat, active stealth armor heat, and engine critical heat. Both
     * {@link #calcHeatTolerance(Entity, Boolean, int)} and {@link #projectedEndOfTurnHeat(Entity, int)} build
     * their projection from this, so a new heat source added here reaches both.
     * <p>
     * Engine critical heat is taken from {@link Entity#getEngineCritHeat()}, the same value {@code HeatResolver}
     * charges every turn, so the forecast matches whatever that method reports for the unit type (including
     * heat from partial engine repairs).
     * </p>
     *
     * @param shooter the unit whose heat is being projected
     *
     * @return the heat gained before any weapon heat and before heat-sink dissipation; may be lowered by
     *       extreme cold
     */
    int predictUnavoidableHeat(final Entity shooter) {
        return shooter.getHeat() + shooter.heatBuildup + predictEnvironmentalHeat(shooter) + stealthHeat(shooter)
              + shooter.getEngineCritHeat();
    }

    /**
     * @param shooter the unit to check
     *
     * @return the heat active stealth armor adds this turn, or {@code 0} if stealth is off
     */
    private int stealthHeat(final Entity shooter) {
        return shooter.isStealthOn() ? ArmorType.STEALTH_ARMOR_HEAT : 0;
    }

    /**
     * Creates an array that gives the 'best' firing plan (the maximum utility) under the heat of the index
     *
     * @param shooter     The unit doing the shooting.
     * @param alphaStrike The alpha strike plan.
     *
     * @return An array of all the resulting firing plans.
     */
    FiringPlan[] calcFiringPlansUnderHeat(final Entity shooter, final FiringPlan alphaStrike) {

        // can't be lower than zero heat
        int maxHeat = alphaStrike.getHeat();
        if (0 > maxHeat) {
            maxHeat = 0;
        }

        final Targetable target = alphaStrike.getTarget();

        final boolean isAero = shooter.isAero();
        final int heatTolerance = calcHeatTolerance(shooter, isAero);

        // How many plans do I need to compute?
        final FiringPlan[] bestPlans;
        if (shooter instanceof Infantry) {
            bestPlans = new FiringPlan[maxHeat + 4];
        } else {
            bestPlans = new FiringPlan[maxHeat + 1];
        }

        // First plan is a plan that fires only heatless weapons.
        // The remaining plans will build at least some heat.
        // we include arm flip information into the regular heat plans, but infantry
        // don't flip arms so we don't bother.
        bestPlans[0] = new FiringPlan(target, alphaStrike.getFlipArms());
        final FiringPlan nonZeroHeatOptions = new FiringPlan(target);
        final FiringPlan swarmAttack = new FiringPlan(target);
        final FiringPlan legAttack = new FiringPlan(target);
        final FiringPlan fieldGuns = new FiringPlan(target);
        for (final WeaponFireInfo weaponFireInfo : alphaStrike) {

            // Leg and swarm attacks can't be mixed with any other attacks, so we have to
            // consider each of those separately.
            if (shooter instanceof Infantry) {
                if ((weaponFireInfo.getWeapon().getType()).getInternalName().equals(Infantry.LEG_ATTACK)) {
                    legAttack.add(weaponFireInfo);
                    continue;
                } else if ((weaponFireInfo.getWeapon().getType()).getInternalName().equals(Infantry.SWARM_MEK)) {
                    swarmAttack.add(weaponFireInfo);
                    continue;
                } else if ((weaponFireInfo.getWeapon().getType()) instanceof StopSwarmAttack) {
                    // We probably shouldn't consider stopping swarm attacks, since Princess isn't
                    // smart enough to recognize the rare situations when this is a good idea
                    // (e.g. planning to put lots of allied fire on the swarm target next turn,
                    // target is likely to explode and ammo explosion splash damage is on, etc).
                    continue;
                } else if (!(shooter instanceof BattleArmor)
                      && (ConvInfantry.LOC_FIELD_GUNS == weaponFireInfo.getWeapon().getLocation())) {
                    fieldGuns.add(weaponFireInfo);
                    continue;
                }
            }
            if (0 == weaponFireInfo.getHeat()) {
                bestPlans[0].add(weaponFireInfo);
            } else {
                nonZeroHeatOptions.add(weaponFireInfo);
            }
        }
        calculateUtility(bestPlans[0], heatTolerance, isAero);

        if (shooter instanceof Infantry) {
            calculateUtility(swarmAttack, heatTolerance, isAero);
            calculateUtility(legAttack, heatTolerance, isAero);
            calculateUtility(fieldGuns, heatTolerance, isAero);
            // Add these plans to the end of the list.
            bestPlans[maxHeat + 1] = swarmAttack;
            bestPlans[maxHeat + 2] = legAttack;
            bestPlans[maxHeat + 3] = fieldGuns;
        }

        // build up heat table
        for (int heatLevel = 1; heatLevel <= maxHeat; heatLevel++) {
            bestPlans[heatLevel] = new FiringPlan(target);

            // Include all the firing options that exist at the last heat level.
            bestPlans[heatLevel].addAll(bestPlans[heatLevel - 1]);
            calculateUtility(bestPlans[heatLevel], heatTolerance, isAero);

            for (final WeaponFireInfo weaponFireInfo : nonZeroHeatOptions) {

                final int leftoverHeatCapacity = heatLevel - weaponFireInfo.getHeat();

                // If this attack produces heat and is not already included in the plan, check
                // its utility.
                if ((0 <= leftoverHeatCapacity) &&
                      !bestPlans[leftoverHeatCapacity].containsWeapon(weaponFireInfo.getWeapon())) {

                    // make sure to pass along arm flip state from the alpha strike, if any
                    final FiringPlan testPlan = new FiringPlan(target, alphaStrike.getFlipArms());
                    testPlan.addAll(bestPlans[heatLevel - weaponFireInfo.getHeat()]);
                    testPlan.add(weaponFireInfo);
                    calculateUtility(testPlan, heatTolerance, isAero);

                    // If this plan has a higher utility, add it.
                    if (testPlan.getUtility() > bestPlans[heatLevel].getUtility()) {
                        bestPlans[heatLevel] = testPlan;
                    }
                }
            }
        }

        // if we are an aero blasting away at ground targets, another good option for a
        // heatless plan is to bomb the crap out of the enemy
        // bombs cannot be mixed with other attack types, so we calculate it separately
        // and overwrite the 0-heat plan if it's better
        // currently, this will probably result in the aero blowing its bomb load as
        // soon as it passes over an enemy
        // dropping everything it has, including specialized munitions such as thunder
        // bombs and infernos
        if (shooter.isAirborne() && !shooter.getBombs(BombType.F_GROUND_BOMB).isEmpty()) {
            final FiringPlan diveBombPlan = this.getDiveBombPlan(shooter, null, target,
                  shooter.getGame(), shooter.passedOver(target), false);

            calculateUtility(diveBombPlan, Entity.DOES_NOT_TRACK_HEAT, true);
            if (diveBombPlan.getUtility() > bestPlans[0].getUtility()) {
                bestPlans[0] = diveBombPlan;
            }
        }

        return bestPlans;
    }

    /**
     * Gets the 'best' firing plan, using heat as a disutility. No twisting is done
     *
     * @param shooter The unit doing the shooting.
     * @param target  The unit being shot at.
     * @param game    The current {@link Game}
     *
     * @return the 'best' firing plan, using heat as a disutility.
     */
    FiringPlan getBestFiringPlan(final Entity shooter,
          final Targetable target,
          final Game game,
          final Map<WeaponMounted, Double> ammoConservation) {

        // Start with an alpha strike.
        FiringPlan alphaStrike = getFullFiringPlan(shooter, target,
              ammoConservation, game);

        if (shooter.canFlipArms()) {
            shooter.setArmsFlipped(true, false);
            FiringPlan betaStrike = getFullFiringPlan(shooter, target, ammoConservation, game);
            betaStrike.setFlipArms(true);
            if (betaStrike.getUtility() > alphaStrike.getUtility()) {
                alphaStrike = betaStrike;
            }

            shooter.setArmsFlipped(false, false);
        }

        // Although they don't track heat, infantry/BA do need to make tradeoffs
        // between firing different weapons, because swarm/leg attacks are
        // mutually exclusive with normal firing, so we treat them similarly to
        // heat-tracking units.

        // conventional fighters can drop bombs
        if (Entity.DOES_NOT_TRACK_HEAT == shooter.getHeatCapacity()
              && ((shooter.getEntityType() & Entity.ETYPE_INFANTRY) == 0)) {
            return alphaStrike; // No need to worry about heat if the unit doesn't track it.
        }

        // Get all the best plans that generate less heat than an alpha strike.
        final FiringPlan[] allPlans = calcFiringPlansUnderHeat(shooter, alphaStrike);

        // Determine the best plan taking into account our heat tolerance.
        return getBestFiringPlanUnderHeat(target, shooter, allPlans);
    }

    /**
     * Guesses the 'best' firing plan under a certain heat No twisting is done
     *
     * @param shooter      The unit doing the shooting.
     * @param shooterState The current state of the shooting unit.
     * @param target       The unit being shot at.
     * @param targetState  The current state of the target unit.
     * @param maxHeat      How much heat we're willing to tolerate.
     * @param game         The current {@link Game}
     *
     * @return the 'best' firing plan under a certain heat.
     */
    protected FiringPlan guessBestFiringPlanUnderHeat(final Entity shooter,
          @Nullable final EntityState shooterState,
          final Targetable target,
          @Nullable final EntityState targetState,
          int maxHeat,
          final Game game) {

        // can't have less than zero heat
        if (0 > maxHeat) {
            maxHeat = 0;
        }

        // Start with an alpha strike. If it falls under our heat limit, use it.
        FiringPlan alphaStrike = guessFullFiringPlan(shooter, shooterState,
              target, targetState, game);

        if (shooter.canFlipArms()) {
            shooter.setArmsFlipped(true, false);
            FiringPlan betaStrike = guessFullFiringPlan(shooter, shooterState,
                  target, targetState, game);
            betaStrike.setFlipArms(true);
            if (betaStrike.getUtility() > alphaStrike.getUtility()) {
                alphaStrike = betaStrike;
            }

            shooter.setArmsFlipped(false, false);
        }

        // Infantry and BA may have alternative options, so we need to consider
        // different firing options.
        if (alphaStrike.getHeat() <= maxHeat && !(shooter instanceof Infantry)) {
            return alphaStrike;
        }

        // Get the best firing plan that falls under our heat limit.
        // Now emulates the logic from getBestFiringPlanUnderHeat, rather than sorting
        // the firing plans low to high then picking the lowest one
        final FiringPlan[] heatPlans = calcFiringPlansUnderHeat(shooter, alphaStrike);
        FiringPlan bestPlan = new FiringPlan(target);

        for (final FiringPlan firingPlan : heatPlans) {
            if ((bestPlan.getUtility() < firingPlan.getUtility())) {
                bestPlan = firingPlan;
            }
        }
        return bestPlan;
    }

    private FiringPlan getBestFiringPlanUnderHeat(final Targetable target,
          final Entity shooter,
          final FiringPlan[] allPlans) {

        // Determine the best plan taking into account our heat tolerance.
        FiringPlan bestPlan = new FiringPlan(target);
        final boolean isAero = shooter.isAero();
        final int heatTolerance = calcHeatTolerance(shooter, isAero);
        calculateUtility(bestPlan, heatTolerance, isAero);
        applyTsmHeatIncentive(shooter, bestPlan);
        for (final FiringPlan firingPlan : allPlans) {
            calculateUtility(firingPlan, heatTolerance, isAero);
            applyTsmHeatIncentive(shooter, firingPlan);
            if ((bestPlan.getUtility() < firingPlan.getUtility())) {
                bestPlan = firingPlan;
            }
        }
        return bestPlan;
    }

    /**
     * Adds a utility bonus for a Mek carrying heat-activated standard Triple-Strength Myomer when a
     * firing plan would bring its projected end-of-turn heat up to the {@link #TSM_DESIRED_HEAT}
     * activation threshold. TSM grants +2 walk MP and double physical damage, so a TSM Mek wants to run
     * hot; this nudges it to fire enough to switch TSM on. The reward peaks at the threshold and tapers to
     * zero at {@link #TSM_HEAT_CEILING}, so the Mek stays as close to the threshold as it can rather than
     * riding up into shutdown territory; heat past the ceiling gets no reward and the overheat disutility
     * pulls it back. A plan that adds no weapon heat earns nothing, so a Mek already hot from passive
     * sources is not nudged toward not firing. No effect on non-TSM Meks or on prototype/industrial TSM,
     * which do not use the heat threshold.
     *
     * @param shooter    the unit doing the shooting
     * @param firingPlan the plan whose utility is adjusted in place
     */
    protected void applyTsmHeatIncentive(final Entity shooter, final FiringPlan firingPlan) {
        if (!(shooter instanceof Mek mek) || !mek.hasTSM(false)) {
            return;
        }

        // Only reward plans that actually build heat toward the threshold. A plan that adds no weapon heat
        // (the empty placeholder plan, or one made entirely of heatless weapons) contributes nothing to TSM
        // activation, so it must not earn the incentive - otherwise a Mek already hot from passive sources
        // (current heat, stealth armor, planetary temperature) could be nudged toward not firing.
        if (firingPlan.getHeat() <= 0) {
            return;
        }

        int projectedHeat = projectedEndOfTurnHeat(shooter, firingPlan.getHeat());
        if (projectedHeat <= 0) {
            return;
        }

        // Reward rises with heat up to the activation threshold, then tapers back to zero at the ceiling,
        // so among plans that keep TSM on the Mek prefers the one closest to the threshold and does not
        // ride the heat scale up toward shutdown.
        double bonus;
        if (projectedHeat < TSM_DESIRED_HEAT) {
            bonus = TSM_ACTIVATION_UTILITY * ((double) projectedHeat / TSM_DESIRED_HEAT);
        } else {
            int band = Math.max(1, TSM_HEAT_CEILING - TSM_DESIRED_HEAT);
            double overshoot = projectedHeat - TSM_DESIRED_HEAT;
            bonus = TSM_ACTIVATION_UTILITY * Math.max(0.0, 1.0 - (overshoot / band));
        }
        if (bonus <= 0.0) {
            return;
        }
        firingPlan.setUtility(firingPlan.getUtility() + bonus);

        LOGGER.debug("[HeatTSM] {}: projected end-of-turn heat {} toward target {} -> TSM utility bonus {}",
              mek.getShortName(), projectedHeat, TSM_DESIRED_HEAT, bonus);
    }

    /**
     * Reports whether firing this plan is what switches a heat-activated standard Triple-Strength Myomer
     * on this turn: the shooter's projected end-of-turn heat reaches {@link #TSM_DESIRED_HEAT} with the
     * plan's heat but would fall short of it without. This lets callers keep an otherwise trivial
     * heat-building shot instead of discarding it (for example, in favour of spotting for indirect fire).
     * Returns {@code false} for non-TSM Meks, prototype/industrial TSM, and Meks already at or above the
     * activation threshold on their own (which do not need the shot to stay active).
     *
     * @param shooter    the unit doing the shooting
     * @param firingPlan the firing plan under consideration
     *
     * @return {@code true} if firing the plan activates standard TSM this turn, otherwise {@code false}
     */
    protected boolean firingActivatesTsm(final Entity shooter, final FiringPlan firingPlan) {
        if (!(shooter instanceof Mek mek) || !mek.hasTSM(false)) {
            return false;
        }

        int heatWithoutPlan = projectedEndOfTurnHeat(shooter, 0);
        int heatWithPlan = projectedEndOfTurnHeat(shooter, firingPlan.getHeat());
        return (heatWithPlan >= TSM_DESIRED_HEAT) && (heatWithoutPlan < TSM_DESIRED_HEAT);
    }

    /**
     * @param shooter the unit to check
     *
     * @return {@code true} if the shooter has at least one weapon in a Directional Torso Mount whose arc can still be
     *       changed (BMM p.83), so it is worth orienting mounts during fire planning
     */
    private boolean usesDirectionalTorsoMounts(Entity shooter) {
        for (final WeaponMounted weapon : shooter.getWeaponList()) {
            if (isPlannableDirectionalMount(weapon)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param weapon the weapon to test
     *
     * @return {@code true} if the weapon is a 2-point Directional Torso Mount whose arc Princess can plan (front or
     *       rear). The 3-point 360-degree quad turret is deliberately excluded: Princess only plans the front/rear flip
     *       and cannot represent that mount's 0-5 facing offset, so it must not be mutated by the fire planner (doing
     *       so would snap it to front/rear).
     */
    private static boolean isPlannableDirectionalMount(WeaponMounted weapon) {
        return weapon.hasDirectionalTorsoMount()
              && !weapon.hasDirectional360TorsoMount()
              && !weapon.isDirectionalMountLocked();
    }

    /**
     * @param shooter the unit whose mount facings to capture
     *
     * @return a map of equipment number to the current rear/front flag for every changeable Directional Torso Mount
     *       weapon, so it can be restored after the (mutating) fire-planning search
     */
    private Map<Integer, Boolean> saveDirectionalMountFacings(Entity shooter) {
        final Map<Integer, Boolean> saved = new HashMap<>();
        for (final WeaponMounted weapon : shooter.getWeaponList()) {
            if (isPlannableDirectionalMount(weapon)) {
                saved.put(shooter.getEquipmentNum(weapon), weapon.isDirectionalMountRear());
            }
        }
        return saved;
    }

    private void restoreDirectionalMountFacings(Entity shooter, Map<Integer, Boolean> savedFacings) {
        for (final Map.Entry<Integer, Boolean> entry : savedFacings.entrySet()) {
            shooter.getEquipment(entry.getKey()).setDirectionalMountRear(entry.getValue());
        }
    }

    /**
     * Points each changeable Directional Torso Mount weapon (BMM p.83) toward the target for the shooter's current
     * facing - front if the target is in the front arc, otherwise rear if it is in the rear arc - mutating the mounts
     * in place so the subsequent to-hit evaluation sees the right arc.
     *
     * @param shooter         the firing unit
     * @param target          the target the plan is being built against
     * @param originalFacings the mount facings before planning, to detect which mounts actually flip
     *
     * @return a map of equipment number to chosen rear/front flag for only the mounts whose facing differs from the
     *       original (i.e. the arc changes this plan must declare to the server)
     */
    private Map<Integer, Boolean> orientDirectionalMountsAtTarget(Entity shooter, Targetable target,
          Map<Integer, Boolean> originalFacings) {
        final Map<Integer, Boolean> flips = new HashMap<>();
        final Coords shooterPosition = shooter.getPosition();
        final Coords targetPosition = (target == null) ? null : target.getPosition();
        if ((shooterPosition == null) || (targetPosition == null)) {
            return flips;
        }
        for (final WeaponMounted weapon : shooter.getWeaponList()) {
            if (!isPlannableDirectionalMount(weapon)) {
                continue;
            }
            final int weaponNumber = shooter.getEquipmentNum(weapon);
            final int facing = shooter.isSecondaryArcWeapon(weaponNumber)
                  ? shooter.getSecondaryFacing() : shooter.getFacing();
            final boolean inFront = isInArc(shooterPosition, facing, targetPosition, Compute.ARC_FORWARD);
            final boolean rear = !inFront
                  && isInArc(shooterPosition, facing, targetPosition, Compute.ARC_REAR);
            weapon.setDirectionalMountRear(rear);
            if (originalFacings.containsKey(weaponNumber) && (originalFacings.get(weaponNumber) != rear)) {
                flips.put(weaponNumber, rear);
            }
        }
        return flips;
    }

    /**
     * Figures out the best firing plan
     *
     * @param params - the appropriate firing plan calculation parameters
     *
     * @return the 'best' firing plan - uses heat as disutility and includes the possibility of twisting
     */
    FiringPlan determineBestFiringPlan(final FiringPlanCalculationParameters params) {
        // unpack parameters for easier reference
        final Entity shooter = params.getShooter();
        final Targetable target = params.getTarget();
        final EntityState shooterState = params.getShooterState();
        final EntityState targetState = params.getTargetState();
        final int maxHeat = params.getMaxHeat();
        final Map<WeaponMounted, Double> ammoConservation = params.getAmmoConservation();

        // Directional Torso Mounts (BMM p.83) are oriented toward the target during real fire planning
        // (the GET path); the mount flags are mutated in place and restored when planning finishes.
        final boolean orientMounts = (params.getCalculationType()
              == FiringPlanCalculationParameters.FiringPlanCalculationType.GET)
              && usesDirectionalTorsoMounts(shooter);
        final Map<Integer, Boolean> originalMountFacings =
              orientMounts ? saveDirectionalMountFacings(shooter) : Map.of();

        // Get the best plan without any twists.
        Map<Integer, Boolean> noTwistMountFlips =
              orientMounts ? orientDirectionalMountsAtTarget(shooter, target, originalMountFacings) : Map.of();
        FiringPlan noTwistPlan = switch (params.getCalculationType()) {
            case GET -> getBestFiringPlan(shooter, target, owner.getGame(), ammoConservation);
            case GUESS -> guessBestFiringPlanUnderHeat(shooter,
                  shooterState,
                  target,
                  targetState,
                  maxHeat,
                  owner.getGame());
        };
        noTwistPlan.setDirectionalMountFacings(noTwistMountFlips);

        // If we can't change facing, we're done.
        if (!params.getShooter().canChangeSecondaryFacing()) {
            if (orientMounts) {
                restoreDirectionalMountFacings(shooter, originalMountFacings);
            }
            return noTwistPlan;
        }

        // Keep track of our original facing so we can go back to it.
        final int originalFacing = shooter.getSecondaryFacing();

        final List<Integer> validFacingChanges = getValidFacingChanges(shooter);

        // Now, we loop through all possible facings. If one facing produces a better
        // plan
        // than what we currently have as the best plan then use that. Start with "no
        // twist" as default.
        FiringPlan bestFiringPlan = noTwistPlan;
        for (final int currentTwist : validFacingChanges) {
            shooter.setSecondaryFacing(correctFacing(originalFacing + currentTwist), false);

            Map<Integer, Boolean> twistMountFlips = orientMounts
                  ? orientDirectionalMountsAtTarget(shooter, target, originalMountFacings) : Map.of();
            FiringPlan twistPlan = switch (params.getCalculationType()) {
                case GET -> getBestFiringPlan(shooter, target, owner.getGame(), ammoConservation);
                case GUESS -> guessBestFiringPlanUnderHeat(shooter,
                      shooterState,
                      target,
                      targetState,
                      maxHeat,
                      owner.getGame());
            };
            twistPlan.setTwist(currentTwist);
            twistPlan.setDirectionalMountFacings(twistMountFlips);

            if (twistPlan.getUtility() > bestFiringPlan.getUtility()) {
                bestFiringPlan = twistPlan;
            }
        }

        // Back to where we started.
        shooter.setSecondaryFacing(originalFacing, false);
        if (orientMounts) {
            restoreDirectionalMountFacings(shooter, originalMountFacings);
        }

        return bestFiringPlan;
    }

    /**
     * Determines if the given entity can use indirect fire as in LRMs.
     */
    public boolean entityCanIndirectFireMissile(FireControlState fireControlState, Entity shooter) {
        // cache the results of our computation
        if (fireControlState.getEntityIDFStates().containsKey(shooter.getId())) {
            return fireControlState.getEntityIDFStates().get(shooter.getId());
        }

        // airborne aerospace units cannot use indirect fire
        if (shooter.isAirborne()) {
            fireControlState.getEntityIDFStates().put(shooter.getId(), false);
            return false;
        }

        try {
            // Beware concurrent modification
            for (Mounted<?> weapon : shooter.getWeaponList()) {
                if (weapon.hasModeType(Weapon.MODE_MISSILE_INDIRECT) || weapon.hasModeType(Weapon.MODE_INDIRECT_HEAT)) {
                    fireControlState.getEntityIDFStates().put(shooter.getId(), true);
                    return true;
                }
            }
        } catch (ConcurrentModificationException e) {
            // Needs more investigation, but for now just say IDF mode can't change right
            // now.
            LOGGER.error(e, e.getMessage());
        }

        fireControlState.getEntityIDFStates().put(shooter.getId(), false);
        return false;
    }

    /**
     * Determines if the given entity (potentially employing a given firing plan) can/should spot. If yes, then return a
     * spot action.
     */
    public SpotAction getSpotAction(FiringPlan plan, Entity spotter, FireControlState fireControlState) {
        // logic applies as follows:
        // if I am disqualified from spotting, don't spot
        // disqualifies are:
        // legally can't spot
        // am firing and don't have a command console to mitigate the spotting penalty
        // otherwise, attempt to spot the closest enemy
        // Split the disqualifiers so each failure logs its own reason - a playtest can grep princess.log for
        // [Spot] to see exactly why a unit did or did not spot.
        if (spotter.isSpotting()) {
            LOGGER.debug("[Spot] {}: not spotting - already spotting this round", spotter.getDisplayName());
            return null;
        }
        if (!spotter.canSpot()) {
            LOGGER.debug("[Spot] {}: not spotting - unit cannot spot (sprinted, off-board, evading or inactive)",
                  spotter.getDisplayName());
            return null;
        }
        if (spotter.isNarcedBy(INarcPod.HAYWIRE)) {
            LOGGER.debug("[Spot] {}: not spotting - jammed by a HAYWIRE iNarc pod", spotter.getDisplayName());
            return null;
        }
        boolean firingForUsefulDamage = (plan != null) && (plan.getExpectedDamage() >= MIN_USEFUL_FIRING_DAMAGE);
        if (firingForUsefulDamage && !spotter.getCrew().hasActiveCommandConsole()) {
            LOGGER.debug("[Spot] {}: not spotting - firing for {} damage (>= {}) with no command console to offset "
                        + "the spotting penalty", spotter.getDisplayName(), plan.getExpectedDamage(),
                  MIN_USEFUL_FIRING_DAMAGE);
            return null;
        }

        List<Targetable> enemyTargets = getAllTargetableEnemyEntities(
              spotter.getOwner(), spotter.getGame(), fireControlState);
        List<Targetable> closestTargets = new ArrayList<>();
        int shortestDistance = Integer.MAX_VALUE;

        // loop through all enemy targets, pick a random one out of the closest.
        // future revision: pick one that's the least evasive
        for (Targetable target : enemyTargets) {
            // don't spot aerospace units
            if (target.isAirborne()) {
                continue;
            }

            // don't spot sensor returns
            if ((target.getTargetType() == Targetable.TYPE_ENTITY) &&
                  ((Entity) target).isSensorReturn(spotter.getOwner())) {
                continue;
            }

            LosEffects effects = LosEffects.calculateLOS(spotter.getGame(), spotter, target);

            // if we're in LOS
            if (effects.canSee()) {
                int targetDistance = spotter.getPosition().distance(target.getPosition());
                if (targetDistance < shortestDistance) {
                    shortestDistance = targetDistance;
                    closestTargets.clear();
                    closestTargets.add(target);
                } else if (targetDistance == shortestDistance) {
                    closestTargets.add(target);
                }
            }
        }

        // if we found one or more targets, pick at random from the closest ones.
        // otherwise, we still can't spot
        if (!closestTargets.isEmpty()) {
            Targetable target = closestTargets.get(Compute.randomInt(closestTargets.size()));
            LOGGER.debug("[Spot] {}: spotting {} at {} hexes for indirect fire", spotter.getDisplayName(),
                  target.getDisplayName(), spotter.getPosition().distance(target.getPosition()));
            return new SpotAction(spotter.getId(), target);
        }

        LOGGER.debug("[Spot] {}: not spotting - no enemy in line of sight", spotter.getDisplayName());
        return null;
    }

    /**
     * Gets all the entities that are potential targets
     *
     * @param shooter The unit doing the shooting.
     * @param game    The current {@link Game}
     *
     * @return A list of potential targets.
     */
    protected List<Targetable> getTargetableEnemyEntities(final Entity shooter,
          final Game game,
          final FireControlState fireControlState) {
        final List<Targetable> targetableEnemyList = new ArrayList<>();

        boolean shooterHasIDF = entityCanIndirectFireMissile(fireControlState, shooter);

        // Go through every enemy unit
        for (final Entity entity : owner.getEnemyEntities()) {

            // If they are my enemy and we can either see them or have IDF capability
            if (entity.isTargetable()) {
                final LosEffects effects = LosEffects.calculateLOS(game, shooter, entity);

                // if we're in LOS or we have IDF capability
                if (effects.canSee() || shooterHasIDF) {
                    targetableEnemyList.add(entity);
                }
            }
        }

        // Add in potential building targets and the like.
        targetableEnemyList.addAll(fireControlState.getAdditionalTargets());

        return targetableEnemyList;
    }

    /**
     * Variation on getTargetableEnemyEntities. Returns all possible enemy targets, regardless of LOS status.
     *
     * @param player The player from whose perspective enemies are determined.
     * @param game   The current {@link Game}
     *
     * @return A list of potential targets.
     */
    static List<Targetable> getAllTargetableEnemyEntities(final Player player, final Game game,
          final FireControlState fireControlState) {
        final List<Targetable> targetableEnemyList = new ArrayList<>();

        // Go through every unit in the game.
        for (final Entity entity : game.getEntitiesVector()) {
            // If they are my enemy and on the board, they're a target.
            if (entity.getOwner().isEnemyOf(player)
                && (entity.getPosition() != null)
                  && !entity.isOffBoard()
                  && entity.isTargetable()
                  && !entity.isAbandoned()
                && (entity.getCrew() != null) && !entity.getCrew().isDead()) {
                targetableEnemyList.add(entity);
            }
        }

        // Add in potential building targets and the like.
        targetableEnemyList.addAll(fireControlState.getAdditionalTargets());

        return targetableEnemyList;
    }

    /**
     * This is it. Calculate the 'best' possible firing plan for this entity. Overload this function if you think you
     * can do better.
     *
     * @param shooter The unit doing the shooting.
     * @param game    The current {@link Game}
     *
     * @return The best firing plan according to our calculations.
     */
    FiringPlan getBestFiringPlan(final Entity shooter,
          final IHonorUtil honorUtil,
          final Game game,
          final Map<WeaponMounted, Double> ammoConservation) {
        FiringPlan bestPlan = null;
        // the enemy the player ordered this shooter to attack, if any: it is shot whenever it can be hit at all
        final Integer orderedTargetId = owner.followsUnitOrders()
              ? owner.getUnitOrdersFollower().orderedTargetId(shooter).orElse(null) : null;
        FiringPlan orderedPlan = null;

        // Get a list of potential targets.
        final List<Targetable> enemies = getTargetableEnemyEntities(shooter, game, owner.getFireControlState());

        // Loop through each enemy and find the best plan for attacking them.
        for (final Targetable enemy : enemies) {
            final boolean isOrderedTarget = (orderedTargetId != null) && (enemy instanceof Entity)
                  && (enemy.getId() == orderedTargetId);
            if (!isOrderedTarget && owner.getBehaviorSettings().getIgnoredUnitTargets().contains(enemy.getId())) {
                LOGGER.info("{} is being explicitly ignored", enemy.getDisplayName());
                continue;
            }

            final int playerId = enemy.getOwnerId();
            final boolean priorityTarget = isOrderedTarget || owner.getPriorityUnitTargets().contains(enemy.getId());
            final boolean isEnemyBroken = honorUtil.isEnemyBroken(enemy.getId(), playerId, owner.getForcedWithdrawal());
            // Only skip retreating enemies that are not priority targets so long as they haven't fired on me while retreating.
            if (!priorityTarget && isEnemyBroken) {
                LOGGER.info("{} is broken and not priority - ignoring", enemy.getDisplayName());
                continue;
            }

            final FiringPlanCalculationParameters parameters = new Builder().buildExact(
                  shooter,
                  enemy,
                  ammoConservation);
            final FiringPlan plan = determineBestFiringPlan(parameters);
            if (isOrderedTarget) {
                orderedPlan = plan;
            }
            logTargetScore(shooter, enemy, plan, priorityTarget);

            if ((bestPlan == null)
                  || (plan.getUtility() > bestPlan.getUtility())) {
                bestPlan = plan;
            }
        }

        // the player's attack order: a shot at the ordered target, however hard, comes before an easier one elsewhere
        if ((orderedPlan != null) && (orderedPlan != bestPlan) && (orderedPlan.getExpectedDamage() > 0)) {
            LOGGER.info("[BotOrders] ATTACK {} fires at its ordered target {} (score {}) rather than {} (score {})",
                  shooter.getDisplayName(), orderedPlan.getTarget().getDisplayName(),
                  String.format("%.1f", orderedPlan.getUtility()),
                  (bestPlan == null) ? "nothing" : bestPlan.getTarget().getDisplayName(),
                  (bestPlan == null) ? "-" : String.format("%.1f", bestPlan.getUtility()));
            bestPlan = orderedPlan;
        }

        if (bestPlan != null) {
            LOGGER.info("[FireScore] {} chooses {} (score {})", shooter.getDisplayName(),
                  (bestPlan.getTarget() == null) ? "no target" : bestPlan.getTarget().getDisplayName(),
                  String.format("%.1f", bestPlan.getUtility()));
        }
        // Return the best overall plan.
        return bestPlan;
    }

    /**
     * Logs the score of the best attack on one target, and the parts that set it, so the choice between targets can be
     * read back after a game.
     */
    private void logTargetScore(Entity shooter, Targetable enemy, FiringPlan plan, boolean priorityTarget) {
        // called for every enemy each shooter weighs; skip the formatting and the threat and overkill sums when the
        // line would not be written anyway
        if ((plan == null) || !LOGGER.isInfoEnabled()) {
            return;
        }
        LOGGER.info("[FireScore] {} -> {}: score {}, expected damage {}, kill chance {}, threat x{}, overkill {}, {}",
              shooter.getDisplayName(), enemy.getDisplayName(),
              String.format("%.1f", plan.getUtility()),
              String.format("%.1f", plan.getExpectedDamage()),
              String.format("%.2f", plan.getKillProbability()),
              String.format("%.2f", calcThreatMultiplier(enemy)),
              String.format("%.2f", calcOverkillFraction(enemy, plan.getExpectedDamage())),
              priorityTarget ? "priority " + owner.getTargetPriority(enemy.getId()) : "not a priority target");
    }

    /**
     * Calculates the maximum damage a unit can do at a given range. Chance to hit is not a factor.
     *
     * @param shooter         The firing unit.
     * @param range           The range to be checked.
     * @param useExtremeRange Is the extreme range optional rule in effect?
     *
     * @return The most damage done at that range.
     */
    // todo: cluster and other variable damage.
    public static double getMaxDamageAtRange(final Entity shooter,
          final int range,
          final boolean useExtremeRange,
          final boolean useLOSRange) {
        double maxDamage = 0;

        // cycle through my weapons
        for (final WeaponMounted weapon : shooter.getWeaponList()) {
            final WeaponType weaponType = weapon.getType();

            // if the weapon has been disabled or is out of ammo, don't count it
            if (weapon.isCrippled()) {
                continue;
            }

            // Artillery ranges are in map sheets; from the board a gun fires directly at 7 to 17 hexes
            if (!shooter.isAirborne() && ArtilleryReach.isDirectFireArtillery(weapon)) {
                if (ArtilleryReach.isInDirectFireRange(range)) {
                    maxDamage += Math.max(0, weaponType.getRackSize());
                }
                continue;
            }

            // Remember the best bracket for this weapon/set of ammo.
            int bestBracket = RangeType.RANGE_OUT;

            // For energy weapons / ammo-independent weapons
            if (effectivelyAmmoless(weaponType)) {
                bestBracket = RangeType.rangeBracket(range,
                      weaponType.getRanges(weapon),
                      useExtremeRange,
                      useLOSRange);
            } else {
                // Iterate over all valid ammo for this weapon
                int bracket;

                // For certain weapon types, look over all their loaded ammunition
                List<AmmoMounted> ammos;
                if (List.of(AmmoType.AmmoTypeEnum.ATM, AmmoType.AmmoTypeEnum.IATM, AmmoType.AmmoTypeEnum.MML)
                      .contains(weaponType.getAmmoType())) {
                    ammos = shooter.getAmmo(weapon);
                } else {
                    // Otherwise assume the current loaded ammo is suitable representative
                    ammos = new ArrayList<>();
                    ammos.add(weapon.getLinkedAmmo());
                }

                for (AmmoMounted ammo : ammos) {
                    bracket = RangeType.rangeBracket(range,
                          weaponType.getRanges(weapon, ammo),
                          useExtremeRange,
                          useLOSRange);
                    if (bracket < bestBracket) {
                        bestBracket = bracket;
                    }
                }
            }

            int weaponDamage = weaponType.getDamage();

            // just a ball park estimate of missile and/or other cluster damage
            // only a little over half of a cluster will generally hit
            // but some cluster munitions do more than 1 point of damage per individual hit
            // still better than just discounting them completely.
            if (weaponDamage == WeaponType.DAMAGE_BY_CLUSTER_TABLE || weaponType.hasFlag(WeaponType.F_ARTILLERY)) {
                weaponDamage = weaponType.getRackSize();
            } else if (weaponDamage == WeaponType.DAMAGE_VARIABLE && shooter.isConventionalInfantry()) {
            	ConvInfantry infantryShooter = (ConvInfantry) shooter;

            	weaponDamage = (int) Math.round(infantryShooter.getDamagePerTrooper() * infantryShooter.getShootingStrength());
            }

            if ((RangeType.RANGE_OUT != bestBracket) && (0 < weaponDamage)) {
                maxDamage += weaponDamage;
            }
        }

        return maxDamage;
    }

    /**
     * makes sure facing falls between 0 and 5 This function likely already exists somewhere else
     *
     * @param facing The facing to be corrected.
     *
     * @return The properly adjusted facing.
     */
    public static int correctFacing(int facing) {
        while (0 > facing) {
            facing += 6;
        }
        if (5 < facing) {
            facing = facing % 6;
        }
        return facing;
    }

    /**
     * Makes sure ammo is loaded for each weapon. Weapons that share a bin are never given more shots than it holds: a
     * weapon whose bin is empty by the time it fires is reloaded by the server from any other bin, whatever that does
     * to its chance to hit. A shot that no bin can supply with a chance worth the ammo is dropped from the plan.
     */
    void loadAmmo(final Entity shooter,
          final FiringPlan plan) {
        if (shooter == null) {
            return;
        }
        if (plan == null) {
            return;
        }

        // Shots already promised from each bin to weapons earlier in the plan
        final Map<AmmoMounted, Integer> shotsTaken = new HashMap<>();
        final Map<WeaponMounted, Double> ammoConservation = owner.calcAmmoConservation(shooter);
        final List<WeaponFireInfo> unsuppliedShots = new ArrayList<>();

        // Loading ammo for all my weapons.
        for (final WeaponFireInfo info : plan) {
            final WeaponMounted currentWeapon = info.getWeapon();
            if (currentWeapon == null) {
                continue;
            }
            final WeaponType weaponType = currentWeapon.getType();

            // Skip weapons that don't use ammo.
            if (effectivelyAmmoless(weaponType)) {
                continue;
            }

            final AmmoMounted mountedAmmo = chooseAmmo(shooter, info, shotsTaken,
                  ammoConservation.getOrDefault(currentWeapon, 0.0));
            if (mountedAmmo == null) {
                unsuppliedShots.add(info);
                continue;
            }

            // if we found ammo but can't apply it to the weapon, log it and continue.
            if (!shooter.loadWeapon(currentWeapon, mountedAmmo)) {
                LOGGER.warn(
                      Messages.getString(
                            "FireControl.LoadAmmo.FailureToLoad",
                            shooter.getDisplayName(),
                            currentWeapon.getName(),
                            mountedAmmo.getDesc()
                      )
                );
                continue;
            }
            shotsTaken.merge(mountedAmmo, shotsPerAttack(currentWeapon), Integer::sum);

            /* If everything looks okay, update the action with the new values
             *  Don't replace the old action with a clone - the clone doesn't
             *  consider that the weaponAttackAction might have been a subclass of WeaponAttackAction
             *  - like ArtilleryAttackAction. So instead update the changed values: */
            Entity ammoCarrier = mountedAmmo.getEntity();
            info.getAction().setAmmoId(ammoCarrier.getEquipmentNum(mountedAmmo));
            info.getAction().setAmmoMunitionType(mountedAmmo.getType().getMunitionType());
            info.getAction().setAmmoCarrier(ammoCarrier.getId());
            // Later steps, such as picking aimed and called shots, read the shot's ammo
            info.setAmmo(mountedAmmo);

            owner.sendAmmoChange(info.getShooter().getId(), shooter.getEquipmentNum(currentWeapon),
                  ammoCarrier.getEquipmentNum(mountedAmmo), ammoCarrier.getId(),
                  mountedAmmo.getSwitchedReason());
        }
        if (!unsuppliedShots.isEmpty()) {
            LOGGER.info("{} has no ammo left worth firing for {} planned shots; dropping them",
                  shooter.getDisplayName(), unsuppliedShots.size());
            plan.removeAll(unsuppliedShots);
        }
    }

    /**
     * Picks the bin a weapon fires from. The preferred ammo is used if it has shots left and can hit at all; otherwise
     * the ammo the plan scored the shot with; otherwise the easiest to hit with of the other bins that have shots left,
     * as long as its chance to hit still clears the weapon's ammo conservation threshold, the same test the plan put
     * the shot through.
     *
     * @param shooter        the unit firing
     * @param info           the planned shot
     * @param shotsTaken     shots already promised from each bin to weapons earlier in the plan
     * @param toHitThreshold the chance to hit, from 0 to 1, the weapon's remaining ammo is worth spending on
     *
     * @return the bin to load, or {@code null} when no bin can supply this shot
     */
    private @Nullable AmmoMounted chooseAmmo(final Entity shooter, final WeaponFireInfo info,
          final Map<AmmoMounted, Integer> shotsTaken, final double toHitThreshold) {
        final WeaponMounted weapon = info.getWeapon();
        final int shotsNeeded = shotsPerAttack(weapon);
        final AmmoMounted plannedAmmo = (info.getAmmo() != null) ? info.getAmmo() : weapon.getLinkedAmmo();

        final AmmoMounted preferredAmmo = getPreferredAmmo(shooter, info.getTarget(), weapon, info.getAmmo());
        if (hasShotsLeft(preferredAmmo, shotsNeeded, shotsTaken)) {
            if (toHitWith(info, preferredAmmo) <= 12) {
                return preferredAmmo;
            }
            LOGGER.warn(
                  Messages.getString(
                        "FireControl.LoadAmmo.CauseMiss",
                        shooter.getDisplayName(),
                        weapon.getName(),
                        preferredAmmo.getDesc()
                  )
            );
        }

        if (hasShotsLeft(plannedAmmo, shotsNeeded, shotsTaken)) {
            return plannedAmmo;
        }

        AmmoMounted easiestAmmo = null;
        int easiestToHit = Integer.MAX_VALUE;
        for (final AmmoMounted otherAmmo : shooter.getAmmo()) {
            if (!isSwitchableAmmo(shooter, weapon, otherAmmo) || !hasShotsLeft(otherAmmo, shotsNeeded, shotsTaken)) {
                continue;
            }
            final int toHit = toHitWith(info, otherAmmo);
            final boolean canHit = toHit <= 12;
            final boolean isWorthTheAmmo = (Compute.oddsAbove(toHit) / 100.0) > toHitThreshold;
            if (canHit && isWorthTheAmmo && (toHit < easiestToHit)) {
                easiestAmmo = otherAmmo;
                easiestToHit = toHit;
            }
        }
        return easiestAmmo;
    }

    /**
     * @return {@code true} if the bin still has the shots an attack needs, after the shots promised to other weapons
     */
    private static boolean hasShotsLeft(@Nullable final AmmoMounted ammo, final int shotsNeeded,
          final Map<AmmoMounted, Integer> shotsTaken) {
        if (ammo == null) {
            return false;
        }
        return (ammo.getUsableShotsLeft() - shotsTaken.getOrDefault(ammo, 0)) >= shotsNeeded;
    }

    /**
     * @return how many shots one attack with this weapon uses, such as two for an Ultra autocannon in Ultra mode
     */
    private static int shotsPerAttack(final WeaponMounted weapon) {
        return Math.max(1, weapon.getCurrentShots());
    }

    /**
     * @return the real to-hit number of the planned shot if it fired the given ammo
     */
    int toHitWith(final WeaponFireInfo info, final AmmoMounted ammo) {
        final WeaponAttackAction cloneWAA = new WeaponAttackAction(info.getAction());
        cloneWAA.setAmmoId(ammo.getEntity().getEquipmentNum(ammo));
        cloneWAA.setAmmoMunitionType(ammo.getType().getMunitionType());
        cloneWAA.setAmmoCarrier(ammo.getEntity().getId());
        return cloneWAA.toHit(owner.getGame(), owner.getPrecognition().getECMInfo()).getValue();
    }

    /**
     * @return {@code true} if the weapon can be switched to this ammo: the right type, allowed by the weapon, and for
     *       large craft in the weapon's own bay
     */
    private static boolean isSwitchableAmmo(final Entity shooter, final WeaponMounted weapon,
          final AmmoMounted ammo) {
        final boolean isRightAmmo = AmmoType.isAmmoValid(ammo, weapon.getType())
              && AmmoType.canSwitchToAmmo(weapon, ammo.getType());
        final boolean isInWeaponBay = !shooter.isLargeCraft()
              || shooter.whichBay(shooter.getEquipmentNum(weapon)).ammoInBay(shooter.getEquipmentNum(ammo));
        return isRightAmmo && isInWeaponBay;
    }

    AmmoMounted getClusterAmmo(final List<AmmoMounted> ammoList,
          final WeaponType weaponType,
          final int range) {
        AmmoMounted returnAmmo = null;
        AmmoMounted mmlLrm = null;
        AmmoMounted mmlSrm = null;

        for (final AmmoMounted ammo : ammoList) {
            final AmmoType ammoType = ammo.getType();
            if (ammoType.getMunitionType().contains(AmmoType.Munitions.M_CLUSTER)) {
                // MMLs have additional considerations.
                // There are no "cluster" missile munitions at this point in time. Code is
                // included in case
                // they are added to the game at some later date.
                if (!(weaponType instanceof MMLWeapon)) {
                    returnAmmo = ammo;
                    break;
                }
                if ((mmlLrm == null) && ammoType.hasFlag(AmmoType.F_MML_LRM)) {
                    mmlLrm = ammo;
                } else if (mmlSrm == null) {
                    mmlSrm = ammo;
                } else if (mmlLrm != null) {
                    break;
                }
            }
        }

        // MML ammo depends on range.
        if (weaponType instanceof MMLWeapon) {
            if (9 < range) { // Out of SRM range
                returnAmmo = mmlLrm;
            } else if (6 < range) { // SRM long range.
                returnAmmo = (mmlLrm == null ? mmlSrm : mmlLrm);
            } else {
                returnAmmo = (mmlSrm == null ? mmlLrm : mmlSrm);
            }
        }

        return returnAmmo;
    }

    /**
     * Legacy signature for testing purposes
     *
     * @param shooter that is making an attack
     * @param target  targetable location or entity to shoot
     * @param weapon  which is mounted on Shooter
     *
     */
    AmmoMounted getPreferredAmmo(final Entity shooter,
          final Targetable target,
          final WeaponMounted weapon) {
        return getPreferredAmmo(shooter, target, weapon, null);
    }

    AmmoMounted getPreferredAmmo(final Entity shooter,
          final Targetable target,
          final WeaponMounted weapon,
          final AmmoMounted suggestedAmmo) {
        final StringBuilder msg = new StringBuilder("Getting ammo for ")
              .append(weapon.getType().getShortName())
              .append(" firing at ")
              .append(target.getDisplayName());

        Entity targetEntity = null;
        // May be null or any valid ammo that can make an attack
        AmmoMounted preferredAmmo = suggestedAmmo;
        WeaponType weaponType = weapon.getType();

        try {
            boolean fireResistant = false;
            if (target instanceof Entity) {
                targetEntity = (Entity) target;
                final int armorType = targetEntity.getArmorType(0);
                if (targetEntity instanceof Mek) {
                    targetEntity.getArmorType(1);
                }
                if (EquipmentType.T_ARMOR_BA_FIRE_RESIST == armorType
                      || EquipmentType.T_ARMOR_HEAT_DISSIPATING == armorType) {
                    fireResistant = true;
                }
            }

            // Find the ammo that is valid for this weapon.
            final List<AmmoMounted> ammo = shooter.getAmmo();
            final List<AmmoMounted> validAmmo = new ArrayList<>();
            // If the Firing Plan liked a specific ammo, give it priority
            if (preferredAmmo != null) {
                validAmmo.add(preferredAmmo);
            }
            for (final AmmoMounted candidateAmmo : ammo) {
                if (isSwitchableAmmo(shooter, weapon, candidateAmmo) && !candidateAmmo.equals(preferredAmmo)) {
                    validAmmo.add(candidateAmmo);
                }
            }

            // If no valid ammo was found, return nothing.
            if (validAmmo.isEmpty()) {
                return null;
            }

            final int range = shooter.getPosition().distance(target.getPosition());
            msg.append("\n\tFound ").append(validAmmo.size()).append(" units of valid ammo.");
            msg.append("\n\tRange to target is ").append(range);

            // AMS only uses 1 type of ammo.
            if (weaponType.hasFlag(WeaponType.F_AMS)) {
                return validAmmo.getFirst();
            }

            // Target is a building.
            if (target instanceof BuildingTarget) {
                msg.append("\n\tTarget is a building... ");
                preferredAmmo = getIncendiaryAmmo(validAmmo, weaponType, range);
                if (preferredAmmo != null) {
                    msg.append("Burn It Down!");
                    preferredAmmo.setSwitchedReason(1504);
                    return preferredAmmo;
                }

                // Entity targets.
            } else if (targetEntity != null) {
                // Airborne targets
                if (targetEntity.isAirborne() || (targetEntity.isAirborneVTOLorWIGE())) {
                    msg.append("\n\tTarget is airborne... ");
                    preferredAmmo = getAntiAirAmmo(validAmmo, weaponType, range);
                    if (preferredAmmo != null) {
                        msg.append("Shoot It Down!");
                        preferredAmmo.setSwitchedReason(1502);
                        return preferredAmmo;
                    }
                }
                // Battle Armor, Tanks and Protos, oh my!
                if ((targetEntity instanceof BattleArmor)
                      || (targetEntity instanceof Tank)
                      || (targetEntity instanceof ProtoMek)) {
                    msg.append("\n\tTarget is BA/Proto/Tank... ");
                    preferredAmmo = getAntiVeeAmmo(validAmmo, weaponType, range, fireResistant);
                    if (preferredAmmo != null) {
                        msg.append("We have ways of dealing with that.");
                        preferredAmmo.setSwitchedReason(1503);
                        return preferredAmmo;
                    }
                }
                // PBI
                if (targetEntity instanceof Infantry) {
                    msg.append("\n\tTarget is infantry... ");
                    preferredAmmo = getAntiInfantryAmmo(validAmmo, weaponType, range);
                    if (preferredAmmo != null) {
                        msg.append("They squish nicely.");
                        preferredAmmo.setSwitchedReason(1503);
                        return preferredAmmo;
                    }
                }
                // On his last legs
                if (Entity.DMG_HEAVY <= targetEntity.getDamageLevel()) {
                    msg.append("\n\tTarget is heavily damaged... ");
                    preferredAmmo = getClusterAmmo(validAmmo, weaponType, range);
                    if (preferredAmmo != null) {
                        msg.append("Let's find a soft spot.");
                        preferredAmmo.setSwitchedReason(1509);
                        return preferredAmmo;
                    }
                }
                // He's running hot.
                if (9 <= targetEntity.getHeat() && !fireResistant) {
                    msg.append("\n\tTarget is at ").append(targetEntity.getHeat()).append(" heat... ");
                    preferredAmmo = getHeatAmmo(validAmmo, weaponType, range);
                    if (preferredAmmo != null) {
                        msg.append("Let's heat him up more.");
                        preferredAmmo.setSwitchedReason(1510);
                        return preferredAmmo;
                    }
                }
                // TODO: switch to a Magnetic Pulse / Improved Magnetic Pulse round (Munitions.
                //  M_MAGNETIC_PULSE / M_IATM_IMP) against high-value or hard-to-hit targets to debuff
                //  them (+1 to-hit, heat, and for IMP movement + hostile ECM). Add a getMagneticPulseAmmo
                //  helper mirroring getHeatAmmo, and gate it on the target being worth debuffing (e.g.
                //  accurate, high-firepower, a C3 spotter, or a fast flanker). This pairs with the
                //  scoring TODO in WeaponFireInfo.computeExpectedDamage - both are needed for Princess
                //  to actually field and fire these munitions.
                // Everything else.
                msg.append("\n\tTarget is a hard target... ");
                preferredAmmo = getHardTargetAmmo(validAmmo, weaponType, range);
                if (preferredAmmo != null) {
                    msg.append("Fill him with holes!");
                    preferredAmmo.setSwitchedReason(1503);
                    return preferredAmmo;
                }
            }

            // If we've gotten this far, no specialized ammo has been loaded
            if (weaponType instanceof MMLWeapon) {
                msg.append("\n\tLoading MML Ammo.");
                // Reason set in function
                preferredAmmo = getGeneralMmlAmmo(validAmmo, range);
            } else {
                msg.append("\n\tLoading first available ammo.");
                // Don't set switched reason if we didn't set it already.
                preferredAmmo = validAmmo.getFirst();
            }
            return preferredAmmo;
        } finally {
            msg.append("\n\tReturning: ").append(preferredAmmo == null ? "null" : preferredAmmo.getDesc());
            LOGGER.debug(msg.toString());
        }
    }

    AmmoMounted getGeneralMmlAmmo(final List<AmmoMounted> ammoList,
          final int range) {
        final AmmoMounted returnAmmo;

        // Get the LRM and SRM bins if we have them.
        AmmoMounted mmlSrm = null;
        AmmoMounted mmlLrm = null;
        int switchedReason;
        for (final AmmoMounted ammo : ammoList) {
            if ((mmlLrm == null) && ammo.getType().hasFlag(AmmoType.F_MML_LRM)) {
                mmlLrm = ammo;
            } else if (mmlSrm == null) {
                mmlSrm = ammo;
            } else if (mmlLrm != null) {
                break;
            }
        }

        // Out of SRM range.
        if (9 < range) {
            returnAmmo = mmlLrm;
            switchedReason = 1511;

            // LRMs have better chance to hit if we have them.
        } else if (5 < range) {
            returnAmmo = (mmlLrm == null ? mmlSrm : mmlLrm);
            switchedReason = 1502;

            // If we only have LRMs left.
        } else if (mmlSrm == null) {
            returnAmmo = mmlLrm;
            switchedReason = 1506;

            // Left with SRMs.
        } else {
            returnAmmo = mmlSrm;
            switchedReason = 1503;
        }
        if (returnAmmo != null) {
            returnAmmo.setSwitchedReason(switchedReason);
        }
        return returnAmmo;
    }

    AmmoMounted getAtmAmmo(final List<AmmoMounted> ammoList,
          final int range,
          final EntityState target,
          final boolean fireResistant) {
        AmmoMounted returnAmmo;

        // Get the Hi-Ex, Ex-Range and Standard ammo bins if we have them.
        AmmoMounted heAmmo = null;
        AmmoMounted erAmmo = null;
        AmmoMounted stAmmo = null;
        AmmoMounted infernoAmmo = null;
        for (final AmmoMounted ammo : ammoList) {
            final AmmoType type = ammo.getType();
            if ((heAmmo == null) && (type.getMunitionType().contains(AmmoType.Munitions.M_HIGH_EXPLOSIVE))) {
                heAmmo = ammo;
            } else if ((erAmmo == null) && (type.getMunitionType().contains(AmmoType.Munitions.M_EXTENDED_RANGE))) {
                erAmmo = ammo;
            } else if ((stAmmo == null) && (type.getMunitionType().contains(AmmoType.Munitions.M_STANDARD))) {
                stAmmo = ammo;
            } else if ((infernoAmmo == null) && (type.getMunitionType().contains(AmmoType.Munitions.M_IATM_IIW))) {
                infernoAmmo = ammo;
            } else if ((heAmmo != null) && (erAmmo != null) && (stAmmo != null) && (infernoAmmo != null)) {
                break;
            }
        }

        // Beyond 15 hexes is ER Ammo only range.
        if (15 < range) {
            returnAmmo = erAmmo;
            // ER Ammo has a better chance to hit past 10 hexes.
        } else if (10 < range) {
            returnAmmo = (erAmmo == null ? stAmmo : erAmmo);
            // At 7-10 hexes, go with Standard, then ER then HE due to hit odds.
        } else if (6 < range) {
            if (stAmmo != null) {
                returnAmmo = stAmmo;
            } else if (erAmmo != null) {
                returnAmmo = erAmmo;
            } else {
                returnAmmo = heAmmo;
            }
            // Six hexes is at min for ER, and medium for both ST & HE.
        } else if (6 == range) {
            if (heAmmo != null) {
                returnAmmo = heAmmo;
            } else if (stAmmo != null) {
                returnAmmo = stAmmo;
            } else {
                returnAmmo = erAmmo;
            }
            // 4-5 hexes is medium for HE, short for ST and well within min for ER.
        } else if (3 < range) {
            if (stAmmo != null) {
                returnAmmo = stAmmo;
            } else if (heAmmo != null) {
                returnAmmo = heAmmo;
            } else {
                returnAmmo = erAmmo;
            }
            // Short range for HE.
        } else {
            if (heAmmo != null) {
                returnAmmo = heAmmo;
            } else if (stAmmo != null) {
                returnAmmo = stAmmo;
            } else {
                returnAmmo = erAmmo;
            }
        }

        if ((returnAmmo == stAmmo) && (infernoAmmo != null)
              && ((9 <= target.getHeat()) || target.isBuilding())
              && !fireResistant) {
            returnAmmo = infernoAmmo;
        }

        return returnAmmo;
    }

    AmmoMounted getAntiVeeAmmo(final List<AmmoMounted> ammoList,
          final WeaponType weaponType,
          final int range,
          final boolean fireResistant) {
        AmmoMounted returnAmmo = null;
        AmmoMounted mmlLrm = null;
        AmmoMounted mmlSrm = null;

        for (final AmmoMounted ammo : ammoList) {
            final AmmoType ammoType = ammo.getType();
            if (ammoType.getMunitionType().contains(AmmoType.Munitions.M_CLUSTER)
                  || (ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO) && !fireResistant)
                  || (ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO_IV) && !fireResistant)) {

                // MMLs have additional considerations.
                if (!(weaponType instanceof MMLWeapon)) {
                    returnAmmo = ammo;
                    break;
                }
                if ((mmlLrm == null) && ammoType.hasFlag(AmmoType.F_MML_LRM)) {
                    mmlLrm = ammo;
                } else if (mmlSrm == null) {
                    mmlSrm = ammo;
                } else if (mmlLrm != null) {
                    break;
                }
            }
        }

        // MML ammo depends on range.
        if (weaponType instanceof MMLWeapon) {
            if (9 < range) { // Out of SRM range
                returnAmmo = mmlLrm;
            } else if (6 < range) { // SRM long range.
                returnAmmo = (mmlLrm == null ? mmlSrm : mmlLrm);
            } else {
                returnAmmo = (mmlSrm == null ? mmlLrm : mmlSrm);
            }
        }

        return returnAmmo;
    }

    AmmoMounted getAntiInfantryAmmo(final List<AmmoMounted> ammoList,
          final WeaponType weaponType,
          final int range) {
        AmmoMounted returnAmmo = null;
        AmmoMounted mmlLrm = null;
        AmmoMounted mmlSrm = null;

        for (final AmmoMounted ammo : ammoList) {
            final AmmoType ammoType = ammo.getType();
            if (ammoType.getMunitionType().contains(AmmoType.Munitions.M_FLECHETTE)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_FRAGMENTATION)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_CLUSTER)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO_IV)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INCENDIARY_LRM)) {

                // MMLs have additional considerations.
                if (!(weaponType instanceof MMLWeapon)) {
                    returnAmmo = ammo;
                    break;
                }
                if ((mmlLrm == null) && ammoType.hasFlag(AmmoType.F_MML_LRM)) {
                    mmlLrm = ammo;
                } else if (mmlSrm == null) {
                    mmlSrm = ammo;
                } else if (mmlLrm != null) {
                    break;
                }
            }
        }

        // MML ammo depends on range.
        if (weaponType instanceof MMLWeapon) {
            if (9 < range) { // Out of SRM range
                returnAmmo = mmlLrm;
            } else if (6 < range) { // SRM long range.
                returnAmmo = (mmlLrm == null ? mmlSrm : mmlLrm);
            } else {
                returnAmmo = (mmlSrm == null ? mmlLrm : mmlSrm);
            }
        }

        return returnAmmo;
    }

    private AmmoMounted getHeatAmmo(final List<AmmoMounted> ammoList,
          final WeaponType weaponType,
          final int range) {
        AmmoMounted returnAmmo = null;
        AmmoMounted mmlLrm = null;
        AmmoMounted mmlSrm = null;

        for (final AmmoMounted ammo : ammoList) {
            final AmmoType ammoType = ammo.getType();
            if (ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO_IV)) {

                // MMLs have additional considerations.
                if (!(weaponType instanceof MMLWeapon)) {
                    returnAmmo = ammo;
                    break;
                }
                if ((mmlLrm == null) && ammoType.hasFlag(AmmoType.F_MML_LRM)) {
                    mmlLrm = ammo;
                } else if (mmlSrm == null) {
                    mmlSrm = ammo;
                } else if (mmlLrm != null) {
                    break;
                }
            }
        }

        // MML ammo depends on range.
        if (weaponType instanceof MMLWeapon) {
            if (9 < range) { // Out of SRM range
                returnAmmo = mmlLrm;
            } else if (6 < range) { // SRM long range.
                returnAmmo = (mmlLrm == null ? mmlSrm : mmlLrm);
            } else {
                returnAmmo = (mmlSrm == null ? mmlLrm : mmlSrm);
            }
        }

        return returnAmmo;
    }

    AmmoMounted getIncendiaryAmmo(final List<AmmoMounted> ammoList,
          final WeaponType weaponType,
          final int range) {
        AmmoMounted returnAmmo = null;
        AmmoMounted mmlLrm = null;
        AmmoMounted mmlSrm = null;

        for (final AmmoMounted ammo : ammoList) {
            final AmmoType ammoType = ammo.getType();
            if (ammoType.getMunitionType().contains(AmmoType.Munitions.M_INCENDIARY)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INCENDIARY_AC)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO_IV)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INCENDIARY_LRM)) {

                // MMLs have additional considerations.
                if (!(weaponType instanceof MMLWeapon)) {
                    returnAmmo = ammo;
                    break;
                }
                if ((mmlLrm == null) && ammoType.hasFlag(AmmoType.F_MML_LRM)) {
                    mmlLrm = ammo;
                } else if (mmlSrm == null) {
                    mmlSrm = ammo;
                } else if (mmlLrm != null) {
                    break;
                }
            }
        }

        // MML ammo depends on range.
        if (weaponType instanceof MMLWeapon) {
            if (9 < range) { // Out of SRM range
                returnAmmo = mmlLrm;
            } else if (6 < range) { // SRM long range.
                returnAmmo = (mmlLrm == null ? mmlSrm : mmlLrm);
            } else {
                returnAmmo = (mmlSrm == null ? mmlLrm : mmlSrm);
            }
        }

        return returnAmmo;
    }

    AmmoMounted getHardTargetAmmo(final List<AmmoMounted> ammoList,
          final WeaponType weaponType,
          final int range) {
        AmmoMounted returnAmmo = null;
        AmmoMounted mmlLrm = null;
        AmmoMounted mmlSrm = null;

        for (final AmmoMounted ammo : ammoList) {
            final AmmoType ammoType = ammo.getType();
            if (ammoType.getMunitionType().contains(AmmoType.Munitions.M_CLUSTER)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_ANTI_FLAME_FOAM)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_CHAFF)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_COOLANT)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_ECM)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_FASCAM)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_FLAK)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_FLARE)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_FLECHETTE)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_FRAGMENTATION)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_HAYWIRE)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INCENDIARY)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INCENDIARY_AC)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INFERNO_IV)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_INCENDIARY_LRM)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_LASER_INHIB)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_OIL_SLICK)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_NEMESIS)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_PAINT_OBSCURANT)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_SMOKE)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_SMOKE_WARHEAD)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_THUNDER)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_THUNDER_ACTIVE)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_THUNDER_AUGMENTED)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_THUNDER_INFERNO)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_THUNDER_VIBRABOMB)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_TORPEDO)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_VIBRABOMB_IV)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_WATER)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_ANTI_TSM)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_CORROSIVE)) {
                continue;
            }
            // MMLs have additional considerations.
            if (!(weaponType instanceof MMLWeapon)) {
                returnAmmo = ammo;
                break;
            }
            if ((mmlLrm == null) && ammoType.hasFlag(AmmoType.F_MML_LRM)) {
                mmlLrm = ammo;
            } else if (mmlSrm == null) {
                mmlSrm = ammo;
            } else if (mmlLrm != null) {
                break;
            }
        }

        // MML ammo depends on range.
        if (weaponType instanceof MMLWeapon) {
            if (9 < range) { // Out of SRM range
                returnAmmo = mmlLrm;
            } else if (6 < range) { // SRM long range.
                returnAmmo = (mmlLrm == null ? mmlSrm : mmlLrm);
            } else {
                returnAmmo = (mmlSrm == null ? mmlLrm : mmlSrm);
            }
        }

        return returnAmmo;
    }

    AmmoMounted getAntiAirAmmo(final List<AmmoMounted> ammoList,
          final WeaponType weaponType,
          final int range) {
        AmmoMounted returnAmmo = null;
        AmmoMounted mmlLrm = null;
        AmmoMounted mmlSrm = null;

        for (final AmmoMounted ammo : ammoList) {
            final AmmoType ammoType = ammo.getType();
            if (ammoType.getMunitionType().contains(AmmoType.Munitions.M_ADA)) {
                // Air-Defense Arrow IVs are the premiere long-range AA munition.
                returnAmmo = ammo;
                break;
            } else if (ammoType.getMunitionType().contains(AmmoType.Munitions.M_CLUSTER)
                  || ammoType.getMunitionType().contains(AmmoType.Munitions.M_FLAK)
                  || ammoType.countsAsFlak()) {

                // MMLs have additional considerations.
                // There are no "flak" or "cluster" missile munitions at this point in time.
                // Code is included in case
                // they are added to the game at some later date.
                if (!(weaponType instanceof MMLWeapon)) {
                    // Naively assume that easier-hitting is better
                    if (returnAmmo != null) {
                        AmmoType returnAmmoType = returnAmmo.getType();
                        returnAmmo = ((ammoType.getToHitModifier() > returnAmmoType.getToHitModifier()) ? ammo
                              : returnAmmo);
                    } else {
                        // Any Cluster/Flak ammo is usually a good bet for AAA.
                        returnAmmo = ammo;
                    }
                }
                if ((mmlLrm == null) && ammoType.hasFlag(AmmoType.F_MML_LRM)) {
                    mmlLrm = ammo;
                } else if (mmlSrm == null) {
                    mmlSrm = ammo;
                } else if (mmlLrm != null) {
                    break;
                }
            }
        }

        return returnAmmo;
    }

    // Helper method that figures out the valid facing changes for the given shooter
    public static List<Integer> getValidFacingChanges(final Entity shooter) {
        // figure out all valid twists or turret turns
        // Meks can turn:
        // one left, one right unless he has "no torso twist" quirk or is on the ground
        // two left, two right if he has "extended torso twist" quirk
        // vehicles and turrets can turn any direction unless he has no turret
        final List<Integer> validFacingChanges = new ArrayList<>();
        if (((Entity.ETYPE_MEK & shooter.getEntityType()) > 0)
              && !shooter.hasQuirk(OptionsConstants.QUIRK_NEG_NO_TWIST)
              && !shooter.hasFallen()) {
            validFacingChanges.add(1);
            validFacingChanges.add(-1);

            if (shooter.hasQuirk(OptionsConstants.QUIRK_POS_EXT_TWIST)) {
                validFacingChanges.add(2);
                validFacingChanges.add(-2);
            }
        } else if ((shooter instanceof Tank
              && !((Tank) shooter).hasNoTurret()) || (shooter instanceof Infantry)) {
            validFacingChanges.add(1);
            validFacingChanges.add(-1);
            validFacingChanges.add(2);
            validFacingChanges.add(-2);
            validFacingChanges.add(3);
        }

        return validFacingChanges;
    }

    /**
     * This function evaluates whether or not a unit should spend its time unjamming weapons instead of firing, and
     * returns the appropriate firing plan if that's the case.
     *
     * @param shooter Entity being considered.
     *
     * @return Unjam action plan, if we conclude that we should spend time unjamming weapons.
     */
    public Vector<EntityAction> getUnjamWeaponPlan(Entity shooter) {
        int maxJammedDamage = 0;
        int maxDamageWeaponID = -1;
        Vector<EntityAction> unjamVector = new Vector<>();

        // apparently, only tank type units can unjam weapons/clear turrets
        // unconscious crews can't do this
        if (!shooter.hasETypeFlag(Entity.ETYPE_TANK) || !shooter.getCrew().isActive()) {
            return unjamVector;
        }

        Tank tankShooter = (Tank) shooter;

        // can't unjam if crew is stunned. Skip the rest of the logic to save time.
        if (tankShooter.getStunnedTurns() > 0) {
            return unjamVector;
        }

        // step 1: loop through all the unit's jammed weapons to determine the biggest
        // one
        for (Mounted<?> mounted : tankShooter.getJammedWeapons()) {
            int weaponDamage = ((WeaponType) mounted.getType()).getDamage();
            if (weaponDamage == WeaponType.DAMAGE_BY_CLUSTER_TABLE) {
                weaponDamage = ((WeaponType) mounted.getType()).getRackSize();
            }
            if (weaponDamage == WeaponType.DAMAGE_ARTILLERY) {
                weaponDamage = 1; //Set it to something
            }

            if (weaponDamage > maxJammedDamage) {
                maxDamageWeaponID = shooter.getEquipmentNum(mounted);
                maxJammedDamage = weaponDamage;
            }
        }

        // if any of the unit's weapons are jammed, unjam the biggest one.
        // we can only unjam one per turn.
        if (maxDamageWeaponID >= 0) {
            RepairWeaponMalfunctionAction repairWeaponMalfunctionAction = new RepairWeaponMalfunctionAction(
                  shooter.getId(), maxDamageWeaponID);
            unjamVector.add(repairWeaponMalfunctionAction);
            // if the unit has a jammed turret, attempt to clear it
        } else if (tankShooter.canClearTurret()) {
            UnjamTurretAction uta = new UnjamTurretAction(shooter.getId());
            unjamVector.add(uta);
        }

        return unjamVector;
    }

    /**
     * Return a "Find Club" action, if the unit in question can find a club.
     */
    @Nullable
    public FindClubAction getFindClubAction(Entity shooter) {
        if (FindClubAction.canMekFindClub(shooter.getGame(), shooter.getId())) {
            return new FindClubAction(shooter.getId());
        }

        return null;
    }

    /**
     * Given a firing plan, calculate the best target to light up with a searchlight
     */
    public SearchlightAttackAction getSearchLightAction(Entity shooter, FiringPlan plan) {
        // no search light if it's not on, unit doesn't have one, or is hidden
        // or the crew is indisposed
        if (!shooter.isUsingSearchlight() || !shooter.hasSearchlight() || shooter.isHidden()
              || !shooter.getCrew().isActive()) {
            return null;
        }

        // assemble set of targets we're planning on shooting
        Set<Coords> planTargets = new HashSet<>();
        if (plan != null) {
            for (WeaponFireInfo wfi : plan) {
                planTargets.add(wfi.getTarget().getPosition());
            }
        }

        List<SearchlightAttackAction> searchlights = new ArrayList<>();
        for (EntityAction action : shooter.getGame().getActionsVector()) {
            if (action instanceof SearchlightAttackAction) {
                searchlights.add((SearchlightAttackAction) action);
            }
        }

        // for each potential target on the board, draw a line between "shooter" and
        // target
        // and assign it a score. Score is determined by:
        // # hostiles lit up - # friendlies lit up + # targets lit up
        Targetable bestTarget = null;
        int bestTargetScore = 0;

        for (Targetable target : getTargetableEnemyEntities(shooter, shooter.getGame(), owner.getFireControlState())) {
            int score = 0;

            for (Coords intervening : Coords.intervening(shooter.getPosition(), target.getPosition())) {
                // if it's already lit up, don't count it
                if (!IlluminationLevel.determineIlluminationLevel(shooter.getGame(), intervening).isNone()) {
                    continue;
                }

                for (Entity ent : shooter.getGame().getEntitiesVector(intervening, shooter.getBoardId(), true)) {
                    // don't count ourselves, or the target if it's already lit itself up
                    // or the target if it will be lit up by a previously declared search light
                    if ((ent.getId() == shooter.getId()) || ent.isIlluminated()) {
                        continue;
                    } else {
                        boolean willBeIlluminated = false;

                        for (SearchlightAttackAction searchlight : searchlights) {
                            if (searchlight.willIlluminate(shooter.getGame(), ent)) {
                                willBeIlluminated = true;
                                break;
                            }
                        }

                        if (willBeIlluminated) {
                            continue;
                        }
                    }

                    if (ent.isEnemyOf(shooter)) {
                        score++;
                    } else {
                        score--;
                    }

                    if (planTargets.contains(intervening)) {
                        score++;
                    }
                }
            }

            // don't bother considering impossible searchlight actions
            if (score > bestTargetScore
                  && SearchlightAttackAction.isPossible(shooter.getGame(), shooter.getId(), target, null)) {
                bestTargetScore = score;
                bestTarget = target;
            }
        }

        if (bestTarget != null) {
            return new SearchlightAttackAction(shooter.getId(), bestTarget.getTargetType(), bestTarget.getId());
        }

        return null;
    }

    /**
     * Attempts to switch the current weapon's firing mode between direct and indirect or vice versa. Returns -1 if the
     * mode switch fails, or the weapon mode index if it succeeds.
     *
     * @return Mode switch result.
     */
    int switchMissileMode(Mounted<?> weapon) {
        // check that we're operating a missile weapon that can switch direct/indirect
        // modes
        // don't bother checking non-missile weapons
        if (weapon.getType().hasFlag(Weapon.F_MISSILE) &&
              (weapon.hasModeType(Weapon.MODE_MISSILE_INDIRECT) || weapon.hasModeType(Weapon.MODE_INDIRECT_HEAT))) {

            // if we are able to switch the weapon to indirect fire mode, do so and try
            // again
            if (!weapon.curMode().equals(Weapon.MODE_MISSILE_INDIRECT)) {
                return weapon.setMode(Weapon.MODE_MISSILE_INDIRECT);
            } else {
                return weapon.setMode("");
            }
        }

        return -1;
    }

    /**
     * @param weaponType that uses ammo that is not tracked, or not actually ammo
     *
     * @return true if weaponType doesn't actually track ammo
     */
    protected static boolean effectivelyAmmoless(WeaponType weaponType) {
        List<AmmoType.AmmoTypeEnum> ammoTypes = Arrays.asList(
              AmmoType.AmmoTypeEnum.NA,
              AmmoType.AmmoTypeEnum.INFANTRY);
        return ammoTypes.contains(weaponType.getAmmoType());
    }
}
