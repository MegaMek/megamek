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
package megamek.common.scenario.editor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;

/**
 * One objective flag of a faction: a view over its node in the scenario tree. The faction it is listed under owns
 * it. Setters change single keys; keys the editor does not show (payout, hold turns, variants and the rest) stay as
 * the file has them.
 *
 * <p>The file counts an objective's hex from zero ({@code at: [8, 14]} is hex 0915), unlike a unit's hex. This class
 * hides that: it gives and takes the hex as the board shows it.</p>
 */
public final class ScenarioObjective {

    static final String NAME = "name";
    static final String AT = "at";
    static final String X = "x";
    static final String Y = "y";
    static final String VICTORY_POINTS = "vp";
    static final String CONTROL_RADIUS = "controlRadius";
    static final String SCHEME = "scheme";

    /** The largest control radius the loader accepts. */
    public static final int MAX_CONTROL_RADIUS = 2;

    /** How an objective scores, by the word the file uses. */
    public enum Scheme {
        STANDARD, RAID, HOLD, DEFEND, CAPTURE, SCAN;

        /** @return the word the scenario file uses */
        public String fileWord() {
            return name().toLowerCase();
        }

        @Nullable
        static Scheme fromFileWord(String word) {
            for (Scheme scheme : values()) {
                if (scheme.fileWord().equals(word)) {
                    return scheme;
                }
            }
            return null;
        }
    }

    private final ObjectNode node;

    ScenarioObjective(ObjectNode node) {
        this.node = node;
    }

    ObjectNode node() {
        return node;
    }

    /** @return the objective's name, or an empty string when the file has none */
    public String getName() {
        return node.path(NAME).asText("");
    }

    public void setName(String name) {
        node.put(NAME, name.trim());
    }

    /**
     * @return the hex the flag stands on, as the board shows it (hex 0915 is {@code (9, 15)}), or {@code null} when
     *       the file gives none the editor can read
     */
    @Nullable
    public HexPosition getPosition() {
        JsonNode atNode = node.get(AT);
        if ((atNode != null) && atNode.isArray() && (atNode.size() == 2) && atNode.get(0).canConvertToInt()
              && atNode.get(1).canConvertToInt()) {
            return new HexPosition(atNode.get(0).asInt() + 1, atNode.get(1).asInt() + 1);
        }
        if ((atNode == null) && node.path(X).canConvertToInt() && node.path(Y).canConvertToInt()) {
            return new HexPosition(node.get(X).asInt() + 1, node.get(Y).asInt() + 1);
        }
        return null;
    }

    /**
     * Sets the flag's hex. A file that uses {@code x:} and {@code y:} keeps that form.
     *
     * @param position the hex as the board shows it, or {@code null} to remove it
     */
    public void setPosition(@Nullable HexPosition position) {
        boolean usesSeparateKeys = !node.has(AT) && (node.has(X) || node.has(Y));
        if (position == null) {
            node.remove(AT);
            node.remove(X);
            node.remove(Y);
        } else if (usesSeparateKeys) {
            node.put(X, position.x() - 1);
            node.put(Y, position.y() - 1);
        } else {
            ArrayNode shortForm = node.putArray(AT);
            shortForm.add(position.x() - 1);
            shortForm.add(position.y() - 1);
        }
    }

    /** @return the victory points the flag is worth; 1 when the file gives none */
    public int getVictoryPoints() {
        return node.path(VICTORY_POINTS).asInt(1);
    }

    public void setVictoryPoints(int victoryPoints) {
        node.put(VICTORY_POINTS, victoryPoints);
    }

    /** @return how many hexes around the flag count as holding it; 0 when the file gives none */
    public int getControlRadius() {
        return node.path(CONTROL_RADIUS).asInt(0);
    }

    /**
     * @param controlRadius 0 to {@link #MAX_CONTROL_RADIUS}; 0 removes the key, since 0 is the default
     */
    public void setControlRadius(int controlRadius) {
        if (controlRadius <= 0) {
            node.remove(CONTROL_RADIUS);
        } else {
            node.put(CONTROL_RADIUS, Math.min(controlRadius, MAX_CONTROL_RADIUS));
        }
    }

    /**
     * @return how the flag scores; {@link Scheme#STANDARD} when the file gives none, or {@code null} for a word the
     *       editor does not know
     */
    @Nullable
    public Scheme getScheme() {
        JsonNode schemeNode = node.get(SCHEME);
        return (schemeNode == null) ? Scheme.STANDARD : Scheme.fromFileWord(schemeNode.asText());
    }

    /**
     * Sets how the flag scores. The scheme's own numbers (turns, grip, points and so on) are left as the file has
     * them; the loader uses its defaults for any that are missing.
     *
     * @param scheme the scheme; {@link Scheme#STANDARD} removes the key, since it is the default
     */
    public void setScheme(Scheme scheme) {
        if (scheme == Scheme.STANDARD) {
            node.remove(SCHEME);
        } else {
            node.put(SCHEME, scheme.fileWord());
        }
    }

    /** Two views are equal when they show the same node of the tree, so a list can find an objective again. */
    @Override
    public boolean equals(Object other) {
        return (other instanceof ScenarioObjective otherObjective) && (otherObjective.node == node);
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(node);
    }

    @Override
    public String toString() {
        return getName();
    }
}
