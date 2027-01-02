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

import jakarta.annotation.Nullable;
import megamek.client.Client;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.client.ui.clientGUI.tooltip.HexTooltip;
import megamek.client.ui.clientGUI.tooltip.UnitToolTip;
import megamek.client.ui.util.UIUtil;
import megamek.common.Hex;
import megamek.common.Player;
import megamek.common.board.Board;
import megamek.common.board.Coords;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;
import org.apache.commons.text.StringEscapeUtils;

/**
 * The window shown with Alt (Option on a Mac) held and the mouse on the Commander map: what the hex itself is - its
 * number and level (its height), its terrain with water depths, woods, roads and the like, the buildings, bridges,
 * fuel tanks and known minefields in it - as the main game map shows it - and the units in it the player's side can
 * see.
 *
 * <p>Terrain is open to every player; minefields are shown only as the player's side knows them, which the game's own
 * hex tooltip already sees to; a unit only on sensors is a sensor return, and one the side cannot see is left out.</p>
 */
public final class HexHoverText {

    private static final GUIPreferences GUIP = GUIPreferences.getInstance();

    private final Client client;

    /**
     * @param client the Commander window's client
     */
    public HexHoverText(Client client) {
        this.client = client;
    }

    /**
     * @param coords a hex
     *
     * @return the window's HTML text, or {@code null} off the board
     */
    public @Nullable String textFor(@Nullable Coords coords) {
        Board board = client.getGame().getBoard();
        if ((coords == null) || (board == null) || !board.contains(coords)) {
            return null;
        }
        Hex hex = board.getHex(coords);
        if (hex == null) {
            return null;
        }
        // the terrain on the main map's terrain colours, then the hex's buildings and minefields below
        String terrain = HexTooltip.getTerrainTip(hex, board.getBoardId(), client.getGame());
        String cell = UIUtil.tag("TD", "", terrain);
        String row = UIUtil.tag("TR", "", cell);
        String attr = String.format("BORDER=0 BGCOLOR=%s width=100%%",
              GUIPreferences.hexColor(GUIP.getUnitToolTipTerrainBGColor()));
        StringBuilder text = new StringBuilder(UIUtil.tag("TABLE", attr, row))
              .append(HexTooltip.getHexTip(hex, client, board.getBoardId()));
        Player player = client.getLocalPlayer();
        for (Entity unit : client.getGame().getEntitiesVector(coords, board.getBoardId(), true)) {
            if (EntityVisibilityUtils.onlyDetectedBySensors(player, unit)) {
                text.append(Messages.getString("Minimap.tooltip.sensorReturn")).append("<br>");
            } else if (EntityVisibilityUtils.detectedOrHasVisual(player, client.getGame(), unit)) {
                // the ID as text, so MessageFormat does not group it into "1,234"
                text.append(Messages.getString("Minimap.tooltip.unit", String.valueOf(unit.getId()),
                      StringEscapeUtils.escapeHtml4(unit.getDisplayName()))).append("<br>");
            }
        }
        return UnitToolTip.wrapWithHTML(text.toString());
    }
}
