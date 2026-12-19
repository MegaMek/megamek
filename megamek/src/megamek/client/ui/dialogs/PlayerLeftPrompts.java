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
package megamek.client.ui.dialogs;

import java.util.HashMap;
import java.util.Map;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import megamek.client.AbstractClient;
import megamek.client.Client;
import megamek.logging.MMLogger;

/**
 * Shows a {@link PlayerLeftDialog} when the server asks this client what happens to the force of a player who left,
 * one per player, and closes it when the server says the question is settled.
 */
public class PlayerLeftPrompts implements AbstractClient.PlayerLeftListener {
    private static final MMLogger LOGGER = MMLogger.create(PlayerLeftPrompts.class);

    private final JFrame owner;
    private final Client client;
    /** Open dialogs by the id of the player they ask about; only touched on the Swing thread. */
    private final Map<Integer, PlayerLeftDialog> openDialogs = new HashMap<>();

    public PlayerLeftPrompts(JFrame owner, Client client) {
        this.owner = owner;
        this.client = client;
    }

    @Override
    public void askedAboutPlayerLeft(int playerId, int[] teammateIds, String[] behaviorNames) {
        SwingUtilities.invokeLater(() -> {
            PlayerLeftDialog previous = openDialogs.remove(playerId);
            if (previous != null) {
                previous.settledElsewhere();
            }
            LOGGER.info("[PlayerLeft] Asked about player {}; {} teammate(s) offered", playerId, teammateIds.length);
            PlayerLeftDialog dialog = new PlayerLeftDialog(owner, client, playerId, teammateIds, behaviorNames);
            openDialogs.put(playerId, dialog);
            dialog.setVisible(true);
        });
    }

    @Override
    public void playerLeftQuestionClosed(int playerId) {
        SwingUtilities.invokeLater(() -> {
            PlayerLeftDialog dialog = openDialogs.remove(playerId);
            if (dialog != null) {
                LOGGER.info("[PlayerLeft] The question about player {} is settled; closing its dialog", playerId);
                dialog.settledElsewhere();
            }
        });
    }

    /** Closes every open dialog without answering, when the game window goes away. */
    public void closeAll() {
        SwingUtilities.invokeLater(() -> {
            for (PlayerLeftDialog dialog : openDialogs.values()) {
                dialog.settledElsewhere();
            }
            openDialogs.clear();
        });
    }
}
