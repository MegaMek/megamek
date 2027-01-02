/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.orders.UnitOrders;
import megamek.common.units.Crew;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;
import megamek.common.units.Mek;

/**
 * The tactical readout for the selected unit, the lines the Commander map shows at its bottom right: name, ID,
 * tonnage and weight class; the way it faces and its torso twist or turret; armour, structure and damage; heat;
 * movement; weapons; crew, skills and hits; condition; and its orders. Only units the side can see are read out, and
 * a unit seen only on sensors is a sensor return and nothing more.
 */
public final class UnitReadout {

    private static final String[] DIRECTIONS = { "N", "NE", "SE", "S", "SW", "NW" };

    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;
    private final IntFunction<Entity> unitOf;
    private final Function<Entity, UnitOrders> ordersOf;
    private final SelectionSummary summary;

    /**
     * @param game        the game
     * @param localPlayer the window's own player, whose side's view the readout keeps to
     * @param ordersOf    a unit's orders as shown, those just given included
     */
    public UnitReadout(Supplier<Game> game, Supplier<Player> localPlayer, Function<Entity, UnitOrders> ordersOf) {
        this.game = game;
        this.localPlayer = localPlayer;
        this.unitOf = unitId -> game.get().getEntity(unitId);
        this.ordersOf = ordersOf;
        this.summary = new SelectionSummary(unitOf, ordersOf);
    }

    /**
     * @param selected the selected units
     *
     * @return the readout of the first of them, or empty with none selected
     */
    public List<String> lines(Collection<Integer> selected) {
        for (int unitId : selected) {
            if (unitOf.apply(unitId) != null) {
                String count = (selected.size() > 1)
                      ? Messages.getString("Commander.unit.ofSelected", selected.size()) : "";
                return lines(unitId, count);
            }
        }
        return List.of();
    }

    /**
     * @param subject the unit to read out and its place among the units seen in its hex
     *
     * @return its readout, saying when Tab steps to another unit in the hex
     */
    public List<String> lines(ReadoutFocus.Subject subject) {
        String count = (subject.count() > 1)
              ? Messages.getString("Commander.unit.ofHex", subject.place(), subject.count()) : "";
        return lines(subject.unitId(), count);
    }

    private List<String> lines(int unitId, String count) {
        Entity unit = unitOf.apply(unitId);
        if (unit == null) {
            return List.of();
        }
        Player player = localPlayer.get();
        Game current = game.get();
        if (EntityVisibilityUtils.onlyDetectedBySensors(player, unit)) {
            return List.of(Messages.getString("Minimap.tooltip.sensorReturn"));
        }
        if (!EntityVisibilityUtils.detectedOrHasVisual(player, current, unit)) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        lines.add(Messages.getString("Commander.unit.name", unit.getShortName(), String.valueOf(unit.getId()), count));
        lines.add(Messages.getString("Commander.unit.weight", formatTons(unit.getWeight()),
              unit.getWeightClassName().toUpperCase()));
        lines.add(facingLine(unit));
        lines.add(Messages.getString("Commander.unit.armor", unit.getTotalArmor(), unit.getTotalOArmor(),
              unit.getTotalInternal(), unit.getTotalOInternal(),
              Math.round(UnitHealth.fraction(unit) * 100),
              UnitToolTipDamage.describe(unit)));
        if (unit instanceof Mek) {
            lines.add(Messages.getString("Commander.unit.heat", unit.getHeat(), unit.getHeatCapacity()));
        }
        lines.add(Messages.getString("Commander.unit.movement", unit.getWalkMP(), unit.getRunMP(), unit.getJumpMP()));
        lines.add(weaponsLine(unit));
        String crew = crewLine(unit.getCrew());
        if (crew != null) {
            lines.add(crew);
        }
        String condition = conditionText(unit);
        if (!condition.isEmpty()) {
            lines.add(Messages.getString("Commander.unit.condition", condition));
        }
        boolean isEnemy = (player != null) && (unit.getOwner() != null) && unit.getOwner().isEnemyOf(player);
        if (!isEnemy) {
            // an enemy's orders are not the side's to know
            lines.add(Messages.getString("Commander.unit.orders",
                  summary.orderText(ordersOf.apply(unit)).toUpperCase()));
        }
        return lines;
    }

    /**
     * @return the facing line: the way the unit faces, and its torso twist or turret if it has one turned
     */
    static String facingLine(Entity unit) {
        int facing = unit.getFacing();
        String faces = direction(facing);
        if (!unit.canChangeSecondaryFacing() || (unit.getSecondaryFacing() == facing)
              || (unit.getSecondaryFacing() < 0)) {
            return Messages.getString("Commander.unit.facing", faces);
        }
        int turn = Math.floorMod(unit.getSecondaryFacing() - facing, 6);
        String side = (turn <= 3) ? Messages.getString("Commander.unit.right") : Messages.getString("Commander.unit.left");
        int degrees = ((turn <= 3) ? turn : (6 - turn)) * 60;
        String part = (unit instanceof Mek) ? Messages.getString("Commander.unit.torso")
              : Messages.getString("Commander.unit.turret");
        return Messages.getString("Commander.unit.twisted", faces, part, side, degrees,
              direction(unit.getSecondaryFacing()));
    }

    /**
     * @return a facing as the readout shows it, such as {@code NE 060}
     */
    static String direction(int facing) {
        if ((facing < 0) || (facing > 5)) {
            return "-";
        }
        return DIRECTIONS[facing] + " " + String.format("%03d", facing * 60);
    }

    private static String weaponsLine(Entity unit) {
        int working = 0;
        int lost = 0;
        for (WeaponMounted weapon : unit.getWeaponList()) {
            if (weapon.isDestroyed() || weapon.isMissing() || weapon.isBreached()) {
                lost++;
            } else {
                working++;
            }
        }
        return Messages.getString("Commander.unit.weapons", working, lost);
    }

    private static @Nullable String crewLine(@Nullable Crew crew) {
        if (crew == null) {
            return null;
        }
        String state = crew.isDead() ? Messages.getString("Commander.unit.crewDead")
              : (!crew.isActive() ? Messages.getString("Commander.unit.crewOut") : "");
        return Messages.getString("Commander.unit.crew", crew.getName(), crew.getGunnery(), crew.getPiloting(),
              crew.getHits(), state);
    }

    private static String conditionText(Entity unit) {
        List<String> states = new ArrayList<>();
        if (unit.isShutDown()) {
            states.add(Messages.getString("Commander.unit.shutDown"));
        }
        if (unit.isProne()) {
            states.add(Messages.getString("Commander.unit.prone"));
        }
        if (unit.isImmobile()) {
            states.add(Messages.getString("Commander.unit.immobile"));
        }
        return String.join(", ", states);
    }

    private static String formatTons(double tons) {
        return (tons == Math.rint(tons)) ? String.valueOf((long) tons) : String.valueOf(tons);
    }

    /** The damage level in words, as the game's unit tooltips have it. */
    private static final class UnitToolTipDamage {
        static String describe(Entity unit) {
            return megamek.client.ui.clientGUI.tooltip.UnitToolTip.getDamageLevelDesc(unit, false).toUpperCase();
        }
    }
}
