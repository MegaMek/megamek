/*
 * Copyright (C) 2000-2003 Ben Mazur (bmazur@sev.org)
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

package megamek.common;

import megamek.common.enums.HitDamageType;
import megamek.common.equipment.AmmoType;
import megamek.common.game.Game;
import megamek.common.units.Entity;

/**
 * This is a result from the hit chart.
 */
public class HitData {
    public static final int EFFECT_NONE = 0;
    public static final int EFFECT_CRITICAL = 0x0001;
    /** A critical check specifically from rolling a 2 on the hit location table (Core p.91). */
    public static final int EFFECT_TAC = EFFECT_CRITICAL | 0x0004;
    public static final int EFFECT_VEHICLE_MOVE_DAMAGED = 0x0002;
    public static final int EFFECT_NO_CRITICAL_SLOTS = 0x0020;

    public static final int DAMAGE_NONE = -1;
    public static final int DAMAGE_PHYSICAL = -2;
    public static final int DAMAGE_ENERGY = -3;
    public static final int DAMAGE_MISSILE = -4;
    public static final int DAMAGE_BALLISTIC = -5;
    public static final int DAMAGE_ARMOR_PIERCING = -6;
    public static final int DAMAGE_ARMOR_PIERCING_MISSILE = -7;
    public static final int DAMAGE_IGNORES_DMG_REDUCTION = -8;
    public static final int DAMAGE_AX = -9;
    public static final int DAMAGE_PHYSICAL_NONATTACK = -10;
    public static final int DAMAGE_HEAT = -11;

    private int location;
    private final boolean rear;
    private int effect;
    private boolean heat_weapon;
    private final boolean hitAimedLocation;
    private int specCritMod;
    private boolean specCrit;
    private int motiveMod = 0;
    private int glancing;
    private boolean fromFront; // True if attack came in through hex in
    // front of target
    // in case of usage of Edge it is document what the previous location was
    private HitData undoneLocation = null;
    private boolean fallDamage = false; // did the damage come from a fall?
    private HitDamageType generalDamageType;
    private boolean capital = false;
    private boolean damageInStandardScale;
    private int capMisCritMod = 0;
    private boolean boxcars = false;
    private boolean burstFire = false;
    //need to keep track of the attack value for a single attack in the case of fighter squadrons
    //probably not the best place for this, but I don't want to add another parameter to damageEntity
    private int singleAV = -1;
    // The hit table and attack side this hit was rolled with. A squadron hit only picks the fighter, so the fighter's
    // own location (and with it the potential critical) is rolled later with these (SO:AAR p.30).
    private int hitTable = ToHitData.HIT_NORMAL;
    private int attackSide = ToHitData.SIDE_FRONT;
    /**
     * Keeps track of the Entity originating this hit, if any
     */
    private int attackerId = Entity.NONE;

    /**
     * Does this HitData represent the first hit in a series of hits (ie, cluster weapons).
     */
    private boolean firstHit = true;

    private boolean ignoreInfantryDoubleDamage = false;

    // Track Edge usage on this hit
    private boolean usedEdge = false;


    public HitData(int location) {
        this(location, false, EFFECT_NONE, false, 0, false);
    }

    public HitData(int location, boolean rear) {
        this(location, rear, EFFECT_NONE, false, 0, false);
    }

    public HitData(int location, boolean rear, int effects) {
        this(location, rear, effects, false, 0, false);
    }

    public HitData(int location, boolean rear, boolean hitAimedLocation) {
        this(location, rear, EFFECT_NONE, hitAimedLocation, 0, false);
    }

    public HitData(int location, boolean rear, int effect,
          boolean hitAimedLocation, int specCritMod, boolean specCrit) {
        this(location, rear, effect, hitAimedLocation, specCritMod, specCrit,
             true, HitDamageType.DAMAGE_NONE);

    }

    public HitData(int location, boolean rear, int effect,
          boolean hitAimedLocation, int specCritMod, boolean specCrit,
                   boolean fromWhere,
                   HitDamageType damageType) {
        this(location, rear, effect, hitAimedLocation, specCritMod, specCrit,
              fromWhere, damageType, 0);
    }

    public HitData(int location, boolean rear, int effect,
          boolean hitAimedLocation, int specCritMod, boolean specCrit,
                   boolean fromWhere,
                   HitDamageType damageType,
                   int glancing) {
        this.location = location;
        this.rear = rear;
        this.effect = effect;
        this.hitAimedLocation = hitAimedLocation;
        this.specCritMod = specCritMod;
        this.specCrit = specCrit;
        fromFront = fromWhere;
        generalDamageType = damageType;
        this.glancing = glancing;
        if (damageType == HitDamageType.DAMAGE_HEAT) {
            this.heat_weapon = true;
        }
    }

    public void setHeatWeapon(boolean heatWeapon) {
        this.heat_weapon = heatWeapon;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public void setFromFront(boolean dir) {
        fromFront = dir;
    }

    public boolean isFromFront() {
        return fromFront;
    }

    public void makeArmorPiercing(AmmoType inType, int modifier) {
        specCrit = true;
        specCritMod = Game.rulesManager.getRulesAmmo().armorPiercingMod(inType);
        specCritMod += modifier;
    }

    /**
     * The hit no longer makes an armor-piercing check, as when armor reduces its damage to zero.
     */
    public void clearArmorPiercing() {
        specCrit = false;
    }

    public void makeGlancingBlow() {
        glancing = -2;
    }

    public void makeDirectBlow(int mod) {
        glancing = mod;
    }

    public int glancingMod() {
        return glancing;
    }

    public int getSpecCritMod() {
        return specCritMod;
    }

    public boolean getSpecCrit() {
        return specCrit;
    }

    public int getLocation() {
        return location;
    }

    public boolean isRear() {
        return rear;
    }

    public int getEffect() {
        return effect;
    }

    public boolean isThroughArmorCritical() {
        return (effect & EFFECT_TAC) == EFFECT_TAC;
    }

    public int getMotiveMod() {
        return motiveMod;
    }

    public void setMotiveMod(int mod) {
        motiveMod = mod;
    }

    public void setEffect(int effect) {
        this.effect = effect;
    }

    public void setSpecCriticalModifier(int val) {
        specCrit = true;
        specCritMod = val;
    }

    public boolean hitAimedLocation() {
        return hitAimedLocation;
    }

    public HitData getUndoneLocation() {
        return undoneLocation;
    }

    public void setUndoneLocation(HitData previousLocation) {
        undoneLocation = previousLocation;
    }

    public void makeFallDamage(boolean fall) {
        fallDamage = fall;
        generalDamageType = HitDamageType.DAMAGE_PHYSICAL;
    }

    public boolean isFallDamage() {
        return fallDamage;
    }

    public HitDamageType getGeneralDamageType() {
        return generalDamageType;
    }

    public boolean getHeatWeapon() {
        boolean isHeat = heat_weapon || generalDamageType == HitDamageType.DAMAGE_HEAT;
        return Game.rulesManager.getRulesArmor().allowHeatWeapon(isHeat);
    }

    public void setGeneralDamageType(HitDamageType type) {
        generalDamageType = type;
    }

    public void setCapital(boolean b) {
        capital = b;
    }

    public boolean isCapital() {
        return capital;
    }


    /** An Aero Sanity capital gun can supply standard-scale damage and still inflict capital criticals. */
    public boolean isDamageInStandardScale() {
        return damageInStandardScale;
    }

    public void setDamageInStandardScale(boolean damageInStandardScale) {
        this.damageInStandardScale = damageInStandardScale;
    }

    public int getCapMisCritMod() {
        return capMisCritMod;
    }

    public void setCapMisCritMod(int m) {
        capMisCritMod = m;
    }

    public void setBoxCars(boolean b) {
        boxcars = b;
    }

    public boolean rolledBoxCars() {
        return boxcars;
    }

    public void setBurstFire(boolean b) {
        burstFire = b;
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    public boolean isBurstFire() {
        return burstFire;
    }

    public void setSingleAV(int i) {
        singleAV = i;
    }

    public int getSingleAV() {
        return singleAV;
    }

    /**
     * Records the hit table and attack side this hit was rolled with, so a later roll on a part of the target (a
     * fighter in a squadron) can use the same ones.
     *
     * @param hitTable   the {@code ToHitData.HIT_*} table
     * @param attackSide the {@code ToHitData.SIDE_*} the attack came from
     */
    public void setRolledTableAndSide(int hitTable, int attackSide) {
        this.hitTable = hitTable;
        this.attackSide = attackSide;
    }

    /**
     * @return the {@code ToHitData.HIT_*} table this hit was rolled with; {@code ToHitData.HIT_NORMAL} unless set
     */
    public int getHitTable() {
        return hitTable;
    }

    /**
     * @return the {@code ToHitData.SIDE_*} this hit came from; {@code ToHitData.SIDE_FRONT} unless set
     */
    public int getAttackSide() {
        return attackSide;
    }

    public void setLocation(int location) {
        this.location = location;
    }

    public boolean isFirstHit() {
        return firstHit;
    }

    public void setFirstHit(boolean firstHit) {
        this.firstHit = firstHit;
    }

    public boolean isIgnoreInfantryDoubleDamage() {
        return ignoreInfantryDoubleDamage;
    }

    public void setIgnoreInfantryDoubleDamage(boolean ignoreInfantryDoubleDamage) {
        this.ignoreInfantryDoubleDamage = ignoreInfantryDoubleDamage;
    }

    public int getAttackerId() {
        return attackerId;
    }

    public void setAttackerId(int attackerId) {
        this.attackerId = attackerId;
    }

    public void setUsedEdge() {
        this.usedEdge = true;
    }

    public boolean getUsedEdge() {
        return this.usedEdge;
    }
}
