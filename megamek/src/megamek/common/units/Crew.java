/*
 * Copyright (C) 2000-2004 Ben Mazur (bmazur@sev.org)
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

package megamek.common.units;

import java.io.Serial;
import java.io.Serializable;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Vector;

import jakarta.annotation.Nullable;
import megamek.client.ui.clientGUI.tooltip.PilotToolTip;
import megamek.common.PlainNames;
import megamek.common.Report;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.compute.Compute;
import megamek.common.enums.Gender;
import megamek.common.enums.SkillLevel;
import megamek.common.equipment.Mounted;
import megamek.common.equipment.WeaponType;
import megamek.common.game.Game;
import megamek.common.icons.Portrait;
import megamek.common.options.IOption;
import megamek.common.options.IOptionGroup;
import megamek.common.options.OptionsConstants;
import megamek.common.options.PilotOptions;
import megamek.common.rolls.Roll;
import megamek.common.util.CrewSkillSummaryUtil;

/**
 * Health status, skills, and miscellanea for an Entity crew.
 * <p>
 * While vehicle and vessel crews are treated as a single collective, with one set of skills, some multi-crew cockpits
 * (Tripod, QuadVee, dual, command console) require tracking the health and skills of each crew member independently.
 * These are referred to as "slots" and the slot number corresponds to an array index for the appropriate field.
 */
public class Crew implements Serializable {
    // region Variable Declarations
    @Serial
    private static final long serialVersionUID = -141169182388269619L;

    private Map<Integer, Map<String, String>> extraData;

    private final CrewType crewType;
    private int size;
    private int currentSize;

    private final String[] names;
    private final String[] nicknames;
    private final Gender[] genders;
    private final boolean[] clanPilots;
    /** The internal name of the armor kit each crew member wears, or {@code null} for none. */
    // Deliberately not final: a Crew deserialized from a stream written before this field existed restores as
    // null, because Java deserialization skips field initializers. getArmorKitNames() fills it in on first use.
    private String[] armorKitNames;
    /** The internal name of the sidearm each crew member carries, or {@code null} for none. Same caveat as above. */
    private String[] sidearmNames;
    /**
     * Each crew member's Small Arms skill, used in place of gunnery once they are on foot, or
     * {@link #SMALL_ARMS_UNSET} where none was recorded. Same caveat as above.
     */
    private int[] smallArms;
    /** Whether the crew personal equipment rule was on when this crew left their unit; see {@link #usesSmallArms}. */
    private boolean smallArmsInPlay;
    private final Portrait[] portraits;

    private final int[] gunnery;
    private final int[] piloting;
    // Natural Aptitudes are tracked per slot, like the skills they modify. Deliberately not final, for the same
    // reason as armorKitNames above; the accessors fill them in on first use.
    private boolean[] naturalAptitudesGunnery;
    private boolean[] naturalAptitudesArtillery;
    private boolean[] naturalAptitudesPiloting;
    private boolean[] naturalAptitudesSmallArms;
    private final int[] hits; // hits taken

    private final String[] externalId;

    private final boolean[] unconscious;
    private final boolean[] dead;
    // Allow for the possibility that the unit is fielded with less than full crew.
    private final boolean[] missing;

    // The following only apply to the entire crew.
    private boolean doomed; // scheduled to die at end of phase
    private boolean ejected;

    // StratOps fatigue points
    private final int[] fatigue;
    // also need to track turns for fatigue by pilot because some may have later
    // deployment
    private int fatigueTurnCount;

    // A gamemaster-set temporary change to the crew's effective skills; applied in the effective-skill
    // getters and never written into the skill arrays, so it reverses itself completely when it expires.
    private TemporarySkillModifiers skillModifiers = new TemporarySkillModifiers();

    // region RPG Skills
    // MW3e uses 3 different gunnery skills
    private final int[] gunneryL;
    private final int[] gunneryM;
    private final int[] gunneryB;
    private boolean[] pendingConRolls;

    // Separate artillery skill
    private final int[] artillery;

    // init bonuses
    // bonus for individual initiative
    private int initBonus;
    // commander bonus
    private int commandBonus;

    // a toughness bonus that is applied to all KO checks
    private final int[] toughness;

    private int pilotPos;
    private int gunnerPos;

    // Designate the slot index of the crew member that will fill in if the pilot or
    // gunner is incapacitated. This is only relevant for superheavy tripods, as
    // other types have at most a single other option.
    private int backupPilot;
    private int backupGunner;

    // For cockpit command console, we need to track which crew members have acted
    // as the pilot,
    // making them ineligible to provide command bonus the next round.
    private final boolean[] actedThisTurn;
    // The crew slots in a command console can swap roles in the end phase of any
    // turn.
    private boolean swapConsoleRoles;
    // endregion RPG Skills

    // these are only used on the server:
    private final boolean[] koThisRound; // did I go KO this game round?

    // TODO: Allow individual crew to have SPAs, which involves determining which
    // work for individuals and which work for the entire unit.
    private PilotOptions options = new PilotOptions();

    // SPA RangeMaster range bands
    public static final String RANGEMASTER_NONE = "None";
    public static final String RANGEMASTER_MEDIUM = "Medium";
    public static final String RANGEMASTER_LONG = "Long";
    public static final String RANGEMASTER_EXTREME = "Extreme";

    // SPA Human TRO entity types
    public static final String HUMAN_TRO_NONE = "None";
    public static final String HUMAN_TRO_MEK = "Mek";
    public static final String HUMAN_TRO_AERO = "Aero";
    public static final String HUMAN_TRO_VEE = "Vee";
    public static final String HUMAN_TRO_BA = "BA";

    // SPA Environmental Specialist types
    public static final String ENVIRONMENT_SPECIALIST_NONE = "None";
    public static final String ENVIRONMENT_SPECIALIST_FOG = "Fog";
    public static final String ENVIRONMENT_SPECIALIST_HAIL = "Hail";
    public static final String ENVIRONMENT_SPECIALIST_LIGHT = "Light";
    public static final String ENVIRONMENT_SPECIALIST_RAIN = "Rain";
    public static final String ENVIRONMENT_SPECIALIST_SNOW = "Snow";
    public static final String ENVIRONMENT_SPECIALIST_WIND = "Wind";

    public static final String SPECIAL_NONE = "None";
    public static final String SPECIAL_ENERGY = "Energy";
    public static final String SPECIAL_BALLISTIC = "Ballistic";
    public static final String SPECIAL_MISSILE = "Missile";

    // region extraData inner map keys
    public static final String MAP_GIVEN_NAME = "givenName";
    public static final String MAP_SURNAME = "surname";
    public static final String MAP_BLOOD_NAME = "bloodname";
    public static final String MAP_PHENOTYPE = "phenotype";
    // endregion extraData inner map keys

    /**
     * The number of hits that a pilot can take before he dies.
     */
    public static final int DEATH = 6;

    /**
     * Defines the maximum value a Crew can have in any skill
     */
    public static final int MAX_SKILL = 8;
    /** The Small Arms value meaning no skill was recorded, so the crew fires on foot with their gunnery. */
    public static final int SMALL_ARMS_UNSET = -1;

    /** The base 1-in-N chance of a generated crew having a Natural Aptitude; reduced by experience level. */
    public static final int NATURAL_APTITUDE_CHANCE = 1000;
    // endregion Variable Declarations

    // region Constructors

    /**
     * Creates a nameless P5/G4 crew of the given size.
     *
     * @param crewType the crew type to use.
     */
    public Crew(CrewType crewType) {
        this(crewType, "Unnamed", crewType.getCrewSlots(), 4, false, false, 5, false, Gender.FEMALE, false, null);
    }

    /**
     * Creates a crew with no Natural Aptitudes.
     *
     * @param crewType  the type of crew
     * @param name      the name of the crew or commander.
     * @param size      the crew size.
     * @param gunnery   the crew's Gunnery skill.
     * @param piloting  the crew's Piloting or Driving skill.
     * @param gender    the gender of the crew or commander
     * @param clanPilot if the crew or commander is a clanPilot
     * @param extraData any extra data passed to be stored with this Crew.
     */
    public Crew(CrewType crewType, String name, int size, int gunnery, int piloting, Gender gender, boolean clanPilot,
          Map<Integer, Map<String, String>> extraData) {
        this(crewType, name, size, gunnery, false, false, piloting, false, gender, clanPilot, extraData);
    }

    /**
     * @param crewType                    the type of crew
     * @param name                        the name of the crew or commander.
     * @param size                        the crew size.
     * @param gunnery                     the crew's Gunnery skill.
     * @param hasNaturalAptitudeGunnery   whether each crew member has a Natural Aptitude in Gunnery
     * @param hasNaturalAptitudeArtillery whether each crew member has a Natural Aptitude in Artillery
     * @param piloting                    the crew's Piloting or Driving skill.
     * @param hasNaturalAptitudePiloting  whether each crew member has a Natural Aptitude in Piloting or Driving
     * @param gender                      the gender of the crew or commander
     * @param clanPilot                   if the crew or commander is a clanPilot
     * @param extraData                   any extra data passed to be stored with this Crew.
     */
    public Crew(CrewType crewType, String name, int size, int gunnery, boolean hasNaturalAptitudeGunnery,
          boolean hasNaturalAptitudeArtillery, int piloting, boolean hasNaturalAptitudePiloting, Gender gender,
          boolean clanPilot, Map<Integer, Map<String, String>> extraData) {
        this(crewType, name, size, gunnery, gunnery, gunnery, hasNaturalAptitudeGunnery, hasNaturalAptitudeArtillery,
              piloting, hasNaturalAptitudePiloting, gender, clanPilot, extraData);
    }

    /**
     * @param crewType                    the type of crew.
     * @param name                        the name of the crew or commander.
     * @param size                        the crew size.
     * @param gunneryL                    the crew's "laser" Gunnery skill.
     * @param gunneryM                    the crew's "missile" Gunnery skill.
     * @param gunneryB                    the crew's "ballistic" Gunnery skill.
     * @param hasNaturalAptitudeGunnery   whether each crew member has a Natural Aptitude in Gunnery
     * @param hasNaturalAptitudeArtillery whether each crew member has a Natural Aptitude in Artillery
     * @param piloting                    the crew's Piloting or Driving skill.
     * @param hasNaturalAptitudePiloting  whether each crew member has a Natural Aptitude in Piloting or Driving
     * @param gender    the gender of the crew or commander
     * @param clanPilot if the crew or commander is a clanPilot
     * @param extraData any extra data passed to be stored with this Crew.
     */
    public Crew(CrewType crewType, String name, int size, int gunneryL, int gunneryM, int gunneryB,
          boolean hasNaturalAptitudeGunnery, boolean hasNaturalAptitudeArtillery, int piloting,
          boolean hasNaturalAptitudePiloting, Gender gender, boolean clanPilot, Map<Integer, Map<String, String>> extraData) {
        this.crewType = crewType;
        this.size = Math.max(size, crewType.getCrewSlots());
        this.currentSize = size;

        this.extraData = extraData;

        int slots = Math.max(1, crewType.getCrewSlots());
        names = new String[slots];
        Arrays.fill(getNames(), PlainNames.clean(name));
        nicknames = new String[slots];
        Arrays.fill(getNicknames(), "");
        genders = new Gender[slots];
        Arrays.fill(getGenders(), Gender.RANDOMIZE);
        setGender(gender, 0);
        clanPilots = new boolean[slots];
        armorKitNames = new String[slots];
        sidearmNames = new String[slots];
        smallArms = new int[slots];
        Arrays.fill(smallArms, SMALL_ARMS_UNSET);
        Arrays.fill(getClanPilots(), clanPilot);
        portraits = new Portrait[slots];
        for (int i = 0; i < slots; i++) {
            setPortrait(new Portrait(), i);
        }

        int avGunnery = (int) Math.round((gunneryL + gunneryM + gunneryB) / 3.0);
        this.gunnery = new int[slots];
        Arrays.fill(this.gunnery, avGunnery);
        this.gunneryL = new int[slots];
        Arrays.fill(this.gunneryL, gunneryL);
        this.gunneryB = new int[slots];
        Arrays.fill(this.gunneryB, gunneryB);
        this.gunneryM = new int[slots];
        Arrays.fill(this.gunneryM, gunneryM);
        this.artillery = new int[slots];
        Arrays.fill(this.artillery, avGunnery);
        this.piloting = new int[slots];
        Arrays.fill(this.piloting, piloting);
        naturalAptitudesGunnery = new boolean[slots];
        Arrays.fill(naturalAptitudesGunnery, hasNaturalAptitudeGunnery);
        naturalAptitudesArtillery = new boolean[slots];
        Arrays.fill(naturalAptitudesArtillery, hasNaturalAptitudeArtillery);
        naturalAptitudesPiloting = new boolean[slots];
        Arrays.fill(naturalAptitudesPiloting, hasNaturalAptitudePiloting);
        naturalAptitudesSmallArms = new boolean[slots];

        initBonus = 0;
        commandBonus = 0;
        hits = new int[slots];
        unconscious = new boolean[slots];
        dead = new boolean[slots];
        missing = new boolean[slots];
        koThisRound = new boolean[slots];
        toughness = new int[slots];
        fatigue = new int[slots];

        this.pendingConRolls = new boolean[slots];
        Arrays.fill(this.pendingConRolls, false);

        options.initialize();

        pilotPos = crewType.getPilotPos();
        gunnerPos = crewType.getGunnerPos();

        // For 2-slot crews, this will designate the other crew member as backup. For
        // superheavy tripods, this will designate the pilot and gunner as backups for
        // each other.
        if (getSlotCount() > 1) {
            backupPilot = 1 - pilotPos;
            backupGunner = 1 - gunnerPos;
        }
        actedThisTurn = new boolean[slots];
        resetActedFlag();

        // set a random UUID for external ID, this will help us sort enemy salvage and
        // prisoners in MHQ and should have no effect on MM
        externalId = new String[slots];
        for (int i = 0; i < slots; i++) {
            externalId[i] = UUID.randomUUID().toString();
        }
    }
    // endregion Constructors

    /**
     * Received and loaded objects bypass the setters, so their names are cleaned here.
     *
     * @return this crew
     */
    @Serial
    protected Object readResolve() {
        for (int slot = 0; slot < names.length; slot++) {
            names[slot] = PlainNames.clean(names[slot]);
        }
        for (int slot = 0; slot < nicknames.length; slot++) {
            nicknames[slot] = PlainNames.clean(nicknames[slot]);
        }
        return this;
    }

    public String[] getNames() {
        return names;
    }

    public String getName() {
        return getNames()[0];
    }

    public String getName(final int pos) {
        return getNames()[pos];
    }

    public void setName(final String name, final int pos) {
        getNames()[pos] = PlainNames.clean(name);
    }

    public String[] getNicknames() {
        return nicknames;
    }

    public String getNickname() {
        return getNicknames()[0];
    }

    public String getNickname(final int pos) {
        String nickname = getNicknames()[pos];
        return nickname == null ? "" : nickname;
    }

    public void setNickname(final String nickname, final int pos) {
        getNicknames()[pos] = PlainNames.clean(nickname);
    }

    public Gender[] getGenders() {
        return genders;
    }

    public Gender getGender() {
        return getGenders()[0];
    }

    public Gender getGender(final int pos) {
        // The randomize return value is used in MekHQ to create new personnel following
        // a battle, and should not be changed without ensuring it doesn't break on that
        // side
        return (pos < getGenders().length) ? getGenders()[pos] : Gender.RANDOMIZE;
    }

    public boolean hasPendingConRolls() {
        for (int i = 0; i < pendingConRolls.length; i++) {
            if (pendingConRolls[i]) {
                return true;
            }
        }
        return false;
    }

    public boolean hasPendingConRoll(final int pos) {
        return pendingConRolls[pos];
    }

    public void setPendingConRolls(final boolean pendingConRolls, int crewPos) {
        this.pendingConRolls[crewPos] = pendingConRolls;
    }

    /**
     * Not used yet, but if we need to clear pending con rolls.
     */
    public void resetPendingConRolls() {
        for (int i = 0; i < pendingConRolls.length; i++) {
            pendingConRolls[i] = false;
        }
    }

    public void setGender(final Gender gender, final int pos) {
        getGenders()[pos] = gender;
    }

    public boolean[] getClanPilots() {
        return clanPilots;
    }

    public boolean isClanPilot() {
        return getClanPilots()[0];
    }

    public boolean isClanPilot(final int position) {
        return (position < getClanPilots().length) ? getClanPilots()[position] : isClanPilot();
    }

    public void setClanPilot(final boolean clanPilot, final int position) {
        getClanPilots()[position] = clanPilot;
    }

    /**
     * @return one entry per crew slot, holding the internal name of the armor kit that crew member wears, or
     *       {@code null} where they wear none
     */
    public String[] getArmorKitNames() {
        if (armorKitNames == null) {
            // An older save game or a unit cached before this field existed. Nobody was wearing anything then.
            armorKitNames = new String[getSlotCount()];
        }
        return armorKitNames;
    }

    /**
     * The armor kit this crew member wears, by internal name.
     * <p>
     * The name rather than the equipment itself, because a {@code Crew} travels to the server and into save games,
     * and a name survives that trip where an {@code EquipmentType} reference does not. Whoever needs the kit's
     * damage divisor or its flags looks it up.
     *
     * @param position the crew slot to ask about
     *
     * @return the kit's internal name, or {@code null} if that crew member wears none
     */
    public @Nullable String getArmorKitName(final int position) {
        String[] kits = getArmorKitNames();
        return (position < kits.length) ? kits[position] : kits[0];
    }

    /**
     * The armor kit worn by anyone aboard. A vehicle or vessel crew is a single collective in MegaMek however many
     * people MekHQ assigned to it, so one slot answers for all of them.
     *
     * @return the first kit found, or {@code null} if nobody wears one
     */
    public @Nullable String getAnyArmorKitName() {
        for (String kitName : getArmorKitNames()) {
            if ((kitName != null) && !kitName.isBlank()) {
                return kitName;
            }
        }
        return null;
    }

    public void setArmorKitName(final @Nullable String armorKitName, final int position) {
        getArmorKitNames()[position] = armorKitName;
    }

    /**
     * @return one entry per crew slot, holding the internal name of the sidearm that crew member carries, or
     *       {@code null} where they carry none
     */
    public String[] getSidearmNames() {
        if (sidearmNames == null) {
            // An older save game or a unit cached before this field existed. Nobody was carrying anything then.
            sidearmNames = new String[getSlotCount()];
        }
        return sidearmNames;
    }

    /**
     * The sidearm this crew member carries, by internal name: the infantry weapon they hold if they end up outside
     * their unit on foot. A name rather than the weapon itself, for the same reason as the armor kit.
     *
     * @param position the crew slot to ask about
     *
     * @return the weapon's internal name, or {@code null} if that crew member carries none
     */
    public @Nullable String getSidearmName(final int position) {
        String[] sidearms = getSidearmNames();
        return (position < sidearms.length) ? sidearms[position] : sidearms[0];
    }

    /**
     * The sidearm carried by anyone aboard. A vehicle or vessel crew is a single collective in MegaMek however many
     * people MekHQ assigned to it, so one slot answers for all of them, as it does for the armor kit.
     *
     * @return the first sidearm found, or {@code null} if nobody carries one
     */
    public @Nullable String getAnySidearmName() {
        for (String sidearmName : getSidearmNames()) {
            if ((sidearmName != null) && !sidearmName.isBlank()) {
                return sidearmName;
            }
        }
        return null;
    }

    public void setSidearmName(final @Nullable String sidearmName, final int position) {
        getSidearmNames()[position] = sidearmName;
    }

    /**
     * @return one entry per crew slot, holding that crew member's Small Arms skill, or {@link #SMALL_ARMS_UNSET}
     *       where none was recorded
     */
    public int[] getSmallArmsSkills() {
        if (smallArms == null) {
            // An older save game or a unit cached before this field existed. Nobody had the skill recorded then.
            smallArms = new int[getSlotCount()];
            Arrays.fill(smallArms, SMALL_ARMS_UNSET);
        }
        return smallArms;
    }

    /**
     * Whether a Small Arms skill was recorded for this crew member. When none was, they fire on foot with the same
     * gunnery they used aboard, which is how every crew fired before the skill existed.
     *
     * @param position the crew slot to ask about
     *
     * @return {@code true} if a Small Arms skill was recorded
     */
    public boolean hasSmallArms(final int position) {
        int[] skills = getSmallArmsSkills();
        int index = (position < skills.length) ? position : 0;
        return skills[index] != SMALL_ARMS_UNSET;
    }

    /**
     * The Small Arms skill recorded for this crew member, as stored. This is what a unit list writes out and the
     * lobby edits; the skill actually used to fire comes from {@link #getGunnery()} once the crew is on foot.
     *
     * @param position the crew slot to ask about
     *
     * @return the skill, or {@link #SMALL_ARMS_UNSET} if none was recorded
     */
    public int getSmallArms(final int position) {
        int[] skills = getSmallArmsSkills();
        return (position < skills.length) ? skills[position] : skills[0];
    }

    /**
     * Records a Small Arms skill for this crew member, or clears it with {@link #SMALL_ARMS_UNSET}.
     *
     * @param smallArmsSkill the skill, 0 to {@link #MAX_SKILL}, or {@link #SMALL_ARMS_UNSET}
     * @param position       the crew slot to set
     */
    public void setSmallArms(final int smallArmsSkill, final int position) {
        getSmallArmsSkills()[position] = smallArmsSkill;
    }

    /**
     * Whether the crew personal equipment rule was in force when this crew left their unit. Recorded by the
     * server at ejection, and carried with the crew so clients and saves agree, because the crew has no game to
     * ask and a Small Arms value may have been written by a campaign that never looked at the option.
     *
     * @param inPlay {@code true} if the rule is on, so a recorded Small Arms skill is used on foot
     */
    public void setSmallArmsInPlay(final boolean inPlay) {
        smallArmsInPlay = inPlay;
    }

    /**
     * @return {@code true} if the crew personal equipment rule was in force when this crew left their unit
     */
    public boolean isSmallArmsInPlay() {
        return smallArmsInPlay;
    }

    /**
     * Whether this crew now fires with Small Arms rather than gunnery: they have left their unit under the crew
     * personal equipment rule, and a Small Arms skill was recorded for whoever is shooting. Mirrors how a LAM pilot
     * switches skills on conversion, with the ejection the server already records as the switch.
     *
     * @return {@code true} if Small Arms replaces every gunnery figure
     */
    protected boolean usesSmallArms() {
        return ejected && smallArmsInPlay && hasSmallArms(gunnerPos);
    }

    public Portrait[] getPortraits() {
        return portraits;
    }

    public Portrait getPortrait(final int pos) {
        return getPortraits()[pos];
    }

    public void setPortrait(final Portrait portrait, final int pos) {
        getPortraits()[pos] = portrait;

        // delete PilotToolTip cache for this portrait
        PilotToolTip.deleteImageCache(this, pos);
    }

    /**
     * @param pos The slot index for multi-crewed cockpits
     *
     * @return For multi-slot crews, the crew member's name followed by the role. For-slot crews, the crew name only.
     */
    public String getNameAndRole(int pos) {
        if (getSlotCount() < 2) {
            return getName(pos);
        }
        return getName(pos) + " (" + crewType.getRoleName(pos) + ")";
    }

    /**
     * The size of this crew.
     *
     * @return the number of crew members.
     */
    public int getSize() {
        return size;
    }

    /**
     * The current size of this crew.
     *
     * @return the current number of crew members.
     */
    public int getCurrentSize() {
        return currentSize;
    }

    public CrewType getCrewType() {
        return crewType;
    }

    /**
     * @return The number of crew members that are tracked individually
     */
    public int getSlotCount() {
        return crewType.getCrewSlots();
    }

    /**
     * The gamemaster-set temporary change to this crew's effective skills. Always present; when no change is
     * active it leaves every skill untouched.
     *
     * @return the crew's temporary skill modifiers, never {@code null}
     */
    public TemporarySkillModifiers getSkillModifiers() {
        // Saves from before the modifiers existed load with the field null, so it is filled in lazily.
        if (skillModifiers == null) {
            skillModifiers = new TemporarySkillModifiers();
        }
        return skillModifiers;
    }

    // The positionless skill getters below return the EFFECTIVE skill - the stored skill with any temporary
    // gamemaster modifier applied - and are what combat, PSRs and the bot read. The per-slot (pos) getters
    // return the raw stored skill and are what unit-list export and lobby customization read.

    public int getGunnery() {
        return getSkillModifiers().adjustGunnery(rawGunnery());
    }

    /**
     * The part of the effective gunnery that comes from the gamemaster's temporary modifier: effective minus
     * stored, zero while no modifier is active. Lets a to-hit breakdown show the gamemaster's intervention as a
     * line of its own instead of silently folding it into the skill number. Each gunnery variant has an applied
     * modifier of its own, because the clamp to the skill range can eat a different part of the delta for each.
     */
    public int appliedGunneryModifier() {
        return getGunnery() - rawGunnery();
    }

    /** @see #appliedGunneryModifier() */
    public int appliedGunneryLModifier() {
        return getGunneryL() - rawGunneryL();
    }

    /** @see #appliedGunneryModifier() */
    public int appliedGunneryMModifier() {
        return getGunneryM() - rawGunneryM();
    }

    /** @see #appliedGunneryModifier() */
    public int appliedGunneryBModifier() {
        return getGunneryB() - rawGunneryB();
    }

    /** @see #appliedGunneryModifier() */
    public int appliedArtilleryModifier() {
        return getArtillery() - rawArtillery();
    }

    /** @see #appliedGunneryModifier() */
    public int appliedPilotingModifier() {
        return getPiloting() - rawPiloting();
    }

    /** @see #appliedGunneryModifier() */
    public int appliedPilotingModifier(EntityMovementType moveType) {
        return getPiloting(moveType) - rawPiloting(moveType);
    }

    /*
     * The stored skill each effective getter adjusts. LAMPilot overrides the effective getters with its own
     * mode-dependent skills, so it overrides these to match; without that, the applied-modifier math above would
     * subtract the wrong base.
     *
     * Once the crew is on foot with a Small Arms skill recorded, that one skill stands in for every gunnery
     * flavour: a pistol is fired with Small Arms whether the game splits gunnery into L/M/B or not.
     */

    protected int rawGunnery() {
        return usesSmallArms() ? getSmallArms(gunnerPos) : gunnery[gunnerPos];
    }

    protected int rawGunneryL() {
        return usesSmallArms() ? getSmallArms(gunnerPos) : gunneryL[gunnerPos];
    }

    protected int rawGunneryM() {
        return usesSmallArms() ? getSmallArms(gunnerPos) : gunneryM[gunnerPos];
    }

    protected int rawGunneryB() {
        return usesSmallArms() ? getSmallArms(gunnerPos) : gunneryB[gunnerPos];
    }

    /**
     * Generally you want to use {@link #isUseNaturalAptitudeGunnery(Game, WeaponAttackAction)} instead.
     *
     * @return whether the current gunner has a Natural Aptitude in Gunnery
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isHasNaturalAptitudeGunnery() {
        return isHasNaturalAptitudeGunnery(gunnerPos);
    }

    /**
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isHasNaturalAptitudeGunnery(int pos) {
        return getNaturalAptitudesGunnery()[pos];
    }

    protected int rawArtillery() {
        return artillery[gunnerPos];
    }

    protected int rawPiloting() {
        return piloting[pilotPos];
    }

    protected int rawPiloting(EntityMovementType moveType) {
        return piloting[pilotPos];
    }

    /**
     * Generally you want to use {@link #isUseNaturalAptitudePiloting()} instead.
     *
     * @return whether the current pilot has a Natural Aptitude in Piloting or Driving
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isHasNaturalAptitudePiloting() {
        return isHasNaturalAptitudePiloting(pilotPos);
    }

    /**
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isHasNaturalAptitudePiloting(int pos) {
        return getNaturalAptitudesPiloting()[pos];
    }

    public int getGunnery(int pos) {
        return gunnery[pos];
    }

    public int getGunneryL() {
        return getSkillModifiers().adjustGunnery(rawGunneryL());
    }

    public int getGunneryL(int pos) {
        return gunneryL[pos];
    }

    public int getGunneryM() {
        return getSkillModifiers().adjustGunnery(rawGunneryM());
    }

    public int getGunneryM(int pos) {
        return gunneryM[pos];
    }

    public int getGunneryB() {
        return getSkillModifiers().adjustGunnery(rawGunneryB());
    }

    public int getGunneryB(int pos) {
        return gunneryB[pos];
    }

    public int getArtillery() {
        return getSkillModifiers().adjustGunnery(artillery[gunnerPos]);
    }

    public int getArtillery(int pos) {
        return artillery[pos];
    }

    /**
     * Generally you want to use {@link #isUseNaturalAptitudeGunnery(Game, WeaponAttackAction)} instead.
     *
     * @return whether the current gunner has a Natural Aptitude in Artillery
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isHasNaturalAptitudeArtillery() {
        return isHasNaturalAptitudeArtillery(gunnerPos);
    }

    /**
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isHasNaturalAptitudeArtillery(int pos) {
        return getNaturalAptitudesArtillery()[pos];
    }

    /**
     * Crews deserialized from before Natural Aptitudes were tracked restore these arrays as null. Nobody had an
     * aptitude back then, so an empty array is correct. Sized like the constructor's arrays, which always have at least
     * one slot even for {@link CrewType#NONE}.
     */
    private boolean[] getNaturalAptitudesGunnery() {
        if (naturalAptitudesGunnery == null) {
            naturalAptitudesGunnery = new boolean[Math.max(1, getSlotCount())];
        }
        return naturalAptitudesGunnery;
    }

    private boolean[] getNaturalAptitudesArtillery() {
        if (naturalAptitudesArtillery == null) {
            naturalAptitudesArtillery = new boolean[Math.max(1, getSlotCount())];
        }
        return naturalAptitudesArtillery;
    }

    private boolean[] getNaturalAptitudesPiloting() {
        if (naturalAptitudesPiloting == null) {
            naturalAptitudesPiloting = new boolean[Math.max(1, getSlotCount())];
        }
        return naturalAptitudesPiloting;
    }

    private boolean[] getNaturalAptitudesSmallArms() {
        if (naturalAptitudesSmallArms == null) {
            naturalAptitudesSmallArms = new boolean[Math.max(1, getSlotCount())];
        }
        return naturalAptitudesSmallArms;
    }

    /**
     * Generally you want to use {@link #isUseNaturalAptitudeGunnery(Game, WeaponAttackAction)} instead, which uses
     * this aptitude once the crew is on foot using their Small Arms skill.
     *
     * @return whether the crew member has a Natural Aptitude in Small Arms
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isHasNaturalAptitudeSmallArms(int pos) {
        return getNaturalAptitudesSmallArms()[pos];
    }

    /**
     * @author Illiani
     * @since 0.51.01
     */
    public void setHasNaturalAptitudeSmallArms(boolean hasNaturalAptitudeSmallArms, int pos) {
        getNaturalAptitudesSmallArms()[pos] = hasNaturalAptitudeSmallArms;
    }

    public int getPiloting() {
        return getSkillModifiers().adjustPiloting(piloting[pilotPos]);
    }

    public int getPiloting(int pos) {
        return piloting[pos];
    }

    /**
     * LAMs use a different skill in AirMEK mode depending on whether they are grounded or airborne.
     */
    public int getPiloting(EntityMovementType moveType) {
        return getSkillModifiers().adjustPiloting(piloting[pilotPos]);
    }

    /**
     * @return a String showing the overall skills in the format gunnery/piloting
     */
    public String getSkillsAsString(boolean rpgSkills) {
        return getSkillsAsString(true, rpgSkills);
    }

    /**
     * @param showPiloting if false, only the gunnery skill is shown (used for ProtoMeks; may be ignored for other unit
     *                     types)
     *
     * @return a String showing the overall skills in the format gunnery/piloting
     */
    public String getSkillsAsString(boolean showPiloting, boolean rpgSkills) {
        if (showPiloting) {
            return CrewSkillSummaryUtil.getPilotSkillSummary(getGunnery(),
                  getGunneryL(),
                  getGunneryM(),
                  getGunneryB(),
                  getPiloting(),
                  rpgSkills);
        } else {
            return CrewSkillSummaryUtil.getGunnerySkillSummary(getGunnery(),
                  getGunneryL(),
                  getGunneryM(),
                  getGunneryB(),
                  rpgSkills);
        }
    }

    /**
     * @return a String showing the skills for a particular slot in the format gunnery/piloting
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public String getSkillsAsString(int pos, boolean rpgSkills) {
        return getSkillsAsString(pos, true, rpgSkills);
    }

    /**
     * @param showPiloting if false, only the gunnery skill is shown (used for ProtoMeks; may be ignored for other unit
     *                     types)
     *
     * @return a String showing the skills for a particular slot in the format gunnery/piloting
     */
    public String getSkillsAsString(int pos, boolean showPiloting, boolean rpgSkills) {
        if (showPiloting) {
            return CrewSkillSummaryUtil.getPilotSkillSummary(getGunnery(pos),
                  getGunneryL(pos),
                  getGunneryM(pos),
                  getGunneryB(pos),
                  getPiloting(pos),
                  rpgSkills);
        } else {
            return CrewSkillSummaryUtil.getGunnerySkillSummary(getGunnery(pos),
                  getGunneryL(pos),
                  getGunneryM(pos),
                  getGunneryB(pos),
                  rpgSkills);
        }
    }

    /**
     * Used to determine whether the death threshold has been passed. As the crew is not dead until each crew member
     * slot is dead, we return the lowest value.
     *
     * @return The damage level of the least damaged crew member.
     */
    public int getHits() {
        return Arrays.stream(hits).min().orElse(0);
    }

    /**
     * Uses the table on TO p206 to calculate the number of crew hits based on percentage of total casualties. Used for
     * ejection, boarding actions and such
     *
     * @return The number of crew hits
     */
    public int calculateHits() {
        if (currentSize == 0) {
            // 100% casualties
            return 6;
        }

        double percentage = 1 - ((double) currentSize / (double) size);
        if (percentage <= 0.05) {
            return 0;
        } else if (percentage <= 0.20) {
            return 1;
        } else if (percentage <= 0.35) {
            return 2;
        } else if (percentage <= 0.50) {
            return 3;
        } else if (percentage <= 0.65) {
            return 4;
        } else if (percentage <= 0.80) {
            return 5;
        } else {
            return 6;
        }
    }

    public int getHits(int pos) {
        return hits[pos];
    }

    public int getInitBonus() {
        return initBonus;
    }

    public int getCommandBonus() {
        return commandBonus;
    }

    /**
     * Accessor method to set the crew size.
     *
     * @param newSize The new size of this crew.
     */
    public void setSize(int newSize) {
        size = newSize;
    }

    /**
     * Accessor method to set the current crew size.
     *
     * @param newSize The new size of this crew.
     */
    public void setCurrentSize(int newSize) {
        currentSize = newSize;
    }

    public void setGunnery(int gunnery, int pos) {
        this.gunnery[pos] = gunnery;
    }

    public void setGunneryL(int gunnery, int pos) {
        gunneryL[pos] = gunnery;
    }

    public void setGunneryM(int gunnery, int pos) {
        gunneryM[pos] = gunnery;
    }

    public void setGunneryB(int gunnery, int pos) {
        gunneryB[pos] = gunnery;
    }

    /**
     * @author Illiani
     * @since 0.51.01
     */
    public void setHasNaturalAptitudeGunnery(boolean hasNaturalAptitudeGunnery, int pos) {
        getNaturalAptitudesGunnery()[pos] = hasNaturalAptitudeGunnery;
    }

    public void setArtillery(int artillery, int pos) {
        this.artillery[pos] = artillery;
    }

    /**
     * @author Illiani
     * @since 0.51.01
     */
    public void setHasNaturalAptitudeArtillery(boolean hasNaturalAptitudeArtillery, int pos) {
        getNaturalAptitudesArtillery()[pos] = hasNaturalAptitudeArtillery;
    }

    public void setPiloting(int piloting, int pos) {
        this.piloting[pos] = piloting;
    }

    /**
     * @author Illiani
     * @since 0.51.01
     */
    public void setHasNaturalAptitudePiloting(boolean hasNaturalAptitudePiloting, int pos) {
        getNaturalAptitudesPiloting()[pos] = hasNaturalAptitudePiloting;
    }

    public void setHits(int hits, int pos) {
        // Ejected pilots stop taking hits.
        if (!ejected && !missing[pos]) {
            this.hits[pos] = hits;
            if (hits >= DEATH) {
                setDead(true, pos);
            }
        }
    }

    public void setInitBonus(int bonus) {
        initBonus = bonus;
    }

    public void setCommandBonus(int bonus) {
        commandBonus = bonus;
    }

    /**
     * The crew is considered unconscious as a whole if none are active and at least one is not dead.
     *
     * @return Whether at least one crew member is alive but none are conscious.
     */
    public boolean isUnconscious() {
        return !isDead() && !isActive();
    }

    public boolean isUnconscious(int pos) {
        return unconscious[pos] && !dead[pos] && hits[pos] < DEATH;
    }

    public void setUnconscious(boolean unconscious) {
        for (int i = 0; i < getSlotCount(); i++) {
            setUnconscious(unconscious, i);
        }
    }

    public void setUnconscious(boolean unconscious, int pos) {
        this.unconscious[pos] = unconscious;
        if (getSlotCount() > 1) {
            activeStatusChanged();
        }
    }

    /**
     * The crew is considered dead as a whole if all members are dead.
     *
     * @return Whether all members of the crew are dead.
     */
    public boolean isDead() {
        for (int i = 0; i < this.getSlotCount(); i++) {
            if (!dead[i]) {
                return false;
            }
        }
        // A unit with no crew is not dead.
        return getSlotCount() >= 1;
    }

    public boolean isDead(int pos) {
        return dead[pos];
    }

    public void setDead(boolean dead) {
        if (!ejected) {
            for (int i = 0; i < getSlotCount(); i++) {
                setDead(dead, i);
            }
        }
    }

    public void setDead(boolean dead, int pos) {
        // Ejected pilots stop taking hits.
        if (!ejected && !missing[pos]) {
            this.dead[pos] = dead;
            if (dead) {
                hits[pos] = 6;
            }
            if (getSlotCount() > 1) {
                activeStatusChanged();
            }
        }
    }

    /**
     * @return Whether the unit was fielded without a crew member in the slot.
     */
    public boolean isMissing(int pos) {
        return missing[pos];
    }

    /**
     * Allows a unit with a multi-crew cockpit to fielded with less than a full crew. Does not apply to collective crew
     * (vehicles, infantry, large craft).
     */
    public void setMissing(boolean missing, int pos) {
        this.missing[pos] = missing;
        activeStatusChanged();
    }

    /**
     * Doomed status only applies to the crew as a whole.
     *
     * @return Whether the crew is scheduled to die at the end of the phase.
     */
    public boolean isDoomed() {
        return doomed;
    }

    /**
     * Doomed status only applies to the crew as a whole.
     *
     * @param doomed Whether the crew is scheduled to die at the end of the phase.
     */
    public void setDoomed(boolean doomed) {
        // Ejected pilots stop taking hits.
        if (!ejected) {
            this.doomed = doomed;
            if (doomed) {
                for (int i = 0; i < getSlotCount(); i++) {
                    hits[i] = 6;
                }
            }
        }
    }

    /**
     * The crew as a whole is considered active if any member is active.
     *
     * @return Whether the crew has at least one active member.
     */
    public boolean isActive() {
        for (int i = 0; i < getSlotCount(); i++) {
            if (isActive(i)) {
                return true;
            }
        }
        return false;
    }

    public boolean isActive(int pos) {
        return !unconscious[pos] && !dead[pos] && !missing[pos];
    }

    /**
     * The crew as a whole is considered ko this round if all active members are ko this round.
     *
     * @return true if all active members of the crew as knocked out this round
     */
    public boolean isKoThisRound() {
        for (int i = 0; i < getSlotCount(); i++) {
            if (isActive(i) && !koThisRound[i]) {
                return false;
            }
        }
        return true;
    }

    public boolean isKoThisRound(int pos) {
        return koThisRound[pos];
    }

    /**
     * Set ko value for all slots.
     *
     * @param koThisRound Whether the crew will go unconscious during this round.
     */
    public void setKoThisRound(boolean koThisRound) {
        Arrays.fill(this.koThisRound, koThisRound);
    }

    public void setKoThisRound(boolean koThisRound, int pos) {
        this.koThisRound[pos] = koThisRound;
    }

    public void setOptions(PilotOptions options) {
        this.options = options;
    }

    public PilotOptions getOptions() {
        return options;
    }

    public void clearOptions(String grpKey) {
        for (Enumeration<IOptionGroup> i = options.getGroups(); i.hasMoreElements(); ) {
            IOptionGroup group = i.nextElement();

            if (!group.getKey().equalsIgnoreCase(grpKey)) {
                continue;
            }

            for (Enumeration<IOption> j = group.getOptions(); j.hasMoreElements(); ) {
                IOption option = j.nextElement();

                if (option != null) {
                    option.clearValue();
                }
            }
        }

    }

    public int countOptions() {
        return options.count();
    }

    public int countOptions(String grpKey) {
        return options.count(grpKey);
    }

    /**
     * Returns the options of the given category that this pilot has
     */
    public Enumeration<IOption> getOptions(String grpKey) {
        for (Enumeration<IOptionGroup> i = options.getGroups(); i.hasMoreElements(); ) {
            IOptionGroup group = i.nextElement();

            if (group.getKey().equalsIgnoreCase(grpKey)) {
                return group.getOptions();
            }
        }

        // no pilot advantages -- return an empty Enumeration
        return new Vector<IOption>().elements();
    }

    /**
     * Returns a string of all the option "codes" for this pilot, for a given group, using sep as the separator
     */
    public String getOptionList(String sep, String grpKey) {
        return options.getOptionListString(sep, grpKey);
    }

    // Helper function to reverse getAdvantageList() above
    public static String parseAdvantageName(String s) {
        s = s.trim();
        int index = s.indexOf(" ");
        if (index == -1) {
            index = s.length();
        }
        return s.substring(0, index);
    }

    // Helper function to reverse getAdvantageList() above
    public static Object parseAdvantageValue(String s) {
        s = s.trim();
        int index = s.indexOf(" ");
        if (index == -1) {
            return Boolean.TRUE;
        }
        String t = s.substring(index + 1);
        Object result;
        try {
            result = Integer.valueOf(t);
        } catch (NumberFormatException e) {
            result = t;
        } // try-catch
        return result;
    }

    /**
     * Overall crew description, using the name of the first crew member in the case of multi-crew cockpits.
     */
    public String getDesc() {
        return getDesc(0);
    }

    public String getDesc(int pos) {
        if (isMissing(pos)) {
            return "[missing]";
        }
        String s = getName(pos);
        if (hits[pos] > 0) {
            s += " (" + hits[pos] + ((hits[pos] == 1) ? " hit" : " hits");
            if (isUnconscious(pos)) {
                s += " [ko]";
            } else if (isDead(pos)) {
                s += " [dead]";
            }
            s += ")";
        } else if (isUnconscious(pos)) {
            s += " [ko]";
        } else if (isDead(pos)) {
            s += " [dead]";
        }
        return s;
    }

    /**
     * Crew summary report used for victory phase.
     *
     * @param gunneryOnly Do not show the piloting skill
     */
    public Vector<Report> getDescVector(boolean gunneryOnly) {
        Vector<Report> vDesc = new Vector<>();
        Report r;

        for (int i = 0; i < getSlotCount(); i++) {
            if (missing[i]) {
                continue;
            }
            r = new Report();
            r.type = Report.PUBLIC;
            r.add(getName(i));
            if (getSlotCount() > 1) {
                r.add(" (" + crewType.getRoleName(i) + ")");
            }
            if (gunneryOnly) {
                r.messageId = 7050;
                r.add(getGunnery(i));
            } else {
                r.messageId = 7045;
                r.add(getGunnery(i));
                r.add(getPiloting(i));
            }

            if ((hits[i] > 0) || isUnconscious(i) || isDead(i)) {
                Report r2 = new Report();
                r2.type = Report.PUBLIC;
                if (hits[i] > 0) {
                    r2.messageId = 7055;
                    r2.add(hits[i]);
                    if (isUnconscious(i)) {
                        r2.messageId = 7060;
                        r2.choose(true);
                    } else if (isDead(i)) {
                        r2.messageId = 7060;
                        r2.choose(false);
                    }
                } else if (isUnconscious(i)) {
                    r2.messageId = 7065;
                    r2.choose(true);
                } else if (isDead(i)) {
                    r2.messageId = 7065;
                    r2.choose(false);
                }
                r.newlines = 0;
                vDesc.addElement(r);
                vDesc.addElement(r2);
            } else {
                vDesc.addElement(r);
            }
        }
        return vDesc;
    }

    /**
     * Returns whether this pilot has non-standard piloting or gunnery values
     */
    public boolean isCustom() {
        return (getGunnery() != 4) || (getPiloting() != 5);
    }

    public boolean hasEdgeRemaining() {
        return (getOptions().intOption(OptionsConstants.EDGE) > 0);
    }

    public void decreaseEdge() {
        IOption edgeOption = getOptions().getOption(OptionsConstants.EDGE);
        edgeOption.setValue((Integer) edgeOption.getValue() - 1);
    }

    /**
     * Determine if this pilot has abandoned her vehicle.
     *
     * @return <code>true</code> if the pilot has abandoned her vehicle,
     *       <code>false</code> if the pilot is still in the vehicle.
     */
    public boolean isEjected() {
        return ejected;
    }

    /**
     * Specify if this pilot has abandoned her vehicle.
     *
     * @param abandoned the <code>boolean</code> value to set.
     */
    public void setEjected(boolean abandoned) {
        ejected = abandoned;
    }

    /**
     * for sensor ops, so these might be easily expanded later for rpg
     */
    public int getSensorOps() {
        if (getPiloting() > -1) {
            return getPiloting();
        }
        return getGunnery();
    }

    private int getPilotingFatigueTurn() {
        // TO:AR p.166 fatigue
        int rating = tacOpsFatigueRating();
        int turn = 20;
        if (rating > 5) {
            turn = 10;
        } else if (rating > 3) {
            turn = 14;
        } else if (rating > 1) {
            turn = 17;
        }
        return turn + CamOpsFatigueTurnModifier();
    }

    public boolean isPilotingFatigued() {
        return fatigueTurnCount >= getPilotingFatigueTurn();
    }

    private int getGunneryFatigueTurn() {
        // TO:AR p.166 fatigue
        int rating = tacOpsFatigueRating();
        int turn = Integer.MAX_VALUE;
        if (rating > 5) {
            turn = 14;
        } else if (rating > 3) {
            turn = 17;
        } else if (rating > 1) {
            turn = 20;
        }
        return turn + CamOpsFatigueTurnModifier();
    }

    public boolean isGunneryFatigued() {
        return fatigueTurnCount >= getGunneryFatigueTurn();
    }

    /**
     * Returns the modifier for the TO:AR p.166 fatigue turn thresholds from CamOps p.219 fatigue points. For
     * multi-crewed Units, we average the fatigue modifier
     *
     * @return The fatigue modifier for the unit.
     */
    private int CamOpsFatigueTurnModifier() {
        int fatigueModifier = 0;

        for (int i = 0; i < getSlotCount(); i++) {
            fatigueModifier = Math.clamp((fatigue[i] - 1) / 4, 0, 4);
        }

        return -(fatigueModifier / getSlotCount());
    }

    /** Returns the rating used for TO:AR p.166 fatigue. */
    private int tacOpsFatigueRating() {
        if (crewType == CrewType.INFANTRY_CREW) {
            return Math.min(getGunnery(), getPiloting());
        } else {
            return getPiloting();
        }
    }

    /**
     * @return A description of the status of a single crew member
     */
    public String getStatusDesc(int pos) {
        if (isMissing(pos)) {
            return "Missing";
        }
        String s = "";
        if (getHits(pos) > 0) {
            s += hits[pos] + ((hits[pos] == 1) ? " hit" : " hits");
            if (isUnconscious(pos)) {
                s += " (KO)";
            } else if (isDead(pos)) {
                s += " (dead)";
            }
        }
        return s;
    }

    public void setExternalIdAsString(String i, int pos) {
        externalId[pos] = i;
    }

    public String getExternalIdAsString(int pos) {
        if (pos < externalId.length) {
            return externalId[pos];
        } else {
            return "-1";
        }
    }

    /**
     * Use the first assigned slot as a general id for the crew.
     *
     * @return The id of the first slot that is not set to "-1"
     */
    public String getExternalIdAsString() {
        for (int i = 0; i < getSlotCount(); i++) {
            if (externalId != null && !externalId[i].equals("-1")) {
                return externalId[i];
            }
        }
        return "-1";
    }

    public int getExternalId(int pos) {
        return Integer.parseInt(externalId[pos]);
    }

    public int getToughness(int pos) {
        return toughness[pos];
    }

    public void setToughness(int t, int pos) {
        toughness[pos] = t;
    }

    public int getCrewFatigue(int pos) {
        return fatigue[pos];
    }

    public void setCrewFatigue(int fatigue, int position) {
        this.fatigue[position] = fatigue;
    }

    public void incrementFatigueCount() {
        fatigueTurnCount++;
    }

    /**
     * Sets crew state fields back to defaults. Used by MekHQ to clear game state between scenarios.
     *
     * <p>Hits are cleared too: they are battle state (for example {@link #setDoomed(boolean)} sets every slot to 6),
     * and MekHQ re-applies each crew member's current injuries after calling this. Without the reset, hits from the
     * last battle would carry into the next one and keep the unit counted as damaged or crippled after the pilot has
     * healed (MegaMek/megamek#9719).</p>
     */
    public void resetGameState() {
        fatigueTurnCount = 0;
        doomed = false;
        ejected = false;
        swapConsoleRoles = false;
        getSkillModifiers().clear();
        for (int slot = 0; slot < crewType.getCrewSlots(); slot++) {
            hits[slot] = 0;
            unconscious[slot] = false;
            dead[slot] = false;
            missing[slot] = false;
            pendingConRolls[slot] = false;
            koThisRound[slot] = false;
            actedThisTurn[slot] = false;
        }
    }

    public Roll rollGunnerySkill(Game game, WeaponAttackAction action) {
        if (isUseNaturalAptitudeGunnery(game, action)) {
            return Compute.rollD6(3, 2);
        }

        return Compute.rollD6(2);
    }

    public Roll rollPilotingSkill() {
        return rollPilotingSkill(pilotPos);
    }

    /**
     * Rolls a piloting skill check for a specific crew member, such as when each crew member rolls for themselves
     * during ejection or a fall. Use {@link #rollPilotingSkill()} for rolls made by whoever is piloting.
     *
     * @param pos the crew slot making the roll
     *
     * @author Illiani
     * @since 0.51.01
     */
    public Roll rollPilotingSkill(int pos) {
        if (isUseNaturalAptitudePiloting(pos)) {
            return Compute.rollD6(3, 2);
        }

        return Compute.rollD6(2);
    }

    public int getCurrentPilotIndex() {
        return pilotPos;
    }

    public int getCurrentGunnerIndex() {
        return gunnerPos;
    }

    public int getBackupPilotPos() {
        return backupPilot;
    }

    public void setBackupPilotPos(int pos) {
        backupPilot = pos;
    }

    public int getBackupGunnerPos() {
        return backupGunner;
    }

    public void setBackupGunnerPos(int pos) {
        backupGunner = pos;
    }

    /**
     * Set the pilot slot. If a multi-crew cockpit uses the same crew member as both pilot and gunner (i.e. cockpit
     * command console), sets the gunner as well.
     *
     * @param pos The slot index to set as pilot.
     */
    public void setCurrentPilot(int pos) {
        pilotPos = pos;
        if (crewType.getPilotPos() == crewType.getGunnerPos()) {
            gunnerPos = pos;
        }
        actedThisTurn[pos] = true;
    }

    /**
     * Called when the active status of a crew slot changes in a unit with a multi-crew cockpit. If a pilot or gunner is
     * incapacitated, someone else must take over the duties. A pilot or gunner that wakes up will resume normal
     * duties.
     */
    private void activeStatusChanged() {
        // Cockpit command console can be swapped deliberately by the player and should
        // not be changed automatically unless the current pilot becomes inactive.
        if (crewType.equals(CrewType.COMMAND_CONSOLE) && isActive(getCurrentPilotIndex())) {
            return;
        }
        // Start by checking whether the default pilot is available. If not, check the
        // designated backup. If still not available, select the first active slot. If
        // none are active, it does not matter which slot is designated and the value is
        // not changed.
        if (isActive(crewType.getPilotPos())) {
            pilotPos = crewType.getPilotPos();
        } else if (isActive(backupPilot)) {
            pilotPos = backupPilot;
        } else {
            for (int i = 0; i < getSlotCount(); i++) {
                if (isActive(i)) {
                    pilotPos = i;
                    break;
                }
            }
        }
        if (isActive(crewType.getGunnerPos())) {
            gunnerPos = crewType.getGunnerPos();
        } else if (isActive(backupGunner)) {
            gunnerPos = backupGunner;
        } else {
            for (int i = 0; i < getSlotCount(); i++) {
                if (isActive(i)) {
                    gunnerPos = i;
                    break;
                }
            }
        }
    }

    /**
     * When assigning skills randomly, we want to make sure the skills are assigned to the most appropriate position in
     * crews where the pilot and gunner are separate. We're going to do it the simpler way and reassign the piloting and
     * gunnery skills individually, resulting in a more specialized crew.
     */
    public void sortRandomSkills() {
        if (crewType.getCrewSlots() < 2 || crewType.getPilotPos() == crewType.getGunnerPos()) {
            return;
        }
        int lowest = MAX_SKILL;
        int pos = -1;
        if (!missing[crewType.getPilotPos()]) {
            for (int i = 0; i < getSlotCount(); i++) {
                if (piloting[i] < lowest) {
                    lowest = piloting[i];
                    pos = i;
                }
            }
            if (pos >= 0) {
                piloting[pos] = piloting[crewType.getPilotPos()];
                piloting[crewType.getPilotPos()] = lowest;
            }
        }
        lowest = MAX_SKILL;
        pos = -1;
        if (!missing[crewType.getGunnerPos()]) {
            for (int i = 0; i < getSlotCount(); i++) {
                if (gunnery[i] < lowest) {
                    lowest = gunnery[i];
                    pos = i;
                }
            }
            if (pos >= 0) {
                gunnery[pos] = gunnery[crewType.getGunnerPos()];
                gunnery[crewType.getGunnerPos()] = lowest;
            }
        }
    }

    /**
     * Tripods and QuadVees get special benefits if the dedicated pilot is active.
     *
     * @return Whether a Mek has a separate pilot who is active.
     */
    public boolean hasDedicatedPilot() {
        return isActive(crewType.getPilotPos()) && crewType.getGunnerPos() != crewType.getPilotPos();
    }

    /**
     * Tripods and QuadVees get special benefits if the dedicated gunner is active.
     *
     * @return Whether a Mek has a separate gunner who is active.
     */
    public boolean hasDedicatedGunner() {
        return isActive(crewType.getGunnerPos()) && crewType.getGunnerPos() != crewType.getPilotPos();
    }

    /**
     * Super heavy tripods gain benefits from having a technical officer.
     *
     * @return Whether the tech officer is alive and conscious.
     */
    public boolean hasActiveTechOfficer() {
        return crewType.getTechPos() > 0 && isActive(crewType.getTechPos());
    }

    /**
     * Cockpit command console provides commander init bonus if both crew members are active (also requires advanced
     * fire control and heavy/assault unit, which is not checked here). Though the positions are named "pilot" and
     * "commander" they can switch positions in the end phase of any turn so we need to check whichever is not currently
     * acting as pilot.
     *
     * @return Whether the unit has a commander that is not also acting as pilot currently or in the previous turn.
     */
    public boolean hasActiveCommandConsole() {
        int commandPos = 1 - getCurrentPilotIndex();
        return crewType.equals(CrewType.COMMAND_CONSOLE) && isActive(commandPos) && !actedThisTurn[commandPos];
    }

    /**
     * Called after the initiative bonus for the round has been calculated.
     */
    public void resetActedFlag() {
        Arrays.fill(actedThisTurn, false);
        actedThisTurn[getCurrentPilotIndex()] = true;
        actedThisTurn[getCurrentGunnerIndex()] = true;
    }

    /**
     * @return Whether the crew members in a command console-equipped unit are scheduled to swap roles at the end of the
     *       turn.
     */
    public boolean getSwapConsoleRoles() {
        return swapConsoleRoles;
    }

    /**
     * Schedules or clears a scheduled swap of roles in a command console-equipped unit.
     *
     * @param swap true for crew slots in a command console to swap roles at the end of the turn, otherwise false
     */
    public void setSwapConsoleRoles(boolean swap) {
        swapConsoleRoles = swap;
    }

    /**
     * Checks whether a role swap is scheduled for a command-console equipped unit and (if the new pilot is active)
     * performs the swap. The swap flag is cleared regardless of whether a swap took place.
     *
     * @return True if a swap was performed, otherwise false.
     */
    public boolean doConsoleRoleSwap() {
        if (swapConsoleRoles && crewType.equals(CrewType.COMMAND_CONSOLE)) {
            int newPilotIndex = 1 - getCurrentPilotIndex();
            if (isActive(newPilotIndex)) {
                setCurrentPilot(newPilotIndex);
                swapConsoleRoles = false;
                return true;
            }
        }
        swapConsoleRoles = false;
        return false;
    }

    // region extraData
    public void setExtraData(Map<Integer, Map<String, String>> extraData) {
        this.extraData = extraData;
    }

    public void setExtraDataForCrewMember(int crewIndex, Map<String, String> dataMap) {
        if (this.extraData == null) {
            this.extraData = new HashMap<>();
        }

        this.extraData.put(crewIndex, dataMap);
    }

    public Map<Integer, Map<String, String>> getExtraData() {
        return extraData;
    }

    public Map<String, String> getExtraDataForCrewMember(int crewIndex) {
        if (this.extraData == null) {
            return null;
        } else {
            return extraData.get(crewIndex);
        }
    }

    public @Nullable String getExtraDataValue(int crewIndex, String key) {
        if (this.extraData == null) {
            return null;
        } else if (this.extraData.get(crewIndex) == null) {
            return null;
        } else {
            return extraData.get(crewIndex).get(key);
        }
    }

    public String writeExtraDataToXMLLine(int pos) {
        Map<String, String> dataRow = getExtraDataForCrewMember(pos);

        if (dataRow != null) {
            StringBuilder output = new StringBuilder();

            output.append("\" extraData=\"");

            boolean first = true;
            for (Map.Entry<String, String> row : dataRow.entrySet()) {
                if (!first) {
                    output.append("|");
                } else {
                    first = false;
                }
                output.append(row.getKey()).append("=").append(row.getValue());
            }

            return output.toString();
        } else {
            return null;
        }
    }
    // endregion extraData

    public boolean isCrewTypeNone() {
        return getCrewType() != null && getCrewType().equals(CrewType.NONE);
    }

    /**
     * Randomly determines whether a generated (non-campaign) crew member has a Natural Aptitude in a skill. The base
     * chance of 1 in {@link #NATURAL_APTITUDE_CHANCE} is improved by the crew's experience level, so better crews are
     * more likely to be naturally talented.
     *
     * @param skillLevel the crew's experience level
     *
     * @return {@code true} if the crew member should have a Natural Aptitude
     *
     * @author Illiani
     * @since 0.51.01
     */
    public static boolean rollNaturalAptitude(SkillLevel skillLevel) {
        int experienceLevel = skillLevel.getExperienceLevel();
        if (experienceLevel <= 0) {
            return false;
        }

        return Compute.randomInt(NATURAL_APTITUDE_CHANCE / experienceLevel) == 0;
    }

    /**
     * Determines whether the Natural Aptitude for general (non-artillery) weapon fire applies, taking into account
     * which gunnery skill the crew is currently using. Use this when no specific weapon is known.
     *
     * @return {@code true} if a general weapon attack should be rolled with Natural Aptitude
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isUseNaturalAptitudeGunnery() {
        return isUseNaturalAptitudeGunnery(null, (Mounted<?>) null);
    }

    /**
     * Determines whether the Natural Aptitude matching the skill used for this weapon attack applies.
     *
     * @param game               the current game
     * @param weaponAttackAction the attack being rolled
     *
     * @return {@code true} if the attack should be rolled with Natural Aptitude
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isUseNaturalAptitudeGunnery(Game game, WeaponAttackAction weaponAttackAction) {
        Entity attackingEntity = weaponAttackAction.getEntity(game);
        Mounted<?> weapon = (attackingEntity == null) ? null :
              attackingEntity.getEquipment(weaponAttackAction.getWeaponId());
        return isUseNaturalAptitudeGunnery(game, weapon);
    }

    /**
     * Determines whether the Natural Aptitude matching the skill used for this weapon applies. A crew on foot using
     * their Small Arms skill uses their Small Arms aptitude. Otherwise, artillery weapons use the Artillery aptitude
     * when the Artillery skill game option is enabled, mirroring the skill selection in
     * {@link megamek.common.actions.compute.ComputeToHit}.
     *
     * @param game   the current game; may only be {@code null} when {@code weapon} is also {@code null}
     * @param weapon the weapon being fired, or {@code null} if unknown (in which case Gunnery is assumed)
     *
     * @return {@code true} if the attack should be rolled with Natural Aptitude
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isUseNaturalAptitudeGunnery(@Nullable Game game, @Nullable Mounted<?> weapon) {
        if (usesSmallArms()) {
            return isHasNaturalAptitudeSmallArms(gunnerPos);
        }

        if (isUsingArtillerySkill(game, weapon)) {
            return isHasNaturalAptitudeArtillery();
        }

        return isHasNaturalAptitudeGunnery();
    }

    /**
     * @author Illiani
     * @since 0.51.01
     */
    protected static boolean isUsingArtillerySkill(@Nullable Game game, @Nullable Mounted<?> weapon) {
        return (weapon != null)
              && (weapon.getType() instanceof WeaponType weaponType)
              && weaponType.hasFlag(WeaponType.F_ARTILLERY)
              && (game != null)
              && game.getOptions().booleanOption(OptionsConstants.RPG_ARTILLERY_SKILL);
    }

    /**
     * Determines whether the current pilot's Natural Aptitude for the piloting skill currently in use applies.
     *
     * @return {@code true} if the roll should be made with Natural Aptitude
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isUseNaturalAptitudePiloting() {
        return isUseNaturalAptitudePiloting(pilotPos);
    }

    /**
     * Determines whether a specific crew member's Natural Aptitude for the piloting skill currently in use applies.
     *
     * @param pos the crew slot making the roll
     *
     * @return {@code true} if the roll should be made with Natural Aptitude
     *
     * @author Illiani
     * @since 0.51.01
     */
    public boolean isUseNaturalAptitudePiloting(int pos) {
        return isHasNaturalAptitudePiloting(pos);
    }
}
