/*
 * Copyright (C) 2000-2011 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2014-2026 The MegaMek Team. All Rights Reserved.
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
package megamek.client.bot.princess;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import megamek.common.units.Entity;
import megamek.common.units.Targetable;
import megamek.logging.MMLogger;

/**
 * @author Deric Page (deric dot page at usa dot net)
 * @since 9/5/14 2:53 PM
 */
public class HonorUtil implements IHonorUtil {
    private static final MMLogger LOGGER = MMLogger.create(HonorUtil.class);

    private final Set<Integer> dishonoredEnemies = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> brokenEnemies = Collections.newSetFromMap(new ConcurrentHashMap<>());
    /**
     * Enemy units that are manually shut down, the in-universe sign of surrender. Unlike {@link #brokenEnemies} this
     * is live: a unit leaves it as soon as it starts up again.
     */
    private final Set<Integer> surrenderedEnemies = Collections.newSetFromMap(new ConcurrentHashMap<>());
    /**
     * Enemy units that were broken (crippled or surrendered) when this turn's weapon attacks were declared. The live
     * sets above change as damage arrives during the turn, so they cannot say how a unit stood when it fired.
     */
    private final Set<Integer> brokenWhenAttacksDeclared = Collections.newSetFromMap(new ConcurrentHashMap<>());
    /**
     * Enemy units seen spotting at any point this game. A civilian unit that spots is taking part in the fight and is
     * no longer protected (issue #9958). Kept for the game because a unit's spotting flag clears every round.
     */
    private final Set<Integer> spotters = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private boolean iAmAPirate = false;

    private void checkEnemyBroken(Entity entity, boolean forcedWithdrawal) {
        if (forcedWithdrawal && entity.isCrippled()) {
            brokenEnemies.add(entity.getId());
        }
        checkEnemySurrendered(entity, forcedWithdrawal);
    }

    private void checkEnemySurrendered(Entity entity, boolean forcedWithdrawal) {
        if (forcedWithdrawal && entity.isManualShutdown()) {
            if (surrenderedEnemies.add(entity.getId())) {
                LOGGER.info("{} is manually shut down; treating it as surrendered.", entity.getDisplayName());
            }
        } else if (surrenderedEnemies.remove(entity.getId())) {
            String reason = forcedWithdrawal ? "it started up again" : "Forced Withdrawal is off";
            LOGGER.info("{} is no longer treated as surrendered: {}.", entity.getDisplayName(), reason);
        }
    }

    @Override
    public void checkEnemyBroken(Targetable target, boolean forcedWithdrawal) {
        if (target instanceof Entity) {
            checkEnemyBroken((Entity) target, forcedWithdrawal);
        }
    }

    @Override
    public boolean isEnemyBroken(int entityId, int playerId, boolean forcedWithdrawal) {
        boolean isBroken = brokenEnemies.contains(entityId) || surrenderedEnemies.contains(entityId);
        return isBroken && !isEnemyDishonored(playerId);
    }

    @Override
    public void rememberBrokenEnemiesAtDeclaration() {
        brokenWhenAttacksDeclared.clear();
        brokenWhenAttacksDeclared.addAll(brokenEnemies);
        brokenWhenAttacksDeclared.addAll(surrenderedEnemies);
    }

    @Override
    public boolean wasEnemyBrokenWhenAttacking(int entityId, int playerId) {
        return brokenWhenAttacksDeclared.contains(entityId) && !isEnemyDishonored(playerId);
    }

    @Override
    public boolean isProtectedCivilian(Targetable target, boolean forcedWithdrawal) {
        if (!forcedWithdrawal) {
            return false;
        }
        if (!(target instanceof Entity entity)) {
            return false;
        }
        if (entity.isMilitary() || isEnemyDishonored(entity.getOwnerId())) {
            return false;
        }
        boolean hasSpotted = entity.isSpotting() || spotters.contains(entity.getId());
        return !hasSpotted;
    }

    @Override
    public void checkEnemySpotting(Targetable target) {
        if (!(target instanceof Entity entity) || !entity.isSpotting()) {
            return;
        }
        boolean isNewSpotter = spotters.add(entity.getId());
        if (isNewSpotter && !entity.isMilitary()) {
            LOGGER.info("[Honor] {} spotted for its side; it is no longer treated as a civilian unit.",
                  entity.getDisplayName());
        }
    }

    @Override
    public boolean isEnemyDishonored(int playerId) {
        return dishonoredEnemies.contains(playerId) || iAmAPirate(); // pirates have no honor to give in order to give
    }

    @Override
    public void setEnemyDishonored(int playerId) {
        dishonoredEnemies.add(playerId);
    }

    @Override
    public Set<Integer> getDishonoredEnemies() {
        return dishonoredEnemies;
    }

    @Override
    public boolean iAmAPirate() {
        return iAmAPirate;
    }

    public void setIAmAPirate(boolean iAmAPirate) {
        this.iAmAPirate = iAmAPirate;
    }
}
