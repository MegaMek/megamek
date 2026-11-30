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

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;

/**
 * One unit of a scenario faction, as a view over its node in the scenario tree. Setters change only their own key;
 * every other key the unit has (damage, crew, ammo and so on) is left as it is.
 */
public final class ScenarioUnit {

    static final String FULL_NAME = "fullname";
    static final String ID = "id";
    static final String AT = "at";
    static final String X = "x";
    static final String Y = "y";
    static final String FACING = "facing";
    static final String DEPLOYMENT_ROUND = "deploymentround";
    static final String STATUS = "status";
    static final String OFFBOARD = "offboard";
    static final String DAMAGE = "damage";

    /** The unit states a scenario can set with the {@code status:} key. */
    public enum Status {
        PRONE, HIDDEN, SHUTDOWN, HULLDOWN;

        /** @return the word used in the scenario file */
        public String fileWord() {
            return name().toLowerCase(Locale.ROOT);
        }

        @Nullable
        static Status fromFileWord(@Nullable String word) {
            if (word == null) {
                return null;
            }
            for (Status status : values()) {
                if (status.fileWord().equalsIgnoreCase(word.trim())) {
                    return status;
                }
            }
            return null;
        }
    }

    /**
     * The starting damage a scenario can ask for with the {@code damage:} key: the levels of the Pre-Existing Damage
     * Table that the GM tools also offer, or a roll on that table. The damage itself is rolled when the game loads.
     */
    public enum DamageLevel {
        NONE, LIGHT, MODERATE, HEAVY, RANDOM;

        /** @return the word used in the scenario file */
        public String fileWord() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final ObjectNode node;

    ScenarioUnit(ObjectNode node) {
        this.node = node;
    }

    ObjectNode node() {
        return node;
    }

    /** @return the unit's full name (chassis and model), or an empty string when the file has none */
    public String getFullName() {
        return node.path(FULL_NAME).asText("");
    }

    public void setFullName(String fullName) {
        node.put(FULL_NAME, fullName.trim());
    }

    /** @return the unit's scenario id, or {@code null} when the file gives none */
    @Nullable
    public Integer getId() {
        JsonNode idNode = node.get(ID);
        return ((idNode != null) && idNode.canConvertToInt()) ? idNode.asInt() : null;
    }

    /**
     * @param id the scenario id, or {@code null} to remove it
     */
    public void setId(@Nullable Integer id) {
        if (id == null) {
            node.remove(ID);
        } else {
            node.put(ID, id);
        }
    }

    /**
     * @return the hex the unit starts on, using the file's 1-based numbers (hex 0816 is {@code (8, 16)}), or
     *       {@code null} when the unit has no {@code at:} key or one the editor cannot read
     */
    @Nullable
    public HexPosition getPosition() {
        JsonNode atNode = node.get(AT);
        if (atNode == null) {
            return null;
        }
        if (atNode.isArray() && (atNode.size() == 2) && atNode.get(0).canConvertToInt()
              && atNode.get(1).canConvertToInt()) {
            return new HexPosition(atNode.get(0).asInt(), atNode.get(1).asInt());
        }
        if (atNode.isObject() && atNode.path(X).canConvertToInt() && atNode.path(Y).canConvertToInt()) {
            return new HexPosition(atNode.get(X).asInt(), atNode.get(Y).asInt());
        }
        return null;
    }

    /**
     * Sets the start hex. When the file uses the long form ({@code at: {x: 8, y: 16, board: 1}}), only {@code x} and
     * {@code y} change, so the board stays as written.
     *
     * @param position the start hex, or {@code null} to remove the unit from the board
     */
    public void setPosition(@Nullable HexPosition position) {
        if (position == null) {
            node.remove(AT);
            return;
        }
        JsonNode atNode = node.get(AT);
        if (atNode instanceof ObjectNode longForm) {
            longForm.put(X, position.x());
            longForm.put(Y, position.y());
        } else {
            ArrayNode shortForm = node.putArray(AT);
            shortForm.add(position.x());
            shortForm.add(position.y());
        }
    }

    /** @return {@code true} when the unit starts off the board ({@code offboard:} key) */
    public boolean isOffBoard() {
        return node.has(OFFBOARD);
    }

    /** @return the facing, 0 (north) to 5 (north-west), or {@code null} when the file gives none */
    @Nullable
    public Integer getFacing() {
        JsonNode facingNode = node.get(FACING);
        return ((facingNode != null) && facingNode.isInt()) ? facingNode.asInt() : null;
    }

    /**
     * @param facing 0 (north) to 5 (north-west), or {@code null} to remove the key
     */
    public void setFacing(@Nullable Integer facing) {
        if (facing == null) {
            node.remove(FACING);
        } else if ((facing < 0) || (facing > 5)) {
            throw new IllegalArgumentException("Facing must be 0 to 5, was " + facing);
        } else {
            node.put(FACING, facing);
        }
    }

    /** @return the round the unit arrives in, or 0 when it is there from the start */
    public int getDeploymentRound() {
        return node.path(DEPLOYMENT_ROUND).asInt(0);
    }

    /**
     * @param round the arrival round; 0 or less removes the key, so the unit is there from the start
     */
    public void setDeploymentRound(int round) {
        if (round <= 0) {
            node.remove(DEPLOYMENT_ROUND);
        } else {
            node.put(DEPLOYMENT_ROUND, round);
        }
    }

    /**
     * @return the starting damage level, or {@code null} when the unit has no {@code damage:} key or one the editor
     *       does not know
     */
    @Nullable
    public DamageLevel getDamageLevel() {
        String word = node.path(DAMAGE).asText("").trim();
        for (DamageLevel level : DamageLevel.values()) {
            if (level.fileWord().equalsIgnoreCase(word)) {
                return level;
            }
        }
        return null;
    }

    /**
     * @param level the starting damage level, or {@code null} to remove the key
     */
    public void setDamageLevel(@Nullable DamageLevel level) {
        if (level == null) {
            node.remove(DAMAGE);
        } else {
            node.put(DAMAGE, level.fileWord());
        }
    }

    /** @return the states the unit starts in; words the editor does not know are left out */
    public Set<Status> getStatus() {
        Set<Status> result = EnumSet.noneOf(Status.class);
        JsonNode statusNode = node.get(STATUS);
        if (statusNode == null) {
            return result;
        }
        if (statusNode.isArray()) {
            for (JsonNode entry : statusNode) {
                addKnownStatus(result, entry.asText(null));
            }
        } else if (statusNode.isTextual()) {
            addKnownStatus(result, statusNode.asText());
        }
        return result;
    }

    /**
     * Writes the start states as a list, or removes the key when there are none.
     *
     * @param status the states the unit starts in
     */
    public void setStatus(Set<Status> status) {
        if (status.isEmpty()) {
            node.remove(STATUS);
            return;
        }
        ArrayNode statusList = node.putArray(STATUS);
        for (Status entry : EnumSet.copyOf(status)) {
            statusList.add(entry.fileWord());
        }
    }

    private static void addKnownStatus(Set<Status> result, @Nullable String word) {
        Status status = Status.fromFileWord(word);
        if (status != null) {
            result.add(status);
        }
    }

    /** Two views are equal when they show the same node of the tree, so a list or tree can find a unit again. */
    @Override
    public boolean equals(Object other) {
        return (other instanceof ScenarioUnit otherUnit) && (otherUnit.node == node);
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(node);
    }

    @Override
    public String toString() {
        Integer id = getId();
        return (id == null) ? getFullName() : (id + " " + getFullName());
    }
}
