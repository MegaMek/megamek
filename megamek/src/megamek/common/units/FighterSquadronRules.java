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
package megamek.common.units;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.annotation.Nullable;
import megamek.common.options.IGameOptions;
import megamek.common.options.OptionsConstants;

/**
 * Who may form or join a fighter squadron. The lobby, the movement display and the server all call this, so a squadron
 * the client offers is one the server accepts.
 * <p>
 * Rules: at most 6 fighters, or 10 with the large squadrons option (SO:AAR p.25). A squadron is all aerospace or all
 * conventional fighters (forum ruling, topic 83500); fixed-wing support vehicles and other units may not join. Each
 * pair of fighters should be the same type (SO:AAR p.25); MegaMek only warns about that.
 */
public final class FighterSquadronRules {

    /** The two kinds of fighter that may form squadrons. A squadron may not mix them. */
    public enum FighterKind {
        AEROSPACE,
        CONVENTIONAL
    }

    /** Why a squadron may not be formed, or {@link #NONE} when it may. */
    public enum Refusal {
        NONE,
        NOT_A_FIGHTER,
        MIXED_KINDS,
        TOO_MANY
    }

    private FighterSquadronRules() {}

    /**
     * @param options the game options
     *
     * @return the most fighters one squadron may hold under these options
     */
    public static int maxSize(IGameOptions options) {
        return options.booleanOption(OptionsConstants.ADVANCED_AERO_RULES_ALLOW_LARGE_SQUADRONS)
              ? FighterSquadron.ALTERNATE_MAX_SIZE
              : FighterSquadron.MAX_SIZE;
    }

    /**
     * @param unit a single unit, not a squadron
     *
     * @return the unit's fighter kind, or {@code null} if it may not be part of a squadron (not a fighter, a fixed-wing
     *       support vehicle, or a squadron itself)
     */
    public static @Nullable FighterKind kindOf(Entity unit) {
        if ((unit instanceof FighterSquadron) || !unit.isFighter()) {
            return null;
        }
        if (unit.isConventionalFighter()) {
            return FighterKind.CONVENTIONAL;
        }
        if (unit.isAerospaceFighter()) {
            return FighterKind.AEROSPACE;
        }
        return null;
    }

    /**
     * Checks whether these fighters may form a new squadron. Unlike {@link #checkFormation(Collection, int)}, a
     * squadron among them is refused: a new squadron is formed from lone fighters only.
     *
     * @param fighters the fighters that would form the squadron
     * @param maxSize  the most fighters a squadron may hold, from {@link #maxSize(IGameOptions)}
     *
     * @return the first reason the squadron may not be formed, or {@link Refusal#NONE}
     */
    public static Refusal checkNewSquadron(Collection<Entity> fighters, int maxSize) {
        for (Entity fighter : fighters) {
            if (fighter instanceof FighterSquadron) {
                return Refusal.NOT_A_FIGHTER;
            }
        }
        return checkFormation(fighters, maxSize);
    }

    /**
     * Checks whether these units may make up one squadron. A squadron among them counts as its fighters.
     *
     * @param units   the fighters and squadrons that would make up the squadron
     * @param maxSize the most fighters a squadron may hold, from {@link #maxSize(IGameOptions)}
     *
     * @return the first reason the squadron may not be formed, or {@link Refusal#NONE}
     */
    public static Refusal checkFormation(Collection<Entity> units, int maxSize) {
        List<Entity> fighters = fightersOf(units);
        FighterKind squadronKind = null;
        for (Entity fighter : fighters) {
            FighterKind kind = kindOf(fighter);
            if (kind == null) {
                return Refusal.NOT_A_FIGHTER;
            }
            if (squadronKind == null) {
                squadronKind = kind;
            } else if (kind != squadronKind) {
                return Refusal.MIXED_KINDS;
            }
        }
        if (fighters.size() > maxSize) {
            return Refusal.TOO_MANY;
        }
        return Refusal.NONE;
    }

    /**
     * Checks whether a fighter or squadron may join another. Either side may be a lone fighter or a squadron.
     *
     * @param receiver the fighter or squadron being joined
     * @param joining  the fighter or squadron joining it
     * @param maxSize  the most fighters a squadron may hold, from {@link #maxSize(IGameOptions)}
     *
     * @return the first reason they may not join, or {@link Refusal#NONE}
     */
    public static Refusal checkJoin(Entity receiver, Entity joining, int maxSize) {
        return checkFormation(List.of(receiver, joining), maxSize);
    }

    /**
     * Lists the fighter types that would be left without a partner of the same type. Only a warning: SO:AAR p.25 asks
     * for pairs of the same type, but MegaMek lets a player form the squadron anyway.
     *
     * @param units the fighters and squadrons that would make up the squadron
     *
     * @return the chassis and model of each type with an odd number of fighters, empty if every fighter has a partner
     */
    public static List<String> unpairedTypes(Collection<Entity> units) {
        Map<String, Integer> countByType = new LinkedHashMap<>();
        for (Entity fighter : fightersOf(units)) {
            countByType.merge(fighter.getShortNameRaw(), 1, Integer::sum);
        }
        List<String> unpaired = new ArrayList<>();
        for (Map.Entry<String, Integer> typeCount : countByType.entrySet()) {
            if ((typeCount.getValue() % 2) != 0) {
                unpaired.add(typeCount.getKey());
            }
        }
        return unpaired;
    }

    private static List<Entity> fightersOf(Collection<Entity> units) {
        List<Entity> fighters = new ArrayList<>();
        for (Entity unit : units) {
            if (unit instanceof FighterSquadron squadron) {
                fighters.addAll(squadron.getSubEntities());
            } else {
                fighters.add(unit);
            }
        }
        return fighters;
    }
}
