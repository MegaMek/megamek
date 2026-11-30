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
package megamek.server.nuclear;

import jakarta.annotation.Nullable;
import megamek.common.equipment.enums.NuclearBurstMode;
import megamek.common.equipment.enums.NuclearWeaponType;
import megamek.common.equipment.enums.NuclearWeaponType.BurstFigures;
import megamek.common.planetaryConditions.Atmosphere;

/**
 * The resolved numbers for one nuclear detonation on a ground map, and the blast geometry derived from them (IO:AE
 * pp. 164-165). Not serialized: it only lives while a detonation is scheduled or resolved.
 *
 * @param impactDamage    standard-scale damage at Ground Zero
 * @param damageReduction blast damage lost per hex from Ground Zero
 * @param blastRadius     hexes from Ground Zero in which blast damage applies
 * @param secondaryRadius hexes from Ground Zero in which secondary effects apply
 * @param craterDepth     levels the terrain is lowered at Ground Zero (0 for no crater)
 * @param burstMode       ground burst or air burst; an air burst never makes a crater
 * @param atmosphereFactor how much the air pressure multiplies the Damage Reduction (IO:AE p.167); 1 in a standard
 *                         atmosphere
 */
public record NuclearBlastProfile(int impactDamage, int damageReduction, int blastRadius, int secondaryRadius,
      int craterDepth, NuclearBurstMode burstMode, double atmosphereFactor) {

    /**
     * Terrain damaged by less than this has no nuclear terrain effect (woods lose a level per 20 points, IO:AE
     * p.165).
     */
    public static final int MINIMUM_TERRAIN_DAMAGE = 20;

    /** A standard atmosphere leaves the Damage Reduction as the table gives it (IO:AE p.167). */
    public static final double STANDARD_ATMOSPHERE_FACTOR = 1.0;

    /** Under water, a ground burst's Damage Reduction is halved (Alternative Environments Table, IO:AE p.167). */
    private static final double UNDERWATER_DAMAGE_REDUCTION_DIVISOR = 2.0;

    /** Under water, a unit counts 1 extra hex from Ground Zero for each full 5 levels of depth (IO:AE p.167). */
    public static final int DEPTH_PER_EXTRA_HEX = 5;

    /**
     * An air burst makes no crater (IO:AE p.164), whatever crater depth it was given. A profile read from a save made
     * before burst modes existed has no mode and is a ground burst; one made before the atmosphere counted has no
     * factor and uses a standard atmosphere.
     */
    public NuclearBlastProfile {
        if (burstMode == null) {
            burstMode = NuclearBurstMode.GROUND;
        }
        if (atmosphereFactor <= 0) {
            atmosphereFactor = STANDARD_ATMOSPHERE_FACTOR;
        }
        if (burstMode.isAirBurst()) {
            craterDepth = 0;
        }
    }

    /**
     * A ground-burst profile.
     *
     * @param impactDamage    standard-scale damage at Ground Zero
     * @param damageReduction blast damage lost per hex from Ground Zero
     * @param blastRadius     hexes from Ground Zero in which blast damage applies
     * @param secondaryRadius hexes from Ground Zero in which secondary effects apply
     * @param craterDepth     levels the terrain is lowered at Ground Zero (0 for no crater)
     */
    public NuclearBlastProfile(int impactDamage, int damageReduction, int blastRadius, int secondaryRadius,
          int craterDepth) {
        this(impactDamage, damageReduction, blastRadius, secondaryRadius, craterDepth, NuclearBurstMode.GROUND);
    }

    /**
     * A profile in a standard atmosphere.
     *
     * @param impactDamage    standard-scale damage at Ground Zero
     * @param damageReduction blast damage lost per hex from Ground Zero
     * @param blastRadius     hexes from Ground Zero in which blast damage applies
     * @param secondaryRadius hexes from Ground Zero in which secondary effects apply
     * @param craterDepth     levels the terrain is lowered at Ground Zero (0 for no crater)
     * @param burstMode       ground burst or air burst
     */
    public NuclearBlastProfile(int impactDamage, int damageReduction, int blastRadius, int secondaryRadius,
          int craterDepth, NuclearBurstMode burstMode) {
        this(impactDamage, damageReduction, blastRadius, secondaryRadius, craterDepth, burstMode,
              STANDARD_ATMOSPHERE_FACTOR);
    }

    /**
     * How much the air pressure multiplies a nuclear weapon's Damage Reduction (Alternative Environments Table, IO:AE
     * p.167): x10 in vacuum, x3 in a trace atmosphere, x1.5 thin, x1 standard, x0.67 high and x0.5 very high.
     *
     * @param atmosphere the map's atmosphere, or {@code null} for a standard one
     *
     * @return the factor
     */
    public static double atmosphereFactor(@Nullable Atmosphere atmosphere) {
        if (atmosphere == null) {
            return STANDARD_ATMOSPHERE_FACTOR;
        }
        return switch (atmosphere) {
            case VACUUM -> 10.0;
            case TRACE -> 3.0;
            case THIN -> 1.5;
            case STANDARD -> STANDARD_ATMOSPHERE_FACTOR;
            case HIGH -> 0.67;
            case VERY_HIGH -> 0.5;
        };
    }

    /**
     * @param atmosphere the map's atmosphere, or {@code null} for a standard one
     *
     * @return this profile with its Damage Reduction set for that atmosphere (IO:AE p.167)
     */
    public NuclearBlastProfile inAtmosphere(@Nullable Atmosphere atmosphere) {
        return new NuclearBlastProfile(impactDamage, damageReduction, blastRadius, secondaryRadius, craterDepth,
              burstMode, atmosphereFactor(atmosphere));
    }

    /**
     * The Damage Reduction after the air pressure, rounded up (IO:AE p.167). An Alamo ground burst loses 23 a hex in
     * a standard atmosphere, 230 in vacuum and 16 in a high one (23 x 0.67 = 15.41).
     *
     * @return blast damage lost per hex from Ground Zero
     */
    public int effectiveDamageReduction() {
        return (int) Math.ceil(damageReduction * atmosphereFactor);
    }

    /**
     * @param weaponType the standard nuclear weapon
     *
     * @return the ground-burst profile of that weapon, from the Standard Nuclear Weaponry Table (IO:AE p.164)
     */
    public static NuclearBlastProfile groundBurst(NuclearWeaponType weaponType) {
        BurstFigures figures = weaponType.getGroundBurst();
        return new NuclearBlastProfile(weaponType.getImpactDamage(),
              figures.damageReduction(),
              figures.blastRadius(),
              figures.secondaryRadius(),
              weaponType.getCraterDepth());
    }

    /**
     * @param weaponType the standard nuclear weapon; it must be able to air-burst
     *
     * @return the air-burst profile of that weapon, from the Standard Nuclear Weaponry Table (IO:AE p.164): no crater.
     *       An Alamo air burst reaches 58 hexes and loses 18 a hex, against 43 and 23 for its ground burst
     *
     * @throws IllegalArgumentException if the weapon has no air-burst figures, as the Davy Crockett
     */
    public static NuclearBlastProfile airBurst(NuclearWeaponType weaponType) {
        BurstFigures figures = weaponType.getAirBurst();
        if (figures == null) {
            throw new IllegalArgumentException(weaponType + " cannot air-burst");
        }
        return new NuclearBlastProfile(weaponType.getImpactDamage(),
              figures.damageReduction(),
              figures.blastRadius(),
              figures.secondaryRadius(),
              0,
              NuclearBurstMode.AIR);
    }

    /**
     * @param weaponType the standard nuclear weapon
     * @param burstMode  ground burst or air burst; an air burst needs a weapon that can air-burst
     *
     * @return the weapon's profile for that kind of detonation
     */
    public static NuclearBlastProfile of(NuclearWeaponType weaponType, NuclearBurstMode burstMode) {
        return burstMode.isAirBurst() ? airBurst(weaponType) : groundBurst(weaponType);
    }

    /**
     * A ground-burst profile from raw numbers, as entered with the GM nuke commands.
     *
     * @param impactDamage    standard-scale damage at Ground Zero
     * @param damageReduction blast damage lost per hex; values below 1 are treated as 1
     * @param secondaryRadius hexes in which secondary effects apply
     * @param craterDepth     crater depth at Ground Zero
     *
     * @return the profile
     */
    public static NuclearBlastProfile custom(int impactDamage, int damageReduction, int secondaryRadius,
          int craterDepth) {
        return custom(impactDamage, damageReduction, secondaryRadius, craterDepth, NuclearBurstMode.GROUND);
    }

    /**
     * A profile from raw numbers, as entered with the GM nuke commands. With no blast radius given, the blast reaches
     * as far as the damage lasts. The GM enters the air-burst figures for an air burst; its crater depth is ignored.
     *
     * @param impactDamage    standard-scale damage at Ground Zero
     * @param damageReduction blast damage lost per hex; values below 1 are treated as 1
     * @param secondaryRadius hexes in which secondary effects apply
     * @param craterDepth     crater depth at Ground Zero
     * @param burstMode       ground burst or air burst
     *
     * @return the profile
     */
    public static NuclearBlastProfile custom(int impactDamage, int damageReduction, int secondaryRadius,
          int craterDepth, NuclearBurstMode burstMode) {
        int reduction = Math.max(1, damageReduction);
        return new NuclearBlastProfile(impactDamage, reduction, impactDamage / reduction, secondaryRadius,
              craterDepth, burstMode);
    }

    /**
     * @return {@code true} if this detonation is an air burst
     */
    public boolean isAirBurst() {
        return burstMode.isAirBurst();
    }

    /**
     * Blast damage at a distance: Base Impact Damage minus distance times Damage Reduction (IO:AE p.165). A Type Ia 8
     * hexes from Ground Zero deals 100 - 8 x 5 = 60.
     *
     * @param distance hexes from Ground Zero
     *
     * @return the blast damage, or 0 outside the blast radius
     */
    public int damageAt(int distance) {
        if ((distance < 0) || (distance > blastRadius)) {
            return 0;
        }
        return Math.max(0, impactDamage - (distance * effectiveDamageReduction()));
    }

    /**
     * Ground-burst damage to a unit under water (Alternative Environments Table, IO:AE p.167): the Damage Reduction is
     * halved, and the unit counts 1 extra hex from Ground Zero for each full 5 levels of depth. The reduction is
     * rounded up. A unit at depth 2, 10 hexes from an Alamo ground burst, takes 1,000 - (10 x 23 / 2 = 115) = 885.
     *
     * @param distance hexes from Ground Zero
     * @param depth    the unit's depth below the surface
     *
     * @return the blast damage, or 0 outside the blast radius
     */
    public int underwaterDamageAt(int distance, int depth) {
        if ((distance < 0) || (distance > blastRadius)) {
            return 0;
        }
        int countedDistance = distance + (Math.max(0, depth) / DEPTH_PER_EXTRA_HEX);
        int reduction = (int) Math.ceil(countedDistance * effectiveDamageReduction()
              / UNDERWATER_DAMAGE_REDUCTION_DIVISOR);
        return Math.max(0, impactDamage - reduction);
    }

    /**
     * Crater depth at a distance: the crater becomes 1 level shallower for every 2 hexes from Ground Zero (IO:AE
     * p.164). A Type III (depth 3) is 3 levels deep at Ground Zero, 2 at 2 hexes, 1 at 4 hexes and 0 at 6 hexes.
     *
     * @param distance hexes from Ground Zero
     *
     * @return the levels the terrain is lowered, 0 outside the crater
     */
    public int craterDepthAt(int distance) {
        if (distance < 0) {
            return 0;
        }
        return Math.max(0, craterDepth - (distance / 2));
    }

    /**
     * The Blast Height: the highest Low-Altitude Map altitude at which an airborne unit takes blast damage (IO:AE
     * p.164). A custom device has no table row, so it takes the height of the standard weapon closest to it in impact
     * damage: a custom 5,000-point device uses the Alamo's 8.
     *
     * @return the blast height in Low-Altitude Map altitudes
     */
    public int blastHeight() {
        return closestStandardWeapon().getBlastHeight();
    }

    /**
     * The Secondary Effect Height: the highest Low-Altitude Map altitude at which an airborne unit suffers the
     * secondary effects (IO:AE p.165). A custom device takes the height of the standard weapon closest to it in
     * impact damage, as for {@link #blastHeight()}: an Alamo's is 9.
     *
     * @return the secondary effect height in Low-Altitude Map altitudes
     */
    public int secondaryHeight() {
        return closestStandardWeapon().getSecondaryHeight();
    }

    private NuclearWeaponType closestStandardWeapon() {
        NuclearWeaponType closest = NuclearWeaponType.values()[0];
        for (NuclearWeaponType weaponType : NuclearWeaponType.values()) {
            if (Math.abs(weaponType.getImpactDamage() - impactDamage)
                  < Math.abs(closest.getImpactDamage() - impactDamage)) {
                closest = weaponType;
            }
        }
        return closest;
    }

    /**
     * @return the number of hex rings, counted from Ground Zero, that lie in the crater; units and terrain in them
     *       are annihilated
     */
    public int craterRadius() {
        return 2 * craterDepth;
    }

    /**
     * @return blast damage by distance from Ground Zero, index 0 being Ground Zero, ending at the last ring that still
     *       takes damage
     */
    public int[] blastDamageByDistance() {
        int rings = 0;
        while ((rings <= blastRadius) && (damageAt(rings) > 0)) {
            rings++;
        }
        int[] damages = new int[rings];
        for (int distance = 0; distance < rings; distance++) {
            damages[distance] = damageAt(distance);
        }
        return damages;
    }
}
