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

import java.text.DecimalFormat;
import java.util.function.Supplier;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.tooltip.UnitToolTip;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.units.Crew;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;
import org.apache.commons.text.StringEscapeUtils;

/**
 * The small window shown when the mouse rests on a unit on the Commander's map: its name and model, ID, tonnage,
 * owner, and how hurt it and its crew are - the armor and internal structure line the game's other unit tooltips show.
 *
 * <p>It tells only what the player's side may know: a unit seen only on sensors is a sensor return and nothing more,
 * and one the side cannot see gets no window at all (it is not on the map either).</p>
 */
public final class UnitHoverText {

    private static final DecimalFormat TONS = new DecimalFormat("#,##0.#");

    private final Supplier<Game> game;
    private final Supplier<Player> localPlayer;

    /**
     * @param game        the game
     * @param localPlayer the Commander window's own player, whose side's knowledge the window keeps to
     */
    public UnitHoverText(Supplier<Game> game, Supplier<Player> localPlayer) {
        this.game = game;
        this.localPlayer = localPlayer;
    }

    /**
     * @param unitId a unit on the map
     *
     * @return the window's HTML text, or {@code null} for a unit the side cannot see or that is gone
     */
    public @Nullable String textFor(int unitId) {
        Entity unit = game.get().getEntity(unitId);
        if (unit == null) {
            return null;
        }
        Player player = localPlayer.get();
        if (EntityVisibilityUtils.onlyDetectedBySensors(player, unit)) {
            return "<html>" + Messages.getString("Minimap.tooltip.sensorReturn") + "</html>";
        }
        if (!EntityVisibilityUtils.detectedOrHasVisual(player, game.get(), unit)) {
            return null;
        }
        StringBuilder text = new StringBuilder("<html>");
        // the ID as text, so MessageFormat does not group it into "1,234"
        text.append(Messages.getString("Commander.hover.name", escape(nameOf(unit)), String.valueOf(unit.getId())));
        text.append("<br>").append(Messages.getString("Commander.hover.tons", TONS.format(unit.getWeight()),
              escape((unit.getOwner() == null) ? "?" : unit.getOwner().getName())));
        text.append("<br>").append(UnitToolTip.getOneLineSummary(unit));
        String crew = crewText(unit.getCrew());
        if (crew != null) {
            text.append("<br>").append(crew);
        }
        return text.append("</html>").toString();
    }

    private static String nameOf(Entity unit) {
        String model = unit.getModel();
        return ((model == null) || model.isBlank()) ? unit.getChassis() : unit.getChassis() + " " + model;
    }

    private static @Nullable String crewText(@Nullable Crew crew) {
        if (crew == null) {
            return null;
        }
        if (crew.isDead()) {
            return Messages.getString("BoardView1.Tooltip.CrewDead");
        }
        if (!crew.isActive()) {
            return Messages.getString("BoardView1.Tooltip.CrewUnconscious");
        }
        return Messages.getString("Commander.hover.crew", crew.getHits());
    }

    private static String escape(String text) {
        return StringEscapeUtils.escapeHtml4(text);
    }
}
