/*
 * Copyright (C) 2021-2026 The MegaMek Team. All Rights Reserved.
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

package megamek.common.force;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import jakarta.annotation.Nullable;
import megamek.common.PlainNames;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.icons.Camouflage;
import megamek.common.interfaces.ForceAssignable;

/**
 * A representation of a force or part of a force. Very similar to MHQ's Force. A Force in MM belongs to a player. It
 * can hold units of the owner's team.
 *
 * @author Simon
 */
public final class Force implements Serializable {

    @Serial
    private static final long serialVersionUID = -3870731687743542253L;

    public static final int NO_FORCE = -1;

    private String name;
    private int id;
    private Camouflage camouflage;
    private int ownerId = -1;
    private int parent = NO_FORCE;
    /** Where this force sits among its owner's top-level forces; unused while it is a sub force. */
    private int position;
    private ArrayList<Integer> entities = new ArrayList<>();
    private ArrayList<Integer> subForces = new ArrayList<>();

    /**
     * Creates a top-level (no parent) force
     */
    public Force(final String name, final int id, final Camouflage camouflage, final Player owner) {
        this(name, id, camouflage);
        Objects.requireNonNull(owner);
        ownerId = owner.getId();
    }

    /**
     * Creates a sub force.
     */
    public Force(final String name, final int id, final Camouflage camouflage, final Force parent) {
        this(name, id, camouflage);
        setParent(parent.getId());
        setOwnerId(parent.getOwnerId());
    }

    /**
     * Creates a force with name n and id nId. Without either a parent or owner this force is a stub and should not be
     * added to a Forces object. Used to parse the forceString, e.g. when loading a MUL.
     */
    public Force(final String name, final int id, final Camouflage camouflage) {
        setName(Objects.requireNonNull(name));
        setId(id);
        setCamouflage(camouflage);
    }

    /**
     * Creates a force object that is not integrated into any forces. Used to send a new force to the server. In other
     * cases, use Forces.add.
     */
    public static Force createSubforce(String name, Force fParent) {
        return new Force(name, -1, new Camouflage(), fParent);
    }

    /**
     * Creates a force object that is not integrated into any forces. Used to send a new force to the server. In other
     * cases, use Forces.add.
     */
    public static Force createToplevelForce(String name, Player owner) {
        return new Force(name, -1, new Camouflage(), owner);
    }

    /**
     * Received and loaded objects bypass the setters, so their names are cleaned here.
     *
     * @return this force
     */
    @Serial
    private Object readResolve() {
        name = PlainNames.clean(name);
        return this;
    }

    public String getName() {
        return name;
    }

    public void setName(String n) {
        name = PlainNames.clean(n);
    }

    public int getId() {
        return id;
    }

    /** Changes the id of this force to newId. */
    void setId(int newId) {
        id = newId;
    }

    public Camouflage getCamouflage() {
        return camouflage;
    }

    public Camouflage getCamouflageOrElse(final Game game, final Camouflage camouflage) {
        return getCamouflage().hasDefaultCategory()
              ? ((getParentId() == NO_FORCE) ? camouflage : getParent(game).getCamouflageOrElse(game, camouflage))
              : getCamouflage();
    }

    public void setCamouflage(final Camouflage camouflage) {
        this.camouflage = camouflage;
    }

    /** Returns the player ID of the owner of this force. */
    public int getOwnerId() {
        return ownerId;
    }

    void setOwnerId(int newOwner) {
        ownerId = newOwner;
    }

    /** Returns the Force ID of this force's parent force; -1 if top-level. */
    public int getParentId() {
        return parent;
    }

    public @Nullable Force getParent(final Game game) {
        return game.getForces().getForce(getParentId());
    }

    void setParent(int newParentId) {
        parent = newParentId;
    }

    public boolean isTopLevel() {
        return parent == NO_FORCE;
    }

    /**
     * Returns where this force sits among its owner's top-level forces, lowest first. Forces with the same position,
     * such as all forces of a save made before the order was stored, are listed by id.
     */
    public int getPosition() {
        return position;
    }

    void setPosition(int newPosition) {
        position = newPosition;
    }

    public int subForceCount() {
        return subForces.size();
    }

    public int entityCount() {
        return entities.size();
    }

    /**
     * Returns the number of direct children of this force, i.e. the number of direct members + the number of direct
     * subForces.
     */
    public int getChildCount() {
        return entities.size() + subForces.size();
    }

    /** Returns true if the force contains neither units nor subForces. */
    public boolean isEmpty() {
        return getChildCount() == 0;
    }

    /**
     * Returns the id of the entity at the provided index from the list of direct members of this force (not subForces).
     * Indices outside 0 ... entityCount() - 1 will result in an exception.
     */
    public int getEntityId(int index) {
        return entities.get(index);
    }

    /**
     * Returns the id of the force at the provided index from the list of subForces of this force. Indices outside 0 ...
     * subForceCount() - 1 will result in an exception.
     */
    public int getSubForceId(int index) {
        return subForces.get(index);
    }

    /**
     * Returns true if the provided unit is among the force's direct members. Does NOT check if the unit is part of any
     * sub force.
     */
    @Deprecated(since = "0.51.0", forRemoval = true)
    public boolean containsEntity(ForceAssignable unit) {
        return containsEntity(unit.getId());
    }

    /**
     * Returns true if the provided entity is among the force's direct members. Does NOT check if the entity is part of
     * any sub force.
     */
    public boolean containsEntity(int id) {
        return entities.contains(id);
    }

    /**
     * Returns the index of the provided unit in the list of direct members of this force. Returns -1 if the unit is no
     * direct member of this force.
     */
    public int entityIndex(ForceAssignable unit) {
        return entities.indexOf(unit.getId());
    }

    /**
     * Returns true if the provided force is among this force's direct subForces.
     */
    public boolean containsSubForce(Force force) {
        return subForces.contains(force.getId());
    }

    /**
     * Returns the index of the provided force in the list of direct subForces of this force. Returns -1 if the force is
     * no direct sub force of this force.
     */
    public int subForceIndex(Force force) {
        return subForces.indexOf(force.getId());
    }

    void addSubForce(Force subForce) {
        subForces.add(subForce.getId());
    }

    public List<Integer> getEntities() {
        return Collections.unmodifiableList(entities);
    }

    public List<Integer> getSubForces() {
        return Collections.unmodifiableList(subForces);
    }

    void addEntity(ForceAssignable unit) {
        entities.add(unit.getId());
    }

    void removeEntity(ForceAssignable unit) {
        entities.remove((Integer) unit.getId());
    }

    /** Removes the given id from the list of subordinated entities. */
    void removeEntity(int id) {
        entities.remove((Integer) id);
    }

    /** Removes the given id from the list of (direct) subForces. */
    void removeSubForce(int id) {
        subForces.remove((Integer) id);
    }

    @Override
    protected Force clone() {
        Force clone = new Force(name, id, camouflage.clone());
        clone.parent = parent;
        clone.ownerId = ownerId;
        clone.position = position;
        clone.subForces = new ArrayList<>(subForces);
        clone.entities = new ArrayList<>(entities);
        return clone;
    }

    @Override
    public String toString() {
        List<String> en = entities.stream().map(e -> Integer.toString(e)).collect(Collectors.toList());
        List<String> sf = subForces.stream().map(e -> Integer.toString(e)).collect(Collectors.toList());
        return name + ": [" + id + "]; Parent: " + parent + "; Entities: "
              + String.join(",", en) + "; Sub forces: " + String.join(",", sf)
              + "; Owner: " + ownerId + "; Position: " + position;
    }

    /** Moves up the given entityId by one position if possible. Returns true when an actual change occurred. */
    boolean moveUp(int unitId) {
        if (!containsEntity(unitId)) {
            return false;
        }
        int index = entities.indexOf(unitId);
        if (index > 0) {
            Collections.swap(entities, index, index - 1);
            return true;
        }
        return false;
    }

    /** Moves down the given unitId by one position if possible. Returns true when an actual change occurred. */
    boolean moveDown(int unitId) {
        if (!containsEntity(unitId)) {
            return false;
        }
        int index = entities.indexOf(unitId);
        if (index < entities.size() - 1) {
            Collections.swap(entities, index, index + 1);
            return true;
        }
        return false;
    }

    /** Moves up the given sub force by one position if possible. Returns true when an actual change occurred. */
    boolean moveUp(Force subforce) {
        if (!containsSubForce(subforce)) {
            return false;
        }
        int index = subForces.indexOf(subforce.getId());
        if (index > 0) {
            Collections.swap(subForces, index, index - 1);
            return true;
        }
        return false;
    }

    /** Moves down the given sub force by one position if possible. Returns true when an actual change occurred. */
    boolean moveDown(Force subforce) {
        if (!containsSubForce(subforce)) {
            return false;
        }
        int index = subForces.indexOf(subforce.getId());
        if (index < subForces.size() - 1) {
            Collections.swap(subForces, index, index + 1);
            return true;
        }
        return false;
    }

    /**
     * Moves the given unit to the given place among this force's units, 0 being the first. A place past either end
     * means that end. Returns {@code true} when an actual change occurred.
     */
    boolean moveEntityTo(int unitId, int index) {
        return moveTo(entities, unitId, index);
    }

    /**
     * Moves the given sub force to the given place among this force's sub forces, 0 being the first. A place past
     * either end means that end. Returns {@code true} when an actual change occurred.
     */
    boolean moveSubForceTo(Force subForce, int index) {
        return moveTo(subForces, subForce.getId(), index);
    }

    private static boolean moveTo(List<Integer> ids, int id, int index) {
        int currentIndex = ids.indexOf(id);
        if (currentIndex < 0) {
            return false;
        }
        int targetIndex = Math.clamp(index, 0, ids.size() - 1);
        if (targetIndex == currentIndex) {
            return false;
        }
        ids.remove(currentIndex);
        ids.add(targetIndex, id);
        return true;
    }
}
