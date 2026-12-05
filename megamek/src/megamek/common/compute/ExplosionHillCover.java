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
package megamek.common.compute;

import java.util.List;

import jakarta.annotation.Nullable;
import megamek.common.Hex;
import megamek.common.Report;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;

/**
 * Decides whether a hill shields a unit from an area-effect explosion.
 *
 * <p>TO:AR p.76 (Engine Explosions) resolves hills the way artillery does (TO:AR p.152, Levels (Hills)): if a hex on
 * the line between the blast hex and the unit's hex is higher than both the blast hex's ground level and the unit's
 * highest point, the unit takes no damage. Booby traps (TO:AUE p.109) are resolved like an artillery blast and use the
 * same rule.</p>
 *
 * <p>Only the ground level of a hex counts. Buildings between the blast and the unit follow a different rule (they
 * absorb damage) and are not handled here.</p>
 */
public final class ExplosionHillCover {
    private static final MMLogger LOGGER = MMLogger.create(ExplosionHillCover.class);

    /** Report: a hill shields a unit from an explosion. */
    private static final int REPORT_SHIELDED_BY_HILL = 6547;

    private ExplosionHillCover() {}

    /**
     * Checks whether a hill shields a unit from an explosion and, if so, builds the report that says so.
     *
     * @param board              the board the explosion and the unit are on
     * @param blastPosition      the hex the explosion happens in
     * @param unit               the unit that would take damage
     * @param unitPosition       the hex the unit is in (its transport's hex, for a carried unit)
     * @param unitRelativeHeight the height of the unit's highest point above the ground of its hex (its transport's,
     *                           for a carried unit)
     *
     * @return the report for a shielded unit, which then takes no damage, or {@code null} if the unit is not shielded
     */
    public static @Nullable Report shieldedByHillReport(Board board, Coords blastPosition, Entity unit,
          Coords unitPosition, int unitRelativeHeight) {
        Coords hill = findShieldingHill(board, blastPosition, unitPosition, unitRelativeHeight);
        if (hill == null) {
            return null;
        }
        Report report = new Report(REPORT_SHIELDED_BY_HILL);
        report.subject = unit.getId();
        report.indent(2);
        report.addDesc(unit);
        report.add(hill.getBoardNum());
        return report;
    }

    /**
     * Finds a hill that shields a unit from an explosion. When the line runs along a hexside, a hill in either hex of
     * the pair shields the unit.
     *
     * @param board              the board the explosion and the unit are on
     * @param blastPosition      the hex the explosion happens in
     * @param unitPosition       the hex the unit is in
     * @param unitRelativeHeight the height of the unit's highest point above the ground of its hex, as given by
     *                           {@code Entity.relHeight()}
     *
     * @return the hex of the shielding hill, or {@code null} if nothing shields the unit (also when the unit is in the
     *       blast hex or a hex next to it, or either hex is off the board)
     */
    public static @Nullable Coords findShieldingHill(Board board, Coords blastPosition, Coords unitPosition,
          int unitRelativeHeight) {
        Hex blastHex = board.getHex(blastPosition);
        Hex unitHex = board.getHex(unitPosition);
        if ((blastHex == null) || (unitHex == null)) {
            LOGGER.debug("[ExplosionCover] No cover check: blast hex {} or unit hex {} is not on the board",
                  blastPosition.getBoardNum(), unitPosition.getBoardNum());
            return null;
        }

        int blastGroundLevel = blastHex.getLevel();
        int unitTopLevel = unitHex.getLevel() + unitRelativeHeight;

        List<Coords> line = Coords.intervening(blastPosition, unitPosition, true);
        for (Coords between : line) {
            if (isShieldingHill(board, between, blastPosition, unitPosition, blastGroundLevel, unitTopLevel)) {
                LOGGER.info("[ExplosionCover] Hill in {} (level {}) shields {} (top at level {}) from the blast in {}"
                            + " (ground level {})", between.getBoardNum(), board.getHex(between).getLevel(),
                      unitPosition.getBoardNum(), unitTopLevel, blastPosition.getBoardNum(), blastGroundLevel);
                return between;
            }
        }
        LOGGER.info("[ExplosionCover] No hill between the blast in {} (ground level {}) and {} (top at level {}) is"
              + " higher than both", blastPosition.getBoardNum(), blastGroundLevel, unitPosition.getBoardNum(),
              unitTopLevel);
        return null;
    }

    private static boolean isShieldingHill(Board board, Coords between, Coords blastPosition, Coords unitPosition,
          int blastGroundLevel, int unitTopLevel) {
        boolean isEndHex = between.equals(blastPosition) || between.equals(unitPosition);
        if (isEndHex) {
            return false;
        }
        Hex hex = board.getHex(between);
        if (hex == null) {
            return false;
        }
        int hillLevel = hex.getLevel();
        return (hillLevel > blastGroundLevel) && (hillLevel > unitTopLevel);
    }
}
