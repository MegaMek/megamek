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
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;
import megamek.common.units.Entity;

/**
 * Writes what ties units together, using the top-level keys a V2 scenario file already reads: {@code c3:} for C3
 * networks and {@code transports:} for units that start carried by another unit.
 */
final class ScenarioLinksWriter {

    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private ScenarioLinksWriter() {}

    /**
     * @param units   every unit that is written to the scenario
     * @param idShift what is added to a unit's game id to get its id in the file
     *
     * @return the {@code c3:} list, or {@code null} when no two units are linked
     */
    @Nullable
    static ArrayNode c3Networks(List<Entity> units, int idShift) {
        Map<Integer, List<Integer>> slavesByMaster = new TreeMap<>();
        Map<String, List<Integer>> membersByNetwork = new TreeMap<>();
        List<Integer> companyMasters = new ArrayList<>();
        for (Entity unit : units) {
            Entity master = unit.getC3Master();
            boolean hasOtherUnitAsMaster = (master != null) && (master.getId() != unit.getId());
            boolean hasMasterInFile = hasOtherUnitAsMaster && units.contains(master);
            if (hasMasterInFile) {
                slavesByMaster.computeIfAbsent(master.getId(), masterId -> new ArrayList<>()).add(unit.getId() + idShift);
                if (unit.hasC3M() && !companyMasters.contains(master.getId())) {
                    companyMasters.add(master.getId());
                }
            } else if (unit.hasNhC3() && (unit.getC3NetId() != null)) {
                membersByNetwork.computeIfAbsent(unit.getC3NetId(), networkId -> new ArrayList<>())
                      .add(unit.getId() + idShift);
            }
        }
        ArrayNode networks = NODES.arrayNode();
        // a company master's own network first, so its lance masters are linked before their lances
        for (int masterId : companyMasters) {
            networks.add(standardNetwork(masterId + idShift, slavesByMaster.remove(masterId)));
        }
        for (Map.Entry<Integer, List<Integer>> network : slavesByMaster.entrySet()) {
            networks.add(standardNetwork(network.getKey() + idShift, network.getValue()));
        }
        for (List<Integer> members : membersByNetwork.values()) {
            if (members.size() > 1) {
                ArrayNode memberList = networks.addArray();
                for (int member : members) {
                    memberList.add(member);
                }
            }
        }
        return networks.isEmpty() ? null : networks;
    }

    private static ObjectNode standardNetwork(int masterId, List<Integer> connected) {
        ObjectNode network = NODES.objectNode();
        network.put("c3m", masterId);
        ArrayNode connectedList = network.putArray("connected");
        for (int unitId : connected) {
            connectedList.add(unitId);
        }
        return network;
    }

    /**
     * @param units   every unit that is written to the scenario
     * @param idShift what is added to a unit's game id to get its id in the file
     *
     * @return the {@code transports:} map from each carrier to the units it carries, or {@code null} when no unit
     *       starts carried
     */
    @Nullable
    static ObjectNode transports(List<Entity> units, int idShift) {
        Map<Integer, List<Integer>> carriedByCarrier = new TreeMap<>();
        for (Entity unit : units) {
            int carrierId = unit.getTransportId();
            if (carrierId != Entity.NONE) {
                carriedByCarrier.computeIfAbsent(carrierId + idShift, carrier -> new ArrayList<>())
                      .add(unit.getId() + idShift);
            }
        }
        if (carriedByCarrier.isEmpty()) {
            return null;
        }
        ObjectNode transports = NODES.objectNode();
        for (Map.Entry<Integer, List<Integer>> carrier : carriedByCarrier.entrySet()) {
            ArrayNode carried = transports.putArray(String.valueOf(carrier.getKey()));
            for (int unitId : carrier.getValue()) {
                carried.add(unitId);
            }
        }
        return transports;
    }
}
