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

import megamek.common.equipment.enums.NuclearBurstMode;
import megamek.logging.MMLogger;

/**
 * Builds a nuclear detonation from its yield in kilotons, with the Generic Nuclear Weapons Formulas (IO:AE p.171), so
 * a GM can set off a device that is not in the Standard Nuclear Weaponry Table. A 20-kiloton ground burst deals 4,000
 * at Ground Zero, loses 59 a hex out to 67 hexes, has secondary effects out to 134 hexes and digs a crater 2 levels
 * deep.
 */
public final class NuclearYield {
    private static final MMLogger LOGGER = MMLogger.create(NuclearYield.class);

    /** The smallest yield the formulas cover, in kilotons (IO:AE p.171). */
    public static final double MINIMUM_KILOTONS = 0.01;

    /** The largest yield for any single nuclear weapon, 50 megatons (IO:AE p.171). */
    public static final double MAXIMUM_KILOTONS = 50_000;

    private static final int IMPACT_DAMAGE_PER_KILOTON = 200;
    private static final double BLAST_RADIUS_PER_CUBE_ROOT = 25;
    private static final double AIR_BURST_RADIUS_FACTOR = 1.33;
    private static final double AIR_BURST_REDUCTION_FACTOR = 0.75;
    private static final int GROUND_BURST_SECONDARY_FACTOR = 2;
    private static final double AIR_BURST_SECONDARY_FACTOR = 2.67;
    private static final int METERS_PER_HEX = 30;

    /**
     * Low-Altitude Table, TW p.81: the highest height in meters of altitudes 1 to 10. Above 18,000 meters lies the
     * High Altitude Map.
     */
    private static final int[] ALTITUDE_CEILINGS_IN_METERS = { 50, 100, 150, 250, 500, 750, 1_000, 2_000, 5_000,
                                                                18_000 };

    /** The top of the Low-Altitude Map. A height on the High Altitude Map reaches every altitude below it. */
    public static final int HIGHEST_LOW_ALTITUDE = 10;

    private NuclearYield() {
    }

    /**
     * @param kilotons the yield
     *
     * @return {@code true} if the formulas cover that yield: 0.01 to 50,000 kilotons
     */
    public static boolean isValidYield(double kilotons) {
        return (kilotons >= MINIMUM_KILOTONS) && (kilotons <= MAXIMUM_KILOTONS);
    }

    /**
     * Works out a detonation from its yield (IO:AE p.171). Impact damage is 200 per kiloton; crater depth is the fourth
     * root of the yield and the ground blast radius 25 times its cube root, both rounded down. The damage lost per hex
     * is the impact divided by the ground blast radius (times 0.75 for an air burst), and the secondary radius is twice
     * the blast radius (2.67 times for an air burst). An air burst's blast radius is 1.33 times the ground one, and it
     * makes no crater. The heights come from the air-burst secondary radius in meters, on the Low-Altitude Table.
     *
     * @param kilotons  the yield, from 0.01 to 50,000 kilotons
     * @param burstMode ground burst or air burst
     *
     * @return the detonation's numbers
     *
     * @throws IllegalArgumentException if the yield is outside 0.01 to 50,000 kilotons
     */
    public static NuclearBlastProfile profile(double kilotons, NuclearBurstMode burstMode) {
        if (!isValidYield(kilotons)) {
            throw new IllegalArgumentException("Nuclear yield must be 0.01 to 50,000 kilotons, not " + kilotons);
        }
        NuclearBurstMode mode = (burstMode == null) ? NuclearBurstMode.GROUND : burstMode;
        int impactDamage = (int) Math.round(IMPACT_DAMAGE_PER_KILOTON * kilotons);
        int craterDepth = (int) Math.floor(Math.pow(kilotons, 0.25));
        int groundBlastRadius = (int) Math.floor(BLAST_RADIUS_PER_CUBE_ROOT * Math.cbrt(kilotons));
        int reductionRadius = Math.max(1, groundBlastRadius);
        int airSecondaryRadius = Math.max(1, (int) Math.floor(groundBlastRadius * AIR_BURST_SECONDARY_FACTOR));

        int blastRadius;
        int damageReduction;
        int secondaryRadius;
        if (mode.isAirBurst()) {
            blastRadius = (int) Math.floor(groundBlastRadius * AIR_BURST_RADIUS_FACTOR);
            damageReduction = Math.max(1,
                  (int) Math.floor((impactDamage / (double) reductionRadius) * AIR_BURST_REDUCTION_FACTOR));
            secondaryRadius = airSecondaryRadius;
        } else {
            blastRadius = groundBlastRadius;
            damageReduction = Math.max(1, impactDamage / reductionRadius);
            secondaryRadius = Math.max(1, groundBlastRadius * GROUND_BURST_SECONDARY_FACTOR);
        }

        int secondaryHeightMeters = airSecondaryRadius * METERS_PER_HEX;
        int blastHeightMeters = secondaryHeightMeters / 2;
        int secondaryHeight = altitudeFor(secondaryHeightMeters);
        int blastHeight = altitudeFor(blastHeightMeters);
        LOGGER.debug("[Nukes] {} kt {} burst from the yield formulas: impact {}, damage reduction {}/hex, blast radius "
                    + "{}, secondary radius {}, crater depth {}, blast height {} m = altitude {}, secondary height {} m "
                    + "= altitude {}", kilotons, mode, impactDamage, damageReduction, blastRadius, secondaryRadius,
              craterDepth, blastHeightMeters, blastHeight, secondaryHeightMeters, secondaryHeight);
        return new NuclearBlastProfile(impactDamage, damageReduction, blastRadius, secondaryRadius, craterDepth, mode,
              NuclearBlastProfile.STANDARD_ATMOSPHERE_FACTOR, blastHeight, secondaryHeight);
    }

    /**
     * The Low-Altitude Map altitude for a height in meters (TW p.81). 2,190 meters is altitude 9. A height above 18,000
     * meters is on the High Altitude Map, so it reaches every Low-Altitude Map altitude: altitude 10.
     *
     * @param meters the height above the ground
     *
     * @return the altitude, 0 at ground level
     */
    static int altitudeFor(int meters) {
        if (meters <= 0) {
            return 0;
        }
        for (int index = 0; index < ALTITUDE_CEILINGS_IN_METERS.length; index++) {
            if (meters <= ALTITUDE_CEILINGS_IN_METERS[index]) {
                return index + 1;
            }
        }
        LOGGER.debug("[Nukes] {} m is on the High Altitude Map (row {}): it reaches every Low-Altitude Map altitude",
              meters, (int) Math.ceil(meters / (double) ALTITUDE_CEILINGS_IN_METERS[HIGHEST_LOW_ALTITUDE - 1]));
        return HIGHEST_LOW_ALTITUDE;
    }
}
