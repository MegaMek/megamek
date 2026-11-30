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
package megamek.common.scenario.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;
import megamek.common.CriticalSlot;
import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.BombLoadout;
import megamek.common.equipment.Mounted;
import megamek.common.equipment.enums.BombType.BombTypeEnum;
import megamek.common.options.IOption;
import megamek.common.units.Entity;
import megamek.common.units.IAero;
import megamek.common.units.IBomber;
import megamek.common.units.Mek;
import megamek.common.units.Tank;

/**
 * Writes the part of a unit that says where it is and what shape it is in, using the keys a V2 scenario file already
 * reads: {@code offboard} and {@code distance}, {@code altitude} and {@code velocity}, {@code elevation},
 * {@code bombs}, {@code remaining}, {@code crits} and {@code ammo}. Only what differs from a fresh unit is written.
 */
final class ScenarioUnitStateWriter {

    private ScenarioUnitStateWriter() {}

    /**
     * @param unitNode     the unit's node in the scenario
     * @param unit         the unit
     * @param isGroundMap  {@code true} for a ground map; altitude and elevation mean nothing in space
     */
    static void writePlacement(ObjectNode unitNode, Entity unit, boolean isGroundMap) {
        if (unit.isOffBoard()) {
            unitNode.put(ScenarioUnit.OFFBOARD, unit.getOffBoardDirection().name());
            unitNode.put("distance", unit.getOffBoardDistance());
        }
        if (!isGroundMap) {
            return;
        }
        if (unit instanceof IAero aero) {
            if (unit.isAero()) {
                unitNode.put("altitude", Math.clamp(unit.getAltitude(), 0, 10));
                if (unit.isAirborne()) {
                    unitNode.put("velocity", Math.max(0, aero.getCurrentVelocity()));
                }
            }
        } else if (unit.getElevation() != 0) {
            unitNode.put("elevation", unit.getElevation());
        }
    }

    /**
     * Writes the hex the unit stands on and the way it faces, for a game that is being played. A unit that is not
     * on the board (not deployed yet, or carried) gets no hex.
     *
     * @param unitNode the unit's node in the scenario
     * @param unit     the unit
     */
    static void writePositionOnTheBoard(ObjectNode unitNode, Entity unit) {
        boolean isOnTheBoard = unit.isDeployed() && (unit.getPosition() != null) && !unit.isOffBoard();
        if (!isOnTheBoard || (unit.getTransportId() != Entity.NONE)) {
            return;
        }
        ArrayNode hex = unitNode.putArray(ScenarioUnit.AT);
        hex.add(unit.getPosition().getX() + 1);
        hex.add(unit.getPosition().getY() + 1);
        unitNode.put(ScenarioUnit.FACING, unit.getFacing());
        // a unit already on the board is not a reinforcement any more
        unitNode.remove(ScenarioUnit.DEPLOYMENT_ROUND);
    }

    /**
     * @param unitNode the unit's node in the scenario
     * @param unit     the unit; the states it is in (prone, hidden, shut down, hull down) are written
     */
    static void writeStatus(ObjectNode unitNode, Entity unit) {
        List<String> states = new ArrayList<>();
        if (unit.isProne()) {
            states.add(ScenarioUnit.Status.PRONE.fileWord());
        }
        if (unit.isHidden()) {
            states.add(ScenarioUnit.Status.HIDDEN.fileWord());
        }
        if (unit.isShutDown()) {
            states.add(ScenarioUnit.Status.SHUTDOWN.fileWord());
        }
        if (unit.isHullDown()) {
            states.add(ScenarioUnit.Status.HULLDOWN.fileWord());
        }
        if (states.size() == 1) {
            unitNode.put(ScenarioUnit.STATUS, states.getFirst());
        } else if (!states.isEmpty()) {
            ArrayNode statusNode = unitNode.putArray(ScenarioUnit.STATUS);
            for (String state : states) {
                statusNode.add(state);
            }
        }
    }

    /**
     * @param unitNode the unit's node in the scenario
     * @param unit     the unit; nothing is written unless it carries bombs
     */
    static void writeBombs(ObjectNode unitNode, Entity unit) {
        if (!(unit instanceof IBomber bomber) || (bomber.getBombChoices().getTotalBombs() == 0)) {
            return;
        }
        ObjectNode bombsNode = unitNode.putObject("bombs");
        writeBombLoadout(bombsNode, "external", bomber.getExtBombChoices());
        writeBombLoadout(bombsNode, "internal", bomber.getIntBombChoices());
    }

    private static void writeBombLoadout(ObjectNode bombsNode, String key, BombLoadout loadout) {
        if (loadout.getTotalBombs() == 0) {
            return;
        }
        ObjectNode loadoutNode = bombsNode.putObject(key);
        for (BombTypeEnum bombType : BombTypeEnum.values()) {
            int count = loadout.getOrDefault(bombType, 0);
            if (count > 0) {
                loadoutNode.put(bombType.name(), count);
            }
        }
    }

    /**
     * Writes armor and structure below the unit's full values, critical slots that are hit and ammo bins that are
     * not full. A location with nothing left is written as 0.
     *
     * @param unitNode the unit's node in the scenario
     * @param unit     the unit
     */
    static void writeDamage(ObjectNode unitNode, Entity unit) {
        ObjectNode armorNode = unitNode.objectNode();
        ObjectNode internalNode = unitNode.objectNode();
        for (int location = 0; location < unit.locations(); location++) {
            String abbreviation = unit.getLocationAbbr(location);
            if (isBelowFull(unit.getArmor(location), unit.getOArmor(location))) {
                armorNode.put(abbreviation, Math.max(0, unit.getArmor(location)));
            }
            if (unit.hasRearArmor(location)
                  && isBelowFull(unit.getArmor(location, true), unit.getOArmor(location, true))) {
                armorNode.put(abbreviation + "R", Math.max(0, unit.getArmor(location, true)));
            }
            if (isBelowFull(unit.getInternal(location), unit.getOInternal(location))) {
                internalNode.put(abbreviation, Math.max(0, unit.getInternal(location)));
            }
        }
        if (!armorNode.isEmpty() || !internalNode.isEmpty()) {
            ObjectNode remainingNode = unitNode.putObject("remaining");
            if (!armorNode.isEmpty()) {
                remainingNode.set("armor", armorNode);
            }
            if (!internalNode.isEmpty()) {
                remainingNode.set("internal", internalNode);
            }
        }
        writeCriticalHits(unitNode, unit);
        if (unit instanceof Mek) {
            writeAmmo(unitNode, unit);
        }
    }

    /**
     * Writes the unit's quirks when they differ from the ones its own file gives it, so a quirk added or removed in
     * the lobby survives.
     *
     * @param unitNode the unit's node in the scenario
     * @param unit     the unit as the lobby has it
     * @param fresh    the same unit as it loads from the unit list, or {@code null} when it cannot be loaded
     */
    static void writeQuirks(ObjectNode unitNode, Entity unit, @Nullable Entity fresh) {
        if (fresh == null) {
            return;
        }
        List<String> quirksNow = activeQuirks(unit);
        if (quirksNow.equals(activeQuirks(fresh))) {
            return;
        }
        ArrayNode quirksNode = unitNode.putArray("quirks");
        for (String quirkName : quirksNow) {
            quirksNode.add(quirkName);
        }
    }

    private static List<String> activeQuirks(Entity unit) {
        List<String> names = new ArrayList<>();
        for (IOption quirk : unit.getQuirks().getOptionsList()) {
            if ((quirk.getType() == IOption.BOOLEAN) && quirk.booleanValue()) {
                names.add(quirk.getName());
            }
        }
        Collections.sort(names);
        return names;
    }

    /** A location the unit does not have at all reports a negative full value; that is not damage. */
    private static boolean isBelowFull(int current, int full) {
        return (full > 0) && (current < full);
    }

    private static void writeCriticalHits(ObjectNode unitNode, Entity unit) {
        ObjectNode critsNode = unitNode.objectNode();
        if ((unit instanceof Tank tank) && tank.isEngineHit()) {
            critsNode.put("engine", true);
        } else if (unit instanceof Mek) {
            for (int location = 0; location < unit.locations(); location++) {
                ArrayNode slots = critsNode.arrayNode();
                for (int slot = 0; slot < unit.getNumberOfCriticalSlots(location); slot++) {
                    CriticalSlot criticalSlot = unit.getCritical(location, slot);
                    if ((criticalSlot != null) && criticalSlot.isHit()) {
                        slots.add(slot + 1);
                    }
                }
                if (!slots.isEmpty()) {
                    critsNode.set(unit.getLocationAbbr(location), slots);
                }
            }
        }
        if (!critsNode.isEmpty()) {
            unitNode.set("crits", critsNode);
        }
    }

    /** An ammo bin is named by the first critical slot it sits in, counted from 1. */
    private static void writeAmmo(ObjectNode unitNode, Entity unit) {
        ObjectNode ammoNode = unitNode.objectNode();
        for (int location = 0; location < unit.locations(); location++) {
            ArrayNode bins = ammoNode.arrayNode();
            Mounted<?> previousMount = null;
            for (int slot = 0; slot < unit.getNumberOfCriticalSlots(location); slot++) {
                CriticalSlot criticalSlot = unit.getCritical(location, slot);
                Mounted<?> mount = (criticalSlot == null) ? null : criticalSlot.getMount();
                if ((mount instanceof AmmoMounted ammo) && (mount != previousMount)
                      && (ammo.getBaseShotsLeft() < ammo.getType().getShots())) {
                    ObjectNode bin = bins.addObject();
                    bin.put("slot", slot + 1);
                    bin.put("shots", ammo.getBaseShotsLeft());
                }
                previousMount = mount;
            }
            if (!bins.isEmpty()) {
                ammoNode.set(unit.getLocationAbbr(location), bins);
            }
        }
        if (!ammoNode.isEmpty()) {
            unitNode.set("ammo", ammoNode);
        }
    }
}
