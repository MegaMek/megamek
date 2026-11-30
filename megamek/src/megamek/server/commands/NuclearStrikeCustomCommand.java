/*
 * Copyright (C) 2024-2025 The MegaMek Team. All Rights Reserved.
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

package megamek.server.commands;

import java.util.List;
import java.util.Optional;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.Player;
import megamek.common.actions.NukeDetonatedAction;
import megamek.common.board.Coords;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.enums.NuclearBurstMode;
import megamek.common.event.player.GamePlayerStrategicActionEvent;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;
import megamek.server.Server;
import megamek.server.commands.arguments.Argument;
import megamek.server.commands.arguments.Arguments;
import megamek.server.commands.arguments.CoordXArgument;
import megamek.server.commands.arguments.CoordYArgument;
import megamek.server.commands.arguments.EnumArgument;
import megamek.server.commands.arguments.IntegerArgument;
import megamek.server.commands.arguments.OptionalIntegerArgument;
import megamek.server.nuclear.NuclearBlastProfile;
import megamek.server.nuclear.NuclearStrikeNotifications;
import megamek.server.nuclear.ScheduledNuke;
import megamek.server.totalWarfare.TWGameManager;

/**
 * @author Luana Coppio
 */
public class NuclearStrikeCustomCommand extends ClientServerCommand {

    /** A 50-megaton device, the largest the rules allow, deals 10,000,000 at Ground Zero (IO:AE p.171). */
    public static final int MAXIMUM_IMPACT_DAMAGE = 10_000_000;

    /** A 50-megaton air burst's secondary radius is 2,456 hexes (IO:AE p.171). */
    public static final int MAXIMUM_SECONDARY_RADIUS = 3_000;

    /** A 50-megaton device's crater is 14 levels deep (IO:AE p.171). */
    public static final int MAXIMUM_CRATER_DEPTH = 14;

    /** Creates new NukeCommand */
    public NuclearStrikeCustomCommand(Server server, TWGameManager gameManager) {
        this(server, gameManager, "nsc", Messages.getString("Gamemaster.cmd.nukeCommand.help"),
              Messages.getString("Gamemaster.cmd.nukeCommand.longName"));
    }

    /**
     * For a strike command that builds its numbers another way, such as from a yield.
     *
     * @param name     the command name typed after the slash
     * @param help     the help text
     * @param longName the name shown in menus and notices
     */
    protected NuclearStrikeCustomCommand(Server server, TWGameManager gameManager, String name, String help,
          String longName) {
        super(server, gameManager, name, help, longName);
    }

    @Override
    public List<Argument<?>> defineArguments() {
        return List.of(
              new CoordXArgument("x", Messages.getString("Gamemaster.cmd.x")),
              new CoordYArgument("y", Messages.getString("Gamemaster.cmd.y")),
              new IntegerArgument("dmg", Messages.getString("Gamemaster.cmd.nukeCommand.dmg"), 0,
                    MAXIMUM_IMPACT_DAMAGE),
              new IntegerArgument("deg", Messages.getString("Gamemaster.cmd.nukeCommand.deg"), 0,
                    MAXIMUM_IMPACT_DAMAGE),
              new IntegerArgument("radius", Messages.getString("Gamemaster.cmd.nukeCommand.radius"), 1,
                    MAXIMUM_SECONDARY_RADIUS),
              new IntegerArgument("depth", Messages.getString("Gamemaster.cmd.nukeCommand.depth"), 0,
                    MAXIMUM_CRATER_DEPTH),
              new OptionalIntegerArgument("playerID", Messages.getString("Gamemaster.cmd.playerID")),
              new OptionalIntegerArgument("round", Messages.getString("NuclearStrike.cmd.round"), 0,
                    Integer.MAX_VALUE),
              new EnumArgument<>("burst",
                    Messages.getString("NuclearStrike.cmd.burst"),
                    NuclearBurstMode.class,
                    NuclearBurstMode.GROUND),
              new OptionalIntegerArgument("board", Messages.getString("NuclearStrike.cmd.board"), 0,
                    Integer.MAX_VALUE)
        );
    }

    @Override
    @SuppressWarnings("unchecked")
    protected void runCommand(int connId, Arguments args) {

        // The GM can ignore the rules and nuke at will
        if (!isGM(connId)) {
            // Check to make sure nuking is allowed by game options!
            if (!server.getGame().getOptions().booleanOption(OptionsConstants.ALLOWED_NUCLEAR_WEAPONS)) {
                logger.info("[Nukes] /{} refused for connection {}: nuclear weapons are off and the sender "
                      + "is not the GM", getName(), connId);
                new NuclearStrikeNotifications(gameManager).announceDisabled(connId);
                server.sendServerChat(connId, Messages.getString("Gamemaster.cmd.nuke.error.disabled"));
                return;
            }
        }
        logNuclearOptionCheckPassed(connId);

        // is the hex on the board?
        int boardId = strikeBoardId(connId, args);
        if ((boardId == BOARD_REFUSED) || isOutsideOfBoard(connId, args, boardId)) {
            return;
        }

        Coords groundZero = new Coords((int) args.get("x").getValue() - 1, (int) args.get("y").getValue() - 1);
        var playerID = (Optional<Integer>) args.get("playerID").getValue();
        int detonationRound = detonationRound(connId, (Optional<Integer>) args.get("round").getValue());
        if (detonationRound == ROUND_REFUSED) {
            return;
        }
        NuclearBlastProfile profile = buildProfile(connId, args);
        if (profile == null) {
            return;
        }
        ScheduledNuke nuke = new ScheduledNuke(groundZero, boardId, profile,
              null,
              firingPlayerId(connId, playerID),
              detonationRound);

        var player = getGameManager().getGame().getPlayer(playerID.orElse(Player.PLAYER_NONE));
        if (player != null) {
            gameManager.getGame().processGameEvent(
                  new GamePlayerStrategicActionEvent(gameManager,
                        new NukeDetonatedAction(Entity.NONE,
                              Player.PLAYER_NONE,
                              AmmoType.Munitions.M_DAVY_CROCKETT_M)));
        }

        gameManager.addScheduledNuke(nuke);
        server.sendServerChat(connId, Messages.getString("Gamemaster.cmd.nuke.success"));
        announceGameMasterStrike(gameManager, connId, getLongName());
    }

    /**
     * The detonation's numbers, as the GM typed them.
     *
     * @return the profile, or {@code null} if the arguments cannot make one; the sender has been told why
     */
    protected @Nullable NuclearBlastProfile buildProfile(int connId, Arguments args) {
        return NuclearBlastProfile.custom((int) args.get("dmg").getValue(),
              (int) args.get("deg").getValue(),
              (int) args.get("radius").getValue(),
              (int) args.get("depth").getValue(),
              (NuclearBurstMode) args.get("burst").getValue());
    }
}
