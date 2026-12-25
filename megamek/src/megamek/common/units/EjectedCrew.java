/*
 * Copyright (C) 2014-2025 The MegaMek Team. All Rights Reserved.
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

package megamek.common.units;

import java.io.Serial;
import java.util.HashMap;
import java.util.Map;

import jakarta.annotation.Nullable;
import megamek.common.Player;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.EquipmentTypeLookup;
import megamek.common.exceptions.LocationFullException;
import megamek.common.game.Game;
import megamek.common.game.InitiativeRoll;
import megamek.common.options.OptionsConstants;
import megamek.common.weapons.infantry.InfantryWeapon;
import megamek.logging.MMLogger;

/**
 * This class describes a vehicle crew that has abandoned its vehicle and now functions as a rifle foot platoon of equal
 * size.
 *
 * @author Klaus Mittag
 */
public class EjectedCrew extends ConvInfantry {

    private static final MMLogger logger = MMLogger.create(EjectedCrew.class);

    protected int originalRideId;
    protected String originalRideExternalId;
    // set up movement for Aero pilots and vessel crews
    protected int currentVelocity = 0;
    protected int nextVelocity = currentVelocity;

    // Maps "transported" crew, passengers to a host ship, so we can match them up
    // again post-game
    private final Map<String, Integer> nOtherCrew = new HashMap<>();
    private final Map<String, Integer> passengers = new HashMap<>();

    @Serial
    private static final long serialVersionUID = 8136710237585797372L;

    public static final String VEE_EJECT_NAME = "Vehicle Crew";
    public static final String PILOT_EJECT_NAME = "Pilot";
    public static final String MW_EJECT_NAME = "MekWarrior";
    public static final String SPACE_EJECT_NAME = "Spacecraft Crew from ";
    public static final int EJ_CREW_MAX_MEN = 50; // See SO p27

    public EjectedCrew(Entity originalRide) {
        super();
        setCrew(originalRide.getCrew());
        logger.debug("Ejecting crew size: {}", originalRide.getCrew().getSize());
        setChassis(VEE_EJECT_NAME);
        setModel(originalRide.getCrew().getName());
        setInitiative(new InitiativeRoll(originalRide.getInitiative()));

        // Generate the display name, then add the original ride's name.
        setDisplayName(getDisplayName() + " of " + originalRide.getDisplayName());

        // Finish initializing this unit.
        setOwner(originalRide.getOwner());
        initializeInternal(originalRide.getCrew().getSize(), LOC_INFANTRY);
        if (originalRide.getCrew().getSlotCount() > 1) {
            int dead = 0;
            for (int i = 0; i < originalRide.getCrew().getSlotCount(); i++) {
                if (originalRide.getCrew().isDead(i)) {
                    dead++;
                }
            }
            setInternal(originalRide.getCrew().getSize() - dead, LOC_INFANTRY);
        }
        setOriginalRideId(originalRide.getId());
        setOriginalRideExternalId(originalRide.getExternalIdAsString());
        Game rideGame = originalRide.getGame();
        // Whoever was not given a sidearm or a Small Arms skill gets their ride's defaults from here on. Recorded
        // on the shared crew, so a crew who later leaves an escape pod already carries them.
        CrewSidearmRules.markSmallArmsInPlay(originalRide.getCrew(), rideGame);
        CrewSidearmRules.recordDefaultEquipment(originalRide, rideGame);
        armOnLeaving(CrewSidearmRules.crewSidearm(originalRide, rideGame), rideGame, originalRide.getDisplayName());
        issueArmorKitIfWorn(CrewArmorKitRules.crewArmorKit(originalRide, rideGame), originalRide.getDisplayName());
    }

    /**
     * Puts a weapon in this crew's hands as they leave their unit: the sidearm they were issued if they have one,
     * otherwise the generic rifle every crew has always been handed.
     * <p>
     * Whether they may be armed at all is unchanged. Vehicle and aerospace crews always are; a MekWarrior is armed
     * only under {@link OptionsConstants#ADVANCED_ARMED_MEKWARRIORS}, whatever they were issued. The weapon is
     * both mounted, so it appears in the weapon list and can be fired, and set as the primary weapon, which is
     * what the damage per trooper is read from.
     *
     * @param sidearm  the weapon the crew were issued, or {@code null} for the default
     * @param game     the game whose options decide whether this crew may be armed, or {@code null}
     * @param rideName the unit they are leaving, for the log
     */
    private void armOnLeaving(@Nullable InfantryWeapon sidearm, @Nullable Game game, String rideName) {
        if (game == null) {
            logger.debug("[CrewSidearm] {}: left {} with no game to ask, so unarmed", getDisplayName(), rideName);
            return;
        }
        boolean isMekWarrior = this instanceof MekWarrior;
        boolean mekWarriorsMayBeArmed = game.getOptions().booleanOption(OptionsConstants.ADVANCED_ARMED_MEKWARRIORS);
        if (isMekWarrior && !mekWarriorsMayBeArmed) {
            logger.debug("[CrewSidearm] {}: left {} unarmed, Armed MekWarriors is off", getDisplayName(), rideName);
            return;
        }
        InfantryWeapon weapon = (sidearm != null)
              ? sidearm
              : (InfantryWeapon) EquipmentType.get(EquipmentTypeLookup.INFANTRY_ASSAULT_RIFLE);
        if (weapon == null) {
            // The equipment tables have not been loaded, which only a test can arrange.
            logger.error("[CrewSidearm] {}: no weapon to hand a crew leaving {}", getDisplayName(), rideName);
            return;
        }
        try {
            addEquipment(weapon, LOC_INFANTRY);
            setPrimaryWeapon(weapon);
        } catch (LocationFullException exception) {
            logger.error("Could not arm a crew leaving " + rideName, exception);
            return;
        }
        logger.debug("[CrewSidearm] {}: left {} carrying {}{}", getDisplayName(), rideName, weapon.getName(),
              (sidearm == null) ? " (the default rifle)" : "");
    }

    /**
     * Dresses this crew in whatever they were wearing aboard their unit.
     * <p>
     * Fitted through {@link ConvInfantry#setArmorKit}, which is the method that owns the kit: it also applies the
     * kit's derived state - the space suit flag, encumbrance, the sneak properties and the damage divisor - none of
     * which happens if the equipment is merely added to the list. With that done, every existing rule about what
     * conventional infantry survives reads the kit, and needs nothing new written for it.
     *
     * @param armorKit the kit the crew were wearing, or {@code null} for none
     * @param rideName the unit they are leaving, for the log
     */
    private void issueArmorKitIfWorn(@Nullable EquipmentType armorKit, String rideName) {
        if (armorKit == null) {
            return;
        }
        setArmorKit(armorKit);
        logger.debug("[CrewArmorKit] {}: left {} wearing {}", getDisplayName(), rideName, armorKit.getName());
    }

    /**
     * Used to set up an ejected crew for large spacecraft per rules in SO p27 Multiple entities will be set up, each
     * with a different strength
     *
     * @param originalRide     - the launching spacecraft
     * @param escapedThisRound - The number of people that got out this round
     */
    public EjectedCrew(Aero originalRide, int escapedThisRound) {
        super();
        setCrew(new Crew(CrewType.CREW));
        setChassis(SPACE_EJECT_NAME);
        setModel(originalRide.getDisplayName());

        // Generate the display name, then add the original ride's name.
        setDisplayName(getDisplayName() + " of " + originalRide.getDisplayName());

        initializeInternal(escapedThisRound, LOC_INFANTRY);

        setOriginalRideId(originalRide.getId());
        setOriginalRideExternalId(originalRide.getExternalIdAsString());
    }

    /**
     * This constructor is so MULParser can load these entities
     */
    public EjectedCrew() {
        super();
        setCrew(new Crew(CrewType.CREW));
        setChassis(VEE_EJECT_NAME);
        // this constructor is just so that the MUL parser can read these units in so
        // assign some arbitrarily large number here for the internal so that locations
        // will get
        // the actual current number of trooper correct.
        initializeInternal(Integer.MAX_VALUE, LOC_INFANTRY);
    }

    public EjectedCrew(Crew crew, Player owner, Game game) {
        super();
        setCrew(crew);
        setChassis(VEE_EJECT_NAME);
        setModel(crew.getName());

        // Finish initializing this unit.
        setOwner(owner);
        initializeInternal(crew.getSize(), LOC_INFANTRY);
        if (crew.getSlotCount() > 1) {
            int dead = 0;
            for (int i = 0; i < crew.getSlotCount(); i++) {
                if (crew.isDead(i)) {
                    dead++;
                }
            }
            setInternal(crew.getSize() - dead, LOC_INFANTRY);
        }
        // The ride is gone by the time a crew steps out of an escape pod, so the crew itself is asked what it
        // carries and wears. Before this the pod path armed the crew but never dressed them, so a tank crew who
        // rode out in a pod stepped out in coveralls whatever they had been issued.
        boolean isClanCrew = crew.isClanPilot();
        CrewSidearmRules.markSmallArmsInPlay(crew, game);
        armOnLeaving(CrewSidearmRules.crewSidearm(crew, isClanCrew, game), game, crew.getName());
        issueArmorKitIfWorn(CrewArmorKitRules.crewArmorKit(crew, isClanCrew, game), crew.getName());
    }

    /**
     * @return the <code>int</code> id of this MW's original ride
     */
    public int getOriginalRideId() {
        return originalRideId;
    }

    /**
     * set the <code>int</code> id of this MW's original ride
     */
    public void setOriginalRideId(int originalRideId) {
        this.originalRideId = originalRideId;
    }

    /**
     * @return the <code>int</code> external id of this MW's original ride
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public int getOriginalRideExternalId() {
        return Integer.parseInt(originalRideExternalId);
    }

    /**
     * @return the campaign unit ID used to match a separately resolved crew to its original ride in victory records,
     *       or {@code null} if no original ride ID was recorded
     */
    public @Nullable String getOriginalRideExternalIdAsString() {
        return originalRideExternalId;
    }

    /**
     * Sets the campaign unit ID of this crew's original ride.
     */
    public void setOriginalRideExternalId(String originalRideExternalId) {
        this.originalRideExternalId = originalRideExternalId;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public void setOriginalRideExternalId(int originalRideExternalId) {
        this.originalRideExternalId = Integer.toString(originalRideExternalId);
    }

    /**
     * Returns a mapping of how many crewmembers from other units this unit is carrying and what ship they're from by
     * external ID
     */
    public Map<String, Integer> getNOtherCrew() {
        return nOtherCrew;
    }

    /**
     * Convenience method to return all crew from other craft aboard from the above Map
     *
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public int getTotalOtherCrew() {
        int toReturn = 0;
        for (String name : getNOtherCrew().keySet()) {
            toReturn += getNOtherCrew().get(name);
        }
        return toReturn;
    }

    /**
     * Adds a number of crewmembers from another ship keyed by that ship's external ID
     *
     * @param id The external ID of the ship these crew came from
     * @param n  The number to add
     */
    public void addNOtherCrew(String id, int n) {
        if (nOtherCrew.containsKey(id)) {
            nOtherCrew.replace(id, nOtherCrew.get(id) + n);
        } else {
            nOtherCrew.put(id, n);
        }
    }

    /**
     * Returns a mapping of how many passengers from other units this unit is carrying and what ship they're from by
     * external ID
     */
    public Map<String, Integer> getPassengers() {
        return passengers;
    }

    /**
     * Convenience method to return all passengers aboard from the above Map
     *
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public int getTotalPassengers() {
        int toReturn = 0;
        for (String name : getPassengers().keySet()) {
            toReturn += getPassengers().get(name);
        }
        return toReturn;
    }

    /**
     * Adds a number of passengers from another ship keyed by that ship's external ID
     *
     * @param id The external ID of the ship these passengers came from
     * @param n  The number to add
     */
    public void addPassengers(String id, int n) {
        if (passengers.containsKey(id)) {
            passengers.replace(id, passengers.get(id) + n);
        } else {
            passengers.put(id, n);
        }
    }

    /**
     * Because they deploy in their vehicles rather than as infantry, crews (including MekWarriors) never count as
     * squads.
     *
     * @return <code>false</code>
     */
    @Override
    public boolean isSquad() {
        return false;
    }

    @Override
    public boolean isCrippled() {
        // Ejected crew should always attempt to flee according to Forced Withdrawal.
        return true;
    }

    // Handle pilot/escape pod velocity for Aerospace

    public int getCurrentVelocity() {
        // if using advanced movement then I just want to sum up
        // the different vectors
        if ((game != null) && game.useVectorMove()) {
            return getVelocity();
        }
        return currentVelocity;
    }

    public void setCurrentVelocity(int velocity) {
        currentVelocity = velocity;
    }

    public int getNextVelocity() {
        return nextVelocity;
    }

    public void setNextVelocity(int velocity) {
        nextVelocity = velocity;
    }

    @Override
    public boolean doomedInSpace() {
        // Is this pilot/crew suited for vacuum/harsh environmental conditions?
        return !hasSpaceSuit();
    }

}
