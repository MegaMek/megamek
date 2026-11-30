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

package megamek.common.jacksonAdapters;

import static megamek.common.jacksonAdapters.MMUReader.requireFields;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import megamek.common.board.Coords;
import megamek.common.equipment.ObjectiveMarker;
import megamek.common.equipment.ObjectiveScoringScheme;
import megamek.common.equipment.ObjectiveScoringScheme.HoldCounting;

/**
 * Parses an objective marker (Standard Missions, Objectives) from a scenario file (V2 YAML format only). Objectives
 * are listed per player (the player owns the objective, making it friendly to that player's side), in an
 * {@code objectives:} list:
 *
 * <PRE>
 * objectives:
 *   - name: Left Counter
 *     at: [ 6, 5 ]
 *     controlRadius: 1
 *   - name: MacGuffin
 *     at: [ 20, 12 ]
 *     scheme: raid
 *     variants: [ fragile, mobile ]
 * </PRE>
 *
 * Keys: {@code name} and a position ({@code at} or {@code x}/{@code y}) are required. {@code controlRadius} (0-2,
 * default 0), {@code vp} (victory point value, default 1), {@code destructible} (objectives are destructible by
 * default per the Objectives rules; set {@code false} when the mission states that objectives cannot be destroyed)
 * and {@code variants} (any of {@code potential}, {@code false}, {@code fragile}, {@code mobile}) are optional.
 * Potential and False Objectives cannot be combined (RAW), a Scan point cannot be Potential and only a Raid point can be
 * Mobile (see {@link ObjectiveMarker#canBePotential} and {@link ObjectiveMarker#canBeMobile}).
 */
public final class ObjectiveDeserializer {

    private static final String NAME = "name";
    private static final String AT = "at";
    /** The hex as the board shows it, counted from 1; {@code at} counts from 0. */
    private static final String HEX = "hex";
    private static final String X = "x";
    private static final String Y = "y";
    private static final String CONTROL_RADIUS = "controlRadius";
    private static final String VICTORY_POINTS = "vp";
    private static final String DESTRUCTIBLE = "destructible";
    private static final String VARIANTS = "variants";
    private static final String SCHEME = "scheme";
    private static final String SCHEME_STANDARD = "standard";
    private static final String SCHEME_RAID = "raid";
    private static final String SCHEME_HOLD = "hold";
    private static final String SCHEME_DEFEND = "defend";
    private static final String SCHEME_CAPTURE = "capture";
    private static final String SCHEME_SCAN = "scan";
    private static final String PAYOUT = "payout";
    private static final String PAYOUT_ON_SCAN = "scan";
    private static final String PAYOUT_ON_SCAN_UNTIL_LOST = "scanUntilLost";
    private static final String PAYOUT_ON_EXIT = "exit";
    private static final String PAYOUT_EVERY_TURN = "everyTurn";
    private static final String PAYOUT_GAME_END = "gameEnd";
    private static final String SCAN_REVEALS = "reveals";
    private static final String HOLD_TURNS = "turns";
    private static final String HOLD_COUNTING = "counting";
    private static final String COUNTING_CUMULATIVE = "cumulative";
    private static final String COUNTING_CONSECUTIVE = "consecutive";
    private static final String DEFEND_GRIP = "grip";
    private static final String DEFEND_DRAIN = "drain";
    private static final String CAPTURE_POINTS = "points";
    private static final String CAPTURE_RATE = "rate";
    private static final String VARIANT_POTENTIAL = "potential";
    private static final String VARIANT_FALSE = "false";
    private static final String VARIANT_FRAGILE = "fragile";
    private static final String VARIANT_MOBILE = "mobile";

    /**
     * An objective marker parsed from a scenario file together with its board position.
     *
     * @param marker   The objective marker
     * @param position The position to place the marker at
     */
    public record ObjectiveInfo(ObjectiveMarker marker, Coords position) {}

    /**
     * Parses a single objective node from a scenario file.
     *
     * @param node The objective node holding the objective's keys
     *
     * @return The parsed objective marker and its position
     *
     * @throws IllegalArgumentException When required keys are missing or values are illegal
     */
    public static ObjectiveInfo parse(JsonNode node) {
        requireFields("Objective", node, NAME);
        ObjectiveMarker marker = new ObjectiveMarker();
        marker.setName(node.get(NAME).textValue());

        if (node.has(CONTROL_RADIUS)) {
            marker.setControlRadius(node.get(CONTROL_RADIUS).asInt());
        }
        if (node.has(VICTORY_POINTS)) {
            marker.setVictoryPointValue(node.get(VICTORY_POINTS).asInt());
        }
        if (node.has(DESTRUCTIBLE)) {
            marker.setInvulnerable(!node.get(DESTRUCTIBLE).asBoolean());
        }
        parseScheme(marker, node);
        if (node.hasNonNull(SCAN_REVEALS)) {
            marker.setScanRevealsNote(node.get(SCAN_REVEALS).asText());
        }
        parseVariants(marker, node);
        checkVariantsFitTheScheme(marker);

        return new ObjectiveInfo(marker, readPosition(marker, node));
    }

    /**
     * @return the objective's {@code payout:} - {@code scan}, {@code scanUntilLost} or {@code exit} - with exit, the
     *       reading carried home, as the default
     */
    private static ObjectiveScoringScheme.ScanPayout parseScanPayout(ObjectiveMarker marker, JsonNode node) {
        if (!node.hasNonNull(PAYOUT)) {
            return ObjectiveScoringScheme.ScanPayout.ON_EXIT;
        }
        String payout = node.get(PAYOUT).asText();
        return switch (payout) {
            case PAYOUT_ON_SCAN -> ObjectiveScoringScheme.ScanPayout.ON_SCAN;
            case PAYOUT_ON_SCAN_UNTIL_LOST -> ObjectiveScoringScheme.ScanPayout.ON_SCAN_UNTIL_LOST;
            case PAYOUT_ON_EXIT -> ObjectiveScoringScheme.ScanPayout.ON_EXIT;
            default -> throw new IllegalArgumentException("Unknown scan payout " + payout + " for objective "
                  + marker.generalName() + " - use scan, scanUntilLost or exit");
        };
    }

    /**
     * @return a Raid objective's {@code payout:} - {@code everyTurn} or {@code gameEnd} - with every turn, the
     *       printed rule, as the default
     */
    private static ObjectiveScoringScheme.RaidPayout parseRaidPayout(ObjectiveMarker marker, JsonNode node) {
        if (!node.hasNonNull(PAYOUT)) {
            return ObjectiveScoringScheme.RaidPayout.EVERY_END_PHASE;
        }
        String payout = node.get(PAYOUT).asText();
        return switch (payout) {
            case PAYOUT_EVERY_TURN -> ObjectiveScoringScheme.RaidPayout.EVERY_END_PHASE;
            case PAYOUT_GAME_END -> ObjectiveScoringScheme.RaidPayout.AT_GAME_END;
            default -> throw new IllegalArgumentException("Unknown Raid payout " + payout + " for objective "
                  + marker.generalName() + " - use everyTurn or gameEnd");
        };
    }

    private static Coords readPosition(ObjectiveMarker marker, JsonNode node) {
        try {
            if (node.has(HEX)) {
                return CoordsDeserializer.parseHex(node.get(HEX));
            }
            if (node.has(AT)) {
                List<Integer> xyList = new ArrayList<>();
                node.get(AT).elements().forEachRemaining(coordinateNode -> xyList.add(coordinateNode.asInt()));
                return new Coords(xyList.getFirst(), xyList.get(1));
            } else if (node.has(X) || node.has(Y)) {
                requireFields("Objective", node, X, Y);
                return new Coords(node.get(X).asInt(), node.get(Y).asInt());
            }
        } catch (Exception exception) {
            throw new IllegalArgumentException("Illegal position information for objective " + marker.generalName(),
                  exception);
        }
        throw new IllegalArgumentException("Objective " + marker.generalName()
              + " requires a position (at: or x:/y:)");
    }

    /**
     * Rejects a combination of variants, or of a variant and the scoring scheme, that the rules forbid. The editor and
     * the server apply the same rules from {@link ObjectiveMarker}, so a scenario cannot set up a point that could not
     * be made in Victory Setup.
     *
     * @param marker the parsed objective, its scheme and variants already read
     */
    private static void checkVariantsFitTheScheme(ObjectiveMarker marker) {
        if (marker.hasPotentialAndFalseVariants()) {
            throw new IllegalArgumentException("Objective " + marker.generalName()
                  + ": Potential Objectives cannot be used in conjunction with False Objectives");
        }
        ObjectiveScoringScheme.SchemePreset preset = marker.getScoringScheme().getPreset();
        if (marker.isPotential() && !ObjectiveMarker.canBePotential(preset)) {
            throw new IllegalArgumentException("Objective " + marker.generalName()
                  + ": a Scan point cannot be a Potential Objective - the scan that confirms it also reads it");
        }
        if (marker.isMobile() && !ObjectiveMarker.canBeMobile(preset)) {
            throw new IllegalArgumentException("Objective " + marker.generalName()
                  + ": only a Raid point can be a Mobile Objective, not a " + preset + " point");
        }
    }

    /**
     * Reads the objective's scoring scheme: {@code scheme:} names the preset ({@code standard}, {@code raid},
     * {@code hold}, {@code defend} or {@code capture}), and the scheme's numbers use the same names the setup
     * pane shows - {@code turns:} and {@code counting:} for Hold, {@code grip:} and {@code drain:} for Defend,
     * {@code points:} and {@code rate:} for Capture, {@code payout:} for Raid and Scan. Without a {@code scheme:} key
     * the marker keeps the
     * Standard scheme.
     *
     * @throws IllegalArgumentException on an unknown scheme or counting mode
     */
    private static void parseScheme(ObjectiveMarker marker, JsonNode node) {
        if (!node.has(SCHEME)) {
            return;
        }
        String scheme = node.get(SCHEME).asText();
        marker.setScoringScheme(switch (scheme) {
            case SCHEME_STANDARD -> ObjectiveScoringScheme.standard();
            case SCHEME_RAID -> ObjectiveScoringScheme.raid(parseRaidPayout(marker, node));
            case SCHEME_HOLD -> ObjectiveScoringScheme.hold(
                  node.hasNonNull(HOLD_TURNS) ? node.get(HOLD_TURNS).asInt() : 1,
                  parseCounting(marker, node));
            case SCHEME_DEFEND -> ObjectiveScoringScheme.defend(
                  node.hasNonNull(DEFEND_GRIP) ? node.get(DEFEND_GRIP).asInt() : 1,
                  node.hasNonNull(DEFEND_DRAIN) ? node.get(DEFEND_DRAIN).asInt() : 1);
            case SCHEME_CAPTURE -> ObjectiveScoringScheme.capture(
                  node.hasNonNull(CAPTURE_POINTS) ? node.get(CAPTURE_POINTS).asInt() : 1,
                  node.hasNonNull(CAPTURE_RATE) ? node.get(CAPTURE_RATE).asInt() : 1);
            case SCHEME_SCAN -> ObjectiveScoringScheme.scan(parseScanPayout(marker, node));
            default -> throw new IllegalArgumentException("Unknown scoring scheme " + scheme
                  + " for objective " + marker.generalName());
        });
    }

    private static HoldCounting parseCounting(ObjectiveMarker marker, JsonNode node) {
        if (!node.hasNonNull(HOLD_COUNTING)) {
            return HoldCounting.CONSECUTIVE;
        }
        return switch (node.get(HOLD_COUNTING).asText()) {
            case COUNTING_CONSECUTIVE -> HoldCounting.CONSECUTIVE;
            case COUNTING_CUMULATIVE -> HoldCounting.CUMULATIVE;
            default -> throw new IllegalArgumentException("Unknown hold counting mode "
                  + node.get(HOLD_COUNTING).asText() + " for objective " + marker.generalName());
        };
    }

    private static void parseVariants(ObjectiveMarker marker, JsonNode node) {
        if (!node.has(VARIANTS)) {
            return;
        }
        node.get(VARIANTS).iterator().forEachRemaining(variantNode -> parseVariant(marker, variantNode.asText()));
    }

    private static void parseVariant(ObjectiveMarker marker, String variant) {
        switch (variant) {
            case VARIANT_POTENTIAL -> marker.setPotential(true);
            case VARIANT_FALSE -> marker.setFalseObjective(true);
            case VARIANT_FRAGILE -> marker.setFragile(true);
            case VARIANT_MOBILE -> marker.setMobile(true);
            default -> throw new IllegalArgumentException("Unknown objective variant " + variant
                  + " for objective " + marker.generalName());
        }
    }

    private ObjectiveDeserializer() {}
}
