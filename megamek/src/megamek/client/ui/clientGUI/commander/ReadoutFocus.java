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
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;

/**
 * Which unit the Commander map's unit readout shows: the unit under the mouse, friend or foe; else the enemy last
 * clicked; else the first selected unit. Where a hex holds several units the side can see, Tab steps through them.
 * Only units the side can see count, so the readout never tells of a hidden one.
 */
public final class ReadoutFocus {

    /**
     * The unit to read out, and where it stands among the units the side sees in its hex.
     *
     * @param unitId the unit
     * @param place  its place among the units in its hex, from 1
     * @param count  how many units the side sees in that hex
     */
    public record Subject(int unitId, int place, int count) {}

    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;
    private volatile @Nullable Integer inspected;
    private volatile int step;
    private volatile @Nullable Coords steppedHex;

    /**
     * @param game        the game
     * @param localPlayer the window's own player, whose side's view counts
     */
    public ReadoutFocus(Supplier<Game> game, Supplier<Player> localPlayer) {
        this.game = game;
        this.localPlayer = localPlayer;
    }

    /**
     * @param unitId the enemy clicked, read out until another click; {@code null} to read out the selection again
     */
    public void inspect(@Nullable Integer unitId) {
        inspected = unitId;
        step = 0;
    }

    /**
     * Steps to the next unit in the hex being read out, as Tab does.
     */
    public void next() {
        step++;
    }

    /**
     * @param hoveredHex the hex under the mouse, or {@code null}
     * @param hoveredUnit the unit drawn under the mouse, or {@code null}
     * @param selected   the selected units
     *
     * @return the unit to read out, or {@code null} for none
     */
    public @Nullable Subject subject(@Nullable Coords hoveredHex, @Nullable Integer hoveredUnit,
          Collection<Integer> selected) {
        Game current = game.get();
        Entity base = seen(current, hoveredUnit);
        if ((base == null) && (hoveredHex != null)) {
            List<Entity> there = seenIn(current, hoveredHex);
            base = there.isEmpty() ? null : there.get(0);
        }
        if (base == null) {
            base = seen(current, inspected);
        }
        if (base == null) {
            for (int unitId : selected) {
                base = seen(current, unitId);
                if (base != null) {
                    break;
                }
            }
        }
        if ((base == null) || (base.getPosition() == null)) {
            return (base == null) ? null : new Subject(base.getId(), 1, 1);
        }
        List<Entity> inHex = seenIn(current, base.getPosition());
        if (!Objects.equals(steppedHex, base.getPosition())) {
            // a new hex starts with the unit the mouse, the click or the selection points at
            steppedHex = base.getPosition();
            step = 0;
        }
        int start = Math.max(0, inHex.indexOf(base));
        int index = inHex.isEmpty() ? 0 : Math.floorMod(start + step, inHex.size());
        Entity shown = inHex.isEmpty() ? base : inHex.get(index);
        return new Subject(shown.getId(), index + 1, Math.max(1, inHex.size()));
    }

    private @Nullable Entity seen(Game current, @Nullable Integer unitId) {
        if (unitId == null) {
            return null;
        }
        Entity unit = current.getEntity(unitId);
        return ((unit != null) && isSeen(current, unit)) ? unit : null;
    }

    private List<Entity> seenIn(Game current, Coords hex) {
        List<Entity> units = new ArrayList<>();
        for (Entity unit : current.getEntitiesVector(hex, true)) {
            if (isSeen(current, unit)) {
                units.add(unit);
            }
        }
        units.sort(Comparator.comparingInt(Entity::getId));
        return units;
    }

    private boolean isSeen(Game current, Entity unit) {
        Player player = localPlayer.get();
        return !unit.isDestroyed() && EntityVisibilityUtils.detectedOrHasVisual(player, current, unit);
    }
}
