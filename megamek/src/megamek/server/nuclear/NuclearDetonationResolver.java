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
package megamek.server.nuclear;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Vector;

import megamek.common.Report;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.game.Game;
import megamek.common.interfaces.IEntityRemovalConditions;
import megamek.common.planetaryConditions.Atmosphere;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;
import megamek.server.totalWarfare.TWGameManager;

/**
 * Resolves the detonation of a nuclear weapon on a ground map: the crater, the blast, the terrain damage and the
 * secondary effects (IO:AE pp. 164-166).
 */
public class NuclearDetonationResolver {
    private static final MMLogger LOGGER = MMLogger.create(NuclearDetonationResolver.class);

    private final TWGameManager gameManager;
    private final Game game;

    /**
     * @param gameManager the game manager running the game the detonation happens in
     */
    public NuclearDetonationResolver(TWGameManager gameManager) {
        this.gameManager = gameManager;
        this.game = gameManager.getGame();
    }

    /**
     * The crater annihilates what is on the ground. Aircraft and flying VTOLs and WiGEs over it are not in it; the
     * blast height decides whether the blast reaches them (HammerGS, 2026-10-30).
     *
     * @param entity the unit over a crater hex
     *
     * @return {@code true} if the unit is airborne and the crater does not destroy it
     */
    static boolean isAboveTheCrater(Entity entity) {
        // isAirborne() is only true for aerospace units, so a flying VTOL or WiGE needs its own check
        return entity.isAirborne() || entity.isAirborneVTOLorWIGE();
    }

    /**
     * Resolves a detonation. Only the units, terrain and buildings on Ground Zero's board are touched: a nuke at 0606
     * on one ground map does not hit a Mek at 0606 on another. When that ground map lies inside a Low-Altitude Map,
     * the blast also sweeps the airborne units there, from the low-altitude hex that holds the ground map (IO:AE
     * p.166). A detonation on a Low-Altitude Map itself makes no crater, terrain damage or fires; only the airborne
     * units there are struck.
     *
     * @param position the Ground Zero hex
     * @param boardId  the board Ground Zero is on
     * @param profile  the detonation's damage, radii and crater depth
     * @param vDesc    a vector that contains the output report
     *
     * @return the number of units the detonation destroyed
     */
    public int resolve(Coords position, int boardId, NuclearBlastProfile profile, Vector<Report> vDesc) {
        long startNanos = System.nanoTime();
        Set<Integer> standingBefore = new LinkedHashSet<>();
        for (Entity entity : game.getEntitiesVector()) {
            if (!entity.isDestroyed() && !entity.isDoomed()) {
                standingBefore.add(entity.getId());
            }
        }
        // Every hex the detonation changes goes to the clients in one update at the end. A Santa Ana changes every
        // hex of a normal map, and one packet per hex made each client redraw the board thousands of times.
        Set<Coords> changedHexes = new LinkedHashSet<>();
        // Just in case.
        if (vDesc == null) {
            vDesc = new Vector<>();
        }

        // First, crater the terrain.
        // All terrain, units, buildings... EVERYTHING in here is just gone.
        // Got to love nukes.
        Report r = new Report(1215, Report.PUBLIC);

        r.indent();
        r.add(position.getBoardNum(), true);
        vDesc.add(r);

        profile = applyAtmosphere(profile, vDesc);
        Board board = game.getBoard(boardId);
        boolean detonatesOnLowAltitudeMap = (board != null) && board.isLowAltitude();
        int craterRadius = profile.craterRadius();
        LOGGER.info("[Nukes] Detonation at hex {} on board {}: {} burst, impact {}, damage reduction {}/hex, blast "
              + "radius {}, secondary radius {}, crater depth {}, crater radius {}", position.getBoardNum(), boardId,
              profile.burstMode(), profile.impactDamage(), profile.effectiveDamageReduction(), profile.blastRadius(),
              profile.secondaryRadius(), profile.craterDepth(), craterRadius);
        Vector<Integer> blastedUnitsVec = new Vector<>();
        if (detonatesOnLowAltitudeMap) {
            LOGGER.info("[Nukes] Board {} is a low-altitude map: no crater, ground blast, terrain damage or fires; "
                  + "the blast sweeps the aircraft instead", boardId);
            NuclearLowAltitudeBlast lowAltitudeBlast = new NuclearLowAltitudeBlast(gameManager, boardId);
            Vector<Report> skyReports = new Vector<>();
            lowAltitudeBlast.apply(position, profile, skyReports, blastedUnitsVec);
            Report.indentAll(skyReports, 2);
            vDesc.addAll(skyReports);
            lowAltitudeBlast.applySecondaryEffects(position, profile, vDesc);
        } else {
            LOGGER.info("[Nukes] Board {} is a ground map: crater, ground blast, terrain damage and fires", boardId);
            resolveOnGroundMap(position, boardId, profile, changedHexes, blastedUnitsVec, vDesc);
            // Lastly, do secondary effects.
            applyGroundSecondaryEffects(position, boardId, profile, vDesc);
        }

        LOGGER.info("[Nukes] Detonation at hex {} resolved in {} ms; {} changed hexes sent in one update",
              position.getBoardNum(), (System.nanoTime() - startNanos) / 1_000_000, changedHexes.size());

        // All right. We're done.
        r = new Report(1216, Report.PUBLIC);
        r.indent();
        r.newlines = 2;
        vDesc.add(r);

        // Nothing a nuclear weapon destroys can be salvaged (IO:AE p.168).
        int unitsDestroyed = 0;
        // A unit carried by a destroyed transport goes straight to the graveyard, so look up every unit that was
        // standing, not only the ones still in play
        for (int unitId : standingBefore) {
            Entity entity = game.getEntityFromAllSources(unitId);
            if ((entity == null) || !(entity.isDestroyed() || entity.isDoomed())) {
                continue;
            }
            entity.setSalvage(false);
            boolean inGraveyard = game.getEntity(unitId) == null;
            if (inGraveyard && (entity.getRemovalCondition() == IEntityRemovalConditions.REMOVE_SALVAGEABLE)) {
                entity.setRemovalCondition(IEntityRemovalConditions.REMOVE_DEVASTATED);
            }
            LOGGER.info("[Nukes] {} destroyed by the detonation: unsalvageable{}", entity.getDisplayName(),
                  inGraveyard ? " (already in the graveyard)" : "");
            unitsDestroyed++;
        }
        LOGGER.info("[Nukes] {} unit(s) struck by the blast, {} destroyed and marked unsalvageable",
              blastedUnitsVec.size(), unitsDestroyed);
        return unitsDestroyed;
    }

    /**
     * The air pressure multiplies the blast's Damage Reduction (Alternative Environments Table, IO:AE p.167): in
     * vacuum an Alamo ground burst loses 230 a hex instead of 23, so it fades out after 4 hexes instead of 43.
     *
     * @param profile the detonation's numbers as scheduled
     * @param vDesc   the report; a non-standard atmosphere adds a line to it
     *
     * @return the profile for the game's atmosphere
     */
    private NuclearBlastProfile applyAtmosphere(NuclearBlastProfile profile, Vector<Report> vDesc) {
        Atmosphere atmosphere = game.getPlanetaryConditions().getAtmosphere();
        NuclearBlastProfile adjusted = profile.inAtmosphere(atmosphere);
        if (adjusted.effectiveDamageReduction() == profile.damageReduction()) {
            LOGGER.info("[Nukes] Atmosphere {}: damage reduction stays {}/hex", atmosphere,
                  profile.damageReduction());
            return adjusted;
        }
        LOGGER.info("[Nukes] Atmosphere {}: damage reduction x{} goes from {} to {}/hex", atmosphere,
              adjusted.atmosphereFactor(), profile.damageReduction(), adjusted.effectiveDamageReduction());
        Report report = new Report(6569, Report.PUBLIC);
        report.indent();
        report.add(atmosphere.toString());
        report.add(profile.damageReduction());
        report.add(adjusted.effectiveDamageReduction());
        vDesc.add(report);
        return adjusted;
    }

    /**
     * The ground map's share of a detonation: the crater and the units in it, the blast, the terrain damage and the
     * fires, with every changed hex sent to the clients in one update.
     */
    private void resolveOnGroundMap(Coords position, int boardId, NuclearBlastProfile profile,
          Set<Coords> changedHexes, Vector<Integer> blastedUnitsVec, Vector<Report> vDesc) {
        int craterRadius = profile.craterRadius();
        NuclearTerrainEffects terrainEffects = new NuclearTerrainEffects(gameManager, boardId);
        terrainEffects.crater(position, profile, changedHexes);

        // This is technically part of cratering, but...
        // Now we destroy all the units inside the cratering range.
        for (Entity entity : game.getEntitiesVector()) {
            // loaded units and off board units don't have a position,
            // so we don't count 'em here
            if ((entity.getTransportId() != Entity.NONE) || (entity.getPosition() == null)) {
                continue;
            }

            // If it's too far away for this...
            if (position.distance(entity.getPosition()) >= craterRadius) {
                continue;
            }

            // If it's already destroyed...
            if (entity.isDestroyed()) {
                continue;
            }

            if (entity.getBoardId() != boardId) {
                LOGGER.info("[Nukes] {} at hex {} is on board {}, not the crater's board {}: untouched",
                      entity.getDisplayName(), entity.getPosition().getBoardNum(), entity.getBoardId(), boardId);
                continue;
            }

            if (isAboveTheCrater(entity)) {
                LOGGER.info("[Nukes] {} at hex {} flies above the crater ({} hexes from Ground Zero): blast height "
                      + "decides its fate instead", entity.getDisplayName(), entity.getPosition().getBoardNum(),
                      position.distance(entity.getPosition()));
                continue;
            }

            LOGGER.info("[Nukes] {} at hex {} is inside the crater ({} hexes from Ground Zero): destroyed",
                  entity.getDisplayName(), entity.getPosition().getBoardNum(), position.distance(entity.getPosition()));
            vDesc.addAll(gameManager.destroyEntity(entity, "nuclear explosion proximity", false, false));
            // Kill the crew
            entity.getCrew().setDoomed(true);
        }

        // Then, do actual blast damage.
        Vector<Report> tmpV = new Vector<>();

        new NuclearBlastDamage(gameManager, boardId).apply(position, profile, tmpV, blastedUnitsVec);
        Report.indentAll(tmpV, 2);
        vDesc.addAll(tmpV);

        terrainEffects.clearGroundZero(position, profile, changedHexes);
        terrainEffects.damageTerrain(position, profile, changedHexes);
        new NuclearFires(gameManager, boardId).startFires(position, profile, changedHexes, vDesc);

        gameManager.sendChangedHexes(changedHexes, boardId);
    }

    /**
     * Secondary effects for the units on the ground map, airborne ones included, out to the secondary radius.
     */
    private void applyGroundSecondaryEffects(Coords position, int boardId, NuclearBlastProfile profile,
          Vector<Report> vDesc) {
        NuclearSecondaryEffects secondaryEffects = new NuclearSecondaryEffects(gameManager);
        for (Entity entity : game.getEntitiesVector()) {
            if (entity.isDoomed() || entity.isDestroyed()) {
                continue;
            }
            // A carried unit rolls at its carrier's hex and height (HammerGS, 2026-10-26)
            Entity positioned = (entity.getTransportId() == Entity.NONE)
                  ? entity
                  : game.getEntity(entity.getTransportId());
            // Off-board units have no position
            if ((positioned == null) || (positioned.getPosition() == null)) {
                continue;
            }
            if (positioned.getBoardId() != boardId) {
                LOGGER.info("[Nukes] {} is on board {}, not the blast's board {}: no secondary effects",
                      entity.getDisplayName(), positioned.getBoardId(), boardId);
                continue;
            }
            if (position.distance(positioned.getPosition()) > profile.secondaryRadius()) {
                continue;
            }
            if (!NuclearSecondaryEffects.isWithinSecondaryHeight(positioned, profile)) {
                continue;
            }
            if (NuclearSecondaryEffects.isShieldedByWater(positioned, profile)) {
                continue;
            }
            secondaryEffects.apply(entity, position, vDesc);
        }
    }
}
