/*
 * Copyright (C) 2005 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2008-2025 The MegaMek Team. All Rights Reserved.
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

package megamek.common.planetaryConditions;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.annotation.Nullable;
import megamek.common.Messages;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.compute.Compute;
import megamek.common.enums.BuildingType;
import megamek.common.game.Game;
import megamek.common.options.OptionsConstants;
import megamek.common.units.*;


/**
 * This class will hold all the information on planetary conditions and a variety of helper functions for those
 * conditions
 */
@JsonDeserialize(using = PlanetaryConditionsDeserializer.class)
public class PlanetaryConditions implements Serializable {

    @Serial
    private static final long serialVersionUID = 6838624193286089781L;

    // set up the specific conditions
    private BlowingSand blowingSand = BlowingSand.BLOWING_SAND_NONE;
    private BlowingSand sandStorm = BlowingSand.BLOWING_SAND_NONE;
    private EMI emi = EMI.EMI_NONE;
    private boolean runOnce = false;
    private Light light = Light.DAY;
    private Weather weather = Weather.CLEAR;
    private Weather oldWeather = Weather.CLEAR;
    private Wind wind = Wind.CALM;
    private Wind windMin = Wind.CALM;
    private Wind windMax = Wind.TORNADO_F4;
    private WindDirection windDirection = WindDirection.RANDOM;
    private boolean shiftWindDirection = false;
    private boolean shiftWindStrength = false;
    private boolean isSleeting = false;
    private Atmosphere atmosphere = Atmosphere.STANDARD;
    private AtmosphericTaint atmosphericTaint = AtmosphericTaint.BREATHABLE;
    private Fog fog = Fog.FOG_NONE;
    private int temperature = 25;
    private int oldTemperature = 25;

    public static final int BLACK_ICE_TEMP = -30;
    private float gravity = (float) 1.0;
    private boolean terrainAffected = true;
    private static final String MSG_NAME_TEMPERATURE_COLD = Messages.getString(
          "PlanetaryConditions.DisplayableName.Temperature.ExtremeCold");
    private static final String MSG_NAME_TEMPERATURE_HEAT = Messages.getString(
          "PlanetaryConditions.DisplayableName.Temperature.ExtremeHeat");
    private static final String MSG_DOOMED_TAINTED_ATMOSPHERE = Messages.getString(
          "PlanetaryConditions.Doomed.TaintedAtmosphere");
    private static final String MSG_DOOMED_TOXIC_ATMOSPHERE = Messages.getString(
          "PlanetaryConditions.Doomed.ToxicAtmosphere");
    private static final String MSG_CANNOT_LAUNCH = Messages.getString(
          "PlanetaryConditions.Doomed.CannotLaunch");
    private static final String MSG_DOOMED_VACUUM = Messages.getString("PlanetaryConditions.Doomed.Vacuum");
    private static final String MSG_DOOMED_TORNADO = Messages.getString("PlanetaryConditions.Doomed.Tornado");
    private static final String MSG_DOOMED_STORM = Messages.getString("PlanetaryConditions.Doomed.Storm");
    private static final String MSG_DOOMED_EXTREME_TEMPERATURE = Messages.getString(
          "PlanetaryConditions.Doomed.ExtremeTemperature");
    private static final String MSG_INDICATOR_TEMPERATURE_COLD = "\u2744";
    private static final String MSG_INDICATOR_TEMPERATURE_HEAT = "\uD83D\uDD25";
    private static final String MSG_INDICATOR_TEMPERATURE_NORMAL = "\uD83C\uDF21";
    private static final String MSG_INDICATOR_GRAVITY_LOW = "\u2B71";
    private static final String MSG_INDICATOR_GRAVITY_NORMAL = "\u23AF";
    private static final String MSG_INDICATOR_GRAVITY_HIGH = "\u2B73";

    /**
     * Constructor
     */
    public PlanetaryConditions() {

    }

    /** Creates new PlanetaryConditions that is a duplicate of another */
    public PlanetaryConditions(PlanetaryConditions other) {
        light = other.light;
        weather = other.weather;
        wind = other.wind;
        windMin = other.windMin;
        windMax = other.windMax;
        windDirection = other.windDirection;
        shiftWindDirection = other.shiftWindDirection;
        shiftWindStrength = other.shiftWindStrength;
        atmosphere = other.atmosphere;
        atmosphericTaint = other.atmosphericTaint;
        temperature = other.temperature;
        gravity = other.gravity;
        emi = other.emi;
        fog = other.fog;
        terrainAffected = other.terrainAffected;
        blowingSand = other.blowingSand;
        runOnce = other.runOnce;
    }

    /** clone! */
    @Override
    public Object clone() {
        return new PlanetaryConditions(this);
    }

    public void alterConditions(PlanetaryConditions conditions) {
        light = conditions.light;
        weather = conditions.weather;
        wind = conditions.wind;
        windMin = conditions.windMin;
        windMax = conditions.windMax;
        windDirection = conditions.windDirection;
        shiftWindDirection = conditions.shiftWindDirection;
        shiftWindStrength = conditions.shiftWindStrength;
        atmosphere = conditions.atmosphere;
        atmosphericTaint = conditions.atmosphericTaint;
        temperature = conditions.temperature;
        gravity = conditions.gravity;
        emi = conditions.emi;
        fog = conditions.fog;
        terrainAffected = conditions.terrainAffected;
        blowingSand = conditions.blowingSand;
        runOnce = conditions.runOnce;

        if (!runOnce) {
            setTempFromWeather();
            setWindFromWeather();
            setSandStorm();
            runOnce = true;
        }
    }

    public void setLight(Light light) {
        this.light = light;
    }

    /** @return The time of day lighting conditions (one of PlanetaryConditions.L_*). */
    public Light getLight() {
        return light;
    }

    public void setWeather(Weather weather) {
        this.weather = weather;
    }

    public Weather getWeather() {
        return weather;
    }

    public void setWind(Wind wind) {
        this.wind = wind;
    }

    public Wind getWind() {
        return wind;
    }

    public void setWindMin(Wind windMin) {
        this.windMin = windMin;
    }

    public Wind getWindMin() {
        return windMin;
    }

    public void setWindMax(Wind windMax) {
        this.windMax = windMax;
    }

    public Wind getWindMax() {
        return windMax;
    }

    public void setWindDirection(WindDirection windDirection) {
        this.windDirection = windDirection;
    }

    public WindDirection getWindDirection() {
        return windDirection;
    }

    public void setAtmosphere(Atmosphere atmosphere) {
        this.atmosphere = atmosphere;
    }

    public Atmosphere getAtmosphere() {
        return atmosphere;
    }

    /**
     * Sets how badly the air is fouled and in what way, per Tainted and Toxic Atmospheres (TO:AR p.54). This is
     * independent of {@link #setAtmosphere(Atmosphere)}, which sets how much air there is rather than what is in it.
     *
     * @param atmosphericTaint the taint category and severity to use
     */
    public void setAtmosphericTaint(AtmosphericTaint atmosphericTaint) {
        this.atmosphericTaint = atmosphericTaint;
    }

    /**
     * @return how badly the air is fouled and in what way, per Tainted and Toxic Atmospheres (TO:AR p.54).
     *       {@link AtmosphericTaint#BREATHABLE} is the default and has no effect on play.
     */
    public AtmosphericTaint getAtmosphericTaint() {
        return atmosphericTaint;
    }

    public Fog getFog() {
        return fog;
    }

    public void setFog(Fog fog) {
        this.fog = fog;
    }

    public boolean isFog() {
        return !fog.isFogNone();
    }

    public BlowingSand getBlowingSand() {
        return blowingSand;
    }

    public void setBlowingSand(BlowingSand blowingSand) {
        this.blowingSand = blowingSand;
    }

    public boolean isBlowingSand() {
        return blowingSand.isBlowingSand();
    }

    public void setEMI(EMI emi) {
        this.emi = emi;
    }

    public EMI getEMI() {
        return emi;
    }

    public boolean isEMI() {
        return emi.isEMI();
    }

    public static String getTemperatureDisplayableName(int temp) {
        if (isExtremeTemperature(temp) && (temp > 0)) {
            return String.format("%d (%s)", temp, MSG_NAME_TEMPERATURE_HEAT);
        } else if (isExtremeTemperature(temp) && (temp <= 0)) {
            return String.format("%d (%s)", temp, MSG_NAME_TEMPERATURE_COLD);
        } else {
            return String.valueOf(temp);
        }
    }

    /**
     * to-hit penalty for light TO:AR 6th ed. p. 56
     */
    public int getLightHitPenalty(boolean isWeapon) {
        int penalty = 0;
        if (isWeapon) {
            if (getLight().isDusk()) {
                penalty = 1;
            } else if (getLight().isFullMoonOrGlare()) {
                penalty = 2;
            } else if (getLight().isMoonlessOrSolarFlare()) {
                penalty = 3;
            } else if (getLight().isPitchBack()) {
                penalty = 4;
            }
        } else {
            if (getLight().isMoonlessOrSolarFlare()) {
                penalty = 1;
            } else if (getLight().isPitchBack()) {
                penalty = 2;
            }
        }

        return penalty;
    }

    /**
     * heat bonus to hit for being overheated in darkness TO:AR 6th ed. p. 56
     */
    public int getLightHeatBonus(int heat) {
        double divisor = 10000.0;
        if (getLight().isDusk()) {
            divisor = 25.0;
        } else if (getLight().isFullMoonOrGlare()) {
            divisor = 20.0;
        } else if (getLight().isMoonlessOrSolarFlare()) {
            divisor = 15.0;
        } else if (getLight().isPitchBack()) {
            divisor = 10.0;
        }

        return (-1 * (int) Math.floor(heat / divisor));
    }

    /**
     * to-hit penalty for weather
     */
    public int getWeatherHitPenalty(Entity en) {
        if (!Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(getWeather())) {
            return 0;
        }
        if (getWeather().isLightRainOrLightSnow() && en.isConventionalInfantry()) {
            return 1;
        } else if (getWeather().isModerateRainOrHeavyRainOrGustingRainOrModerateSnowOrSnowFlurriesOrHeavySnowOrSleetOrLightningStorm()) {
            return 1;
        } else if (getWeather().isDownpour()) {
            return 2;
        } else {
            return 0;
        }
    }

    /**
     * piloting penalty for weather
     */
    public int getWeatherPilotPenalty() {
        if (!Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(getWeather())) {
            return 0;
        }
        if (getWeather().isHeavyRainOrGustingRainOrHeavySnow()) {
            return 1;
        } else if (getWeather().isDownpour()) {
            return 2;
        } else {
            return 0;
        }
    }

    /**
     * gravity penalties to PSRs According to email from TPTB, you apply a penalty for every 0.5 gravities above or
     * below 1 (rounding up)
     */
    public int getGravityPilotPenalty() {
        return (int) Math.floor(Math.abs(gravity - 1.0) / 0.5);
    }

    /**
     * piloting penalty for wind
     */
    public int getWindPilotPenalty(Entity en) {
        int penalty = 0;

        switch (wind) {
            case MOD_GALE:
                if ((en instanceof VTOL) || en.getMovementMode().isWiGE()) {
                    penalty = 1;
                }
                break;
            case STRONG_GALE:
                if ((en instanceof VTOL) || en.getMovementMode().isHoverOrWiGE()) {
                    penalty = 2;
                } else if ((en instanceof Mek) || (en.isAirborne())) {
                    penalty = 1;
                }
                break;
            case STORM:
                if ((en instanceof VTOL) || (en instanceof Mek) || en.getMovementMode().isHoverOrWiGE()) {
                    penalty = 3;
                } else if (en.isAirborne()) {
                    penalty = 2;
                }
                break;
            case TORNADO_F1_TO_F3:
                penalty = 3;
                break;
            case TORNADO_F4:
                penalty = 5;
                break;
            default:
                break;
        }
        return penalty;
    }

    public void determineWind() {
        if (getWindDirection().isRandomWindDirection()) {
            // Initial wind direction. If using level 2 rules, this
            // will be the wind direction for the whole battle.
            windDirection = WindDirection.getWindDirection(Compute.d6(1) - 1);
        } else if (shiftWindDirection) {
            // Wind direction changes on a roll of 1 or 6
            switch (Compute.d6()) {
                case 1: // rotate clockwise
                    windDirection = windDirection.rotateClockwise();
                    break;
                case 6: // rotate counter-clockwise
                    windDirection = windDirection.rotateCounterClockwise();
            }
        }
        if (shiftWindStrength) {
            // Wind strength changes on a roll of 1 or 6
            switch (Compute.d6()) {
                case 1: // weaker
                    if (wind.isStrongerThan(windMin)) {
                        wind = wind.lowerWind();
                        doSleetCheck();
                        if (Game.rulesManager.getRulesEnvironment().usesStandardBlowingSandRules()) {
                            doSandStormCheck();
                        }
                    }
                    break;
                case 6: // stronger
                    if (wind.isWeakerThan(windMax)) {
                        wind = wind.raiseWind();
                        doSleetCheck();
                        if (Game.rulesManager.getRulesEnvironment().usesStandardBlowingSandRules()) {
                            doSandStormCheck();
                        }
                    }
                    break;
            }
        }

        // atmospheric pressure may limit wind strength
        if (getAtmosphere().isTrace() && getWind().isStrongerThan(Wind.STORM)) {
            wind = Wind.STORM;
        }

        if (getAtmosphere().isThin() && (getWind().isTornadoF4())) {
            wind = Wind.TORNADO_F1_TO_F3;
        }
    }

    /**
     * modifiers for fire ignition
     */
    public int getIgniteModifiers() {
        int mod = 0;

        if (getWeather().isLightRainOrModerateRainOrLightningStorm()) {
            mod += 1;
        }

        if (Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(getWeather())
              && getWeather().isHeavyRainOrGustingRainOrDownpourOrLightSnowOrModerateSnowOrSnowFlurries()) {
            mod += 2;
        }

        if (Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(getWeather())
              && getWeather().isHeavySnowOrLightHailOrHeaveHail()) {
            mod += 3;
        }

        if (Game.rulesManager.getRulesEnvironment().usesStandardWindRules() && getWind().isLightGaleOrModerateGale()) {
            mod += 2;
        }

        if ((Game.rulesManager.getRulesEnvironment().usesStandardWindRules() && getWind().isStrongGaleOrStorm())
              || getWeather().isIceStorm()) {
            mod += 4;
        }

        if (getTemperature() > 30) {
            mod -= getTemperatureDifference(30, -30);
        } else if (getTemperature() < 30) {
            mod += getTemperatureDifference(30, -30);
        }

        // A flammable atmosphere makes fires easier to start, TO:AR p.54. The modifier is negative because ignition
        // succeeds on a roll at or above the target number.
        mod += getAtmosphericTaint().getIgniteModifier();

        return mod;
    }

    /**
     * Do a roll for these weather conditions putting out fire return boolean
     */
    public boolean putOutFire() {
        if (!Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(getWeather())) {
            return false;
        }
        int roll = Compute.d6(2);
        roll = switch (weather) {
            case LIGHT_HAIL, LIGHT_RAIN, LIGHT_SNOW -> roll + 1;
            case HEAVY_HAIL, MOD_RAIN, MOD_SNOW, SNOW_FLURRIES, LIGHTNING_STORM -> roll + 2;
            case HEAVY_RAIN, GUSTING_RAIN, HEAVY_SNOW -> roll + 3;
            case DOWNPOUR -> roll + 4;
            default -> -1;
        };

        return roll > 10;
    }

    /**
     * Returns how much higher or lower than a given range, divided by ten, rounded up, the temperature is
     */
    public int getTemperatureDifference(int high, int low) {
        int i = 0;
        //if the low is more than the high, reverse
        if (low > high) {
            int tempLow = low;
            low = high;
            high = tempLow;

        }

        if ((getTemperature() >= low) && (getTemperature() <= high)) {
            return i;
        } else if (getTemperature() < low) {
            do {
                i++;
            } while ((getTemperature() + (i * 10)) < low);
            return i;
        } else {
            do {
                i++;
            } while ((getTemperature() - (i * 10)) > high);
        }
        return i;
    }

    /**
     * @return a <code>String</code> with the reason why you cannot start a fire here
     */
    public String cannotStartFire() {
        if (getAtmosphere().isLighterThan(Atmosphere.THIN)) {
            return "atmosphere too thin";
        } else if (getWind().isStrongerThan(Wind.STORM)) {
            return "a tornado";
        } else {
            return null;
        }
    }

    /**
     * Planetary conditions on movement, except for gravity
     *
     * @param en - the entity in question
     *
     * @return an <code>int</code> with the modifier to movement
     */
    public int getMovementMods(Entity en) {
        int mod = 0;

        // weather mods are calculated based on conditional effects ie extreme temperatures, wind

        // wind mods
        if (Game.rulesManager.getRulesEnvironment().usesStandardWindRules()) {
            switch (wind) {
                case LIGHT_GALE:
                    if (!(en instanceof BattleArmor) && en.getMovementMode().isJumpOrLegInfantry()) {
                        mod -= 1;
                    }
                    break;
                case MOD_GALE:
                    if (en.isConventionalInfantry()) {
                        mod -= 1;
                    }
                    break;
                case STRONG_GALE:
                case STORM:
                    if (en instanceof BattleArmor) {
                        mod -= 1;
                    } else if (en instanceof Infantry) {
                        mod -= 2;
                    }
                    break;
                case TORNADO_F1_TO_F3:
                    if (en.isAirborne()) {
                        mod -= 1;
                    } else {
                        mod -= 2;
                    }
                    break;
                default:
            }
        }

        // atmospheric pressure mods
        switch (atmosphere) {
            case THIN:
                if (en.getMovementMode().isHoverVTOLOrWiGE()) {
                    mod -= 2;
                }
                break;
            case HIGH:
            case VERY_HIGH:
                if (en.getMovementMode().isHoverVTOLOrWiGE()) {
                    mod += 1;
                }
                break;
            default:
        }

        // temperature difference
        boolean InfantryNotXCT = en instanceof ConvInfantry infantry && !infantry.isXCT();
        if ((en instanceof Tank) || InfantryNotXCT || (en instanceof ProtoMek)) {
            mod -= Math.abs(getTemperatureDifference(50, -30));
        }

        return mod;
    }

    /**
     * is the given entity type doomed in these conditions?
     *
     * @return a string given the reason for being doomed, null if not doomed
     */
    public String whyDoomed(Entity en, Game game) {
        return whyDoomed(en, game, en.getPosition(), en.getBoardId(), en.getElevation());
    }

    /**
     * Checks the proposed placement without moving the unit. Only the tractor and its exposed trailers need to
     * survive the conditions; passengers are protected until they disembark. An assault drop starts in the air,
     * not inside a building at the landing site.
     */
    public @Nullable String whyDeploymentDoomed(Entity entity, Game game, Board board, @Nullable Coords coords,
          int elevation, boolean assaultDrop) {
        if (entity.isBoardProhibited(board)) {
            return Messages.getString("PlanetaryConditions.Doomed.Board");
        }
        // Deployment puts a unit on top of a wall regardless of the elevation requested by the client.
        IBuilding building = (coords == null) ? null : board.getBuildingAt(coords);
        boolean onWall = (building != null) && (building.getBuildingType() == BuildingType.WALL);
        String reason = whyDoomed(entity, game, (assaultDrop || onWall) ? null : coords, board.getBoardId(), elevation);
        if (reason != null) {
            return reason;
        }
        // Trailers are vehicles: shelter from extreme temperature applies only to infantry.
        for (int id : entity.getAllTowedUnits()) {
            Entity trailer = game.getEntity(id);
            if (trailer != null) {
                if (trailer.isBoardProhibited(board)) {
                    return Messages.getString("PlanetaryConditions.Doomed.Board");
                }
                reason = whyDoomed(trailer, game, null, board.getBoardId(), elevation);
                if (reason != null) {
                    return reason;
                }
            }
        }
        return null;
    }

    private @Nullable String whyDoomed(Entity en, Game game, @Nullable Coords coords, int boardId, int elevation) {
        String reason = whyDoomedApartFromWind(en, game, coords, boardId, elevation);
        return (reason == null) ? whyProhibitedByWind(en) : reason;
    }

    /** A definite loss takes precedence over a wind prohibition that the GM could rule survivable. */
    public @Nullable String whyDoomedApartFromWind(Entity entity, Game game) {
        return whyDoomedApartFromWind(entity, game, entity.getPosition(), entity.getBoardId(), entity.getElevation());
    }

    private @Nullable String whyDoomedApartFromWind(Entity en, Game game, @Nullable Coords coords, int boardId,
          int elevation) {
        if (getAtmosphere().isLighterThan(Atmosphere.THIN) && en.doomedInVacuum()) {
            // "Vacuum" alone does not tell the player what to change, and three quite different things cause it.
            String vacuumReason = EnvironmentalSealingRules.whyCannotOperateInVacuum(en);
            return (vacuumReason != null) ? vacuumReason : MSG_DOOMED_VACUUM;
        }
        String taintReason = whyDoomedByAtmosphericTaint(en);
        if (taintReason != null) {
            return taintReason;
        }
        if (isExtremeTemperature() && en.doomedInExtremeTemp()
              && !Compute.isInBuilding(game, elevation, coords, boardId)) {
            return MSG_DOOMED_EXTREME_TEMPERATURE;
        }
        return null;
    }

    /** Wind restrictions apply equally to deployment and to a change of wind during play (TO:AR pp.55, 60). */
    public @Nullable String whyProhibitedByWind(Entity en) {
        if (getWind().isTornadoF4() && !(en instanceof Mek)) {
            return MSG_DOOMED_TORNADO;
        }
        boolean doomF1ToF3Types = en.isConventionalInfantry() || en.getMovementMode().isHoverVTOLOrWiGE();
        if (getWind().isTornadoF1ToF3() && doomF1ToF3Types) {
            return MSG_DOOMED_TORNADO;
        }
        if (getWind().isStorm() && en.isConventionalInfantry()) {
            return MSG_DOOMED_STORM;
        }
        return null;
    }

    /**
     * The unit prohibitions imposed by a tainted or toxic atmosphere, TO:AR p.54.
     * <p>
     * A tainted atmosphere requires every conventional infantry platoon in play to be XCT Troops equipped for tainted
     * air. A toxic atmosphere additionally bars any vehicle without the Environmental Sealing chassis modification, and
     * raises the infantry gear requirement to the stricter toxic standard. Infantry with the right XCT gear stay on the
     * field in both cases, because TO:AUE p.163 states that appropriately equipped XCT Troops "may operate in
     * environments where conventional infantry might otherwise be disallowed", and its construction rules
     * (TO:AUE p.162) define toxic-atmosphere gear specifically.
     * <p>
     * BattleMeks, ProtoMeks, battle armor and aerospace units are sealed by construction and so are never barred.
     *
     * @param entity the unit to check
     *
     * @return the reason this unit cannot be fielded in this atmosphere, or {@code null} if it can
     */
    private @Nullable String whyDoomedByAtmosphericTaint(Entity entity) {
        if (getAtmosphericTaint().isBreathable()) {
            return null;
        }
        if (entity.isConventionalInfantry() && TaintedAtmosphereRules.requiresXctInfantry(getAtmosphericTaint())) {
            boolean isEquippedForTheAir = (entity instanceof ConvInfantry convInfantry) &&
                  (getAtmosphericTaint().isToxic() ?
                        convInfantry.isXCTForToxicAtmosphere() :
                        convInfantry.isXCTForTaintedAtmosphere());
            // A combat suit answers separately from the XCT gear above. XCT is an infantry specialization that a
            // MekWarrior will never have, so requiring it as well would make the suit useless to the very people
            // it is worn by.
            boolean isBreathingItsOwnAir = CrewArmorKitRules.protectsAgainstAtmosphericTaint(entity);
            if (isEquippedForTheAir || isBreathingItsOwnAir) {
                return null;
            }
            return getAtmosphericTaint().isToxic() ?
                  MSG_DOOMED_TOXIC_ATMOSPHERE :
                  MSG_DOOMED_TAINTED_ATMOSPHERE;
        }
        boolean isUnsealedVehicle = (entity instanceof Tank)
              && !EnvironmentalSealingRules.isSealedAgainstAtmosphere(entity);
        if (isUnsealedVehicle && TaintedAtmosphereRules.barsUnsealedVehicles(getAtmosphericTaint())) {
            return MSG_DOOMED_TOXIC_ATMOSPHERE;
        }
        if (TaintedAtmosphereRules.barsJetPropelledCraft(entity, getAtmosphericTaint())) {
            return MSG_CANNOT_LAUNCH;
        }
        return null;
    }

    /**
     * Whether a crew that ejects into these conditions is killed by the environment alone.
     * <p>
     * An ejected MekWarrior or vehicle crew arrives on the board as a conventional infantry platoon with no space
     * suit and no XCT gear, so every condition that kills unprotected foot troops kills them: unbreathable air, a
     * tainted or toxic atmosphere, a storm or tornado, and extreme heat or cold. With auto-ejection switched on,
     * a survivable ammunition explosion therefore becomes a dead pilot, which is the trap RFE #5579 asks the
     * player be warned about before deploying.
     *
     * @return {@code true} if an ejecting crew would be killed by the conditions themselves
     */
    public boolean isLethalToEjectedCrew() {
        return whyLethalToEjectedCrew() != null;
    }

    /**
     * What it is out there that would kill a crew that ejects, phrased to sit inside a sentence.
     * <p>
     * Every condition that would do it is named, not just the first. Naming one when two apply invites the player to
     * fix that one and think the crew is safe, when the other is still lethal.
     *
     * @return the conditions that would kill an ejecting crew, joined for reading, or {@code null} if none would
     */
    public @Nullable String whyLethalToEjectedCrew() {
        List<String> lethalConditions = lethalToEjectedCrewConditions();
        if (lethalConditions.isEmpty()) {
            return null;
        }
        // Built from the end backwards so the joining words come from the bundle rather than being pasted on
        // here: a properties value cannot carry a leading space, so " and " could not be a message of its own.
        String joinedConditions = lethalConditions.getLast();
        for (int index = lethalConditions.size() - 2; index >= 0; index--) {
            String joinKey = (index == lethalConditions.size() - 2)
                  ? "PlanetaryConditions.LethalToEjectedCrew.lastPair"
                  : "PlanetaryConditions.LethalToEjectedCrew.listItem";
            joinedConditions = Messages.getString(joinKey, lethalConditions.get(index), joinedConditions);
        }
        return joinedConditions;
    }

    /**
     * Each condition in force that would kill a crew that ejects into it.
     *
     * @return the conditions, in the order they are checked; empty if an ejecting crew would survive
     */
    private List<String> lethalToEjectedCrewConditions() {
        List<String> lethalConditions = new ArrayList<>();
        for (EjectionHazard hazard : lethalEjectionHazards()) {
            lethalConditions.add(hazard.getDisplayName());
        }
        return lethalConditions;
    }

    /**
     * Everything out there that would kill a crew who ejects into it, as separate hazards.
     * <p>
     * The warning before deployment needs these one at a time rather than as a sentence, because a crew's armor kit
     * answers some of them and not others.
     *
     * @return the hazards present, in reading order, or an empty set when ejecting is survivable
     */
    public Set<EjectionHazard> lethalEjectionHazards() {
        Set<EjectionHazard> hazards = EnumSet.noneOf(EjectionHazard.class);
        boolean isAirTooThinToBreathe = getAtmosphere().isLighterThan(Atmosphere.THIN);
        if (isAirTooThinToBreathe) {
            hazards.add(EjectionHazard.VACUUM);
        }
        // With no atmosphere to speak of there is nothing for a taint to be carried in, so naming it as well as the
        // vacuum would be saying the same thing twice in different words.
        if (!isAirTooThinToBreathe && TaintedAtmosphereRules.requiresXctInfantry(getAtmosphericTaint())) {
            hazards.add(getAtmosphericTaint().isToxic() ? EjectionHazard.TOXIC_AIR : EjectionHazard.TAINTED_AIR);
        }
        if (getWind().isTornadoF1ToF3() || getWind().isTornadoF4()) {
            hazards.add(EjectionHazard.TORNADO);
        } else if (getWind().isStorm()) {
            hazards.add(EjectionHazard.STORM);
        }
        if (isExtremeTemperature()) {
            hazards.add((getTemperature() > 0) ? EjectionHazard.EXTREME_HEAT : EjectionHazard.EXTREME_COLD);
        }
        return hazards;
    }

    public boolean isBlowingSandActive() {
        return getBlowingSand().isBlowingSand() && getWind().isStrongerThan(Wind.LIGHT_GALE);
    }

    /**
     * visual range based on conditions TO:AR 6th ed. p. 189
     */
    public int getVisualRange(Entity en, boolean targetIlluminated) {
        boolean Spotlight = en.isUsingSearchlight();
        boolean isMekOrVee = (en instanceof Mek && !en.isAero()) || (en instanceof Tank);
        boolean isLargeCraft = (en instanceof Dropship) || (en instanceof Jumpship);
        boolean isAero = (en.isAero()) && !isLargeCraft;

        // anything else is infantry

        int lightRange;

        // TO:AR v6 p189
        // Illuminated?  Flat 45 hex distance
        boolean isLowAltitudeAero = (isAero && (en.getAltitude() < 2));
        boolean standardLight = (en.getGame() == null) || Game.rulesManager.getRulesEnvironment()
              .usesStandardLightRules(en.getGame().getOptions().booleanOption(OptionsConstants.RULES_CORE_LIGHT));
        Light effectiveLight = standardLight ? getLight() : Light.DAY;
        if (targetIlluminated && (effectiveLight.isDuskOrFullMoonOrMoonlessOrPitchBack())) {
            lightRange = 45;
        } else if (Spotlight && (effectiveLight.isDuskOrFullMoonOrMoonlessOrPitchBack())) {
            // Using a searchlight?  Flat 30 hex range
            if (isMekOrVee || isAero || isLargeCraft) {
                lightRange = 30;
            } else {
                // Except infantry/handheld, 10 hexes
                lightRange = 10;
            }
        } else if (effectiveLight.isPitchBack()) {
            if (isMekOrVee || isLowAltitudeAero) {
                lightRange = 3;
            } else if (isAero) {
                lightRange = 5;
            } else if (isLargeCraft) {
                lightRange = 4;
            } else {
                lightRange = 1;
            }
        } else if (effectiveLight.isMoonless()) {
            if (isMekOrVee || isLowAltitudeAero) {
                lightRange = 5;
            } else if (isAero) {
                lightRange = 10;
            } else if (isLargeCraft) {
                lightRange = 8;
            } else {
                lightRange = 2;
            }
        } else if (effectiveLight.isFullMoon()) {
            if (isMekOrVee || isLowAltitudeAero) {
                lightRange = 10;
            } else if (isAero) {
                lightRange = 20;
            } else if (isLargeCraft) {
                lightRange = 15;
            } else {
                lightRange = 5;
            }
        } else if (effectiveLight.isDusk()) {
            if (isMekOrVee || isLowAltitudeAero) {
                lightRange = 15;
            } else if (isAero) {
                lightRange = 30;
            } else if (isLargeCraft) {
                lightRange = 20;
            } else {
                lightRange = 8;
            }
        } else {
            if (isMekOrVee || isLowAltitudeAero) {
                lightRange = 60;
            } else if (isAero) {
                lightRange = 120;
            } else if (isLargeCraft) {
                lightRange = 70;
            } else {
                lightRange = 30;
            }
        }

        int otherRange;

        boolean standardFog = Game.rulesManager.getRulesEnvironment().usesStandardFogRules();
        if (standardFog && getFog().isFogHeavy()) {
            if (isMekOrVee || isLowAltitudeAero) {
                otherRange = 5;
            } else if (isAero) {
                otherRange = 10;
            } else if (isLargeCraft) {
                otherRange = 8;
            } else {
                otherRange = 2;
            }
        } else if ((Game.rulesManager.getRulesEnvironment().usesStandardBlowingSandRules() && isBlowingSandActive()) ||
              (Game.rulesManager.getRulesEnvironment().usesStandardWeatherRules(getWeather())
                    && getWeather().isGustingRainOrDownpourOrHeavySnowOrIceStormOrSleetOrHeavyHail())) {
            if (isMekOrVee || isLowAltitudeAero) {
                otherRange = 10;
            } else if (isAero) {
                otherRange = 20;
            } else if (isLargeCraft) {
                otherRange = 15;
            } else {
                otherRange = 5;
            }
        } else if (getWeather().isHeavyRainOrSnowFlurries()) {
            if (isMekOrVee || isLowAltitudeAero) {
                otherRange = 15;
            } else if (isAero) {
                otherRange = 30;
            } else if (isLargeCraft) {
                otherRange = 20;
            } else {
                otherRange = 8;
            }
        } else if (getWeather().isModerateRainOrModerateSnowOrLightningStorm()) {
            if (isMekOrVee || isLowAltitudeAero) {
                otherRange = 20;
            } else if (isAero) {
                otherRange = 50;
            } else if (isLargeCraft) {
                otherRange = 25;
            } else {
                otherRange = 10;
            }
        } else if (getWeather().isLightRainOrLightSnowOrLightHail() || (standardFog && getFog().isFogLight())) {
            if (isMekOrVee || isLowAltitudeAero) {
                otherRange = 30;
            } else if (isAero) {
                otherRange = 60;
            } else if (isLargeCraft) {
                otherRange = 35;
            } else {
                otherRange = 15;
            }
        } else {
            if (isMekOrVee || isLowAltitudeAero) {
                otherRange = 60;
            } else if (isAero) {
                otherRange = 120;
            } else if (isLargeCraft) {
                otherRange = 70;
            } else {
                otherRange = 30;
            }
        }

        return Math.min(lightRange, otherRange);
    }

    public int getDropRate() {
        // atmospheric pressure mods
        return switch (atmosphere) {
            case TRACE -> 8;
            case THIN -> 5;
            case HIGH -> 2;
            case VERY_HIGH -> 1;
            default -> 3;
        };
    }

    public void setShiftingWindDirection(boolean b) {
        shiftWindDirection = b;
    }

    public boolean shiftingWindDirection() {
        return shiftWindDirection;
    }

    public void setShiftingWindStrength(boolean b) {
        shiftWindStrength = b;
    }

    public boolean shiftingWindStrength() {
        return shiftWindStrength;
    }

    public void setTemperature(int tem) {
        temperature = tem;
    }

    public int getTemperature() {
        return temperature;
    }


    public static boolean isExtremeTemperature(int temperature) {
        return (temperature > 50) || (temperature < -30);
    }

    public boolean isExtremeTemperature() {
        return isExtremeTemperature(temperature);
    }

    public void setGravity(float f) {
        gravity = f;
    }

    public float getGravity() {
        return gravity;
    }

    public void setTerrainAffected(boolean b) {
        terrainAffected = b;
    }

    // can weather alter the terrain (add snow, mud, etc.)
    public boolean isTerrainAffected() {
        return terrainAffected;
    }

    /**
     * Determines whether fog or light permits reckless movement under the active rules.
     *
     * @param game the game providing the Core light override
     *
     * @return whether the conditions permit reckless movement
     */
    public boolean isRecklessConditions(Game game) {
        return (Game.rulesManager.getRulesEnvironment().usesStandardFogRules() && !getFog().isFogNone())
              || (Game.rulesManager.getRulesEnvironment()
                    .usesStandardLightRules(game.getOptions().booleanOption(OptionsConstants.RULES_CORE_LIGHT))
                    && getLight().isFullMoonOrGlareOrMoonlessOrSolarFlareOrPitchBack());
    }

    public static int setTempFromWeather(Weather weather, int temperature) {
        return switch (weather) {
            case SLEET, LIGHT_SNOW, LIGHT_HAIL, HEAVY_HAIL -> -40;
            case MOD_SNOW, SNOW_FLURRIES, HEAVY_SNOW, BLIZZARD -> -50;
            case ICE_STORM -> -60;
            default -> temperature;
        };
    }

    private void setTempFromWeather() {
        temperature = Game.rulesManager.getRulesEnvironment().temperatureForWeather(weather, temperature);
    }

    public static Wind setWindFromWeather(Weather weather, Wind wind) {
        return switch (weather) {
            case ICE_STORM, SNOW_FLURRIES, LIGHTNING_STORM -> Wind.MOD_GALE;
            case GUSTING_RAIN -> Wind.STRONG_GALE;
            case BLIZZARD -> wind.isWeakerThan(Wind.MOD_GALE) ? Wind.MOD_GALE : wind;
            default -> wind;
        };
    }

    private void setWindFromWeather() {
        wind = setWindFromWeather(weather, wind);

        switch (weather) {
            case SLEET:
                setSleet(true);
                break;
            case SNOW_FLURRIES:
            case GUSTING_RAIN:
                shiftWindStrength = false;
                break;
            default:
        }
    }

    public boolean isSleeting() {
        return isSleeting;
    }

    public void setSleet(boolean sleet) {
        isSleeting = sleet;
    }

    private void doSleetCheck() {
        if (isSleeting && getWind().isWeakerThan(Wind.MOD_GALE)) {
            setSleet(false);
            weather = Weather.CLEAR;
            oldWeather = Weather.SLEET;
            oldTemperature = temperature;
            temperature = 25;
        }
        if (isSleeting() && getWind().isStrongerThan(Wind.MOD_GALE)) {
            shiftWindStrength = false;
            wind = Wind.MOD_GALE;
        }
        if (oldWeather.isSleet() && getWind().isModerateGale() && !isSleeting()) {
            setSleet(true);
            temperature = oldTemperature;
            oldWeather = Weather.CLEAR;
            oldTemperature = 25;
            weather = Weather.SLEET;
        }
    }

    public static Wind setWindFromBlowingSand(BlowingSand blowingSand, Wind wind) {
        if (blowingSand.isBlowingSand() && wind.isWeakerThan(Wind.MOD_GALE)) {
            return Wind.MOD_GALE;
        }
        return wind;
    }

    private void setSandStorm() {
        wind = setWindFromBlowingSand(blowingSand, wind);
        sandStorm = BlowingSand.BLOWING_SAND;
    }

    private void doSandStormCheck() {
        if (isBlowingSand() && getWind().isWeakerThan(Wind.MOD_GALE)) {
            sandStorm = blowingSand;
            blowingSand = BlowingSand.BLOWING_SAND_NONE;
        }
        if (sandStorm.isBlowingSand() && getWind().isStrongerThan(Wind.LIGHT_GALE)) {
            sandStorm = blowingSand;
            blowingSand = BlowingSand.BLOWING_SAND;
        }
    }

    public boolean isExtremeTemperatureHeat() {
        return (isExtremeTemperature() && (temperature > 0));
    }

    public boolean isExtremeTemperatureCold() {
        return (isExtremeTemperature() && (temperature < 0));
    }

    public String getGravityIndicator() {
        if (gravity > 1.0) {
            return MSG_INDICATOR_GRAVITY_HIGH;
        } else if (gravity < 1.0) {
            return MSG_INDICATOR_GRAVITY_LOW;
        }

        return MSG_INDICATOR_GRAVITY_NORMAL;
    }

    public String getTemperatureIndicator() {
        if (isExtremeTemperatureHeat()) {
            return MSG_INDICATOR_TEMPERATURE_HEAT;
        } else if (isExtremeTemperatureCold()) {
            return MSG_INDICATOR_TEMPERATURE_COLD;
        }

        return MSG_INDICATOR_TEMPERATURE_NORMAL;
    }

    @Override
    public String toString() {
        return "[PlanetaryConditions]" +
              ((temperature != 25) ? "; Temperature: " + temperature : "") +
              ((gravity != 1) ? "; Gravity: " + gravity : "") +
              (!atmosphere.isStandard() ? "; Pressure:" + atmosphere : "") +
              (!atmosphericTaint.isBreathable() ? "; Taint:" + atmosphericTaint : "") +
              (!fog.isFogNone() ? "; Fog:" + fog : "") +
              (isBlowingSand() ? "; Blowing Sand" : "") +
              (isEMI() ? "; EMI" : "") +
              (terrainAffected ? "; Affects Terrain" : "") +
              (!light.isDay() ? "; Light:" + light : "") +
              (!weather.isClear() ? "; Weather:" + weather : "") +
              (!wind.isCalm() ? "; Wind:" + wind : "") +
              (!windMin.isCalm() ? "; Wind Min:" + windMin : "") +
              (!windMax.isCalm() ? "; Wind Max:" + windMax : "") +
              ((!wind.isCalm() || !windMin.isCalm() || !windMax.isCalm()) ?
                    "; Wind Dir:" + windDirection + (shiftWindDirection ? " (Shifting)" : "") :
                    "");
    }
}
