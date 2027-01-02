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
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.Hex;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;
import megamek.common.units.Terrains;

/**
 * The tactical readout for the hex under the mouse, the lines the Commander map shows at its top right: where the hex
 * is, its level and terrain, the units the side sees in it, how far and which way it lies from the selected unit, which
 * selected units can hit it and in what bracket, and how many enemies the side can see could hit it.
 *
 * <p>It tells only what the side may know: units and enemy weapons only of units the side sees, never sensor-only
 * contacts.</p>
 */
public final class HexReadout {

    /** Metres in a hex, BattleTech's scale. */
    public static final int METRES_PER_HEX = 30;

    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;
    private final CommanderSide side;
    private final WeaponReach reach;
    private final EnemyThreat threat;

    /**
     * @param game        the game
     * @param localPlayer the window's own player, whose side's view the readout keeps to
     * @param side        whose units are the player's
     * @param reach       what units' weapons reach, shared with the range bands
     */
    public HexReadout(Supplier<Game> game, Supplier<Player> localPlayer, CommanderSide side, WeaponReach reach) {
        this.game = game;
        this.localPlayer = localPlayer;
        this.side = side;
        this.reach = reach;
        this.threat = new EnemyThreat(game, localPlayer, side, reach);
    }

    /**
     * @param hex      the hex under the mouse
     * @param selected the selected units
     *
     * @return the readout's lines, or empty off the board
     */
    public List<String> lines(@Nullable Coords hex, Collection<Integer> selected) {
        Game current = game.get();
        Board board = current.getBoard();
        if ((hex == null) || (board == null) || !board.contains(hex)) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        lines.add(Messages.getString("Commander.readout.hex", hex.getBoardNum(), hex.getX() + 1, hex.getY() + 1));
        Hex terrain = board.getHex(hex);
        if (terrain != null) {
            lines.add(Messages.getString("Commander.readout.level", terrain.getLevel(), terrainText(terrain)));
        }
        lines.add(Messages.getString("Commander.readout.units", unitsText(current, hex)));
        Entity from = firstSelected(current, selected);
        if ((from != null) && (from.getPosition() != null) && !from.getPosition().equals(hex)) {
            int distance = from.getPosition().distance(hex);
            lines.add(Messages.getString("Commander.readout.from", from.getShortName(), distance,
                  distance * METRES_PER_HEX, String.format("%03d", bearing(from.getPosition(), hex))));
        }
        int reaching = 0;
        WeaponReach.Band best = null;
        List<Entity> units = selectedUnits(current, selected);
        for (Entity unit : units) {
            WeaponReach.Band band = reach.bandsOf(unit, current.getBoard(unit)).get(hex);
            if (band != null) {
                reaching++;
                best = better(best, band);
            }
        }
        if (!units.isEmpty()) {
            lines.add(Messages.getString("Commander.readout.reach", reaching, units.size(),
                  (best == null) ? "-" : best.label()));
        }
        List<EnemyThreat.Reaching> threats = threat.reachingAt(hex);
        WeaponReach.Band worst = threats.isEmpty() ? null : threats.get(0).band();
        lines.add(Messages.getString("Commander.readout.threat", threats.size(), (worst == null) ? "-" : worst.label()));
        // what the side knows of enemies last seen here: the contact report of each lost track
        TrackStore known = tracks;
        if (known != null) {
            for (TrackStore.Track track : known.tracks(TrackStore.State.LAST_KNOWN)) {
                if (track.hex().equals(hex)) {
                    lines.add(Messages.getString("Commander.readout.track", track.ageBadge(current.getCurrentRound()),
                          track.report()));
                }
            }
        }
        return lines;
    }

    private volatile @Nullable TrackStore tracks;

    /**
     * @param tracks from now on, what the side knows of the enemies, for the contact reports of lost tracks
     */
    public void setTracks(TrackStore tracks) {
        this.tracks = tracks;
    }

    /**
     * @return the bearing from one hex to another in degrees, 0 north and clockwise, as a map shows it
     */
    static int bearing(Coords from, Coords to) {
        // hex centres on a flat-topped grid: columns 1.5 sides apart, rows sqrt(3) sides, odd columns half a row down
        double fromX = from.getX() * 1.5;
        double fromY = (from.getY() + ((from.getX() % 2) * 0.5)) * Math.sqrt(3);
        double toX = to.getX() * 1.5;
        double toY = (to.getY() + ((to.getX() % 2) * 0.5)) * Math.sqrt(3);
        double degrees = Math.toDegrees(Math.atan2(toX - fromX, fromY - toY));
        return (int) Math.round((degrees + 360) % 360) % 360;
    }

    private static WeaponReach.Band better(@Nullable WeaponReach.Band known, WeaponReach.Band band) {
        return ((known == null) || (band.ordinal() < known.ordinal())) ? band : known;
    }

    private static String terrainText(Hex hex) {
        List<String> names = new ArrayList<>();
        for (int type : hex.getTerrainTypes()) {
            String name = Terrains.getDisplayName(type, hex.terrainLevel(type));
            if (name != null) {
                names.add(name);
            }
        }
        return names.isEmpty() ? Messages.getString("Commander.readout.clear") : String.join(", ", names);
    }

    private String unitsText(Game current, Coords hex) {
        List<String> names = new ArrayList<>();
        Player player = localPlayer.get();
        for (Entity unit : current.getEntitiesVector(hex, true)) {
            if (EntityVisibilityUtils.onlyDetectedBySensors(player, unit)) {
                names.add(Messages.getString("Minimap.tooltip.sensorReturn"));
            } else if (EntityVisibilityUtils.detectedOrHasVisual(player, current, unit)) {
                names.add(unit.getShortName());
            }
        }
        return names.isEmpty() ? Messages.getString("Commander.readout.none") : String.join(", ", names);
    }

    private static @Nullable Entity firstSelected(Game current, Collection<Integer> selected) {
        for (int unitId : selected) {
            Entity unit = current.getEntity(unitId);
            if (unit != null) {
                return unit;
            }
        }
        return null;
    }

    private static List<Entity> selectedUnits(Game current, Collection<Integer> selected) {
        List<Entity> units = new ArrayList<>();
        for (int unitId : selected) {
            Entity unit = current.getEntity(unitId);
            if ((unit != null) && (unit.getPosition() != null)) {
                units.add(unit);
            }
        }
        return units;
    }
}
