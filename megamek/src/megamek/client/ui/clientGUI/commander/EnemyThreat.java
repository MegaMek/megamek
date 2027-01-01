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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;

/**
 * What the enemy can hit: for each hex, the best range bracket any enemy the player's side sees has on it, and how
 * many of those enemies reach it - each weapon from where its unit stands now, in its own arc, as {@link WeaponReach}
 * works it out.
 *
 * <p>Built only from the enemies the side sees by eye: under double blind one it cannot see, or sees only as a
 * sensor return, adds nothing, so the threat never gives away a hidden unit. It is the threat from where the enemies
 * stand and face now, not where they may move.</p>
 *
 * <p>Worked out again only when an enemy's reach changes: it moves, turns or loses a weapon, or comes in or out of
 * sight.</p>
 */
public final class EnemyThreat {

    /**
     * The threat on one hex.
     *
     * @param best  the best range bracket any seen enemy has on it
     * @param count how many seen enemies reach it
     */
    public record Threat(WeaponReach.Band best, int count) {}

    /**
     * One enemy that reaches a hex.
     *
     * @param enemy the enemy
     * @param band  its best range bracket on the hex
     */
    public record Reaching(Entity enemy, WeaponReach.Band band) {}

    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;
    private final CommanderSide side;
    private final WeaponReach reach;
    // the reaches the union was built from, by identity: WeaponReach hands back the same map until a unit's reach
    // changes
    private List<Map<Coords, WeaponReach.Band>> builtFrom = List.of();
    private Map<Coords, Threat> union = Map.of();

    /**
     * @param game        the game
     * @param localPlayer the Commander window's own player, whose side's sight the threat keeps to
     * @param side        who is the enemy
     * @param reach       what units' weapons reach, shared with the range bands
     */
    public EnemyThreat(Supplier<Game> game, Supplier<Player> localPlayer, CommanderSide side, WeaponReach reach) {
        this.game = game;
        this.localPlayer = localPlayer;
        this.side = side;
        this.reach = reach;
    }

    /**
     * @return the threat on every hex some seen enemy reaches; the same map until an enemy's reach changes
     */
    public synchronized Map<Coords, Threat> union() {
        Game current = game.get();
        List<Map<Coords, WeaponReach.Band>> reaches = new ArrayList<>();
        for (Entity enemy : seenEnemies(current)) {
            Map<Coords, WeaponReach.Band> bands = reach.bandsOf(enemy, current.getBoard(enemy));
            if (!bands.isEmpty()) {
                reaches.add(bands);
            }
        }
        if (!sameMaps(reaches, builtFrom)) {
            union = unionOf(reaches);
            builtFrom = reaches;
        }
        return union;
    }

    /**
     * @param hex a hex
     *
     * @return the seen enemies that reach it, the one with the best bracket first
     */
    public List<Reaching> reachingAt(@Nullable Coords hex) {
        if (hex == null) {
            return List.of();
        }
        Game current = game.get();
        List<Reaching> reaching = new ArrayList<>();
        for (Entity enemy : seenEnemies(current)) {
            WeaponReach.Band band = reach.bandsOf(enemy, current.getBoard(enemy)).get(hex);
            if (band != null) {
                reaching.add(new Reaching(enemy, band));
            }
        }
        reaching.sort(Comparator.comparing(Reaching::band));
        return reaching;
    }

    /**
     * @return the enemies the side sees by eye, on the board and not destroyed
     */
    List<Entity> seenEnemies(Game current) {
        Player player = localPlayer.get();
        List<Entity> seen = new ArrayList<>();
        for (Entity unit : current.getEntitiesVector()) {
            if (side.isEnemy(unit) && (unit.getPosition() != null) && !unit.isDestroyed() && !unit.isDoomed()
                  && EntityVisibilityUtils.detectedOrHasVisual(player, current, unit)
                  && !EntityVisibilityUtils.onlyDetectedBySensors(player, unit)) {
                seen.add(unit);
            }
        }
        return seen;
    }

    static Map<Coords, Threat> unionOf(List<Map<Coords, WeaponReach.Band>> reaches) {
        Map<Coords, Threat> threats = new HashMap<>();
        for (Map<Coords, WeaponReach.Band> bands : reaches) {
            for (Map.Entry<Coords, WeaponReach.Band> hex : bands.entrySet()) {
                threats.merge(hex.getKey(), new Threat(hex.getValue(), 1), (before, added) -> new Threat(
                      (added.best().ordinal() < before.best().ordinal()) ? added.best() : before.best(),
                      before.count() + 1));
            }
        }
        return Collections.unmodifiableMap(threats);
    }

    private static boolean sameMaps(List<Map<Coords, WeaponReach.Band>> first,
          List<Map<Coords, WeaponReach.Band>> second) {
        if (first.size() != second.size()) {
            return false;
        }
        for (int index = 0; index < first.size(); index++) {
            if (first.get(index) != second.get(index)) {
                return false;
            }
        }
        return true;
    }
}
