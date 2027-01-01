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

import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import jakarta.annotation.Nullable;
import megamek.client.ui.dialogs.minimap.BoardViewLessMinimapPanel;

/**
 * What the Commander map tells about the spot under the mouse when it rests there: with Alt (Option on a Mac) held,
 * the hex itself ({@link HexHoverText}); on a unit, that unit ({@link UnitHoverText}); anywhere else, the map's own
 * hex number and unit list. Pressing or letting go of Alt changes the window at once, without a mouse move.
 *
 * <p>This class only reads the mouse and keys and picks the text; the map shows it.</p>
 */
public final class MapHover {

    private final BoardViewLessMinimapPanel map;
    private final UnitHoverText units;
    private final HexHoverText hexes;
    private volatile MouseEvent lastMove;

    /**
     * @param map   the map the mouse is on
     * @param units the text for a unit
     * @param hexes the text for a hex
     */
    public MapHover(BoardViewLessMinimapPanel map, UnitHoverText units, HexHoverText hexes) {
        this.map = map;
        this.units = units;
        this.hexes = hexes;
    }

    /**
     * Makes the map show this hover text, and listens for Alt.
     */
    public void install() {
        map.setTipProvider(this::textAt);
        map.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent event) {
                Integer before = hoveredUnitId();
                megamek.common.board.Coords hexBefore = hoveredHex();
                lastMove = event;
                if (!java.util.Objects.equals(before, hoveredUnitId())
                      || !java.util.Objects.equals(hexBefore, hoveredHex())) {
                    // the unit under the mouse shows its weapon ranges, the readout the hex under it
                    map.repaint();
                }
            }
        });
        map.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent event) {
                lastMove = null;
                map.repaint();
            }
        });
        map.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.VK_ALT) {
                    refresh(event.getModifiersEx());
                }
            }

            @Override
            public void keyReleased(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.VK_ALT) {
                    refresh(event.getModifiersEx());
                }
            }
        });
    }

    /**
     * @return the hex under the mouse, or {@code null} when the mouse is off the map or the board
     */
    public @Nullable megamek.common.board.Coords hoveredHex() {
        MouseEvent at = lastMove;
        return (at == null) ? null : map.coordsAt(at.getX(), at.getY());
    }

    /**
     * @return the unit drawn under the mouse, or {@code null} when the mouse is on none or off the map
     */
    public @Nullable Integer hoveredUnitId() {
        MouseEvent at = lastMove;
        return (at == null) ? null : map.unitIdAt(at.getX(), at.getY());
    }

    /**
     * @param event the mouse resting on the map
     *
     * @return the text to show, or {@code null} for the map's own
     */
    @Nullable String textAt(MouseEvent event) {
        if (event.isAltDown()) {
            return hexes.textFor(map.coordsAt(event.getX(), event.getY()));
        }
        Integer unitId = map.unitIdAt(event.getX(), event.getY());
        return (unitId == null) ? null : units.textFor(unitId);
    }

    /** Tells the tooltip the mouse moved where it is, so it asks for its text again with the keys as they are now. */
    private void refresh(int modifiers) {
        MouseEvent at = lastMove;
        if (at == null) {
            return;
        }
        int withoutButtons = modifiers & ~(InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON2_DOWN_MASK
              | InputEvent.BUTTON3_DOWN_MASK);
        map.dispatchEvent(new MouseEvent(map, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), withoutButtons,
              at.getX(), at.getY(), 0, false, MouseEvent.NOBUTTON));
    }
}
