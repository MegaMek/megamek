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
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * The units the player has selected in the Commander window, by ID, in the order they were picked. The map, the unit
 * list and the order sender all read it; only the input classes change it. Listeners hear of every change so the map
 * and list repaint at once.
 *
 * <p>The selection itself does not decide who may be selected: callers pass only units the {@link CommanderSide}
 * allows, and {@link #retainOnly} drops any that have since been destroyed.</p>
 */
public final class UnitSelection {

    private final LinkedHashSet<Integer> selectedIds = new LinkedHashSet<>();
    private final List<Runnable> listeners = new ArrayList<>();

    /**
     * @param listener told after every change
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /**
     * @return the selected unit IDs, in the order they were picked
     */
    public Set<Integer> getIds() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(selectedIds));
    }

    public boolean contains(int unitId) {
        return selectedIds.contains(unitId);
    }

    public boolean isEmpty() {
        return selectedIds.isEmpty();
    }

    public int size() {
        return selectedIds.size();
    }

    /**
     * Selects exactly these units.
     */
    public void replace(Collection<Integer> unitIds) {
        if (List.copyOf(selectedIds).equals(List.copyOf(new LinkedHashSet<>(unitIds)))) {
            return;
        }
        selectedIds.clear();
        selectedIds.addAll(unitIds);
        changed();
    }

    /**
     * Adds these units to the selection.
     */
    public void add(Collection<Integer> unitIds) {
        if (selectedIds.addAll(unitIds)) {
            changed();
        }
    }

    /**
     * Adds the unit if it is not selected, or takes it out if it is.
     */
    public void toggle(int unitId) {
        if (!selectedIds.remove(unitId)) {
            selectedIds.add(unitId);
        }
        changed();
    }

    /**
     * Selects nothing.
     */
    public void clear() {
        if (!selectedIds.isEmpty()) {
            selectedIds.clear();
            changed();
        }
    }

    /**
     * Drops every selected unit that no longer passes the test, such as one destroyed since it was picked.
     *
     * @param keep the test a unit ID must pass to stay selected
     */
    public void retainOnly(IntPredicate keep) {
        if (selectedIds.removeIf(unitId -> !keep.test(unitId))) {
            changed();
        }
    }

    private void changed() {
        for (Runnable listener : List.copyOf(listeners)) {
            listener.run();
        }
    }
}
