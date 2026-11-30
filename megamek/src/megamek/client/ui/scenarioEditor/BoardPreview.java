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
package megamek.client.ui.scenarioEditor;

import java.awt.image.BufferedImage;
import java.io.File;

import megamek.client.ui.dialogs.minimap.MinimapPanel;
import megamek.common.board.Board;

/**
 * A board together with its picture, made once so every step can show the same map without drawing it again.
 *
 * @param board the board
 * @param image the board drawn as the minimap draws it at its largest zoom
 */
record BoardPreview(Board board, BufferedImage image) {

    /**
     * @param board the board to draw
     *
     * @return the board with its picture
     */
    static BoardPreview of(Board board) {
        return new BoardPreview(board, MinimapPanel.getMinimapImageMaxZoom(board));
    }

    /**
     * @param boardFile a board file
     *
     * @return the board with its picture
     */
    static BoardPreview ofFile(File boardFile) {
        Board board = new Board();
        board.load(boardFile);
        return of(board);
    }
}
