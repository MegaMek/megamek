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

import java.util.Set;

import megamek.common.units.Targetable;

/**
 * @author Deric Page (deric dot page at usa dot net)
 * @since 9/5/14 2:48 PM
 */
public interface IHonorUtil {

    /**
     * Indicates whether the identified unit can be considered broken.
     *
     * @param targetId The target to be checked.
     * @param playerId The ID of the player owning the target.
     *
     * @return {@code true} if the unit is crippled or surrendered (manually shut down) and its owner is not on the
     *       dishonored enemies list.
     */
    boolean isEnemyBroken(int targetId, int playerId, boolean forcedWithdrawal);

    /**
     * Saves which enemy units are broken right now, as the view to judge this turn's attacks against. Call it when
     * weapon attacks are about to be declared, and again at the end of each turn so a turn with no firing phase is
     * judged against how units stood when it began.
     */
    void rememberBrokenEnemiesAtDeclaration();

    /**
     * Indicates whether the identified unit was broken when this turn's attacks were declared. Use this, not
     * {@link #isEnemyBroken(int, int, boolean)}, to judge an attack made this turn: a unit crippled by fire it
     * exchanged this turn fired as a healthy unit, though it is broken by the end of the turn (issue #9867).
     *
     * @param entityId The unit that attacked.
     * @param playerId The ID of the player owning the unit.
     *
     * @return {@code true} if the unit was crippled or surrendered at the last
     *       {@link #rememberBrokenEnemiesAtDeclaration()} and its owner is not on the dishonored enemies list.
     */
    boolean wasEnemyBrokenWhenAttacking(int entityId, int playerId);

    /**
     * Indicates whether the target is a civilian unit the bot must not attack. Under Forced Withdrawal a unit with no
     * weapons worth the name (see {@link megamek.common.units.Entity#isMilitary()}) is a non-combatant, safe until its
     * owner breaks the honor rules (issue #9958). A unit that spots for its side is taking part in the fight, so it
     * loses that protection for the rest of the game, though its owner's other units keep theirs. Priority targets
     * are not this method's concern; callers that honor them check them separately.
     *
     * @param target           The unit to be checked.
     * @param forcedWithdrawal {@code true} if the bot follows the Forced Withdrawal rules.
     *
     * @return {@code true} if the bot follows Forced Withdrawal, the target is a non-military unit that has never
     *       spotted, and its owner is not on the dishonored enemies list.
     */
    boolean isProtectedCivilian(Targetable target, boolean forcedWithdrawal);

    /**
     * Remembers the given unit as a spotter if it is spotting now. Spotting lasts only until the next round starts,
     * so call this whenever the bot sees fresh unit state. See {@link #isProtectedCivilian(Targetable, boolean)}.
     *
     * @param target The unit to be checked.
     */
    void checkEnemySpotting(Targetable target);

    /**
     * Indicates whether the identified player is on the dishonored enemies list.
     *
     * @param playerId The ID of the player to be checked.
     *
     * @return TRUE if the player is on the dishonored enemies list.
     */
    boolean isEnemyDishonored(int playerId);

    /**
     * Adds the identified player to the dishonored enemies list.
     *
     * @param playerId The ID of the player to be added.
     */
    void setEnemyDishonored(int playerId);

    /**
     * Checks the given {@link Targetable} to see if it should be counted as broken. With Forced Withdrawal turned on, a
     * crippled unit stays broken for the rest of the game, and a manually shut down unit counts as surrendered (and so
     * broken) for as long as it stays shut down.
     *
     * @param target           The unit to be checked.
     * @param forcedWithdrawal Set TRUE if the Forced Withdrawal rule is in effect.
     */
    void checkEnemyBroken(Targetable target, boolean forcedWithdrawal);

    Set<Integer> getDishonoredEnemies();

    boolean iAmAPirate();
}
