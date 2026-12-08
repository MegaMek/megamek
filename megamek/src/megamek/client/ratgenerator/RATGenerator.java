/*
 * Copyright (C) 2016-2026 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ratgenerator;

import static megamek.utilities.ImageUtilities.addTintToImageIcon;

import java.awt.Color;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.*;
import java.util.Map.Entry;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.swing.ImageIcon;
import javax.xml.parsers.DocumentBuilder;

import jakarta.annotation.Nullable;
import megamek.client.ratgenerator.FactionRecord.TechCategory;
import megamek.client.ratgenerator.UnitTable.TableEntry;
import megamek.common.Configuration;
import megamek.common.enums.Faction;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.preference.PreferenceManager;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.UnitType;
import megamek.common.universe.Faction2;
import megamek.common.universe.Factions2;
import megamek.common.util.fileUtils.MegaMekFile;
import megamek.logging.MMLogger;
import megamek.utilities.xml.MMXMLUtility;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Generates a random assignment table (RAT) dynamically based on a variety of criteria, including faction, era, unit
 * type, weight class, equipment rating, faction subcommand, vehicle movement mode, and mission role.
 *
 * @author Neoancient
 */
public class RATGenerator {
    private final static MMLogger LOGGER = MMLogger.create(RATGenerator.class);

    private final HashMap<String, ModelRecord> models;
    private final HashMap<String, ChassisRecord> chassis;
    private final HashMap<String, FactionRecord> factions;
    /** Maps a retired/aliased faction code to the surviving canonical faction key; see {@link FactionRecord#getAliases()}. */
    private final HashMap<String, String> factionAliases;
    private final HashMap<Integer, HashMap<String, HashMap<String, AvailabilityRating>>> modelIndex;
    private final HashMap<Integer, HashMap<String, HashMap<String, AvailabilityRating>>> chassisIndex;

    private final TreeSet<Integer> eraSet;

    /** Feeds in units that declare their own availability in their unit file, rather than in the era files. */
    private final UnitFileAvailabilityLoader unitFileAvailabilityLoader;

    private static RATGenerator ratGenerator = null;
    private static boolean interrupted = false;
    private static boolean dispose = false;
    private Thread loader;
    private boolean initialized;
    private boolean initializing;

    private final ArrayList<ActionListener> listeners;

    /**
     * Minimum difference between actual percentage and desired percentage of Omni-units that will trigger re-balancing
     */
    private static final double MIN_OMNI_DIFFERENCE = 2.5;

    /**
     * Minimum difference between actual percentage and desired percentage of base-Clan units that will trigger
     * re-balancing
     */
    private static final double MIN_CLAN_DIFFERENCE = 2.5;
    /**
     * Minimum difference between actual percentage and desired percentage of Star League and advanced IS tech units
     * that will trigger re-balancing
     */
    private static final double MIN_SL_DIFFERENCE = 2.5;

    protected RATGenerator() {
        models = new HashMap<>();
        chassis = new HashMap<>();
        factions = new HashMap<>();
        factionAliases = new HashMap<>();
        modelIndex = new HashMap<>();
        chassisIndex = new HashMap<>();
        eraSet = new TreeSet<>();

        listeners = new ArrayList<>();

        // Shares the record store above rather than copying it, so reloadFromDir() stays valid
        unitFileAvailabilityLoader = new UnitFileAvailabilityLoader(models,
              chassis,
              factions,
              chassisIndex,
              modelIndex,
              eraSet);
    }

    public static RATGenerator getInstance() {
        if (ratGenerator == null) {
            ratGenerator = new RATGenerator();
        }

        if (!ratGenerator.initialized && !ratGenerator.initializing) {
            ratGenerator.initializing = true;
            interrupted = false;
            dispose = false;
            ratGenerator.loader = new Thread(() -> ratGenerator.initialize(Configuration.forceGeneratorDir()),
                  "RAT Generator unit populator");
            ratGenerator.loader.setPriority(Thread.NORM_PRIORITY - 1);
            ratGenerator.loader.start();
        }
        return ratGenerator;
    }

    public boolean isInitialized() {
        return initialized;
    }

    /**
     * Clears all data and loads from the given directory
     *
     * @param dir The directory to load from
     */
    public void reloadFromDir(File dir) {
        models.clear();
        chassis.clear();
        factions.clear();
        chassisIndex.clear();
        modelIndex.clear();
        eraSet.clear();
        // Stay marked as initializing for the duration of the reload, and set that before clearing initialized so the
        // two flags are never both clear. getInstance() starts a loader thread whenever it finds them both clear, and
        // one started partway through a reload runs its own initialize() as soon as this one releases the lock. That
        // second pass rebuilds every faction record but skips the era files, which are marked loaded by then, so the
        // reloaded era parameters are replaced by empty ones.
        initializing = true;
        initialized = false;
        initialize(dir);
    }

    public AvailabilityRating findChassisAvailabilityRecord(int era, String unit, String faction, int year) {
        FactionRecord factionRecord = getFaction(faction);
        if (factionRecord != null) {
            return findChassisAvailabilityRecord(era, unit, factionRecord, year);
        }

        if (chassisIndex.containsKey(era) && chassisIndex.get(era).containsKey(unit)) {
            AvailabilityRating availabilityRating = chassisIndex.get(era).get(unit).get("General");
            if (availabilityRating != null && year >= availabilityRating.getStartYear()) {
                return availabilityRating;
            }
        }

        return null;
    }

    /**
     * Return the availability rating for a given chassis. If the specific faction is not directly listed, the parents
     * of the provided faction are used as a lookup. If multiple parent factions are provided, all of them are
     * calculated and then averaged.
     *
     * @param era           year for era
     * @param unit          string with chassis name
     * @param factionRecord faction data
     * @param year          year to test
     *
     * @return chassis availability rating, relative to other chassis in a collection
     */
    public @Nullable AvailabilityRating findChassisAvailabilityRecord(int era, String unit, FactionRecord factionRecord,
          int year) {

        if (factionRecord == null) {
            return null;
        }

        AvailabilityRating retVal = null;
        if (chassisIndex.containsKey(era) && chassisIndex.get(era).containsKey(unit)) {
            Map<String, AvailabilityRating> unitAvailability = chassisIndex.get(era).get(unit);
            AvailabilityRating lineageAvailability = findLineageAvailability(unitAvailability, factionRecord, year);

            if (lineageAvailability != null) {
                retVal = lineageAvailability;
            } else if (factionRecord.getParentFactions().size() == 1) {
                retVal = findChassisAvailabilityRecord(era, unit, factionRecord.getParentFactions().getFirst(), year);
            } else if (!factionRecord.getParentFactions().isEmpty()) {
                ArrayList<AvailabilityRating> list = new ArrayList<>();
                for (String alt : factionRecord.getParentFactions()) {
                    AvailabilityRating availabilityRecord = findChassisAvailabilityRecord(era, unit, alt, year);
                    if (availabilityRecord != null) {
                        list.add(availabilityRecord);
                    }
                }
                retVal = mergeFactionAvailability(factionRecord.getKey(), list);

            } else {
                retVal = unitAvailability.get("General");
            }
        }

        if (retVal != null && year >= retVal.getStartYear()) {
            return retVal;
        }

        return null;
    }

    /**
     * Looks up the availability rating for a faction within a single unit's per-code availability map, trying the
     * faction's lineage codes - its own key plus any historical rename {@link FactionRecord#getAliases() aliases} - in
     * era-active-first order. For a faction without aliases this checks only its own key, so behavior is unchanged.
     *
     * @param unitAvailability the availability ratings for a single unit in a single era, keyed by faction code
     * @param factionRecord    the faction whose availability is sought
     * @param year             the game year, used to pick the era-active alias first
     *
     * @return the first matching {@link AvailabilityRating}, or {@code null} if no lineage code is listed
     */
    private @Nullable AvailabilityRating findLineageAvailability(Map<String, AvailabilityRating> unitAvailability,
          FactionRecord factionRecord, int year) {
        for (String lineageCode : factionRecord.getLineageCodesForYear(year)) {
            AvailabilityRating availabilityRating = unitAvailability.get(lineageCode);
            if (availabilityRating != null) {
                return availabilityRating;
            }
        }
        return null;
    }

    public @Nullable AvailabilityRating findModelAvailabilityRecord(int era, String unit, String faction) {
        FactionRecord factionRecord = getFaction(faction);
        if (factionRecord != null) {
            return findModelAvailabilityRecord(era, unit, factionRecord);
        }
        // Normalize the unit key to the canonical MekSummary name so name_changes aliases work.
        ModelRecord modelRecord = models.get(unit);
        if (modelRecord != null && !unit.equals(modelRecord.getKey())) {
            unit = modelRecord.getKey();
        }
        if (modelIndex.containsKey(era) && modelIndex.get(era).containsKey(unit)) {
            return modelIndex.get(era).get(unit).get("General");
        } else {
            return null;
        }
    }

    /**
     * Generate the availability rating for a specific model
     *
     * @param era           era designation
     * @param unit          string full chassis-model name
     * @param factionRecord faction data
     *
     * @return the availability value relative to other models of the same chassis
     */
    public @Nullable AvailabilityRating findModelAvailabilityRecord(int era, String unit,
          @Nullable FactionRecord factionRecord) {

        ModelRecord modelRecord = models.get(unit);
        if (modelRecord == null) {
            LOGGER.error("Trying to find record for unknown model {}", unit);
            return null;
        }
        // modelIndex is keyed by the canonical MekSummary name (ModelRecord.getKey()).
        // If the caller passed a name_changes alias, normalize to the canonical key
        // so the era/availability lookup below succeeds.
        if (!unit.equals(modelRecord.getKey())) {
            unit = modelRecord.getKey();
        }
        if ((factionRecord == null) || modelRecord.factionIsExcluded(factionRecord)) {
            return null;
        }

        if (modelIndex.containsKey(era) && modelIndex.get(era).containsKey(unit)) {
            // If the provided faction (or one of its lineage aliases) is directly specified, return its availability.
            // The era stands in for the year when resolving the era-active alias, since no specific year is supplied.
            AvailabilityRating lineageAvailability =
                  findLineageAvailability(modelIndex.get(era).get(unit), factionRecord, era);
            if (lineageAvailability != null) {
                return lineageAvailability;
            }

            // If the provided faction has a single parent, return its availability
            if (factionRecord.getParentFactions().size() == 1) {
                return findModelAvailabilityRecord(era, unit, factionRecord.getParentFactions().getFirst());
            } else if (!factionRecord.getParentFactions().isEmpty()) {
                // If neither the faction nor a direct parent is directly specified and multiple parent factions are
                // available, calculate an average between them
                ArrayList<AvailabilityRating> availabilityRatingList = new ArrayList<>();
                for (String curParent : factionRecord.getParentFactions()) {
                    AvailabilityRating availabilityRecord = findModelAvailabilityRecord(era, unit, curParent);
                    if (availabilityRecord != null) {
                        availabilityRatingList.add(availabilityRecord);
                    }
                }

                return mergeFactionAvailability(factionRecord.getKey(), availabilityRatingList);
            }

            // As a fallback, check for General availability
            return modelIndex.get(era).get(unit).get("General");
        }

        return null;
    }

    /**
     * Generate the availability rating for a specific model, honouring the year the model becomes available.
     * <p>
     * An availability code can name a year, as in {@code FS:5:3055}: the unit exists in the era but the faction does
     * not get it until that year. {@link #findChassisAvailabilityRecord(int, String, FactionRecord, int)} has always
     * applied that. The model lookup could not, because it had no year to apply, so a model's year was ignored and the
     * unit turned up from the start of the era instead. Use this overload anywhere a table is being generated.
     * </p>
     *
     * @param era           era designation
     * @param unit          string full chassis-model name
     * @param factionRecord faction data
     * @param year          the game year
     *
     * @return the availability rating, or {@code null} if the faction does not have this model yet in this year
     */
    public @Nullable AvailabilityRating findModelAvailabilityRecord(int era, String unit,
          @Nullable FactionRecord factionRecord, int year) {

        AvailabilityRating availabilityRating = findModelAvailabilityRecord(era, unit, factionRecord);

        return isAvailableYet(availabilityRating, year) ? availabilityRating : null;
    }

    /**
     * Generate the availability rating for a specific model, honouring the year the model becomes available.
     *
     * @param era     era designation
     * @param unit    string full chassis-model name
     * @param faction faction code
     * @param year    the game year
     *
     * @return the availability rating, or {@code null} if the faction does not have this model yet in this year
     */
    public @Nullable AvailabilityRating findModelAvailabilityRecord(int era, String unit, String faction, int year) {
        AvailabilityRating availabilityRating = findModelAvailabilityRecord(era, unit, faction);

        return isAvailableYet(availabilityRating, year) ? availabilityRating : null;
    }

    /**
     * @param availabilityRating the rating to test, which may be null
     * @param year               the game year
     *
     * @return {@code true} if the rating exists and its start year has arrived
     */
    private static boolean isAvailableYet(@Nullable AvailabilityRating availabilityRating, int year) {
        return (availabilityRating != null) && (year >= availabilityRating.getStartYear());
    }

    /**
     * Provides a list of availability ratings for a unit in a given era. Used in editing and reporting.
     *
     * @param era  The year of the record. This must be one of the years in the
     *             <code>eraSet</code>.
     * @param unit The lookup name of the unit to find records for.
     *
     * @return A <code>Collection</code> of all the availability ratings for the unit in the era, or null if there are
     *       no records for that era.
     */
    public @Nullable Collection<AvailabilityRating> getModelFactionRatings(int era, String unit) {
        if (modelIndex.containsKey(era) && modelIndex.get(era).containsKey(unit)) {
            return modelIndex.get(era).get(unit).values();
        }

        return null;
    }

    /**
     * Adds or changes an availability rating entry for a model.
     *
     * @param era                The year of the record to change
     * @param unitKey            The model key for the unit which is having its model record updated
     * @param availabilityRating The new <code>AvailabilityRating</code> for the unit in the era. This provides the
     *                           faction.
     */
    public void setModelFactionRating(int era, String unitKey, AvailabilityRating availabilityRating) {
        modelIndex.get(era).computeIfAbsent(unitKey, k -> new HashMap<>());
        modelIndex.get(era).get(unitKey).put(availabilityRating.getFactionCode(), availabilityRating);
        models.get(unitKey).getIncludedFactions().add(availabilityRating.getFactionCode());
    }

    /**
     * Removes the availability rating entry.
     *
     * @param era     The year of the record to remove.
     * @param unit    The model to remove the record for.
     * @param faction The faction to remove the record for.
     */
    public void removeModelFactionRating(int era, String unit, String faction) {
        if (modelIndex.containsKey(era) && modelIndex.get(era).containsKey(unit)) {
            modelIndex.get(era).get(unit).remove(faction);
        }

        for (int e : eraSet) {
            if (modelIndex.get(e).containsKey(unit) &&
                  modelIndex.get(e).get(unit).containsKey(faction)) {
                return;
            }
        }
        models.get(unit).getIncludedFactions().remove(faction);
    }

    /**
     * Provides a list of availability ratings for a chassis in a given era. Used in editing and reporting.
     *
     * @param era        The year of the record. This must be one of the years in the <code>eraSet</code>.
     * @param chassisKey The chassis name to find records for.
     *
     * @return A <code>Collection</code> of all the availability ratings for the chassis in the era, or null if there
     *       are no records for that era.
     */
    public @Nullable Collection<AvailabilityRating> getChassisFactionRatings(int era, String chassisKey) {
        if (chassisIndex.containsKey(era) && chassisIndex.get(era).containsKey(chassisKey)) {
            return chassisIndex.get(era).get(chassisKey).values();
        }

        return null;
    }

    /**
     * Adds or changes an availability rating entry for a chassis.
     *
     * @param era                The year of the record to change
     * @param unit               The name of the chassis for which to change the record
     * @param availabilityRating The new <code>AvailabilityRating</code> for the unit in the era. This provides the
     *                           faction.
     */
    public void setChassisFactionRating(int era, String unit, AvailabilityRating availabilityRating) {
        chassisIndex.get(era).computeIfAbsent(unit, k -> new HashMap<>());
        chassisIndex.get(era).get(unit).put(availabilityRating.getFactionCode(), availabilityRating);
        chassis.get(unit).getIncludedFactions().add(availabilityRating.getFactionCode());
    }

    /**
     * Removes the availability rating entry.
     *
     * @param era     The year of the record to remove.
     * @param unit    The chassis to remove the record for.
     * @param faction The faction to remove the record for.
     */
    public void removeChassisFactionRating(int era, String unit, String faction) {
        if (chassisIndex.containsKey(era) && chassisIndex.get(era).containsKey(unit)) {
            chassisIndex.get(era).get(unit).remove(faction);
        }

        for (int e : eraSet) {
            if (chassisIndex.get(e).containsKey(unit) &&
                  chassisIndex.get(e).get(unit).containsKey(faction)) {
                return;
            }
        }
        chassis.get(unit).getIncludedFactions().remove(faction);
    }

    public TreeSet<Integer> getEraSet() {
        return eraSet;
    }

    public Collection<ModelRecord> getModelList() {
        return models.values();
    }

    public ModelRecord getModelRecord(String key) {
        return models.get(key);
    }

    public Collection<ChassisRecord> getChassisList() {
        return chassis.values();
    }

    public ChassisRecord getChassisRecord(String key) {
        return chassis.get(key);
    }

    public Collection<FactionRecord> getFactionList() {
        return factions.values();
    }

    public FactionRecord getFaction(String key) {
        FactionRecord factionRecord = factions.get(key);
        if (factionRecord == null) {
            String canonicalKey = factionAliases.get(key);
            if (canonicalKey != null) {
                factionRecord = factions.get(canonicalKey);
            }
        }
        return factionRecord;
    }

    public void addFaction(FactionRecord rec) {
        factions.put(rec.getKey(), rec);
    }

    public void removeFaction(FactionRecord rec) {
        factions.remove(rec.getKey());
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public void removeFaction(String key) {
        factions.remove(key);
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public Collection<String> getFactionKeySet() {
        return factions.keySet();
    }

    public int eraForYear(final int year) {
        if (year < getEraSet().first()) {
            return getEraSet().first();
        } else {
            final Integer floor = getEraSet().floor(year);
            return (floor == null) ? year : floor;
        }
    }

    public boolean eraIsLoaded(int era) {
        return chassisIndex.containsKey(era);
    }

    /**
     * Used for a faction with multiple parent factions (e.g. FC == FS + LA) to find the average availability among the
     * parents. Based on average weight rather than av rating.
     *
     * @param faction The faction code to use for the new AvailabilityRecord
     * @param avList  A list of ratings from the various parent factions
     *
     * @return A new availability rating with the average value from the various factions.
     */
    public AvailabilityRating mergeFactionAvailability(String faction, List<AvailabilityRating> avList) {

        if (avList.isEmpty()) {
            return null;
        }

        double totalWeight = 0;
        int totalAdjustment = 0;

        for (AvailabilityRating availabilityRating : avList) {
            totalWeight += AvailabilityRating.calcWeight(availabilityRating.availability);
            totalAdjustment += availabilityRating.ratingAdjustment;
        }

        AvailabilityRating mergedRating = avList.getFirst().makeCopy(faction);

        mergedRating.availability = (int) (AvailabilityRating.calcAvRating(totalWeight / avList.size()));
        if (totalAdjustment != 0) {
            mergedRating.ratingAdjustment = totalAdjustment > 0 ? 1 : -1;
        }

        // Per-rating values are indexed against a faction's own equipment rating system, so they have to be resolved
        // again for the faction being merged for. Without this every lookup reads back 0 and the unit drops out.
        if (mergedRating.hasMultipleRatings()) {
            mergedRating.setRatingByNumericLevel(factions.get(faction));
        }

        return mergedRating;
    }

    /**
     * Given values for two years, interpolates or extrapolates value for another given year. If one of the two values
     * is null, it is treated as 0.
     *
     * @param av1   The first value.
     * @param av2   The second value.
     * @param year1 The year for the first value.
     * @param year2 The year for the second value.
     * @param now   The year for which to calculate a value.
     *
     * @return The value for the year in question. Returns null if av1 and av2 are both null.
     */
    private Double interpolate(Number av1, Number av2, int year1, int year2, int now) {
        if (av1 == null && av2 == null) {
            return null;
        }
        if (av1 == null) {
            av1 = 0.0;
        }
        if (av2 == null) {
            av2 = 0.0;
        }
        if (year1 == year2) {
            return av1.doubleValue();
        }
        return av1.doubleValue()
              + (av2.doubleValue() - av1.doubleValue()) * (now - year1) / (year2 - year1);
    }

    /**
     * Generate random selection table entries, given a range of parameters
     *
     * @param fRec           faction data for selecting units
     * @param unitType       type of unit (Mek, conventional infantry, etc.)
     * @param year           current game year
     * @param rating         equipment rating, typically A/B/C/D/F with A best and F worst
     * @param weightClasses  which weight classes to select, empty or null for all
     * @param networkMask    type of C3 system required, 0 for none
     * @param movementModes  which movement types to select, empty or null for all
     * @param roles          apply force generator roles when calculating random selection weights
     * @param roleStrictness how strictly to apply roles, 0 (none) or higher (more)
     * @param user           used with OmniMek and salvage balancing
     *
     * @return list of entries suitable for building a random generation table, may be empty
     */
    public List<UnitTable.TableEntry> generateTable(FactionRecord fRec,
          int unitType,
          int year,
          String rating,
          Collection<Integer> weightClasses,
          int networkMask,
          Collection<EntityMovementMode> movementModes,
          Collection<MissionRole> roles,
          int roleStrictness,
          FactionRecord user) {

        HashMap<ModelRecord, Double> unitWeights = new HashMap<>();

        loadYear(year);

        if (fRec == null) {
            fRec = new FactionRecord();
        }

        Integer currentEra = eraSet.floor(year);
        if (currentEra == null) {
            currentEra = eraSet.first();
        }
        Integer nextEra = null;
        if (!eraSet.contains(year)) {
            nextEra = eraSet.ceiling(year);
        }
        if (nextEra == null) {
            nextEra = currentEra;
        }

        /*
         * Adjustments for unit rating require knowing both how many ratings are available
         * to the faction and where the rating falls within the whole. If a faction does
         * not have designated rating levels, it inherits those of the parent faction;
         * if there are multiple parent factions the first match is used.
         * Some very minor or generic factions do not use rating adjustments, indicated by
         *  a rating level of -1. A faction that has one rating level is a special case that
         * always has the indicated rating within the parent faction's system.
         */

        int ratingLevel = -1;
        ArrayList<String> factionRatings = fRec.getRatingLevelSystem();
        int numRatingLevels = factionRatings.size();
        if (rating == null && fRec.getRatingLevels().size() == 1) {
            ratingLevel = factionRatings.indexOf(fRec.getRatingLevels().getFirst());
        }

        if (rating != null && numRatingLevels > 1) {
            ratingLevel = factionRatings.indexOf(rating);
        }

        // Iterate through all available chassis
        double chassisWeightTotal = 0.0;
        int chassisExcludedByZeroAvailability = 0;
        for (String chassisKey : chassisIndex.get(currentEra).keySet()) {
            ChassisRecord curChassis = chassis.get(chassisKey);
            if (curChassis == null) {
                LOGGER.error("Could not locate chassis {}", chassisKey);
                continue;
            }

            // Pre-production prototypes may show up one year before official introduction
            if (curChassis.introYear > year + 1) {
                continue;
            }

            // Handle ChassisRecords saved as "AERO" units as ASFs for now
            if (Arrays.asList(UnitType.AERO, UnitType.AEROSPACE_FIGHTER).contains(curChassis.getUnitType())) {
                curChassis.setUnitType(UnitType.AEROSPACE_FIGHTER);
            }

            // Only return VTOLs when specifically requesting the unit type
            if (curChassis.getUnitType() != unitType &&
                  !(unitType == UnitType.TANK
                        && curChassis.getUnitType() == UnitType.VTOL
                        && movementModes.contains(EntityMovementMode.VTOL))) {
                continue;
            }

            // Preliminary filtering by weight class. Most units that have a weight
            // class are the same for all models although a few outliers exist, so
            // just look for the first.
            if (weightClasses != null && !weightClasses.isEmpty()) {
                boolean validChassis = curChassis.
                      getModels().
                      stream().
                      mapToInt(ModelRecord::getWeightClass).
                      anyMatch(weightClasses::contains);
                if (!validChassis) {
                    continue;
                }
            }

            AvailabilityRating chassisAvRating = findChassisAvailabilityRecord(currentEra,
                  chassisKey, fRec, year);
            if (chassisAvRating == null) {
                continue;
            }

            // An availability of zero means the faction does not field this chassis, even when a parent faction
            // does (see docs/Customization/RAT and Force Generator Stuff/rat-generator.txt). It has to be honoured
            // before the interpolation below, which would otherwise pull the zero up towards a non-zero value in
            // the next era and put the chassis back in the table. The model loop applies the same rule in
            // ChassisRecord.totalModelWeight.
            if (chassisAvRating.getAvailability() <= 0) {
                chassisExcludedByZeroAvailability++;
                continue;
            }

            double chassisAdjRating;

            // If necessary, interpolate chassis availability between era values
            if (year != currentEra && year != nextEra) {
                AvailabilityRating chassisNextAvRating = findChassisAvailabilityRecord(nextEra,
                      chassisKey,
                      fRec,
                      nextEra);

                // Find the chassis availability at the start of the era, or at
                // intro date, including dynamic modifiers
                int interpolationStart = Math.clamp(curChassis.introYear, currentEra, year);
                chassisAdjRating = curChassis.calcAvailability(chassisAvRating,
                      ratingLevel,
                      numRatingLevels,
                      interpolationStart);


                double chassisNextAdj = 0.0;
                if (chassisNextAvRating != null) {
                    chassisNextAdj = curChassis.calcAvailability(chassisNextAvRating,
                          ratingLevel,
                          numRatingLevels,
                          nextEra);
                }

                if (chassisAdjRating != chassisNextAdj) {
                    chassisAdjRating = interpolate(
                          chassisAdjRating,
                          chassisNextAdj,
                          interpolationStart,
                          nextEra,
                          year);
                }

            } else {
                // Find the chassis availability taking into account +/- dynamic
                // modifiers and introduction year
                chassisAdjRating = curChassis.calcAvailability(chassisAvRating,
                      ratingLevel, numRatingLevels, year);
            }

            if (chassisAdjRating > 0) {

                // Apply basic filters to models before summing the total weight
                HashSet<ModelRecord> validModels = curChassis.getFilteredModels(year,
                      weightClasses, movementModes, networkMask);

                HashMap<String, Double> modelWeights = new HashMap<>();

                double totalWeight = curChassis.totalModelWeight(validModels,
                      currentEra,
                      year,
                      nextEra,
                      curChassis.isOmni() ? user : fRec,
                      roles,
                      roleStrictness,
                      ratingLevel,
                      numRatingLevels,
                      modelWeights);

                if (totalWeight > 0 && !modelWeights.isEmpty()) {
                    double chassisWeight = AvailabilityRating.calcWeight(chassisAdjRating);
                    boolean hasModels = false;
                    for (ModelRecord curModel : validModels) {
                        if (!modelWeights.containsKey(curModel.getKey())) {
                            continue;
                        }

                        // Overall availability is the odds of the chassis multiplied
                        // by the odds of the model. Note that the chassis weight total
                        // is factored later after all chassis are processed.
                        double curWeight = chassisWeight * modelWeights.get(curModel.getKey()) / totalWeight;

                        // Add the random selection weight for this specific model to the tracker
                        if (curWeight > 0) {
                            unitWeights.put(curModel, curWeight);
                            hasModels = true;
                        }
                    }

                    if (hasModels) {
                        chassisWeightTotal += chassisWeight;
                    }
                }

            }
        }

        if (chassisExcludedByZeroAvailability > 0) {
            LOGGER.debug("[ForceGen][Availability] {} chassis excluded for {} in era {}: availability of zero",
                  chassisExcludedByZeroAvailability, fRec.getKey(), currentEra);
        }

        if (unitWeights.isEmpty() || chassisWeightTotal == 0.0) {
            return new ArrayList<>();
        }

        // Factor chassis total into every weight
        for (ModelRecord curModel : unitWeights.keySet()) {
            unitWeights.merge(curModel, chassisWeightTotal, (a, b) -> 100.0 * a / b);
        }

        // Adjust random weights based on faction weight class proportions if multiple
        // weight classes are specified.
        // Do not re-balance conventional infantry, battle armor, VTOLs, large craft,
        // or other unit types. Also skip when generating tables for specific roles.
        if ((weightClasses != null &&
              weightClasses.size() > 1) &&
              (unitType == UnitType.MEK ||
                    unitType == UnitType.TANK ||
                    unitType == UnitType.AEROSPACE_FIGHTER) &&
              (roles == null || roles.isEmpty())) {

            // Get standard weight class distribution for faction
            ArrayList<Integer> weightClassDistribution = fRec.getWeightDistribution(currentEra,
                  unitType);

            if ((weightClassDistribution != null) && !weightClassDistribution.isEmpty()) {
                // Ultra-light and superheavy are too rare to warrant their own values and for
                // weight class distribution purposes are grouped with light and assault,
                // respectively.
                final int[] wcdIndex = { 0, 0, 1, 2, 3, 3 };
                // Find the totals of the weights for the generated table
                double totalTableWeight = unitWeights.values().stream()
                      .mapToDouble(Double::doubleValue)
                      .sum();
                // Find the sum of the weight distribution values for each weight
                // class being called for
                int totalWCDWeights = weightClasses.stream()
                      .filter(wc -> wcdIndex[wc] < weightClassDistribution.size())
                      .mapToInt(wc -> weightClassDistribution.get(wcdIndex[wc]))
                      .sum();

                if (totalWCDWeights > 0) {
                    // Group all the models of the generated table by weight class.
                    Function<ModelRecord, Integer> grouper = mr -> wcdIndex[mr.getWeightClass()];
                    Map<Integer, List<ModelRecord>> weightGroups = unitWeights.
                          keySet().
                          stream()
                          .collect(Collectors.groupingBy(grouper));

                    // Go through the weight class groups and adjust the table weights so the total
                    // of each group corresponds to the distribution for this faction.
                    for (int i : weightGroups.keySet()) {
                        double totalWeight = weightGroups.get(i).stream()
                              .mapToDouble(unitWeights::get)
                              .sum();
                        if (totalWeight > 0) {
                            double adj = totalTableWeight * weightClassDistribution.get(i) /
                                  (totalWeight * totalWCDWeights);
                            weightGroups.get(i).forEach(mr -> unitWeights.merge(mr, adj, (x, y) -> x * y));
                        }
                    }
                }
            }
        }

        // Adjust weights of the table entries for established
        // percentages of Omni-units, base Clan tech, and Star League/advanced tech.
        // Only do this for Omni-capable unit types, which also covers those which are
        // commonly fitted with Clan or Star League/advanced technology.
        // Do not re-balance conventional infantry, battle armor, large craft, or other
        // unit types. Also skip when generating tables for specific roles.
        if (ratingLevel >= 0 &&
              (unitType == UnitType.MEK ||
                    unitType == UnitType.AEROSPACE_FIGHTER ||
                    unitType == UnitType.TANK ||
                    unitType == UnitType.VTOL) &&
              ((roles == null) || roles.isEmpty())) {
            adjustForRating(fRec,
                  unitType,
                  year,
                  ratingLevel,
                  unitWeights,
                  clanSalvageWeight(fRec, getSalvageChance(fRec, year), unitWeights.values()),
                  currentEra,
                  nextEra);
        }

        // Salvage is not part of the table: it is rolled for after each unit is drawn (see getSalvageChance).
        // Re-calculate weights as necessary to keep the range of values between 0 and 1000.
        double adj = 1.0;
        DoubleSummaryStatistics stats = unitWeights.values()
              .stream()
              .mapToDouble(Double::doubleValue)
              .filter(d -> d > 0)
              .summaryStatistics();
        if ((stats.getMin() < 0.5) || (stats.getMax() > 1000)) {
            adj = 0.5 / stats.getMin();
            if (stats.getMax() * adj > 1000.0) {
                adj = 1000.0 / stats.getMax();
            }
        }

        List<TableEntry> retVal = new ArrayList<>();
        for (ModelRecord mRec : unitWeights.keySet()) {
            int wt = (int) (unitWeights.get(mRec) * adj + 0.5);
            if (wt > 0) {
                retVal.add(new TableEntry(wt, mRec.getMekSummary()));
            }
        }

        return retVal;
    }

    /**
     * The weight an Inner Sphere faction's Clan salvage would have if it sat in the table, as it did before salvage
     * was split out of the table (#9744). The Clan share balancing counts it as Clan tech, so splitting salvage out
     * leaves the balanced tables as they were.
     *
     * @param fRec          the faction the table is for
     * @param salvageChance the faction's salvage chance
     * @param unitWeights   the table's unit weights before balancing
     *
     * @return the Clan salvage weight; 0 for a Clan faction or one with no Clan salvage
     */
    static double clanSalvageWeight(FactionRecord fRec, SalvageChance salvageChance, Collection<Double> unitWeights) {
        if (fRec.isClan() || !salvageChance.hasSalvage()) {
            return 0.0;
        }
        double clanShare = 0.0;
        for (FactionRecord source : salvageChance.factionWeights().keySet()) {
            if (source.isClan()) {
                clanShare += salvageChance.shareOf(source);
            }
        }
        double tableWeight = 0.0;
        for (double weight : unitWeights) {
            tableWeight += weight;
        }
        return tableWeight * salvageChance.percent() / 100.0 * clanShare;
    }

    /**
     * Works out how likely a unit drawn for a faction is to be salvage, and whose salvage it is. The salvage sources
     * are interpolated between the eras either side of the year, as the unit weights are; the overall chance is the
     * one for the era the year falls in.
     *
     * @param fRec the faction the units are drawn for; {@code null} gives no salvage
     * @param year the game year
     *
     * @return the salvage chance; {@link SalvageChance#NONE} when the faction has no salvage data for the era
     */
    public SalvageChance getSalvageChance(@Nullable FactionRecord fRec, int year) {
        if (fRec == null) {
            return SalvageChance.NONE;
        }
        loadYear(year);
        Integer currentEra = eraSet.floor(year);
        if (currentEra == null) {
            currentEra = eraSet.first();
        }
        Integer nextEra = null;
        if (!eraSet.contains(year)) {
            nextEra = eraSet.ceiling(year);
        }
        if (nextEra == null) {
            nextEra = currentEra;
        }

        Integer pctSalvage = fRec.getPctSalvage(currentEra);
        if (pctSalvage == null) {
            return SalvageChance.NONE;
        }

        // If the year is directly on an era data point take it, otherwise interpolate between the current and next
        // era values. A source only in the next era fades in from zero.
        Map<String, Double> sourceWeights = new LinkedHashMap<>();
        for (Entry<String, Integer> entry : fRec.getSalvage(currentEra).entrySet()) {
            sourceWeights.put(entry.getKey(),
                  currentEra == year ?
                        entry.getValue().doubleValue() :
                        interpolate(entry.getValue(),
                              fRec.getSalvage(nextEra).get(entry.getKey()),
                              currentEra,
                              nextEra,
                              year));
        }
        if (!nextEra.equals(currentEra)) {
            for (Entry<String, Integer> entry : fRec.getSalvage(nextEra).entrySet()) {
                if (!sourceWeights.containsKey(entry.getKey())) {
                    sourceWeights.put(entry.getKey(), interpolate(0.0, entry.getValue(), currentEra, nextEra, year));
                }
            }
        }

        Map<FactionRecord, Double> factionWeights = new LinkedHashMap<>();
        for (Entry<String, Double> entry : sourceWeights.entrySet()) {
            FactionRecord salvageFaction = factions.get(entry.getKey());
            if (salvageFaction == null) {
                LOGGER.debug("Could not locate faction {} for {} salvage.", entry.getKey(), fRec.getKey());
            } else {
                factionWeights.merge(salvageFaction, entry.getValue(), Double::sum);
            }
        }
        return new SalvageChance(pctSalvage, factionWeights);
    }

    /**
     * Adjust weighted random selection value based on percentage values for Omni-units, Clan-tech units, and Star
     * League/advanced tech units from faction data. The {@code unitWeights} parameter is modified in place.
     *
     * @param fRec              faction used to generate units
     * @param unitType          type of unit being generated
     * @param year              current game year
     * @param rating            equipment rating based on available range, typically F (0)/D/C/B/A (4)
     * @param unitWeights       random frequency rates (entries for the table)
     * @param clanSalvageWeight the weight Clan salvage would have in the table, counted as Clan tech toward the
     *                          faction's Clan share; see {@link #clanSalvageWeight}
     * @param currentEra        current era
     * @param nextEra           next era
     */
    private void adjustForRating(FactionRecord fRec,
          int unitType,
          int year,
          int rating,
          Map<ModelRecord, Double> unitWeights,
          double clanSalvageWeight,
          Integer currentEra,
          Integer nextEra) {

        double totalWeight = 0.0;
        double totalOmniWeight = 0.0;
        double totalClanWeight = 0.0;
        double totalSLWeight = 0.0;
        double totalOtherWeight = 0.0;

        // Total the unit weight of all selected units, plus get totals
        // of all Omni-units, base Clan-tech units, and Star League/advanced
        // tech units
        for (Entry<ModelRecord, Double> entry : unitWeights.entrySet()) {
            totalWeight += entry.getValue();
            if (entry.getKey().isOmni()) {
                totalOmniWeight += entry.getValue();
            }
            if (entry.getKey().isSL()) {
                totalSLWeight += entry.getValue();
            } else if (!entry.getKey().isMixedOrClanTech()) {
                totalOtherWeight += entry.getValue();
            }
        }

        Double pctOmni = null;
        Double pctSL = null;
        Double pctClan = null;
        Double pctOther = null;

        // Get the desired percentages from faction data, and interpolate between
        // eras if needed.
        // Note that vehicles do not re-balance based on Omni/non-Omni ratios.
        if (unitType == UnitType.MEK) {
            pctOmni = interpolate(fRec.findPctTech(TechCategory.OMNI, currentEra, rating),
                  fRec.findPctTech(TechCategory.OMNI, nextEra, rating), currentEra, nextEra, year);
            pctClan = interpolate(fRec.findPctTech(TechCategory.CLAN, currentEra, rating),
                  fRec.findPctTech(TechCategory.CLAN, nextEra, rating), currentEra, nextEra, year);
            pctSL = interpolate(fRec.findPctTech(TechCategory.IS_ADVANCED, currentEra, rating),
                  fRec.findPctTech(TechCategory.IS_ADVANCED, nextEra, rating), currentEra, nextEra, year);
        }
        if (unitType == UnitType.AEROSPACE_FIGHTER) {
            pctOmni = interpolate(fRec.findPctTech(TechCategory.OMNI_AERO, currentEra, rating),
                  fRec.findPctTech(TechCategory.OMNI_AERO, nextEra, rating), currentEra, nextEra, year);
            pctClan = interpolate(fRec.findPctTech(TechCategory.CLAN_AERO, currentEra, rating),
                  fRec.findPctTech(TechCategory.CLAN_AERO, nextEra, rating), currentEra, nextEra, year);
            pctSL = interpolate(fRec.findPctTech(TechCategory.IS_ADVANCED_AERO, currentEra, rating),
                  fRec.findPctTech(TechCategory.IS_ADVANCED_AERO, nextEra, rating), currentEra, nextEra, year);
        }
        if (unitType == UnitType.TANK || unitType == UnitType.VTOL) {
            pctClan = interpolate(fRec.findPctTech(TechCategory.CLAN_VEE, currentEra, rating),
                  fRec.findPctTech(TechCategory.CLAN_VEE, nextEra, rating), currentEra, nextEra, year);
            pctSL = interpolate(fRec.findPctTech(TechCategory.IS_ADVANCED_VEE, currentEra, rating),
                  fRec.findPctTech(TechCategory.IS_ADVANCED_VEE, nextEra, rating), currentEra, nextEra, year);
        }

        // Omni percentage should never be higher than Clan percentage for
        // Clan factions, and never higher than Clan plus SL for IS factions.
        // This may lead to unexpected results.
        if (fRec.isClan()) {
            if (pctOmni != null && pctClan != null && pctOmni > pctClan) {
                LOGGER.warn("Clan faction {} Clan/SL/Omni rating has" +
                            " higher Omni ({}) than Clan ({}) value in era {}.",
                      fRec.getKey(), pctOmni, pctClan, currentEra);
            }
        } else {
            if (pctOmni != null && pctClan != null && pctSL != null && pctOmni > pctClan + pctSL) {
                LOGGER.warn("Non-Clan faction {} Clan/SL/Omni rating has" +
                            " higher Omni ({}) than Clan ({}) + SL ({}) value in era {}.",
                      fRec.getKey(), pctOmni, pctClan, pctSL, currentEra);
            }
        }

        // Adjust Omni-unit percentage by margin values from faction data
        if (pctOmni != null) {
            Double omniMargin = interpolate(fRec.getOmniMargin(currentEra), fRec.getOmniMargin(nextEra),
                  currentEra, nextEra, year);

            if (omniMargin != null && omniMargin > 0) {
                double pct = 100.0 * totalOmniWeight / totalWeight;
                if (pct < pctOmni - omniMargin) {
                    pctOmni -= omniMargin;
                } else if (pct > pctOmni + omniMargin) {
                    pctOmni += omniMargin;
                }
            }

        }

        double totalWeightPostMod = 0.0;
        // Only balance Meks and aerospace for Omni/non-Omni ratios
        if ((unitType == UnitType.MEK || unitType == UnitType.AEROSPACE_FIGHTER) && pctOmni != null) {

            // Get the difference between the ideal Omni level and the current one
            double omniPctDifference = pctOmni - (100.0 * totalOmniWeight / totalWeight);

            // If there are not enough or too many Omni-units based on the faction data,
            // re-balance all the weights to bring them back into line. If the faction
            // data specifies Omni-units but none are present, nothing can be done.
            if (Math.abs(omniPctDifference) > MIN_OMNI_DIFFERENCE && totalOmniWeight > 0.0 && pctOmni >= 0.0) {

                // Total weight of non-Omni units. Sign is deliberately inverted
                // so weights of non-Omni units are moved in opposite direction from
                // Omni units.
                double totalNonOmniWeight = totalOmniWeight - totalWeight;

                // Apply the weight modifications proportionally, using the unit weight relative
                // to the weight total of either Omni or non-Omni as appropriate
                double curWeight;
                totalClanWeight = 0.0;
                totalSLWeight = 0.0;
                totalOtherWeight = 0.0;
                double totalOmniWeightPostMod = 0.0;
                for (ModelRecord curModel : unitWeights.keySet()) {
                    curWeight = unitWeights.get(curModel);

                    if (curModel.isOmni()) {
                        if (pctOmni > 0.0) {
                            curWeight = curWeight + curWeight * omniPctDifference / totalOmniWeight;
                        } else {
                            curWeight = 0.0;
                        }
                    } else {
                        if (pctOmni < 100.0) {
                            curWeight = curWeight + curWeight * omniPctDifference / totalNonOmniWeight;
                        } else {
                            curWeight = 0.0;
                        }
                    }

                    unitWeights.put(curModel, curWeight);
                    totalWeightPostMod += curWeight;

                    // Re-calculate total weights of the various categories
                    if (curModel.isMixedOrClanTech()) {
                        totalClanWeight += curWeight;
                    } else if (curModel.isSL()) {
                        totalSLWeight += curWeight;
                    } else {
                        totalOtherWeight += curWeight;
                    }
                    if (curModel.isOmni()) {
                        totalOmniWeightPostMod += curWeight;
                    }

                }

                if (totalOmniWeightPostMod > 0.0) {
                    totalOmniWeight = totalOmniWeightPostMod;
                }

            }

            if (totalWeightPostMod > 0.0) {
                totalWeight = totalWeightPostMod;
            }

        }

        // Use margin values from the faction data to adjust for lack of precision
        // in post-FM:Updates era extrapolations of Clan and Star League ratios
        if (pctSL != null || pctClan != null) {
            pctOther = 100.0;
            if (pctSL != null) {
                pctOther -= pctSL;
            }

            if (pctClan != null) {
                pctOther -= pctClan;
            }
            Double techMargin = interpolate(fRec.getTechMargin(currentEra),
                  fRec.getTechMargin(nextEra), currentEra, nextEra, year);
            if (techMargin != null && techMargin > 0) {
                if (pctClan != null) {
                    double pct = 100.0 * totalClanWeight / totalWeight;
                    if (pct < pctClan - techMargin) {
                        pctClan -= techMargin;
                    } else if (pct > pctClan + techMargin) {
                        pctClan += techMargin;
                    }
                }

                if (pctSL != null) {
                    double pct = 100.0 * totalSLWeight / totalWeight;
                    if (pct < pctSL - techMargin) {
                        pctSL -= techMargin;
                    } else if (pct > pctSL + techMargin) {
                        pctSL += techMargin;
                    }
                }
            }

            Double upgradeMargin = interpolate(fRec.getUpgradeMargin(currentEra),
                  fRec.getUpgradeMargin(nextEra), currentEra, nextEra, year);
            if ((upgradeMargin != null) && (upgradeMargin > 0)) {
                double pct = 100.0 * (totalWeight - totalClanWeight - totalSLWeight) / totalWeight;
                if (pct < pctOther - upgradeMargin) {
                    pctOther -= upgradeMargin;
                } else if (pct > pctOther + upgradeMargin) {
                    pctOther += upgradeMargin;
                }

                // If Clan-tech, Star League tech, and Other are all adjusted, the
                // values probably don't add up to 100. This is acceptable unless
                // the upgradeMargin is less than techMargin. Then pctOther is more
                // certain, and we adjust the values of Clan-tech and Star League
                // tech to keep the value of Other equal to a percentage.

                if (techMargin != null) {
                    if (upgradeMargin <= techMargin) {
                        if (pctClan == null || pctClan == 0) {
                            pctSL = 100.0 - pctOther;
                        } else if (pctSL == null || pctSL == 0) {
                            pctClan = 100.0 - pctOther;
                        } else {
                            pctSL = (100.0 - pctOther) * pctSL / (pctSL + pctClan);
                            pctClan = 100.0 - pctOther - pctSL;
                        }
                    }
                }

            }
        }

        // Re-balance Star League/advanced IS tech designs against Clan and
        // low-tech units
        if (pctSL != null) {

            double slPctDifference = pctSL - (100.0 * totalSLWeight / totalWeight);
            if (Math.abs(slPctDifference) > MIN_SL_DIFFERENCE && totalSLWeight > 0.0) {

                // Total weight of non-Star League/advanced units. Sign is deliberately
                // inverted so weights of non-SL units are moved in opposite direction from
                // SL units.
                double totalNonSLWeight = totalSLWeight - totalWeight;

                // Apply the weight modifications proportionally, using the unit weight relative
                // to the weight total of either Clan or Other as appropriate
                double curWeight;
                totalClanWeight = 0.0;
                totalOtherWeight = 0.0;
                totalOmniWeight = 0.0;
                totalWeightPostMod = 0.0;
                double totalSLWeightPostMod = 0.0;
                for (ModelRecord curModel : unitWeights.keySet()) {
                    curWeight = unitWeights.get(curModel);

                    if (curModel.isSL()) {
                        if (pctSL > 0.0) {
                            curWeight = curWeight + curWeight * slPctDifference / totalSLWeight;
                        } else {
                            curWeight = 0.0;
                        }
                    } else {
                        if (pctSL < 100.0) {
                            curWeight = curWeight + curWeight * slPctDifference / totalNonSLWeight;
                        } else {
                            curWeight = 0.0;
                        }
                    }

                    unitWeights.put(curModel, curWeight);
                    totalWeightPostMod += curWeight;

                    // Re-calculate total weights of the various categories
                    if (curModel.isMixedOrClanTech()) {
                        totalClanWeight += curWeight;
                    } else if (curModel.isSL()) {
                        totalSLWeightPostMod += curWeight;
                    } else {
                        totalOtherWeight += curWeight;
                    }
                    if (curModel.isOmni()) {
                        totalOmniWeight += curWeight;
                    }

                }

                if (totalWeightPostMod > 0.0) {
                    totalWeight = totalWeightPostMod;
                }
                if (totalSLWeightPostMod > 0.0) {
                    totalSLWeight = totalSLWeightPostMod;
                }

            }

        }

        // Re-balance Clan designs against SL and low-tech units to match
        // faction data.
        if (pctClan != null) {

            double clanPctDifference = pctClan -
                  (100.0 * Math.min(totalWeight, totalClanWeight + clanSalvageWeight) /
                        totalWeight);

            if (Math.abs(clanPctDifference) > MIN_CLAN_DIFFERENCE && totalClanWeight > 0.0) {

                // Total weight of non-Clan units, including salvage if appropriate.
                // Sign is deliberately inverted so weights of non-Clan units are moved
                // in opposite direction from Clan units.
                double totalNonClanWeight = Math.min(totalWeight, totalClanWeight + clanSalvageWeight) - totalWeight;

                // Apply the weight modifications proportionally, using the unit weight relative
                // to the weight total of either Star League or Other as appropriate
                double curWeight;
                totalSLWeight = 0.0;
                totalOtherWeight = 0.0;
                totalOmniWeight = 0.0;
                totalWeightPostMod = 0.0;
                double totalClanWeightPostMod = 0.0;
                for (ModelRecord curModel : unitWeights.keySet()) {
                    curWeight = unitWeights.get(curModel);

                    if (curModel.isMixedOrClanTech()) {
                        if (pctClan > 0.0) {
                            curWeight = curWeight + curWeight * clanPctDifference / totalClanWeight;
                        } else {
                            curWeight = 0.0;
                        }
                    } else {
                        if (pctClan < 100.0) {
                            curWeight = curWeight + curWeight * clanPctDifference / totalNonClanWeight;
                        } else {
                            curWeight = 0.0;
                        }
                    }

                    unitWeights.put(curModel, curWeight);
                    totalWeightPostMod += curWeight;

                    // Re-calculate total weights of the various categories
                    if (curModel.isMixedOrClanTech()) {
                        totalClanWeightPostMod += curWeight;
                    } else if (curModel.isSL()) {
                        totalSLWeight += curWeight;
                    } else {
                        totalOtherWeight += curWeight;
                    }
                    if (curModel.isOmni()) {
                        totalOmniWeight += curWeight;
                    }

                }

                if (totalWeightPostMod > 0.0) {
                    totalWeight = totalWeightPostMod;
                }
                if (totalClanWeightPostMod > 0.0) {
                    totalClanWeight = totalClanWeightPostMod;
                }

            }

        }

        // If Clan and Star League/advanced IS percentages leave no allowance
        // for Other/low-tech then remove them using weight of 0.0

        if (pctSL != null && pctClan != null &&
              (pctOther == 0.0 || pctSL + pctClan >= 100.0)) {

            double pctOtherDifference = pctOther - 100.0 * totalOtherWeight / totalWeight;
            double totalAdvancedWeight = totalOtherWeight - totalWeight;

            double curWeight;
            totalOmniWeight = 0.0;
            totalClanWeight = 0.0;
            totalSLWeight = 0.0;
            totalOtherWeight = 0.0;
            totalWeightPostMod = 0.0;
            for (ModelRecord curModel : unitWeights.keySet()) {
                curWeight = unitWeights.get(curModel);

                if (!curModel.isSL() && !curModel.isMixedOrClanTech() && curWeight > 0.0) {
                    curWeight = 0.0;
                } else {
                    curWeight = curWeight + curWeight * pctOtherDifference / totalAdvancedWeight;
                }

                unitWeights.put(curModel, curWeight);
                totalWeightPostMod += curWeight;

                // Re-calculate total weights of the various categories
                if (curModel.isMixedOrClanTech()) {
                    totalClanWeight += curWeight;
                } else if (curModel.isSL()) {
                    totalSLWeight += curWeight;
                } else {
                    totalOtherWeight += curWeight;
                }
                if (curModel.isOmni()) {
                    totalOmniWeight += curWeight;
                }
            }

            if (totalWeightPostMod > 0.0) {
                totalWeight = totalWeightPostMod;
            }
        }

        // Check each of the weight totals against the faction specified percentages
        // and log any that are significantly different
        DecimalFormat pctFormatter = new DecimalFormat("#.##");
        if (pctOmni != null &&
              Math.abs(pctOmni - (100.0 * totalOmniWeight / totalWeight)) > MIN_OMNI_DIFFERENCE) {
            LOGGER.info("Faction {} {} Omni percentage ({}) differs significantly from" +
                        " faction C/SL/O data ({}) in year {}.",
                  fRec.getKey(),
                  UnitType.getTypeName(unitType),
                  pctFormatter.format(100.0 * totalOmniWeight / totalWeight),
                  pctOmni,
                  year);
        }
        if (pctSL != null &&
              Math.abs(pctSL - (100.0 * totalSLWeight / totalWeight)) > MIN_SL_DIFFERENCE) {
            LOGGER.info("Faction {} {} Star League/advanced IS percentage ({}) differs" +
                        " significantly from faction C/SL/O data ({}) in year {}.",
                  fRec.getKey(),
                  UnitType.getTypeName(unitType),
                  pctFormatter.format(100.0 * totalSLWeight / totalWeight),
                  pctSL,
                  year);
        }
        if (pctClan != null &&
              Math.abs(pctClan -
                    (100.0 * Math.min(totalWeight, totalClanWeight + clanSalvageWeight) / totalWeight)
              ) > MIN_CLAN_DIFFERENCE) {
            LOGGER.info("Faction {} {} Clan percentage ({}) differs significantly from" +
                        " faction C/SL/O data ({}) in year {}.",
                  fRec.getKey(),
                  UnitType.getTypeName(unitType),
                  pctFormatter.format(100.0 * Math.min(totalWeight, totalClanWeight + clanSalvageWeight) / totalWeight),
                  pctClan,
                  year);
        }

    }

    public void dispose() {
        interrupted = true;
        dispose = true;
        if (initialized) {
            ratGenerator = null;
        }
    }

    private synchronized void initialize(File dir) {
        // Give the MSC some time to initialize
        MekSummaryCache msc = MekSummaryCache.getInstance();
        long waitLimit = java.lang.System.currentTimeMillis() + 3000; /* 3 seconds */
        while (!interrupted && !msc.isInitialized() && waitLimit > java.lang.System.currentTimeMillis()) {
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                // Ignore
            }
        }

        if (!(dir.exists() && dir.isDirectory())) {
            LOGGER.error("{} is not a directory", dir);
        } else {
            loadFactions(dir);
            File[] files = dir.listFiles();

            if (files != null) {
                for (File file : files) {
                    if (file.getName().matches("\\d+\\.xml")) {
                        eraSet.add(Integer.parseInt(file.getName().replace(".xml", "")));
                    }
                }
            }
        }

        if (!interrupted) {
            // Load every era first, THEN mark initialized. Setting the flag before the loop let callers that poll
            // isInitialized() start iterating chassis/model/faction collections on another thread while this loop was
            // still adding to them, which threw ConcurrentModificationException.
            ratGenerator.getEraSet().forEach(e -> ratGenerator.loadEra(e, dir));
            ratGenerator.logDroneModels();
            ratGenerator.initialized = true;
            ratGenerator.notifyListenersOfInitialization();
        }

        if (dispose) {
            ratGenerator = null;
            dispose = false;
        }
    }

    /**
     * If the year is equal to one of the era marks, it loads that era. If it is between two, it loads eras on both
     * sides. Otherwise, just load the closest era.
     */
    public void loadYear(final int year) {
        if (getEraSet().isEmpty()) {
            return;
        } else if (getEraSet().contains(year)) {
            loadEra(year);
            return;
        }

        if (year > getEraSet().first()) {
            loadEra(getEraSet().floor(year));
        }

        if (year < getEraSet().last()) {
            loadEra(getEraSet().ceiling(year));
        }
    }

    private void loadFactions(File dir) {
        // As a temporary measure, the RAT Generator factions are populated from the new unified factions
        // list instead of using that directly.
        var yamlFactions = Factions2.getInstance();
        yamlFactions.getFactions().stream()
              .map(FactionRecord::new)
              .forEach(f -> factions.put(f.getKey(), f));
        // Since the unification of MHQ and RatGen factions, every faction can create a FactionRecord but not every
        // FactionRecord has enough data to produce units, so remove those
        factions.values().removeIf(fr -> fr.getRatingLevelSystem().isEmpty());
        registerFactionAliases();
    }

    /**
     * Registers each faction's historical code aliases (see {@link FactionRecord#getAliases()}) in a separate
     * alias-to-canonical map, so that availability tokens still written under a retired code (for example
     * {@code CEI:5} after Clan Goliath Scorpion absorbed the Escorpion Imperio into its {@code CGS} key) are recognized
     * at load and resolve to the surviving faction via {@link #getFaction(String)}. The aliases are kept out of the
     * {@code factions} map itself so that iterations over {@link #getFactionList()} and RAT export do not see the same
     * record under multiple keys. Runs after the real factions are indexed, so a real faction always wins over an alias
     * claiming the same code.
     */
    private void registerFactionAliases() {
        for (FactionRecord factionRecord : factions.values()) {
            for (String aliasCode : factionRecord.getAliases().values()) {
                if (factions.containsKey(aliasCode)) {
                    if (factions.get(aliasCode) != factionRecord) {
                        LOGGER.warn("[FactionAlias] Alias {} for faction {} collides with an existing faction; " +
                                    "keeping the existing faction.", aliasCode, factionRecord.getKey());
                    }
                    continue;
                }
                String previousKey = factionAliases.putIfAbsent(aliasCode, factionRecord.getKey());
                if (previousKey != null && !previousKey.equals(factionRecord.getKey())) {
                    LOGGER.warn("[FactionAlias] Alias {} is claimed by both {} and {}; keeping {}.",
                          aliasCode, previousKey, factionRecord.getKey(), previousKey);
                } else if (previousKey == null) {
                    LOGGER.debug("[FactionAlias] {} registered as an alias of {}", aliasCode, factionRecord.getKey());
                }
            }
        }
    }

    /**
     * @param era the era to load, which may be null if there isn't anything found
     */
    private void loadEra(final @Nullable Integer era) {
        if (era != null) {
            loadEra(era, Configuration.forceGeneratorDir());
        }
    }

    private synchronized void loadEra(int era, File dir) {
        if (eraIsLoaded(era)) {
            return;
        }
        chassisIndex.put(era, new HashMap<>());
        modelIndex.put(era, new HashMap<>());
        File file = new MegaMekFile(dir, era + ".xml").getFile();
        FileInputStream fis;
        try {
            fis = new FileInputStream(file);
        } catch (FileNotFoundException e) {
            LOGGER.error(e, "Unable to read RAT generator file for era {}", era);
            return;
        }
        while (!MekSummaryCache.getInstance().isInitialized()) {
            try {
                Thread.sleep(50);
            } catch (InterruptedException ignored) {

            }
        }

        Document xmlDoc;

        try {
            DocumentBuilder db = MMXMLUtility.newSafeDocumentBuilder();
            xmlDoc = db.parse(fis);
        } catch (Exception ex) {
            LOGGER.error(ex, "loadEra");
            return;
        }

        Element element = xmlDoc.getDocumentElement();
        NodeList nl = element.getChildNodes();

        element.normalize();

        for (int x = 0; x < nl.getLength(); x++) {
            Node mainNode = nl.item(x);
            if (mainNode.getNodeName().equalsIgnoreCase("factions")) {
                loadEraFactionParameters(mainNode, era, file);
            } else if (mainNode.getNodeName().equalsIgnoreCase("units")) {
                for (int i = 0; i < mainNode.getChildNodes().getLength(); i++) {
                    Node wn = mainNode.getChildNodes().item(i);
                    if (wn.getNodeName().equalsIgnoreCase("chassis")) {
                        parseChassisNode(era, wn);
                    }
                }
            }
        }

        unitFileAvailabilityLoader.loadEra(era);

        notifyListenersEraLoaded();
    }

    /**
     * Loads the per-era faction parameters - the Clan, Star League and Omni percentages, the tech margins, the salvage
     * table and the weight distributions - from the {@code <factions>} section of an era file.
     *
     * <p>Faction codes are resolved through {@link #getFaction(String)} rather than by a direct lookup, so a block
     * still written under a retired code loads into the faction that absorbed it. The availability tokens in the
     * {@code <units>} section have always resolved that way, but this section did not, so a faction whose code was
     * retired silently lost every parameter for the eras written under the old code and fell back on its parent
     * faction's tech mix. Clan Goliath Scorpion is the live case: its blocks from 3082 on are written as {@code CEI}
     * and then {@code SE}, both aliases of {@code CGS}.</p>
     *
     * <p>Two shipped era files name both the retired and the surviving code, so two blocks can resolve to the same
     * faction. They are merged in document order and the later block wins for each field it sets, which is harmless
     * while the overlapping values agree but would quietly discard data if they diverged. That case is logged rather
     * than resolved here, because the fix belongs in the data.</p>
     *
     * @param factionsNode the {@code <factions>} element of an era file
     * @param era          the era bucket being loaded
     * @param file         the era file being read, named in the log messages so a bad block can be found
     */
    private void loadEraFactionParameters(Node factionsNode, int era, File file) {
        Set<String> factionsAlreadyLoadedFromThisFile = new HashSet<>();
        NodeList factionNodes = factionsNode.getChildNodes();

        for (int index = 0; index < factionNodes.getLength(); index++) {
            Node factionNode = factionNodes.item(index);
            if (!factionNode.getNodeName().equalsIgnoreCase("faction")) {
                continue;
            }

            Node keyAttribute = factionNode.getAttributes().getNamedItem("key");
            if (keyAttribute == null) {
                LOGGER.error("Faction key not found in {}", file.getPath());
                continue;
            }

            String factionKey = keyAttribute.getTextContent();
            FactionRecord factionRecord = getFaction(factionKey);
            if (factionRecord == null) {
                LOGGER.error("Faction {} not found in {}", factionKey, file.getPath());
                continue;
            }

            String canonicalKey = factionRecord.getKey();
            if (!canonicalKey.equals(factionKey)) {
                LOGGER.debug("[FactionAlias] era {} parameters written as {} loaded into {}",
                      era, factionKey, canonicalKey);
            }

            if (!factionsAlreadyLoadedFromThisFile.add(canonicalKey)) {
                LOGGER.warn("[FactionAlias] {} in {} loads era {} parameters into {}, which an earlier block in the" +
                            " same file already filled; the values set here replace it. Merge the two blocks in the" +
                            " data to resolve this.", factionKey, file.getName(), era, canonicalKey);
            }

            factionRecord.loadEra(factionNode, era);
        }
    }

    /**
     * Logs how many models carry the drone role, and so are never generated unless drones are asked for. Without this
     * line a missing drone carrier in a generated force would leave nothing in the log to explain it.
     */
    private void logDroneModels() {
        StringJoiner droneModels = new StringJoiner(", ");
        int droneCount = 0;
        for (ModelRecord modelRecord : models.values()) {
            if (modelRecord.getRoles().contains(MissionRole.DRONE)) {
                droneCount++;
                droneModels.add(modelRecord.getKey());
            }
        }
        LOGGER.info("[ForceGen][Drones] {} model(s) carry the drone role and are only generated when drones are asked"
              + " for: {}", droneCount, droneModels);
    }

    /**
     * Creates model and chassis records for all units that don't already have entries. This should only be called after
     * all availability records are loaded, otherwise they will be overwritten. Used for editing.
     */
    public void initRemainingUnits() {
        for (MekSummary ms : MekSummaryCache.getInstance().getAllMeks()) {
            if (models.containsKey(ms.getName())) {
                continue;
            }

            ModelRecord mr = new ModelRecord(ms);

            models.put(mr.getKey(), mr);
            String chassisKey = mr.getChassisKey();

            if (chassis.containsKey(chassisKey)) {
                if (chassis.get(chassisKey).getIntroYear() == 0 ||
                      chassis.get(chassisKey).getIntroYear() > ms.getYear()) {
                    chassis.get(chassisKey).setIntroYear(ms.getYear());
                }
                chassis.get(chassisKey).addModel(mr);
            } else {
                ChassisRecord cr = new ChassisRecord(mr.getChassis());
                cr.setIntroYear(mr.getIntroYear());
                cr.setOmni(mr.isOmni());
                cr.setClan(mr.isClan());
                cr.setUnitType(mr.getUnitType());
                cr.addModel(mr);
                chassis.put(chassisKey, cr);
            }
        }
    }

    private void parseChassisNode(int era, Node wn) {
        boolean omni = false;
        String chassisName = wn.getAttributes().getNamedItem("name").getTextContent();
        String unitType = wn.getAttributes().getNamedItem("unitType").getTextContent();
        String chassisKey = chassisName + '[' + unitType + ']';
        if (wn.getAttributes().getNamedItem("omni") != null) {
            omni = true;
            if (wn.getAttributes().getNamedItem("omni").getTextContent().equalsIgnoreCase("IS")) {
                chassisKey += "ISOmni";
            } else {
                chassisKey += "ClanOmni";
            }
        }
        ChassisRecord cr = chassis.get(chassisKey);
        if (cr == null) {
            cr = new ChassisRecord(chassisName);
            cr.setOmni(omni);
            cr.setUnitType(unitType);
            cr.setClan(chassisKey.endsWith("ClanOmni"));
            chassis.put(chassisKey, cr);
        }

        for (int j = 0; j < wn.getChildNodes().getLength(); j++) {
            Node wn2 = wn.getChildNodes().item(j);
            if (wn2.getNodeName().equalsIgnoreCase("availability")) {
                chassisIndex.get(era).put(chassisKey, new HashMap<>());
                String[] codes = wn2.getTextContent().trim().split(",");
                // Create a separate availability rating for each provided faction
                for (String code : codes) {

                    AvailabilityRating ar = new AvailabilityRating(chassisKey, era, code);
                    FactionRecord chassisFaction = getFaction(ar.getFaction());
                    if (chassisFaction != null || code.startsWith("General")) {

                        // If it provides availability values based on equipment ratings,
                        // generate index values in addition to letter values
                        if (ar.hasMultipleRatings()) {
                            ar.setRatingByNumericLevel(chassisFaction);
                        }

                        cr.getIncludedFactions().add(ar.getFaction());
                        chassisIndex.get(era).get(chassisKey).put(ar.getFactionCode(), ar);

                    } else {
                        LOGGER.warn("{} not a valid faction code in year {}. See {}.",
                              ar.getFaction(),
                              ar.era,
                              ar.unitName);
                    }

                }
            } else if (wn2.getNodeName().equalsIgnoreCase("model")) {
                parseModelNode(era, cr, wn2);
            }
        }
    }

    private void parseModelNode(int era, ChassisRecord chassisRecord, Node node) {
        String modelKey = (chassisRecord.getChassis() + ' ' + node.getAttributes()
              .getNamedItem("name")
              .getTextContent()).trim();
        boolean newEntry = false;
        ModelRecord modelRecord = models.get(modelKey);
        if (modelRecord == null) {
            MekSummary mekSummary = MekSummaryCache.getInstance().getMek(modelKey);
            if (mekSummary != null) {
                // A name_changes alias resolves to a unit that may already have a record under its canonical name
                // (e.g. "Avanti Aerospace Airliner ACL-800" in a later era than "Comet Airliner ACL-800"). Reuse that
                // record: a second record with the same key would replace the first in the map, and a chassis
                // holding both would count the unit twice and list it twice at half weight each.
                modelRecord = models.get(mekSummary.getName());
                if (modelRecord == null) {
                    newEntry = true;
                    modelRecord = new ModelRecord(mekSummary);
                    modelRecord.setOmni(chassisRecord.isOmni());
                }
                // Store under both the RAT-XML key and the MekSummary's canonical name.
                // The canonical name is what ModelRecord.getKey() returns, so any caller
                // that does a lookup via getKey() (e.g., ChassisRecord.totalModelWeight)
                // needs that key in the map. Without this, name_changes aliases resolve
                // the cache lookup but the resulting ModelRecord is unreachable by its own key.
                models.put(modelKey, modelRecord);
                if (!modelKey.equals(modelRecord.getKey())) {
                    models.put(modelRecord.getKey(), modelRecord);
                }
            }

            if (modelRecord == null) {
                LOGGER.error("{} {} not found.",
                      chassisRecord.getChassis(),
                      node.getAttributes().getNamedItem("name").getTextContent());
                return;
            }
        }
        chassisRecord.addModel(modelRecord);
        if (node.getAttributes().getNamedItem("mechanized") != null) {
            modelRecord.setMechanizedBA(Boolean.parseBoolean(node.getAttributes()
                  .getNamedItem("mechanized")
                  .getTextContent()));
        }

        for (int k = 0; k < node.getChildNodes().getLength(); k++) {
            Node wn2 = node.getChildNodes().item(k);
            if (wn2.getNodeName().equalsIgnoreCase("roles") && newEntry) {
                modelRecord.addRoles(wn2.getTextContent().trim());
            } else if (wn2.getNodeName().equalsIgnoreCase("deployedWith") && newEntry) {
                modelRecord.setRequiredUnits(wn2.getTextContent().trim());
            } else if (wn2.getNodeName().equalsIgnoreCase("availability")) {
                modelIndex.get(era).put(modelRecord.getKey(), new HashMap<>());
                String[] codes = wn2.getTextContent().trim().split(",");
                // Create a separate availability rating for each provided faction
                for (String code : codes) {

                    AvailabilityRating ar = new AvailabilityRating(modelRecord.getKey(), era, code);
                    FactionRecord modelFaction = getFaction(ar.getFaction());
                    if (modelFaction != null || code.startsWith("General")) {
                        // If it provides availability values based on equipment ratings,
                        // generate index values in addition to letter values
                        if (ar.hasMultipleRatings()) {
                            ar.setRatingByNumericLevel(modelFaction);
                        }

                        modelRecord.getIncludedFactions().add(ar.getFaction());
                        modelIndex.get(era).get(modelRecord.getKey()).put(ar.getFactionCode(), ar);

                    } else {
                        LOGGER.warn("{} not a valid faction code in year {}. See model {}.",
                              ar.getFaction(),
                              ar.era,
                              ar.unitName);
                    }

                }
            }
        }
    }

    public synchronized void registerListener(ActionListener l) {
        listeners.add(l);
    }

    public synchronized void removeListener(ActionListener l) {
        listeners.remove(l);
    }

    /**
     * Notifies all the listeners that initialization is finished
     */
    public void notifyListenersOfInitialization() {
        if (initialized) {
            // Possibility of adding a new listener during notification.
            for (ActionListener l : new ArrayList<>(listeners)) {
                l.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "ratGenInitialized"));
            }
        }
    }

    /**
     * Notifies all the listeners that era is loaded
     */
    public void notifyListenersEraLoaded() {
        if (initialized) {
            for (ActionListener l : listeners) {
                l.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "ratGenEraLoaded"));
            }
        }
    }

    public void exportRATGen(File dir) {
        PrintWriter pw;

        FactionRecord[] factionRecs = factions.values().toArray(new FactionRecord[0]);
        for (FactionRecord fRec : factionRecs) {
            try {
                fRec.saveIfChanged();
            } catch (Exception ex) {
                LOGGER.error(ex, "exportRATGen");
                return;
            }
        }

        ChassisRecord[] chassisRecs = chassis.values().toArray(new ChassisRecord[0]);
        Arrays.sort(chassisRecs, Comparator.comparing(AbstractUnitRecord::getKey));
        ArrayList<String> avFields = new ArrayList<>();

        final List<Integer> ERAS = new ArrayList<>(eraSet);

        for (int i = 0; i < ERAS.size(); i++) {
            int era = ERAS.get(i);
            int nextEra = (i < ERAS.size() - 1) ? ERAS.get(i + 1) : Integer.MAX_VALUE;
            try {
                File file = new File(dir + "/" + era + ".xml");
                pw = new PrintWriter(file, StandardCharsets.UTF_8);
                pw.println("<?xml version='1.0' encoding='UTF-8'?>");
                pw.println("<!-- Era " + era + "-->");
                pw.println("<ratgen>");
                pw.println("<factions>");
                for (FactionRecord fRec : factionRecs) {
                    if (fRec.isInEra(era)) {
                        fRec.writeToXml(pw, era);
                    }
                }
                pw.println("</factions>");
                pw.println("<units>");
                for (ChassisRecord cr : chassisRecs) {
                    if (cr.getIntroYear() < nextEra && chassisIndex.get(era).containsKey(cr.getKey())) {
                        avFields.clear();
                        for (AvailabilityRating av : chassisIndex.get(era).get(cr.getKey()).values()) {
                            if (shouldExportAv(av, era)) {
                                avFields.add(av.toString());
                            }
                        }

                        if (!avFields.isEmpty()) {
                            String omni = "";
                            if (cr.isOmni() && !cr.getModels().isEmpty()) {
                                omni = cr.getModels().iterator().next().isClan()
                                      ? "' omni='Clan"
                                      : "' omni='IS";
                            }
                            pw.println("\t<chassis name='" + cr.getChassis().replace("'", "&apos;")
                                  + "' unitType='" + UnitType.getTypeName(cr.getUnitType())
                                  + omni + "'>");
                            pw.print("\t\t<availability>");
                            for (Iterator<String> iter = avFields.iterator(); iter.hasNext(); ) {
                                pw.print(iter.next());
                                if (iter.hasNext()) {
                                    pw.print(",");
                                }
                            }
                            pw.println("</availability>");

                            for (ModelRecord mr : cr.getSortedModels()) {
                                if ((cr.getIntroYear() < nextEra)
                                      && modelIndex.get(era).containsKey(mr.getKey())) {
                                    avFields.clear();
                                    for (AvailabilityRating av : modelIndex.get(era).get(mr.getKey()).values()) {
                                        if (shouldExportAv(av, era)) {
                                            avFields.add(av.toString());
                                        }
                                    }

                                    for (String fKey : mr.getExcludedFactions()) {
                                        avFields.add(fKey + ":0");
                                    }

                                    if (!avFields.isEmpty()) {
                                        pw.print("\t\t<model name='" + mr.getModel().replace("'", "&apos;"));
                                        if (mr.getUnitType() == UnitType.BATTLE_ARMOR) {
                                            pw.print("' mechanized='" + mr.canDoMechanizedBA());
                                        }
                                        pw.println("'>");
                                        if (!mr.getRoles().isEmpty()) {
                                            String str = mr.getRoles().stream().map(Object::toString)
                                                  .collect(Collectors.joining(","));
                                            if (!str.isBlank()) {
                                                pw.println("\t\t\t<roles>" + str + "</roles>");
                                            }
                                        }

                                        if (!mr.getDeployedWith().isEmpty() || !mr.getRequiredUnits().isEmpty()) {
                                            pw.print("\t\t\t<deployedWith>");
                                            StringJoiner sj = new StringJoiner(",");
                                            mr.getDeployedWith().forEach(sj::add);
                                            mr.getRequiredUnits().forEach(s -> sj.add("req:" + s));
                                            pw.print(sj);
                                            pw.println("</deployedWith>");
                                        }
                                        pw.print("\t\t\t<availability>");
                                        for (Iterator<String> iter = avFields.iterator(); iter.hasNext(); ) {
                                            pw.print(iter.next());
                                            if (iter.hasNext()) {
                                                pw.print(",");
                                            }
                                        }
                                        pw.println("</availability>");
                                        pw.println("\t\t</model>");
                                    }
                                }
                            }
                            pw.println("\t</chassis>");
                        }
                    }
                }
                pw.println("</units>");
                pw.println("</ratgen>");
                pw.close();
            } catch (Exception ex) {
                LOGGER.error(ex, "exportRARGen");
            }
        }
    }

    private boolean shouldExportAv(AvailabilityRating av, int era) {
        final FactionRecord fRec = factions.get(av.getFaction());
        return (fRec == null) || fRec.isInEra(era);
    }

    /** The directory holding the faction icons named by each faction's {@link Faction2#getIcon(int) icon}. */
    public static final String FACTION_LOGO_DIRECTORY = "data/images/universe/factions/";
    private static final String FACTION_LOGO_FILE_TYPE = ".png";

    /**
     * Returns the logo ImageIcon for a specific faction and game year.
     *
     * <p>The logo file is resolved by {@link #getFactionLogoFile(int, String)} and tinted with
     * {@code tintColor}.</p>
     *
     * @param gameYear    the year in the game context, potentially affecting logo selection for some factions
     * @param factionCode the code identifying the faction (e.g., "FS" for Federated Suns)
     * @param tintColor   the color the logo is tinted with
     *
     * @return an {@link ImageIcon} for the specified faction, or {@code null} if the logo file does not exist
     */
    public static @Nullable ImageIcon getFactionLogo(int gameYear, String factionCode, Color tintColor) {
        File file = getFactionLogoFile(gameYear, factionCode);
        if (file.isFile()) {
            ImageIcon icon = new ImageIcon(file.getPath());
            icon = addTintToImageIcon(icon.getImage(), tintColor);
            return icon;
        } else {
            return null;
        }
    }

    /**
     * Returns the file holding a faction's logo for the given year. A logo in the user directory takes precedence over
     * the installed one, so custom factions in the user directory can bring their own icons and installed icons can be
     * replaced. When the faction's dedicated logo is found in neither place, the generic logo of
     * {@link #getGenericFactionLogoFile(String)} is used.
     *
     * @param gameYear    the year in the game context, potentially affecting logo selection for some factions
     * @param factionCode the code identifying the faction (e.g., "FS" for Federated Suns)
     *
     * @return the faction's logo file; it does not exist if neither the dedicated nor the generic logo was found
     */
    public static File getFactionLogoFile(int gameYear, String factionCode) {
        String canonicalAddress = getCanonicalFactionLogoAddress(gameYear, factionCode);
        if (canonicalAddress != null) {
            File file = findFactionLogoFile(canonicalAddress);
            if (file != null) {
                return file;
            }
            LOGGER.warn("Could not find the faction icon {} of {}, using the generic logo", canonicalAddress,
                  factionCode);
        }
        return getGenericFactionLogoFile(factionCode);
    }

    /**
     * Returns the file holding the generic logo used for factions without a dedicated one: the generic Clan logo for
     * Clan factions, or the mercenary logo otherwise. A logo in the user directory takes precedence over the installed
     * one.
     *
     * @param factionCode the code identifying the faction (e.g., "FS" for Federated Suns)
     *
     * @return the generic logo file; it does not exist if the logo was found in neither place
     */
    public static File getGenericFactionLogoFile(String factionCode) {
        String genericAddress = getGenericFactionLogoAddress(factionCode);
        File file = findFactionLogoFile(genericAddress);
        return (file == null) ? new File(genericAddress) : file;
    }

    /**
     * @return the logo file at the given relative address in the user directory if it exists there, else the
     *       installed one if that exists, else {@code null}
     */
    private static @Nullable File findFactionLogoFile(String address) {
        String userDir = PreferenceManager.getClientPreferences().getUserDir();
        if ((userDir != null) && !userDir.isBlank()) {
            File userFile = new File(userDir, address);
            if (userFile.isFile()) {
                return userFile;
            }
        }
        File file = new File(address);
        return file.isFile() ? file : null;
    }

    /**
     * Resolves the file path for a faction's logo, accounting for historical changes in faction logos over time.
     *
     * <p>Factions without a dedicated logo fall back to a generic Clan logo for Clan factions, or the mercenary
     * logo otherwise.</p>
     *
     * @param gameYear    the year in the game context, potentially affecting logo selection for some factions
     * @param factionCode the code identifying the faction (e.g., "FS" for Federated Suns)
     *
     * @return the relative path to the faction's logo PNG
     */
    public static String getFactionLogoAddress(int gameYear, String factionCode) {
        String canonicalAddress = getCanonicalFactionLogoAddress(gameYear, factionCode);
        return (canonicalAddress == null) ? getGenericFactionLogoAddress(factionCode) : canonicalAddress;
    }

    private static String getGenericFactionLogoAddress(String factionCode) {
        boolean isClan = Factions2.getInstance().getFaction(factionCode)
                               .map(Faction2::isClan)
                               .orElseGet(() -> Faction.fromAbbr(factionCode).isClan());
        String key = isClan ? "logo_clan_generic" : "logo_mercenaries";
        return FACTION_LOGO_DIRECTORY + key + FACTION_LOGO_FILE_TYPE;
    }

    /**
     * Returns the path to a faction's dedicated logo, or {@code null} if the faction has none. Callers can use this
     * to distinguish a dedicated logo from the generic fallback used by {@link #getFactionLogoAddress(int, String)}.
     *
     * <p>The logo is the faction's {@link Faction2#getIcon(int) icon} for the given year, as set in its YAML file.
     * A command without an icon of its own inherits the icon of its parent, found by dropping the last part of its
     * key (e.g. {@code CC.SIL.1st} inherits from {@code CC.SIL}, which in turn inherits from {@code CC}). This also
     * applies to a command that has no faction data of its own, such as one only known to the RAT generator.</p>
     *
     * @param gameYear    the year in the game context, potentially affecting logo selection for some factions
     * @param factionCode the code identifying the faction (e.g., "FS" for Federated Suns)
     *
     * @return the relative path to the faction's dedicated logo PNG, or {@code null} if the faction has no icon
     */
    public static @Nullable String getCanonicalFactionLogoAddress(int gameYear, String factionCode) {
        String currentCode = factionCode;
        while (currentCode != null) {
            Optional<Faction2> faction = Factions2.getInstance().getFaction(currentCode);
            if (faction.isPresent()) {
                String icon = faction.get().getIcon(gameYear);
                if ((icon != null) && !icon.isBlank()) {
                    return FACTION_LOGO_DIRECTORY + icon;
                }
                // An alias resolves to its canonical faction, whose key gives the parent
                currentCode = faction.get().getKey();
            }
            currentCode = getParentFactionCode(currentCode);
        }
        return null;
    }

    /**
     * @return the code of the faction or command one level up (e.g. {@code CC.SIL} for {@code CC.SIL.1st}), or
     *       {@code null} for a top-level faction
     */
    private static @Nullable String getParentFactionCode(String factionCode) {
        int parentSeparator = factionCode.lastIndexOf('.');
        return (parentSeparator > 0) ? factionCode.substring(0, parentSeparator) : null;
    }
}
