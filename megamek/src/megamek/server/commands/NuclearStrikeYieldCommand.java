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
package megamek.server.commands;

import java.util.List;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.equipment.enums.NuclearBurstMode;
import megamek.server.Server;
import megamek.server.commands.arguments.Argument;
import megamek.server.commands.arguments.Arguments;
import megamek.server.commands.arguments.CoordXArgument;
import megamek.server.commands.arguments.CoordYArgument;
import megamek.server.commands.arguments.EnumArgument;
import megamek.server.commands.arguments.OptionalIntegerArgument;
import megamek.server.commands.arguments.StringArgument;
import megamek.server.nuclear.NuclearBlastProfile;
import megamek.server.nuclear.NuclearYield;
import megamek.server.totalWarfare.TWGameManager;

/**
 * GM nuclear strike built from a yield in kilotons (IO:AE p.171): {@code /nsy x=10 y=12 yield=20} sets off a
 * 20-kiloton ground burst. Decimals are allowed, so {@code yield=0.5} is a half-kiloton device.
 */
public class NuclearStrikeYieldCommand extends NuclearStrikeCustomCommand {

    public NuclearStrikeYieldCommand(Server server, TWGameManager gameManager) {
        super(server, gameManager, "nsy", Messages.getString("Gamemaster.cmd.nukeYield.help"),
              Messages.getString("Gamemaster.cmd.nukeYield.longName"));
    }

    @Override
    public List<Argument<?>> defineArguments() {
        return List.of(
              new CoordXArgument("x", Messages.getString("Gamemaster.cmd.x")),
              new CoordYArgument("y", Messages.getString("Gamemaster.cmd.y")),
              new StringArgument("yield", Messages.getString("Gamemaster.cmd.nukeYield.yield")),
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
    protected @Nullable NuclearBlastProfile buildProfile(int connId, Arguments args) {
        String yieldText = String.valueOf(args.get("yield").getValue()).trim();
        double kilotons = parseKilotons(yieldText);
        if (!NuclearYield.isValidYield(kilotons)) {
            logger.info("[Nukes] /nsy refused for connection {}: yield \"{}\" is not 0.01 to 50,000 kilotons", connId,
                  yieldText);
            server.sendServerChat(connId, Messages.getString("Gamemaster.cmd.nukeYield.badYield"));
            return null;
        }
        NuclearBlastProfile profile = NuclearYield.profile(kilotons, (NuclearBurstMode) args.get("burst").getValue());
        logger.info("[Nukes] /nsy {} kt {} burst: impact {}, damage reduction {}/hex, blast radius {}, secondary "
                    + "radius {}, crater depth {}, blast height {}, secondary height {} (IO:AE p.171)", kilotons,
              profile.burstMode(), profile.impactDamage(), profile.damageReduction(), profile.blastRadius(),
              profile.secondaryRadius(), profile.craterDepth(), profile.blastHeight(), profile.secondaryHeight());
        return profile;
    }

    /**
     * @param yieldText the yield as typed, such as {@code 20} or {@code 0.5}
     *
     * @return the yield in kilotons, or -1 if the text is not a number
     */
    static double parseKilotons(String yieldText) {
        try {
            return Double.parseDouble(yieldText);
        } catch (NumberFormatException exception) {
            return -1;
        }
    }
}
