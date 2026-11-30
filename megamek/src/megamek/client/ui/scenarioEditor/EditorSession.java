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

import java.awt.Color;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.annotation.Nullable;
import megamek.client.ui.util.PlayerColour;
import megamek.common.scenario.editor.ScenarioDocument;
import megamek.common.scenario.editor.ScenarioFaction;
import megamek.common.scenario.editor.ScenarioUnit;

/**
 * What every step of the editor shares: the open scenario, its file, the drawn board and the unit list. The steps
 * read from here and call {@link #changed()} after each edit, so the window can update the rail, the balance bar
 * and the Problems list.
 */
final class EditorSession {

    /** Marks a BV that is not known: the unit list is still loading, or the unit is not in it. */
    static final int UNKNOWN_BV = -1;
    private static final int MARKER_LETTERS = 2;

    private final Runnable onChange;
    private final Map<String, Integer> battleValues = new HashMap<>();
    private ScenarioDocument document = ScenarioDocument.createNew();
    @Nullable
    private File file;
    @Nullable
    private BoardPreview boardPreview;
    private String boardMessage = "";
    @Nullable
    private List<String> unitNames;

    /**
     * @param onChange run after every change a step makes to the scenario
     */
    EditorSession(Runnable onChange) {
        this.onChange = onChange;
    }

    ScenarioDocument document() {
        return document;
    }

    void setDocument(ScenarioDocument document, @Nullable File file) {
        this.document = document;
        this.file = file;
    }

    @Nullable
    File file() {
        return file;
    }

    void setFile(@Nullable File file) {
        this.file = file;
    }

    /** @return the folder the scenario is saved in, or {@code null} when it is not saved yet */
    @Nullable
    File scenarioDirectory() {
        return (file == null) ? null : file.getAbsoluteFile().getParentFile();
    }

    /** Tells the window that a step changed the scenario. */
    void changed() {
        onChange.run();
    }

    /** @return the drawn main board, or {@code null} while there is none; then {@link #boardMessage()} says why */
    @Nullable
    BoardPreview boardPreview() {
        return boardPreview;
    }

    String boardMessage() {
        return boardMessage;
    }

    void setBoard(@Nullable BoardPreview boardPreview, String boardMessage) {
        this.boardPreview = boardPreview;
        this.boardMessage = boardMessage;
    }

    /** @return every unit's full name, sorted, or {@code null} while the unit list is loading */
    @Nullable
    List<String> unitNames() {
        return unitNames;
    }

    /**
     * @param unitNames    every unit's full name, sorted
     * @param battleValues each unit's base BV by full name
     */
    void setUnits(List<String> unitNames, Map<String, Integer> battleValues) {
        this.unitNames = unitNames;
        this.battleValues.clear();
        this.battleValues.putAll(battleValues);
    }

    /** @return {@code true} when the unit list has loaded and does not have this name */
    boolean isUnknownUnit(String fullName) {
        return (unitNames != null) && !battleValues.containsKey(fullName);
    }

    /** @return the unit's base BV, or {@link #UNKNOWN_BV} */
    int battleValueOf(ScenarioUnit unit) {
        return battleValues.getOrDefault(unit.getFullName(), UNKNOWN_BV);
    }

    /** @return the base BV of the side's units that are in the unit list, added up */
    int battleValueOf(ScenarioFaction faction) {
        int total = 0;
        for (ScenarioUnit unit : faction.getUnits()) {
            total += Math.max(0, battleValueOf(unit));
        }
        return total;
    }

    /**
     * @return the colour the game gives the side: the first side is blue, the second red, and so on down the
     *       player colour list
     */
    Color colorOf(ScenarioFaction faction) {
        int index = Math.max(0, document.getFactions().indexOf(faction));
        PlayerColour[] colours = PlayerColour.values();
        return colours[index % colours.length].getColour(false);
    }

    /** @return the side a unit belongs to, or {@code null} when it is in none */
    @Nullable
    ScenarioFaction factionOf(ScenarioUnit unit) {
        for (ScenarioFaction faction : document.getFactions()) {
            if (faction.getUnits().contains(unit)) {
                return faction;
            }
        }
        return null;
    }

    /**
     * @return a short text for a map marker: the unit's id, or the first two letters of its name when it has none
     */
    static String markerLabel(ScenarioUnit unit) {
        Integer id = unit.getId();
        if (id != null) {
            return String.valueOf(id);
        }
        String name = unit.getFullName().trim();
        return name.isEmpty() ? "?" : name.substring(0, Math.min(MARKER_LETTERS, name.length()));
    }

    /** @return the unit as lists show it: its id, when it has one, and its full name */
    static String listLabel(ScenarioUnit unit) {
        String name = unit.getFullName().isBlank() ? Messages.getString("ScenarioEditor.unnamed") : unit.getFullName();
        return (unit.getId() == null) ? name : (unit.getId() + "  " + name);
    }
}
