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

import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.orders.OrderEligibility;
import megamek.common.units.Entity;

/**
 * Which units the Commander window may select and order: the units of the bot that plays the player's side. MekHQ and
 * the quick game runner name that bot; until one is named, every CASPAR bot on the local player's team counts.
 * Enemy units and allied bots' units are never selectable.
 */
public final class CommanderSide {

    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;
    private volatile String commandedBotName;

    /**
     * @param game        the game the window shows
     * @param localPlayer the window's own player
     */
    public CommanderSide(Supplier<Game> game, Supplier<Player> localPlayer) {
        this.game = game;
        this.localPlayer = localPlayer;
    }

    /**
     * @param botName the bot whose units the player commands, or {@code null} for every CASPAR bot on the team
     */
    public void setCommandedBotName(@Nullable String botName) {
        this.commandedBotName = botName;
    }

    /**
     * @return the bot whose units the player commands, or {@code null} when none was named
     */
    public @Nullable String getCommandedBotName() {
        return commandedBotName;
    }

    /**
     * @param player a player, or {@code null}
     *
     * @return {@code true} if the player is the bot that plays the commanded side
     */
    public boolean isCommandedPlayer(@Nullable Player player) {
        if ((player == null) || !player.isBot()) {
            return false;
        }
        String named = commandedBotName;
        if (named != null) {
            return named.equals(player.getName());
        }
        Player local = localPlayer.get();
        return (local != null) && !player.isEnemyOf(local) && OrderEligibility.takesUnitOrders(game.get(), player);
    }

    /**
     * @param entity a unit
     *
     * @return {@code true} if the unit belongs to the commanded side, alive or not
     */
    public boolean isOwnUnit(@Nullable Entity entity) {
        return (entity != null) && isCommandedPlayer(entity.getOwner());
    }

    /**
     * @return the Commander window's own player, whose side's view the window keeps to
     */
    public @Nullable Player localPlayer() {
        return localPlayer.get();
    }

    /**
     * @param entity a unit
     *
     * @return {@code true} if the player can select and order the unit now: one of the commanded side's units, still in
     *       the game and on the board, of a kind that takes orders, under a bot that follows them
     */
    public boolean isOrderable(@Nullable Entity entity) {
        return refusalReason(entity) == null;
    }

    /**
     * @param entity a unit
     *
     * @return why the unit cannot be ordered now, for the log, or {@code null} if it can
     */
    public @Nullable String refusalReason(@Nullable Entity entity) {
        if (entity == null) {
            return Messages.getString("Commander.refused.gone");
        }
        String name = entity.getDisplayName();
        if (!isOwnUnit(entity)) {
            return Messages.getString("Commander.refused.notYours", name);
        }
        if (entity.isDestroyed() || entity.isDoomed() || (game.get().getEntity(entity.getId()) == null)) {
            return Messages.getString("Commander.refused.destroyed", name);
        }
        if (entity.getPosition() == null) {
            return Messages.getString("Commander.refused.offBoard", name);
        }
        if (!OrderEligibility.takesUnitOrders(game.get(), entity.getOwner())) {
            return Messages.getString("Commander.refused.notCaspar", name);
        }
        if (!OrderEligibility.isOrderableKind(entity)) {
            return Messages.getString("Commander.refused.notOrderable", name);
        }
        return null;
    }

    /**
     * @param entity a unit
     *
     * @return {@code true} if the unit is an enemy of the commanded side
     */
    public boolean isEnemy(@Nullable Entity entity) {
        if ((entity == null) || (entity.getOwner() == null)) {
            return false;
        }
        Player local = localPlayer.get();
        return (local != null) && entity.getOwner().isEnemyOf(local);
    }
}
