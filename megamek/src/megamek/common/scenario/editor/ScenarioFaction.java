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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;

/**
 * One faction (player) of a scenario, as a view over its node in the scenario tree. Setters change only their own
 * key; the faction's bot settings, objectives, camo and other keys are left as they are.
 */
public final class ScenarioFaction {

    static final String NAME = "name";
    static final String TEAM = "team";
    static final String DEPLOY = "deploy";
    static final String DEPLOY_EDGE = "edge";
    static final String UNITS = "units";
    static final String OBJECTIVES = "objectives";

    private final ObjectNode node;

    ScenarioFaction(ObjectNode node) {
        this.node = node;
    }

    ObjectNode node() {
        return node;
    }

    /** @return the faction name, or an empty string when the file has none */
    public String getName() {
        return node.path(NAME).asText("");
    }

    public void setName(String name) {
        node.put(NAME, name.trim());
    }

    /** @return the team number, or {@code null} when the file gives none */
    @Nullable
    public Integer getTeam() {
        JsonNode teamNode = node.get(TEAM);
        return ((teamNode != null) && teamNode.canConvertToInt()) ? teamNode.asInt() : null;
    }

    /**
     * @param team the team number, or {@code null} to remove the key
     */
    public void setTeam(@Nullable Integer team) {
        if (team == null) {
            node.remove(TEAM);
        } else {
            node.put(TEAM, team);
        }
    }

    /**
     * @return {@code true} when the deployment is missing, a plain edge ({@code deploy: N}) or an edge with offset and
     *       width; {@code false} for a deployment area, which only the file can change for now
     */
    public boolean isDeployEdgeEditable() {
        JsonNode deployNode = node.get(DEPLOY);
        boolean isMissingOrEdgeName = (deployNode == null) || deployNode.isTextual();
        boolean isBlockWithoutArea = (deployNode != null) && deployNode.isObject() && !deployNode.has("area");
        return isMissingOrEdgeName || isBlockWithoutArea;
    }

    /** @return the deploy edge, such as {@code N} or {@code SW (deep)}, or {@code null} when none is given */
    @Nullable
    public String getDeployEdge() {
        JsonNode deployNode = node.get(DEPLOY);
        if (deployNode == null) {
            return null;
        }
        if (deployNode.isTextual()) {
            return deployNode.asText();
        }
        JsonNode edgeNode = deployNode.get(DEPLOY_EDGE);
        return ((edgeNode != null) && edgeNode.isTextual()) ? edgeNode.asText() : null;
    }

    /**
     * Sets the deploy edge. A long-form deployment ({@code deploy: {edge: N, offset: 2}}) keeps its offset and width.
     *
     * @param edge the edge name, or {@code null} to remove the deployment
     */
    public void setDeployEdge(@Nullable String edge) {
        if (!isDeployEdgeEditable()) {
            throw new IllegalStateException("The deployment of " + getName() + " is an area, not an edge");
        }
        JsonNode deployNode = node.get(DEPLOY);
        if (edge == null) {
            node.remove(DEPLOY);
        } else if (deployNode instanceof ObjectNode longForm) {
            longForm.put(DEPLOY_EDGE, edge);
        } else {
            node.put(DEPLOY, edge);
        }
    }

    /** @return the faction's units, in file order */
    public List<ScenarioUnit> getUnits() {
        List<ScenarioUnit> result = new ArrayList<>();
        JsonNode unitsNode = node.get(UNITS);
        if ((unitsNode != null) && unitsNode.isArray()) {
            for (JsonNode unitNode : unitsNode) {
                if (unitNode instanceof ObjectNode unitObject) {
                    result.add(new ScenarioUnit(unitObject));
                }
            }
        }
        return result;
    }

    /**
     * Adds a unit at the end of the faction's unit list.
     *
     * @param fullName the unit's full name (chassis and model)
     * @param id       the unit's scenario id
     *
     * @return the new unit
     */
    public ScenarioUnit addUnit(String fullName, int id) {
        ObjectNode unitNode = unitList().addObject();
        unitNode.put(ScenarioUnit.FULL_NAME, fullName.trim());
        unitNode.put(ScenarioUnit.ID, id);
        return new ScenarioUnit(unitNode);
    }

    /**
     * Adds a copy of a unit, with every key it has, right after it.
     *
     * @param original the unit to copy; must belong to this faction
     * @param newId    the copy's scenario id
     *
     * @return the copy
     */
    public ScenarioUnit duplicateUnit(ScenarioUnit original, int newId) {
        ArrayNode units = unitList();
        int index = indexOf(units, original.node());
        if (index < 0) {
            throw new IllegalArgumentException("The unit is not part of " + getName());
        }
        ObjectNode copy = original.node().deepCopy();
        copy.put(ScenarioUnit.ID, newId);
        units.insert(index + 1, copy);
        return new ScenarioUnit(copy);
    }

    /**
     * @param unit the unit to remove; nothing happens when it is not part of this faction
     */
    public void removeUnit(ScenarioUnit unit) {
        ArrayNode units = unitList();
        int index = indexOf(units, unit.node());
        if (index >= 0) {
            units.remove(index);
        }
    }

    /** @return the objective flags this faction owns, in file order */
    public List<ScenarioObjective> getObjectives() {
        List<ScenarioObjective> result = new ArrayList<>();
        JsonNode objectivesNode = node.get(OBJECTIVES);
        if ((objectivesNode != null) && objectivesNode.isArray()) {
            for (JsonNode objectiveNode : objectivesNode) {
                if (objectiveNode instanceof ObjectNode objectiveObject) {
                    result.add(new ScenarioObjective(objectiveObject));
                }
            }
        }
        return result;
    }

    /**
     * Adds an objective flag at the end of the faction's list.
     *
     * @param name the flag's name
     *
     * @return the new objective, with no hex yet
     */
    public ScenarioObjective addObjective(String name) {
        JsonNode objectivesNode = node.get(OBJECTIVES);
        ArrayNode objectives = (objectivesNode instanceof ArrayNode list) ? list : node.putArray(OBJECTIVES);
        ObjectNode objectiveNode = objectives.addObject();
        objectiveNode.put(ScenarioObjective.NAME, name.trim());
        return new ScenarioObjective(objectiveNode);
    }

    /**
     * @param objective the objective to remove; nothing happens when it is not part of this faction. Removing the
     *                  last one removes the {@code objectives:} key.
     */
    public void removeObjective(ScenarioObjective objective) {
        if (!(node.get(OBJECTIVES) instanceof ArrayNode objectives)) {
            return;
        }
        int index = indexOf(objectives, objective.node());
        if (index >= 0) {
            objectives.remove(index);
        }
        if (objectives.isEmpty()) {
            node.remove(OBJECTIVES);
        }
    }

    private ArrayNode unitList() {
        JsonNode unitsNode = node.get(UNITS);
        if (unitsNode instanceof ArrayNode units) {
            return units;
        }
        return node.putArray(UNITS);
    }

    private static int indexOf(ArrayNode list, JsonNode wanted) {
        for (int index = 0; index < list.size(); index++) {
            if (list.get(index) == wanted) {
                return index;
            }
        }
        return -1;
    }

    /** Two views are equal when they show the same node of the tree, so a list or tree can find a faction again. */
    @Override
    public boolean equals(Object other) {
        return (other instanceof ScenarioFaction otherFaction) && (otherFaction.node == node);
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(node);
    }

    @Override
    public String toString() {
        return getName();
    }
}
